package com.rickyy.voiceassistant;

import java.text.DecimalFormat;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CalculatorManager {

    private final DecimalFormat decimalFormat =
            new DecimalFormat("0.########");

    public boolean isCalculatorCommand(String command) {
        if (command == null) {
            return false;
        }

        String input = normalize(command);

        return input.matches(".*\\d+.*")
                && (input.contains("plus")
                || input.contains("add")
                || input.contains("minus")
                || input.contains("subtract")
                || input.contains("multiply")
                || input.contains("multiplied")
                || input.contains("times")
                || input.contains("into")
                || input.contains("divide")
                || input.contains("divided")
                || input.contains("over")
                || input.contains("square root")
                || input.contains("sqrt")
                || input.contains("power")
                || input.contains("percent")
                || input.contains("mod")
                || input.contains("remainder")
                || input.matches(".*\\d+\\s*[+\\-*/x×÷]\\s*-?\\d+.*"));
    }

    public String calculate(String command) {
        if (command == null || command.trim().isEmpty()) {
            return "Please tell me a calculation.";
        }

        String input = normalize(command);

        try {
            Matcher rootMatcher = Pattern.compile(
                    "(?:square root of|square root|sqrt)\\s*(-?\\d+(?:\\.\\d+)?)"
            ).matcher(input);

            if (rootMatcher.find()) {
                double value = Double.parseDouble(rootMatcher.group(1));

                if (value < 0) {
                    return "Negative number ki square root support ledu.";
                }

                return "The answer is " + format(Math.sqrt(value));
            }

            Matcher percentageMatcher = Pattern.compile(
                    "(-?\\d+(?:\\.\\d+)?)\\s*(?:percent|percentage)\\s+of\\s+"
                            + "(-?\\d+(?:\\.\\d+)?)"
            ).matcher(input);

            if (percentageMatcher.find()) {
                double percentage =
                        Double.parseDouble(percentageMatcher.group(1));
                double value =
                        Double.parseDouble(percentageMatcher.group(2));

                return "The answer is "
                        + format((percentage / 100.0) * value);
            }

            Matcher powerMatcher = Pattern.compile(
                    "(-?\\d+(?:\\.\\d+)?)\\s*"
                            + "(?:power|raised to|to the power of)\\s*"
                            + "(-?\\d+(?:\\.\\d+)?)"
            ).matcher(input);

            if (powerMatcher.find()) {
                double first =
                        Double.parseDouble(powerMatcher.group(1));
                double second =
                        Double.parseDouble(powerMatcher.group(2));

                return "The answer is "
                        + format(Math.pow(first, second));
            }

            Matcher wordMatcher = Pattern.compile(
                    "(-?\\d+(?:\\.\\d+)?)\\s*"
                            + "(plus|add|added to|minus|subtract|subtracted from|"
                            + "multiply by|multiplied by|multiply|times|into|"
                            + "divide by|divided by|over|modulus|mod|remainder)\\s*"
                            + "(-?\\d+(?:\\.\\d+)?)"
            ).matcher(input);

            if (wordMatcher.find()) {
                double first = Double.parseDouble(wordMatcher.group(1));
                String operator = wordMatcher.group(2);
                double second = Double.parseDouble(wordMatcher.group(3));

                double result;

                switch (operator) {
                    case "plus":
                    case "add":
                    case "added to":
                        result = first + second;
                        break;

                    case "minus":
                    case "subtract":
                        result = first - second;
                        break;

                    case "subtracted from":
                        result = second - first;
                        break;

                    case "multiply by":
                    case "multiplied by":
                    case "multiply":
                    case "times":
                    case "into":
                        result = first * second;
                        break;

                    case "divide by":
                    case "divided by":
                    case "over":
                        if (second == 0) {
                            return "Zero tho divide cheyyalem.";
                        }
                        result = first / second;
                        break;

                    case "modulus":
                    case "mod":
                    case "remainder":
                        if (second == 0) {
                            return "Zero tho divide cheyyalem.";
                        }
                        result = first % second;
                        break;

                    default:
                        return "Calculation ardham kaaledu.";
                }

                return "The answer is " + format(result);
            }

            Matcher symbolMatcher = Pattern.compile(
                    "(-?\\d+(?:\\.\\d+)?)\\s*([+\\-*/x×÷])\\s*"
                            + "(-?\\d+(?:\\.\\d+)?)"
            ).matcher(input);

            if (symbolMatcher.find()) {
                double first = Double.parseDouble(symbolMatcher.group(1));
                String operator = symbolMatcher.group(2);
                double second = Double.parseDouble(symbolMatcher.group(3));

                double result;

                switch (operator) {
                    case "+":
                        result = first + second;
                        break;
                    case "-":
                        result = first - second;
                        break;
                    case "*":
                    case "x":
                    case "×":
                        result = first * second;
                        break;
                    case "/":
                    case "÷":
                        if (second == 0) {
                            return "Zero tho divide cheyyalem.";
                        }
                        result = first / second;
                        break;
                    default:
                        return "Calculation ardham kaaledu.";
                }

                return "The answer is " + format(result);
            }

            return "Calculation ardham kaaledu.";

        } catch (Exception exception) {
            return "Calculation complete cheyyalekapothunna.";
        }
    }

    private String normalize(String command) {
        return command
                .toLowerCase(Locale.ROOT)
                .replace("what is", "")
                .replace("calculate", "")
                .replace("calculator", "")
                .replace("equals", "")
                .replace("equal to", "")
                .replace("?", "")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private String format(double value) {
        if (Double.isInfinite(value) || Double.isNaN(value)) {
            return "undefined";
        }

        return decimalFormat.format(value);
    }
}
