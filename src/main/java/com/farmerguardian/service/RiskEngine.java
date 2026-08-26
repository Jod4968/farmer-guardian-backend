package com.farmerguardian.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import com.farmerguardian.dto.RiskAssessment;
import com.farmerguardian.dto.RiskRequest;
import com.farmerguardian.dto.Severity;
import com.farmerguardian.dto.WeatherSnapshot;
import com.farmerguardian.support.Disclaimer;

import org.springframework.stereotype.Service;

/**
 * Turns a weather snapshot plus crop context into an explainable early warning.
 *
 * The rules are intentionally hardcoded and transparent for this MVP - they encode
 * well-known agronomic thresholds (leaf-wetness driven fungal pressure, heat stress at
 * flowering, spray wash-off after rain) rather than a trained model. Every rule that
 * fires must supply both the "why" (contributing factors) and the "what now"
 * (preventive actions); that pairing is what makes the warning actionable instead of
 * alarming.
 *
 * When several rules fire, the highest-severity one becomes the headline and the rest
 * are returned as secondary risks so nothing is silently dropped.
 */
@Service
public class RiskEngine {

    /**
     * One rule outcome. A signal never states its own severity in words - the headline
     * text is composed from `severity` so the badge and the title can never disagree.
     *
     * @param category short risk family, already phrased to read as "... Risk"
     * @param concern  the specific condition, e.g. "Late Blight Conditions"
     */
    private record RiskSignal(String category, String concern, Severity severity,
                              List<String> factors, List<String> actions) {

        String headline() {
            return switch (severity) {
                case HIGH -> "High " + category + " - " + concern;
                case MEDIUM -> "Moderate " + category + " - " + concern;
                case LOW -> "Low " + category + " - " + concern;
            };
        }
    }

    public RiskAssessment evaluate(RiskRequest request, WeatherSnapshot weather) {
        String crop = normalise(request.cropType());
        String stage = normalise(request.growthStage());

        List<RiskSignal> signals = new ArrayList<>();
        addCropSpecificSignals(signals, crop, stage, weather);
        addWeatherSignals(signals, stage, weather);

        // Stable sort: on a severity tie the crop-specific rule stays ahead of the
        // generic weather rule, because it was added first and is more informative.
        signals.sort(Comparator.comparingInt((RiskSignal s) -> s.severity().weight()).reversed());

        RiskSignal headline = signals.isEmpty() ? noSignalFallback() : signals.getFirst();

        List<String> factors = new ArrayList<>(observedConditions(weather, request));
        factors.addAll(headline.factors());

        List<String> actions = new ArrayList<>(headline.actions());
        actions.add("Log today's scan so tomorrow's assessment can compare the trend, not just the snapshot.");

        List<RiskAssessment.SecondaryRisk> otherRisks = signals.stream()
                .skip(signals.isEmpty() ? 0 : 1)
                .map(s -> new RiskAssessment.SecondaryRisk(s.headline(), s.severity().name()))
                .toList();

        return new RiskAssessment(
                headline.severity().name(),
                headline.headline(),
                factors,
                actions,
                Disclaimer.TEXT,
                displayName(request.cropType(), "Unspecified crop"),
                displayName(request.growthStage(), "Unspecified stage"),
                displayName(request.locationLabel(),
                        String.format(Locale.US, "%.3f, %.3f", request.lat(), request.lon())),
                weather,
                otherRisks,
                Instant.now().toString());
    }

    // --- Crop-specific rules -------------------------------------------------------

