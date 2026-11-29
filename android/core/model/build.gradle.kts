plugins {
    alias(libs.plugins.atril.jvm.library)
    alias(libs.plugins.kotlin.serialization)
}

sourceSets {
    test {
        resources.srcDir(rootProject.layout.projectDirectory.dir("../protocol/v1/fixtures"))
    }
}

dependencies {
    api(libs.kotlinx.serialization.json)
}
