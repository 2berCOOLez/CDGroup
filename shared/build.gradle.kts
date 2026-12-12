import java.io.StringReader
import java.security.MessageDigest
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsEnvSpec
import org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsPlugin

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.multiplatform)
}

rootProject.plugins.withType<NodeJsPlugin> {
    rootProject.the<NodeJsEnvSpec>().download = false
}
plugins.withType<NodeJsPlugin> {
    the<NodeJsEnvSpec>().download = false
}

abstract class GenerateSupabaseConfig : DefaultTask() {
    @get:Input
    abstract val propertiesText: Property<String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val properties = Properties().apply { load(StringReader(propertiesText.get())) }
        val key = properties.getProperty("publishableKey", "")
        require(key.isEmpty() || key.startsWith("sb_publishable_")) {
            "supabase.properties must use a Supabase publishable key for browser builds."
        }
        fun literal(value: String) = value.map { char ->
            "\\u" + char.code.toString(16).padStart(4, '0')
        }.joinToString("", prefix = "\"", postfix = "\"")

        outputDirectory.file("SupabaseConfig.kt").get().asFile.apply {
            parentFile.mkdirs()
            writeText(
                """
                package com.example.cdgroup.config

                internal object SupabaseConfig {
                    const val url = ${literal(properties.getProperty("url", ""))}
                    const val key = ${literal(key)}
                }
                """.trimIndent() + "\n"
            )
        }
    }
}

val generateSupabaseConfig by tasks.registering(GenerateSupabaseConfig::class) {
    propertiesText.set(
        providers.fileContents(rootProject.layout.projectDirectory.file("supabase.properties")).asText.orElse("")
    )
    outputDirectory.set(layout.buildDirectory.dir("generated/supabaseConfig"))
}

kotlin {
    android {
        namespace = "com.example.cdgroup.shared"
        compileSdk = libs.versions.androidCompileSdk.get().toInt()
        minSdk = libs.versions.androidMinSdk.get().toInt()
        androidResources { enable = true }
        compilerOptions { jvmTarget.set(JvmTarget.fromTarget(libs.versions.jvmTarget.get())) }
    }

    js {
        browser {
            commonWebpackConfig { outputFileName = "cdgroup.js" }
        }
        binaries.executable()
    }

    sourceSets {
        commonMain {
            kotlin.srcDir(generateSupabaseConfig.flatMap { it.outputDirectory })
            dependencies {
                implementation(libs.compose.multiplatform.runtime)
                implementation(libs.compose.multiplatform.foundation)
                implementation(libs.compose.multiplatform.ui)
                implementation(libs.compose.multiplatform.resources)
                implementation(libs.compose.multiplatform.material3)
                implementation(libs.compose.material.icons.core)
                implementation(libs.lifecycle.multiplatform.viewmodel.compose)
                implementation(libs.lifecycle.multiplatform.runtime.compose)
                api(libs.kotlinx.collections.immutable)
                implementation(libs.kotlinx.datetime)
                implementation(libs.supabase.auth)
                implementation(libs.supabase.postgrest)
                implementation(libs.supabase.storage)
            }
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.ktor.client.android)
        }

    }
}

compose.resources {
    packageOfResClass = "com.example.cdgroup.resources"
}

// Static hosts can cache JavaScript for a year. A new bundle must have a new
// URL even when the Android/application version has not changed.
tasks.named<Sync>("jsBrowserDistribution") {
    doLast {
        val bundle = destinationDir.resolve("cdgroup.js")
        val digest = MessageDigest.getInstance("SHA-256").digest(bundle.readBytes())
            .joinToString("") { "%02x".format(it) }.take(16)
        val versionedName = "cdgroup.$digest.js"
        bundle.copyTo(destinationDir.resolve(versionedName), overwrite = true)

        val index = destinationDir.resolve("index.html")
        val script = Regex("""src=["']\./cdgroup\.js(?:\?[^"']*)?["']""")
        val html = index.readText()
        check(script.containsMatchIn(html)) { "Missing CDGroup entry script in index.html" }
        index.writeText(html.replace(script, "src=\"./$versionedName\""))
    }
}
