package io.github.loeswerkman.language_trainer.vocabulary

import io.github.loeswerkman.language_trainer.training.Card
import io.github.loeswerkman.language_trainer.training.ItemKey

/** Which side of a [Word] is shown, and which side the user has to type. Saved as the variant of an answer. */
enum class TranslationDirection {
    /** Show the foreign word, answer in English. */
    TO_ENGLISH,

    /** Show the English word, answer in the foreign language. */
    FROM_ENGLISH,
}

/** The card that asks this word in [direction]. */
fun Word.card(direction: TranslationDirection): Card = when (direction) {
    TranslationDirection.TO_ENGLISH -> Card(
        itemKey = ItemKey.vocabulary(id),
        variant = direction.name,
        prompt = translation,
        answerLabel = "English translation",
        acceptedAnswers = listOf(word) + wordAlternatives,
        notes = notes,
    )
    TranslationDirection.FROM_ENGLISH -> Card(
        itemKey = ItemKey.vocabulary(id),
        variant = direction.name,
        prompt = word,
        answerLabel = "Translation",
        acceptedAnswers = listOf(translation) + translationAlternatives,
        notes = notes,
    )
}
