package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.mod.impl.volumetricclouds.CloudFrame
import com.github.conditioner.artemis.mod.impl.volumetricclouds.CloudShader
import com.github.conditioner.artemis.mod.impl.volumetricclouds.VolumetricCloudsMod
import com.mojang.blaze3d.buffers.GpuBuffer
import com.mojang.blaze3d.pipeline.BlendFunction
import com.mojang.blaze3d.pipeline.RenderPipeline
import com.mojang.blaze3d.pipeline.RenderTarget
import com.mojang.blaze3d.pipeline.TextureTarget
import com.mojang.blaze3d.platform.DepthTestFunction
import com.mojang.blaze3d.shaders.ShaderType
import com.mojang.blaze3d.shaders.UniformType
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.textures.GpuTextureView
import com.mojang.blaze3d.vertex.DefaultVertexFormat
import com.mojang.blaze3d.vertex.VertexFormat
import java.nio.ByteBuffer
import java.util.OptionalDouble
import java.util.OptionalInt
import java.util.function.BiFunction
import net.minecraft.client.renderer.MappableRingBuffer
import net.minecraft.resources.ResourceLocation

internal object CloudPass {
	private const val INDICES_PER_QUAD = 6
	private const val VERTICES_PER_QUAD = 4
	private const val FIRST_TILE_CAPACITY = 128
	private const val FRAME_BYTES = VolumetricCloudsMod.UNIFORM_FLOATS * Float.SIZE_BYTES
	private const val PLACEMENT_BYTES = VolumetricCloudsMod.PLACEMENT_FLOATS * Float.SIZE_BYTES
	private const val SURFACE_BYTES = 4 * Float.SIZE_BYTES

	private val puffShader = shaderLocation("cloud_puff")
	private val screenShader = shaderLocation("cloud_screen")

	private val puffs =
		puffPipeline(puffShader)
			.withDepthWrite(false)
			.withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
			.build()

	private val puffDepths =
		puffPipeline(shaderLocation("cloud_puff_depth"))
			.withoutBlend()
			.withColorWrite(false)
			.build()

