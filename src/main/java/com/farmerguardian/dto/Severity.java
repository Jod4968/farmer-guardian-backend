package com.farmerguardian.dto;

/**
 * Risk bands surfaced to the UI. The weight lets the engine pick a single dominant
 * signal when several rules fire at once.
 */
public enum Severity {

    LOW(1),
    MEDIUM(2),
    HIGH(3);

    private final int weight;

    Severity(int weight) {
        this.weight = weight;
    }

    public int weight() {
        return weight;
    }
}
