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
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.platform.GameVersion

object ModRegistry {
	private val registered = mutableListOf<Mod>()

	val mods: List<Mod>
		get() = registered

	fun registerMods(version: GameVersion) {
		fun register(descriptor: ModDescriptor, create: () -> Mod) {
			if (version in descriptor.supportedVersions) registered.add(create())
		}

		register(ArmorHud, ::ArmorHud)
		register(ClickRateHud, ::ClickRateHud)
		register(FieldOfViewMod, ::FieldOfViewMod)
		register(FrameRateHud, ::FrameRateHud)
		register(CoordinatesHud, ::CoordinatesHud)
		register(ItemPhysicsMod, ::ItemPhysicsMod)
		register(InventoryHud, ::InventoryHud)
		register(KeystrokesHud, ::KeystrokesHud)
		register(MouseStrokesHud, ::MouseStrokesHud)
		register(LegacyAnimationsMod, ::LegacyAnimationsMod)
		register(OptimizationsMod, ::OptimizationsMod)
		register(LatencyHud, ::LatencyHud)
		register(PotionEffectsHud, ::PotionEffectsHud)
		register(ReachDistanceHud, ::ReachDistanceHud)
		register(ResourcePackHud, ::ResourcePackHud)
		register(NametagsMod, ::NametagsMod)
		register(CapesMod, ::CapesMod)
		register(ToggleMovementMod, ::ToggleMovementMod)
		register(BorderlessWindowMod, ::BorderlessWindowMod)
	}

	inline fun <reified T : Mod> findMods(): List<T> = mods.filterIsInstance<T>()

	fun restoreSettings() {
		for (mod in mods) {
			if (mod is ConfigurableMod) mod.settings.values = ModSettingsStore.load(mod)
		}
	}
}
