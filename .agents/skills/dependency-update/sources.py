"""Offline coverage hints, independent of registry lookups and version selection."""
from fnmatch import fnmatchcase
import json
from pathlib import Path
import re

import gradle
import pins


MANIFESTS = {
    "JavaScript": "package.json bun.lock bun.lockb package-lock.json npm-shrinkwrap.json "
                  "yarn.lock pnpm-lock.yaml pnpm-workspace.yaml deno.json* deno.lock",
    "Gradle": "*.gradle *.gradle.kts *.versions.toml gradle-wrapper.properties gradle.lockfile",
    "JVM": "pom.xml maven-wrapper.properties build.sbt deps.edn",
    "Python": "requirements*.txt requirements*.in constraints*.txt pyproject.toml setup.py setup.cfg "
              "uv.lock Pipfile* poetry.lock pdm.lock environment.yml",
    "Go": "go.mod go.sum go.work",
    "Rust": "Cargo.toml Cargo.lock",
    "Ruby": "Gemfile* *.gemspec",
    "Dart": "pubspec.yaml pubspec.lock",
    "PHP": "composer.json composer.lock",
    ".NET": "*.csproj *.fsproj packages.lock.json Directory.Packages.props",
    "native packages": "conanfile.* vcpkg.json Package.swift Package.resolved Podfile*",
    "infrastructure": "*.tf .terraform.lock.hcl Chart.yaml Chart.lock flake.*",
    "toolchain": ".sdkmanrc .tool-versions .nvmrc .*-version mise.toml .mise.toml rust-toolchain*",
    "Git dependency": ".gitmodules",
    "automation": "action.yml action.yaml .gitlab-ci.yml Jenkinsfile",
    "container": "Dockerfile* *.Dockerfile *.dockerfile Containerfile* *compose*.yml *compose*.yaml",
    "unrecognized lockfile": "*.lock *.lockfile *.lock.json *-lock.*",
}
INSTALL = re.compile(r"\b(?:curl|wget|bunx|npx|gh release download|docker (?:pull|run)|"
                      r"(?:apt(?:-get)?|dnf|yum|pip3?|uv pip|npm|pnpm|yarn|bun|go|cargo) "
                      r"(?:install|add|i|get)|apk add)\b")
RUNNER = re.compile(r"ubuntu-\d{2}\.\d{2}(?:-arm)?|windows-\d{4}(?:-arm|-vs\d{4})?"
                    r"|macos-\d{2}(?:-intel|-large|-xlarge)?")


def record(report, path, source, line=None):
    gap = dict(path=path, source=source)
    if line:
        gap["line"] = line
    gaps = report.setdefault("extensionsNeeded", [])
    if gap not in gaps:
        gaps.append(gap)


def inputs(policy):
    paths = {str(Path(base) / file) for base in policy.get("bun", [])
             for file in ("package.json", "bun.lock")}
    config = policy.get("gradle", {})
    paths.update(config.get("files", []))
    if config.get("wrapper"):
        paths.add(gradle.WRAPPER)
    delivery = policy.get("delivery", {})
    paths.update(delivery.get("workflows", []))
    if delivery.get("sdkman"):
        paths.add(".sdkmanrc")
    return paths


def trusted_playwright(lines, number, with_deps):
    """Recognize only reviewed Chromium installs using pinned Playwright Java."""
    if number < 2:
        return
    if not any(re.fullmatch(r'testImplementation\("com\.microsoft\.playwright:playwright:'
                            + gradle.VERSION + r'"\)', line.strip()) for line in lines):
        return
    cli = 'mainClass.set("com.microsoft.playwright.CLI")'
    step = [line.strip() for line in lines[number - 2:number + 1]]
    if step == ["classpath = sourceSets.test.get().runtimeClasspath", cli,
                'args("install", "--only-shell", "chromium")']:
        return "Chromium headless shell via pinned Playwright Java"
    if with_deps and step == ["classpath = playwrightConfig", cli,
                              'args("install", "--with-deps", "chromium")'] and re.search(
            r"^val playwrightConfig by configurations\.creating \{\s*"
            r"extendsFrom\(configurations\.testImplementation\.get\(\)\)\s*\}$", "\n".join(lines), re.M):
        return "Chromium and OS dependencies via pinned Playwright Java"


def task_files(lines, number, line):
    # Gradle task inputs are not file-based dependency declarations.
    return (number > 1 and lines[number - 2].strip() == "inputs"
            and re.fullmatch(r'\.files\((?:[^()]|fileTree\("[\w./-]+"\))*\)', line))


