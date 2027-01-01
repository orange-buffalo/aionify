# Project instructions

These instructions apply to coding agents working in this repository.

**Important**: Keep this document up to date after every change that affects it. Extend it with necessary information when new approaches are introduced, new code infrastructure is added, or existing patterns change.

## Documentation

Project documentation is organized as follows:
- `README.md` - Project overview, comprehensive feature list, and links to detailed docs
- `docs/administration.md` - User administration guide
- `docs/browser-integrations.md` - Browser integrations guide (Chromium extension for Jira and Tampermonkey scripts for GitHub and Jira)
- `docs/deployment.md` - Production deployment guide (configuration, Docker, admin setup)
- `docs/i18n.md` - Internationalization guide
- `docs/os-wrappers.md` - Guide for OS-specific wrappers (host bridge protocol and platform setup)
- `docs/public-api.md` - Public API guide (including event stream and API stability rules)
- `docs/ui-review.md` - UI screenshot review workflow for frontend changes
- `docs/development.md` - Local build setup, agent workflows, and dependency maintenance
- `docs/images/` - Images used in documentation
- `AGENTS.md` - This file, containing coding guidelines and conventions

**When making changes that affect deployment or development workflows, update the corresponding documentation files.**

**CRITICAL: When adding new user-facing features, update the feature list in README.md to keep it current.**

## Tech Stack Overview

- **Backend**: Micronaut framework with Kotlin
- **Frontend**: React with TypeScript, shadcn-ui components, and Tailwind CSS v4
- **Build Tools**: Gradle for backend, **Bun for frontend** (never commit `package-lock.json`)
- Browser userscript title-detection regression tests live in `frontend/src/lib/jira-integration.test.ts` and execute the Jira userscript with a stubbed engine and DOM selectors via the Bun test suite.
- The Jira Chromium extension lives in `frontend/extension/`, shares the web app’s UI components and theme, and is built separately via `bunBuildChromiumExtension` / `chromiumExtensionZip`. Keep host grants optional and the Aionify token in trusted extension contexts; do not expose a generic HTTP/message proxy to content scripts.
- The extension build generates its PNG manifest icons from the web app favicon (`frontend/public/favicon.svg`).
- **Database**: PostgreSQL with Flyway migrations and Micronaut Data JDBC for data access
- **Testing**: JUnit 5 with Playwright for E2E tests and Testcontainers for database integration

## Development Workflow

- Follow explicit task instructions and preserve unrelated work. Use `grill-me`
  when an unresolved decision materially affects the work; ask one question at a time.
- Use `product-writing` for user-facing text and documentation. Verify wording
  against the actual behavior, including rendered UI states and accessible names.
- Use `code-review` for substantive changes. Keep the read-only Standards and Spec
  assessments independent and report missing review evidence. For routine
  dependency updates and narrow compatibility fixes that preserve behavior,
  inspect the diff and run targeted checks instead. Use CI for full gates
  it covers. Review substantive tooling, security and behavior changes separately.
- For dependency changes use the focused checks in [development](docs/development.md).
  Review hosted runner notices and trace major version changes into deployment
  examples, including persistent volumes in the E2E Compose template.
- Activate the Temurin JDK pinned in `.sdkmanrc` with `sdk env install` and `sdk env`
  before running Gradle. See [development setup](docs/development.md).
- Keep Gradle dependency verification strict. Check new artifacts against the
  publisher before editing `gradle/verification-metadata.xml`. Exercise Kotlin
  compilation and native Dockerfile generation as described in the development guide.
- Maintain the Testcontainers helper list when library or test code changes
  affect the images used. Keep the tag-only helper overrides on both the `test`
  and `e2eTest` runtime classpaths. Scan helpers and the pinned GraalVM builder.
  Check Playwright and Micronaut themselves; skip separate audits of their
  managed browser and OS downloads and default native images.

<!-- bootstrap:quality -->
## Coverage and learning

- Never store user feedback verbatim or nearly verbatim. Assess correctness, intent, scope and durability first. Record only a reformulated, testable rule where it applies, including in AGENTS.md. Omit personal details and temporary instructions.

