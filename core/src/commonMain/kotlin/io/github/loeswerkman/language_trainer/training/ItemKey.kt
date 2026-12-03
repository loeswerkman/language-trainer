package io.github.loeswerkman.language_trainer.training

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

/**
 * Identifies one trainable item, such as a vocabulary word or (later) a grammar form, as `<section>:<id>`.
 * Every saved answer refers to its item by this key, and the statistics of an item are calculated from the answers
 * with its key. Keys are stored in the database: never change the format of an existing section.
 */
@Serializable
@JvmInline
value class ItemKey(val value: String) {

    /** The word id if this is the key of a vocabulary word, otherwise null. */
    val vocabularyWordId: Long?
        get() = value.removePrefix(VOCABULARY_PREFIX).takeIf { value.startsWith(VOCABULARY_PREFIX) }?.toLongOrNull()

    override fun toString(): String = value

    companion object {
        private const val VOCABULARY_PREFIX = "vocabulary:"

        fun vocabulary(wordId: Long) = ItemKey("$VOCABULARY_PREFIX$wordId")
    }
}
