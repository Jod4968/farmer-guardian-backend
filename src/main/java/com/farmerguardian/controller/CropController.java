package com.farmerguardian.controller;

import com.farmerguardian.dto.CropAnalysis;
import com.farmerguardian.service.CropAnalysisService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Leaf-image analysis. Mocked for the MVP - see CropAnalysisService for why the
 * response advertises that fact.
 */
@RestController
@RequestMapping("/api/crop")
public class CropController {

    private static final Logger log = LoggerFactory.getLogger(CropController.class);

    private final CropAnalysisService cropAnalysisService;

    public CropController(CropAnalysisService cropAnalysisService) {
        this.cropAnalysisService = cropAnalysisService;
    }

    @PostMapping(path = "/analyze", consumes = "multipart/form-data")
    public CropAnalysis analyze(@RequestParam("image") MultipartFile image) {
        log.info("Analyzing leaf image name={} size={} bytes",
                image.getOriginalFilename(), image.getSize());
        return cropAnalysisService.analyze(image);
    }
}
