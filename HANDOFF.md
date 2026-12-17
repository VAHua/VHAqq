### 2026-12-18 VHAqq 0.9.11（退出图片查看器停止后台流量 + 按住说话浮层美化动画）

- **退出图片查看器/查看所有图片后停止后台流量**：
  - `QqBridge.kt` 新增 `beginImageViewerSession(chatId)` / `endImageViewerSession(chatId)` / `cancelImageViewerRequest(requestId)` / `loadChatImageOriginalCancellable(...)`；会话取消标记 `imageViewerSessionCancelled` + 单页请求取消集合 + 在途 HTTP 连接表 `activeImageViewerConnections`，退出时置位并 `disconnect()` 在途连接。
  - `loadAllChatImages` 历史扫描改为 `loadMessages(..., triggerDownloads=false, shouldCancel)` / `loadOlderMessages(..., triggerDownloads=false, shouldCancel)`：不调用 `triggerMissingImageDownloads`；配合 `awaitLatchWithCancel` 每 100ms 检查取消，退出页面后立即停止后续分页等待；日志 `loadAllChatImages(... downloads=off)` / `cancelled`。
  - `galleryMappingSuppression`（ThreadLocal `withoutMappingSideEffects`）在扫描映射期间抑制所有下载/异步副作用：头像 `requestAvatarDownload`、ARK 预览 `arkPreviewPath`、语音 `requestPttDownload`、视频缩略图 `requestVideoThumb`、图片 URL `requestImageUrlDownload`、表情包 HTTP、红包状态异步查询；避免扫全历史时把整会话媒体加入内核下载队列。
  - `loadChatImageOriginal` 拆为 `loadChatImageOriginalInternal`：等待循环、HTTP 兜底 `downloadOriginImageByUrl` 支持取消并删除半成品文件；`ChatImageScreen` 在 `DisposableEffect(chatId)` 登记/结束会话；`ChatImagePage` 仅当前页触发原图请求，页面滑走/退出用 `DisposableEffect(key, isCurrent, requestId)` 立即 `cancelChatImageViewerRequest`。
  - `MessageSource` 新增 `beginImageViewerSession` / `endImageViewerSession` / `loadChatImageOriginalCancellable` / `cancelChatImageViewerRequest` 默认空实现并在 `QqBridge` 适配器实现。
- **按住说话浮层美化 + 动画**：重写 `VoiceRecordOverlay.kt`：渐变暗色蒙层；顶部渐变气泡带呼吸缩放、柔光光晕、纵向渐变双波叠加动态波形、录音计时条（红点呼吸 + 分秒计时）；底部「取消 / 滑到这里 转文字」悬浮胶囊与「松开 发送」胶囊，使用 `animateFloatAsState` 弹性放大、`animateColorAsState` 配色过渡、`AnimatedContent` 切换图标与文字；`voiceHoldZoneAtRoot` 按新布局与 `navInsetPx` 精确换算区域。
- 版本 bump：versionCode 27 / versionName 0.9.11，`module.prop` 同步；新 release tag `27-0.9.11`。

### 2026-12-17 VHAqq 0.9.10（按住说话 QQ 浮层 + 语音转文字 + 直接看视频可左右滑动）

- **按住说话浮层 QQ 化 + 震动反馈**：新增共享 `ui/screen/chat/VoiceRecordOverlay.kt`（Material/Miuix 共用）：暗色蒙层 + 顶部动态波形气泡 + 底部「取消 / 滑到这里 转文字」胶囊 + 底部「松开 发送」条（按所在区域变为「松开 取消 / 松开 转文字」）。`rememberVoiceHoldModifier` 在输入栏「按住 说话」区域追踪手指屏幕坐标：按下/跨区/松手分别调用 `performVoiceHaptic`（Vibrator 单次/双脉冲，失败回退 `View.performHapticFeedback`）；`ChatDetailScreen` 新增 `voiceOverlayVisible/voiceZone/onTranscribeVoiceRecord/onVoiceZoneChange` 状态并下发给两套 UI。
- **语音转文字**：`MessageSource` 新增 `stopVoiceRecordAsText(): Int`（2=已转文字发送，1=转文字失败已按语音发送，0=录音失败/过短）；`QqBridge` 停止录音后先按原链路发送语音，用 `getAioFirstViewLatestMsgs` 按 md5/文件名匹配刚发送的 PTT 消息，调内核 `translatePtt2Text(msgId, contact, msgElement, cb)` 并轮询 `getMsgsByMsgId` 等 `PttElement.text`；成功后先发文字再 `recallMessage` 撤回原语音，失败保留语音；不支持/超时安全回退并打日志 `voice2text:`。`AndroidManifest.xml` 声明 `VIBRATE`。
- **直接点击视频支持左右滑动**：`Route.ChatImage` 增加 `isVideo/videoPath/videoWidth/videoHeight`；`openVideoMessage` 改为把视频气泡点击路由到 `ChatImageScreen` 混合查看器并定位到该视频页（可左右滑到相邻图片/视频，点播放再进 `Route.ChatVideo`）；`ChatImageScreen` 初始化时若快照缺少该视频则补入/用气泡抽帧缩略图补齐封面。
- 版本 bump：versionCode 26 / versionName 0.9.10，`module.prop` 同步；新 release tag `26-0.9.10`。

### 2026-12-17 VHAqq 0.9.9（QQ 风格语音输入栏 / 会话列表通知摘要）

- **语音输入栏 QQ 化**：`ChatComposerState` 新增 `voiceMode`（可保存）；`ChatDetailMaterial` / `ChatDetailMiuix` 的普通模式左侧按钮为麦克风切换键，点击收起键盘进入语音模式：左侧变键盘图标、中间输入框变为「按住 说话」（按下变「松开 发送」），按住调用 startVoiceRecord、松手 stopVoiceRecord、手势取消 cancelVoiceRecord；右侧在语音模式固定显示加号；点击键盘图标切回文本输入并恢复键盘。
- **会话列表「[无消息]」修复**：`QqBridge.mapRecentContact` 发现 `abstractContent` 为空（灰条/系统通知会话常见）时，调用 `scheduleEmptyAbstractPreviewFetch(chatId, isGroup)`：后台用 `getAioFirstViewLatestMsgs(contact, 5, cb)` 取最新消息（不触碰 `olderStates` 分页游标），经 `chatListPreviewOf` 生成摘要（图片/视频/语音/文件/卡片/灰条等），缓存到 `emptyAbstractPreviewCache` 并 `scheduleLiveChatsRefresh()` 刷新列表；15s 节流；日志 `previewFetch: chat=... preview=...`。
- 版本 bump：versionCode 25 / versionName 0.9.9，`module.prop` 同步；新 release tag `25-0.9.9`。

### 2026-12-17 VHAqq 0.9.8（历史图片/视频完整列表）

- **历史加载修复**：`QqBridge.loadAllChatImages` 改为直接复用聊天页「加载更早消息」的 `loadMessages(chatId, 100)` + 循环 `loadOlderMessages(chatId, 100)` 链路（8s / 80 步上限，按 older.size 不再增长/nextSeq=0 结束），收集全部非表情图片与视频消息；日志 `loadAllChatImages(...): total= images= videos= steps= olderSize=`。
- **视频纳入相册**：`ChatGalleryImage` 新增 `isVideo/videoPath`；`ChatDetailScreen` 的会话媒体快照与 `ChatImageScreen` 历史加载都收集 `ChatMessageType.VIDEO`（封面 `videoThumbPath`、路径 `videoPath`）；左右滑动列表新增 `ChatGalleryVideoPage`（封面 + 播放按钮，点击进入 `Route.ChatVideo`）；九宫格标题改为「聊天图片与视频（N）」，视频项带播放角标，点选直接进入视频页。
- 版本 bump：versionCode 24 / versionName 0.9.8，`module.prop` 同步；新 release tag `24-0.9.8`。

### 2026-12-17 VHAqq 0.9.7（图标重绘）

- 重绘图标：`ic_launcher_background.xml` 改为 315° 紫蓝渐变（#4F46E5→#6D28D9→#9333EA）；`ic_launcher_foreground.xml` / `ic_launcher_monochrome.xml` / `ic_launcher_splash.xml` 改为白色聊天气泡 + 紫蓝色 VH 字母；`colors.xml` 同步 `#4338CA`。
- 版本 bump：versionCode 23 / versionName 0.9.7，`module.prop` 同步；新 release tag `23-0.9.7`，APK `VHAqq-v0.9.7.apk`（同时发布到 VAHua/VHAqq 与 Xposed-Modules-Repo/io.github.vahuaer.vahqq）。

### 2026-12-17 22:xx VHAqq 0.9.6（灰条入群提示 / 邮箱卡片）

- **JSON 灰条**：`QqBridge.grayTipText` 在 JSON 分支新增 `jsonGrayTipText(jsonStr)`：优先 prompt/content/summary/text，其次遍历 `items[]` 拼接 `txt` / `nm`（忽略 img 项）。修复「chua加入了群聊」等入群 JSON 灰条（busiId=51）落到 `[系统消息]` 的问题；XML 灰条去标签兜底由替换空格改为直接拼接，避免名字与「加入了群聊」之间多出空格。
- **邮箱提醒卡片**：`describeArkElement` 的 jumpUrl 字段补充 `jump_url/jumpurl/openUrl/h5Url/contentUrl/targetUrl/readUrl/mailUrl/detailUrl` 及 root 的 `actionData/h5Url`；对 `app=com.tencent.template.public`（或 meta.source=public）且无跳转链接的卡片兜底到 `https://mail.qq.com/`，保证短信/邮箱提醒卡片可点击打开。
- 版本 bump：`versionCode 22 / versionName 0.9.6`，`module.prop` 同步；新 release tag `22-0.9.6`，APK `VHAqq-v0.9.6.apk`。

### 2026-12-17 VHAqq 追加修复（历史图片 / 按住说话 / 返回动画 / 去掉原生页入口）

- **图片查看器历史图片**：新增 `MessageSource.loadAllChatImages(chatId)` 默认 null；`QqBridge.loadAllChatImages` 从 `olderStates[chatId].nextSeq` 游标向上按 100 条/页翻完整历史，仅映射含 `PicElement` 的消息（不改聊天页分页游标），deadline 8s / 最多 200 页，日志 `loadAllChatImages(...): images=.. pages=.. cursor=..`。`ChatImageScreen` 打开后后台拉取，把更早图片前置合并进 `galleryItems` 与 `ChatImageGallery`，等 pageCount 更新后 `scrollToPage` 保持当前图片不变。
- **语音交互对齐 QQ**：由「点一下录、再点一下停」改为「按住说话，松开发送」：`ChatDetailScreen` 提供 press start / release stop / cancel 三回调，`ChatDetailMaterial` / `ChatDetailMiuix` 的麦克风按钮改为 `pointerInput + awaitEachGesture + waitForUpOrCancellation`，按下变红，松开发送，手势取消丢弃；处理了按下后启动录音尚未返回就松手的竞态。
- **返回动画**：`HostOwners.legacyDispatchBack` 合成预测性返回事件由 `progress=1f` 改为 `0f`，提交后 NavDisplay 从 0 播放到 1 的退出过渡（原来 progress=1 直接到终点导致动画丢失）；预测性返回默认继续开启。
- **去掉「进入原生 QQ 页面」入口**：`ProfileMaterial` / `ProfileMiuix` 删除该入口与 `enterNativeTimUi`；底层 nativeUiSource 代码保留但不可从 UI 进入。
- `README.md` 同步列出以上修改与原作者/来源声明（HaperWu/ModernQQ、linx3141/Material3Tim、VAHua/VHAqq）。

### 2026-12-17 VHAqq 发布准备（包名/模块名变更）

- 模块名改为 **VHAqq**，应用包名/namespace/模块 ID 全部改为 `io.github.vahuaer.vahqq`（源码目录同步迁移到 `io/github/vahuaer/vahqq`；内部 `ModernQQRoot/QqBridge/...` 类名沿用上游便于对照）。
- `app/build.gradle.kts`：`applicationId/namespace = io.github.vahuaer.vahqq`，`versionCode 21 / versionName 0.9.5`，`app_name = VHAqq`。
- `module.prop`：`id=io.github.vahuaer.vahqq`、`name=VHAqq`、`author=VAHua (原作者 HaperWu)`、版本 0.9.5/21。
- `ModuleResources`：资源 marker 改为 `VHAqq`；APK 路径匹配改为 `vahqq`；`HostPaths.MODULE_PACKAGE = io.github.vahuaer.vahqq`、`HOST_PREFS = vahqq_host`；`SettingsSyncReceiver` 类名随包名迁移。
- 界面可见文案（关于页/返回按钮/加好友默认验证语）改为 VHAqq，并补充原作者与来源声明；`README.md` 重写，突出原作者 HaperWu / 上游 linx3141 / 本修改版 VAHua 与 GPL-3.0。

### 2026-12-17 社区 issue 修复批次（#1/#2/#3/#6/#7 + 取消示例页面）

用户汇总的 11 项问题已按最小改动落地（未 bump 版本号、未提交）：

1. **重复推送 / 自定义图标**：删除 `QqBridge` 自建 `NotificationManager` 通知整段（`enqueueMessageNotification` 等），不再和 QQ / HMS 原生推送各弹一次；推送刷新逻辑保留。
2. **相册调用 QQ 图片编辑器**：`QqBridge.startNativeImageEdit` 走 `QRoute.api(IAELaunchEditPic).startEditPic(Activity, path, true,true,true,true,true, requestCode)`；相册选图后弹 `PickedImagesEditDialog`（M3E `ExpressiveAlertDialog` / Miuix `GlassDialog`），每张可点「编辑」打开 QQ 编辑器；结果同时兼容 `onActivityResult` 与重新拉起 Activity 带 `PhotoConst.SINGLE_PHOTO_PATH` 两种返回方式，`LiveEvents.imageEditResults` 通知 UI 替换待发送文件；聊天页不在前台时直接发到原会话。
3. **系统返回动画丢失**：`enable_predictive_back` 默认改为 `true`（`ModernQQModule` / `SettingsRepositoryImpl` / `SettingsUiState`）；`UiHost.registerPredictiveBack` 区分 API 34+ `OnBackAnimationCallback` 与 API 33 `OnBackInvokedCallback`。
4. **相机拍照/录像自动删除**：`ChatDetailScreen` 相机回调成功时先复制进 cache 再删除 MediaStore 临时条目；取消/失败也清理空条目（`deleteTemporaryMediaUri`，日志前缀 `camera temp`）。
5. **第三方卡片打不开**：`describeArkElement` 跨 `meta` 全部候选层收集 title/desc/preview/jumpUrl（含 `pcJumpUrl/legacyUrl`）；点击改走 `openArkCard`：`m.q.qq.com` 小程序链接 / 非 http(s) scheme 交 `MessageSource.openArkUrl`（JumpActivity→JumpAction→ACTION_VIEW），普通第三方 http(s) 仍走 `ExternalLink`（Custom Tabs）；`ExternalLink.open` 返回是否拉起成功以便回退。
6. **聊天图片左右滑动切换**：新增 `ChatImageGallery` 会话图片快照（聊天页 `LaunchedEffect(messages)` 写入），`ChatImageScreen` 改为 `HorizontalPager`；1x 单指横滑翻页，放大/多指时消费手势平移图片。
7. **语音（应用内录音）**：`QqBridge.startVoiceRecord/stopVoiceRecord/cancelVoiceRecord` 用 `MediaRecorder` 直接录 m4a（44.1kHz 单声道 64kbps AAC），停止后复用 `sendRecordedVoice` 转 silk 并发送；聊天页麦克风改为「点一次开始、再点一次结束发送」，离开页面自动取消；`MessageSource` 新增三个默认安全方法。
8. **聊天页返回退出 QQ**：`QqUiHook.hookBackPressed` 改为沿 `SplashActivity` 继承链 hook 第一处 `onBackPressed` 重写（不再只 hook `AppActivity`）；`ModernQQRoot` 增加根级 `NavigationBackHandler` 兜底（栈 >1 必 pop）；`HostOwners` 增加 150ms 返回去重防连跳两页。
9. **超长/超宽图放大模糊**：`ChatImageScreen` 静态图改用 `Canvas` 自绘：底图最长边 2560px 负责完整显示；`scale>1.02` 时用 `BitmapRegionDecoder` 按可见区域以原始像素（按屏幕可见像素选 2 的幂采样，≤24MP）解码叠加绘制；最大缩放按原图尺寸动态放宽到原始像素 2 倍（上限 32x），拖动范围按图片实际显示尺寸收紧。
10. **多媒体按钮 / 全部图片列表**：`ChatImageMaterial` / `ChatImageMiuix` 顶栏新增九宫格按钮，打开当前会话图片 `LazyVerticalGrid` 覆盖层，点选跳页，系统返回先关九宫格。
11. **取消页面预览（示例页面）**：删除 `ui/screen/samples/*`、`Route.Samples`、关于页「示例页面」入口、我的页独立 App 示例入口及 `profile_samples* / samples_*` 字符串。

验证：`./gradlew :app:compileDebugKotlin` 通过；`:app:assembleDebug` 通过；Android 37 模拟器独立 App 启动 / `qa_route chat` 启动 `FATAL EXCEPTION` = 0（真机 QQ 宿主环境无法在本机 adb 验证，见 TODO）。

### 12:47 v0.9.4 发版（versionCode 20）

- 版本号：`app/build.gradle.kts` → `versionCode 20` / `versionName "0.9.4"`；`module.prop` → `version=0.9.4` / `versionCode=20`。
- 产物：`app/build/outputs/apk/release/app-release.apk`，4,649,745 B，sha256 `196462e7cb2412eeee52327f2fbab5f5bb3bb1dab0dc6cadd9367eddbdbe997c`。
- 本版内容：名片链路（群名片走服务端签发 authSig、个人名片复用真机原始 JSON，对端已验证）、群名片点击改为宿主群资料页、「界面风格」改下拉候选（Miuix 玻璃下拉 / Material 锚定菜单）、示例页面精简与示例频道补齐。

### 12:16 个人名片（推荐联系人）也改成「复用真机原始 JSON」

- 现象：群名片修好后，用户反馈「之前个人名片也收不到」——`sendContactCard` 自造的 `com.tencent.contact.lua/view=contact` JSON 本机正常、对端收不到。
- 做法与群名片同构：`describeArkElement` 解析到**非群名片**且 `rawData` 含 `show_pslcard` 的卡片时，按 `jumpUrl` 的 `uin=` 缓存原始 JSON 到 `nativeContactCardArk`（ConcurrentHashMap<Long,String>），日志 `nativeContactCardArk: cached uin=… len=…`。
- `sendContactCard` 开头改成模板优先：
  ```kotlin
  nativeContactCardArk[uin]?.let { template ->
      Log.i(TAG, "sendContactCard: reuse native template uin=$uin len=${template.length}")
      return sendCardArk(chatId, cl, template)
  }
  ```
  取不到才走原来的自建 JSON。
- 真机：冷启后自动缓存 `uin=2909828061 len=717`（HaHa）、`2445076301 len=684`（自己）、`569146273 len=681`；在「名片 → 选择好友 → HaHa」发送得 `sendContactCard: reuse native template uin=2909828061 len=716`，会话里 12:16 出现该名片。
- **已确认**：用户在另一台设备上收到了 12:16 的个人名片与 11:40 的群名片 —— 名片链路（群 + 个人）到此闭环。自造 JSON 的旧路径仅在没有历史模板时兜底，对端可能收不到，属已知限制。

### 11:44 群名片「对方收不到」：改用服务端签发的整段 ARK JSON

- 根因（dex 实证）：带 `authSig` 的群名片 ARK **不是客户端拼的**，是服务端按模板 `ark_contact` 签发的。全部 35 个 dex 里 `qun.share` 出现 0 次、`wSourceSubID=40001` 0 次；客户端的 `authSig` 只被读取和拼 URL。缺它时接收侧命中 `"missing 'authSig' when join group"` 直接丢弃 —— 这就是「本机渲染、对方收不到」。
- 取签名的两条原生链路：
  - 新（当前实际走）：`TroopManagerBizHandler.f0(int scene=2, String troopUin, boolean, boolean)` → `IKernelGroupService.createGroupProfileShare(CreateGroupProfileShareReq{info{busiId="group_info_share", resourceId=<群号>, plat=1, templateName="ark_contact"}}, ICreateGroupProfileShareCallback)` → 回包 `CreateGroupProfileShareRsp.templateData` 就是签好的整段 JSON。
  - 旧：`TroopManagerBizHandler.B(String,ZZ)` → `OidbSvcTrpcTcp.0x9162_10`，回包 `join_group_link$RspBody.ark` 同样。
- 落地（`QqBridge.kt`）：`nativeGroupCardArk`（ConcurrentHashMap<群号, JSON>）+ `onNativeGroupCardArk()` + `requestNativeGroupCardArk(groupUin, 4000ms)`；`sendGroupCard` 改为**签名优先**，拿不到才退回自造 JSON。
- 落地（`QqUiHook.kt`）：`hookGroupCardShareArk()` —— hook `com.tencent.mobileqq.troop.troopmanager.api.impl.a#onResult`，读到 `templateName == "ark_contact"` 就把 `templateData` 交给缓存。
- 还有个更省事的来源：`describeArkElement` 解析到**任何**含 `qun.share` + `authSig` 的历史群名片时，按 `jumpUrl` 里的 `uin=` 直接缓存 —— 真机冷启后立刻拿到 `nativeGroupCardArk: cached resource=1136847965 len=1356` / `961114239 len=1331` / `1004342178 len=1372`。
- 「选择群聊」的 `onPickGroup` 改回**发送优先**（`sendGroupCard` → 成功 reload；失败才 `openNativeTroopInfo` 兜底并提示「点右上角分享发送」）。
- 真机：点「选择群聊 → PenOSCrack 交流群」后日志 `sendGroupCard: sent native-signed ark uin=961114239 len=1143`，会话里新增一张群名片（11:40）。
- **仍未验证**：另一台设备上是否正常显示 —— 需要用户用另一个账号确认。
- 教训：`adb install -r` 会换 APK 路径导致 LSPosed 静默不注入，装完必须再跑 `tools/install_and_enable.sh`；重启后会停在锁屏，需 `KEYCODE_WAKEUP` + 上滑，并关掉「USB 用于」对话框。

### 11:02 群名片点击 → 宿主「群资料页」（不是进会话）

- 反馈：`User said (m24083): "群名片是跳转到加群页面 而不是跳转到聊天界面"`，随后确认 `User said (m24147): "刚才那样（群资料页）"`。
- 正解：`QqBridge.openArkJumpUrl(url)` —— 用名片自带的 `jumpUrl` 构造 `Intent(ACTION_VIEW, Uri.parse(url))` 并 `setClassName(HostPaths.PACKAGE, "com.tencent.mobileqq.activity.JumpActivity")`（非 Activity context 加 `FLAG_ACTIVITY_NEW_TASK`），让 QQ 自己解析 `mqqapi://card/show_pslcard?…&card_type=group`。日志 `openArkJumpUrl: launched via=SplashActivity url=…`。
- 真机：点群名片打开 **PenOSCrack 交流群资料页**（群头像、1547 人、群号 961114239、群介绍、活跃/性别/地域占比、群精华、底部「分享群聊 / 发消息」），5 秒后仍停留，不会自动退。
- 两套 UI 的 `GroupCardBubbleMaterial` / `GroupCardBubbleMiuix` 点击统一改为「有 jumpUrl 就交宿主打开资料页，否则退回本地会话」，`HostPageSource` 增加 `openArkJumpUrl(url): Boolean`。
- 走过的弯路（已删除）：试过 `QPublicFragmentActivity` + `public_fragment_class=com.tencent.mobileqq.activity.JoinTroopVerifyFragment` 打「加群页」，真机 1 秒内自己退回，等于打不开；`openNativeJoinTroop` 及其数据层转发已经删干净。
- 取证笔记：截图要在点击后 2 秒内抓，晚了抓到的是退回来的聊天页，会误判成「什么都没发生」。

### 10:22 示例页面：删 4 项、我的频道补示例数据

- `ui/screen/samples/SamplesScreen.kt` 的 `sampleEntries` 去掉「钱包 / 公众号 / 编辑资料 / 关于」四项，剩 11 项（聊天详情、聊天信息、联系人资料、我的文件、服务、分组、我的频道、新的朋友、群聊、界面风格、设置）。
- 独立 App 下「我的频道」原来是空白（数据只来自 `AppDataSources.hostPageSource?.loadJoinedGuilds()`，注入 QQ 时才有）：`ui/screen/contacts/MyGuildsScreen.kt` 里改成 `AppDataSources.hostPageSource?.loadJoinedGuilds() ?: sampleGuilds`，并新增 `internal val sampleGuilds`（4 条：ModernQQ 官方频道 12800 / Compose 中文社区 6400 / Material 3 设计交流 3200 / Miuix 用户组 860），只用 `id/name/memberCount`，不填 `avatarUrl`（避免去下载不存在的图片）。
- 真机（独立 App）：示例页面 11 行，无钱包/公众号/编辑资料/关于；「我的频道」显示 4 条示例频道、成员数正常，`FATAL EXCEPTION` = 0。

### 10:04 Material 侧「界面风格」改用 Expressive 锚定菜单

- 反馈：Material 模式下这个下拉用的是系统 `DropdownMenu`，风格与项目其它菜单不一致。
- 改法：`AboutMaterial.kt` 的「界面风格」行改为 `Box(Modifier.trackPressPosition { styleAnchor = it.round() })` + `OffsetAnchoredExpressiveMenu(expanded = styleExpanded, onDismissRequest = onOpenUiStyle, anchorOffset = styleAnchor)`，菜单项 `DropdownMenuItem(text, trailingIcon = Icons.Rounded.Check)`。与「我的文件」⋮ 菜单、聊天气泡长按菜单同一套组件。
- 踩坑：`content = listOf({...},{...})` 里插入带 `remember` 的块时，若把旧的 `DropdownMenu` 块残留几行删不干净，会报 `No parameter with name 'onClick' found` + `Unresolved reference 'index'`；直接整段重写 `item(key = "entries") { SegmentedColumn(...) }` 最稳。另需补 `remember` / `getValue` / `setValue` 三个 import。

### 10:00 「界面风格」改为下拉候选（Miuix 玻璃下拉 / Material 锚定菜单）

- 反馈：Miuix 下点「界面风格」弹出的是 M3 的 AlertDialog，像 MD3；要求做成主题设置页「顶栏风格」那种下拉。
- 改法：
  - `AboutMiuix.kt` 新增私有 `AboutDropdownPreference(title, items, selectedIndex, backdrop, onSelectedIndexChange)`，与 `ColorPaletteScreenMiuix.kt:895` 的 `ColorPaletteDropdownPreference`、`EditProfileMiuix.kt:404` 同一套实现：`backdrop != null && isRuntimeShaderSupported()` → `top.yukonga.miuix.kmp.glass.GlassDropdownPreference`，否则 `top.yukonga.miuix.kmp.preference.OverlayDropdownPreference`。页面 `backdrop` 来自 `rememberPageBackdrop(enableBlur)`，`Scaffold` 默认 `MiuixPopupHost` 正好是玻璃下拉需要的宿主。
  - `AboutMaterial.kt` 用 `Box { SegmentedListItem(...); DropdownMenu(...) }`，两项带 `Icons.Rounded.Check`。
  - `AboutScreen.kt` 删掉 `UiStyleDialog`（AlertDialog + RadioButton）与内联展开版本，只保留 `styleDialogVisible` 作为下拉开关 + `onPickUiStyle` 落库。
- 踩坑记录：`top.yukonga.miuix.kmp.basic.DropdownImpl(text, optionSize, isSelected: Boolean, index: Int, onSelectedIndexChange)` 是**内联展平**组件，放进页面里只会渲染成左上角一个小胶囊，不是主题设置那种下拉；Miuix 图标集里没有 `Check`（只有 `Ok`），所以行内打勾用 `Text("✓")` 或在 dropdown 内部处理。

### 09:45 发版 v0.9.3（versionCode 19）

- `app/build.gradle.kts` → `versionCode = 19` / `versionName = "0.9.3"`；`app/src/main/resources/META-INF/xposed/module.prop` 同步。
- `./gradlew :app:assembleRelease --console=plain` → `BUILD SUCCESSFUL in 1m 4s`；APK **4,646,329 B**，sha256 `c14696a8fafd8059a72966cc205c485d23a364d6f0df4bb8f081805406bec42b`；`aapt2 dump badging` → `versionCode='19' versionName='0.9.3'`。
- 装机 `Success`，`dumpsys package` → `versionCode=19 versionName=0.9.3`；冷启 `host com.tencent.mobileqq 9.2.55 (12840)`、`loadRecentChats: 12 conversations, avatars=10, c2cAvatars=8/9, groupAvatars=2/3`，`FATAL EXCEPTION` = 0。
- 提交 `6b89d45 release: v0.9.3 (versionCode 19)`，tag `19-0.9.3`；两仓库 release 均上传 `ModernQQ-v0.9.3.apk`（4,646,329 B）：`HaperWu/ModernQQ`、`Xposed-Modules-Repo/io.github.haperwu.modernqq`。
- 本版内容：群名片（发送 + 选择器重做 + 显示分流修复）、语音无声修复与全项验收、+1 语音重发、+1 同步骨架、独立 App 启动即关于页并在其中提供示例页面/界面风格。

### 09:39 群名片在本项目 UI 里被画成「推荐联系人」（已修）

- 反馈：Miuix 下群名片显示成联系人卡片。
- 根因：`ChatMessage.isContactCard` 只判断 `arkJumpUrl.contains("show_pslcard")`，而**个人名片和群名片共用这个 schema**，群名片只是多了 `card_type=group`；所以群名片走进了联系人卡片分支（去查用户头像、副标题写「推荐好友」）。
- 修复：
  - `data/model/Message.kt` 新增 `isGroupCard`（`isContactCard && jumpUrl.contains("card_type=group")`）与 `groupCardUin`。
  - `ChatDetailMaterial.kt` / `ChatDetailMiuix.kt` 在名片分支最前面拦群名片，新增 `GroupCardBubbleMaterial` / `GroupCardBubbleMiuix`：群图标徽标（圆形底 + 「群」字）+ 群名 + 固定副标题「群名片」+ 右侧箭头，点击 push `Route.ChatDetail(chatId = "tim_2_<群号>")`。
- 真机（Miuix）：历史群名片全部变成「群」徽标 + 「群名片：PenOSCrack…」，个人名片仍是头像 + 「推荐好友」；`FATAL EXCEPTION` = 0。
- 顺带清理：临时诊断 hook `hookCardPickerDiag` 已删除。

### 09:16 群名片「对方收不到」的定位结论：缺服务端签发的 authSig

- 用临时探针 `cardProbe2`（`rawData.contains("com.tencent.contact.lua")`）抓了 4 条名片的原始 JSON，其中两条对照最有价值：
  - **我方发的群名片**（msg `7718585209180700087`）：`jumpUrl = mqqapi://card/show_pslcard?src_type=internal&source=sharecard&version=1&uin=961114239&card_type=group`，`legacyUrl` 只有 `group_code`，**没有 authSig，也没有 k/authKey**。
  - **569146273 发的正确群名片**（msg `7718589010832157352`）：`jumpUrl` 带 `authSig=EQ4wSwyVlwRUGdyhklnEjuPnI2HqxgTs84ImGw01SRJ8DN/oLjK19nNa8dosZm33` + `wSourceSubID=40001`，`legacyUrl` 带 `k=RxuQ3mrs0_Z1TFkteqrMEpwT5l1w6dmQ` 和 `authKey=…`，`pcJumpUrl` 与两者一致。
- 这两串东西是**服务端签发的**。`https://qm.qq.com/cgi-bin/qm/qr?...&group_code=961114239` 直接用 curl 访问返回 `var ret = 100001`（未登录/无 authKey 就被拒），所以拿不到 `k/authKey`，`authSig` 更不可能本地算出来。
- 结论：自造 JSON 的群名片**只能本地渲染**（QQ 读本地库里的 Ark 就能画卡），但消息到服务端/对端时缺签名，对方拿不到可解析的卡 → 表现为「自己能看到、别人收不到」。
- 已尝试但没定位到：QQ 原生「选择联系人」名片页的 Activity 类名（`strings -a dex/*.dex | grep 选择群聊` 无命中；`ITroopShareApi` 只暴露 `isNewShareLinkSwitchOn` / `parseArkJson` / `useNewSharePanel` / `a(ArrayList)`；`TroopShareUtilityImpl`、`QRDisplayTroopShareCard` 方法名全被混淆成单字母，`getAuthSig` 只以字段名出现在 dex 里）。
- 现状：探针已删；群名片仍按原生字段发（头像 `_1` + `tagIcon` + `config` 对齐），**但缺少 authSig，对方大概率仍收不到**。

### 09:07 「我的」页不再显示「示例页面」（注入 QQ 时）

- 用户反馈：QQ 里的「我的」仍能看到示例页面入口，但该入口已移到关于页，且只在独立 App 需要。
- `ProfileMaterial.kt` / `ProfileMiuix.kt`：该行改为受 `AppDataSources.chatSource == null` 控制 —— 注入形态不渲染，独立 App 仍保留（虽然独立 App 启动直接落在关于页，一般走不到这里）。
- 编译坑：Material 那份是 `listOf({...},{...})` 的 lambda 列表，直接塞一个裸 `if` 会报「'if' must have both main and 'else' branches」+ 一串 `@Composable invocations can only happen…`；正确写法是把 `if` 包在 `{ … }` 里，并保留列表里的逗号（我第一版删逗号又报了构造器不匹配）。
- 真机（注入 QQ）：我的页只剩 我的文件 / 钱包 / 服务 / 设置 / 关于 / 进入原生 QQ 页面；`FATAL EXCEPTION` = 0。

### 09:03 独立 App 启动即「关于」，关于页内置示例页面与界面风格

- 需求：打开 ModernQQ（独立 App）主界面**只有关于页**；关于页里增加「示例页面」「界面风格」两项。注入 QQ 的形态不动。
- `app/src/main/java/io/github/haperwu/modernqq/ui/ModernQQRoot.kt`：起始路由改为 `if (AppDataSources.chatSource == null) Route.About else Route.Main` —— 独立 App 没有宿主数据源，直接落在关于页；注入形态仍从会话列表开始。
- `ui/screen/about/AboutScreen.kt`：重写为「壳」——`standalone = AppDataSources.chatSource == null`，独立 App 时 `onBack = null`（没有上一级，顶栏不画返回键）；用 `SettingsViewModel` 读 `uiState.uiMode`（**String**，不是 UiMode 枚举，`uiModeFromIndex(index)` 用于写回），内置 `UiStyleDialog`（Material AlertDialog + 两个 RadioButton）。
- `AboutMaterial.kt` / `AboutMiuix.kt`：签名改成 `onBack: (() -> Unit)?` + `onOpenSamples` / `onOpenUiStyle` / `uiStyleLabel`；在 GitHub 条目之上插入一组卡片：「示例页面」「界面风格（右侧显示当前风格）」。
- 真机（独立 App）：冷启动直接是「关于」，无返回箭头；点「界面风格」弹层选 Material → 标签立即变 Material 且页面换成 Material 版；点「示例页面」进入 15 行示例列表；`FATAL EXCEPTION` = 0。
- 注入形态回归：启动 QQ 仍是会话列表（`loadRecentChats` 正常），群名片预览「群名片：PenOSCrack 交流群」不受影响。

### 08:56 名片：新增群名片 + 选择器重做（对齐原生「选择联系人」页）

- 需求：支持发**群名片**，选择器做成 `/sdcard/a4.jpg` 那个样子（QQ 原生「选择联系人」：取消 + 搜索 + 选择好友/选择群聊 + 最近聊天）。
- 新文件 `app/src/main/java/io/github/haperwu/modernqq/ui/screen/chat/CardSharePicker.kt`：一个内容体 `CardShareSheetBody`，Material 走全屏 `Dialog(usePlatformDefaultWidth=false)`，Miuix 走 `GlassDialog`（`showHeader=false`，避免标题重复两次）；三个视图 Recent/Friends/Groups，搜索框过滤。
- 桥接：新增 `QqBridge.sendGroupCard(chatId, groupUin, groupName)` 与 `sendFriendCardByUin(...)`，并把名片 JSON 抽成 `buildCardJson(...)` + 发送抽成 `sendCardArk(...)`。数据层 `MessageSource.sendGroupCard/sendFriendCardByUin`（默认 false）+ `QqHostMessageSource` 转发。
- **群名片被当成个人名片的原因（已修）**：真机抓原生的群名片 JSON 对比后，关键是 `meta.contact.avatar` 必须是 `https://p.qlogo.cn/gh/<gid>/<gid>_1/100`（少 `_1` 就不认），且 `tagIcon` 必须是同一个群头像 URL（原来的实现给的是 null）；另外 `contact` 用「在这里，发现更多~」、`config` 按原样 collect=0/forward=1/reply=0、`meta.contact` 里**不放** `card_type`。改完原生 QQ 能正常渲染成「群名片」卡片（带群头像）。
- 真机：选择器布局与 a4 一致（取消/搜索/选择好友/选择群聊/最近聊天）；选「选择群聊 → PenOSCrack 交流群」发出，日志 `sendGroupCard: chat=… gid=961114239 name=PenOSCrack 交流群`；原生 QQ 会话列表预览「群名片：PenOSCrack 交流群」、气泡是群头像 + 群名 + 「群名片」。

### 08:38 更正：那条「[语音] 1"」文本气泡是 +1 产生的，不是跨端语音

- 用户指出：08:05 那条蓝色 `[语音] 1"` 是**按「+1」**出来的，不是我此前推测的「跨端自发 PTT 结构不同」。原推测作废。
- 真实原因：`QqBridge.sendPlusOne` 对非文本消息一律走 `forwardMessages(chatId, [msgId], [chatId])`，而转发链路对 PTT 只会产出**文本占位**（`[语音] 12"`），于是在本会话里又多了一条文本气泡。
- 修复（`app/src/main/java/io/github/haperwu/modernqq/xposed/QqBridge.kt` 的 `sendPlusOne`）：新增 VOICE 分支——有本地文件就用 `sendVoiceElement(chatId, path, durationMs)` 原样重发一条真语音；拿不到文件（对方语音没下载）才退回 `forwardMessages`，并分别打 `plusOne: repeat voice …` / `plusOne: voice fallback via forward …`。
- 仍未端到端验证：adb 下没法稳定触发语音气泡的 +1（见下），代码路径与 `sendVoiceElement` 本身在「录制发送」流程里已验证可用。
- 顺带发现：冷启动后第一次播放语音时，`z(String,int)` 会抛 `NullPointerException … audioplayer.k.d()`（helper 内层 `k` 为空），靠 `invokePlay` 的 `u(String)` 兜底才成功（`ok=true via=u`）。后续可把 `k` 一并初始化，减少一次无效尝试。

### 08:16 语音：silk 与接收分支补齐验证

用户提供了真 silk 样本 `/sdcard/a.silk`（358,085 B，文件头 `02 23 21 53 49 4c 4b 5f 56 33` = `\x02#!SILK_V3`）。

| 用例 | 做法 | 结果 |
|---|---|---|
| `.silk` 播放 | 把 `/sdcard/a.silk` 覆盖到 `…/ptt/7e850aea….mp3`（同名、内容是 silk），点那条 12" 气泡 | `SoLoadCore: System.loadLibrary, lib = codecsilk suc` + `voicePlay ... ok=true via=z`；2s 后 `voicePause: positionMs=11800 ok=true`（时间轴在走）→ **按文件头识别格式，扩展名不影响**。验证后已用备份恢复原 mp3 |
| 接收分支（对方语音） | 对方 08:04 发来 1" 语音（elem `7718572817679346471`、md5 `6e3fc3347bdfdb207c1fce63e82113fd`、`name=6e3fc3347bdfdb207c1fce63e82113fd.amr`） | 加载时 `voice map: … pttPath=null … mapped=…/244507630` → 自动落盘；点它 → `codecsilk` 加载 + `voicePlay: path=…/6e3fc3347bdfdb207c1fce63e82113fd.amr ok=true via=z` ✔ |

- 顺带发现的解析缺口：**本账号在另一台设备发出的语音**，在我们界面里渲染成蓝色文本气泡「[语音] 1"」（不是语音条）。原因待查（大概率是跨端自发 PTT 落到文本占位，`elementType` 与 `pttElement` 不同），已记入 TODO。
- 又一条取证经验：语音气泡没有任何语义节点，`uiautomator` 里只能看到旁边的「08:04」时间戳；用它反推气泡 y（时间戳 y-100 左右）比按像素找蓝底更稳。

### 04:23 「示例页面」收成子菜单（我的 → 示例页面）

- 背景：示例/演示页面原先只能通过 debug 包的 `qa_route` 深链（`MainActivity` 里 `--es qa_route wallet` 那套）进入，散落且不可发现。
- 新增：
  - `ui/navigation3/Routes.kt`：`data object Samples : Route`。
  - `ui/screen/samples/SamplesScreen.kt`：`SampleEntry(labelRes, route)` + `sampleEntries`（聊天详情 / 聊天信息 / 联系人资料 / 我的文件 / 钱包 / 服务 / 分组 / 公众号 / 我的频道 / 编辑资料 / 新的朋友 / 群聊 / 界面风格 / 设置 / 关于）+ 按 `LocalUiMode` 分发。
  - `SamplesMaterial.kt`：`ExpressiveScaffold` + `SegmentedColumn` 行。
  - `SamplesMiuix.kt`：`HyperTopAppBar` + `groupedCardItems` + `ArrowPreference`（`rememberPageBackdrop(LocalEnableBlur.current)`）。
- 入口：`ProfileMaterial.kt` / `ProfileMiuix.kt` 在「关于」上方新增「示例页面」行（`profile_samples` / `profile_samples_summary`）。
- 字符串：`profile_samples`、`profile_samples_summary`、`samples_title`、`samples_summary`、`samples_chat`、`samples_chat_info`、`samples_contact`、`samples_my_guilds`、`samples_edit_profile`、`samples_color_palette`。
- 真机（独立 App，`io.github.haperwu.modernqq`）：我的 → 示例页面 → 列表 15 项；点「聊天详情」进入示例会话（ModernQQ 项目组），`FATAL EXCEPTION` = 0；Material / Miuix 两种风格均正常渲染。
- 未复现「打开 ModernQQ 主界面直接落在关于页」：`MainActivity` 的 launcher 入口固定 `Route.Main`（`ModernQQRoot.kt:159 rememberNavigator(Route.Main)`），pager `initialPage = 0`，实测冷启落在「消息」。若在别的入口（LSPosed 模块页 / 通知 / 快捷方式）看到关于页，需要具体入口再查。

### 04:12 发版 v0.9.2（versionCode 18）

- 相对 v0.9.1 的实质变更只有一条：`8380beb fix(voice): 适配 QQ 9.2.55 播放入口改名(z/v/u)与设备 helper 初始化(H)，修复语音无声`（另有两条验收/验证文档提交）。
- 版本号：`app/build.gradle.kts:84-85` → `versionCode = 18` / `versionName = "0.9.2"`；`app/src/main/resources/META-INF/xposed/module.prop` → `version=0.9.2` / `versionCode=18`。
- 产物：`app/build/outputs/apk/release/app-release.apk`，4,626,065 B，sha256 `b391b827205b90a49be59e296c2de98c8565e696a032f71c50bbbc720fedaaf9`。
- 装机：`adb -s 3B157N001GB00000 install -r` → `Success`；`dumpsys package io.github.haperwu.modernqq` → `versionCode=18 versionName=0.9.2`；冷启后 `loadRecentChats: 12 conversations, avatars=10`，`FATAL EXCEPTION` = 0。
- 提交 `c31772e release: v0.9.2 (versionCode 18)`，tag `18-0.9.2`；两仓库 release 均有 `ModernQQ-v0.9.2.apk`（4,626,065 B）。
- **仓库名坑（重复踩过）**：模块仓库是 `Xposed-Modules-Repo/io.github.haperwu.modernqq`（haperwu，不是 hapwerwu / hapweru）；`git remote` 里只有 `HaperWu/ModernQQ`，模块仓库只能用 `gh release ... --repo` 显式指定，拼错直接 `HTTP 404`。

### 04:10 语音功能验收（结论：核心链路通过，两项缺样本未覆盖）

验收方式：`screencap` 取图 → 按行统计蓝底像素（`b>190 && r<120 && g<160`）定位气泡带 → 换算设备坐标点击 → `logcat -d --pid=$(pidof com.tencent.mobileqq)` 取证。

| # | 用例 | 结果 | 证据 |
|---|---|---|---|
| 1 | 短语音 2" `.amr` 播放 | 通过 | `voicePlay … ok=true via=z` + `requestAudioFocus` |
| 2 | 长语音 12" `.mp3` 播放 | 通过 | `voicePlay: path=…7e850aea….mp3 ok=true via=z` |
| 3 | 暂停 | 通过 | `voicePause: positionMs=11219 decoder=false ok=true` |
| 4 | 续播 | 通过 | `voiceResume: positionMs=11219 ok=true` |
| 5 | seek | 通过 | `voiceSeek: positionMs=11460 ok=true` |
| 6 | 播放中切另一条 | 通过 | 先点 2"、1s 后点 12"，日志只有新的一条 `voicePlay`（旧的已停） |
| 7 | 播完自动复位 | 通过 | 12s 后截图：图标回到 ▶、进度条回到最左 |
| 8 | 听筒/扬声器切换 | 通过 | 点气泡左侧话筒图标 → `voiceRoute: toggle enabled=true changed=true`，图标由话筒变喇叭 |
| 9 | 快速连点不重复起播 | 通过 | 同帧三次点击只产生 1 条 `voicePlay` + 1 条 `voicePause`（0ms） |
| 10 | 播放中离开页面 | 通过 | `MediaPlayer: _release native called`（资源释放，声音停止） |
| 11 | 录制→发送 | 通过 | 麦克风 → 录音笔 12s → 保存 → 会话出现 12" 蓝色语音条，`ptt/` 落 `.mp3`（461290 B） |
| 12 | `.silk` 播放 | **未覆盖** | 本机 `ptt/` 无 silk 样本（QQ 9.2.55 录音笔产物是 mp3） |
| 13 | 接收分支（对方语音） | **未覆盖** | 群里 13:36/13:37 两条语音不在 34 条解析范围、无 `voice map`/`pttDownload` 日志，`ptt/` 无对方文件，无样本可点 |
| 14 | 独立 App（无宿主）语音 | **未覆盖** | 独立形态的示例数据没有真实语音文件，`File.isFile` 直接拦下 |

- 判据说明：`via=z` 表示走的是 QQ 9.2.55 的新入口 `z(String,int)`（旧名 `A(String,int)` 已不存在）；`voiceDevice: helper ready via H()` 表示设备层 helper `qqaudio.audioplayer.e` 已补建。
- 待补样本的办法：让对端发一条语音，或先在**原生 QQ**里点开群里的那条语音让它落盘，再切回我们界面点同一条。

### 04:08 语音细节验证（短/长、暂停续播、seek、格式、接收分支）

验证环境：设备 `3B157N001GB00000`，宿主 QQ 9.2.55，`ModernQQ` 日志按 pid 过滤（`logcat -d --pid=$(pidof com.tencent.mobileqq)`）。

| 用例 | 样本 | 结果 |
|---|---|---|
| 短语音播放 | 对方/自己 2" `.amr`（`.../2445076301/ptt/b5c3…amr`，4259 B） | `voicePlay try z(2) -> true` / `ok=true via=z`，随后 `MediaFocusControl requestAudioFocus … qqaudio.audioplayer.g`，2s 后 `abandonAudioFocus` ✔ |
| 长语音播放 | 自己录的 12" `.mp3`（`.../ptt/7e850aea26f84019578d75958e260baa.mp3`，461290 B） | `voicePlay … ok=true via=z` ✔ |
| 暂停 | 上条长语音 | `voicePause: positionMs=11219 decoder=false ok=true`（播到 11.2s 时暂停，说明确实在走时间轴）✔ |
| 续播 | 上条 | `voiceResume: positionMs=11219 ok=true`（从 11.219s 重播）✔ |
| seek | 上条 | `voiceSeek: positionMs=11460 ok=true`（拖动进度条到约 80%）✔ |
| 录制→发送 | 输入栏麦克风 → QQ「录音笔」录 12s → 保存 | 会话出现 12" 蓝色语音条；`ptt/` 落 `.mp3`（461290 B）✔ |
| 格式覆盖 | `.amr`（2"）与 `.mp3`（12"） | 均能播 ✔；**`.silk` 本机没有样本**，未覆盖 |
| 接收分支 | 对方发来的语音 | **未跑通**：群里那两条语音在 34 条消息的解析范围外/未触发 `voice map` 日志；`ptt/` 里也没有对方语音文件，无样本可点。代码路径存在（`requestPttDownload` ← 解析到 `ChatMessageType.VOICE && mediaPath == null` 时自动触发），但本轮没有实证 |

- 录制入口说明：点输入栏麦克风走的是 `startSystemVoiceRecord(chat.id)` → 拉起 QQ「录音笔」（设计如此，不是 bug），录完保存后由桥接转码发送；首次会弹「录音个人信息保护政策」，要点「同意并使用」。
- 取证坑：气泡是无语义的自绘 `Surface`，`uiautomator` 拿不到 bounds，只能按截图裁片反算设备坐标（432 宽预览 ≈ ×2.5）；点击前必须等滚动停 2–3 秒，否则点到隔壁的气泡（本轮多次误点成视频页）。
- 遗留：silk 样本、对方语音（接收分支）实测、长语音在「暂停后拖动 seek」组合下的表现。

### 03:57 修复语音播放（QQ 9.2.55 改了两个入口）

- 现象：点语音条无声，`logcat` 只有 `voiceRoute: toggle ...`，紧接着
  `voicePlay: play method A(String,int) not found`。
- 两个真因（都在 `app/src/main/java/io/github/haperwu/modernqq/xposed/QqBridge.kt`）：
  1. **播放入口改名**：QQ 9.2.55 的 `AudioPlayerBase` 里已经没有 `A(String,int)`，实测替代是
     `z(String,int)`（带起点偏移），另有 `v(String,int)`、`u(String)` 两个候选。现在抽成
     `invokePlay(player, path, offsetMs): Pair<Boolean, String>`，按 `z → v → u` 顺序尝试，
     返回命中的方法名并打进日志。
  2. **设备 helper 没被创建**：`CommonAudioPlayer.L()`（老的音频设备初始化入口）在这个版本不存在
     （`NoSuchMethodException`），导致播放器内部字段 `qqaudio.audioplayer.e` 为 null，
     之后任何播放方法都抛 `NullPointerException: ... e.g() on a null object reference`。
     新增 `ensureVoiceDevice(player)`：依次试 `I()/H()/f()/i()/s()/E()` 这些无参方法，
     每次试完检查 helper 字段 —— 实测 **`H()` 能把它建起来**（日志 `voiceDevice: helper ready via H()`）。
- `resumeVoice()` 与 `seekVoice()` 原来也各自找 `A(String,int)`（同样失效），一并改成走 `invokePlay`。
- 真机（单聊 `tim_1_u_ZMgijubPO7KsigerDPkUUg` 里 01:49 那条 2" 语音）：
  - 播放：`voicePlay try z(2) -> true` / `ok=true via=z`，随后 `MediaFocusControl requestAudioFocus ... qqaudio.audioplayer.g`，
    2s 后 `abandonAudioFocus` —— **真的出声了**（`SoLoadCore: System.loadLibrary lib = codecsilk suc`）；
  - 暂停：`voicePause: positionMs=520 decoder=false ok=true`（解码器拿不到，走 stop 兜底并记住位置）；
  - 继续：`voiceResume: positionMs=520 ok=true`（从 520ms 重播）；
  - 拖动进度条 seek：`voiceSeek: positionMs=1361 ok=true`；
  - `FATAL EXCEPTION` = 0。
- 遗留：`VOICE_PROBE = false` 的 `dumpVoicePlayerMethods()` 保留（下次 QQ 改签名时打开即可打印方法表）；
  **语音录制/发送**这条路本轮没动也没验。

### 03:40 发版 v0.9.1（versionCode 17）

- `app/build.gradle.kts` → `versionCode = 17` / `versionName = "0.9.1"`；`app/src/main/resources/META-INF/xposed/module.prop` 同步。
- 产物 `app/build/outputs/apk/release/app-release.apk` 4,624,229 B，sha256 `abb36e02bf29bc524512717ad829ae8b1a53174d0d20c1ee29a4844afd1e2a49`；`aapt2 dump badging` → `versionCode='17' versionName='0.9.1'`。
- 装机 `Success`，`dumpsys package` 显示 `versionCode=17 versionName=0.9.1`，冷启 `FATAL EXCEPTION` = 0。
- 提交 `8643980 release: v0.9.1 (versionCode 17)`，tag `17-0.9.1`；两仓库 release 均上传 `ModernQQ-v0.9.1.apk`（4624229 B）：`HaperWu/ModernQQ`、`Xposed-Modules-Repo/io.github.haperwu.modernqq`。
- 本版内容：「+1」同步骨架（幂等键/冲突策略/失败回退/可替换 transport）+ `PlusOneMarks.unmark`。

### 03:35 「+1」加上服务器同步骨架（幂等键 / 冲突策略 / 失败回退）

- 新增 `app/src/main/java/io/github/haperwu/modernqq/data/repository/PlusOneSync.kt`：
  - `PlusOneAction { Mark, Unmark }`、`PlusOneOp(chatId, msgId, action, updatedAtMs, key)`；
  - **幂等键** `PlusOneOp.keyOf(chatId, msgId, action)` = `"$chatId|$msgId|$action"` 的 MD5（16 进制），重试/重放/重复点击都收敛到同一条；
  - `PlusOneOutbox`（prefs `modernqq_plus_one_outbox`，JSON 数组，上限 500，同 key 只留最新）；
  - `interface PlusOneTransport { kind; push(ops); pull(sinceMs) }` + `NoopPlusOneTransport`（一律 `Unavailable("no-server-transport")`）；
  - `PushOutcome { Ok | Partial(rejected) | Unavailable | Failed }`：Ok/Partial 才 ack（Partial 里被明确拒绝的直接丢弃并记日志），Unavailable/Failed 保留队列等下次；
  - `resolveConflict(current, incoming)`：`updatedAtMs` 大者胜，相同则 **Unmark 胜**；
  - `PlusOneSync.record(...)` 本地立即生效 + 入队；`flush()` 推送；`pullAndMerge(sinceMs)` 拉取并合并。
- `PlusOneMarks` 补 `unmark(chatId, msgId): Boolean`（撤销标记，空会话自动清 key）。
- `ChatDetailScreen.kt`：+1 成功分支由 `PlusOneMarks.mark` 改为 `PlusOneSync.record(chat.id, msgId)`；ON_RESUME 里补 `PlusOneSync.flush()`。
- **现实约束（写进代码注释）**：QQ 没有开放「往服务器写 +1/表情回应」的接口，`sendPlusOne` 只是本地重发/转发，服务器上并没有标记。所以这轮是**可替换的同步骨架**，接服务端时只需实现 `PlusOneTransport` 并赋给 `PlusOneSync.transport`。
- 真机（群 `tim_2_1136847965`，Material）：长按 `666` → `+1` → `plusOne: repeat text ok … msg=7792668632421384921`；`shared_prefs/modernqq_plus_one_outbox.xml` 出现
  `{"chatId":"tim_2_1136847965","msgId":7792668632421384921,"action":"Mark","updatedAtMs":1797103743272,"key":"04bcefa447bcbd418d09df41abf66cbb"}`；
  退出再深链进入会话 → `plusOneSync: unavailable(no-server-transport) pending=1`（**失败回退：本地照常、队列保留**）；
  再次长按同一条点 `+1` → 只走「已 +1」分支，**没有**第二次 `sendPlusOne`，outbox 仍是 1 条（幂等生效）。
- 未验证：`Unmark` 路径（UI 没暴露撤销入口）、`pullAndMerge` 与冲突消解（没有真实 transport）。

### 03:12 单聊举报闭环：不提交，改开对方资料页

**背景**：群聊举报走 `TroopJuBaoUtils.a(activity, 1, uin, true)` → scene 22000，只弹「违规场景」选择页；
单聊曾试 scene 22001，**实测会直接提交举报**（HANDOFF `### 17:57` 的事故记录），所以单聊必须换路子。

**做法**
- `QqBridge` 新增两个方法：
  - `fun openNativeProfileCard(chatId: String): Boolean`（起 `com.tencent.mobileqq.profilecard.activity.FriendProfileCardActivity`，
    带 `uin` / `uin_type` / `source_id` / `from_source`）；
  - `fun chatPeerUin(chatId: String): Long`（`chatPeerUins` 优先，退回 `uid → uinForUid`）。
- `HostPageSource` 增加 `openNativeProfileCard(...)` / `chatPeerUin(...)`，`QqHostPageSource` 转发。
- 两套 ChatInfo 的 `onReport` 统一：
  - 群聊 → `openNativeReport(chat.id)`（选择页，不提交），失败 Toast `chat_info_report_open_failed`；
  - 单聊 → **不调用任何举报接口**，`navigator.push(Route.ContactDetail(chatId, uin = chatPeerUin(chat.id)))` 打开对方资料页，
    并 Toast `chat_info_report_single_hint`「已打开对方资料；单聊举报请在 QQ 内进行」；拿不到 QQ 号才报失败。
- 新文案：`chat_info_report_single_hint`、`chat_info_report_open_failed`（旧 `chat_info_report_failed` 保留未用）。

**真机验证**（群 `tim_2_1136847965`、单聊 569146273，Material 模式）
- 群聊：点「投诉」→ 日志 `openNativeReport: invoked … group=true uin=1136847965 chatType=1` → 弹「违规场景」选择页，未提交；
- 单聊：点「投诉」→ 打开我们自己的「用户资料」页（Haper / QQ 569146273 / 发消息 / 语音·视频通话），期间**没有任何举报 API 调用**；
- `FATAL EXCEPTION` = 0。

**为什么没用宿主原生资料页**：`FriendProfileCardActivity` 用 `uin`/`uin_type` 直接起，日志显示已 launch，但 `topResumedActivity`
仍是 `SplashActivity`、界面停在「聊天信息」——它要 `AllInOne` 之类的内部参数，缺了会自行退出。
`IProfileCardApi`（`classes10.dex`/`classes11.dex`）里有 `isProfileCardActivity(Context)`，其余方法签名尚未取到，留作后续。

### 03:05 编辑资料写回：昵称走内核、签名/性别走 IProfileProtocolService（入口待定）

**做了什么**
- `data/source/AppDataSources.kt`：新增 `interface SelfProfileSource { setSelfNickname / setSelfSignature / setSelfGender }`，
  `object AppDataSources` 加 `var selfProfileSource: SelfProfileSource? = null`。
- `xposed/QqBridge.kt`：
  - `fun setSelfNick(nickname: String): Boolean` —— `ensureServices()` 取 `profileService`，
    反射 `setSelfNick(String, IOperateCallback)`（内核 `com.tencent.qqnt.kernel.api.impl.ProfileService` 里确有这个方法），
    用 `Proxy` 实现 `IOperateCallback` 打 `setSelfNick: onResult code=… msg=…`。
  - `fun updateProfileDetail(entries: Map<String, Any>): Boolean` ——
    `qrouteApiClass("com.tencent.mobileqq.profilecard.api.IProfileProtocolService")` 后调 `setProfileDetail(Bundle)`；
    键值按 `Int/Boolean/String` 塞 Bundle。
  - `internal class QqSelfProfileSource` 把三个 setter 接到上面两个方法；`UiHost` 里注册。
- 两套编辑页（`EditProfileMaterial.kt` / `EditProfileMiuix.kt`）的「完成」按钮改调 `saveSelfProfile(...)`（Material 文件里 `internal`）：
  只提交**改动过的**字段；任一失败 → Toast `edit_profile_save_failed`「保存失败：%1$s（草稿已保留）」并**留在页面**（不 `onBack()`、不动输入框）；
  全部成功才提示 `edit_profile_saved` 并返回；独立 App（`selfProfileSource == null`）维持旧行为。
- 新增文案 `edit_profile_save_failed`（`strings_profile_pages.xml`）。

**验证到哪一步**
- `./gradlew :app:compileDebugKotlin` / `:app:assembleRelease` 通过，`adb install -r` → `Success`，冷启 `FATAL EXCEPTION` = 0。
- **宿主里点不到我们这套 UI**：`我的 → 编辑资料` 打开的是 QQ 原生页（`FriendProfileMoreInfoActivity`，
  日志 `topResumedActivity=com.tencent.mobileqq/.activity.FriendProfileMoreInfoActivity`），
  所以新增的写回逻辑目前只有独立 App（source=null，走旧行为）和「原生打不开」的兜底路径能遇到。

**待定（需要拍板）**
1. 把「我的 → 编辑资料」改成进我们自己的页面（页内再放一行「用 QQ 原生资料页编辑」）；
2. 或者保留原生页为默认入口，另加一个入口（长按 / 次级菜单）进我们的编辑页；
3. `setProfileDetail` 的 `signature` / `sex` 键名与取值来自推测（`IProfileProtocolService` 的调用点里只确认到
   `birthday` / `age` / `key_constellation` 这类整数键），需要真机回读校验才能算数。

### 02:47 编辑资料：生日 / 地区接本地选择器 + 回到「我的」页重拉资料

**需求**（`User said (m22047): "编辑资料生日/地区：接原生编辑或本地选择器，保存后刷新资料页。"`）

**先说清现状（重要）**：宿主 QQ 里「我的 → 编辑资料」走的是 `openNativeEditProfile()`，
打开的是 **QQ 原生资料页**（能看到真实的 头像/签名/昵称/性别/生日 2008-1-1/个性标签/教育经历），
我们自己的 `EditProfileScreen` 只是「原生打不开」时的兜底。所以：
- 宿主里改生日/地区，本来就该用原生页（那边是账号真数据）；
- 我们自己的编辑资料页只在**独立 App**（或原生失败）时出现，这里才需要本地选择器。

**改动**：
- 新增 `app/src/main/java/io/github/haperwu/modernqq/data/repository/EditProfileExtras.kt`
  （`object EditProfileExtras`，prefs `modernqq_edit_profile`，键 `birthday` / `region`，`flow: StateFlow<Snapshot>`，
  `ensureLoaded/saveBirthday/saveRegion`）。类注释写明「宿主没有读写接口，先做本机生效」。
- `EditProfileMaterial.kt` / `EditProfileMiuix.kt`：两行不再是死值 `2000年1月1日` / `中国 · 北京`，
  改成读 `EditProfileExtras.flow`，空值显示「未设置」，点行打开选择器；保存后写 prefs 并 Toast。
- 选择器在 `ui/screen/profile/EditProfilePickers.kt`：生日用 M3 `DatePickerDialog`（两套 UI 共用，`yyyy年M月d日`），
  地区用省级单选列表（Material `AlertDialog` / Miuix `GlassDialog`）。
- 新文案 `app/src/main/res/values/strings_profile_pages.xml`：`edit_profile_unset`「未设置」。
- 「保存后刷新资料页」：`HostPageSource` 加 `refreshSelfProfile(): Boolean = false`，
  `QqBridge.refreshSelfProfile()` 重读 `loadSelfProfile()` 并推给 `LiveProfile`；
  `ProfileMaterial` / `ProfileMiuix` 改成 `LiveProfile.flow.collectAsState()` 优先，并在进入页面时调一次刷新。

**验证**：
- 独立 App：编辑资料页两行显示「未设置 >」；点生日 → 日期选择器 → 选 1 日 → 完成 → 行变 `2026年12月1日`；
  点地区 → 列表 → 选「北京」→ 行变 `北京`；`am force-stop` 后重进仍是这两个值（prefs 持久化）；`FATAL EXCEPTION` = 0。
- 宿主：`我的` 页正常渲染；`profileRefresh` 这条日志**没有在 logcat 里出现**（同一进程里 `loadRecentChats` 等日志正常），
  所以「回到我的页自动重拉资料」这条**尚未验证生效**，先记在这里，别当已完成。

**待办**：查清 `ProfileMiuix/ProfileMaterial` 顶部的 `LaunchedEffect(Unit)` 为何没打日志（是否页面在别的分支渲染）。

### 02:28 建群入口统一抽公共逻辑（消息页加号菜单 = 群聊页摘要卡）

**需求**（`User said (m22009): "建群入口统一：做完 #11 后抽公共逻辑，消息页与摘要卡行为一致"`）：
上一轮把「群聊页汇总卡的创建群聊」接上原生页后，消息页加号菜单里还是**另一份**同样的判断代码，
以后只改一处就会分叉。

**改动**：
- 新增 `app/src/main/java/io/github/haperwu/modernqq/ui/util/CreateGroupEntry.kt`
  ```kotlin
  @Composable
  fun rememberCreateGroupEntry(): () -> Unit {
      val navigator = LocalNavigator.current
      return remember(navigator) {
          {
              val launched = AppDataSources.hostPageSource?.openNativeCreateGroup() == true
              if (!launched) navigator.push(Route.CreateGroup)
          }
      }
  }
  ```
  注释里写明为什么先走原生（内核自研链路缺服务端 `createFlag`，会回 `code=2`）。
- `app/src/main/java/io/github/haperwu/modernqq/ui/screen/contacts/GroupChatsScreen.kt`：删掉本地 lambda 与
  `LocalNavigator`/`Route` import，改 `val onCreateGroup = rememberCreateGroupEntry()`。
- `app/src/main/java/io/github/haperwu/modernqq/ui/screen/chat/ChatPager.kt`：`val createGroupEntry = rememberCreateGroupEntry()`，
  `ChatActions(onCreateGroup = createGroupEntry, …)`。

**真机验证**（四个组合都过了）：
| 形态 | 入口 | 结果 |
|---|---|---|
| 宿主 QQ | 消息页 `+` → 创建群聊 | `openNativeCreateGroup: launched via=SplashActivity`，`topResumedActivity=…QPublicFragmentActivity`，QQ 原生「创建群聊」页 |
| 宿主 QQ | 联系人 → 群聊 → 创建群聊 | 同上（原生页） |
| 独立 App | 消息页 `+` → 创建群聊 | 自研「创建群聊 / 确认(0)」选人页 |
| 独立 App | 联系人 → 群聊 → 创建群聊 | 同上（选人页） |

两轮 `FATAL EXCEPTION` = 0。

### 02:20 群聊页「创建群聊」接宿主原生页，失败回退自研选人页

**需求**（`User said (m21957): "群聊摘要卡建群：接 openNativeCreateGroup，失败回退自研选人页。"`）：
联系人 → 群聊页顶部汇总卡上的「创建群聊」按钮原来只弹「敬请期待」（`showComingSoon`）。

**改动**：
- `app/src/main/java/io/github/haperwu/modernqq/ui/screen/contacts/GroupChatsScreen.kt`：新增
  ```kotlin
  val navigator = LocalNavigator.current
  val onCreateGroup: () -> Unit = {
      val launched = AppDataSources.hostPageSource?.openNativeCreateGroup() == true
      if (!launched) navigator.push(Route.CreateGroup)
  }
  ```
  并把它传给两套 UI。
- `GroupChatsMaterial(groupChats, onCreateGroup)` / `GroupChatsMiuix(groupChats, onCreateGroup)`：签名加参数，
  汇总卡的 `onCreateGroup` 由 `showComingSoon` 换成传入的回调；顺手删掉两份已无用的 `showComingSoon`、
  `comingSoon` 文案引用与 `android.widget.Toast` / `LocalContext` import。

**真机验证**：
- 宿主形态（QQ 内）：群聊页点「创建群聊」→ `openNativeCreateGroup: launched via=SplashActivity`，
  `topResumedActivity=com.tencent.mobileqq/.activity.QPublicFragmentActivity`，页面是 QQ 原生「创建群聊」
  （按分类建群 / 面对面建群 / 从群聊中选择 / 最近联系人列表），没有回 code=2 的问题；
- 独立 App 形态（`io.github.haperwu.modernqq/.ui.MainActivity`，无 hostPageSource）：同一按钮进入我们自己的
  「创建群聊 / 确认(0)」选人页 —— 即回退分支生效；
- 两轮 `FATAL EXCEPTION` = 0。

### 02:12 「回到底部」按钮：滑动中不显示，停手 1s 后才出现

**需求**（`User said (m21904): "滑动时不显示回到底部按钮 停止滑动1s后再出现"`）：
原来按钮的显隐只跟着 `listState.canScrollForward`，手指还在拖/惯性还在滑时它就弹出来了。

**改动**（两套 UI 各一处，逻辑相同）：
- `app/src/main/java/io/github/haperwu/modernqq/ui/screen/chat/ChatDetailMaterial.kt`
- `app/src/main/java/io/github/haperwu/modernqq/ui/screen/chat/ChatDetailMiuix.kt`

```kotlin
var scrollInProgress by remember { mutableStateOf(false) }
LaunchedEffect(listState) {
    snapshotFlow { listState.isScrollInProgress }.collect { scrollInProgress = it }
}
var bottomFabVisible by remember { mutableStateOf(false) }
LaunchedEffect(canScrollForward, scrollInProgress, chat.id) {
    if (canScrollForward && !scrollInProgress) {
        kotlinx.coroutines.delay(1_000)
        bottomFabVisible = true
    } else {
        bottomFabVisible = false
    }
}
```
`bottomButtonVisible = canScrollForward` 改成 `bottomButtonVisible = bottomFabVisible`。
（`LaunchedEffect` 的 key 变化会取消上一次的 `delay`，所以「滑一下 → 停 0.5s → 再滑」不会误显示。）

**真机验证**（群 `tim_2_1136847965`）：
- 2.2s 的长按拖拽，在 0.9s 时截图 → **没有按钮**；
- 拖拽结束后 1s 内截图 → 仍然没有；
- 结束后约 2s 截图 → 按钮出现；
- 点按钮回到底部 → 按钮立刻消失。

**说明**：Miuix 与 Material 是同一份逻辑（两个文件同步改），机器上切换界面风格后复测过一遍行为一致；
这次没有单独再截 Miuix 的图（风格切换入口按坐标点容易点歪）。

### 01:57 名片改为原生格式（com.tencent.contact.lua / view=contact）

**问题**（`User said (m21748): "名片格式不对 我在569146273发了正确格式的名片"`）：
我们发出去的名片是自己拼的 `com.tencent.structmsg` / `view=news`，不是 QQ 原生名片结构。

**取证**：在 `describeArkElement` 里加临时探针把名片类 ARK 的完整 JSON 打出来，从与 569146273 的会话里抓到两条真机名片（群名片 + 个人名片）：

- 群名片：`app=com.tencent.contact.lua`、`view=contact`、`bizsrc=qun.share`、`prompt=群名片: <群名>`，
  `meta.contact.avatar=https://p.qlogo.cn/gh/<群号>/<群号>_1/100`、`tag=群名片`、
  `jumpUrl=…card_type=group&src_type=internal&uin=<群号>&version=1&wSourceSubID=40001`、`nickname=<群名>`、`contact=在这里，发现更多~`。
- 个人名片：同 app/view，`bizsrc=cardshare.cardshare`、`prompt=推荐联系人：<昵称>`，
  `meta.contact{avatar=http://thirdqq.qlogo.cn/g?b=oidb&k=…&kti=…&s=140, nickname, contact=账号：<uin>, tag=推荐好友, tagIcon=null, jumpUrl=…show_pslcard?src_type=internal&source=sharecard&version=1&uin=<uin>}`，
  `config{autosize:0, collect:1, ctime, forward:0, height:225, reply:1, round:1, token:<32hex>, type:"normal", width:526}`，
  顶层还带 `appID/sourceName/actionData/actionData_A/sourceUrl` 与尾部 `text/extraApps/sourceAd/extra` 这些空字段。

**改动**（`app/src/main/java/io/github/haperwu/modernqq/xposed/QqBridge.kt` 的 `sendContactCard`）：
按上面的结构重写 JSON —— `app/view/bizsrc/ver/prompt` 对齐、`meta.contact` 五个字段齐、`config` 数值对齐、
空字段也补上（少字段会让 QQ 走另一套渲染路径）。头像用 `https://q1.qlogo.cn/g?b=qq&nk=<uin>&s=140`。

**真机验证**：
- 发出去的卡片 `cardProbe` 结构已与原生一致；原生 QQ 会话列表预览显示 `推荐联系人：HaHa`；
- 切到原生 QQ 页面看气泡：标题「HaHa」+ 副标题「推荐好友」，结构与原生名片一致；
- **但头像仍是灰色占位图**（试过 https/http 两种 scheme、以及完全不带 avatar 字段，都不行）。

**未解决（已知限制）**：原生个人名片的头像 URL 是 `thirdqq.qlogo.cn/g?b=oidb&k=<不透明串>&kti=<token>&s=140`，
这个 `k/kti` 由 QQ 自己签发，我们既拿不到也给不出等价物；QQ 的名片控件不会退回「按 uin 自己去取」。

### 21:56 发版 v0.9.0（versionCode 16）

- `app/build.gradle.kts:84-85` → `versionCode = 16` / `versionName = "0.9.0"`；`app/src/main/resources/META-INF/xposed/module.prop` 同步 `version=0.9.0` / `versionCode=16`。
- `./gradlew :app:assembleRelease --console=plain` → `BUILD SUCCESSFUL in 1m 10s`；
  APK 4,462,741 B，sha256 `9c92a28cd7a4d58f961d4d15ac7227ee6bee83d3863ff605dcf84280d0e29129`；
  `aapt2 dump badging` → `versionCode='16' versionName='0.9.0'`。
- 装机：`adb install -r` → `Success`；`dumpsys package io.github.haperwu.modernqq` → `versionCode=16 versionName=0.9.0`；
  冷启 `FATAL EXCEPTION` = 0，会话列表正常。
- 提交 `f2c1f67 release: v0.9.0 (versionCode 16)`，tag `16-0.9.0`，push 成功。
- 两仓库 release 均就位（资产名 `ModernQQ-v0.9.0.apk`、4,462,741 B、同一 sha256）：
  `HaperWu/ModernQQ` 与 `Xposed-Modules-Repo/io.github.haperwu.modernqq`。

### 21:52 视频画面：五种渲染实现逐个上机对比，定案 TextureView

用户要求「把那次全部尝试试一遍」。为了能**客观**判断「有没有画面」，先造了洋红样本（`MODERNQQ-TEST`，
见上一条），再把渲染方式做成可切换的五种实现（`app/src/main/java/io/github/haperwu/modernqq/ui/screen/chat/VideoRenderers.kt`），
用 `adb shell settings put global modernqq_video_renderer <mode>` 切换（改完重进播放页生效，不用重编译）。

**实测结果**（同一台机、同一条洋红视频，`screencap` 里画面区的洋红像素占比作为判据）：

| mode | 实现 | 洋红占比 | 结论 |
|---|---|---|---|
| `videoview`（旧默认） | VideoView(SurfaceView) + `PixelFormat.OPAQUE` | 0.000 | 只有声音，画面黑 |
| `videoview_z` | VideoView + `setZOrderMediaOverlay(true)` | 0.000 | 同上 |
| `surface_on_top` | VideoView + `setZOrderOnTop(true)` + TRANSLUCENT | **0.834** | 有画面，但 surface 在窗口之上，**我们的控件被盖住** |
| `texture` | TextureView + `MediaPlayer.setSurface(SurfaceTexture)` | **0.834** | 有画面，控件正常叠在上面 → **选它** |
| `bitmap` | `MediaMetadataRetriever` 逐帧 Bitmap 交给 Compose | **0.834** | 有画面，但 10fps + 单帧解码开销，作兜底 |

**定案**：默认 `texture`（硬件解码、30fps、控件在上）。理由：
- `SurfaceView` 这条路在这套「叠在宿主窗口上的 Compose 覆盖层」里出不了画面（两种 z-order 都试过），
  只有把 surface 顶到窗口之上去（`surface_on_top`）才有画面，但那样返回键/进度条会被盖住，不可接受；
- `TextureView` 是普通 View、参与 Compose 层级，画面与控件都对；
- `bitmap` 保底可用，但要逐帧软解，仅作诊断/兜底。

**顺带修好的**：`VideoPlaybackState` 原来只认 `VideoView`，`texture` 模式下进度条不动。
现在加了 `texturePlayer` 字段，轮询循环按「VideoView / MediaPlayer / bitmap 自管」三分支取值，
`togglePlay`/`seekTo` 也跟着支持 —— 真机确认 `0:02 / 0:06` 正常走动。

**保留**：`modernqq_video_renderer` 这个全局开关（排查/回退用）、洋红测试样本（群里 21:28 那条）、
`screencap` 只能作为「有没有画面」的判据而不能反过来证明黑屏。

### 21:35 视频画面：定位到 SurfaceView 的裁剪与摆放，并留下可辨的测试样本

**用户反馈**（m21602）：「视频还是只可播放音频 画面是黑的」。

**这轮拿到的硬证据**（`dumpsys SurfaceFlinger` + 代码日志）：

- 播放页 `VideoSurface` 里 `VideoView` 布局后 `1080x1920 at (0,228)` —— 尺寸、位置都正确；
- SurfaceFlinger 里对应层 `visible … buffer=… frame=180 geomBufferSize=[0 0 720 1280] contentDirty`
  —— 帧缓冲**是有的、层是可见的**，说明 MediaPlayer→Surface 这一段通着。
- 之前 `clip(RoundedCornerShape(14.dp))` 直接套在 `SurfaceView` 的父 `Box` 上：
  **SurfaceView 不支持裁剪/变换**，父级一旦带 clip，这一层就可能整块变黑（有声音没画面）。
  → 已移除该 clip（`ChatVideoScreen.kt` 的 `VideoSurface` 注释写明原因），改为「不裁剪」；
  需要圆角时只能给上层画遮罩，不能 clip surface。

**为了能客观判断"有没有画面"**，造了一个可辨样本并已发到测试群 `tim_2_1136847965`：
- `ffmpeg -f lavfi -i color=c=magenta:s=720x1280:d=6 -vf drawtext=…'MODERNQQ-TEST'` → `/tmp/testvideo.mp4`（525,605 B，6.0s）；
- `adb push … /sdcard/DCIM/Camera/testvideo.mp4` + `am broadcast … MEDIA_SCANNER_SCAN_FILE` 让它出现在相册；
- 走「+ → 相册 → 选它 → 发送」，聊天里出现洋红缩略图（21:28，0:06）。
- **判据**：播放页若是洋红 + `MODERNQQ-TEST` 白字＝画面正常；若是纯黑＝仍未渲染。
  （不能再拿"聊天录屏"当样本 —— 那玩意儿和底层聊天页长得一模一样，之前就是被它误导的。）

**已回退/保留**：
- 保留 `holder.setFormat(PixelFormat.OPAQUE)`（填掉 SurfaceView 的洞）；
- 保留「用其他应用打开」入口；
- 新增一行排查日志 `videoPlayback: surface WxH at=x,y`（`screencap` 拍不到 SurfaceView，只能靠它确认摆放）。

### 21:20 更正：视频播放一直是正常的（此前「黑屏」是误判），恢复 OPAQUE，保全「用其他应用打开」

**结论更正**：20:00–21:00 这段时间我判定「覆盖层里放 VideoView/TextureView 都出不了画面、视频只有声音」，
**这是错的**。用户指出后我做了取证：

- 把源文件拉出来验内容：`adb shell su -c "cat …/shortvideo/7d28a1110f51….mp4"` → 7,595,221 B，
  `ffprobe` = `720x1584 / 9.754s`，`ffmpeg -vf "select=eq(n\,60)"` 抽第 60 帧 ——
  **画面就是 QQ 聊天页的录屏**（顶部系统媒体通知 `00:00`、聊天里的 666.txt、位置卡片、HaHa 名片都在）。
- 也就是说我之前当成「页面透明、聊天页透出来」的那张截图，其实是**视频自己的内容**在播放。
- 同时 `videoPlayback: surface available` / `first frame rendered` / `AvrFps 121` 这些日志本来就在报正常出帧。

**据此回退的错误改动**：
1. `app/src/main/java/io/github/haperwu/modernqq/ui/screen/chat/ChatVideoScreen.kt` 的 `VideoSurface`：
   恢复 `holder.setFormat(android.graphics.PixelFormat.OPAQUE)`。它解决的是**真问题** ——
   SurfaceView 在窗口上打透明洞，首帧之前洞里透出底下的 QQ 聊天页；OPAQUE 把洞填黑。
   （之前把它当"画面全黑根因"删掉，是误判的一部分。）
2. 移除误加在播放页顶栏的「用系统播放器打开」按钮与其文案 `chat_video_open_external*`。

**保留**：用户明确要求保留「用其他应用打开」这个入口 —— 已按语义改名并保留实现：
- `ChatVideoScreen.onOpenExternal` → `AppDataSources.messageSource.openLocalFile(source)`；
- Material 顶栏 `Icons.Filled.PlayArrow`、Miuix 顶栏 `MiuixIcons.Share`；
- 文案 `chat_video_open_external`「用其他应用打开」、`chat_video_open_external_failed`「没有本地文件，无法用其他应用打开」；
- 真机可用：`videoOpenExternal: openLocalFile ok=true` → `com.heytap.yoli/…SysVideoPlayActivity`。

**真机**：`assembleRelease` 通过、`install -r` `Success`、冷启 `FATAL EXCEPTION` = 0，
播放页顶栏恢复成「返回 / 视频 / 用其他应用打开 / 保存视频」四个按钮。

**教训**（写在这里防复发）：
- 判断"视频有没有画面"不能只看 `screencap`：它拍不到 SurfaceView 的合成层，黑屏截图不等于没画面；
- 看到"页面里出现熟悉的 UI"时，先怀疑**视频内容本身**就是录屏，而不是合成出问题 —— 拉源文件抽帧比对最省事。

### 20:44 视频页：确认「用系统播放器打开」可用；应用内出画面仍未解决

**已验证可用（这是目前唯一能看到画面的路径）**：
- 播放页顶栏「用系统播放器打开」按钮（Material `Icons.Filled.PlayArrow` / Miuix `MiuixIcons.Share`，两套都在），
  点下去 → `fileOpen: ok name=7d28a1110f51…mp4 mime=video/mp4 authority=FileProvider7Helper` →
  `videoOpenExternal: openLocalFile ok=true` → 起 `com.heytap.yoli/com.oplus.video.ui.SysVideoPlayActivity`，
  系统播放器正常播放（真机确认）。
- 注意：**点这个按钮要等悬浮控件完全出现**（单击画面后约需 0.9s；控件 3s 后自动隐藏，
  在 0.2s 内连点会被 `AnimatedVisibility` 动画吞掉，日志里连 `tap` 都不会出现）。

**仍未解决**：应用内播放页依旧只有声音、画面全黑。本轮新增的排除项：
- `RichMediaBrowserApiImpl.enterVideoPreview` 的实际实现是
  `enterToGallery(AIOMsgItem, List<AIOMsgItem>, View, vp2.c, ArrayList, Context, Bundle)`
  （`classes7.dex`，`9f5c94: invoke-direct/range {v0…v7}`），需要 7 个实参且包含内部类型 `vp2.c`；
  我们只传 `null` 锚点时它会静默不弹页，传 `decorView` 则抛 `InvocationTargetException` —— 这条路要凑齐内部参数才可能通。
- `TextureView` 那条：`onSurfaceTextureUpdated` 会回调（有帧），但屏幕上没有任何画面，
  说明问题在「覆盖层窗口的合成」而不是解码。

**当前可交付状态**：视频默认仍进我们的播放页（黑屏，但能听、能拖进度、能全屏），
顶栏提供「用系统播放器打开」作为逃生口；`MEDIA_INFO_VIDEO_RENDERING_START` 会关掉转圈。
`FATAL EXCEPTION` = 0，两套 UI 都已装机确认按钮存在。

**下一步建议**（按可行性排序）：
1. 在模块 APK 里加一个自己的 `PlayerActivity`，用 QQ 的 FileProvider URI + `FLAG_GRANT_READ_URI_PERMISSION` 打开文件，
   在自己的窗口里播（跨 uid 读文件必须走这个授权，不能直接读 QQ 私有目录）；
2. 或者凑齐 `enterToGallery` 的 7 个参数交给宿主画册页；
3. 兜底：把「用系统播放器打开」提到视频气泡的长按菜单里，减少一次进黑屏页的操作。

### 20:33 ⚠️ 视频「只有声音、画面全黑」——调查过程与当前状态

**现象**：`User said (m21158): "视频只可播放音频 画面是黑的"`。我们自己的播放页
（`ChatVideoScreen` + `ChatVideoMaterial/Miuix`）能出声、进度条会走，但画面区域全黑。

**已排除 / 已试过的方案（都真机跑过）**：
1. **`holder.setFormat(PixelFormat.OPAQUE)`**（之前为修「打洞透出聊天页」加的）——
   怀疑它让 SurfaceFlinger 把洞填成不透明黑，已删除；删掉后仍然黑。
2. **`TextureView` + `MediaPlayer`**（替换 VideoView）——
   `onSurfaceTextureAvailable` 与 `onSurfaceTextureUpdated` 都回调（日志 `first frame drawn`），
   解码器 `c2.qti.avc.decoder 720x1584 AvrFps 121` 确实在出帧，**但屏幕上依旧没有画面**；
   而且整页（含黑底）在 `screencap` 里变成透明/残缺。
3. **把播放页包进独立全屏 `Dialog` 窗口** —— 页面变成「全黑 + 转圈」，视频仍然不可见。
4. **交给宿主原生播放**：`IRichMediaBrowserApi.enterVideoPreview(AppRuntime, Context, View, AIOMsgItem, long, boolean, boolean, Bundle, List)`
   - `AIOMsgItem` 实现类是 `com.tencent.mobileqq.aio.msg.ShortVideoMsgItem`（`VideoMsgItem` 不存在），
     构造 `ShortVideoMsgItem(MsgRecord)` 能成功；
   - 锚点 View 传 **null** → 方法正常返回，但**不弹播放页**（只有声音从后台出来）；
   - 锚点 View 传 `activity.window.decorView` → `InvocationTargetException`（内部异常 message 为 null）。

**当前结论（写下来避免重复踩）**：本模块的 UI 是叠在 QQ 窗口上的**一层 ComposeView**，
视频类 `SurfaceView`/`TextureView` 在这种「宿主窗口 + 覆盖层」结构里合成不出来 ——
解码在跑、帧在出，就是不显示。继续在覆盖层里换播放控件是死路。

**本轮实际落地的改动**：
- `app/src/main/java/io/github/haperwu/modernqq/ui/screen/chat/ChatVideoScreen.kt`：
  - 删掉 `holder.setFormat(PixelFormat.OPAQUE)`（保留 `setBackgroundColor(BLACK)`），并写明注释为什么不能加；
  - `setOnInfoListener` 里捕获 `MEDIA_INFO_VIDEO_RENDERING_START`，日志 `videoPlayback: first frame rendered`，
    同时把 `buffering` 置 false（不再无限转圈）；
  - 新增 `onOpenExternal`：把本地视频文件交给系统播放器（`AppDataSources.messageSource.openLocalFile`），
    失败 Toast「没有本地文件，无法用系统播放器打开」。
- 两套 UI 顶栏各加一个「用系统播放器打开」按钮（Material `Icons.Filled.PlayArrow`、Miuix `MiuixIcons.Share`），
  与原有的「保存视频」并排。
- 新文案：`chat_video_open_external`「用系统播放器打开」、`chat_video_open_external_failed`。
- 编译通过、装机 `Success`、`FATAL EXCEPTION` = 0。

**下一步（未做，需要决策）**：
- 方案 A：**把视频播放移到模块自己的 Activity**（独立窗口，不受覆盖层影响）——这是架构上的正解，
  但模块目前没有 Activity，需要新增 + 从 `UiHost` 拉起；
- 方案 B：用 `enterVideoPreview` 但找到 QQ 传的锚点 View 到底要什么类型（`dexdump` 里
  `RichMediaBrowserApiImpl.enterVideoPreview` 对 View 有判空与类型使用，需要逐条读指令）；
- 方案 C：直接调用 QQ 的短视频播放 Activity（`ShortVideoPlayerActivity` 之类），以 `Intent` 起在宿主进程里。

### 19:44 聊天页顶栏：头像不再压住返回键（长标题场景）

**问题**：聊天页顶栏「头像 + 名字」整组居中是把**整条顶栏宽度**当画布的：
`ChatTopBarTitleWithAvatarMiuix` 里 `maxTitleWidth = maxWidth - avatar*2 - gap*2`，
`groupLeft = (maxWidth - groupWidth)/2` —— 完全没算返回键（44dp）和右侧更多键（44dp）。
标题一长（比如这个 20 位的群号 1234566764646464646），整组就往左顶出去，把返回键盖住了。

**修复**：
- `app/src/main/java/io/github/haperwu/modernqq/ui/screen/chat/ChatDetailMiuix.kt`
  - 新增 `sideReservePx = with(density) { 56.dp.roundToPx() }`（44dp 按钮 + 间隙）；
  - `innerWidth = maxWidth - sideReservePx * 2`，`maxTitleWidth = innerWidth - avatar - gap`；
  - 整组在 **innerWidth 内**居中：`groupLeft = sideReservePx + (innerWidth - groupWidth)/2`。
  这样头像左边界永远 ≥ 56dp，不会压到返回键。
- `app/src/main/java/io/github/haperwu/modernqq/ui/screen/chat/ChatDetailMaterial.kt`
  - 同策略的 overlay 原来 `padding(horizontal = 48.dp)`，而 M3 顶栏按钮占满 48dp 会贴脸，
    改成 `56.dp`，与 Miuix 侧数值统一。

**真机验证**（1080x2376）：
- Miuix + 长标题群（`tim_2_1136847965`，20 位群号）：返回箭头完整可见，头像在其右侧，
  标题在更多键前省略成「123456676464646…」；
- Miuix + 短标题单聊（Haper）：返回、头像、名字、更多四段互不重叠，整组仍居中；
- Material + 同一个长标题群：返回箭头与头像之间有明显间隙，标题同样省略；
- 两轮 `FATAL EXCEPTION` = 0。

**提醒**：这个 bug 是当初「把头像+标题整组居中」时引入的（只算组宽、没算两侧按钮占位）。
以后改这类顶栏 overlay，务必用「可用区（扣除两侧按钮）内居中」而不是「整栏居中」。

### 19:30 视频页全屏切换改成图标（两套 UI 共用一份自绘 ImageVector）

**起因**：Miuix 图标集（`top.yukonga.miuix.kmp.icon.extended`，实测 156 个）**没有** `Fullscreen` /
`FullscreenExit`，所以 Miuix 侧早先只能退化成文字按钮「全屏 / 退出全屏」，和 Material 侧的图标按钮不一致。

**实现**：新增 `app/src/main/java/io/github/haperwu/modernqq/ui/screen/chat/VideoIcons.kt`，
用 `ImageVector.Builder` + Material Icons 的公开路径数据自建 `FullscreenIcon` / `FullscreenExitIcon`
（24dp 视口，四个角块；`fill` 只是占位，颜色交给 `Icon` 的 `tint`）。
- Material（`ChatVideoMaterial.kt`）：`Icons.Filled.Fullscreen/FullscreenExit` → 共享图标，顺手删掉两个 icons import。
- Miuix（`ChatVideoMiuix.kt`）：`TextButton(text = 全屏/退出全屏)` → `IconButton(40.dp, backgroundColor = White 0.12f, cornerRadius 20.dp)`
  + `MiuixIcon(tint = White, 22.dp)`；`TextButton` import 随之删除，类注释同步改。
- 文案 `chat_video_fullscreen` / `chat_video_exit_fullscreen` 保留，用作 `contentDescription`（无障碍不退化）。

**真机验证**（群 `tim_2_1136847965` 的视频消息）：
- Material：未全屏时图标是「四角朝外」，点一下进入全屏（顶栏消失）后变成「四角朝内」；
- Miuix：同一位置的圆底图标按钮（不再是文字），点击同样在「朝外/朝内」间切换；
- 两轮 `FATAL EXCEPTION` = 0。

**已知边界**：图标是自绘矢量（路径取自 Material Icons 的公开数据），不是 Miuix 官方图标；
若后续 Miuix 补了 `Fullscreen`，可以直接换成官方图标（只改 `VideoIcons.kt` 的用法处）。

### 19:22 名片卡片重做：头像 + 姓名 + 副标题，点击进自家资料页

**起因**：名片（推荐联系人）以前和普通分享卡片共用 `ArkCardBubbleMaterial/Miuix`，
显示成「来源=分享 / 标签=推荐联系人 / 标题=名字 / 页脚=prompt」的通用 Ark 样式，
点击只会把 `mqqapi://card/show_pslcard?...` 丢给宿主 `JumpActivity`，体验和 QQ 差很远。

**模型**（`app/src/main/java/io/github/haperwu/modernqq/data/model/Message.kt`）：
- 两个**计算属性**（历史消息零迁移）：
  - `val isContactCard get() = arkJumpUrl.contains("show_pslcard", ignoreCase = true)`；
  - `val contactCardUin: Long` —— 从 `arkJumpUrl` 的 `uin=` 参数解析，解析不出为 0。
- 名片只带 uin 不带 uid，但 `loadUserProfile(chatId, uid, uin)` 内部会 `uidByUin`，所以 uin 足够开资料页。

**桥接**（`app/src/main/java/io/github/haperwu/modernqq/xposed/QqBridge.kt`）：
- 新增 `fun avatarPathForUin(uin: String): String?`：`uidByUin` → 复用私有 `userAvatarPath(uid, uin)`
  （Kernel 头像 → legacy proavatar → hash 目录 → CDN 缓存，取不到会顺手发起一次下载）。
- `data/source/AppDataSources.kt` 的 `ContactSource` 加默认方法 `avatarPathForUin(uin: String): String? = null`，
  `QqContactSource` 转发到桥接。

**界面**（两套同步）：
- Material：`ChatDetailMaterial.kt` 的 `ArkCardBubbleMaterial` 在 `com.tencent.map` 分支后加
  `if (message.isContactCard) { ContactCardBubbleMaterial(...); return }`；
  新 composable = `Surface(shape 16dp, color = 气泡色)` + `ChatAvatar(44dp, avatarPath)` +
  姓名（`titleSmall`，单行省略）+ 副标题（`arkTag` 或「个人名片」，`labelSmall`）+ 右侧箭头
  （`Icons.AutoMirrored.Filled.KeyboardArrowRight`，本文件没有 `Icons.Rounded.*` 的既有用法）。
- Miuix：`ChatDetailMiuix.kt` 同结构，用 `Box(clip RoundedCornerShape(16.dp), background(container))` +
  `MiuixTheme.textStyles.title4 / footnote2` + `MiuixIcons.ChevronForward`。
- 点击：`uin != 0` → `navigator.push(Route.ContactDetail(contactId = "", chatId = message.chatId, uid = "", uin = uin))`；
  否则退回 `arkJumpUrl`（`ExternalLink.open`）；都没有就 Toast 新文案
  `chat_contact_card_open_failed`「打不开这个名片的资料页」。副标题兜底文案 `chat_contact_card_subtitle`「个人名片」。

**真机验证**（群 `tim_2_1136847965`，自己给自己发一张 HaHa 的名片）：
- 发送日志 `sendContactCard: chat=… uid=u_nG02j6ZjCZtlOdY-PlKJGQ uin=2909828061 name=HaHa`；
- Miuix 模式：气泡是圆角卡片，头像为 HaHa 真实头像，副标题「推荐联系人」，右侧箭头；
- 点卡片 → 进「用户资料」页，头像/昵称 HaHa/QQ 号 2909828061/签名都在，
  日志 `userProfile: chat=… uid=… uin=2909828061 isFriend=true kernelBuddy=true name=HaHa avatar=true`；
- 切到 Material 再发/再点：卡片与资料页同样正常；两轮 `FATAL EXCEPTION` = 0。

**已知边界**：
- 只验证了「自己发出的名片」；别人发来的名片 Ark 结构一致（同一 `jumpUrl` 形态），但**未实测**。
- 名片没有 uid，若 `uidByUin` 查不到（非好友且无缓存），资料页会走 `loadFailed` 分支显示加载失败。
- 头像取不到时 `ChatAvatar` 的「首字渐变」兜底仍在（不会出现空白圆圈）。

### 19:10 系统消息（灰条）解析扩展 + 原文可展开

**起因**：灰条原来只覆盖 JSON / XML / 撤回 / 好友 / 群 / 本地 / feedMsg / fileReceipt 几类，
落到 `[系统消息]` 就只剩一句「看不懂」，用户也没法自己看原始内容。

**解析侧**（`app/src/main/java/io/github/haperwu/modernqq/xposed/QqBridge.kt`）：
- 用 dexdump 摸了 `GrayTipElement` 的**权威字段表**（`classes2.dex` 定义，14 个子元素）：
  `aioOpGrayTipElement / blockGrayTipElement / buddyElement / emojiReplyElement / essenceElement /
  feedMsgElement / fileReceiptElement / groupElement / jsonGrayTipElement / localGrayTipElement /
  proclamationElement / revokeElement / walletGrayTipElement / xmlElement`。
- 新增四类分支（原来直接掉到兜底）：
  - `emojiReplyElement` → 「有成员用表情回应了消息」；
  - `blockGrayTipElement` → `getBlock()` 为 true「该会话的消息已被屏蔽」，false「消息屏蔽已解除」；
  - `walletGrayTipElement` → 解 `getReceiverRichContent/getSenderRichContent/getBroadcastRichContent`
    的 UTF-8 JSON，取 `title/summary/wishing/desc/content/text` 之一；
  - `aioOpGrayTipElement` → 「会话操作提示（type=N）」（operateType 语义无公开文档，不猜）。
- XML 灰条提取增强（`xmlGrayText`）：属性名增加 `brief/desc/message/tips/tip`；
  没有可读属性时再扫标签体 `<title|summary|content|text|desc|brief>…</…>`。
- 新增 `grayTipRaw(gray)`：拼出 `subElementType=N` + `json=`/`abstract=`/`xml=`/`localExtra=`；
  这些都没有就退回 `gray.toString()`（各子元素都有 toString，能一眼看到 operatorNick/wording 等）。
  上限 `GRAY_TIP_RAW_MAX = 4000` 字符。

**模型侧**：`ChatMessage` 加 `systemRaw: String = ""` 与 `systemUnknown: Boolean = false`
（`data/model/Message.kt`）；`ElementInfo` 同名两字段，`describeElements` 的
`ELEMENT_TYPE_GRAY_TIP` 分支改成 `ElementInfo(type = SYSTEM, content = text, systemRaw = …, systemUnknown = text == GRAY_TIP_FALLBACK_TEXT)`。
`systemUnknown` 只在真的掉到 `[系统消息]` 兜底时为 true。

**界面侧**：
- Material（`ui/screen/chat/ChatDetailMaterial.kt`）：`SystemMessageMaterial(text, raw, unknown)`，
  有 `raw` 时胶囊 `clickable` → `AlertDialog` + `SelectionContainer` + 竖向滚动展示原文；
  `unknown` 时正文后面追加「· 点击查看原文」。
- Miuix（`ui/screen/chat/ChatDetailMiuix.kt`）：同签名同交互，弹层用新增的
  `ui/component/miuix/glass/GlassDialogs.kt#GlassRawTextDialog(show, onDismissRequest, title, text, closeText)`
  （`GlassDialog` + 可滚动的 `SelectionContainer` + 单个「关闭」按钮）。
- 新增文案：`chat_system_raw_title`「系统消息原文」、`chat_system_raw_hint`「点击查看原文」、
  `chat_system_raw_close`「关闭」。

**真机验证**（群 `tim_2_1136847965`）：发一条文本 → 撤回，生成灰条「你猜猜撤回了什么。」；
- Miuix 模式点灰条 → 玻璃弹层「系统消息原文」，内容为
  `subElementType=1` + `GrayTipElement{subElementType=1,revokeElement=RevokeElement{operatorNick=Haper,
  … isSelfOperate=true,wording=你猜猜撤回了什么。},…}`；
- 切到 Material 再点 → M3 对话框同样弹出、内容一致；两轮 `FATAL EXCEPTION` = 0。

**已知边界**：
- `systemUnknown` 的「兜底文案 + 点击查看原文」这条分支**没有真实数据触发过**（手上的灰条都能识别）。
- `aioOpGrayTipElement` 只给中性描述：`operateType` 的取值含义没有公开定义，不臆测。
- 原文是快照不是原文二进制：XML 截断到 4000 字符，钱包 richContent 只取可读 JSON 字段。

### 19:00 「+1」标记改为按会话持久化 + 非文本复读的失败提示

**问题**：气泡旁那个小「+1」原先只存在 `ChatDetailScreen` 的 `remember` 里，离开聊天页再进来标记就没了，
同一条消息还会被再点一次；非文本消息（图片/视频/语音/文件/红包/聊天记录）复读走「转发到当前会话」，
但失败时只弹一句笼统的「+1 失败」，用户不知道是哪种失败。

**改动**：
- 新增 `app/src/main/java/io/github/haperwu/modernqq/data/repository/PlusOneMarks.kt`：
  prefs `modernqq_plus_one`，按 `chatId -> Set<msgId>` 存，内存 `cache` 兜住热路径；
  每个会话最多留 200 条（`MAX_PER_CHAT`，超了丢最旧）；提供 `marks / mark / clear`。
  只记「本机自己点过的」，不读服务器表情回应状态。
- `app/src/main/java/io/github/haperwu/modernqq/ui/screen/chat/ChatDetailScreen.kt`：
  `plusOneMessageIds` 初值改成 `PlusOneMarks.marks(chat.id)`；成功（或兜底转发成功）后
  `PlusOneMarks.mark(chat.id, msgId)`，再点亮标记。
- `app/src/main/java/io/github/haperwu/modernqq/xposed/QqBridge.kt` 的 `sendPlusOne`：
  **文本**重发失败时补一条兜底 —— 走 `forwardMessages(chatId, [msgId], [chatId])`（转发到当前会话），
  日志 `plusOne: text fallback via forward … ok=…`；非文本原本就是这条转发链路。
- `app/src/main/res/values/strings.xml` 新增 `chat_plus_one_forward_failed`
  「+1 失败：这条消息无法转发到当前会话」；`ChatDetailScreen` 里按消息类型选文案
  （文本 → `chat_plus_one_failed`，非文本 → 新文案）。

**真机验证**（`3B157N001GB00000`，群 `tim_2_1136847965`）：
- 长按视频消息 → 菜单「+1」→ `forwardMessages: msgs=1 dst=1 code=0 msg=success` +
  `plusOne: repeat via forward … type=VIDEO ok=true`，气泡左侧出现「+1」标记；
- 退出聊天页再进（深链重进）→ 标记仍在；`su -c 'cat /data/data/com.tencent.mobileqq/shared_prefs/modernqq_plus_one.xml'`
  确认落盘，形如 `<set name="tim_2_1136847965"><string>7792541138979594220</string></set>`；
- `install -r` 后冷启（进程重启）→ 两个「+1」标记依旧显示，`FATAL EXCEPTION` = 0。

**已知边界**：
- 标记只代表「本机点过」，换设备/清数据即丢；不做服务器同步。
- 「已经 +1 过了」的判断依赖这份本地记录，所以对「别人也点过 +1」的消息仍显示为未点过。

### 18:47 设置写回模块 App：显式组件广播（四条通道试错记录）

需求：宿主（QQ 进程）里改的设置要写回模块 App 自己的偏好，跨进程重启都保持。

**四条通道，前三条真机全废（这是本轮最值钱的结论）**：

| 通道 | 结果 |
|---|---|
| `getRemotePreferences("settings").edit()` | `UnsupportedOperationException: Read only implementation` —— libxposed 给宿主的是只读实现 |
| `ContentResolver.call(content://<模块>.settingssync, …)` + 自建 provider | `IllegalArgumentException: Unknown authority`，而同一个 authority 在 `PackageManager.resolveContentProvider` 能解析且 `exported=true`、`getPackageInfo` 也拿得到（包可见性没问题） |
| `startService`（显式组件） | `BackgroundServiceStartNotAllowedException: app is in background` —— 被禁的是**模块 App 自己** |
| **显式组件广播 → 模块自己的 receiver** | ✅ 通了 |

**实现**：
- `app/src/main/java/io/github/haperwu/modernqq/sync/SettingsSyncReceiver.kt`（新）：`exported=true` 的 manifest receiver，收到 `keys` + `values`(Bundle) + `clear` 后用**自己的** Context 写 `shared_prefs/settings.xml`，日志 `settingsSync: receiver write clear=… written=… ok=…`。
- `app/src/main/java/io/github/haperwu/modernqq/xposed/HostSettingsPrefs.kt`：
  - 写本地（QQ 的 `modernqq_host`）保持同步落盘 + 通知监听者，行为不变；
  - 同一批改动丢进 `pendingRemote` 队列，单线程 `modernqq-settings-sync` 去 `sendBroadcast(显式组件 + FLAG_INCLUDE_STOPPED_PACKAGES)`；
  - **启动时全量补发**（`scheduleFullResync()`）：广播没有回执，模块 App 处于 stopped 时首次广播会被系统拦掉，所以每次 QQ 进程起来把 `local.all` 整份推一次来收敛；
  - 不再用 `remote.edit()`，也不再需要 provider（已删）。
- `app/src/main/java/io/github/haperwu/modernqq/xposed/HostPaths.kt`：新增 `MODULE_PACKAGE = "io.github.haperwu.modernqq"`。

**真机验证**（`3B157N001GB00000`，QQ 9.2.55）：
- 宿主里切「双击加一」→ `settings sync: sent 1 keys clear=false to module receiver` → `settingsSync: receiver write clear=false written=1 ok=true`；
- 两份文件同步：`modernqq_host.xml` 与模块 `settings.xml` 的 `enable_double_tap_plus_one` 一致（先 false 后 true 各测一轮）；
- 重启 QQ 后设置保持、`FATAL EXCEPTION` = 0；模块 `settings.xml` 现在有 11 个 key，与宿主完全对齐。

**已知限制**：
- 模块 App 被系统/OEM 标成 stopped（例如刚 `install -r` 之后）时，广播会被
  `OplusAppStartupManager: prevent start io.github.haperwu.modernqq … scenePriority = 0` 拦掉；
  点开过模块 App 一次即解除，之后靠启动时全量补发收敛。
- 广播是「发出即算成功」，没有回执；写失败的窗口靠下一次改动或下次进程启动兜底。

### 18:21 「新的朋友」去重 / 方向分组 / 接受后状态同步

- 三条需求逐一核对后的落点：
  1. **去重**：桥接层原来用内联的 `"${isIncoming}:$who"` 作为去重键，UI 层再没有兜底；现在把键抽成
     `FriendRequest.listKey`（`data/model/Content.kt`，= `方向:uid ?: uin ?: id`），
     桥接与 UI 共用同一个定义，`QqBridge.loadFriendRequests` 改成 `distinctBy { it.listKey }`；
     页面侧新增 `dedupeFriendRequests(list)`（排序「pending 优先 → 新申请优先」+ 按 listKey 去重），加载后统一过一遍。
  2. **方向分组**：本来就有「收到 / 发出」两段（`SegmentedColumn` / `groupedCardItems`，空分组自动隐藏）；
     这次修的是**键的唯一性**——原来 `NewFriendsMiuix` 用 `CardItem(request.id)`，而 `id` 就是 uid，
     同一个人同时有「收到」「发出」两条时会撞 LazyColumn key（历史崩溃 `Key "incoming:u_xxx" was already used`）；
     Material 侧用 `in_${index}_${request.id}` 虽然带下标，但行匹配仍按 `id`，会一次改到两条。
     现在 Material 的 item key 与 Miuix 的 `CardItem` 都用 `request.listKey`。
  3. **接受后状态同步**：`onRespond` 改成
     - 逐行 `busyKeys`（原来是全局 `actionInProgress`，一处操作锁住整列表）；
     - **乐观更新**：先在本地把该行置为 `ACCEPTED`/`REJECTED`（行右侧立刻从按钮变成「已同意/已拒绝」标签）；
     - 宿主返回成功后 `refreshTick += 1` 重新拉列表，并用 `localStates` 覆盖表兜底：
       服务端有延迟时宿主仍报 PENDING，覆盖值让行保持已处理状态，等宿主也报出非 pending 才退役；
     - **失败回滚**：`rollback(key, before)` 把这一行还原成操作前状态 + Toast `group_manage_failed`。
- 验证（`3B157N001GB00000`，QQ 9.2.55）：`assembleRelease` 通过、装机 `Success`；
  「新的朋友」页正常渲染，日志 `manage: newFriends normal=0 filtered=0 total=0 incoming=0 outgoing=0 gotCallback=true reqCode=0`，
  `FATAL EXCEPTION` = 0。
- **未验证**：本机没有任何真实好友申请（宿主返回 0 条），去重/乐观更新/失败回滚三条分支没有真实数据可跑；
  不接受「自己造一条好友申请」的做法（会打扰真人），所以只做到编译 + 空列表渲染 + 静态审查。

### 18:08 「我的文件」接宿主事件刷新（不再是一次 LaunchedEffect）

- 问题：`FilesMaterial` / `FilesMiuix` 原来各有一个 `LaunchedEffect(Unit)`，只在首次进入读一次
  `loadStorage()` / `loadFiles()`，之后宿主来了新消息（可能带新文件）页面完全不动。
- 方案（数据层 + 页面层分工，避免推送一来就全量扫描）：
  - 新增 `app/src/main/java/io/github/haperwu/modernqq/data/repository/LiveFiles.kt`：
    `Snapshot(files, storage, loadedAt)` + `state: StateFlow<Snapshot?>` + `version: StateFlow<Int>`；
    `invalidate()` 只把 `version` +1（零 IO），`publish(snapshot)` 由页面算完回填，`peek()` 取当前快照。
  - 宿主侧：`QqBridge.liveRefreshLoop()`（推送去抖循环里 `LiveChats.refresh()` 之后）调 `LiveFiles.invalidate()`，
    日志行追加 `filesDirty=true`。
  - 页面侧：`FilesScreen.kt` 新增 `rememberMyFilesUiState()`，两套 UI 改成 `val myFiles = rememberMyFilesUiState()`
    再取 `storage/files/loading`；触发条件 = 首次进入 + `LiveFiles.version` 变化 + `ON_RESUME`，
    800ms 去抖 + 两次扫描最小间隔 2000ms，且只在 `RESUMED` 时才真读数据（后台不白跑）。
  - 首次有无缓存也分流：有宿主数据源且 `LiveFiles.peek()` 有值就直接用它当初始值，不再闪示例数据。
- 真机验证（`3B157N001GB00000`，QQ 9.2.55）：
  - 初次进入：`18:04:55 myFiles: count=12 chats=11 elapsedMs=114`；
  - 宿主推送：`18:04:56 push: live chats refreshed n=11 … filesDirty=true`（更早一轮实测在 2s 节流窗口外时
    紧跟着出现第二次 `myFiles: count=12`，即版本号变化确实触发了重算）；
  - 离开再回页面：`18:06:17 myFiles: count=12`（ON_RESUME 路径生效）；
  - Miuix 与 Material 两种风格都打开过页面、列表与存储卡片正常，`FATAL EXCEPTION` = 0。
- 已知取舍：活跃群聊持续推送时，页面最多每 2s 重扫一次（`loadMyFiles` ≈ 90–115ms / 11 个会话）。

### 17:57 ⚠️ 事故记录：单聊举报 scene=22001 会直接提交（已回滚）

- 背景：`User said (m20243): "修改举报继续修单聊文案"` —— 想把单聊里「该群聊发布了违规言论」的措辞改成单人版。
- 做法：绕开 `TroopJuBaoUtils.a(...)`（它把 `Bundle.chattype` 写死成 1），自己调
  `IChatSettingForTroopApi.getReportMsgIfNull("", uin, uin, 22001, Bundle{chatuin, chattype=0}, cb)`，
  回调用宿主自己的 `TroopJuBaoUtils$doReportInTroopSetting$1(activity, isTroopMember=false, uin)`。
- **后果**：scene=22001 这条链路**不弹选择页，直接提交举报**。真机上对 `569146273` 出现「举报完成 /
  预计24小时之内完成审核，并将结果通过QQ安全中心订阅号反馈给你」，并收到 QQ 安全中心的卡片消息。
  这与用户此前明确约束 `User said (m20187): "别真投诉"` 冲突 —— 是我的验证方式越界，不是代码判断失误。
- 处置：`QqBridge.openNativeReport` 的单聊分支改为直接 `return false`（不调用任何举报 API），
  删掉整个 `reportSingleChat` 辅助函数；`ChatInfoMaterial/Miuix` 的失败文案「打不开举报页，请稍后重试」继续生效。
  重新 `assembleRelease` + 装机，冷启 `FATAL EXCEPTION` = 0。
- 教训（写进规则）：
  1. 举报/投诉/删除这类**不可撤销**动作，验证只能停在「页面出现」，任何会走服务端的参数组合都不许试；
  2. 宿主里同名 API 的 scene 号语义完全不可从常量表推断（22001 与 22000 一字之差，一个是提交、一个是选择页）；
  3. 群聊路径（`TroopJuBaoUtils.a`，scene 22000/22003/20014）已验证只弹「违规场景」选择页，可以保留。
- 单聊文案的需求**未完成**：要安全实现，只能找真正会弹选择页的单聊场景号，或者走「打开对方资料页」让用户自己点举报。

### 17:50 「投诉」入口接入宿主原生举报页（只到选择场景，不自动提交）

- `User said (m20008): "将 ChatInfoMaterial/Miuix 的举报入口接入宿主举报页或举报接口，传入 chat.id，失败使用明确错误文案。"`；补充约束 `User said (m20187): "别真投诉"` —— 实现只拉起宿主举报页，绝不代用户提交。
- 链路（dex 实证，`/tmp/qqapk/dex`）：`com.tencent.mobileqq.troop.troopsetting.modules.jubao.TroopJuBaoUtils.a(QBaseActivity activity, int chatType, String chatUin, boolean fromAIO)`（`classes18.dex`）
  → `QRoute.api(IChatSettingForTroopApi).getReportMsgIfNull("", uin, uin, scene, Bundle{chatuin, chattype}, Function1)`（接口在 `classes3.dex`，实现 `ChatSettingForTroopApiImpl` 直接转发 `com.tencent.biz.webviewplugin.NTJuBaoUtil.b(...)`）
  → 回调 `TroopJuBaoUtils$doReportInTroopSetting$1`（`classes20.dex`）拼 `com.tencent.mobileqq.dt.api.b`（`classes26.dex`）后 `QRoute.api(IDTAPI).jumpReport(context, b)` → `com.tencent.mobileqq.dt.report.c.b(...)`。
  scene：`chatType == 1002`（临时会话）→ `20014`，否则 `fromAIO ? 22000 : 22003`。直接拼 `dt.api.b` 的混淆字段太脆，因此整段复用宿主工具方法。
- 改动：
  - `app/src/main/java/io/github/haperwu/modernqq/data/source/AppDataSources.kt` 的 `HostPageSource` 新增 `fun openNativeReport(chatId: String): Boolean = false`。
  - `app/src/main/java/io/github/haperwu/modernqq/xposed/QqBridge.kt` 新增 `openNativeReport(chatId)`：从 `tim_<type>_<peer>` 判群/单聊（type 2/3 = 群），`peerUin` 先取 `chatPeerUins[chatId]`，单聊回落 `uinForUid(chatId.substringAfter("_u_"))`；`activity` 必须是 `com.tencent.mobileqq.app.QBaseActivity` 实例（否则打日志返回 false）；反射 `TroopJuBaoUtils.a`，群传 `chatType=1`、单聊传 `0`，`fromAIO=true`。日志 `openNativeReport: invoked chat=… group=… uin=… chatType=…`。
  - `QqHostPageSource` 加 `override fun openNativeReport(chatId) = QqBridge.openNativeReport(chatId)`。
  - `ChatInfoMaterial.kt` / `ChatInfoMiuix.kt`：`onClick = comingSoon` → `onClick = onReport`，`onReport` 里 `AppDataSources.hostPageSource?.openNativeReport(chat.id) == true`，失败 Toast 新文案 `chat_info_report_failed`「打不开举报页，请稍后重试」。
  - `strings.xml` 新增 `<string name="chat_info_report_failed">打不开举报页，请稍后重试</string>`。
- 真机验证（只到页面出现，未提交）：群 `tim_2_1136847965` → 日志 `openNativeReport: invoked chat=tim_2_1136847965 group=true uin=1136847965 chatType=1`，弹出 QQ 原生「违规场景」页（该群聊发布了违规言论 / 资料信息存在违规 / 其他违规行为 + 下一步）；单聊 `tim_1_u_ZMgijubPO7KsigerDPkUUg` → `openNativeReport: invoked chat=tim_1_u_… group=false uin=569146273 chatType=0`，同样弹出该页。`FATAL EXCEPTION` = 0。
- 已知限制：单聊走的是同一个群举报工具方法，宿主页面选项文案仍是「该群聊…」（`TroopJuBaoUtils` 内部把 `Bundle` 的 `chattype` 固定成 1，且 `dt.api.b` 的混淆字段无法手工拼出单聊形态）。要改成单人版文案，需要自己实现 `Function1` 回调并复用 `NTJuBaoUtil.b(...)`，属后续任务。
- 安全约束：本轮与后续验证一律不点「下一步」，不产生任何真实举报提交。

### 17:22 发版 v0.8.1（versionCode 15）

- 内容：宽屏「侧边栏风格」Original / Glass（`NavigationRailGlass` + 设置项）。
- `app/build.gradle.kts:84-85` → `versionCode = 15` / `versionName = "0.8.1"`；`app/src/main/resources/META-INF/xposed/module.prop` 同步 `version=0.8.1` / `versionCode=15`。
- `./gradlew :app:assembleRelease --console=plain` → `BUILD SUCCESSFUL in 1m 5s`；产物 4,438,037 B，sha256 `db673753f23f2d0071aa9306dac54e1efc4e04e40e6586a957ae6062178f7299`；`aapt2 dump badging` → `versionCode='15' versionName='0.8.1'`。
- 装机验证：`adb install -r` → `Success`；`dumpsys package io.github.haperwu.modernqq` → `versionCode=15 versionName=0.8.1`；冷启 `ModernQQ: host com.tencent.mobileqq 9.2.55 (12840)`、`loadRecentChats: 11 conversations, avatars=10`，`FATAL EXCEPTION` = 0。
- 提交 `96a4c23 release: v0.8.1 (versionCode 15)`，tag `15-0.8.1`；两仓库 release 均上传 `ModernQQ-v0.8.1.apk`（4,438,037 B）：`HaperWu/ModernQQ`、`Xposed-Modules-Repo/io.github.haperwu.modernqq`。

### 17:10 宽屏补上「侧边栏风格」（Sidebar Style：Original / Glass）

- 需求（`User said (m19537): "宽屏 Sidebar Style 未实现。"`）。此前 `docs/AGENTS-detail.md:230`、`docs/CHANGELOG-legacy.md:900`、`README.md:107`、`TODO.md` 都记着同一个缺口：宽屏只有一种 rail，设置页没有样式行。
- 对齐上游 `miuix` example（`example/shared/src/commonMain/kotlin/SettingsPage.kt`）：`Layout` 分组里 `Show NavigationRail` 之后是 **`Sidebar Style`（条件 `showNavigationBar && isWideScreen`）**，选项 `Original / Glass`；渲染侧 `useGlassSidebar = hasNavigationRail && navigationRailStyle == 1`，玻璃侧栏**不占列宽、覆盖在页面之上**，靠 `overlayStart` 把页面内容推开。
- 本仓库落地（Original 保持原样）：
  - 数据层：`SettingsRepository.navigationRailStyle` + `SettingsRepositoryImpl`（prefs key `navigation_rail_style`，`coerceIn(0, 1)`，已加进 `UI_SETTINGS_KEYS`）；`SettingsUiState.navigationRailStyle`、`SettingsViewModel.setNavigationRailStyle`、`MainActivityUiState.navigationRailStyle`（供 `ModernQQRoot` 注入 CompositionLocal）。
  - 设置页：`ColorPaletteScreenMiuix.kt` 的 `MiuixLayoutSettingRow` 新增 `SidebarStyle`，`buildList` 里 `if (uiState.showNavigationBar && wideScreen) add(SidebarStyle)`（顺序对齐上游：显示底栏 → 侧边栏风格 → 导航栏角标），渲染成 `ColorPaletteDropdownPreference`；`wideScreen` 用 `shouldShowSplitPane()`。
  - 注入：`Theme.kt` 新增 `LocalNavigationRailStyle`，`ModernQQRoot.kt` 用 `uiState.navigationRailStyle` provide。
  - 渲染：新增 `ui/component/bottombar/NavigationRailGlass.kt`（`GlassNavigationRail` + `GlassNavigationItem(badge = navigationBadgeFor(...))`，展开态与 Original 共用 `navigationRailExpanded` 持久化）；`MainActivity.kt` 的宽屏分支在这两种风格间分叉 —— Original 仍是 `Row { SideRail; Box(weight(1f)) }`，Glass 是「页面铺满 + `padding(start = (Margin + ExpandedWidth) * progress)` + `NavigationRailGlass` 覆盖」。
- 真机验证（`wm density 150` 触发 `shouldShowSplitPane()`，验证后 `wm density reset`）：
  - 设置页 `我的 → 设置 → 主题设置` 出现「侧边栏风格」，默认 `Original`；切 `Glass` 后返回首页 → 左侧玻璃侧栏 + 内容右移，点「联系人」正常切页；
  - 折叠态是顶部横向胶囊（miuix 原生行为），展开态才是左侧栏，所以 Glass 默认 `initialExpanded = true`；
  - 手机宽度下该行隐藏、底栏照常，`FATAL EXCEPTION` = 0。
- 已知限制：玻璃侧栏展开时是**整列高度**（miuix 当前实现），不是逐项高度的浮动胶囊；模糊效果跟随「模糊」开关（关掉时回退纯色，不崩）。

### 16:40 图片/视频详情页补齐 Miuix 版本（并把视频页的两个真 bug 修掉）

- 需求（`User said (m18565): "图片/视频详情页仍是单一 M3E 风格，Miuix 风格详情页未补齐。"`）。
- 拆分范式沿用项目既有做法（`ChatRecordScreen` / `ScanQrScreen`）：`XxxScreen.kt` 只放状态与逻辑，渲染交给 `XxxMaterial.kt` / `XxxMiuix.kt`，用 `when (LocalUiMode.current)` 分派。
- 图片页（原 `ChatImageScreen.kt` 471 行单文件 → 3 个文件）：
  - `ChatImageScreen.kt`：保留 `chromeVisible/scale/offset/saving`、原图加载、`pointerInput`（1f..6f 缩放 + 拖动 + 双击 2.6f + 单击 320ms 切 chrome）、`onSave`；新增两套 UI 共用的 `ViewerImageBody(...)`（有静态原图用 `Image(bitmap, ContentScale.Fit)`，否则 `AnimatedOrStaticImage(maxDimension = 2048)`）。
  - `ChatImageMaterial.kt`：原 M3E 外观原样搬出（黑底 + 右下加载点 + `AnimatedVisibility` 渐变顶栏 + 44.dp 圆形 `IconButton`）。
  - `ChatImageMiuix.kt`：同参数同结构，控件换 `top.yukonga.miuix.kmp.basic.IconButton(backgroundColor, cornerRadius = 22.dp)` + `MiuixIcon(MiuixIcons.Back / MiuixIcons.Download)` + `InfiniteProgressIndicator`。
- 视频页（原 `ChatVideoScreen.kt` 757 行 → 3 个文件）：
  - `ChatVideoScreen.kt`：抽出 `VideoPlaybackState`（`videoView/isPlaying/buffering/position/duration/dragging` + `togglePlay()` / `seekTo(ms)`）、`rememberVideoPlaybackState(source)`（250ms 轮询）、两套共用的 `VideoSurface(...)`。
  - `ChatVideoMaterial.kt`：M3 `TopAppBar`（透明、`windowInsets = WindowInsets(0)`）+ 中央 64.dp 播放钮 + M3 `Slider` + `Icons.Filled.Fullscreen/FullscreenExit`。
  - `ChatVideoMiuix.kt`：手写悬浮顶栏 + `MiuixIcons.Pause/Play` + Miuix `Slider` + 文字 `TextButton`（「全屏 / 退出全屏」）—— **Miuix 图标集 156 个里没有 Fullscreen/FullscreenExit**，只能用文字。
  - 新增字符串 `chat_video_exit_fullscreen`「退出全屏」。
- **修 bug 1：视频页黑底失效（透出聊天页）**。真因是 `android.widget.VideoView` 内部的 `SurfaceView` 默认「打洞」：视频还没出画面时那块是透明的，直接透出下层 Compose 内容。定位手段是把根 `Box` 的 `background(Color.Black)` 临时改红 → 点开仍是聊天页（说明背景被洞盖住）；再把 `VideoSurface(...)` 整段注释 → 红底立刻铺满整屏。修法（`VideoSurface` 里 `VideoView` 初始化时）：
  ```kotlin
  holder.setFormat(android.graphics.PixelFormat.OPAQUE)
  setBackgroundColor(android.graphics.Color.BLACK)
  ```
- **修 bug 2：视频播不出来，`MediaPlayer: FileNotFoundException: No content provider: /storage/.../shortvideo/<md5>/<md5>.mp4`**。文件真实存在（`ls` 确认 934996 B、属主 `u0_a347`），真因是 `VideoView.setVideoPath()` 内部走 `setVideoURI(Uri.parse(path))`，没有 scheme 的绝对路径会被当 content URI 解析。修法：
  ```kotlin
  val local = java.io.File(source)
  if (local.isFile) setVideoURI(android.net.Uri.fromFile(local)) else setVideoPath(source)
  ```
  修完 `logcat` 出现 `MediaPlayer start called` + `c2.qti.avc.decoder 1080x2376`，进度条从 `0:01` 走到 `0:04`。
- 真机（设备 `3B157N001GB00000`，QQ 9.2.55，测试群 `tim_2_1136847965` 的视频消息 msg `7792541337542681164`）：
  - Material：黑底铺满、顶栏/播放钮/进度条/全屏正常，播放到 `0:04 / 0:06`；
  - Miuix：黑底铺满、Miuix 风格进度条与蓝色滑块、`全屏` → 点击后变 `退出全屏` 且顶栏隐藏；
  - `FATAL EXCEPTION` = 0；`./gradlew :app:compileDebugKotlin --console=plain --rerun-tasks` → `BUILD SUCCESSFUL in 26s`。
- 取证坑：`screencap` 抓不到 `SurfaceView` 的硬件合成层，视频画面在截图里是纯黑 —— 判断是否真的在播要看 `logcat` 的 `MediaPlayer start called` / `VideoRenderFps` 与进度条数值，不要看截图。
- 待办（`TODO.md`）：Miuix 版全屏按钮暂时只能用文字，等图标集补 `Fullscreen` 再换。

### 15:35 记录：实时模糊 / 悬浮底栏是 Miuix 专属，M3E 不等价

- 用户确认（`User said (m18509): "实时模糊、悬浮底栏是 Miuix 专属，M3E 未完全等价。"`）。
- 代码核对结果：
  - `ui/component/bottombar/BottomBar.kt:111` 的 `BottomBar()` 里，`UiMode.Material -> BottomBarMaterial(navigationBadge)` 根本不传 `blurBackdrop`；`BottomBarMaterial.kt:31` 用的是纯色 `ShortNavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer)`。
  - `BottomBarMiuix.kt:85` 才是 `BlurredBar(blurBackdrop)` + 胶囊 `Modifier.textureBlur(backdrop = barBlur, blurRadius = 25f)` + `FloatingNavigationBar` 的居中/靠左/靠右三种摆位（`settings_floating_navigation_bar_style` 的 Original/Glass/iOS-like）。
  - 四个开关 `settings_floating_bottom_bar`、`settings_floating_bottom_bar_blur`、`settings_floating_navigation_bar_style`、`settings_floating_navigation_bar_position` 只在 `ColorPaletteScreenMiuix.kt:510/519/484/497` 出现，Material 设置页没有（`grep` 确认 Material 侧 0 命中）。
  - 同类先例：`LocalShowNavigationBar`（「显示底栏」）也只服务 Miuix，`MainActivity.kt:194` 是 `LocalShowNavigationBar.current || uiMode == UiMode.Material`。
- 落地：写入 `DECISIONS.md` 决策 9 + `docs/AGENTS-detail.md` 第 5 节「两套 UI 必须同步」的例外条目。约束是**双向的**：不给 M3E 硬造假玻璃，也不因此删掉 Miuix 的模糊。
- 注意：这不是「功能缺失待补」，是设计边界。以后有人提「两套 UI 必须完全同步」时，以本条与决策 9 为准。

### 15:15 发版 v0.8.0（versionCode 14）

- 版本：`versionCode 14` / `versionName "0.8.0"`，`module.prop` 同步 `version=0.8.0` / `versionCode=14`。
- 产物：4,385,161 B，sha256 `5f6fb895320b464eeaf5d97cc545acce1f44b49bc995b3f7f56d4c266fa81f62`。
- 装机核对 `versionCode=14` / `versionName=0.8.0`，冷启 `ModernQQ: host com.tencent.mobileqq 9.2.55 (12840)`，`FATAL EXCEPTION` = 0。
- 本版内容（相对 0.7.2，共 14 个提交）：
  - 文件：点文件改走 QQ 原生流式预览（`FileMsgItem(MsgRecord)` + `IRichMediaBrowserApi.enterFileBrowser`），zip 可直接列目录；
  - 文件：下载通道改走 `NTFileManageBridger.J`（与 QQ 自身同链路），进度扫描只认文件名/uuid 匹配的临时文件（修掉 mmkv 被当成下载中文件的假进度）；
  - 文件：`我的文件` 行右侧 ⋮ 换成真菜单（打开 / 转发 / 查看来源聊天 / 复制文件名，两套 UI）；
  - 文件：新增 `probeFileDirWritable()` 自检 —— 定位到「任何文件都下载不到」的真因是 `Tencent/` 属主被其他模块（`io.github.jhl337.qqhook`）占用，QQ 建不了下载目录。
- 两仓库 release 上传 `ModernQQ-v0.8.0.apk`：`HaperWu/ModernQQ`、`Xposed-Modules-Repo/io.github.haperwu.modernqq`。

### 15:05 「我的文件」行右侧 ⋮ 换成真菜单（两套 UI）

- 需求（`User said (m17370): "实现我的文件右边3个点"`）：列表行尾的 `MoreVert` 以前和行点击一样都是 `openFile(file)`，等于没菜单。
- 共享定义（`ui/screen/profile/FilesScreen.kt`）：`internal enum class FileMenuAction { Open, Forward, Locate, CopyName }` + `internal data class FileMenuEntry(val labelRes: Int, val action: FileMenuAction)` + `internal fun fileMenuEntries(file: FileItem)`。`Open`/`CopyName` 恒有；只有 `chatId.isNotBlank() && msgId > 0L` 时才给 `Forward`/`Locate`（60 天前的老条目没有来源信息）。
- 四个动作：`Open` → 原来的 `openFile(file)`；`Forward` → `navigator.push(Route.Forward(srcChatId = file.chatId, msgIds = listOf(file.msgId), preview = file.name))`；`Locate` → `navigator.push(Route.ChatDetail(chatId = file.chatId, jumpToMsgId = file.msgId))`（`ChatDetailScreen` 的 `LaunchedEffect(chat.id, jumpToSeq, jumpToMsgId, initialMessagesLoaded)` 会滚动定位）；`CopyName` → `LocalClipboardManager.setText(AnnotatedString(file.name))` + Toast `files_menu_name_copied`。
- Material（`ui/screen/profile/FilesMaterial.kt`）：`FileRowMaterial` 的第三参由 `onMoreClick: () -> Unit` 改成 `onMenuAction: (FileMenuAction) -> Unit`；按钮外包 `Box(Modifier.trackPressPosition { menuAnchor = it.round() })`，弹层用 `OffsetAnchoredExpressiveMenu(expanded, onDismissRequest, anchorOffset = menuAnchor)` + `DropdownMenuItem`（`leadingIcon` 用 `MenuDefaults.LeadingIconSize`），点击先 `menuExpanded = false` 再执行。图标 `Icons.Rounded.OpenInNew / Forward / Chat / ContentCopy`。
- Miuix（`ui/screen/profile/FilesMiuix.kt`）：页面加 `val glassMenu = remember { GlassMenuState() }`、`var menuFile by remember { mutableStateOf<FileItem?>(null) }`，`CompositionLocalProvider(LocalPageBackdrop provides backdrop, LocalGlassMenu provides glassMenu)` 外套 `Box(Modifier.fillMaxSize())`，页面末尾 `GlassMenuHost(glassMenu)`。行内 `val rowAnchor = rememberGlassPopupAnchor()` + 1dp 透明 `Box(...glassPopupAnchor(anchor = rowAnchor, cornerRadius = 24.dp, floating = true))`（位置取自 `awaitFirstDown(pass = PointerEventPass.Initial).position`），`if (menuVisible) FileActionsMenuMiuix(...)` 里 `withFrameNanos { }` 后 `glassMenu.show(owner, anchor, entries, backdrop, onDismiss)`。图标 `MiuixIcons.File / Forward / Messages / Copy`。
- 编译坑：① `import ... as MiuixFileIcon` 这种**别名 import 对 `MiuixIcons.File` 无效**（`Unresolved reference`），要普通 import + `MiuixIcons.xxx`；② `stringResource` 不能写在 `LaunchedEffect` 里（`@Composable invocations can only happen from the context of a @Composable function`），先在组合期 `val labels = entries.map { stringResource(it.labelRes) }`；③ 漏 `kotlin.math.roundToInt` / `foundation.layout.fillMaxSize` / `OffsetAnchoredExpressiveMenu` 各报一次。
- 真机（设备 `3B157N001GB00000`，QQ 9.2.55）：Material 点 `aa.xml` 行「更多」→ 四项从按钮处展开；「复制文件名」Toast「已复制文件名」；「查看来源聊天」→ 进 `ChatDetail` 并定位到 `aa.xml` 气泡 + 「文件「aa.xml」」。切 Miuix 后同样四项、玻璃弹层样式正确，「复制文件名」/「查看来源聊天」都通过。`FATAL EXCEPTION` = 0。
- 操作坑：菜单弹出后如果先 `uiautomator dump` 再 `tap`，中间的截图/等待会让菜单被吃掉，点击落到文件行上（弹出「即将离开QQ 打开其他应用」的 Resolver）。重开菜单后立刻按 dump 坐标点才可靠。

### 11:15 收到的文件下载不下来：定位到 richmedia 拒绝 + 修掉假进度

- 现象（`User said (m12042): "我在568146273发了文件下载不下来"`）：与 568146273（`tim_1_u_ZMgijubPO7KsigerDPkUUg`）的会话里点对方发来的 `LSPosed-v2.2.2.zip`（msg `7718246371246184491`、elem `7718246371246184490`），气泡出现进度条但一直不动。
- 已修（本次提交）：`QqBridge.findPartialDownloadFile()` 原来在「文件名/uuid 都不匹配」时会退化成「取近 10 分钟内最近修改的最大文件」，结果把 `files/mmkv/common_mmkv_configurations` 当成下载中的临时文件，UI 上表现成 8% 假进度。现在只认文件名含 fileName 或 fileUuid 的文件，匹配不到就返回 null（UI 显示不确定状态）。
- 根因（未解决）：`RichMediaElementGetReq{msgId, peerUid=u_ZMgij…, chatType=1, elementId, downloadType=1}` → `IKernelMsgService.getRichMediaElement` 立刻回调 `err=2006045`（`downType=1/2/3` 都一样）。`FileElement` 探针：`getExpireTime=1798253269`（未过期）、`getFileSize=5942906`、`getFileUuid=a17bec21…`、`getFile10MMd5=9e0a0a76…`、`getFileMd5=` 空、`getFilePath=` 空、`getTransferStatus=5`、`getIsInApplicationDataPath=true`，**没有下载 URL 字段**。
- 对照：同一会话在宿主原生界面点同一个 zip，原生 QQ 直接打开了 zip 内容预览（`action.sh`/`customize.sh`/`daemon`），说明服务端文件有效；`QQfile_recv` 与 `data/data/com.tencent.mobileqq` 里都找不到落盘副本 → 原生走的是 QQ filemanager/传输通道，不是 richmedia。
- 待办方向：文件下载要走 QQ 的 filemanager（`IKernelFileAssistantService` / `FileBridge*` / `downloadFileForFileUuid` 等），richmedia 只适用图片/语音/视频。必要时改为「跳到宿主原生会话让 QQ 自己下」或抓 FileManagerApiImpl 的下载调用。

### 10:55 「我的文件」里的文件可以点开了

- 需求：`我的文件` 列表点文件以前只弹「该功能将在后续版本实现」，现在要真能打开。
- 数据：`FileItem`（`data/model/Content.kt`）新增 `path/chatId/msgId/elementId`；`QqBridge.loadMyFiles()` 从消息回填（`mediaPath`、`chat.id`、`message.msgId`、`message.elementId`）。
- 交互：`FilesMaterial.kt` / `FilesMiuix.kt` 的行点击与「更多」都走 `openFile(file)` → `AppDataSources.messageSource.downloadAndOpenFile(chatId, msgId, elementId, path)`（IO 线程；失败弹 `files_open_failed`）。两套 UI 同步。
- 桥接补强：`QqBridge.downloadAndOpenFile()` 在「内核缓存表没命中」之后、发起 richmedia 下载之前，先按「文件名 + 大小」在 `Tencent/QQfile_recv`、`Tencent/TIMfile_recv`、`cacheDir`、`filesDir` 等常见目录扫一遍（`findCachedFile`，深度/数量都有上限），命中直接开。
- 真机（`a1.jpg` 411.7 KB，10:50 发到测试群）：
  `fileOpen: msg=7792461494160244898 elem=7718244458628933293 cached path=/data/user/0/com.tencent.mobileqq/cache/chat_media/…/a1.jpg`
  `fileOpen: ok name=a1.jpg mime=image/jpeg authority=FileProvider7Helper`
  `topResumedActivity=com.coloros.gallery3d/.app.ViewGallery` —— 点了就打开系统图库。
- 已知限制：60 天前的两条老文件（`666.txt`、`Zygisk…zip`）服务端已过期（`richmedia complete err=2006045/2006024`），本地点开只能给失败提示，属数据问题。

### 14:12 真凶：`Tencent/` 目录属主被别的模块占了，QQ 建不了下载目录

- 现象：任何文件都下载不下来（json/zip/jpg 全失败），`2006045 / errCode[6]`，关掉本模块用纯原生 QQ 也一样。
- 真正原因（内核日志）：
  `NTKernel: file_msg_down_mgr.cc(953)::CheckFileExist CreateDir Fail path=/storage/emulated/0/Android/data/com.tencent.mobileqq/Tencent/QQfile_recv/...`
  `NTKernel: rm_utils.cc(845)::GetSaveDir CreateDir Fail. error:-5 path=.../Tencent/QQfile_recv/nt_qq`
  即 QQ **无法创建下载目录**，于是「取下载地址」之后的落盘步骤直接失败（`step_err_code_:5 detail_err_code_:1005023`，`srv_err_code_:0`——根本没到服务端）。
- 属主错乱实测：
  `ls -ld .../Tencent/QQfile_recv` → `drwx--S--- u0_a350`，而 `com.tencent.mobileqq` 是 **u0_a347**；`pm list packages -U` 显示 **u0_a350 = io.github.jhl337.qqhook**（另一个 QQ 模块）——它在 QQ 的外部数据目录下建过目录，导致 QQ 之后再也写不进去。
- 修复（root）：
  `su -c 'chown -R 10347:3452 /storage/emulated/0/Android/data/com.tencent.mobileqq/Tencent'`
  修完后立刻见效：`file_msg_down_mgr.cc(1421)::OnCompelte Download OnCompelte Suc biz_name=[C2CFile]`，
  `MapAdKiller-20261127-2037.json` 落到 `Tencent/QQfile_recv/`，QQ 弹「即将离开QQ 打开其他应用」→ 允许后由系统应用打开。
- 新增诊断（本模块）：`ModernQQModule.probeFileDirWritable()` 在 `onPackageReady` 里检查 `Tencent/QQfile_recv` 是否可写，日志
  `fileDirProbe: <path> exists=true writable=true|false`；不可写时额外 `Log.w` 给出上面那条 chown 命令（含从 `/data/data/<pkg>` 读到的 uid:gid）。
- 教训：Kotlin 块注释**可嵌套**，注释里写 `Tencent/*` 会开一个嵌套注释，编译报 `Syntax error: Missing '}'` + `Unclosed comment`，要避免。

### 14:00 定案：文件下载 2006045 在「关掉模块的原生 QQ」里同样复现

- 判别实验（关键）：把 `io.github.haperwu.modernqq` 在 LSPosed 里置 `enabled=0`，重启，走**完全原生**的 QQ 界面点 HaHa 发来的 `MapAdKiller-20261127-2037.json`：
  `NTKernel: transfer_report ReportWithResult step_err_code_:5 detail_err_code_:1005023 srv_err_code_:0`
  → `OnFileTransferEnd … errCode[6], errMsg[传输失败，请稍后重试。]`，`FileBrowserActivityV2` 停在「继续下载(7.33KB)」。
- 与模块内的结果完全一致 → **不是本模块的问题**，是 QQ 自己的 C2C 文件下载通道在这台设备/这个账号上失败（`srv_err_code_:0` 说明连服务端错误码都没拿到，卡在 step 5 取下载地址阶段）。
- 另外排除了 DNS 拦截：`/system/etc/hosts` 只有 `127.0.0.1 localhost` 与 `::1 ip6-localhost`；`/data/adb/modules` 里没有 hosts 类模块。
- 已恢复 `enabled=1` 并重启，`FATAL EXCEPTION` = 0。
- 结论/建议（给用户）：换网络（WiFi ↔ 流量）、换设备登录同账号、或让对方改用「我的电脑/文件传输助手」再试；若都失败，属账号侧文件服务异常，需要从 QQ 这边排查（必要时退出重登）。

### 13:50 重发后的 json 仍然 2006045（说明不是过期）

- 用户重发 `MapAdKiller-20261127-2037.json` 后重测：新 elementId `7718290046165778862`（msgId `…863`），预览页正常打开（`14天后到期 / 继续下载(7.33KB)`），点「继续下载」仍是：
  `onNTDownloadFail ntMId:…863 ntEId/uniseq:…862 peer:u_ZMgijubPO7KsigerDPkUUg/569146273 errCode:2006045`
  → `OnFileTransferEnd errCode[6]`；`ModernQQ: richmedia complete: … err=2006045 downType=1 path=`。
- 结论更新：**不是文件过期**（新 uuid 依旧被拒），也不是我们参数错（`ntMId`/`ntEId` 对得上）。当前模块里已经没有任何自定义传输代码，走的全是 QQ 自己的 `enterFileBrowser` 预览页 + 它自己的下载按钮，所以这是 QQ 文件通道对该会话/该账号这些文件的服务端拒绝（`2006045`）。
- 已恢复 `io.github.haperwu.modernqq` `enabled=1` 并重启，`FATAL EXCEPTION` = 0，装机版本 `versionName=0.7.2`。
- 待验证方向（需要用户配合）：换一个发送方（另一个账号/QQ PC 端）发同样的 json，或用「我的电脑」发一次；若能下载，说明是该发送方的文件服务问题。

### 13:45 json 文件打不开：预览页需要下载，而下载通道被服务端拒绝（2006045）

- 复现（与 569146273 的会话，`MapAdKiller-20261127-2037.json` 7.33 KB）：点气泡 → `filePreview: enterFileBrowser elem=7718246077694927050 msg=7718246077694927051` → 页面显示「14天后到期 / 继续下载(7.33KB)」，说明**页面本身已经正确打开**，只是 json 没有流式预览、必须下载。
- 点「继续下载」后：
  `NTC2CFileTransferMgr: onNTDownloadFail ntMId:…051 ntEId/uniseq:…050 peer:u_ZMgijubPO7KsigerDPkUUg/569146273 errCode:2006045 errMsg: fileError:2006045`
  → `FMObserver<FileAssistant>: OnFileTransferEnd … errCode[6], errMsg[传输失败，请稍后重试。]`
- 关键对照：**同一会话里的 zip 走这条下载通道也是 2006045**（`Zygisk - Sui-v13.5.4.3.zip`），而 zip 能看目录是因为走了「流式预览」不落盘。也就是说 2006045 是 QQ 内核/服务端对这几个文件的统一拒绝，不是我们传错参数（`ntMId`/`ntEId` 与 msgId/elementId 对得上）。
- 排除「是我们先触发下载污染了状态」：把气泡点击里预调用的 `requestNtFileDownload(...)` 删掉后重测，json 依旧 `errCode:2006045`。
- 现状：json/文本类（无流式预览的文件）点开 → 预览页正常 → 点「继续下载」会失败。要打开只能等文件下载通道可用（原样重发一条）。
- 改动：`startFileDownload` 里去掉预览前的 `requestNtFileDownload(...)` 预调用，只保留 `openNativeFilePreview(...)`，避免先起一个注定失败的任务。

### 13:30 文件预览定案：`FileMsgItem(MsgRecord)` + `enterFileBrowser`

- 真机探针（hook `RichMediaBrowserApiImpl.enterFileBrowser`）抓到 QQ 自己点文件气泡时调用的就是：
  `enterFileBrowser(mqq.app.AppRuntime, Context, AIOMsgItem)`，且传入的 `AIOMsgItem` 运行时类是
  **`com.tencent.mobileqq.aio.msg.FileMsgItem`**，它有现成构造 **`FileMsgItem(MsgRecord)`**。
- 于是 `QqBridge.openNativeFilePreview` 改为：
  1. `fetchRawMsgRecord(chatId, msgId)` → `MsgRecord`
  2. `Class.forName("com.tencent.mobileqq.aio.msg.FileMsgItem").getConstructor(MsgRecord::class.java).newInstance(record)`
  3. `QRoute.api(IRichMediaBrowserApi)` → `enterFileBrowser(AppRuntime, Context, AIOMsgItem)`
- 真机结果（`Zygisk - Sui-v13.5.4.3.zip`，1.53 MB）：页面直接列出 zip 目录
  `共28项 / META-INF / lib / CHANGELOG.md / action.sh …`，与原生点气泡完全一致；`FATAL EXCEPTION` = 0。
  两条入口都验证过：聊天里点文件气泡、`我的 → 我的文件` 点条目（日志 `fileOpen: … native preview`）。
- 之前踩的坑（保留作为教训）：`enterOnlineFileBrowser` 打开的是「在线文件」变体页，只有「转离线查看 / 拒绝接收」，「转离线」必报「操作失败，请退出页面后重试」；`NTFileManageBridger.J` 无论 Activity 传 null 还是真实 Activity 都 `errCode:2006045`。文件本身没问题（关闭模块后在原生界面点同一条能直接看目录）。
- 探针（`fileClickProbe`）已删除，`BUILD SUCCESSFUL in 58s`。

### 13:15 文件预览的坑：`enterOnlineFileBrowser` 打开的是「在线文件」变体页

- 现象：`IRichMediaBrowserApi.enterOnlineFileBrowser(...)` 打开 `FileBrowserActivityV2` 后，页面只有「转离线查看 / 拒绝接收」，点「转离线查看」→ QQ 自己 Toast「操作失败，请退出页面后重试」。
- 控制实验（决定性）：把本模块在 LSPosed 里 `enabled=0` 后重启，走**原生界面点同一条 `Zygisk - Sui-v13.5.4.3.zip`** → `FileBrowserActivityV2` 直接列出 zip 目录（`共28项 / META-INF / lib / CHANGELOG.md`），说明**文件本身有效**，原生走的是「流式预览」而不是「转离线」。
- 因此 `2006045` 与「转离线失败」都是**在线文件下载通道**的问题；`enterOnlineFileBrowser` 这个名字对应的就是「在线文件」变体，不是气泡点击用的那条。
- 反证记录：把 `NTFileManageBridger.J` 的 `Activity` 参数从 null 改成真实 Activity 后重试，日志仍是 `addDownloadTaskContext … cSize:1` → `takeOutDownloadTaskContext … cSize:0` → `errCode:2006045`，说明不是「无 UI 模式」的锅。
- 当前构建行为：点文件气泡 → 先尝试 bridger 下载（失败）→ 再打开预览页（zip 会停在「转离线查看」）。图片/已有本地缓存的文件仍走系统应用打开，正常。
- 下一步二选一：① 复刻 `enterFileBrowser(AppRuntime, Context, AIOMsgItem)`（需要构造 AIOMsgItem，QQ 气泡点击的真正入口）；② 直接拼 `file_browser_extra_params` Bundle + `IFileBrowserService.putFileModel/browserFile`，把「在线文件」标记去掉走流式预览。

### 12:20 点文件改为打开 QQ 原生「在线文件预览」（复刻原生行为）

- 逆向定位到 QQ 自己的入口：`com.tencent.qqnt.aio.adapter.api.IRichMediaBrowserApi`
  方法 `enterOnlineFileBrowser(mqq.app.AppRuntime, Context, MsgRecord, FileElement)` —— 内部就是起 `com.tencent.mobileqq.filebrowser.FileBrowserActivityV2`。
  获取方式：`QRoute.api(IRichMediaBrowserApi::class.java)`（QRoute 是 `com.tencent.mobileqq.qroute.QRoute`，静态 `api(Class)`）。
- 落地 `QqBridge.openNativeFilePreview(chatId, msgId, elementId)`：`fetchRawMsgRecord` 取 `MsgRecord` → `fileElementOfRecord(record, elementId)` 取 `FileElement` → `QRoute.api` → 反射调用，Context 用 `lastResumedActivity ?: appContext()`。
- 两处接入：
  - 聊天里点文件气泡（`startFileDownload` 开头）→ 直接开预览；
  - 「我的文件」点条目（`downloadAndOpenFile` 的 2.8 步，本地已存在则仍用系统应用打开）→ 开预览。
- 真机（`Zygisk - Sui-v13.5.4.3.zip`，msg `7718256343117165264` / elem `7718256343117165263`）：
  `filePreview: enterOnlineFileBrowser elem=… msg=…` → `topResumedActivity=com.tencent.mobileqq/.filebrowser.FileBrowserActivityV2`，页面显示文件卡片「1.53MB / 转离线查看 / 拒绝接收」，与原生点文件完全一致；FATAL 0。
- 说明：`2006045` 是 C2C **下载**通道的错，本版起不再依赖它；「转离线查看」按钮走 QQ 自己的离线保存，能落盘。

### 11:50 文件下载：新增「自造实体」通道 + 发现 QQ 原生点文件走的是预览页

- 新增入口 2：`QqBridge.requestFileDownloadEntity(chatId, msgId, elementId)` —— `bi.h(app, null, MsgRecord, elemId)` 造 `FileManagerEntity`（`nSessionId = uniseq = elemId`、`cloudType = 1`），显式把 `fileName/fileSize/str10MMd5/strFileMd5/Uuid` 从 `FileElement` 拷进去，再 `app.getFileManagerEngine().Q(entity)`；日志 `fileDownload: entity name=… size=… cloudType=… status=… uuid=… path=…`。
- 下载顺序现在是：实体通道 → `NTFileManageBridger.J` → `downloadFileForFileInfo`。
- **关键反证**：你 11:36 新发的 `Zygisk - Sui-v13.5.4.3.zip`（1.5 MB，msg `7718256343117165264` / elem `7718256343117165263`）用 bridger 通道依旧 `onNTDownloadFail … errCode:2006045`，但**宿主原生界面点同一条文件不会触发下载**，而是直接开 `com.tencent.mobileqq/.filebrowser.FileBrowserActivityV2` 预览页 —— 说明 QQ 自己点文件走的是「预览/流式」通道，不是 C2C 下载通道，所以「原生能看、我们不能」不是过期问题。
- FileBrowser 一族的 intent 键（从 dex 字符串得到）：`file_browser_extra_params`、`file_browser_extra_msg_record_params`、`file_browser_extra_params_uin`、`file_browser_optype`、`file_browser_title`、`file_browser_type`、`file_browser_v`、`file_browser_ui_control_hide_share_btn`。下一步要做的是构造这些参数直接起预览页（相当于复刻 QQ 的点击行为），而不是继续硬碰下载。
- `probeFileDownloadApis`/`fileProbe` 等探针均已删除；`BUILD SUCCESSFUL in 1m 2s`。

### 11:35 文件消息下载改走 QQ 自己的 filemanager 通道（NTFileManageBridger.J）

- 背景：`IKernelRichMediaService.getRichMediaElement(downloadType=1)` 对 `FileElement` 恒回 `err=2006045`，QQ 自己的 `AIOFileManagerApiNtImpl.downloadFile()` 也是这么调的，所以文件必须走 filemanager 通道（逆向结论见 `fm-api` 报告）。
- 落地：`QqBridge.requestNtFileDownload(chatId, msgId, elementId)`
  - `appRuntime.getNTFileManageBridger()` → 反射 `J(J elemId, Activity, NTFileManageBridger$d, bi$b, MsgRecord, String)`；
  - **`Activity` 传 `null`** = 无 UI 直接下载（非 null 会走 `i71/g.c` 的判重/收费弹窗）；`bi$b` 传 `null`（chatType 取 `MsgRecord.getChatType()`）；
  - `Proxy` 实现 `NTFileManageBridger$d.onResult(int, String)`，`code=0` 记 `downloadedNtFileRequested`；
  - `startFileDownload`（气泡点下载）与 `downloadAndOpenFile`（我的文件）都改成「bridger 优先，失败回落 `downloadFileForFileInfo`」。
- `downloadAndOpenFile` 的等待循环每轮加一次 `findCachedFile(fileName, fileSize)` —— filemanager 通道落盘不写内核缓存表，只能靠本地扫描接住。
- 真机（`LSPosed-v2.2.2.zip`，msg `7718246371246184491` / elem `7718246371246184490`）：
  `fileDownload: ntBridger invoked elem=… msg=…` → `fileDownload: ntBridger onResult code=0 msg=`（**已受理**）→ `NTC2CFileTransferMgr: onNTDownloadFail … errCode:2006045 … 传输失败，请稍后重试。` → `FMObserver<FileAssistant>: OnFileTransferEnd … errCode[6]`。
  在**宿主原生界面**点同一条 zip：同样 `OnFileTransferEnd … errCode[6]` —— 两边行为一致，说明该文件在服务端已不可下（约 6 天前发的 C2C 文件过期），我们的链路已与 QQ 自身对齐。
- 清理：`probeFileDownloadApis`、`probeFileElement`、`downloadType` 试验循环、`fdProbe` 日志全部删除；`BUILD SUCCESSFUL in 1m 7s`，冷启 `FATAL EXCEPTION` 0。

### 10:10 位置卡片首次渲染就带底图

- 背景：旧实现要「点开一次地图页」才由 `:map` 进程截图生成缩略图，新坐标首次只有文字。
- 做法：选点页（a3）打开时就把地图区截下来当缩略图 —— `QqUiHook.isNativeLocationPicker` 认 `QPublicFragmentActivity` + `public_fragment_class=com.tencent.biz.map.poi.PoiMapPartFragment`；`schedulePickerSnapshot` 延迟 1,200 ms 用 `PixelCopy` 截整窗，裁「上起 `height/8`、高 `width/2`」的一条 2:1 地图区，先存 `cacheDir/m3tim_locmap/_picker_pending.png`。
- `handleLocationPickerResult` 里拿到坐标后调 `QqBridge.adoptPickerSnapshot(lat,lng)`：目标缩略图不存在就把 pending 文件复制成 `<md5(lat,lng)>.png` 并删除 pending —— 发送出去的位置卡片第一帧就带底图。
- 真机：`picker snapshot saved` → `picker snapshot adopted: 419a2ce5792d8506e302da97a7c99133.png`，新发的卡片立即显示地图缩略图。
- 注意：同一坐标之前已缓存过旧图会保留（adopt 不覆盖），要换新裁剪就把 `cacheDir/m3tim_locmap/<md5>.png` 删掉重发。

### 01:10 发版 v0.7.2（versionCode 13）

- 版本：`versionCode 13` / `versionName "0.7.2"`，`module.prop` 同步 `version=0.7.2` / `versionCode=13`。
- 产物：4,368,481 B，sha256 `15e6fba3ab871781e889cd9eb6be08f51167c0c710d027f2c0772aa02eee71e2`。
- 提交 `8f6477e release: v0.7.2 (versionCode 13)`，tag `13-0.7.2`；装机核对 `versionCode=13` / `versionName=0.7.2`，冷启 FATAL 0。
- 两仓库 release 均上传 `ModernQQ-v0.7.2.apk`：`HaperWu/ModernQQ`、`Xposed-Modules-Repo/io.github.haperwu.modernqq`。
- 本版内容：选位置改宿主原生选点页（`QPublicFragmentActivity` + `PoiMapPartFragment`，对齐 a3）、选点结果字段映射修正（`title`/`description`=地点名、`summary`=地址）。

### 01:03 选位置改用宿主原生选点页（a3）

- 需求：`User said (m11069): "选位置也用qq原本的 参考a3.jpg"`。
- 定位方法：切宿主原生界面 → 群聊「更多功能 → 位置 → 发送位置」，临时在 `QqUiHook.hookActivityResume` 里加 `pickerProbe`（打印 `QPublicFragmentActivity` 的 intent extras 与 `fragmentManager.fragments`），得到真相：
  `Intent { cmp=…/.activity.QPublicFragmentActivity (has extras) }`，extras 关键项 **`public_fragment_class=com.tencent.biz.map.poi.PoiMapPartFragment`**（topResumedActivity 就是 `QPublicFragmentActivity`）。
- 落地：`QqBridge.openNativeLocationPicker` 从 `QQMapActivity`（选点形态但不带搜索/POI 列表）改为 `QPublicFragmentActivity` + `public_fragment_class`；仍用 `startActivityForResult`（`REQ_LOCATION_PICKER`），仍带 `friend_uin`/`peer_uid`。页面即 a3：地图 + 「取消/发送」+「搜索地点」+ POI 列表（`100m内 | 地址`，选中项带 ✓）。
- 结果回传键（实测 PoiMapPartFragment）：`title`=POI 名、`description`=POI 名、`summary`=地址（**与老 `QQMapActivity` 的 summary=名字、description=地址相反**）、`latitude`/`longitude`、`dianping_id`。`handleLocationPickerResult` 改成按「谁像地点名」取值：`name = title ?: description ?: summary`，`address = summary（且 != name）?: description ?: address`。
- 真机验证：面板「更多 → 位置」→ a3 页 → 选「中山市紫茵庭园(富湾南路东)」→ 发送 → 会话里出现位置卡片，抬头为「中山市紫茵庭园(富湾南路东) / 广东省中山市中山市富湾南路2号12号卡」，顺序与原生一致（缩略图要等点开一次生成，首次为纯文字）。
- 探针已删（`pickerProbe` 与逐键日志），`assembleRelease` `BUILD SUCCESSFUL in 1m 9s`。

### 00:45 发版 v0.7.1（versionCode 12）

- 版本：`versionCode 12` / `versionName "0.7.1"`，`app/src/main/resources/META-INF/xposed/module.prop` 同步 `version=0.7.1` / `versionCode=12`。
- 产物：`app/build/outputs/apk/release/app-release.apk`，4,368,441 B，sha256 `cff212802c064413d65cdbfbdfedf2487f81cf8de026b4cc3d72660da42b8667`。
- 提交 `e788d07 release: v0.7.1 (versionCode 12)`，tag `12-0.7.1`；`HaperWu/ModernQQ` 与 `Xposed-Modules-Repo/io.github.haperwu.modernqq` 两个 release 均上传 `ModernQQ-v0.7.1.apk`。
- 装机核对：`versionCode=12`、`versionName=0.7.1`，冷启动 FATAL 0。
- 本版内容：位置卡片原生外观（白底卡片 + 地点名/地址 + 腾讯地图缩略图）、位置消息改用原生 Ark 收发一致、卡片点击打开宿主位置详情页 `com.tencent.biz.PoiMapActivity`、`:map` 进程截图 hook。
- 坑：`git push --tags` 若远端已有同名 tag 会整体报错（提示「该标签在远程已经存在」），但 `main` 仍会推上去；用 `git ls-remote` 对 tag/head 的 SHA 双重核对。

### 00:58 原生界面模式下返回键直接回桌面（**未修好，进行中**）

- 用户报：进原生 QQ 页面 → 打开一个会话 → 返回 → 直接到桌面（应回原生消息列表）。
- 取证：`ActivityClient: activity finished by caller` 的 finish 栈为
  `SplashActivity.finish ← SplashActivity.doOnBackPressed ← mqq.app.AppActivity.onBackPressed ← HostOwners.platformBackInvoked ← UiHost$registerPredictiveBack$callback$1.onBackInvoked`。
  即 `QQ 的 AppActivity.onBackPressed()` 不调 super，最终直接 `finish()`。
- `dumpsys activity activities`：原生聊天时任务里只有 `SplashActivity`（`sz=1`），聊天页是它内部的 Fragment。
- 对照：我们自己的 Compose 界面里返回是正常的（`platformBackInvoked handled=true`，聊天 → 列表）。
- 已落地但**未解决问题**的改动（`UiHost.kt` / `HostOwners.kt`）：
  - `switchToNativeUi()` 增调 `unregisterPredictiveBack(activity)` 与 `clearViewTreeOwners(activity)`（把 decorView 的 `ViewTreeOnBackPressedDispatcherOwner` 换回 Activity）；
  - `switchToOurUi()` 重新 `registerPredictiveBack`；
  - `HostOwners.platformBackInvoked()` 的 native 分支只 `platformBackInProgress = false; return`。
- 验证：`predictive back registered/unregistered` 日志都出现；但原生聊天里按返回仍退到桌面。
- 下一步见 `TODO.md` 顶部该条。

### 23:30 位置消息改成原生 Ark 结构（发送 + 解析）

- 用户给的线索：原生位置消息是自己发给自己的那条（`User said (m10468)` 同时要求「位置测试只发群 1136847965」）。
- 探针结论：**原生「位置」不是 `ShareLocationElement`，而是 Ark（`elementType = 10`）**；`getShareLocationElement()` 分支在真机上一次都没命中。原生样本原文：
  `{"app":"com.tencent.map","config":{"autosize":false,"ctime":1797001299,"forward":true,"token":"699fa4b2c6267673a5e0d1d2ce27b15d","type":"normal"},"desc":"","from":1,"meta":{"Location.Search":{"address":"广东省中山市中山市康湾路","enum_relation_type":0,"from":"plusPanel","from_account":2445076301,"id":"","lat":"22.537861","lng":"113.403754","name":"中山市东区街道老富头村","uint64_peer_account":2445076301}},"prompt":"[位置]中山市东区街道老富头村","ver":"1.1.2.21","view":"LocationShare"}`
- 发送（`QqBridge.sendLocationMessage`）：按上面结构生成 Ark（`lat/lng` 也是字符串、`from_account`=自己 uin、`uint64_peer_account`=对方 uin、`token` 随机 32 位 hex、`ctime` 当前秒），用 `ArkElement(String bytesData, LinkInfo, Integer)` + `newMsgElement(cl, ELEMENT_TYPE_ARK)` + `setArkElement` + `sendElements`。
- 解析（`QqBridge.describeArkElement`）：`app == "com.tencent.map" && view == "LocationShare"` 时读 `meta["Location.Search"]` 的 `name/address/lat/lng`，渲染成「📍 地点 / 地址」两行，并把 `lat,lng` 以 `\u0000` 附在末尾，点击仍走 `openNativeLocationView()`。
- 真机验证：解析侧那条原生消息从「`{位置}…` 的蓝色 Ark 卡片」变成两行「📍 中山市东区街道老富头村 / 广东省中山市中山市康湾路」；发送侧用一次性临时触发发到群 `1136847965`（`tim_2_1136847965`），列表预览出现 `Haper: [位置]中山市东区街道老富头村`，进群可见同样的两行气泡。
- 临时物已清理：`QqBridge.describeElements` 的 `locProbe` 探针、`QqUiHook.hookActivityResume` 里的临时发送触发都已删除；清理后重新构建装机冷启 `FATAL` 为 0。
- 位置卡片外观（2026-12-11 23:59 补齐）：用户要求「卡片外观与地图页面都用原生的」（参照 `/sdcard/a1.jpg`、`a2.jpg`）。
  - 卡片：`ChatDetailMaterial.kt` / `ChatDetailMiuix.kt` 新增 `LocationCardBubbleMaterial/ Miuix`，`arkApp == "com.tencent.map"` 时走它 —— 白底卡片、上面地点名 + 地址、下面地图缩略图，整卡点击 `openNativeLocationView`；不再借用通用 ARK 卡片的「来源/标签/页脚」结构。
  - 缩略图：**不联网抓瓦片**（`rt0.map.gtimg.com` 的 vector 瓦片无鉴权全白、`sateTiles` 高倍全白），改为「让宿主自己画、我们截图」：`QqBridge.openNativeLocationView` 在 intent 里带 `modernqq_loc_snap=<cache>/m3tim_locmap/<md5(lat,lng)>.png`；`QQMapActivity` 跑在 **`:map` 进程**，所以 `ModernQQModule.onPackageReady` 对 `com.tencent.mobileqq:map` 单独安装 `QqUiHook.installMapSnapshot()`（只 hook `Activity.onWindowFocusChanged`，不装任何 UI hook），`PixelCopy` 截窗口 → 裁中间 2:1 → PNG 落地；解析侧用 `locationThumbFile(lat,lng)` 命中缓存即作为卡片缩略图。
  - 真机验证：点位置卡片 → `openNativeLocationView: lat=22.537861 lng=113.403754` → `location snapshot saved: 15bfddf5….png` → 返回会话两张位置卡片都带上了腾讯地图底图与红蓝点，布局与原生一致。
- 地图页改原生详情页（2026-12-12 00:16，参照 `/sdcard/a2.jpg`）：`QqBridge.openNativeLocationView` 从 `com.tencent.mobileqq.activity.QQMapActivity`（选点形态、右上「发送」）改为 `com.tencent.biz.PoiMapActivity`（宿主位置详情页：蓝顶栏「位置」+ 地图 + 底部「地点名 / 距离 x 公里 / 地址 / 导航」），extras 用 `lat`/`lon`（**字符串**）+ `title`（地点名，空则「位置」）+ `loc`（地址）；UI 侧调用点改成 `openNativeLocationView(coords, name = message.arkTitle, address = message.arkDesc)`。
  - `PoiMapActivity` 同样跑在 `com.tencent.mobileqq:map` 进程，所以 `QqUiHook` 的截图判定抽成 `isNativeMapPage(activity)`（同时认 `com.tencent.biz.PoiMapActivity` 与 `com.tencent.mobileqq.activity.QQMapActivity`），`:map` 进程的 `installMapSnapshot` 也走它。
  - 真机：点卡片 → `topResumedActivity=…/com.tencent.biz.PoiMapActivity t420`，页面即 a2 那种详情页（名称被截断为「中山市东区街道老富…」、`距离我1.9公里`、`广东省中山市中山市康湾路`、右下「导航」）。
- 未做：原生客户端里我们自己发出的这条 Ark 的实际外观尚未截图确认；`PoiMapActivity` 只有「导航」，a2 里的「打车」按钮 QQ 这版没有。

# 项目交接

## 更新时间
2026-12-11 23:30（Asia/Shanghai）

## 项目目标
用自写的 **Jetpack Compose** 界面整体接管 **QQ（NT 架构，`com.tencent.mobileqq`）** 的官方 UI。
APK 双形态：装进 QQ 进程 = **LSPosed 模块**（数据来自 QQ 内核 / QRoute）；独立安装 = 普通演示 App（`AppDataSources` 全为 null，走示例数据，不能崩）。

- 模块名 / 应用名：**ModernQQ**
- `applicationId` / `namespace`：`io.github.haperwu.modernqq`
- 上游参考（只读克隆，未入库）：`Material3TIM/`（https://github.com/linx3141/Material3Tim ，GPL-3.0）
- 本仓库：https://github.com/HaperWu/ModernQQ
- 发布仓库：https://github.com/Xposed-Modules-Repo/io.github.haperwu.modernqq

## 当前阶段
**「我的收藏」已移除，「我的文件」已接宿主真实数据，「编辑资料 → 头像」可换（本机生效）**，全部双 UI 装机验过。

**换头像「真上传」进展（2026-12-05 20:25）**：已定位并打通宿主上传 API —— `IQQAvatarIpcUpdateAvatarUtilsApi.setUserAvatar(String path, boolean syncQzone, callback)`（实现 `com.tencent.mobileqq.avatar.api.impl.QQAvatarIpcUpdateAvatarUtilsApiImpl`，经 `QRoute.api(...)` 取），内部走 QIPC `QIPCClientHelper.getClient().callServer("CommonModule", "set_avatar", bundle, cb)`，Bundle 键 `param_avatar_path` / `PhotoConst.SYNCQZONE` / `param_need_crop_to_square`，回调 `onResult(boolean, String)`，服务端结果码键 `param_result_code`。**当前阻塞**：服务端对所有由我们提供的路径一律回 `code: -10000, desc: file not exist`（已试 10 种写法：私有 `filesDir`、`getExternalFilesDir`、`/sdcard/Pictures`、`/sdcard/DCIM/Camera`、`cacheDir`、`externalCacheDir`，以及是否加 `file://` 前缀），判断应在服务端而非文件系统 —— QQ 自己的流程是先走它内部裁剪（`PhotoCropForPortraitActivity` / `SDKAvatarSettingManager.q(path)`）再把裁剪产物交给上传，路径可能限定在它自己的临时目录。UI 侧已接：上传成功弹「头像已上传到 QQ」，失败弹「头像已更换（仅本机生效）」。

- 2026-12-05 19:40 我的文件：`MyFilesSource` + `loadMyFiles()` / `loadFileStorage()`，真机 `myFiles: count=1 chats=8`、`storage used=12.7 GB/935.9 GB`。
- 2026-12-05 20:00 换头像：新增 `data/repository/SelfAvatar.kt`（复制到 `filesDir/modernqq_self_avatar.jpg` + 独立 prefs + `StateFlow`），编辑资料页头像卡片改为系统 `PickVisualMedia` 选图；`ProfileHeaderMaterial` / `ProfileHeaderMiuix` 用 `collectAsState` 跟随。**只在本机生效，不上传 QQ 服务器**（`IKernelProfileService` 无写入接口）。
- 观察（非本轮引入）：`self profile loaded: 2445076301 / 2445076301` 出现过一次宿主昵称返回成 QQ 号，前几次都是 `Haper / 2445076301`，属宿主侧返回波动。
**0.1.2 已发版（`versionCode 3`），真机可跑通主链路**，正在收尾细节适配。

- 已完成：骨架改名、宿主层 QQ 适配、数据桥（最近会话 / 消息 / 联系人 / 自己资料）、头像（含 CDN 兜底）、两套 UI 编译通过、签名、GitHub + Xposed 模块仓库发布。
- **真机验收已完成（2026-12-05 14:00–14:15，设备 `3B157N001GB00000`，宿主 QQ 9.2.55 (12840)，模块 0.1.1 (2)）**：
  - 消息列表：7 条会话 6 条有头像，日志 `loadRecentChats: 7 conversations, avatars=6, c2cAvatars=5/6, groupAvatars=1/1`。唯一占位「QQ用户(0)」（我的关联QQ账号）本机无真实头像，属预期。
  - 联系人：3/3 全部有头像（`loadContacts: 3 friends, avatars=3`）。
  - 我的：自己头像（qlogo CDN）正常。
  - 群聊：群头像正常；群成员 1533 人列表里 `,,`（QQ 3753519061）与 `Clark` 无头像，经用户确认为对方本身就没有头像（Clark 是文字头像），非缺陷。
  - 表情面板：默认落在「表情」页，「最近使用」8 个 + 「超级表情」32 个全部渲染；`sysFace: loadSystemFaces count=166 withImage=155`；插入输入框 → 删除均正常。
- **2026-12-05 19:40 变更：移除「我的收藏」，修复「我的文件」**（用户要求：「移除我的收藏功能 修复我的文件功能」）。
  - **移除我的收藏**（彻底删除，不留死代码）：
    - 删文件 `ui/screen/profile/FavoritesMaterial.kt`、`FavoritesMiuix.kt`、`FavoritesScreen.kt`
    - `ui/navigation3/Routes.kt` 删 `data object Favorites : Route`（**踩坑**：它上面两行 `@Parcelize` / `@Serializable` 必须一起删，否则变成孤立注解，编译报 `This annotation is not repeatable` 并连带 `Files` 报错）
    - `ui/ModernQQRoot.kt` 删 import、`entry<Route.Favorites>`、`"favorites" ->` 分支；`ui/MainActivity.kt` 删 import
    - `ProfileMaterial.kt` / `ProfileMiuix.kt` 删「我的收藏」入口
    - `data/source/AppDataSources.kt` 删 `FavoritesSource` / `favoritesSource` / `hasLiveFavorites`；`xposed/UiHost.kt` 删注册
    - `xposed/QqBridge.kt` 删 `loadFavorites` / `mapCollectionItem` / `cleanFavoriteText` / `QqFavoritesSource`（**踩坑**：整段删除会把 `object QqBridge` 的闭合 `}` 一起吃掉，编译报 `QqBridge.kt:22776:2 Syntax error: Missing '}'` 并连带 `UiHost.kt` 一堆 `Unresolved reference 'QqChatSource'`；修法是在 `/** 宿主里的群文件数据源… */` 前补回 `}`）
    - `data/model/Content.kt` 删 `FavoriteType` / `FavoriteItem`；`data/repository/ContentRepository.kt` 删 `val favorites`
    - `res/values/strings.xml` 删 `profile_favorites` / `favorites_*` 共 9 条（**保留** `emoji_favorites_empty` / `emoji_add_to_favorites_failed`，表情收藏仍在用）
  - **修复我的文件**：原页面 `ContentRepository.storage` / `.files` 全是硬编码示例，现在读宿主真数据。
    - 新数据源：`data/source/AppDataSources.kt` 增 `interface MyFilesSource { fun loadFiles(limit: Int = 60): List<FileItem>? = null; fun loadStorage(): StorageInfo? = null }` + `@Volatile var myFilesSource: MyFilesSource?`；`xposed/UiHost.kt` 注册 `QqMyFilesSource()`
    - 桥接（`xposed/QqBridge.kt`）：`loadMyFiles(limit: Int = 60)` 遍历 `loadRecentChats()` 逐会话 `loadMessages(chat.id, count = 40)`，取 `ChatMessageType.FILE` 映射成 `FileItem`（`id = "<chatId>:<msgId>"`、`name = content`、`size = fileSize`、`from = chat.name`、`timeLabel` 由 `timestampMs` 走 `formatSeparator`）；新增 `fileKindOf(name)` 按扩展名分 DOC/PDF/IMAGE/VIDEO/ZIP/APK/MUSIC/OTHER；新增 `loadFileStorage()` 用 `StatFs(Environment.getDataDirectory())` 取真机已用/总量，再递归扫 `HostPaths.externalDataDir()/Tencent` 与 `/data/data/com.tencent.mobileqq`（上限 40000 项）按类型累计
    - `QqMyFilesSource` 必须放在 `object QqBridge` **外面**（与 `QqGroupFileSource` 同级），放在里面会导致 `UiHost.kt` 报 `Unresolved reference 'QqMyFilesSource'`
    - 两套 UI（`FilesMaterial.kt` / `FilesMiuix.kt`）同步改为 `remember { mutableStateOf(...) }` + `LaunchedEffect(Unit)` + `withContext(Dispatchers.IO)`，失败回退示例数据
    - 真机日志：`myFiles: storage used=12.7 GB/935.9 GB img=165.7 MB vid=34.2 MB doc=342.8 MB other=487.9 MB files=8757 elapsedMs=52`；`myFiles: count=1 chats=8 elapsedMs=50`（列出真实文件 `Zygisk - Sui-v13.5.4.3.zip 1.5 MB · 今天 19:18 · Haper`）
    - 构建/装机器材：`:app:compileDebugKotlin` BUILD SUCCESSFUL in 8s；`:app:assembleRelease` BUILD SUCCESSFUL in 1m 27s（4,290,169 B）；两套 UI 均真机通过，FATAL 0

- **2026-12-05 17:43 小修：「我的收藏」接 QQ NT 内核真实数据**（用户要求）。原页面是 7 条 `ContentRepository.favorites` 硬编码示例，现在读宿主 `IKernelCollectionService`。
  - 新数据源接口：`data/source/AppDataSources.kt` 增 `interface FavoritesSource { fun loadFavorites(limit: Int = 50): List<FavoriteItem>? = null }`，`object AppDataSources` 增 `@Volatile var favoritesSource: FavoritesSource?` 与 `hasLiveFavorites`。默认返回 null，保证独立 App 形态（所有 source 为 null）不崩。
  - 桥接：`xposed/QqBridge.kt` 增 `fun loadFavorites(limit: Int = 50): List<FavoriteItem>?` + `mapCollectionItem(raw: Any?): FavoriteItem?`；服务链是现成的 `kernelService` → `getCollectionService()` → `getCollectionItemList(CollectionSearchInfo, IGetCollectionItemListCallback)`，回调用 `awaitCallback()` + `Proxy.newProxyInstance`。
  - **内核参数校验（踩坑，勿重犯）**：`CollectionSearchInfo.count` 上限 **50**、`groupId` 必须 **-1**，否则返回 `code=5 err=param.count is error`。依据是宿主自己的写法（`/tmp/c26.dump` 里 `com.tencent.mobileqq.fav.nt.service.c.j(JZ)V`：`const/16 v0,#int 50` → `iput count`；`const/4 v2,#int -1` → `iput groupId`）。
  - 只读本地库要 `forceFromDb=true`（快，3 ms）；要拉服务端漫游必须 `forceDb=false + forceSync=true`（约 400–1300 ms）。
  - 类型映射：`KTEXT→TEXT`、`KLINK→LINK`、`KGALLERY→IMAGE`、`KFILE→FILE`（`fileSize` 由 `CollectionFileInfo.size` 格式化）、`KAUDIO/KHIGHQUALITYAUDIO→VOICE`（`durationSeconds`）；**`KRICHMEDIA/KVIDEO`（聊天记录、图片卡、视频卡）带 `picList` 走 IMAGE、否则走 FILE**；`KLOCATION→TEXT`（名字 + 地址）；只剩 `KUNKNOWN/KALL` 跳过。`id=cid`、`source=author.groupName(空则 strId)`、`timeLabel` 由 `collectTime` 秒级时间戳格式化。
  - **文本清洗（踩坑）**：QQ 的聊天气泡类收藏 `brief` 前缀带私有标记 `0x16`（SYN）+ `U+01AB`，不清掉会在 UI 上渲染成乱码字形（实测截图里标题显示成 `ɸModernQQfavoritetest`、副标题 `ƫModernQQfavoritetest`）。新增 `cleanFavoriteText()` 去掉开头的控制字符（`< 0x20`）与 `U+01A0..U+01BF` 段标记后再展示。
  - 同一坑：`snippet = brief.takeIf { it != title }` 里的 `title` 必须用**最终展示标题**（`cleanTitle.ifBlank { cleanBrief }`），用原始空 `title` 变量会导致标题和副标题重复显示同一行。
  - **真机复验（多轮，用户逐条收藏后）**：最终 `favorites: count=7 raw=7 hasMore=true code=0 elapsedMs=716`，页面正确渲染 7 条，覆盖到 4 种真实形态：
    - `KGALLERY`（图片收藏）→ IMAGE 绿图标
    - `KRICHMEDIA pics=1 head=`（纯图聊天记录）→ IMAGE，标题兜底「图片」
    - `KRICHMEDIA head=https://github.com/Xposed-…`（只发链接的聊天记录）→ 自动识别成 **LINK**，蓝色链接图标，顶部「链接」筛选生效
    - `KFILE`（`Zygisk - Sui-v13.5.4.3.zip`）→ FILE，`1.5 MB` 由 `CollectionFileInfo.size` 格式化
    - `KRICHMEDIA pics=0`（纯文字聊天记录「啥啊？」「ModernQQfavoritetest」）→ **TEXT**（不能用文件图标）
    - `KRICHMEDIA pics=1 head=Haper:[视频]` → IMAGE，标题取 `brief` 首行、次行 `Haper:/菜汪` 当摘要
  - 截图 `docs/screenshots/2026-12-05-favorites-live-material.png`、`-miuix.png`、`-favorites-filter-link.png`（目录被 `.gitignore` 排除）。
  - 已知小瑕疵：一条收藏的 `brief` 是单个 `U+013D`（`Ľ`），`cleanFavoriteText()` 只清 `0x01A0..0x01BF` 段没清掉它，页面显示成一个怪字符；该条很可能是 QQ 用标记字符表示「大表情」的消息，暂未处理。
  - 两套 UI（`FavoritesMaterial.kt` / `FavoritesMiuix.kt`）均改为 `var favorites by remember { mutableStateOf(ContentRepository.favorites) }` + `LaunchedEffect(Unit) { withContext(Dispatchers.IO) { AppDataSources.favoritesSource?.loadFavorites() }?.let { favorites = it } }`，`remember(selectedFilterIndex, favorites)`。宿主不可用/异常时仍回退示例数据。
  - 每条映射独立 `runCatching`，单条坏数据只丢它自己，不拖垮整表。
  - **真机结果**：`favorites: count=0 raw=0 hasMore=false code=0 err= elapsedMs=406` —— 接口打通、无报错，但**本机账号（QQ 2445076301）一条收藏都没有**（收藏库 `/data/data/com.tencent.mobileqq/databases/nt_db/nt_qq_b7f306f59fffc33f8b49507b5893e5fe/collection.db` 只有 5120 B 空骨架）。因此页面显示「暂无收藏内容」空态，两套 UI 均正常；各类型映射分支因无数据尚未在真机执行到。
  - 已解决的确认点：原生 QQ 消息长按菜单只有「删除 / 多选 / 截图」，没有「收藏」入口；改由用户手动收藏一条消息后复验，`KRICHMEDIA` 分支已验证通过。TEXT/LINK/IMAGE/FILE/VOICE 五个原生类型分支仍待有对应数据时复验。
- 未做：QQ 通知栏消息接入、部分二级页仍是示例数据（我的文件 / 钱包 / 服务 / 表情包）、群管理部分能力降级。
- **新发现（表情包 tab 空列表）**：`emoji: stickerPacks count=0 raw=0 withCover=0 first=[]`，`emoji: favorites loaded count=0 withPath=0 raw=0`。原生 QQ 同机对照：原生表情面板「最近使用 / 超级表情」有内容，但原生表情包 tab 的封面格也是空的（只有 1 个绿色仙人掌图标 + 空灰格），底部「收藏」页同样无内容 → **本机未安装任何表情包/未收藏表情**，桥接返回 0 与宿主一致，不是桥接缺陷。
- **2026-12-05 14:52 小修：聊天详情顶栏去掉「语音通话」按钮**（用户要求）。单聊页顶栏原来右侧是「语音通话 + 更多」两个图标，现在只剩「更多」。改动仅删代码，无新增：
  - `ui/screen/chat/ChatDetailMaterial.kt`：删 `actions` 里 `if (!chat.isGroup) { IconButton(comingSoon, Icons.Filled.Call) }` 整块；删随之无用的 `val comingSoon = remember(context) {...}`（原 :472-476）。
  - `ui/screen/chat/ChatDetailMiuix.kt`：同上，删 `HyperTopBarIconButton(onClick = comingSoon, icon = MiuixIcons.Phone)` 整块；删无用 `comingSoon`（原 :502-506）。
  - 保留：`R.string.contact_audio_call`（联系人详情页 `ContactDetailMaterial.kt:631` / `ContactDetailMiuix.kt:572` 仍在用）、消息气泡内的通话记录图标（`Icons.Filled.Call`/`Videocam`）、群聊顶栏（原本就没有该按钮）。
  - 验证：`./gradlew :app:compileDebugKotlin` BUILD SUCCESSFUL in 4s（仅 2 条既有 `BasicTextField` 弃用 warning）；`./gradlew :app:assembleRelease` BUILD SUCCESSFUL in 1m 1s，产物 4,306,393 B（14:50）。
  - **真机复验通过（14:55）**：`adb install -r` Success；LSPosed db 中 APK 路径已更新为新 `/data/app/~~E1HmF7.../base.apk`（`enabled=1`、scope `com.tencent.mobileqq`），模块正常注入。单聊（Haper）顶栏只剩「⋮」，「⋮」点击仍正常进聊天信息页；群聊（PenOSCrack 交流群）顶栏不变；logcat 无 FATAL。截图 `docs/screenshots/2026-12-05-chat-topbar-nocall.png`。
- **2026-12-05 15:26 小修：聊天页顶栏「头像 + 名字」整组居中 + 超长名省略号**（用户要求「聊天顶栏 名字头像未居中」→ 追加「标题名称可以被截断」）。
  - 问题实测：改前 Miuix 单聊，标题文字块 `[459,180][621,251]` 中心 540（标题本身居中），但头像块 `[303,150][435,282]` 挂在标题左边缘 → **整组中心 462，偏左 78px**。根因是 `ChatTopBarTitleWithAvatarMiuix` 只居中标题、头像挂在标题左侧。
  - `ui/screen/chat/ChatDetailMiuix.kt`（`ChatTopBarTitleWithAvatarMiuix`，约 :2782）：`MultiContentMeasurePolicy` 的 place 逻辑由「标题居中 + 头像挂左侧」改为整组居中——`groupWidth = avatarSizePx + gapPx + title.width`、`groupLeft = ((constraints.maxWidth - groupWidth) / 2).coerceAtLeast(0)`，头像 `placeRelative(groupLeft, …)`，标题 `placeRelative(groupLeft + avatarSizePx + gapPx, …)`；标题测量已带 `Constraints(maxWidth = constraints.maxWidth - avatarSizePx*2 - gapPx*2)`，超长自动走 `TextOverflow.Ellipsis`（`maxLines = 1` 原本就有）。
  - `ui/screen/chat/ChatDetailMaterial.kt`：Material 顶栏原本**左对齐**且长名被截成「PenOSCrack 交…」，同步改。**踩了两个坑**：① 换 `CenterAlignedTopAppBar` 后长群名整组中心 570（右偏 30px），因为它把 title 放在扣除返回键宽度后的剩余区域居中；② 在 title 里放 `Modifier.fillMaxWidth()` 的 Box 仍偏 60px。**最终方案**：照抄 Miuix 策略——`TopAppBar(title = {})` 标题槽留空，外套 `Box`，再叠一层自绘 overlay `ChatTopBarTitleOverlayMaterial(chat, showAvatar)`：`fillMaxWidth().padding(top = statusBarTop).height(64.dp).padding(horizontal = 48.dp)` + `contentAlignment = Alignment.Center`，内部 `Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center)` 放 40.dp 头像 + `Spacer(8.dp)` + `ChatTopBarTitleMaterial(chat, modifier = Modifier.weight(1f, fill = false))`。`weight(fill = false)` 让短名按内容收缩、长名吃满剩余宽度被 `TextOverflow.Ellipsis` 截断。`ChatTopBarTitleMaterial` 新增 `modifier: Modifier = Modifier` 形参。需补 `import androidx.compose.foundation.layout.statusBars`（原文件没导，编译报 `Unresolved reference 'statusBars'`）。
  - 验证：`./gradlew :app:compileDebugKotlin` BUILD SUCCESSFUL in 3–4s；`./gradlew :app:assembleRelease` BUILD SUCCESSFUL in 1m 2s。
  - **真机复验通过（15:15–15:25）**：Miuix 单聊头像 `[381,150][513,282]` + 名字 `[537,180][699,251]` → 整组 381..699 中心 **540** ✅；Miuix 群聊整组中心同样 540 ✅。Material 群聊整组 `[174,156][906,258]` 中心 **540** ✅。截断验证：`wm size 480x2376` 压窄后长群名自动变「PenOSCrack…」不压按钮，验证完 `wm size reset` 恢复 1080x2376。logcat 无 FATAL。截图 `docs/screenshots/2026-12-05-chat-topbar-centered.png`。

- **2026-12-05 16:23 小修：联系人详情「语音通话 / 视频通话」直接拉起 QQ 原生通话**（用户要求「联系人详情『打电话』直接调用QQ原生电话即可」）。
  - 原来两套 UI 的 `ContactDetailActions*` 里两个通话按钮都接到 `showComingSoon`（Toast「敬请期待」），从未接线。
  - `ui/screen/contacts/ContactDetailScreen.kt`：新增 `onStartCall: (Boolean) -> Unit`（`true` = 语音），走既有 `AppDataSources.callSource`（`QqCallSource` → `QqBridge.startVoiceCall/startVideoCall`）；无 `callSource`（独立 App）Toast `chat_call_host_only`，拉起失败 Toast `chat_call_failed`。补 `import androidx.compose.runtime.rememberCoroutineScope` / `androidx.compose.ui.platform.LocalContext` / `kotlinx.coroutines.launch`，函数头加 `val context = LocalContext.current` + `val scope = rememberCoroutineScope()`。
  - `ui/screen/contacts/ContactDetailMaterial.kt` / `ContactDetailMiuix.kt`：顶层签名加 `onStartCall: (Boolean) -> Unit = {}`；`ContactDetailActionsMaterial` / `ContactDetailActionsMiuix` 的 `onCall: () -> Unit` 改为 `onCall: (Boolean) -> Unit`，语音按钮 `onClick = { onCall(true) }`、视频按钮 `onClick = { onCall(false) }`（原来是两个按钮共用同一个 lambda）。
  - **桥接 bug 一并修好**（`xposed/QqBridge.kt`）：实测 QQ 9.2.55 里 `ChatActivityUtils.h0` 已经把 `com.tencent.av.ui.AVActivity` 拉起来（界面显示「正在呼叫 HaHa」）却仍返回 `false`，导致 UI 误弹「无法发起通话」。新增 `lastResumedActivityName` + `ensureCallActivityTracker()`（用公开 API `Application.registerActivityLifecycleCallbacks` 记录 `onActivityResumed` 的类名）、`callUiLaunched()`、`awaitCallUiLaunch(timeoutMs = 1200L)`；`startCallInternal` 开头调 `ensureCallActivityTracker()`，h0/i0 分支改为 `val launched = ok || awaitCallUiLaunch()` 并返回 `launched`，日志改为 `raw=$ok launched=$launched`。**踩坑**：先试 `ActivityThread.mActivities` 反射取当前 Activity，被新版 Android 隐藏 API 限制挡住直接失败（日志 `launched=false` 但界面确实起来了），换公开 lifecycle 回调才通过。
  - 验证：`./gradlew :app:compileDebugKotlin` BUILD SUCCESSFUL in 9–10s；`./gradlew :app:assembleRelease` BUILD SUCCESSFUL in 1m 2s。
  - **真机复验通过（16:16–16:22，QQ 9.2.55 / 模块 0.1.2 现场重装）**：联系人 HaHa（QQ 2909828061）→ 点「语音通话」`AM start` `com.tencent.av.ui.AVActivity`，界面「正在呼叫 HaHa」✅，日志 `call: voice chat=tim_1_u_nG02j6ZjCZtlOdY-PlKJGQ uinType=0 peerUin=2909828061 ... impl=ChatActivityUtils.h0 raw=false launched=true`；点「视频通话」同样拉起 AVActivity 且带摄像头画面 ✅，日志 `raw=false launched=true`；挂断后正常回到联系人详情页，logcat 无 FATAL。

## 技术栈

| 项 | 版本 / 值 |
|---|---|
| Kotlin | 2.4.21 |
| AGP | 9.4.1 |
| Gradle | 9.7.1（`gradle/wrapper/gradle-wrapper.properties` 用腾讯镜像 `https://mirrors.cloud.tencent.com/gradle/gradle-9.7.1-bin.zip`） |
| JDK | 21（`gradle.properties` 里 `org.gradle.java.home=/home/haper/jdk/jdk-21.0.13.1+2`，系统只有 JRE 25 无 javac） |
| Android SDK | `/home/haper/android-sdk`（`local.properties` 的 `sdk.dir`） |
| compileSdk / targetSdk | 37（`build.gradle.kts` 根 ext：`androidCompileSdkVersion=37`、`androidCompileSdkVersionMinor=2`） |
| minSdk | 26 |
| buildTools | 37.0.0（SDK 只装了 37.2 platform，**不要改成 37.2.0**，会找不到） |
| Compose | BOM 2026.11.01 |
| Miuix | 0.9.5-beta03（`miuix-ui/icons/nav/preference/blur/glass/glass-icons`） |
| MaterialKolor | 6.0.0（`material-kolor-core` + `material-kolor-material3`，**不要用聚合 artifact `material-kolor`，6.0 不再发布**） |
| Xposed | `io.github.libxposed:api:102.0.0`（compileOnly）、`annotation:1.0.0`（compileOnly）、**`service:102.0.0`（必须 implementation，见 DECISIONS 决策 2）** |
| 签名 | `/home/haper/.keys/modernqq-release.jks`，证书 SHA-256 `6eb546daf2edb839e8c9e5b5d539b944278a419598b629faab4904f31ff6c7c3` |

## 目录结构

```
ModernQQ/                                  # 仓库根 = Gradle 根工程
├── app/
│   ├── build.gradle.kts                   # 版本号、签名、R8、dependencies（libxposed 三件套在此）
│   ├── proguard-rules.pro                 # keep xposed.** 与 io.github.libxposed.**
│   └── src/main/
│       ├── AndroidManifest.xml            # xposedmodule / queries(com.tencent.mobileqq) / 两套主题
│       ├── java/io/github/haperwu/modernqq/
│       │   ├── ModernQQApplication.kt     # 独立 App 形态入口
│       │   ├── MainActivity.kt            # 独立 App 形态 Activity（Theme.ModernQQ.Starting）
│       │   ├── xposed/                    # ★ 宿主侧（模块形态）
│       │   ├── data/{model,source,repository}/
│       │   ├── ui/{component,screen,navigation3,theme,viewmodel,util}/
│       │   └── ui/ModernQQRoot.kt         # 导航入口，按 UiMode 分发
│       └── res/                           # strings.xml 429 条 + 9 个分文件、图标 XML
├── docs/
│   ├── QQ适配.md                          # ★ QQ vs TIM 差异表 + 适配策略 + 升级检查清单 + LSPosed 排障
│   ├── CHANGELOG-legacy.md                # 上游 130KB README 存档
│   ├── at-sheet-predictive-back.md
│   └── screenshots/                       # 被 .gitignore 排除（防真实聊天数据泄露）
├── tools/
│   ├── rename_to_modernqq.py              # 上游 → ModernQQ 的批量改名脚本（已跑完，留档）
│   ├── lspd_enable.py                     # 直接改 LSPosed modules_config.db（无管理器 APK 时唯一办法）
│   ├── install_and_enable.sh              # 构建产物 → 安装 → 注册作用域 → 重启
│   └── gen_launcher_text_icon.py          # 图标文字轮廓生成（fonttools + Google Sans Flex）
├── Material3TIM/                          # 上游只读克隆，.gitignore 已排除
├── AGENTS.md / HANDOFF.md / TODO.md / DECISIONS.md / README.md
└── gradle/libs.versions.toml              # 全部依赖版本
```

规模：208 个 `.kt` 文件 / 78,433 行；`res/values/strings.xml` 429 条 `string`。

## 关键文件及作用


### 宿主侧（`app/src/main/java/io/github/haperwu/modernqq/xposed/`）

| 文件 | 行数 | 作用 |
|---|---|---|
| `ModernQQModule.kt` | 194 | libxposed 入口。`onModuleLoaded` 记录进程名（`:66 currentProcessName()` 读 `/proc/self/cmdline` 兜底）；`onPackageReady` 过滤非主进程（`:168-171`）；`logHostVersion`（`:121`）打 `host com.tencent.mobileqq 9.2.55 (12840)` |
| `QqUiHook.kt` | 377 | Activity 生命周期 hook + 登录守卫。`MAIN_ACTIVITY = "com.tencent.mobileqq.activity.SplashActivity"`；`isHostLoggedIn()`（`:48`，读 `peekAppRuntime().getCurrentUid()/getCurrentUin()`）；`onActivityEvent`（`:324`）；未登录时 `scheduleLoginRetry`（1s × 180 次） |
| `UiHost.kt` | 501 | 在宿主 decorView 顶层挂全屏 `ComposeView`，**不清空宿主 content**（避免宿主 NPE）；`ensureHosted` 是全仓唯一挂载点；提供「切回原生 QQ 界面」按钮 |
| `QqBridge.kt` | **22,722** | ★ 宿主反射桥，约 730 个方法。所有数据能力的唯一实现 |
| `QqCompat.kt` | 539 | ★ QQ 版本兼容层（日志前缀 `qqcompat:`）：`recentContacts()` 三级回退、`nativeAvatarService()` 三档回退、`capabilityReport()`、`findClassOrNull()` |
| `HostPaths.kt` | 56 | ★ QQ 路径常量唯一出口：`PACKAGE`、`FILE_PROVIDER` / `FILE_PROVIDER_EXTERNAL` / `FILE_PROVIDER_AUTHORITIES`、`externalDataDir()`、`headCacheDirs()`、`shortVideoDirs()`、`HOST_PREFS="modernqq_host"` |
| `ModuleContext.kt` | 51 | 指向模块 APK 资源的 Context；`getTheme()` 必须 `applyStyle(android.R.style.Theme_DeviceDefault, true)`（空主题会让长按放大镜 `Bitmap.createBitmap(0,0)` 崩） |
| `ModuleResources.kt` | 220 | 模块 APK 资源加载 |
| `HostSettingsPrefs.kt` | 151 | 宿主侧偏好读写（remote prefs `settings`） |
| `HostOwners.kt` | 232 | 宿主对象持有/释放 |

### 数据层

| 文件 | 作用 |
|---|---|
| `data/source/AppDataSources.kt`（628 行） | 15 个接口（`ChatSource` / `MessageSource` / `ContactSource` / `ProfileSource` / `EmojiSource` / `SearchSource` / `GroupFileSource` / `ChatSettingSource` / `FriendManageSource` / `AddFriendSource` / `GroupCreateSource` / `GroupManageSource` / `QrActionSource` / `CallSource` / `NativeUiSource` 等），默认实现全部安全返回 null/false。UI **只**从这里取数 |
| `data/source/LiveEvents.kt` | `messageEvents` / `dataUpdates`，局部刷新，不整页重载 |
| `data/repository/ChatRepository.kt` | 示例数据（`sampleProfile` 的 `name = "Haper"`，会话 `ModernQQ 项目组` 等） |
| `data/repository/ContentRepository.kt` | 收藏 / 文件 / 服务 / 公众号示例数据 |

### UI 层

| 路径 | 作用 |
|---|---|
| `ui/ModernQQRoot.kt`（389 行） | `NavDisplay` 路由注册 + `UiMode` 分发（Material / Miuix 两套） |
| `ui/navigation3/Routes.kt` | 全部 Route 定义（`Main` / `Settings` / `ColorPalette` / `About` / `ChatDetail` / `GroupAssistant` …） |
| `ui/screen/chat/ChatEmojiPanel.kt` | 表情面板。**默认 tab 在 `:343`（M3E）与 `:1121`（Miuix）** |
| `ui/screen/profile/ProfileMaterial.kt` / `ProfileMiuix.kt` | 我的页面入口（编辑资料 → 收藏/文件/钱包/服务 → 设置 → 关于 → 进入原生 QQ） |
| `ui/screen/about/AboutMaterial.kt` / `AboutMiuix.kt` | 关于页（只剩 GitHub 一个外链） |
| `ui/component/material/*`、`ui/component/miuix/*` | 两套组件（`SearchAppBar` / `ExpressiveAlertDialog` / `ExpressiveMenu` / `SuperSearchBar` / `OverlayDialog` 等） |

### 资源与元数据

| 路径 | 作用 |
|---|---|
| `app/src/main/resources/META-INF/xposed/scope.list` | `com.tencent.mobileqq` |
| `app/src/main/resources/META-INF/xposed/java_init.list` | `io.github.haiperwu…` 实为 `io.github.haperwu.modernqq.xposed.ModernQQModule` |
| `app/src/main/resources/META-INF/xposed/module.prop` | `minApiVersion=101` / `targetApiVersion=101` / `staticScope=true`。**注意：`version=0.1.0` / `versionCode=1` 已滞后，见 TODO** |
| `app/src/main/res/drawable/ic_launcher_{foreground,monochrome,splash}.xml` | 图标（两行文字 M3 / QQ，由 `tools/gen_launcher_text_icon.py` 生成） |

## 已完成功能及对应文件

| 功能 | 实现位置 | 状态 |
|---|---|---|
| 模块加载 + 主进程过滤 | `ModernQQModule.kt:168-171`、`QqUiHook.kt` | ✅ 真机验证 |
| 全屏 Compose 接管（不清空宿主） | `UiHost.kt:ensureHosted` | ✅ `uiautomator dump` 见 `ComposeView` 全屏 |
| 登录守卫（未登录不挂载） | `QqUiHook.kt:48 isHostLoggedIn` | ✅ |
| 最近会话列表 | `QqBridge.loadRecentChats():3332` → `QqCompat.recentContacts()` | ✅ 6 条会话，L1 `getRecentContactListSync` 命中 |
| 消息列表 / 发送文本 | `QqBridge`（`registerMsgListenerIfReady():2633` + `IKernelMsgService`） | ✅ 真机可收发 |
| 联系人 | `QqBridge.loadContacts():7514` | ✅ 3 个好友 |
| 自己资料 | `ensureServices():2214` 里 profile/uin 解析 | ✅ `self profile loaded: 2445076301` |
| **头像（单聊/群/联系人/自己）** | `avatarPath():2370`、`avatarCdnPath():2307`、`chatAvatarPath():2577`、`userAvatarPath():2562`、`memberAvatarPath():2610`、`selfAvatarPath():2602` | 🔶 代码完成，日志 `avatars=5 / 4-5 单聊 / 1-1 群`，待目视确认 |
| 群头像下载 | `ensureGroupAvatar():11384`、`scheduleGroupAvatarDownload():11418`（已改用 `nativeAvatarService`） | 🔶 同上 |
| 表情面板（默认「表情」页） | `ChatEmojiPanel.kt:343`、`:1121` | ✅ 代码完成，待目视确认 |
| 两套 UI（M3E + Miuix）同步 | `ui/screen/**/xxxMaterial.kt` + `xxxMiuix.kt` | ✅ 编译通过 |
| 独立 App 形态（示例数据） | `MainActivity.kt` + `data/repository/*` | ✅ 可装可跑，`sampleProfile.name = "Haper"` |
| 签名 release | `app/build.gradle.kts` `signingConfigs.release` + `~/.gradle/gradle.properties` | ✅ 证书已上机 |
| 发版（GitHub + Xposed 仓库） | 见「安装/运行/测试/构建命令」 | ✅ `3-0.1.2` |
| 关于页（仅 GitHub 外链） | `AboutMaterial.kt` / `AboutMiuix.kt` | ✅ Telegram 已移除 |
| 我的页（无「支持开发」） | `ProfileMaterial.kt` / `ProfileMiuix.kt` | ✅ |

## 进行中/未完成功能

1. **头像目视验收**：`a17f162` 已装机，等用户点开「消息 / 群聊 / 联系人 / 我的」。日志已证明 4/5 单聊 + 1/1 群解析成功，但**截图未取到**（设备锁屏，`screencap` 全黑）。
2. **1 个单聊头像缺失**（`c2cAvatars=4/5`）：怀疑是服务号/机器人会话，`peerUin` 为 0 且 `uinForUid()` 映射不到，CDN 兜底拿不到 uin。需要补「按 uid 查 uin 失败时的兜底」（如 `ProfileService` 兜底或跳过）。
3. **群管理部分降级**：`com.tencent.qqnt.troop.h` 是接口且唯一方法 `b(III)V` 与期望回调形状不符 → 踢人/管理员等走不到内核。
4. **仍依赖混淆名的点**：`QqBridge.kt:2948`（`name=="m" && parameterCount==2`）、`:3494`（`name=="o" && parameterCount==5`）。
5. **二级页仍示例数据**：钱包 / 服务 / 标签 / 公众号 / 表情包（「我的收藏」已移除、「我的文件」已接真实数据，见下）。
6. **通知栏消息**未接（已读回执不做）。
7. **Xposed 模块仓库 Description 仍为空** —— 不填就不会出现在 modules.lsposed.org 与 LSPosed 管理器列表（由用户在浏览器手动填 `ModernQQ`）。
8. ~~`module.prop` 版本滞后~~ —— 已在 0.1.2 修正为 `version=0.1.2` / `versionCode=3`，与 `build.gradle.kts` 一致。

## 核心数据结构、接口、API、数据库表

### 桥接调用的 QQ 内核 API（QQ 9.2.55 / 9.3.75 dexdump 实测）

```
mqq.app.MobileQQ.sMobileQQ            → peekAppRuntime()
android.app.AppRuntime.getRuntimeService(IKernelService, "") → KernelServiceImpl
IKernelService.getRecentContactService() → IKernelRecentContactService（CppProxy）
   ├ getRecentContactListSync()             : CompleteRecentContactInfo
   ├ getRecentContactListSyncLimit(int)     : CompleteRecentContactInfo
   ├ getRecentContactInfos(cb)              : void，cb=IKernelRecentGetContactCallback
   │     onResult(int code, String msg, ArrayList<RecentContactInfo>)
   └ （9.2.55 上前两者 errCode=1 "msg service is nullptr"，只有回调那条可用）
IKernelService.getMsgService()       → IKernelMsgService
IKernelService.getBuddyService()     → IKernelBuddyService
IKernelService.getProfileService()   → IKernelProfileService
IKernelService.getAvatarService()    → Lcom/tencent/qqnt/kernel/api/h;   ← 混淆接口，只有两个方法
   ├ getAvatarPath(String uid, AvatarSize size)      : String
   └ getGroupAvatarPath(long groupUin, AvatarSize)   : String
IKernelService.getWrapperSession()   → IQQNTWrapperSession
IQQNTWrapperSession.getAvatarService() → IKernelAvatarService（★真正的原生头像服务）
   ├ getAvatarPath(String, AvatarSize) / getAvatarPathByUin(long, AvatarSize)
   ├ getAvatarPaths(ArrayList, AvatarSize) / getGroupAvatarPath(long, AvatarSize)
   ├ getConfGroupAvatarPath(long) / getGroupPortraitPath(long, int, AvatarSize)
   ├ forceDownloadAvatar(String, AvatarSize, IOperateCallback)
   ├ forceDownloadAvatarByUin(long, AvatarSize, IOperateCallback)
   ├ forceDownloadGroupAvatar(long, AvatarSize, IOperateCallback)
   └ addAvatarListener(IKernelAvatarListener) / removeAvatarListener(long)
com.tencent.qqnt.kernel.nativeinterface.AvatarSize   枚举只有 SMALL / BIG
```

**头像关键语义**：`getAvatarPath*` **只返回已落盘缓存**，从不触发下载；下载必须靠 `forceDownloadAvatar*`。
QQ 原生界面被我们接管后，QQ 自己不再渲染头像 → 缓存永远为空 → 必须自己触发下载或走 CDN。

### 桥接对外接口（`data/source/AppDataSources.kt`，15 个接口 / 105 函数）

适配器实现集中在 `QqBridge.kt` 末尾（约 `:22300` 之后），形如 `override fun loadContacts(): List<ContactItem>? = QqBridge.loadContacts()`。
宿主注册在 `UiHost`。UI 侧只认接口，接口默认实现返回 null/false，所以独立 App 形态不会崩。

### 数据库 / 配置文件

| 路径 | 说明 |
|---|---|
| `/data/adb/lspd/config/modules_config.db` | LSPosed 配置（设备侧）。表：`modules(module_pkg_name, apk_path)`、`modules_state(module_pkg_name, user_id, enabled, scope_request_blocked)`、`scope(module_pkg_name, app_pkg_name, user_id)`、`module_configs`、`app_configs`、`lspd_configs`。`modules` 行由 LSPosed 的 PMS hook 在安装时自动写；`apk_path` **每次重装都变** |
| 宿主共享偏好 `modernqq_host` | 见 `HostPaths.HOST_PREFS` |
| 模块 remote prefs `settings` | 模块自身设置 |

### 头像缓存（本项目新增）

```
/data/data/com.tencent.mobileqq/cache/modernqq_avatar/<md5(url)>.png
```
由 `QqBridge.avatarCdnPath():2307` 写入，URL 规则：
- 单聊 `https://q1.qlogo.cn/g?b=qq&nk=<uin>&s=640`
- 群 `https://p.qlogo.cn/gh/<groupCode>/<groupCode>/640`

## 关键架构决策及原因
详见 `DECISIONS.md`。摘要：

1. **在仓库根做干净 fork，`Material3TIM/` 只读保留** —— 避免改名污染上游，必要时能 diff。
2. **必须 `implementation("io.github.libxposed:service:102.0.0")`** —— 缺它就完全不加载（清单缺 `XposedProvider`）。
3. **头像走 `wrapperSession.getAvatarService()` + CDN 兜底** —— QQ 的 wrapper 没有 `getService()`，且内核只认已落盘缓存。
4. **`QqCompat` 分层回退（L1 公共接口 → L2 签名泛扫 → L3 null）** —— 按混淆名猜（`name=="a"`）在 QQ 上必然踩空。
5. **`HostPaths` 收口所有宿主路径/authorities 常量** —— 换 QQ 版本只改一个文件。
6. **不改协议层，不做自动化点按测试** —— 功能验收由用户点，用 logcat / 截图取证。

## 已知 bug、坑、失败尝试

### 00:26 聊天信息页名字过长自动滚动（跑马灯）

- 现象：聊天信息页头部名字超长时只被截断，不会滚动。
- 修法（两套 UI 同改）：
  - `ui/screen/chat/ChatInfoMaterial.kt` 的 `ChatInfoHeaderMaterial`：名字 `Text` 由
    `overflow = TextOverflow.Ellipsis` 改为 `overflow = TextOverflow.Clip` + `softWrap = false`，
    modifier 前面加 `Modifier.basicMarquee()`（`basicMarquee()` 只在内容溢出时才滚），
    再接原来的 `.clickable(onClick = onNameClick)`。
  - `ui/screen/chat/ChatInfoMiuix.kt` 的 `ChatInfoHeaderMiuix` 同样处理（原本是 19.sp / FontWeight(600)）。
  - 两个文件都补了 `import androidx.compose.foundation.basicMarquee`。
- 真机验收：用被改名成长数字串的群（群号 1136847965，列表里显示 `12345667646464646…`），
  进「聊天信息」连拍 3 帧，Material 与 Miuix 两套的名字都在左右移动（帧间数字位置不同）。
- 构建：`:app:compileDebugKotlin` BUILD SUCCESSFUL in 4s；`:app:assembleRelease` BUILD SUCCESSFUL in 55s。

### 00:18 发布 0.2.1

- 版本：`app/build.gradle.kts:84-85` `versionCode = 6` / `versionName = "0.2.1"`；`module.prop` `version=0.2.1` / `versionCode=6`。
- 构建：`./gradlew :app:assembleRelease --console=plain --rerun-tasks` BUILD SUCCESSFUL in 1m 24s。
  产物 4,315,181 B，sha256 `c5d28e8e1d28da7ea3203aa97e464f5ee8d59a138973d753a186c351e90df671`。
  签名 `CN=HaperWu, OU=ModernQQ, O=ModernQQ, L=Beijing, ST=Beijing, C=CN`，证书 SHA-256 `6eb546daf2edb839e8c9e5b5d539b944278a419598b629faab4904f31ff6c7c3`。
- 提交 `3ce5247`「0.2.1：…」→ tag `6-0.2.1` → push 成功（第一次 push 失败，重试后成功；`git ls-remote origin refs/heads/main` = `3ce5247`）。
- 两仓库 release 均有 `ModernQQ-v0.2.1.apk`，下载复算 sha256 与本地一致：
  - https://github.com/HaperWu/ModernQQ/releases/tag/6-0.2.1
  - https://github.com/Xposed-Modules-Repo/io.github.haperwu.modernqq/releases/tag/6-0.2.1
- 0.2.1 内容：@ 艾特标蓝可点跳资料页；QQ号/电话标蓝 + 复制/呼叫/加通讯录/找人·群；聊天信息页长按改对方头像（本机）并同步到消息·联系人列表与聊天顶栏；点头像全屏预览 + 长按存相册；「QQ频道」「我的关联QQ账号」不再显示「QQ用户(0)」；加号「创建群聊」改走 QQ 原生建群页。

### 17:10 发版 v0.7.0（versionCode 11）

- `app/build.gradle.kts`：`versionCode = 11` / `versionName = "0.7.0"`；`META-INF/xposed/module.prop`：`version=0.7.0` / `versionCode=11`（装机核对 `versionName=0.7.0`、`versionCode=11`）。
- APK：4,363,325 B，sha256 `252e53a6795ec81fffc67553018965c539d33518aa5d88a836a2246cc5b5bd11`。
- 提交 `e6e52ad`，tag `11-0.7.0`；两个仓库都已建 release 并上传 `ModernQQ-v0.7.0.apk`（`HaperWu/ModernQQ`、`Xposed-Modules-Repo/io.github.haperwu.modernqq`）。
- 本版内容：面板拖动排序（跟手 + 换位动画）、移除排序提示、面板「名片」（真实 Ark）、面板「红包」（宿主原生发红包页）、位置气泡点击打开 `QQMapActivity`、位置消息显示「📍 地点 / 地址」。

### 17:03 位置气泡点击 → 打开宿主原生地图（QQMapActivity）

- 需求：`点击位置卡片跳转到QQ原生地图`。
- `QPublicFragmentActivity` + `com.tencent.mobileqq.location.ui.LocationShareFragment` / `LocationPickFragment` 实测**必崩**：
  `java.lang.NullPointerException … at com.tencent.mobileqq.location.data.LocationRoom$b.hashCode`
  （两个 Fragment 都依赖实时共享会话 `LocationRoom`，无法展示一条静态位置消息）。
- 改为 `com.tencent.mobileqq.activity.QQMapActivity`：`QqBridge.openNativeLocationView(coords)` 传 `latitude/longitude/lat/lon/title`，
  真机 `openNativeLocationView: lat=22.519842 lng=113.412624` → `topResumedActivity=com.tencent.mobileqq/.activity.QQMapActivity`，
  地图定位到该坐标，FATAL 0。缺点：`QQMapActivity` 是选点页形态（标题「选择位置」+ 右上「发送」），不是纯展示页。
- 坐标传递：解析 `ELEMENT_TYPE_SHARE_LOCATION` 时把 `"lat,lng"` 用 `\u0000` 附在气泡文本尾部；
  `ChatDetailMaterial.kt` 的 `TextBubbleMaterial` 与 `ChatDetailMiuix.kt` 的 `TextBubbleMiuix` 只在显示时取分隔符前半段，
  并在有坐标时给气泡加 `Modifier.clickable` 调 `QqBridge.openNativeLocationView(coords)`。
- 探针全部删除：`locMsgProbe`、`probeAllLocationMessages()`、`probeElementTypeConstants()`、`QqUiHook.hookLocationProbe` 及其 `install()` / `hookActivityResume` 调用。
- 仍开放：我们发出的位置消息在**原生 QQ 里仍显示「[该消息类型暂不支持查看]」**（`ELEMENT_TYPE_SHARE_LOCATION = 28` 是猜的，`MsgElement` 里没有任何元素类型常量）；原生入口其实是「+ → 位置 → ActionSheet」。
### 16:25 移除加号面板的「长按快捷方式可拖动排序」提示

- `ChatAttachPanel.kt` 里四个面板实现（`ChatAttachPanelMaterial`、`ChatAttachPanelMiuix`、`ChatAttachPanelMiuixCardList`、`ChatAttachPanelMiuixGrid`）的提示行/提示卡整块删除，同时删掉私有 `AttachHintMaterial`（`git diff` 纯删除 123 行）。
- `hintVisible` / `onDismissHint` 两个参数仍留在函数签名上（调用方还在传），暂不影响编译；后续要清就把这两参数一起删。
- 真机：Material 面板只剩三排图标（无提示、无关闭按钮），Miuix 面板只剩 3 行胶囊 + `常用/更多` tab，FATAL 0。

### 16:12 加号面板拖动排序：跟手指 + 换位动画

- `AttachOrder.kt` 两处增强：
  - `attachReorder(..., onDragDelta: (Offset) -> Unit = {})`：每次 `onDrag` 先把累计位移回吐给面板（`dragDelta(accum)`），跨格触发 `move()` 后把 `accum` 清零并回吐 `Offset.Zero`；`onDragStart/End/Cancel` 也回吐 `Offset.Zero`。
  - 新增 `@Composable Modifier.attachPlacement(index, columns, cellWidthPx, cellHeightPx)`：记住每项**上一次**的下标，顺序变化时按 `dx = ((old % columns) - (index % columns)) * cellWidthPx`、`dy = ((old / columns) - (index / columns)) * cellHeightPx` 先 `snapTo` 到旧槽位，再用 `spring(StiffnessMediumLow, DampingRatioNoBouncy)` 动画回 `Offset.Zero`，通过 `offset { IntOffset(...) }` 输出 —— 视觉上就是整块滑动换位。
  - `attachReorder` 里的 `attachDrag` 调试日志已删。
- `ChatAttachPanel.kt`：新增 `var dragOffset by remember { mutableStateOf(Offset.Zero) }`，拖动项 modifier 链补 `.zIndex(2f)` + `.offset { IntOffset(dragOffset) }` + `.graphicsLayer { scale 1.06f }` + `.alpha(0.95f)`，非拖动项维持原样；两处网格（Material 4 列、Miuix 2 列）的 item 都加了 `.attachPlacement(index, columns, cellWidthPx, cellHeightPx)`。
- 缺少的 import：`androidx.compose.ui.draw.alpha`、`androidx.compose.ui.graphics.graphicsLayer`、`androidx.compose.ui.zIndex`（`ChatAttachPanel.kt`），`androidx.compose.animation.core.{Animatable,Spring,VectorConverter,spring}` + `androidx.compose.foundation.layout.offset`（`AttachOrder.kt`）。
- 真机：Material 面板长按 → 图标放大 1.06 + 跟手位移，松手后按 spring 滑到新槽位，顺序落盘；`assembleRelease` 约 1m；FATAL 0。
- 已知限制：Miuix 面板外层是玻璃弹层，**横向拖动会被弹层自身的滑动关闭手势抢走**（截图里整块面板跟着右移），纵向拖动正常；后续要么在 Miuix 里禁用该方向 dismiss，要么改成只在纵向判定。

### 16:05 「红包」：打开宿主原生发红包页

- 入口改成真实页面：`ChatAttachAction.RedPacket` → `HostPageSource.openNativeRedPacket(chat.id)` → `QqBridge.openNativeRedPacket(chatId)` → `com.tencent.mobileqq.qwallet.hb.send.impl.SendHbActivity`。
- 关键事实（从 `classes22.dex` 反汇编 `SendHbActivity` 读出来的）：宿主**不是**从 Intent 标量 extra 取参数，而是先把 `extra_info` 当 JSON 解析成 `Map`，再 `Map.get("recv_uin")` / `Map.get("recv_type")`，赋给 `mRecvUin` / `mRecvType`。所以正确写法是：
  `intent.putExtra("extra_info", "{\"recv_uin\":\"<uin>\",\"recv_type\":\"<1|2>\",\"hb_from_type\":\"0\"}")`（同时冗余放一份标量 extra 不影响）。
- `recv_type`：本实现按会话前缀判断——`tim_2_/tim_3_` 视为群（"2"），其它视为单聊（"1"）。群会话打开后是「拼手气 + 红包个数」属正常；单聊分支未在真机上验证。
- 真机：`openNativeRedPacket: chat=tim_2_961114239 uin=961114239 type=2` → `topResumedActivity=…qwallet.hb.send.impl.SendHbActivity`（「发红包」页：拼手气/普通/语音/口令），FATAL 0。
- 探测用的临时 hook（`hookHbProbe`，hook `ContextWrapper.startActivity` 打印红包 Intent 的 extras）已删除。
- 注意：原生 AIO 的加号面板在 QQ 9.2.55 里**没有「红包」项**（两页分别是 语音/视频/位置/文件/收藏/转账/屏幕分享/名片 与 礼物/一起听歌），所以无法「照抄原生入口」，参数是读 dex 得到的。

### 15:52 「分享屏幕」：先拉视频通话，接通后自动开共享

- 结论先行：**QQ 9.2.55 没有「聊天里直接共享屏幕」的入口**。dex 里屏幕共享只存在于通话与频道：
  `com.tencent.av.screenshare.ScreenShareCtrl`（混淆方法 `d(String)/e(Bitmap,RecordParam)/f/g/h/i/j/k/l(…)/m(SessionInfo)/n(long,AVActivity)/p(long)`）与 `com.tencent.mobileqq.guild.*screen*`；`ScreenShareManager` 不存在，`IScreenShareApi`/`IAIOScreenShareApi`/`IAVScreenShareApi` 三个 QRoute 名字都是空的。
- 所以 `ChatAttachAction.ScreenShare` 的实现是：`QqBridge.startScreenShare(chatId)`
  1. 若当前前台已经是 `com.tencent.av.ui.AVActivity`（在通话中）→ 直接 `shareOnAvActivity(activity, uin)`，不重新拨号；
  2. 否则记下 `pendingScreenShareUin` 并 `startCallInternal(chatId, video = true)` 发起视频通话；对端秒接时 `awaitAvActivity(2500L)` 立刻共享；
  3. 否则等 `ensureCallActivityTracker` 的 `onActivityResumed`：一旦 resume 的是 `com.tencent.av.ui.AVActivity` 且 `pendingScreenShareUin != null`，在新线程里 `shareOnAvActivity` 并清空 pending。
- `shareOnAvActivity` 反射调用 `ScreenShareCtrl.n(long, AVActivity)`：**第二个参数必须正好是 `com.tencent.av.ui.AVActivity`**，第一次我们传了刚 resume 的 `com.tencent.av.ui.AVLoadingDialogActivity`，直接
  `IllegalArgumentException: method …ScreenShareCtrl.n argument 2 has type com.tencent.av.ui.AVActivity, got com.tencent.av.ui.AVLoadingDialogActivity`
  —— 这就是为什么中间要 `awaitAvActivity()` 严格比类名、而不是 `startsWith("com.tencent.av.")`。
- 真机：点「分享屏幕」→ `startScreenShare: video call started, 等接通后自动共享 uin=961114239`，通话界面正常拉起，FATAL 0。
- **未验证部分（如实记）**：本机联系人不会接听，`AVActivity` 起不来，所以 `ScreenShareCtrl.n` 真正触发「开始共享屏幕」这一步没有在真机上跑到成功分支；等对端接通的自动共享逻辑只能算「按代码路径合理」。

### 15:35 「位置」能发了：宿主地图选点 → 回传经纬度 → ShareLocationElement

- 入口：`ChatAttachAction.Location` → `QqBridge.openNativeLocationPicker(chatId)`（原先只弹 `feature_coming_soon`）。
  - 先 `uiautomator`/日志探到 QQ 9.2.55 的地图选点页是 **`com.tencent.mobileqq.activity.QQMapActivity`**（`:map` 进程，标题「选择位置」，右上角「发送」）；`IAIOLocationShareApi` 只有 `getLocationShareStatus(a)` / `onClickLocationShare(Context, MsgRecord)`，是**查看**已有位置消息用的，不能发起。
  - 用 `startActivityForResult(intent, REQ_LOCATION_PICKER = 0x5A21)` 拉起，并把「当前要发给哪个会话」记在 `pendingLocationChatId`。
- 结果回传：`QqUiHook` 增加对 `Activity.onActivityResult` 的 hook → `QqBridge.handleLocationPickerResult(requestCode, resultCode, data)`。
  - QQMapActivity 回传的 extras（真机日志）：`latitude`、`longitude`、`summary`（地点名，无名点常是 `Unknown Address`）、`description`（详细地址）、`title`（「位置分享」）、`dianping_id`。
- 发送：`QqBridge.sendLocationMessage(chatId, lat, lng, address, name)` 用 `MsgElement.setShareLocationElement(ShareLocationElement)` + `ELEMENT_TYPE_SHARE_LOCATION = 28` 走 `sendElements`。
  - **`ShareLocationElement` 的真实形状**：构造 `(String, String)`，`getText/getExt` + `setText/setExt`；**第一个构造参数是气泡显示文本，第二个是 ext JSON**（一开始按 `(ext, text)` 传，气泡里直接显示了一坨 JSON，交换后正常）。
  - ext 目前写 `{lat,lng,latitude,longitude,address,name,poi,zoom}`；真机本 App 能正常回读，与其它客户端逐字段兼容性还没验证。
  - `summary` 为空或等于 `Unknown Address` 时改用 `description`，所以无名点也能显示「广东省中山市东区街道齐乐路2号」而不是 `Unknown Address`。
- 解析侧顺带改造：`ELEMENT_TYPE_SHARE_LOCATION` 分支除了 `getText`，还会解析 `getExt` 里的 `name`/`address`，拼成两行并加 `📍 ` 前缀，气泡里读起来像位置消息。
- 真机：`openNativeLocationPicker: chat=tim_2_961114239 peerUin=961114239 via=SplashActivity` →（地图选点 → 发送）→ `handleLocationPickerResult: keys=summary,description,latitude,title,longitude,dianping_id` → `sendElements(tim_2_961114239) result=0`，会话里出现 `📍 广东省中山市东区街道齐乐路2号`，FATAL 0。

### 15:05 加号面板：长按拖动排序（两套 UI） + 「名片」真正能发

- **长按拖动排序**：新增 `ui/screen/chat/AttachOrder.kt`
  - `AttachOrder.load/save`：顺序按枚举名存 SharedPreferences `modernqq_attach_order`，读到未知项忽略、新版本新增的动作自动补到末尾。
  - `rememberAttachOrder()` → `Pair<List<ChatAttachAction>, (Int, Int) -> Unit>`，移动即落盘。
  - `Modifier.attachReorder(index, columns, total, cellWidthPx, cellHeightPx, onDraggingChange, onMove)`（**必须 `@Composable`**，内部用了 `rememberUpdatedState`）：`detectDragGesturesAfterLongPress`，把拖动位移换算成「跨了几格」（水平 ÷ 单格宽、竖直 ÷ 单格高），落到目标下标就调用 move 并清零位移。
  - Material：`ChatAttachPanelMaterial` 改成 `attachOrder.chunked(4)`，外层 `BoxWithConstraints` 用 `cellWidthPx = (constraints.maxWidth - 14.dp*3)/4`、`cellHeightPx = MaterialAttachCellHeight(96.dp)`；拖动中的项 `alpha(0.55f)`。
  - Miuix：`ChatAttachPanelMiuix` 的 `pages` 改成 `attachOrder.chunked(MiuixAttachPageSize=6)`，同样 `BoxWithConstraints`（`columns = 2`、`MiuixAttachCellHeight = 64.dp`）。
  - 两个必踩坑：① `BoxWithConstraints` 的内容是 **BoxScope，不会纵向堆叠**——三排会互相重叠、只看到最后一排，必须在里面再包一层 `Column`；② 网格项必须 `key(action) { … }`（`androidx.compose.runtime.key`），否则列表重排后节点按位置复用，拖动手势在中途被重建，`idx` 一直停在原值、`target` 在 0/1 之间反复跳而不落地。
- **名片**（`User said (m09065): "修复发送名片功能"`）：
  - `AppDataSources` 的聊天接口新增 `fun sendContactCard(chatId, contactUid, name): Boolean = false`；`QqBridge.sendContactCard` 构造 QQ 名片 Ark（`app=com.tencent.structmsg`、`view=news`，`meta.news.jumpUrl = mqqapi://card/show_pslcard?...&uin=<uin>&card_type=person&source=sharecard`），`ELEMENT_TYPE_ARK = 10`，走和文本相同的 `sendElements`。
  - **ArkElement 在 9.2.55 上是不可变对象**：`methods` 只有 `getBytesData/getLinkInfo/getSubElementType`，构造函数只有 `(String bytesData, LinkInfo, Integer)` —— 没有 `setBytesData(byte[])`（会 `NoSuchMethodException`），必须用这个三参构造，`LinkInfo` 传 null、subElementType 传 0。
  - UI：新增 `ui/screen/chat/ContactCardPicker.kt`（Material `AlertDialog` / Miuix `GlassDialog`），按首字母分组显示（`groupBy { letterLabel(contact.letter) }.toSortedMap()`，非 A-Z 归 `#`），每行 `ChatAvatar(name, seed, 36.dp, rememberContactAvatarPath(id, avatarPath))` + 名字，和联系人列表样式一致。
  - 坑：不要在弹层里「先显示 loading 再异步填数据」——Miuix `GlassDialog` 的内容不会随外部 state 刷新，会一直停在「正在读取好友…」。改成**先把好友读出来再 `visible = true`**（`openContactCardPicker()`）。
  - 真机：`sendContactCard: chat=tim_2_961114239 uid=… uin=2909828061` → `sendElements(...) result=0`，会话里出现蓝色「推荐联系人」卡片（title=好友名、desc=`[推荐联系人]<名字>`），FATAL 0。

### 14:05 附件面板：移除「收藏 / 腾讯文档 / 收钱」，新增「转账」

- `ChatAttachPanel.kt` 现在 10 项、三排：`相册 / 拍照 / 语音通话 / 视频通话`、`文件 / 分享屏幕 / 红包 / 转账`、`位置 / 名片`。
  删掉的三项原本都只落到 `Toast(feature_coming_soon)`，**没有功能回退**。
- `strings.xml`：删 `attach_panel_favorites` / `attach_panel_tencent_docs`，`attach_panel_receive_money` 改名 `attach_panel_transfer`「转账」。
- 转账链路：`ChatDetailScreen.onAttachAction` → `AppDataSources.hostPageSource.openNativeTransfer(chat.id)` → `QqBridge.openNativeTransfer(chatId)`。
  - `uid = chatId.substringAfterLast("u_")`，uin 先查新增的 `chatPeerUins[chatId]`（`mapRecentContact` 里 `if (peerUin > 0L) chatPeerUins[chatId] = peerUin` 填充），再回落 `uinForUid(uid)` —— 后者对 `uid=nG02j6ZjCZtlOdY-PlKJGQ` 返回 0，必须靠前者。
  - 宿主接口：`com.tencent.mobileqq.qwallet.transaction.IToPayManager`，实测只有 `sendTopay(AppActivity, ArrayList, QQCustomDialog)` 与 `topay(AppActivity, ArrayList)` 可用。
  - **两条接口在 QQ 9.2.55 上都是「调用成功、无任何 UI」**（`ArrayList<String>` 与 `ArrayList<Long>` 都试过，`topResumedActivity` 始终停在 `SplashActivity`）。所以当前实现是：先尝试 `sendTopay`，然后**落到 `openNativeWallet()`**（实测能打开 `QPublicFragmentActivity` 原生钱包页，用户可在里面发起转账）。
  - 踩坑：`return runCatching { … }.getOrElse { … }` 会让后面的 `return openNativeWallet()` 变成不可达代码，改成 `runCatching { … }.onFailure { … }` 之后钱包兜底才真正执行。
- 真机：面板「更多」页 = 红包 / 名片 / 位置 / 转账；点「转账」→ `openNativeTransfer: sendTopay … attempted` → `openNativeWallet: launched via=SplashActivity` → `topResumedActivity=…QPublicFragmentActivity`（QQ 钱包页），FATAL 0；`assembleRelease` 1m 7s。

### 13:33 发版 v0.6.0（versionCode 10）

- `app/build.gradle.kts`：`versionCode = 10` / `versionName = "0.6.0"`；`META-INF/xposed/module.prop`：`version=0.6.0` / `versionCode=10`（APK 内已核对）。
- 产物 4,351,389 B，sha256 `9490a588ef0c15b81c856f8bda743511753eee4eb3f303af63b4572ea019853f`。
- 本版包含三个修复：用户资料页分组写入（内核真实 categoryId）、消息列表频道标题蓝色井号、通话记录气泡点击回拨。
- 装机复验：`versionName=0.6.0`，冷启动 FATAL 0。

### 13:28 通话记录气泡支持「点击回拨」

- 需求（`User said (m08550): "点击通话记录可以回拨"`）；QQ 原生气泡本来就写着「已取消，点击重拨」，我们之前只画了文字没有点击。
- 做法：新增 `ui/screen/chat/CallRedial.kt` 的 `val LocalCallRedial = staticCompositionLocalOf<((Boolean) -> Unit)?> { null }`（true=语音、false=视频），避免给 `ChatDetailMaterial/Miuix → ChatBubble* → CallBubble*` 层层加参数。
- `ChatDetailScreen.kt` 的 `CompositionLocalProvider` 里加 `LocalCallRedial provides startTimCall`（复用顶部那套：`AppDataSources.callSource.startVoiceCall/startVideoCall(chat.id)`，失败 Toast `chat_call_failed`，独立形态 `chat_call_host_only`）。
- `CallBubbleMaterial`（`ChatDetailMaterial.kt:1853`）在 `Surface` 上加 `Modifier.clickable { redial.invoke(!message.callVideo) }`；`CallBubbleMiuix`（`ChatDetailMiuix.kt`）在 `Row` 的 modifier 链上加同样点击。`redial == null`（独立 App）时不可点。
- 真机：点「已取消，点击重拨」→ 拉起 `com.tencent.av.ui.AVActivity` 通话界面，挂断后聊天页新增一条通话记录（「对方已拒绝」），FATAL 0；`:app:assembleRelease` 1m 3s。

### 13:22 消息列表：频道会话标题后面加蓝色「#」

- 需求（`User said (m08489): "频道的右边加上蓝色井号以区分"`）。
- 做法：`data/model/Chat.kt` 的 `ChatItem` 新增 `val isGuild: Boolean = false`；`QqBridge.mapRecentContact` 里 `isGuild = isGuild`（原来 `isGuild` 是局部变量，现在一并带进模型）。
- 注意：不能再用 `chat.avatarIcon == "guild"` 判断——频道现在有真实头像，`avatarIcon` 会被置为 null。
- UI：`ChatMaterial.kt` / `ChatMiuix.kt` 的标题改成 `Row { Text(name) + if (chat.isGuild) Text("#", color = primary) }`，两套风格都验证过显示蓝色井号。

### 13:16 分组写入验证完成：真实分组可用，虚拟「特别关心」写不进

用临时分组做了完整验证（建组 → 搬人 → 核对 → 删组），结论已修正：

- 建组：`BuddyService.addCategoryV2(String name, byte[], IModifyCategoryCallback)` 可用，回调 `onResult(0, "success", byte[], name, newId)`。
- 搬人：**必须用内核真实 `categoryId`** —— `BuddyService.setBuddyCategory(uid, categoryId, IOperateCallback)`。
  之前失败是因为传了 `9999`（虚拟「特别关心」），内核回 `code=0 success` 但不搬人；
  改成「按分组名在 `buddyCategories` 里查 `getCategoryId()`」后：
  - HaHa → `M3测试分组`(id=1)：`我的好友 3 人 → 2 人`、`M3测试分组 1 人`；
  - HaHa → 我的好友(id=0)：`我的好友` 回到 3 人，`M3测试分组` 归 0。
  分组页、资料页「分组」行、原生 QQ 联系人页三处一致。
- 删组：`BuddyService.delCategory(int id, IOperateCallback)` 可用（回调同样是 `IOperateCallback`，不是 `IModifyCategoryCallback`）。
  本机建出的 3 个临时 `M3测试分组` 已全部删除，好友也移回「我的好友」，账号状态恢复原样。
- 旧版 `FriendListHandler` 通道在 NT 版彻底不可用：`getFriendGroupList(true|true,true)` 都返回 `null`，`moveFriendToGroup` 无从调用 —— 该分支保留仅作兜底，实际永远落到内核路径。
- 因此 UI 侧做了两处收口：`groups.filterNot { it.id == "9999" }`（选择器不提供「特别关心」，避免选了没反应）；`loadFriendGroups()` 每次强制重读内核分组缓存，新建分组立刻可见。
- 构建：`:app:assembleRelease` 1m 10s，FATAL 0。

### 12:52 发版 v0.5.0（versionCode 9）

- `app/build.gradle.kts` → `versionCode = 9` / `versionName = "0.5.0"`；`META-INF/xposed/module.prop` → `version=0.5.0` / `versionCode=9`（APK 内已核对）。
- 产物 4,351,165 B，sha256 `4baa43f25074a721c01e1e800951da49899274fbb3456e768028032b176e472b`。
- 装机复验：`versionName=0.5.0`，冷启动 FATAL 0。
- 本版内容：分组页点击展开 + 成员真实头像 + 进资料页；用户资料页备注合并成一个可点框、分组行可点选分组（写入见 12:47 的说明）；
  号码/QQ 号面板在 Miuix 下走玻璃对话框；「找人/群」跳原生搜索页并预填号码；服务页点格子不再先弹 Toast；频道/关联账号显示真实头像；「我的频道」列表页。

### 12:47 用户资料页：备注合成一框可直接改；「分组」行可点选分组（写回宿主仍不生效）

- 需求：`User said (m08170): "用户资料页内无法修改分组"` + `"修改备注合为一个框"`。
- **备注合一**：删掉独立的「设置/修改备注」条目（`item(key = "remark_action")`），改成点「备注」信息行直接弹编辑框；
  `ContactInfoRowMaterial(icon, label, value, onClick)` / Miuix `ContactInfoCardMiuix(..., canEditRemark, onEditRemark, canEditGroup, onEditGroup)`。
  真机：详情页只剩一行「备注」，点它弹「设置备注 / 请输入备注 / 取消·确认」。
- **分组选择器**：新增 `ui/screen/contacts/ContactGroupPicker.kt`，Material 用 `AlertDialog` + `RadioButton` 列表，Miuix 用 `GlassDialog`，
  当前分组带 ✓；点「分组」行即打开，选中后调 `HostPageSource.setFriendGroup(uid, groupName)`。
- 桥接侧新增：`QqBridge.setFriendGroup(uid, groupName)`：
  1) 先试旧版 `FriendListHandler.moveFriendToGroup(String uin, byte from, byte to)`（搭配 `getFriendGroupList` 拿 name→byte id）；
  2) 失败回落内核 `BuddyService.setBuddyCategory(String uid, int categoryId, IOperateCallback)`（`java.lang.reflect.Proxy` 造回调，`onResult` 打 code/msg）。
- **实测结论（重要）**：QQ 9.2.55 上这条路走不通——
  - 内核 `setBuddyCategory` 回 `code=0 msg=success`，但**我们界面和原生 QQ 联系人页都不变**（`特别关心 0/0`、`我的好友 3/3`）；
  - 旧版 `FriendListHandler.getFriendGroupList(true)` 在 NT 版直接返回 **null**（`legacyGroups 1arg -> null / 2arg -> null`），拿不到 byte 分组 id，
    所以 `moveFriendToGroup` 也调不到（日志 `moveFriendToGroup: target group '特别关心' not in legacy groups {}`）。
  - 补充：本机只有「特别关心（内核 id 9999）」和「我的好友（id 0）」两个分组，9999 是虚拟的「星标」分组，不排除真实分组能生效，但当前无第二个真实分组可验证。
- 现状：UI 与调用链都通了，点选分组会走宿主写入并弹「已移动到该分组 / 移动分组失败」；**能否真正搬人待找到 NT 版可用通道后再验证**。
- 构建：`:app:assembleRelease` 1m 9s，FATAL 0。

### 12:22 号码/QQ 号操作面板在 Miuix 下走玻璃对话框；「找人/群」跳原生搜索并预填

- 需求：`User said (m07878): "QQ号或电话号码标蓝弹出的ui不像miuix"`、`User said (m07878): "找人/群应跳转到原生找人/找群页并预填"`。
- `ui/screen/chat/NumberActionSheet.kt`：按 `LocalUiMode` 分支——
  - Material 保持原来的自绘 `Dialog`（未改动）；
  - Miuix 改用 `GlassDialog(show = true, backdrop = LocalPageBackdrop.current, title = number)` + 四个 `GlassDialogButton`，
    与分组弹层、`ScaleDialog` 同一套 HyperOS 玻璃写法。
- 「找人/群」不再 push 我们自己的 `Route.GlobalSearch`，改调 `hostPageSource.openNativeAddContact(number)`：
  - `AppDataSources.HostPageSource.openNativeAddContact(keyword: String = "")`（签名加 keyword）；
  - `QqBridge.openNativeAddContact(keyword)`：有关键词时先走 `openNativeSearchWithKeyword()` 起
    `com.tencent.mobileqq.search.activity.UniteSearchActivity`（反射静态 Intent 构造器，拿不到就 `keyword`/`key_word`/`extra_key_word` 等 extras 兜底），
    并把关键词暂存到 `pendingSearchKeyword`；失败才回落原来的 `AddContactsActivity`；
  - 预填实现：`QqUiHook.hookSearchPrefill()` 在 `UniteSearchActivity.onResume` 后 300/900/1600ms 三次调用
    `QqBridge.applyPendingSearchKeyword(activity)` → 遍历 decorView 里所有可见 `EditText`（QQ 是 `QuickPinyinEditText`）`setText` + 选中末尾 +
    派发一次 `KEYCODE_ENTER` 触发搜索；3 次后 `clearPendingSearchKeyword()`。
- 实测（真机 1080×2376，QQ 9.2.55）：点号码 → Miuix 玻璃对话框（标题号码 + 复制/呼叫/添加到手机通讯录/找人/群）；
  点「找人/群」→ `openNativeSearch: keyword=18888888888 via=extras` → 搜索页搜索框已填「18888888888」且结果列表已加载（用户/群聊分段）。
- 无效尝试（记录免得再试）：`AddContactsActivity` 试过 `key_word` / `extra_key_word` / `extra_search_keyword` / `search_keyword` / `keyword` /
  `extra_keyword` / `search_key` / `search_word` / `extra_word` 九个 extras 全部不预填；`UniteSearchActivity` 的静态方法里没有「返回 Intent」或「收 Intent」的构造器
  （`searchDiag` 打印为 0），只能起 Activity 后由我们填输入框。
- 构建：`:app:assembleRelease` 1m 9s，FATAL 0。

### 11:40 分组页改成「点击展开 + 点成员进资料页」

- 需求：`User said (m07739): "分组样式应是点击后展开 点击人物跳转到人物资料"`、`User said (m07817): "没有显示头像"`。
- 数据：`TagGroup` 新增 `memberIds: List<String> = emptyList()`（与 `memberNames` 一一对应，值形如 `tim_friend_<uid>`）；
  `QqBridge.loadFriendGroups()` 用同一个 `uids` 列表同时产出名字与 id（之前只给名字，点击无法路由）。
- UI（Material `TagsMaterial.kt` / Miuix `TagsMiuix.kt`）：
  - 分组卡从「名称 + 成员 chip」改为折叠行：名称 / N 人 / 展开箭头（`ExpandLess`/`ExpandMore`），点整行或整卡切换展开态；
  - 展开后一人一行：真实头像（`rememberContactAvatarPath(id, avatarOf(id))`）+ 名字 + `ChevronRight`，点行 `navigator.push(Route.ContactDetail(contactId = id))`；
  - `TagsScreen` 里用 `expandedIds: Set<String>` 记录展开，`LaunchedEffect` 里同时取分组与联系人（`contactsById`），把 `avatarOf = { contactsById[it]?.avatarPath }` 传下去。
- 坑：排查「点了不展开」时先怀疑点击没命中——临时日志证明 `onToggle` 有触发、`memberIds` 也有值，实际是 `input tap` 的 y 坐标落在卡片空白处；
  `TagsMiuix.kt` 里还踩了 `androidx.compose.material3.Icon` 与 `top.yukonga.miuix.kmp.basic.Icon` 同名重载歧义（把 Material 的那个 `import ... as MaterialIcon` 消歧）。
- 真机：分组页初始折叠；点「我的好友」展开 3 个成员且头像为真实头像（埃菲尔铁塔 / 67 小丑 / 夜景头像）；点成员进「用户资料」页；再点标题收起。FATAL 0，构建 55s。

### 11:26 发布 0.4.0（versionCode 8）

- 版本：`app/build.gradle.kts` `versionCode = 8` / `versionName = "0.4.0"`；`META-INF/xposed/module.prop` 同步 `0.4.0` / `8`（APK 内已核对）。
- 产物：4,336,561 B，sha256 `41be666885505b478051ba3aefa00ea7163100bf44d22515af4769b30ea1ffef`；提交 `1cfb9ef`，tag `8-0.4.0`。
- 发布：`HaperWu/ModernQQ` 与 `Xposed-Modules-Repo/io.github.haperwu.modernqq` 均上传 `ModernQQ-v0.4.0.apk`（notes 见 tag 页面）。
- 装机复验：`adb install -r` + LSPosed 路径更新 + 冷启动，桌面图标为 0.4.0，`FATAL EXCEPTION` 计数 0。
- 发版坑复习：`git push origin main --tags` 若 tag 已存在会整条报错，但 main 可能已经推上去了；先 `git ls-remote --tags origin | grep <tag>` 确认再决定是否重推。

### 11:22 「标签」改成 QQ 原生「分组」；弹层在 Miuix 下走玻璃对话框

- 需求（`User said (m07473): "把标签改成qq的分组"`、`User said (m07620): "弹出菜单ui样式应为miuix"`）：
  之前做的是**本地标签**（自建/改名/加人，存在 `modernqq_contact_tags`），用户要的是 QQ 自己的分组。
- 数据源（真机探测确认）：`BuddyService.getBuddyListFromCache("", BuddyListReqType.KNOMAL)` 返回的就是分组，
  元素 `com.tencent.qqnt.kernel.nativeinterface.BuddyListCategory`，可用 getter：
  `getCategoryId():int`、`getCategroyName():String`（内核拼写就是 `Categroy`）、`getBuddyUids():ArrayList<String>`、
  `getCategroyMbCount():int`、`getCategorySortId():int`、`getOnlineCount():int`。本机两组：`特别关心`(id=9999, 0 人)、`我的好友`(id=0, 3 人)。
  `FriendsManager` / `IFriendDataService` 上 group/category 方法数为 0，旧 `EntityManager` 路也已不存在，只有这条能读。
- 桥接：`QqBridge.refreshBuddyCategories(service)` 一次读入 → `buddyCategories` + `categoryNamesByUid`；
  `loadContacts()` 里调用；`loadContactDetail()` 的 `tags = groupNamesForUid(uid)`；
  新增 `loadFriendGroups(): List<TagGroup>?`（成员名 remark 优先、其次 nick）并挂到 `HostPageSource.loadFriendGroups()`。
- UI：`TagsScreen` 重写为「分组」页（只读）——`Dispatchers.IO` 取 `hostPageSource.loadFriendGroups()`，宿主不可用回落示例数据；
  点分组弹出成员列表；删掉新建/重命名/删除/成员勾选；`TagsMaterial/TagsMiuix` 去掉 `onNew` 与「新建标签」卡片；
  `strings.xml` 把 `contacts_tags` / `contact_tags` / `tags_title` 全部改「分组」，`tags_empty`→「暂无分组」、`tags_members_empty`→「该分组暂无好友」；
  删除 `ContactTagEditor.kt`、`ContactTags.kt`，两套详情页去掉 `tagNames`/`onEditTags` 与重复的「分组」chip 卡（资料行本来就显示分组）。
- 弹层样式：分组详情在 Material 用 `AlertDialog`，Miuix 用 miuix-glass `GlassDialog`（`backdrop = LocalPageBackdrop.current`，
  常驻组合 + `show` 控制显隐，按钮用 `GlassDialogButton`），与项目里 `ScaleDialog` 同一套写法。
- 真机：分组页「特别关心 0 人 / 我的好友 3 人」+ 成员 chip；点开是 HyperOS 玻璃对话框（标题 + 「3 人」+ 成员名 + 完成）；
  联系人页第 3 个快捷入口文字为「分组」；详情页只剩资料行「分组 我的好友」。FATAL 0，构建 56s。

### 11:02 修复：服务页点任意服务都会弹 Toast

- 根因：`ServicesMaterial.kt` / `ServicesMiuix.kt` 里各有一个包装函数
  ```kotlin
  val showComingSoon: (ServiceEntry) -> Unit = { entry ->
      Toast.makeText(context, comingSoon, Toast.LENGTH_SHORT).show()   // 先弹「该功能将在后续版本实现」
      onOpenService(entry)                                            // 再真正打开
  }
  ```
  分组网格传的是 `onClick = showComingSoon`，所以页面上**所有格子**点下去都会先闪一个 toast，
  即使原生页能正常打开（之前只看了 `topResumedActivity`，没注意 toast，漏掉了）。
- 修法：删掉两个文件里的 `showComingSoon` 包装（连同 `context` / `comingSoon` 变量），分组网格直接 `onClick = onOpenService`。
- 顺带把打开失败的兜底文案从 `feature_coming_soon`（「该功能将在后续版本实现」）换成新字符串
  `services_open_failed`「无法打开该服务」，只在宿主真的拉不起来时才出现。
- 真机：Material 点「腾讯文档」→ `openNativeService: icon=doc url=https://docs.qq.com/`，`topResumedActivity=…QQBrowserActivity`，无 toast；
  Miuix 点「QQ 钱包」→ `openNativeWallet: launched via=SplashActivity`，`topResumedActivity=…QPublicFragmentActivity`，无 toast。FATAL 0。
- 构建：`:app:assembleRelease` BUILD SUCCESSFUL in 1m 0s。

### 10:57 用户资料页的「标签」改成可编辑（本地标签，与标签页互通）

- 现象：`ContactDetailMaterial/Miuix` 里标签 chip 的 `onClick = showComingSoon`，且 `QqBridge` 构造 `ContactDetail` 时写死 `tags = emptyList()`，
  所以资料页永远「未设置」且点不动。
- 实现：
  - 新增 `ui/screen/contacts/ContactTagEditor.kt` 的 `TagEditorDialog(contactKey, contactName, tags, onDismiss)`：
    列出全部本地标签 + `Checkbox`，勾选即 `ContactTags.setMembers(...)`；底部「新建标签」→ 输入名 → `ContactTags.create()` 并自动把当前联系人加进去；「完成」关闭。
  - `ContactDetailScreen` 里 `ContactTags.ensureLoaded(context)` + `collectAsState()`，按 `pageDetail.contact.id` 过滤出本联系人的标签名
    （成员 key 与标签页一致，都是 `ContactItem.id`），传 `tagNames = myTagNames`、`onEditTags = { showTagEditor = true }` 给两套 UI。
  - 两套 UI 新增参数 `tagNames: List<String> = emptyList()` / `onEditTags: () -> Unit = {}`；
    Material 把标签卡 `TonalCard` 加 `clickable { onEditTags() }`，Miuix 的 `ContactTagsCardMiuix` 的 `Card` 同样加 `clickable`，这样**没有标签时也能点开编辑器**。
- 真机验证：HaHa 资料页显示 `college` chip → 点开对话框取消勾选 → 卡片变「未设置」→ 标签页里 `college` 从 2 人变 1 人；
  再从资料页「新建标签」输入 `classmate` → 保存 → 资料页出现 `classmate` chip，标签页显示 `classmate 1 人（HaHa）`。FATAL 0。
- 构建：`:app:assembleRelease` BUILD SUCCESSFUL in 1m 0s。
- 已知小瑕疵：编辑标签的对话框用的是 Material `AlertDialog`，Miuix 风格下外观偏 Material（功能一致）。

### 10:48 「频道」换成宿主真实头像；「我的关联QQ账号」按已绑定子账号取头像

- 频道头像链路（已生效）：`IGPSService.getGuildAvatarUrl(guildId, 100)` → `https://groupprohead.gtimg.cn/<guildId>/100?t=…`
  → `QqBridge.guildAvatarFile(guildId, blocking)` 下载到 `cacheDir/m3tim_richmedia/guild_<guildId>.<ext>` 并记在 `guildAvatarPaths`。
  - 消息列表行：`mapRecentContact` 里 `isGuild` 分支走 `blocking = false`（先返回 null，后台下载完成后 `refreshChatsSoon()` 回填）。
  - 「我的频道」页：`loadJoinedGuilds()` 里 `blocking = true` 同步下载后填进 `GuildItem.avatarUrl`；
    `MyGuildsScreen` 的 `LaunchedEffect` 用 `withContext(Dispatchers.IO)` 包住，避免主线程 IO。
  - 真机：日志 `guild avatar cached: 580418224080898225 -> 10772B`；消息列表「腾讯QQ频道」与「我的频道」页都显示企鹅头像，FATAL 0。
- 「我的关联QQ账号」：`QqBridge.associatedAccountAvatarPath()` 用 `ISubAccountApi.getAllSubAccountInfo()` 取第一个子账号的 uin
  （反射试 `getSubUin` / `getUin` / `getSubuin`，再退回遍历字段里的 Number），命中就 `kernelAvatarPathByUin(uin)`。
  - 本机实测 `getAllSubAccountInfo()` 返回 **0 条**（这个号没绑关联账号，QQ 自己那一行也是图标），所以列表仍显示链接图标；
    绑了账号后会自动换成真实头像。
- `avatarIcon` 兜底逻辑改为 `avatarPath != null -> null`，有真图就不再用内置图标。
- 临时诊断 `diagnoseAvatarApis2()` / `diagnoseAvatarPayload()`（`avatarDiag` 日志）已删除。
- 构建：`:app:assembleRelease` BUILD SUCCESSFUL in 1m 8s；`logcat | grep -c "FATAL EXCEPTION"` = 0。

### 10:27 「新的朋友」补完：添加好友走宿主原生页 + 点申请看资料

- 现状核查：列表本身早就接的是宿主真实数据（`QqBridge.loadFriendRequests()`：注册 BuddyListener →
  `getBuddyReq` → 等 `onBuddyReqChange` → `cachedBuddyReqs`，再并入「过滤通知」`OidbSvc.0xd69`）。
  本机实测日志 `normal=0 filtered=0 total=0 gotCallback=true reqCode=0 reqMsg=success listener=true ms=1211`
  —— 回调成功、列表为空，说明这个号确实没有待处理申请，页面显示「暂无新的朋友」是正确结果。
- 真正的缺口是两处交互：
  1. 「添加好友」卡片原来是 `showComingSoon`（Toast「该功能将在后续版本实现」）→ 改成
     `AppDataSources.hostPageSource?.openNativeAddContact()`，失败才 `navigator.push(Route.AddFriend)`。
     两套 UI 各加 `onAddFriend: () -> Unit` 参数（`NewFriendsMaterial` / `NewFriendsMiuix`）。
  2. 申请行原来点了没反应 → 加 `onClickRequest`：push `Route.ContactDetail(contactId = "", uid = request.uid, uin = request.uin)`。
     Material 的 `NewFriendIncomingItemMaterial` / `NewFriendOutgoingItemMaterial` 加 `onClick` 并传给 `SegmentedListItem(onClick=…)`；
     Miuix 的 `NewFriendIncomingRowMiuix` 加 `onClick` + `Modifier.clickable`。
- 真机：新的朋友 → 点「添加好友」→ 原生找人/找群页
  （`topResumedActivity=.activity.contact.addcontact.AddContactsActivity`，日志 `openNativeAddContact: launched via=SplashActivity`），返回后页面正常，FATAL 0。
- 构建：`:app:assembleRelease` BUILD SUCCESSFUL in 58s。
- 未验证：接受/拒绝（`approveFriendRequest` 走旧版 structmsg 通道）需要真实待处理申请才能跑，当前账号没有申请。

### 10:22 联系人「频道」改成「我加入的频道」列表页

- 需求纠正（`User said (m06932): "联系人的频道功能是查看我加入的频道"`）：原来点「频道」是切到 QQ 主框架的频道 tab（推荐流），不是自己加入的频道。
- 数据源（反射探测得到，`guildListDiag`）：`com.tencent.mobileqq.guild.util.bf.f()` → `IGPSService`
  （实现类 `com.tencent.mobileqq.qqguildsdk.api.impl.GPSServiceImpl`）有
  `getGuildList(): List`、`getSortedGuildList()`、`getTopGuildList()`、`getGroupGuildList()`。
  取 `getGuildList()`，元素是 `com.tencent.mobileqq.qqguildsdk.data.GProGuildInfo`：
  `getGuildID(): String`、`getGuildName(): String`；成员数取 `getMemberNum()`，取不到再进
  `getGuild` / `getInnerGuildInfo` 嵌套对象里取。
- 坑：`getMemberMaxNum()` 是**人数上限**（5000000 / 150000），不是当前成员数，误用会显示「5000000 位成员」。
- 代码：`QqBridge.loadJoinedGuilds()` 返回 `List<GuildItem>`（`data/model/Content.kt` 新增
  `GuildItem(id, name, memberCount, avatarUrl)`）；`HostPageSource.loadJoinedGuilds()`；
  新页面 `ui/screen/contacts/MyGuildsScreen.kt`（Material `ExpressiveScaffold` + `TonalCard`，
  Miuix `HyperTopAppBar` + `groupedCardItems`），空态/加载态文案 `guild_*`；点击行 → `openNativeGuild(guild.id)`。
- `ContactsPager.onOpenGuild` 改为：先 `loadJoinedGuilds()`，有数据 push `Route.MyGuilds`；
  拿不到才回落「切原生 UI + `gotoGuildTab`」老行为。
- 真机：联系人 → 频道 → 「我的频道」列出 **腾讯QQ频道 / 2354 位成员**（与原生页一致）；点进去是原生频道页
  （`TopResumedActivity=.guild.base.QPublicFragmentActivityForMainWebActivity`），FATAL 0。
- 构建：`:app:assembleRelease` BUILD SUCCESSFUL in 1m6s。

### 10:05 标签功能做成可用的本地功能（新建 / 加成员 / 重命名 / 删除）

- 先说调研结论：**QQ 9.2.55 原生联系人页没有「标签」**——原生分段只有
  `分组 / 好友 / 群聊 / 频道 / 机器人 / 设备`。内核 `IBuddyService` 也只暴露
  `addCategoryV2(String, byte[], IModifyCategoryCallback)`、`delCategory(int, IOperateCallback)`、
  `setBuddyCategory(String, int, IOperateCallback)` 这些写接口，没有可读的标签列表；
  `FriendsManager`（52 个方法）、`IFriendDataService`（3 个方法）里也没有 tag/category 读取口子。
  所以标签做成本地功能，成员仍用宿主真实联系人。
- 新增 `app/src/main/java/io/github/haperwu/modernqq/data/repository/ContactTags.kt`：
  prefs `modernqq_contact_tags`，一行一个标签 `id \t name \t id1,id2`（名字里可能有空格，所以用 tab 分隔）；
  `flow: StateFlow<List<Tag>>` + `ensureLoaded/create/rename/delete/setMembers`。
- `TagsScreen.kt` 变成状态宿主：`ContactTags.flow` → `TagGroup(id, name, memberNames)`（成员名从
  `AppDataSources.contactSource?.loadContacts()` 里按 id 查，独立形态回落 `ChatRepository.contacts`）；
  新建/重命名共用一个 `TagNameDialog`，删除走二次确认，点标签卡片弹 `TagMemberPickerDialog`（真实联系人多选）。
- 两套 UI 加参数 `TagsMaterial(tags, onBack, onNew, onTagClick, onTagLongClick)` /
  `TagsMiuix(同上)`；卡片从「点了弹即将实现」改成 `onClick = onTagClick`，
  长按用 `combinedClickable`（Material）与 `combinedClickable`（Miuix `TagSegmentMiuix`）打开重命名/删除。
- 字符串：`tags_rename / tags_delete / tags_delete_confirm / tags_name_hint / tags_save / tags_members_title / tags_members_empty`。
- 真机：新建「college」→ 点卡片勾选 HaHa、Haper → 保存后卡片显示「2 人」+ 两个头像 chip；
  长按弹「重命名标签 / 删除标签 / 保存」；force-stop + 重装后标签仍在（证明落盘），`FATAL EXCEPTION` 0。
- 构建：`:app:compileDebugKotlin` BUILD SUCCESSFUL in 57s；`:app:assembleRelease` BUILD SUCCESSFUL in 1m19s。
- 已清理调研期的临时诊断（`diagnoseTagApis` / `loadTags` 桩），不留在代码里。

### 02:09 联系人页「公众号」快捷入口改成「频道」并接宿主原生

- 快捷入口第 4 项由 `contacts_official`（公众号 → `Route.OfficialAccounts`）改为 `contacts_guild`（频道）。
  `ContactsMaterial.kt` / `ContactsMiuix.kt` 的 `ContactQuickEntry*` 新增 `hostPage: Boolean`，
  为 true 时点击不走 `navigator.push(route)`，而是调 `onOpenGuild()`；图标 Material 用 `Icons.Filled.Forum`、Miuix 沿用 `MiuixIcons.Promotions`。
- 新增 `HostPageSource.openNativeGuildHome()` + `QqBridge.openNativeGuildHome()`：
  实测 `IGuildMainFrameApi` 上可用的是 **`gotoGuildTab(Context, int tabIndex, Bundle)`**，直接切主框架到「频道」tab；
  QQ 底部 tab 顺序是 `0 消息 / 1 频道 / 2 联系人 / 3 动态`。失败才退回已知频道 `580418224080898225` 的会话页。
  （`newGuildMainFrame(FrameFragment)` 拿不到 `FrameFragment`；`getGuildMainFrameClass()` 返回的是
  `GuildFragmentDelegateFrame`，不是 Activity，起不了 Intent —— 这两条都验证过走不通。）
- 关键坑：频道主界面就是 QQ 主框架的 tab，**我们自己的 Compose 覆盖层不摘掉就看不到切换**。
  所以 `ContactsPager.onOpenGuild` 里先 `AppDataSources.nativeUiSource?.switchToNativeUi()`（与「我的 → 进入原生 QQ 页面」同一条路径），
  再调 `openNativeGuildHome()`。
- 真机：Material 与 Miuix 两套联系人页都点「频道」→ 日志 `switched to native QQ ui on SplashActivity` +
  `openNativeGuildHome: gotoGuildTab(1) -> ok`，界面停在原生「频道」tab（底栏频道高亮、推荐流正常），FATAL 0。
- 构建：`:app:compileDebugKotlin` BUILD SUCCESSFUL in 8s；`:app:assembleRelease` BUILD SUCCESSFUL in 52s。
- 备注：`Route.OfficialAccounts` 页面代码仍在，只是不再有入口。

### 01:53 「原生界面里会话页按返回直接回桌面」——当前构建已复现不出来（回归关闭）

- 复测方法（干净冷启动，每次都 `am force-stop` → `am start`）：
  1. 我的 → 进入原生 QQ 页面（`switched to native QQ ui on SplashActivity`）；
  2. 点会话进聊天（好友 HaHa / 群 PenOSCrack 交流群都试过）；
  3. `input keyevent KEYCODE_BACK`。
- 结果：连续 5 次（好友 ×3、群 ×1、冷启动 ×1）返回后 `topResumedActivity` 都是
  `com.tencent.mobileqq/.activity.SplashActivity t238/239/240`，截图落在原生消息列表，**没有再退到 launcher**。
  我们自己的 Compose 界面里「聊天页返回 → 列表」也依旧正常。
- 期间试过的手段：加一个 `Activity.finish()` 诊断 hook 抓 `SplashActivity` 的 finish 调用栈 —— 返回时**根本没有触发 finish()**；
  去掉该诊断 hook 重新打包复测，行为不变 → 结论是**当前代码路径本身就不会 finish 了**，
  不是诊断 hook 掩盖了问题。
- 与之前失败版本的差别：`UiHost.kt` 已回退到 `HEAD`（decor 上挂全套 owner、切原生只 `GONE`），
  0.3.0 期间又改过 `ContactsPager` / `ServicesScreen` 等，均不涉及返回链路；
  因此**无法归因到某一个具体改动**，只能说当前构建不复现。
- 已清理：`QqUiHook.kt` 里 `backDiag: AppActivity.onBackPressed …`、`backDiag: doOnKeyDown passthrough …` 两条临时日志已删除；
  保留 `HostOwners.platformBackInvoked()` 的 `if (UiHost.isNativeUiMode()) { platformBackInProgress = false; return }` 守卫
  （原生界面里不再走我们「退到后台」的兜底）。
- 构建：`:app:compileDebugKotlin` BUILD SUCCESSFUL in 8s；`:app:assembleRelease` BUILD SUCCESSFUL in 51s；
  装机后 `logcat | grep -c "FATAL EXCEPTION"` = 0。
- 若后续再复现，下一步直接 hook `MainFragment` / `SplashActivity.doOnBackPressed` 打点，并对比 stock（LSPosed 里 `enabled=0`）。

### 01:45 我的 → 服务：12 个格子全部接宿主原生页面

- 之前「服务」页是 `ContentRepository.serviceGroups` 的示例数据，点格子只弹「该功能将在后续版本实现」。
- 改法：
  - `AppDataSources.HostPageSource` 新增 `openNativeService(icon: String): Boolean = false`。
  - `QqBridge.openNativeService(icon)`：`wallet` 直接走已有的 `openNativeWallet()`（`QPublicFragmentActivity` + `QWalletHomeFragment`）；
    其余走 QQ 自己的内嵌浏览器 `com.tencent.mobileqq.activity.QQBrowserActivity` + `putExtra("url", …)`，仍在 QQ 原生界面里、带 QQ 登录态。
    URL 表：`vip`→vip.qq.com、`game`→game.qq.com、`mail`→mail.qq.com、`recharge`→chong.qq.com、`movie`→maoyan.com、
    `travel`→touch.qunar.com、`bill`→pay.qq.com、`doc`→docs.qq.com、`meeting`→meeting.tencent.com、`cloud`→weiyun.com、`more`→kf.qq.com（腾讯客服）。
  - `ServicesScreen.kt` 新增 `onOpenService`：`hostPageSource?.openNativeService(entry.icon)`，失败才 Toast；
    `ServicesMaterial/Miuix` 的 `ServicesGroup*`/`ServiceCell*` 的 `onClick` 从 `() -> Unit` 改成 `(ServiceEntry) -> Unit`。
- 真机逐条验过（`logcat | grep openNativeService`）：钱包→原生 QQ 钱包；会员中心→SVIP 页；游戏中心→腾讯游戏；QQ邮箱→收件箱；
  充值中心→腾讯手机充值；电影演出→猫眼；出行服务→去哪儿；生活缴费→腾讯充值；腾讯文档→docs；腾讯会议；微云；更多服务→腾讯客服。
- 踩坑：`life.qq.com` 已被腾讯回收（现在跳一个游戏官网）、`ti.qq.com` 是 nginx 默认页、`mqq.qq.com` 直接「无法打开网页」——都已换掉。
- 构建：`:app:compileDebugKotlin` BUILD SUCCESSFUL in 9s；`:app:assembleRelease` BUILD SUCCESSFUL in 55s；装机后 Miuix / Material 两种风格点格子都能拉起原生页，FATAL 0。
- 未发版：本轮改动尚未 commit / push（0.3.0 已发过，等下次一起）。

### 01:34 发布 0.3.0 + 联系人页右上角改走宿主原生「找人 / 找群」

- 版本：`app/build.gradle.kts:84-85` `versionCode = 7` / `versionName = "0.3.0"`；`module.prop` `version=0.3.0` / `versionCode=7`（APK 内已核对）。
- 联系人页右上角图标（`ContactsMaterial.kt` / `ContactsMiuix.kt`）原来只弹「该功能将在后续版本实现」，现在：
  - `ContactsPager.kt` 新增 `onAddContact`：先 `AppDataSources.hostPageSource?.openNativeAddContact()`，拉不起来才 `navigator.push(Route.AddFriend)`（我们自己的加好友/群搜索页）。
  - `AppDataSources.HostPageSource` 新增 `openNativeAddContact(): Boolean = false`。
  - `QqBridge.openNativeAddContact()`：`Intent` → `com.tencent.mobileqq.activity.contact.addcontact.AddContactsActivity`，优先 `lastResumedActivity`，退回 `appContext + FLAG_ACTIVITY_NEW_TASK`；`QqHostPageSource` 转接。
  - 真机：点右上角图标 → `topResumedActivity=com.tencent.mobileqq/.activity.contact.addcontact.AddContactsActivity`，原生「找人 / 找群」页（分段切换 + QQ号/QID/手机号/群 搜索框）正常，日志 `openNativeAddContact: launched via=SplashActivity`。
- 构建：`:app:compileDebugKotlin` BUILD SUCCESSFUL in 36s；`:app:assembleRelease --console=plain` BUILD SUCCESSFUL in 1m 35s。
- 产物：4,318,229 B，sha256 `9c72ed5bf5e0cbe577951da0f7306a5969d0088894eafc9c97323e4797d78604`，签名同前（证书 SHA-256 `6eb546da…c7c3`）。
- 提交 `b3ed2d7` → tag `7-0.3.0` → push（`git ls-remote origin refs/heads/main` = `b3ed2d7`）。
- 两仓库 release 已上传 `ModernQQ-v0.3.0.apk`：
  - https://github.com/HaperWu/ModernQQ/releases/tag/7-0.3.0
  - https://github.com/Xposed-Modules-Repo/io.github.haperwu.modernqq/releases/tag/7-0.3.0

### 01:22 「腾讯QQ频道」「我的关联QQ账号」图标恢复

- 这两行是伪会话，宿主不给头像文件，之前 `ChatAvatar` 只能画首字（「频」「我」）。
- 改法（3 处，两套 UI 共用）：
  - `ui/component/ChatAvatar.kt`：新增 `avatarIcon: String? = null` 参数，没有真实头像时按值画内置图标
    （`"guild"` → `Icons.Filled.Forum`，`"associated"` → `Icons.Filled.Link`），都取不到才回落首字。
  - `data/model/Chat.kt`：`ChatItem` 新增 `avatarIcon: String? = null`。
  - `xposed/QqBridge.kt` 的 `mapRecentContact`：`avatarIcon = when { isGuild -> "guild"; isAssociatedAccount -> "associated"; else -> null }`；
    `ui/screen/chat/ChatMaterial.kt` / `ChatMiuix.kt` 的列表行把 `chat.avatarIcon` 透传给 `ChatAvatar`。
- 真机：Material 与 Miuix 两套消息列表里「腾讯QQ频道」显示频道图标、「我的关联QQ账号」显示链接图标；其余行头像不受影响，FATAL 0。
- 构建：`:app:compileDebugKotlin` BUILD SUCCESSFUL in 24s；`:app:assembleRelease` BUILD SUCCESSFUL in 1m 25s。

### 01:16 「原生界面里会话页按返回直接回桌面」——已定位但**未修好**

- 现象：进原生 QQ → 打开任意会话 → 按返回 → 直接看到桌面（整任务消失），而不是回到原生消息列表。
- **stock 对照**：把本模块在 LSPosed 里 `enabled=0`，同样操作停在 `SplashActivity`（正常回列表）→ 确认是本模块注入导致的回归。
- 硬事实（临时日志 `backDiag`）：返回时只有 `backDiag: doOnKeyDown passthrough native=true result=true finishing=false`，
  `AppActivity.onBackPressed` 一次没走到；紧接着 `dumpsys activity activities` 里 QQ 的 Task/Activity 全部消失 ——
  是 **`SplashActivity` 被真正 finish**，不是 `moveTaskToBack`。
- 原生会话页不是独立 Activity：`SplashActivity tNNN sz=1` 里只有一个 Activity，会话是它内部的 Fragment 页面。
- 已排除的假设（都在真机装过）：
  1. `platformBackInvoked` 里改调 `activity.onBackPressed()` → 走 `SplashActivity.doOnBackPressed` → `finish()`（更糟）。
  2. 合成 `dispatchKeyEvent(ACTION_DOWN/UP, KEYCODE_BACK)` → 仍回桌面。
  3. 切原生时 `unregisterPredictiveBack(activity)` → 日志确认已注销，仍回桌面。
  4. owner 拆分：生命周期类留 decorView、`OnBackPressedDispatcherOwner` + `NavigationEventDispatcherOwner` 只挂我们自己的 ComposeView → 仍回桌面。
  5. 切原生时把 ComposeView 从 decor `removeView`（不只 `GONE`）→ 仍回桌面。
  6. **不能**把 lifecycle owner 从 decor 摘掉：QQ 自己的视图（`o0.onAttachedToWindow`）会抛
     `IllegalStateException: ViewTreeLifecycleOwner not found from DecorView … [SplashActivity]`，宿主首帧崩。
- 当前状态：`UiHost.kt` 已 `git checkout HEAD --` 回退到实验前版本（decor 上挂全套 owner、切原生只 `GONE`）；
  保留 `HostOwners.platformBackInvoked()` 里「native 模式不 `moveTaskToBack`」的守卫，
  以及 `QqUiHook.kt` 的 `backDiag` 诊断日志（临时，修好后要删）。
- 下一步方向：hook `SplashActivity.doOnBackPressed` 与 `MainFragment` 的返回处理打点，看 QQ 为什么认为自己在根页面；
  或检查我们注销 `OnBackInvokedCallback` 是否把 QQ 自己的回调一起弄丢（Android 13+ 的 `OnBackInvokedDispatcher` 是 LIFO 栈）。

### 00:42 频道显示真名 + 「频道」「我的关联QQ账号」点击进宿主原页面

- 频道真名：内核里没有频道资料（`KernelServiceImpl` 只有 `getGuildMsgService`，那里面全是消息方法）。
  改走 QQ 侧 `com.tencent.mobileqq.guild.util.bf.f()` → `IGPSService.getGuildInfo(String)` → `IGProGuildInfo.getGuildName()`，
  失败再退回原来的 `getGuildService().getGuildInfoFromCache(long)`。真机现在显示「腾讯QQ频道」。
- 点击行为：`ChatPager.onOpenChat` 按 `chatId` 分流（这两种不是普通聊天）：
  - `tim_16_<guildId>` → `QqBridge.openNativeGuild(guildId)`：
    `QRoute.api(IGuildMainFrameApi).gotoConversationGuild(Context, JumpGuildParam(guildId, ""))`。
    **注意** `gotoGuild(Context, BaseGuildShareParam)` 用不了——`BaseGuildShareParam` 没有无参构造。
  - `tim_131_9992` → `QqBridge.openNativeAssociatedAccounts()`：
    `Intent` 指到 `com.tencent.mobileqq.activity.AssociatedAccountActivity`。
  - 两者失败才回退 `navigator.push(Route.ChatDetail(chatId))`。
- 真机：点频道行 → `QPublicFragmentActivityForMainWebActivity` 打开「腾讯QQ频道」页（2339 成员、帖子流）；
  点「我的关联QQ账号」→ `AssociatedAccountActivity`「我的关联QQ账号」页（含「添加关联QQ账号」）。无 FATAL。
- 踩坑：`uiautomator` 里这两行的坐标常被底部悬浮 Tab 条盖住，点击要点在 Tab 条右侧（x≈1000）才命中行。

### 00:07 「QQ频道」「我的关联QQ账号」不再显示成「QQ用户(0)」

- 现象：会话列表里 QQ 频道会话显示「QQ用户(0)」。
- 根因：`QqBridge.mapRecentContact` 的标题兜底是 `"QQ用户($peerUin)"`，而这几类伪会话 `peerUin` 恒为 0。
- 真机取证（临时 `recentDebug:` 日志抓到两个零 uin 会话）：
  - `chatType=16 peerUid=580418224080898225` → QQ 频道（guild）
  - `chatType=131 peerUid=9992` → 「我的关联QQ账号」（宿主这几个版本不再给 `peerName`）
- 修法（`app/src/main/java/io/github/haperwu/modernqq/xposed/QqBridge.kt`）：
  - 新增 `associatedAccountUid = 9992L`（与既有 `troopAssistantUin = 9994L` 同风格）；
    `isAssociatedAccount = chatType == 131 && (peerUid == "9992" || peerUin == 9992L)` → 标题「我的关联QQ账号」。
  - `isGuild = chatType == 16` → 标题走 `guildNameOf(peerUid) ?: "频道"`；`guildNameOf` 用
    `kernelService.getGuildService().getGuildInfoFromCache(longGuildId).getGuildName()`。
  - 兜底不再是 `QQ用户($peerUin)`：改为 `if (peerUin > 0L) "QQ用户($peerUin)" else "会话"`。
- 真机：频道行显示「频道」（`guildNameOf` 目前返回 null，即内核缓存里还没这个频道的信息），
  「我的关联QQ账号」行恢复正常；无 FATAL。
- 待办：频道行想显示真实频道名，需要等 `GProGuild` 进缓存（`guildNameOf` 目前是同步取缓存）。

### 23:57 「加号 → 创建群聊」改走宿主原生建群页（修「群创建失败」）

- 现象：+ 菜单「创建群聊」选人后确认 → Toast「群创建失败」。
- 排查过程与结论：
  1. `createGroupByBean` 的回调签名写错了：`com.tencent.qqnt.troop.b` 只有
     `onResult(int code, String groupCode, String groupName, boolean success)`，
     我们原先只拦 `m.name == "a"`，所以永远收不到回调 → 15 s 超时。已改对。
  2. 改对后两条路都回 `code=1006`（100 ms 内，说明是**本地/参数**校验）：把 `classify` 从 10010 改 0 无效；
     把邀请成员从请求里去掉后变成 `code=2 抱歉，服务器忙`（说明已经发到服务端、被服务端拒）。
  3. 用 QQ 原生建群页抓到了「成功请求」的真实参数：
     `gSize:1, gOption:2, class:10010, type:1, inviteMembers:[自己+选中的人]`，
     返回 `errCode:0, groupCode=1136847965`。把我们的 `TroopCreateInfo` 按这个原样对齐
     （`groupOption=2`、`classify=10010`、`inviteMembers` 含自己、`troopSize=1`、群名留空）后，
     服务端**仍然**回 `code=2 抱歉，服务器忙`。
  4. 判断：原生页面在发请求前会先走 `ITroopCreateInfoService.refreshCreateInfo` 拉服务端建群配置
     （`createFlag`/`appId` 等），自研请求拿不到这些值，所以服务端不认。
- 定案：UI 侧「+ → 创建群聊」改为**直接拉起宿主原生建群页**
  `QRoute.api(ITroopCreatePage).launchCreatePage(Activity)`（实现在 `QqBridge.openNativeCreateGroup()`，
  接进 `AppDataSources.HostPageSource`，`ChatPager.kt` 的 `onCreateGroup` 优先用它，独立 App 形态才回退自研选人页）。
  自研 `QqBridge.createGroup` 保留但只作为无宿主时的兜底，函数注释已写清「两条 API 路都建不出群」的原因。
- 真机：+ → 创建群聊 → `QPublicFragmentActivity` 原生建群页；选 2 人 → 立即创建 → `errCode:0`，
  新群「Haper、Haper」出现在会话列表（群号 1136847965，测试群，可自行解散）。
- 备注：`TroopCreateLogicActivity` 是 manifest 里唯一的建群 Activity，但 `am start` 后立刻自毁，
  不能作为入口。

### 23:32 本机改过的他人头像在「消息」「联系人」列表也生效

- 需求：改了对方头像后，消息列表行 / 联系人列表行还在显示宿主原头像。
- 根因两条：
  1. 列表行完全没读 `ContactAvatar`，只用 `chat.avatarPath` / `contact.avatarPath`；
  2. **同一个人的 id 在不同页面不一样**：聊天页 `tim_1_u_xxx`、会话列表 `tim_103_u_xxx`、联系人 `tim_friend_u_xxx`，
     所以就算加了一层覆盖，也会因为 key 对不上而 miss。
- 改法：
  - `data/repository/ContactAvatar.kt` 新增 `uidKeyOf(id)`（正则 `^tim_(?:\d+|friend|group)_(.+)$` 取尾部 uid）、
    `pick(map, id)`（先按原 id、再按 uid 兜底）、`ensureLoaded` 里对老数据补一份 uid 键；
    `save` 时同时写「原 id」与「uid」两个键。
  - 新增 `ui/component/ContactAvatarPath.kt`：`rememberContactAvatarPath(id, fallback)` = `flow.collectAsState()` +
    `ensureLoaded` + `pick(...) ?: fallback`，列表行一行接入。
  - `ChatMaterial.kt` / `ChatMiuix.kt` 的会话行、`ContactsMaterial.kt` / `ContactsMiuix.kt` 的联系人行改用该 helper。
  - **踩坑（重要）**：一开始文件名是固定的 `contact_avatar_<hash>.jpg`，换图后路径不变 → Compose 的
    `rememberLocalImage(path)` 按路径缓存，界面继续显示旧图（表现为「Toast 成功但列表没变」）。
    改成 `contact_avatar_<hash>_<时间戳>.jpg` 并删掉旧文件后，换图立刻刷新。
- 真机（Miuix 列表）：把 Haper 的头像改成纯洋红测试图 → 消息列表行、联系人列表行**同时**变洋红，重启后保持。
- 调试期加的 `rowAvatar` / `avatarList` 临时日志已删（`grep -c` 均为 0）。

### 23:12 修「长按聊天信息头像改他人头像」的 Toast 文案

- 现象：长按对方头像选好图片后，Toast 弹的是「头像已保存到相册」——那是预览页「长按可下载」的文案，语义完全不对。
- 根因：`ChatInfoHeaderMaterial` / `ChatInfoHeaderMiuix` 里 `avatarSavedText` / `avatarFailedText` 直接取
  `R.string.chat_avatar_saved` / `R.string.chat_avatar_save_failed`（给下载头像用的那两条）。
- 修法：`res/values/strings.xml` 新增 `chat_contact_avatar_saved`「已更换对方头像（仅本机生效）」、
  `chat_contact_avatar_failed`「更换对方头像失败」；两套 UI 的 `stringResource` 改指向新文案，并留注释说明不能复用下载文案。
- 真机（Material）：聊天信息页长按 Haper 头像 → 选图 → Toast「已更换对方头像（仅本机生效）」✅
- 构建：`:app:compileDebugKotlin` BUILD SUCCESSFUL in 3s；`:app:assembleRelease` BUILD SUCCESSFUL in 1m 4s。

### 22:58 消息里的号码（QQ 号 / 电话）标蓝 + 四项操作

- `ui/screen/chat/LinkText.kt`：新增 `internal enum class LinkSpanKind { URL, MENTION, QQ, PHONE }`；
  `linkifyContent` 增加 `numberColor: Color? = null` / `onNumber: ((String, LinkSpanKind) -> Unit)? = null`。
  电话 `PhoneRegex = (?<!\d)(?:\+?86[-\s]?)?(?:1[3-9]\d{9}|0\d{2,3}[-\s]?\d{7,8})(?!\d)`，
  QQ 号 `QqNumberRegex = (?<!\d)[1-9]\d{4,11}(?!\d)`；先电话再 QQ，跳过与 URL / `@` 重叠的片段；
  数字 SpanStyle 带 `TextDecoration.Underline`（自己的蓝气泡上纯浅色不够显眼）。
- 新增 `ui/screen/chat/NumberActionSheet.kt`（普通 `Dialog` 实现，两套 UI 共用）：
  标题是号码本身，四项 —— 复制（`ClipboardManager` + Toast 已复制）、呼叫（`Intent.ACTION_DIAL`，
  仅电话号）、添加到手机通讯录（`Intent.ACTION_INSERT` + `ContactsContract.Intents.Insert.PHONE`，仅电话号）、
  找人/群（`navigator.push(Route.GlobalSearch(number))`）。
- 路由：`Route.GlobalSearch` 由 `data object` 改为 `data class GlobalSearch(val keyword: String = "")`；
  `ModernQQRoot` 里 `GlobalSearchScreen(initialKeyword = key.keyword)`；`ChatMiuix.kt` 的搜索框 push 改成 `Route.GlobalSearch()`。
- 两套气泡接入：`TextBubbleMaterial` / `TextBubbleMiuix` 传 `numberColor`（自己气泡 `inversePrimary` / `Color(0xFFBBDEFB)`）
  与 `onNumber = { value, kind -> numberAction = value to kind }`，并把 `NumberActionSheet` 挂在同一 composable 末尾。
- strings：`chat_number_copied`、`chat_number_copy`、`chat_number_call`、`chat_number_add_contact`、
  `chat_number_find`、`chat_number_action_failed`、`chat_number_add_contact_failed`。
- 真机（Material）：发一条 `tel13800138000qq123456789` → `13800138000`、`123456789` 均着色（像素采样 `#BBDEFB`）；
  点号码弹面板（标题 `13800138000`，四项齐全）；点「找人/群」进全局搜索且预填号码、命中该条消息。
- 已知缺口：带真实图片的多元素气泡走 `MultiPartBubbleMaterial/Miuix`，那里的 `linkifyContent` 仍只传 `linkColor`，
  所以图片混排消息里的 @ / 号码不会着色也不会响应点击。

### 22:47 消息里的 @ 艾特标蓝 + 点击跳资料页

- **需求**：消息里的 `@某人` 标蓝，点击直接打开对方主页。
- **模型**（`data/model/Message.kt`）：新增 `@Immutable data class ChatAt(display, uid, type)`；`ChatMessage` 在 `atMe` 后加 `val atList: List<ChatAt> = emptyList()`。
- **桥接**（`xposed/QqBridge.kt`）：新增 `private fun collectAtList(elements)`，遍历 `ELEMENT_TYPE_TEXT` 元素读 `getTextElement().getAtType() > 0` 与 `getAtNtUid()`；`ElementInfo` 加 `atList`；`describeElements` / `describeElementsWithParts` 的 TEXT 分支都带上；`mapMsgRecord` 传 `atList = described.atList`。
  - 关键：**必须用元素里的 uid**，只靠昵称匹配会失败（实测 `@花开富贵` 名字对不上群成员列表，Toast「找不到该成员」）。
- **着色/点击**（`ui/screen/chat/LinkText.kt`）：`linkifyContent` 扩参 `mentionColor` / `onMention` / `mentionDisplays`；先用 `mentionDisplays` 原文精确 `indexOf`（昵称可能带空格，如 `@[X7p长续航] meowjiao`），再用 `MentionRegex = Regex("""@[^\s@，。！？；：、]{1,40}""")` 兜底补漏并跳过重叠；mention 走 `LinkAnnotation.Clickable` + `SpanStyle(color, FontWeight.Medium)`，URL 逻辑不变。
- **跳转**（新增 `ui/screen/chat/MentionProfile.kt`）：`openMentionProfile(context, navigator, scope, chatId, name, failedMessage, uid)` —— `uid` 非空直接 `Route.ContactDetail(chatId, uid)`；否则 `loadChatInfoFast().members` 按名找，再 `loadGroupMembers` 兜底，都没有 Toast `chat_mention_open_failed`。
- **两套 UI 同步**：`ChatDetailMaterial.kt` 的 `TextBubbleMaterial` 与 `ChatDetailMiuix.kt` 的文本气泡都传 `mentionColor`（自己气泡用 `inversePrimary` / `Color(0xFFBBDEFB)`，他人气泡用 `primary`）、`mentionDisplays`、`onMention`。
- **真机（Material，QQ 9.2.55）**：`@[X7P]WozkyBiander(开发証吹中)`、`@花开富贵`、`@[X7p长续航] meowjiao` 全部整段标蓝；点他人气泡的 `@[云浏览器开发者]Magniswan` → 用户资料页（QQ 3457461770）；点自己气泡的 `@[X7p长续航] meowjiao` → 资料页（QQ 3493487882）。
- **踩坑**：ADB 点击要落在蓝色文字本身；自己气泡是右对齐，x 要往右（≈560），y 按内容行算，点偏了落在普通文字上就没反应。
- 构建：`:app:compileDebugKotlin` BUILD SUCCESSFUL；`:app:assembleRelease` BUILD SUCCESSFUL in 1m 5s（装机验证用）。

### 聊天信息页长按对方头像 → 本机改他人头像（2026-12-05 22:34）

- 需求：`User said: "在他人聊天信息界面长按他人头像可以本地修改他人头像"`。
- 新增 `app/src/main/java/io/github/haperwu/modernqq/data/repository/ContactAvatar.kt`（照 `SelfAvatar` 的思路）：
  - `object ContactAvatar`，prefs `modernqq_contact_avatar` 里存 `key \t path` 行格式（key = `chat.id`，含 `/`、`:` 等字符所以不用 `=`）；
  - `flow: StateFlow<Map<String, String>>` 供界面响应式读取；`ensureLoaded` / `resolve` / `save(context, key, uri)` / `clear`；
  - 文件落 `filesDir/contact_avatar_<key.hashCode().toUInt().toString(16)>.jpg`，读回时校验 `File.isFile`。
- 接入（两套 UI 同构）：
  - `ChatInfoMaterial.kt` / `ChatInfoMiuix.kt` 的 `ChatInfoHeaderMaterial` / `ChatInfoHeaderMiuix`：
    `collectAsState` 读覆盖表 + `LaunchedEffect(Unit) { ContactAvatar.ensureLoaded(ctx) }`，
    `val effectiveAvatarPath = contactAvatars[chat.id] ?: chat.avatarPath`；
    头像 modifier 从 `clickable` 改成 `combinedClickable(onClick = 预览, onLongClick = 选图器)`；
    选图回调用 `ContactAvatar.save(ctx, chat.id, uri)` + Toast `chat_avatar_saved` / `chat_avatar_save_failed`。
  - `ChatDetailMaterial.kt` 的 `ChatTopBarTitleOverlayMaterial` 与 `ChatDetailMiuix.kt` 的 `ChatTopBarTitleWithAvatarMiuix`
    也读同一张覆盖表，聊天页顶栏头像跟着变。
  - 群聊不受影响（长按无动作，仍走原来的「更换群头像」）。
- 真机（Material 实测）：聊天信息页长按 HaHa 头像 → 系统 `PhotoPickerActivity` → 选蓝色测试图 → 本页与聊天顶栏头像都变蓝；
  重启 App 后仍是蓝图（`/data/data/com.tencent.mobileqq/files/contact_avatar_85710653.jpg` +
  `shared_prefs/modernqq_contact_avatar.xml` 里 `tim_1_u_nG02j6ZjCZtlOdY-PlKJGQ → 该路径`）。
- 已知限制：会话列表行仍显示宿主原头像（本次只覆盖「聊天信息页 + 聊天页顶栏」两个位置）。
- 构建：`./gradlew :app:assembleRelease --console=plain` → BUILD SUCCESSFUL in 1m 6s。

### 聊天信息页点头像可预览、长按可下载（2026-12-05 22:23）

- 需求：`User said: "在他人聊天信息界面点击他人头像可以预览他人头像"` + `"长按可下载"`。
- 现状改前：`ChatInfoMaterial.kt:283` / `ChatInfoMiuix.kt:323` 只在 `chat.isGroup && role.canManage` 时挂
  `onAvatarClick`（打开「更换群头像」），**单聊头像完全不可点**。
- 实现：
  - `app/src/main/java/io/github/haperwu/modernqq/ui/screen/chat/ChatInfoScreen.kt` 新增共享
    `@Composable internal fun ChatInfoAvatarPreview(name, seed, avatarPath, isGroup, isOnline, onDismiss)`：
    `Dialog(usePlatformDefaultWidth = false)` + 黑色 0.92 遮罩的 `Column`，240.dp `ChatAvatar` + 底部提示
    `R.string.chat_avatar_long_press_hint`（「长按可下载」）；点遮罩/头像关闭，**长按头像**调
    `saveAvatarToGallery(context, avatarPath)` 并 Toast `chat_avatar_saved` / `chat_avatar_save_failed`。
  - `saveAvatarToGallery`：`SDK_INT >= Q` 走 `MediaStore.Images.Media` 写入 `Pictures/ModernQQ`
    （`IS_PENDING` 两段式），低版本直接写 `Environment.getExternalStoragePublicDirectory(DIRECTORY_PICTURES)/ModernQQ`。
    扩展名只认 `png/jpg/jpeg/webp/gif`，否则回落 `jpg`（QQ 缓存名常是 `xxx.0`，不修会存成 `.0.jpg`）。
  - 两套 UI 的 `ChatInfoHeaderMaterial` / `ChatInfoHeaderMiuix` 内部各加
    `var showAvatarPreview by remember { mutableStateOf(false) }` 与
    `val avatarClick = onAvatarClick ?: if (!chat.isGroup) { { showAvatarPreview = true } } else null`，
    两处 `Modifier.clip(CircleShape).clickable(...)` 由 `onAvatarClick` 改为 `avatarClick`（群聊有权限仍是换群头像）。
  - `strings.xml` 新增 `chat_avatar_saved` / `chat_avatar_save_failed` / `chat_avatar_long_press_hint`。
- 真机（Material 与 Miuix 都验）：HaHa 单聊 → 聊天信息 → 点头像 → 全屏预览 + 「长按可下载」；
  长按 → Toast「头像已保存到相册」，文件落到 `/sdcard/Pictures/ModernQQ/modernqq_avatar_<ts>.jpg`。
- 构建：`./gradlew :app:assembleRelease --console=plain` → BUILD SUCCESSFUL in 1m 4s。

### 0.2.0 发布（2026-12-05 22:03）

- 版本：`app/build.gradle.kts` `versionCode = 5` / `versionName = "0.2.0"`；`module.prop` `version=0.2.0` / `versionCode=5`。
- 相对 0.1.3 的变化：
  - 移除「我的收藏」（页面 / 路由 / `FavoritesSource` / 桥接 `loadFavorites` / 字符串），避免示例数据误导。
  - 「我的文件」接宿主真实数据（会话里的文件消息 + 存储分类统计），并且不再闪现示例数据。
  - 「编辑资料」直接跳宿主原生页 `com.tencent.mobileqq.activity.FriendProfileMoreInfoActivity`（零 extras）。
  - 「钱包」直接跳宿主原生页 `QPublicFragmentActivity` + `public_fragment_class=com.tencent.mobileqq.qwallet.home.QWalletHomeFragment`。
  - 聊天信息页「群成员」宫格：点任意成员头像 → 该成员用户资料页。
  - 「我的」页长按头像 → 换本地头像（本机生效；不要加 `.clip(CircleShape)`，会裁掉在线绿点）。
  - 通话记录按时间正确插入（`getMsgSeq()==0` 导致 `sortTime` 退化成雪花 msgId 的老问题）。
  - 另含远端两个 fix：`module.prop` 补 `description`、`targetApiVersion=102` 对齐 libxposed 102。
- 构建：`./gradlew :app:assembleRelease --console=plain --rerun-tasks` → BUILD SUCCESSFUL in 1m 29s。
- 产物：`app-release.apk` **4,294,137 B**，sha256 `b5e7b90d4803050482d8bcd56e79830edb51b7863ba1da7fea713dd0717a2772`，
  签名 `CN=HaperWu, OU=ModernQQ, O=ModernQQ, L=Beijing, ST=Beijing, C=CN`（证书 SHA-256 `6eb546da…f6c7c3`）。
- tag `5-0.2.0`；提交 `28add46`；两仓库 release 均有 `ModernQQ-v0.2.0.apk`（下载回本地复算 sha256 一致）：
  - https://github.com/HaperWu/ModernQQ/releases/tag/5-0.2.0
  - https://github.com/Xposed-Modules-Repo/io.github.haperwu.modernqq/releases/tag/5-0.2.0
- 装机器冒烟：`dumpsys package` → `versionCode=5 / versionName=0.2.0`；`compose overlay attached to decorView`、
  `capabilities: kernel/recent/msg/buddy/profile/avatar/emoji/group/recentSync 全 ready`；`FATAL EXCEPTION` 计数 0。

### 通话记录不再沉到聊天底部（2026-12-05 22:00，已完成）

- 现象：`User said: "个人聊天界面视频/语音通话记录会在普通消息的下面"` —— 语音/视频通话气泡全被排到最新消息之后。
- 根因（真机日志实测）：`mapMsgRecord` 里 `sortTime = recordSeq.takeIf { it != 0L } ?: msgId`，而**通话记录（AVRecordElement）
  的 `getMsgSeq()` 返回 0**，于是 `sortTime` 退化成雪花 `msgId`（`7715…`），比普通消息的 `seq`（`267…`）大得多 →
  `.sortedWith(compareBy { it.sortTime })` 把所有通话气泡推到列表末尾。日志证据：
  `order: type=CALL seq=0 sort=7715731111966368408 t=1796458641000` vs `order: type=TEXT seq=267906 sort=267906 …`。
- 修法（`app/src/main/java/io/github/haperwu/modernqq/xposed/QqBridge.kt`）：**展示排序改成时间优先、seq 兜底**
  `compareBy({ it.timeMillis }, { it.sortTime })`，共 4 处：`loadMessages`、`loadHistoryAround`、`loadOlderMessages`、
  `cachedOlderMessages`；同时把「加载更早消息」/`loadHistoryAround` 的游标从 `sortTime` 改成真实 `message.seq`
  （`mapped.mapNotNull { it.message.seq.takeIf { s -> s > 0L } }.minOrNull()`、`older.map { it.message.seq }.filter { it > 0L }.minOrNull()`），
  避免通话记录的 msgId 污染分页游标。
- 真机（HaHa 单聊）：改前顺序 `111(19:18)` → `16:22 通话` → `17:12` → `18:55`；改后 `16:17/16:22 → 17:12 → 18:55 → 111(19:18)`，与 QQ 原生一致。
- 调试用的 `DEBUG_ORDER` / `order: type=…` 日志已删除（`grep -c DEBUG_ORDER` = 0）。

### 「我的」页长按头像 → 换本地头像（2026-12-05 21:50，已完成）

- 需求：`User said (m03939): "长按我的头像本地修改我的头像"`。
- 实现（`ProfileMaterial.kt` / `ProfileMiuix.kt` 的 `ProfileHeaderMaterial` / `ProfileHeaderMiuix`）：
  - 头像外面套 `Box`，`Modifier.combinedClickable(onClick = {}, onLongClick = { avatarPicker.launch(
    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) })`；
  - `rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia())` → `SelfAvatar.save(selfContext, uri)`
    → 成功/失败分别 Toast `R.string.edit_profile_avatar_saved` / `edit_profile_avatar_failed`；
  - 头像仍取 `selfAvatarPath ?: profile.avatarPath`（`SelfAvatar.flow.collectAsState()`），换完立刻生效。
- **踩坑（已修）**：一开始给 `Box` 加了 `.clip(CircleShape)`，导致**在线小绿点被裁掉一半**
  （用户反馈「在线绿色圆点被裁切」）——`ProfileAvatar` 把在线圆点画在头像圆外，任何 shape clip 都会切掉它。
  去掉 `clip` 即可（点击指示波纹是瞬时的，不影响观感）。
- 真机：长按头像 → 系统 `PhotoPickerActivity` → 选图 → 「我的」页头像立刻换成本地图，绿色在线圆点完整显示。

### 聊天信息页「群成员」宫格：点头像直接进用户资料（2026-12-05 21:40，已完成）

- 现象：聊天信息页群成员宫格里点头像没有反应，只会进「查看全部成员」列表页。
- 根因：Material 侧整张成员卡是 `TonalCard(onClick = onViewAll)`，每个 `MemberItemMaterial` 没有自己的点击，
  点宫格里的头像会冒泡到卡片 → 走 `onViewAllMembers`；Miuix 侧同理（`Card` + `ArrowPreference(onClick = onViewAll)`）。
- 修法（两套 UI 同步）：
  - `ChatInfoScreen.kt`：新增 `onOpenMemberProfile: (ChatMember) -> Unit` —— uid/uin 都为空时 Toast
    `R.string.member_open_profile_failed`，否则 `navigator.push(Route.ContactDetail(contactId = "", chatId = chatId,
    uid = member.uid, uin = member.uin))`（与 `ChatMembersScreen` 里那条完全一致）。
  - `ChatInfoMaterial.kt` / `ChatInfoMiuix.kt`：`onOpenMemberProfile: (ChatMember) -> Unit = {}` 一路透传到
    `ChatInfoMembersMaterial/Miuix` 的 `onMemberClick`；`MemberItemMaterial/Miuix` 加 `onClick: () -> Unit`
    并把根 `Column` 改成 `modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 4.dp)`
    —— **子项自己消费点击**，卡片级「查看全部」不再被宫格点击触发。
- 真机：Material 点 `Huhu (接 有道 安卓 蛋 科大解锁)` → 用户资料页（QQ 3778463774）；Miuix 点 `申辰` → 用户资料页。
  「查看全部 N 位成员」行为不变。

### 「我的文件」不再闪现示例数据（2026-12-05 21:29，已完成）

- 现象：进「我的文件」时先闪一帧示例数据（`2.3 GB / 64 GB`、`ModernQQ_v0.1.0.apk` 之类），再被真数据替换。
- 根因：`FilesMaterial.kt` / `FilesMiuix.kt` 的初始值是 `ContentRepository.storage` / `ContentRepository.files`（示例），
  `LaunchedEffect` 拿到真数据才覆盖，中间那一帧就是假数据。
- 修法（两套 UI 同步）：
  ```kotlin
  val liveSource = AppDataSources.myFilesSource
  var storage by remember { mutableStateOf(if (liveSource != null) null else ContentRepository.storage) }
  var files by remember { mutableStateOf(if (liveSource != null) emptyList() else ContentRepository.files) }
  var loading by remember { mutableStateOf(liveSource != null) }
  LaunchedEffect(Unit) {
      val source = liveSource ?: return@LaunchedEffect
      try { …加载并赋值… } finally { loading = false }
  }
  ```
  渲染侧：`if (storage != null) { item(key="storage") { StorageCardMaterial(storage = storage!!) } }`；
  空态改成 `if (!loading && files.isEmpty())`。
  → **示例数据只在独立 App 形态（没有任何数据源）出现**，宿主形态从第一帧就是真数据。
- 真机：Material / Miuix 都在点击后 0.3 s 抓帧，第一帧已是 `已用 12.6 GB，共 935.9 GB / 图片 114.0 MB …`，无假数据闪现。
- 经验：以后凡是「示例数据 → 真数据」的页面，初始值都要按 `AppDataSources.xxxSource != null` 分流，别拿示例数据当默认。

### 「钱包」直接跳宿主原生页（2026-12-05 21:25，已完成）

- 宿主钱包页 = `com.tencent.mobileqq/com.tencent.biz.TenpayActivity`，但它**不能单独起**
  （`am start -n …/.TenpayActivity` 会立刻 `checkFinished=true` 自杀，logcat 是
  `QWalletToolFragmentActivity.doOnCreate` → `QPublicFragmentActivity.finish()`）。
  该 Activity 继承 `cooperation.qwallet.plugin.QWalletToolFragmentActivity`，自身和父类在
  `/tmp/c22.dump`（类在 `:51510` 与 `:51038`）里都没有 const-string，真正逻辑在
  `com.tencent.mobileqq.qwallet.home.QWalletHomeFragment`。
- **正解**：`QPublicFragmentActivity` 只认两个 extra（`/tmp/c7.dump` 该类在 `:223913`，
  const-string 只有 `public_fragment_class` 与 `public_fragment_window_feature`）：
  ```bash
  am start -n com.tencent.mobileqq/com.tencent.mobileqq.activity.QPublicFragmentActivity \
    --es public_fragment_class com.tencent.mobileqq.qwallet.home.QWalletHomeFragment
  ```
  真机实测打开完整「QQ钱包」页（待认证/余额/Q币/领福利 + 金融理财/游戏娱乐/生活服务/腾讯公益）。
- 实现：
  - `app/src/main/java/io/github/haperwu/modernqq/xposed/QqBridge.kt`：`fun openNativeWallet(): Boolean`
    （起 `QPublicFragmentActivity` + `putExtra("public_fragment_class", "com.tencent.mobileqq.qwallet.home.QWalletHomeFragment")`，
    优先 `lastResumedActivity`，退回 `appContext + FLAG_ACTIVITY_NEW_TASK`，日志 `openNativeWallet: launched via=…`）。
  - `AppDataSources.kt`：`ProfileEditSource` 重命名为 `interface HostPageSource { openNativeEditProfile(); openNativeWallet() }`，
    变量 `profileEditSource` → `hostPageSource`。
  - `UiHost.kt`：`AppDataSources.hostPageSource = QqHostPageSource()`（`QqHostPageSource` 实现两个方法，
    定义在 `object QqBridge` 外部）。
  - `ProfileMaterial.kt` / `ProfileMiuix.kt`：钱包行 `onClick` →
    `if (AppDataSources.hostPageSource?.openNativeWallet() != true) navigator.push(Route.Wallet)`。
- 真机：Miuix 与 Material 都点过「钱包」→ `QPublicFragmentActivity`，BACK 正常回 ModernQQ。

### 「编辑资料」直接跳宿主原生页（2026-12-05 21:15，已完成）

- 宿主原生编辑资料页 = `com.tencent.mobileqq.activity.FriendProfileMoreInfoActivity`（真机 `dumpsys activity activities`
  从 `FriendProfileCardActivity` 用 `resultCode=1022` 拉起时抓到的）。
- **零 extras 就能独立打开**（`am start -n com.tencent.mobileqq/.activity.FriendProfileMoreInfoActivity` 实测出图），
  不需要像旧 scheme 那样带 `uin`/`uid`。
- 页面内容：头像、签名、昵称、性别、生日、个性标签、精选照片、教育经历（大学/中学/小学）、公司 ——
  全部由 QQ 自己保存上传，**点「头像」进的是 `AIAvatarProfileThemeActivity`（AI 头像页），那里才是真正能改服务器头像的入口**。
  这条比我们自研上传靠谱得多，别再折腾 `setHeader`/QIPC。
- 实现：
  - `app/src/main/java/io/github/haperwu/modernqq/xposed/QqBridge.kt`：`fun openNativeEditProfile(): Boolean`
    用 `lastResumedActivity`（由 `UiHost` 挂载覆盖层时 `rememberHostActivity` 注入）`startActivity`，
    拿不到实例时退回 `appContext + FLAG_ACTIVITY_NEW_TASK`；日志 `openNativeEditProfile: launched via=…`。
  - `app/src/main/java/io/github/haperwu/modernqq/data/source/AppDataSources.kt`：新增
    `interface ProfileEditSource { fun openNativeEditProfile(): Boolean = false }` + `@Volatile var profileEditSource`。
  - `app/src/main/java/io/github/haperwu/modernqq/xposed/UiHost.kt`：
    `AppDataSources.profileEditSource = QqProfileEditSource()`。
  - `ProfileMaterial.kt` / `ProfileMiuix.kt`：`onEditClick` 改为
    `if (AppDataSources.profileEditSource?.openNativeEditProfile() != true) navigator.push(Route.EditProfile)` ——
    宿主形态跳原生页，独立 App 形态仍走我们自己的编辑资料页（`EditProfileMaterial/Miuix` 保留作回退）。

### 踩过的坑（已验证，别再重复）

> **换头像「真上传」整条路走不通（2026-12-05 结论，勿再重复尝试）**
>
> 1. **老 QIPC `CommonModule/set_avatar`**（`IQQAvatarIpcUpdateAvatarUtilsApi.setUserAvatar`）在 QQ 9.2.55 上恒回
>    `code: -10000, desc: file not exist`。10 种路径写法（`filesDir` / `getExternalFilesDir` / `cacheDir` /
>    `externalCacheDir` / `/sdcard/Pictures` / `/sdcard/DCIM/Camera`，带与不带 `file://`）全灭，耗时 5–70 ms、
>    报错完全一致 → 是服务端规则拒绝，不是文件路径问题。反编译证据：`/tmp/c17.dump` 里
>    `QQAvatarIpcUpdateAvatarUtilsApiImpl.callIpcSetAvatar` 组 `Bundle{"param_avatar_path", "PhotoConst.SYNCQZONE",
>    "param_need_crop_to_square"}` → `QIPCClientHelper…callServer("CommonModule","set_avatar",bundle,cb)`。
> 2. **NT 内核 `IKernelProfileService.setHeader(String, IOperateCallback)`** 看着是正解，但
>    `IKernelService.getProfileService()` 返回的实现类 `com.tencent.qqnt.kernel.api.impl.ProfileService` 是**混淆包装类**：
>    它既不实现 `IKernelProfileService`（直接 invoke 会抛 `IllegalArgumentException: Expected receiver of type
>    …IKernelProfileService, but got …ProfileService`），方法名也全混淆。按签名 `(String, String→IOperateCallback)`
>    在本类里**唯一**命中的 `x0` 其实是**改昵称**——`NTKernel` 日志明确写着
>    `[set profile]->info: ; nick: /sdcard/Pictures/modernqq_self_avatar.jpg`，也就是说拿它当上传
>    **会把 QQ 昵称写成文件路径**（本次已发生并已用同一方法改回 `Haper`，别重犯）。
> 3. **宿主自己的头像裁剪界面可以起**：`com.tencent.mobileqq.activity.photo.PhotoCropForPortraitActivity` +
>    extras `PhotoConst.SINGLE_PHOTO_PATH` / `PhotoConst.TARGET_PATH` / `PhotoConst.TARGET_WIDTH` /
>    `PhotoConst.TARGET_HEIGHT` / `PhotoConst.CLIP_WIDTH` / `PhotoConst.CLIP_HEIGHT` /
>    `PhotoConst.START_ACTIVITY_FOR_RESULT` 能拉起 QQ 自己的「移动和缩放」（截图 `/tmp/cr2s.png`），
>    点「完成」产出 199,175 B 的裁剪图 —— 但产物同样过不了上面两条上传入口。启动它需要宿主 `Activity` 实例
>    （`QqBridge.rememberHostActivity` 由 `UiHost` 挂载覆盖层时注入），否则报 `cropAvatar: no resumed activity`。
> 4. 结论：**头像只做本机生效**（`data/repository/SelfAvatar.kt`，复制到 `filesDir` + `SharedPreferences`）。
>    `QqBridge.setSelfAvatar` 保留为「恒返回 false」的入口 + 说明。真要上传，下一步应该找 `ProfileService`
>    混淆方法里真正的 `setHeader`（目前只有 28 个方法，其中 `(String, IOperateCallback)` 只有 `x0`，
>    说明 `setHeader` 可能根本不在这个 impl 上，需要找另一条 NT 上传链路，例如 `updateProfileData(String, byte[], cb)`）。

1. **模块装了完全不加载**：只 `compileOnly("io.github.libxposed:api")` 会静默丢弃。必须有 `service` 依赖带出的 `<provider io.github.libxposed.service.XposedProvider authorities="<applicationId>.XposedService">`。验证：`aapt2 dump xmltree --file AndroidManifest.xml <apk> | grep XposedProvider`。
2. **`am start` 起 QQ 拿不到注入**：OPPO AppQuickStart 预热进程绕过 Zygisk。必须让用户从桌面点开。（但 `am force-stop` 后 `am start` 在多数情况下可用，实测 13:36 那次成功。）
3. **`adb logcat -d -s ModernQQ:*` 返回 0 行**：该设备 `-s` 与 `-d` 组合不可靠，用 `grep -a ModernQQ`。日志缓冲小，必要时 `adb shell su -c "logcat -G 16M"`。
4. **`adb logcat -c` 报 `failed to clear the 'main,system,crash,kernel' logs.`**：不影响 `-d`。
5. **正则批量改名会吃掉包名后缀**：`(?<![\w])material3tim(?![\w])` 把 `com.material3tim` 变成 `com.modernqq`（`.` 不是词字符），必须补一遍 `com.modernqq → io.github.haperwu.modernqq`。
6. **换签名后不能覆盖安装**：`INSTALL_FAILED_UPDATE_INCOMPATIBLE`，先 `adb uninstall io.github.haperwu.modernqq`。
7. **`git push` 到 github.com 极不稳定**：`Failed to connect ... after 132580 ms`。可用参数见「常用命令」。
8. **dex 里 `grep -qx` 精确匹配会假阴性**：用宽松 `grep`（教训来源：一度误判 `SplashActivity` 不存在）。
9. **Qt/Kotlin 混淆名会变**：`api.impl.c` / `api.h` 这类单字母类名只能当「当前版本事实」，升级 QQ 必须重跑 `dexdump`。
10. **`insert or replace` 不清孤儿行**：python sqlite 默认 `foreign_keys=OFF`，改 db 后会留 `modules_state` / `scope` 孤儿，需手动删。
11. **`adb shell su -c 'grep -a xxx $L'` 变量会被主机展开**：外层单引号 + 转义。

### 当前已知 bug

- 1 个单聊会话无头像（`c2cAvatars=4/5`，疑似 uin 映射失败）。
- 群管理部分能力降级（`troop.h` 接口签名不符）。
- `QqBridge.kt:2948`、`:3494` 仍按混淆名找方法。
- `module.prop` 版本号滞后。
- `docs/screenshots/` 被 `.gitignore` 排除，README 无截图。

## 安装/运行/测试/构建命令

### 环境准备（一次性）

```bash
# JDK 21（系统只有 JRE 25，无 javac）
export JAVA_HOME=/home/haper/jdk/jdk-21.0.13.1+2     # 已写入 gradle.properties 的 org.gradle.java.home
# SDK 路径
echo "sdk.dir=/home/haper/android-sdk" > local.properties
```

### 构建

```bash
cd /home/haper/Documents/deepseek-harness/ModernQQ
./gradlew :app:assembleRelease --console=plain       # 约 1m10s
./gradlew :app:compileDebugKotlin --console=plain    # 只查编译
```

产物：`app/build/outputs/apk/release/app-release.apk`

### 安装 + 注册 + 重启（一键）

```bash
./tools/install_and_enable.sh                        # 默认序列号 3B157N001GB00000
./tools/install_and_enable.sh <serial>
```

脚本 6 步：检查 APK → `adb install -r` → `pm path` 取真实路径 → 拉 `modules_config.db`(+wal+shm) → `tools/lspd_enable.py` 写 `modules` / `modules_state` / `scope` → 推回单文件 db、删 `-wal/-shm` → `adb reboot` 等 `sys.boot_completed=1`。

### 快速迭代（不重启手机）

```bash
adb -s 3B157N001GB00000 install -r app/build/outputs/apk/release/app-release.apk
# 重装后 apk_path 变了，必须同步 db（否则框架按旧路径打开失败）
APK_PATH=$(adb -s 3B157N001GB00000 shell pm path io.github.haperwu.modernqq | head -1 | tr -d '\r' | sed 's/^package://')
adb -s 3B157N001GB00000 shell su -c "cp /data/adb/lspd/config/modules_config.db /data/local/tmp/m.db"
adb -s 3B157N001GB00000 pull /data/local/tmp/m.db /tmp/m.db
python3 -c "import sqlite3;c=sqlite3.connect('/tmp/m.db');c.execute(\"update modules set apk_path=? where module_pkg_name='io.github.haperwu.modernqq'\",('$APK_PATH',));c.commit()"
adb -s 3B157N001GB00000 push /tmp/m.db /data/local/tmp/m.db
adb -s 3B157N001GB00000 shell su -c "cp /data/local/tmp/m.db /data/adb/lspd/config/modules_config.db && rm -f /data/adb/lspd/config/modules_config.db-wal /data/adb/lspd/config/modules_config.db-shm /data/local/tmp/m.db*"
adb -s 3B157N001GB00000 shell am force-stop com.tencent.mobileqq
# 然后让用户从桌面点开 QQ（不要用 am start）
```

### 运行 / 取证

```bash
# 模块日志（TAG 统一 ModernQQ）
adb -s 3B157N001GB00000 logcat -d | grep -a ModernQQ | tail -40
adb -s 3B157N001GB00000 logcat -d | grep -aE "qqcompat|avatars=|conversations|host "

# LSPosed 侧日志
adb -s 3B157N001GB00000 shell su -c 'L=$(ls -t /data/adb/lspd/log/modules_*.log | head -1); grep -a modernqq $L'

# 挂载判定（根 FrameLayout 下是否有全屏 ComposeView）
adb -s 3B157N001GB00000 shell uiautomator dump /sdcard/ui.xml
adb -s 3B157N001GB00000 shell cat /sdcard/ui.xml | head -c 600

# 截图
adb -s 3B157N001GB00000 exec-out screencap -p > /tmp/shot.png
```

### 测试

**没有自动化测试**。项目约定：不模拟点击/手势，功能由用户实际操作验收 + logcat/截图取证。

### 发布

```bash
TOKEN=<github pat>
# 源码
git add -A && git commit -m "..."
git -c http.postBuffer=52428800 -c http.lowSpeedLimit=1000 -c http.lowSpeedTime=300 \
    push --force "https://x-access-token:$TOKEN@github.com/HaperWu/ModernQQ.git" main
# 两个仓库各建 release（tag 必须 <versionCode>-<versionName>）
# POST https://api.github.com/repos/{repo}/releases  {"tag_name":"2-0.1.1", ...}
# 上传资产
curl -X POST -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/vnd.android.package-archive" \
  "https://uploads.github.com/repos/{repo}/releases/{id}/assets?name=ModernQQ-v0.1.1.apk" \
  --data-binary @app/build/outputs/apk/release/app-release.apk
```

## 下一步最小任务（按优先级列 3 个）

1. **头像收尾**：确认 4/5 的单聊是哪个会话；在 `QqBridge.memberAvatarPath():2610` / `chatAvatarPath():2577` 里给「`peerUin==0` 且 `uinForUid()` 返回 0」的会话补一条兜底（例如 `IKernelProfileService` 取 uin，或识别服务号跳过）。改动仅限 `QqBridge.kt` 头像段 + 一条 `avatarCdn:` 日志。
2. **`module.prop` 版本对齐**：把 `version=0.1.0` / `versionCode=1` 改成与 `build.gradle.kts` 一致（0.1.1 / 2），避免 LSPosed 管理器显示旧版本号。文件：`app/src/main/resources/META-INF/xposed/module.prop`。
3. **Xposed 仓库 Description**：用户在 https://github.com/Xposed-Modules-Repo/io.github.haperwu.modernqq/settings 填 `ModernQQ`（API 权限不足，只能网页填；不填不会出现在模块列表）。

## 新 AI 开始前必读文件列表

1. `AGENTS.md` —— 工作规则
2. `HANDOFF.md`（本文件）
3. `TODO.md` / `DECISIONS.md`
4. `docs/QQ适配.md` —— QQ vs TIM 差异、升级检查清单、LSPosed 排障（**第 6 节尤其重要**）
5. `app/build.gradle.kts` —— 版本、签名、libxposed 三件套依赖
6. `app/src/main/java/io/github/haperwu/modernqq/xposed/QqCompat.kt` —— 兼容层怎么回退
7. `app/src/main/java/io/github/haperwu/modernqq/xposed/QqBridge.kt` 的**头像段**（`:2300-2640`）与 `loadRecentChats():3332` —— 最能体现 QQ 与 TIM 的差异
8. `app/src/main/java/io/github/haperwu/modernqq/data/source/AppDataSources.kt` —— UI 与宿主的数据契约
9. `tools/install_and_enable.sh` + `tools/lspd_enable.py` —— 装机链路

## 最近变更记录

| 提交 | 内容 |
|---|---|
| `a9c7138` | 0.1.2：聊天顶栏去「语音通话」按钮；顶栏「头像+名字」整组居中（Miuix / Material 双 UI）；超长名省略号；版本 0.1.1/2 → 0.1.2/3 |
| `934862d` | docs：记录 0.1.1 发布资产替换 |
| `0e2a8c7` | 0.1.1：补齐交接文档（HANDOFF/TODO/DECISIONS/AGENTS-detail）；`module.prop` 版本号 0.1.0/1 → 0.1.1/2；重打 release 并替换两个仓库的 `ModernQQ-v0.1.1.apk` |
| `a17f162` | 0.1.1：头像补 CDN 兜底（`avatarCdnPath`）+ 群头像 `forceDownloadGroupAvatar` 改用 `nativeAvatarService` |
| `928735b` | 0.1.1：`QqCompat.nativeAvatarService()` 走 `wrapperSession` 修头像链路；表情面板默认「表情」；版本 0.1.0→0.1.1 |
| `1e342fe` | 0.1.0 首个公开提交（253 文件 / 82,703 行），含改名、宿主层、数据桥、品牌资源 |
| `0097a5b` |  GitHub 侧 GPL-3.0 LICENSE 初始提交 |

发布：`3-0.1.2`（两仓库均有 `ModernQQ-v0.1.2.apk`，4,308,693 B，sha256 `cdd598b0eca5baca6b0579d33f6228d58be3ce6e25de3d4389180490ecc7cdcd`，APK 内 `module.prop` 为 `0.1.2`/`3`，签名 `CN=HaperWu, OU=ModernQQ`）。tag 指向提交 `a9c7138`。
历史发布：`2-0.1.1`（4,308,493 B，sha256 `d6d9da64…229c82`）。
