package com.lunarhavenx.android

import org.junit.Assert.assertFalse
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

    @Test fun acceptsNormalRuntimeArchivePaths() {
        assertTrue(JavaRuntimePackageInstaller.isSafeArchivePath("runtime/bin/java"))
        assertTrue(JavaRuntimePackageInstaller.isSafeArchivePath("runtime/lib/server/libjvm.so"))
    }
}
