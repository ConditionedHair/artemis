# Java agent and Mixin

`./gradlew agentJar` builds `build/libs/Artemis.jar`, the only artifact to install. The agent is the only way Artemis starts. Pass `-javaagent:/path/Artemis.jar=1.8.9` or `=1.21.10`. On 1.8.9 list it before Pylon's agent.

## Setups

| Setup | Hook applied by |
| --- | --- |
| Vanilla 1.8.9 and 1.21.10 | `MixinTransformer` |
| OptiFine 1.8.9, started by its own LaunchWrapper tweaker | `MixinTransformer`, after OptiFine has changed the class |
| Fabric 1.21.10 | Fabric's Mixin. The agent only sets `fabric.addMods` |

## Mixins

Each version has one Java mixin per game class in `platform/<version>/mixin/`, listed in `artemis.mixins.json`. Mixin does not support Kotlin classes, so a mixin only passes values to the Kotlin adapters.

- Name handlers `artemis$<purpose>`. `verifyMixins` looks for that prefix.
- Prefer `@Inject`, `@ModifyArg` and `@ModifyConstant`. Use `@Redirect` only when nothing else fits, because two mods cannot redirect the same call. Do not use `@Overwrite`.
- Do not use `@ModifyArgs`. It generates classes that the vanilla setup cannot load.
- `defaultRequire` is 1, so a handler that finds no target stops the game. Set `require` when a handler must match several places.
- The 1.21.10 client has no local variable table, so boolean locals look like integers to `@ModifyVariable`.
- Check OptiFine's version of a 1.8.9 class before choosing an injection point.

`./gradlew verifyMixins` loads every target class in each setup without opening the game, and fails if a mixin does not apply. It uses `.cache/OptiFine_1.8.9_HD_U_M5.jar`, or the file named by `-PoptifineJar=`, and skips OptiFine when there is none. The code is in `agent/src/audit` and is not packaged.

## Rules

- The outer JAR holds only the bootstrap classes. The Mixin service must stay in the nested `mixin.jar`, or Fabric's Mixin would discover it.
- `coreJar` packs `core` with the parts of the Kotlin library that are used. R8 removes the rest without renaming or optimizing anything, and keeps every Artemis class whole. It cannot see the version JARs, so `traceKotlin` first lists the Kotlin members they use. Kotlin found only by reflection would be removed, so avoid it or add a keep rule.
- Keep byte-by-byte work out of `premain`. Java 8 runs agents before its compiler starts, so a SHA-256 of the nested JARs took over ten seconds. `BundledJars` uses zip checksums, which Java computes natively.
- `mixin.jar` must declare its ASM version in the manifest. Mixin reads it from there and otherwise rejects Java 21 classes.
- The JVM ignores exceptions from agent transformers, so `MixinTransformer` prints the failure and halts.
- The bytecode provider reads classes from disk, so Mixin does not see members that OptiFine adds to a superclass.

## Mappings

`prepareMappings` writes one complete Tiny v2 file per version: `.cache/minecraft/<version>/mappings.tiny`. `RemapJar` in `buildSrc` uses them to name the compile-only client and to remap Artemis, including mixin annotations. Fabric's intermediary names omit overriding methods on purpose. Do not fill those gaps, because the remapper then reports conflicts.
