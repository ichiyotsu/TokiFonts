plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("io.github.takahirom.roborazzi")
}

android {
    namespace = "com.ichiyotsu.tokifonts"
    compileSdk = 37
    buildToolsVersion = "37.0.0"
    defaultConfig {
        applicationId = "com.ichiyotsu.tokifonts.test"
        // Android 12–17: min API 31, target API 37.
        minSdk = 31
        targetSdk = 37
        versionCode = 3
        versionName = "Test.3"
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = null // Test release is signed only after the original key is restored in CI
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    // 种子锁定测试要读 vendored 的语义 token 原文件：把主 assets 目录也放进
    // 单元测试的 resources，测试用类加载器读到的就是打包进 APK 的同一份 JSON。
    sourceSets {
        named("test") {
            resources.srcDir("src/main/assets")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            // 截图测试默认比对 golden 图，不再每次都重录：
            // 需要更新 golden 时用 ./gradlew test -ProborazziRecord=true 跑一次，再把新图提交。
            all {
                // Maven Central canonical endpoint avoids repo1 runtime artifact throttling.
                it.systemProperty("robolectric.dependency.repo.url", "https://repo.maven.apache.org/maven2")
                it.testLogging {
                    events("failed")
                    exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
                }
                val record = providers.gradleProperty("roborazziRecord").orNull
                if (record != null) it.systemProperty("roborazzi.record", record)
            }
        }
    }
    // Release candidate explicitly checks Android API availability without making unrelated stylistic lint warnings fatal.
    lint {
        if (project.providers.gradleProperty("compatibilityLint").orNull == "true") {
            checkOnly.add("NewApi")
            abortOnError = true
        }
    }
    packaging {
        resources {
            excludes += setOf(
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/LICENSE.md",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt",
                "META-INF/NOTICE.md",
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
            )
        }
    }
}

dependencies {
    val bom = platform("androidx.compose:compose-bom:2026.09.00")
    implementation(bom)
    implementation("androidx.compose.material3:material3:1.5.0-rc01")
    // UI 图标与 TokiMusic 同源：material-icons-extended 的 Icons.Rounded 矢量图标
    //（细描边），版本与 TokiMusic 的固定 pin 一致（1.7.8）。Symbol 的映射见 Icons.kt。
    implementation("androidx.compose.material:material-icons-extended:1.7.8")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.graphics:graphics-shapes:1.0.1")
    implementation("dev.chrisbanes.haze:haze:2.0.1")
    implementation("dev.chrisbanes.haze:haze-blur:2.0.1")
    // 种子色经 HCT + SchemeTonalSpot 生成完整 ColorScheme（Google material-color-utilities 的 Kotlin 实现）。
    implementation("com.materialkolor:material-color-utilities:4.1.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.apache.commons:commons-compress:1.27.1")
    implementation("org.tukaani:xz:1.10")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    testImplementation("org.robolectric:robolectric:4.16.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.77.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.77.0")
}
