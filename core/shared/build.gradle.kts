import org.jetbrains.kotlin.gradle.plugin.mpp.apple.XCFramework

plugins {
    alias(libs.plugins.kotlin.multiplatform)
}

val xcf = XCFramework("CalSolveCore")

kotlin {
    jvmToolchain(21)
    jvm()

    listOf(
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "CalSolveCore"
            isStatic = true
            export(project(":core:contracts"))
            export(project(":core:math-engine"))
            export(project(":core:units-currency"))
            xcf.add(this)
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":core:contracts"))
            api(project(":core:math-engine"))
            api(project(":core:units-currency"))
        }
    }
}
