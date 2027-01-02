package ma.assas.app

import ma.assas.app.util.PhoneMaker
import org.junit.Assert.assertEquals
import org.junit.Test

class PhoneMakerTest {

    @Test
    fun aMakerIsKnownHoweverItWritesItsName() {
        val names = mapOf(
            "Xiaomi" to PhoneMaker.XIAOMI,
            "POCO" to PhoneMaker.XIAOMI,
            "samsung" to PhoneMaker.SAMSUNG,
            "HONOR" to PhoneMaker.HUAWEI,
            "realme" to PhoneMaker.OPPO,
            "vivo" to PhoneMaker.VIVO,
            "TECNO MOBILE LIMITED" to PhoneMaker.TRANSSION,
            "INFINIX MOBILITY LIMITED" to PhoneMaker.TRANSSION,
            "itel" to PhoneMaker.TRANSSION,
            "Google" to PhoneMaker.OTHER,
            "" to PhoneMaker.OTHER,
        )
        for ((name, maker) in names) assertEquals(name, maker, PhoneMaker.of(name))
    }
}
