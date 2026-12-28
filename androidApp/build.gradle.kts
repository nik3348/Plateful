import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}

// Written by `./plateful setup`. Without it the app is built with the connector off.
val connector = Properties().apply {
    providers.fileContents(rootProject.layout.projectDirectory.file("connector.properties")).asText.orNull
        ?.let { load(it.reader()) }
}

dependencies {
    implementation(projects.sharedLogic)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.runtime)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui)
    implementation(libs.compose.components.resources)
    implementation(libs.compose.uiToolingPreview)
    implementation(libs.androidx.lifecycle.viewmodelCompose)
    implementation(libs.androidx.lifecycle.runtimeCompose)

    debugImplementation(libs.compose.uiTooling)

    testImplementation(libs.kotlin.testJunit)
    testImplementation(libs.junit)
    testImplementation(libs.org.json) // Android's own copy is only a stub in unit tests
}

android {
    namespace = "com.eightbitstack.plateful"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        // The old name on purpose: with another id Android sees a different app, without the saved data
        applicationId = "com.eightbitstack.toolbox"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"
        buildConfigField("String", "CONNECTOR_URL", "\"${connector.getProperty("url", "")}\"")
        buildConfigField("String", "CONNECTOR_TOKEN", "\"${connector.getProperty("token", "")}\"")
    }
    buildFeatures {
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}