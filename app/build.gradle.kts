plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.roborazzi)
    alias(libs.plugins.baselineprofile)
}

android {
    namespace = "com.biskyt.myplexplayer"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.biskyt.myplexplayer"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = 36
        versionCode = 147
        versionName = "1.38.1"
        ndk { abiFilters += listOf("armeabi-v7a", "arm64-v8a") }
        // TV boxes and phones are ARM. The emulator runs on CI (x86 or x86_64) ask for their ABI too:
        // -PemulatorAbi=x86_64. This is for every build type, because the benchmark builds (benchmarkRelease and
        // nonMinifiedRelease, see the :baselineprofile module) are made from release. Builds without it stay as devices
        // get them.
        providers.gradleProperty("emulatorAbi").orNull?.let { ndk { abiFilters += it } }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        manifestPlaceholders["appLabel"] = "@string/app_name"
    }

    // Only the languages the app has words for (AppText.languages): libraries' others would add size for nothing.
    androidResources { localeFilters += listOf("en", "en-rGB", "en-rUS", "es", "pt", "pt-rBR", "fr") }

    // The language is chosen in the app, not only by the device's: Play must install every language, not just the
    // device's (a few hundred KB).
    bundle { language { enableSplit = false } }

    signingConfigs {
        // A shared, public debug key so builds from any machine (or CI) install over each other when sideloading.
        // For distribution, set MYPLEX_KEYSTORE and MYPLEX_KEYSTORE_PASSWORD (MYPLEX_KEY_ALIAS defaults to "myplexplayer" and
        // MYPLEX_KEY_PASSWORD to the keystore password, as keytool uses one password for both).
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        create("release") {
            val store = System.getenv("MYPLEX_KEYSTORE")
            if (store != null) {
                storeFile = file(store)
                storePassword = System.getenv("MYPLEX_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("MYPLEX_KEY_ALIAS") ?: "myplexplayer"
                keyPassword = System.getenv("MYPLEX_KEY_PASSWORD") ?: storePassword
            } else {
                initWith(getByName("debug"))
            }
        }
    }

    buildTypes {
        debug {
            // A test APK for the owner (test-build.yml, -PtestBuild): it installs next to the released app.
            if (providers.gradleProperty("testBuild").isPresent) {
                applicationIdSuffix = ".test"
                versionNameSuffix = "-test"
                manifestPlaceholders["appLabel"] = "MyPlexPlayer test"
            }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // java.time (dates and times) on Android 7 (Fire OS 6), which has it only from Android 8.0.
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // These libraries' native code (FFmpeg, DataStore, graphics) comes stripped already. Without an NDK (CI, the release
    // runner) AGP cannot strip it again and warns: keep it as it is, which gives the same APK. Only these: another
    // library's code still gets the warning if it cannot be stripped.
    packaging {
        jniLibs {
            keepDebugSymbols += listOf("libac3enc.so", "libandroidx.graphics.path.so", "libdatastore_shared_counter.so", "libffmpegJNI.so")
                .map { "**/$it" }
        }
    }

    // Room's exported schemas, so migration tests can open old database versions.
    sourceSets["debug"].assets.srcDir("$projectDir/schemas")
    // The compose rules that keep a test's composition on the main thread (testutil/ComposeRules.kt), for the JVM tests
    // and the emulator's SmokeTest alike.
    sourceSets["test"].java.srcDir("src/sharedTest/java")
    sourceSets["androidTest"].java.srcDir("src/sharedTest/java")

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            // Three test JVMs for four cores (each needs about 1 GB), up to 4: as MyTVPlayer, which measured 236 s with 2
            // on CI's 4 cores, 160 s with 3, and 160 s with 4. Each JVM has its own app, database and settings.
            it.maxParallelForks = (Runtime.getRuntime().availableProcessors() * 3 / 4).coerceIn(1, 4)
            it.systemProperty("robolectric.graphicsMode", "NATIVE")
            // Store graphics and screenshots (StoreAssetsTest) are only made when asked for: -PstoreAssets
            it.systemProperty("storeAssets", project.hasProperty("storeAssets").toString())
            it.systemProperty("storeLanguage", project.findProperty("storeLanguage")?.toString().orEmpty())
        }
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
        // Lint looks for Android faults in the app's own code. ktlint checks the tests' format, and detekt the JVM
        // tests' names and complexity (as MyTVPlayer, 2026-12-28).
        ignoreTestSources = true
        // A release build does not run lint again: its pull request's CI ran lintDebug on the same code, and the release
        // workflow refuses a commit whose pull request checks did not pass.
        checkReleaseBuilds = false
    }
}

// Unit tests run against debug only: they need its extras (Room schemas for migration tests, the Compose test
// activity), and a release run would only repeat them.
androidComponents {
    beforeVariants(selector().withBuildType("release")) {
        it.hostTests[com.android.build.api.variant.HostTestBuilder.UNIT_TEST_TYPE]?.enable = false
    }
    // A test APK's version code (test-build.yml: 1 000 000 and the run number) always goes up, so a newer one installs.
    onVariants(selector().withBuildType("debug")) { variant ->
        providers.gradleProperty("testBuild").orNull?.toIntOrNull()?.let { code -> variant.outputs.forEach { it.versionCode.set(code) } }
    }
}

kotlin {
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.generateKotlin", "true")
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    // The baseline profile (the code compiled ahead of time), made by :baselineprofile. AndroidX ProfileInstaller
    // installs it on devices that get the app from an APK or another store, not from Play. It comes with Compose and
    // Coil already, so it is not a dependency of its own here.
    baselineProfile(project(":baselineprofile"))
    implementation(project(":core"))

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.tv.material)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.coroutines.android)

    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.exoplayer.dash)
    implementation(libs.media3.ui.compose)
    // Only for SubtitleView: the Compose video surface draws no subtitles.
    implementation(libs.media3.ui)
    implementation(libs.media3.ffmpeg.decoder)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    implementation(libs.room.paging)
    ksp(libs.room.compiler)
    implementation(libs.paging.compose)
    implementation(libs.work.runtime)
    implementation(libs.tvprovider)
    implementation(libs.datastore.preferences)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    // QR codes for the support links (the core encoder only; no camera or Android parts).
    implementation(libs.zxing.core)

    testImplementation(libs.junit)
    testImplementation(testFixtures(project(":core")))
    testImplementation(libs.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.room.testing)
    testImplementation(libs.paging.testing)
    testImplementation(libs.work.testing)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)

    // Smoke tests on a real Android (an emulator on CI): what Robolectric's JVM can't show, e.g. ICU regexes.
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.okhttp.mockwebserver)
    androidTestImplementation(libs.coroutines.test)
}

// The benchmark builds' own app class (src/benchmark: BenchmarkApp, with the stand-in for plex.tv). Never in a release
// or debug build. In finalizeDsl, after the baselineprofile plugin makes these build types: it gives them release's
// manifest.
androidComponents {
    finalizeDsl { android ->
        android.sourceSets.matching { it.name == "benchmarkRelease" || it.name == "nonMinifiedRelease" }.configureEach {
            java.srcDir("src/benchmark/java")
            manifest.srcFile("src/benchmark/AndroidManifest.xml")
        }
    }
}
