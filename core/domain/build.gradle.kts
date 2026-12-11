plugins {
    alias(libs.plugins.wifiwidget.library)
    alias(libs.plugins.kotlin.parcelize)
}

dependencies {
    implementation(projects.core.common)
    implementation(projects.core.resources)
    implementation(libs.androidx.core.ktx)
    implementation(libs.w2sv.androidutils.core)
    implementation(libs.w2sv.kotlinutils.core)
    testImplementation(libs.bundles.unitTest)
}
