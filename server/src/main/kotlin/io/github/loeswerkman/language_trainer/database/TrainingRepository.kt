package io.github.loeswerkman.language_trainer.database

import io.github.loeswerkman.language_trainer.training.AnswerSubmission
import io.github.loeswerkman.language_trainer.training.ItemKey
import io.github.loeswerkman.language_trainer.training.TrainingSession
import io.github.loeswerkman.language_trainer.vocabulary.AnswerResult
import io.github.loeswerkman.language_trainer.vocabulary.VocabularyItem
import io.github.loeswerkman.language_trainer.vocabulary.WordStatistics
import io.github.loeswerkman.language_trainer.vocabulary.correctStreak
import io.github.loeswerkman.language_trainer.vocabulary.evaluateAnswer
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/** Saves training sessions and their answers, and calculates per-item statistics from the saved answers. */
class TrainingRepository(
    private val database: Database,
    private val words: WordRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    fun startSession(language: String): TrainingSession = transaction(database) {
        val id = TrainingSessionsTable.insert {
            it[TrainingSessionsTable.language] = language
            it[startedAt] = clock()
        }[TrainingSessionsTable.id]
        TrainingSession(id, language)
    }

    fun findSession(id: Long): TrainingSession? = transaction(database) {
        TrainingSessionsTable.selectAll()
            .where { TrainingSessionsTable.id eq id }
            .singleOrNull()
            ?.let { TrainingSession(it[TrainingSessionsTable.id], it[TrainingSessionsTable.language]) }
    }

    /** Evaluates and saves the answer. Returns null if the word doesn't exist in the session's language. */
    fun recordAnswer(session: TrainingSession, submission: AnswerSubmission): AnswerResult? {
        val word = words.findById(submission.wordId)?.takeIf { it.language == session.language } ?: return null
        val result = evaluateAnswer(submission.answer, word, submission.direction)
        transaction(database) {
            AnswersTable.insert {
                it[sessionId] = session.id
                it[itemKey] = ItemKey.vocabulary(word.id).value
                it[variant] = submission.direction.name
                it[answer] = submission.answer
                it[AnswersTable.result] = result
                it[answeredAt] = clock()
            }
        }
        return result
    }

    /** Statistics for the words answered in one session. */
    fun sessionStatistics(sessionId: Long): List<WordStatistics> {
        val results = resultsByItem { AnswersTable.sessionId eq sessionId }
        val wordsById = words.findByIds(results.keys.mapNotNull { it.vocabularyWordId }).associateBy { it.id }
        return results.mapNotNull { (key, item) ->
            val word = key.vocabularyWordId?.let(wordsById::get) ?: return@mapNotNull null
            WordStatistics(word.id, word.word, word.translation, item.correct, item.almostCorrect, item.incorrect)
        }.sortedWith(WordStatistics.byScore)
    }

    /**
     * Every word of [language] with its results over all sessions, including words that were never answered, and how
     * many times in a row it was answered correctly most recently (which decides whether it is learned).
     */
    fun vocabulary(language: String): List<VocabularyItem> {
        val results = resultsByItem { TrainingSessionsTable.language eq language }
        return words.findAll(language).map { word ->
            val item = results[ItemKey.vocabulary(word.id)] ?: return@map VocabularyItem(word)
            VocabularyItem(
                word = word,
                correct = item.correct,
                almostCorrect = item.almostCorrect,
                incorrect = item.incorrect,
                lastAnsweredAt = item.lastAnsweredAt,
                correctStreak = item.correctStreak,
            )
        }
    }

    /** The results of every item answered in the sessions matching [where], whatever kind of item it is. */
    private fun resultsByItem(where: () -> Op<Boolean>): Map<ItemKey, ItemResults> = transaction(database) {
        AnswersTable.join(TrainingSessionsTable, JoinType.INNER, AnswersTable.sessionId, TrainingSessionsTable.id)
            .select(AnswersTable.itemKey, AnswersTable.result, AnswersTable.answeredAt)
            .where(where)
            // Answers at the same moment keep the order in which they were given.
            .orderBy(AnswersTable.answeredAt to SortOrder.ASC, AnswersTable.id to SortOrder.ASC)
            .groupBy({ ItemKey(it[AnswersTable.itemKey]) }, { it[AnswersTable.result] to it[AnswersTable.answeredAt] })
            .mapValues { (_, answers) -> ItemResults.of(answers) }
    }

    private data class ItemResults(
        val correct: Int,
        val almostCorrect: Int,
        val incorrect: Int,
        val lastAnsweredAt: Long,
        val correctStreak: Int,
    ) {
        companion object {
            /** [answers] are the results with when they were given, oldest first, and never empty. */
            fun of(answers: List<Pair<AnswerResult, Long>>): ItemResults {
                val results = answers.map { it.first }
                return ItemResults(
                    correct = results.count { it == AnswerResult.CORRECT },
                    almostCorrect = results.count { it == AnswerResult.ALMOST_CORRECT },
                    incorrect = results.count { it == AnswerResult.INCORRECT },
                    lastAnsweredAt = answers.last().second,
                    correctStreak = correctStreak(results),
                )
            }
        }
    }
}
