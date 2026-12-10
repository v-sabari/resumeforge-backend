package com.resumeforge.ai;

import com.resumeforge.ai.dto.ResumeRequest;
import com.resumeforge.ai.entity.Resume;
import com.resumeforge.ai.service.ResumeService;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression guard for the auto-fit-to-single-page feature (V29).
 *
 * <p>The feature's only persisted state is a single BOOLEAN intent flag
 * ({@code auto_fit}). The actual scale value is recomputed every render
 * on the client (and mirrored in the PDF render path), so it is NOT
 * stored. That keeps the surface tiny — but it also means there is
 * exactly one invariant the four server-side layers (DTO field, service
 * sanitizer, entity lifecycle hook, DB CHECK constraint) MUST agree on:
 * the column is NOT NULL, defaults to FALSE, and accepts only TRUE /
 * FALSE. This test pins that invariant.</p>
 *
 * <p>It also pins the floor constant —
 * {@link ResumeService#AUTO_FIT_MIN_FONT_PX} must equal 8.0, the same
 * lower bound V27/V28 enforce on {@code font_size}. The frontend's
 * autoFit.js reads this number (via the round-tripped flag's spec, not
 * via a separate API) and refuses to shrink below it, letting content
 * overflow onto page 2 instead.</p>
 */
class ResumeAutoFitConsistencyTest {

    private static final String MIGRATION = "/db/migration/V29__add_auto_fit_column.sql";

    private static Validator validator;
    private static ValidatorFactory validatorFactory;

    @BeforeAll
    static void setUpValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        if (validatorFactory != null) validatorFactory.close();
    }

    private String migrationSql() throws Exception {
        try (InputStream in = getClass().getResourceAsStream(MIGRATION)) {
            assertNotNull(in, "Migration " + MIGRATION + " must exist on the classpath");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void migrationAddsNotNullBooleanColumnDefaultingToFalse() throws Exception {
        // Strip `--` line comments so the prose in the migration header
        // cannot masquerade as a statement.
        String sql = migrationSql()
                .lines()
                .filter(line -> !line.trim().startsWith("--"))
                .collect(Collectors.joining("\n"))
                .toUpperCase();

        assertTrue(sql.contains("ADD COLUMN IF NOT EXISTS AUTO_FIT BOOLEAN"),
                "V29 must add the boolean column");
        assertTrue(sql.contains("AUTO_FIT BOOLEAN NOT NULL DEFAULT FALSE"),
                "V29 must declare the column NOT NULL with DEFAULT FALSE");
        assertTrue(sql.contains("CHK_RESUMES_AUTO_FIT"),
                "V29 must add a named CHECK constraint");
        assertTrue(sql.contains("NOT VALID"),
                "V29 must add the CHECK as NOT VALID first (avoids a full-table lock)");
        assertTrue(sql.contains("VALIDATE CONSTRAINT"),
                "V29 must validate the constraint in a separate statement");
    }

    @Test
    void migrationDoesNotRewriteExistingRows() throws Exception {
        String sql = migrationSql()
                .lines()
                .filter(line -> !line.trim().startsWith("--"))
                .collect(Collectors.joining("\n"))
                .toUpperCase();
        assertFalse(sql.contains("UPDATE "),
                "V29 must not UPDATE any row (DEFAULT FALSE is metadata-only on PG 11+)");
        assertFalse(sql.contains("DELETE "),
                "V29 must not DELETE any row");
    }

    @Test
    void minFontPxFloorMatchesTypographyLowerBound() {
        assertEquals(8.0, ResumeService.AUTO_FIT_MIN_FONT_PX,
                "The auto-fit floor must equal the font_size lower bound (V27/V28 = 8.0)");
    }

    @Test
    void dtoAcceptsBothBooleanValuesAndRejectsNothingElse() {
        // autoFit is a plain Boolean — null simply means "client did not
        // specify", which the service sanitizer turns into FALSE. There is
        // no @NotNull on the field on purpose, so the very first save from
        // an older client that does not know about the column does not 400.
        assertEquals(Set.of(), autoFitViolations(Boolean.TRUE),
                "autoFit=true must be accepted");
        assertEquals(Set.of(), autoFitViolations(Boolean.FALSE),
                "autoFit=false must be accepted");
        assertEquals(Set.of(), autoFitViolations(null),
                "autoFit=null must be accepted (sanitizer will default it to FALSE)");
    }

    @Test
    void serviceSanitizerFailClosesToFalse() throws Exception {
        ResumeService service = new ResumeService();

        Method sanitize = ResumeService.class
                .getDeclaredMethod("sanitizeAutoFit", Boolean.class);
        sanitize.setAccessible(true);

        assertEquals(Boolean.TRUE, sanitize.invoke(service, Boolean.TRUE),
                "true passes through");
        assertEquals(Boolean.FALSE, sanitize.invoke(service, Boolean.FALSE),
                "false passes through");
        assertEquals(Boolean.FALSE, sanitize.invoke(service, (Object) null),
                "null fail-closes to FALSE — never silently auto-fit a resume");
    }

    @Test
    void entityLifecycleHooksRepairNullAutoFit() {
        Resume resume = new Resume();
        resume.setTemplate("modern");
        resume.setAutoFit(null);

        resume.prePersist();
        assertEquals(Boolean.FALSE, resume.getAutoFit(),
                "prePersist must default a null autoFit to FALSE");

        resume.setAutoFit(null);
        resume.preUpdate();
        assertEquals(Boolean.FALSE, resume.getAutoFit(),
                "preUpdate must default a null autoFit to FALSE");

        resume.setAutoFit(Boolean.TRUE);
        resume.preUpdate();
        assertEquals(Boolean.TRUE, resume.getAutoFit(),
                "TRUE survives the entity hook");
    }

    /* ── helpers ─────────────────────────────────────────────────── */

    private Set<String> autoFitViolations(Boolean value) {
        ResumeRequest req = validRequest();
        req.setAutoFit(value);
        return paths(validator.validate(req));
    }

    private ResumeRequest validRequest() {
        ResumeRequest req = new ResumeRequest();
        req.setTitle("Auto-fit test resume");
        req.setTemplate("modern");
        req.setFontFamily("template");
        req.setFontSize(10.5);
        req.setAutoFit(Boolean.FALSE);
        return req;
    }

    private Set<String> paths(Set<ConstraintViolation<ResumeRequest>> violations) {
        return violations.stream()
                .map(v -> v.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }
}
