package com.farmerguardian.dto;

/**
 * Incoming payload for POST /api/risk/evaluate.
 *
 * lat/lon are boxed so a missing field is distinguishable from a real 0.0 coordinate;
 * validation lives in the controller advice rather than bean-validation to keep the
 * MVP dependency set small.
 */
public record RiskRequest(
        String cropType,
        String growthStage,
        Double lat,
        Double lon,
        String locationLabel
) {
}
