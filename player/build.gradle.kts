plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.breno2840.iptv.player"
    compileSdk = 35

    defaultConfig { minSdk = 24 }
}

dependencies {
    implementation(project(":core"))
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
}
