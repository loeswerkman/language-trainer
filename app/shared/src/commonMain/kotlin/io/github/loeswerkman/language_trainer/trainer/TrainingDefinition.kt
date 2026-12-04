package io.github.loeswerkman.language_trainer.trainer

import io.github.loeswerkman.language_trainer.storage.ListQueryStore
import io.github.loeswerkman.language_trainer.training.AnswerSubmission
import io.github.loeswerkman.language_trainer.training.Card
import io.github.loeswerkman.language_trainer.training.ItemStatistics
import io.github.loeswerkman.language_trainer.training.RecordedAnswer
import io.github.loeswerkman.language_trainer.training.TrainingSession

/** The server calls training needs; the same for every section. */
interface TrainingApi {
    suspend fun startSession(language: String): TrainingSession
    suspend fun submitAnswer(sessionId: Long, submission: AnswerSubmission): RecordedAnswer
    suspend fun fetchSessionResults(sessionId: Long): List<ItemStatistics>
}

/**
 * What training needs to know about one section, such as vocabulary, whose items are of type [T]. The training
 * controller and screens are the same for every section.
 */
class TrainingDefinition<T>(
    /** What the items are called in texts, e.g. "words". */
    val itemsName: String,
    /** Every item of a language, with its latest statistics. */
    val fetchItems: suspend (language: String) -> List<T>,
    /** Keeps the filter and sort of training per language. */
    val store: (language: String) -> ListQueryStore<T>,
    /** The card that asks an item. */
    val card: (T) -> Card,
    /** Shown when a language has no items at all. */
    val emptyMessage: (language: String) -> String,
    /** Column headers of an item's label and answer in the session results. */
    val labelColumn: String,
    val answerColumn: String,
)
