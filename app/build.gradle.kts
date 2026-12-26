import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "-opt-in=androidx.health.connect.client.feature.ExperimentalMindfulnessSessionApi",
        )
    }
}

android {
    namespace = "ru.plmtc.telegadget.hc"

    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "ru.plmtc.telegadget.hc"
        minSdk = 26
        targetSdk = 35
        versionCode = 5
        versionName = "1.2.2-hc"

        val defClientId = (project.findProperty("tgClientId") as String?) ?: "telegadget-hc"
        val defDeviceName = (project.findProperty("tgDeviceName") as String?) ?: "Health Connect"
        val defMqttHost = (project.findProperty("tgMqttHost") as String?) ?: "broker.example.com"
        val defMqttUser = (project.findProperty("tgMqttUser") as String?) ?: ""
        val defMqttPass = (project.findProperty("tgMqttPass") as String?) ?: ""
        val defInterval = (project.findProperty("tgIntervalMin") as String?)?.toIntOrNull() ?: 15
        val defWakeGb = (project.findProperty("tgWakeGb") as String?)?.toBoolean() ?: false

        buildConfigField("String", "DEFAULT_CLIENT_ID", "\"$defClientId\"")
        buildConfigField("String", "DEFAULT_DEVICE_NAME", "\"$defDeviceName\"")
        buildConfigField("String", "DEFAULT_MQTT_HOST", "\"$defMqttHost\"")
        buildConfigField("String", "DEFAULT_MQTT_USER", "\"$defMqttUser\"")
        buildConfigField("String", "DEFAULT_MQTT_PASS", "\"$defMqttPass\"")
        buildConfigField("int", "DEFAULT_INTERVAL_MIN", defInterval.toString())
        buildConfigField("boolean", "DEFAULT_WAKE_GB", defWakeGb.toString())
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.compose.ui:ui:1.12.0")
    implementation("androidx.compose.ui:ui-graphics:1.12.0")
    implementation("androidx.compose.foundation:foundation:1.12.0")
    implementation("androidx.compose.animation:animation:1.12.0")
    implementation("androidx.compose.material3:material3:1.5.0")
    implementation("androidx.compose.material:material-icons-extended:1.7.8")
    implementation("androidx.graphics:graphics-shapes:1.0.1")

    implementation("androidx.work:work-runtime-ktx:2.12.0")
    implementation("androidx.health.connect:connect-client:1.1.0")
    implementation("com.squareup.okhttp3:okhttp:5.5.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
}
