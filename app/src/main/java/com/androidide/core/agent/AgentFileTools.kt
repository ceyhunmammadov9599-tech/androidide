package com.androidide.core.agent

import java.io.File
import java.util.concurrent.TimeUnit

data class AgentToolResult(
    val toolName : String,
    val success  : Boolean,
    val message  : String,
    val output   : String = ""
)

object AgentFileTools {

    fun createFile(workspace: File, relativePath: String, content: String) =
        writeFile(workspace, relativePath, content)

    fun writeFile(workspace: File, relativePath: String, content: String): AgentToolResult {
        return try {
            val target = File(workspace, relativePath)
            target.parentFile?.mkdirs()
            target.writeText(content)
            AgentToolResult("write_file", true,
                "✅ Written: $relativePath (${content.length} chars)")
        } catch (e: Exception) {
            AgentToolResult("write_file", false,
                "❌ Failed to write $relativePath: ${e.message}")
        }
    }

    fun appendFile(workspace: File, relativePath: String, content: String): AgentToolResult {
        return try {
            val target = File(workspace, relativePath)
            target.parentFile?.mkdirs()
            target.appendText(content)
            AgentToolResult("append_file", true, "✅ Appended to: $relativePath")
        } catch (e: Exception) {
            AgentToolResult("append_file", false, "❌ Append failed: ${e.message}")
        }
    }

    fun readFile(workspace: File, relativePath: String): AgentToolResult {
        return try {
            val target = File(workspace, relativePath)
            if (!target.exists())
                return AgentToolResult("read_file", false, "❌ File not found: $relativePath")
            AgentToolResult("read_file", true, "📄 Read: $relativePath", target.readText())
        } catch (e: Exception) {
            AgentToolResult("read_file", false, "❌ Read failed: ${e.message}")
        }
    }

    fun deleteFile(workspace: File, relativePath: String): AgentToolResult {
        return try {
            val target = File(workspace, relativePath)
            if (!target.exists())
                return AgentToolResult("delete_file", false, "⚠️ Not found: $relativePath")
            val ok = target.deleteRecursively()
            if (ok) AgentToolResult("delete_file", true, "🗑️ Deleted: $relativePath")
            else    AgentToolResult("delete_file", false, "❌ Could not delete: $relativePath")
        } catch (e: Exception) {
            AgentToolResult("delete_file", false, "❌ Delete failed: ${e.message}")
        }
    }

    fun createDirectory(workspace: File, relativePath: String): AgentToolResult {
        return try {
            File(workspace, relativePath).mkdirs()
            AgentToolResult("create_dir", true, "📁 Directory created: $relativePath")
        } catch (e: Exception) {
            AgentToolResult("create_dir", false, "❌ Dir create failed: ${e.message}")
        }
    }

    fun listDirectory(workspace: File, relativePath: String = ""): AgentToolResult {
        return try {
            val target = if (relativePath.isBlank()) workspace else File(workspace, relativePath)
            if (!target.exists() || !target.isDirectory)
                return AgentToolResult("list_dir", false, "❌ Not a directory: $relativePath")
            val entries = target.listFiles()
                ?.map { "${if (it.isDirectory) "📁" else "📄"} ${it.name}" }
                ?.joinToString("\n") ?: "(empty)"
            AgentToolResult("list_dir", true,
                "📂 Contents of ${relativePath.ifBlank { "/" }}", entries)
        } catch (e: Exception) {
            AgentToolResult("list_dir", false, "❌ List failed: ${e.message}")
        }
    }

    /**
     * Run a shell command with a configurable timeout.
     * Gradle builds need up to 5 minutes on first run.
     */
    fun runShellCommand(
        workspace  : File,
        command    : String,
        timeoutSec : Long = 300L   // 5 minutes for Gradle builds
    ): AgentToolResult {
        return try {
            val proc = ProcessBuilder("sh", "-c", command)
                .directory(workspace)
                .redirectErrorStream(true)
                .start()

            val finished = proc.waitFor(timeoutSec, TimeUnit.SECONDS)
            val output   = proc.inputStream.bufferedReader().readText().trim()

            if (!finished) {
                proc.destroyForcibly()
                return AgentToolResult("run_command", false,
                    "⏱️ Timeout after ${timeoutSec}s", output.take(300))
            }

            val exitCode = proc.exitValue()
            if (exitCode == 0)
                AgentToolResult("run_command", true,
                    "▶️ Command success", output.ifBlank { "(no output)" })
            else
                AgentToolResult("run_command", false,
                    "⚠️ Exit code $exitCode", output.take(500).ifBlank { "(no output)" })
        } catch (e: Exception) {
            AgentToolResult("run_command", false, "❌ Command failed: ${e.message}")
        }
    }

    fun moveFile(workspace: File, fromPath: String, toPath: String): AgentToolResult {
        return try {
            val src  = File(workspace, fromPath)
            val dest = File(workspace, toPath)
            dest.parentFile?.mkdirs()
            src.copyRecursively(dest, overwrite = true)
            src.deleteRecursively()
            AgentToolResult("move_file", true, "✅ Moved $fromPath → $toPath")
        } catch (e: Exception) {
            AgentToolResult("move_file", false, "❌ Move failed: ${e.message}")
        }
    }

    fun searchInFiles(workspace: File, query: String): AgentToolResult {
        return try {
            val results = mutableListOf<String>()
            workspace.walkTopDown()
                .filter { it.isFile && it.length() < 500_000 }
                .forEach { file ->
                    file.readLines().forEachIndexed { i, line ->
                        if (line.contains(query, ignoreCase = true))
                            results.add("${file.relativeTo(workspace)}:${i + 1}: $line")
                    }
                }
            if (results.isEmpty())
                AgentToolResult("search", true, "🔍 No results for \"$query\"")
            else
                AgentToolResult("search", true,
                    "🔍 ${results.size} matches for \"$query\"",
                    results.take(50).joinToString("\n"))
        } catch (e: Exception) {
            AgentToolResult("search", false, "❌ Search failed: ${e.message}")
        }
    }
}
