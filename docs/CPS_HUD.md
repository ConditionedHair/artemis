# CPS HUD

The CPS HUD counts presses of the currently bound Attack and Use actions over a rolling one-second window. Keyboard rebindings and shared bindings work, while keyboard repeat, release events, and unrelated buttons do not count. It shares the keystrokes HUD's raw input tracking, so it also works when the keystrokes HUD is disabled. Rebinding or changing player/session clears the corresponding input history.

## Settings

- **Button**: Left (Attack), Right (Use), or Both (default).
- **CPS Button Divider**: text between the two counts, default ` | `. An empty divider is allowed.
- **Hide After**: seconds of inactivity before hiding the entire HUD, from 0 to 30. Zero keeps it visible. Only actions selected by Button keep it visible. Changing the timeout starts a fresh grace period.
- **Mode**: existing `CPS: value` and `value CPS` tag layouts remain available. New profiles default to Value only, which shows `0 | 0` without a tag.

Text refreshes every 100 ms and option changes apply on the next rendered frame. Visibility uses monotonic time, independently of the one-second count window, so timeouts longer than a second remain meaningful after the displayed count reaches zero. The editor always shows representative counts of 9 and 4, regardless of inactivity.

The existing `CPSDisplay` config identity, tag-layout `mode`, colours, position, scale, and rounded background settings are preserved. Added keys are `button`, `divider`, and `hideAfter`. Existing profiles retain their tag layout and gain Both as the default button selection. Select Value only for the Evergreen-style appearance. No OneConfig dependency is introduced.

Regression tests cover action bindings and repeat filtering, rolling-window expiry, last-press lifetime, formatting, refresh timing, selected-action inactivity, timeout changes, editor padding, saved-config adoption/round-trip, and construction from the relocated shipped JAR. Native in-game validation has not been performed for this change.
