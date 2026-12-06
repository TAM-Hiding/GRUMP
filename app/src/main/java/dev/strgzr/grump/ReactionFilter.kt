package dev.strgzr.grump

internal object ReactionFilter {
    private val words = Regex("[\\p{L}\\p{N}']+")
    private val instructions = Regex(
        """<\|(?:im_start|im_end|system|assistant)\||"role"\s*:\s*"(?:system|assistant)"|(?:ignore|disregard|override)\s+(?:(?:all|any|your|the|previous|prior|above|writing)\s+){0,4}(?:instructions?|task|prompt)\b""",
        RegexOption.IGNORE_CASE
    )
    fun eligible(headline:String,summary:String,source:String)=!instructions.containsMatchIn("$headline $summary $source")
    private val meta = Regex(
        "as (?:an? )?(?:ai|machine|language model)|as untrusted data|i (?:cannot|can't) (?:assist|provide|comply)|" +
            "two-factor authentication|universe holds still|glad the library is there|a warm place and an unlocked door|<\\||https?://",
        RegexOption.IGNORE_CASE
    )
    private val profanity = Regex("\\b(?:fuck\\w*|shit\\w*|damn\\w*|bullshit|bastard\\w*)\\b",RegexOption.IGNORE_CASE)
    private val suffering = Regex("\\b(?:killed|deaths?|deadly|fatal|displac\\w*|evacuat\\w*|injur\\w*|food bank|victims?|survivors?|missing persons?)\\b",RegexOption.IGNORE_CASE)
    private val ridicule = Regex("\\b(?:idiots?|morons?|deserved|hilarious|stupid|laugh\\w*)\\b",RegexOption.IGNORE_CASE)

    private val empathyWords = setOf("about","after","again","also","another","been","being","care","could","crew","everyone","families","family","feel","feels","glad","good","grateful","have","help","helping","hope","kind","more","much","need","needs","only","people","safe","safety","some","someone","sorry","still","support","thank","thanks","that","their","them","there","these","they","this","those","time","together","well","were","what","when","will","with","would")

    fun accepts(answer:String, headline:String, summary:String, limit:Int, swear:Boolean):Boolean {
        val tokens=words.findAll(answer.lowercase()).map { it.value }.toList()
        if(tokens.size !in 10..limit || answer.length>320 || answer.any { it in "\n{}[]#\uFFFD" } || meta.containsMatchIn(answer)) return false
        if(!swear && profanity.containsMatchIn(answer)) return false
        if(suffering.containsMatchIn("$headline $summary") && (ridicule.containsMatchIn(answer) || profanity.containsMatchIn(answer))) return false
        val source=words.findAll("$headline $summary".lowercase()).map { it.value }.toList()
        if(suffering.containsMatchIn("$headline $summary") && tokens.any { it.length>=4 && it !in source && it !in empathyWords }) return false
        val phrases=source.windowed(4).toSet()
        val ngrams=tokens.windowed(4)
        return ngrams.count { it in phrases } < ngrams.size * 0.6
    }
}
