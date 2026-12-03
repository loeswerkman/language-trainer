package io.github.loeswerkman.language_trainer.database.migrations

import java.sql.Connection

/**
 * Answers refer to any trainable item by an item key (`vocabulary:<word id>` for words) instead of only to words, and
 * the vocabulary-only `direction` becomes the general `variant` (how the item was asked).
 *
 * SQLite can't change columns in place, so the table is rebuilt. Answer ids are kept, and with them the AUTOINCREMENT
 * counter, so ids are still never reused.
 */
object V2AnswersByItemKey : Migration(2, "answers by item key") {
    override fun migrate(connection: Connection) {
        connection.execute(
            """
            CREATE TABLE answers_new (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                session_id BIGINT NOT NULL,
                item_key VARCHAR(255) NOT NULL,
                variant VARCHAR(50) NULL,
                answer TEXT NOT NULL,
                "result" VARCHAR(20) NOT NULL,
                answered_at BIGINT NOT NULL,
                CONSTRAINT fk_answers_session_id__id FOREIGN KEY (session_id) REFERENCES training_sessions(id)
                    ON DELETE RESTRICT ON UPDATE RESTRICT
            )
            """,
            """
            INSERT INTO answers_new (id, session_id, item_key, variant, answer, "result", answered_at)
            SELECT id, session_id, 'vocabulary:' || word_id, direction, answer, "result", answered_at FROM answers
            """,
            "DROP TABLE answers",
            "ALTER TABLE answers_new RENAME TO answers",
            "CREATE INDEX answers_session_id ON answers (session_id)",
            "CREATE INDEX answers_item_key ON answers (item_key)",
        )
    }
}
