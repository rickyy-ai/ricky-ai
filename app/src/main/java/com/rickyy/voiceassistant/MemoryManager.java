package com.rickyy.voiceassistant;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MemoryManager {

    private static final String PREFS = "rickyy_memory";
    private final SharedPreferences preferences;

    public MemoryManager(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public boolean isMemoryCommand(String command) {
        if (command == null) {
            return false;
        }

        String input = command.toLowerCase(Locale.ROOT);

        return input.startsWith("remember ")
                || input.startsWith("what is my ")
                || input.startsWith("what's my ")
                || input.startsWith("tell me my ")
                || input.startsWith("forget my ")
                || input.equals("show memory")
                || input.equals("show memories")
                || input.equals("clear memory");
    }

    public String handleCommand(String command) {
        String input = command == null
                ? ""
                : command.trim();

        String lower = input.toLowerCase(Locale.ROOT);

        if (lower.equals("clear memory")) {
            preferences.edit().clear().apply();
            return "Memory cleared.";
        }

        if (lower.equals("show memory")
                || lower.equals("show memories")) {

            return showAll();
        }

        Matcher rememberMatcher = Pattern.compile(
                "(?i)^remember\\s+(?:that\\s+)?(?:my\\s+)?"
                        + "(.+?)\\s+(?:is|equals)\\s+(.+)$"
        ).matcher(input);

        if (rememberMatcher.matches()) {
            String key = normalizeKey(rememberMatcher.group(1));
            String value = rememberMatcher.group(2).trim();

            if (key.isEmpty() || value.isEmpty()) {
                return "Memory save cheyyalekapoya.";
            }

            preferences.edit().putString(key, value).apply();

            return "Okay, I will remember your "
                    + key + " is " + value + ".";
        }

        Matcher askMatcher = Pattern.compile(
                "(?i)^(?:what\\s+is|what's|tell\\s+me)\\s+my\\s+(.+?)\\??$"
        ).matcher(input);

        if (askMatcher.matches()) {
            String key = normalizeKey(askMatcher.group(1));
            String value = preferences.getString(key, null);

            if (value == null) {
                return "Nee " + key + " naku gurthu ledu.";
            }

            return "Your " + key + " is " + value + ".";
        }

        Matcher forgetMatcher = Pattern.compile(
                "(?i)^forget\\s+(?:my\\s+)?(.+)$"
        ).matcher(input);

        if (forgetMatcher.matches()) {
            String key = normalizeKey(forgetMatcher.group(1));

            if (!preferences.contains(key)) {
                return "Aa memory already ledu.";
            }

            preferences.edit().remove(key).apply();
            return "Forgot your " + key + ".";
        }

        return "Example: remember my favourite colour is blue.";
    }

    private String showAll() {
        Map<String, ?> all = preferences.getAll();

        if (all.isEmpty()) {
            return "Saved memories emi levu.";
        }

        StringBuilder result =
                new StringBuilder("I remember: ");

        boolean first = true;

        for (Map.Entry<String, ?> entry : all.entrySet()) {
            if (!first) {
                result.append(". ");
            }

            result.append(entry.getKey())
                    .append(" is ")
                    .append(String.valueOf(entry.getValue()));

            first = false;
        }

        return result.toString();
    }

    private String normalizeKey(String value) {
        return value
                .toLowerCase(Locale.ROOT)
                .replace("?", "")
                .replaceAll("\\s+", " ")
                .trim();
    }
}
