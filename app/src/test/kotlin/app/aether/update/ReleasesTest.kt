package app.aether.update

import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertNotNull
import org.junit.Test

class ReleasesTest {
    private fun release(assets: String) = """
        {
          "tag_name": "v1.2.3",
          "html_url": "https://github.com/zenswiift/Zephyr/releases/tag/v1.2.3",
          "body": "Release notes",
          "draft": false,
          "prerelease": false,
          "assets": [$assets]
        }
    """.trimIndent()

    private fun asset(name: String, url: String = "https://github.com/zenswiift/Zephyr/releases/download/v1.2.3/$name") = """
        {
          "name": "$name",
          "browser_download_url": "$url",
          "size": 1024
        }
    """.trimIndent()

    @Test
    fun prefersZephyrApkWhenReleaseHasMultipleApks() {
        val parsed = Releases.parse(release(listOf(asset("upstream.apk"), asset("Zephyr.v1.2.3.apk")).joinToString(",")))

        assertEquals("Zephyr.v1.2.3.apk", assertNotNull(parsed).apk?.name)
    }

    @Test
    fun acceptsSingleApkEvenWhenItsNameIsNotZephyr() {
        val parsed = Releases.parse(release(asset("app-debug.apk")))

        assertEquals("app-debug.apk", assertNotNull(parsed).apk?.name)
    }

    @Test
    fun doesNotGuessWhenSeveralUnbrandedApksExist() {
        val parsed = Releases.parse(release(listOf(asset("app.apk"), asset("debug.apk")).joinToString(",")))

        assertNotNull(parsed)
        assertNull(parsed.apk)
    }

    @Test
    fun ignoresNonApkAssetsWhenChoosingTheOnlyApk() {
        val assets = listOf(asset("checksums.txt"), asset("release.apk")).joinToString(",")
        val parsed = Releases.parse(release(assets))

        assertEquals("release.apk", assertNotNull(parsed).apk?.name)
    }

    @Test
    fun rejectsNonGithubApkDownloadUrls() {
        val parsed = Releases.parse(release(asset("Zephyr.apk", "https://example.com/Zephyr.apk")))

        assertNotNull(parsed)
        assertNull(parsed.apk)
    }

    @Test
    fun rejectsDraftAndPrereleaseReleases() {
        val draft = release(asset("Zephyr.apk")).replace("\"draft\": false", "\"draft\": true")
        val prerelease = release(asset("Zephyr.apk")).replace("\"prerelease\": false", "\"prerelease\": true")

        assertNull(Releases.parse(draft))
        assertNull(Releases.parse(prerelease))
    }
}
