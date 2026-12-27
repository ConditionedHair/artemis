# Launcher

`launcher` is a desktop launcher for this checkout. It is for personal use: it starts the game through Gradle, so it needs the repository and a JDK 21+.

```bash
./gradlew :launcher:run
```

It opens a Chrome, Edge, Chromium or Brave window with its own profile, or your default browser if none is installed. It needs WebGL 2. The launcher exits a few seconds after its window closes, but never while a game it started is still running.

## How it works

| Package | Owns |
| --- | --- |
| `launcher` | `main`, `LauncherState` (one snapshot, pushed to the page on every change), preferences, paths and `GameInstallation` |
| `launcher.account` | DevLogin processes, the saved login and skins |
| `launcher.game` | Running `runClient` and turning its output into progress |
| `launcher.mods` | The mod list and switches |
| `launcher.web` | The local server and the browser window |

The page is in `launcher/src/main/resources/web`: `scene.js` is the WebGL scene, `view.js` renders the template in `index.html`, and `launcher.js` connects both to the server. `icons.js` holds outlines from `design/icons/module`, keyed by mod id. A mod without one gets a grid icon.

### Server

The server listens only on `127.0.0.1`, on a random port, under a random path that changes each run. It rejects any other `Host` header. The page never receives a token.

### Sign-in

DevLogin exits its JVM when a login fails, so it always runs in a process of its own with `SignInReceipt` as its launch target, which does nothing. `DevLoginProcess` reads the code and the reason for a failure from its output. That output is never logged.

A new sign-in uses the empty folder `.cache/launcher/sign-in`. Only a successful login is moved into `~/.devlogin/accounts.json`, so cancelling keeps the login you had. The launcher uses DevLogin's `default` profile, which `runClient` shares. Signing out removes that profile only.

DevLogin stores tokens unencrypted and signs in with its author's Microsoft app. Before giving the launcher to anyone else, replace both: register an app approved for Minecraft and keep tokens in the system keychain.

### Play

Play first checks the saved login, then runs `:versions:<version>:runClient -PclientLogin=microsoft`. `LaunchProgress` advances on each Gradle task, on the game's `Setting user` line and on its first texture atlas or sound engine line. Those log lines are the contract with the game: if a version stops printing them, the launcher stays below 100%.

Output goes to `.cache/launcher/launch-<version>.log` without the session token line.

### Mods

Switches change only `enabled` in `Artemis/settings/<id>.config` for the chosen version. They are locked while a game started by the launcher is running. The launcher cannot see a game started another way, and that game may overwrite a switch when it saves.

## Testing without a game

These system properties apply to `LauncherKt`, not to the Gradle task:

| Property | Effect |
| --- | --- |
| `artemis.root` | Use another folder in place of the repository, including its `gradlew` |
| `devlogin.storage` | Use another login folder |
| `artemis.launcher.window=none` | Print the address instead of opening a window |
