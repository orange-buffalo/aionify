"""Checks for selectors outside package manifests. Never execute project code."""
import hashlib
import http.client
import io
import json
import os
from pathlib import Path
import re
import subprocess
import zipfile

import pins
from registry import CENTRAL, request, require, timestamp

TESTCONTAINERS = re.compile(r"""^\w+\s*\(\s*["']org\.testcontainers:testcontainers(?=[:'"])""")
KOTLIN_TOKEN = re.compile(r'''"""|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|//|/\*|[{}]''')
COMMENT_TOKEN = re.compile(r"/\*|\*/")
NATIVE_TASK = re.compile(r"\s*tasks\.dockerfileNative\s*\{")


def native_lines(lines):
    """Track literal task blocks without counting braces in strings or comments."""
    depth = comments = 0
    multiline = False
    for number, raw in enumerate(lines, 1):
        opening = NATIVE_TASK.match(raw) if not comments and not multiline else None
        inside = depth or opening
        content = []
        pos = 0
        while pos < len(raw):
            if comments:
                match = COMMENT_TOKEN.search(raw, pos)
                if not match:
                    break
                comments += 1 if match[0] == "/*" else -1
                pos = match.end()
            elif multiline:
                end = raw.find('"""', pos)
                if end < 0:
                    content.append(raw[pos:])
                    break
                multiline = False
                content.append(raw[pos:end + 3])
                pos = end + 3
            else:
                match = KOTLIN_TOKEN.search(raw, pos)
                if not match:
                    content.append(raw[pos:])
                    break
                content.append(raw[pos:match.start()])
                if match[0] == "//":
                    break
                pos = match.end()
                comments = int(match[0] == "/*")
                if not comments:
                    content.append(match[0])
                multiline = match[0] == '"""'
                if match[0] == "{" and (depth or opening and opening.end() == pos):
                    depth += 1
                elif match[0] == "}" and depth:
                    depth -= 1
        if inside and (code := "".join(content).strip()):
            yield number, code


def forwarder_inputs(root, policy):
    """Compose's Socat image is selected by the Testcontainers library."""
    for name in sorted(policy.get("gradle", {}).get("files", [])):
        file = root / name
        if not file.is_relative_to(root) or file.resolve() != file or not file.is_file():
            continue
        for line in file.read_text(errors="replace").splitlines():
            if TESTCONTAINERS.match(line.strip()):
                yield [name, line.strip()]


def local_script(root, repo, url):
    """A same-project @require must name the exact tracked script at an ancestor."""
    if not repo:
        return False
    match = re.fullmatch(r"https://raw\.githubusercontent\.com/" + re.escape(repo)
                         + rf"/({pins.SHA})/([\w./-]+\.js)", url)
    if not match:
        return False
    sha, path = match.groups()
    file = root / path
    if path.startswith("/") or any(part in ("", ".", "..") for part in path.split("/")):
        return False
    try:
        if file.resolve() != file or not file.is_file():
            return False

        def git(*args):
            return subprocess.check_output(["git", "--no-replace-objects", *args], cwd=root,
                                           env=dict(os.environ, GIT_NO_LAZY_FETCH="1"),
                                           stderr=subprocess.DEVNULL, timeout=15)

        git("merge-base", "--is-ancestor", sha, "HEAD")
        entry = git("ls-tree", sha, "--", path)
        return (entry.startswith((b"100644 blob ", b"100755 blob "))
                and git("rev-parse", sha + ":" + path) == git("rev-parse", ":" + path)
                == git("hash-object", "--no-filters", "--", path))
    except (OSError, RuntimeError, subprocess.SubprocessError):
        return False


