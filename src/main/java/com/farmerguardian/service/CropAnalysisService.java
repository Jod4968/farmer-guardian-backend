package com.farmerguardian.service;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import com.farmerguardian.dto.CropAnalysis;
import com.farmerguardian.support.Disclaimer;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Mocked leaf-image analysis for the 4-hour MVP.
 *
 * There is no vision model behind this yet: the endpoint validates the upload, then
 * returns one of a fixed set of plausible conditions at a fixed 85% confidence. The
 * `modelStatus` field says so explicitly so the UI never implies a real inference
 * happened - that honesty is part of the product stance, not a limitation to hide.
 */
@Service
public class CropAnalysisService {

    private static final int MOCK_CONFIDENCE_PERCENT = 85;
    private static final long MAX_BYTES = 8L * 1024 * 1024;

    private record MockFinding(String condition, String severity, List<String> indicators, List<String> actions) {
    }

    private static final List<MockFinding> FINDINGS = List.of(
            new MockFinding(
                    "Early Blight (suspected)",
                    "MEDIUM",
                    List.of(
                            "Concentric dark rings forming a target-like pattern on older leaves.",
                            "Yellow halo spreading outward from the lesion edge."),
                    List.of(
                            "Remove and destroy the worst-affected lower leaves - do not compost them in the field.",
                            "Avoid wetting foliage during irrigation; water at the base of the plant.",
                            "Rotate away from the same family next season to break the disease cycle.")),
            new MockFinding(
                    "Late Blight (suspected)",
                    "HIGH",
                    List.of(
                            "Irregular water-soaked patches with a pale, indistinct margin.",
                            "Greyish fuzz visible on the leaf underside in humid conditions."),
                    List.of(
                            "Act quickly - late blight can move through a field within days in wet weather.",
                            "Remove infected plants entirely rather than stripping individual leaves.",
                            "Confirm with your local extension officer before choosing a fungicide.")),
            new MockFinding(
                    "Bacterial Leaf Spot (suspected)",
                    "MEDIUM",
                    List.of(
                            "Small angular spots that appear translucent when held against light.",
                            "Spots concentrated where water splashes from soil onto lower leaves."),
                    List.of(
                            "Stop overhead irrigation - splash is the main way this spreads.",
                            "Do not work the crop while foliage is wet; tools and hands carry bacteria.",
                            "Use certified clean seed or seedlings for the next planting.")),
            new MockFinding(
                    "Nutrient Deficiency Pattern (suspected)",
                    "LOW",
                    List.of(
                            "Uniform yellowing between the veins while the veins stay green.",
                            "Pattern appears on newer growth rather than as scattered spots."),
                    List.of(
                            "This pattern usually points to nutrition, not infection - hold off on fungicide.",
                            "Get a soil test before applying a corrective dose so you treat the right deficiency.",
                            "Check for waterlogging, which blocks uptake even when nutrients are present.")),
            new MockFinding(
                    "No Clear Disease Signature Detected",
                    "LOW",
                    List.of(
                            "Leaf colour and texture are within the normal range for a healthy plant.",
                            "No lesion pattern strong enough to match a known signature."),
                    List.of(
                            "Keep this image as a baseline to compare against if symptoms appear later.",
                            "Continue routine scouting - a single healthy leaf does not clear the whole field.")));

    public CropAnalysis analyze(MultipartFile image) {
        validate(image);

        MockFinding finding = FINDINGS.get(ThreadLocalRandom.current().nextInt(FINDINGS.size()));

        return new CropAnalysis(
                finding.condition(),
                MOCK_CONFIDENCE_PERCENT,
                finding.severity(),
                finding.indicators(),
                finding.actions(),
                "MOCK - simulated inference for prototype demo; no vision model is running yet.",
                image.getOriginalFilename(),
                image.getSize(),
                Disclaimer.TEXT,
                Instant.now().toString());
    }

    private void validate(MultipartFile image) {
        if (image == null || image.isEmpty()) {
            throw new InvalidUploadException("Please attach a leaf image before running the analysis.");
        }
        if (image.getSize() > MAX_BYTES) {
            throw new InvalidUploadException("Image is larger than 8 MB. Please upload a smaller photo.");
        }
        String contentType = image.getContentType();
        if (contentType == null || !contentType.toLowerCase().startsWith("image/")) {
            throw new InvalidUploadException("Only image files are supported (JPG or PNG).");
        }
    }

    /** Raised when the uploaded file is missing, too large, or not an image. */
    public static class InvalidUploadException extends RuntimeException {
        public InvalidUploadException(String message) {
            super(message);
        }
    }
}
