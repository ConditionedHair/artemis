package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.callback.Closed
import com.github.conditioner.artemis.ui.callback.Opened
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.component.impl.Button
import com.github.conditioner.artemis.ui.component.impl.Icon
import com.github.conditioner.artemis.ui.component.impl.Label
import com.github.conditioner.artemis.ui.component.impl.Paragraph
import com.github.conditioner.artemis.ui.component.impl.Scroll
import com.github.conditioner.artemis.ui.layout.Direction
import com.github.conditioner.artemis.ui.layout.Gap
import com.github.conditioner.artemis.ui.layout.StackLayout
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.ui.render.GlyphShape
import com.github.conditioner.artemis.ui.render.Glyphs
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.UiIcon
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme
import java.awt.Color

class ModSettingsScreen(
	private val mod: ConfigurableMod,
	skipAnimation: Boolean,
	private val onBack: (() -> Unit)? = null,
) : MenuScreen(skipAnimation) {
	private val preview = mod as? HudMod

	private val sections =
		buildList {
			if (mod is HudMod) add(SettingsGroup(BooleanSettingControl("Locked", mod.locked)))
			addAll(mod.settingsSections)
		}

	private val rows = mutableListOf<Animated>()

	init {
		on<Opened> { playRows() }
		on<Closed> { ModSettingsStore.save(mod) }
	}

	override fun closeMenu() = animateClose { onBack?.invoke() }

	override fun content(): List<Component<*>> =
		listOfNotNull(header(), divider(), settings(), preview?.let(::previewPane))

	private fun header() =
		Block(StackLayout()).configure {
			bounds = BoundingBox(width = PANEL_WIDTH, height = HEADER)
			children(
				BackButton(if (onBack != null) "Back" else "Close").configure {
					bounds = BoundingBox(14.0, 12.0, 58.0, 22.0)
					on<Clicked> { closeMenu() }
				},
				Block(StackLayout()).configure {
					bounds = BoundingBox(80.0, 12.0, 22.0, 22.0)
					style {
						backgroundColor = colorScheme.violet
						borderRadius = 6.0
					}
					children(Icon(UiIcon.forModule(mod.id)).configure { bounds = BoundingBox(4.0, 4.0, 14.0, 14.0) })
				},
				Label(mod.displayName).configure {
					bounds = BoundingBox(110.0, 11.0, TITLE_WIDTH)
					style { fontSize = 1.25 }
				},
				Label(mod.description.ifEmpty { "Module settings" }).configure {
					bounds = BoundingBox(110.0, 27.0, TITLE_WIDTH)
					style {
						fontSize = 0.7
						color = colorScheme.muted
					}
				},
				Button("Reset").configure {
					bounds = BoundingBox(PANEL_WIDTH - 14.0 - 52.0, 12.0, 52.0, 22.0)
					on<Clicked> { reset() }
				},
			)
		}

	private fun divider() =
		Block().configure {
			bounds = BoundingBox(y = HEADER, width = PANEL_WIDTH, height = Theme.STROKE)
			style { backgroundColor = colorScheme.border }
		}

	private fun settings() =
		Scroll().configure {
			val contentWidth = PANEL_WIDTH - 28.0 - 6.0 - if (preview != null) PREVIEW_WIDTH else 0.0
			bounds = BoundingBox(14.0, HEADER + 8.0, contentWidth, PANEL_HEIGHT - HEADER - 18.0)
			children(
				Block().configure {
					bounds.width = contentWidth
					layout {
						direction = Direction.VERTICAL
						gap = Gap(SEPARATION)
					}
					children(sections.map { section(it, contentWidth) })
				}
			)
		}

	private fun section(section: SettingsSection, width: Double) =
		section.createView(width).configure {
			val appear = Animated(1.0, MotionToken.ENTER)
			rows.add(appear)
			on<Updated> {
				opacity = appear.value
				offsetY = 3.0 * (1 - appear.value)
			}
		}

	private fun previewPane(hud: HudMod) =
		Block(StackLayout()).configure {
			bounds = BoundingBox(PANEL_WIDTH - PREVIEW_WIDTH, HEADER, PREVIEW_WIDTH, PANEL_HEIGHT - HEADER)
			val inside = PANEL_HEIGHT - HEADER - Theme.STROKE * 2
			children(
				Block().configure {
					bounds = BoundingBox(0.0, Theme.STROKE, PREVIEW_WIDTH - Theme.STROKE, inside)
					style {
						backgroundColor = colorScheme.ink
						borderRadius = Theme.PANEL_RADIUS
					}
				},
				Block().configure {
					bounds = BoundingBox(0.0, Theme.STROKE, 12.0, inside)
					style { backgroundColor = colorScheme.ink }
				},
				Block().configure {
					bounds = BoundingBox(width = Theme.STROKE, height = PANEL_HEIGHT - HEADER)
					style { backgroundColor = colorScheme.border }
				},
				Label("LIVE PREVIEW").configure {
					bounds = BoundingBox(10.0, 9.0)
					style {
						fontSize = 0.62
						color = colorScheme.muted
					}
				},
				HudPreview(hud).configure {
					bounds = BoundingBox(10.0, 22.0, PREVIEW_WIDTH - 20.0, PANEL_HEIGHT - HEADER - 22.0 - 40.0)
				},
				Paragraph("Drag it into place in the HUD editor. Changes save when you close.", 3).configure {
					bounds = BoundingBox(10.0, PANEL_HEIGHT - HEADER - 32.0, PREVIEW_WIDTH - 20.0)
					style { fontSize = 0.6 }
				},
			)
		}

	private fun reset() {
		mod.resetOptions()
		ModSettingsStore.save(mod)
		playRows()
	}

	private fun playRows() =
		rows.forEachIndexed { index, appear -> appear.play(0.0, 1.0, MotionToken.STANDARD, index * 30L) }

	private class BackButton(label: String) : Button(label) {
		override fun render(renderer: GuiRenderer) {
			super.render(renderer)
			Glyphs.draw(
				renderer,
				GlyphShape.BACK,
				left + 4.0 * worldScale,
				top + (measuredHeight - 10.0) / 2 * worldScale,
				10.0 * worldScale,
				colorScheme.text,
			)
		}

		override fun caption() = "   $text"
	}

	private class HudPreview(private val hud: HudMod) : Component<ComponentStyles>() {
		override fun render(renderer: GuiRenderer) {
			val radius = Theme.CARD_RADIUS * worldScale
			renderer.drawRoundedRectangle(left, top, right - left, bottom - top, radius, GRASS)
			renderer.drawRoundedRectangle(left, top, right - left, (bottom - top) * 0.42, radius, SKY)
			renderer.drawRectangle(left, top + (bottom - top) * 0.42 - radius, right - left, radius, SKY)
			val previous = hud.showPreview
			hud.showPreview = true
			try {
				ScreenController.withBaseRenderer { hud.withLayout(::drawHud) }
			} finally {
				hud.showPreview = previous
			}
		}

		private fun drawHud() {
			val width = hud.width
			val height = hud.height
			if (width <= 0.0 || height <= 0.0) return
			val fit = minOf((measuredWidth - 12.0) / width, (measuredHeight - 12.0) / height, 1.6) * worldScale
			val x = left + ((right - left) - width * fit) / 2
			val y = top + ((bottom - top) - height * fit) / 2
			hud.draw(Canvas(ScreenController.renderer, x, y, fit))
		}

		private companion object {
			val SKY = Color(0x7fa6e8)
			val GRASS = Color(0x5e7f3a)
		}
	}

	companion object {
		const val SEPARATION = 10.0
		private const val HEADER = 44.0
		private const val PREVIEW_WIDTH = 150.0
		private const val TITLE_WIDTH = PANEL_WIDTH - 110.0 - 80.0
	}
}
