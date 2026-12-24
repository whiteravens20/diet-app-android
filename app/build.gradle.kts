// Copyright (C) 2026 White Ravens. AGPL-3.0-only with an additional term; see LICENSE and NOTICE.

import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.time.Duration

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
    alias(libs.plugins.aboutlibraries.android)
}

// The languages the app ships, its strings complete in each, and those the phone's settings offer for it.
// A translation joins the list once it is complete; one still being written may sit in the repository, and
// is left out of the package.
val languages = listOf("en", "pl")

android {
    namespace = "net.whiteravens.dietapp"
    // Compose 1.13 asks for compileSdk 37.1 or later; 37.2 is the newest the Android Gradle plugin
    // was tested with.
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "net.whiteravens.dietapp"
        minSdk = 29
        targetSdk = 37
        // The version of the release (gradle.properties), its count raised by each: Android installs none over a build
        // with a higher one. An edge build is another application and gives its own.
        versionCode = providers.gradleProperty("appVersionCode").get().toInt()
        versionName = providers.gradleProperty("appVersionName").get()
        // The version of diet-app's API this build was checked against (contract/API_VERSION):
        // a server that answers another one is named on the screen.
        val checkedApiVersion = providers
            .fileContents(rootProject.layout.projectDirectory.file("contract/API_VERSION"))
            .asText.get().trim()
        buildConfigField("String", "API_VERSION", "\"$checkedApiVersion\"")

        // The screens' tests run against a diet-app instance at the debug build's address
        // (.github/workflows/test.yml starts one for them), each test on an app with
        // no data of its own.
        testInstrumentationRunner = "net.whiteravens.dietapp.testing.DietAppTestRunner"
        testInstrumentationRunnerArguments["clearPackageData"] = "true"
        // The screenshots the tests keep are written through the test storage service, which the
        // plugin lets write to the device's storage, and copies off it after the run, only when asked.
        testInstrumentationRunnerArguments["useTestStorageService"] = "true"
    }

    // The schemas of the cache's versions: the screens' tests open a cache of an older version as the
    // app migrates it.
    sourceSets.getByName("androidTest").assets.srcDir("schemas")

    // The application speaks the languages it ships, and the libraries' texts in other languages stay
    // out of the package, so that a phone in another language shows the libraries' English beside
    // the app's. Android 13 and later let a language be chosen for the application alone, on a page of the
    // phone's settings that offers the languages written into the package here: those of the filter.
    androidResources {
        localeFilters += languages
        generateLocaleConfig = true
    }

    // The server a build starts with: the emulator's host in a debug build, and none in a release
    // build, whose first screen asks for one. `-PapiBaseUrl=<address>` gives another, such as a
    // backend on a phone's own network: http://<host-lan-ip>:4000/api/.
    // `PLAIN_HTTP`: whether the build talks plain http as well, which a backend on a developer's
    // own network or the test instance has; a release build talks HTTPS only.
    val apiBaseUrl = providers.gradleProperty("apiBaseUrl")
    val testInstance = apiBaseUrl.getOrElse("http://10.0.2.2:4000/api/")
    // Where a build handed out asks for its newest version (`UPDATES_URL`, a version.json the
    // workflow that builds the APK writes) and the addresses it may download a build from
    // (`UPDATES_FROM`). A build for development and tests asks nowhere.
    val releases = "https://github.com/whiteravens20/diet-app-android/releases/"
    // The project's GitHub Pages site: the edge build's channel, and the pages the application links to.
    val pages = "https://whiteravens20.github.io/diet-app-android/"
    buildTypes {
        debug {
            buildConfigField("String", "API_BASE_URL", "\"$testInstance\"")
            buildConfigField("boolean", "PLAIN_HTTP", "true")
            buildConfigField("String", "UPDATES_URL", "\"\"")
            buildConfigField("String", "UPDATES_FROM", "\"\"")
        }
        release {
            isMinifyEnabled = true
            // The resources nothing reads leave the package with the code nothing calls;
            // res/raw/keep.xml keeps what is read by its name.
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            buildConfigField("String", "API_BASE_URL", "\"${apiBaseUrl.getOrElse("")}\"")
            buildConfigField("boolean", "PLAIN_HTTP", "false")
            buildConfigField("String", "UPDATES_URL", "\"${releases}latest/download/version.json\"")
            buildConfigField("String", "UPDATES_FROM", "\"$releases\"")
        }
        // The release build as R8 shrinks it, signed with the debug key and pointed at the test
        // instance over plain http, for the screens' tests to run on: what R8 takes out of a
        // release shows there rather than on a tester's phone. It keeps what the tests call.
        create("minified") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
            proguardFile("proguard-minified.pro")
            testProguardFile("proguard-minified-test.pro")
            buildConfigField("String", "API_BASE_URL", "\"$testInstance\"")
            buildConfigField("boolean", "PLAIN_HTTP", "true")
            buildConfigField("String", "UPDATES_URL", "\"\"")
            buildConfigField("String", "UPDATES_FROM", "\"\"")
        }
    }
    // A stand-in for the phone's biometrics, which the screens' tests of the unlock set: in the builds they run on
    // alone. The release has its own `UnlockStandIn` (src/release/java), which does nothing.
    sourceSets.getByName("debug").kotlin.srcDir("src/standIn/java")
    sourceSets.getByName("minified").kotlin.srcDir("src/standIn/java")
    // The application's own updater (src/selfUpdate), in every build but the one for the stores, which update it.
    val store = providers.gradleProperty("store").isPresent
    sourceSets.getByName("debug").kotlin.srcDir("src/selfUpdate/java")
    sourceSets.getByName("minified").kotlin.srcDir("src/selfUpdate/java")
    sourceSets.getByName("release").kotlin.srcDir(if (store) "src/store/java" else "src/selfUpdate/java")
    // `-Pedge` makes the release build Diet App Edge, the build the testers try: an application of
    // its own beside the release, named so on the phone and signed with the edge key, which the
    // workflow gives the build in EDGE_KEYSTORE and EDGE_KEYSTORE_PASSWORD (.github/workflows/edge-apk.yml).
    // It is set after the build types, so that the minified build does not take it from the release.
    if (providers.gradleProperty("edge").isPresent) {
        val password = providers.environmentVariable("EDGE_KEYSTORE_PASSWORD").get()
        signingConfigs.create("edge") {
            storeFile = file(providers.environmentVariable("EDGE_KEYSTORE").get())
            storePassword = password
            keyAlias = "edge"
            keyPassword = password
        }
        buildTypes.getByName("release") {
            applicationIdSuffix = ".edge"
            signingConfig = signingConfigs.getByName("edge")
            buildConfigField("String", "UPDATES_URL", "\"${pages}version.json\"")
            buildConfigField("String", "UPDATES_FROM", "\"$pages\"")
        }
        sourceSets.getByName("release").res.srcDir("src/edge/res")
    }
    // `-Pstore` makes the release build the one for the stores: an App Bundle for Google Play (`bundleRelease -Pstore`)
    // and an APK for F-Droid (`assembleRelease -Pstore`). It has no updater of the application's own, no permission to
    // install packages and no receiver of the answers, for a store updates what it installed, and no permission that no
    // code of the application uses (src/store/AndroidManifest.xml). Its texts say what holds for it (src/store/res). It
    // is built unsigned: the key belongs to a release.
    if (store) {
        check(!providers.gradleProperty("edge").isPresent) { "-Pstore and -Pedge make two different builds: give one of them" }
        buildTypes.getByName("release") {
            buildConfigField("String", "UPDATES_URL", "\"\"")
            buildConfigField("String", "UPDATES_FROM", "\"\"")
        }
        sourceSets.getByName("release").manifest.srcFile("src/store/AndroidManifest.xml")
        sourceSets.getByName("release").res.srcDir("src/store/res")
        // Both languages in every install, as in the APK the screens' tests run on: the phone's language can change
        // after Google Play installed the application, and nothing in it asks Play for another language's part.
        bundle {
            language {
                enableSplit = false
            }
        }
    }
    // The libraries a release ships are listed in its lockfile and in the application's legal notices. The Android plugin
    // would put the list into an APK once more, encrypted for Google alone, and F-Droid takes no APK that holds it.
    dependenciesInfo {
        includeInApk = false
    }
    // The build type the screens' tests run on: `-PtestBuildType=minified` for the shrunk one.
    testBuildType = providers.gradleProperty("testBuildType").getOrElse("debug")

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        // A warning stops the build as an error does, with nothing set aside in a baseline.
        warningsAsErrors = true
        // Which version of a library is the newest changes with no commit here. Dependabot proposes
        // versions, once they have stood for a week.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
        // Lint holds the strings of every folder complete, a translation still being written too;
        // TranslationsTest holds the languages the app ships complete instead.
        disable += "MissingTranslation"
    }

    testOptions {
        // The tests run on the JVM: an Android call they do not stand in for answers its default.
        unitTests.isReturnDefaultValues = true
        // Every test of the screens in an instrumentation of its own, so that clearPackageData
        // can wipe what the one before it left.
        execution = "ANDROIDX_TEST_ORCHESTRATOR"
    }
}

