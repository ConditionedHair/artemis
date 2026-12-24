package com.github.conditioner.artemis.ui.control

sealed interface MenuSprite {
	data object Checkbox : MenuSprite

	data object Field : MenuSprite

	data object ScrollTrack : MenuSprite

	data object ScrollThumb : MenuSprite

	data object TooltipPanel : MenuSprite

	data object TooltipFrame : MenuSprite

	data class Arrow(val arrow: RowArrow, val hovered: Boolean) : MenuSprite

	data class Ping(val lit: Int, val failed: Boolean) : MenuSprite

	companion object {
		private const val HIGHLIGHTED = "_highlighted"
		private const val PING_BARS = 5

		private val byPath =
			buildMap {
				listOf("", "_selected", HIGHLIGHTED, "_selected$HIGHLIGHTED").forEach { put("widget/checkbox$it", Checkbox) }
				listOf("", HIGHLIGHTED).forEach { put("widget/text_field$it", Field) }
				put("widget/scroller_background", ScrollTrack)
				put("widget/scroller", ScrollThumb)
				put("tooltip/background", TooltipPanel)
				put("tooltip/frame", TooltipFrame)
				mapOf(
					"server_list/join" to RowArrow.JOIN_SERVER,
					"server_list/move_up" to RowArrow.SERVER_UP,
					"server_list/move_down" to RowArrow.SERVER_DOWN,
					"transferable_list/select" to RowArrow.PACK_ON,
					"transferable_list/unselect" to RowArrow.PACK_OFF,
					"transferable_list/move_up" to RowArrow.PACK_UP,
					"transferable_list/move_down" to RowArrow.PACK_DOWN,
				).forEach { (path, arrow) ->
					put(path, Arrow(arrow, hovered = false))
					put("$path$HIGHLIGHTED", Arrow(arrow, hovered = true))
				}
				(1..PING_BARS).forEach { bars ->
					put("server_list/ping_$bars", Ping(bars, failed = false))
					put("server_list/pinging_$bars", Ping(bars, failed = false))
				}
				listOf("unreachable", "incompatible").forEach { put("server_list/$it", Ping(0, failed = true)) }
			}

		operator fun get(path: String): MenuSprite? = byPath[path]
	}
}
