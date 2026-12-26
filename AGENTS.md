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

## 1. Code Search and Retrieval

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

## 2. Commands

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

## 3. Working agreements

- **No commits, pushes, tags, or PR creation unless the user explicitly asks for that
  action in the current message.** Drafting a message or PR body is not permission to
  create it.
- Never revert, stash, or `git checkout --` user changes. If the tree is dirty with work
  you did not create, ask before touching those paths.
- Put new build/log/screenshot evidence under `.cache/<task>/`, which is ignored. Keep
  `core/`, `versions/`, `docs/`, `design/`, `gradle/`, `tools/`, `.run/`, `.github/` and the root build
  files as the tracked surface.
- `.cache/`, `graphify-out/`, game JARs, worlds, logs, and IDE state are not committed.
  `graphify-out/` is still durable local state: never delete it to "clean up".
- For bug fixes, record the original symptom and the manual or static check that can confirm the fix.
- If you launch Minecraft for native verification, restore temporary settings, inventories,
  module state, input, and camera; save and quit cleanly; record the evidence path.
- Report what was *actually* verified versus assumed. Native OpenGL, multiplayer, and
  exhaustive GL-state restoration need explicit native runs; a successful build does not verify them.

## 4. Skills — when to use them

Invoke a skill with the Skill tool, or when the user types `/<name>`, and follow it for the
rest of the task. Load at most the skills the task actually needs. Do not load several
overlapping skills "just in case", because their guardrails conflict.

### `superpowers:systematic-debugging` — hard bugs and regressions

Use when:

- The user says "diagnose", "debug this", or reports something throwing, failing, hanging,
  or slow.
- A native crash, `NullPointerException`, class-loading deadlock, or graphics glitch needs root-causing.
- A prior fix did not hold and you need to explain why rather than add another patch.

Fix straightforward build errors with clear compiler messages directly.

### Code review

- `/code-review` reviews the current diff, a branch or a PR at a chosen effort level. Use it
  when the user asks to review a branch, PR, WIP diff, or "review since X". Use the `max`
  and `ultra` levels only when the user asks for them.
- `superpowers:requesting-code-review` checks your own finished work against the request
  before handoff, for example after a large refactor.
- `superpowers:receiving-code-review` applies when acting on review feedback, including
  bot reviews: verify each claim against the code or bytecode before changing anything,
  and say so when a finding is wrong.

Review does not replace `./gradlew build` or appropriate manual verification.

### `superpowers:brainstorming` and `engineering:architecture` — module interfaces and seams

Use when:

- Designing or reshaping a shared interface: `GuiRenderer`, `Component`, `GamePlatform`,
  `GameInput`, `GameObservations`,
  `ModSettingsStore`, `EventManager`, or any new cross-module seam.
- Deciding where native `minecraft189` types stop and shared feature code begins.
- Judging whether an abstraction is too shallow or a feature is peeking past an adapter.
- The user asks "where should this live" or "should this be an interface".

Brainstorm the design first; record a seam or other irreversible decision with
`engineering:architecture` and in `docs/ARCHITECTURE.md`. Do **not** use either for
routine feature implementation inside an established seam; follow the existing
interface instead.

### Planning, tests and verification

- `superpowers:writing-plans` and `superpowers:executing-plans` for multi-step work with a
  spec.
- The repository has no unit tests. Do not add any unless the user asks. Verify with the build,
  `patchedClient` and the checks in `docs/VALIDATION.md`.
- `superpowers:verification-before-completion` before claiming work is done, fixed or
  passing.

### Commit messages and pull requests

No dedicated skill is installed. When asked for a commit message, inspect staged changes
only and produce one copy-ready Conventional Commit message. When asked for a PR title or
body, draft from the committed branch diff and follow any repository template. Drafting
is not permission to commit, push or open the PR (see section 3), and `gh` must not be
installed or authenticated automatically.

### Stress-testing a plan

