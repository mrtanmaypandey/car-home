// The release build. For a quick test build without Gradle, use ./build.sh
plugins { alias(libs.plugins.android.application) }

android {
    namespace = "app.carhome.launcher"
    compileSdk = 36
    defaultConfig {
        applicationId = "app.carhome.launcher"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
    }
    sourceSets.getByName("main") {
        manifest.srcFile("AndroidManifest.xml")
        java.setSrcDirs(listOf("src"))
        res.setSrcDirs(listOf("res"))
    }
    sourceSets.getByName("test").java.setSrcDirs(listOf("test/unit"))
    compileOptions { sourceCompatibility = JavaVersion.VERSION_11; targetCompatibility = JavaVersion.VERSION_11 }
    // Icons are looked up by name, so nothing may be renamed or removed.
    buildTypes { release { isMinifyEnabled = false } }
    lint { abortOnError = false }
}

dependencies { testImplementation(libs.junit) }
