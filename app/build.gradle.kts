// `java` alone resolves to the JavaPluginExtension inside a Kotlin build script.
import java.io.File
import java.util.Properties

plugins {
    id("com.android.application")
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
    // MIUIX 0.9.5-rc06 AAR metadata requires android-37.2.
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "jinyi.ssh.com"
        minSdk = 33
        targetSdk = 37
        versionCode = 3
        versionName = "1.1.1"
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
        // miuix-nav's inline entry DSL is compiled for JVM 21.
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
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
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
}

// After assemble*, copy the APK to ./apk/ for easy finding.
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
                println("APK exported to: ${File(exportApkDir.asFile, "SSHbox-$variantName.apk").absolutePath}")
            }
        }
        afterEvaluate {
            tasks.named("assemble$capitalized").configure { finalizedBy(exportTask) }
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.12.00")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.19.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")

    val miuix = "0.9.5-rc06"
    implementation("top.yukonga.miuix.kmp:miuix-core-android:$miuix")
    implementation("top.yukonga.miuix.kmp:miuix-ui-android:$miuix")
    implementation("top.yukonga.miuix.kmp:miuix-material-android:$miuix")
    implementation("top.yukonga.miuix.kmp:miuix-blur-android:$miuix")
    implementation("top.yukonga.miuix.kmp:miuix-glass-android:$miuix")
    implementation("top.yukonga.miuix.kmp:miuix-nav-android:$miuix")
    implementation("top.yukonga.miuix.kmp:miuix-preference-android:$miuix")
    implementation("top.yukonga.miuix.kmp:miuix-icons-symbol-android:$miuix")
    implementation("top.yukonga.miuix.kmp:miuix-squircle-android:$miuix")

    implementation("androidx.datastore:datastore-preferences:1.1.7")
    implementation("io.coil-kt:coil-compose:2.7.0")

    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    implementation("com.hierynomus:sshj:0.39.0")
    implementation("net.i2p.crypto:eddsa:0.3.0")
    implementation("org.bouncycastle:bcprov-jdk18on:1.79")
    implementation("org.bouncycastle:bcpkix-jdk18on:1.79")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20231013")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
