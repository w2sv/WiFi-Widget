package helpers

import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.plugins.ExtensionContainer
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

internal fun Project.applyBaseConfig(namespace: Namespace = Namespace.Auto) {
    pluginManager.apply("wifiwidget.code-quality")
    pluginManager.apply("wifiwidget.android-sdk")

    extensions.configureKotlinAndroidProject()
    extensions.configureCommon(
        namespace = namespace.get(path),
        isFDroidRelease = providers.environmentVariable("F_DROID_RELEASE").isPresent
    )
    configureTestTasks()
}

private fun ExtensionContainer.configureKotlinAndroidProject() {
    configure<KotlinAndroidProjectExtension> {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
            freeCompilerArgs.addAll("-Xcontext-sensitive-resolution")
        }
    }
}

private fun ExtensionContainer.configureCommon(namespace: String, isFDroidRelease: Boolean) {
    configure<CommonExtension> {
        this.namespace = namespace
        defaultConfig.apply {
            testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
        compileOptions.apply {
            sourceCompatibility = JavaVersion.VERSION_17
            targetCompatibility = JavaVersion.VERSION_17
        }
        lint.apply {
            warningsAsErrors = true
            abortOnError = true
            // Allow incomplete community translations; Android falls back to default string resources.
            disable += "MissingTranslation"
        }
        testOptions.apply {
            unitTests {
                isReturnDefaultValues = true
                isIncludeAndroidResources = true
                all { test -> test.failOnNoDiscoveredTests.set(false) }
            }
            animationsDisabled = true
        }

        packaging.apply {
            resources.excludes.add("/META-INF/*")
            if (isFDroidRelease) {
                jniLibs.keepDebugSymbols.add("**/*.so")
            }
        }
    }
}

private fun Project.configureTestTasks() {
    tasks.withType(Test::class.java).configureEach {
        // Enable parallelization
        // https://docs.gradle.org/current/userguide/performance.html#a_run_tests_in_parallel
        maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceAtLeast(1)

        val javaVersion = javaLauncher.get().metadata.languageVersion.asInt()

        // Suppress restricted native library loading warnings from Robolectric and Conscrypt.
        if (javaVersion >= 24) {
            jvmArgs("--enable-native-access=ALL-UNNAMED")
        }

        // Suppress deprecated Unsafe memory-access warnings from Byte Buddy.
        if (javaVersion >= 23) {
            jvmArgs("--sun-misc-unsafe-memory-access=allow")
        }
    }
}
