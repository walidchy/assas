package ma.assas.app.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.ArrayRes
import ma.assas.app.R

/**
 * Who built the phone. Many makers end apps in the background to save the battery, the guard included,
 * and each of them hides the switch against it in another place.
 */
enum class PhoneMaker(@param:ArrayRes val steps: Int, private vararg val names: String) {
    XIAOMI(R.array.awake_xiaomi, "xiaomi", "redmi", "poco"),
    SAMSUNG(R.array.awake_samsung, "samsung"),
    HUAWEI(R.array.awake_huawei, "huawei", "honor"),
    OPPO(R.array.awake_oppo, "oppo", "realme", "oneplus"),
    VIVO(R.array.awake_vivo, "vivo", "iqoo"),
    TRANSSION(R.array.awake_transsion, "tecno", "infinix", "itel"),
    OTHER(R.array.awake_other);

    companion object {
        /** "TECNO MOBILE LIMITED" and "Infinix" are how makers write themselves, so only the start counts. */
        fun of(manufacturer: String = Build.MANUFACTURER): PhoneMaker =
            entries.firstOrNull { maker -> maker.names.any { manufacturer.startsWith(it, ignoreCase = true) } } ?: OTHER
    }
}

/** The system's own page about this app, where most makers keep the battery and autostart switches. */
fun Context.openAppDetails() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}
