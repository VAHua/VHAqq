# 关键决策记录

## 决策 1：在仓库根做干净 fork，上游 `Material3TIM/` 只读保留
- 背景：需求是「参考 Material3Tim 做 QQ 版」，上游是 TIM（`com.tencent.tim`）的完整实现，231 个源文件 / 77,846 行 Kotlin，`TimBridge.kt` 就有 22,601 行。
- 选择：`rsync -a --exclude build --exclude .gradle --exclude .git --exclude local.properties Material3TIM/ ./` 把工程提升到仓库根，改名后形成独立仓库；`Material3TIM/` 原样保留在 `.gitignore` 里当只读参考。
- 原因：改名的改动面极大（`material3tim` 1,618 处、`M3Tim` 38、`TimBridge` 120、`Tim*Source` 14 个类），如果就地改上游参考，以后既无法 diff 也无法回退，还会污染上游分析基线。
- 影响文件：仓库根全部（`tools/rename_to_modernqq.py` 是这次改名脚本，留档备查）

## 决策 2：Xposed 依赖必须包含 `implementation("io.github.libxposed:service:102.0.0")`
- 背景：模块装到设备、`modules_config.db` 三张表都写对了、`lspctl status` 也认作 installed+enabled，但 QQ 进程里**一行日志都没有**，`onModuleLoaded` 从不回调。
- 选择：
  ```kotlin
  compileOnly("io.github.libxposed:api:102.0.0")
  compileOnly("io.github.libxposed:annotation:1.0.0")
  implementation("io.github.libxposed:service:102.0.0")   // 带出 XposedProvider
  ```
- 原因：LSPosed 2.x 用清单里的 `<provider android:name="io.github.libxposed.service.XposedProvider" authorities="<applicationId>.XposedService">` 识别「新 API 模块」。该 provider 由 `service` artifact 的 AAR 清单合并进来。上游 Material3TIM 只 `compileOnly(api)`，所以直接照抄必挂（而且框架是**静默丢弃**，没有任何报错，极难排查）。对照模块 HMA（`com.tsng.hidemyapplist`）和用户的 `qqmoremd` 都有这个 provider。
- 验证：`aapt2 dump xmltree --file AndroidManifest.xml app/build/outputs/apk/release/app-release.apk | grep XposedProvider` → `exported=true`、`authorities="io.github.haperwu.modernqq.XposedService"`
- 影响文件：`app/build.gradle.kts:112-116`

## 决策 3：头像先走 `getWrapperSession().getAvatarService()`，再补 URL CDN 兜底
- 背景：两个独立故障叠加。①`IKernelService.getAvatarService()` 在 QQ 上返回混淆接口 `com.tencent.qqnt.kernel.api.h`（只有 `getAvatarPath` / `getGroupAvatarPath` 两个方法），实现类 `com.tencent.qqnt.kernel.api.impl.c` **没有** `getService()`，所以上游 `avatarService.getService()` 永远抛异常 → `nativeAvatarService = null` → 连下载都触发不了。②即使拿到原生服务，QQ 的 `getAvatarPath*` **只返回已落盘缓存**、从不下载；而 QQ 原生界面被我们接管后不再渲染头像，缓存必然为空。
- 选择：
  1. `QqCompat.nativeAvatarService(kernelService, classLoader)`（`QqCompat.kt:479`）三档回退：`kernel.getWrapperSession()` → `session.getAvatarService()` → 旧 `getService()` → 按返回类型在 kernel 上泛扫 getter。
  2. `QqBridge.avatarCdnPath()`（`QqBridge.kt:2307`）作为最后一档：用 `q1.qlogo.cn`（单聊，按 uin）/ `p.qlogo.cn`（群）直接拉图，落到 `cacheDir/modernqq_avatar/<md5(url)>.png`，完成后触发 `scheduleLiveChatsRefresh()`，本次调用返回 null（先显示字母占位）。
