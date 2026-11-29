plugins {
    alias(libs.plugins.atril.android.library)
}

android {
    namespace = "com.joaquimcolacilli.atril.core.testing"
}

dependencies {
    api(project(":core:model"))
}