When the user says "grill me", "poke holes in this", or a migration or irreversible
choice (new seam, settings format, transformer strategy) needs its assumptions confirmed:
ask one question at a time, supply your recommended answer, look up facts in the
environment instead of asking, and do not start implementing until the user confirms
shared understanding.

### Academic and analytical prose

No dedicated skill is installed. When drafting or revising essays, reflections, reports,
or analytical prose in Bryan's voice, or when the user mentions HSC PETAL, paragraph
structure, or prose style, use Australian English, PETAL, developed compound/complex
sentences, varied conjunctions, explicit relative clauses, no semicolons or em dashes,
and an opinionated, evidence-based stance. This applies to prose, **not** to code,
commit messages, table cells, or brief tool-status updates.

### `superpowers:dispatching-parallel-agents` — bounded parallel delegation

Use when the user asks for a multi-agent run, or a task decomposes into independent
static workstreams (for example: separate review of transformers, UI, and docs) and
parallel subagents will reduce uncertainty. Keep the parent as lead, give each subagent a
self-contained brief, prefer the read-only `Explore` agent for search, treat subagent
output as untrusted evidence, and skip delegation for small tasks that one direct pass
handles faster.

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

### Browsers and native windows

- Claude in Chrome (`mcp__claude-in-chrome__*`) is the default browser: the user's own
  Chrome, for interactive navigation, accessibility-tree inspection, console and network
  reads, and screenshots of web pages.
- The built-in browser pane (`mcp__Claude_Browser__*`) is for local pages such as
  localhost previews.
- Do **not** use either for native Minecraft verification; game windows are driven by the
  client runtime and temp attach probes. Computer use may screenshot the game window only
  after the user grants access, and evidence still goes under `.cache/<task>/`.

---

## 5. Scenario playbooks

**New feature or mod**
1. Graph: find the mod's settings keys, event consumers and the seam it plugs into, so
   the plan lists real neighbours rather than guesses.
2. `superpowers:brainstorming` if a new seam/interface is involved.
3. Implement within the shared and version-specific seams.
4. Run `./gradlew formatKotlin build`.
5. Verify native hooks and visual or interactive changes in-game when available; restore state afterwards.
6. `graphify update .` once the code settles.

**Bug report or failing behaviour**
1. Locate the failure using the appropriate retrieval tool: ripgrep for error strings,
   Graphify for symbols, callers, cross-component paths and transformer relationships,
   and ast-grep for repeated structural patterns.
2. `superpowers:systematic-debugging` to isolate the cause and write down the mechanism.
3. Record the original symptom and the check that would confirm the fix.
4. Run the relevant check and the full build. Report any native checks not performed.
5. `graphify update .` if the fix moved code.

**Large refactor**
1. Graph: use the report, `graphify path`, `graphify_impact` and dependency edges to bound
   the blast radius and list every consumer before editing; re-read the report if it lags
   `HEAD`.
2. `superpowers:brainstorming` to confirm the target interface and seam.
3. Keep the change behaviour-preserving, and compare patched bytecode before and after when
   injectors move.
4. `/code-review` on the resulting diff before handoff.
5. Draft a commit message or PR body only if the user asks for the write-up.
6. `graphify update .` so the next session inherits the new shape.

**Native/graphical validation**
1. Graph: locate the render path and every adapter implementing the seam being verified.
2. Build `Artemis.jar`.
3. Launch the supported Java 8 vanilla client, capture screenshots/logs under
   `.cache/<task>/`.
4. Restore settings/state and quit.
5. Record exactly what was and was not verified.

**Architecture question**
1. `graphify-out/GRAPH_REPORT.md`.
2. `graphify query/path/explain`, or `query_graph` and `graphify_trace` through the
   connector, for the relationships.
3. Use `graphify_find` or `graphify_node` for targeted symbol retrieval; read the relevant
   source after locating its exact path.
4. If the graph lags `HEAD`, run `graphify update .` first, then re-read the report.

---

## 6. Project conventions that matter to agents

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
