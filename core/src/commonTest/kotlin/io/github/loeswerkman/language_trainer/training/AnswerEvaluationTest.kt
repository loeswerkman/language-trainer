package io.github.loeswerkman.language_trainer.training

import kotlin.test.Test
import kotlin.test.assertEquals

class AnswerEvaluationTest {

    private val cat = listOf("cat", "kitty")

    @Test
    fun anyAcceptedAnswerIsCorrect() {
        assertEquals(AnswerResult.CORRECT, evaluateAnswer("cat", cat))
        assertEquals(AnswerResult.CORRECT, evaluateAnswer("kitty", cat))
    }

    @Test
    fun caseAndWhitespaceAreIgnored() {
        assertEquals(AnswerResult.CORRECT, evaluateAnswer("  Cat ", cat))
        assertEquals(AnswerResult.CORRECT, evaluateAnswer(" KITTY ", cat))
    }

    @Test
    fun oneTypoIsAlmostCorrect() {
        assertEquals(AnswerResult.ALMOST_CORRECT, evaluateAnswer("cut", cat))
        assertEquals(AnswerResult.ALMOST_CORRECT, evaluateAnswer("kity", cat))
        assertEquals(AnswerResult.ALMOST_CORRECT, evaluateAnswer("кошко", listOf("кошка")))
    }

    @Test
    fun moreThanOneTypoIsIncorrect() {
        assertEquals(AnswerResult.INCORRECT, evaluateAnswer("dog", cat))
    }

    @Test
    fun emptyAnswerIsIncorrect() {
        assertEquals(AnswerResult.INCORRECT, evaluateAnswer("   ", cat))
    }

    @Test
    fun levenshteinDistanceCountsEdits() {
        assertEquals(0, levenshteinDistance("kitten", "kitten"))
        assertEquals(3, levenshteinDistance("kitten", "sitting"))
        assertEquals(4, levenshteinDistance("", "test"))
    }
}
