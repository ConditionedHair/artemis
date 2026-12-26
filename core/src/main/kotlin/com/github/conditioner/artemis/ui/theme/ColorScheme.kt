package com.github.conditioner.artemis.ui.theme

import java.awt.Color

open class ColorScheme {
	open val ink = Color(0x0e0e12)
	open val surface = Color(0x15151b)
	open val raised = Color(0x1c1c24)
	open val line = Color(0x2a2a34)
	open val text = Color(0xedebf5)
	open val muted = Color(0x9a97a8)
	open val moonlight = Color(0xb9a8ff)
	open val violet = Color(0x7b61ff)
	open val moon = Color(0xff7ac6)

	open val background = Color(0x121217)
	open val control
		get() = raised

	open val hover = Color(0x24232e)
	open val border
		get() = line

	open val accent
		get() = moonlight

	open val accentHover = Color(0xd6ccff)
	open val accentInk = Color(0x17132b)
	open val selected = Color(0x1e1c2b)
	open val cardOn = Color(0x1a1826)
	open val cardOnBorder = Color(0x463e72)
	open val disabled = Color(0x34333f)
	open val guide = Color(0xff8ad8)
	open val overlay = Color(8, 8, 12, 150)
}
