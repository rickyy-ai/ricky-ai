package com.rickyy.voiceassistant;

import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;

import java.io.StringReader;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class NewsManager {

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    public boolean isNewsCommand(String command) {
        if (command == null) return false;
        String input = command.toLowerCase(Locale.ROOT);

        return input.contains("latest news")
                || input.contains("news headlines")
                || input.equals("news")
                || input.endsWith(" news");
    }

    public void handleCommand(
            String command,
            OnlineResultCallback callback
    ) {
        String topic = extractTopic(command);

        executor.execute(() -> {
            try {
                String url;

                if (topic.isEmpty()
                        || topic.equals("latest")
                        || topic.equals("headlines")) {

                    url = "https://news.google.com/rss"
                            + "?hl=en-IN&gl=IN&ceid=IN:en";
                } else {
                    url = "https://news.google.com/rss/search?q="
                            + URLEncoder.encode(
                            topic,
                            StandardCharsets.UTF_8.name()
                    )
                            + "&hl=en-IN&gl=IN&ceid=IN:en";
                }

                String xml = NetworkUtils.get(url);
                List<String> titles = parseTitles(xml, 5);

                if (titles.isEmpty()) {
                    callback.onError(
                            "News headlines dorakaledu."
                    );
                    return;
                }

                StringBuilder answer =
                        new StringBuilder("Top headlines: ");

                for (int index = 0; index < titles.size(); index++) {
                    if (index > 0) answer.append(". ");
                    answer.append(index + 1)
                            .append(". ")
                            .append(cleanTitle(titles.get(index)));
                }

                callback.onSuccess(answer.toString());

            } catch (Exception exception) {
                callback.onError(
                        "News fetch avvaledu. Internet check cheyyi."
                );
            }
        });
    }

    private List<String> parseTitles(
            String xml,
            int maximum
    ) throws Exception {
        List<String> titles = new ArrayList<>();

        XmlPullParser parser = Xml.newPullParser();
        parser.setInput(new StringReader(xml));

        boolean insideItem = false;
        int eventType = parser.getEventType();

        while (eventType != XmlPullParser.END_DOCUMENT
                && titles.size() < maximum) {

            if (eventType == XmlPullParser.START_TAG) {
                String name = parser.getName();

                if ("item".equalsIgnoreCase(name)) {
                    insideItem = true;
                } else if (insideItem
                        && "title".equalsIgnoreCase(name)) {

                    String title = parser.nextText();

                    if (title != null
                            && !title.trim().isEmpty()) {

                        titles.add(title.trim());
                    }
                }

            } else if (eventType == XmlPullParser.END_TAG
                    && "item".equalsIgnoreCase(
                    parser.getName()
            )) {
                insideItem = false;
            }

            eventType = parser.next();
        }

        return titles;
    }

    private String extractTopic(String command) {
        if (command == null) return "";

        String value = command
                .toLowerCase(Locale.ROOT)
                .replace("latest", "")
                .replace("news headlines", "")
                .replace("headlines", "")
                .replace("news", "")
                .trim();

        return value;
    }

    private String cleanTitle(String title) {
        return title.replaceAll("\\s+-\\s+[^-]+$", "").trim();
    }

    public void release() {
        executor.shutdownNow();
    }
}
