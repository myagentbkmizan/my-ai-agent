pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }

    // Override the older D8/R8 bundled with AGP 8.6.1.
    // LiteRT-LM 0.20.0 contains Java 25 class files (major version 69),
    // which require a newer D8 reader than the one bundled with AGP 8.6.1.
    buildscript {
        repositories {
            google()
            mavenCentral()
        }
        dependencies {
            classpath("com.android.tools:r8:9.3.25")
        }
    }
}
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }
rootProject.name = "MyAIAgent"
include(":app")
