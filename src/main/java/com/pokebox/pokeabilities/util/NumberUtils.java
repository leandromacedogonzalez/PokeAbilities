package com.pokebox.pokeabilities.util;

import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class NumberUtils {

    private static final ThreadLocal<DecimalFormat> DECIMAL_FORMAT = ThreadLocal.withInitial(() -> new DecimalFormat("#.#"));
    private static final ThreadLocal<NumberFormat> NUMBER_FORMAT = ThreadLocal.withInitial(() -> NumberFormat.getInstance(Locale.US));
    private static final Pattern TIME_PATTERN = Pattern.compile("(\\d+)([smhd])");

    private NumberUtils() {
    }

    public static String formatTime(long seconds) {
        if (seconds < 0) return "0s";

        long totalSeconds = seconds;

        long days = totalSeconds / 86400;
        totalSeconds %= 86400;

        long hours = totalSeconds / 3600;
        totalSeconds %= 3600;

        long minutes = totalSeconds / 60;
        totalSeconds %= 60;

        StringBuilder sb = new StringBuilder();

        if (days > 0) {
            sb.append(days).append("d ");
        }
        if (hours > 0) {
            sb.append(hours).append("h ");
        }
        if (minutes > 0) {
            sb.append(minutes).append("m ");
        }
        if (totalSeconds > 0 || sb.length() == 0) {
            sb.append(totalSeconds).append("s");
        }

        return sb.toString().trim();
    }

    public static String formatNumber(int number) {
        return NUMBER_FORMAT.get().format(number);
    }

    public static String formatNumber(long number) {
        return NUMBER_FORMAT.get().format(number);
    }

    public static String formatDecimal(double number) {
        return DECIMAL_FORMAT.get().format(number);
    }

    public static boolean isInteger(String s) {
        if (s == null || s.isEmpty()) return false;
        try {
            Integer.parseInt(s.trim());
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public static boolean isDouble(String s) {
        if (s == null || s.isEmpty()) return false;
        try {
            Double.parseDouble(s.trim());
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public static long clamp(long value, long min, long max) {
        return Math.max(min, Math.min(max, value));
    }

    public static int parseTime(String input) {
        if (input == null || input.isEmpty()) return 0;

        input = input.trim().toLowerCase();

        try {
            return Integer.parseInt(input);
        } catch (NumberFormatException ignored) {
        }

        Matcher matcher = TIME_PATTERN.matcher(input);
        int totalSeconds = 0;

        while (matcher.find()) {
            int value;
            try {
                value = Integer.parseInt(matcher.group(1));
            } catch (NumberFormatException e) {
                continue;
            }

            String unit = matcher.group(2);
            switch (unit) {
                case "s" -> totalSeconds += value;
                case "m" -> totalSeconds += value * 60;
                case "h" -> totalSeconds += value * 3600;
                case "d" -> totalSeconds += value * 86400;
            }
        }

        return totalSeconds;
    }

    public static int parseInt(String s, int defaultValue) {
        if (s == null || s.isEmpty()) return defaultValue;
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public static double parseDouble(String s, double defaultValue) {
        if (s == null || s.isEmpty()) return defaultValue;
        try {
            return Double.parseDouble(s.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public static long parseLong(String s, long defaultValue) {
        if (s == null || s.isEmpty()) return defaultValue;
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public static int roundUp(int value, int multiple) {
        if (multiple <= 0) return value;
        int remainder = value % multiple;
        if (remainder == 0) return value;
        return value + multiple - remainder;
    }

    public static int roundDown(int value, int multiple) {
        if (multiple <= 0) return value;
        return (value / multiple) * multiple;
    }

    public static boolean isPositive(String s) {
        return isInteger(s) && Integer.parseInt(s.trim()) > 0;
    }

    public static boolean isBetween(int value, int min, int max) {
        return value >= min && value <= max;
    }

    public static boolean isBetween(double value, double min, double max) {
        return value >= min && value <= max;
    }
}
