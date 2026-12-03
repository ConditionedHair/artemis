# Armour HUD

The 1.8.9 feature set follows [EvergreenHUD's ArmorHud](https://github.com/Polyfrost/EvergreenHUD/blob/oneconfig/src/main/kotlin/org/polyfrost/evergreenhud/client/hud/ArmorHud.kt), using Artemis settings, fonts, HUD positioning/scaling and renderer rather than OneConfig/Compose. Offhand, shields and crossbows are excluded.

Defaults: Custom style, horizontal, helmet → chestplate → leggings → boots → main hand, five-pixel spacing, normal order, vanilla item decorations and bow arrow totals enabled. Extra text and total-held-item counts are disabled. Empty equipped slots are omitted, not replaced by placeholders. The position editor supplies diamond examples only when there are no enabled equipped items.

Controls include individual slots, horizontal/vertical direction, reversed ordering, integer-rounded spacing (0–20), Custom/Vanilla style, vanilla decorations, bow arrow totals, total-held-item counts, extra information (none / remaining durability / ceil-rounded percentage / display name / inventory item count), four text positions, static text colour/chroma/opacity and configurable full/empty durability colours with opacity/chroma. Dynamic colour interpolates all RGBA channels for durability text only. Custom style uses Artemis's background controls; Vanilla uses the current resource pack's widgets texture without a separate background.

As in Evergreen, Vanilla keeps text outside its continuous strip. Left/Above select the leading side and Right/Below the trailing side: above/below a horizontal strip and left/right of a vertical strip. Labels remain centred on their slots, so long adjacent names can overlap. Disabling total-held-item counts does not hide a stack's ordinary vanilla count while decorations are enabled. Bow totals override that count, ahead of the held-item override. Disabling decorations hides overlays.

Inventory totals visit main inventory and armour once, including the selected stack once. Item identity is registry name plus metadata for subtype items, not tool damage or custom names/NBT. Counts are computed only when requested. Actual native access stays in platform adapters. `equippedArmor` preserves four nullable slots in boots-to-helmet order; legacy compact `armor` remains available.

## Settings reset

`ArmorDisplay` keeps its existing mod ID. Its constructor exposes schema-zero defaults until the registry loads settings. The settings setter replaces missing/old schema values with fresh settings and schema 1, resetting the armour module's enabled state, scale, position and appearance. Subsequent loads of schema 1 preserve edits. This is deliberate, not migration of the old durability settings. Other modules and the generic settings store are unchanged.

## Validation

144 JUnit tests, agent smoke and formatting pass on the default JDK, with tests and smoke rerun on Java 8. Tests cover all layout/style/text-position combinations, long-label bounds, slot filtering, order reversal, inventory/arrow totals, rounding, colours, lazy counting, preview lifecycle, adapter defaults and a real load/save/reload reset pipeline. Native game-member linkage and packaged-renderer fixtures pass. ItemElement retains its original explicit JVM constructor to avoid shaded-Kotlin default-constructor linkage problems.

A fresh regular OptiFine + Artemis launch rendered the armour settings and equipped armour in Custom and Vanilla horizontal styles. Native vertical layout, replacement resource packs, every count/text mode and every conditional control have not been interactively verified. The existing offline latency-HUD NPE recurred in `NetworkLatencyAccess.getClientPing`; this work does not fix it or the separately recorded intermittent startup deadlock.
