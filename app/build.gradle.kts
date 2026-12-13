import java.util.zip.GZIPInputStream

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "app.hanzi.writing"
    compileSdk = 37

    defaultConfig {
        applicationId = "app.hanzi.writing"
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

/**
 * Expands data/hanzi.tsv.gz into one small JSON asset per character
 * (assets/hanzi/<hex code point>.json) plus assets/hanzi/index.txt listing every character.
 */
abstract class ExpandHanziData : DefaultTask() {
    @get:InputFile
    abstract val source: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun run() {
        val out = outputDir.get().asFile.resolve("hanzi")
        out.deleteRecursively()
        out.mkdirs()
        val index = StringBuilder()
        GZIPInputStream(source.get().asFile.inputStream()).bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.forEach { line ->
                val tab = line.indexOf('\t')
                if (tab > 0) {
                    val ch = line.substring(0, tab)
                    index.append(ch)
                    val name = Integer.toHexString(ch.codePointAt(0))
                    out.resolve("$name.json").writeText(line.substring(tab + 1), Charsets.UTF_8)
                }
            }
        }
        out.resolve("index.txt").writeText(index.toString(), Charsets.UTF_8)
    }
}

val expandHanziData = tasks.register<ExpandHanziData>("expandHanziData") {
    source.set(rootProject.layout.projectDirectory.file("data/hanzi.tsv.gz"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(expandHanziData, ExpandHanziData::outputDir)
    }
}

dependencies {
    implementation(project(":hanzi-core"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    debugImplementation(libs.compose.ui.tooling)
}