- 原因：内核通道依赖 QQ 内部状态（服务初始化时序、产品权限、混淆名），版本间差异大且失败时**静默返回空串**；CDN 地址是 QQ 自己的公开头像服务，匿名可取，与版本无关。两条腿都留着，内核命中就用内核（省流量、支持头像更换后的本地缓存），不命中就 CDN 兜底。
- 验证：`grep -a "avatarCdn: ok" logcat` 见 `u:1060 / u:2747277822 / u:1770946116 / u:2445076301 / u:2909288299 / g:961114239` 六条成功后，`loadRecentChats: avatars=5, c2cAvatars=4/5, groupAvatars=1/1`
- 影响文件：`app/src/main/java/io/github/haperwu/modernqq/xposed/QqCompat.kt:479`、`QqBridge.kt:2307-2365`（CDN 段）、`QqBridge.kt:2370/2562/2577/2602/2610`（各条取头像链路）、`QqBridge.kt:11384`（`ensureGroupAvatar` 的 `forceDownloadGroupAvatar` 改用 `nativeAvatarService`）

## 决策 4：`QqCompat` 分层回退，不再按混淆名猜方法
- 背景：`getRecentContactService()` 返回的 wrapper 上，上游按 `name=="a" && parameterCount==0 && 返回 List` 取最近会话。QQ 9.3.75 上这个方法确实存在（`a()Ljava/util/List;`），但方法体读的是 `RecentContactService.o`（int → `RecentContactListChangedInfo` 的 map）再取 `getChangedList()` —— **返回的是「变化列表」，冷启动为 null**。按名字猜在 QQ 上必然踩空。
- 选择：`QqCompat.recentContacts()` 三级：
  - **L1 公共内核接口**：`IKernelRecentContactService.getRecentContactListSync()` → `getRecentContactListSyncLimit(200)` → `getRecentContactInfos(cb)`（Proxy + `CountDownLatch`，600ms 预算，`onResult(int, String, ArrayList)` code==0 取第 3 参）
  - **L2 wrapper 泛扫**：返回可赋给 `List`、参数数 0..2 且只含 int/long/boolean/String 的方法，用 `0 / 0L / "" / false` 实参试调，取首个非空
  - **L3** 返回 null 并节流打日志（调用方 120ms 轮询，必须节流）
- 原因：内核公共接口名在 NT 架构下多年未变，是唯一稳定契约；混淆名单字母名每次发版都可能变。分层保证「接口优先、泛扫兜底、失败不崩」。
- 验证：QQ 9.2.55 上 L1 的同步两个方法返回 `errCode=1 "msg service is nullptr"`，自动落到 `getRecentContactInfos(callback)` 并拿到 6 条会话，`recentContacts hit channel=L1:...getRecentContactInfos(...) count=6`
- 影响文件：`app/src/main/java/io/github/haperwu/modernqq/xposed/QqCompat.kt:105`（`recentContacts`）、`QqBridge.kt:3332`（`loadRecentChats`）、`QqBridge.kt:2214`（`ensureServices` 尾部 `maybeLogCapabilities`）

## 决策 5：所有宿主路径 / FileProvider 常量收口到 `HostPaths`
- 背景：上游把 TIM 的路径写死在桥接里（`com.tencent.tim` 7 处、头像目录、fileprovider authorities、短视频目录）。QQ 的目录结构和 authorities 不同（`com.tencent.mobileqq.fileprovider` / `com.tencent.mobileqq.external.fileprovider`），散落修改极易漏。
- 选择：新建 `xposed/HostPaths.kt`（56 行，`internal object`）作为唯一出口：`PACKAGE`、`FILE_PROVIDER`、`FILE_PROVIDER_EXTERNAL`、`FILE_PROVIDER_AUTHORITIES`、`externalDataDir()`、`headCacheDirs()`、`shortVideoDirs()`、`HOST_PREFS`。
- 原因：换 QQ 版本或发现新目录时只改一个文件；`grep -rn "com\.tencent\.tim" xposed/` 现在只剩 `HostPaths.kt:9` 的一句注释，可以当作「无 TIM 残留」的自动化检查点。
- 影响文件：`xposed/HostPaths.kt`、`QqBridge.kt:418-466`（`findHostShortVideoFile`）、`QqBridge.kt:2450-2470`（`legacyHashHeadPath`）、`QqBridge.kt:5253-5315`（`openLocalFile`）、`ModuleResources.kt:171`

