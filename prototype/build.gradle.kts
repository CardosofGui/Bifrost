plugins {
    kotlin("jvm") version "2.5.0"
    kotlin("plugin.compose") version "2.5.0"
    kotlin("plugin.serialization") version "2.5.0"
    id("org.jetbrains.compose") version "1.13.0"
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    implementation("net.java.dev.jna:jna:5.19.1")
}

val nativeLibrary = layout.buildDirectory.file("native/macos-arm64/libbifrost.dylib")

val compileNative by tasks.registering(Exec::class) {
    inputs.dir("native")
    outputs.file(nativeLibrary)
    commandLine(
        "swiftc", "-O", "-swift-version", "5", "-emit-library",
        "-target", "arm64-apple-macosx14.0",
        "native/Bifrost.swift", "native/Diagnose.swift", "-module-name", "Bifrost", "-o", nativeLibrary.get().asFile.path,
    )
}

tasks.named("classes") { dependsOn(compileNative) }

compose.desktop {
    application {
        mainClass = "bifrost.MainKt"
        jvmArgs(
            "-Dapple.awt.UIElement=true",
            "-Xmx256m",
        )
        nativeDistributions {
            packageName = "Bifrost"
            packageVersion = "1.0.0"
            appResourcesRootDir.set(layout.buildDirectory.dir("native"))
            macOS {
                bundleID = "dev.bifrost.prototype"
                minimumSystemVersion = "14.0"
                infoPlist { extraKeysRawXml = "<key>LSUIElement</key><true/>" }
            }
        }
    }
}

tasks.register("printClasspath") {
    dependsOn("classes")
    val runtime = sourceSets["main"].runtimeClasspath
    val target = layout.buildDirectory.file("classpath.txt")
    doLast { target.get().asFile.writeText(runtime.asPath) }
}

tasks.matching { it.name == "prepareAppResources" }.configureEach { dependsOn(compileNative) }
