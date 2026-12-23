package com.dayora.balance.math;

public enum Dimension {
    FINANCIAL("Financial health"),
    PRODUCTIVITY("Productivity"),
    LEARNING("Learning"),
    WELLBEING("Well-being");

    private final String label;

    Dimension(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
