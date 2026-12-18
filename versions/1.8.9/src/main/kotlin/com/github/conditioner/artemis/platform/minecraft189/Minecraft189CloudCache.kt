package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.impl.optimizations.OptimizationsMod
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.WorldClient
import net.minecraft.client.renderer.GLAllocation
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.WorldRenderer
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.client.renderer.vertex.VertexBuffer
import net.minecraft.util.MathHelper
import net.minecraft.util.ResourceLocation
import org.lwjgl.opengl.GL11

/**
 * Cached fancy clouds for `RenderGlobal.renderCloudsFancy(partialTicks, pass)`. Vanilla rebuilds
 * the whole 8×8-cell cloud mesh through the Tessellator twice every frame (a depth pass, then a
 * colour pass). The mesh itself only changes with:
 *
 * - the cloud cell under the camera (`floor` of the cloud offset), which sets the texture offset;
 * - the cloud colours as the vertex format stores them (bytes), from time of day, weather and the
 *   anaglyph pass;
 * - which horizontal faces are drawn: bottoms while the layer's base is above `-5`, tops while it
 *   is at or below `5`, relative to the camera.
 *
 * Everything else, the sub-cell drift and the camera's height, is a translation. So each pass keeps
 * one mesh, in a display list, or in a VBO while vanilla's Use VBOs is on, built once with vanilla's
 * vertex order and data but positioned at the cell corner, and drawn with one translate. Render
 * thread only.
 */
internal object Minecraft189CloudCache {
	private const val CELL_SCALE = 12.0F
	private const val TEXEL = 0.00390625F
	private const val INSET = 9.765625E-4F
	private const val CELL = 8
	private const val ALPHA = 0.8F
	private val format = DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL

	/** Everything a mesh depends on. Colours are packed exactly as `WorldRenderer.color` stores them. */
	private data class MeshKey(
		val cellU: Int,
		val cellV: Int,
		val bottoms: Boolean,
		val tops: Boolean,
		val top: Int,
		val bottom: Int,
		val sideX: Int,
		val sideZ: Int,
		val vbo: Boolean,
	)

	private class Mesh(val key: MeshKey, val list: Int, val buffer: VertexBuffer?) {
		fun delete() {
			buffer?.deleteGlBuffers()
			if (list >= 0) GLAllocation.deleteDisplayLists(list)
		}
	}

	/** One per anaglyph pass: 0 and 1 are the two eyes, 2 is normal rendering. */
	private val meshes = arrayOfNulls<Mesh>(3)

