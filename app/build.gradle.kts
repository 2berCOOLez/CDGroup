plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

fun quoted(value: String) = "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""

val emailConfirmationHost = providers.gradleProperty("emailConfirmationHost").orNull.orEmpty()
val releaseUseExistingDebugKey = providers.gradleProperty("releaseUseExistingDebugKey")
    .map(String::toBoolean).getOrElse(false)
val releaseSigning = listOf("KEYSTORE", "STORE_PASSWORD", "KEY_ALIAS", "KEY_PASSWORD")
    .map { providers.environmentVariable("CDGROUP_ANDROID_$it").orNull }
require(releaseSigning.all { it.isNullOrBlank() } || releaseSigning.none { it.isNullOrBlank() }) {
    "Set all CDGROUP_ANDROID signing variables together."
}

val appVersionCode = providers.gradleProperty("cdgroupVersionCode").get().toInt()
val appVersionName = providers.gradleProperty("cdgroupVersion").get()

android {
    namespace = "com.example.cdgroup"
    compileSdk = libs.versions.androidCompileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.example.cdgroup"
        minSdk = libs.versions.androidMinSdk.get().toInt()
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
        buildConfigField("String", "EMAIL_CONFIRMATION_HOST", quoted(emailConfirmationHost))
        manifestPlaceholders["emailConfirmationHost"] = emailConfirmationHost.ifEmpty { "cdgroup.invalid" }
    }

    val releaseKey = releaseSigning.first()?.takeIf { it.isNotBlank() }?.let { keystore ->
        signingConfigs.create("release") {
            storeFile = file(keystore)
            storePassword = releaseSigning[1]
            keyAlias = releaseSigning[2]
            keyPassword = releaseSigning[3]
        }
    }

    buildTypes {
        release {
            isDebuggable = false
            signingConfig = releaseKey ?: signingConfigs.findByName("debug").takeIf { releaseUseExistingDebugKey }
            isMinifyEnabled = true
            isShrinkResources = true
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.toVersion(libs.versions.jvmTarget.get())
        targetCompatibility = JavaVersion.toVersion(libs.versions.jvmTarget.get())
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

val updateMetadata = layout.buildDirectory.file("outputs/update/update.json")

val updateJson = """{"versionCode":$appVersionCode,"versionName":${quoted(appVersionName)}}""" + "\n"

tasks.register("prepareAndroidUpdate") {
    group = "distribution"
    description = "Builds the release APK and generates the GitHub Releases update metadata."
    dependsOn("assembleRelease")
    val metadataFile = updateMetadata
    val metadataContent = updateJson
    inputs.property("metadata", metadataContent)
    outputs.file(metadataFile)
    doLast {
        val output = metadataFile.get().asFile
        output.parentFile.mkdirs()
        output.writeText(metadataContent)
    }
}
