buildscript {
    // Security fixes for Android build-plugin dependencies.
    configurations.classpath {
        resolutionStrategy.force(
            "org.bouncycastle:bcprov-jdk18on:1.87",
            "org.bouncycastle:bcpkix-jdk18on:1.87",
            "com.google.guava:guava:33.8.0-jre",
            "org.apache.commons:commons-lang3:3.22.0",
            "org.bitbucket.b_c:jose4j:0.9.7",
            "org.jdom:jdom2:2.0.6.1",
        )
    }
}

plugins {
    id("com.android.application") version "9.1.1"
    id("com.google.devtools.ksp") version "2.3.16"
    id("androidx.room") version "2.8.5"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
}

val roomVersion = "2.8.5"
val composeBomVersion = "2026.04.01"

android {
    namespace = "com.propresets.camera"
    compileSdk = 36

    flavorDimensions += "edition"
    productFlavors {
        create("manual") {
            dimension = "edition"
            applicationId = "com.propresets.camera"
        }
    }

    buildTypes {
        create("qa") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".qa"
            versionNameSuffix = "-qa"
            matchingFallbacks += listOf("debug")
        }
    }

    buildFeatures {
        compose = true
    }

    defaultConfig {
        minSdk = 31
        targetSdk = 36
        versionCode = 90
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:$composeBomVersion"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-android:2.9.4")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.room:room-runtime:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.room:room-testing:$roomVersion")
    androidTestImplementation("org.jetbrains.kotlin:kotlin-stdlib:2.4.21")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
}

configurations.configureEach {
    if (name == "debugAndroidTestRuntimeClasspath") {
        resolutionStrategy.force(
            "org.jetbrains.kotlinx:kotlinx-serialization-core:1.8.1",
            "org.jetbrains.kotlinx:kotlinx-serialization-core-jvm:1.8.1",
        )
    }
}
