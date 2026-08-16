package com.rickyy.voiceassistant;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

public class ReminderReceiver extends BroadcastReceiver {

    public static final String EXTRA_MESSAGE =
            "rickyy_reminder_message";

    private static final String CHANNEL_ID =
            "rickyy_reminders";

    @Override
    public void onReceive(Context context, Intent intent) {
        String message = intent == null
                ? null
                : intent.getStringExtra(EXTRA_MESSAGE);

        if (message == null || message.trim().isEmpty()) {
            message = "Rickyy AI reminder";
        }

        createChannel(context);

        Intent openIntent =
                new Intent(context, MainActivity.class);

        openIntent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP
        );

        PendingIntent contentIntent =
                PendingIntent.getActivity(
                        context,
                        0,
                        openIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT
                                | PendingIntent.FLAG_IMMUTABLE
                );

        NotificationCompat.Builder builder =
                new NotificationCompat.Builder(
                        context,
                        CHANNEL_ID
                )
                        .setSmallIcon(R.mipmap.ic_launcher)
                        .setContentTitle("Rickyy AI Reminder")
                        .setContentText(message)
                        .setStyle(
                                new NotificationCompat.BigTextStyle()
                                        .bigText(message)
                        )
                        .setPriority(
                                NotificationCompat.PRIORITY_HIGH
                        )
                        .setAutoCancel(true)
                        .setVibrate(
                                new long[]{0, 500, 250, 500}
                        )
                        .setContentIntent(contentIntent);

        try {
            NotificationManagerCompat.from(context)
                    .notify(
                            (int) (System.currentTimeMillis()
                                    & 0x7fffffff),
                            builder.build()
                    );
        } catch (SecurityException ignored) {
        }
    }

    private void createChannel(Context context) {
        if (Build.VERSION.SDK_INT
                < Build.VERSION_CODES.O) {

            return;
        }

        NotificationChannel channel =
                new NotificationChannel(
                        CHANNEL_ID,
                        "Rickyy AI Reminders",
                        NotificationManager.IMPORTANCE_HIGH
                );

        channel.setDescription(
                "Notifications for Rickyy AI reminders"
        );
        channel.enableVibration(true);

        NotificationManager manager =
                (NotificationManager) context.getSystemService(
                        Context.NOTIFICATION_SERVICE
                );

        if (manager != null) {
            manager.createNotificationChannel(channel);
        }
    }
}
