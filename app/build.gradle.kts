import com.android.build.api.artifact.SingleArtifact
import java.util.Properties

// AGP 9 compiles Kotlin itself ("built-in Kotlin"), so the Kotlin Android plugin is not applied.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

// Release signing is read from keystore.properties in the project root, if present.
// Never commit that file or the keystore (both are in .gitignore). See README.md.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "app.shutterproof"
    // Compose 1.13 needs the Android 17.2 SDK (API 37, minor level 2).
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        // Change this to a package name you control before registering the app for
        // Android developer verification or distributing it.
        applicationId = "io.github.klopem.shutterproof"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
    }

    signingConfigs {
        if (!keystoreProperties.isEmpty) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (!keystoreProperties.isEmpty) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    testOptions {
        // Robolectric renders the Compose screens in plain JVM unit tests.
        unitTests.isIncludeAndroidResources = true
    }
}

// The screen tests also write screenshots, which Gradle doesn't track. Test results taken from
// the build cache would come without them, so always run the tests instead.
tasks.withType<Test>().configureEach {
    outputs.cacheIf("screen tests write untracked screenshots") { false }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// ---------------------------------------------------------------------------------
// Privacy guard: Shutterproof must never be able to reach the network. AndroidManifest.xml
// strips INTERNET with tools:node="remove"; this task fails any build whose merged
// manifest still requests it (for example after a library update).
// ---------------------------------------------------------------------------------
abstract class VerifyNoInternetPermission : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:OutputFile
    abstract val marker: RegularFileProperty

    @TaskAction
    fun verify() {
        val manifest = mergedManifest.get().asFile.readText()
        val forbidden = listOf("android.permission.INTERNET")
        val found = forbidden.filter { permission ->
            Regex("""<uses-permission[^>]*android:name="${Regex.escape(permission)}"""")
                .containsMatchIn(manifest)
        }
        if (found.isNotEmpty()) {
            throw GradleException(
                "Shutterproof must never get network access, but the merged manifest requests " +
                    found.joinToString() + ". Find the library that adds it and keep the " +
                    "tools:node=\"remove\" entry in AndroidManifest.xml.",
            )
        }
        marker.get().asFile.writeText("ok\n")
    }
}

androidComponents {
    onVariants { variant ->
        val variantName = variant.name.replaceFirstChar { it.uppercase() }
        val verify = tasks.register<VerifyNoInternetPermission>("verify${variantName}NoInternet") {
            mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
            marker.set(layout.buildDirectory.file("intermediates/verify-no-internet/${variant.name}/ok.txt"))
        }
        tasks.matching { it.name == "assemble$variantName" || it.name == "bundle$variantName" || it.name == "check" }
            .configureEach { dependsOn(verify) }
    }
}
