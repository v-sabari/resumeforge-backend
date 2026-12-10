package com.resumeforge.ai.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(name = "resumes")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Resume {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 500)
    private String title;

    @Column(nullable = false, length = 100)
    @Builder.Default
    private String template = "modern";

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "personal_info", columnDefinition = "jsonb")
    private String personalInfo;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String experience;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String education;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String skills;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String projects;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String certifications;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "custom_sections", columnDefinition = "jsonb")
    private String customSections;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String achievements;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String languages;

    // V20 FIX — Customizable resume sections:
    // Ordered list of {id, type, key, label, visible, order} descriptors
    // controlling section order, visibility, and labels for BOTH standard
    // sections (experience/education/skills/...) and custom user-defined
    // sections. Content for custom sections lives in customSections above,
    // keyed by the same "id". NULL = fall back to default ordering.
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "sections_config", columnDefinition = "jsonb")
    private String sectionsConfig;

    // COMPRESS FEATURE — density scale (0.5 <= scale <= 1.35) applied to
    // fit the resume into a user-chosen page count. 1.0 = full size /
    // unchanged. < 1.0 = shrunk to fit fewer pages; > 1.0 = enlarged to
    // fill more pages. Computed client-side by utils/compression.js via
    // real, re-measured DOM search (never guessed) and persisted here so
    // PDF export (ExportService.buildRenderPayload -> renderPdfHandler.jsx)
    // applies the EXACT same value the user verified in the live preview —
    // export can never silently drift from what was approved on screen.
    @Column(name = "layout_scale")
    @Builder.Default
    private Double layoutScale = 1.0;

    // RESUME TYPOGRAPHY (resume-only): these two columns control how the
    // chosen template is rendered in the live preview and the exported PDF,
    // and NOTHING else — the application's own UI never reads them.
    // fontFamily is an allow-listed identifier (never a raw CSS value);
    // 'template' means "keep the font stack the template already ships with".
    // See V27__add_resume_typography.sql.
    @Column(name = "font_family", nullable = false, length = 32)
    @Builder.Default
    private String fontFamily = "template";

    // Base body-text size in px (8.0–16.0; widened from 13.0 by V28). 10.5 is
    // the size every template is designed around. The frontend converts it to a
    // scoped zoom factor so the templates' absolute text-[Npx] classes scale
    // uniformly.
    @Column(name = "font_size", nullable = false)
    @Builder.Default
    private Double fontSize = 10.5;

    // AUTO-FIT-TO-SINGLE-PAGE (V29): when true, the live preview AND the
    // exported PDF are told to dynamically scale the resume down so ALL
    // content fits in ONE page/viewport — regardless of how much text the
    // user keeps adding. The frontend (utils/autoFit.js) measures content
    // height vs. one-page height in real time with a ResizeObserver and
    // binary-searches the largest scale in [AUTO_FIT_MIN_SCALE, 1.0] that
    // still fits, applying it via the scoped CSS variable
    // --resume-auto-fit-scale (which multiplies layoutScale, never
    // replaces it).
    //
    // MIN FONT-SIZE FLOOR: the search is bounded below by 8px (the same
    // floor V27/V28 enforce on font_size). Once the auto-fit scale would
    // push body text below 8px, the scaler STOPS shrinking and lets the
    // content overflow onto page 2 — exactly as the spec demands.
    //
    // MANUAL-OFF SWITCH: the moment the user manually increases font_size
    // (via the typography control) the frontend flips autoFit to false on
    // the next save, so manual enlargement reactivates normal pagination
    // and the user's chosen font size wins.
    //
    // Default false keeps every existing resume rendering byte-for-byte
    // identical (migration adds the column with DEFAULT FALSE, no UPDATE).
    // Forwarded unchanged through ExportService.buildRenderPayload so the
    // PDF render path uses the same flag the preview used — preview and
    // export can never disagree.
    @Column(name = "auto_fit", nullable = false)
    @Builder.Default
    private Boolean autoFit = Boolean.FALSE;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
        if (template == null || template.isBlank()) template = "modern";
        if (layoutScale == null || layoutScale < 0.5 || layoutScale > 1.35) layoutScale = 1.0;
        if (fontFamily == null || fontFamily.isBlank()) fontFamily = "template";
        if (fontSize == null || fontSize < 8.0 || fontSize > 16.0) fontSize = 10.5;
        if (autoFit == null) autoFit = Boolean.FALSE;
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
        if (template == null || template.isBlank()) template = "modern";
        if (layoutScale == null || layoutScale < 0.5 || layoutScale > 1.35) layoutScale = 1.0;
        if (fontFamily == null || fontFamily.isBlank()) fontFamily = "template";
        if (fontSize == null || fontSize < 8.0 || fontSize > 16.0) fontSize = 10.5;
        if (autoFit == null) autoFit = Boolean.FALSE;
    }
}
