package com.rickyy.voiceassistant;

import org.json.JSONObject;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CurrencyManager {

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private final DecimalFormat format =
            new DecimalFormat("0.00");

    private static final Map<String, String> CODES =
            new HashMap<>();

    static {
        CODES.put("dollar", "USD");
        CODES.put("dollars", "USD");
        CODES.put("usd", "USD");
        CODES.put("rupee", "INR");
        CODES.put("rupees", "INR");
        CODES.put("inr", "INR");
        CODES.put("euro", "EUR");
        CODES.put("euros", "EUR");
        CODES.put("eur", "EUR");
        CODES.put("pound", "GBP");
        CODES.put("pounds", "GBP");
        CODES.put("gbp", "GBP");
        CODES.put("yen", "JPY");
        CODES.put("jpy", "JPY");
        CODES.put("dirham", "AED");
        CODES.put("dirhams", "AED");
        CODES.put("aed", "AED");
    }

    public boolean isCurrencyCommand(String command) {
        if (command == null) return false;
        String input = command.toLowerCase(Locale.ROOT);

        return input.matches(".*\\d+.*")
                && (input.contains(" to ")
                || input.contains(" into "))
                && containsCurrency(input);
    }

    public void handleCommand(
            String command,
            OnlineResultCallback callback
    ) {
        ParsedCurrency parsed = parse(command);

        if (parsed == null) {
            callback.onError(
                    "Example: 100 dollars to rupees."
            );
            return;
        }

        executor.execute(() -> {
            try {
                String url =
                        "https://api.frankfurter.dev/v1/latest"
                                + "?base="
                                + URLEncoder.encode(
                                parsed.from,
                                StandardCharsets.UTF_8.name()
                        )
                                + "&symbols="
                                + URLEncoder.encode(
                                parsed.to,
                                StandardCharsets.UTF_8.name()
                        );

                JSONObject root =
                        new JSONObject(NetworkUtils.get(url));

                JSONObject rates =
                        root.getJSONObject("rates");

                double rate = rates.getDouble(parsed.to);
                double result = parsed.amount * rate;

                callback.onSuccess(
                        format.format(parsed.amount)
                                + " " + parsed.from
                                + " is approximately "
                                + format.format(result)
                                + " " + parsed.to + "."
                );

            } catch (Exception exception) {
                callback.onError(
                        "Currency conversion avvaledu. Internet check cheyyi."
                );
            }
        });
    }

    private ParsedCurrency parse(String command) {
        if (command == null) return null;

        Matcher matcher = Pattern.compile(
                "(?i)(\\d+(?:\\.\\d+)?)\\s+([a-z]+)"
                        + "\\s+(?:to|into)\\s+([a-z]+)"
        ).matcher(command.trim());

        if (!matcher.find()) return null;

        double amount =
                Double.parseDouble(matcher.group(1));

        String from = codeFor(matcher.group(2));
        String to = codeFor(matcher.group(3));

        if (from == null || to == null) return null;

        return new ParsedCurrency(amount, from, to);
    }

    private boolean containsCurrency(String input) {
        for (String key : CODES.keySet()) {
            if (input.contains(key)) return true;
        }
        return false;
    }

    private String codeFor(String value) {
        return CODES.get(
                value.toLowerCase(Locale.ROOT)
        );
    }

    public void release() {
        executor.shutdownNow();
    }

    private static final class ParsedCurrency {
        private final double amount;
        private final String from;
        private final String to;

        private ParsedCurrency(
                double amount,
                String from,
                String to
        ) {
            this.amount = amount;
            this.from = from;
            this.to = to;
        }
    }
}
