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
import com.github.conditioner.artemis.mod.settings.ModSettingsStore

/** Startup-thread registry. Queries return snapshots in registration order. */
object ModRegistry {
	private val mods = mutableListOf<Mod>()

	/** Registers supported mods in display order without constructing unsupported ones. */
	fun registerMods(version: String) {
		fun register(descriptor: ModDescriptor, create: () -> Mod) {
			if (version in descriptor.supportedVersions) mods.add(create())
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
		register(ChatOptimizationsMod, ::ChatOptimizationsMod)
		register(LatencyHud, ::LatencyHud)
		register(PotionEffectsHud, ::PotionEffectsHud)
		register(ReachDistanceHud, ::ReachDistanceHud)
		register(ResourcePackHud, ::ResourcePackHud)
		register(NametagsMod, ::NametagsMod)
		register(ToggleMovementMod, ::ToggleMovementMod)
		register(BorderlessWindowMod, ::BorderlessWindowMod)
	}

	@JvmStatic
	fun <T : Mod> findMods(type: Class<T>): List<T> =
		mods.filter { type.isInstance(it) }.map { type.cast(it) }

	fun restoreSettings() {
		for (mod in mods) {
			if (mod is ConfigurableMod) mod.settings = ModSettingsStore.loadSettings(mod)
		}
	}
}
