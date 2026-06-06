package com.androidide.core.ssh

import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.ChannelShell
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintStream
import java.util.Properties
import java.util.concurrent.TimeUnit

data class SshConfig(
    val host       : String,
    val user       : String,
    val port       : Int    = 22,
    val password   : String = "",
    val privateKey : String = ""   // PEM text, optional
)

data class SshResult(
    val output   : String,
    val exitCode : Int,
    val success  : Boolean = exitCode == 0
)

/**
 * Thin SSH client built on JSch (mwiede fork — Android-compatible).
 *
 * Usage:
 *   val client = SshClient(config)
 *   client.connect()
 *   val result = client.exec("ls -la")
 *   client.disconnect()
 */
class SshClient(private val config: SshConfig) {

    private val jsch    = JSch()
    private var session : Session? = null

    /** Connect (blocking, call on IO dispatcher) */
    suspend fun connect(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            // Add private key if provided
            if (config.privateKey.isNotBlank()) {
                jsch.addIdentity(
                    "key",
                    config.privateKey.toByteArray(),
                    null,
                    config.password.toByteArray().takeIf { it.isNotEmpty() }
                )
            }

            val s = jsch.getSession(config.user, config.host, config.port)

            // Password auth if no key
            if (config.privateKey.isBlank() && config.password.isNotBlank()) {
                s.setPassword(config.password)
            }

            // Disable strict host key checking (mobile use — no known_hosts file)
            val props = Properties()
            props["StrictHostKeyChecking"] = "no"
            s.setConfig(props)
            s.timeout = 15_000   // 15 s connect timeout

            s.connect()
            session = s
        }
    }

    val isConnected: Boolean get() = session?.isConnected == true

    /** Execute a single command and return its output + exit code */
    suspend fun exec(
        command    : String,
        timeoutSec : Long = 60L,
        onLine     : ((String) -> Unit)? = null
    ): SshResult = withContext(Dispatchers.IO) {
        val s = session ?: return@withContext SshResult("Not connected", -1)

        val channel = s.openChannel("exec") as ChannelExec
        channel.setCommand(command)
        channel.inputStream = null
        channel.setErrStream(System.err)

        val stream = channel.inputStream
        channel.connect()

        val lines  = mutableListOf<String>()
        val reader = BufferedReader(InputStreamReader(stream))

        val deadline = System.currentTimeMillis() + timeoutSec * 1000
        var line: String?
        while (reader.readLine().also { line = it } != null) {
            if (System.currentTimeMillis() > deadline) {
                channel.disconnect()
                return@withContext SshResult(
                    (lines + "⏱ Timeout after ${timeoutSec}s").joinToString("\n"),
                    -1
                )
            }
            val l = line ?: continue
            lines += l
            onLine?.invoke(l)
        }

        // Wait for exit
        var waited = 0
        while (!channel.isClosed && waited < timeoutSec * 10) {
            Thread.sleep(100)
            waited++
        }

        val exit = channel.exitStatus
        channel.disconnect()
        SshResult(lines.joinToString("\n"), exit)
    }

    /** Upload a string as a file via sftp-style exec (no SFTP channel needed) */
    suspend fun writeRemoteFile(
        remotePath : String,
        content    : String
    ): SshResult = exec("cat > \"$remotePath\" << 'ANDROIDIDE_EOF'\n$content\nANDROIDIDE_EOF")

    /** Download a remote file content */
    suspend fun readRemoteFile(remotePath: String): SshResult =
        exec("cat \"$remotePath\"")

    /** List remote directory */
    suspend fun listDir(remotePath: String = "~"): SshResult =
        exec("ls -la \"$remotePath\"")

    /** Run a long command with real-time line output */
    suspend fun execStreaming(
        command  : String,
        onLine   : (String) -> Unit,
        timeoutSec: Long = 300L
    ): SshResult = exec(command, timeoutSec, onLine)

    fun disconnect() {
        session?.disconnect()
        session = null
    }
}

/** Singleton manager — holds one active SSH session */
object SshManager {

    private var client: SshClient? = null
    private var connectedConfig: SshConfig? = null

    val isConnected: Boolean get() = client?.isConnected == true
    val currentHost: String? get() = connectedConfig?.host

    suspend fun connect(config: SshConfig): Result<Unit> {
        // Disconnect previous
        client?.disconnect()
        client = null
        connectedConfig = null

        val c = SshClient(config)
        val result = c.connect()
        if (result.isSuccess) {
            client = c
            connectedConfig = config
        }
        return result
    }

    suspend fun exec(
        command    : String,
        timeoutSec : Long = 60L,
        onLine     : ((String) -> Unit)? = null
    ): SshResult {
        val c = client ?: return SshResult("Not connected to any SSH server", -1)
        return c.exec(command, timeoutSec, onLine)
    }

    suspend fun writeFile(path: String, content: String) =
        client?.writeRemoteFile(path, content) ?: SshResult("Not connected", -1)

    suspend fun readFile(path: String) =
        client?.readRemoteFile(path) ?: SshResult("Not connected", -1)

    fun disconnect() {
        client?.disconnect()
        client = null
        connectedConfig = null
    }
}
