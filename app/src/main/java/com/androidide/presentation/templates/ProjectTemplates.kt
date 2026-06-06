package com.androidide.presentation.templates

data class ProjectTemplate(
    val id          : String,
    val name        : String,
    val description : String,
    val icon        : String,
    val language    : String = "Kotlin",
    val files       : Map<String, String> // relative path → content
)

object ProjectTemplates {

    val all: List<ProjectTemplate> = listOf(
        emptyActivity(),
        composeActivity(),
        libraryModule(),
        cliTool(),
        flutterShell()
    )

    fun byId(id: String) = all.firstOrNull { it.id == id }

    // ──────────────────────────────────────────────────────────────────────
    private fun emptyActivity() = ProjectTemplate(
        id          = "empty_activity",
        name        = "Empty Activity",
        description = "Minimal Android app with one Activity",
        icon        = "📱",
        files       = mapOf(
            "settings.gradle.kts" to """
pluginManagement {
    repositories {
        google(); mavenCentral(); gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "MyApp"
include(":app")
""".trimIndent(),

            "build.gradle.kts" to """
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
}
""".trimIndent(),

            "app/build.gradle.kts" to """
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}
android {
    namespace = "com.example.myapp"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.example.myapp"
        minSdk = 24; targetSdk = 34
        versionCode = 1; versionName = "1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.11.0")
}
""".trimIndent(),

            "app/src/main/AndroidManifest.xml" to """
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application
        android:allowBackup="true"
        android:label="MyApp"
        android:theme="@style/Theme.AppCompat.DayNight">
        <activity android:name=".MainActivity" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN"/>
                <category android:name="android.intent.category.LAUNCHER"/>
            </intent-filter>
        </activity>
    </application>
</manifest>
""".trimIndent(),

            "app/src/main/java/com/example/myapp/MainActivity.kt" to """
package com.example.myapp

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
    }
}
""".trimIndent(),

            "app/src/main/res/layout/activity_main.xml" to """
<?xml version="1.0" encoding="utf-8"?>
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:gravity="center"
    android:orientation="vertical">
    <TextView
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:text="Hello, World!"
        android:textSize="24sp"/>
</LinearLayout>
""".trimIndent(),

            "gradle/wrapper/gradle-wrapper.properties" to """
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-8.7-bin.zip
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
""".trimIndent()
        )
    )

    // ──────────────────────────────────────────────────────────────────────
    private fun composeActivity() = ProjectTemplate(
        id          = "compose_activity",
        name        = "Jetpack Compose",
        description = "Modern UI with Compose + Material 3",
        icon        = "🎨",
        files       = mapOf(
            "settings.gradle.kts" to """
pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "ComposeApp"
include(":app")
""".trimIndent(),

            "app/build.gradle.kts" to """
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.example.composeapp"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.example.composeapp"
        minSdk = 26; targetSdk = 35
        versionCode = 1; versionName = "1.0"
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.05.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.core:core-ktx:1.13.0")
}
""".trimIndent(),

            "app/src/main/AndroidManifest.xml" to """
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application android:label="ComposeApp"
        android:theme="@android:style/Theme.Material.NoActionBar">
        <activity android:name=".MainActivity" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN"/>
                <category android:name="android.intent.category.LAUNCHER"/>
            </intent-filter>
        </activity>
    </application>
</manifest>
""".trimIndent(),

            "app/src/main/java/com/example/composeapp/MainActivity.kt" to """
package com.example.composeapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Greeting("Android")
                }
            }
        }
    }
}

@Composable
fun Greeting(name: String) {
    var count by remember { mutableIntStateOf(0) }
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Hello, ${'$'}name!", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(16.dp))
        Button(onClick = { count++ }) { Text("Clicked: ${'$'}count") }
    }
}
""".trimIndent(),

            "gradle/wrapper/gradle-wrapper.properties" to """
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-8.7-bin.zip
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
""".trimIndent()
        )
    )

    // ──────────────────────────────────────────────────────────────────────
    private fun libraryModule() = ProjectTemplate(
        id          = "library_module",
        name        = "Android Library",
        description = "Reusable AAR library module",
        icon        = "📦",
        files       = mapOf(
            "settings.gradle.kts" to """
pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "MyLibrary"
include(":lib")
""".trimIndent(),

            "lib/build.gradle.kts" to """
plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.example.mylib"
    compileSdk = 34
    defaultConfig { minSdk = 21 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
""".trimIndent(),

            "lib/src/main/AndroidManifest.xml" to """
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"/>
""".trimIndent(),

            "lib/src/main/java/com/example/mylib/MyLib.kt" to """
package com.example.mylib

object MyLib {
    fun greet(name: String): String = "Hello, ${'$'}name!"
}
""".trimIndent(),

            "gradle/wrapper/gradle-wrapper.properties" to """
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-8.7-bin.zip
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
""".trimIndent()
        )
    )

    // ──────────────────────────────────────────────────────────────────────
    private fun cliTool() = ProjectTemplate(
        id          = "cli_tool",
        name        = "Kotlin CLI Tool",
        description = "Command-line program (runs in Termux)",
        icon        = "⌨️",
        language    = "Kotlin",
        files       = mapOf(
            "build.gradle.kts" to """
plugins { kotlin("jvm") version "2.0.21" }
kotlin { jvmToolchain(17) }
dependencies { implementation(kotlin("stdlib")) }
tasks.jar {
    manifest { attributes["Main-Class"] = "MainKt" }
    from(configurations.runtimeClasspath.get().map { if (it.isDirectory) it else zipTree(it) })
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}
""".trimIndent(),

            "settings.gradle.kts" to "rootProject.name = \"cli-tool\"\n",

            "src/main/kotlin/Main.kt" to """
fun main(args: Array<String>) {
    println("Hello from Kotlin CLI!")
    args.forEach { println("Arg: ${'$'}it") }
}
""".trimIndent(),

            "gradle/wrapper/gradle-wrapper.properties" to """
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-8.7-bin.zip
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
""".trimIndent()
        )
    )

    // ──────────────────────────────────────────────────────────────────────
    private fun flutterShell() = ProjectTemplate(
        id          = "python_script",
        name        = "Python Script",
        description = "Python 3 script (runs in Termux)",
        icon        = "🐍",
        language    = "Python",
        files       = mapOf(
            "main.py" to """
#!/usr/bin/env python3
\"\"\"
My Python script
\"\"\"

def main():
    print("Hello from Python!")
    name = input("Your name: ")
    print(f"Welcome, {name}!")

if __name__ == "__main__":
    main()
""".trimIndent(),
            "requirements.txt" to "# Add your dependencies here\n",
            "README.md" to "# Python Script\n\nRun with: `python3 main.py`\n"
        )
    )
}
