package com.farmerguardian.controller;

import com.farmerguardian.dto.RiskAssessment;
import com.farmerguardian.dto.RiskRequest;
import com.farmerguardian.dto.WeatherSnapshot;
import com.farmerguardian.service.RiskEngine;
import com.farmerguardian.service.WeatherService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The proactive scan: live weather in, explainable early warning out.
 */
@RestController
@RequestMapping("/api/risk")
public class RiskController {

    private static final Logger log = LoggerFactory.getLogger(RiskController.class);

    private final WeatherService weatherService;
    private final RiskEngine riskEngine;

    public RiskController(WeatherService weatherService, RiskEngine riskEngine) {
        this.weatherService = weatherService;
        this.riskEngine = riskEngine;
    }

    @PostMapping("/evaluate")
    public RiskAssessment evaluate(@RequestBody RiskRequest request) {
        validate(request);
        log.info("Evaluating risk for crop={} stage={} at {},{}",
                request.cropType(), request.growthStage(), request.lat(), request.lon());

        WeatherSnapshot weather = weatherService.fetchCurrent(request.lat(), request.lon());
        return riskEngine.evaluate(request, weather);
    }

    /**
     * Hand-rolled validation instead of bean-validation: the rule set is tiny and this
     * keeps the MVP's dependency list to what the spec asked for.
     */
    private void validate(RiskRequest request) {
        if (request.lat() == null || request.lon() == null) {
            throw new BadRequestException("Both 'lat' and 'lon' are required.");
        }
        if (request.lat() < -90 || request.lat() > 90) {
            throw new BadRequestException("'lat' must be between -90 and 90.");
        }
        if (request.lon() < -180 || request.lon() > 180) {
            throw new BadRequestException("'lon' must be between -180 and 180.");
        }
        if (request.cropType() == null || request.cropType().isBlank()) {
            throw new BadRequestException("'cropType' is required.");
        }
    }

    /** Raised for malformed scan requests; mapped to HTTP 400 by ApiExceptionHandler. */
    public static class BadRequestException extends RuntimeException {
        public BadRequestException(String message) {
            super(message);
        }
    }
}
