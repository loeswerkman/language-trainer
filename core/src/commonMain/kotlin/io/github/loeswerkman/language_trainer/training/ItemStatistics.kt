package io.github.loeswerkman.language_trainer.training

import kotlinx.serialization.Serializable

/** How often an item was answered correctly, almost correctly and incorrectly, counted from the saved answers. */
@Serializable
data class ItemStatistics(
    val itemKey: ItemKey,
    /** How the item is named in lists, e.g. the English word. */
    val label: String,
    /** Its main answer or translation, e.g. the Russian word. */
    val answer: String,
    val correct: Int,
    val almostCorrect: Int,
    val incorrect: Int,
) {
    val score: Int get() = correct - incorrect

    companion object {
        /** Highest [score] first; ties are sorted alphabetically. */
        val byScore: Comparator<ItemStatistics> =
            compareByDescending<ItemStatistics> { it.score }.thenBy { it.label.lowercase() }
    }
}
