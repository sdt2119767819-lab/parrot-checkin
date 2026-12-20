pluginManagement {
    repositories {
        // 阿里云镜像：替代 google()
        maven {
            url = uri("https://maven.aliyun.com/repository/google")
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        // 阿里云镜像：替代 mavenCentral()
        maven { url = uri("https://maven.aliyun.com/repository/public") }
        // 阿里云镜像：替代 gradlePluginPortal()
        maven { url = uri("https://maven.aliyun.com/repository/gradle-plugin") }
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // 阿里云镜像：替代 google()
        maven { url = uri("https://maven.aliyun.com/repository/google") }
        // 阿里云镜像：替代 mavenCentral()
        maven { url = uri("https://maven.aliyun.com/repository/public") }
    }
}

rootProject.name = "DaKaDaKa"
include(":app")