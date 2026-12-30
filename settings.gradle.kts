plugins {
	id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "artemis"

include(":agent", ":core", ":versions:1.8.9", ":versions:1.21.10")
