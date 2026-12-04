import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Pure Kotlin game engine: generator, rules, scoring, save format and word banks.
// No Android dependencies, so `./gradlew :core:test` runs on any JVM.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    testImplementation(libs.junit)
}

tasks.test {
    testLogging { events("passed", "failed"); showStandardStreams = false }
}
