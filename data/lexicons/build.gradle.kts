import sh.christian.ozone.api.generator.ApiReturnType
import sh.christian.ozone.api.generator.BinaryDataType

plugins {
    id("kotlin-library-convention")
    id("ksp-convention")
    id("sh.christian.ozone.generator")
    kotlin("plugin.serialization")
}

val modulePackageName = "com.tunjid.heron.data.lexicons"

kotlin {
    androidLibrary {
        namespace = modulePackageName
    }
}

kotlin {
    sourceSets {
        commonMain {
            dependencies {

                implementation(libs.kotlinx.datetime)
                implementation(libs.kotlinx.serialization.cbor)
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.kotlinx.serialization.protobuf)

                implementation(libs.ktor.core)
                implementation(libs.ktor.client.contentNegotiation)
                implementation(libs.ktor.client.logging)
                implementation(libs.ktor.client.resources)
                implementation(libs.ktor.serialization.kotlinx.json)

                implementation(libs.okio)
            }
        }
    }
}

dependencies {
    lexicons(
        fileTree("schemas") {
            include("**/*.json")
        },
    )
    lexicons(libs.ozone.bluesky.lexicons)
}

lexicons {
    namespace.set(modulePackageName)
    defaults {
        generateUnknownsForSealedTypes.set(true)
        generateUnknownsForEnums.set(true)
        binaryDataType.set(BinaryDataType.ByteReadChannel)
    }

    generateApi("BlueskyApi") {
        packageName.set(modulePackageName)
        withKtorImplementation("XrpcBlueskyApi")
        returnType.set(ApiReturnType.Response)
        suspending.set(true)
    }
}

// KSP's Kotlin/Native tasks read the generated commonMain sources, but the
// generator registers them as a plain path, so declare the dependency.
tasks.withType<com.google.devtools.ksp.gradle.KspAATask>().configureEach {
    dependsOn("generateLexicons")
}
