// 本文件由 AI 生成，未经人工完整审查

@file:Suppress("UnstableApiUsage")

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.tyfayw.bvclockalarm"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.tyfayw.bvclockalarm"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true
    }

    signingConfigs {
        // 只有四个环境变量齐全、且 keystore 文件真实存在时才创建有效签名。
        // 注意：仅判断环境变量是否存在还不够，变量存在但文件缺失会在打包阶段
        // 抛出很难懂的错误，因此这里顺带验证文件存在性。
        create("release") {
            val storePath = System.getenv("BVCLOCKALARM_KEYSTORE")
            val storePasswordValue = System.getenv("BVCLOCKALARM_KEYSTORE_PASSWORD")
            val aliasValue = System.getenv("BVCLOCKALARM_KEY_ALIAS")
            val keyPasswordValue = System.getenv("BVCLOCKALARM_KEY_PASSWORD")
            if (storePath != null && storePasswordValue != null &&
                aliasValue != null && keyPasswordValue != null &&
                file(storePath).exists()
            ) {
                storeFile = file(storePath)
                storePassword = storePasswordValue
                keyAlias = aliasValue
                keyPassword = keyPasswordValue
            }
        }
    }

    // release 签名是否真的可用：文件存在才算数
    val releaseSigningReady: Boolean =
        System.getenv("BVCLOCKALARM_KEYSTORE")?.let { file(it).exists() } == true

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // release 签名从环境变量读取，凭据绝不入库。
            // 未配置签名时**不设置 signingConfig**，产出 app-release-unsigned.apk。
            // 这里不能回落到 debug 签名：debug keystore 位于用户主目录的 .android/ 下，
            // 在受限环境下创建会失败（debug.keystore.lock 无写权限），
            // 反而让整个 release 构建直接挂掉。未签名产物至少能完整构建出来，
            // 由使用者用自己的密钥签名后再分发。
            if (releaseSigningReady) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // minSdk 26 下使用 java.time 等 API 的部分语法糖需要开启脱糖
        isCoreLibraryDesugaringEnabled = true
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf(
            "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
        )
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/DEPENDENCIES",
                "META-INF/*.kotlin_module",
            )
        }
    }

    lint {
        warningsAsErrors = false
        abortOnError = false
        // lintVitalRelease 会去下载 com.android.tools.lint:lint-gradle，
        // 离线/受限环境下必然失败并连累 assembleRelease。
        // 本项目在 CI 里单独跑 `gradlew lint`，不把 lint 绑进打包链路。
        checkReleaseBuilds = false
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    // lifecycle 必须与 Compose UI 版本配对：2.8.x 把 LocalLifecycleOwner 迁到了
    // androidx.lifecycle.compose 下，并要求 Compose UI 1.7+ 才能 provide 它；
    // 本项目用 BOM 2024.06.00（UI 1.6.8），若配 2.8.x 会在首次组合时抛
    // "CompositionLocal LocalLifecycleOwner not present" 直接闪退。
    // 2.7.0 是与 Compose 1.6.x 官方配对的版本，升级 Compose 前不要单独调高这里。
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-service:2.7.0")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.navigation:navigation-compose:2.7.7")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("androidx.datastore:datastore-preferences:1.1.1")

    implementation("androidx.media3:media3-exoplayer:1.3.1")
    implementation("androidx.media3:media3-common:1.3.1")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.0.4")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
}
