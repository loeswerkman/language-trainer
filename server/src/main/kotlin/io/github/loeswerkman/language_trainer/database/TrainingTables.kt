package io.github.loeswerkman.language_trainer.database

import io.github.loeswerkman.language_trainer.vocabulary.AnswerResult
import org.jetbrains.exposed.v1.core.Table

// The schema is created and changed by the migrations in `database/migrations`; these objects only describe it for
// queries. Keep them in step with the migrations (MigrationsTest checks this).

object TrainingSessionsTable : Table("training_sessions") {
    val id = long("id").autoIncrement()
    val language = varchar("language", 50)
    val startedAt = long("started_at")

    override val primaryKey = PrimaryKey(id)
}

/** Every answer ever given. The per-item counts are calculated from these rows, never stored. */
object AnswersTable : Table("answers") {
    val id = long("id").autoIncrement()
    val sessionId = long("session_id").references(TrainingSessionsTable.id).index()

    /**
     * The answered item, see `ItemKey`. No foreign key: answers are kept when a word is removed from the YAML, so the
     * history isn't lost. Word IDs are never reused (AUTOINCREMENT), so such answers simply stop showing up.
     */
    val itemKey = varchar("item_key", 255).index()

    /** How the item was asked, e.g. the translation direction of a word. Null for items asked in only one way. */
    val variant = varchar("variant", 50).nullable()
    val answer = text("answer")
    val result = enumerationByName<AnswerResult>("result", 20)
    val answeredAt = long("answered_at")

    override val primaryKey = PrimaryKey(id)
}
