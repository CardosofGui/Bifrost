plugins {
    kotlin("multiplatform")
    kotlin("plugin.serialization")
}

kotlin {
    jvm()
    sourceSets {
        commonMain.dependencies {
            api("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
            api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
        }
    }
}

tasks.withType<Test>().configureEach {
    inputs.property("live", providers.environmentVariable("BIFROST_LIVE").orElse("0"))
    if (System.getProperty("os.name").startsWith("Windows")) filter { excludeTestsMatching("*.UnixCliTest") }
    testLogging { showStandardStreams = true }
}
