package io.github.loeswerkman.language_trainer.database.migrations

import java.sql.Connection

/**
 * The schema as it was before migrations were introduced, when tables were created by Exposed's `SchemaUtils.create`.
 * Databases from that time already have (most of) it, so every statement only adds what is missing.
 */
object V1InitialSchema : Migration(1, "initial schema") {
    override fun migrate(connection: Connection) {
        connection.execute(
            """
            CREATE TABLE IF NOT EXISTS words (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                "language" VARCHAR(50) NOT NULL,
                word VARCHAR(255) NOT NULL,
                "translation" VARCHAR(255) NOT NULL,
                category VARCHAR(20) NOT NULL,
                word_alternatives TEXT DEFAULT '[]' NOT NULL,
                alternatives TEXT NOT NULL,
                tags TEXT NOT NULL,
                complexity INT NOT NULL,
                usefulness INT NOT NULL,
                notes TEXT NULL,
                CONSTRAINT chk_words_signed_integer_complexity CHECK (complexity BETWEEN -2147483648 AND 2147483647),
                CONSTRAINT chk_words_signed_integer_usefulness CHECK (usefulness BETWEEN -2147483648 AND 2147483647)
            )
            """,
            """CREATE UNIQUE INDEX IF NOT EXISTS words_language_word_category ON words ("language", word, category)""",
            """
            CREATE TABLE IF NOT EXISTS training_sessions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                "language" VARCHAR(50) NOT NULL,
                started_at BIGINT NOT NULL
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS answers (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                session_id BIGINT NOT NULL,
                word_id BIGINT NOT NULL,
                direction VARCHAR(20) NOT NULL,
                answer TEXT NOT NULL,
                "result" VARCHAR(20) NOT NULL,
                answered_at BIGINT NOT NULL,
                CONSTRAINT fk_answers_session_id__id FOREIGN KEY (session_id) REFERENCES training_sessions(id)
                    ON DELETE RESTRICT ON UPDATE RESTRICT
            )
            """,
            "CREATE INDEX IF NOT EXISTS answers_session_id ON answers (session_id)",
            "CREATE INDEX IF NOT EXISTS answers_word_id ON answers (word_id)",
        )
        // The very first databases were created before English alternatives existed.
        if ("word_alternatives" !in connection.columnsOf("words")) {
            connection.execute("ALTER TABLE words ADD COLUMN word_alternatives TEXT NOT NULL DEFAULT '[]'")
        }
    }
}
