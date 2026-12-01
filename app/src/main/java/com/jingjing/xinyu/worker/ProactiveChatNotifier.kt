package com.jingjing.xinyu.worker

import android.Manifest
import android.app.PendingIntent
import android.app.Notification
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.jingjing.xinyu.MainActivity
import com.jingjing.xinyu.R
import com.jingjing.xinyu.WujianApplication
import com.jingjing.xinyu.domain.chat.Conversation
import com.jingjing.xinyu.domain.chat.ConversationMessage
import com.jingjing.xinyu.domain.chat.SenderKind
import com.jingjing.xinyu.domain.time.QuietHours
import com.jingjing.xinyu.data.settings.AppSettings
import com.jingjing.xinyu.widget.WujianWidgetProvider
import java.time.LocalDateTime

object ProactiveChatNotifier {
    const val CONVERSATION_TARGET_PREFIX = "conversation:"

    fun notify(context: Context, conversation: Conversation, message: ConversationMessage, settings: AppSettings) {
        if (message.senderKind != SenderKind.AGENT || message.userParticipated || message.readAt != null) return
        if (QuietHours.isQuiet(settings.quietHoursEnabled, LocalDateTime.now().toLocalTime(), settings.quietStart, settings.quietEnd)) return
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        try {
            manager.notify("proactive-${conversation.id}", 0, buildNotification(context, conversation, message))
        } catch (_: SecurityException) {
            // Revoked notification permission must never discard or retry an already saved chat.
        }
    }

    internal fun buildNotification(context: Context, conversation: Conversation, message: ConversationMessage): Notification {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data = Uri.parse("wujian://conversation/${Uri.encode(conversation.id)}")
            putExtra(WujianWidgetProvider.EXTRA_LAUNCH_TARGET, CONVERSATION_TARGET_PREFIX + conversation.id)
        }
        val pending = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val publicVersion = NotificationCompat.Builder(context, WujianApplication.CARE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(context.getString(R.string.proactive_notification_private))
            .build()
        return NotificationCompat.Builder(context, WujianApplication.CARE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(conversation.title)
            .setContentText(message.text.take(180))
            .setContentIntent(pending)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()
    }
}
