package com.rickyy.voiceassistant;

import org.json.JSONObject;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class KnowledgeManager {

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    public boolean isKnowledgeCommand(String command) {
        if (command == null) return false;
        String input = command.toLowerCase(Locale.ROOT);

        return input.startsWith("who is ")
                || input.startsWith("what is ")
                || input.startsWith("tell me about ");
    }

    public void handleCommand(
            String command,
            OnlineResultCallback callback
    ) {
        String topic = extractTopic(command);

        if (topic.isEmpty()) {
            callback.onError("Topic cheppu.");
            return;
        }

        executor.execute(() -> {
            try {
                String encoded = URLEncoder.encode(
                        topic,
                        StandardCharsets.UTF_8.name()
                ).replace("+", "%20");

                String url =
                        "https://en.wikipedia.org/api/rest_v1/page/summary/"
                                + encoded;

                JSONObject root =
                        new JSONObject(NetworkUtils.get(url));

                String extract =
                        root.optString("extract", "").trim();

                if (extract.isEmpty()) {
                    callback.onError(
                            topic + " information dorakaledu."
                    );
                    return;
                }

                if (extract.length() > 650) {
                    extract = extract.substring(0, 650)
                            .replaceAll("\\s+\\S*$", "")
                            + "...";
                }

                callback.onSuccess(extract);

            } catch (Exception exception) {
                callback.onError(
                        "Knowledge result dorakaledu. AI backend try chestundi."
                );
            }
        });
    }

    private String extractTopic(String command) {
        if (command == null) return "";

        return command
                .replaceFirst(
                        "(?i)^(?:who\\s+is|what\\s+is|tell\\s+me\\s+about)\\s+",
                        ""
                )
                .replace("?", "")
                .trim();
    }

    public void release() {
        executor.shutdownNow();
    }
}
