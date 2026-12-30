package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.platform.ResourcePackInfo
import com.github.conditioner.artemis.client.ArtemisClient
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import java.util.zip.ZipFile
import javax.imageio.ImageIO
import net.minecraft.client.Minecraft
import net.minecraft.client.resources.AbstractResourcePack
import net.minecraft.client.resources.DefaultResourcePack
import net.minecraft.client.resources.IResourcePack
import net.minecraft.client.resources.FileResourcePack
import net.minecraft.client.resources.data.PackMetadataSection
import net.minecraft.client.resources.ResourcePackRepository
import net.minecraft.util.ResourceLocation

internal object Minecraft189ResourcePacks {
	private const val ICON_SIZE = 64
	private const val POLL_NANOS = 1_000_000_000L
	private val unknownIcon = ResourceLocation("textures/misc/unknown_pack.png")
	val defaultPack: ResourcePackInfo by lazy {
		val icon = try {
			DefaultResourcePack::class.java.getResourceAsStream(DEFAULT_PACK_ICON_RESOURCE)?.use { stream ->
				ImageIO.read(stream)?.let { image -> ArtemisClient.platform.loadTexture("artemis_default_pack_hud", image) }
			} ?: unknownIcon
		} catch (_: Exception) {
			unknownIcon
		}
		ResourcePackInfo.DEFAULT.copy(icon = icon)
	}

	private data class Stamp(val path: String, val modified: Long, val size: Long)

	private data class Candidate(
		val pack: IResourcePack,
		val file: File,
		val stamp: Stamp,
		val entry: ResourcePackRepository.Entry?,
		val iconStamp: Stamp,
		val metadataStamp: Stamp,
	)

	private var entries = emptyList<ResourcePackRepository.Entry>()
	private var server: IResourcePack? = null
	private var candidates = emptyList<Candidate>()
	private val inspections = mutableMapOf<Stamp, Boolean>()
	private var nextPoll = 0L
	private var selected: Candidate? = null
	private var snapshot: ResourcePackInfo = ResourcePackInfo.DEFAULT.copy(icon = unknownIcon)

	private val packFileField by lazy {
		AbstractResourcePack::class.java.declaredFields.single { it.type == File::class.java }
			.apply { isAccessible = true }
	}

	fun current(ignoreOverlay: Boolean): ResourcePackInfo {
		return try {
			val repository = Minecraft.getMinecraft().resourcePackRepository
			val active = repository.repositoryEntries
			val serverPack = repository.resourcePackInstance
			val now = System.nanoTime()
			val changed = active.size != entries.size || active.indices.any { active[it] !== entries[it] } || serverPack !== server
			if (changed || now >= nextPoll) {
				nextPoll = now + POLL_NANOS
				entries = active
				server = serverPack
				val available = active.mapNotNull { candidate(it.resourcePack, it, repository) }.toMutableList()
				if (serverPack != null) candidate(serverPack, null, repository)?.let(available::add)
				candidates = available.filter { candidate ->
					if (candidate.file.isDirectory) {
						resourcePackContainsTextures(candidate.file)
					} else {
						inspections.getOrPut(candidate.stamp) { resourcePackContainsTextures(candidate.file) }
					}
				}
				inspections.keys.retainAll(available.map { it.stamp }.toSet())
			}
			val choice = if (ignoreOverlay) candidates.firstOrNull() else candidates.lastOrNull()
			if (choice == null || !sameSelection(choice, selected)) {
				selected = choice
				snapshot = choice?.let(::describe) ?: defaultPack
			}
			snapshot
		} catch (_: Exception) {
			selected = null
			snapshot = defaultPack
			snapshot
		}
	}

	fun scaleIcon(image: BufferedImage?): BufferedImage? {
		if (image == null || (image.width <= ICON_SIZE && image.height <= ICON_SIZE)) return image
		val scaled = BufferedImage(ICON_SIZE, ICON_SIZE, BufferedImage.TYPE_INT_ARGB)
		val graphics = scaled.createGraphics()
		try {
			graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
			graphics.drawImage(image, 0, 0, ICON_SIZE, ICON_SIZE, null)
		} finally {
			graphics.dispose()
		}
		return scaled
	}

	private fun candidate(pack: IResourcePack, entry: ResourcePackRepository.Entry?, repository: ResourcePackRepository): Candidate? =
		try {
			val file = if (entry != null) File(repository.dirResourcepacks, entry.resourcePackName) else packFileField.get(pack) as File
			Candidate(pack, file, stamp(file), entry, stamp(File(file, "pack.png")), stamp(File(file, "pack.mcmeta")))
		} catch (_: Exception) {
			null
		}

	private fun sameSelection(first: Candidate?, second: Candidate?): Boolean =
		if (first == null || second == null) first === second
		else first.pack === second.pack && first.stamp == second.stamp && first.iconStamp == second.iconStamp && first.metadataStamp == second.metadataStamp

	private fun describe(candidate: Candidate): ResourcePackInfo {
		val title = candidate.entry?.resourcePackName ?: candidate.pack.packName
		val description = candidate.entry?.texturePackDescription ?: serverDescription(candidate.file)
		val icon = try {
			val image = if (candidate.file.isDirectory) {
				ImageIO.read(File(candidate.file, "pack.png"))
			} else {
				ZipFile(candidate.file).use { zip ->
					zip.getEntry("pack.png")?.let { entry -> zip.getInputStream(entry).use { ImageIO.read(it) } }
				}
			}
			image?.let { ArtemisClient.platform.loadTexture("artemis_resource_pack_hud", it) } ?: unknownIcon
		} catch (_: Exception) {
			unknownIcon
		}
		return ResourcePackInfo(title, description, icon)
	}

	private fun serverDescription(file: File): String =
		try {
			FileResourcePack(file).use { pack ->
				pack.getPackMetadata<PackMetadataSection>(Minecraft.getMinecraft().resourcePackRepository.rprMetadataSerializer, "pack")
					?.packDescription?.formattedText ?: "Server resource pack"
			}
		} catch (_: Exception) {
			"Server resource pack"
		}

	private fun stamp(file: File) = Stamp(file.absolutePath, file.lastModified(), file.length())
}

internal const val DEFAULT_PACK_ICON_RESOURCE = "/pack.png"

internal fun resourcePackContainsTextures(file: File): Boolean =
	try {
		if (file.isDirectory) {
			File(file, "assets").listFiles()?.any { namespace ->
				namespace.isDirectory && File(namespace, "textures").walkTopDown().any { it.isFile }
			} == true
		} else {
			ZipFile(file).use { zip ->
				zip.entries().asSequence().any { entry ->
					!entry.isDirectory && entry.name.matches(Regex("assets/[^/]+/textures/.+"))
				}
			}
		}
	} catch (_: Exception) {
		false
	}
