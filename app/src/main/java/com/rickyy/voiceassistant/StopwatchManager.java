package com.rickyy.voiceassistant;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.Locale;

public class StopwatchManager {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean running;
    private long startedAt;
    private long storedElapsed;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (running) {
                handler.postDelayed(this, 1000L);
            }
        }
    };

    public boolean isStopwatchCommand(String command) {
        return command != null
                && command.toLowerCase(Locale.ROOT)
                .contains("stopwatch");
    }

    public String handleStopwatchCommand(String command) {
        String input = command == null
                ? ""
                : command.toLowerCase(Locale.ROOT);

        if (input.contains("reset")
                || input.contains("clear")) {

            return reset();
        }

        if (input.contains("stop")
                || input.contains("pause")) {

            return stop();
        }

        if (input.contains("status")
                || input.contains("elapsed")
                || input.contains("how long")
                || input.contains("time")) {

            return status();
        }

        if (input.contains("start")
                || input.contains("resume")
                || input.trim().equals("stopwatch")) {

            return start();
        }

        return "Start, stop, reset or stopwatch status ani cheppu.";
    }

    private String start() {
        if (running) {
            return "Stopwatch already running.";
        }

        startedAt = SystemClock.elapsedRealtime();
        running = true;
        handler.removeCallbacks(ticker);
        handler.post(ticker);

        return storedElapsed > 0
                ? "Stopwatch resumed."
                : "Stopwatch started.";
    }

    private String stop() {
        if (!running) {
            if (storedElapsed > 0) {
                return "Stopwatch already stopped at "
                        + format(storedElapsed) + ".";
            }
            return "Stopwatch running lo ledu.";
        }

        storedElapsed = elapsed();
        running = false;
        handler.removeCallbacks(ticker);

        return "Stopwatch stopped at "
                + format(storedElapsed) + ".";
    }

    private String reset() {
        running = false;
        startedAt = 0;
        storedElapsed = 0;
        handler.removeCallbacks(ticker);

        return "Stopwatch reset.";
    }

    private String status() {
        long value = elapsed();

        if (!running && value == 0) {
            return "Stopwatch start cheyyaledu.";
        }

        return running
                ? "Elapsed time " + format(value) + "."
                : "Stopwatch stopped at " + format(value) + ".";
    }

    private long elapsed() {
        if (!running) {
            return storedElapsed;
        }

        return storedElapsed
                + SystemClock.elapsedRealtime()
                - startedAt;
    }

    private String format(long milliseconds) {
        long totalSeconds = Math.max(0, milliseconds / 1000L);
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;

        if (hours > 0) {
            return hours + " hours "
                    + minutes + " minutes "
                    + seconds + " seconds";
        }

        if (minutes > 0) {
            return minutes + " minutes "
                    + seconds + " seconds";
        }

        return seconds + " seconds";
    }

    public void release() {
        running = false;
        handler.removeCallbacks(ticker);
    }
}
