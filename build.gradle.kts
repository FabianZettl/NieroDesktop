import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.2.0"
    id("org.jetbrains.compose") version "1.8.0"
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.0"
    kotlin("plugin.serialization") version "2.2.0"
}

java {
    sourceCompatibility = JavaVersion.VERSION_23
    targetCompatibility = JavaVersion.VERSION_23
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_23)
    }
}

group = "dev.neiro"
version = "0.3.0"

dependencies {
    // Compose Desktop
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(compose.components.resources)

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.9.0")

    // Serialization
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    // HTTP client
    implementation("io.ktor:ktor-client-core:3.0.3")
    implementation("io.ktor:ktor-client-cio:3.0.3")
    implementation("io.ktor:ktor-client-content-negotiation:3.0.3")
    implementation("io.ktor:ktor-serialization-kotlinx-json:3.0.3")
    implementation("io.ktor:ktor-server-core:3.0.3")
    implementation("io.ktor:ktor-server-cio:3.0.3")
    implementation("io.ktor:ktor-server-content-negotiation:3.0.3")
    implementation("io.ktor:ktor-server-websockets:3.0.3")

    // Image loading
    implementation("io.coil-kt.coil3:coil-compose:3.0.4")
    implementation("io.coil-kt.coil3:coil-network-ktor3:3.0.4")

    // QR Code generation
    implementation("io.github.g0dkar:qrcode-kotlin:4.2.0")

    // DataStore (JVM/desktop)
    implementation("androidx.datastore:datastore-preferences-core:1.1.2")

    // VLC media playback
    implementation("uk.co.caprica:vlcj:4.8.3")

    // ZXing QR scan (for decoding if needed)
    implementation("com.google.zxing:core:3.5.3")

    // Haze — liquid glass blur (Compose Multiplatform)
    implementation("dev.chrisbanes.haze:haze:1.5.1")

    // MPRIS (Linux media keys / system notification controls) over D-Bus
    implementation("com.github.hypfvieh:dbus-java-core:5.1.1")
    implementation("com.github.hypfvieh:dbus-java-transport-native-unixsocket:5.1.1")
}

compose.desktop {
    application {
        mainClass = "dev.neiro.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.AppImage, TargetFormat.Deb)
            packageName = "neiro"
            packageVersion = "0.3.0"
            description = "Neiro — OpenSubsonic Music Player"
            vendor = "Fabian Zettl"
            // jdeps-based auto-detection under-provisioned the runtime (missing jdk.unsupported
            // and others) — dbus-java's native transport uses them reflectively, so jdeps can't
            // see the dependency, and MPRIS silently failed to start only in the packaged app
            // (never under `gradle run`, which uses the full system JDK). Bundle everything
            // instead of chasing the exact missing module set.
            includeAllModules = true
            linux {
                iconFile.set(project.file("src/main/resources/icon.png"))
                appCategory = "Audio"
            }
        }
    }
}
