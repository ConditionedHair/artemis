# Old Animations

Brings back how items, blocking and the camera looked in Minecraft 1.7, on 1.8.9 only. Independent
implementation. Lunar Client's `onesevenvisuals` was read as a reference for which visuals to cover,
and no source is copied from it. Poses and glint follow 1.7.10's own render order.

Open Right Shift, choose Mods, then enable **Old Animations**. The mod is off by default.

## Controls

- **Block Hitting / Eating:** the arm swings while you block, eat, drink or draw a bow.
- **First Person Items**, **Third Person Items:** sprite items sit in the hand as in 1.7. Turn First
  Person Items off if a resource pack has its own item positions.
- **Enchantment Glint:** the 1.7 colour, size and movement, at any texture resolution. 3D models and
  armour keep vanilla's.
- **Health Flashing:** lost hearts no longer reappear while the bar flashes.
- **Hurt Camera Shake:** the shake is strongest at the hit instead of building up. This follows Lunar
  Client's tuning.
- **Red Armor on Damage:** armour turns red with its wearer. Off by default.
- **Use Items While Digging:** right-clicking stops the block break and uses the item. Off by default,
  because it changes what the client sends to the server. Everything else is visual.
- **Smooth Sneaking**, **Sneak Speed:** the camera glides between heights. The aim uses vanilla's
  height, so the crosshair can be up to 0.08 blocks off during the glide.
- **Old Items:** choose which items First Person Items and Block Hitting apply to. Carpets, which
  include snow layers, are off by default because 1.7 held them below the edge of the screen.

## Implementation

- `ClassicItemPose` holds the 1.7.10 transforms. The item is then drawn with the `NONE` camera
  transform, so its model's own 1.8 display settings never apply. Nothing is corrected by eye.
- `LayerHeldItemInjector` moves the hand by the sneaking model's 0.2 blocks before the arm is applied,
  and undoes vanilla's 0.203125 after it, so items stay in the hand.
- `ModelBipedInjector` removes the 30 degree inward turn 1.8 added to the blocking arm. The 1.7
  blocking pose needs a straight arm.
- `Minecraft189ItemGlint` maps the sprite's atlas coordinates back to 0 to 1 in the texture matrix.
  1.7 drew two layers in the hand. In a slot only its first layer showed, because that layer cleared
  the alpha the second one was multiplied by. The slot glint leaves alpha alone, for HUD Caching.
- `SneakCamera` moves the whole 0.08 blocks down in one tick and 60% of the rest up each tick, as 1.7 did.
- The swing restarts on the client tick, not when the HUD draws, so it also works with F1.
- A cast rod is shown as a stick in third person, as in 1.7. Armour stands are left alone.

## Verification

Checked on 2026-12-29 on macOS arm64 in single player, with simulated input and the mod on and off.
Evidence is in `.cache/legacy-animations/`.

- **First person:** sword, bow, drawn bow, rod, golden apple, potion, diamond and carpet, a swing,
  blocking, four points of a block hit, and a swing while eating.
- **Third person:** sword, bow, rod and golden apple from three sides on other players, sneaking and
  blocking, and your own blocking, block hit, drawn bow and cast rod.
- **Glint:** in the hand, dropped and in the inventory. **Hearts:** a hit with and without the setting.
- **Measured:** the sneaking camera, the hurt shake, block hitting with the HUD hidden and with the mod
  off, and Use Items While Digging on and off.

**Not checked:** a side-by-side with a real 1.7.10 client, servers and anti-cheats, resource packs,
drinking, mobs holding items, Red Armor on Damage, the separate item switches, Sneak Speed other than
1, HUD Caching with the slot glint, Windows and Linux.
