plugins {
    alias(libs.plugins.atril.android.feature)
}

android {
    namespace = "com.joaquimcolacilli.atril.feature.connect"
}

dependencies {
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.play.services.code.scanner)
}
