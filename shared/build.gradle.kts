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

    @get:Input
    abstract val supabaseUrl: Property<String>

    @get:Input
    abstract val publishableKey: Property<String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val properties = Properties().apply { load(StringReader(propertiesText.get())) }
        val url = supabaseUrl.get().ifEmpty { properties.getProperty("url", "") }
        val key = publishableKey.get().ifEmpty { properties.getProperty("publishableKey", "") }
        require(url.isEmpty() == key.isEmpty()) { "Set both the Supabase URL and the publishable key." }
        require(key.isEmpty() || key.startsWith("sb_publishable_")) {
            "The app must use a Supabase publishable key."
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
                    const val url = ${literal(url)}
                    const val key = ${literal(key)}
                }
                """.trimIndent() + "\n"
            )
        }
    }
}

val generateSupabaseConfig by tasks.registering(GenerateSupabaseConfig::class) {
    val configDirectory = rootProject.layout.projectDirectory
    val configFile = providers.gradleProperty("supabaseConfigFile")
        .map { configDirectory.file(it) }
        .orElse(configDirectory.file("supabase.properties"))
    propertiesText.set(
        providers.fileContents(configFile).asText.orElse("")
    )
    supabaseUrl.set(providers.environmentVariable("CDGROUP_SUPABASE_URL").orElse(""))
    publishableKey.set(providers.environmentVariable("CDGROUP_SUPABASE_PUBLISHABLE_KEY").orElse(""))
    outputDirectory.set(layout.buildDirectory.dir("generated/supabaseConfig"))
}

val versionSources = layout.buildDirectory.dir("generated/appVersion")
val generateAppVersion by tasks.registering {
    val versionName = providers.gradleProperty("cdgroupVersion").get()
    val outputDirectory = versionSources
    inputs.property("versionName", versionName)
    outputs.dir(outputDirectory)
    doLast {
        val source = outputDirectory.get().file("AppVersion.kt").asFile
        source.parentFile.mkdirs()
        source.writeText(
            "package com.example.cdgroup.config\n\n" +
                "internal const val AppVersionName = \"$versionName\"\n"
        )
    }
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
            kotlin.srcDir(files(versionSources).builtBy(generateAppVersion))
            dependencies {
                implementation(libs.compose.multiplatform.runtime)
                implementation(libs.compose.multiplatform.foundation)
                implementation(libs.compose.multiplatform.ui)
                implementation(libs.compose.multiplatform.resources)
                implementation(libs.compose.multiplatform.material3)
                implementation(libs.compose.material.icons.core)
                implementation(libs.compose.material.icons.extended)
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
        jsMain.dependencies {
            implementation(npm("docx-preview", "0.3.7"))
            implementation(npm("fflate", "0.8.2"))
        }

    }
}

compose.resources {
    packageOfResClass = "com.example.cdgroup.resources"
}

tasks.named<Sync>("jsBrowserDistribution") {
    exclude("skiko.wasm", "skiko.mjs", "skikod8.mjs", "js-reexport-symbols.mjs")
    doLast {
        val index = destinationDir.resolve("index.html")
        var html = index.readText()
        for (entry in listOf("cdgroup", "startup")) {
            val script = destinationDir.resolve("$entry.js")
            val digest = MessageDigest.getInstance("SHA-256").digest(script.readBytes())
                .take(8).joinToString("") { "%02x".format(it) }
            val versionedName = "$entry.$digest.js"
            val source = "src=\"./$entry.js\""
            check(source in html) { "Missing $entry.js in index.html" }
            check(script.renameTo(destinationDir.resolve(versionedName))) { "Could not version $entry.js" }
            html = html.replace(source, "src=\"./$versionedName\"")
        }
        index.writeText(html)
    }
}
