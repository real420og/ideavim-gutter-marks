# IdeaVim Gutter Marks

Version 0.2.8 displays only marks local to the current file. Global marks `A-Z` are always excluded.

Experimental JetBrains plugin that displays IdeaVim marks directly in the editor gutter.

By default the plugin shows every mark it can read from IdeaVim:

- local marks: `a-z`
- automatic and special marks such as `.`, `^`, `'`, `"`, `[`, `]`, `<`, `>`

When several marks point to the same line, only one mark is rendered.

## Settings

Open:

```text
Settings → Tools → IdeaVim Gutter Marks
```

All groups are enabled by default. You can independently disable:

- local marks (`a-z`)
- automatic and special marks

The **Hide these marks** field disables individual characters while leaving their group enabled. Enter characters without separators, for example:

```text
.'"[]<>^
```

## Build

Requirements:

- JDK 21
- PhpStorm installed at `/Applications/PhpStorm.app`

The project compiles against your locally installed PhpStorm, so Gradle does not download a PhpStorm or IntelliJ IDEA `.dmg`.

```bash
./gradlew buildPlugin
```

The plugin ZIP will be created under:

```text
build/distributions/
```

## Install

1. Build the plugin.
2. Open PhpStorm or GoLand.
3. `Settings → Plugins → ⚙ → Install Plugin from Disk…`
4. Select the ZIP from `build/distributions/`.
5. Restart the IDE.

## Usage

Set and jump to user marks normally:

```vim
ma
mb

'a
`b
```

Automatic marks are managed by Vim/IdeaVim and appear automatically when IdeaVim exposes them through its mark service.

## Architecture

- `GutterMarksController` updates gutter highlighters for open editors and groups marks by line.
- `IdeaVimMarksReader` is the only class that knows about IdeaVim internals.
- `GutterMarksSettings` stores persistent application settings.
- `GutterMarksConfigurable` provides the JetBrains settings page.
- `MarkGutterRenderer` and `MarkIcon` use stable IntelliJ Platform editor APIs.

IdeaVim's plugin API is still evolving, so access to the mark service is isolated behind a reflection adapter. The reader probes all known compatible collection methods because some IdeaVim versions expose local and automatic marks separately.

## Current limitations

- Refreshes every 300 ms rather than subscribing to an IdeaVim mark-change event.
- Global marks `A-Z` are intentionally never rendered. The exact set of automatic marks depends on what the installed IdeaVim version exposes through its mark service.
- The reflection adapter may require a small update for a particular future IdeaVim release.
- This source package has not been executed against your exact PhpStorm/GoLand and IdeaVim versions.



## Using local GoLand instead

The generated plugin is not tied to PHP APIs. Its `plugin.xml` depends only on `com.intellij.modules.platform` and `IdeaVIM`, so the resulting plugin ZIP can be installed in both PhpStorm and GoLand when their platform versions are compatible.

To compile against GoLand instead, change one line in `build.gradle.kts`:

```kotlin
local("/Applications/GoLand.app")
```

This only changes the local IDE used as the compile-time platform.


## Build compatibility

The project uses Kotlin Gradle Plugin 2.3.20 and IntelliJ Platform Gradle Plugin 2.18.1 to compile against current PhpStorm 2025.3 builds that contain Kotlin metadata 2.3.x.


## Multiple marks on one line

Only one mark is rendered per line. Automatic and special marks have priority over local user marks (`a-z`); marks within the same group are selected alphabetically.
