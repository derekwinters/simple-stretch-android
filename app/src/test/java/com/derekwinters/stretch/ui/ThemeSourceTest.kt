package com.derekwinters.stretch.ui

import com.derekwinters.stretch.store.repoFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Requirement IDs refer to docs/spec/screens.md. HOME-013: the app is drawn in coldfront-ui's
 * theme, and its screens read colours and type from it, not from Material's.
 */
class ThemeSourceTest {

    private val uiDir = repoFile("app/src/main/java/com/derekwinters/stretch/ui")

    private fun uiSources(): Map<String, String> = uiDir.walkTopDown()
        .filter { it.isFile && it.extension == "kt" }
        .associate { it.relativeTo(uiDir).path to it.readText() }

    // HOME-013: the app has no theme of its own and no dynamic colour.
    @Test
    fun theAppHasNoThemeOfItsOwn() {
        assertFalse("ui/theme/ is gone", uiDir.resolve("theme").exists())
        val sources = uiSources() +
            ("MainActivity.kt" to repoFile("app/src/main/java/com/derekwinters/stretch/MainActivity.kt").readText())
        sources.forEach { (path, text) ->
            assertFalse("$path uses dynamic colour", text.contains("dynamicDarkColorScheme") || text.contains("dynamicLightColorScheme"))
            assertFalse("$path builds a Material colour scheme", text.contains("lightColorScheme(") || text.contains("darkColorScheme("))
        }
    }

    // HOME-013: MainActivity wraps the app in ColdfrontTheme with the default Blue accent, named
    // explicitly.
    @Test
    fun theAppIsWrappedInColdfrontThemeInBlue() {
        val activity = repoFile("app/src/main/java/com/derekwinters/stretch/MainActivity.kt").readText()
        assertTrue(activity.contains("ColdfrontTheme(accent = ColdfrontAccent.Blue)"))
    }

    // HOME-013 invariant: no screen reads Material's colours or type, except Home's warning
    // banner's errorContainer fill, which has no role yet.
    @Test
    fun noScreenReadsMaterialColoursOrType() {
        val colourReads = uiSources().flatMap { (path, text) ->
            Regex("""MaterialTheme\.colorScheme\.(\w+)""").findAll(text).map { "$path:${it.groupValues[1]}" }.toList()
        }
        assertEquals(listOf("home/HomeScreen.kt:errorContainer"), colourReads)
        uiSources().forEach { (path, text) ->
            assertFalse("$path reads MaterialTheme.typography", text.contains("MaterialTheme.typography"))
        }
    }
}
