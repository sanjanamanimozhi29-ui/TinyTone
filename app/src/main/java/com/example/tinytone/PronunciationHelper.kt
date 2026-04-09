package com.example.tinytone

object PronunciationHelper {

    // Calculates how similar two words are (0.0 to 1.0)
    fun similarityScore(target: String, spoken: String): Float {
        val t = target.lowercase().trim()
        val s = spoken.lowercase().trim()

        if (t == s) return 1.0f
        if (t.isEmpty() || s.isEmpty()) return 0.0f

        val distance = levenshteinDistance(t, s)
        val maxLen = maxOf(t.length, s.length)
        return (1.0f - distance.toFloat() / maxLen).coerceAtLeast(0f)
    }

    // Counts how many edits needed to turn one word into another
    private fun levenshteinDistance(a: String, b: String): Int {
        val dp = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) dp[i][0] = i
        for (j in 0..b.length) dp[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                dp[i][j] = if (a[i-1] == b[j-1]) {
                    dp[i-1][j-1]
                } else {
                    1 + minOf(dp[i-1][j], dp[i][j-1], dp[i-1][j-1])
                }
            }
        }
        return dp[a.length][b.length]
    }
}