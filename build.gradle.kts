import java.time.Duration

plugins {
    kotlin("jvm") version "2.5.0"
    kotlin("plugin.allopen") version "2.5.0"
    id("com.google.devtools.ksp") version "2.3.16"
    id("io.micronaut.application") version "5.1.0"
    id("io.micronaut.docker") version "5.1.0"
    id("org.jlleitschuh.gradle.ktlint") version "15.0.1"
    id("com.github.jmongard.git-semver-plugin") version "0.20.0"
}

val micronautVersion: String by project

group = "io.orange-buffalo"

semver {
    createReleaseTag = true
    releaseTagNameFormat = "v%s"
}
val ver = semver.version
allprojects {
    version = ver
}

repositories {
    mavenCentral()
}

dependencies {
    // Micronaut core
    implementation("io.micronaut:micronaut-http-server-netty")
    implementation("io.micronaut.kotlin:micronaut-kotlin-runtime")
    implementation("io.micronaut:micronaut-jackson-databind")
    implementation("io.micronaut.serde:micronaut-serde-jackson") // Required for native image serialization
    implementation("org.jetbrains.kotlin:kotlin-stdlib-jdk8")
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("io.micronaut.reactor:micronaut-reactor") // For reactive filters

    // Database persistence with Micronaut Data JDBC
    implementation("io.micronaut.sql:micronaut-jdbc-hikari")
    implementation("io.micronaut.flyway:micronaut-flyway")
    implementation("io.micronaut.data:micronaut-data-jdbc")
    implementation("org.postgresql:postgresql")
    implementation("org.flywaydb:flyway-database-postgresql")

    // Micronaut annotation processors
    ksp("io.micronaut:micronaut-inject-kotlin") // CRITICAL: For @Controller, @Singleton, etc.
    ksp("io.micronaut.data:micronaut-data-processor")
    ksp("io.micronaut:micronaut-http-validation")
    ksp("io.micronaut.serde:micronaut-serde-processor")
    ksp("io.micronaut.validation:micronaut-validation-processor")

    // Security - JWT authentication
    implementation("io.micronaut.security:micronaut-security-jwt")
    implementation("org.mindrot:jbcrypt:0.4")

    // Validation
    implementation("io.micronaut.validation:micronaut-validation")
    implementation("jakarta.validation:jakarta.validation-api")

    // OpenAPI / Swagger
    implementation("io.micronaut.openapi:micronaut-openapi")
    ksp("io.micronaut.openapi:micronaut-openapi")
    implementation("tools.jackson.dataformat:jackson-dataformat-yaml")

    // Logging
    implementation("ch.qos.logback:logback-classic")
    runtimeOnly("org.yaml:snakeyaml")

    testImplementation("io.micronaut.test:micronaut-test-junit5")
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("com.microsoft.playwright:playwright:1.66.1")
    testImplementation("io.micronaut.test:micronaut-test-rest-assured")
    testImplementation("io.micronaut:micronaut-http-client")
    testImplementation("io.rest-assured:rest-assured")
    testImplementation("io.rest-assured:kotlin-extensions")
    testImplementation("org.testcontainers:testcontainers:2.0.5")
    testImplementation("org.testcontainers:testcontainers-postgresql:2.0.5")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter:2.0.5")
    testImplementation("org.awaitility:awaitility-kotlin:4.4.1")
}

// E2E tests source set
sourceSets {
    create("e2eTest") {
        kotlin {
            srcDir("src/e2eTest/kotlin")
        }
        resources {
            srcDir("src/e2eTest/resources")
        }
        compileClasspath += sourceSets.main.get().output + configurations.testRuntimeClasspath.get()
        runtimeClasspath += output + compileClasspath
    }
}

// E2E test dependencies
val e2eTestImplementation by configurations.getting {
    extendsFrom(configurations.testImplementation.get())
}

tasks.named<ProcessResources>("processE2eTestResources") {
    // E2E has its own runtime classpath; share only the helper image overrides.
    from("src/test/resources/testcontainers.properties")
}