// The copy of the API's contract the client is checked against (contract/README.md);
// `-PcontractDir=<dir>` checks it against another, as the weekly comparison does.
val contract = rootProject.layout.projectDirectory.dir(providers.gradleProperty("contractDir").getOrElse("contract"))

tasks.withType<Test>().configureEach {
    // A test that waits for something that never comes ends the build instead of holding it.
    timeout.set(Duration.ofMinutes(10))
    inputs.dir(contract)
    systemProperty("contract.dir", contract.asFile.absolutePath)
    inputs.property("languages", languages)
    systemProperty("app.languages", languages.joinToString(","))
    // TranslationsTest reads the strings from the sources: a change of them runs the tests again.
    inputs.dir(layout.projectDirectory.dir("src/main/res")).withPropertyName("res").withPathSensitivity(PathSensitivity.RELATIVE)
    // And StoreListingTest the texts of the stores' pages.
    inputs.dir(rootProject.layout.projectDirectory.dir("fastlane")).withPropertyName("listing").withPathSensitivity(PathSensitivity.RELATIVE)
}

// Compiled for Java 17 by whichever JDK runs Gradle (17 or newer): no toolchain, so
// nothing is downloaded that the build has not pinned.
kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

/**
 * Writes the API's own words for every code it refuses a request with, in every language the app
 * ships, from the copy of its list of codes (contract/errors.json, beside the contract): string
 * resources named `error_code_<code>` and a map from each code to its text, which `errorMessage`
 * reads. The list has a sentence in each language diet-app ships. A language joins `languages`
 * once diet-app ships it too: before that, the build stops on a code with no sentence in it.
 */
