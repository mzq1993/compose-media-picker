# Compose Media Picker

[![CI](https://github.com/mzq1993/compose-media-picker/actions/workflows/ci.yml/badge.svg)](https://github.com/mzq1993/compose-media-picker/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-6.0%2B-3DDC84.svg)](https://developer.android.com)

A production-oriented photo and video picker built with Jetpack Compose.
It handles Android media permissions, Android 14 partial access, camera capture, the
system Photo Picker, localized UI, video thumbnails and a
selected-only multi-item preview.

<p align="center">
  <a href="docs/images/picker-photos.png"><img src="docs/images/picker-photos.png" width="48%" alt="Photo grid with multi-selection and the header Preview action"></a>
  <a href="docs/images/picker-videos.png"><img src="docs/images/picker-videos.png" width="48%" alt="Video grid with thumbnails and the header Preview action"></a>
</p>

<p align="center">
  <a href="docs/images/picker-source.png"><img src="docs/images/picker-source.png" width="48%" alt="Camera and system picker source sheet without a file option"></a>
  <a href="docs/images/picker-permission.png"><img src="docs/images/picker-permission.png" width="48%" alt="Android 14 partial media access"></a>
</p>

<p align="center">
  <sub>Photo and video selection &nbsp;·&nbsp; Capture sources &nbsp;·&nbsp; Android 14 partial access</sub>
</p>

[中文说明](README.zh-CN.md)

## Features

- Compose-first dialog hosted directly by `rememberMediaPickerLauncher`.
- Photos and videos in one picker.
- Grid browsing backed by `MediaStore`, with an `All / Photos / Videos` tab set.
- Camera capture through a scoped `FileProvider` URI; no storage permission is needed for capture.
- System Photo Picker fallback for denied or unavailable gallery access.
- Android 6-12, Android 13, and Android 14+ permission handling.
- Android 14 "selected photos and videos" partial-access state with an explicit improvement flow.
- Hard selection limits on grid taps and on results returned by system pickers.
- Optional initial selection, minimum selection and configurable media-kind support.
- Rounded tab indicators, responsive grids across aspect ratios, safe drawing insets and RTL support.
- Coil image loading with placeholders and crossfade.
- Custom bounded-concurrency video thumbnail loader with a disk cache.
- Selected-only preview:
  - tap a selected thumbnail or the eye-icon **Preview** action in the header to open it;
  - single taps on the grid only select or deselect;
  - images support pinch-to-zoom;
  - videos autoplay only for the visible page;
  - horizontal swipe moves through the complete selection.
- Eleven UI locales: English, Simplified Chinese, Traditional Chinese, Arabic, German,
  Spanish, French, Japanese, Korean, Portuguese and Russian.

## Requirements

- `minSdk 23`
- `compileSdk 36` in this repository
- Java 17
- Jetpack Compose
- AndroidX Activity Result APIs

## Installation

The project is published on JitPack:

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}
```

```kotlin
// app/build.gradle.kts
dependencies {
    implementation("com.github.mzq1993:compose-media-picker:v0.1.2")
}
```

You can also use the source module directly:

```kotlin
dependencies {
    implementation(project(":media-picker"))
}
```

## Quick start

`rememberMediaPickerLauncher` registers every required activity-result callback and hosts
the picker overlay while it is open. Call `launch()` from a Compose click handler.

```kotlin
@Composable
fun MediaPickerExample() {
    var selectedItems by remember { mutableStateOf<List<MediaPickerItem>>(emptyList()) }

    val picker = rememberMediaPickerLauncher(
        config = MediaPickerConfig(
            maxSelection = 9,
            minSelection = 1,
            allowedKinds = setOf(
                MediaKind.Image,
                MediaKind.Video,
            ),
        ),
        onResult = { result ->
            selectedItems = result.items
            // result.accessState is Full, Partial, Denied or NotRequired.
        },
        onDismiss = {
            // The user left without confirming.
        },
    )

    Button(onClick = picker::launch) {
        Text("Open picker")
    }

    Text("${selectedItems.size} selected")
}
```

The library's manifest merges its permissions, so the host app usually does not need to
declare media permissions again. Camera capture uses an external camera activity; the picker
does not require `android.permission.CAMERA` unless your app uses the camera itself.

## Returned data

Confirmation emits one `MediaPickerResult`:

```kotlin
data class MediaPickerResult(
    val items: List<MediaPickerItem>,
    val accessState: MediaAccessState,
)

data class MediaPickerItem(
    val id: String,
    val uri: Uri,
    val kind: MediaKind,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMillis: Long?,
    val width: Int?,
    val height: Int?,
    val dateAddedMillis: Long,
)
```

- Selection order is preserved in `items`.
- `accessState` reports `Full`, `Partial`, `Denied` or `NotRequired`.
- `uri` is the provider URI to pass to `ContentResolver`, Coil, Media3 or a file viewer.
- Persist/copy the selected content immediately when it must live beyond the current
  activity lifecycle. Photo Picker and transient grants are not a permanent file API.
  For durable storage, stream the URI into app-owned storage with `ContentResolver.openInputStream`.
- Do not assume that a URI is a `file://` path. This library intentionally uses content URIs.

### Selection limits

`MediaPickerConfig` validates and enforces these limits:

| Option | Default | Behavior |
| --- | --- | --- |
| `maxSelection` | `9` | Grid taps and system Photo Picker results are capped. Extra system-picker items are discarded with a visible limit message. |
| `minSelection` | `1` | Confirmation is blocked with a message until enough items are selected. Set to `0` for an optional picker. |
| `initialSelection` | `emptyList()` | Restores a caller-owned selection and validates it against `maxSelection`. |
| `allowedKinds` | Images and videos | Controls available tabs, permissions and system picker modes. |
| `maxMediaItems` | `10_000` | Catalog query cap; it is not a selection limit. |
| `gridColumns` | automatic | Optional fixed column count from 1 to 8. |
| `allowCamera` | `true` | Enables photo/video capture for enabled kinds. |
| `autoRequestMediaPermission` | `true` | Requests media access when the picker opens. |
| `showSelectionNumbers` | `true` | Shows the selection index in the top-right check control. |

Use `maxSelection = 1` for a single-item picker. The library automatically uses the
single-item system Photo Picker contract in that mode.

## Permission behavior

The bundled manifest declares:

```xml
<uses-permission android:name="android.permission.READ_MEDIA_IMAGES" />
<uses-permission android:name="android.permission.READ_MEDIA_VIDEO" />
<uses-permission android:name="android.permission.READ_MEDIA_VISUAL_USER_SELECTED" />
<uses-permission
    android:name="android.permission.READ_EXTERNAL_STORAGE"
    android:maxSdkVersion="32" />
```

Runtime behavior:

- **Android 6-12:** requests `READ_EXTERNAL_STORAGE`.
- **Android 13:** requests `READ_MEDIA_IMAGES` and/or `READ_MEDIA_VIDEO`.
- **Android 14+:** supports full access and partial selected-photo access. Partial access is
  shown explicitly, with an action to let the user select more media.
- **Denied:** the system Photo Picker remains available where supported, and the UI routes
  permanent denial to app settings.
This project does **not** request `MANAGE_EXTERNAL_STORAGE` and does not attempt to bypass
scoped storage.

## Preview behavior

- A single tap on a media tile only changes selection. It never opens preview.
- A single tap on the top-right selection control only changes selection.
- Preview is available only after at least one item is selected.
- The header's eye-icon **Preview** action and selected thumbnails open every selected item,
  independent of the current tab.
- Preview controls use a close action on the left and the selection toggle on the right.
- There are no bottom previous/next controls. Swipe horizontally through the selected items.
## Build and test

```bash
./gradlew :sample:assembleDebug
./gradlew :media-picker:testDebugUnitTest
./gradlew :media-picker:compileDebugAndroidTestKotlin
./gradlew :media-picker:lint
```

Run instrumentation tests on a connected device or emulator:

```bash
./gradlew :media-picker:connectedDebugAndroidTest
```

The sample app is in [`sample`](sample). The reusable library and its public API are in
[`media-picker`](media-picker).

## Project layout

```text
media-picker/
  src/main/java/io/github/mzq1993/mediapicker/   # public API and Compose UI
  src/main/res/                                # localized strings and FileProvider paths
  src/test/                                    # JVM tests
  src/androidTest/                             # Compose instrumentation tests
sample/                                        # runnable sample application
.github/workflows/ci.yml                       # hosted build, unit tests and lint
```

## Known limitations

- Android media access and thumbnail behavior differ between OEMs and OS versions.
- A missing system photo picker or camera activity is reported through the picker UI.
- Very large libraries are queried up to `maxMediaItems`; selection remains independently capped
  by `maxSelection`.

## License

Apache License 2.0. See [LICENSE](LICENSE).
