// Modified for Kintline Plus, December 2026.
import java.util.Properties

plugins {
    id("com.android.application")
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    // Hidden framework classes the engine extends; provided by the phone at run time.
    compileOnly(project(":stubs"))
}

// Private signing setup (see README, "Release builds"). Without keystore.properties, debug builds
// use the SDK's debug key and release builds come out unsigned.
val signing = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.kumarsujita6.kintlineplus"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.kumarsujita6.kintlineplus"
        testInstrumentationRunner = "com.kumarsujita6.kintlineplus.app.DisplaySmoke"
        minSdk = 30
        targetSdk = 36
        versionCode = 4
        versionName = "1.1.0-beta"
    }

    signingConfigs {
        if (signing.getProperty("releaseStoreFile") != null) {
            create("release") {
                storeFile = rootProject.file(signing.getProperty("releaseStoreFile"))
                storePassword = signing.getProperty("releaseStorePassword")
                keyAlias = signing.getProperty("releaseKeyAlias")
                keyPassword = signing.getProperty("releaseKeyPassword")
            }
        }
        if (signing.getProperty("debugStoreFile") != null) {
            getByName("debug") {
                storeFile = rootProject.file(signing.getProperty("debugStoreFile"))
                storePassword = signing.getProperty("debugStorePassword")
                keyAlias = signing.getProperty("debugKeyAlias")
                keyPassword = signing.getProperty("debugKeyPassword")
            }
        }
    }

    buildTypes {
        debug {
            versionNameSuffix = "-debug"
        }
        release {
            // The engine is started by class name through app_process, so code is kept unshrunk.
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        abortOnError = true
    }
}

// Keep the offline documents byte-identical to the source repository.
val legalAssets = tasks.register<Sync>("prepareLegalAssets") {
    from(rootProject.projectDir) { include("LICENSE", "NOTICE", "ATTRIBUTIONS.md", "PRIVACY.md", "CHANGELOG.md") }
    into(layout.buildDirectory.dir("generated/plusAssets/legal"))
}
android.sourceSets.getByName("main").assets.srcDir(layout.buildDirectory.dir("generated/plusAssets").get().asFile)
tasks.named("preBuild").configure { dependsOn(legalAssets) }