	/**
	 * At `renderCloudsFancy` HEAD. Returns false, after releasing any cached mesh, when vanilla
	 * should draw; true once the clouds are drawn with the GL state vanilla's path leaves.
	 */
	fun render(world: WorldClient?, cloudTexture: ResourceLocation?, partialTicks: Float, pass: Int, cloudTicks: Int): Boolean {
		if (OptimizationsMod.instance?.cachedCloudsActive != true) {
			release()
			return false
		}
		val mc = Minecraft.getMinecraft()
		val viewer = mc.renderViewEntity
		if (world == null || cloudTexture == null || viewer == null || pass !in meshes.indices) return false

		// Vanilla's own arithmetic, in its own types, so every value matches bit for bit.
		GlStateManager.disableCull()
		val cameraY = (viewer.lastTickPosY + (viewer.posY - viewer.lastTickPosY) * partialTicks).toFloat()
		// An int plus a float is a float sum in vanilla too, widened afterwards.
		val drift = (cloudTicks + partialTicks).toDouble()
		var offsetU = (viewer.prevPosX + (viewer.posX - viewer.prevPosX) * partialTicks + drift * 0.03F) / 12.0
		var offsetV = (viewer.prevPosZ + (viewer.posZ - viewer.prevPosZ) * partialTicks) / 12.0 + 0.33F
		val layerY = world.provider.cloudHeight - cameraY + 0.33F
		offsetU -= MathHelper.floor_double(offsetU / 2048.0) * 2048
		offsetV -= MathHelper.floor_double(offsetV / 2048.0) * 2048
		mc.textureManager.bindTexture(cloudTexture)
		GlStateManager.enableBlend()
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
		val colour = world.getCloudColour(partialTicks)
		var red = colour.xCoord.toFloat()
		var green = colour.yCoord.toFloat()
		var blue = colour.zCoord.toFloat()
		if (pass != 2) {
			val anaglyphRed = (red * 30.0F + green * 59.0F + blue * 11.0F) / 100.0F
			val anaglyphGreen = (red * 30.0F + green * 70.0F) / 100.0F
			val anaglyphBlue = (red * 30.0F + blue * 70.0F) / 100.0F
			red = anaglyphRed
			green = anaglyphGreen
			blue = anaglyphBlue
		}
		val cellU = MathHelper.floor_double(offsetU)
		val cellV = MathHelper.floor_double(offsetV)
		val fractionU = (offsetU - cellU).toFloat()
		val fractionV = (offsetV - cellV).toFloat()

		val key = MeshKey(
			cellU,
			cellV,
			bottoms = layerY > -5.0F,
			tops = layerY <= 5.0F,
			top = packed(red, green, blue, 1.0F),
			bottom = packed(red, green, blue, 0.7F),
			sideX = packed(red, green, blue, 0.9F),
			sideZ = packed(red, green, blue, 0.8F),
			vbo = OpenGlHelper.useVbo(),
		)
		val mesh = meshes[pass]?.takeIf { it.key == key } ?: run {
			meshes[pass]?.delete()
			build(key, red, green, blue).also { meshes[pass] = it }
		}

		GlStateManager.scale(CELL_SCALE, 1.0F, CELL_SCALE)
		GlStateManager.pushMatrix()
		GlStateManager.translate(-fractionU, layerY, -fractionV)
		for (colourPass in 0 until 2) {
			if (colourPass == 0) {
				GlStateManager.colorMask(false, false, false, false)
			} else {
				when (pass) {
					0 -> GlStateManager.colorMask(false, true, true, true)
					1 -> GlStateManager.colorMask(true, false, false, true)
					2 -> GlStateManager.colorMask(true, true, true, true)
				}
			}
			draw(mesh)
		}
		GlStateManager.popMatrix()
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F)
		GlStateManager.disableBlend()
		GlStateManager.enableCull()
		return true
	}

	/** Frees every cached mesh: world change or unload, renderer reload, or the setting turned off. */
	fun release() {
		for (index in meshes.indices) {
			meshes[index]?.delete()
			meshes[index] = null
		}
	}

	/** `WorldRenderer.color(float, ...)` truncates each channel to a byte; so does this key. */
	private fun packed(red: Float, green: Float, blue: Float, shade: Float): Int {
		val r = (red * shade * 255.0F).toInt() and 0xFF
		val g = (green * shade * 255.0F).toInt() and 0xFF
		val b = (blue * shade * 255.0F).toInt() and 0xFF
		return (r shl 16) or (g shl 8) or b
	}

	private fun build(key: MeshKey, red: Float, green: Float, blue: Float): Mesh {
		val tessellator = Tessellator.getInstance()
		val renderer = tessellator.worldRenderer
		renderer.begin(GL11.GL_QUADS, format)
		writeCells(renderer, key, red, green, blue)
		if (key.vbo) {
			renderer.finishDrawing()
			renderer.reset()
			val buffer = VertexBuffer(format)
			buffer.bufferData(renderer.byteBuffer)
			return Mesh(key, -1, buffer)
		}
		val list = GLAllocation.generateDisplayLists(1)
		GL11.glNewList(list, GL11.GL_COMPILE)
		tessellator.draw()
		GL11.glEndList()
		return Mesh(key, list, null)
	}

	private fun draw(mesh: Mesh) {
		val buffer = mesh.buffer
		if (buffer == null) {
			GlStateManager.callList(mesh.list)
		} else {
			drawBuffer(buffer)
		}
		// The colour array leaves the current GL colour undefined, as vanilla's uploader assumes.
		GlStateManager.resetColor()
	}

	/** The client state `WorldVertexBufferUploader` sets for this format, read from a VBO. */
	private fun drawBuffer(buffer: VertexBuffer) {
		val stride = format.nextOffset
		buffer.bindBuffer()
		GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY)
		GL11.glVertexPointer(3, GL11.GL_FLOAT, stride, 0L)
		OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit)
		GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY)
		GL11.glTexCoordPointer(2, GL11.GL_FLOAT, stride, format.getUvOffsetById(0).toLong())
		GL11.glEnableClientState(GL11.GL_COLOR_ARRAY)
		GL11.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, stride, format.colorOffset.toLong())
		GL11.glEnableClientState(GL11.GL_NORMAL_ARRAY)
		GL11.glNormalPointer(GL11.GL_BYTE, stride, format.normalOffset.toLong())
		buffer.drawArrays(GL11.GL_QUADS)
		buffer.unbindBuffer()
		GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY)
		GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY)
		GL11.glDisableClientState(GL11.GL_COLOR_ARRAY)
		GL11.glDisableClientState(GL11.GL_NORMAL_ARRAY)
	}

	/**
	 * Vanilla's cells, faces and vertices in vanilla's order. Positions drop vanilla's per-frame
	 * `- fraction` in X and Z and its layer height in Y, which the draw translates by instead;
	 * texture coordinates and colours are vanilla's exact floats.
	 */
	private fun writeCells(renderer: WorldRenderer, key: MeshKey, red: Float, green: Float, blue: Float) {
		val offsetU = key.cellU * TEXEL
		val offsetV = key.cellV * TEXEL
		val topRed = red
		val topGreen = green
		val topBlue = blue
		val sideXRed = red * 0.9F
		val sideXGreen = green * 0.9F
		val sideXBlue = blue * 0.9F
		val bottomRed = red * 0.7F
		val bottomGreen = green * 0.7F
		val bottomBlue = blue * 0.7F
		val sideZRed = red * 0.8F
		val sideZGreen = green * 0.8F
		val sideZBlue = blue * 0.8F

		fun vertex(x: Float, y: Float, z: Float, u: Float, v: Float, r: Float, g: Float, b: Float, nx: Float, ny: Float, nz: Float) {
			renderer.pos(x.toDouble(), y.toDouble(), z.toDouble())
				.tex((u * TEXEL + offsetU).toDouble(), (v * TEXEL + offsetV).toDouble())
				.color(r, g, b, ALPHA)
				.normal(nx, ny, nz)
				.endVertex()
		}

		for (cellX in -3..4) {
			for (cellZ in -3..4) {
				val x = (cellX * CELL).toFloat()
				val z = (cellZ * CELL).toFloat()
				if (key.bottoms) {
					vertex(x + 0.0F, 0.0F, z + 8.0F, x + 0.0F, z + 8.0F, bottomRed, bottomGreen, bottomBlue, 0.0F, -1.0F, 0.0F)
					vertex(x + 8.0F, 0.0F, z + 8.0F, x + 8.0F, z + 8.0F, bottomRed, bottomGreen, bottomBlue, 0.0F, -1.0F, 0.0F)
					vertex(x + 8.0F, 0.0F, z + 0.0F, x + 8.0F, z + 0.0F, bottomRed, bottomGreen, bottomBlue, 0.0F, -1.0F, 0.0F)
					vertex(x + 0.0F, 0.0F, z + 0.0F, x + 0.0F, z + 0.0F, bottomRed, bottomGreen, bottomBlue, 0.0F, -1.0F, 0.0F)
				}
				if (key.tops) {
					val y = 4.0F - INSET
					vertex(x + 0.0F, y, z + 8.0F, x + 0.0F, z + 8.0F, topRed, topGreen, topBlue, 0.0F, 1.0F, 0.0F)
					vertex(x + 8.0F, y, z + 8.0F, x + 8.0F, z + 8.0F, topRed, topGreen, topBlue, 0.0F, 1.0F, 0.0F)
					vertex(x + 8.0F, y, z + 0.0F, x + 8.0F, z + 0.0F, topRed, topGreen, topBlue, 0.0F, 1.0F, 0.0F)
					vertex(x + 0.0F, y, z + 0.0F, x + 0.0F, z + 0.0F, topRed, topGreen, topBlue, 0.0F, 1.0F, 0.0F)
				}
				if (cellX > -1) {
					for (k in 0 until CELL) {
						val px = x + k + 0.0F
						val u = x + k + 0.5F
						vertex(px, 0.0F, z + 8.0F, u, z + 8.0F, sideXRed, sideXGreen, sideXBlue, -1.0F, 0.0F, 0.0F)
						vertex(px, 4.0F, z + 8.0F, u, z + 8.0F, sideXRed, sideXGreen, sideXBlue, -1.0F, 0.0F, 0.0F)
						vertex(px, 4.0F, z + 0.0F, u, z + 0.0F, sideXRed, sideXGreen, sideXBlue, -1.0F, 0.0F, 0.0F)
						vertex(px, 0.0F, z + 0.0F, u, z + 0.0F, sideXRed, sideXGreen, sideXBlue, -1.0F, 0.0F, 0.0F)
					}
				}
				if (cellX <= 1) {
					for (k in 0 until CELL) {
						val px = x + k + 1.0F - INSET
						val u = x + k + 0.5F
						vertex(px, 0.0F, z + 8.0F, u, z + 8.0F, sideXRed, sideXGreen, sideXBlue, 1.0F, 0.0F, 0.0F)
						vertex(px, 4.0F, z + 8.0F, u, z + 8.0F, sideXRed, sideXGreen, sideXBlue, 1.0F, 0.0F, 0.0F)
						vertex(px, 4.0F, z + 0.0F, u, z + 0.0F, sideXRed, sideXGreen, sideXBlue, 1.0F, 0.0F, 0.0F)
						vertex(px, 0.0F, z + 0.0F, u, z + 0.0F, sideXRed, sideXGreen, sideXBlue, 1.0F, 0.0F, 0.0F)
					}
				}
				if (cellZ > -1) {
					for (k in 0 until CELL) {
						val pz = z + k + 0.0F
						val v = z + k + 0.5F
						vertex(x + 0.0F, 4.0F, pz, x + 0.0F, v, sideZRed, sideZGreen, sideZBlue, 0.0F, 0.0F, -1.0F)
						vertex(x + 8.0F, 4.0F, pz, x + 8.0F, v, sideZRed, sideZGreen, sideZBlue, 0.0F, 0.0F, -1.0F)
						vertex(x + 8.0F, 0.0F, pz, x + 8.0F, v, sideZRed, sideZGreen, sideZBlue, 0.0F, 0.0F, -1.0F)
						vertex(x + 0.0F, 0.0F, pz, x + 0.0F, v, sideZRed, sideZGreen, sideZBlue, 0.0F, 0.0F, -1.0F)
					}
				}
				if (cellZ <= 1) {
					for (k in 0 until CELL) {
						val pz = z + k + 1.0F - INSET
						val v = z + k + 0.5F
						vertex(x + 0.0F, 4.0F, pz, x + 0.0F, v, sideZRed, sideZGreen, sideZBlue, 0.0F, 0.0F, 1.0F)
						vertex(x + 8.0F, 4.0F, pz, x + 8.0F, v, sideZRed, sideZGreen, sideZBlue, 0.0F, 0.0F, 1.0F)
						vertex(x + 8.0F, 0.0F, pz, x + 8.0F, v, sideZRed, sideZGreen, sideZBlue, 0.0F, 0.0F, 1.0F)
						vertex(x + 0.0F, 0.0F, pz, x + 0.0F, v, sideZRed, sideZGreen, sideZBlue, 0.0F, 0.0F, 1.0F)
					}
				}
			}
		}
	}
}
