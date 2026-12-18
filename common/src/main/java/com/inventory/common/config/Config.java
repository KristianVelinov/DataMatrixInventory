package com.inventory.common.config;

import java.util.Map;

/** Read-only application settings, backed by environment variables in production. */
public final class Config {

    private final Map<String, String> values;

    public Config(Map<String, String> values) {
        this.values = Map.copyOf(values);
    }

    public static Config fromEnvironment() {
        return new Config(System.getenv());
    }

    public String get(String key, String defaultValue) {
        String value = values.get(key);
        return value == null || value.isBlank() ? defaultValue : value;
    }

    public int getInt(String key, int defaultValue, int min, int max) {
        String raw = get(key, Integer.toString(defaultValue));
        try {
            int value = Integer.parseInt(raw.trim());
            if (value >= min && value <= max) {
                return value;
            }
        } catch (NumberFormatException ignored) {
            // reported below together with range errors
        }
        throw new IllegalStateException(
                key + " must be an integer between " + min + " and " + max + ", got: " + raw);
    }
}
