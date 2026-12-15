import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("androidx.navigation.safeargs.kotlin")
    id("kotlin-kapt")
    id("kotlin-parcelize")
    id("com.google.dagger.hilt.android")
    id("de.mannodermaus.android-junit5") version "1.14.0.0"
}

// Baca local.properties untuk mendapatkan base URL environment "local".
// File ini tidak ikut ter-commit (.gitignore), jadi tiap developer mengisi sendiri.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val localKiosskuBaseUrl: String = localProperties.getProperty("kiosskuBackendBaseUrl") ?: ""
val localRegionBaseUrl: String = localProperties.getProperty("indonesiaRegionApiBaseUrl") ?: ""
val localSupabaseUrl: String = localProperties.getProperty("supabaseUrl")
    ?.trim()
    ?.removeSurrounding("\"")
    ?.takeIf { it.isNotBlank() }
    ?: "https://ypgfklomzhayhscwozoc.supabase.co"
val localSupabaseAnonKey: String = localProperties.getProperty("supabaseAnonKey")
    ?.trim()
    ?.removeSurrounding("\"")
    ?.takeIf { it.isNotBlank() }
    ?: "sb_publishable_RBZ0V7QmwhqP5JH4SmLGyg_PyCg5AEr"

fun String.asBuildConfigString(): String =
    "\"${replace("\\", "\\\\").replace("\"", "\\\"")}\""

android {
    namespace = "com.itpens.kiossku"
    compileSdk = 36

    buildFeatures {
        buildConfig = true
        viewBinding = true
        dataBinding = true
        compose = true
    }

    defaultConfig {
        applicationId = "com.itpens.kiossku"
        minSdk = 23
        targetSdk = 33
        versionCode = 1
        versionName = "1.0"

        buildConfigField("String", "SUPABASE_URL", localSupabaseUrl.asBuildConfigString())
        buildConfigField("String", "SUPABASE_ANON_KEY", localSupabaseAnonKey.asBuildConfigString())

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        create("staging") {
            buildConfigField("String", "KIOSSSKU_BASE_URL", "\"https://dev.kiossku.com/be-api/v1/\"")
            buildConfigField("String", "INDONESIA_REGION_BASE_URL", "\"https://ibnux.github.io/data-indonesia/\"")
        }

        getByName("release") {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            buildConfigField("String", "KIOSSSKU_BASE_URL", "\"https://kiossku.com/be-api/v1/\"")
            buildConfigField("String", "INDONESIA_REGION_BASE_URL", "\"https://ibnux.github.io/data-indonesia/\"")
        }

        getByName("debug") {
            buildConfigField("String", "KIOSSSKU_BASE_URL", localKiosskuBaseUrl)
            buildConfigField("String", "INDONESIA_REGION_BASE_URL", localRegionBaseUrl)
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true

        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }
}

dependencies {

    implementation("androidx.core:core-ktx:1.18.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("com.google.android.material:material:1.13.0")
    implementation("androidx.constraintlayout:constraintlayout:2.2.1")

    // FIREBASE
    implementation(platform("com.google.firebase:firebase-bom:31.0.2"))

    // PICASSO
    implementation("com.squareup.picasso:picasso:2.8")

    implementation("androidx.navigation:navigation-fragment-ktx:2.9.8")
    implementation("androidx.navigation:navigation-ui-ktx:2.9.8")
    implementation("androidx.legacy:legacy-support-v4:1.0.0")
    implementation("androidx.lifecycle:lifecycle-livedata-ktx:2.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.10.0")

    // https://mvnrepository.com/artifact/commons-io/commons-io
    implementation("commons-io:commons-io:2.11.0")


    // GSON Converter & Retrofit
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.10.0")
    implementation("androidx.activity:activity-compose:1.12.4")

    // JUnit 4 (dipertahankan untuk kompatibilitas Robolectric)
    testImplementation("junit:junit:4.13.2")
    testRuntimeOnly("org.junit.vintage:junit-vintage-engine")

    // Robolectric: unit test Android di JVM (masih berbasis JUnit 4, jalan via vintage engine)
    testImplementation("org.robolectric:robolectric:4.18.1")

    // JUnit 5 (Jupiter)
    testImplementation(platform("org.junit:junit-bom:5.14.5"))
    testImplementation("org.junit.jupiter:junit-jupiter-api")
    testImplementation("org.junit.jupiter:junit-jupiter-params")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine")

    // MockK untuk mocking di unit test JVM
    testImplementation("io.mockk:mockk:1.14.13")

    // Coroutines test
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")

    // Pact consumer contract tests
    // 4.4.9 is used because 4.5.x pulls Kotlin 1.9 metadata through the
    // Pact plugin driver, which is incompatible with this project's Kotlin 1.7.20.
    testImplementation("au.com.dius.pact.consumer:junit5:4.4.9")

    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")


    // Compose
    val composeBom = platform("androidx.compose:compose-bom:2026.06.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)
    debugImplementation(composeBom)

    // User Interface
    implementation("androidx.compose.ui:ui")
    //implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material")

    // Semua material icon
    implementation("androidx.compose.material:material-icons-extended")

    // Android Studio Preview support
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // compose navigation
    implementation("androidx.navigation:navigation-compose:2.9.8")

    // Compose viewModel
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")

    // Compose constraint layout
    implementation("androidx.constraintlayout:constraintlayout-compose:1.1.2")

    implementation("com.google.accompanist:accompanist-appcompat-theme:0.36.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    // Compose UI test di JVM via Robolectric (unit test)
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.navigation:navigation-testing:2.9.8")
    testImplementation("androidx.test.espresso:espresso-core:3.7.0")

    // Coil Compose
    implementation("io.coil-kt:coil-compose:2.7.0")

    // SUPABASE (pinned to 3.6.0: last stable line built with Kotlin 2.3.21)
    implementation(platform("io.github.jan-tennert.supabase:bom:3.6.0"))
    implementation("io.github.jan-tennert.supabase:auth-kt")
    implementation("io.github.jan-tennert.supabase:storage-kt")
    implementation("io.ktor:ktor-client-android:3.4.3")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")

    // DAGGER HILT
    implementation("com.google.dagger:hilt-android:${rootProject.extra["hilt_version"]}")
    implementation("androidx.hilt:hilt-navigation-compose:1.2.0")
    kapt("com.google.dagger:hilt-android-compiler:${rootProject.extra["hilt_version"]}")

    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.0.4")
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_1_8)
    }
}

kapt {
    correctErrorTypes = true
}

// Pact writes generated consumer contracts to ../pact, shared with the backend repo.
val pactDir = rootProject.projectDir.parentFile.resolve("pact")

tasks.withType<Test>().configureEach {
    systemProperty("pact.rootDir", pactDir.absolutePath)
    doFirst {
        pactDir.mkdirs()
    }
}
