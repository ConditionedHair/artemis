# Artemis — Agent Guide

Artemis is a Kotlin/JVM client mod with a shared `core` Gradle module and native integration
under `versions/<version>`. Minecraft 1.8.9 runs vanilla through LaunchWrapper, with
`ArtemisTweaker` as its only tweaker. OptiFine is not supported.
Experimental vanilla 1.21.10 uses a locally patched client, not Fabric or a Java agent.

Core owns `InjectionEngine` and the Sorus-style `@Hook`, `@Inject`/`@At` and `@Modify`
API. Each version lists its injectors in `platform.<version>.injector.Injectors.kt`, independently
of `GamePlatform`, and its loader adapter lives in `launch`. `MinecraftInjector` initializes
Artemis on the game thread at `Minecraft.run` HEAD. Both version modules share one layout:
see `docs/MULTIVERSION.md`. Production mappings are the default; an optional game JVM property,
`-Dartemis.mappings=name`, loads `Artemis/mappings/name.txt`. Native rendering adapters,
startup and native optimizations stay in their respective version module. All mod definitions, settings, metadata and shared behaviour live in
`core`, alongside reusable UI and events. Core must compile without Minecraft,
LWJGL or a dependency on the client JAR. `supportedVersions` belongs to each mod's shared
descriptor, not a version-owned catalogue. See `docs/MULTIVERSION.md`. Start with the knowledge graph in section 1 to
see how those pieces connect when architectural context is needed. Read
`docs/ARCHITECTURE.md` before touching the renderer, screen, or platform seams,
and use the retrieval tools in section 1 for targeted source discovery.

This file is the entry point for automated agents, written for the tools in the Claude Code
setup used on this repository. It states **when** to consult the graph, **which** code
retrieval tool to use, and **when** to load each available skill.

---

## Code Search and Retrieval

Use the appropriate tool for each type of code discovery:

- **Graphify:** Architectural discovery, dependencies, callers, change impact and linked
  tests. Use the local `graphify` CLI over `graphify-out/`, or the Graphify MCP connector
  (`query_graph`, `graphify_find`, `graphify_node`, `graphify_callers`, `graphify_trace`,
  `graphify_impact`, `graphify_tests_for`) for the indexed `ConditionedHair/artemis`.
- **ast-grep:** Structural source-code searches, AST patterns and repeated implementation
  patterns, through the `ast-grep` CLI.
- **ripgrep:** Literal text, strings, constants and error messages, through `rg` or Grep.
- **Read:** Targeted reads with an offset and limit once the exact path is known.

Choose the tool that answers the question directly. Start with Graphify for architectural
or cross-component questions and for known symbols (`graphify explain`, `graphify_find`,
`graphify_node`), ast-grep for syntax-dependent patterns, and ripgrep for literal text.
No semantic language server is connected, so for references to a known symbol use
`graphify_callers` and confirm with `rg -w <name>`; an empty caller list does not prove a
symbol is unused. For a broad read-only sweep where only the conclusion matters, an
`Explore` subagent may search instead. If a tool is unavailable, use the narrowest
suitable fallback and state any material retrieval limitations. Avoid redundant searches
across Graphify and ast-grep when sufficient information has already been retrieved.
Read only the source needed to verify the result or make the change.

### Large and verbose output

- Write Gradle builds, ASM traces, `javap` output, bytecode dumps and dependency trees to
  `.cache/<task>/<name>.log`, then filter the log (for example
  `grep -E 'BUILD|FAIL|^e: |error'`) instead of printing the whole output.
- Run long builds in the background when other work can proceed meanwhile.
- Preserve relevant errors, stack traces, instruction offsets, method descriptors,
  opcodes and verification failures when filtering.
- Prefer re-reading a saved log over re-running the command that produced it.
- Never sacrifice bytecode correctness or verification accuracy for context reduction.

### Architectural discovery with Graphify

`graphify-out/` is this repository's persistent structural map: every type, function,
transformer, setting and doc, with the edges between them. It survives across sessions
and is the preferred way to answer "what touches this?". Consult it before broad
source exploration for architectural or cross-component questions, not as a mandatory
prelude to every targeted symbol, structural, or literal search.

1. Read `graphify-out/GRAPH_REPORT.md` first: corpus summary, god nodes, community
   hubs and the `Built from commit` stamp.
2. Trace relationships with `graphify query "<question>"`, `graphify path <a> <b>` and
   `graphify explain <symbol>`. Those follow extracted and inferred edges; grep only
   sees text, so it cannot show that transformer A patches the class that adapter B
   implements.
3. Use the exact paths the graph returns. Never invent a file path from a component
   name; if the graph names none, do one narrow lookup, then read that one file.
4. Check freshness before trusting it: compare `Built from commit` in the report with
   `git rev-parse --short HEAD`, and treat `graphify-out/needs_update` as stale. The
   stamp can lag when the graph was built from a dirty tree, so when in doubt run
   `graphify update .` (local, no API cost) rather than guessing.