## 决策 6：装机只做「安装 + 注册 + 重启」，功能验收交给用户
- 背景：设备 root（KernelSU）+ LSPosed 2.2.2，但**没有 LSPosed 管理器 APK**，只能直接改 `/data/adb/lspd/config/modules_config.db`。同时 QQ 的界面行为（滚动、输入法、弹层）用脚本点按验证意义不大，还会引入假阳性。
- 选择：
  - 装机脚本 `tools/install_and_enable.sh` 六步完成安装/注册/重启，幂等
  - 快速迭代时手动改 `modules.apk_path`（重装后路径必变）后 `am force-stop com.tencent.mobileqq`
  - **不模拟点击/输入**，功能由用户点、用 `logcat`（TAG `ModernQQ`）+ `uiautomator dump` + `screencap` 取证
- 原因：db 直接改是唯一可行通路（无管理器 APK）；脚本点按与真实手指输入在 IME/滚动上行为不同，验证价值低且可能误判。
- 影响文件：`tools/install_and_enable.sh`、`tools/lspd_enable.py`

## 决策 7：release 用项目自有签名，缺省回退 debug 签名
- 背景：上游 release 走 debug 兜底（`CN=Android Debug`），分发出去既不可信、换机器也无法覆盖升级。
- 选择：`/home/haper/.keys/modernqq-release.jks`（RSA 4096 / 10000 天 / alias `modernqq` / DN `CN=HaperWu, OU=ModernQQ, O=ModernQQ, L=Beijing, ST=Beijing, C=CN`），口令放 `~/.gradle/gradle.properties` 的 `MQ_KEYSTORE` / `MQ_KEYSTORE_PASS` / `MQ_KEY_ALIAS` / `MQ_KEY_PASS`；`hasProperty("MQ_KEYSTORE")` 为假时回退 `signingConfigs.debug`，保证新克隆也能构建。
- 原因：keystore 与口令不进仓库（`.gitignore` 排除 `*.jks`），CI/新机器不配置也能出包；正式发版时必须用真证书。
- 代价：换签名后设备必须 `adb uninstall` 再装（`INSTALL_FAILED_UPDATE_INCOMPATIBLE`）；**keystore 与口令一旦丢失，所有人都得卸载重装**。
- 影响文件：`app/build.gradle.kts:20-33`、`app/build.gradle.kts:47-52`、`~/.gradle/gradle.properties`

## 决策 8：release tag 采用 `<versionCode>-<versionName>` 格式
- 背景：Xposed-Modules-Repo 对 release tag 有硬性规范（例 `427-1.0.0`），否则模块页不识别版本。
- 选择：`2-0.1.1`。先建的 `v0.1.0` tag 用 `PATCH /releases/<id>` 改名，再用 `DELETE /git/refs/tags/v0.1.0` 删旧 ref（`git push :refs/tags/...` 在本机到 github 的网络下会超时，别用）。
- 原因：一个仓库（`HaperWu/ModernQQ`）同时服务「源码读者」和「Xposed 生态」，tag 格式必须迁就后者；版本发布只保留当前版本（0.1.0 的 release 已删，避免有人下到有头像 bug 的包）。
- 影响文件：两个仓库的 Release；`app/build.gradle.kts:84-85`

## 决策 9：实时模糊 / 悬浮底栏只做 Miuix 一侧，M3E 不追等价
- 背景：Miuix 的底栏体系带 `Backdrop` + `textureBlur`（真·实时采样模糊）与悬浮胶囊摆位；Material3 Expressive 没有等价的官方模糊 API，自绘 `RenderEffect` 只能模糊自身内容、拿不到底下的页面层，硬做出来视觉是"假玻璃"，且要额外挂一层离屏绘制，代价与收益不成正比。
- 选择：模糊与悬浮底栏明确标为 **Miuix 专属**。`BottomBar`（`ui/component/bottombar/BottomBar.kt:111`）在 `UiMode.Material` 分支只渲染纯色 `ShortNavigationBar`，不接收 `blurBackdrop`；四个相关开关（`settings_floating_bottom_bar`、`settings_floating_bottom_bar_blur`、`settings_floating_navigation_bar_style`、`settings_floating_navigation_bar_position`）只在 `ColorPaletteScreenMiuix.kt` 出现。
- 原因：用户 2026-12-12 明确「实时模糊、悬浮底栏是 Miuix 专属，M3E 未完全等价」。把这条写死，避免以后有人为了"两套 UI 必须同步"去给 M3E 造一个视觉不一致的仿制品；也避免反过来把 Miuix 的模糊删掉。
- 做法约束：新增页面/交互仍然两套都要有（`*Material.kt` + `*Miuix.kt`），但**视觉能力不对等的地方以各自平台能给的最佳效果为准**，不强行拉平。同类既有先例：`LocalShowNavigationBar`（「显示底栏」）也只服务 Miuix，M3E 恒显示底栏。
- 影响文件：`ui/component/bottombar/BottomBar.kt`、`BottomBarMaterial.kt`、`BottomBarMiuix.kt`、`ui/screen/colorpalette/ColorPaletteScreenMiuix.kt`、`ui/MainActivity.kt`、`docs/AGENTS-detail.md`（第 5 节 UI 规范例外条目）

