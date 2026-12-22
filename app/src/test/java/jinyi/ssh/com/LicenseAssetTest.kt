package jinyi.ssh.com

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LicenseAssetTest {
    @Test
    fun bundledLicenseMatchesRootLicenseVerbatim() {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        val projectRoot = if (File(cwd, "License").exists()) cwd else cwd.parentFile
        val rootLicense = File(projectRoot, "License")
        val assetLicense = File(projectRoot, "app/src/main/assets/LICENSE")

        assertTrue("Root License file should exist at ${rootLicense.absolutePath}", rootLicense.exists())
        assertTrue("Bundled asset LICENSE should exist at ${assetLicense.absolutePath}", assetLicense.exists())

        val text = assetLicense.readText(Charsets.UTF_8)
        assertTrue(text.contains("MIT + NO CLAUDE License (MITNC-1.0)"))
        assertArrayEquals(rootLicense.readBytes(), assetLicense.readBytes())
    }
}
