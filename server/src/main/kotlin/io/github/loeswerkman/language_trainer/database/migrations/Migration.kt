package io.github.loeswerkman.language_trainer.database.migrations

import org.flywaydb.core.api.MigrationVersion
import org.flywaydb.core.api.migration.Context
import org.flywaydb.core.api.migration.JavaMigration
import java.sql.Connection

/**
 * Every schema change, oldest first. Flyway applies the ones a database doesn't have yet, in order, and records them
 * in its `flyway_schema_history` table.
 *
 * Rules:
 * - Never change or remove a migration once it has been released: databases that already applied it won't run it
 *   again. Add a new migration instead.
 * - Write plain SQL against the tables as they are at that point, never against the current Exposed table objects,
 *   which keep changing.
 */
val allMigrations: List<Migration> = listOf(
    V1InitialSchema,
    V2AnswersByItemKey,
)

/** A schema change. Written in Kotlin, not SQL files, so the list above is explicit and no classpath scanning is needed. */
abstract class Migration(version: Int, private val description: String) : JavaMigration {
    private val version = MigrationVersion.fromVersion(version.toString())

    override fun getVersion(): MigrationVersion = version
    override fun getDescription(): String = description
    override fun getChecksum(): Int? = null
    override fun canExecuteInTransaction(): Boolean = true

    override fun migrate(context: Context) = migrate(context.connection)

    protected abstract fun migrate(connection: Connection)
}

internal fun Connection.execute(vararg statements: String) = createStatement().use { statement ->
    statements.forEach { statement.execute(it.trimIndent()) }
}

internal fun Connection.columnsOf(table: String): Set<String> =
    createStatement().use { statement ->
        statement.executeQuery("PRAGMA table_info($table)").use { result ->
            buildSet { while (result.next()) add(result.getString("name")) }
        }
    }
