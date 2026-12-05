// Same toolchain as bookreader (known to build on netcup): Gradle 9.7.0 / AGP 9.3.1 built-in Kotlin / KGP 2.4.20
buildscript {
    repositories {
        mavenCentral()
    }
    dependencies {
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.20")
    }
}

plugins {
    id("com.android.application") version "9.3.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20" apply false
}
