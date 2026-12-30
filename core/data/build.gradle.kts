plugins {
    id("com.android.library")
    kotlin("android")
    id("com.google.devtools.ksp")
}

android {
    namespace = "me.yuuhi39.shiika.data"
    compileSdk = 35
    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // Exercise the exact packaged database without adding a second copy to the repository.
    sourceSets["androidTest"].assets.srcDir(rootProject.file("app/src/main/assets"))
    sourceSets["androidTest"].assets.srcDir("schemas")
    // Local release verification only. Never bundle the optional pack in the app.
    sourceSets["androidTest"].assets.srcDir(rootProject.file("tools/etl/dist"))
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

ksp { arg("room.schemaLocation", file("schemas").absolutePath) }

dependencies {
    val room = "2.7.2"
    api("androidx.room:room-runtime:$room")
    implementation("androidx.room:room-paging:$room")
    ksp("androidx.room:room-compiler:$room")
    implementation("androidx.sqlite:sqlite-bundled:2.5.2")
    api("androidx.paging:paging-runtime:3.3.6")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}
