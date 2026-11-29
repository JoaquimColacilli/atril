plugins {
    alias(libs.plugins.atril.android.application)
}

val atrilVersion = providers.gradleProperty("atril.version").getOrElse("0.1.0")
val versionParts = atrilVersion.split(".").map(String::toInt)
check(versionParts.size == 3) { "atril.version must be MAJOR.MINOR.PATCH" }

android {
    namespace = "com.joaquimcolacilli.atril"
    defaultConfig {
        applicationId = "com.joaquimcolacilli.atril"
        versionCode = versionParts[0] * 1_000_000 + versionParts[1] * 1_000 + versionParts[2]
        versionName = atrilVersion
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
}
