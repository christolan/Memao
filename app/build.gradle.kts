import java.io.File
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val acceptanceCredentials = providers.fileContents(
    rootProject.layout.projectDirectory.file(".ai/memos-acceptance.local.env"),
).asText.orNull
    ?.lines()
    ?.filter { it.contains('=') && !it.trimStart().startsWith('#') }
    ?.associate { it.substringBefore('=').trim() to it.substringAfter('=').trim() }
    .orEmpty()

android {
    namespace = "com.xiaojiwei.memao"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.xiaojiwei.memao"
        minSdk = 33
        targetSdk = 37
        versionCode = 77
        versionName = "0.10.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        testInstrumentationRunnerArguments.putAll(
            mapOf(
                "memaoServer" to acceptanceCredentials["MEMOS_SERVER_URL"].orEmpty(),
                "memaoUsername" to acceptanceCredentials["MEMOS_USERNAME"].orEmpty(),
                "memaoPassword" to acceptanceCredentials["MEMOS_PASSWORD"].orEmpty(),
            ),
        )
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    lint {
        checkReleaseBuilds = true
        fatal += "RadiusLiteral"
    }
}

private data class ReleaseSigning(
    val storeFile: File,
    val storePassword: String,
    val keyAlias: String,
    val keyPassword: String,
)

private fun loadReleaseSigning(): ReleaseSigning? {
    val envStoreFile = providers.environmentVariable("MEMAO_RELEASE_STORE_FILE").orNull?.takeIf { it.isNotBlank() }
    val envStorePassword = providers.environmentVariable("MEMAO_RELEASE_STORE_PASSWORD").orNull?.takeIf { it.isNotBlank() }
    val envKeyAlias = providers.environmentVariable("MEMAO_RELEASE_KEY_ALIAS").orNull?.takeIf { it.isNotBlank() }
    val envKeyPassword = providers.environmentVariable("MEMAO_RELEASE_KEY_PASSWORD").orNull?.takeIf { it.isNotBlank() }
    if (envStoreFile != null && envStorePassword != null && envKeyAlias != null && envKeyPassword != null) {
        val keystore = file(envStoreFile)
        if (!keystore.isFile) {
            throw GradleException("MEMAO_RELEASE_STORE_FILE does not exist: $envStoreFile")
        }
        return ReleaseSigning(keystore, envStorePassword, envKeyAlias, envKeyPassword)
    }

    val keystoreDir = File(providers.systemProperty("user.home").get(), ".android/keystores/memao")
    val propsFile = File(keystoreDir, "signing.properties")
    if (!propsFile.isFile) return null
    val props = Properties().apply { propsFile.inputStream().use(::load) }
    val storeFile = props.getProperty("storeFile")?.takeIf { it.isNotBlank() }?.let(::File)
        ?: File(keystoreDir, "release.p12")
    val storePassword = props.getProperty("storePassword")?.takeIf { it.isNotBlank() } ?: return null
    val keyAlias = props.getProperty("keyAlias")?.takeIf { it.isNotBlank() } ?: "memao"
    val keyPassword = props.getProperty("keyPassword")?.takeIf { it.isNotBlank() } ?: storePassword
    if (!storeFile.isFile) return null
    return ReleaseSigning(storeFile, storePassword, keyAlias, keyPassword)
}

private val releaseSigning = loadReleaseSigning()

if (releaseSigning != null) {
    android {
        signingConfigs {
            create("release") {
                storeFile = releaseSigning.storeFile
                storePassword = releaseSigning.storePassword
                keyAlias = releaseSigning.keyAlias
                keyPassword = releaseSigning.keyPassword
                storeType = "PKCS12"
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
        buildTypes {
            release {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
} else {
    tasks.matching {
        it.name == "preReleaseBuild" ||
            it.name == "assembleRelease" ||
            it.name == "packageRelease" ||
            it.name == "bundleRelease" ||
            it.name == "signReleaseBundle"
    }.configureEach {
        doFirst {
            throw GradleException(
                "Missing release signing config. Configure ~/.android/keystores/memao/signing.properties " +
                    "or set MEMAO_RELEASE_* environment variables.",
            )
        }
    }
}

dependencies {
    lintChecks(project(":lint"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation("androidx.work:work-runtime:2.11.0")
    ksp(libs.androidx.room.compiler)
    implementation(libs.okhttp)
    implementation(libs.coil.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.media3.exoplayer)
    implementation("org.commonmark:commonmark:0.24.0")
    implementation("org.commonmark:commonmark-ext-task-list-items:0.24.0")
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation("org.json:json:20250517")
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}
