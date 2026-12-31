// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.android.kmp.library) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose.multiplatform) apply false
}

val cdgroupVersion = providers.gradleProperty("cdgroupVersion").get()
require(Regex("[0-9]+\\.[0-9]+\\.[0-9]+").matches(cdgroupVersion)) {
    "cdgroupVersion must use MAJOR.MINOR.PATCH."
}
val githubTag = providers.environmentVariable("GITHUB_REF_TYPE")
    .filter { it == "tag" }
    .flatMap { providers.environmentVariable("GITHUB_REF_NAME") }
val expectedTag = "v$cdgroupVersion"
listOfNotNull(githubTag.orNull, providers.gradleProperty("releaseTag").orNull).forEach { tag ->
    require(tag == expectedTag) { "Release tag $tag does not match $expectedTag in gradle.properties." }
}