def inspect(root, files, policy, report):
    configured = inputs(policy)
    delivery = policy.get("delivery", {})
    for path in sorted(files):
        file = root / path
        name = file.name
        userscript = name.endswith(".user.js")
        workflow = path.startswith(".github/workflows/") and file.suffix in (".yaml", ".yml")
        kind = "GitHub Actions" if workflow else next((
            label for label, patterns in MANIFESTS.items()
            if any(fnmatchcase(name, pattern) for pattern in patterns.split())), None)
        images = [spec for spec in delivery.get("images", []) if spec["path"] == path]
        local = delivery.get("composeBuildOutputs", {}).get(path)
        if not (kind == "container" and "compose" in name and file.suffix in (".yml", ".yaml")
                and isinstance(local, str) and re.fullmatch("[A-Z_][A-Z0-9_]*", local)):
            local = None
        if kind and path not in configured and not (kind == "container" and (images or local)):
            record(report, path, kind)
        if name in (".npmrc", ".yarnrc.yml"):
            record(report, path, "registry configuration")
        if not (kind in ("container", "Gradle", "GitHub Actions", "automation") or path in configured or images
                or userscript
                or name in ("gradle.properties", "bunfig.toml", "Makefile")
                or file.suffix in (".sh", ".bash", ".java", ".kt", ".yml", ".yaml", ".mdx")):
            continue
        if file.is_symlink() or not file.is_file():
            record(report, path, "unreadable or linked input")
            continue
        try:
            text = file.read_text(errors="replace")
        except OSError:
            record(report, path, "unreadable or linked input")
            continue
        if name == "package.json":
            try:
                manifest = json.loads(text)
            except ValueError:
                record(report, path, "invalid manifest")
                continue
            if not isinstance(manifest, dict):
                record(report, path, "invalid manifest")
                continue
            for key in ("workspaces", "overrides", "peerDependencies", "resolutions", "packageManager",
                        "engines", "patchedDependencies", "bundledDependencies"):
                if manifest.get(key):
                    record(report, path, "package.json " + key)
        if name in ("bun.lock", "bun.lockb"):
            continue
        stages = {"scratch"}
        lines = text.splitlines()
        userscript_header = False
        for number, raw in enumerate(lines, 1):
            line = raw.strip()
            if userscript:
                # Metadata declarations are comments, but script body comments aren't dependencies.
                if line == "// ==UserScript==":
                    userscript_header = True
                elif userscript_header and line == "// ==/UserScript==":
                    break
                elif userscript_header and re.match(r"//\s*@require\s+\S", line):
                    record(report, path, "Userscript @require dependency requires manual review", number)
                continue
            if not line or line.startswith(("#", "//")):
                continue

            def gap(label):
                record(report, path, label, number)

            def accepted(label):
                report.setdefault("acceptedSources", []).append(dict(path=path, line=number, source=label))

            if path == ".sdkmanrc" and not re.fullmatch(rf"java={pins.SDK}", raw):
                gap("unsupported SDKMAN entry")
            if (workflow or name in ("action.yml", "action.yaml")) and re.match(
                    r"""(?:-\s+)?(?:uses|'uses'|"uses")\s*:""", line):
                match = re.search(r"uses: +([\w.-]+/[\w.-]+)(?:/[\w.-]+)*@"
                                  rf"(?:{pins.SHA} # )?v{pins.SEMVER}$", line)
                if not match or match[1] not in delivery.get("actions", []) or path not in delivery.get("workflows", []):
                    gap("unconfigured or unsupported action")
            if workflow:
                tool = re.match(r"([\w-]+)-version:", line)
                if tool and not (tool[1] in ("java", "bun") and f"/setup-{tool[1]}@" in text):
                    gap("workflow toolchain")
                selector = re.match(r"""(?:runs-on|'runs-on'|"runs-on")\s*:\s*(.*)""", line)
                if selector:
                    value = re.split(r"\s+#", selector[1], maxsplit=1)[0]
                    literal = re.fullmatch(r"""(['"]?)([\w.-]+)\1""", value)
                    if literal and RUNNER.fullmatch(literal[2]):
                        report.setdefault("runnerLabels", []).append(
                            dict(path=path, line=number, label=literal[2]))
                    elif "-latest" in value:
                        gap("floating CI runner")
                    elif not literal or literal[2] != "self-hosted":
                        gap("unrecognized CI runner selector")
            if name == "gradle.properties" and re.match(r"org\.gradle\.java\.installations\.auto-download\s*=\s*true", line):
                gap("automatic JDK provisioning")
            if name == "bunfig.toml" and re.search(r"\b(?:registry|scopes)\b", line):
                gap("Bun registry override")
            if kind == "Gradle":
                if re.match(r"^tasks\.dockerfileNative\s*\{", line):
                    gap("Review base images in the generated Micronaut native Dockerfile")
                elif re.match(r"""^\w+\s*\(\s*["']org\.testcontainers:testcontainers(?=[:'"])""", line):
                    gap("Testcontainers runtime helper images require manual review")
                elif re.match(r"""^\w+\s*\(\s*["']com\.microsoft\.playwright:playwright(?=[:'"])""", line):
                    gap("Playwright Java runtime browser downloads require manual review")
            if (file.suffix in (".java", ".kt") and re.search(r"\.withExposedService\s*\(", line)
                    and re.search(r"^import org\.testcontainers\.containers\.ComposeContainer;?$", text, re.M)):
                gap("Testcontainers Compose port-forwarding image requires manual review")
            if path in policy.get("gradle", {}).get("files", []):
                if re.search(r"\b(?:(?:maven|ivy)\s*[{(]|mavenLocal\(|google\(|flatDir|jcenter\()", line):
                    gap("additional Gradle repository")
                if (re.search(r"\b(?:alias|includeBuild)\(|\blibs\.", line)
                        or (re.search(r"\b(?:files|fileTree)\(", line) and not task_files(lines, number, line))
                        or (re.match(r"^kotlin\(.+\)\s+version", line) and not re.fullmatch(gradle.PLUGIN, line))):
                    gap("indirect Gradle declaration")
                if re.match(r"\w*(?:implementation|api|runtimeOnly|compileOnly|kapt|classpath|annotationProcessor)\(",
                            line, re.I) and not re.match(r'^\w+\((?:platform\()?"[\w.-]+:[\w.-]+(?::'
                                                        + gradle.VERSION + r')?"\)', line):
                    gap("computed Gradle dependency")
                if "com.microsoft.playwright.CLI" in line and '"install"' in text:
                    if label := trusted_playwright(lines, number, policy["gradle"].get("playwrightWithDeps") is True):
                        accepted(label)
                        record(report, path, "Playwright-managed Chromium artifacts require manual review", number + 1)
                    else:
                        gap("Playwright browser download")
                    if number < len(lines) and re.match(r'args\("install",\s*"--with-deps"\s*[,)]', lines[number].strip()):
                        record(report, path, "Playwright-managed OS packages require manual review", number + 1)
            stage = re.match(r"FROM\s+(?:--platform=\S+\s+)?(\S+)(?:\s+AS\s+(\S+))?", line, re.I) \
                if kind == "container" else None
            if kind == "container":
                if "compose" in name and re.match(r"""(?:build|'build'|"build")\s*:""", line):
                    gap("unreviewed Compose build context")
                copy = re.search(r"^COPY\s+.*?--from=(\S+)", line, re.I)
                if copy and not copy[1].isdigit() and copy[1] not in stages:
                    gap("external COPY image")
                if re.match(r"ADD\s+.*(?:https?://|git@)", line, re.I):
                    gap("external ADD download")
            ref = re.match(r"""(?:image\s*[:=]|container:)\s*["']?([^"'\s]+)""", line)
            if re.search(r"(?<![\w:])jdbc:tc:", line):
                gap("Testcontainers JDBC image requires manual review")
            elif stage or ref or "@sha256:" in line or "DockerImageName.parse(" in line:
                value = (stage or ref)[1] if stage or ref else line
                if local and line == "image: ${" + local + "}":
                    accepted("Local Compose build output")
                elif (value not in stages and not value.startswith("ghcr.io/" + policy.get("gate", {}).get("repo", "") + ":${")
                        and not any(re.search(r"(?<![\w./-])" + re.escape(spec["name"])
                                              + r"(?::[\w.-]+)?@" + pins.DIGEST, value) for spec in images)):
                    gap("unmanaged image")
                if stage and stage[2]:
                    stages.add(stage[2])
            if (workflow or kind in ("container", "automation", "Gradle") or file.suffix in (".sh", ".bash")
                    or name in ("Makefile", "package.json")) and INSTALL.search(line):
                if workflow and line == "curl -fsSL 'https://get.sdkman.io?ci=true' | bash":
                    accepted("Unpinned SDKMAN CI installer")
                elif not (re.fullmatch(r"(?:RUN |run: )?bun install --frozen-lockfile", line)
                          or (workflow and line.startswith(("gh release download 'jdk-", "gh release download 'bun-v")))):
                    gap("external install or download")
