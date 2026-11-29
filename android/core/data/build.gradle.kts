plugins {
    alias(libs.plugins.atril.android.library)
    alias(libs.plugins.atril.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.joaquimcolacilli.atril.core.data"
}

dependencies {
    api(project(":core:model"))
    api(project(":core:network"))
    implementation(project(":core:discovery"))
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
}
