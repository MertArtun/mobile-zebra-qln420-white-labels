import java.util.Properties

plugins {
    id("com.android.application")
    kotlin("android")
}

val fieldTest = providers.gradleProperty("fieldTest").orNull == "true"
val fieldVersion = providers.gradleProperty("fieldVersionCode").orNull?.toInt()
val fieldKeystore = providers.environmentVariable("ROLL_KEYSTORE_PATH").orNull
val fieldPassword = providers.environmentVariable("ROLL_KEYSTORE_PASSWORD").orNull
require(fieldVersion == null || (fieldTest && fieldVersion in 9140..2100000000 &&
    !fieldKeystore.isNullOrBlank() && !fieldPassword.isNullOrBlank())) {
    "A field distribution requires a version above 9139 and the dedicated signing key"
}

android {
    if (fieldTest) sourceSets.getByName("debug").manifest.srcFile("src/fieldTest/AndroidManifest.xml")
    namespace = "com.fmna.zebraqln420"
    compileSdk = 34
    if (providers.gradleProperty("autoFsTest").isPresent) {
        useLibrary("android.test.runner")
        useLibrary("android.test.base")
    }

    defaultConfig {
        applicationId = "com.fmna.zebraqln420"
        minSdk = 26
        targetSdk = 34
        versionCode = 39
        versionName = "4.27"
        testInstrumentationRunner = "android.test.InstrumentationTestRunner"
    }

    signingConfigs {
        if (fieldVersion != null) {
            create("rollDistribution") {
                storeFile = file(requireNotNull(fieldKeystore))
                storeType = "PKCS12"
                storePassword = fieldPassword
                keyAlias = "zebra-roll"
                keyPassword = fieldPassword
            }
        }
        create("distribution") {
            val signingFile = rootProject.file("signing-private/release.properties")
            if (signingFile.isFile) {
                val properties = Properties().apply { signingFile.inputStream().use { load(it) } }
                storeFile = rootProject.file("signing-private/fmna-release.p12")
                storePassword = properties.getProperty("storePassword")
                keyAlias = "fmna-release"
                keyPassword = properties.getProperty("keyPassword")
                storeType = "PKCS12"
            }
        }
    }
    buildTypes {
        debug {
            if (fieldTest) {
                applicationIdSuffix = ".rolltest"
                versionNameSuffix = "-roll.${fieldVersion?.minus(9138) ?: 1}"
                if (fieldVersion != null) {
                    signingConfig = signingConfigs.getByName("rollDistribution")
                    isDebuggable = false
                }
                resValue("string", "field_title", "FMNA+ Zebra Setup")
            } else if (providers.gradleProperty("autoFsTest").isPresent) {
                applicationIdSuffix = ".autofstest"
                versionNameSuffix = "-test"
            }
        }
        release {
            signingConfig = signingConfigs.getByName("distribution")
            isMinifyEnabled = false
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

    kotlinOptions {
        jvmTarget = "17"
    }
    sourceSets.getByName("main").assets.setSrcDirs(emptyList<String>())
}

// The side-by-side test app must never be offered the production update, which it cannot install.
androidComponents {
    onVariants(selector().withBuildType("debug")) { variant ->
        if (fieldTest || providers.gradleProperty("autoFsTest").isPresent) {
            variant.outputs.forEach { output -> output.versionCode.set(if (fieldTest) fieldVersion ?: 9139 else requireNotNull(output.versionCode.get()) + 9000) }
        }
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    implementation("androidx.webkit:webkit:1.11.0")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-ktx:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("com.google.zxing:core:3.5.3")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
}
