// Kotlin 1.9.24 and Compose 1.5.14. This pairs with the composeOptions in the
// modules, and stays under 2.0 so the Compose compiler plugin is not needed.
// Eden passes its own Kotlin version (1.9.20); this build does not affect Eden.

plugins {
    id("com.android.application") version "8.7.2" apply false
    id("com.android.library") version "8.7.2" apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false
}

// Copies the demo APK to a file called Kuro-debug.apk, after the app name.
// Gradle names the APK after the module (switchui-demo), so we rename a copy.
tasks.register<Copy>("kuroApk") {
    group = "build"
    description = "Builds the UI demo and copies its APK as Kuro-debug.apk."
    dependsOn(":switchui-demo:assembleDebug")
    from(project(":switchui-demo").layout.buildDirectory.dir("outputs/apk/debug")) {
        include("*.apk")
        rename { "Kuro-debug.apk" }
    }
    into(layout.buildDirectory.dir("outputs/apk"))
}
