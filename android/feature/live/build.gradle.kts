plugins {
    alias(libs.plugins.atril.android.feature)
}

android {
    namespace = "com.joaquimcolacilli.atril.feature.live"
}

dependencies {
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
}

tasks.withType<Test>().configureEach {
    inputs
        .dir(rootProject.layout.projectDirectory.dir("../protocol/v1/fixtures"))
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs
        .dir(rootProject.layout.projectDirectory.dir("../desktop/assets/demo"))
        .withPathSensitivity(PathSensitivity.RELATIVE)
}
