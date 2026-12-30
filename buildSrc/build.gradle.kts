plugins {
	`kotlin-dsl`
}

repositories {
	gradlePluginPortal()
	maven("https://maven.fabricmc.net") { content { includeGroup("net.fabricmc") } }
}

dependencies {
	implementation("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21")
	implementation("com.gradleup.shadow:shadow-gradle-plugin:9.6.1")
	implementation("net.fabricmc:mapping-io:0.9.2")
	implementation("net.fabricmc:tiny-remapper:0.15.0")
}
