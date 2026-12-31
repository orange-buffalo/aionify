# UI Review Workflow

Use this workflow whenever frontend UI is changed.

Before editing, run `.agents/skills/impeccable/scripts/impeccable context`
and read the skill's craft-floor guidance. For meaningful UI changes, use
its critique workflow alongside the screenshots below: keep the visual
assessment separate from the detector and browser evidence assessment.
Report any missing evidence rather than treating detector output as a visual review.

## Review Criteria

Every UI change must be reviewed with screenshots to confirm:
- no visual issues or styling glitches are present
- styling remains consistent with the existing app
- the result looks elegant on the affected screen sizes

## Screenshot Utility

`PlaywrightTestBase` provides `captureUiReviewScreenshot(...)` for manual UI review screenshots.

Generated screenshots are written to:

```text
build/ui-review-screenshots/<test-class>/<test-method>/
```

## Workflow

1. Run the most relevant functional tests for the changed area.
2. Run the most relevant Playwright test for the changed UI, with screenshot capture embedded in the functional flow.
3. Review the generated screenshots for the states affected by the change.
4. Fix any issues and repeat until the screenshots satisfy the review criteria.

Example:

```bash
TESTCONTAINERS_RYUK_DISABLED=true ./gradlew test \
  --tests "io.orangebuffalo.aionify.GoalsSettingsPlaywrightTest"
```

Use `captureUiReviewScreenshot(...)` from the relevant Playwright test instead of creating a separate screenshot-only test unless there is a strong reason to do so.

For the Chromium extension, run `./gradlew test --tests '*ChromiumExtensionPlaywrightTest'`. This test loads the unpacked extension in an isolated browser profile, uses a local Jira fixture, and captures the settings page and Jira button without a running Aionify server.
