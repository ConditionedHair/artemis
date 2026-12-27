# Inline settings implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** One `settings.…` declaration creates both the stored setting and its menu row.

**Architecture:** `Settings` keeps an ordered list of sections beside its values. A titled declaration builds the existing control and adds it to the current `SettingsGroup`, which owns version filtering and conditional visibility.

**Tech Stack:** Kotlin/JVM, Gradle.

**Spec:** `docs/superpowers/specs/2026-12-27-inline-settings-design.md`

## Global Constraints

- Keys, stored types and defaults do not change.
- Menu order, titles, ranges and conditions do not change. Empty headings disappear.
- No code comments, no unit tests in the repository, no commits.

## Review Focus

- A condition or title attached to the wrong setting: the menu dump compares key, title, range and visibility in several states.
- A changed default or stored type: the dump includes every key's stored default.
- A row shown on the wrong version: the dump runs for 1.8.9 and 1.21.10.

### Task 1: Baseline

- [x] Write `.cache/inline-settings/Dump.java`, which reflects over `ModRegistry.mods` and prints each mod's stored defaults and menu rows for one version.
- [x] Save the output for both versions as `before-<version>.txt`.

### Task 2: Settings API

**Files:** `mod/settings/Settings.kt`, `ui/settings/section/SettingsGroup.kt`, `ui/settings/section/SettingsSection.kt`, `ui/settings/control/*.kt`

**Produces:**

- `boolean`, `booleanAsInt`, `string`, `key`: `(key, default, title: String? = null, versions = GameVersion.supported, shownWhen: (() -> Boolean)? = null)`
- `double`, `int`: `(key, default)` or `(key, default, title, range, versions, shownWhen)`
- `choice`: `(key, default, title, versions, shownWhen)` for `Labeled` enums, plus overloads with `label`, `options` and `label`, or `labels: List<String>` after the title
- `colorStyle(prefix, color, title = null, alpha = 255, chroma = false, versions, shownWhen)`
- `show(ColorStyle, title, …)`, `show(Setting<Double>, title, range, …)`
- `group(heading: String? = null, section: SettingsSection = SettingsGroup())`, `hint(text, versions)`, `add(control, versions, shownWhen)`
- `sections: List<SettingsSection>`, without empty groups

### Task 3: Mods and screen

- [x] Reorder and title the declarations in all 18 mods, and delete their `settingsSections`.
- [x] Declare `locked` with a title in `HudMod`, and read `mod.settings.sections` in `ModSettingsScreen`.
- [x] Delete `ConfigurableMod.settingsSections` and `ConditionalSettingControl`.

### Task 4: Verify and document

- [x] Run `./gradlew formatKotlin build`. Expected: `BUILD SUCCESSFUL`.
- [x] Dump both versions again and diff with the baseline. Expected: only empty headings differ.
- [x] Update `docs/ARCHITECTURE.md` and `docs/UI.md`, then run `graphify update .`.
