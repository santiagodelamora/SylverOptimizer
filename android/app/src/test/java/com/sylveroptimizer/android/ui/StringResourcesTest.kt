package com.sylveroptimizer.android.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * UI texts live in res/values/strings.xml (Spanish, the default language) and res/values-en/strings.xml
 * (English). Every text must exist in both with the same placeholders.
 */
class StringResourcesTest {

    private val spanish = loadStringResources("values")
    private val english = loadStringResources("values-en")

    /** %1$s, %2$.1f, %d...; %% (a percent sign) does not count. */
    private val placeholder = Regex("""%(\d+\$)?[-#+ 0,(]*\d*(\.\d+)?[a-zA-Z]""")

    private fun placeholders(text: String): List<String> =
        placeholder.findAll(text.replace("%%", "")).map { it.value }.sorted().toList()

    @Test
    fun everyTranslatableTextExistsInSpanishAndEnglish() {
        val translatable = spanish.filterValues { it.translatable }.keys

        assertEquals(emptySet<String>(), translatable - english.keys)
        assertEquals(emptySet<String>(), english.keys - translatable)
        english.forEach { (name, entry) -> assertTrue(name, entry.text.isNotBlank()) }
    }

    @Test
    fun everyTranslationKeepsThePlaceholders() {
        english.forEach { (name, entry) ->
            assertEquals(name, placeholders(spanish.getValue(name).text), placeholders(entry.text))
        }
    }

    @Test
    fun textsWithSeveralPlaceholdersUsePositionalOnes() {
        // With positions (%1$s, %2$d) a translation can change the order of the values
        (spanish + english).forEach { (name, entry) ->
            val found = placeholders(entry.text)
            if (found.size > 1) {
                assertTrue(name, found.all { it.contains('$') })
            }
        }
    }
}
