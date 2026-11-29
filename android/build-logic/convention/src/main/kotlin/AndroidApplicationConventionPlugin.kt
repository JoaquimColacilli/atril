import com.android.build.api.dsl.ApplicationExtension
import com.joaquimcolacilli.atril.buildlogic.AtrilSdk
import com.joaquimcolacilli.atril.buildlogic.configureAndroid
import com.joaquimcolacilli.atril.buildlogic.configureCompose
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
            pluginManager.apply("io.github.takahirom.roborazzi")
            extensions.configure<ApplicationExtension> {
                configureAndroid(this)
                defaultConfig.apply {
                    targetSdk {
                        version = release(AtrilSdk.TARGET)
                    }
                }
                buildFeatures.apply {
                    compose = true
                }
            }
            configureCompose()
        }
    }
}
