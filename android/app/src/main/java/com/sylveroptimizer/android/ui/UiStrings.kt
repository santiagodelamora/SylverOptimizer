package com.sylveroptimizer.android.ui

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import java.util.Locale

/**
 * UI texts (res/values/strings.xml in Spanish and res/values-en/strings.xml in English) for code that has
 * no Context, such as the ViewModel. The app uses [AndroidUiStrings]; the tests use a fake that reads the
 * same files.
 */
interface UiStrings {
    fun get(@StringRes id: Int, vararg args: Any): String
}

/** Texts in the system language, read through the application Context. */
class AndroidUiStrings(private val context: Context) : UiStrings {
    override fun get(@StringRes id: Int, vararg args: Any): String = context.formatString(id, *args)
}

/**
 * Text with its placeholders filled in. Numbers use Locale.US (decimal point) in every language, like the
 * values the app formats without text (for example "10.5 / 15.3 GB").
 */
fun Context.formatString(@StringRes id: Int, vararg args: Any): String =
    if (args.isEmpty()) getString(id) else String.format(Locale.US, getString(id), *args)

/** Compose counterpart of [formatString]. */
@Composable
fun formattedStringResource(@StringRes id: Int, vararg args: Any): String =
    String.format(Locale.US, stringResource(id), *args)
