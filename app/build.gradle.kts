import java.util.Properties

plugins {
    id("com.android.application") version "9.2.1"
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.21"
}

val pagerLanHost = providers.gradleProperty("pagerLanHost")
    .orElse(providers.fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText.map { text ->
        Properties().apply { text.reader().use { load(it) } }.getProperty("pagerLanHost", "")
    })
    .orElse("")
    .get()

if (pagerLanHost.isNotEmpty()) {
    val octets = pagerLanHost.split('.').mapNotNull { it.toIntOrNull() }
    val canonicalIpv4 = octets.size == 4 && octets.all { it in 0..255 } &&
        pagerLanHost == octets.joinToString(".")
    require(canonicalIpv4 && (
        octets[0] == 10 ||
            octets[0] == 172 && octets[1] in 16..31 ||
            octets[0] == 192 && octets[1] == 168
        )) {
        "pagerLanHost must be a canonical RFC 1918 IPv4 address or empty."
    }
}

abstract class GeneratePagerNetworkSecurityConfig : DefaultTask() {
    @get:Input
    abstract val lanHost: Property<String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        val hosts = listOf("172.16.52.1", lanHost.get()).filter(String::isNotEmpty).distinct()
        val configFile = outputDirectory.file("xml/network_security_config.xml").get().asFile
        configFile.parentFile.mkdirs()
        configFile.writeText(buildString {
            appendLine("""<?xml version="1.0" encoding="utf-8"?>""")
            appendLine("<network-security-config>")
            appendLine("""    <base-config cleartextTrafficPermitted="false" />""")
            appendLine("""    <domain-config cleartextTrafficPermitted="true">""")
            for (host in hosts) {
                appendLine("""        <domain includeSubdomains="false">$host</domain>""")
            }
            appendLine("    </domain-config>")
            appendLine("</network-security-config>")
        })
    }
}

android {
    namespace = "dev.pager.companion"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.pager.companion"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        buildConfigField("String", "PAGER_LAN_HOST", "\"$pagerLanHost\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

androidComponents.onVariants { variant ->
    val variantName = variant.name.replaceFirstChar { it.uppercaseChar() }
    val generateConfig = tasks.register<GeneratePagerNetworkSecurityConfig>(
        "generate${variantName}PagerNetworkSecurityConfig",
    ) {
        lanHost.set(pagerLanHost)
    }
    variant.sources.res?.addGeneratedSourceDirectory(
        generateConfig,
        GeneratePagerNetworkSecurityConfig::outputDirectory,
    )
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.06.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.runtime:runtime")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    // Compose UI test pulls an Espresso version that calls a removed API on Android 17.
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
