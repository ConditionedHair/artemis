# Artemis — Claude Guide

@AGENTS.md

`AGENTS.md` is the full agent guide and applies to Claude in full. The rules below add to it.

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
