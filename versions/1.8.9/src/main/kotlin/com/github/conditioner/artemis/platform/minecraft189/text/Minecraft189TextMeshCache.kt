package com.github.conditioner.artemis.platform.minecraft189.text

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mapping.RuntimeMappings
import com.github.conditioner.artemis.mod.impl.optimizations.OptimizationsMod
import com.github.conditioner.artemis.ui.render.cache.TextMeshCacheIndex
import com.github.conditioner.artemis.ui.render.cache.TextMeshKey
import java.lang.reflect.Field
import java.util.WeakHashMap
import kotlin.math.roundToInt
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.FontRenderer
import net.minecraft.client.renderer.GLAllocation
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.util.ResourceLocation
import org.apache.logging.log4j.LogManager
import org.lwjgl.opengl.GL11

internal object Minecraft189TextMeshCache {
	const val BYPASS = -1f
	const val RECORD = -2f

	private const val FONT_RENDERER = "net/minecraft/client/gui/FontRenderer"
	private const val SECTION_SIGN = '\u00a7'
	private const val ASCII_GLYPHS =
		"\u00c0\u00c1\u00c2\u00c8\u00ca\u00cb\u00cd\u00d3\u00d4\u00d5\u00da\u00df\u00e3\u00f5\u011f\u0130" +
			"\u0131\u0152\u0153\u015e\u015f\u0174\u0175\u017e\u0207\u0000\u0000\u0000\u0000\u0000\u0000\u0000" +
			" !\u0022#\u0024%&'()*+,-./0123456789:;<=>?@ABCDEFGHIJKLMNOPQRSTUVWXYZ[\u005c]^_`" +
			"abcdefghijklmnopqrstuvwxyz{|}~\u0000" +
			"\u00c7\u00fc\u00e9\u00e2\u00e4\u00e0\u00e5\u00e7\u00ea\u00eb\u00e8\u00ef\u00ee\u00ec\u00c4\u00c5" +
			"\u00c9\u00e6\u00c6\u00f4\u00f6\u00f2\u00fb\u00f9\u00ff\u00d6\u00dc\u00f8\u00a3\u00d8\u00d7\u0192" +
			"\u00e1\u00ed\u00f3\u00fa\u00f1\u00d1\u00aa\u00ba\u00bf\u00ae\u00ac\u00bd\u00bc\u00a1\u00ab\u00bb" +
			"\u2591\u2592\u2593\u2502\u2524\u2561\u2562\u2556\u2555\u2563\u2551\u2557\u255d\u255c\u255b\u2510" +
			"\u2514\u2534\u252c\u251c\u2500\u253c\u255e\u255f\u255a\u2554\u2569\u2566\u2560\u2550\u256c\u2567" +
			"\u2568\u2564\u2565\u2559\u2558\u2552\u2553\u256b\u256a\u2518\u250c\u2588\u2584\u258c\u2590\u2580" +
			"\u03b1\u03b2\u0393\u03c0\u03a3\u03c3\u03bc\u03c4\u03a6\u0398\u03a9\u03b4\u221e\u2205\u2208\u2229" +
			"\u2261\u00b1\u2265\u2264\u2320\u2321\u00f7\u2248\u00b0\u2219\u00b7\u221a\u207f\u00b2\u25a0\u0000"

	private val logger = LogManager.getLogger("Artemis Text Mesh Cache")

	private class Recording(
		val renderer: FontRenderer,
		val index: TextMeshCacheIndex<Int>,
		val key: TextMeshKey,
		val list: Int,
		val x: Float,
		val y: Float,
	)

	private class FontFields(
		val fontTexture: Field,
		val glyphWidth: Field,
		val posX: Field,
		val posY: Field,
	)

	private val indices = WeakHashMap<FontRenderer, TextMeshCacheIndex<Int>>()
	private var recording: Recording? = null
	private val unicodePages = arrayOfNulls<ResourceLocation>(256)

	private val fontFields: FontFields? by lazy {
		runCatching {
			val mappings = RuntimeMappings.configured(ArtemisClient.mappings)
			val type = FontRenderer::class.java
			FontFields(
				type.getDeclaredField(mappings.field(FONT_RENDERER, "locationFontTexture")).apply { isAccessible = true },
				type.getDeclaredField(mappings.field(FONT_RENDERER, "glyphWidth")).apply { isAccessible = true },
				type.getDeclaredField(mappings.field(FONT_RENDERER, "posX")).apply { isAccessible = true },
				type.getDeclaredField(mappings.field(FONT_RENDERER, "posY")).apply { isAccessible = true },
			)
		}.onFailure { logger.error("Artemis could not resolve FontRenderer glyph fields; text mesh cache stays off", it) }
			.getOrNull()
	}