dependencies {
    e2eTestImplementation("org.testcontainers:testcontainers:2.0.5")
    e2eTestImplementation("org.testcontainers:testcontainers-junit-jupiter:2.0.5")
    e2eTestImplementation("com.microsoft.playwright:playwright:1.66.1")
    e2eTestImplementation("org.junit.jupiter:junit-jupiter:6.1.3")
    e2eTestImplementation("org.junit.platform:junit-platform-launcher:6.1.3")
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(Runtime.version().feature())
        vendor = JvmVendorSpec.ADOPTIUM
    }
}

micronaut {
    version.set(micronautVersion)
    runtime("netty")
    testRuntime("junit5")
    processing {
        incremental(true)
        annotations("io.orangebuffalo.aionify.*")
    }
}

val dockerImage = "ghcr.io/orange-buffalo/aionify:${project.version}"
tasks.dockerfileNative {
    graalImage.set("ghcr.io/graalvm/native-image-community@sha256:7d303a2e4e267a65d26bb1f5df5ea647ce24f158b4ec2f908a661928b6764e3a")
    // wolfi-base provides this nonroot account. Use numeric IDs for container policy checks.
    // Keep the executable root-owned so the runtime user cannot modify it.
    user("65532:65532")
}
tasks.dockerBuildNative {
    images.set(listOf(dockerImage))
}
tasks.dockerPushNative {
    images.set(listOf(dockerImage))
}

application {
    mainClass.set("io.orangebuffalo.aionify.Application")
}

tasks.withType<Test> {
    useJUnitPlatform()
    testLogging {
        events("passed", "skipped", "failed", "standardOut", "standardError")
    }

    // Global test timeout: 15 minutes
    timeout.set(Duration.ofMinutes(15))

    // Enable parallel test execution based on available CPUs, capped at 4 forks
    val availableProcessors = Runtime.getRuntime().availableProcessors()
    maxParallelForks = minOf(availableProcessors, 4)

    // Log the fork configuration
    doFirst {
        logger.lifecycle("Running tests with maxParallelForks = $maxParallelForks (available processors: $availableProcessors)")
    }

    // Configure inputs to invalidate cache when test files change
    // This ensures new test classes are detected and cache is invalidated
    inputs
        .files(sourceSets["test"].allSource)
        .withPropertyName("testSourceFiles")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}

allOpen {
    annotation("io.micronaut.aop.Around")
    annotation("jakarta.inject.Singleton")
    annotation("io.micronaut.data.annotation.Repository")
    annotation("io.micronaut.http.annotation.Controller")
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_25
        javaParameters = true
    }
}

// Ktlint configuration
ktlint {
    version.set("1.8.0")
    android.set(false)
    ignoreFailures.set(false)
    reporters {
        reporter(org.jlleitschuh.gradle.ktlint.reporter.ReporterType.PLAIN)
        reporter(org.jlleitschuh.gradle.ktlint.reporter.ReporterType.CHECKSTYLE)
    }
}

// Make check task depend on ktlint check
tasks.named("check") {
    dependsOn("ktlintCheck")
}

// Frontend build tasks using Bun
tasks.register<Exec>("bunInstall") {
    workingDir = file("frontend")
    commandLine("bun", "install", "--frozen-lockfile")

    // Define inputs and outputs for incremental build support
    inputs
        .files("frontend/package.json", "frontend/bun.lock", "frontend/bunfig.toml")
        .withPropertyName("packageFiles")
        .withPathSensitivity(PathSensitivity.RELATIVE)

    outputs
        .dir("frontend/node_modules")
        .withPropertyName("nodeModules")
}

tasks.register<Exec>("bunBuild") {
    workingDir = file("frontend")
    commandLine("bun", "run", "build")
    dependsOn("bunInstall")

    // Define inputs and outputs for incremental build support
    inputs
        .files("frontend/package.json", "frontend/bun.lock")
        .withPropertyName("packageFiles")
        .withPathSensitivity(PathSensitivity.RELATIVE)

    inputs
        .file("frontend/build.ts")
        .withPropertyName("buildScript")
        .withPathSensitivity(PathSensitivity.RELATIVE)

    inputs
        .file("frontend/tsconfig.json")
        .withPropertyName("tsconfig")
        .withPathSensitivity(PathSensitivity.RELATIVE)

    inputs
        .file("frontend/components.json")
        .withPropertyName("componentsConfig")
        .withPathSensitivity(PathSensitivity.RELATIVE)

    inputs
        .dir("frontend/src")
        .withPropertyName("sourceFiles")
        .withPathSensitivity(PathSensitivity.RELATIVE)

    inputs
        .dir("frontend/public")
        .withPropertyName("publicFiles")
        .withPathSensitivity(PathSensitivity.RELATIVE)
        .optional()

    outputs
        .dir("frontend/dist")
        .withPropertyName("distDirectory")
}

