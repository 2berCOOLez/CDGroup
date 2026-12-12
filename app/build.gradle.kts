plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

fun quoted(value: String) = "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""

val emailConfirmationHost = providers.gradleProperty("emailConfirmationHost").orNull.orEmpty()
val releaseUseExistingDebugKey = providers.gradleProperty("releaseUseExistingDebugKey")
    .map(String::toBoolean).getOrElse(false)

android {
    namespace = "com.example.cdgroup"
    compileSdk = libs.versions.androidCompileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.example.cdgroup"
        minSdk = libs.versions.androidMinSdk.get().toInt()
        targetSdk = 36
        versionCode = 2
        versionName = "2.1"
        buildConfigField("String", "EMAIL_CONFIRMATION_HOST", quoted(emailConfirmationHost))
        manifestPlaceholders["emailConfirmationHost"] = emailConfirmationHost.ifEmpty { "cdgroup.invalid" }
    }

    buildTypes {
        release {
            isDebuggable = false
            // Debug signing requires an explicit build option.
            if (releaseUseExistingDebugKey) signingConfig = signingConfigs.getByName("debug")
            optimization {
                enable = false
            }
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
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
