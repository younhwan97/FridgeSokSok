import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.parcelize)

    alias(libs.plugins.kotlin.android.ksp)
    alias(libs.plugins.hilt.android)

    alias(libs.plugins.goolge.service)
    alias(libs.plugins.firebase.crashlytics)
}

//configurations.all {
//    resolutionStrategy.eachDependency {
//        if (requested.group == "com.intellij" && requested.name == "annotations") {
//            useTarget("org.jetbrains:annotations:23.0.0")
//        }
//    }
//}

// local.properties 사용을 위함
val properties = Properties()
properties.load(project.rootProject.file("local.properties").inputStream())

android {
    namespace = "com.yh.fridgesoksok"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.yh.fridgesoksok"
        minSdk = 26
        targetSdk = 36
        versionCode = 21
        versionName = "1.9"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // API SERVER
        buildConfigField("String", "BASE_URL", "\"https://soksok.io/api/\"")
        // local.properties 에 USE_MOCK_API=true 지정 시 MockApiService 사용 (debug 전용, release 는 아래에서 강제 false)
        buildConfigField("boolean", "USE_MOCK_API", properties.getProperty("USE_MOCK_API") ?: "false")
        // 카테고리 18~22(채소·과일·달걀·주류·유아식) 선택 노출. 서버 app.categories.extended 활성화와 함께 true 로 변경
        buildConfigField("boolean", "EXTENDED_CATEGORIES", "false")

        // KAKAO API KEY
        buildConfigField("String", "KAKAO_API_KEY", properties.getProperty("KAKAO_API_KEY"))
        manifestPlaceholders["KAKAO_API_KEY"] = properties.getProperty("KAKAO_API_KEY_NO_QUOTES")

        // NAVER API KEY
        buildConfigField("String", "NAVER_CLIENT_ID", properties.getProperty("NAVER_CLIENT_ID"))
        buildConfigField("String", "NAVER_CLIENT_SECRET", properties.getProperty("NAVER_CLIENT_SECRET"))
        buildConfigField("String", "NAVER_CLIENT_APP_NAME", properties.getProperty("NAVER_CLIENT_APP_NAME"))
    }

    // 공용 debug 서명 키: 저장소 루트 keystore/debug.keystore 가 있으면 사용 → PC 마다 카카오 키 해시가 같아짐.
    // 공개 저장소라 키 파일은 git 에 올리지 않는다 (.gitignore). 파일은 팀원끼리 직접 전달하고, 없으면 PC 기본 키 사용.
    val sharedDebugKeystore = rootProject.file("keystore/debug.keystore")
    signingConfigs {
        getByName("debug") {
            if (sharedDebugKeystore.exists()) {
                storeFile = sharedDebugKeystore
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        release {
            // release 빌드는 local.properties 설정과 관계없이 항상 실제 서버 사용
            buildConfigField("boolean", "USE_MOCK_API", "false")
            // R8 난독화·축소 (규칙은 proguard-rules.pro. 문제가 생기면 mapping.txt 와 Crashlytics 로 확인)
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests {
            isReturnDefaultValues = true
        }
    }
}

// The offline food-name dictionary (assets/initial.csv, read by AppInitializerViewModel) is git-ignored,
// so a fresh checkout does not have it and bundleRelease would quietly build a Play bundle without it.
// Stop the release bundle instead. Debug builds, release APKs and unit tests are not affected.
val checkFoodDictionary by tasks.registering {
    val dictionary = layout.projectDirectory.file("src/main/assets/initial.csv")
    doLast {
        val file = dictionary.asFile
        if (!file.isFile || file.length() == 0L) {
            throw GradleException(
                "app/src/main/assets/initial.csv is missing: the release bundle would ship without " +
                    "the offline food-name dictionary. The file is git-ignored; copy it from the developer, " +
                    "or take base/assets/initial.csv out of the last Play bundle (Play Console, App bundle " +
                    "explorer, original file)."
            )
        }
    }
}
tasks.matching { it.name == "packageReleaseBundle" }.configureEach {
    dependsOn(checkFoodDictionary)
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.text)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.icons)
    implementation(libs.androidx.foundation)
    implementation(libs.androidx.foundation.layout)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)

    // AndroidX
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation)

    // CameraX
    implementation(libs.camerax.core)
    implementation(libs.camerax.camera2)
    implementation(libs.camerax.lifecycle)
    implementation(libs.camerax.view)
    implementation(libs.camerax.extensions)

    // DI
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    // Network
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.gson)
    implementation(libs.interceptor)

    // Kakao
    implementation(libs.kakao.all)

    // Naver
    implementation(libs.naver)

    // systemuicontroller
    implementation(libs.system.ui.controller)

    // Coil
    implementation(libs.landscapist.coil)
    implementation(libs.landscapist.placeholder)
    implementation(libs.landscapist.animation)

    // Room
    implementation(libs.room.ktx)
    ksp(libs.room.compiler.ksp)
    implementation(libs.room.runtime)

    // Coil
    implementation(libs.coil)

    // Lottie
    implementation(libs.lottie)

    // Firebase
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.messaging)
    implementation(libs.firebase.crashlytics)
}