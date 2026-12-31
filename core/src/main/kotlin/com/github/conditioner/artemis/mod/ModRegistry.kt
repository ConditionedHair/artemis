package com.github.conditioner.artemis.mod

import com.github.conditioner.artemis.mod.impl.armor.ArmorHud
import com.github.conditioner.artemis.mod.impl.chat.ChatMod
import com.github.conditioner.artemis.mod.impl.coordinates.CoordinatesHud
import com.github.conditioner.artemis.mod.impl.cps.CpsHud
import com.github.conditioner.artemis.mod.impl.fovmodifier.FovModifierMod
import com.github.conditioner.artemis.mod.impl.fps.FpsHud
import com.github.conditioner.artemis.mod.impl.freelook.FreelookMod
import com.github.conditioner.artemis.mod.impl.inventory.InventoryHud
import com.github.conditioner.artemis.mod.impl.itemphysics.ItemPhysicsMod
import com.github.conditioner.artemis.mod.impl.keystrokes.KeystrokesHud
import com.github.conditioner.artemis.mod.impl.mousestrokes.MouseStrokesHud
import com.github.conditioner.artemis.mod.impl.nametags.NametagsMod
import com.github.conditioner.artemis.mod.impl.oldanimations.OldAnimationsMod
import com.github.conditioner.artemis.mod.impl.ping.PingHud
import com.github.conditioner.artemis.mod.impl.potions.PotionsHud
import com.github.conditioner.artemis.mod.impl.reach.ReachHud
import com.github.conditioner.artemis.mod.impl.resourcepack.ResourcePackHud
import com.github.conditioner.artemis.mod.impl.shulkerpreview.ShulkerPreviewMod
import com.github.conditioner.artemis.mod.impl.skinlayers.SkinLayersMod
import com.github.conditioner.artemis.mod.impl.togglesprintsneak.ToggleSprintSneakMod
import com.github.conditioner.artemis.mod.impl.volumetricclouds.VolumetricCloudsMod
import com.github.conditioner.artemis.mod.impl.waveycapes.WaveyCapesMod
import com.github.conditioner.artemis.mod.impl.waypoints.WaypointsMod
import com.github.conditioner.artemis.mod.impl.windowedfullscreen.WindowedFullscreenMod
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.platform.GameVersion

object ModRegistry {
	private class Registration(val descriptor: ModDescriptor, val create: () -> Mod)

	private val catalogue =
		listOf(
			Registration(ArmorHud, ::ArmorHud),
			Registration(CpsHud, ::CpsHud),
			Registration(FovModifierMod, ::FovModifierMod),
			Registration(FpsHud, ::FpsHud),
			Registration(CoordinatesHud, ::CoordinatesHud),
			Registration(ItemPhysicsMod, ::ItemPhysicsMod),
			Registration(InventoryHud, ::InventoryHud),
			Registration(KeystrokesHud, ::KeystrokesHud),
			Registration(MouseStrokesHud, ::MouseStrokesHud),
			Registration(OldAnimationsMod, ::OldAnimationsMod),
			Registration(ChatMod, ::ChatMod),
			Registration(PingHud, ::PingHud),
			Registration(PotionsHud, ::PotionsHud),
			Registration(ReachHud, ::ReachHud),
			Registration(ResourcePackHud, ::ResourcePackHud),
			Registration(NametagsMod, ::NametagsMod),
			Registration(ShulkerPreviewMod, ::ShulkerPreviewMod),
			Registration(SkinLayersMod, ::SkinLayersMod),
			Registration(VolumetricCloudsMod, ::VolumetricCloudsMod),
			Registration(WaveyCapesMod, ::WaveyCapesMod),
			Registration(WaypointsMod, ::WaypointsMod),
			Registration(ToggleSprintSneakMod, ::ToggleSprintSneakMod),
			Registration(FreelookMod, ::FreelookMod),
			Registration(WindowedFullscreenMod, ::WindowedFullscreenMod),
		)

	private val registered = mutableListOf<Mod>()

	val mods: List<Mod>
		get() = registered

	fun registerMods(version: GameVersion) {
		catalogue
			.filter { version in it.descriptor.supportedVersions }
			.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.descriptor.displayName })
			.mapTo(registered) { it.create() }
	}

	inline fun <reified T : Mod> findMods(): List<T> = mods.filterIsInstance<T>()

	fun restoreSettings() {
		for (mod in mods) {
			if (mod is ConfigurableMod) mod.settings.values = ModSettingsStore.load(mod)
		}
	}
}
