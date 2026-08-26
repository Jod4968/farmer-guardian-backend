package com.farmerguardian.dto;

/**
 * Normalised "current conditions" reading, decoupled from the Open-Meteo wire format
 * so the risk rules never depend on the provider's field names.
 */
public record WeatherSnapshot(
        double temperatureC,
        int humidityPercent,
        double precipitationMm,
        String observedAt
) {
}
