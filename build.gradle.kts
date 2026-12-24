// The release build. For a quick test build without Gradle, use ./build.sh
plugins { alias(libs.plugins.android.application) }

android {
    namespace = "app.carhome.launcher"
    compileSdk = 36
    defaultConfig {
        applicationId = "carhome.launcher"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.0.1"
    }
    sourceSets.getByName("main") {
        manifest.srcFile("AndroidManifest.xml")
        java.setSrcDirs(listOf("src"))
        res.setSrcDirs(listOf("res"))
    }
    sourceSets.getByName("test").java.setSrcDirs(listOf("test/unit"))
    // Anyone, F-Droid included, can rebuild the released app exactly, so nothing extra goes into it.
    dependenciesInfo { includeInApk = false }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_11; targetCompatibility = JavaVersion.VERSION_11 }
    // Icons are looked up by name, so nothing may be renamed or removed.
    buildTypes { release { isMinifyEnabled = false; vcsInfo.include = false } }
    lint { abortOnError = false }
}

dependencies { testImplementation(libs.junit) }
