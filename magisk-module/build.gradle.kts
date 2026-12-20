plugins {
    base
}

val packageMagiskModule by tasks.registering(Zip::class) {
    group = "distribution"
    description = "Packages the Magisk/KernelSU/APatch module (with bundled APK) into MonoFocus-Root-Module.zip."
    dependsOn(":app:assembleRelease")

    archiveFileName.set("MonoFocus-Root-Module.zip")
    destinationDirectory.set(layout.buildDirectory.dir("outputs"))
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true

    from(layout.projectDirectory.dir("src/main/module")) {
        exclude("**/*.sh")
        exclude("META-INF/com/google/android/update-binary")
        filePermissions { unix("0644") }
    }
    from(layout.projectDirectory.dir("src/main/module")) {
        include("**/*.sh")
        include("META-INF/com/google/android/update-binary")
        filePermissions { unix("0755") }
    }

    val releaseApkDir = rootProject.layout.projectDirectory.dir("app/build/outputs/apk/release")
    val signedApk = releaseApkDir.file("app-release.apk").asFile
    val unsignedApk = releaseApkDir.file("app-release-unsigned.apk").asFile
    from(provider { if (signedApk.exists()) signedApk else unsignedApk }) {
        into("apk")
        rename { "MonoFocus.apk" }
        filePermissions { unix("0644") }
    }

    dirPermissions { unix("0755") }
}
