package com.farmerguardian.dto;

import java.util.List;

/**
 * Response for POST /api/crop/analyze.
 *
 * MVP scope: the vision model is mocked. `modelStatus` is returned explicitly so the
 * UI can be honest with the user that this is a simulated inference, not a real one.
 */
public record CropAnalysis(
        String detectedCondition,
        int confidencePercent,
        String severity,
        List<String> visualIndicators,
        List<String> preventiveActions,
        String modelStatus,
        String fileName,
        long fileSizeBytes,
        String disclaimer,
        String analyzedAt
) {
}
