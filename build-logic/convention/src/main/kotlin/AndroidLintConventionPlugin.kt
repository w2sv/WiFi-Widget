import com.android.build.api.dsl.CommonExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidLintConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            extensions.configure<CommonExtension> {
                lint.apply {
                    warningsAsErrors = true
                    abortOnError = true

                    // Allow incomplete community translations;
                    // Android falls back to default string resources.
                    disable += "MissingTranslation"
                }
            }
        }
    }
}
