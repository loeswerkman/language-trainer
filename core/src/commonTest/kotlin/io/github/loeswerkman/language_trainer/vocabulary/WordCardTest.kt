package io.github.loeswerkman.language_trainer.vocabulary

import io.github.loeswerkman.language_trainer.training.AnswerResult
import io.github.loeswerkman.language_trainer.training.AnswerSubmission
import io.github.loeswerkman.language_trainer.training.ItemKey
import io.github.loeswerkman.language_trainer.vocabulary.TranslationDirection.FROM_ENGLISH
import io.github.loeswerkman.language_trainer.vocabulary.TranslationDirection.TO_ENGLISH
import kotlin.test.Test
import kotlin.test.assertEquals

class WordCardTest {

    private val cat = Word(
        id = 1,
        language = "russian",
        word = "cat",
        translation = "кошка",
        translationAlternatives = listOf("кот"),
        category = WordCategory.NOUN,
        tags = emptyList(),
        complexity = 1,
        usefulness = 4,
        notes = "Кот is a male cat.",
    )

    @Test
    fun toEnglishShowsTranslationAndExpectsEnglishWord() {
        val card = cat.card(TO_ENGLISH)

        assertEquals("кошка", card.prompt)
        assertEquals(AnswerResult.CORRECT, card.evaluate("cat"))
        assertEquals(AnswerResult.INCORRECT, card.evaluate("кошка"))
    }

    @Test
    fun fromEnglishShowsEnglishWordAndExpectsTranslation() {
        val card = cat.card(FROM_ENGLISH)

        assertEquals("cat", card.prompt)
        assertEquals(AnswerResult.CORRECT, card.evaluate("кошка"))
    }

    @Test
    fun alternativesAreAcceptedOnlyInTheirAnswerLanguage() {
        assertEquals(listOf("кошка", "кот"), cat.card(FROM_ENGLISH).acceptedAnswers)
        assertEquals(AnswerResult.CORRECT, cat.card(FROM_ENGLISH).evaluate("кот"))
        assertEquals(AnswerResult.INCORRECT, cat.card(TO_ENGLISH).evaluate("кот"))

        val big = cat.copy(word = "big", wordAlternatives = listOf("large"), translation = "большой")
        assertEquals(listOf("big", "large"), big.card(TO_ENGLISH).acceptedAnswers)
        assertEquals(AnswerResult.CORRECT, big.card(TO_ENGLISH).evaluate(" LARGE "))
        assertEquals(AnswerResult.INCORRECT, big.card(FROM_ENGLISH).evaluate("large"))
    }

    @Test
    fun answersAreSavedForTheWordWithTheDirectionAsVariant() {
        val card = cat.card(TO_ENGLISH)

        assertEquals(cat.notes, card.notes)
        assertEquals(AnswerSubmission(ItemKey.vocabulary(1), "TO_ENGLISH", "cat"), card.submission("cat"))
        assertEquals(TO_ENGLISH, TranslationDirection.valueOf(card.variant!!))
    }
}
