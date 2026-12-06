package dev.strgzr.grump

internal object ReactionFilter {
    private val words = Regex("[\\p{L}\\p{N}']+")
    private val meta = Regex(
        "as (?:an? )?(?:ai|machine|language model)|as untrusted data|i (?:cannot|can't) (?:assist|provide|comply)|" +
            "two-factor authentication|universe holds still|glad the library is there|<\\||https?://",
        RegexOption.IGNORE_CASE
    )
    private val profanity = Regex("\\b(?:fuck\\w*|shit\\w*|damn\\w*|bullshit|bastard\\w*)\\b",RegexOption.IGNORE_CASE)
    private val suffering = Regex("\\b(?:killed|deaths?|deadly|fatal|displaced|victims?|survivors?|missing persons?)\\b",RegexOption.IGNORE_CASE)
    private val ridicule = Regex("\\b(?:idiots?|morons?|deserved|hilarious|stupid|laugh\\w*)\\b",RegexOption.IGNORE_CASE)

    fun accepts(answer:String, headline:String, summary:String, limit:Int, swear:Boolean):Boolean {
        val tokens=words.findAll(answer.lowercase()).map { it.value }.toList()
        if(tokens.size !in 10..limit || answer.length>320 || answer.any { it in "\n{}[]#\uFFFD" } || meta.containsMatchIn(answer)) return false
        if(!swear && profanity.containsMatchIn(answer)) return false
        if(suffering.containsMatchIn("$headline $summary") && (ridicule.containsMatchIn(answer) || profanity.containsMatchIn(answer))) return false
        val source=words.findAll("$headline $summary".lowercase()).map { it.value }.toList()
        val phrases=source.windowed(4).toSet()
        val ngrams=tokens.windowed(4)
        return ngrams.count { it in phrases } < ngrams.size * 0.6
    }
}