## 决策 10：宿主 → 模块 App 的设置同步用「显式组件广播」，不用 provider / service / remote prefs

**背景**：宿主（QQ 进程）里改的设置需要落到模块 App 自己的偏好文件，跨进程、跨重启都保持。宿主进程没有写模块数据目录的权限，必须走 IPC。

**选择**：`Context.sendBroadcast(Intent().setClassName(MODULE_PACKAGE, "…SettingsSyncReceiver").addFlags(FLAG_INCLUDE_STOPPED_PACKAGES))`，由模块自己的 manifest receiver 写自己的 `shared_prefs/settings.xml`；另在 QQ 每次启动时把 `local.all` 全量补发一次。

**原因**（三条更"正统"的通道都在真机上被证伪）：
1. `getRemotePreferences().edit()` → `UnsupportedOperationException: Read only implementation`（libxposed 只给宿主只读视图）；
2. 自建 ContentProvider + `ContentResolver.call` → `IllegalArgumentException: Unknown authority`，而同一 authority 在 `resolveContentProvider` 能解析、`exported=true`（不是包可见性问题）；
3. 显式组件 `startService` → `BackgroundServiceStartNotAllowedException`（被禁的是模块 App 自己）。

**影响文件**：`sync/SettingsSyncReceiver.kt`（新）、`xposed/HostSettingsPrefs.kt`、`xposed/HostPaths.kt`、`AndroidManifest.xml`。

**代价 / 边界**：广播无回执（用启动时全量补发收敛）；模块 App 处于 stopped 时会被系统/OEM 自启动管理拦掉（点开一次即解除）。若将来要可靠握手，可换成「模块进程常驻 + AIDL」，但那会把模块 App 变成常驻成本。

## 决策 11：社区 issue 批次修复的架构选择（2026-12-17）

- **通知只留 QQ 原生推送**：模块自建 `NotificationManager` 通知会与 QQ/HMS 推送重复且只能用系统图标，直接移除整个自建通知段；`LiveEvents` 消息刷新不受影响。
- **相册编辑走 QQ 自带编辑器**：用 `QRoute.api(IAELaunchEditPic).startEditPic(...)` 构造 Intent，由宿主 Activity `startActivityForResult` 拉起；返回兼容 `onActivityResult` 与「重新拉起调用方 Activity 并带 `PhotoConst.SINGLE_PHOTO_PATH`」两条路径，结果用缓存文件 + `LiveEvents.imageEditResults` 通知 UI；无订阅者时桥接直接发到原会话。相册选图后增加统一的发送前确认层（M3E / Miuix 各一套外观）。
- **应用内录音替代系统录音机**：系统 `MediaStore.RECORD_SOUND` 在各 ROM 返回 URI/格式不稳定，改用宿主进程内 `MediaRecorder`（AAC/m4a）写入缓存，再复用原有 `transcodeToSilk → sendRecordedVoice` 链路；UI 用「点一次开始 / 再点一次结束并发送」的切换语义，离开聊天页取消并删临时文件。
- **返回键多层兜底**：预测性返回默认开启（保留设置开关）；`hookBackPressed` 沿 `SplashActivity` 继承链 hook 实际重写的 `onBackPressed`；`ModernQQRoot` 根级 `NavigationBackHandler` 在返回栈 >1 时兜底 pop；`HostOwners` 150ms 去重避免同一次手势连跳两页。不再依赖 QQ 自己的返回逻辑决定是否退出。
- **图片查看器双阶段绘制**：底图最长边 2560px 用于 fit 显示；放大后用 `BitmapRegionDecoder` 只解码可见原图区域并叠加绘制，像素预算 ≤24MP、按可见像素选 2 的幂采样；`HorizontalPager` 翻页与缩放/平移手势通过 `scale<=1.02` 互斥；九宫格列表复用会话图片内存快照 `ChatImageGallery`（LRU 12 会话）。
- **影响文件**：`xposed/QqBridge.kt`、`xposed/UiHost.kt`、`xposed/QqUiHook.kt`、`xposed/HostOwners.kt`、`xposed/ModernQQModule.kt`、`data/source/LiveEvents.kt`、`data/source/AppDataSources.kt`、`ui/ModernQQRoot.kt`、`ui/screen/chat/ChatDetailScreen.kt`、`ChatPickedImagesDialog.kt`、`ChatImageScreen.kt`、`ChatImageMaterial.kt`、`ChatImageMiuix.kt`、`ui/util/ExternalLink.kt`、关于/我的/示例页面删除相关文件。