	@JvmStatic
	fun begin(
		renderer: FontRenderer,
		text: String,
		shadow: Boolean,
		x: Float,
		y: Float,
		red: Float,
		green: Float,
		blue: Float,
		alpha: Float,
	): Float {
		abandonRecording()
		if (OptimizationsMod.instance?.textMeshCacheActive != true) {
			if (indices.isNotEmpty()) clear()
			return BYPASS
		}
		val now = System.nanoTime()
		val index = indices.getOrPut(renderer) { TextMeshCacheIndex() }
		deleteLists(index.evictIdle(now))
		val key = TextMeshKey(text, shadow, packColour(red, green, blue, alpha), renderer.unicodeFlag, renderer.bidiFlag)
		return when (val lookup = index.lookup(key, now)) {
			is TextMeshCacheIndex.Lookup.Hit -> {
				replay(lookup.handle, x, y)
				lookup.advance
			}
			TextMeshCacheIndex.Lookup.Record -> startRecording(renderer, index, key, x, y, red, green, blue, alpha)
			TextMeshCacheIndex.Lookup.Bypass -> BYPASS
		}
	}

	@JvmStatic
	fun finish() {
		val active = recording ?: return
		recording = null
		GL11.glEndList()
		val fields = fontFields
		if (fields == null) {
			GLAllocation.deleteDisplayLists(active.list)
			return
		}
		val advance = fields.posX.getFloat(active.renderer)
		deleteLists(active.index.store(active.key, active.list, advance, System.nanoTime()))
		replay(active.list, active.x, active.y)
		fields.posX.setFloat(active.renderer, active.x + advance)
		fields.posY.setFloat(active.renderer, active.y)
	}

	fun clear() {
		abandonRecording()
		indices.values.forEach { deleteLists(it.clear()) }
		indices.clear()
	}

	private fun startRecording(
		renderer: FontRenderer,
		index: TextMeshCacheIndex<Int>,
		key: TextMeshKey,
		x: Float,
		y: Float,
		red: Float,
		green: Float,
		blue: Float,
		alpha: Float,
	): Float {
		if (!canRecord(renderer, key.text)) return BYPASS
		val list = GLAllocation.generateDisplayLists(1)
		if (list == 0) return BYPASS
		GlStateSync.forgetTexture()
		GlStateSync.forgetColour()
		GL11.glNewList(list, GL11.GL_COMPILE)
		GlStateManager.color(red, green, blue, alpha)
		recording = Recording(renderer, index, key, list, x, y)
		return RECORD
	}

	private fun abandonRecording() {
		val stale = recording ?: return
		recording = null
		GL11.glEndList()
		GLAllocation.deleteDisplayLists(stale.list)
		GlStateSync.forgetTexture()
		GlStateSync.forgetColour()
	}

	private fun replay(list: Int, x: Float, y: Float) {
		GL11.glPushMatrix()
		GL11.glTranslatef(x, y, 0f)
		GL11.glCallList(list)
		GL11.glPopMatrix()
		GlStateSync.forgetTexture()
		GlStateSync.forgetColour()
	}

	private fun canRecord(renderer: FontRenderer, text: String): Boolean {
		val fields = fontFields ?: return false
		if (GL11.glGetInteger(GL11.GL_LIST_INDEX) != 0) return false
		val textures = Minecraft.getMinecraft().textureManager
		val fontTexture = fields.fontTexture.get(renderer) as ResourceLocation
		val glyphWidths = fields.glyphWidth.get(renderer) as ByteArray
		val unicode = renderer.unicodeFlag
		var needsFont = false
		val pages = HashSet<Int>()
		var i = 0
		while (i < text.length) {
			val c = text[i]
			if (c == SECTION_SIGN && i + 1 < text.length) {
				i += 2
				continue
			}
			i++
			if (c == ' ') continue
			if (!unicode && ASCII_GLYPHS.indexOf(c) != -1) needsFont = true
			else if (glyphWidths[c.code].toInt() != 0) pages += c.code / 256
		}
		if (needsFont && textures.getTexture(fontTexture) == null) return false
		return pages.all { textures.getTexture(unicodePage(it)) != null }
	}

	private fun unicodePage(page: Int): ResourceLocation =
		unicodePages[page] ?: ResourceLocation(String.format("textures/font/unicode_page_%02x.png", page)).also {
			unicodePages[page] = it
		}

	private fun packColour(red: Float, green: Float, blue: Float, alpha: Float): Int =
		(channel(alpha) shl 24) or (channel(red) shl 16) or (channel(green) shl 8) or channel(blue)

	private fun channel(value: Float): Int = (value * 255f).roundToInt().coerceIn(0, 255)

	private fun deleteLists(lists: List<Int>) = lists.forEach { GLAllocation.deleteDisplayLists(it) }
}
