plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
}

fun signingValue(name: String): String? =
    (project.findProperty(name)?.toString() ?: System.getenv(name))?.takeIf(String::isNotBlank)

val rustoreProjectId = project.findProperty("RUSTORE_PROJECT_ID")?.toString().orEmpty()
val releaseStoreFile = signingValue("KIBERZAPIS_KEYSTORE_FILE")
    ?: rootProject.file("kiberzapis.keystore").takeIf { it.isFile }?.absolutePath
val releaseStorePassword = signingValue("KIBERZAPIS_KEYSTORE_PASSWORD").orEmpty()
val releaseKeyAlias = signingValue("KIBERZAPIS_KEY_ALIAS").orEmpty()
val releaseKeyPassword = signingValue("KIBERZAPIS_KEY_PASSWORD").orEmpty()
if (releaseStoreFile != null) {
    require(releaseStorePassword.isNotEmpty() && releaseKeyAlias.isNotEmpty() && releaseKeyPassword.isNotEmpty()) {
        "Для release-подписи задайте KIBERZAPIS_KEYSTORE_PASSWORD, KIBERZAPIS_KEY_ALIAS и KIBERZAPIS_KEY_PASSWORD"
    }
}

android {
    namespace = "com.kiberzapis.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.kiberzapis.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 4
        versionName = "1.2.1"

        buildConfigField("String", "RUSTORE_PROJECT_ID", "\"$rustoreProjectId\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }
        manifestPlaceholders["usesCleartextTraffic"] = "false"
    }

    signingConfigs {
        if (releaseStoreFile != null) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            buildConfigField("String", "SERVER_URL", "\"${project.findProperty("KIBERONE_SERVER_URL") ?: "https://kiber-zapis.ru/api/v1/"}\"")
            buildConfigField("boolean", "RUSTORE_PUSH_TEST_MODE", "${project.findProperty("RUSTORE_PUSH_TEST_MODE") ?: "false"}")
            manifestPlaceholders["usesCleartextTraffic"] = "true"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (releaseStoreFile != null) signingConfig = signingConfigs.getByName("release")
            buildConfigField("String", "SERVER_URL", "\"https://kiber-zapis.ru/api/v1/\"")
            buildConfigField("boolean", "RUSTORE_PUSH_TEST_MODE", "false")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.8.5")

    implementation("com.google.dagger:hilt-android:2.52")
    ksp("com.google.dagger:hilt-android-compiler:2.52")
    implementation("androidx.hilt:hilt-navigation-compose:1.2.0")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.jakewharton.retrofit:retrofit2-kotlinx-serialization-converter:1.0.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    implementation("ru.rustore.sdk:pushclient:7.5.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
