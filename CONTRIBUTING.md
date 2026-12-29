# Contributing to Student Notes

Thank you for contributing to **Student Notes**!

## Branching Workflow

- Keep `main` always green and releasable.
- Create short-lived branches from `main` for changes:
  - `feat/<short-name>` for new features
  - `fix/<short-name>` for bug fixes
  - `docs/<short-name>` for documentation updates
  - `perf/<short-name>` or `refactor/<short-name>` for performance and cleanup

## Commit Convention

Use [Conventional Commits](https://www.conventionalcommits.org/) for every commit:

- `feat:` — new user-facing feature
- `fix:` — bug fix or crash fix
- `docs:` — documentation only
- `perf:` — performance or frame-rate improvement
- `refactor:` — code restructuring without behavior change
- `ci:` — GitHub Actions or build workflow changes
- `chore:` — maintenance tasks

Example:

```text
fix: guard boundsInWindow before taskbar drag offset update
```

## Local Verification

Before opening a pull request, verify that the debug APK builds cleanly with JDK 17 and Gradle 8.11.1:

```bash
gradle assembleDebug
```

Also double-check:
- No new unsafe `!!` non-null assertions.
- No unguarded `boundsInWindow()` or unstable `pointerInput` keys.
- Update [CHANGELOG.md](CHANGELOG.md) for user-visible changes.
- Do not commit `build/`, `.gradle/`, `.idea/`, `local.properties`, `*.apk`, `*.aab`, or `*.zip` files.

## Hard Safety Constraints (Do Not Modify)

Never alter the following values — they preserve installed tablet data and Google Drive OAuth SHA-1 verification:

- `applicationId = "com.noteflow.m2"`
- `namespace = "com.noteflow.m2"`
- Kotlin package `com.noteflow.m2`
- `app/noteflow-debug.keystore` (SHA-1: `7E:3E:29:E6:CC:51:10:B5:4B:AE:F9:AB:FC:FF:76:D9:46:97:79:B9`)
