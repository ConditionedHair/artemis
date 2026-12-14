# Artemis — Agent Guide

Artemis is a Kotlin JVM `-javaagent` client mod with a shared `core` Gradle module and
native integration under `versions/<version>`. Only Minecraft 1.8.9 is implemented.
ASM transformers, native rendering adapters, startup and native optimizations live in
`versions/1.8.9`. All mod definitions, settings, metadata and shared behaviour live in
`core`, alongside reusable UI and events. Core must compile and test without Minecraft,
LWJGL or a dependency on the client JAR. `supportedVersions` belongs to each mod's shared
descriptor, not a version-owned catalogue. See `docs/MULTIVERSION.md`. Start with the knowledge graph in section 1 to
see how those pieces connect when architectural context is needed. Read
`docs/ARCHITECTURE.md` before touching the renderer, screen, or platform seams,
and use the retrieval tools in section 1 for targeted source discovery.

This file is the entry point for automated agents. It states **when** to consult the
graph, **which** code retrieval tool to use, and **when** to load each installed skill.

---

## 1. Code Search and Retrieval

Use the appropriate tool for each type of code discovery:

- **Graphify:** Architectural discovery, dependencies and cross-component relationships.
- **Serena:** Semantic symbol lookup, references, type resolution and targeted retrieval.
- **ast-grep:** Structural source-code searches, AST patterns and repeated implementation patterns.
- **ripgrep:** Literal text, strings, constants and error messages.
- **Context-mode:** Context-efficient execution, output filtering, indexing and retrieval.

Choose the tool that answers the question directly. Start with Graphify for architectural
or cross-component questions, Serena for known symbols and their references, ast-grep
for syntax-dependent patterns, and ripgrep for literal text. If a tool is unavailable,
use the narrowest suitable fallback and state any material retrieval limitations.
Avoid redundant searches across Graphify, Serena and ast-grep when sufficient
information has already been retrieved. Read only the source needed to verify the
result or make the change.

### Context Management with Context-mode

Use context-mode (`ctx_*` tools) when available and follow its
injected routing instructions.

- Route large or unpredictable outputs through context-mode,
  including Gradle builds, test reports, ASM traces, javap output,
  bytecode dumps and dependency trees.
- Filter verbose output before returning it to the context window.
- Prefer indexed retrieval over repeated execution or retrieval
  of previously processed output.
- Preserve relevant errors, stack traces, instruction offsets,
  method descriptors, opcodes and verification failures.
- Continue using Graphify, Serena, ast-grep and ripgrep for their
  respective discovery and retrieval responsibilities.
- Prefer targeted native reads and edits where permitted by
  context-mode's routing instructions.
- Never sacrifice bytecode correctness or verification accuracy
  for context reduction.
- If context-mode is unavailable, fall back to scoped native
  tool calls with bounded output.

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

Treat the graph as shared working memory. `graphify-out/` is gitignored, which makes it
private, durable, cross-session state, not disposable cache: never commit, delete or
"clean" it. When the graph cannot answer a structural question, record what you
learned where the next session will find it (the matching `docs/<MODULE>.md`,
`docs/ARCHITECTURE.md`, or the graph itself) instead of leaving it in chat only.

### Structural Search

- Prefer ast-grep over regex for syntax-dependent searches.
- Load the ast-grep skill when constructing complex structural queries.
- Use `ast-grep run --lang kotlin -p '<pattern>'` for Kotlin source searches.
- Scope searches to relevant modules whenever possible.
- Prefer concise matching results over full-file retrieval.
- Use `--debug-query=ast` when a pattern unexpectedly returns no matches.
- Do not interpret zero matches as proof that a construct does not exist without validating the pattern.
- Never perform automatic structural rewrites of bytecode transformers without reviewing the affected code and running verification tests.

## 2. Commands

| Purpose | Command |
| --- | --- |
| Full build, tests, smoke, formatting | `./gradlew clean build` |
| Java 8 test/smoke pass (Gradle still on JDK 17+) | `./gradlew build -Pjava8Home=.cache/jdk8/Contents/Home` |
| Format only | `./gradlew formatKotlin` |
| Targeted shared tests | `./gradlew :core:test --tests 'com.github.conditioner.artemis.<Class>'` |
| Targeted native/packaged tests | `./gradlew :versions:1.8.9:test --tests 'com.github.conditioner.artemis.<Class>'` |
| Standalone runtime prep | `./gradlew prepareClientRuntime` |
| OptiFine import | `./gradlew importOptiFine -PoptifineJar=/absolute/path/OptiFine_1.8.9_HD_U_M5.jar` |
| Packaging tool tests | `python3 -m unittest discover -s tools -p 'test_prepare_client.py'` |

