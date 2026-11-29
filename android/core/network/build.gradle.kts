plugins {
    alias(libs.plugins.atril.android.library)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.joaquimcolacilli.atril.core.network"
}

dependencies {
    api(project(":core:model"))
}