    private void addCropSpecificSignals(List<RiskSignal> signals, String crop, String stage,
                                        WeatherSnapshot weather) {
        double temp = weather.temperatureC();
        int humidity = weather.humidityPercent();
        double rain = weather.precipitationMm();
        boolean sensitiveStage = isSensitiveStage(stage);

        switch (crop) {
            case "TOMATO", "POTATO" -> {
                // Late blight needs prolonged leaf wetness in a mild temperature band.
                if (humidity > 75 && temp >= 10 && temp <= 28) {
                    Severity severity = (humidity >= 85 || rain > 0.2 || sensitiveStage)
                            ? Severity.HIGH : Severity.MEDIUM;
                    signals.add(new RiskSignal(
                            "Fungal Risk",
                            "Late Blight Conditions",
                            severity,
                            List.of(
                                    "Humidity above 75% with mild temperatures is the classic late-blight window for "
                                            + crop.toLowerCase(Locale.US) + ".",
                                    "Leaf surfaces are likely to stay wet long enough for spores to germinate."),
                            List.of(
                                    "Inspect the lower canopy today for water-soaked lesions with pale green margins.",
                                    "Improve airflow: widen row spacing where possible and remove dense lower foliage.",
                                    "Consider a protectant fungicide spray before the next wet spell, per local label rates.",
                                    "Avoid overhead irrigation in the evening - water early so leaves dry by nightfall.")));
                }
            }
            case "GRAPE" -> {
                if (humidity >= 70) {
                    Severity severity = humidity >= 80 ? Severity.HIGH : Severity.MEDIUM;
                    signals.add(new RiskSignal(
                            "Fungal Risk",
                            "Downy Mildew Pressure",
                            severity,
                            List.of(
                                    "Grape canopies hold moisture, and humidity at " + humidity
                                            + "% favours downy mildew.",
                                    sensitiveStage
                                            ? "Bunches at " + stage.toLowerCase(Locale.US)
                                                    + " stage are at their most vulnerable to infection."
                                            : "Vegetative shoots can carry the infection forward to bunch stage."),
                            List.of(
                                    "Check the underside of leaves for oil-spot patches and white downy growth.",
                                    "Open the canopy - leaf removal around bunches speeds up drying.",
                                    "Time any protective spray for a dry window so it is not washed off.")));
                }
            }
            case "ONION" -> {
                if (humidity >= 75 && temp >= 20) {
                    signals.add(new RiskSignal(
                            "Fungal Risk",
                            "Purple Blotch Conditions",
                            humidity >= 85 ? Severity.HIGH : Severity.MEDIUM,
                            List.of(
                                    "Warm and humid air (" + Math.round(temp) + "C at " + humidity
                                            + "% RH) favours purple blotch on onion foliage."),
                            List.of(
                                    "Scout for small water-soaked spots on older leaves turning purple at the centre.",
                                    "Keep nitrogen balanced - lush, soft foliage is more susceptible.",
                                    "Ensure beds drain freely so standing water does not extend leaf wetness.")));
                }
            }
            case "WHEAT" -> {
                if (humidity >= 70 && temp >= 12 && temp <= 24) {
                    signals.add(new RiskSignal(
                            "Fungal Risk",
                            "Rust-Favourable Weather",
                            humidity >= 80 ? Severity.HIGH : Severity.MEDIUM,
                            List.of(
                                    "Cool, moist conditions are favourable for wheat rust development.",
                                    "Dew formation overnight extends the infection window."),
                            List.of(
                                    "Scout field margins and low-lying patches first - rust usually appears there.",
                                    "Look for orange-brown pustules that rub off onto your fingers.",
                                    "Report early findings to your local extension officer for area-wide alerts.")));
                }
            }
            case "COTTON" -> {
                if (temp >= 25 && temp <= 36 && humidity >= 45 && humidity <= 75) {
                    signals.add(new RiskSignal(
                            "Pest Risk",
                            "Sucking Pest Build-up",
                            Severity.MEDIUM,
                            List.of(
                                    "Warm, moderately humid weather accelerates whitefly, jassid and thrips build-up.",
                                    "Populations can double quickly if this pattern holds for several days."),
                            List.of(
                                    "Install or check yellow sticky traps to gauge whitefly pressure.",
                                    "Count insects on 3 leaves each from 20 random plants before deciding to spray.",
                                    "Preserve natural predators - avoid broad-spectrum sprays below threshold.")));
                }
            }
            case "SUGARCANE" -> {
                if (temp >= 33 && humidity < 45) {
                    signals.add(new RiskSignal(
                            "Water Stress Risk",
                            "High Crop Water Demand",
                            Severity.MEDIUM,
                            List.of(
                                    "Sugarcane has a high water demand and current conditions are hot and dry."),
                            List.of(
                                    "Prioritise irrigation for the youngest ratoon blocks first.",
                                    "Trash-mulch between rows to cut evaporation losses.")));
                }
            }
            default -> {
                // Unknown or unspecified crop: the generic weather rules below still apply.
            }
        }
    }

