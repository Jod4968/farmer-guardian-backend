package com.farmerguardian.dto;

import java.util.List;

/**
 * Response for POST /api/risk/evaluate.
 *
 * The first five fields are the contract the frontend risk card renders. The rest is
 * supporting context that makes the warning explainable ("why am I seeing this?"),
 * which is the whole point of the proactive loop.
 */
public record RiskAssessment(
        String riskLevel,
        String riskTitle,
        List<String> contributingFactors,
        List<String> preventiveActions,
        String disclaimer,
        String cropType,
        String growthStage,
        String locationLabel,
        WeatherSnapshot weather,
        List<SecondaryRisk> otherRisks,
        String evaluatedAt
) {

    /** A rule that fired but was not the headline concern. */
    public record SecondaryRisk(String title, String riskLevel) {
    }
}
