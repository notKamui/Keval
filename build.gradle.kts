/*
 * @notKamui
 *
 * Gradle build file for Keval
 */

import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    id("org.jetbrains.kotlin.multiplatform") version "2.5.0"
    id("com.google.devtools.ksp") version "2.3.16"
    id("io.kotest") version "6.3.0"
    id("maven-publish")
    id("com.vanniktech.maven.publish") version "0.37.0"
}

val artifactId = "keval"
group = "com.notkamui.libs"
version = "2.1.0"

repositories {
    maven("https://maven-central.storage-download.googleapis.com/maven2/")
    mavenCentral()
}

kotlin {
    jvm()

    js {
        nodejs()
        browser()
    }

    linuxX64()

    mingwX64()

    macosArm64()
    iosSimulatorArm64()
    iosX64()
    iosArm64()
    watchosSimulatorArm64()
    watchosArm64()
    tvosSimulatorArm64()
    tvosArm64()

    sourceSets {
        getByName("commonTest") {
            dependencies {
                implementation(kotlin("test"))
                implementation("io.kotest:kotest-framework-engine:6.3.0")
            }
        }
        getByName("jvmTest") {
            dependencies {
                implementation(kotlin("test-junit5"))
                implementation("io.kotest:kotest-runner-junit5:6.3.0")
            }
        }
    }
}

tasks {
    withType<KotlinCompile> {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_1_8)
        }
    }

    withType<Test>().configureEach {
        useJUnitPlatform()
    }

    withType<Wrapper> {
        distributionType = Wrapper.DistributionType.ALL
    }
}

mavenPublishing {
    coordinates(group.toString(), artifactId, version.toString())

    publishToMavenCentral()

    if (project.hasProperty("signingInMemoryKey")) {
        signAllPublications()
    }

    pom {
        name.set("Keval")
        description.set("A Kotlin mini library for mathematical expression string evaluation")
        url.set("https://github.com/notKamui/Keval")
        licenses {
            license {
                name.set("MIT License")
                url.set("https://mit-license.org/")
            }
        }
        developers {
            developer {
                id.set("notKamui")
                name.set("Jimmy Teillard")
                email.set("jimmy.teillard@proton.me")
            }
        }
        scm {
            connection.set("scm:git:git://github.com/notKamui/Keval.git")
            developerConnection.set("scm:git:ssh://github.com/notKamui/Keval.git")
            url.set("https://github.com/notKamui/Keval.git")
        }
    }
}

publishing {
    repositories {
        maven {
            name = "GitHubPackages"

            url = uri("https://maven.pkg.github.com/notKamui/${rootProject.name}")

            credentials {
                username = project.findProperty("githubPackagesUser") as String? ?: System.getenv("GH_PACKAGES_USER")
                password = project.findProperty("githubPackagesToken") as String? ?: System.getenv("GH_PACKAGES_TOKEN")
            }
        }
    }
}
