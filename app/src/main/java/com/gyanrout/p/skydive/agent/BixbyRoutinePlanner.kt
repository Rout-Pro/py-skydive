package com.gyanrout.p.skydive.agent

/**
 * Command chaining helper: splits "open WhatsApp then scroll down" style
 * commands. The flagship engine currently runs the full goal through the
 * planner loop; this splitter is kept for chained local commands.
 */
object BixbyRoutinePlanner {
    private val splitRegex =
        Regex("""(?i)(?:,\s*|\s+)(?:phir|fir|aur phir|uske baad|then|and then|next)(?:\s+|,\s*)""")

    fun parseChainedCommand(raw: String): List<String> {
        val cleaned = raw.replace(Regex("""(?i)^(hey\s+py|ok\s+py|py)\s*[,:]?\s*"""), "").trim()
        return cleaned.split(splitRegex)
            .map { it.trim().trimEnd(',', '.') }
            .filter { it.isNotBlank() }
    }
}
