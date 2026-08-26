package com.farmerguardian.service;

import com.farmerguardian.dto.WeatherSnapshot;
import com.fasterxml.jackson.annotation.JsonProperty;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Reads live "current conditions" from Open-Meteo (free, no API key).
 *
 * The wire records below mirror Open-Meteo's snake_case payload and are deliberately
 * kept package-private: everything downstream consumes the normalised WeatherSnapshot.
 */
@Service
public class WeatherService {

    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);
    private static final String CURRENT_FIELDS = "temperature_2m,relative_humidity_2m,precipitation";

    private final RestClient weatherRestClient;

    public WeatherService(RestClient weatherRestClient) {
        this.weatherRestClient = weatherRestClient;
    }

    public WeatherSnapshot fetchCurrent(double lat, double lon) {
        OpenMeteoResponse response;
        try {
            response = weatherRestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/v1/forecast")
                            .queryParam("latitude", lat)
                            .queryParam("longitude", lon)
                            .queryParam("current", CURRENT_FIELDS)
                            .build())
                    .retrieve()
                    .body(OpenMeteoResponse.class);
        } catch (RestClientException ex) {
            log.warn("Open-Meteo lookup failed for lat={} lon={}: {}", lat, lon, ex.getMessage());
            throw new WeatherUnavailableException(
                    "Could not reach the weather service. Please retry in a moment.", ex);
        }

        if (response == null || response.current() == null) {
            throw new WeatherUnavailableException(
                    "Weather service returned no current readings for this location.", null);
        }

        Current current = response.current();
        WeatherSnapshot snapshot = new WeatherSnapshot(
                current.temperature() == null ? 0.0 : current.temperature(),
                current.humidity() == null ? 0 : current.humidity(),
                current.precipitation() == null ? 0.0 : current.precipitation(),
                current.time());

        log.info("Weather for lat={} lon={} -> {}C / {}% RH / {}mm",
                lat, lon, snapshot.temperatureC(), snapshot.humidityPercent(), snapshot.precipitationMm());
        return snapshot;
    }

    /** Raised when the upstream weather provider is unreachable or returns nothing usable. */
    public static class WeatherUnavailableException extends RuntimeException {
        public WeatherUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    record OpenMeteoResponse(Current current) {
    }

    record Current(
            String time,
            @JsonProperty("temperature_2m") Double temperature,
            @JsonProperty("relative_humidity_2m") Integer humidity,
            @JsonProperty("precipitation") Double precipitation
    ) {
    }
}
