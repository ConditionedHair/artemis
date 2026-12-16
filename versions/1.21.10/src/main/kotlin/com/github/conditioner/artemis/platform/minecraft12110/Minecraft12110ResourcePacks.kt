package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.impl.resourcepack.ResourcePackInfo
import java.util.IdentityHashMap
import javax.imageio.ImageIO
import net.minecraft.client.Minecraft
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.packs.PackType
import net.minecraft.server.packs.repository.Pack

/**
 * Game-thread-only pack snapshots. Selected packs are ordered lowest priority first; server packs are
 * appended after the user's packs, like 1.8.9. The vanilla base pack is the default, not a candidate.
 */
internal object Minecraft12110ResourcePacks {
	private val unknownIcon = ResourceLocation.withDefaultNamespace("textures/misc/unknown_pack.png")

	// The repository creates new Pack instances when it reloads, so identity is a sufficient key.
	private val textured = IdentityHashMap<Pack, Boolean>()
	private var selected: Pack? = null
	private var snapshot: ResourcePackInfo? = null

	val defaultPack: ResourcePackInfo by lazy(LazyThreadSafetyMode.NONE) {
		val vanilla = Minecraft.getInstance().resourcePackRepository.getPack("vanilla")
		ResourcePackInfo.DEFAULT.copy(icon = vanilla?.let { icon(it, "artemis_default_pack_hud") } ?: unknownIcon)
	}

	fun current(ignoreOverlay: Boolean): ResourcePackInfo =
		try {
			val packs = Minecraft.getInstance().resourcePackRepository.selectedPacks
				.filter { it.id != "vanilla" && textured.getOrPut(it) { containsTextures(it) } }
			textured.keys.retainAll(packs.toSet())
			val choice = if (ignoreOverlay) packs.firstOrNull() else packs.lastOrNull()
			if (choice !== selected || snapshot == null) {
				selected = choice
				snapshot = choice?.let(::describe)
			}
			snapshot ?: defaultPack
		} catch (_: Exception) {
			// A disappearing pack, malformed metadata or failed texture upload must not break HUD rendering.
			selected = null
			snapshot = null
			defaultPack
		}

	private fun describe(pack: Pack) =
		ResourcePackInfo(pack.title.string, pack.description.string, icon(pack, "artemis_resource_pack_hud") ?: unknownIcon)

	/** loadTexture replaces the previous texture registered under the same name. */
	private fun icon(pack: Pack, name: String): Any? =
		try {
			pack.open().use { resources ->
				resources.getRootResource("pack.png")?.get()?.use(ImageIO::read)
					?.let { ArtemisClient.platform.loadTexture(name, it) }
			}
		} catch (_: Exception) {
			null
		}

	private fun containsTextures(pack: Pack): Boolean =
		try {
			pack.open().use { resources ->
				resources.getNamespaces(PackType.CLIENT_RESOURCES).any { namespace ->
					var found = false
					try {
						resources.listResources(PackType.CLIENT_RESOURCES, namespace, "textures") { _, _ ->
							found = true
							throw FoundTexture
						}
					} catch (_: FoundTexture) {
					}
					found
				}
			}
		} catch (_: Exception) {
			false
		}

	/** Stops a pack listing at its first texture. */
	private object FoundTexture : RuntimeException() {
		override fun fillInStackTrace(): Throwable = this
	}
}
