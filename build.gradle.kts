plugins {
    kotlin("jvm") version "2.0.21"
    `java-library`
    `maven-publish`
}

group = "com.github.mustafa007-1"
version = "0.1.0"

repositories { mavenCentral() }

dependencies { testImplementation("junit:junit:4.13.2") }

kotlin {
    explicitApi()
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11
        allWarningsAsErrors = true
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
    withSourcesJar()
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
            pom {
                name = "Roman Urdu Parser"
                description = "Finds dates, times and amounts of money in Roman Urdu and English text."
                url = "https://github.com/mustafa007-1/roman-urdu-parser"
                licenses { license { name = "MIT"; url = "https://opensource.org/licenses/MIT" } }
            }
        }
    }
}
