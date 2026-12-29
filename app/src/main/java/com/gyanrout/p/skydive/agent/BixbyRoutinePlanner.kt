package com.gyanrout.p.skydive.agent

import com.gyanrout.p.skydive.data.RoutineStep

object BixbyRoutinePlanner {
    private val splitRegex = Regex("""(?i)(?:,\s*|\s+)(?:phir|fir|aur phir|uske baad|then|and then|next)(?:\s+|,\s*)""")

    fun parseChainedCommand(raw: String): List<RoutineStep> {
        val cleaned = raw.replace(Regex("""(?i)^(hey\s+p|ok\s+p|p|pehle)\s*[,:]?\s*"""), "").trim()
        return cleaned.split(splitRegex)
            .map { it.trim().trimEnd(',', '.') }
            .filter { it.isNotBlank() }
            .mapIndexed { idx, s -> RoutineStep(idx + 1, s) }
    }
}
