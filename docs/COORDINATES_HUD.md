# Coordinates HUD

The Coordinates HUD offers position-display controls inspired by [EvergreenHUD's PositionHud](https://github.com/Polyfrost/EvergreenHUD/blob/oneconfig/src/main/kotlin/org/polyfrost/evergreenhud/client/hud/PositionHud.kt). This is an Artemis-native implementation using its existing settings, text renderer and HUD editor, without OneConfig or Compose.

## Controls

- **Layout**: Vertical (default) or Horizontal, with comma-separated fields.
- **Dimension**: Current (default), Overworld or Nether. Nether-to-Overworld multiplies X/Z by eight, and Overworld-to-Nether divides them by eight. Y is unchanged. The End and other dimensions are not converted. This changes displayed coordinates only, not the player's position.
- **Decimal Places**: zero (default) through three, with locale-independent decimal points. Zero decimals retains the GPS HUD's nearest-integer rounding, including negative half values rounding towards positive infinity, rather than flooring to block coordinates.
- **Show Axis Labels** and independent **Show X/Y/Z/Yaw/Pitch** switches. XYZ defaults on, angles off. Yaw wraps to `[-180, 180)`, and pitch uses the camera's angle in degrees.
- **Show Direction**: signed X/Z facing indicators, such as `X: 129  (+)`. Exact cardinal directions omit the perpendicular axis's sign. **Align Direction (Vertical)** places indicators in a shared column. It has no effect in Horizontal layout.
- **Per-Axis Label Colors**: optional independent X/Y/Z/Yaw/Pitch label colours, opacity and chroma. The Coordinates value style controls numbers, separators and direction indicators. With this off, the Coordinates Label style controls all labels.

## Behaviour and compatibility

Coordinates use the player's position, while orientation uses the render-view entity, falling back to the player. Sampling occurs each game tick. An unavailable player/world clears the previous sample instead of displaying coordinates from a disconnected session. The editor uses a separate representative sample, so previewing does not overwrite live position data. Hiding all five fields hides the HUD content/background and yields zero content bounds, while editor actions remain available.

The display name and configuration ID are now `Coordinates`, replacing `GPS` / `GPSDisplay`. There is no automatic ID alias or profile migration. To retain a previous profile, close the client and rename `Artemis/settings/GPSDisplay.config` to `Artemis/settings/Coordinates.config` (back up any existing destination first). Its position/scale/enabled state, background styling and `tagColor/Alpha/Chroma` and `gpsColor/Alpha/Chroma` settings remain compatible. The internal `gps` style keys are retained for saved-value compatibility, not as a module-ID alias. New settings use camelCase. Renamed profiles default to their original vertical, integer XYZ presentation. Zero-decimal values retain the previous 32-bit integer display limits.

The adaptation covers the position-specific controls plus decimal precision. Evergreen's shared GenericNumberHud prefix/suffix, brackets and other shared number-format controls are not introduced.

## Verification

Ten new tests cover manually renamed profile loading, styles, dimension conversion, exact facing signs, yaw wrapping, independent fields, empty content, locale-independent precision, large values, preview/live separation, unavailable-player reset, horizontal bounds, aligned columns and per-axis colours. The full Java 8 build passes 391 JUnit tests, agent smoke startup and Kotlin formatting. Evidence: `.cache/gps-hud/build-final.log`. No native Minecraft/UI or OpenGL session was run for this change.
