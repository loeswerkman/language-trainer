package io.github.loeswerkman.language_trainer.training

/**
 * One question in training: what is shown, and which answers are accepted. Every section (vocabulary, later grammar)
 * turns its items into cards, so the training screens and the server only deal with cards.
 *
 * The client and the server build the same card for an item and [variant], so the server can evaluate the answer
 * again and the saved result doesn't depend on the client.
 */
data class Card(
    val itemKey: ItemKey,
    /** How the item is asked, e.g. the translation direction of a word; saved with the answer. Null if only one way. */
    val variant: String?,
    val prompt: String,
    /** Describes what to type, e.g. "English translation". */
    val answerLabel: String,
    /** The accepted answers, with the main answer first. */
    val acceptedAnswers: List<String>,
    /** Extra explanation shown after answering. */
    val notes: String? = null,
) {
    init {
        require(acceptedAnswers.isNotEmpty()) { "A card needs at least one accepted answer" }
    }

    /** Identifies the card within a round: the same item can be asked in several variants. */
    val id: Pair<ItemKey, String?> get() = itemKey to variant

    fun evaluate(answer: String): AnswerResult = evaluateAnswer(answer, acceptedAnswers)

    fun submission(answer: String) = AnswerSubmission(itemKey, variant, answer)
}
