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

abstract class GenerateCameraCatalogAsset : org.gradle.api.DefaultTask() {
    @get:org.gradle.api.tasks.InputFile
    abstract val sourceFile: org.gradle.api.file.RegularFileProperty

    @get:org.gradle.api.tasks.OutputDirectory
    abstract val outputDirectory: org.gradle.api.file.DirectoryProperty

    @org.gradle.api.tasks.TaskAction
    fun generate() {
        val destination = outputDirectory.file("camera-packages.json").get().asFile
        destination.parentFile.mkdirs()
        sourceFile.get().asFile.copyTo(destination, overwrite = true)
    }
}

val roomVersion = "2.8.5"
val composeBomVersion = "2026.04.01"

android {
    namespace = "com.propresets.camera"
    compileSdk = 36
    testBuildType = "qa"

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
        versionCode = 92
        versionName = "1.0.2"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

val cameraPackageCatalogFile = rootProject.layout.projectDirectory.file("docs/maint-v1.0.1/reference/CAMERA_PACKAGES.json")
val cameraManifestFile = rootProject.layout.projectDirectory.file("app/src/main/AndroidManifest.xml")
val validateCameraPackageCatalog = tasks.register("validateCameraPackageCatalog") {
    inputs.file(cameraPackageCatalogFile)
    inputs.file(cameraManifestFile)
    doLast {
        @Suppress("UNCHECKED_CAST")
        val entries = groovy.json.JsonSlurper().parse(cameraPackageCatalogFile.asFile) as List<Map<String, Any?>>
        val ids = entries.map { it["id"] as? String ?: error("Camera package catalog entry has no stable id") }
        check(ids.size == ids.distinct().size) { "Camera package catalog IDs must be unique" }
        val packagesByManufacturer = entries.map { entry ->
            val id = entry["id"] as String
            id to (entry["paquetes"] as? List<String> ?: emptyList())
        }
        check(packagesByManufacturer.all { (_, packages) -> packages.size == packages.distinct().size }) {
            "Camera package catalog contains duplicate candidates within a manufacturer"
        }
        val packages = packagesByManufacturer.flatMap { it.second }.distinct()
        val manifest = cameraManifestFile.asFile.readText()
        val declaredPackages = Regex("""<package android:name="([^"]+)"\s*/>""")
            .findAll(manifest).map { it.groupValues[1] }.toList()
        check(declaredPackages.size == declaredPackages.distinct().size) { "Manifest contains duplicate camera package visibility declarations" }
        check(packages.toSet() == declaredPackages.toSet()) {
            "Manifest camera package queries differ from CAMERA_PACKAGES.json; missing=${packages.toSet() - declaredPackages.toSet()} extra=${declaredPackages.toSet() - packages.toSet()}"
        }
        check("android.permission.QUERY_ALL_PACKAGES" !in manifest) { "QUERY_ALL_PACKAGES is forbidden" }
        check("android.media.action.STILL_IMAGE_CAMERA" in manifest && "android.intent.category.APP_CAMERA" in manifest) {
            "Manifest must expose only the standard camera intent queries used by runtime detection"
        }
    }
}
val syncCameraPackageCatalog = tasks.register<GenerateCameraCatalogAsset>("syncCameraPackageCatalog") {
    dependsOn(validateCameraPackageCatalog)
    sourceFile.set(cameraPackageCatalogFile)
    outputDirectory.set(layout.buildDirectory.dir("generated/cameraPackageCatalogAssets"))
}
androidComponents.onVariants(androidComponents.selector().all()) { variant ->
    variant.sources.assets?.addGeneratedSourceDirectory(syncCameraPackageCatalog) { it.outputDirectory }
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
    if (name.endsWith("AndroidTestRuntimeClasspath", ignoreCase = true)) {
        resolutionStrategy.force(
            "org.jetbrains.kotlinx:kotlinx-serialization-bom:1.8.1",
            "org.jetbrains.kotlinx:kotlinx-serialization-core:1.8.1",
            "org.jetbrains.kotlinx:kotlinx-serialization-core-jvm:1.8.1",
            "org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1",
            "org.jetbrains.kotlinx:kotlinx-serialization-json-jvm:1.8.1",
        )
    }
}
