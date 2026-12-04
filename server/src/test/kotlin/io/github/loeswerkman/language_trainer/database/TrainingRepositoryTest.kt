package io.github.loeswerkman.language_trainer.database

import io.github.loeswerkman.language_trainer.training.AnswerResult
import io.github.loeswerkman.language_trainer.training.AnswerSubmission
import io.github.loeswerkman.language_trainer.training.ItemKey
import io.github.loeswerkman.language_trainer.training.ItemStatistics
import io.github.loeswerkman.language_trainer.training.TrainingSections
import io.github.loeswerkman.language_trainer.vocabulary.TranslationDirection
import io.github.loeswerkman.language_trainer.vocabulary.TranslationDirection.FROM_ENGLISH
import io.github.loeswerkman.language_trainer.vocabulary.TranslationDirection.TO_ENGLISH
import io.github.loeswerkman.language_trainer.vocabulary.VocabularyEntry
import io.github.loeswerkman.language_trainer.vocabulary.VocabularyItem
import io.github.loeswerkman.language_trainer.vocabulary.VocabularySection
import io.github.loeswerkman.language_trainer.vocabulary.Word
import io.github.loeswerkman.language_trainer.vocabulary.WordCategory
import io.github.loeswerkman.language_trainer.vocabulary.card
import java.nio.file.Files
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalPathApi::class)
class TrainingRepositoryTest {

    private val tempDir = Files.createTempDirectory("training-repository-test")
    private val database = connectDatabase(tempDir.resolve("test.db"))
    private val words = WordRepository(database)
    private val section = VocabularySection(words)
    private val sections = TrainingSections(listOf(section))
    private val training = TrainingRepository(database, sections)

    private fun TrainingRepository.vocabulary(language: String) = section.items(language, resultsByLanguage(language))

    private fun answer(word: Word, direction: TranslationDirection, text: String) = word.card(direction).submission(text)

    @AfterTest
    fun cleanUp() {
        tempDir.deleteRecursively()
    }

    @Test
    fun evaluatesAndSavesAnswers() {
        words.sync("russian", listOf(entry("cat", "кошка")))
        val session = training.startSession("russian")
        val cat = words.findAll().single()

        assertEquals(AnswerResult.CORRECT, training.recordAnswer(session, answer(cat, TO_ENGLISH, "Cat")))
        assertEquals(AnswerResult.ALMOST_CORRECT, training.recordAnswer(session, answer(cat, FROM_ENGLISH, "кошко")))
        assertEquals(AnswerResult.INCORRECT, training.recordAnswer(session, answer(cat, TO_ENGLISH, "dog")))

        assertEquals(listOf(ItemStatistics(ItemKey.vocabulary(cat.id), "cat", "кошка", 1, 1, 1)), training.sessionStatistics(session.id))
    }

    @Test
    fun rejectsUnknownWordsAndWordsOfOtherLanguages() {
        words.sync("dutch", listOf(entry("cat", "kat")))
        val session = training.startSession("russian")

        assertNull(training.recordAnswer(session, answer(words.findAll().single(), TO_ENGLISH, "cat")))
        assertNull(training.recordAnswer(session, AnswerSubmission(ItemKey.vocabulary(999), "TO_ENGLISH", "cat")))
        assertEquals(emptyList(), training.sessionStatistics(session.id))
    }

    @Test
    fun rejectsUnknownVariantsAndSections() {
        words.sync("russian", listOf(entry("cat", "кошка")))
        val session = training.startSession("russian")
        val cat = ItemKey.vocabulary(words.findAll().single().id)

        assertNull(training.recordAnswer(session, AnswerSubmission(cat, "SIDEWAYS", "cat")))
        assertNull(training.recordAnswer(session, AnswerSubmission(cat, null, "cat")))
        assertNull(training.recordAnswer(session, AnswerSubmission(ItemKey("grammar:1"), null, "cat")))
        assertEquals(emptyList(), training.sessionStatistics(session.id))
    }

    @Test
    fun sessionStatisticsOnlyCountThatSession() {
        words.sync("russian", listOf(entry("cat", "кошка"), entry("dog", "собака")))
        val (cat, dog) = words.findAll()
        val first = training.startSession("russian")
        val second = training.startSession("russian")
        training.recordAnswer(first, answer(cat, TO_ENGLISH, "cat"))
        training.recordAnswer(second, answer(dog, TO_ENGLISH, "wrong"))

        assertEquals(listOf("cat"), training.sessionStatistics(first.id).map { it.label })
        assertEquals(listOf(ItemStatistics(ItemKey.vocabulary(dog.id), "dog", "собака", 0, 0, 1)), training.sessionStatistics(second.id))
    }

    @Test
    fun vocabularyCountsAllSessionsAndIncludesUnansweredWords() {
        var now = 1_000L
        val training = TrainingRepository(database, sections) { now }
        words.sync("russian", listOf(entry("cat", "кошка"), entry("dog", "собака"), entry("bird", "птица")))
        words.sync("dutch", listOf(entry("cat", "kat")))
        val (cat, dog) = words.findAll("russian")
        repeat(2) {
            val session = training.startSession("russian")
            training.recordAnswer(session, answer(cat, TO_ENGLISH, "cat"))
            training.recordAnswer(session, answer(dog, TO_ENGLISH, "wrong"))
            now += 1_000
        }

        val vocabulary = training.vocabulary("russian")

        assertEquals(listOf("cat", "dog", "bird"), vocabulary.map { it.word.word })
        assertEquals(VocabularyItem(cat, correct = 2, lastAnsweredAt = 2_000, correctStreak = 2), vocabulary[0])
        assertEquals(VocabularyItem(dog, incorrect = 2, lastAnsweredAt = 2_000), vocabulary[1])
        assertEquals(VocabularyItem(vocabulary[2].word), vocabulary[2])
    }

    @Test
    fun aWordIsLearnedAfterFiveCorrectAnswersInARowUntilAnIncorrectOne() {
        words.sync("russian", listOf(entry("cat", "кошка")))
        val cat = words.findAll().single()
        val session = training.startSession("russian")
        fun answer(text: String) = training.recordAnswer(session, answer(cat, TO_ENGLISH, text))
        fun item() = training.vocabulary("russian").single()

        answer("cat")
        answer("wrong")
        repeat(4) { answer("cat") }
        assertEquals(4, item().correctStreak)
        assertFalse(item().learned)

        answer("cat")
        assertTrue(item().learned)

        // Answers at the same moment keep the order in which they were given.
        answer("wrong")
        assertEquals(0, item().correctStreak)
        assertFalse(item().learned)
    }

    @Test
    fun keepsAnswersWhenWordsAreUpdated() {
        val cat = entry("cat", "кошка")
        words.sync("russian", listOf(cat))
        val session = training.startSession("russian")
        training.recordAnswer(session, answer(words.findAll().single(), TO_ENGLISH, "cat"))

        words.sync("russian", listOf(cat.copy(translationAlternatives = listOf("кот"))))

        assertEquals(1, training.vocabulary("russian").single().correct)
    }

    private fun entry(word: String, translation: String) = VocabularyEntry(
        word = word,
        translation = translation,
        category = WordCategory.NOUN,
        tags = emptyList(),
        complexity = 1,
        usefulness = 3,
    )
}
