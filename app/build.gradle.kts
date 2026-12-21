import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) {
        file.inputStream().use(::load)
    }
}

val localSigningEnv: Map<String, String> = run {
    val envFile = File(System.getProperty("user.home"), ".android/purerun-signing.env")
    if (!envFile.isFile) {
        emptyMap()
    } else {
        envFile.readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains("=") }
            .associate { line ->
                val idx = line.indexOf('=')
                line.substring(0, idx).trim() to line.substring(idx + 1).trim()
            }
    }
}

fun signingValue(key: String): String? = System.getenv(key)?.takeIf { it.isNotBlank() }
    ?: localSigningEnv[key]?.takeIf { it.isNotBlank() }

val resolvedVersionBase: String =
    project.findProperty("purerun.versionBase")?.toString()?.takeIf { it.isNotBlank() }
        ?: "2.0"

val resolvedVersionCode: Int =
    (project.findProperty("versionCode")?.toString() ?: System.getenv("PURERUN_VERSION_CODE"))
        ?.toIntOrNull()
        ?: 1

val resolvedVersionName: String =
    (project.findProperty("versionName")?.toString() ?: System.getenv("PURERUN_VERSION_NAME"))
        ?.takeIf { it.isNotBlank() }
        ?: "$resolvedVersionBase.$resolvedVersionCode"

val resolvedMapsApiKey: String =
    System.getenv("MAPS_API_KEY")?.takeIf { it.isNotBlank() }
        ?: localProperties.getProperty("MAPS_API_KEY")?.takeIf { it.isNotBlank() }
        ?: "MISSING_MAPS_API_KEY"

val keystorePath = signingValue("PURERUN_KEYSTORE_PATH")
val keystorePassword = signingValue("PURERUN_STORE_PASSWORD")
val keystoreAlias = signingValue("PURERUN_KEY_ALIAS")
val keystoreKeyPassword = signingValue("PURERUN_KEY_PASSWORD")
val hasReleaseSigning =
    keystorePath != null &&
        File(keystorePath).isFile &&
        keystorePassword != null &&
        keystoreAlias != null &&
        keystoreKeyPassword != null

android {
    namespace = "com.dwyanelin.run"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.dwyanelin.run"
        minSdk = 31
        targetSdk = 37
        versionCode = resolvedVersionCode
        versionName = resolvedVersionName

        manifestPlaceholders["MAPS_API_KEY"] = resolvedMapsApiKey
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = File(requireNotNull(keystorePath))
                storePassword = keystorePassword
                keyAlias = keystoreAlias
                keyPassword = keystoreKeyPassword
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        warningsAsErrors = true
        abortOnError = true
        checkReleaseBuilds = true
        // Unavoidable: disable network Maven version-drift checks so pinned JDK 17 / Kotlin 2.0.21
        // reproducible builds do not break when upstream publishes new artifacts.
        disable += setOf(
            "AndroidGradlePluginVersion",
            "GradleDependency",
            "NewerVersionAvailable"
        )
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.useJUnitPlatform()
            }
        }
    }
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":core:designsystem"))
    implementation(project(":feature:run"))
    implementation(project(":feature:history"))
    implementation(project(":feature:settings"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testRuntimeOnly(libs.junit.platform.launcher)
}
