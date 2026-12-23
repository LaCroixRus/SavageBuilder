# Contributing & Release Workflow

This document describes the branch, commit message, versioning, and CI/CD rules used by **Savage Builder**.

## Branches & Channels

| Branch | Channel | Release Type | APK Asset Name |
| --- | --- | --- | --- |
| `Develop` | `unstable` | GitHub Pre-release (debug APK) | `SavageBuilderDebug.v.X.Y.Z.apk` |
| `Production` | `stable` | GitHub Release (signed APK) | `SavageBuilder.v.X.Y.Z.apk` |

- Any push to **`Develop`** is treated as a **pre-release** automatically, even if the commit message omits `-develop`.
- A push to **`Production`** containing **`-develop`** in the commit message is **rejected** by CI to prevent accidentally publishing an unstable build from `Production` or overwriting `Develop`.
- Source branches are never overwritten from `Production` to `Develop` for unstable builds.

## Versioning Rules

- Keep `versionName` in `app/build.gradle.kts` clean as `X.Y.Z` (for example, `1.0.6`). Do **not** add `-develop` to `versionName` or git tags (`v1.0.6`).
- Increment `versionCode` for every new release. CI warns if the new `versionCode` is less than or equal to the previous release tag's `versionCode`.
- CI reads `versionName` and `versionCode` directly from Gradle via `./gradlew :app:printVersionMetadata`.

## Commit Message Rules

CI inspects **only the latest commit message** (`git log -1 --format=%B`).

- **Merge / Squash commits:** When using *Squash and merge* or a merge commit, ensure the final commit message reflects the intended version (if a version is mentioned) and channel marker.
- **Version extraction (`version_re`):** Any standalone `X.Y.Z` (or `vX.Y.Z`) version in the commit message is checked against `app/build.gradle.kts`. If it differs, CI fails with a version mismatch error. Avoid including unrelated `X.Y.Z` numbers (such as library versions) in the commit message of a release push.
- **Incomplete versions:** Four-part numbers like `1.0.6.4` are ignored as `X.Y.Z` matches.
- **Pre-release marker (`develop_marker_re`):** `-develop` is detected independently anywhere in the commit message (case-insensitive, bounded by non-letters), so `1.0.6.-develop`, `1.0.6. -develop`, `1.0.6-develop`, and `release 1.0.6 -develop` are all recognized.

## Changelog Requirements

Before a **stable** release, add a section to `CHANGELOG.md`:

```markdown
## [X.Y.Z] - YYYY-MM-DD

### English
- ...

### Русский
- ...
```

For pre-releases on `Develop`, missing language sections fall back to a neutral bilingual notice with a CI warning.

## Manual Runs (`workflow_dispatch`)

When triggering **Android CI & Release** manually in GitHub Actions, two optional boolean inputs are available:

- `force_build` (`false` by default): Forces building an APK artifact even if the tag already exists on `origin`.
- `skip_publish` (`false` by default): Runs tests (and APK build if applicable) without creating a GitHub Release, syncing branches, or updating `README.md`.

## Test Failure Reports

- On unit/Robolectric test failures or Gradle errors, CI uploads JUnit XML, HTML reports, a capped tail of `gradle-test.log`, and `test-failure-report.md` as a workflow artifact.
- On `push` and `workflow_dispatch`, CI also attempts to save `latest-failure-report.md` into `.github/workflows/test-reports/` with `[skip ci]`. If pushing the report fails (permissions, branch protection, or diverged history), CI logs an explicit `::warning::` with the diagnosed cause and writes it to the Job Summary instead of silently ignoring the failure.

## SHA-256 Format Contract

Release notes include the line:

```text
SHA-256 (`<apk_name>`): `<64-hex-lowercase>`
```

This format is verified by a contract unit test against the in-app updater parser (`Sha256Extractor.fromReleaseBody`).
