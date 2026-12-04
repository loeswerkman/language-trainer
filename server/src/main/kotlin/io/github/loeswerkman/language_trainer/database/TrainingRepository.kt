package io.github.loeswerkman.language_trainer.database

import io.github.loeswerkman.language_trainer.training.AnswerResult
import io.github.loeswerkman.language_trainer.training.AnswerSubmission
import io.github.loeswerkman.language_trainer.training.ItemKey
import io.github.loeswerkman.language_trainer.training.ItemStatistics
import io.github.loeswerkman.language_trainer.training.TrainingSections
import io.github.loeswerkman.language_trainer.training.TrainingSession
import io.github.loeswerkman.language_trainer.training.correctStreak
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/**
 * Saves training sessions and their answers, and calculates per-item results from the saved answers. Works for the
 * items of every section: [sections] evaluate answers and describe their items.
 */
class TrainingRepository(
    private val database: Database,
    private val sections: TrainingSections,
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

    /**
     * Evaluates and saves the answer. Returns null if the item doesn't exist in the session's language, or can't be
     * asked as the submitted variant.
     */
    fun recordAnswer(session: TrainingSession, submission: AnswerSubmission): AnswerResult? {
        val card = sections.of(submission.itemKey)?.card(session.language, submission.itemKey, submission.variant)
            ?: return null
        val result = card.evaluate(submission.answer)
        transaction(database) {
            AnswersTable.insert {
                it[sessionId] = session.id
                it[itemKey] = card.itemKey.value
                it[variant] = card.variant
                it[answer] = submission.answer
                it[AnswersTable.result] = result
                it[answeredAt] = clock()
            }
        }
        return result
    }

    /** Statistics for the items answered in one session that still exist. */
    fun sessionStatistics(sessionId: Long): List<ItemStatistics> {
        val results = resultsByItem { AnswersTable.sessionId eq sessionId }
        val descriptions = results.keys
            .groupBy { sections.of(it) }
            .flatMap { (section, keys) -> section?.describe(keys)?.entries.orEmpty() }
            .associate { it.key to it.value }
        return results.mapNotNull { (key, item) ->
            val description = descriptions[key] ?: return@mapNotNull null
            ItemStatistics(key, description.label, description.answer, item.correct, item.almostCorrect, item.incorrect)
        }.sortedWith(ItemStatistics.byScore)
    }

    /** The results over all sessions in [language] of every item answered there, whatever kind of item it is. */
    fun resultsByLanguage(language: String): Map<ItemKey, ItemResults> =
        resultsByItem { TrainingSessionsTable.language eq language }

    private fun resultsByItem(where: () -> Op<Boolean>): Map<ItemKey, ItemResults> = transaction(database) {
        AnswersTable.join(TrainingSessionsTable, JoinType.INNER, AnswersTable.sessionId, TrainingSessionsTable.id)
            .select(AnswersTable.itemKey, AnswersTable.result, AnswersTable.answeredAt)
            .where(where)
            // Answers at the same moment keep the order in which they were given.
            .orderBy(AnswersTable.answeredAt to SortOrder.ASC, AnswersTable.id to SortOrder.ASC)
            .groupBy({ ItemKey(it[AnswersTable.itemKey]) }, { it[AnswersTable.result] to it[AnswersTable.answeredAt] })
            .mapValues { (_, answers) -> ItemResults.of(answers) }
    }
}

/** How an item was answered over a set of sessions. */
data class ItemResults(
    val correct: Int,
    val almostCorrect: Int,
    val incorrect: Int,
    /** Epoch milliseconds of the most recent answer. */
    val lastAnsweredAt: Long,
    /** Correct answers in a row up to the most recent answer, see `correctStreak`. */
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
