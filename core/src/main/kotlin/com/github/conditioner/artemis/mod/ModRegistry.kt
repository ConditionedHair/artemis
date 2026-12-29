package com.github.conditioner.artemis.mod

import com.github.conditioner.artemis.mod.impl.armor.ArmorHud
import com.github.conditioner.artemis.mod.impl.borderless.BorderlessWindowMod
import com.github.conditioner.artemis.mod.impl.optimizations.OptimizationsMod
import com.github.conditioner.artemis.mod.impl.capes.CapesMod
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
import com.github.conditioner.artemis.mod.impl.skinlayers.SkinLayersMod
import com.github.conditioner.artemis.mod.impl.waypoints.WaypointsMod
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.platform.GameVersion

object ModRegistry {
	private class Registration(val descriptor: ModDescriptor, val create: () -> Mod)

	private val catalogue =
		listOf(
			Registration(ArmorHud, ::ArmorHud),
			Registration(ClickRateHud, ::ClickRateHud),
			Registration(FieldOfViewMod, ::FieldOfViewMod),
			Registration(FrameRateHud, ::FrameRateHud),
			Registration(CoordinatesHud, ::CoordinatesHud),
			Registration(ItemPhysicsMod, ::ItemPhysicsMod),
			Registration(InventoryHud, ::InventoryHud),
			Registration(KeystrokesHud, ::KeystrokesHud),
			Registration(MouseStrokesHud, ::MouseStrokesHud),
			Registration(LegacyAnimationsMod, ::LegacyAnimationsMod),
			Registration(OptimizationsMod, ::OptimizationsMod),
			Registration(LatencyHud, ::LatencyHud),
			Registration(PotionEffectsHud, ::PotionEffectsHud),
			Registration(ReachDistanceHud, ::ReachDistanceHud),
			Registration(ResourcePackHud, ::ResourcePackHud),
			Registration(NametagsMod, ::NametagsMod),
			Registration(CapesMod, ::CapesMod),
			Registration(SkinLayersMod, ::SkinLayersMod),
			Registration(WaypointsMod, ::WaypointsMod),
			Registration(ToggleMovementMod, ::ToggleMovementMod),
			Registration(BorderlessWindowMod, ::BorderlessWindowMod),
		)

	private val registered = mutableListOf<Mod>()

	val descriptors: List<ModDescriptor>
		get() = catalogue.map { it.descriptor }

	val mods: List<Mod>
		get() = registered

	fun registerMods(version: GameVersion) {
		catalogue.filter { version in it.descriptor.supportedVersions }.mapTo(registered) { it.create() }
	}

	inline fun <reified T : Mod> findMods(): List<T> = mods.filterIsInstance<T>()

	fun restoreSettings() {
		for (mod in mods) {
			if (mod is ConfigurableMod) mod.settings.values = ModSettingsStore.load(mod)
		}
	}
}