- Use `dependency-update` before adding or updating packages or refreshing locks. Select the highest stable direct version. After bootstrap defer third-party releases younger than 72 hours. Verify first-party ownership and all new transitives.
- At task start use `self-adjust`: match the local learning log and shared lessons to the planned work. Apply relevant checks before coding.
- For behavior changes and test reviews use `coverage-review` before implementation and before handoff. Include the risk map, coverage delta and unverified outcomes in Standards and Spec review inputs. Require specific regression evidence, not a passing count.
- On confirmed findings, corrections or repeated friction use `self-learning` and `self-adjust` to fix the cause, verify prevention and identify portable lessons. Revisit findings after review. Keep private evidence local.
- Use `privacy-review` before committing, pushing, opening or editing a PR and publishing artifacts. Check staged content, outgoing history and publication text. Resolve blockers and review ambiguous findings without quoting sensitive data.
<!-- /bootstrap:quality -->

## Build and test commands

### Code Formatting

**CRITICAL: Always format code before committing:**

```bash
./gradlew format
```

This runs:
- `ktlintFormat` for Kotlin code
- `prettierFormat` for frontend code (TypeScript, React, etc.)

The `check` task automatically verifies formatting and will fail if code is not properly formatted.

### Before Pushing Changes

**CRITICAL: This is an unbreakable rule - Always run tests locally before pushing changes:**

Start with the most relevant tests for the files and behavior you changed. Prefer the smallest targeted test set that is likely to catch regressions in the touched area.

Examples:
```bash
./gradlew test --tests "io.orangebuffalo.aionify.SettingsPagePreferencesPlaywrightTest"
./gradlew test --tests "io.orangebuffalo.aionify.domain.UserAdminResourceTest"
```

Run the full build for broad, cross-cutting, or higher-risk changes, and before pushing when targeted coverage is not sufficient:

```bash
./gradlew build --console=plain
```

Targeted test runs ensure:
- The changed area is verified quickly
- Feedback stays fast during development

The full build ensures:
- Code compiles correctly
- All tests pass
- Code is properly formatted
- No regressions are introduced

**You MUST verify the most relevant tests for the changed area before marking any task as complete or ready for review. Never hide failing test results. If tests fail locally, you must fix them before proceeding. Expand to broader coverage when the scope or risk warrants it, and use the full build for broad or high-risk changes.**

For changes that affect Docker packaging, native-image behavior, production startup, authentication bootstrapping, or other production-only behavior, run the E2E tests when Docker is available (the build container provides GraalVM native-image):

```bash
# Build the Docker image (GraalVM native-image runs in the build container)
./gradlew dockerBuildNative

# Run E2E tests
./gradlew e2eTest
```

The E2E tests ensure that:
- The Docker image builds correctly
- The application starts successfully in a production-like environment
- Critical user flows (like login) work end-to-end

The production Dockerfile is generated by Micronaut's `dockerfileNative` task, not maintained under `src/main/docker`. Runtime customization belongs in `tasks.dockerfileNative` in `build.gradle.kts`. The Wolfi runtime uses its existing `nonroot` account with numeric UID/GID `65532:65532`; keep the executable root-owned and verify the runtime identity in `DockerLoginE2ETest`.

### Running Specific Tests

To run a specific test class:
```bash
./gradlew test --tests "io.orangebuffalo.aionify.FrontendPlaywrightTest"
```

### Pull Request Guidelines

**CRITICAL: All pull request titles and commit messages MUST follow Conventional Commits format (every commit message
and PR titel must have one of the standard prefixes).**

Conventional Commits provide a standardized way to communicate the nature of changes.

## Project Structure

- `src/main/kotlin/io/orangebuffalo/aionify/` - Main Kotlin application code
  - `config/` - Configuration classes (e.g., JDBI setup)
  - `domain/` - Domain models and repositories
- `src/test/kotlin/io/orangebuffalo/aionify/` - Unit tests (Micronaut test mode)
- `src/e2eTest/kotlin/io/orangebuffalo/aionify/` - E2E tests (Docker image tests)
- `frontend/` - React frontend application
  - `src/components/ui/` - shadcn-ui components
  - `src/lib/` - Utility functions
