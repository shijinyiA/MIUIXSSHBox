// `java` alone resolves to the JavaPluginExtension inside a Kotlin build script.
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Release signing material is kept out of version control; without it the release build falls
// back to the debug key so a fresh clone still assembles.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "jinyi.ssh.com"
    // Use complete local platform (android-35). android-36 was incomplete on this machine.
    compileSdk = 35

    defaultConfig {
        applicationId = "jinyi.ssh.com"
        minSdk = 33
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    signingConfigs {
        if (keystoreProperties.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            isDebuggable = true
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // lintVitalRelease pulls its own toolchain from Maven Central and blocks packaging when the
    // network is unavailable.
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/INDEX.LIST"
            excludes += "META-INF/io.netty.versions.properties"
            excludes += "META-INF/DEPENDENCIES"
            excludes += "META-INF/LICENSE*"
            excludes += "META-INF/NOTICE*"
            // sshj + BouncyCastle multi-release jars each ship this entry
            excludes += "META-INF/versions/**/OSGI-INF/MANIFEST.MF"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// MIUIX 0.9.3 AAR metadata wants compileSdk 36 / newer AGP.
// Disable those checks so Studio can build with the complete android-35 SDK.
tasks.configureEach {
    if (name.contains("AarMetadata", ignoreCase = true)) {
        enabled = false
    }
}

// After assemble*, copy the APK to D:\miuixssh\apk\ for easy finding.
// Reading the variant's APK artifact (rather than scanning build/outputs/apk) keeps the task
// dependencies explicit, so androidTest packaging into the same folder can't trip Gradle up.
val exportApkDir = rootProject.layout.projectDirectory.dir("apk")

androidComponents {
    onVariants { variant ->
        val variantName = variant.name
        val capitalized = variantName.replaceFirstChar { it.uppercase() }
        val exportTask = tasks.register<Copy>("export${capitalized}Apk") {
            group = "build"
            description = "Copy the $variantName APK into ./apk"
            from(variant.artifacts.get(com.android.build.api.artifact.SingleArtifact.APK))
            into(exportApkDir)
            include("*.apk")
            includeEmptyDirs = false
            eachFile { path = "SSHbox-$variantName.apk" }
            duplicatesStrategy = DuplicatesStrategy.INCLUDE
            doLast {
                println("APK exported to: ${exportApkDir.asFile.absolutePath}\\SSHbox-$variantName.apk")
            }
        }
        afterEvaluate {
            tasks.named("assemble$capitalized").configure { finalizedBy(exportTask) }
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    // Pin navigation to avoid navigationevent requiring AGP 8.9+/compileSdk 36
    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material:material-icons-extended")

    val miuix = "0.9.3"
    implementation("top.yukonga.miuix.kmp:miuix-ui-android:$miuix")
    implementation("top.yukonga.miuix.kmp:miuix-blur-android:$miuix")
    implementation("top.yukonga.miuix.kmp:miuix-icons-android:$miuix")
    implementation("top.yukonga.miuix.kmp:miuix-preference-android:$miuix")

    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("io.coil-kt:coil-compose:2.7.0")

    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    implementation("com.hierynomus:sshj:0.39.0")
    implementation("org.bouncycastle:bcprov-jdk18on:1.79")
    implementation("org.bouncycastle:bcpkix-jdk18on:1.79")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