val chromiumExtensionDir = layout.buildDirectory.dir("chromium-extension/unpacked")
val bunBuildChromiumExtension by tasks.registering(Exec::class) {
    description = "Build the unpacked Aionify Chromium extension"
    group = "build"
    dependsOn("bunInstall")
    workingDir = file("frontend")
    commandLine(
        "bun",
        "run",
        "extension/build.ts",
        chromiumExtensionDir.get().asFile.absolutePath,
        project.version.toString(),
    )
    inputs.property("extensionVersion", project.version.toString())
    inputs
        .files("frontend/package.json", "frontend/bun.lock", "frontend/tsconfig.json", "frontend/public/favicon.svg")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir("frontend/extension").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir("frontend/src").withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.dir(chromiumExtensionDir)
}

tasks.register<Zip>("chromiumExtensionZip") {
    description = "Package the Chromium extension for GitHub Releases"
    group = "distribution"
    dependsOn(bunBuildChromiumExtension)
    from(chromiumExtensionDir)
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
    archiveFileName.set("aionify-chromium-extension-${project.version}.zip")
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

tasks.test {
    dependsOn(bunBuildChromiumExtension)
    inputs.dir(chromiumExtensionDir).withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("aionify.chromium.extension.dir", chromiumExtensionDir.get().asFile.absolutePath)
}

// Prettier tasks for frontend code formatting
tasks.register<Exec>("prettierCheck") {
    description = "Check frontend code formatting with Prettier"
    group = "verification"
    workingDir = file("frontend")
    commandLine("bun", "run", "format:check")
    dependsOn("bunInstall")
}

tasks.register<Exec>("prettierFormat") {
    description = "Format frontend code with Prettier"
    group = "formatting"
    workingDir = file("frontend")
    commandLine("bun", "run", "format")
    dependsOn("bunInstall")
}

tasks.register<Exec>("bunTest") {
    description = "Run frontend unit tests with Bun"
    group = "verification"
    workingDir = file("frontend")
    commandLine("bun", "test")
    dependsOn("bunInstall")

    inputs
        .files(fileTree("frontend/src"), fileTree("frontend/extension"))
        .withPropertyName("frontendSourceFiles")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}

// Make check task depend on prettier check
tasks.named("check") {
    dependsOn("prettierCheck", "bunTest")
}

// Combined formatting task
tasks.register("format") {
    description = "Format all code (Kotlin and frontend)"
    group = "formatting"
    dependsOn("ktlintFormat", "prettierFormat")
}

tasks.named("processResources") {
    dependsOn("bunBuild")
}

// Copy frontend dist to META-INF/resources
tasks.named<ProcessResources>("processResources") {
    from("frontend/dist") {
        into("META-INF/resources")
    }
}

// Playwright browser installation task
val playwrightConfig by configurations.creating {
    extendsFrom(configurations.testImplementation.get())
}

tasks.register<JavaExec>("installPlaywrightBrowsers") {
    classpath = playwrightConfig
    mainClass.set("com.microsoft.playwright.CLI")
    args("install", "--with-deps", "chromium")
}

// E2E test task
val e2eTest by tasks.registering(Test::class) {
    description = "Runs E2E tests against Docker image"
    group = "verification"

    testClassesDirs = sourceSets["e2eTest"].output.classesDirs
    classpath = sourceSets["e2eTest"].runtimeClasspath

    // Must run after the image is built
    mustRunAfter(tasks.build)

    // Pass the Docker image tag to tests via system property
    // Check is deferred to execution time via doFirst
    doFirst {
        val targetImage = System.getProperty("aionify.docker.image") ?: dockerImage
        systemProperty("aionify.docker.image", targetImage)
    }

    useJUnitPlatform()

    // Generate test reports
    reports {
        html.required.set(true)
        junitXml.required.set(true)
    }

    testLogging {
        events("passed", "skipped", "failed", "standardOut", "standardError")
    }
}