## 决策 12：VHAqq 更名与追加修复（2026-12-17 晚）

- **更名与归属**：模块名 VHAqq，包名/namespace/模块 ID 统一为 `io.github.vahuaer.vahqq`，`applicationId` 与模块 ID 一致，源码目录迁移到 `io/github/vahuaer/vahqq`；内部类名（`ModernQQRoot/QqBridge/...`）与日志 TAG `ModernQQ` 保留以便对照上游。`ModuleResources` 资源 marker 改 `VHAqq`、APK 路径匹配改 `vahqq`；`HostPaths.HOST_PREFS` 改 `vahqq_host`，与上游模块完全隔离可同装。MD 明确声明原作者 HaperWu / 上游 linx3141 / 修改版 VAHua，GPL-3.0。
- **历史图片**：`loadAllChatImages` 以现有 `olderStates.nextSeq` 为起点独立向后翻页，不污染聊天列表分页状态；结果合并进 `ChatImageGallery` 与查看器 `galleryItems`，分页器按当前图片 key 重新定位。
- **按住说话**：沿用应用内 `MediaRecorder`（不依赖 QQ 私有类），只把交互改成 QQ 风格 press-hold-release；取消手势调用 `cancelVoiceRecord` 丢弃临时文件。
- **返回动画**：旧式返回合成的预测性返回事件 progress 从 1 改为 0，利用 miuix NavDisplay 的 commit 过渡播放退出动画；避免瞬间跳到终点。
- **去掉原生界面入口**：Profile 页删除「进入原生 QQ 页面」入口，避免用户切到原生 QQ 界面产生额外耗电与双份 UI；底层切换代码保留不启用。
- **发布**：GitHub 源码仓库 `VAHua/VHAqq`，Release tag `21-0.9.5` 附带 APK；Xposed 仓库按 `Xposed-Modules-Repo/submission` 流程提交 `[submission] io.github.vahuaer.vahqq`。

## 决策 13：按住说话 QQ 浮层 + 语音转文字 + 视频直接进入混合查看器（2026-12-17）

- **背景**：用户要求按住说话交互与 QQ 截图一致（顶部波形气泡、底部取消 / 滑到这里 转文字 / 松开发送）并带震动反馈；直接点击聊天视频时无法像从图片查看器那样左右滑动切换。
- **语音浮层与手势**：浮层由共享 `VoiceRecordOverlay.kt` 提供（Material/Miuix 两套页面都渲染同一个 Composable）；手势由 `rememberVoiceHoldModifier` 在输入栏「按住 说话」区域用 `positionInRoot` 换算到屏幕坐标，按底部固定 dp 布局（`VoiceOverlayMetrics`：底部条 104dp、胶囊行 112dp）划分取消 / 发送 / 转文字三区。震动走 `Vibrator`（Start 18ms / Zone 双脉冲 / Confirm 32ms），无权限或不可用时回退 `View.performHapticFeedback`；`AndroidManifest` 声明 `VIBRATE`。
- **语音转文字**：不引入第三方识别服务，复用 QQ 内核已有的 `IKernelMsgService.translatePtt2Text(msgId, contact, msgElement, IOperateCallback)`（与 QQ 自带语音转文字同一链路）。因为该接口只接受已入库消息，流程为：按原链路发送语音 → 在 `getAioFirstViewLatestMsgs` 里按 md5 / 文件名定位刚发的 PTT → 调 `translatePtt2Text` → 轮询 `getMsgsByMsgId` 取 `PttElement.text` → 先发文字再 `recallMessage` 撤回原语音。转文字失败 / 不支持 / 超时保留原语音并返回码 1，绝不让语音丢失；`MessageSource.stopVoiceRecordAsText(): Int` 返回 2/1/0 供 UI Toast 提示。日志统一 `voice2text:`。
- **直接点击视频可滑动**：扩展 `Route.ChatImage` 携带 `isVideo/videoPath/videoWidth/videoHeight`，`openVideoMessage` 不再直接推 `Route.ChatVideo`，而是推 `Route.ChatImage` 进入 `ChatImageScreen` 混合 `HorizontalPager` 并定位到该视频页；点视频页播放按钮再进 `Route.ChatVideo`。这样直接看视频与从图片滑到视频是同一条可左右滑动的浏览链路（快照缺该视频时 `ChatImageScreen` 会补入，并用气泡抽帧缩略图补齐空封面）。
- **影响文件**：`ui/screen/chat/VoiceRecordOverlay.kt`（新增）、`ChatDetailScreen.kt`、`ChatDetailMaterial.kt`、`ChatDetailMiuix.kt`、`ChatImageScreen.kt`、`ui/navigation3/Routes.kt`、`ui/ModernQQRoot.kt`、`data/source/AppDataSources.kt`、`xposed/QqBridge.kt`、`AndroidManifest.xml`、`res/values/strings.xml`、`app/build.gradle.kts`、`META-INF/xposed/module.prop`。