def inspect(root, path, lines, policy, report):
    """Bind a manual review to the source shape, not its line numbers."""
    suffix = Path(path).suffix
    delivery = policy.get("delivery", {})
    reviews = {}
    header = False
    gradle_file = path.endswith((".gradle", ".gradle.kts"))
    native = dict(native_lines(lines)) if gradle_file else {}
    compose = suffix in (".java", ".kt") and any(
        line.strip().rstrip(";") == "import org.testcontainers.containers.ComposeContainer" for line in lines)

    def record(key, label):
        report.setdefault(key, []).append(dict(path=path, line=number, source=label))

    def review(key, declaration):
        reviews.setdefault(key, []).append((number, declaration))

    for number, raw in enumerate(lines, 1):
        line = raw.strip()
        if path.endswith(".user.js"):
            if line == "// ==UserScript==":
                header = True
            elif line == "// ==/UserScript==":
                header = False
            elif header and (match := re.match(r"//\s*@require\s+(.+)", line)):
                if local_script(root, policy.get("gate", {}).get("repo"), match[1]):
                    record("checkedSources", "Userscript matches the pinned project blob")
                else:
                    record("extensionsNeeded", "Unverified userscript @require")
            continue
        if not line or line.startswith(("#", "//")):
            continue
        if gradle_file:
            if re.match(r"""^\w+\s*\(\s*["']com\.microsoft\.playwright:playwright(?=[:'"])""", line):
                review("playwright-browsers", line)
            if "com.microsoft.playwright.CLI" in line:
                review("playwright-browsers", [line, lines[number].strip() if number < len(lines) else ""])
            if TESTCONTAINERS.match(line):
                review("testcontainers-helpers", line)
            if number in native or re.match(r"(?:graalImage|baseImage)\b", line):
                review("native-images", native.get(number, line))
        if compose and re.search(r"\.withExposedService\s*\(", line):
            review("compose-forwarder", line)
        if re.search(r"(?<![\w:])jdbc:tc:", line):
            match = re.fullmatch(r"""url:\s*(['"]?)jdbc:tc:postgresql:(\d+\.\d+):///[A-Za-z0-9_-]+\1""", line)
            if match and path in delivery.get("postgresJdbc", []):
                report.setdefault("jdbcSelectors", []).append(dict(path=path, line=number, tag=match[2]))
            else:
                record("extensionsNeeded", "Unconfigured or unsupported Testcontainers JDBC image")
    for kind, entries in reviews.items():
        declarations = [value for _, value in entries]
        if kind == "compose-forwarder":
            declarations.extend(forwarder_inputs(root, policy))
        if kind == "native-images":
            declarations.extend(s.strip() for s in lines if re.match(r'\s*id\("io\.micronaut\.', s))
            sdk = root / ".sdkmanrc"
            if delivery.get("sdkman") and sdk.is_file() and not sdk.is_symlink():
                declarations.append(sdk.read_text().strip())
        digest = hashlib.sha256(json.dumps(declarations).encode()).hexdigest()
        finding = dict(path=path, source=kind, line=entries[0][0], fingerprint=digest)
        baseline = policy.get("reviewedSources", {}).get(path, {}).get(kind, {})
        if (baseline.get("fingerprint") == digest and isinstance(baseline.get("check"), str)
                and baseline["check"].strip()):
            report.setdefault("manualSources", []).append(finding)
        else:
            report.setdefault("extensionsNeeded", []).append(finding)


def check_browsers(item):
    """Report packaged browser selectors, without installing or running the driver."""
    version = item["current"]
    try:
        url = f"{CENTRAL}/com/microsoft/playwright/driver/{version}/driver-{version}.jar"
        jar = request(url)
        require(hashlib.sha256(jar).hexdigest() == item["driverHash"], "unverified driver")
        with zipfile.ZipFile(io.BytesIO(jar)) as archive:
            entry = archive.getinfo("driver/package/browsers.json")
            require(entry.file_size <= 1024 * 1024, "oversized browser metadata")
            rows = json.loads(archive.read(entry))["browsers"]
        revisions = {}
        for row in rows:
            if row["installByDefault"]:
                name = row["name"]
                require(name not in revisions and re.fullmatch(r"[a-z0-9-]+", name)
                        and re.fullmatch(r"\d+", row["revision"]), "unexpected browser selector")
                revisions[name] = row["revision"]
        require("chromium" in revisions, "missing browser selector")
        item["browserDefaults"] = revisions
        if item["status"] == "ready":
            item.update(status="audit", reason="review new driver and browser artifacts together")
    except (OSError, http.client.IncompleteRead, ValueError, KeyError, TypeError, zipfile.BadZipFile):
        item.update(status="unknown", reason="missing or unverified Playwright driver metadata")


def align_jdbc(policy, items, report):
    paths = policy.get("delivery", {}).get("postgresJdbc", [])
    if not isinstance(paths, list) or not all(isinstance(path, str) for path in paths):
        raise ValueError("expected a list of JDBC selector paths")
    pg = next((item for item in items if item["id"] == "image:postgres"), None)
    selectors = report.pop("jdbcSelectors", [])
    for path in paths:
        matches = [i for i in selectors if i["path"] == path]
        if not pg or len(matches) != 1 or matches[0]["tag"] != pg["current"]:
            report.setdefault("extensionsNeeded", []).append(
                dict(path=path, source="Expected one JDBC selector matching image:postgres"))
        else:
            report.setdefault("checkedSources", []).append(
                dict(**matches[0], source="JDBC tag matches image:postgres"))
    if pg and paths:
        pg["jdbc"] = True


def check_jdbc(item, cutoff):
    """Check the installed tag too, even when the highest release is a new major."""
    try:
        tag = pins.hub_tag("library/postgres", item["current"])
        item["jdbcTag"] = tag
        if item["status"] == "unknown":
            return
        if tag["identity"] != item["pinned"] or timestamp(tag["published"]) > cutoff:
            item.update(status="audit", reason="JDBC tag digest changed or is still cooling")
        elif item["status"] == "ready":
            item.update(status="audit", reason="update JDBC and pinned images together")
    except (OSError, http.client.IncompleteRead, ValueError, TypeError, KeyError):
        item.update(status="unknown", reason="missing JDBC tag evidence")
