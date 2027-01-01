<!--
    Copyright 2024 Adetunji Dahunsi

    Licensed under the Apache License, Version 2.0 (the "License");
    you may not use this file except in compliance with the License.
    You may obtain a copy of the License at

        http://www.apache.org/licenses/LICENSE-2.0

    Unless required by applicable law or agreed to in writing, software
    distributed under the License is distributed on an "AS IS" BASIS,
    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
    See the License for the specific language governing permissions and
    limitations under the License.
-->

# AGENTS.md

Operational guide for coding agents working in Heron. The [README](README.md) is the deep,
human-facing reference for architecture and build/publishing; this file is the terse map of *where
things live, the pattern to copy, the commands to run, and the rules to respect*. When something here
needs more depth, it links into the README rather than restating it.

## What this is

Heron is an adaptive, reactive, offline-first [Bluesky](https://bsky.app)/ATProto client built with
Kotlin Multiplatform and Jetpack Compose. It targets **Android, iOS, and Desktop (JVM)** — there is
**no web/wasm target**. See [README · Architecture](README.md#architecture) for the full picture.

## Module map

Five kinds of modules, in a layered dependency graph: `data → ui → ui-scaffold → feature → composeApp`
(arrows point from a layer to what's built on top of it; compile-time deps run the opposite way).
The DI graph mirrors these layers — see [README · Dependency Injection](README.md#dependency-injection).

| Kind | Modules | Role |
|---|---|---|
| `data:*` | `data/core`, `data/models`, `data/database`, `data/lexicons` (generated), … | Root layer. Repositories, Room, Ktor/[Ozone](https://github.com/christiandeange/ozone) ATProto, `WriteQueue`. Depends on no other layer. Reads never error; writes are queued. |
| `ui:*` | `ui/core`, `ui/media`, `ui/timeline`, `ui/tiling`, `ui/profile` | Reusable Compose components/effects. `ui/timeline` holds `TimelineState`/`timelineStateHolder` (paging via [Tiler](https://github.com/tunjid/Tiler)). |
| `ui/scaffold` | `ui/scaffold`, `ui/sheets` | `ui/scaffold` (formerly `scaffold`) holds `AppState`, navigation, pane coordination, back previews, and exposes `PaneScaffoldState` to features. `ui/sheets` sits just above it with the app's bottom sheets, which depend on `ui/scaffold` so they self-navigate. |
| `feature:*` | ~23 destinations: `feature/feed`, `feature/profile`, `feature/home`, … | Navigation destinations (screens). `feature/template` is the shared abstraction they depend on — **not** a copy-me scaffold. |
| app modules | `composeApp`, `androidApp`, `desktopApp` | `composeApp` = shared assembly + per-platform `EntryPoint*.kt`. `androidApp`/`desktopApp` are OS launchers; iOS launches from the `iosApp` Xcode project. |

## Anatomy of a feature

Every `feature:*` module has the same four parts. `feature/feed` is the reference example
(`feature/feed/src/commonMain/kotlin/com/tunjid/heron/feed/`):

- **`State.kt`** — an `interface State` with an immutable `@Snapshottable`/`@Serializable`
  implementation, plus a sealed `Action(val key: String)` hierarchy.
- **`<Name>ViewModel.kt`** — an `@AssistedInject` ViewModel (assisted args carry the navigation
  route) that delegates to `scope.actionSuspendingStateMutator(...)`. Mutation handlers live in the
  `producer` lambda; state is produced with
  `started = SharingStarted.WhileSubscribed(FeatureWhileSubscribed)`.
- **`<Name>Screen.kt`** — a composable taking `state`, `actions: (Action) -> Unit`, and
  `PaneScaffoldState`.
- **`di/Bindings.kt`** — two `@BindingContainer` objects that register themselves with the graphs:
  - `<Name>Bindings`, `@ContributesTo(AppScope::class)`, contributing the `PaneEntry` screen
    factory and the ViewModel's `RouteStateHolderInitializer` (both `@IntoMap`), and
  - `<Name>NavigationBindings`, `@ContributesTo(NavigationScope::class)`, contributing a
    `RouteMatcher` (`@IntoMap`, via `urlRouteMatcher`) into the `routeMatcherMap`.

See [README · State production](README.md#state-production) for the Action-key parallelism model and
the Mutator pipeline.

## Recipe: add a new feature

Metro builds and verifies the DI graph at **compile time**, so a missed wiring point is a build
error with a clear message — *building the feature is the test*. The three places to touch:

1. **Create `feature/<name>/`** with the four source files above and a `build.gradle.kts` copied
   from [`feature/feed/build.gradle.kts`](feature/feed/build.gradle.kts), not `feature/template`
   (the shared abstraction features depend on). It applies `kotlin-library-convention`,
   `feature-module-convention` and `ksp-convention`. `feature-module-convention` brings Compose,
   serialization, `@Snapshottable` and the shared `data`/`ui`/`ui:scaffold` dependencies, so list
   only what's extra. Set the `androidLibrary` namespace to `com.tunjid.heron.feature.<name>`.
2. **Register the module** in [`settings.gradle.kts`](settings.gradle.kts) — add `":feature:<name>"`
   to the `include(...)` block (alongside `":feature:feed"`).
3. **Depend on it from the app**: add `implementation(project(":feature:<name>"))` to the
   `commonMain` dependencies in [`apps/composeApp/build.gradle.kts`](apps/composeApp/build.gradle.kts).
   Metro only aggregates `@ContributesTo` bindings it can see on the app's classpath.

Don't edit `AppGraph`, `AppNavigationGraph` or `EntryPoint.kt`; the `@ContributesTo` annotations in
`di/Bindings.kt` are the wiring.

## Recipe: add a sheet

A sheet that loads data lives in `ui/sheets/<name>/` as a `<Name>SheetState` and a
`<Name>StateHolder`; copy `profileverifications`. Wire it in three places:

1. **`ui/sheets/.../di/Bindings.kt`**: contribute its `<Name>ViewModelInitializer` to
   `SheetBindings`, keyed by the state holder interface.
2. **`ui/sheets/.../PaneSheets.kt`**: add the `PaneScaffoldState.remember<Name>SheetState()` that
   features call.
3. **`ui/sheets/.../preview/StubSheetStateHolders.kt`**: add a no-op case to
   `stubSheetStateHolder`.

Metro catches a missed binding at compile time, but nothing catches a missed stub. Previews of any
screen that remembers the sheet fail at runtime with "No stub SheetStateHolder registered", so it's
the step most often missed.

## Build, test & format

Use the Gradle wrapper (`./gradlew`). Dependencies are versioned in
[`gradle/libs.versions.toml`](gradle/libs.versions.toml) — add via the version catalog, never
hardcoded coordinates.

Formatting rules live in [`.editorconfig`](.editorconfig) (4-space Kotlin indent, ktlint
`intellij_idea` style, trailing commas allowed). `spotlessApply` runs ktlint against these settings,
so honour them — don't reformat against a different convention.

| Task | Command |
|---|---|
| Format (run before committing) | `./gradlew spotlessApply` — ktlint via Spotless, applied to all modules |
| Format check only | `./gradlew spotlessCheck` |
| Data-layer tests | `./gradlew testDataLayer` — aggregates `allTests` for every `:data:*` module |
| Single module's tests | `./gradlew :feature:feed:allTests` (or `:data:core:testDebugUnitTest`) |
| Fast per-module check | `./gradlew :feature:feed:compileKotlinDesktop` compiles `commonMain`; the Android task is `:feature:feed:compileAndroidMain` (there's no `compileDebugKotlinAndroid`) |
| Android debug build | `./gradlew :androidApp:assembleDebug` (or `:androidApp:installDebug`) |
| Desktop run | `./gradlew :desktopApp:run` |
| Desktop package (macOS) | `./gradlew packageReleaseDmg` |

iOS is built from the `iosApp` Xcode project against the `composeApp` framework — not a pure Gradle
run. See [README · Building](README.md#building).

## Conventions & gotchas

- **State is immutable + `@Snapshottable`.** Mutate only through the mutator's `producer`; never hold
  mutable state in a composable or ViewModel field.
- **`Action.key` controls parallelism.** Same key → processed sequentially; different keys → run in
  parallel. Navigation actions share a key; pagination actions share a key (Tiler).
- **Reads never error; all writes go through the `WriteQueue`.** Enqueue via
  `writeQueue.enqueue(Writable.*)` (offline-first, persisted, retried) — don't call the network
  directly from a feature.
- **Lifecycle-aware collection** uses `SharingStarted.WhileSubscribed(FeatureWhileSubscribed)`;
  coroutines stop ~2s after the displaying component pauses.
- **New `.kt` files need the Apache 2.0 licence header** (Spotless/ktlint enforces it — copy it from
  any existing file).
- **One parameter per line** for any function/constructor that takes arguments — declarations and
  call sites both. The `.editorconfig` already forces this for signatures
  (`force_multiline_when_parameter_count_greater_or_equal_than = 1`); match it at call sites too.
- **Use named arguments** when invoking a method that accepts them — favour readability over
  positional brevity.
- **Keep shared code in `commonMain`;** only put platform-specific code in `androidMain`/`iosMain`/
  `desktopMain`.
- **System bar insets come from `UiTokens`** (`platformStatusBars`, `platformNavigationBars`,
  `platformSystemBars` in `ui/core/.../Tokens.kt`). Don't use raw `WindowInsets.statusBars`/
  `navigationBars`/`systemBars` or `navigationBarsPadding()`. On Android they're backed by the
  `*IgnoringVisibility` insets, so entering immersion doesn't reflow every screen.
- **Immersion belongs to the entry points.** `MainActivity` and the iOS `MainViewController` read
  `AppState.isImmersive` and apply it themselves. It isn't an expect/actual in `ui:scaffold`, and
  desktop deliberately does nothing.
- **Scaffold state is scene-scoped.** `AppScaffoldState` and `PaneScaffoldState` are recreated on
  every navigation by design. Key any effect that touches `paneScaffoldState` on it, and keep
  long-lived state in `staticStates`. Don't "fix" the churn.
- **App-private file I/O goes through `:data:files` `FileManager`,** speaking `File.System`, not
  raw okio `Path`s. Its `fileMutations` flow lets observers react to changes without polling.
- **Long-running background work goes through `:data:tasks` `BackgroundTaskScheduler`** (durable,
  OS-scheduled), not a self-managed coroutine scope.
- **Unit tests are welcome in `feature/*`.** Most features have no `commonTest` yet because early
  work skipped them, not as a rule. Test pure logic (mappers, parsers, reducers) with a `commonTest`
  source set; the desktop task is `:feature:<name>:desktopTest`.
- **Don't bundle third-party brand logos** (payment or support providers, etc.). Their marks aren't
  MIT-licensed; use the service's favicon instead.
- **Prose** in PR descriptions, docs and plans: no em-dashes, use contractions, keep it crisp.

## Comments

This project uses comments sparingly; the code is largely self documenting. Comments are added for
when a competent reader would otherwise get the code wrong or "fix" it.

**Worth a comment**

- A deliberate choice that looks like a mistake: `// This is deliberately not an IOException.`
- A server, lexicon, platform or library quirk, and what the code does about it. Link the issue if
  there is one.
- A constraint the compiler can't enforce: ordering, threading, persisted field numbers, defaults
  needed for serialization.
- A `when` branch or early return whose condition isn't obvious. Use a few words:
  `// Already latched`.
- `// TODO:` for a known gap, saying what's missing.
- Database migrations, which are always labelled. See
  [data/core/AGENTS.md](data/core/AGENTS.md#migrations).

**Not worth a comment**

- What the next line does, numbered steps, or section dividers.
- Properties, enum cases, `Action`s, state fields and repository methods, unless they hide a
  constraint from the list above. Try a better name first.
- Design rationale, alternatives considered, or how other components work. That goes in the PR.
- The change itself: "Fix 1", "now uses", "previously", or references to plans, prompts or files
  that aren't in the repo.
- Test steps. The test name and assertions carry them.

**Form**

- One line is typical, two is common, and more than three needs a reason.
- Say why in plain sentences. No em-dashes; use a semicolon if you need that sort of break.
- KDoc is for shared types and utilities with a non-obvious contract. One or two sentences, no
  `@param` that restates the name, and none on overrides.
- When you change code, update or delete the comments it makes stale. Otherwise leave existing
  comments alone.
- Recent files are over-commented, so don't match their density.

Before finishing, reread every comment you added and delete those that fail these rules.

## Git

- **Stage files by path.** Never `git add -A` or `git add .`: the repo root collects large untracked
  `.hprof` heap dumps and scratch files that aren't gitignored.
- **No AI attribution** in commits or PRs (no `Co-Authored-By` trailers, no "Generated with"
  lines). [CONTRIBUTING.md](CONTRIBUTING.md) covers authorship.
- **PR descriptions are the prompt, its revisions and notes,** not a summary of the changes.
  - **Prompt:** quote the message that started the work verbatim. Mark cuts with `[...]`, and cut
    anything private, security-sensitive or unrelated; the repo is public. For a scheduled run, name
    the task or skill. If the prompt is unclear alone or the PR only covers part of it, add a line
    saying so.
  - **Revisions:** summarize each later request that changed the outcome, in order, one short bullet
    each. Skip approvals and housekeeping such as branch names. Omit if empty.
  - **Notes:** only what the prompt and diff can't show: findings, deviations, deferred work, and
    what wasn't built or tested. Omit if empty. Don't list passing checks.
- **Local sessions:** don't commit or push. Make the edits, summarize the diff, and leave
  committing to TJ.
- **Remote sessions** (`CLAUDE_CODE_REMOTE=true`): commit to a `tj-auto/<topic>` branch and open a
  draft PR, even if the session was assigned a `claude/*` branch. Never push to `main`. The cloud
  VM is Linux, so iOS / Kotlin-Native tasks can't run there; say so in the PR instead of skipping
  them silently.

## Rules

These are agent specific rules. Human-facing contribution rules
(PR splitting, comment hygiene, authorship) live in [CONTRIBUTING.md](CONTRIBUTING.md); read it too.

**Before touching `data/*`, read [data/core/AGENTS.md](data/core/AGENTS.md).** It has the
data-layer rules (MultipleEntitySaver, DAOs, writes, SavedState) with the implementation to copy for
each.

**Scope**

- **Stay in the layer you were asked to work in.** A data-layer pass touches no UI or ViewModel
  code. Defer anything speculative.
- **One refactor per change.** A mechanical refactor lands on its own, before the feature that
  motivated it.
- **A "why" question isn't a request to change anything.** Explain; don't edit.
- **No new conventions on autonomous runs.** Copy the nearest existing pattern. If a new
  cross-cutting mechanism seems needed, propose it in your summary instead of building it.

**Design**

- **Solve new problems with the types you already have.** Before adding classes, check whether an
  existing model already carries what you need.
- **Fold redundant types into what exists.** No interface with a single implementation, no
  capability flag every implementation would set, no pass-through wrapper. A type that could be a
  lambda should be a lambda. Utilities with a real seam stay an interface plus an implementation.
- **Don't leak a concern into a lower or shared layer.** `data:*` modules take no UI or Compose
  resource dependencies. Feature-only classes stay `internal` to their feature. Platform quirks stay
  in the module that owns them.
- **One concern in one place.** Don't split one responsibility across two components.
- **Use `expect`/`actual` only for real platform divergence.** Never for something
  `Platform.current` or common code can answer.
- **Context parameters are for access control** (e.g. `AuthSessions`). Pass everything else
  explicitly.
- **Composition locals are for config** (e.g. `MediaConfig`), not scaffold geometry.

**Naming**

- Drop needless prefixes, keep names consistent with related types, and use plural table names.
- Agree on a name before refactoring to it.

**Build-enforced**

Custom ktlint rules in [`build-logic/ktlint-rules`](build-logic/ktlint-rules) run as part of
`./gradlew spotlessCheck`. You can't autocorrect them away:

| Rule | Enforces |
|---|---|
| `heron:dao-reactive-reads` | A `@Dao` `SELECT` returns a `Flow` and isn't `suspend`. Writes are exempt. |
| `heron:entity-saver-shape` | `MultipleEntitySaver` only exposes `add`, `remove` and `flushPendingOperations`. Each `add`/`remove` appends one entity to a `LazyList`. Triage belongs in the flush, and intent is expressed with entities (e.g. stubbed sentinels), not new operations. |
| `heron:no-scope-on-impl` | `@Inject` classes carry no `@SingleIn`. Scope goes on the provider in `di/Bindings.kt`. |
| `heron:no-composable-modifiers` | No `@Composable` `Modifier` extensions and no `Modifier.composed { }`. Build modifiers from `Modifier.Node` elements. |

Rule tests: `./gradlew -p build-logic :ktlint-rules:test`.

[compose-rules](https://mrmans0n.github.io/compose-rules/rules/) runs in the same task as
`compose:*`. Its config is in [`.editorconfig`](.editorconfig); suppress a deliberate exception with
`@Suppress("ktlint:compose:<rule-id>")`.

## Don't hand-edit / generated

- **`data/lexicons`** ATProto bindings are generated by the Ozone lexicon plugin
  (`ozoneLexiconGenerator`) — regenerate, don't edit by hand.
- **iOS signing & `iosApp.xcodeproj/project.pbxproj` patching**, `aps-environment` flipping, and the
  Kotlin/Native devirtualization compiler flag are deliberate CI/build concerns documented in
  [README · iOS publishing notes](README.md#ios-publishing-notes) — don't "fix" them casually.
- **`**/build/**`** output and `.hprof` heap dumps are not source.

## Pointers

- Deep dives: [Architecture](README.md#architecture) · [Dependency Injection](README.md#dependency-injection)
  · [Navigation](README.md#navigation) · [State production](README.md#state-production)
  · [Building](README.md#building)
- Upstream libraries that shape the code: [Metro](https://github.com/ZacSweers/metro) (DI) ·
  [Mutator](https://github.com/tunjid/Mutator) (state) · [Tiler](https://github.com/tunjid/Tiler)
  (paging) · [treeNav](https://github.com/tunjid/treeNav) (navigation) ·
  [Ozone](https://github.com/christiandeange/ozone) (ATProto) ·
  [Composables](https://github.com/tunjid/composables) (UX).
