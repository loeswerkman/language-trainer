package io.github.loeswerkman.language_trainer.database

import io.github.loeswerkman.language_trainer.database.migrations.Migration
import io.github.loeswerkman.language_trainer.database.migrations.allMigrations
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.v1.jdbc.Database
import org.slf4j.LoggerFactory
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.io.path.absolute
import kotlin.io.path.copyTo
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.fileSize

private val log = LoggerFactory.getLogger("io.github.loeswerkman.language_trainer.database.DatabaseFactory")

/**
 * Connects to the SQLite database file, creating it if needed, after bringing its schema up to date with [migrations].
 * An existing database is copied to `<file>.before-v<version>` before pending migrations are applied, because it holds
 * training results that can't be rebuilt from the YAML.
 */
fun connectDatabase(file: Path, migrations: List<Migration> = allMigrations): Database {
    val path = file.absolute()
    path.parent?.createDirectories()
    val url = "jdbc:sqlite:$path"

    val flyway = Flyway.configure()
        .dataSource(url, "", "")
        .javaMigrations(*migrations.toTypedArray())
        // Databases from before migrations have tables but no history. Baseline them below V1, which only adds what
        // they miss, so they get every migration like a new database does.
        .baselineOnMigrate(true)
        .baselineVersion("0")
        .load()
    val pending = flyway.info().pending()
    if (pending.isNotEmpty() && path.exists() && path.fileSize() > 0) {
        val backup = path.resolveSibling("${path.fileName}.before-v${pending.last().version}")
        path.copyTo(backup, StandardCopyOption.REPLACE_EXISTING)
        log.info("Backed up the database to {} before applying {} migration(s)", backup, pending.size)
    }
    flyway.migrate()

    return Database.connect(url, driver = "org.sqlite.JDBC")
}
