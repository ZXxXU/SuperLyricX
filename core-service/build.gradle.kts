plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.hchen.superlyricx.service"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        minSdk = 30
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    testOptions {
        unitTests.all {
            it.useJUnitPlatform()
        }
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    api(project(":core-kernel"))
    api(project(":core-network"))
    api(project(":core-audio"))
    api(project(":core-plugin"))
    compileOnly(libs.api)
    implementation(libs.service)
    implementation(libs.hooktool.kt)
    implementation(libs.hooktool.utils)
    implementation(libs.superlyricapi)
    implementation(libs.superlyricapi.legacy)
    implementation(libs.annotation)
    // 词幕（Lyricon）标准 Provider 出口：与 v3/v4 服务并存，词幕原版无需改动
    implementation(libs.lyricon.provider)
    implementation(libs.lyricon.model)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.json)
    testRuntimeOnly(libs.junit.platform.launcher)
}
