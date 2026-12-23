# StreamSound / SaltPlayer Android

自托管音乐串流系统与 Android 音乐播放器：客户端以 [SaltPlayerSource](https://github.com/Moriafly/SaltPlayerSource) 为功能参考，使用 SaltUI 与 media-kit 实现本地播放，并通过内置的 StreamSound 服务端进行远程音乐库浏览与串流播放。

## 项目结构

```
StreamSound/
├── app/                     # Android 客户端（Jetpack Compose + SaltUI + Media3）
├── shared/                  # 客户端与服务端共享的 Kotlin 序列化 DTO 与路径常量
├── server/                  # StreamSound 服务端（Kotlin + Ktor）
├── integration/
│   └── media-kit/           # 集成的 Moriafly media-kit 源码模块
├── gradle/                  # 版本目录与 Gradle Wrapper
├── build.gradle.kts
├── settings.gradle.kts
└── gradle.properties
```

参与构建的模块为 `:app`、`:shared`、`:media-kit`（`integration/media-kit`）与 `:server`（`server`）。

## 功能

### 本地播放（对齐 Salt Player）

- 扫描 MediaStore 与自定义文件夹中的本地音频，支持时长下限与隐藏歌曲/文件夹过滤
- 首页分类：歌曲、专辑、艺术家、文件夹、歌单、远程
- 排序（标题/艺术家/专辑/时长/年份/大小）、搜索
- 完整播放控制：播放/暂停、上一首/下一首、随机、循环（关/列表/单曲）、倍速与音调（0.5x–2.0x）、淡入淡出、定时关闭（分钟/播完当前曲目）
- 队列管理：下一首播放、添加到队列、队列查看/跳转/移除
- 均衡器与低音增强（Android Equalizer / BassBoost，预设与自定义频段）
- 歌词：LRC 解析、多标签、offset、逐行同步高亮、点击跳转、歌词编辑与本地/远程缓存、歌词样式设置
- 封面：内嵌封面、同目录封面文件、MediaStore 缩略图、远程封面缓存
- 歌单、收藏、播放历史
- 歌曲信息、隐藏歌曲、自定义文件夹、缓存清理
- 主题：跟随系统/浅色/深色、8 种强调色、Android 12+ 动态取色、多语言（复用 SaltPlayerSource 翻译资源）
- 媒体通知栏与锁屏控制（Media3 MediaSessionService）、耳机拔出暂停、保持屏幕常亮

### 远程服务器（StreamSound）

- 设置中管理多个 StreamSound 服务器（地址、令牌、连接测试、编辑、删除、切换）
- 远程音乐库快照拉取与本地缓存、离线查看、手动重新扫描
- 首页“远程”标签页按服务器浏览曲目并串流播放
- 自定义 Media3 DataSource 解析 `streamsound://` URI，为串流请求注入鉴权头
- 远程封面与歌词按需拉取并缓存

## 构建

要求：JDK 21、Android SDK（compileSdk 37，minSdk 24）。首次构建前创建 `local.properties`（不要提交）：

```properties
sdk.dir=/path/to/android-sdk
```

```bash
# Android 调试包
./gradlew :app:assembleDebug
# 输出：app/build/outputs/apk/debug/app-debug.apk

# 启动 StreamSound 服务端（默认 0.0.0.0:8080）
./gradlew :server:run

# 运行服务端测试
./gradlew :server:test
```

## StreamSound 服务端

### 运行配置

通过环境变量配置：

| 环境变量 | 说明 | 默认值 |
| --- | --- | --- |
| `STREAMSOUND_MUSIC_DIR` | 音乐目录 | `~/Music` |
| `STREAMSOUND_CACHE_DIR` | 元数据/封面缓存目录 | `~/.streamsound/cache` |
| `STREAMSOUND_NAME` | 服务端显示名称 | `StreamSound` |
| `STREAMSOUND_TOKEN` | 访问令牌，留空表示不鉴权 | 空 |
| `STREAMSOUND_HOST` | 监听地址 | `0.0.0.0` |
| `STREAMSOUND_PORT` | 监听端口 | `8080` |

示例：

```bash
STREAMSOUND_MUSIC_DIR=/music STREAMSOUND_TOKEN=secret ./gradlew :server:run
```

### HTTP API

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/` | 服务说明文本 |
| GET | `/api/health` | 健康检查，返回服务名、版本、曲目数（无需鉴权） |
| GET | `/api/library` | 音乐库快照（需要鉴权，若配置了 Token） |
| POST | `/api/rescan` | 重新扫描音乐目录并返回最新快照（需要鉴权） |
| GET | `/api/tracks/{id}/stream` | 音频串流，支持 Range 请求（206 / 416） |
| GET | `/api/tracks/{id}/cover` | 曲目封面 |
| GET | `/api/tracks/{id}/lyrics` | 曲目歌词 |

鉴权方式：`Authorization: Bearer <token>`、`X-StreamSound-Token: <token>` 或 `?token=<token>`。

## 远程播放快速开始

1. 启动服务端：
   ```bash
   STREAMSOUND_MUSIC_DIR=/path/to/music STREAMSOUND_TOKEN=secret ./gradlew :server:run
   ```
2. 安装并打开 Android 客户端：`./gradlew :app:installDebug`（或直接安装 `app-debug.apk`）。
3. 进入 设置 → 远程服务器 → 添加服务器，填写地址（如 `http://192.168.1.10:8080`）与令牌 `secret`。
4. 在首页切换到“远程”标签页，点击刷新/重扫后即可播放远程曲目。

客户端播放远程曲目时使用 `streamsound://server/{serverId}/track/{remoteId}` 本地虚拟 URI，由 `StreamSoundDataSource` 解析为服务端 `/api/tracks/{id}/stream` 并自动附加鉴权头与超时设置。

## 架构说明

- **播放服务**：`PlaybackService`（`MediaSessionService`）持有 ExoPlayer，负责持久化并恢复队列、媒体通知、音频焦点与唤醒锁；`PlayerConnection` 通过 `MediaController` 与界面同步状态。
- **远程数据源**：`SongMapper` 将 `Song` 序列化进 `MediaItem` 附加信息；`StreamSoundDataSource` 根据服务器存储配置解析流地址并附加 `Authorization: Bearer` 头。
- **数据仓库**：`LibraryRepository`（本地扫描与过滤）、`PlaylistRepository`（歌单/收藏/历史）、`RemoteRepository`（服务器与快照）、`LyricsRepository`、`CoverLoader`。
- **设置存储**：`SettingsStore`、`RemoteServerStore` 基于 SharedPreferences + StateFlow。
- **服务端**：`LibraryScanner` 递归扫描并缓存元数据/封面，`RangeSupport` 处理 HTTP Range 串流，Ktor 提供 API。

## 许可证与致谢

- 翻译与功能参考来自 Moriafly Salt Player（SaltPlayerSource）
- UI 组件：[SaltUI](https://github.com/Moriafly/SaltUI)（Apache-2.0）
- 媒体能力：[media-kit](https://github.com/Moriafly/media-kit)（LGPL-2.1）与 AndroidX Media3 / ExoPlayer（Apache-2.0）
- 服务端：Kotlin + Ktor + jaudiotagger
- StreamSound 服务端遵循 Mozilla Public License 2.0（见 `LICENSE`）
