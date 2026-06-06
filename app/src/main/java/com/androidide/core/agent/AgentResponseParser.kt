package com.androidide.core.agent

enum class OpType {
    CREATE_FILE, WRITE_FILE, DELETE_FILE, CREATE_DIR,
    READ_FILE, LIST_DIR, RUN_COMMAND
}

data class AgentOp(
    val type    : OpType,
    val path    : String  = "",
    val content : String  = "",
    val command : String  = ""
)

object AgentResponseParser {

    fun parse(text: String): List<AgentOp> {
        val ops = mutableListOf<AgentOp>()

        // ── 1. Fenced code blocks  ```lang:path\ncontent\n```  ─────────────
        val fencedRegex = Regex("""```[\w.+-]*:([^\n`]+)\n([\s\S]*?)```""")
        fencedRegex.findAll(text).forEach { m ->
            val path    = m.groupValues[1].trim()
            val content = m.groupValues[2]
            if (path.isNotBlank()) {
                ops += AgentOp(OpType.CREATE_FILE, path = path, content = content)
            }
        }

        // ── 2. XML-style tags ──────────────────────────────────────────────
        // <create_file path="...">content</create_file>
        val createTag = Regex("""<(create|write)_file\s+path="([^"]+)"[^>]*>([\s\S]*?)</\1_file>""")
        createTag.findAll(text).forEach { m ->
            val path    = m.groupValues[2].trim()
            val content = m.groupValues[3]
            if (path.isNotBlank() && ops.none { it.path == path }) {
                ops += AgentOp(OpType.CREATE_FILE, path = path, content = content)
            }
        }

        // <delete_file path="..."/>  or  <delete_file path="..."></delete_file>
        val deleteTag = Regex("""<delete_file\s+path="([^"]+)"[^/]*/?>""")
        deleteTag.findAll(text).forEach { m ->
            val path = m.groupValues[1].trim()
            if (path.isNotBlank()) ops += AgentOp(OpType.DELETE_FILE, path = path)
        }

        // <create_dir path="..."/>
        val mkdirTag = Regex("""<create_dir\s+path="([^"]+)"[^/]*/?>""")
        mkdirTag.findAll(text).forEach { m ->
            val path = m.groupValues[1].trim()
            if (path.isNotBlank()) ops += AgentOp(OpType.CREATE_DIR, path = path)
        }

        // ── 3. <run_command>cmd</run_command> ─────────────────────────────
        val cmdTag = Regex("""<run_command>([\s\S]*?)</run_command>""")
        cmdTag.findAll(text).forEach { m ->
            val cmd = m.groupValues[1].trim()
            if (cmd.isNotBlank() && !cmd.startsWith("mkdir") && !cmd.startsWith("echo ")) {
                ops += AgentOp(OpType.RUN_COMMAND, command = cmd)
            }
        }

        // ── 4. Shell-style code blocks  ```sh / ```bash / ```shell ─────────
        // Only for run commands (no path tag = not a file)
        val shellBlock = Regex("""```(?:sh|bash|shell)\n([\s\S]*?)```""")
        shellBlock.findAll(text).forEach { m ->
            val content = m.groupValues[1].trim()
            // Only treat as command if it looks like a command (not a file)
            if (content.lines().all { it.isBlank() || it.startsWith("#") ||
                    it.startsWith("./") || it.startsWith("pkg ") ||
                    it.startsWith("cd ") || it.startsWith("chmod ") ||
                    it.startsWith("git ") || it.startsWith("adb ") } ) {
                val cmd = content.lines()
                    .filter { it.isNotBlank() && !it.startsWith("#") }
                    .joinToString(" && ")
                if (cmd.isNotBlank() && ops.none { it.type == OpType.RUN_COMMAND && it.command == cmd }) {
                    ops += AgentOp(OpType.RUN_COMMAND, command = cmd)
                }
            }
        }

        return ops
    }
}
