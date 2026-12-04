package io.github.loeswerkman.language_trainer.vocabulary

import io.github.loeswerkman.language_trainer.database.ItemResults
import io.github.loeswerkman.language_trainer.database.WordRepository
import io.github.loeswerkman.language_trainer.training.Card
import io.github.loeswerkman.language_trainer.training.ItemDescription
import io.github.loeswerkman.language_trainer.training.ItemKey
import io.github.loeswerkman.language_trainer.training.TrainingSection

/** Vocabulary as a training section: every word is an item, asked in either translation direction. */
class VocabularySection(private val words: WordRepository) : TrainingSection {
    override val name = "vocabulary"

    override fun card(language: String, key: ItemKey, variant: String?): Card? {
        val direction = TranslationDirection.entries.find { it.name == variant } ?: return null
        val word = key.vocabularyWordId?.let(words::findById)?.takeIf { it.language == language } ?: return null
        return word.card(direction)
    }

    override fun describe(keys: Collection<ItemKey>): Map<ItemKey, ItemDescription> =
        words.findByIds(keys.mapNotNull { it.vocabularyWordId })
            .associate { ItemKey.vocabulary(it.id) to ItemDescription(it.word, it.translation) }

    /** Every word of [language] with its [results], including words that were never answered. */
    fun items(language: String, results: Map<ItemKey, ItemResults>): List<VocabularyItem> =
        words.findAll(language).map { word ->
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
