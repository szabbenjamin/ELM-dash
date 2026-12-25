plugins { `java-library`; alias(libs.plugins.kotlin.jvm) }
kotlin { jvmToolchain(17) }
dependencies {
    compileOnly("org.json:json:20240303") // Android provides org.json at runtime.
    testImplementation("org.json:json:20240303")
    testImplementation(libs.junit)
}
