plugins {
    alias(libs.plugins.atril.android.library)
    alias(libs.plugins.atril.hilt)
}

android {
    namespace = "com.joaquimcolacilli.atril.core.data"
}

dependencies {
    api(project(":core:model"))
    implementation(project(":core:network"))
    implementation(project(":core:discovery"))
}
