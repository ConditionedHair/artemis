package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.platform.GameWorlds
import com.github.conditioner.artemis.platform.InfoPart
import com.github.conditioner.artemis.platform.World
import com.github.conditioner.artemis.platform.WorldAction
import com.github.conditioner.artemis.platform.WorldList
import com.github.conditioner.artemis.ui.control.Area
import com.github.conditioner.artemis.ui.control.ControlPainter
import com.github.conditioner.artemis.ui.control.RowLayout
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.retained.HoldButton
import com.github.conditioner.artemis.ui.retained.RowList
import com.github.conditioner.artemis.ui.retained.StyledButton
import com.github.conditioner.artemis.ui.retained.TextField
import com.github.conditioner.artemis.ui.retained.Theme
import com.github.conditioner.artemis.ui.retained.fitText
import java.awt.Color
import java.util.Locale

class WorldsScreen(private val back: () -> Unit) : RetainedScreen() {
	private val worlds: GameWorlds
		get() = ArtemisClient.platform.worlds

	private val search =
		TextField().apply {
			width = SEARCH_WIDTH
			height = BUTTON_HEIGHT
			background = Theme.ink
			outlined = true
		}

	private val list =
		RowList(ROW_WIDTH, ROW_HEIGHT, World::id, ::drawWorld).apply {
			hasPlay = World::quickPlay
			onPlay = { world ->
				if (WorldAction.PLAY in world.actions) {
					ArtemisClient.platform.playClick()
					perform(WorldAction.PLAY, world)
				}
			}
		}

	private val play = StyledButton { performSelected(WorldAction.PLAY) }
	private val create = StyledButton { perform(WorldAction.CREATE, null) }
	private val edit = StyledButton { performSelected(WorldAction.EDIT) }
	private val delete = HoldButton(::deletable) { performSelected(WorldAction.DELETE) }
	private val recreate = StyledButton { performSelected(WorldAction.RECREATE) }
	private val leave = StyledButton { back() }

	private var shown: WorldList? = null
	private var filter = ""
	private var remembered: String? = null
	private var opening = false
	private var title = ""
	private var playLabel = ""
	private var tooltip = emptyList<String>()

	override fun buildContent() {
		listOf(search, list, play, create, edit, delete, recreate, leave).forEach(root::add)
	}

	override fun opened() {
		remembered = list.selected?.id ?: remembered
		opening = true
		worlds.reload()
		title = worlds.title
		playLabel = worlds.label(WorldAction.PLAY)
		search.placeholder = worlds.searchLabel
		create.text = worlds.label(WorldAction.CREATE)
		edit.text = worlds.label(WorldAction.EDIT)
		delete.text = worlds.label(WorldAction.DELETE)
		recreate.text = worlds.label(WorldAction.RECREATE)
		leave.text = worlds.backLabel
	}

	override fun exit() = worlds.release()

	private fun deletable(): String? = list.selected?.id?.takeIf { worlds.list === shown && search.value == filter }

	private fun performSelected(action: WorldAction) {
		list.selected?.let { perform(action, it) }
	}

	private fun perform(action: WorldAction, world: World?) {
		ReplacedScreens.attempt { worlds.perform(action, world) }
	}

	private fun refresh() {
		val current = worlds.list
		if (current === shown && search.value == filter) return
		shown = current
		filter = search.value
		val wanted = filter.lowercase(Locale.ROOT)
		list.rows =
			(current as? WorldList.Ready)?.worlds.orEmpty()
				.filter { wanted in it.name.lowercase(Locale.ROOT) || wanted in it.id.lowercase(Locale.ROOT) }
		if (current === WorldList.Loading) return
		remembered?.let(list::select)
		remembered = null
	}

	override fun updateContent(width: Double, height: Double) {
		if (opening) scene.focus(if (shown == null) search else list)
		opening = false
		refresh()
		val left = width / 2 - FOOTER_WIDTH / 2
		search.x = (width - SEARCH_WIDTH) / 2
		search.y = SEARCH_TOP
		list.y = LIST_TOP
		list.width = width
		list.height = height - LIST_BOTTOM - LIST_TOP
		place(listOf(play, create), left, height - LIST_BOTTOM + FOOTER_GAP, WIDE_BUTTON)
		place(listOf(edit, delete, recreate, leave), left, height - LAST_ROW, NARROW_BUTTON)
		val world = list.selected
		play.text = world?.playLabel ?: playLabel
		play.enabled = world.allows(WorldAction.PLAY)
		edit.enabled = world.allows(WorldAction.EDIT)
		delete.enabled = world.allows(WorldAction.DELETE)
		recreate.enabled = world.allows(WorldAction.RECREATE)
	}

	private fun place(buttons: List<StyledButton>, left: Double, top: Double, buttonWidth: Double) =
		buttons.forEachIndexed { index, button ->
			button.x = left + index * (buttonWidth + FOOTER_GAP)
			button.y = top
			button.width = buttonWidth
			button.height = BUTTON_HEIGHT
		}

	private fun World?.allows(action: WorldAction): Boolean = this != null && action in actions

