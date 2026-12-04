package io.github.loeswerkman.language_trainer.training

/**
 * A part of the app whose items can be trained, such as vocabulary. The server uses it to evaluate answers to the
 * section's cards and to describe its items in results. Every item key of the section starts with `<name>:`.
 */
interface TrainingSection {
    val name: String

    /** The card for [key] asked as [variant] in [language], or null if the item or variant doesn't exist there. */
    fun card(language: String, key: ItemKey, variant: String?): Card?

    /** The label and main answer of each of [keys] that still exists. */
    fun describe(keys: Collection<ItemKey>): Map<ItemKey, ItemDescription>
}

data class ItemDescription(val label: String, val answer: String)

/** The sections by name, to find the section an item key belongs to. */
class TrainingSections(sections: List<TrainingSection>) {
    private val byName = sections.associateBy { it.name }

    init {
        require(byName.size == sections.size) { "Section names must be unique" }
    }

    fun of(key: ItemKey): TrainingSection? = byName[key.section]
}
