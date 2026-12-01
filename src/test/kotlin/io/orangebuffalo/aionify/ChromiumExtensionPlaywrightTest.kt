package io.orangebuffalo.aionify

import com.microsoft.playwright.BrowserContext
import com.microsoft.playwright.BrowserType
import com.microsoft.playwright.Page
import com.microsoft.playwright.Playwright
import com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat
import com.microsoft.playwright.options.AriaRole
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.ObjectNode
import java.net.InetSocketAddress
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import javax.imageio.ImageIO

// An isolated browser profile and local HTTP fixtures exercise the extension without Jira or a live Aionify token.
class ChromiumExtensionPlaywrightTest {
    @TempDir
    lateinit var profile: Path

    @Test
    fun `ships app icons at the declared Chromium sizes`() {
        val extension = Path.of(System.getProperty("aionify.chromium.extension.dir"))
        val manifest = JsonMapper().readTree(extension.resolve("manifest.json").toFile())
        val sizes = listOf(16, 32, 48, 128)
        for (size in sizes) {
            val path = manifest.path("icons").path("$size").asString()
            val image = ImageIO.read(extension.resolve(path).toFile())
            assertEquals(size, image.width)
            assertEquals(size, image.height)
        }
        for (size in listOf(16, 32)) {
            assertEquals(manifest.path("icons").path("$size"), manifest.path("action").path("default_icon").path("$size"))
        }
    }

    @Test
    fun `does not save Jira sites when browser access is denied`() {
        val extension = Path.of(System.getProperty("aionify.chromium.extension.dir"))
        Playwright.create().use { playwright ->
            launchExtension(playwright, extension).use { context ->
                val options = context.openExtensionOptions()
                assertThat(options.getByText("No Jira sites have been added yet.")).isVisible()
                assertEquals(emptyList<String>(), options.evaluate("async () => (await chrome.permissions.getAll()).origins"))
                // Simulate declining the native browser dialog, which Playwright cannot interact with.
                options.evaluate(
                    """
                    () => {
                      chrome.permissions.request = async ({ origins }) => {
                        window.requestedOrigins = origins;
                        return false;
                      };
                    }
                    """.trimIndent(),
                )
                options.getByLabel("Jira site address").fill("https://team.atlassian.net")
                options.button("Allow Jira site").click()
                assertThat(options.getByText("Browser access wasn’t granted. No changes were saved.")).isVisible()
                assertThat(options.getByText("No Jira sites have been added yet.")).isVisible()
                assertThat(options.button("Remove https://team.atlassian.net")).hasCount(0)
                assertEquals(listOf("https://team.atlassian.net/*"), options.evaluate("window.requestedOrigins"))
                assertEquals(emptyList<String>(), options.evaluate("async () => (await chrome.permissions.getAll()).origins"))
            }
        }
    }

