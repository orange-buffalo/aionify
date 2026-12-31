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

Gradle checks artifact SHA-256 hashes against `gradle/verification-metadata.xml`.
For updates, compare the resolved graph with this baseline. Verify new
artifacts against Maven Central or the Gradle Plugin Portal before adding
hashes. Run `./gradlew testClasses e2eTestClasses dockerfileNative` with
strict verification: `help` alone misses the KSP compiler and GraalVM
reachability metadata ZIP. Never replace a mismatched hash to pass a build.

Review Playwright's Chromium and OS downloads separately, along with the local
Testcontainers PostgreSQL URL and Micronaut's native build and runtime images.
The inventory records the Playwright installer and Compose's `${AIONIFY_IMAGE}`
as exceptions. `DockerLoginE2ETest` supplies the application image built by CI.

The runner is inventory-only. It can report eligible releases but cannot
verify candidates, update dependencies, or publish changes. See the
[runner setup guide](../.agents/skills/dependency-update/SETUP.md) before
expanding coverage or configuring automation.