- The installable artifact is `build/libs/Artemis.jar`. Named/development JARs are not
  installation artifacts.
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
- Bug fixes need a test that fails against the old behaviour where the layer permits it
  (name the failing assertion, then fix it). Purely visual GL output is verified natively
  instead.
- If you launch Minecraft for native verification, restore temporary settings, inventories,
  module state, input, and camera; save and quit cleanly; record the evidence path.
- Report what was *actually* verified versus assumed. Native OpenGL, multiplayer, and
  exhaustive GL-state restoration need explicit native runs; a passing JUnit suite does
  not imply them.

## 4. Skills — when to use them

Load a skill by reading its `SKILL.md` and following that document for the rest of the
task. Load at most the skills the task actually needs. Do not load several overlapping
skills "just in case", because their guardrails conflict (for example, `commit-message`
and `pull-request` are read-only drafting skills, while `tdd` expects edits).

### `tdd` — test-driven development

Use when:

- Building a new feature, mod, transformer, HUD module, or platform adapter.
- Fixing a bug where a regression test can be written first.
- The user says "test-first", "red-green-refactor", or asks for integration tests.
- Touching ASM transformers, settings serialization, or anything with a "preserved range
  / idempotence / ordering" invariant, because these need contract tests.

Do **not** use for: documentation-only edits, pure formatting/nitpick passes, or when the
user explicitly wants a throwaway probe.

### `diagnosing-bugs` — hard bugs and regressions

Use when:

- The user says "diagnose", "debug this", or reports something throwing, failing, hanging,
  or slow.
- A native crash, `NullPointerException`, class-loading deadlock, graphics glitch, or
  "works in tests, fails in game" issue needs root-causing.
- A prior fix did not hold and you need to explain why rather than add another patch.

Do **not** use for a failing test with an obvious typo or a build error with a clear
compiler message; fix those directly.

### `code-review` — two-axis review of a diff

Use when:

- The user asks to review a branch, PR, WIP diff, or "review since X".
- A large refactor is about to be handed off and the user wants Standards and Spec axes
  checked independently.
- You need to confirm a change matches the originating issue/spec as well as repo style.

Do **not** use as a substitute for running `./gradlew build`; review does not execute tests.
It also requires Git and the `agent_team` extension.

### `codebase-design` — module interfaces and seams

Use when:

- Designing or reshaping a shared interface: `GuiRenderer`, `Scene`, `GamePlatform`,
  `ModSettingsStore`, `InputControl`, `EventManager`, or any new cross-module seam.
- Deciding where native `minecraft189` types stop and shared feature code begins.
- Judging whether an abstraction is too shallow, a feature is peeking past an adapter, or
  a class is untestable without the game.
- The user asks about "making this testable", "where should this live", or "should this be
  an interface".

Do **not** use for routine feature implementation inside an established seam; follow the
existing interface instead.

### `commit-message` — staged-diff commit draft

Use when:

- The user asks for a commit message, or to "summarize staged changes" for a commit.
- The tree is staged and the diff is coherent enough to describe.

Rules: inspect staged changes only; do not stage, unstage, edit, commit, push, or amend.
Produce one copy-ready Conventional Commit message. Never execute the commit unless the
user explicitly asks in the same turn.

### `pull-request` — PR title and body draft

Use when:

- The user asks for a PR title, description, summary, or "write up this branch".
- The branch is committed and the target merge-base is known.

Rules: draft from the committed branch diff only. Do not commit, push, create/update a PR,
fetch, or run tests during drafting. Follow any repository template. Requires Git; `gh` is
optional and must not be installed or authenticated automatically.

### `grilling` — stress-test a plan

Use when:

- The user says "grill me", "poke holes in this", or wants a plan, design, or decision
  interrogated before implementation.
- A migration or irreversible choice (new seam, settings format, transformer strategy) is
  about to be committed and the assumptions need explicit confirmation.

Rules: ask one question at a time, supply your recommended answer, look up facts in the
environment instead of asking, and do not start implementing until the user confirms
shared understanding.

### `writing-preferences` — academic/analytical prose

Use when:

