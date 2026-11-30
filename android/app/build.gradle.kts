plugins {
    alias(libs.plugins.atril.android.application)
    alias(libs.plugins.atril.hilt)
    alias(libs.plugins.kotlin.serialization)
}

val atrilVersion = providers.gradleProperty("atril.version").getOrElse("0.1.0")
val releaseKeystore = providers.environmentVariable("ATRIL_KEYSTORE")
val releaseKeystorePassword = providers.environmentVariable("ATRIL_KEYSTORE_PASSWORD")
val versionParts = atrilVersion.split(".").map(String::toInt)
check(versionParts.size == 3) { "atril.version must be MAJOR.MINOR.PATCH" }

android {
    namespace = "com.joaquimcolacilli.atril"
    defaultConfig {
        applicationId = "com.joaquimcolacilli.atril"
        versionCode = versionParts[0] * 1_000_000 + versionParts[1] * 1_000 + versionParts[2]
        versionName = atrilVersion
    }
    buildFeatures {
        buildConfig = true
    }
    signingConfigs {
        create("release") {
            if (releaseKeystore.isPresent && releaseKeystorePassword.isPresent) {
                storeFile = file(releaseKeystore.get())
                storeType = "pkcs12"
                storePassword = releaseKeystorePassword.get()
                keyAlias = providers.environmentVariable("ATRIL_KEY_ALIAS").getOrElse("atril")
                keyPassword = releaseKeystorePassword.get()
            }
        }
    }
    buildTypes {
        release {
            if (releaseKeystore.isPresent && releaseKeystorePassword.isPresent) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:data"))
    implementation(project(":core:model"))
    implementation(project(":feature:connect"))
    implementation(project(":feature:live"))
    implementation(project(":feature:settings"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    testImplementation(project(":core:testing"))
    testImplementation(libs.okhttp.mockwebserver3)
    testImplementation(libs.turbine)
}

tasks.withType<Test>().configureEach {
    inputs
        .dir(rootProject.layout.projectDirectory.dir("../protocol/v1/fixtures"))
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs
        .dir(rootProject.layout.projectDirectory.dir("../desktop/assets/demo"))
        .withPathSensitivity(PathSensitivity.RELATIVE)
}
