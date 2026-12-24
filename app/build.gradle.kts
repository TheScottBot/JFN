plugins {
    alias(libs.plugins.android.application)
}

// The release key stays outside the repository and its password comes only from the
// environment. Without them a release build is left unsigned, as F-Droid needs.
val releaseKeystore = File(System.getProperty("user.home"), "Keystores/jfn-release.jks")
val releasePassword: String? = providers.environmentVariable("JFN_KEYSTORE_PASSWORD").orNull
val canSignRelease = releaseKeystore.isFile && !releasePassword.isNullOrEmpty()

android {
    namespace = "fyi.punkdev.jfn"
    compileSdk = 37

    defaultConfig {
        applicationId = "fyi.punkdev.jfn"
        minSdk = 29
        targetSdk = 37
        versionCode = 2
        versionName = "1.0.1"
    }

    signingConfigs {
        if (canSignRelease) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = releasePassword
                keyAlias = "jfn"
                keyPassword = releasePassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
    }

    // Google Play's encrypted dependency list, which F-Droid does not accept.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    lint {
        warningsAsErrors = true
        abortOnError = true
        // These compare against whatever was published today, so the same commit could pass then fail.
        disable += setOf("AndroidGradlePluginVersion", "GradleDependency", "NewerVersionAvailable")
        // The app stores nothing, so there is nothing to back up or transfer.
        disable += "DataExtractionRules"
        // The icon keeps its own colours rather than taking the wallpaper's.
        disable += "MonochromeLauncherIcon"
    }

    testOptions {
        unitTests.all { it.useJUnitPlatform() }
    }
}

kotlin {
    compilerOptions {
        allWarningsAsErrors.set(true)
    }
}

dependencies {
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
