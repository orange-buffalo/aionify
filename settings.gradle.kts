pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("com.gradle.develocity") version ("4.2.2")
}

val javaCandidate = file(".sdkmanrc").readText().trim()
val pin =
    Regex("""java=(\d+(?:\.\d+){0,3})(?:\+(\d+))?-tem""").matchEntire(javaCandidate)
        ?: error("Set java=<version>-tem in .sdkmanrc. Run sdk env install and sdk env.")
val (pinnedVersion, pinnedBuild) = pin.destructured
val runtime = Runtime.version()
val javaVendor = System.getProperty("java.vendor")
val versionMatches = runtime.version() == pinnedVersion.split('.').map(String::toInt).dropLastWhile { it == 0 }
val buildMatches = pinnedBuild.isEmpty() || runtime.build().orElse(0) == pinnedBuild.toInt()
check(javaVendor == "Eclipse Adoptium" && runtime.pre().isEmpty && versionMatches && buildMatches) {
    "Gradle requires Temurin ${javaCandidate.removePrefix("java=")}; found $javaVendor $runtime. Run sdk env install and sdk env."
}

develocity {
    buildScan {
        termsOfUseUrl.set("https://gradle.com/help/legal-terms-of-use")
        termsOfUseAgree.set("yes")
        publishing.onlyIf { System.getenv("CI") != null }
    }
}

rootProject.name = "aionify"
