package com.rickyy.voiceassistant;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class WeatherManager {

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    public boolean isWeatherCommand(String command) {
        if (command == null) return false;
        String input = command.toLowerCase(Locale.ROOT);

        return input.contains("weather")
                || input.contains("temperature")
                || input.contains("will it rain")
                || input.contains("rain today");
    }

    public void handleCommand(
            String command,
            OnlineResultCallback callback
    ) {
        String city = extractCity(command);

        executor.execute(() -> {
            try {
                String encoded = URLEncoder.encode(
                        city,
                        StandardCharsets.UTF_8.name()
                );

                String geoJson = NetworkUtils.get(
                        "https://geocoding-api.open-meteo.com/v1/search"
                                + "?name=" + encoded
                                + "&count=1&language=en&format=json"
                );

                JSONObject geoRoot = new JSONObject(geoJson);
                JSONArray results = geoRoot.optJSONArray("results");

                if (results == null || results.length() == 0) {
                    callback.onError(
                            city + " location dorakaledu."
                    );
                    return;
                }

                JSONObject location = results.getJSONObject(0);
                double latitude = location.getDouble("latitude");
                double longitude = location.getDouble("longitude");
                String resolvedName = location.optString("name", city);
                String country = location.optString("country", "");

                String weatherJson = NetworkUtils.get(
                        "https://api.open-meteo.com/v1/forecast"
                                + "?latitude=" + latitude
                                + "&longitude=" + longitude
                                + "&current=temperature_2m,"
                                + "relative_humidity_2m,"
                                + "apparent_temperature,"
                                + "precipitation,"
                                + "weather_code,"
                                + "wind_speed_10m"
                                + "&timezone=auto"
                );

                JSONObject root = new JSONObject(weatherJson);
                JSONObject current = root.getJSONObject("current");

                double temperature =
                        current.optDouble("temperature_2m");
                double feelsLike =
                        current.optDouble("apparent_temperature");
                int humidity =
                        current.optInt("relative_humidity_2m");
                double precipitation =
                        current.optDouble("precipitation");
                double wind =
                        current.optDouble("wind_speed_10m");
                int code =
                        current.optInt("weather_code");

                String place = country.isEmpty()
                        ? resolvedName
                        : resolvedName + ", " + country;

                String answer =
                        "Weather in " + place + ": "
                                + describeWeather(code)
                                + ". Temperature "
                                + round(temperature)
                                + " degrees Celsius, feels like "
                                + round(feelsLike)
                                + " degrees. Humidity "
                                + humidity
                                + " percent, wind speed "
                                + round(wind)
                                + " kilometers per hour, precipitation "
                                + round(precipitation)
                                + " millimeters.";

                callback.onSuccess(answer);

            } catch (Exception exception) {
                callback.onError(
                        "Weather fetch avvaledu. Internet check cheyyi."
                );
            }
        });
    }

    private String extractCity(String command) {
        if (command == null) return "Hyderabad";

        String input = command.trim();

        String[] markers = {
                "weather in ",
                "temperature in ",
                "weather at ",
                "weather for "
        };

        String lower = input.toLowerCase(Locale.ROOT);

        for (String marker : markers) {
            int index = lower.indexOf(marker);

            if (index >= 0) {
                String city = input
                        .substring(index + marker.length())
                        .replace("today", "")
                        .replace("?", "")
                        .trim();

                if (!city.isEmpty()) {
                    return city;
                }
            }
        }

        return "Hyderabad";
    }

    private String describeWeather(int code) {
        if (code == 0) return "clear sky";
        if (code == 1 || code == 2 || code == 3) return "partly cloudy";
        if (code == 45 || code == 48) return "foggy";
        if (code >= 51 && code <= 57) return "drizzle";
        if (code >= 61 && code <= 67) return "rain";
        if (code >= 71 && code <= 77) return "snow";
        if (code >= 80 && code <= 82) return "rain showers";
        if (code >= 85 && code <= 86) return "snow showers";
        if (code >= 95) return "thunderstorm";
        return "mixed weather";
    }

    private String round(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    public void release() {
        executor.shutdownNow();
    }
}
