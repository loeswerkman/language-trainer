package io.github.loeswerkman.language_trainer.vocabulary

import io.github.loeswerkman.language_trainer.data.VocabularyClient
import io.github.loeswerkman.language_trainer.trainer.TrainingDefinition

/** Vocabulary training: every word is asked from the foreign language into English. */
fun vocabularyTraining(client: VocabularyClient) = TrainingDefinition<VocabularyItem>(
    itemsName = "words",
    fetchItems = client::fetchVocabulary,
    store = { language -> VocabularyQueries.trainingStore(language) },
    card = { it.word.card(TranslationDirection.TO_ENGLISH) },
    emptyMessage = { language -> "No words found. Add some to vocabulary/$language.yaml." },
    labelColumn = "Word",
    answerColumn = "Translation",
)
