plugins {
    alias(libs.plugins.atril.android.library)
}

android {
    namespace = "com.joaquimcolacilli.atril.core.discovery"
}

dependencies {
    api(project(":core:model"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
}
