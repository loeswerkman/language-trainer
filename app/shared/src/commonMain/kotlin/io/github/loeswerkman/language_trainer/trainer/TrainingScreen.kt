package io.github.loeswerkman.language_trainer.trainer

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import io.github.loeswerkman.language_trainer.components.ErrorMessage
import io.github.loeswerkman.language_trainer.components.Link
import io.github.loeswerkman.language_trainer.components.Loadable
import io.github.loeswerkman.language_trainer.components.query.QueryDialogs
import io.github.loeswerkman.language_trainer.components.query.QueryToolbar
import io.github.loeswerkman.language_trainer.navigation.languageDisplayName
import io.github.loeswerkman.language_trainer.training.TrainingSession

private data class TrainingData<T>(val items: List<T>, val session: TrainingSession)

/** Trains the items of the section of [definition] in [language], one session at a time. */
@Composable
fun <T> ColumnScope.TrainingScreen(api: TrainingApi, definition: TrainingDefinition<T>, language: String) {
    var sessionNumber by remember(language) { mutableStateOf(0) }
    Text("Currently training: ${languageDisplayName(language)}", style = MaterialTheme.typography.headlineMedium)
    Loadable(
        key = language to sessionNumber,
        load = { TrainingData(definition.fetchItems(language), api.startSession(language)) },
    ) { (items, session) ->
        if (items.isEmpty()) ErrorMessage(definition.emptyMessage(language))
        else TrainingSessionScreen(api, definition, items, session, onStartNewSession = { sessionNumber++ })
    }
}

/** Shows a [TrainingController]: the training query, the current card, and the results once finished. */
@Composable
private fun <T> ColumnScope.TrainingSessionScreen(
    api: TrainingApi,
    definition: TrainingDefinition<T>,
    items: List<T>,
    session: TrainingSession,
    onStartNewSession: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val controller = remember(session) { TrainingController(api, definition, session, items, scope) }
    var isFinished by remember(session) { mutableStateOf(false) }

    if (isFinished) {
        Loadable(
            key = session.id,
            // Wait for answers that are still being saved, so they are included in the results.
            load = {
                controller.awaitPendingSaves()
                api.fetchSessionResults(session.id)
            },
        ) { results -> SessionResults(results, definition.labelColumn, definition.answerColumn, onStartNewSession) }
        return
    }

    QueryToolbar(
        controller.query,
        summary = "Training ${controller.matchCount} of ${controller.items.size} ${definition.itemsName}",
    )
    val round = controller.visibleRound
    when {
        round != null -> FlashcardScreen(round, onSubmit = controller::submit, onNext = controller::next)
        controller.isReloading -> CircularProgressIndicator()
        else -> ErrorMessage("No ${definition.itemsName} match the filter. Change it to keep training.")
    }
    controller.error?.let { ErrorMessage(it) }
    if (controller.answeredCount > 0) {
        Link("Finish session", onClick = { isFinished = true }, style = MaterialTheme.typography.bodyLarge)
    }
    QueryDialogs(controller.query, controller.items)
}
