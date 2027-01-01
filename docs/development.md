# Development setup

Install SDKMAN, Bun, and Docker. From the repository root, activate the JDK
in `.sdkmanrc` and run the build:

```sh
sdk env install
sdk env
./gradlew build
```

Run `sdk env` in each new shell or configure your IDE to use the same Temurin
JDK for Gradle. Docker is required for tests that start PostgreSQL.

## Agent workflows

Start with [AGENTS.md](../AGENTS.md). The repository ships review, coverage,
writing, learning, UI, and dependency skills in `.agents/skills/`. OpenCode
review roles are in `.opencode/agents/`. [UI review](ui-review.md) explains
how to capture Playwright screenshots alongside functional tests.

Before sharing changes, use the [privacy review skill](../.agents/skills/privacy-review/SKILL.md)
to check staged files, outgoing commits, and publication text. To scan staged files:

```sh
python3 -IB .agents/skills/privacy-review/scan.py --staged
```

## Dependency maintenance

Use the [dependency-update skill](../.agents/skills/dependency-update/SKILL.md)
for manual updates. Check third-party packages and new transitive dependencies
against the 72-hour minimum before updating the lock. Normal
Gradle builds install the existing Bun lock without rewriting it.

CI uses [ci-actions](https://github.com/orange-buffalo/ci-actions) to install
the JDK from `.sdkmanrc` and verify Bun against the workflow's SHA-256.
Pin both actions to the same release commit. Verified first-party releases
can be used immediately. The 72-hour minimum still applies to Bun and Temurin.

To list covered dependencies locally, then check release eligibility against
public registries (the scan requires an authenticated GitHub CLI):

```sh
python3 -B .agents/skills/dependency-update/update.py inventory
python3 -B .agents/skills/dependency-update/update.py scan
```

The inventory covers frontend packages, the SDKMAN JDK, CI actions, Bun,
the shared PostgreSQL image in CI and E2E Compose, and Gradle pins. These
include the wrapper, plugins, explicit library versions, ktlint and the
Micronaut platform in `gradle.properties`. Check the inventory IDs and
paths when adding a build or test input.
Check `runnerLifecycle` in the live scan for runner availability and
retirement announcements. Investigate warnings before changing an OS line.
Use the focused checks below for the affected dependencies and let CI
run the full suite unless a specific local risk requires broader testing.

Gradle checks artifact SHA-256 hashes against `gradle/verification-metadata.xml`.
For updates, compare the resolved graph with this baseline. Verify new
artifacts against Maven Central or the Gradle Plugin Portal before adding
hashes. Run `./gradlew testClasses e2eTestClasses dockerfileNative` with
strict verification: `help` alone misses the KSP compiler and GraalVM
reachability metadata ZIP. Never replace a mismatched hash to pass a build.

The inventory lists verified local selectors under `checkedSources`.
Review new or changed declarations under `extensionsNeeded`. The live scan
lists eligible image changes that need code edits in `agentUpdates`. A failed
registry lookup defers that dependency until evidence is available.

- `installPlaywrightBrowsers` in `build.gradle.kts` runs Playwright's
  `install --with-deps chromium`. It installs Chromium and its headless
  shell and selects OS packages for the runner. CI skips browser downloads
  during the tests after that install. Locally, the Playwright Java
  dependencies can also download the driver's default browser set when
  `Playwright.create()` first runs without `PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD`.
  Check Playwright itself. Its browsers and OS packages inherit its cooldown
  and are exempt from separate checks and audits.
- `delivery.testcontainers` in `.agents/dependencies.json` records the helper
  tags selected by Testcontainers and their Docker Hub digests. The scanner
  checks Ryuk, Alpine for conditional Docker host discovery, and the Socat
  forwarder used by `DockerLoginE2ETest`. Update Alpine and Socat in
  `src/test/resources/testcontainers.properties` and in the inventory together.
  The `test` and `e2eTest` runtimes both load that file. Use `name:tag` in the
  properties file: Testcontainers 2.0.5 rejects `name:tag@sha256:…`. Keep the
  digest in the inventory for registry verification; it doesn't pin runtime
  pulls. Review selector changes before refreshing `selectors` from the
  inventory. Run `./gradlew e2eTest --tests '*TestcontainersHelperImagesTest'`
  to check image selection without Docker. When changing Socat, also run
  `DockerLoginE2ETest` with the app image available to exercise Compose.
- `src/test/resources/application-test.yml` selects local PostgreSQL by a
  Testcontainers JDBC tag. The inventory checks tag alignment with CI and
  E2E. The live scan checks the current tag's digest and age. When changing it, run a
  database-backed test without `AIONIFY_TEST_POSTGRES_URL`; CI's service
  overrides the local selector. For example:

  ```sh
  env -u AIONIFY_TEST_POSTGRES_URL ./gradlew test --tests '*TimeLogEntryRepositoryTest'
  ```

  Confirm the test ran against the selected tag. For major changes, check
  `majorReviews` and [the deployment guide](deployment.md#running-with-docker-compose).
  Users copy the E2E Compose file for production. Verify commented volume
  mounts, `PGDATA` and instructions for migrating existing databases.
- `tasks.dockerfileNative` in `build.gradle.kts` pins the GraalVM builder
  digest. The scanner checks the Java 25, Oracle Linux 9 release line on
  GHCR. Update the digest and its `delivery.images` tag together, then run
  `dockerBuildNative` and `e2eTest`. The default Wolfi runtime image follows
  Micronaut and needs no separate audit.
- The GitHub and Jira scripts in `supplements/integrations/` use Tampermonkey's
  `@require` to load the Aionify engine from a pinned commit. The scripts'
  `@downloadURL` and `@updateURL` still point to `main` so Tampermonkey can
  discover wrapper updates. When updating the engine, review the intended
  commit, update both `@require` URLs, increment both wrapper `@version`
  values, and test both scripts with that engine revision. The inventory
  compares each pinned ancestor's engine with the index and working copy.
  Run it with the referenced commits available locally.

Apply the 72-hour minimum to each independently selected third-party image
using its own registry evidence.

The runner is inventory-only. It can report eligible releases but cannot
verify candidates, update dependencies, or publish changes. See the
[runner setup guide](../.agents/skills/dependency-update/SETUP.md) before
expanding coverage or configuring automation.
