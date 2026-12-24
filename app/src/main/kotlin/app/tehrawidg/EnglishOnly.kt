package app.tehrawidg

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * The app is English only. Without this, a Persian or Arabic phone would still use its own digits and plural rules.
 * Everything else in the configuration is left unset, so dark mode, font size and rotation keep following the phone.
 */
fun englishOverride() = Configuration().apply { setLocale(Locale.ENGLISH) }

fun Context.inEnglish(): Context = createConfigurationContext(englishOverride())
