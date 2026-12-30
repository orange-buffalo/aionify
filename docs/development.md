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

## Dependency maintenance

Use the [dependency-update skill](../.agents/skills/dependency-update/SKILL.md)
for manual updates. Review the exact package releases and any new transitive
dependencies against the 72-hour minimum before updating the lock. Normal
Gradle builds install the existing Bun lock without rewriting it.

To inspect the Bun dependencies and the pinned JDK locally:

```sh
python3 -B .agents/skills/dependency-update/update.py inventory
```

The runner reports uncovered inputs separately. Review Gradle dependencies,
GitHub Actions, CI tools, and container images manually. The repository's
runner configuration is inventory-only: it has no build gate, schedule, or
publication setup. Before enabling automated updates, follow the
[runner setup guide](../.agents/skills/dependency-update/SETUP.md) to review
the Gradle verification baseline and configure CI and delivery coverage.
