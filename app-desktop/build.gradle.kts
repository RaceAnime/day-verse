import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":core"))
    implementation(project(":extensions"))
    implementation(project(":shared-ui"))
    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutines.swing)
}

compose.desktop {
    application {
        mainClass = "com.raceanime.dayverse.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Deb, TargetFormat.AppImage, TargetFormat.Msi, TargetFormat.Exe)
            packageName = "DayVerse"
            packageVersion = "2.1.1"
            description = "Unified open-source KMP media app (Manga, Anime, Novels, EPUB, Universal Extensions Hub)"
            vendor = "RaceAnime"
            linux {
                iconFile.set(project.file("src/main/resources/dayverse_icon.png"))
            }
        }
    }
}
