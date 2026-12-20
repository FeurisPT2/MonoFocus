plugins {
    base
}

val packageMagiskModule by tasks.registering(Zip::class) {
    group = "distribution"
    description = "Packages the Magisk/KernelSU/APatch module into MonoFocus-Root-Module.zip."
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
    dirPermissions { unix("0755") }
}