- `docs/` - Project documentation
- `.github/workflows/` - CI/CD workflows

## Coding Conventions

### Kotlin/Backend

- Use data classes for domain models annotated with `@MappedEntity` for Micronaut Data
- Use `@Singleton` for dependency injection (Micronaut CDI)
- Use Micronaut Data JDBC with repository interfaces (`@JdbcRepository`)
- Security headers are applied centrally by `config/SecurityHeadersFilter`; endpoint-specific policies must not replace them with weaker values
- Browser JWTs must carry the immutable `userId` and a live PostgreSQL browser session (`sid`). Refresh and SSE tickets inherit the issuing session; only password login may start a new session. Keep address-based abuse controls behind the explicit trusted-proxy boundary.
- Follow Kotlin naming conventions (camelCase for functions/properties)
- All DTOs used in REST endpoints must have `@Introspected` annotation for serialization/validation
- **CRITICAL: All error responses MUST include an `errorCode` field** for frontend internationalization (see UserResource.kt and UserAdminResource.kt for examples)
- **CRITICAL: Always use `TimeService.now()` instead of `Instant.now()`** for testability and consistency

### Public API (`/api/**`)

- All public API endpoints must be in the `io.orangebuffalo.aionify.api` package
- All endpoints must use OpenAPI annotations (`@Operation`, `@ApiResponse`, `@SecurityRequirement`, etc.)
- **CRITICAL: When adding or modifying public API endpoints, always update OpenAPI schema annotations**
  - Use `@Operation` to describe the endpoint
  - Use `@ApiResponse` for all possible response codes (200, 401, 429, etc.)
  - Use `@SecurityRequirement(name = "BearerAuth")` to indicate authentication is required
  - Use `@Tag` to group related endpoints
  - Use `@Schema` on DTOs to describe fields
- Public API uses Bearer token authentication (UserApiAccessToken); users can have multiple named tokens
- Rate limiting is automatically applied (10 failed attempts = 10 minute block)
- OpenAPI schema is available at `/api/schema` without authentication
- **CRITICAL: Public API changes must be backwards-compatible** (additive only) - external clients such as OS wrappers and browser integrations rely on it. Clients are required to ignore unknown fields and event types (see "API Stability" in `docs/public-api.md`)
- Real-time changes are published via the SSE stream at `/api/time-log-entries/events` (`TimeLogEntryEventsApiResource`); reuse `TimeLogEntryEventService` and `SseHeartbeat` for new streams

### Host Bridge (OS Wrappers)

- The host bridge (`frontend/src/lib/host-bridge.ts`, `frontend/src/components/host-bridge/`) is the only integration point between the web app and OS-specific wrappers
- Bridge methods are an explicit allowlist - never add generic proxies (e.g. arbitrary API calls) and never expose the JWT or other session data
- Data, actions and events for wrappers belong to the public API, not the bridge
- Any change to bridge methods, events or payloads must be reflected in `docs/os-wrappers.md`; breaking changes require a new protocol version
- Test bridge behavior with a fake host injected via `page.addInitScript` (see `HostBridgePlaywrightTest`)

### TypeScript/Frontend

- Load the repository's offline `impeccable` skill before UI work and follow
  [UI review](docs/ui-review.md) for visual and browser evidence.