abstract class WriteErrorTexts : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val codes: RegularFileProperty

    /** The languages the app ships: English goes into `values`, each of the others into its own folder. */
    @get:Input
    abstract val shipped: ListProperty<String>

    @get:OutputDirectory
    abstract val resources: DirectoryProperty

    @get:OutputDirectory
    abstract val kotlin: DirectoryProperty

    @TaskAction
    fun write() {
        @Suppress("UNCHECKED_CAST")
        val list = groovy.json.JsonSlurper().parse(codes.get().asFile) as Map<String, Map<String, Any?>>
        val rows = list.map { (code, entry) ->
            val messages = entry["messages"] as Map<String, String?>
            code to shipped.get().associateWith { language ->
                checkNotNull(messages[language]?.ifBlank { null }) { "contract/errors.json: $code has no text in $language" }
            }
        }
        check(rows.isNotEmpty()) { "contract/errors.json lists no code" }
        fun xml(text: String) = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("\\", "\\\\").replace("'", "\\'").replace("\"", "\\\"")
            .let { if (it.startsWith("@") || it.startsWith("?")) "\\$it" else it }
        fun name(code: String) = "error_code_" + code.lowercase()
        // Gradle keeps what an earlier run wrote: a language taken off the list leaves no folder behind.
        resources.get().asFile.deleteRecursively()
        for (language in shipped.get()) {
            val file = resources.get().dir(if (language == "en") "values" else "values-$language").file("errors.xml").asFile
            file.parentFile.mkdirs()
            file.writeText(
                buildString {
                    appendLine("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
                    appendLine("<!-- Written by the build from contract/errors.json. -->")
                    appendLine("<resources>")
                    rows.forEach { (code, texts) ->
                        appendLine("    <string name=\"${name(code)}\" formatted=\"false\">${xml(texts.getValue(language))}</string>")
                    }
                    appendLine("</resources>")
                },
            )
        }
        val source = kotlin.get().file("net/whiteravens/dietapp/ui/common/ErrorTexts.kt").asFile
        source.parentFile.mkdirs()
        source.writeText(
            buildString {
                appendLine("// Written by the build from contract/errors.json.")
                appendLine("package net.whiteravens.dietapp.ui.common")
                appendLine()
                appendLine("import net.whiteravens.dietapp.R")
                appendLine()
                appendLine("/** The text of every code the API refuses a request with, in the API's own words. */")
                appendLine("internal val ERROR_TEXTS: Map<String, Int> = mapOf(")
                rows.forEach { (code, _) -> appendLine("    \"$code\" to R.string.${name(code)},") }
                appendLine(")")
            },
        )
    }
}

val writeErrorTexts = tasks.register<WriteErrorTexts>("writeErrorTexts") {
    codes.set(rootProject.layout.projectDirectory.file("contract/errors.json"))
    shipped.set(languages)
}

/**
 * Writes the language each set of the app's texts asks the API to answer in (`api_language`, which
 * ClientHeaders sends as Accept-Language): `en` in `values` and its own code in the folder of every
 * other language the app ships. It follows the texts a phone gets rather than the phone's language,
 * and it is a value of the build, not a text to translate, so it is not in strings.xml.
 */
abstract class WriteApiLanguage : DefaultTask() {
    /** The languages the app ships: English goes into `values`, each of the others into its own folder. */
    @get:Input
    abstract val shipped: ListProperty<String>

    @get:OutputDirectory
    abstract val resources: DirectoryProperty

