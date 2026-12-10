-- V29: Auto-fit-to-single-page feature.
-- PostgreSQL syntax (target database is Neon PostgreSQL 17.x).
--
-- WHY: the live preview (and the matching PDF render path) gains an
-- "always fit on ONE page" mode. When auto_fit = TRUE the frontend
-- (utils/autoFit.js) dynamically scales the resume down — by
-- binary-searching the largest scale in [AUTO_FIT_MIN_SCALE, 1.0] that
-- still keeps every section inside one page height — using a
-- ResizeObserver, so adding more text never overflows onto page 2. The
-- scaler is bounded below by the same 8px body-size floor V27/V28
-- enforce on font_size (see ResumeService.AUTO_FIT_MIN_FONT_PX); below
-- that floor it stops shrinking and lets pagination resume, exactly per
-- the spec.
--
-- MANUAL OVERRIDE: the frontend flips auto_fit back to FALSE the moment
-- the user manually increases font_size, so a deliberate enlargement is
-- never silently undone by the auto-scaler.
--
-- PREVIEW == EXPORT PARITY: this flag is round-tripped unchanged into
-- ExportService.buildRenderPayload -> renderPdfHandler.jsx, so the PDF
-- render path applies the EXACT same dynamic-scaling pass the live
-- preview applied. There is no separate "export-time" auto-fit value;
-- the persisted boolean IS the contract.
--
-- NO DATA REWRITE: this migration never UPDATEs a row. Existing resumes
-- were created before this feature existed, so the only safe default is
-- FALSE — every existing resume continues to render byte-for-byte
-- identically. ADD COLUMN IF NOT EXISTS guards re-runs.
--
-- LOCKING: ADD COLUMN ... DEFAULT FALSE on a NOT NULL column is a
-- metadata-only operation in PostgreSQL 11+ (no table rewrite), so it
-- does not block reads or writes on the resumes table. A CHECK on a
-- BOOLEAN NOT NULL column is trivially true for every existing row, but
-- we still add it with the two-step NOT VALID -> VALIDATE pattern
-- established in V28 so the pattern stays safe on a large production
-- table.
ALTER TABLE resumes
    ADD COLUMN IF NOT EXISTS auto_fit BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE resumes DROP CONSTRAINT IF EXISTS chk_resumes_auto_fit;

ALTER TABLE resumes
    ADD CONSTRAINT chk_resumes_auto_fit
    CHECK (auto_fit IS NOT NULL) NOT VALID;

ALTER TABLE resumes
    VALIDATE CONSTRAINT chk_resumes_auto_fit;

COMMENT ON COLUMN resumes.auto_fit IS
    'Auto-fit-to-single-page intent flag. TRUE = live preview and PDF export dynamically scale the resume down so all content stays on page 1 (bounded below by an 8px body-size floor; below that, overflow is allowed). FALSE = normal pagination. Flipped to FALSE automatically when the user manually increases font_size.';