    // --- Crop-agnostic weather rules ----------------------------------------------

    private void addWeatherSignals(List<RiskSignal> signals, String stage, WeatherSnapshot weather) {
        double temp = weather.temperatureC();
        int humidity = weather.humidityPercent();
        double rain = weather.precipitationMm();
        boolean sensitiveStage = isSensitiveStage(stage);

        if (temp >= 38) {
            signals.add(new RiskSignal(
                    "Heat Stress Risk",
                    sensitiveStage ? "Sensitive Stage Exposed to Extreme Heat" : "Extreme Air Temperature",
                    sensitiveStage ? Severity.HIGH : Severity.MEDIUM,
                    List.of(
                            "Air temperature is " + Math.round(temp) + "C, above the stress threshold for most crops.",
                            sensitiveStage
                                    ? "Heat during " + stage.toLowerCase(Locale.US)
                                            + " can cause flower drop and poor fruit set."
                                    : "Sustained heat slows growth and increases water demand."),
                    List.of(
                            "Irrigate early morning or after sunset to cut transpiration shock.",
                            "Mulch exposed soil to keep root-zone temperature down.",
                            "Postpone any spraying to the cooler part of the day to avoid leaf burn.")));
        }

        if (rain >= 5) {
            signals.add(new RiskSignal(
                    "Waterlogging Risk",
                    "Heavy Rain and Spray Wash-off",
                    Severity.HIGH,
                    List.of(
                            "Recorded precipitation is " + rain + " mm, enough to saturate the surface soil.",
                            "Heavy rain washes off recent foliar applications and starves roots of oxygen."),
                    List.of(
                            "Clear field drains and channels before the next spell.",
                            "Re-plan any spray applied in the last 24 hours - assume it was washed off.",
                            "Hold off on nitrogen top-dressing until the soil is workable to avoid leaching.")));
        } else if (rain >= 1) {
            signals.add(new RiskSignal(
                    "Leaf Wetness Risk",
                    "Canopy Staying Wet",
                    Severity.MEDIUM,
                    List.of(
                            "Light rain (" + rain + " mm) is keeping the canopy wet and extending infection windows."),
                    List.of(
                            "Delay spraying until the canopy is dry so the application actually sticks.",
                            "Walk the field after the canopy dries and note any new spotting.")));
        }

        if (humidity < 30 && temp >= 32) {
            signals.add(new RiskSignal(
                    "Moisture Deficit Risk",
                    "High Evapotranspiration Demand",
                    Severity.MEDIUM,
                    List.of(
                            "Humidity is only " + humidity + "% at " + Math.round(temp)
                                    + "C, so evapotranspiration is running high."),
                    List.of(
                            "Check soil moisture at root depth rather than at the surface before irrigating.",
                            "Split irrigation into shorter, more frequent runs to limit runoff.")));
        }
    }

    // --- Helpers ------------------------------------------------------------------

    private RiskSignal noSignalFallback() {
        return new RiskSignal(
                "Risk",
                "Conditions Currently Favourable",
                Severity.LOW,
                List.of("No rule thresholds for temperature, humidity or rainfall were crossed in this scan."),
                List.of(
                        "Keep to the routine scouting schedule - walk a diagonal transect twice this week.",
                        "Re-run the scan if the weather turns humid or wet; risk builds over days, not hours."));
    }

    private List<String> observedConditions(WeatherSnapshot weather, RiskRequest request) {
        return List.of(
                "Live weather: " + weather.temperatureC() + "C, " + weather.humidityPercent()
                        + "% relative humidity, " + weather.precipitationMm() + " mm precipitation.",
                "Assessed for " + displayName(request.cropType(), "an unspecified crop") + " at "
                        + displayName(request.growthStage(), "an unspecified") + " stage.");
    }

    private boolean isSensitiveStage(String stage) {
        return stage.equals("FLOWERING") || stage.equals("FRUITING");
    }

    private String normalise(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        return value.trim().toUpperCase(Locale.US).replace(' ', '_');
    }

    private String displayName(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value.trim();
    }
}
