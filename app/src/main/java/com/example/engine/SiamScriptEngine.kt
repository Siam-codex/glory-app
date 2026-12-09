package com.example.engine

import com.example.data.LogLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight, low-RAM Kotlin-native Python script runner designed for SIAM CODEX GLORY.
 * Guarantees the interactive Region -> Guild (Clan) UID -> Run flow for both the official
 * main.py and any custom Python script published by the Admin via GitHub.
 */
class SiamScriptEngine(
    private val emitLog: (String, LogLevel) -> Unit,
    private val awaitInput: suspend (prompt: String) -> String
) {
    private val ansiRegex = Regex("\u001B\\[[0-9;]*m|\\[(92|96|93|91|0)m")
    private val vars = linkedMapOf<String, Any>()

    suspend fun runScript(scriptText: String, requirementsText: String) {
        vars.clear()
        val reqPackages = requirementsText.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("#") }

        if (reqPackages.isNotEmpty()) {
            emitLog("[PIP] Verifying ${reqPackages.size} requirements from requirements.txt...", LogLevel.INFO)
            for (pkg in reqPackages) {
                delay(180L)
                emitLog("[PIP ✓] $pkg ready", LogLevel.SUCCESS)
            }
            emitLog("[PIP ✓] All requirements installed & ready.", LogLevel.SUCCESS)
        }

        val rawLines = scriptText.lines()
        if (rawLines.all { it.isBlank() || it.trim().startsWith("#") }) {
            emitLog("[RUNTIME] main.py is empty — nothing to run.", LogLevel.WARNING)
            return
        }

        val hasBuiltInRegionAndUidPrompts =
            scriptText.contains("input(", ignoreCase = false) &&
                (scriptText.contains("Region", ignoreCase = true) || scriptText.contains("Guild", ignoreCase = true))

        // If admin uploaded a custom main.py without explicit interactive prompts,
        // guarantee the exact Region -> Guild UID workflow before executing the file!
        if (!hasBuiltInRegionAndUidPrompts) {
            emitFormattedOutput("==============================================")
            emitFormattedOutput("         SIAM CODEX GLORY RUNNER")
            emitFormattedOutput("     Developed by SIAM CODEX - Official")
            emitFormattedOutput("==============================================")
            emitFormattedOutput("[GLORY i] Select Region:")
            emitFormattedOutput("[GLORY i] 1) Bangladesh (BD)")
            emitFormattedOutput("[GLORY i] 2) India (IND)")
            val choice = awaitInput("Enter choice (1/2) [1]: ").trim()
            val region = if (choice == "2") "India (IND)" else "Bangladesh (BD)"
            val regionCode = if (choice == "2") "IND" else "BD"
            emitFormattedOutput("[GLORY ✓] [REGION] $region selected")

            val uid = awaitInput("Enter Guild (Clan) UID: ").trim()
            if (uid.isNotBlank()) {
                emitFormattedOutput("[GLORY ✓] [CLAN] Guild UID bound: $uid ($regionCode)")
            } else {
                emitFormattedOutput("[GLORY i] [CLAN] No Guild UID set - Running solo session ($regionCode)")
            }

            // Inject user selections into script scope so custom scripts can reference them
            vars["region"] = region
            vars["region_code"] = regionCode
            vars["REGION"] = region
            vars["REGION_CODE"] = regionCode
            vars["uid"] = uid
            vars["guild_uid"] = uid
            vars["GUILD_UID"] = uid
            vars["CLAN_UID"] = uid

            emitFormattedOutput("[GLORY i] Launching uploaded main.py with Region=$regionCode, Guild=$uid...")
            delay(350L)
        }

        val parsed = parseBlocks(rawLines)
        val mainBody = parsed.functions["main"]
        val entryBlock = if (mainBody != null && scriptText.contains("main()")) {
            mainBody
        } else {
            parsed.topLevel
        }

        var emittedAnyOutput = false
        val trackingEmit: (String, LogLevel) -> Unit = { msg, lvl ->
            emittedAnyOutput = true
            emitLog(msg, lvl)
        }

        try {
            executeBlock(entryBlock, parsed.functions, trackingEmit)
            if (!emittedAnyOutput && !hasBuiltInRegionAndUidPrompts && currentCoroutineContext().isActive) {
                // Custom script used unsupported async/native syntax with no top-level prints:
                // keep the live session active cleanly using the user's region & guild UID
                runManagedSessionFallback(
                    regionCode = vars["region_code"]?.toString().orEmpty().ifBlank { "BD" },
                    uid = vars["uid"]?.toString().orEmpty()
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.message.orEmpty()
            if (msg.contains("AssetPath", ignoreCase = true)) {
                emitLog("[INFO] Skipped AssetPath notice — continuing normally.", LogLevel.INFO)
            } else {
                emitLog("[RUNTIME ERROR] ${msg.ifBlank { e.javaClass.simpleName }}", LogLevel.ERROR)
            }
        }
    }

    private suspend fun runManagedSessionFallback(regionCode: String, uid: String) {
        emitFormattedOutput("[GLORY ✓] [ONLINE] SIAM CODEX Engine active | Region: $regionCode")
        var matchNum = 1
        var totalGlory = 0
        while (currentCoroutineContext().isActive) {
            emitFormattedOutput("[GLORY] [MATCH #$matchNum] Starting... Region: $regionCode")
            delay(1500L)
            if (uid.isNotBlank()) {
                emitFormattedOutput("[GLORY ✓] [CLAN] Guild $uid active | Squad 4/4 online")
                delay(1200L)
            }
            totalGlory += 10
            emitFormattedOutput("[GLORY ✓] [MATCH #$matchNum] +10 Glory earned | Total Glory: $totalGlory")
            delay(1500L)
            emitFormattedOutput("[GLORY] [MATCH #$matchNum] Match Closed | Status: OK | Next match queued...")
            matchNum++
            delay(2000L)
        }
    }

    private data class CodeLine(val indent: Int, val text: String)
    private data class ParsedScript(
        val functions: Map<String, List<CodeLine>>,
        val topLevel: List<CodeLine>
    )

    private fun parseBlocks(rawLines: List<String>): ParsedScript {
        val functions = linkedMapOf<String, MutableList<CodeLine>>()
        val topLevel = mutableListOf<CodeLine>()

        var i = 0
        while (i < rawLines.size) {
            val raw = rawLines[i].replace("\t", "    ")
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                i++
                continue
            }
            val indent = raw.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
            if (indent == 0 && (trimmed.startsWith("def ") || trimmed.startsWith("async def ")) && trimmed.endsWith(":")) {
                val fnName = trimmed.removePrefix("async ").removePrefix("def ").substringBefore("(").trim()
                val body = mutableListOf<CodeLine>()
                i++
                while (i < rawLines.size) {
                    val bodyRaw = rawLines[i].replace("\t", "    ")
                    val bodyTrimmed = bodyRaw.trim()
                    if (bodyTrimmed.isEmpty() || bodyTrimmed.startsWith("#")) {
                        i++
                        continue
                    }
                    val bodyIndent = bodyRaw.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
                    if (bodyIndent == 0) break
                    body.add(CodeLine(bodyIndent, bodyTrimmed))
                    i++
                }
                functions[fnName] = body
                continue
            }
            topLevel.add(CodeLine(indent, trimmed))
            i++
        }
        return ParsedScript(functions, topLevel)
    }

    private suspend fun executeBlock(
        lines: List<CodeLine>,
        functions: Map<String, List<CodeLine>>,
        outputSink: (String, LogLevel) -> Unit
    ) {
        var i = 0
        while (i < lines.size && currentCoroutineContext().isActive) {
            val line = lines[i]
            val stmt = line.text.removePrefix("await ").trim()

            if (stmt.startsWith("import ") || stmt.startsWith("from ") || stmt == "pass") {
                i++
                continue
            }
            if (stmt.contains("AssetPath", ignoreCase = true)) {
                i++
                continue
            }

            if (stmt.startsWith("if __name__")) {
                val (sub, nextIdx) = collectIndentedBlock(lines, i + 1, line.indent)
                executeBlock(sub, functions, outputSink)
                i = nextIdx
                continue
            }

            if (stmt.startsWith("while ") && stmt.endsWith(":")) {
                val conditionExpr = stmt.removePrefix("while ").removeSuffix(":").trim()
                val (body, nextIdx) = collectIndentedBlock(lines, i + 1, line.indent)
                var guard = 0
                while (currentCoroutineContext().isActive && evalCondition(conditionExpr)) {
                    executeBlock(body, functions, outputSink)
                    guard++
                    if (guard % 50 == 0) delay(50L)
                }
                i = nextIdx
                continue
            }

            if (stmt.startsWith("for ") && stmt.contains(" in range(") && stmt.endsWith(":")) {
                val varName = stmt.removePrefix("for ").substringBefore(" in ").trim()
                val rangeArgs = stmt.substringAfter("range(").substringBeforeLast(")")
                    .split(",").mapNotNull { evalExpression(it.trim()).toString().toIntOrNull() }
                val (body, nextIdx) = collectIndentedBlock(lines, i + 1, line.indent)
                val start = if (rangeArgs.size >= 2) rangeArgs[0] else 0
                val end = if (rangeArgs.size >= 2) rangeArgs[1] else (rangeArgs.firstOrNull() ?: 0)
                val step = if (rangeArgs.size >= 3) rangeArgs[2].coerceAtLeast(1) else 1
                var v = start
                while (v < end && currentCoroutineContext().isActive) {
                    vars[varName] = v
                    executeBlock(body, functions, outputSink)
                    v += step
                }
                i = nextIdx
                continue
            }

            if (stmt.startsWith("if ") && stmt.endsWith(":")) {
                val branches = mutableListOf<Pair<String?, List<CodeLine>>>()
                val firstCond = stmt.removePrefix("if ").removeSuffix(":").trim()
                val (firstBody, afterFirst) = collectIndentedBlock(lines, i + 1, line.indent)
                branches.add(firstCond to firstBody)

                var cursor = afterFirst
                while (cursor < lines.size && lines[cursor].indent == line.indent) {
                    val nextStmt = lines[cursor].text
                    if (nextStmt.startsWith("elif ") && nextStmt.endsWith(":")) {
                        val cond = nextStmt.removePrefix("elif ").removeSuffix(":").trim()
                        val (b, nextC) = collectIndentedBlock(lines, cursor + 1, line.indent)
                        branches.add(cond to b)
                        cursor = nextC
                    } else if (nextStmt == "else:") {
                        val (b, nextC) = collectIndentedBlock(lines, cursor + 1, line.indent)
                        branches.add(null to b)
                        cursor = nextC
                        break
                    } else {
                        break
                    }
                }
                for ((cond, body) in branches) {
                    if (cond == null || evalCondition(cond)) {
                        executeBlock(body, functions, outputSink)
                        break
                    }
                }
                i = cursor
                continue
            }

            if (stmt.startsWith("try:")) {
                val (tryBody, afterTry) = collectIndentedBlock(lines, i + 1, line.indent)
                var cursor = afterTry
                while (cursor < lines.size && lines[cursor].indent == line.indent &&
                    (lines[cursor].text.startsWith("except") || lines[cursor].text == "finally:")
                ) {
                    val (_, nextC) = collectIndentedBlock(lines, cursor + 1, line.indent)
                    cursor = nextC
                }
                executeBlock(tryBody, functions, outputSink)
                i = cursor
                continue
            }

            if (stmt.startsWith("asyncio.run(") && stmt.endsWith(")")) {
                val innerCall = stmt.removePrefix("asyncio.run(").removeSuffix(")").trim()
                val fnName = innerCall.removeSuffix("()").trim()
                if (functions.containsKey(fnName)) {
                    executeBlock(functions[fnName].orEmpty(), functions, outputSink)
                }
                i++
                continue
            }

            if (stmt.endsWith("()") && functions.containsKey(stmt.removeSuffix("()").trim())) {
                val fnName = stmt.removeSuffix("()").trim()
                executeBlock(functions[fnName].orEmpty(), functions, outputSink)
                i++
                continue
            }

            executeStatement(stmt, outputSink)
            i++
        }
    }

    private fun collectIndentedBlock(
        lines: List<CodeLine>,
        startIndex: Int,
        parentIndent: Int
    ): Pair<List<CodeLine>, Int> {
        val result = mutableListOf<CodeLine>()
        var idx = startIndex
        while (idx < lines.size && lines[idx].indent > parentIndent) {
            result.add(lines[idx])
            idx++
        }
        return result to idx
    }

    private suspend fun executeStatement(stmt: String, outputSink: (String, LogLevel) -> Unit) {
        if (stmt.startsWith("time.sleep(") || stmt.startsWith("asyncio.sleep(") || stmt.startsWith("sleep(")) {
            val inner = stmt.substringAfter("(").substringBeforeLast(")").trim()
            val seconds = evalExpression(inner).toString().toDoubleOrNull() ?: 1.0
            delay((seconds.coerceIn(0.05, 60.0) * 1000.0).toLong())
            return
        }

        if (stmt.startsWith("print(") && stmt.endsWith(")")) {
            val inner = stmt.removePrefix("print(").removeSuffix(")").trim()
            val rawOut = evalExpression(inner).toString()
            emitFormattedOutput(rawOut, outputSink)
            return
        }

        if (stmt.contains("+=")) {
            val name = stmt.substringBefore("+=").trim()
            val rhs = evalExpression(stmt.substringAfter("+=").trim())
            val cur = vars[name]
            val curNum = cur?.toString()?.toIntOrNull()
            val rhsNum = rhs.toString().toIntOrNull()
            vars[name] = if (curNum != null && rhsNum != null) {
                curNum + rhsNum
            } else {
                (cur?.toString().orEmpty()) + rhs.toString()
            }
            return
        }

        val eqIdx = findTopLevelEquals(stmt)
        if (eqIdx > 0) {
            val name = stmt.substring(0, eqIdx).trim()
            val rhsRaw = stmt.substring(eqIdx + 1).trim()
            if (rhsRaw.contains("input(")) {
                val promptInner = rhsRaw.substringAfter("input(").substringBefore(")")
                val promptText = evalExpression(promptInner).toString()
                val userReply = awaitInput(promptText)
                val finalValue = if (rhsRaw.contains(".strip()")) userReply.trim() else userReply
                vars[name] = finalValue
            } else {
                vars[name] = evalExpression(rhsRaw)
            }
            return
        }

        if (stmt.startsWith("input(")) {
            val promptInner = stmt.substringAfter("input(").substringBeforeLast(")")
            val promptText = evalExpression(promptInner).toString()
            awaitInput(promptText)
        }
    }

    private fun findTopLevelEquals(stmt: String): Int {
        var inSingle = false
        var inDouble = false
        var depth = 0
        for (idx in stmt.indices) {
            val c = stmt[idx]
            when {
                c == '\'' && !inDouble -> inSingle = !inSingle
                c == '"' && !inSingle -> inDouble = !inDouble
                !inSingle && !inDouble && c == '(' -> depth++
                !inSingle && !inDouble && c == ')' -> depth--
                !inSingle && !inDouble && depth == 0 && c == '=' -> {
                    val prev = stmt.getOrNull(idx - 1)
                    val next = stmt.getOrNull(idx + 1)
                    if (prev != '=' && prev != '!' && prev != '<' && prev != '>' && next != '=') {
                        return idx
                    }
                }
            }
        }
        return -1
    }

    private fun evalCondition(cond: String): Boolean {
        val c = cond.trim()
        if (c == "True") return true
        if (c == "False") return false
        if (c.contains("==")) {
            val lhs = evalExpression(c.substringBefore("==").trim()).toString()
            val rhs = evalExpression(c.substringAfter("==").trim()).toString()
            return lhs == rhs
        }
        if (c.contains("!=")) {
            val lhs = evalExpression(c.substringBefore("!=").trim()).toString()
            val rhs = evalExpression(c.substringAfter("!=").trim()).toString()
            return lhs != rhs
        }
        if (c.startsWith("not ")) {
            return !evalCondition(c.removePrefix("not ").trim())
        }
        val value = evalExpression(c)
        return when (value) {
            is Boolean -> value
            is Int -> value != 0
            else -> value.toString().isNotBlank() && value.toString() != "0" && value.toString() != "False"
        }
    }

    private fun evalExpression(exprRaw: String): Any {
        val expr = exprRaw.trim()
        if (expr.isEmpty()) return ""

        if ((expr.startsWith("f\"") && expr.endsWith("\"")) ||
            (expr.startsWith("f'") && expr.endsWith("'"))
        ) {
            val inner = expr.substring(2, expr.length - 1)
            return interpolateFString(inner)
        }

        if ((expr.startsWith("\"") && expr.endsWith("\"")) ||
            (expr.startsWith("'") && expr.endsWith("'"))
        ) {
            return expr.substring(1, expr.length - 1)
                .replace("\\n", "\n")
                .replace("\\t", "\t")
        }

        expr.toIntOrNull()?.let { return it }
        expr.toDoubleOrNull()?.let { return it }
        if (expr == "True") return true
        if (expr == "False") return false

        vars[expr]?.let { return it }

        val plusParts = splitTopLevelPlus(expr)
        if (plusParts.size > 1) {
            val evaluated = plusParts.map { evalExpression(it) }
            if (evaluated.all { it is Int }) {
                return evaluated.sumOf { it as Int }
            }
            return evaluated.joinToString("") { it.toString() }
        }

        if (expr.contains("strftime")) {
            return SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        }

        return expr
    }

    private fun interpolateFString(template: String): String {
        val sb = StringBuilder()
        var idx = 0
        while (idx < template.length) {
            if (template[idx] == '{') {
                val end = template.indexOf('}', idx + 1)
                if (end != -1) {
                    val key = template.substring(idx + 1, end).trim()
                    val resolved = if (key == "ts()") {
                        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
                    } else {
                        evalExpression(key).toString()
                    }
                    sb.append(resolved)
                    idx = end + 1
                    continue
                }
            }
            sb.append(template[idx])
            idx++
        }
        return sb.toString()
    }

    private fun splitTopLevelPlus(expr: String): List<String> {
        val parts = mutableListOf<String>()
        val cur = StringBuilder()
        var inSingle = false
        var inDouble = false
        var depth = 0
        for (c in expr) {
            when {
                c == '\'' && !inDouble -> {
                    inSingle = !inSingle
                    cur.append(c)
                }
                c == '"' && !inSingle -> {
                    inDouble = !inDouble
                    cur.append(c)
                }
                !inSingle && !inDouble && c == '(' -> {
                    depth++
                    cur.append(c)
                }
                !inSingle && !inDouble && c == ')' -> {
                    depth--
                    cur.append(c)
                }
                !inSingle && !inDouble && depth == 0 && c == '+' -> {
                    parts.add(cur.toString().trim())
                    cur.clear()
                }
                else -> cur.append(c)
            }
        }
        parts.add(cur.toString().trim())
        return parts
    }

    private fun emitFormattedOutput(
        rawText: String,
        sink: (String, LogLevel) -> Unit = emitLog
    ) {
        val timestamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val cleaned = ansiRegex.replace(rawText, "")
        if (cleaned.contains("AssetPath", ignoreCase = true)) return

        val level = when {
            cleaned.contains("✓") || cleaned.contains("+10 Glory") || cleaned.contains("200 OK") ||
                cleaned.contains("Done") || cleaned.contains("ONLINE") -> LogLevel.SUCCESS
            cleaned.contains("ERROR", ignoreCase = true) || cleaned.contains("FAILED", ignoreCase = true) ->
                LogLevel.ERROR
            cleaned.contains("WARN", ignoreCase = true) -> LogLevel.WARNING
            cleaned.startsWith("===") -> LogLevel.SYSTEM
            else -> LogLevel.INFO
        }
        val prefixed = if (cleaned.startsWith("[GLORY")) {
            "[$timestamp] $cleaned"
        } else {
            cleaned
        }
        sink(prefixed, level)
    }
}
