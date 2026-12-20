// Build only for the UI demo. It keeps the versions Eden's Android build uses.
// Use android/scripts/build-switchui-demo.sh, or:
//   ./gradlew -p android/demo-build :switchui-demo:assembleDebug

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "KuroUIDemo"

include(":switchui")
project(":switchui").projectDir = file("../switchui")
include(":switchui-demo")
project(":switchui-demo").projectDir = file("../switchui-demo")
