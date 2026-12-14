# Resource Pack HUD

The **Resource Pack** module (`ResourcePackDisplay`) shows a 32×32 pack icon, title and word-wrapped description, with four-pixel padding and a four-pixel icon/text gap. It uses Artemis's native Minecraft font, uniform HUD scaling, editor positioning, rounded background and colour/alpha/chroma controls. New installations leave it disabled, like other built-ins.

The behaviour and card proportions are inspired by [EvergreenHUD's ResourcePackHud](https://github.com/Polyfrost/EvergreenHUD/blob/oneconfig/src/main/kotlin/org/polyfrost/evergreenhud/client/hud/ResourcePackHud.kt). This is a native implementation rather than importing its OneConfig/Compose code or dependencies.

- **Ignore Overlay** defaults to enabled: show the lowest-priority selected pack containing textures. Disable it to show the highest-priority texture pack.
- Packs containing only sounds, language files or other non-texture resources are skipped. This switch selects the base pack rather than attempting to classify the visual contents of an overlay.
- With no eligible pack, show **Default**, “The classic Minecraft experience.” and Minecraft's full-colour vanilla landscape icon (`/pack.png`). Missing custom-pack icons use Minecraft's grey unknown-pack icon.
- Descriptions wrap at 140 GUI pixels, respect explicit line breaks and split long words. Long titles expand the card.
- The editor shows a stable Default preview with the same full-colour vanilla icon, without changing the live selection.
- Text and background colours, alpha and chroma are configurable. Set background alpha to zero for no background. Icon corners remain square.

The Minecraft 1.8.9 platform owns resource inspection and icon lifetime. It includes native server packs at highest priority, polls files once per second, and observes selection or Ignore Overlay changes on the next active tick. ZIP inspection is cached by path, timestamp and size. Directory textures are rescanned to detect nested changes. Icons use fixed-name texture replacement rather than allocating a new retained texture for every pack switch. Shared HUD layout does not read pack files or allocate GPU textures.

Metadata for local packs comes from Minecraft's repository, so refresh resources after editing pack metadata on disk. Server-pack file access relies on vanilla `AbstractResourcePack` having one `File` field.

## Validation

Change resource packs in-game and check the live name, description and icon after the reload. Include a long description and a pack without its own icon, then confirm the HUD editor preview stays separate from the live display.