## 决策 14：退出图片查看器停止后台流量 + 按住说话浮层视觉升级（2026-12-18）

- **背景**：用户反馈打开图片后「查看所有图片」/相册即使退出页面仍在后台跑流量；同时希望按住说话浮层更好看并加入动画。
- **停流量方案**：根因有四处：① `loadAllChatImages` 复用 `loadMessages/loadOlderMessages` 时每页调用 `triggerMissingImageDownloads`，把整会话历史图片/视频缩略图加入内核下载队列；② `mapMsgRecord` 在扫描每条历史消息时触发头像、ARK 预览、语音 PTT、视频缩略图、图片 URL、表情包 HTTP、红包状态异步等映射副作用；③ 历史分页等待（`latch.await`、2.5s/8s）不可取消，退出后协程取消无法中断阻塞 IO 循环；④ 每页 `loadChatImageOriginal` 在 `HorizontalPager` 预组合相邻页时也会触发内核原图下载与最长 25s 的 HTTP 兜底下载，退出后仍继续。修复：
  - 历史扫描专用 `triggerDownloads=false` + `withoutMappingSideEffects`（ThreadLocal 抑制全部映射下载副作用），不加入内核下载队列；媒体完全按当前页按需加载。
  - 新增查看器会话（`begin/endImageViewerSession`）与单页请求（`cancelChatImageViewerRequest` / `loadChatImageOriginalCancellable`）取消机制：取消标记 + 在途 `HttpURLConnection` 表（取消时 `disconnect()` 并删除半成品）；`awaitLatchWithCancel` 分片等待 100ms 检查取消；`ChatImageScreen` 的 `DisposableEffect(chatId)` 在退出时结束会话，`ChatImagePage` 仅在 `isCurrent` 时拉原图并用 `DisposableEffect(key, isCurrent, requestId)` 取消旧请求。
  - 取舍：查看历史较旧图片时不再预先下载整会话缩略图，改由当前页原图加载展示（进入页面后略慢但彻底消除后台流量）；视频旧封面若本地无缓存则可能只显示播放按钮，点击播放仍可按需拉取。
- **浮层美化**：`VoiceRecordOverlay.kt` 重写为渐变蒙层 + 渐变气泡/呼吸光晕/双波动态波形/计时条 + 悬浮胶囊（取消/转文字/松开）的视觉；动画使用 Compose 无限动画（波形相位、呼吸缩放、光晕与红点呼吸）、`animateFloatAsState` 弹性缩放、`animateColorAsState` 配色过渡、`AnimatedContent` 图标/文案切换；`voiceHoldZoneAtRoot` 同步适配新布局与 `navigationBars` inset。
- **影响文件**：`xposed/QqBridge.kt`、`data/source/AppDataSources.kt`、`ui/screen/chat/ChatImageScreen.kt`、`ui/screen/chat/VoiceRecordOverlay.kt`、`app/build.gradle.kts`、`META-INF/xposed/module.prop`、`README.md`、`HANDOFF.md`、`TODO.md`。
