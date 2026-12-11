plugins {
    kotlin("jvm") version "2.4.21"
    application
}

dependencies {
    implementation("com.materialkolor:material-kolor-core:6.1.0")
    implementation("org.jetbrains.compose.ui:ui-graphics:1.12.2")
    implementation("org.tomlj:tomlj:1.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")

    testImplementation(kotlin("test-junit5"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.12.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.12.2")
}

application {
    mainClass.set("dev.matukolor.cli.MainKt")
    applicationName = "matukolor"
}

kotlin {
    jvmToolchain(17)
}

tasks.test {
    useJUnitPlatform()
}
