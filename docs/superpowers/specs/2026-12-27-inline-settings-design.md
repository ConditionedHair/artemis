# Inline settings design

## Intent

Every mod names each setting twice: once in `settings.…` and again in `settingsSections`. One declaration should create both the stored setting and its menu row, with as little machinery as possible.

## Design

- The `settings.…` functions take an optional title after the default. A titled setting gets a row, an untitled one is only stored.
- Declaration order is menu order.
- `double` and `int` take a range after the title. `key` stores a key binding.
- A trailing lambda says when the row is shown. It replaces `ConditionalSettingControl`.
- `versions =` limits a row to some game versions.
- `settings.group("Heading")` starts a new group. The heading is optional. A group with no rows on the current version is left out, heading included.
- `settings.hint("…")` adds a line of text.
- `settings.show(…)` places an inherited setting, such as the HUD background.
- `settings.add(…)` takes custom UI, such as the keystroke row editor. A whole custom section, such as the waypoint list, goes in `settings.group("Heading", section)`.

```kotlin
val style = settings.choice("style", Style.CUSTOM, "Style")
val slotRadius = settings.double("slotRadius", 0.0, "Slot Bounds Radius", 0.0..8.0) { slotBounds.value }
```

`settingsSections` overrides and `ConditionalSettingControl` are removed.

## Constraints

- Keys, stored types and defaults do not change, so saved settings still load.
- Menu order, titles, ranges and conditions do not change. Empty headings disappear, and the FPS hints use the same small muted style as other hints.
- All 18 mods are converted in one pass.

## Approaches

- **Titles in the declaration (chosen):** the shortest form that keeps keys explicit.
- **Chained controls**, `settings.double(…).slider(…)`: separates storage from UI, but is wordier and keeps two steps.
- **Groups as parents with `configure { }`**, like the UI engine: consistent with components, but conditions take three lines. Considered and turned down.
- **Property delegates**: renaming a property would lose saved values.

## Left to the builder

How rows are stored inside `Settings`, and the exact overloads for `choice`.
