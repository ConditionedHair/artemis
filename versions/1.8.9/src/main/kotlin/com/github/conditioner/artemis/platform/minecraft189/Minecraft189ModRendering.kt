package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.mod.Mod
import com.github.conditioner.artemis.mod.impl.reach.ReachDistanceHud
import com.github.conditioner.artemis.mod.impl.reach.AttackDistanceTransformer
import com.github.conditioner.artemis.mod.impl.nametag.NametagsMod
import com.github.conditioner.artemis.platform.minecraft189.transform.NametagRenderTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.NametagLivingTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.NametagInventoryTransformer
import com.github.conditioner.artemis.mod.impl.chat.ChatOptimizationsMod
import com.github.conditioner.artemis.mod.impl.chat.ChatRendererTransformer
import com.github.conditioner.artemis.mod.impl.fieldofview.FieldOfViewMod
import com.github.conditioner.artemis.mod.impl.fieldofview.FieldOfViewTransformer
import com.github.conditioner.artemis.mod.impl.itemphysics.DroppedItemTransformer
import com.github.conditioner.artemis.mod.impl.itemphysics.ItemPhysicsMod
import com.github.conditioner.artemis.mod.impl.legacyanimations.ArmorAnimationTransformer
import com.github.conditioner.artemis.mod.impl.legacyanimations.HandAnimationTransformer
import com.github.conditioner.artemis.mod.impl.legacyanimations.HudAnimationTransformer
import com.github.conditioner.artemis.mod.impl.legacyanimations.LegacyAnimationsMod

/** Version-specific hooks adapt vanilla rendering to shared mod policy and render interfaces. */
internal fun minecraft189ModTransformers(mod: Mod): List<ClassTransformer> = when (mod) {
	is ReachDistanceHud -> listOf(AttackDistanceTransformer())
	is NametagsMod -> listOf(NametagRenderTransformer(), NametagLivingTransformer(), NametagInventoryTransformer())
	is FieldOfViewMod -> listOf(FieldOfViewTransformer())
	is ItemPhysicsMod -> listOf(DroppedItemTransformer())
	is LegacyAnimationsMod -> listOf(HandAnimationTransformer(), ArmorAnimationTransformer(), HudAnimationTransformer())
	is ChatOptimizationsMod -> listOf(ChatRendererTransformer())
	else -> emptyList()
}
