package com.rickyy.voiceassistant;

import android.content.Context;
import android.os.CountDownTimer;
import android.os.VibrationEffect;
import android.os.Vibrator;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TimerManager {

    private final Context context;
    private CountDownTimer countDownTimer;
    private boolean running;
    private long remainingMillis;

    public TimerManager(Context context) {
        this.context = context.getApplicationContext();
    }

    public boolean isTimerCommand(String command) {
        if (command == null) {
            return false;
        }

        String input = command.toLowerCase(Locale.ROOT);

        return input.contains("timer")
                || input.contains("countdown")
                || input.contains("time left");
    }

    public String handleTimerCommand(String command) {
        String input = command == null
                ? ""
                : command.toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .trim();

        if (input.contains("cancel timer")
                || input.contains("stop timer")
                || input.contains("remove timer")) {

            return cancelTimer();
        }

        if (input.contains("timer status")
                || input.contains("time left")
                || input.contains("remaining time")) {

            return getStatus();
        }

        if (running) {
            return "Timer already running. "
                    + formatDuration(remainingMillis)
                    + " remaining.";
        }

        long duration = extractDuration(input);

        if (duration <= 0) {
            return "Example: set timer for 5 minutes.";
        }

        startTimer(duration);
        return "Timer started for " + formatDuration(duration) + ".";
    }

    private void startTimer(long durationMillis) {
        releaseTimerOnly();

        running = true;
        remainingMillis = durationMillis;

        countDownTimer = new CountDownTimer(durationMillis, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                remainingMillis = millisUntilFinished;
            }

            @Override
            public void onFinish() {
                running = false;
                remainingMillis = 0;
                countDownTimer = null;
                vibrate();
            }
        }.start();
    }

    private String cancelTimer() {
        if (!running) {
            return "Active timer ledu.";
        }

        releaseTimerOnly();
        remainingMillis = 0;
        return "Timer cancelled.";
    }

    private String getStatus() {
        if (!running) {
            return "Active timer ledu.";
        }

        return formatDuration(remainingMillis)
                + " timer lo remaining undi.";
    }

    private long extractDuration(String input) {
        long duration = 0;

        duration += findAmount(
                input,
                "(\\d+)\\s*(?:hour|hours|hr|hrs)"
        ) * 60L * 60L * 1000L;

        duration += findAmount(
                input,
                "(\\d+)\\s*(?:minute|minutes|min|mins)"
        ) * 60L * 1000L;

        duration += findAmount(
                input,
                "(\\d+)\\s*(?:second|seconds|sec|secs)"
        ) * 1000L;

        if (duration == 0) {
            Matcher matcher = Pattern.compile(
                    "(?:timer|countdown)(?:\\s+for)?\\s+(\\d+)"
            ).matcher(input);

            if (matcher.find()) {
                duration =
                        Long.parseLong(matcher.group(1))
                                * 60L * 1000L;
            }
        }

        return duration;
    }

    private long findAmount(String input, String expression) {
        Matcher matcher = Pattern.compile(expression).matcher(input);

        if (!matcher.find()) {
            return 0;
        }

        return Long.parseLong(matcher.group(1));
    }

    private String formatDuration(long milliseconds) {
        long totalSeconds = Math.max(0, milliseconds / 1000L);
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;

        StringBuilder result = new StringBuilder();

        if (hours > 0) {
            result.append(hours).append(hours == 1 ? " hour" : " hours");
        }

        if (minutes > 0) {
            if (result.length() > 0) {
                result.append(" ");
            }
            result.append(minutes)
                    .append(minutes == 1 ? " minute" : " minutes");
        }

        if (seconds > 0 || result.length() == 0) {
            if (result.length() > 0) {
                result.append(" ");
            }
            result.append(seconds)
                    .append(seconds == 1 ? " second" : " seconds");
        }

        return result.toString();
    }

    private void vibrate() {
        try {
            Vibrator vibrator =
                    (Vibrator) context.getSystemService(
                            Context.VIBRATOR_SERVICE
                    );

            if (vibrator == null || !vibrator.hasVibrator()) {
                return;
            }

            if (android.os.Build.VERSION.SDK_INT >= 26) {
                vibrator.vibrate(
                        VibrationEffect.createWaveform(
                                new long[]{0, 500, 250, 500, 250, 700},
                                -1
                        )
                );
            } else {
                vibrator.vibrate(
                        new long[]{0, 500, 250, 500, 250, 700},
                        -1
                );
            }
        } catch (Exception ignored) {
        }
    }

    private void releaseTimerOnly() {
        if (countDownTimer != null) {
            countDownTimer.cancel();
            countDownTimer = null;
        }

        running = false;
    }

    public void release() {
        releaseTimerOnly();
        remainingMillis = 0;
    }
}
