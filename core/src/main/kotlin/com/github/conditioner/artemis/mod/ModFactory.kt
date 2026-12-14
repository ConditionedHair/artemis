package com.github.conditioner.artemis.mod

/** Metadata is checked before constructing a mod, whose constructor may install hooks. */
class ModFactory(val descriptor: ModDescriptor, private val create: () -> Mod) {
	fun createFor(version: String): Mod? =
		if (version in descriptor.supportedVersions) create() else null
}
