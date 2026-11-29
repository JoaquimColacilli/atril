plugins {
    alias(libs.plugins.atril.android.library)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.joaquimcolacilli.atril.core.network"
}

dependencies {
    api(project(":core:model"))
    api(libs.okhttp)
    implementation(libs.okhttp.sse)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.okhttp.mockwebserver3)
}
