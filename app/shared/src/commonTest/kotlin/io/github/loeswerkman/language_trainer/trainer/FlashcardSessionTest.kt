package io.github.loeswerkman.language_trainer.trainer

import io.github.loeswerkman.language_trainer.training.AnswerResult
import io.github.loeswerkman.language_trainer.training.Card
import io.github.loeswerkman.language_trainer.training.ItemKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FlashcardSessionTest {

    private val cat = card("cat", "кошка")
    private val dog = card("dog", "собака")
    private val bird = card("bird", "птица")
    private val cards = listOf(cat, dog)

    @Test
    fun countsCorrectAnswersInTheGivenOrder() {
        val first = FlashcardSession.start(cards).submit("cat")
        assertEquals(AnswerResult.CORRECT, first.lastResult)

        val second = first.next().submit("cat")
        assertEquals(dog, second.currentCard)
        assertEquals(AnswerResult.INCORRECT, second.lastResult)
        assertEquals(1, second.correctCount)
        assertTrue(second.isRoundFinished)
    }

    @Test
    fun cannotSkipAnswerTwiceOrGoPastTheEnd() {
        val session = FlashcardSession.start(cards)
        assertFailsWith<IllegalStateException> { session.next() }
        val answered = session.submit("cat")
        assertFailsWith<IllegalStateException> { answered.submit("cat") }
        assertFailsWith<IllegalStateException> { answered.next().submit("dog").next() }
    }

    @Test
    fun replacesTheUpcomingCardsButKeepsAnsweredOnes() {
        val session = FlashcardSession.start(listOf(cat, dog, bird)).submit("cat").next()

        val changed = session.withRemaining(listOf(bird, cat))!!

        assertEquals(1, changed.position)
        assertEquals(bird, changed.currentCard)
        assertEquals(2, changed.size)
        assertEquals(1, changed.correctCount)
    }

    @Test
    fun keepsTheAnsweredCurrentCardAndItsFeedback() {
        val session = FlashcardSession.start(listOf(cat, dog)).submit("cat")

        val changed = session.withRemaining(listOf(bird))!!

        assertEquals(cat, changed.currentCard)
        assertEquals(AnswerResult.CORRECT, changed.lastResult)
        assertEquals(bird, changed.next().currentCard)

        val finished = session.withRemaining(listOf(cat))!!
        assertTrue(finished.isRoundFinished)
    }

    @Test
    fun returnsNullWhenNoUnansweredCardIsLeft() {
        val session = FlashcardSession.start(listOf(cat, dog)).submit("cat").next()
        assertNull(session.withRemaining(listOf(cat)))
        assertFalse(session.withRemaining(listOf(dog))!!.isAnswered)
    }

    @Test
    fun theSameItemAskedAnotherWayIsAnotherCard() {
        val catFromEnglish = cat.copy(variant = "FROM_ENGLISH", prompt = "cat", acceptedAnswers = listOf("кошка"))
        val session = FlashcardSession.start(listOf(cat, dog)).submit("cat")

        val changed = session.withRemaining(listOf(cat, catFromEnglish))!!

        assertEquals(catFromEnglish, changed.next().currentCard)
    }

    private fun card(answer: String, prompt: String) = Card(
        itemKey = ItemKey("test:$answer"),
        variant = "TO_ENGLISH",
        prompt = prompt,
        answerLabel = "English translation",
        acceptedAnswers = listOf(answer),
    )
}
