# Inventory HUD

The built-in **Inventory** mod (`InventoryDisplay`) is disabled by default. Enable it in the mod catalog and position or resize it in the Right Shift HUD editor. Settings are saved using the normal Artemis settings store.

## Sources

- **Player** displays the three storage rows (inventory slots 9–35), not the hotbar or equipped armour. Empty slots retain their positions.
- **Ender Chest** displays the last observed Ender Chest contents in the current session. Open an Ender Chest to populate it. The client cannot discover contents that the server has not sent. Tracking operates even while this HUD is disabled or Player is selected.
- Ender Chest snapshots are cleared when the world/player session changes, including disconnects. They are not saved to disk or shared between servers. An unobserved chest appears as an empty grid.
- On 1.8.9, detection correlates an interaction with a real Ender Chest block and the expected 27-slot GUI. A normal chest renamed “Ender Chest” does not qualify by name alone. Command/plugin-only Ender Chest menus are intentionally not tracked, and plugins that replace or rename the normal GUI may not be recognised.
- On 1.21.10, the open-screen packet keeps the title's translation key, so detection requires a 27-slot chest screen titled `container.enderchest`. Renamed chests send their custom name and do not qualify. A plugin menu that deliberately reuses the vanilla key is tracked.

## Appearance

- **Custom** uses the normal background colour, opacity and chroma controls.
- **Vanilla** uses the current resource pack's chest GUI texture, cropped to three rows with no lower player-inventory section.
- **Show Title** switches the title and adjusts the HUD height without changing its scale.
- **Slot Bounds** adds individual backgrounds in Custom style, with colour, opacity, chroma and corner-radius controls.
- **Item Decorations** enables vanilla stack counts and durability bars.
- **Title Color** has colour, opacity and chroma controls. Position and scale use the shared HUD editor.

Inventory items remain behind the module catalog and settings panels. Each Artemis screen starts an independent depth layer, so raised vanilla item geometry cannot occlude foreground screens.

The editor supplies detached example stacks only when the selected inventory has no items. They never enter the player's inventory or the Ender Chest cache, and never appear during normal gameplay.

## Implementation

`mod.impl.inventory` owns the HUD and pure grid geometry. The platform boundary exposes nullable storage slots and session-scoped Ender Chest snapshots. Minecraft-specific observation stays under `platform.minecraft189` and `platform.minecraft12110`, not in the feature. `ContainerBackgroundElement` draws the native resource-pack texture through the existing renderer seam.

The presentation is inspired by [EvergreenHUD's InventoryHud](https://github.com/Polyfrost/EvergreenHUD/blob/oneconfig/src/main/kotlin/org/polyfrost/evergreenhud/client/hud/InventoryHud.kt), reimplemented for Artemis's HUD, settings and rendering architecture without adding OneConfig or Compose. Shulker previews are not applicable to Minecraft 1.8.9.
