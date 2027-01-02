package ma.assas.app.guard

/**
 * Screens a child could use to switch the guard off, put it to sleep or remove it.
 *
 * Android only tells an app about packages it declares, so each of these also stands
 * under `<queries>` in the manifest.
 */
object ProtectedPackages {

    private val android = setOf(
        "com.android.settings",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        // The store removes an app by itself, without the system's own question.
        "com.android.vending",
    )

    /** The phone makers' own managers: they stop apps, clear them and take their rights away. */
    private val makers = setOf(
        "com.miui.securitycenter", // Xiaomi, Redmi, POCO
        "com.miui.packageinstaller",
        "com.miui.global.packageinstaller",
        "com.samsung.android.lool", // Samsung device care
        "com.samsung.android.packageinstaller",
        "com.huawei.systemmanager",
        "com.hihonor.systemmanager",
        "com.coloros.safecenter", // Oppo, Realme, OnePlus
        "com.oplus.safecenter",
        "com.oplus.battery",
        "com.iqoo.secure", // Vivo
        "com.vivo.permissionmanager",
        "com.transsion.phonemaster", // Tecno, Infinix, itel
    )

    val ALL: Set<String> = android + makers
}
