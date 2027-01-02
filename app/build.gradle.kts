import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hotswan.compiler)
}

val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun signingProp(propName: String, envName: String): String? =
    System.getenv(envName)?.takeIf { it.isNotBlank() } ?: keystoreProps.getProperty(propName)

val resolvedVersionName = System.getenv("SKINK_VERSION_NAME")?.takeIf { it.isNotBlank() } ?: "0.0.2"
val cleanVersionName = resolvedVersionName.removePrefix("v")

base {
    archivesName.set("skink-browser-$cleanVersionName")
}

android {
    namespace = "org.skink.browser"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "org.skink.browser"
        minSdk = 26
        targetSdk = 37
        versionCode = System.getenv("SKINK_VERSION_CODE")?.toIntOrNull() ?: 2
        versionName = resolvedVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("long", "BUILD_TIMESTAMP_MS", "${System.currentTimeMillis()}L")
        buildConfigField("String", "GITHUB_REPO", "\"ameya-deshpande-5056/skink-browser\"")
        buildConfigField(
            "String",
            "RELEASE_CERT_SHA256",
            "\"FF9F9854936AD05400C9CA0C729D79CBAD851D95E55B897FC8BC3E8BA9725248\""
        )
    }

    signingConfigs {
        create("release") {
            val path = signingProp("storeFile", "SKINK_KEYSTORE_PATH")
            if (path != null) {
                storeFile = file(path)
                storePassword = signingProp("storePassword", "SKINK_KEYSTORE_PASSWORD")
                keyAlias = signingProp("keyAlias", "SKINK_KEY_ALIAS")
                keyPassword = signingProp("keyPassword", "SKINK_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val releaseConfig = signingConfigs.findByName("release")
            if (releaseConfig?.storeFile != null) {
                signingConfig = releaseConfig
            }
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    val singleAbi = providers.gradleProperty("singleAbi").orNull
    splits {
        abi {
            if (singleAbi == "universal") {
                isEnable = false
            } else {
                isEnable = true
                reset()
                if (singleAbi != null) {
                    include(singleAbi)
                } else {
                    include("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
                }
                isUniversalApk = (singleAbi == null)
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
        prefab = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
        }
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.work.runtime.ktx)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)

    implementation(libs.geckoview)
    implementation("io.github.yearsyan:ffmpeg-ssl:8.1.3-r1")
    implementation(libs.libtorrent4j)
    implementation(libs.libtorrent4j.arm64)
    implementation(libs.libtorrent4j.arm)
    implementation(libs.libtorrent4j.amd64)
    implementation(libs.libtorrent4j.x86)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
}
