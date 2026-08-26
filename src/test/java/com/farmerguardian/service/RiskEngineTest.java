package com.farmerguardian.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.farmerguardian.dto.RiskAssessment;
import com.farmerguardian.dto.RiskRequest;
import com.farmerguardian.dto.WeatherSnapshot;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Plain unit tests - no Spring context needed. These pin the rule branches that live
 * weather cannot be relied on to produce on demand (heavy rain, extreme heat, several
 * rules firing at once).
 */
class RiskEngineTest {

    private final RiskEngine engine = new RiskEngine();

    private static RiskRequest farm(String crop, String stage) {
        return new RiskRequest(crop, stage, 18.5204, 73.8567, "Pune, Maharashtra");
    }

    private static WeatherSnapshot weather(double temp, int humidity, double rain) {
        return new WeatherSnapshot(temp, humidity, rain, "2026-08-26T12:00");
    }

    @Test
    @DisplayName("Humid, mild weather on tomato at flowering is a HIGH fungal warning")
    void tomatoInHumidWeatherIsHighFungalRisk() {
        RiskAssessment result = engine.evaluate(farm("Tomato", "Flowering"), weather(22.0, 88, 0.0));

        assertThat(result.riskLevel()).isEqualTo("HIGH");
        assertThat(result.riskTitle()).isEqualTo("High Fungal Risk - Late Blight Conditions");
        assertThat(result.contributingFactors()).isNotEmpty();
        assertThat(result.preventiveActions()).isNotEmpty();
        assertThat(result.disclaimer()).contains("not a confirmed diagnosis");
    }

    @Test
    @DisplayName("Below the humidity threshold the fungal rule does not fire")
    void tomatoAtSeventyFivePercentDoesNotTripFungalRule() {
        // The rule is strictly greater-than 75, so the boundary itself stays quiet.
        RiskAssessment result = engine.evaluate(farm("Tomato", "Vegetative"), weather(25.8, 75, 0.0));

        assertThat(result.riskLevel()).isEqualTo("LOW");
        assertThat(result.riskTitle()).isEqualTo("Low Risk - Conditions Currently Favourable");
    }

    @Test
    @DisplayName("When several rules fire, the rest are reported as secondary risks")
    void concurrentRulesAreReportedAsSecondaryRisks() {
        RiskAssessment result = engine.evaluate(farm("Tomato", "Flowering"), weather(22.0, 88, 6.0));

        assertThat(result.riskLevel()).isEqualTo("HIGH");
        assertThat(result.riskTitle()).isEqualTo("High Fungal Risk - Late Blight Conditions");
        assertThat(result.otherRisks())
                .extracting(RiskAssessment.SecondaryRisk::title)
                .contains("High Waterlogging Risk - Heavy Rain and Spray Wash-off");
    }

    @Test
    @DisplayName("Extreme heat at a sensitive stage outranks a lesser moisture signal")
    void heatStressAtFloweringIsTheHeadline() {
        RiskAssessment result = engine.evaluate(farm("Tomato", "Flowering"), weather(40.0, 20, 0.0));

        assertThat(result.riskLevel()).isEqualTo("HIGH");
        assertThat(result.riskTitle()).contains("Heat Stress Risk");
        assertThat(result.otherRisks())
                .extracting(RiskAssessment.SecondaryRisk::riskLevel)
                .contains("MEDIUM");
    }

    @Test
    @DisplayName("An unrecognised crop still gets the crop-agnostic weather rules")
    void unknownCropStillGetsWeatherRules() {
        RiskAssessment result = engine.evaluate(farm("Banana", "Vegetative"), weather(39.0, 50, 0.0));

        assertThat(result.riskLevel()).isEqualTo("MEDIUM");
        assertThat(result.riskTitle()).contains("Heat Stress Risk");
    }

    @Test
    @DisplayName("Missing crop and stage degrade gracefully instead of failing")
    void missingCropAndStageAreTolerated() {
        RiskAssessment result = engine.evaluate(
                new RiskRequest(null, null, 18.5204, 73.8567, null), weather(26.0, 55, 0.0));

        assertThat(result.riskLevel()).isEqualTo("LOW");
        assertThat(result.cropType()).isEqualTo("Unspecified crop");
        assertThat(result.growthStage()).isEqualTo("Unspecified stage");
        assertThat(result.locationLabel()).isEqualTo("18.520, 73.857");
    }

    @Test
    @DisplayName("The severity word in the title always matches riskLevel")
    void titleNeverContradictsRiskLevel() {
        List<WeatherSnapshot> scenarios = List.of(
                weather(22.0, 88, 0.0),
                weather(26.0, 78, 0.3),
                weather(40.0, 20, 0.0),
                weather(18.0, 96, 2.0),
                weather(26.0, 55, 0.0),
                weather(30.2, 57, 0.0));

        for (WeatherSnapshot scenario : scenarios) {
            RiskAssessment result = engine.evaluate(farm("Tomato", "Fruiting"), scenario);
            String expectedWord = switch (result.riskLevel()) {
                case "HIGH" -> "High";
                case "MEDIUM" -> "Moderate";
                default -> "Low";
            };
            assertThat(result.riskTitle())
                    .as("title for %s must start with %s", scenario, expectedWord)
                    .startsWith(expectedWord);
        }
    }
}