    @Test
    fun `tracks and styles the current Jira issue on allowed sites only`() {
        val extension = extensionWithFixturePermissions()
        val fixture = checkNotNull(javaClass.getResource("/jira-extension-fixture.html")).readText()
        val active = AtomicReference<String>()
        val stopCalls = AtomicInteger()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val jiraServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { it.respond(200, fixture, "text/html; charset=utf-8") }
        jiraServer.createContext("/") { it.respond(200, fixture, "text/html; charset=utf-8") }
        server.createContext("/api/time-log-entries/") { exchange ->
            if (exchange.requestHeaders.getFirst("Authorization") != "Bearer test-token") {
                exchange.respond(401, "{}")
            } else {
                when (exchange.requestMethod to exchange.requestURI.path.substringAfterLast('/')) {
                    "GET" to "active" -> {
                        val entry = active.get()
                        if (entry == null) {
                            exchange.respond(404, """{"errorCode":"NO_ACTIVE_ENTRY"}""")
                        } else {
                            exchange.respond(200, entry)
                        }
                    }

                    "POST" to "start" -> {
                        val body = exchange.requestBody.bufferedReader().use { it.readText() }
                        active.set(body)
                        exchange.respond(200, body)
                    }

                    "POST" to "stop" -> {
                        stopCalls.incrementAndGet()
                        active.set(null)
                        exchange.respond(200, """{"stopped":true}""")
                    }

                    else -> {
                        exchange.respond(405, "{}")
                    }
                }
            }
        }
        server.start()
        jiraServer.start()
        try {
            val aionifyUrl = "http://127.0.0.1:${server.address.port}"
            val jiraUrl = "http://127.0.0.1:${jiraServer.address.port}"
            Playwright.create().use { playwright ->
                launchExtension(playwright, extension).use { context ->
                    val options = context.openExtensionOptions()
                    assertThat(options.getByText("No Jira sites have been added yet.")).isVisible()
                    options.getByLabel("Aionify URL").fill(aionifyUrl)
                    options.getByLabel("API token", Page.GetByLabelOptions().setExact(true)).fill("test-token")
                    options.button("Save connection").click()
                    assertThat(options.getByText("Aionify connection settings saved.")).isVisible()

                    options.getByLabel("Jira site address").fill(jiraUrl)
                    options.button("Allow Jira site").click()
                    assertThat(options.button("Remove $jiraUrl")).isVisible()
                    assertThat(options.getByLabel("API token", Page.GetByLabelOptions().setExact(true))).hasValue("")
                    options.screenshotForReview("settings")
                    options.setViewportSize(390, 800)
                    options.screenshotForReview("settings-mobile")

                    val jira = context.newPage()
                    jira.navigate("$jiraUrl/browse/PROJ-2?late")
                    assertThat(jira.locator(".aionify-jira-control")).hasCount(0)
                    jira.evaluate("showIssue()")
                    val start = jira.button("Start time tracking")
                    val stop = jira.button("Stop time tracking")
                    assertThat(start).isEnabled()
                    assertThat(stop).hasCount(0)
                    assertThat(jira.locator("#jira-issue-header nav ol > .aionify-jira-control svg")).isVisible()
                    assertThat(start).hasCSS("background-color", "rgba(0, 0, 0, 0)")
                    assertThat(start).hasCSS("border-top-color", "rgba(9, 30, 66, 0.14)")
                    assertThat(start).hasCSS("height", "24px")
                    assertThat(start).hasCSS("font-size", "12px")
                    assertThat(start).hasCSS("font-weight", "400")
                    jira.screenshotForReview("jira-light")
                    start.click()
                    assertThat(stop).isEnabled()
                    assertEquals(
                        """{"title":"PROJ-2 A subtask of PROJ-1","metadata":["jiraIssue=PROJ-2","jiraSite=$jiraUrl"]}""",
                        active.get(),
                    )
                    assertThat(start).hasCount(0)

                    // Jira replaces the issue header and breadcrumb in place and may switch the theme.
                    jira.evaluate("document.documentElement.dataset.colorMode = 'dark'; showIssue()")
                    assertThat(stop).isEnabled()
                    assertThat(jira.locator(".aionify-jira-control")).hasCount(1)
                    jira.mouse().move(0.0, 0.0)
                    assertThat(stop).hasCSS("background-color", "rgba(0, 0, 0, 0)")
                    assertThat(stop).hasCSS("border-top-color", "rgba(166, 197, 226, 0.16)")
                    assertThat(stop).hasCSS("color", "rgb(159, 173, 188)")
                    jira.screenshotForReview("jira-dark")
                    stop.hover()
                    assertThat(stop).hasCSS("background-color", "rgba(161, 189, 217, 0.08)")
                    stop.click()
                    assertThat(start).isEnabled()
                    assertNull(active.get())
                    assertEquals(1, stopCalls.get())

                    jira.evaluate("history.pushState({}, '', '/browse/PROJ-3'); showIssue('PROJ-3', '')")
                    assertThat(start).isEnabled()
                    start.click()
                    assertThat(stop).isEnabled()
                    assertTrue(active.get().contains(""""title":"PROJ-3""""))

                    // A user can start a different timer in Aionify after the button last refreshed.
                    active.set("""{"metadata":["jiraIssue=OTHER-9"]}""")
                    stop.click()
                    assertThat(start).isEnabled()
                    assertEquals(1, stopCalls.get())

                    val unconfigured = context.newPage()
                    unconfigured.navigate("$aionifyUrl/browse/PROJ-2")
                    assertThat(unconfigured.locator(".aionify-jira-control")).hasCount(0)
                    options.button("Remove $jiraUrl").click()
                    assertThat(options.getByText("No Jira sites have been added yet.")).isVisible()
                    assertEquals(0, options.evaluate("async () => (await chrome.scripting.getRegisteredContentScripts()).length"))
                    jira.reload()
                    assertThat(jira.locator(".aionify-jira-control")).hasCount(0)
                }
            }
        } finally {
            jiraServer.stop(0)
            server.stop(0)
        }
    }

    private fun extensionWithFixturePermissions(): Path {
        // Only the isolated test copy pre-grants access to the shared loopback host.
        val extension = Path.of(System.getProperty("aionify.chromium.extension.dir"))
        val copy = Files.createDirectory(profile.resolve("extension"))
        Files.list(extension).use { files -> files.forEach { Files.copy(it, copy.resolve(it.fileName)) } }
        val manifestPath = copy.resolve("manifest.json")
        val mapper = JsonMapper()
        val manifest = mapper.readTree(manifestPath.toFile()) as ObjectNode
        manifest.putArray("host_permissions").add("http://127.0.0.1/*")
        manifest.putArray("optional_host_permissions").add("https://*/*")
        mapper.writeValue(manifestPath.toFile(), manifest)
        return copy
    }

    private fun launchExtension(
        playwright: Playwright,
        extension: Path,
    ): BrowserContext =
        playwright.chromium().launchPersistentContext(
            profile.resolve("browser"),
            BrowserType
                .LaunchPersistentContextOptions()
                .setChannel("chromium")
                .setHeadless(true)
                .setArgs(listOf("--disable-extensions-except=$extension", "--load-extension=$extension")),
        )

    private fun BrowserContext.openExtensionOptions(): Page =
        pages().first().also { options ->
            options.navigate("chrome://extensions/")
            val extensionId =
                options.evaluate(
                    """
                    async () => (await chrome.developerPrivate.getExtensionsInfo({}))
                      .find(extension => extension.name === "Aionify for Jira").id
                    """.trimIndent(),
                )
            options.navigate("chrome-extension://$extensionId/options.html")
        }

    private fun HttpExchange.respond(
        status: Int,
        body: String,
        contentType: String = "application/json",
    ) {
        val bytes = body.toByteArray()
        responseHeaders.set("Content-Type", contentType)
        sendResponseHeaders(status, bytes.size.toLong())
        responseBody.use { it.write(bytes) }
    }

    private fun Page.button(name: String) = getByRole(AriaRole.BUTTON, Page.GetByRoleOptions().setName(name).setExact(true))

    private fun Page.screenshotForReview(name: String) {
        val directory = Path.of("build/ui-review-screenshots/ChromiumExtensionPlaywrightTest/tracking")
        Files.createDirectories(directory)
        screenshot(Page.ScreenshotOptions().setPath(directory.resolve("$name.png")).setFullPage(true))
    }
}
