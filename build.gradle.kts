import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    java
    application
    alias(libs.plugins.kotlin.jvm)
}

group = "ua.kpi.comsys"
version = "1.0.0"

repositories {
    mavenCentral()
}

dependencies {
    // Nullability-анотації: потрібні і для Java, і для Kotlin-компілятора
    implementation(libs.jspecify)

    // Kotlin Coroutines та міст до CompletableFuture
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.jdk8)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

// JDK Toolchain: і Java, і Kotlin збираються під Java 25 (байткод major version 69)
java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

kotlin {
    jvmToolchain(25)
    compilerOptions {
        jvmTarget = JvmTarget.JVM_25
        // Порушення JSpecify-контрактів вважаються помилками компіляції Kotlin
        freeCompilerArgs.add("-Xjspecify-annotations=strict")
    }
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

application {
    mainClass = "ua.kpi.comsys.java.HybridApp"
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "failed", "skipped")
    }
}
