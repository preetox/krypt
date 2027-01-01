plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val pinnedNdkVersion = "27.3.13750724"
val generatedJniLibsDir = layout.buildDirectory.dir("generated/jniLibs")
val generatedUniffiDir = layout.buildDirectory.dir("generated/uniffi/kotlin")

val buildRustCore by tasks.registering(Exec::class) {
    group = "rust"
    description = "Compiles krypt-ffi for arm64-v8a and x86_64 using pinned cargo-ndk & NDK."
    workingDir = rootProject.file("rust")
    val sdkRoot = System.getenv("ANDROID_HOME")
        ?: System.getenv("ANDROID_SDK_ROOT")
        ?: "${System.getProperty("user.home")}/AppData/Local/Android/Sdk"
    val ndkDir = System.getenv("ANDROID_NDK_HOME") ?: "$sdkRoot/ndk/$pinnedNdkVersion"
    environment("ANDROID_NDK_HOME", ndkDir)
    commandLine(
        "cargo",
        "ndk",
        "-t", "arm64-v8a",
        "-t", "x86_64",
        "-o", generatedJniLibsDir.get().asFile.absolutePath,
        "build",
        "-p", "krypt-ffi",
        "--release",
    )
    inputs.dir(rootProject.file("rust/crates"))
    inputs.file(rootProject.file("rust/Cargo.toml"))
    inputs.file(rootProject.file("rust/Cargo.lock"))
    outputs.dir(generatedJniLibsDir)
}

android {
    namespace = "dev.krypt.browser"
    compileSdk = libs.versions.compileSdk.get().toInt()
    ndkVersion = pinnedNdkVersion

    defaultConfig {
        applicationId = "dev.krypt.browser"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 2
        versionName = "0.2.0-dev"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    sourceSets {
        getByName("main") {
            jniLibs.srcDir(generatedJniLibsDir)
            java.srcDir(generatedUniffiDir)
        }
    }

    // Per-ABI APKs avoid bundling both arm64-v8a and x86_64 GeckoView runtimes
    // in a single download.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "x86_64")
            isUniversalApk = false
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            isDebuggable = true
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            // Compress native .so libraries inside the APK (cuts GeckoView APK size sharply).
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

tasks.named("preBuild") {
    dependsOn(buildRustCore)
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:design-system"))
    implementation(project(":core:storage"))
    implementation(project(":privacy:request-filter"))
    implementation(project(":browser:engine-api"))
    implementation(project(":browser:engine-gecko"))
    implementation(project(":browser:tabs"))
    implementation(project(":features:home"))
    implementation(project(":features:browser"))
    implementation(project(":features:tab-manager"))
    implementation(project(":features:settings"))

    implementation("${libs.jna.get()}@aar")
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.animation)

    testImplementation(libs.junit)
}