    @TaskAction
    fun write() {
        // Gradle keeps what an earlier run wrote: a language taken off the list leaves no folder behind.
        resources.get().asFile.deleteRecursively()
        for (language in shipped.get()) {
            val file = resources.get().dir(if (language == "en") "values" else "values-$language").file("api_language.xml").asFile
            file.parentFile.mkdirs()
            file.writeText(
                buildString {
                    appendLine("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
                    appendLine("<!-- Written by the build from the languages the app ships. -->")
                    appendLine("<resources>")
                    appendLine("    <string name=\"api_language\">$language</string>")
                    appendLine("</resources>")
                },
            )
        }
    }
}

val writeApiLanguage = tasks.register<WriteApiLanguage>("writeApiLanguage") {
    shipped.set(languages)
}

/**
 * Where Room writes the schema of each version of the cache's database, kept in the repository: a
 * migration between two versions is generated, and checked, from their two schemas.
 */
class RoomSchemas(
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    val directory: File,
) : CommandLineArgumentProvider {
    override fun asArguments(): Iterable<String> = listOf("room.schemaLocation=${directory.path}")
}

ksp { arg(RoomSchemas(file("schemas"))) }

androidComponents {
    onVariants { variant ->
        variant.sources.res?.addGeneratedSourceDirectory(writeErrorTexts, WriteErrorTexts::resources)
        variant.sources.res?.addGeneratedSourceDirectory(writeApiLanguage, WriteApiLanguage::resources)
        variant.sources.kotlin?.addGeneratedSourceDirectory(writeErrorTexts, WriteErrorTexts::kotlin)
    }
}

// The tools the Android plugin runs bring libraries with known vulnerabilities: its test platform
// (netty, Commons Lang, Guava), Lint (Bouncy Castle, HttpClient, Commons Lang, Guava) and the
// annotation processors (Guava). They are lifted to the releases that fix them. None of them is in
// the app.
configurations.matching {
    it.name.startsWith("unified-test-platform") || it.name.startsWith("androidLint") ||
        it.name.contains("ksp", ignoreCase = true) || it.name.startsWith("hiltAnnotationProcessor")
}.configureEach {
    resolutionStrategy.eachDependency {
        val fixed = when {
            requested.group == "io.netty" && requested.version?.startsWith("4.1.") == true &&
                !requested.name.startsWith("netty-tcnative") -> "4.1.139.Final"
            requested.group == "org.bouncycastle" && requested.name.endsWith("-jdk18on") -> "1.86"
            requested.group == "org.apache.httpcomponents" && requested.name == "httpclient" -> "4.5.14"
            requested.group == "org.apache.commons" && requested.name == "commons-lang3" -> "3.18.0"
            requested.group == "com.google.guava" && requested.name == "guava" -> "33.7.2-jre"
            else -> null
        }
        if (fixed != null) useVersion(fixed)
    }
}

// The libraries the release ships and their licences, for the legal notices, read from the build's own
// dependency graph as it builds. Nothing is asked of the network: the texts of the licences are in
// aboutlibraries/licenses, so that a build repeats and fetches nothing the verification does not cover.
aboutLibraries {
    offlineMode = true
    collect {
        configPath = file("aboutlibraries")
        filterVariants.add("release")
    }
}

// Every version the build resolves, transitive ones included, is written in gradle.lockfile:
// a build that would resolve another fails, and a change to one shows in the pull request.
dependencyLocking {
    lockAllConfigurations()
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    implementation(libs.androidx.work.runtime.ktx)
    ksp(libs.room.compiler)

    implementation(libs.datastore.preferences)

    // QR codes drawn on the phone, for an authenticator app on another device, and barcodes read on
    // it: the picture of the camera goes nowhere.
    implementation(libs.zxing.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)

    // The libraries' licences, listed for the legal notices.
    implementation(libs.aboutlibraries.compose.m3)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.mockk)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.services.storage)
    // Answers a window of the platform's, such as where to keep a file, as a person would.
    androidTestImplementation(libs.androidx.test.espresso.intents)
    androidTestImplementation(libs.androidx.work.testing)
    androidTestImplementation(libs.okhttp.mockwebserver)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    "minifiedImplementation"(libs.androidx.compose.ui.test.manifest)
    androidTestUtil(libs.androidx.test.orchestrator)
    androidTestUtil(libs.androidx.test.services)

    constraints {
        // Compose's test library brings Espresso 3.5.0, which finds InputManager.getInstance by
        // reflection; Android 17 no longer has it. 3.7.0 asks the system for the service instead.
        androidTestImplementation(libs.androidx.test.espresso.core)
        // CameraX brings Guava 33.3.1, which the app then ships; 33.7.2 is the release that fixes it.
        implementation(libs.guava)
    }
}
