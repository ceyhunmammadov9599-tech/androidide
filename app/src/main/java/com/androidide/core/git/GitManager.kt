package com.androidide.core.git

import com.androidide.core.terminal.ShellResult
import com.androidide.core.terminal.TermuxBridge
import java.io.File

/**
 * Git operations via Termux shell.
 * Requires: pkg install git  (in Termux)
 */
object GitManager {

    data class GitStatus(
        val branch     : String         = "unknown",
        val modified   : List<String>   = emptyList(),
        val staged     : List<String>   = emptyList(),
        val untracked  : List<String>   = emptyList(),
        val ahead      : Int            = 0,
        val behind     : Int            = 0,
        val isRepo     : Boolean        = false,
        val lastCommit : String         = ""
    )

    data class CommitInfo(
        val hash    : String,
        val message : String,
        val author  : String,
        val date    : String
    )

    fun isGitRepo(dir: File): Boolean =
        File(dir, ".git").exists() || run("git rev-parse --is-inside-work-tree", dir).success

    fun status(dir: File): GitStatus {
        if (!isGitRepo(dir)) return GitStatus()
        val branch     = run("git branch --show-current", dir).output.trim().ifBlank { "HEAD" }
        val statusOut  = run("git status --porcelain", dir).output
        val lastCommit = run("git log -1 --oneline", dir).output.trim()

        val modified  = mutableListOf<String>()
        val staged    = mutableListOf<String>()
        val untracked = mutableListOf<String>()

        statusOut.lines().forEach { line ->
            if (line.length < 3) return@forEach
            val xy   = line.substring(0, 2)
            val file = line.substring(3).trim()
            when {
                xy == "??" -> untracked += file
                xy[0] != ' ' && xy[0] != '?' -> staged += file
                xy[1] != ' ' && xy[1] != '?' -> modified += file
            }
        }

        // Ahead/behind
        val abOut = run("git rev-list --left-right --count HEAD...@{upstream}", dir).output.trim()
        val (ahead, behind) = try {
            val parts = abOut.split("\t")
            parts[0].trim().toInt() to parts[1].trim().toInt()
        } catch (_: Exception) { 0 to 0 }

        return GitStatus(
            branch     = branch,
            modified   = modified,
            staged     = staged,
            untracked  = untracked,
            ahead      = ahead,
            behind     = behind,
            isRepo     = true,
            lastCommit = lastCommit
        )
    }

    fun init(dir: File, userName: String = "", userEmail: String = ""): ShellResult {
        dir.mkdirs()
        val r = run("git init", dir)
        if (userName.isNotBlank()) run("git config user.name \"$userName\"", dir)
        if (userEmail.isNotBlank()) run("git config user.email \"$userEmail\"", dir)
        return r
    }

    fun stageAll(dir: File): ShellResult = run("git add -A", dir)

    fun stageFile(dir: File, path: String): ShellResult = run("git add \"$path\"", dir)

    fun unstageFile(dir: File, path: String): ShellResult = run("git restore --staged \"$path\"", dir)

    fun commit(dir: File, message: String): ShellResult =
        run("git commit -m \"${message.replace("\"", "'")}\"", dir)

    fun push(dir: File, remote: String = "origin", branch: String = "HEAD"): ShellResult =
        run("git push $remote $branch", dir, timeout = 60)

    fun pull(dir: File): ShellResult = run("git pull", dir, timeout = 60)

    fun clone(targetDir: File, url: String): ShellResult {
        targetDir.parentFile?.mkdirs()
        return run("git clone \"$url\" \"${targetDir.absolutePath}\"",
            targetDir.parentFile ?: File("/sdcard"), timeout = 120)
    }

    fun diff(dir: File, file: String? = null): String {
        val cmd = if (file != null) "git diff \"$file\"" else "git diff"
        return run(cmd, dir).output
    }

    fun log(dir: File, limit: Int = 20): List<CommitInfo> {
        val sep    = "|||"
        val format = "%H$sep%s$sep%an$sep%ar"
        val out    = run("git log -$limit --pretty=format:\"$format\"", dir).output
        return out.lines().mapNotNull { line ->
            val parts = line.split(sep)
            if (parts.size >= 4) CommitInfo(
                hash    = parts[0].take(8),
                message = parts[1],
                author  = parts[2],
                date    = parts[3]
            ) else null
        }
    }

    fun branches(dir: File): List<String> =
        run("git branch -a", dir).output.lines()
            .map { it.trim().removePrefix("* ") }
            .filter { it.isNotBlank() }

    fun checkout(dir: File, branch: String): ShellResult =
        run("git checkout \"$branch\"", dir)

    fun createBranch(dir: File, name: String): ShellResult =
        run("git checkout -b \"$name\"", dir)

    fun isGitInstalled(): Boolean =
        run("git --version", File("/")).success

    /** List local branches */
    fun listBranches(dir: File): List<String> =
        run("git branch", dir).output.lines()
            .map { it.trim().removePrefix("* ").trim() }
            .filter { it.isNotBlank() }

    /** Checkout existing branch */
    fun checkoutBranch(dir: File, name: String): ShellResult =
        run("git checkout \"$name\"", dir)

    /** Delete a local branch */
    fun deleteBranch(dir: File, name: String): ShellResult =
        run("git branch -d \"$name\"", dir)

    /** Clone a remote repository into targetDir */
    fun clone(url: String, targetDir: File): ShellResult {
        targetDir.parentFile?.mkdirs()
        return run("git clone \"$url\" \"${targetDir.absolutePath}\"",
            targetDir.parentFile ?: File("/sdcard"),
            timeout = 300L)
    }

    /** Set remote origin URL */
    fun setRemote(dir: File, url: String): ShellResult =
        run("git remote set-url origin \"$url\" || git remote add origin \"$url\"", dir)

    private fun run(cmd: String, dir: File, timeout: Long = 15): ShellResult =
        TermuxBridge.execute(dir, cmd, timeout)
}