- Use TypeScript with strict mode
- Use shadcn-ui components from `@/components/ui/`
- Use path aliases: `@/components`, `@/lib`, `@/hooks`
- Add `data-testid` attributes to elements that need E2E testing
- Use Tailwind CSS v4 for styling
- **Always use the `apiRequest`, `apiGet`, `apiPost`, `apiPut` helpers from `@/lib/api` for API calls** instead of manual `fetch` calls
- **Use the `FormMessage` component from `@/components/ui/form-message`** for displaying error and success messages
- **CRITICAL: Always translate error messages using `errorCode` from API responses** - check for `errorCode` on error object and translate with `t(\`errorCodes.\${errorCode}\`)` (see EditUserPage.tsx for example)
- **CRITICAL: Never silently log errors with `console.error()` and ignore them** - always propagate errors to the user via state (e.g., `setError()`) or re-throw them. Errors should be handled at the appropriate level (component or page) and displayed to the user.
- **CRITICAL: Always ensure dark mode compatibility for all UI elements**:
  - Add `text-foreground` class to all text elements (headings, labels, spans, paragraphs, loading text, etc.)
  - Add `text-foreground` class to Inputs via className prop
  - Add `text-foreground` class to Buttons with ghost variant via className prop
  - Add `dark` class to DropdownMenuContent (like DialogContent has)
  - All form elements must have explicit text color classes for dark theme compatibility
- **CRITICAL: When changing UI, always take and review screenshots before considering the work complete**:
  - Verify there are no visual issues or styling glitches
  - Verify styling is consistent with the existing app
  - Verify the final result looks elegant on the affected screen sizes
  - Use relevant screenshot review tests and inspect the generated images; see `docs/ui-review.md`

## Testing Guidelines

We focus on UI-level testing using Playwright. The REST API is considered an internal implementation detail.

### Unit Tests (src/test)

Playwright tests should extend `PlaywrightTestBase` which provides:
- Automatic browser lifecycle management
- Trace recording for debugging
- Clean test structure without boilerplate

**CRITICAL Test Transaction Rules:**
- **ALL `@MicronautTest` classes MUST have `transactional = false`** to avoid deadlocks
- **ALL database write operations MUST be wrapped in `testDatabaseSupport.inTransaction {}`**
- This ensures data is committed and visible to HTTP requests from browsers and other connections

**Important Playwright Testing Rules:**
- **Never use `page.waitForTimeout()`, `Thread.sleep()` or similar time-based waits** - these make tests flaky and hide real bugs
- **Always assume test failures are caused by bugs in your code**, not by timing issues or test environment problems
- **Always use Playwright's built-in auto-waiting assertions** like `assertThat().isVisible()`, `assertThat().containsText()`, etc.
- These assertions automatically retry until the condition is met or timeout occurs
- When verifying pagination or table content changes, check actual content (e.g., usernames) not just counts
- **When a test fails, investigate the root cause in your implementation** - check browser console, API responses (logged by PlaywrightTestBase), and component code
- PlaywrightTestBase automatically logs all AJAX requests and responses to help debug API-related issues
- **CRITICAL: When verifying lists, always use Playwright's `containsText()` with arrays** to ensure no extra items appear:
  - ❌ BAD: Check individual items with `isVisible()` and `not().isVisible()` - this misses extra items
  - ❌ BAD: Use `allTextContents()` and compare manually - no auto-waiting, causes flaky tests
  - ✅ GOOD: Use Playwright's built-in `assertThat(locator).containsText(arrayOf("item1", "item2"))`
  - Example: `val items = page.locator("[data-testid^='item-']"); assertThat(items).containsText(arrayOf("expected1", "expected2"))`
  - This pattern has auto-waiting behavior and catches implementation errors where extra items appear on the page
- **CRITICAL: Always verify that elements that should NOT be visible are actually not visible**:
  - When testing a state, verify both what SHOULD be visible AND what should NOT be visible
  - Example: When testing "no token" state, verify generate button IS visible AND token input IS NOT visible
  - This prevents regressions where multiple states show at once
- **CRITICAL: Always verify database state in addition to UI state where applicable**:
  - After operations that modify the database (create, update, delete), verify the database state
  - Wrap database queries in `testDatabaseSupport.inTransaction {}` for proper transaction handling
  - Example: After clicking "Generate", verify token exists in database with correct properties
  - This ensures UI changes are properly persisted and prevents UI-only bugs
