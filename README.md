# VHAqq

用 Jetpack Compose 接管 **QQ（NT 架构，`com.tencent.mobileqq`）** 官方界面的 LSPosed 模块。
同一个 APK 既是 **独立 App**（不装模块也能打开预览界面），也是 **LSPosed 模块**（在 QQ 进程内挂载自写 Compose 界面，数据来自 QQ 内核 / QRoute）。

> 模块 ID / 包名：`io.github.vahuaer.vahqq`
> 当前版本：`0.9.11`（versionCode `27`）
> 宿主基线：QQ **9.3.75**（实测环境 Android 14+ / LSPosed，libxposed API 102）

---

## 原作者与来源声明（请务必保留）

本项目 **不是从零原创**，而是基于以下开源项目修改而来的衍生作品：

| 角色 | 项目 / 作者 | 来源 |
|---|---|---|
| **原项目（ModernQQ）** | **HaperWu** | <https://github.com/HaperWu/ModernQQ> |
| **上游原项目（Material3 TIM）** | **linx3141** | <https://github.com/linx3141/Material3Tim> |
| **本修改版（VHAqq）维护者** | **VAHua** | <https://github.com/VAHua/VHAqq> |

- **VHAqq**（包名 `io.github.vahuaer.vahqq`）由 **VAHua** 基于 **HaperWu/ModernQQ** 修改并重新打包，仅用于问题修复与个人维护。
- **ModernQQ** 的架构、双 UI 体系（Material 3 Expressive / Miuix）与 QQ/TIM 内核桥接原始实现来自 **HaperWu**；其又 fork 自 **linx3141** 的 **Material3Tim**。
- 本项目所有代码同样以 **GPL-3.0** 发布，详见仓库根目录 [LICENSE](LICENSE)。再分发时请保留原作者署名、来源链接与本许可证说明。
- 界面设计参考 [KernelSU Manager](https://github.com/tiann/KernelSU)（GPL-3.0）与 [Miuix](https://github.com/miuix-kotlin-multiplatform/miuix)（Apache-2.0）；图标字体为 Google Sans Flex（SIL OFL 1.1）。

### VHAqq 相对 ModernQQ 0.9.4 的修改

- 修复模块自建通知与 QQ / HMS 原生推送重复、通知图标异常的问题（统一交给 QQ 原生推送）。
- 相册选图后支持发送前确认，并可调用 QQ 自带图片编辑器（裁剪 / 涂鸦 / 马赛克 / 文字）。
- 预测性返回默认开启，修复系统返回手势动画丢失。
- 相机拍照 / 录像写入 MediaStore 的临时文件，在复制进缓存后自动删除。
- 修复第三方 ARK 分享卡片、小程序链接打不开的问题。
- 聊天图片查看器支持左右滑动切换上一张 / 下一张图片，并新增九宫格「聊天图片」列表。
- 修复聊天界面返回直接退出 QQ 的问题（返回键/手势多层兜底 + 去重）。
- 超长 / 超宽图片放大时改用区域解码按原始像素绘制，解决放大模糊失真。
- 语音消息改用应用内 `MediaRecorder` 录制后转码发送，不再依赖系统录音机；交互对齐 QQ「按住说话，松开发送」。
- 图片查看器（左右滑动 / 九宫格）会按游标拉取当前会话完整历史图片，不再只限已加载的当前页。
- 取消模块自带的「示例页面」页面预览功能。
- 移除「进入原生 QQ 页面」入口（切换原生界面冗余且耗电）。
- 系统返回补全页面退出过渡动画（旧式返回不再瞬间跳到终点）。
- 修复「xxx加入了群聊」等 JSON 灰条显示为「[系统消息]」的问题（直接解析 `JsonGrayTipElement.jsonStr` 的 items）。
- 修复 QQ 邮箱提醒（`com.tencent.template.public` / mail）卡片点击打不开的问题，并补全更多卡片跳转字段。
- 重绘应用图标：紫蓝渐变背景 + 白色聊天气泡 + VH 字母（自适应图标 / 单色主题图标 / 启动页图标同步更新）。
- 图片查看器历史上拉/完整列表改走聊天页同款 `loadOlderMessages` 分页链路，并同时收集历史**视频**；左右滑动与「聊天图片与视频」九宫格均包含图片与视频，视频页可点击播放。
- 输入栏改为 QQ 同款语音切换：普通模式左侧麦克风按钮，点击切到「按住 说话」模式（左侧变键盘图标、中间为按住说话条，松开发送、取消丢弃）。
- 修复会话列表在聊天仅含灰条/系统通知（如入群提示、水花提示）时显示「[无消息]」：后台用内核取最新消息生成摘要并缓存刷新。
- 「按住 说话」录音浮层改为 QQ 同款：顶部语音波形气泡 + 底部「取消 / 滑到这里 转文字」胶囊 + 「松开 发送」条；按下、跨区、松手均有震动反馈；滑到「转文字」松手会调用 QQ 内核 `translatePtt2Text` 转成文字发送并撤回原语音（失败自动保留原语音）。
- 直接点击聊天视频改为进入可左右滑动的图片/视频混合查看器并定位到该视频页（与从图片滑到视频一致），点视频页播放按钮再进入全屏播放页。
- 修复图片查看器（左右滑动 / 查看所有图片）退出后仍持续跑流量：历史扫描不再批量触发内核缩略图/原图/语音/视频/头像/卡片/表情等下载，映射阶段抑制全部下载副作用；退出查看器立即取消历史分页等待、断开在途 HTTP 原图下载并停止轮询；滑动时仅当前页按需加载原图，切页/滑走即取消该页请求。
- 按住说话录音浮层视觉升级：渐变暗色蒙层、渐变气泡 + 呼吸光晕、双波叠加动态波形、录音计时条，底部「取消 / 滑到这里 转文字」悬浮胶囊与「松开 发送」胶囊带弹性放大与配色过渡动画。
- 应用包名改为 `io.github.vahuaer.vahqq`，模块名改为 **VHAqq**。

---

## 两套 UI

同一份 Screen / ViewModel / 数据层，两套视觉实现，由 `LocalUiMode` 分发：

| 模式 | 实现文件 | 组件来源 |
|---|---|---|
| **M3E**（Material 3 Expressive） | `*Material.kt` | `ui/component/material/`，Compose Material3 + 自绘 Expressive 弹窗/菜单 |
| **Miuix** | `*Miuix.kt` | `ui/component/miuix/`，Miuix 0.9.5-beta03（含 glass 系列） |

主题支持莫奈取色（MaterialKolor 6.0.0）与手选配色；两套 UI 可在设置里随时切换。

---

## 安装与启用

1. 设备已 root 并安装 **LSPosed**（libxposed API 102）。
2. 安装 `VHAqq-v0.9.11.apk`（或从 Releases 下载）。
3. 打开 LSPosed → 模块 → 勾选 **VHAqq** → **作用域只勾 `QQ`（`com.tencent.mobileqq`）** → 启用模块。
4. **强制停止 QQ 并重新打开**：

   ```bash
   adb shell am force-stop com.tencent.mobileqq
   adb shell am start -n com.tencent.mobileqq/com.tencent.mobileqq.activity.SplashActivity
   ```

5. 首次进入若仍是 QQ 原生界面，确认作用域、QQ 是否已登录（登录页不挂载 UI）、模块是否加载（`logcat` 关键字 `ModernQQ` / `VHAqq`）。

> 独立 App 形态（不启用模块）：直接打开 APK 即可预览界面，数据为内置示例；不装 QQ 也不会崩。

---

## 构建

需要 **JDK 21**（`gradle.properties` 中默认写了 Linux JDK 路径，换机器时请修改 `org.gradle.java.home` 或用 `-Dorg.gradle.java.home=...` 覆盖）。

```bash
# 调试包
./gradlew :app:assembleDebug --console=plain

# 发布包（输出 app/build/outputs/apk/release/app-release.apk）
./gradlew :app:assembleRelease --console=plain
```

技术栈：Kotlin 2.4.21 / AGP 9.4.x / Gradle 9.7.x / Compose BOM 2026.11.01 / Miuix 0.9.5-beta03 / minSdk 26。

---

## 功能状态

**P0 — 已完成（QQ 宿主下可用）**

| 模块 | 内容 |
|---|---|
| 会话 | 首页消息列表、会话分组、下拉刷新、通知角标/未读跳转、DataLine 设备会话、会话事件标签与事件跳转 |
| 聊天 | 聊天详情、文本/图片/文件发送、引用、删除、单条转发、+1（复读）、首帧预览、滑动引用、双击加一、聊天顶栏头像 |
| 消息类型 | 图片（原图/长图/超长图/动图）、语音（应用内录制 / 播放 / 听筒扬声器切换）、贴纸与收藏表情、超级表情与 QQ 小黄脸、ARK 卡片、合并转发记录 |
| 群 | 群文件、群管理、群成员、群公告、群助手 |
| 联系人 | 用户资料页、好友管理、新的朋友、加好友 / 加群 / 扫一扫 |
| 系统 | 全局搜索、系统通知（交给 QQ 原生推送）、聊天设置、原生 QQ 页面入口 |
| UI | M3E + Miuix 双实现、Expressive 弹窗与预测性返回、Launcher3 悬浮底栏、莫奈取色 |

**已知限制**

- 部分二级页（我的收藏 / 钱包 / 服务 / 标签 / 公众号 / 表情包等）依赖宿主接口，部分仍为示例或占位数据。
- 混淆名随 QQ 版本变化，桥接按「接口优先 + 签名扫描 + 分层回退」实现；升级 QQ 后若某能力失效需补扫描规则。
- 登录前不挂载 UI：QQ 的 `SplashActivity` 同时是登录页，未登录时保持原生界面并低频重试。

---

## 目录结构

```
app/src/main/java/io/github/vahuaer/vahqq/
├── xposed/                  # 宿主侧：模块入口、QQ 桥接、Activity 接管、版本适配
│   ├── ModernQQModule.kt     # LSPosed 入口（libxposed 102）、主进程过滤、宿主版本日志
│   ├── QqUiHook.kt           # SplashActivity 生命周期挂载、登录守卫、返回键/ActivityResult 接管
│   ├── QqBridge.kt           # 内核/QRoute/SSO 桥接实现（失败返回 false/null）
│   ├── QqCompat.kt           # QQ 版本适配：接口优先 + 签名扫描 + 分层回退
│   ├── HostPaths.kt          # 宿主包名 / FileProvider / 落盘候选目录 / 模块包名
│   ├── UiHost.kt             # 宿主侧注册 Qq*Source，把真实数据接到 UI
│   └── ModuleContext.kt      # 模块 Resources / Theme 包装
├── data/
│   ├── model/                # Message / Content / Emoji 等纯数据模型
│   ├── source/               # AppDataSources 接口 + registry、LiveEvents
│   └── repository/           # 示例数据与内存仓库（LiveChats / LiveContacts）
├── ui/
│   ├── component/            # 共享组件：material/、miuix/、ime/、liquid/、AnimatedImage
│   ├── screen/               # 页面：xxxScreen.kt + xxxMaterial.kt + xxxMiuix.kt
│   ├── navigation3/          # Route 定义
│   └── ModernQQRoot.kt       # 导航入口与页面分发
└── MainActivity / service …
app/src/main/res/             # 字符串、主题、自适应图标
docs/                         # QQ 适配说明、历史变更记录、专题设计笔记
```

> 内部类名（如 `ModernQQRoot` / `ModernQQModule` / `QqBridge`）沿用原项目命名以便与上游对照；对外模块名、包名与模块 ID 已改为 **VHAqq / `io.github.vahuaer.vahqq`**。

---

## 文档

- [docs/QQ适配.md](docs/QQ适配.md)：QQ 与 TIM 的差异、适配策略、升级检查清单
- [docs/CHANGELOG-legacy.md](docs/CHANGELOG-legacy.md)：从上游继承的历史更新日志
- [HANDOFF.md](HANDOFF.md) / [TODO.md](TODO.md) / [DECISIONS.md](DECISIONS.md)：开发交接、待办与关键决策
- [LICENSE](LICENSE)：GPL-3.0

## 致谢

感谢 **HaperWu** 开源 ModernQQ，感谢 **linx3141** 开源 Material3Tim，以及 KernelSU Manager、Miuix、MaterialKolor 等开源项目的作者。