	private val screen =
		RenderPipeline
			.builder()
			.withLocation(screenShader)
			.withVertexShader(screenShader)
			.withFragmentShader(screenShader)
			.withUniform("CloudSurface", UniformType.UNIFORM_BUFFER)
			.withSampler("CloudColor")
			.withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.TRIANGLES)
			.withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
			.withDepthWrite(false)
			.withBlend(BlendFunction.TRANSLUCENT)
			.build()

	private val sources =
		BiFunction<ResourceLocation, ShaderType, String> { shader, stage ->
			val vertex = stage == ShaderType.VERTEX
			val part =
				if (shader == puffShader) {
					if (vertex) CloudShader.PUFF_VERTEX else CloudShader.PUFF_FRAGMENT
				} else {
					if (vertex) CloudShader.SCREEN_VERTEX else CloudShader.SCREEN_FRAGMENT
				}
			part.source(CloudShader.Language.GLSL_330)
		}

	private var surface: RenderTarget? = null
	private var uniforms: MappableRingBuffer? = null

	fun isReady(): Boolean {
		val device = RenderSystem.getDevice()
		return listOf(puffs, puffDepths, screen).all { device.precompilePipeline(it, sources).isValid }
	}

	fun draw(frame: CloudFrame<GpuBuffer>, world: RenderTarget, separate: RenderTarget?) {
		if (frame.draws.isEmpty()) return
		val target = separate ?: world
		val clouds = surfaceFor(target)
		val alignment = RenderSystem.getDevice().uniformOffsetAlignment
		val surfaceOffset = aligned(FRAME_BYTES, alignment)
		val tilesOffset = surfaceOffset + aligned(SURFACE_BYTES, alignment)
		val tileStride = aligned(PLACEMENT_BYTES, alignment)
		val ring = uniformsFor(tilesOffset + frame.draws.size * tileStride, tilesOffset + FIRST_TILE_CAPACITY * tileStride)
		val buffer = ring.currentBuffer()
		val encoder = RenderSystem.getDevice().createCommandEncoder()
		encoder.mapBuffer(buffer, false, true).use { mapped ->
			val data = mapped.data()
			data.write(0, frame.uniforms)
			data.write(surfaceOffset, floatArrayOf(1f / clouds.width, 1f / clouds.height, frame.opacity, 0f))
			frame.draws.forEachIndexed { index, draw -> data.write(tilesOffset + index * tileStride, draw.placement) }
		}
		encoder.clearColorTexture(clouds.colorTexture!!, 0)

		val indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS)
		val indexBuffer = indices.getBuffer(frame.draws.maxOf { indexCount(it.vertexCount) })
		fun drawPuffs(pipeline: RenderPipeline, color: GpuTextureView, depth: GpuTextureView) {
			encoder
				.createRenderPass({ "Artemis cloud puffs" }, color, OptionalInt.empty(), depth, OptionalDouble.empty())
				.use { pass ->
					pass.setPipeline(pipeline)
					pass.setUniform("CloudFrame", buffer.slice(0, FRAME_BYTES))
					pass.setIndexBuffer(indexBuffer, indices.type())
					frame.draws.forEachIndexed { index, draw ->
						pass.setUniform("CloudPlacement", buffer.slice(tilesOffset + index * tileStride, PLACEMENT_BYTES))
						pass.setVertexBuffer(0, draw.buffer)
						pass.drawIndexed(draw.firstVertex, 0, indexCount(draw.vertexCount), 1)
					}
				}
		}
		drawPuffs(puffs, clouds.colorTextureView!!, world.depthTextureView!!)
		separate?.let { drawPuffs(puffDepths, it.colorTextureView!!, it.depthTextureView!!) }
		encoder
			.createRenderPass(
				{ "Artemis clouds" },
				target.colorTextureView!!,
				OptionalInt.empty(),
			)
			.use { pass ->
				pass.setPipeline(screen)
				pass.setUniform("CloudSurface", buffer.slice(surfaceOffset, SURFACE_BYTES))
				pass.bindSampler("CloudColor", clouds.colorTextureView)
				pass.draw(0, 3)
			}
		ring.rotate()
	}

	private fun surfaceFor(target: RenderTarget): RenderTarget {
		val current = surface ?: TextureTarget("Artemis clouds", target.width, target.height, false).also { surface = it }
		if (current.width != target.width || current.height != target.height) current.resize(target.width, target.height)
		return current
	}

	private fun uniformsFor(needed: Int, preferred: Int): MappableRingBuffer {
		uniforms?.let {
			if (it.size() >= needed) return it
			it.close()
		}
		val usage = GpuBuffer.USAGE_UNIFORM or GpuBuffer.USAGE_MAP_WRITE
		return MappableRingBuffer({ "Artemis cloud uniforms" }, usage, maxOf(needed, preferred)).also { uniforms = it }
	}

	private fun ByteBuffer.write(offset: Int, values: FloatArray) =
		values.forEachIndexed { index, value -> putFloat(offset + index * Float.SIZE_BYTES, value) }

	private fun indexCount(vertices: Int): Int = vertices / VERTICES_PER_QUAD * INDICES_PER_QUAD

	private fun aligned(bytes: Int, alignment: Int): Int = (bytes + alignment - 1) / alignment * alignment

	private fun puffPipeline(location: ResourceLocation): RenderPipeline.Builder =
		RenderPipeline
			.builder()
			.withLocation(location)
			.withVertexShader(puffShader)
			.withFragmentShader(puffShader)
			.withUniform("CloudFrame", UniformType.UNIFORM_BUFFER)
			.withUniform("CloudPlacement", UniformType.UNIFORM_BUFFER)
			.withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)

	private fun shaderLocation(name: String) = ResourceLocation.fromNamespaceAndPath("artemis", name)
}
