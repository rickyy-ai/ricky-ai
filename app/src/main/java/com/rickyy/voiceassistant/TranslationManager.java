package com.rickyy.voiceassistant;

import org.json.JSONObject;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TranslationManager {

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private static final Map<String, String> LANGUAGES =
            new HashMap<>();

    static {
        LANGUAGES.put("english", "en");
        LANGUAGES.put("telugu", "te");
        LANGUAGES.put("hindi", "hi");
        LANGUAGES.put("tamil", "ta");
        LANGUAGES.put("kannada", "kn");
        LANGUAGES.put("malayalam", "ml");
        LANGUAGES.put("spanish", "es");
        LANGUAGES.put("french", "fr");
        LANGUAGES.put("german", "de");
    }

    public boolean isTranslationCommand(String command) {
        if (command == null) return false;
        String input = command.toLowerCase(Locale.ROOT);

        return input.startsWith("translate ")
                || input.contains(" translate ");
    }

    public void handleCommand(
            String command,
            OnlineResultCallback callback
    ) {
        ParsedTranslation parsed = parse(command);

        if (parsed == null) {
            callback.onError(
                    "Example: translate hello to Telugu."
            );
            return;
        }

        executor.execute(() -> {
            try {
                String url =
                        "https://api.mymemory.translated.net/get"
                                + "?q="
                                + URLEncoder.encode(
                                parsed.text,
                                StandardCharsets.UTF_8.name()
                        )
                                + "&langpair="
                                + parsed.sourceLanguage
                                + "%7C"
                                + parsed.targetLanguage;

                JSONObject root =
                        new JSONObject(NetworkUtils.get(url));

                JSONObject responseData =
                        root.getJSONObject("responseData");

                String translated =
                        responseData.optString(
                                "translatedText",
                                ""
                        ).trim();

                if (translated.isEmpty()) {
                    callback.onError(
                            "Translation empty ga vachindi."
                    );
                    return;
                }

                callback.onSuccess(
                        "Translation is: " + translated
                );

            } catch (Exception exception) {
                callback.onError(
                        "Translation avvaledu. Internet check cheyyi."
                );
            }
        });
    }

    private ParsedTranslation parse(String command) {
        if (command == null) return null;

        Matcher matcher = Pattern.compile(
                "(?i)^translate\\s+(.+?)\\s+to\\s+([a-z]+)\\??$"
        ).matcher(command.trim());

        if (!matcher.matches()) return null;

        String text = matcher.group(1).trim();
        String targetName =
                matcher.group(2).toLowerCase(Locale.ROOT);
        String target = LANGUAGES.get(targetName);

        if (target == null || text.isEmpty()) return null;

        String source = detectSourceLanguage(text);

        return new ParsedTranslation(text, source, target);
    }

    private String detectSourceLanguage(String text) {
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);

            if (character >= '\u0C00'
                    && character <= '\u0C7F') {
                return "te";
            }

            if (character >= '\u0900'
                    && character <= '\u097F') {
                return "hi";
            }
        }

        return "en";
    }

    public void release() {
        executor.shutdownNow();
    }

    private static final class ParsedTranslation {
        private final String text;
        private final String sourceLanguage;
        private final String targetLanguage;

        private ParsedTranslation(
                String text,
                String sourceLanguage,
                String targetLanguage
        ) {
            this.text = text;
            this.sourceLanguage = sourceLanguage;
            this.targetLanguage = targetLanguage;
        }
    }
}
