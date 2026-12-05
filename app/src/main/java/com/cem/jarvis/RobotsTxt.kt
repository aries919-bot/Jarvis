package com.cem.jarvis

import java.util.Locale

/** robots.txt çözümleyici: en uzun eşleşen kural kazanır, eşitlikte Allow. */
object RobotsTxt {
    const val AGENT = "ariesjarvis"

    fun isAllowed(body: String, path: String, agent: String = AGENT): Boolean {
        val groups = mutableListOf<Pair<MutableList<String>, MutableList<Pair<Boolean, String>>>>()
        var agents = mutableListOf<String>()
        var rules = mutableListOf<Pair<Boolean, String>>()
        var lastWasAgent = false
        for (raw in body.lines()) {
            val line = raw.substringBefore('#').trim()
            if (line.isEmpty()) continue
            val idx = line.indexOf(':')
            if (idx < 0) continue
            val key = line.substring(0, idx).trim().lowercase(Locale.ROOT)
            val value = line.substring(idx + 1).trim()
            when (key) {
                "user-agent" -> {
                    if (!lastWasAgent) {
                        agents = mutableListOf()
                        rules = mutableListOf()
                        groups.add(agents to rules)
                    }
                    agents.add(value.lowercase(Locale.ROOT))
                    lastWasAgent = true
                }
                "allow", "disallow" -> {
                    lastWasAgent = false
                    if (value.isNotEmpty()) rules.add((key == "allow") to value)
                }
                else -> lastWasAgent = false
            }
        }
        val a = agent.lowercase(Locale.ROOT)
        val specific = groups.filter { g -> g.first.any { it != "*" && a.contains(it) } }
        val chosen = if (specific.isNotEmpty()) specific else groups.filter { g -> g.first.contains("*") }
        val target = path.ifEmpty { "/" }
        var bestLen = -1
        var allowed = true
        for ((allow, pattern) in chosen.flatMap { it.second }) {
            if (!matches(pattern, target)) continue
            val len = pattern.length
            if (len > bestLen || (len == bestLen && allow)) {
                bestLen = len
                allowed = allow
            }
        }
        return allowed
    }

    private fun matches(pattern: String, path: String): Boolean {
        val anchored = pattern.endsWith("$")
        val p = if (anchored) pattern.dropLast(1) else pattern
        val regex = buildString {
            append("^")
            p.forEach { c -> if (c == '*') append(".*") else append(Regex.escape(c.toString())) }
            if (anchored) append("$")
        }
        return Regex(regex).containsMatchIn(path)
    }
}
