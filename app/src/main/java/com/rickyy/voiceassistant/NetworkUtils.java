package com.rickyy.voiceassistant;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class NetworkUtils {

    private NetworkUtils() {
    }

    public static String get(String urlText) throws Exception {
        HttpURLConnection connection = null;

        try {
            URL url = new URL(urlText);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(12000);
            connection.setReadTimeout(15000);
            connection.setRequestProperty(
                    "User-Agent",
                    "RickyyAI/1.0 Android"
            );
            connection.setRequestProperty(
                    "Accept",
                    "application/json, application/xml, text/xml, */*"
            );

            int code = connection.getResponseCode();
            InputStream stream = code >= 200 && code < 300
                    ? connection.getInputStream()
                    : connection.getErrorStream();

            String body = readAll(stream);

            if (code < 200 || code >= 300) {
                throw new IllegalStateException(
                        "HTTP " + code + ": " + body
                );
            }

            return body;

        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static String readAll(InputStream stream) throws Exception {
        if (stream == null) {
            return "";
        }

        StringBuilder result = new StringBuilder();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(
                        stream,
                        StandardCharsets.UTF_8
                )
        )) {
            String line;

            while ((line = reader.readLine()) != null) {
                result.append(line);
            }
        }

        return result.toString();
    }
}
