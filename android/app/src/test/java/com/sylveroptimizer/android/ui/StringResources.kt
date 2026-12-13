package com.sylveroptimizer.android.ui

import com.sylveroptimizer.android.R
import org.w3c.dom.Element
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/** One text of a strings.xml file. */
internal data class StringEntry(val text: String, val translatable: Boolean)

/**
 * Reads the texts in src/main/res for JVM tests, which have no Android Context. [folder] is "values"
 * (Spanish) or "values-en" (English).
 */
internal fun loadStringResources(folder: String): Map<String, StringEntry> {
    // Gradle runs the tests from the module folder (android/app)
    val file = listOf("src/main/res/$folder/strings.xml", "app/src/main/res/$folder/strings.xml")
        .map(::File)
        .first { it.exists() }

    val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
    val nodes = document.getElementsByTagName("string")
    return (0 until nodes.length).associate { index ->
        val element = nodes.item(index) as Element
        element.getAttribute("name") to StringEntry(
            text = unescapeAndroid(element.textContent),
            translatable = element.getAttribute("translatable") != "false"
        )
    }
}

/** Removes Android escapes (\' \" \\ \n) the way the resource compiler does. */
private fun unescapeAndroid(text: String): String =
    Regex("""\\(.)""").replace(text) { match ->
        when (val c = match.groupValues[1]) {
            "n" -> "\n"
            "t" -> "\t"
            else -> c
        }
    }

/** UiStrings for tests: the Spanish texts in values/strings.xml, formatted as in the app. */
internal object SpanishUiStrings : UiStrings {
    private val namesById: Map<Int, String> =
        R.string::class.java.fields.associate { it.getInt(null) to it.name }

    private val texts = loadStringResources("values")

    override fun get(id: Int, vararg args: Any): String {
        val text = texts.getValue(namesById.getValue(id)).text
        return if (args.isEmpty()) text else String.format(Locale.US, text, *args)
    }
}