	private fun drawWorld(renderer: GuiRenderer, world: World, row: Area, selected: Boolean) {
		if (world.picture != null) {
			val picture = Area(row.x + ROW_INSET, row.y + ROW_INSET, PICTURE, PICTURE)
			renderer.drawImage(
				world.picture, picture.x, picture.y, PICTURE, PICTURE, 0.0, 0.0, PICTURE, PICTURE, PICTURE, PICTURE,
			)
			if (isUnderPointer(picture)) tooltip = world.warning
		}
		val left = row.x + if (world.picture == null) TEXT_INSET else PICTURE_TEXT_INSET
		val reserved = if (selected && world.quickPlay) RowLayout.RESERVED.toDouble() else TEXT_INSET
		val space = row.x + row.width - reserved - left
		drawLine(renderer, listOf(InfoPart(world.name)), Area(left, row.y + NAME_TOP, space, LINE_HEIGHT), Theme.text)
		drawLine(renderer, listOf(InfoPart(world.played)), Area(left, row.y + PLAYED_TOP, space, LINE_HEIGHT), Theme.muted)
		drawLine(renderer, world.info, Area(left, row.y + INFO_TOP, space, LINE_HEIGHT), Theme.muted)
	}

	private fun drawLine(renderer: GuiRenderer, parts: List<InfoPart>, line: Area, color: Color) {
		val full = parts.joinToString("", transform = InfoPart::text)
		val fitted = renderer.fitText(full, line.width)
		if (fitted != full && isUnderPointer(line)) tooltip = listOf(full)
		var from = 0
		parts.forEachIndexed { index, part ->
			val end = if (index == parts.lastIndex) fitted.length else (from + part.text.length).coerceAtMost(fitted.length)
			val x = line.x + renderer.stringWidth(fitted.take(from))
			drawShadowed(renderer, fitted.substring(from, end), x, line.y, if (part.emphasized) Theme.danger else color)
			from = end
		}
	}

	private fun isUnderPointer(area: Area): Boolean {
		val input = ArtemisClient.platform.input
		return list.hovered && area.contains(input.mouseX, input.mouseY)
	}

	private fun drawShadowed(renderer: GuiRenderer, text: String, x: Double, y: Double, color: Color) {
		if (text.isEmpty()) return
		val shadow = Color(color.red / SHADOW, color.green / SHADOW, color.blue / SHADOW)
		renderer.drawString(text.replace(formatting, ""), x + 1, y + 1, 1.0, 1.0, shadow)
		renderer.drawString(text, x, y, 1.0, 1.0, color)
	}

	private fun drawCentred(renderer: GuiRenderer, text: String, y: Double, color: Color) {
		val fitted = renderer.fitText(text, root.width)
		drawShadowed(renderer, fitted, ((root.width - renderer.stringWidth(fitted)) / 2).toInt().toDouble(), y, color)
	}

	private fun message(): String? =
		when (val current = shown) {
			is WorldList.Failed -> current.message
			is WorldList.Ready ->
				if (current.worlds.isEmpty()) NO_WORLDS else NO_MATCHES.takeIf { list.rows.isEmpty() }
			else -> LOADING
		}

	override fun afterRender() {
		val renderer = ScreenController.renderer
		drawCentred(renderer, title, TITLE_TOP, Theme.text)
		message()?.let {
			drawCentred(renderer, it, list.y + (list.height - renderer.fontHeight) / 2, Theme.muted)
		}
		val lines = tooltip
		tooltip = emptyList()
		if (lines.isEmpty()) return
		val input = ArtemisClient.platform.input
		ControlPainter.tooltip(renderer, lines, input.mouseX, input.mouseY, root.width, root.height)
	}

	override fun keyTyped(key: KeyMapping?, character: Char, repeatEvent: Boolean) {
		val plays = key == KeyMapping.KEY_ENTER && (search.focused || scene.focused == null)
		when {
			key == KeyMapping.KEY_ESCAPE -> if (!repeatEvent) back()
			plays || key == KeyMapping.KEY_UP || key == KeyMapping.KEY_DOWN -> list.keyTyped(key, character, repeatEvent)
			else -> super.keyTyped(key, character, repeatEvent)
		}
	}

	private companion object {
		const val LOADING = "Loading worlds"
		const val NO_WORLDS = "No worlds yet"
		const val NO_MATCHES = "No matches"

		const val TITLE_TOP = 8.0
		const val SEARCH_TOP = 22.0
		const val SEARCH_WIDTH = 200.0
		const val BUTTON_HEIGHT = 20.0
		const val LIST_TOP = 49.0
		const val LIST_BOTTOM = 60.0
		const val LAST_ROW = 28.0
		const val FOOTER_GAP = 8.0
		const val FOOTER_WIDTH = 308.0
		const val WIDE_BUTTON = 150.0
		const val NARROW_BUTTON = 71.0

		const val ROW_WIDTH = 270.0
		const val ROW_HEIGHT = 36.0
		const val ROW_INSET = 2.0
		const val PICTURE = 32.0
		const val TEXT_INSET = 4.0
		const val PICTURE_TEXT_INSET = 37.0
		const val NAME_TOP = 3.0
		const val PLAYED_TOP = 14.0
		const val INFO_TOP = 24.0
		const val LINE_HEIGHT = 10.0
		const val SHADOW = 4

		val formatting = Regex("\u00a7.")
	}
}
