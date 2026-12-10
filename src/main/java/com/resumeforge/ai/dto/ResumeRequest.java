package com.resumeforge.ai.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ResumeRequest {

    @NotBlank(message = "Title is required")
    @Size(max = 500, message = "Title must not exceed 500 characters")
    private String title;

    @Pattern(
            regexp = "^(classic|modern|minimal|corporate|traditional|clean|fresher|graduate|tech|engineering|executive|leadership|creative|designer|sleek|contemporary|academic|research|medical|finance)$",
            message = "Template must be one of: classic, modern, minimal, corporate, traditional, clean, fresher, graduate, tech, engineering, executive, leadership, creative, designer, sleek, contemporary, academic, research, medical, finance"
    )
    private String template;

    private String personalInfo;
    private String summary;
    private String experience;
    private String education;
    private String skills;
    private String projects;
    private String certifications;
    private String customSections;
    private String achievements;
    private String languages;

    // V20: ordered section descriptor array —
    // [{id, type, key, label, visible, order}, ...]
    private String sectionsConfig;

    // COMPRESS FEATURE: density scale applied to fit a chosen page count.
    // Bounded server-side too (not just trusted from the client) — never
    // allow a value that would make text unreadable (below the frontend's
    // own MIN_SCALE floor of 0.72, with a little slack to 0.5) or
    // unprofessionally oversized (above the frontend's own MAX_SCALE
    // ceiling of 1.35). Keep these bounds in sync with
    // frontend/src/utils/compression.js MIN_SCALE / MAX_SCALE.
    @DecimalMin(value = "0.5", message = "layoutScale must be at least 0.5")
    @DecimalMax(value = "1.35", message = "layoutScale must not exceed 1.35")
    private Double layoutScale;

    // RESUME TYPOGRAPHY (resume-only): allow-listed family identifier and
    // bounded body size. Keep these lists/bounds in sync with
    // ResumeService.ALLOWED_FONT_FAMILIES / DEFAULT_FONT_SIZE and with
    // frontend/src/utils/resumeTypography.js.
    @Pattern(
            regexp = "^(template|times|georgia|garamond|arial|helvetica|calibri|cambria|courier)$",
            message = "fontFamily must be one of: template, times, georgia, garamond, arial, helvetica, calibri, cambria, courier"
    )
    private String fontFamily;

    // Upper bound widened 13.0 -> 16.0 by V28__widen_font_size_range.sql.
    @DecimalMin(value = "8.0", message = "fontSize must be at least 8.0")
    @DecimalMax(value = "16.0", message = "fontSize must not exceed 16.0")
    private Double fontSize;

    // AUTO-FIT-TO-SINGLE-PAGE (V29): when true the frontend dynamically
    // scales the resume down (binary-search of the largest scale in
    // [AUTO_FIT_MIN_SCALE, 1.0] that still fits one page) so all content
    // stays on page 1 no matter how much text is added. The scaler floors
    // at the same 8px body-size minimum V27/V28 enforce, then lets content
    // overflow — exactly per spec. Flipped back to false the moment the
    // user manually increases font_size. Keep in sync with
    // Resume.autoFit, ResumeService.sanitizeAutoFit and the frontend's
    // utils/autoFit.js AUTO_FIT_MIN_SCALE / manual override detection.
    private Boolean autoFit;
}
