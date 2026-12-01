package com.jingjing.xinyu.worker

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.jingjing.xinyu.WujianApplication
import com.jingjing.xinyu.domain.time.QuietHours
import com.jingjing.xinyu.domain.chat.ChatTraceKind
import com.jingjing.xinyu.domain.chat.SenderKind
import com.jingjing.xinyu.widget.WujianWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.LocalDateTime

class AutonomousChatWorker(
    appContext: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(appContext, parameters) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? WujianApplication ?: return Result.failure()
        val settings = app.container.settingsRepository.settings.first()
        val now = LocalDateTime.now()
        val skip = when {
            !settings.proactiveChatEnabled || settings.companionMode == com.jingjing.xinyu.data.settings.CompanionMode.QUIET -> ChatTraceKind.DISABLED
            QuietHours.isQuiet(settings.quietHoursEnabled, now.toLocalTime(), settings.quietStart, settings.quietEnd) -> ChatTraceKind.QUIET_HOURS
            settings.proactiveWifiOnly && !isOnUnmeteredNetwork() -> ChatTraceKind.NETWORK
            settings.proactiveChargingOnly && !isCharging() -> ChatTraceKind.CHARGING
            else -> null
        }
        if (skip != null) {
            app.container.conversationOrchestrator.recordProactiveSkip(skip,
                app.container.repository.getAllConversations().filter { it.proactiveEnabled }.map { it.id })
            return Result.success()
        }
        return try {
            // The orchestrator isolates per-conversation failures and reschedules them itself.
            val generated = app.container.conversationOrchestrator.runDueAutonomous(now) { conversation ->
                val latest = app.container.repository.getConversationHistory(conversation.id)
                    .lastOrNull { it.senderKind == SenderKind.AGENT && !it.userParticipated && it.createdAt >= now }
                if (latest != null) {
                    ProactiveChatNotifier.notify(applicationContext, conversation, latest,
                        app.container.settingsRepository.settings.first())
                }
            }
            if (generated > 0) WujianWidgetProvider.requestUpdate(applicationContext)
            Result.success()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Result.retry()
        }
    }

    private fun isOnUnmeteredNetwork(): Boolean {
        val manager = applicationContext.getSystemService(ConnectivityManager::class.java) ?: return false
        val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private fun isCharging(): Boolean {
        val status = applicationContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: return false
        return status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    }
}