- **CRITICAL: Always wait for async UI operations to complete before reading UI state**:
  - When clicking a button that triggers an async API call (e.g., "show token"), wait for the UI to update before reading values
  - Use Playwright assertions to wait for the expected state (e.g., `assertThat(input).not().hasValue("masked")` before reading the actual value)
  - ❌ BAD: `showButton.click(); val value = input.inputValue()` - races with async API call
  - ✅ GOOD: `showButton.click(); assertThat(input).not().hasValue("••••••"); val value = input.inputValue()` - waits for async update
  - This prevents flaky tests where sometimes the old value is read before the async operation completes
- **CRITICAL: ALL tests that use time-dependent data MUST explicitly set their base time**:
  - Every Playwright test that creates time-dependent data (e.g., TimeLogEntry, ActivationToken) must call `setBaseTime()` at the start
  - Never rely on the implicit default time - tests must be explicit about their time context
  - ❌ BAD: Creating `TimeLogEntry(startTime = timeInTestTz("2024-03-16", "03:30"), ...)` without calling `setBaseTime()` first
  - ✅ GOOD: Start test with `val baseTime = setBaseTime("2024-03-16", "03:30")` then create time entries
  - This ensures backend and browser clocks are synchronized and the test's time context is clear
  - Use `setBaseTime(localDate = "2024-03-16")` to only set date (uses default time), or `setBaseTime(localTime = "14:30")` to only set time (uses default date)

Example:
```kotlin
@MicronautTest(transactional = false)  // CRITICAL: Disable test transactions
class MyPlaywrightTest : PlaywrightTestBase() {
    @Inject
    lateinit var userRepository: UserRepository
    
    @Inject
    lateinit var testDatabaseSupport: TestDatabaseSupport
    
    private lateinit var testUser: User

    @BeforeEach
    fun setupTestData() {
        // CRITICAL: Wrap in testDatabaseSupport.inTransaction to commit immediately
        // This makes the data visible to browser HTTP requests
        testUser = testDatabaseSupport.inTransaction {
            userRepository.save(
                User.create(
                    userName = "testuser",
                    passwordHash = BCrypt.hashpw("password", BCrypt.gensalt()),
                    greeting = "Test User",
                    isAdmin = false,
                    locale = Locale.ENGLISH,
                    languageCode = "en"
                )
            )
        }
    }

    @Test
    fun `my test`() {
        // CRITICAL: Set base time for time-dependent tests
        val baseTime = setBaseTime("2024-03-16", "03:30")
        
        page.navigate("/login")
        // Now testUser is visible to login endpoint
    }
}
```

Traces are saved to `build/playwright-traces/` and uploaded as CI artifacts.

### E2E Tests (src/e2eTest)

E2E tests validate the application running in Docker. These tests:
- Use Testcontainers to start the application with Docker Compose
- Test the production Docker image (native binary)
- Validate critical user flows in a production-like environment
- Are located in `src/e2eTest/kotlin`

E2E tests run automatically in CI after the Docker image is built and pushed.

### API Testing Guidelines

API tests should focus on **security** rather than business logic:
- Test that endpoints are properly protected (authentication/authorization)
- Test that users cannot bypass UI restrictions
- Business logic verification is done through Playwright UI tests
-  **Note**: Security enforcement is validated comprehensively in E2E tests with production Docker images. API endpoint tests use HTTP client to verify security at the API level (see UserAdminResourceTest for examples).

Example:
```kotlin
@Test
fun `should prevent self-deletion via API`() {
    // Test business rule that must not be bypassable
    // This is validated in Playwright tests which run against production-like environment
}
```

## Database

- Use Flyway for database migrations (place in `src/main/resources/db/migration/`)
- Use JDBI for database access with Kotlin extensions
- PostgreSQL is the target database
- **Testing**: Local tests use the Testcontainers JDBC URL (`jdbc:tc:postgresql:19.0:///test`) for automatic database provisioning. CI runs the same suite in parallel against one job-scoped PostgreSQL service to avoid Docker network changes interrupting Chromium. `TestPostgresConfigurer` creates a fresh database for each test context when `AIONIFY_TEST_POSTGRES_URL` points to the service's `postgres` database. To reproduce this mode locally, use a disposable PostgreSQL 19.0 instance with a `test` user (password `test`) allowed to create databases. The instance owns cleanup of the test databases when discarded.
