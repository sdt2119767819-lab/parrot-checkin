plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// 中文路径变通：Windows 下 Gradle 单元测试 worker 读取含中文路径的 classpath 时会
// ClassNotFoundException（编译、打包正常）。这里把单元测试运行所需的 5 个工程输出
// 复制到 ASCII 临时目录后再交给 Test 任务，避免中文路径进入 worker 类路径。
// 目录优先放在 Gradle 用户目录（本项目在 D 盘），不占用 C 盘。
val asciiTestStage: File = run {
    fun isAscii(path: String): Boolean = path.all { it.code < 128 }
    listOf(
        File(gradle.gradleUserHomeDir, "tmp/daka-unit-test-stage"),
        File(System.getProperty("java.io.tmpdir"), "daka-unit-test-stage"),
    ).firstOrNull { isAscii(it.absolutePath) } ?: File(gradle.gradleUserHomeDir, "tmp/daka-unit-test-stage")
}

val stageUnitTestClasspath = tasks.register<Sync>("stageUnitTestClasspath") {
    dependsOn(
        "compileDebugUnitTestKotlin",
        "processDebugUnitTestJavaRes",
        "bundleDebugClassesToRuntimeJar",
        "processDebugJavaRes",
        "processDebugResources",
    )
    into(asciiTestStage)
    from(layout.buildDirectory.dir("intermediates/built_in_kotlinc/debugUnitTest/compileDebugUnitTestKotlin/classes")) {
        into("test-classes")
    }
    from(layout.buildDirectory.dir("intermediates/java_res/debugUnitTest/processDebugUnitTestJavaRes/out")) {
        into("test-java-res")
    }
    from(layout.buildDirectory.file("intermediates/runtime_app_classes_jar/debug/bundleDebugClassesToRuntimeJar/classes.jar")) {
        into("app")
    }
    from(layout.buildDirectory.file("intermediates/compile_and_runtime_r_class_jar/debug/processDebugResources/R.jar")) {
        into("app")
    }
    from(layout.buildDirectory.dir("intermediates/java_res/debug/processDebugJavaRes/out")) {
        into("app-java-res")
    }
}

afterEvaluate {
    tasks.named<Test>("testDebugUnitTest").configure {
        dependsOn(stageUnitTestClasspath)
        classpath = project.files(
            asciiTestStage.resolve("test-classes"),
            asciiTestStage.resolve("test-java-res"),
            asciiTestStage.resolve("app/classes.jar"),
            asciiTestStage.resolve("app/R.jar"),
            asciiTestStage.resolve("app-java-res"),
        ) + classpath.filter { file -> file.absolutePath.all { it.code < 128 } }
    }
}

android {
    namespace = "com.example.dakadaka"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.example.dakadaka"
        minSdk = 26
        targetSdk = 36
        versionCode = 1000
        versionName = "1.0.0"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

// 导出 Room 数据库结构，便于后续升级迁移校验
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.datastore.preferences)
    ksp(libs.androidx.room.compiler)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // 纯 JVM 逻辑单元测试（提醒时间、备份编解码、统计计算、数据库迁移等）
    testImplementation(libs.junit)
    testImplementation(libs.json)
    testImplementation(libs.sqlite.jdbc)
}