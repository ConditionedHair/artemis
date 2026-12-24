package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.callsTo
import com.github.conditioner.artemis.injection.redirect
import org.objectweb.asm.tree.*

internal const val RENDER_WIDGET_DESC = "(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"
internal const val RENDER_CONTENT_DESC = "(Lnet/minecraft/client/gui/GuiGraphics;IIZF)V"
internal const val MOUSE_CLICKED_DESC = "(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z"
internal const val GUI_GRAPHICS = "net/minecraft/client/gui/GuiGraphics"
internal const val SPRITE_DESC =
	"(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/ResourceLocation;IIII)V"
internal const val SELECTION_ENTRY = "net/minecraft/client/gui/components/AbstractSelectionList\$Entry"
internal const val ANY = "Ljava/lang/Object;"
internal const val SPRITE_CALLBACK_DESC = "($ANY$ANY${ANY}IIII)V"

internal fun MethodNode.redirectSprites(expected: Int, replacement: MethodInsnNode) =
	redirect(callsTo(hookSymbols, GUI_GRAPHICS, "blitSprite", SPRITE_DESC, expected), replacement)
