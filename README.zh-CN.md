# Compose Media Picker

[![CI](https://github.com/mzq1993/compose-media-picker/actions/workflows/ci.yml/badge.svg)](https://github.com/mzq1993/compose-media-picker/actions/workflows/ci.yml)
[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)](LICENSE)

一个使用 Jetpack Compose 实现的 Android 图片和视频选择器，处理了相机拍摄、系统
Photo Picker、Android 媒体权限、Android 14 部分照片授权、国际化、视频缩略图和
已选媒体的连续预览。

<p align="center">
  <a href="docs/images/picker-photos.png"><img src="docs/images/picker-photos.png" width="48%" alt="图片多选、已选状态与顶部预览入口"></a>
  <a href="docs/images/picker-videos.png"><img src="docs/images/picker-videos.png" width="48%" alt="视频分类、缩略图与顶部预览入口"></a>
</p>

<p align="center">
  <a href="docs/images/picker-source.png"><img src="docs/images/picker-source.png" width="48%" alt="不含文件选项的拍照与系统选择弹窗"></a>
  <a href="docs/images/picker-permission.png"><img src="docs/images/picker-permission.png" width="48%" alt="Android 14 部分照片授权"></a>
</p>

<p align="center">
  <sub>图片与视频选择 &nbsp;·&nbsp; 拍摄与系统选择 &nbsp;·&nbsp; Android 14 部分访问</sub>
</p>

[English README](README.md)

## 功能

- 通过 `rememberMediaPickerLauncher` 直接嵌入 Compose 页面，无需额外页面路由。
- 图片、视频统一选择；全部、图片、视频分类页签，不提供文件选项。
- MediaStore 本地媒体浏览。
- 支持系统相机拍照和录像，使用 FileProvider，不需要存储权限。
- 支持系统 Photo Picker，包括媒体权限被拒绝或部分授权时的降级路径。
- Android 6-12、Android 13、Android 14+ 分版本权限处理；支持 Android 14 部分访问。
- 限制最大/最小选择数量，对主页点选和系统选择器返回结果都做强制限制。
- 支持初始选中项、允许类型、相机开关、网格列数等配置。
- 图片加载使用 Coil，并提供占位和淡入过渡；视频缩略图使用有并发上限和磁盘缓存的加载器。
- 已选媒体才可预览：点击已选缩略图或顶部“选择素材”右侧带眼睛图标的“预览”打开完整已选集合。
- 网格单点只做选择/取消选择，不跳转预览。
- 预览页支持左右滑动切换，图片支持双指缩放，视频仅当前页播放。
- 明确处理状态栏、导航栏、手势区域、横竖屏及不同宽高比。
- 支持 11 种界面语言，并支持 RTL 布局。

## 环境要求

- `minSdk 23`
- 仓库当前使用 `compileSdk 36`
- Java 17
- Jetpack Compose

## 安装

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

也可以直接把 `media-picker` 模块加入自己的工程。

## 快速接入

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
            // result.accessState: Full / Partial / Denied / NotRequired
        },
        onDismiss = {
            // 用户未确认并关闭
        },
    )

    Button(onClick = picker::launch) {
        Text("选择图片或视频")
    }
}
```

## 返回数据

确认后返回 `MediaPickerResult`，其中：

- `items` 保持用户的选择顺序；
- 每一项包含 `id`、`uri`、`kind`、文件名、MIME、大小、视频时长、宽高和添加时间；
- `uri` 是标准 content URI，可直接交给 `ContentResolver`、Coil 或 Media3；
- `accessState` 返回当前媒体授权状态。

URI 授权通常是临时授权。如果业务需要在当前页面生命周期之后继续使用媒体，请及时通过
`ContentResolver.openInputStream` 把内容复制到应用私有目录，或者重新选择媒体。不要把 URI
转换成 `file://` 路径。

## 数量限制

- `maxSelection` 默认 `9`：网格点选和 Photo Picker 返回结果都会被限制。
- `minSelection` 默认 `1`：数量不足时不能点击“完成”。
- `initialSelection`：恢复调用方已有的选中项，并校验不超过 `maxSelection`。
- `maxMediaItems` 默认 `10000`：媒体列表查询上限，不是选择数量上限。
- `allowedKinds`：控制图片、视频页签以及权限请求范围。
- `gridColumns`：可固定 1 至 8 列，不传时按屏幕宽度自适应。

如果只需要单选，设置 `maxSelection = 1`，库会自动使用单选的系统 Photo Picker 契约。

## 权限行为

库 manifest 会自动合并媒体权限，包括 Android 13 的 `READ_MEDIA_IMAGES`、
`READ_MEDIA_VIDEO`、Android 14 的 `READ_MEDIA_VISUAL_USER_SELECTED`，以及旧版本使用的
`READ_EXTERNAL_STORAGE`。

- Android 6-12 请求 `READ_EXTERNAL_STORAGE`；
- Android 13 请求图片和/或视频权限；
- Android 14 支持完整访问和部分访问，并提供“选择更多”的系统授权入口；
- 项目不申请 `MANAGE_EXTERNAL_STORAGE`，不绕过 scoped storage。

## 预览交互

- 网格单点只选择/取消选择，不打开预览；
- 右上角圆形选择控件也只改变选择状态；
- 只有已选媒体可以预览；
- 点击已选缩略图或顶部“选择素材”栏最右侧带眼睛图标的“预览”按钮，会打开全部已选媒体，不受当前分类页签限制；
- 预览顶部左侧关闭、右侧选择，底部不再提供左右切换按钮；
- 横向滑动切换已选媒体。

## 构建和测试

```bash
./gradlew :sample:assembleDebug
./gradlew :media-picker:testDebugUnitTest
./gradlew :media-picker:compileDebugAndroidTestKotlin
./gradlew :media-picker:lint
./gradlew :media-picker:connectedDebugAndroidTest
```

## 许可证

Apache License 2.0，详见 [LICENSE](LICENSE)。
