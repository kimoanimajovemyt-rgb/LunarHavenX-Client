package com.lunarhavenx.android

/**
 * Pinned Android ARM64 OpenJDK packages published by the Amethyst runtime build project.
 *
 * The source release publishes SHA-256 values alongside each asset. Do not update a URL,
 * checksum, Java major, ABI, or archive format without reviewing the corresponding release.
 * The runtime is downloaded from upstream at install time; it is not bundled in this APK.
 */
object AndroidRuntimeCatalog {
    private const val RELEASE_BASE =
        "https://github.com/AngelAuraMC/angelauramc-openjdk-build/releases/download/release/"
    private const val JAVA8_RELEASE_BASE =
        "https://github.com/AngelAuraMC/angelauramc-openjdk-build/releases/download/download_jre8/"

    private fun arm64(
        major: Int,
        fileName: String,
        sha256: String,
        releaseBase: String = RELEASE_BASE
    ) = JavaRuntimePackageInstaller.PackageSpec(
        downloadUrl = releaseBase + fileName,
        sha256 = sha256,
        abi = JavaRuntimeManager.ABI_ARM64,
        javaMajor = major,
        archiveRoot = "",
        archiveFormat = JavaRuntimePackageInstaller.ArchiveFormat.TAR_XZ
    )

    val arm64Packages: Map<Int, JavaRuntimePackageInstaller.PackageSpec> = mapOf(
        8 to arm64(
            major = 8,
            fileName = "jre8-android-arm64.tar.xz",
            sha256 = "9a59124d9791957d55c68be664ab76831f336cf2e1e1cd4414220c6fdbf0e06d",
            releaseBase = JAVA8_RELEASE_BASE
        ),
        17 to arm64(
            major = 17,
            fileName = "jre17-android-arm64.tar.xz",
            sha256 = "e162c860fe05ee4a4e4af7606437419879f6c748386a7b09fa77d10db6a64091"
        ),
        21 to arm64(
            major = 21,
            fileName = "jre21-android-arm64.tar.xz",
            sha256 = "8d41ec401ee59f7722df60ed991f81ad146e130452804bfdd8a05d3436f7bbfe"
        ),
        25 to arm64(
            major = 25,
            fileName = "jre25-android-arm64.tar.xz",
            sha256 = "d3eb7afe2240c26728a1bb440502c5f18ac3883e932d202dd7f0c9bcbbce4c37"
        )
    )

    fun find(abi: String, javaMajor: Int): JavaRuntimePackageInstaller.PackageSpec? {
        if (abi != JavaRuntimeManager.ABI_ARM64) return null
        return arm64Packages[javaMajor]
    }
}
