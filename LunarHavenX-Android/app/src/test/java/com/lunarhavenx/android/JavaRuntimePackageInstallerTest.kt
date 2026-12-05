package com.lunarhavenx.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JavaRuntimePackageInstallerTest {
    @Test fun allowsOnlyApprovedHttpsRuntimeHosts() {
        assertTrue(JavaRuntimePackageInstaller.isAllowedRuntimeHost("github.com"))
        assertTrue(JavaRuntimePackageInstaller.isAllowedRuntimeHost("release-assets.githubusercontent.com"))
        assertFalse(JavaRuntimePackageInstaller.isAllowedRuntimeHost("example.com"))
    }

    @Test fun rejectsZipSlipAndAbsolutePaths() {
        assertFalse(JavaRuntimePackageInstaller.isSafeArchivePath("../outside"))
        assertFalse(JavaRuntimePackageInstaller.isSafeArchivePath("runtime/../../outside"))
        assertFalse(JavaRuntimePackageInstaller.isSafeArchivePath("/absolute/file"))
        assertFalse(JavaRuntimePackageInstaller.isSafeArchivePath("C:/absolute/file"))
    }

    @Test fun acceptsNormalRuntimeArchivePathsIncludingTarDotPrefix() {
        assertTrue(JavaRuntimePackageInstaller.isSafeArchivePath("runtime/bin/java"))
        assertTrue(JavaRuntimePackageInstaller.isSafeArchivePath("runtime/lib/server/libjvm.so"))
        assertTrue(JavaRuntimePackageInstaller.isSafeArchivePath("./bin/java"))
        assertTrue(JavaRuntimePackageInstaller.isSafeArchivePath("./release"))
    }

    @Test fun catalogContainsPinnedAndroidArm64Runtimes() {
        assertEquals(setOf(8, 17, 21, 25), AndroidRuntimeCatalog.arm64Packages.keys)
        for ((major, spec) in AndroidRuntimeCatalog.arm64Packages) {
            assertEquals(major, spec.javaMajor)
            assertEquals(JavaRuntimeManager.ABI_ARM64, spec.abi)
            assertEquals("", spec.archiveRoot)
            assertEquals(JavaRuntimePackageInstaller.ArchiveFormat.TAR_XZ, spec.archiveFormat)
            assertEquals(64, spec.sha256.length)
            assertNotNull(spec.downloadUrl)
        }
    }

    @Test fun legacyMinecraftUsesJavaEightRuntime() {
        assertEquals(8, JavaRuntimeManager.requiredJavaMajor("1.8.9"))
        assertNotNull(AndroidRuntimeCatalog.find(JavaRuntimeManager.ABI_ARM64, 8))
    }

    @Test fun catalogDoesNotOfferUnverifiedAbis() {
        assertEquals(null, AndroidRuntimeCatalog.find("x86_64", 21))
        assertEquals(null, AndroidRuntimeCatalog.find(JavaRuntimeManager.ABI_ARM32, 21))
    }
}
