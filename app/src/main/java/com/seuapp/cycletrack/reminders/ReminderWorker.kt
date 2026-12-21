package com.seuapp.cycletrack.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth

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

        // Achado L03 da auditoria (docs/reviews/2026-12-18-codex-full-audit.md): o trabalho
        // foi agendado para um UID específico; se outra conta estiver logada no aparelho
        // quando ele dispara (troca de conta sem logout explícito cancelar a tempo), não
        // notifica — evita mostrar a B um lembrete que pertence à sessão de A. Acesso direto
        // ao FirebaseAuth (não via Hilt) porque workers não-@HiltWorker não recebem injeção.
        val scheduledForUserId = inputData.getString(KEY_USER_ID)
        val currentUserId = FirebaseAuth.getInstance().currentUser?.uid
        if (scheduledForUserId != null && scheduledForUserId != currentUserId) {
            return Result.success()
        }

        val title = inputData.getString(KEY_TITLE) ?: applicationContext.getString(type.defaultTitleRes)
        val text = inputData.getString(KEY_TEXT) ?: applicationContext.getString(type.defaultTextRes)
        ReminderNotifier.show(applicationContext, type, title, text)
        return Result.success()
    }

    companion object {
        const val KEY_USER_ID = "user_id"
        const val KEY_TYPE = "type"
        const val KEY_TITLE = "title"
        const val KEY_TEXT = "text"
    }
}
