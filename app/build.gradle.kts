import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm")
    kotlin("plugin.compose")
    kotlin("plugin.serialization")
    id("org.jetbrains.compose")
}

dependencies {
    implementation(project(":core"))
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.compose.components:components-resources:1.13.0")
    implementation("net.java.dev.jna:jna:5.19.1")
    implementation("net.java.dev.jna:jna-platform:5.19.1")
    testImplementation(kotlin("test"))
}

val onMac = System.getProperty("os.name").startsWith("Mac")
val nativeLibrary = layout.buildDirectory.file("native/macos-arm64/libbifrost.dylib")

val compileNative by tasks.registering(Exec::class) {
    onlyIf { onMac }
    inputs.file("native/Bifrost.swift")
    outputs.file(nativeLibrary)
    commandLine(
        "swiftc", "-O", "-swift-version", "5", "-emit-library", "-module-name", "Bifrost",
        "-target", "arm64-apple-macosx14.0",
        "native/Bifrost.swift", "-o", nativeLibrary.get().asFile.path,
    )
}

compose.desktop {
    application {
        mainClass = "dev.bifrost.app.MainKt"
        jvmArgs(
            "-Dapple.awt.UIElement=true", "-Xms16m", if (onMac) "-Xmx128m" else "-Xmx256m", "-Xss512k",
            "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-XX:ReservedCodeCacheSize=48m",
            "-XX:MinHeapFreeRatio=10", "-XX:MaxHeapFreeRatio=20",
        )
        nativeDistributions {
            packageName = "Bifrost"
            packageVersion = "1.4.0"
            modules("java.net.http", "jdk.crypto.ec")
            if (onMac) appResourcesRootDir.set(layout.buildDirectory.dir("native")) else targetFormats(TargetFormat.Exe)
            windows {
                iconFile.set(project.file("icons/Bifrost.ico"))
                upgradeUuid = "6B0C6B52-6C0E-4E0B-9C1D-3E8B6A3F7D21"
                perUserInstall = true
                menu = true
                shortcut = true
            }
            macOS {
                bundleID = "dev.bifrost.app"
                iconFile.set(project.file("icons/Bifrost.icns"))
                minimumSystemVersion = "14.0"
                infoPlist { extraKeysRawXml = "<key>LSUIElement</key><true/>" }
            }
        }
    }
}

tasks.matching { it.name == "prepareAppResources" }.configureEach { dependsOn(compileNative) }

tasks.test {
    dependsOn(compileNative)
    systemProperty("compose.application.resources.dir", nativeLibrary.get().asFile.parent)
}

tasks.register("writeTestClasspath") {
    dependsOn("testClasses", compileNative)
    val runtime = sourceSets["test"].runtimeClasspath
    val target = layout.buildDirectory.file("test-classpath.txt")
    doLast { target.get().asFile.writeText(runtime.asPath) }
}