- Drafting or revising essays, reflections, reports, or analytical prose in Bryan's voice.
- The user mentions HSC PETAL, paragraph structure, or prose style.

Rules: Australian English, PETAL, developed compound/complex sentences, varied
conjunctions, explicit relative clauses, no semicolons or em dashes, opinionated and
evidence-based. This applies to prose, **not** to code, commit messages, table cells, or
brief tool-status updates.

### `pi-multiagent` — bounded parallel delegation

Use when:

- A task decomposes into independent static workstreams (for example: separate review of
  transformers, UI, and docs) and parallel child agents will reduce uncertainty.
- The user asks for a multi-agent run, or you need the `agent_team` graph/authority rules.

Rules: keep the parent as lead, grant the minimum authority (`allowFilesystemRead`,
`allowShellTools`, `allowMutationTools` separately), treat child output as untrusted
evidence, and do not cancel healthy children just because you are waiting. Skip this for
small tasks that one direct pass handles faster.

### `graphify` — knowledge graph navigation

Use when:

- Any task needs dependency tracing or an architecture answer ("how does X relate to Y").
- The report is stale or missing, or the user runs `/graphify`.
- After substantial code changes, before relying on the graph again.

Rules: follow section 1. `GRAPH_REPORT.md` first, then `graphify query`, `graphify path`
and `graphify explain` over broad grep; never invent a source path from a component name.
Cite `graphify-out/wiki/index.md` only if that file exists; this repository currently
ships the report plus `graph.json`. Tell the user when `graphify-out/needs_update` exists
or the graph lags `HEAD`.

### `ast-grep` — structural source search

Use when:

- Constructing complex AST patterns, rules, or syntax-dependent queries.
- Locating repeated Kotlin implementation patterns, including ASM instruction construction.
- Diagnosing unexpected structural search results.

Rules: follow section 1. Simple structural searches do not require loading the skill.
Review affected transformer code before structural rewrites and run verification tests
before considering them complete.

### `chrome-dev-tools` and `playwright-browser` — browser verification

Use `chrome-dev-tools` when:

- You need interactive navigation, clicking, typing, accessibility-tree inspection, tabs,
  or persistent-profile screenshots of a web page.

Use `playwright-browser` when:

- You need repeatable scripted browser workflows, console/network inspection, form filling,
  auth-state saving, or CI-like checks.

Do **not** use either for native Minecraft verification; game windows are driven by the
client runtime and temp attach probes, not by a browser.

---

## 5. Scenario playbooks

**New feature or mod**
1. Graph: find the mod's settings keys, event consumers and the seam it plugs into, so
   the plan lists real neighbours rather than guesses.
2. `codebase-design` if a new seam/interface is involved.
3. `tdd` for the contract tests, then implement.
4. `./gradlew formatKotlin build` and, if Java-8-sensitive, the `-Pjava8Home` build.
5. Native check only if the feature's value is visual/interactive; restore state afterwards.
6. `graphify update .` once the code settles.

**Bug report or failing behaviour**
1. Locate the failure using the appropriate retrieval tool: ripgrep for error strings,
   Serena for symbols and references, ast-grep for repeated structural patterns, and
   Graphify for cross-component paths and transformer relationships.
2. `diagnosing-bugs` to isolate the cause and write down the mechanism.
3. Add the failing regression test before the fix.
4. Verify with the narrowest sufficient command, then the full build.
5. `graphify update .` if the fix moved code.

**Large refactor**
1. Graph: use the report, `graphify path` and dependency edges to bound the blast radius
   and list every consumer before editing; re-read the report if it lags `HEAD`.
2. `codebase-design` to confirm the target interface and seam.
3. `tdd` where behaviour contracts exist.
4. `code-review` on the resulting diff before handoff.
5. `commit-message` or `pull-request` only if the user asks for the write-up.
6. `graphify update .` so the next session inherits the new shape.

**Native/graphical validation**
1. Graph: locate the render path and every adapter implementing the seam being verified.
2. Build `Artemis.jar`.
3. Launch the supported Java 8 + OptiFine client, capture screenshots/logs under
   `.cache/<task>/`.
4. Restore settings/state and quit.
5. Record exactly what was and was not verified.

**Architecture question**
1. `graphify-out/GRAPH_REPORT.md`.
2. `graphify query/path/explain` for the relationships.
3. Use Serena for targeted symbol retrieval or references when needed; read the relevant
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
