plugins {
    alias(libs.plugins.atril.android.library.compose)
}

android {
    namespace = "com.joaquimcolacilli.atril.core.designsystem"
}

dependencies {
    api(libs.androidx.compose.material3)
}