5. Refresh after code moves: run `graphify update .` once a substantial edit settles
   so the next session starts current, and say so in handoff notes when the graph
   shaped the change.

The MCP connector answers from the graph of the last indexed commit on GitHub, so it
cannot see local or unpushed work. Compare each result's `commitSha` with
`git rev-parse HEAD` and read the current file for anything changed since. When a lookup
returns `resolved: semantic`, the exact symbol was not found: verify the substituted
symbol before relying on it. If the connector is not connected or not signed in, use the
local CLI. Graphify's PR review bot is evidence, not authority: verify each finding
against the source or bytecode before changing code.

Treat the graph as shared working memory. `graphify-out/` is gitignored, which makes it
private, durable, cross-session state, not disposable cache: never commit, delete or
"clean" it. When the graph cannot answer a structural question, record what you
learned where the next session will find it (the matching `docs/<MODULE>.md`,
`docs/ARCHITECTURE.md`, or the graph itself) instead of leaving it in chat only.

### Structural Search

- Prefer ast-grep over regex for syntax-dependent searches.
- Use `ast-grep run --lang kotlin -p '<pattern>'` for Kotlin source searches.
- Scope searches to relevant modules whenever possible.
- Prefer concise matching results over full-file retrieval.
- Use `--debug-query=ast` when a pattern unexpectedly returns no matches.
- Do not interpret zero matches as proof that a construct does not exist without validating the pattern.
- Review affected bytecode transformers before structural rewrites. Check JVM descriptors, instruction stack effects, and the intended vanilla fallback.
- For vanilla behaviour, disassemble the client with
  `javap -cp .cache/minecraft/client-1.8.9-mcp.jar -c <class>` rather than assuming it.

## Commands

| Purpose | Command |
| --- | --- |
| Build and check formatting | `./gradlew clean build` |
| Format only | `./gradlew formatKotlin` |
| 1.8.9 standalone runtime prep | `./gradlew prepareClientRuntime` |
| 1.21.10 local launcher version | `./gradlew :versions:1.21.10:installClientProfile -PminecraftDir=/absolute/path/to/.minecraft` |

- `./gradlew :versions:1.8.9:clientJar` produces the installable `build/libs/Artemis.jar`.
  Named/development JARs are not installation artifacts.
- Do not run `./gradlew clean` casually when the user is mid-validation; it deletes
  cached runtime and log evidence.
- Kotlin formatting is part of `build`. A change that only passes `compileKotlin` is not
  done.

### `graphify:graphify` — knowledge graph navigation

Use when:

- Any task needs dependency tracing or an architecture answer ("how does X relate to Y").
- The report is stale or missing, or the user runs `/graphify`.
- After substantial code changes, before relying on the graph again.

Rules: follow section 1. `GRAPH_REPORT.md` first, then `graphify query`, `graphify path`
and `graphify explain` (or the matching MCP tools) over broad grep; never invent a source
path from a component name. Cite `graphify-out/wiki/index.md` only if that file exists;
this repository currently ships the report plus `graph.json`. Tell the user when
`graphify-out/needs_update` exists or the graph lags `HEAD`.

## Project conventions that matter to agents

- Packages mirror directories; types/files are PascalCase; members are lowerCamelCase.
- Kotlin must be idiomatic, not Java transliterated: `val`/`var` properties, sequences,
  `Type.getInternalName`, null-safe defaults, no Java-shaped getter/setter wrappers.
- Features read game state through `platform` adapters, never by branching on
  `ArtemisClient.version` or casting opaque render handles.
- Live game views are game-thread only and `platform.player` is null outside a world.
- ASM patches must be idempotent, preserve removal ranges, and assert instruction ordering
  where a later vanilla store could clobber the patch.
- Update the relevant `docs/<MODULE>.md`, `docs/ARCHITECTURE.md`, and
  `docs/VALIDATION.md` when behaviour, seams, or verification status change.

## No code comments

- Write no comments in code: no `//` line comments, no `/* */` block comments and no KDoc
  `/** */`, in Kotlin sources, Gradle Kotlin scripts, Python tools, shell scripts or CI YAML.
- When you edit a file that still contains comments, remove them as part of the change.
- Express intent through names, types, small functions and tests instead. Put rationale that
  must survive (seam contracts, bytecode invariants, validation status) in the matching
  `docs/<MODULE>.md`, `docs/ARCHITECTURE.md` or `docs/VALIDATION.md`, not in the source.
- Exceptions: a script's shebang line, Python module docstrings that feed `argparse`
  (`description=__doc__`), and generated vendor files such as `gradlew`, `gradlew.bat` and
  `gradle/wrapper/gradle-wrapper.properties`.
- After removing comments, run `./gradlew formatKotlin build`, since a removed comment can
  leave blank lines or spacing that the formatter must fix.
