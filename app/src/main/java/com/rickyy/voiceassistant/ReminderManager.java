package com.rickyy.voiceassistant;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.Calendar;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ReminderManager {

    private final Context context;
    private final AlarmManager alarmManager;

    public ReminderManager(Context context) {
        this.context = context.getApplicationContext();
        alarmManager = (AlarmManager) this.context
                .getSystemService(Context.ALARM_SERVICE);
    }

    public boolean isReminderCommand(String command) {
        if (command == null) {
            return false;
        }

        String input = command.toLowerCase(Locale.ROOT);

        return input.startsWith("remind me")
                || input.startsWith("set reminder")
                || input.startsWith("create reminder");
    }

    public String handleCommand(String command) {
        ReminderData data = parse(command);

        if (data == null) {
            return "Example: remind me in 10 minutes to call Rakesh.";
        }

        if (schedule(data)) {
            return "Reminder set for "
                    + formatDelay(data.triggerAtMillis)
                    + ": "
                    + data.message;
        }

        return "Reminder set avvaledu.";
    }

    private boolean schedule(ReminderData data) {
        if (alarmManager == null) {
            return false;
        }

        try {
            Intent intent =
                    new Intent(context, ReminderReceiver.class);

            intent.putExtra(
                    ReminderReceiver.EXTRA_MESSAGE,
                    data.message
            );

            int requestCode =
                    (int) (System.currentTimeMillis()
                            & 0x7fffffff);

            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT
                            | PendingIntent.FLAG_IMMUTABLE
            );

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    && alarmManager.canScheduleExactAlarms()) {

                alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        data.triggerAtMillis,
                        pendingIntent
                );

            } else if (Build.VERSION.SDK_INT
                    >= Build.VERSION_CODES.M) {

                alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        data.triggerAtMillis,
                        pendingIntent
                );

            } else {
                alarmManager.set(
                        AlarmManager.RTC_WAKEUP,
                        data.triggerAtMillis,
                        pendingIntent
                );
            }

            return true;

        } catch (Exception exception) {
            return false;
        }
    }

    private ReminderData parse(String command) {
        if (command == null) {
            return null;
        }

        String input = command
                .trim()
                .replaceAll("\\s+", " ");

        Matcher relativeMatcher = Pattern.compile(
                "(?i)^(?:remind\\s+me|set\\s+reminder|create\\s+reminder)"
                        + "\\s+in\\s+(\\d+)\\s*"
                        + "(second|seconds|minute|minutes|hour|hours)"
                        + "\\s+(?:to\\s+)?(.+)$"
        ).matcher(input);

        if (relativeMatcher.matches()) {
            long amount =
                    Long.parseLong(relativeMatcher.group(1));
            String unit =
                    relativeMatcher.group(2)
                            .toLowerCase(Locale.ROOT);
            String message =
                    relativeMatcher.group(3).trim();

            long multiplier;

            if (unit.startsWith("second")) {
                multiplier = 1000L;
            } else if (unit.startsWith("minute")) {
                multiplier = 60L * 1000L;
            } else {
                multiplier = 60L * 60L * 1000L;
            }

            return new ReminderData(
                    System.currentTimeMillis()
                            + amount * multiplier,
                    message
            );
        }

        Matcher timeMatcher = Pattern.compile(
                "(?i)^(?:remind\\s+me|set\\s+reminder|create\\s+reminder)"
                        + "\\s+(?:tomorrow\\s+)?at\\s+"
                        + "(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?"
                        + "\\s+(?:to\\s+)?(.+)$"
        ).matcher(input);

        if (!timeMatcher.matches()) {
            return null;
        }

        int hour = Integer.parseInt(timeMatcher.group(1));
        int minute = timeMatcher.group(2) == null
                ? 0
                : Integer.parseInt(timeMatcher.group(2));
        String amPm = timeMatcher.group(3);
        String message = timeMatcher.group(4).trim();

        if (minute > 59) {
            return null;
        }

        if (amPm != null) {
            if (hour < 1 || hour > 12) {
                return null;
            }

            if ("pm".equalsIgnoreCase(amPm)
                    && hour != 12) {

                hour += 12;
            }

            if ("am".equalsIgnoreCase(amPm)
                    && hour == 12) {

                hour = 0;
            }
        } else if (hour < 0 || hour > 23) {
            return null;
        }

        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, hour);
        calendar.set(Calendar.MINUTE, minute);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);

        boolean tomorrow =
                input.toLowerCase(Locale.ROOT)
                        .contains("tomorrow");

        if (tomorrow
                || calendar.getTimeInMillis()
                <= System.currentTimeMillis()) {

            calendar.add(Calendar.DAY_OF_YEAR, 1);
        }

        return new ReminderData(
                calendar.getTimeInMillis(),
                message
        );
    }

    private String formatDelay(long triggerAt) {
        long difference =
                Math.max(0, triggerAt - System.currentTimeMillis());

        long totalMinutes =
                Math.max(1, difference / 60000L);

        if (totalMinutes < 60) {
            return totalMinutes
                    + (totalMinutes == 1
                    ? " minute"
                    : " minutes");
        }

        long hours = totalMinutes / 60L;
        long minutes = totalMinutes % 60L;

        if (minutes == 0) {
            return hours
                    + (hours == 1
                    ? " hour"
                    : " hours");
        }

        return hours + " hours "
                + minutes + " minutes";
    }

    private static final class ReminderData {
        private final long triggerAtMillis;
        private final String message;

        private ReminderData(
                long triggerAtMillis,
                String message
        ) {
            this.triggerAtMillis = triggerAtMillis;
            this.message = message;
        }
    }
}
