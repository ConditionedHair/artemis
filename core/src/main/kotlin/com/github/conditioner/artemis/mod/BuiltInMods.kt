package com.github.conditioner.artemis.mod

import com.github.conditioner.artemis.mod.impl.armor.ArmorHud
import com.github.conditioner.artemis.mod.impl.borderless.BorderlessWindowMod
import com.github.conditioner.artemis.mod.impl.chat.ChatOptimizationsMod
import com.github.conditioner.artemis.mod.impl.clickrate.ClickRateHud
import com.github.conditioner.artemis.mod.impl.coordinates.CoordinatesHud
import com.github.conditioner.artemis.mod.impl.fieldofview.FieldOfViewMod
import com.github.conditioner.artemis.mod.impl.framerate.FrameRateHud
import com.github.conditioner.artemis.mod.impl.inventory.InventoryHud
import com.github.conditioner.artemis.mod.impl.itemphysics.ItemPhysicsMod
import com.github.conditioner.artemis.mod.impl.keystrokes.KeystrokesHud
import com.github.conditioner.artemis.mod.impl.latency.LatencyHud
import com.github.conditioner.artemis.mod.impl.legacyanimations.LegacyAnimationsMod
import com.github.conditioner.artemis.mod.impl.mousestrokes.MouseStrokesHud
import com.github.conditioner.artemis.mod.impl.movement.ToggleMovementMod
import com.github.conditioner.artemis.mod.impl.nametag.NametagsMod
import com.github.conditioner.artemis.mod.impl.potions.PotionEffectsHud
import com.github.conditioner.artemis.mod.impl.reach.ReachDistanceHud
import com.github.conditioner.artemis.mod.impl.resourcepack.ResourcePackHud

/** One shared catalogue in historical display order. Mod descriptors own version eligibility. */
object BuiltInMods {
	val factories: List<ModFactory> = listOf(
		ModFactory(ArmorHud, ::ArmorHud),
		ModFactory(ClickRateHud, ::ClickRateHud),
		ModFactory(FieldOfViewMod, ::FieldOfViewMod),
		ModFactory(FrameRateHud, ::FrameRateHud),
		ModFactory(CoordinatesHud, ::CoordinatesHud),
		ModFactory(ItemPhysicsMod, ::ItemPhysicsMod),
		ModFactory(InventoryHud, ::InventoryHud),
		ModFactory(KeystrokesHud, ::KeystrokesHud),
		ModFactory(MouseStrokesHud, ::MouseStrokesHud),
		ModFactory(LegacyAnimationsMod, ::LegacyAnimationsMod),
		ModFactory(ChatOptimizationsMod, ::ChatOptimizationsMod),
		ModFactory(LatencyHud, ::LatencyHud),
		ModFactory(PotionEffectsHud, ::PotionEffectsHud),
		ModFactory(ReachDistanceHud, ::ReachDistanceHud),
		ModFactory(ResourcePackHud, ::ResourcePackHud),
		ModFactory(NametagsMod, ::NametagsMod),
		ModFactory(ToggleMovementMod, ::ToggleMovementMod),
		ModFactory(BorderlessWindowMod, ::BorderlessWindowMod),
	)
}
