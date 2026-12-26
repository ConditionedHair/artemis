package com.github.conditioner.artemis.ui.theme


object ThemeManager {
	var currentTheme = Theme()
}

val colorScheme: ColorScheme
	get() = ThemeManager.currentTheme.colorScheme
