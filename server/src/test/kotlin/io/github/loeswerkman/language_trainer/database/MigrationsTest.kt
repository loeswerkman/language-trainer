package io.github.loeswerkman.language_trainer.database

import io.github.loeswerkman.language_trainer.database.migrations.V1InitialSchema
import io.github.loeswerkman.language_trainer.training.AnswerSubmission
import io.github.loeswerkman.language_trainer.training.ItemKey
import io.github.loeswerkman.language_trainer.training.TrainingSections
import io.github.loeswerkman.language_trainer.vocabulary.TranslationDirection.TO_ENGLISH
import io.github.loeswerkman.language_trainer.vocabulary.VocabularySection
import java.nio.file.Files
import java.sql.DriverManager
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively
import kotlin.io.path.exists
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

@OptIn(ExperimentalPathApi::class)
class MigrationsTest {

    private val tempDir = Files.createTempDirectory("migrations-test")
    private val file = tempDir.resolve("test.db")

    @AfterTest
    fun cleanUp() {
        tempDir.deleteRecursively()
    }

    @Test
    fun exposedTablesMatchTheMigratedSchema() {
        val database = connectDatabase(file)

        val differences = transaction(database) {
            SchemaUtils.statementsRequiredToActualizeScheme(WordsTable, TrainingSessionsTable, AnswersTable)
        }

        assertEquals(emptyList(), differences)
        assertFalse(tempDir.resolve("test.db.before-v2").exists(), "A new database needs no backup")
    }

    @Test
    fun keepsAnswersOfDatabasesFromBeforeMigrations() {
        // A database as created by Exposed before migrations existed, with English alternatives added later by hand.
        sql(
            """CREATE TABLE words (id INTEGER PRIMARY KEY AUTOINCREMENT, "language" VARCHAR(50) NOT NULL,
               word VARCHAR(255) NOT NULL, "translation" VARCHAR(255) NOT NULL, category VARCHAR(20) NOT NULL,
               alternatives TEXT NOT NULL, tags TEXT NOT NULL, complexity INT NOT NULL, usefulness INT NOT NULL,
               notes TEXT NULL)""",
            """CREATE TABLE training_sessions (id INTEGER PRIMARY KEY AUTOINCREMENT, "language" VARCHAR(50) NOT NULL,
               started_at BIGINT NOT NULL)""",
            """CREATE TABLE answers (id INTEGER PRIMARY KEY AUTOINCREMENT, session_id BIGINT NOT NULL,
               word_id BIGINT NOT NULL, direction VARCHAR(20) NOT NULL, answer TEXT NOT NULL,
               "result" VARCHAR(20) NOT NULL, answered_at BIGINT NOT NULL)""",
            """INSERT INTO words (id, "language", word, "translation", category, alternatives, tags, complexity, usefulness)
               VALUES (7, 'russian', 'cat', 'кошка', 'NOUN', '[]', '[]', 1, 3)""",
            """INSERT INTO training_sessions (id, "language", started_at) VALUES (1, 'russian', 100)""",
            """INSERT INTO answers (id, session_id, word_id, direction, answer, "result", answered_at) VALUES
               (1, 1, 7, 'TO_ENGLISH', 'cat', 'CORRECT', 100),
               (5, 1, 7, 'FROM_ENGLISH', 'кошко', 'ALMOST_CORRECT', 200)""",
        )

        val database = connectDatabase(file)
        val words = WordRepository(database)
        val section = VocabularySection(words)
        val training = TrainingRepository(database, TrainingSections(listOf(section)))

        val cat = section.items("russian", training.resultsByLanguage("russian")).single()
        assertEquals(listOf(), cat.word.wordAlternatives)
        assertEquals(Triple(1, 1, 0), Triple(cat.correct, cat.almostCorrect, cat.incorrect))
        assertEquals(200L, cat.lastAnsweredAt)
        assertEquals(
            listOf("1|vocabulary:7|TO_ENGLISH", "5|vocabulary:7|FROM_ENGLISH"),
            query("SELECT id || '|' || item_key || '|' || variant FROM answers ORDER BY id"),
        )

        // New answers continue after the highest existing id, so ids are never reused.
        training.recordAnswer(training.findSession(1)!!, AnswerSubmission(ItemKey.vocabulary(7), TO_ENGLISH.name, "cat"))
        assertEquals(listOf("6"), query("SELECT MAX(id) FROM answers"))
        assertTrue(tempDir.resolve("test.db.before-v2").exists(), "The old database is backed up first")
    }

    @Test
    fun migratesEachDatabaseOnlyOnce() {
        connectDatabase(file, listOf(V1InitialSchema))
        sql("""INSERT INTO training_sessions ("language", started_at) VALUES ('russian', 100)""")

        connectDatabase(file)
        connectDatabase(file)

        assertEquals(listOf("1", "2"), query("SELECT version FROM flyway_schema_history ORDER BY installed_rank"))
        assertEquals(listOf("1"), query("SELECT COUNT(*) FROM training_sessions"))
    }

    private fun sql(vararg statements: String) = DriverManager.getConnection("jdbc:sqlite:$file").use { connection ->
        connection.createStatement().use { statement -> statements.forEach(statement::execute) }
    }

    private fun query(sql: String): List<String> = DriverManager.getConnection("jdbc:sqlite:$file").use { connection ->
        connection.createStatement().use { statement ->
            statement.executeQuery(sql).use { result -> buildList { while (result.next()) add(result.getString(1)) } }
        }
    }
}
