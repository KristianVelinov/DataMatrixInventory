package com.inventory.client.model;

public enum LabelFormat {
    SVG,
    PDF,
    PNG;

    public String extension() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
