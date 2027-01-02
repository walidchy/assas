package ma.assas.app.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.provider.Settings
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.time.LocalDate
import java.time.LocalTime
import ma.assas.app.guard.GuardAccessibilityService

object Clock {
    fun nowMs(): Long = System.currentTimeMillis()

    /** Today's date on the phone, ISO formatted (2026-12-30). */
    fun today(): String = LocalDate.now().toString()

    fun minuteOfDay(): Int = LocalTime.now().toSecondOfDay() / 60

    fun msOfDay(): Long = LocalTime.now().toNanoOfDay() / 1_000_000
}

/**
 * The three languages of the app. Darija is written in Arabic script and stored under "ar";
 * the Morocco region makes numbers come out as 15, not ١٥, the way Moroccans write them.
 */
enum class AppLanguage(val tag: String) {
    DARIJA("ar-MA"),
    FRENCH("fr"),
    ENGLISH("en");

    companion object {
        /** The language picked in the app, or the phone's own language before any pick. */
        fun current(): AppLanguage {
            val picked = AppCompatDelegate.getApplicationLocales().toLanguageTags()
            val tag = picked.ifEmpty { java.util.Locale.getDefault().language }
            return entries.firstOrNull { tag.startsWith(it.tag.substringBefore('-')) } ?: ENGLISH
        }
    }
}

fun setAppLanguage(language: AppLanguage) {
    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language.tag))
}

fun Context.isGuardServiceEnabled(): Boolean {
    val wanted = ComponentName(this, GuardAccessibilityService::class.java)
    val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        ?: return false
    return enabled.split(':').any { ComponentName.unflattenFromString(it) == wanted }
}

/**
 * From Android 13 the system greys out the accessibility switch of an app that was installed from a file.
 * The parent lifts that once, on the app's own page.
 */
fun Context.mayBeRestricted(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        packageManager.getInstallSourceInfo(packageName).packageSource != PackageInstaller.PACKAGE_SOURCE_STORE

fun Context.openAccessibilitySettings() {
    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun Context.goHome() {
    startActivity(
        Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}
