package io.github.loeswerkman.language_trainer.training

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ItemKeyTest {

    @Test
    fun vocabularyKeysContainTheWordId() {
        // The format is stored with every answer: changing it would detach the saved answers from their words.
        assertEquals("vocabulary:42", ItemKey.vocabulary(42).value)
        assertEquals(42L, ItemKey.vocabulary(42).vocabularyWordId)
        assertEquals("vocabulary", ItemKey.vocabulary(42).section)
    }

    @Test
    fun otherKeysHaveNoVocabularyWordId() {
        assertNull(ItemKey("grammar:verbs-present:читать:1sg").vocabularyWordId)
        assertNull(ItemKey("vocabulary:not-a-number").vocabularyWordId)
        assertNull(ItemKey("vocabularyx:1").vocabularyWordId)
    }
}
