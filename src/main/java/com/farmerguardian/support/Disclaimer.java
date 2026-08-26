package com.farmerguardian.support;

/**
 * The product stance of Proactive Farmer Guardian is that it is a decision-support
 * layer, never a diagnosis. Every response that leaves this service carries the same
 * disclaimer text so the framing cannot drift between endpoints.
 */
public final class Disclaimer {

    public static final String TEXT =
            "AI-Assisted Early Warning System - this is a decision-support signal based on "
            + "weather patterns and general agronomic rules, not a confirmed diagnosis. "
            + "Please consult local agricultural experts before acting.";

    private Disclaimer() {
    }
}
