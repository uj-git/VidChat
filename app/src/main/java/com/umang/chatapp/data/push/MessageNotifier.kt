package com.umang.chatapp.data.push

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.umang.chatapp.MainActivity
import com.umang.chatapp.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Shows a chat push while the app is in the foreground (in the background the system shows the
 * push's own notification part on the messages channel). Same extras either way, so a tap lands in
 * the same place: that sender's chat.
 */
@Singleton
class MessageNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun show(senderPhoneNumber: String, title: String?, body: String?) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED && android.os.Build.VERSION.SDK_INT >= 33
        ) return

        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(PushIntents.KEY_TYPE, PushIntents.TYPE_CHAT)
            .putExtra(PushIntents.KEY_SENDER, senderPhoneNumber)
        val contentIntent = PendingIntent.getActivity(
            context, senderPhoneNumber.hashCode(), open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, NotificationChannels.MESSAGES)
            .setSmallIcon(R.drawable.chaticon)
            .setContentTitle(title ?: senderPhoneNumber)
            .setContentText(body ?: "New message")
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
        // One notification per sender, replaced as more arrive.
        NotificationManagerCompat.from(context).notify(senderPhoneNumber.hashCode(), notification)
    }

    fun clear(senderPhoneNumber: String) {
        NotificationManagerCompat.from(context).cancel(senderPhoneNumber.hashCode())
    }
}
