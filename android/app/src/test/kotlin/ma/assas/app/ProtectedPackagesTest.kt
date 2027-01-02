package ma.assas.app

import ma.assas.app.guard.ProtectedPackages
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class ProtectedPackagesTest {

    /** A package that the manifest does not name stays invisible, and its screens would open without the code. */
    @Test
    fun everyProtectedScreenIsDeclaredInTheManifest() {
        val manifest = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/AndroidManifest.xml"))
        val nodes = manifest.getElementsByTagName("package")
        val declared = (0 until nodes.length).map { nodes.item(it).attributes.getNamedItem("android:name").nodeValue }.toSet()
        assertEquals(ProtectedPackages.ALL, declared)
    }
}
