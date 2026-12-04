package io.github.loeswerkman.language_trainer.training

import kotlin.test.Test
import kotlin.test.assertEquals

class ItemStatisticsTest {

    @Test
    fun scoreIsCorrectMinusIncorrect() {
        assertEquals(1, stats("cat", correct = 3, almostCorrect = 5, incorrect = 2).score)
    }

    @Test
    fun sortsByScoreThenAlphabetically() {
        val sorted = listOf(
            stats("dog", correct = 1, incorrect = 3),
            stats("Bird", correct = 2, incorrect = 0),
            stats("ant", correct = 0, incorrect = 0),
            stats("cat", correct = 4, incorrect = 2),
        ).sortedWith(ItemStatistics.byScore)

        assertEquals(listOf("Bird", "cat", "ant", "dog"), sorted.map { it.label })
    }

    private fun stats(word: String, correct: Int = 0, almostCorrect: Int = 0, incorrect: Int = 0) =
        ItemStatistics(ItemKey("test:$word"), word, "", correct, almostCorrect, incorrect)
}
