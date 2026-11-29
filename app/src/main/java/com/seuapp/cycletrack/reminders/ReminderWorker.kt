package com.seuapp.cycletrack.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * Worker que exibe um lembrete. Recebe tipo/título/texto via inputData, portanto não
 * precisa de injeção de dependência (evita a configuração de HiltWorker).
 */
class ReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val type = ReminderType.fromKey(inputData.getString(KEY_TYPE)) ?: return Result.failure()
        val title = inputData.getString(KEY_TITLE) ?: applicationContext.getString(type.defaultTitleRes)
        val text = inputData.getString(KEY_TEXT) ?: applicationContext.getString(type.defaultTextRes)
        ReminderNotifier.show(applicationContext, type, title, text)
        return Result.success()
    }

    companion object {
        const val KEY_TYPE = "type"
        const val KEY_TITLE = "title"
        const val KEY_TEXT = "text"
    }
}
