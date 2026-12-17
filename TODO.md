## 2026-12-18 VHAqq 0.9.11 待真机验收

- [x] 图片查看器退出停流量：历史扫描 `downloads=off` + 取消检查；映射副作用抑制（头像/ARK 预览/语音/视频缩略图/图片 URL/表情/红包）；退出即结束会话并断开在途 HTTP 原图下载；仅当前页按需拉原图、切页取消。
- [x] 按住说话浮层美化：渐变蒙层、渐变气泡+呼吸光晕+动态波形+计时条、悬浮胶囊按钮弹性放大/配色过渡/图标切换动画。
- [ ] 真机确认打开图片/查看所有图片退出后通知栏网络流量归零，日志无后续 `imageOriginal: http download` / `ark preview download` / `pttDownload` / `requested video thumb` / `getRichMediaElement` 请求（过滤 `ModernQQ` 搜 `imageViewer: end session`、`loadAllChatImages`、`downloads=off`）。
- [ ] 真机确认按住说话浮层观感、计时条、波形/气泡/胶囊动画与跨区手势手感（新布局下区域是否准确）。

## 2026-12-17 VHAqq 0.9.10 待真机验收

- [x] 按住说话浮层：顶部波形气泡 + 底部取消 / 滑到这里 转文字 / 松开 发送，按下跨区松手震动反馈，Material/Miuix 共用 `VoiceRecordOverlay` 与 `rememberVoiceHoldModifier`。
- [x] 语音转文字：滑到「转文字」松手走 `stopVoiceRecordAsText` → 内核 `translatePtt2Text` → 发文字并撤回语音，失败保留语音（日志 `voice2text:`）。
- [x] 直接点击聊天视频改为打开图片/视频混合查看器并定位到该视频页，可左右滑动切换相邻图片/视频。
- [ ] 真机确认按住说话浮层布局/震动/跨区手感，以及 QQ 9.3.75 上 `translatePtt2Text` 转文字是否可用（失败时是否保留原语音）。
- [ ] 真机确认直接点击视频进入混合查看器后左右滑动、封面显示与点击播放正常。

## 2026-12-17 VHAqq 0.9.9 待真机验收

- [x] 语音输入栏 QQ 风格：普通模式麦克风按钮切换「按住 说话」模式（键盘图标切回），按住说话/松开发送/取消丢弃，左右双 UI 同步。
- [x] 会话列表 [无消息] 兜底：abstract 为空时后台 `getAioFirstViewLatestMsgs` 取最新消息摘要（灰条/系统通知也能显示）并刷新。
- [ ] 真机确认语音模式切换/按住说话手感，以及水花提示会话列表摘要刷新（日志 `previewFetch:`）。

## 2026-12-17 VHAqq 0.9.8 待真机验收

- [x] 历史图片完整列表：改走 `loadOlderMessages` 分页链路，打开查看器自动向上翻全部历史。
- [x] 图片/视频混合列表：左右滑动与九宫格均包含视频，视频缩略图带播放角标，点击/播放跳 `Route.ChatVideo`。
- [ ] 真机确认历史视频缩略图下载/播放与翻页定位（日志 `loadAllChatImages(...): total=.. images=.. videos=..`）。

## 2026-12-17 VHAqq 0.9.7 待真机验收

- [x] 图标重绘：紫蓝渐变背景 + 白色聊天气泡 + VH 字母（自适应/单色/启动页图标）。
- [x] 0.9.6 修复已同步发布到两个仓库（源码仓库 + Xposed 仓库均含 `22-0.9.6` APK Release）。
- [ ] 真机确认新图标在各桌面主题（含 Android 13+ 主题图标）下显示正常。

## 2026-12-17 VHAqq 0.9.6 待真机验收

- [x] 入群灰条（JSON busiId=51）：`jsonGrayTipText` 解析 items[].txt/nm，显示「xxx加入了群聊」而不是「[系统消息]」。
- [x] QQ 邮箱提醒卡片（com.tencent.template.public / mail）：补充跳转字段并兜底 `https://mail.qq.com/`。
- [ ] 真机确认邮箱卡片实际 ARK JSON 是否带专用跳转字段（若兜底只能打开邮箱首页，需按日志 `ark element: app=... jump=...` 再精确适配）。

## 2026-12-17 VHAqq 追加修改待真机验收

- [x] 图片查看器历史图片：`ChatImageScreen` 启动时调 `MessageSource.loadAllChatImages` 翻完整历史图片（日志 `loadAllChatImages`），合并前置并保持当前页；**待真机验证** 超长历史/多图会话。
- [x] 语音改为「按住说话，松开发送」（Material/Miuix 双端 mic 按钮 press 手势）；**待真机验证** 长按/松手/取消手感。
- [x] 返回动画：旧式返回合成事件 progress 1→0，NavDisplay 播放退出过渡；**待真机验证** 全面屏手势返回是否已有过渡动画。
- [x] 移除「进入原生 QQ 页面」入口（我的页 Material/Miuix）。
- [x] 关于页：VHAqq 名称、基于 HaperWu/ModernQQ 说明、原项目/上游/本仓库 GitHub 三个入口。
- [x] 包名/模块名：`io.github.vahuaer.vahqq` / VHAqq，versionCode 21 / 0.9.5。

## 2026-12-17 修复待真机验收（issue #1/#2/#3/#6/#7 + 取消示例页面）

- [x] 重复推送：已删除模块自建通知（`QqBridge` 通知段）；待确认 QQ/HMS 原生推送仍正常。
- [x] 相册 QQ 编辑器：`QqBridge.startNativeImageEdit` + `PickedImagesEditDialog`；**待真机验证** `IAELaunchEditPic.startEditPic` 在 QQ 9.2.x/9.3.x 返回结果路径（onActivityResult / onNewIntent 两条都已接）。若编辑器返回方式不同，看日志 `imageEdit:`。
- [x] 预测性返回默认开启（`enable_predictive_back=true`），旧安装用户如模块设置里曾保存 false 需手动打开。
- [x] 相机临时照片/视频自动删除（复制成功后删 MediaStore 条目）。
- [x] 三方 ARK 卡片：跨 meta 候选收集字段 + `openArkCard`（JumpActivity 优先处理小程序/mqqapi，普通链接走 Custom Tabs）。
- [x] 聊天图片左右滑动切换 + 顶栏九宫格「聊天图片」列表。
- [x] 语音录制改为应用内 `MediaRecorder`（点麦克风开始/再点结束并发送）；**待真机验证** 录音权限与 silk 转码发送（日志 `voiceRecord: in-app ...`）。
- [x] 聊天页返回：补 hook SplashActivity 继承链 `onBackPressed` + 根级 NavigationBackHandler + 150ms 去重；**待真机验证**。
- [x] 超长/超宽图放大清晰度：区域解码（`BitmapRegionDecoder`）+ 动态最大缩放；**待真机用 1080×20000 长图/20000×1080 宽图验收**。
- [x] 取消「示例页面」页面预览功能（删 Samples 页面与入口）。
- 剩余风险：本机无真机 adb，无法验证 QQ 宿主内反射调用（QQ 编辑器、MediaRecorder 权限、返回键 hook）与系统预测性返回动画，需装机后按 logcat 关键字 `imageEdit:` / `voiceRecord:` / `predictive back` / `platformBackInvoked` 复核。

## 语音（进行中）

- 已修：QQ 9.2.55 的两个入口变更 —— 播放方法 `A(String,int)` → `z(String,int)`（fallback `v`/`u`，封装在 `QqBridge.invokePlay`）；设备 helper 初始化 `L()` 不存在导致 `audioplayer.e` 为 null → 新增 `ensureVoiceDevice()`（实测 `H()` 生效）。
- 已验：播放 / 暂停 / 继续 / 拖动 seek 全部 ok（`voicePlay ok=true via=z`、`voicePause positionMs=520`、`voiceResume ok=true`、`voiceSeek positionMs=1361`），FATAL 0。
- 已验（04:08）：短语音 2" amr、长语音 12" mp3 播放；暂停（11219ms）、续播（11219ms）、seek（11460ms）；录制→发送（录音笔 12s → 会话出现 12" 语音条，落 `.mp3`）。
- 验收（04:10）：11 项通过（短/长播放、暂停、续播、seek、切条、播完复位、听筒扬声器切换、连点去重、离开页面释放、录制发送），3 项未覆盖（`.silk` 样本、接收分支、独立 App）。
- 已验（08:16）：`.silk`（真样本，`codecsilk` + `via=z` 成功）与**接收分支**（对方 1" amr，`voice map` 映射 + 播放成功）。
- 新发现缺口：本账号在**另一台设备**发出的语音，我们界面渲染成文本气泡「[语音] 1"」，不是语音条。
- 未验：（对方发来的语音：群里那两条不在解析范围，`ptt/` 无文件，无样本可点；代码路径 `requestPttDownload` 存在但未实证）、听筒/扬声器切换的实际听感、`VOICE_PROBE` 探针未删。

## 「+1」同步（进行中）

- 已完成：`data/repository/PlusOneSync.kt` 的同步骨架（幂等键 MD5(chatId|msgId|action)、`PlusOneOutbox` 队列、`resolveConflict` 时间戳优先且 Unmark 兜底胜出、`PushOutcome` 四态 + Unavailable/Failed 保留队列）；`PlusOneMarks.unmark`；`ChatDetailScreen` 接入 `record` + ON_RESUME `flush`。
- 未接：真实 `PlusOneTransport`（QQ 未开放写服务端的 +1/表情回应接口，`sendPlusOne` 只是本地重发/转发）；接上后只需实现 `push/pull` 并赋值给 `PlusOneSync.transport`。
- 未验证：`Unmark` 撤销路径、`pullAndMerge` 冲突合并（需要真实 transport 才能跑）。
- UI 缺口：没有「取消 +1」入口，撤销路径目前只有代码没有入口。

- [x] 宽屏「侧边栏风格」（Sidebar Style：Original / Glass）—— 设置页新增行 + `NavigationRailGlass`，宽屏真机验证通过（`wm density 150`）。
- [ ] 红包：单聊（`recv_type=1`）分支与「红包是否真的发到当前会话」未验证；本机只能在群里看到「拼手气+个数」形态（2026-12-06 16:05）
- [ ] 分享屏幕：`ScreenShareCtrl.n(long, AVActivity)` 未在对端接通的真实通话里验证过；本机只能拨号、无人接听（2026-12-06 15:52）
- [x] 位置消息改成原生 Ark 格式（2026-12-11 23:30）：`sendLocationMessage` 现在构造 `app=com.tencent.map` / `view=LocationShare` 的 Ark（结构照抄原生样本），不再用 `ShareLocationElement`；解析侧识别同一结构渲染成「📍 地点 / 地址」并保留坐标供点击开图。真机发到群 `1136847965` 已成功
      - 外观（2026-12-11 23:59）：卡片改成白底「地点名 + 地址 + 地图缩略图」，缩略图来自宿主 `QQMapActivity` 在 `:map` 进程里的 `PixelCopy` 截图缓存；未做：原生端这条 Ark 外观未截图确认
- [ ] 名片卡片在本 App 内的样式还可以更接近 QQ（当前是通用的蓝色 Ark 卡片），点击卡片未处理跳转（2026-12-06 15:05）
- [ ] 转账：面板入口已加，但 QQ 9.2.55 的 `IToPayManager.sendTopay/topay` 调用成功无 UI，当前落到原生钱包首页；若要直达聊天转账页需继续找参数或换接口（2026-12-06 14:05）
- [x] **原生界面模式下按返回直接回桌面**（2026-12-06 01:53 复测通过，**当前构建不复现**）
      - 现象：进原生 QQ → 打开一个会话 → 按返回 → 整任务退到后台（看到桌面），而不是回到原生消息列表。
      - 已确认：原生聊天页不是独立 Activity（`dumpsys activity activities` 里 `SplashActivity tNNN sz=1`，只有这一个 Activity），是 `SplashActivity` 内的 Fragment 页面。
      - 已确认：我们自己的 Compose 界面里「聊天页返回 → 回到列表」是正常的（logcat `platformBackInvoked handled=true`），问题只在 `UiHost.isNativeUiMode()`。
      - 试过但无效：① `platformBackInvoked` 里改调 `activity.onBackPressed()`（会走到 `SplashActivity.doOnBackPressed` → `finish()`，整任务关闭）；② 合成 `dispatchKeyEvent(ACTION_DOWN/UP, KEYCODE_BACK)`；③ 切原生时 `unregisterPredictiveBack`；④ 切原生时把 decorView 的 `ViewTreeOnBackPressedDispatcherOwner` 换回 Activity。
      - **stock 对照已完成**：把本模块在 LSPosed 里 `enabled=0`，同样「原生列表 → 会话 → 返回」停在 `SplashActivity`（正常回列表）→ 确认**是本模块注入导致的回归**，不是 QQ 自身行为。
      - **已定位的硬事实**（临时日志 `backDiag`）：返回时只出现一条 `backDiag: doOnKeyDown passthrough native=true result=true finishing=false`，`AppActivity.onBackPressed` 一次都没走到；随后 `dumpsys activity activities` 里 **QQ 任务/Activity 全没了**（`SplashActivity` 被真正 finish，不是退后台）。
      - **已排除的假设**：① owner 拆分（生命周期类留 decor、返回/导航事件类只挂我们 ComposeView）——仍回桌面；② 切原生时把 ComposeView 从 decor `removeView` 彻底摘掉——仍回桌面；③ 只挂 decor 的 lifecycle owner 会导致宿主首帧崩（`ViewTreeLifecycleOwner not found from DecorView`，QQ 自己的 `o0.onAttachedToWindow` 要用），所以 decor 上那三个 owner 不能摘。
      - 当前状态：`UiHost.kt` 已回退到实验前版本（`git checkout HEAD --`），只保留 `HostOwners.platformBackInvoked` 里「native 模式不 moveTaskToBack」的守卫与 `QqUiHook` 的 `backDiag` 诊断日志（都是临时/待清理）。
      - 复测（2026-12-06 01:53）：干净冷启动后「我的 → 进入原生 QQ 页面 → 进会话 → BACK」，好友/群/冷启动共 5 次，`topResumedActivity` 都停在 `SplashActivity`，截图落在原生消息列表，**不再退到桌面**；我们的 Compose 界面返回也正常。
      - 期间加过 `Activity.finish()` 诊断 hook：返回时**根本没触发 finish()**；去掉 hook 复测行为不变 → 不是 hook 掩盖。
      - `backDiag` 临时日志已删；保留 `HostOwners.platformBackInvoked()` 的 native 守卫。
      - 若再复现：hook `MainFragment` / `SplashActivity.doOnBackPressed` 打点，并与 stock（`enabled=0`）对比。

# TODO
- [x] 图片 / 视频详情页补齐 Miuix 版本（2026-12-12 16:40）：都按「Screen 持状态 + Material/Miuix 只渲染」拆成三文件；图片页两套 UI 外观一致，视频页 Miuix 用 `MiuixIcons` + Miuix `Slider` + 文字「全屏/退出全屏」（图标集没有 Fullscreen）。真机两套均验证通过
      - 顺带修掉两个真 bug：① 视频页黑底失效（`VideoView` 的 `SurfaceView` 打洞透出下层）→ `holder.setFormat(PixelFormat.OPAQUE)` + `setBackgroundColor(BLACK)`；② 视频播不出来（`setVideoPath` 把无 scheme 的绝对路径当 content URI → `No content provider`）→ 本地文件改走 `setVideoURI(Uri.fromFile(file))`
      - 剩余：Miuix 图标集（156 个）没有 `Fullscreen`/`FullscreenExit`，全屏切换暂时只能用文字按钮；等图标集补齐再换成图标
- [ ] 视频页「保存视频」在两套 UI 下的相册落盘未逐一验证（本轮只验证了播放与全屏切换）
- [x] 「我的文件」行右侧 ⋮ 真菜单（2026-12-12 15:05）：四项「打开 / 转发 / 查看来源聊天 / 复制文件名」，Material 用 `OffsetAnchoredExpressiveMenu`、Miuix 用 `GlassMenuState`+`GlassMenuHost`；`Forward`/`Locate` 仅在条目带 `chatId`+`msgId` 时出现（60 天前老条目没有来源信息）；两套 UI 真机均验证通过
- [x] 用户资料页：备注合并成一个可点框（2026-12-06 12:47）
- [x] 用户资料页「分组」写入：改用内核真实 categoryId（`setBuddyCategory`）已实测生效；「特别关心」(9999) 是虚拟组，写不进，已在选择器里隐藏（2026-12-06 13:16）

- [x] 号码/QQ 号操作面板：Miuix 下改玻璃对话框；「找人/群」跳原生搜索页并预填（2026-12-06 12:22）

- [x] 分组页点击展开、点成员进资料页、成员显示真实头像（2026-12-06 11:40）

- [x] 发布 0.4.0（2026-12-06 11:26）：versionCode 8，APK sha256 `41be6668…1ffef`，tag `8-0.4.0`，两仓库 release 已上传

- [x] 标签改成 QQ 原生分组（2026-12-06 11:22）：数据走 `BuddyService.getBuddyListFromCache` 的 `BuddyListCategory`，分组页只读，Miuix 下弹层改 `GlassDialog`

- [x] 服务页点任意服务都弹 Toast（2026-12-06 11:02）：`ServicesMaterial/Miuix` 的 `showComingSoon` 包装先弹 toast 再打开，已删除；兜底文案改 `services_open_failed`

- [x] 用户资料页「标签」可编辑（2026-12-06 10:57）：`TagEditorDialog` 勾选/新建，与标签页共用 `ContactTags` 本地存储
  - 已知小瑕疵：对话框是 Material `AlertDialog`，Miuix 风格下外观不统一

- [x] 「频道」显示宿主真实头像（2026-12-06 10:48）：`IGPSService.getGuildAvatarUrl` + 本地缓存，列表与「我的频道」页均生效
- [x] 「我的关联QQ账号」头像：按 `ISubAccountApi.getAllSubAccountInfo()` 首个子账号 uin 取头像；本机 0 条绑定 → 仍是图标

- [x] 「新的朋友」补完（2026-12-06 10:27）：添加好友 → 原生 `AddContactsActivity`；申请行点击 → `Route.ContactDetail(uid/uin)`
  - 列表数据本来就是宿主真实数据（`getBuddyReq` + `OidbSvc.0xd69`），本机 0 条待处理申请 → 显示空态
  - 待验证：接受/拒绝（`approveFriendRequest`）需要真实待处理申请

- [x] 联系人「频道」= 我加入的频道（2026-12-06 10:22）：`QqBridge.loadJoinedGuilds()`（GPS `getGuildList()`）+ `Route.MyGuilds` 列表页（Material/Miuix），点行进原生频道页
- [ ] 可选：频道行头像还是本地 `guild` 图标（`GProGuildInfo` 只给 `getAvatarSeq():long`，要显示真实头像得再调 `getGuildAvatarUrl`）

- [x] 标签功能（2026-12-06 10:05）：QQ 9.2.55 原生无标签、内核无读接口 → 做成本地标签
  - `data/repository/ContactTags.kt`（prefs `modernqq_contact_tags`，`id \t name \t ids`）+ `TagsScreen` 状态宿主
  - 新建 / 点卡片选成员（真实联系人）/ 长按重命名·删除；Material + Miuix 两套 UI 同步
  - 真机验证通过，重启后标签保留，FATAL 0

- [x] 联系人页「公众号」改成「频道」并接宿主原生（2026-12-06 02:09）
  - `contacts_guild` + `ContactQuickEntry(hostPage = true)`；`HostPageSource.openNativeGuildHome()` + `QqBridge.openNativeGuildHome()`。
  - 用 `IGuildMainFrameApi.gotoGuildTab(Context, 1, Bundle())` 切到频道 tab（0 消息/1 频道/2 联系人/3 动态）；失败回落频道会话页。
  - 关键：先 `switchToNativeUi()` 再切 tab，否则切换被我们自己的 Compose 覆盖层挡住。
  - 真机 Material / Miuix 均进入原生频道 tab；`Route.OfficialAccounts` 已无入口（代码保留）。

- [x] 我的 → 服务：12 个格子接到宿主原生页面（2026-12-06 01:45）
  - `HostPageSource.openNativeService(icon)` + `QqBridge.openNativeService`：钱包走原生钱包页，其余走 `QQBrowserActivity` + url（vip/game/mail/chong/maoyan/qunar/pay/docs/meeting/weiyun/kf）。
  - `ServicesScreen.onOpenService` 派发；`ServicesMaterial/Miuix` 的格子 `onClick` 改成 `(ServiceEntry) -> Unit`。
  - 真机 12 项逐条验证；`life.qq.com`、`ti.qq.com`、`mqq.qq.com` 不可用已替换。
  - 未 commit（等下次发版一起）。

- [x] 发布 0.3.0（2026-12-06 01:34）
  - `versionCode 7` / `0.3.0`；APK 4,318,229 B，sha256 `9c72ed5bf5e0cbe577951da0f7306a5969d0088894eafc9c97323e4797d78604`；提交 `b3ed2d7` + tag `7-0.3.0`，两仓库 release 均有资产。

- [x] 联系人页右上角图标 → 宿主原生「找人 / 找群」（2026-12-06 01:32）
  - `ContactsPager.onAddContact` → `HostPageSource.openNativeAddContact()`（`AddContactsActivity`），失败回退 `Route.AddFriend`。
  - 真机打开原生找人/找群页，`launched via=SplashActivity`。

- [x] 「腾讯QQ频道」「我的关联QQ账号」恢复图标（2026-12-06 01:22）
  - `ChatAvatar` 新增 `avatarIcon`（`"guild"`→`Icons.Filled.Forum`、`"associated"`→`Icons.Filled.Link`），`ChatItem.avatarIcon` + `mapRecentContact` 赋值 + 两套列表行透传。
  - 真机 Material / Miuix 两套均显示图标，FATAL 0。

- [x] 频道显示真实频道名 + 「频道」「我的关联QQ账号」点击进宿主原页面（2026-12-06 00:42）
  - 频道名：`guild.util.bf.f()` → `IGPSService.getGuildInfo(String)` → `IGProGuildInfo.getGuildName()`（内核没有频道资料），失败回退 `getGuildService().getGuildInfoFromCache`。
  - 点击：`ChatPager.onOpenChat` 分流，`tim_16_*` → `gotoConversationGuild(Context, JumpGuildParam(guildId, ""))`；`tim_131_9992` → `AssociatedAccountActivity`。
  - 踩坑：`gotoGuild(Context, BaseGuildShareParam)` 不可用（`BaseGuildShareParam` 无无参构造）。
  - 真机：频道页 / 关联账号页均正常打开，FATAL 0。

- [x] 聊天信息页名字过长自动滚动（2026-12-06 00:26）
  - `ChatInfoMaterial.kt` / `ChatInfoMiuix.kt` 的名字 `Text`：`overflow=Clip` + `softWrap=false` + `Modifier.basicMarquee()`（溢出才滚）。
  - 真机：长名群（1136847965）聊天信息页连拍 3 帧，Material 与 Miuix 名字都在左右移动。

- [x] 发布 0.2.1（2026-12-06 00:18）
  - `versionCode 6` / `versionName 0.2.1`；APK 4,315,181 B，sha256 `c5d28e8e1d28da7ea3203aa97e464f5ee8d59a138973d753a186c351e90df671`。
  - 提交 `3ce5247` + tag `6-0.2.1`；两仓库 release 均已上传 `ModernQQ-v0.2.1.apk`（下载复算一致）。

- [x] 「QQ频道」「我的关联QQ账号」不再显示「QQ用户(0)」（2026-12-06 00:07）
  - 根因：`mapRecentContact` 标题兜底 `QQ用户($peerUin)`，而 chatType=16（频道）/ 131（关联账号）的 peerUin 恒为 0。
  - 修法：`associatedAccountUid = 9992L` → 「我的关联QQ账号」；`chatType == 16` → `guildNameOf()` 取频道名、取不到回退「频道」；兜底改 `peerUin > 0 ? QQ用户(n) : 会话`。
  - 真机：频道行显示「频道」、「我的关联QQ账号」正常；临时 `recentDebug` 日志已删。
  - 遗留：频道行还没显示真实频道名（`guildNameOf` 同步取 `getGuildInfoFromCache` 目前拿不到，等内核缓存后再说）。

- [x] 「加号 → 创建群聊」不再报「群创建失败」（2026-12-05 23:57）
  - 修 `createGroupByBean` 回调：`com.tencent.qqnt.troop.b` 只有 `onResult(int,String,String,boolean)`，之前拦错了方法名所以永远超时。
  - 内核两条路仍不可用：带成员 → `1006`；去掉成员 → `code=2 服务器忙`（原生页同样参数 `errCode:0`，推测缺 `refreshCreateInfo` 的服务端配置）。
  - 定案：+ 菜单改走宿主原生建群页 `QRoute.api(ITroopCreatePage).launchCreatePage(Activity)`（`QqBridge.openNativeCreateGroup()` + `HostPageSource.openNativeCreateGroup()`）。
  - 真机：原生建群页正常拉起，选 2 人创建成功（群号 1136847965，测试群）。

- [x] 本机改过的他人头像在「消息」「联系人」列表生效（2026-12-05 23:32）
  - `ContactAvatar` 加 `uidKeyOf` / `pick`（`tim_(数字|friend|group)_` → uid），save 同时写原 id 与 uid 两个键，老数据在 `ensureLoaded` 里补 uid 键。
  - 新增 `ui/component/ContactAvatarPath.kt` 的 `rememberContactAvatarPath(id, fallback)`，会话行 ×2 + 联系人行 ×2 接入。
  - **踩坑**：保存文件名固定时换图不刷新（Compose 按路径缓存图片）；改成带时间戳的文件名并删旧图。
  - 真机验证：Haper 改洋红 → 消息列表 + 联系人列表同时变，重启保持。

- [x] 修「长按改他人头像」的 Toast 文案（2026-12-05 23:12）
  - 原来误用预览下载的 `chat_avatar_saved`「头像已保存到相册」；新增 `chat_contact_avatar_saved` / `_failed`，两套 UI 改指向；真机验证通过。

- [x] 消息里的号码识别 + 四项操作（2026-12-05 22:57）
  - 桥接不用改：号码直接从消息文本里正则识别。
  - `ui/screen/chat/LinkText.kt`：新增 `LinkSpanKind { URL, MENTION, QQ, PHONE }`；`linkifyContent` 加 `numberColor` / `onNumber`；`PhoneRegex = (?<!\d)(?:\+?86[-\s]?)?(?:1[3-9]\d{9}|0\d{2,3}[-\s]?\d{7,8})(?!\d)`、`QqNumberRegex = (?<!\d)[1-9]\d{4,11}(?!\d)`，先电话后 QQ，跳过与 URL/@ 重叠的片段；数字带下划线提示可点。
  - 新增 `ui/screen/chat/NumberActionSheet.kt`：Dialog 面板，四项 = 复制 / 呼叫（`ACTION_DIAL tel:`，仅电话）/ 添加到手机通讯录（`ACTION_INSERT` + `ContactsContract.Intents.Insert.PHONE`，仅电话）/ 找人/群（`Route.GlobalSearch(number)`）。
  - `Route.GlobalSearch` 从 `data object` 改成 `data class GlobalSearch(val keyword: String = "")`；`ModernQQRoot` 传 `key.keyword`；`GlobalSearchScreen(initialKeyword: String = "")`。
  - 两套气泡都接入（`TextBubbleMaterial` / `TextBubbleMiuix`），`userId` 判定沿用 `message.atList`。**注意**：纯文字消息走的是 `TextBubble*`；带真实图片的走 `MultiPartBubble*`（那里的 `linkifyContent` 还没传 mention/number 参数，属已知缺口）。
  - 真机（Material）：`tel13800138000qq123456789` 里 `13800138000` 与 `123456789` 均着色（采样像素 `#BBDEFB`）；点号码弹出面板，标题为号码本身，四项齐全；点「找人/群」跳到全局搜索并预填号码、命中该消息。
  - strings 新增 `chat_number_copied / copy / call / add_contact / find / action_failed / add_contact_failed`。


- [x] 消息里 `@某人` 标蓝 + 点击跳资料页（2026-12-05 22:47）
  - 模型 `ChatAt` / `ChatMessage.atList`；桥接 `collectAtList` 从 TextElement 取 `atType` + `atNtUid`。
  - `linkifyContent` 支持 mention（先按 `atList` 原文精确匹配带空格的昵称，正则兜底）。
  - 新增 `openMentionProfile`：有 uid 直接跳 `Route.ContactDetail`，无 uid 再查群成员。
  - 踩坑：只按昵称匹配会失败（`@花开富贵`），必须用元素里的 uid；ADB 点击要落在蓝色文字上。
  - 遗留：Miuix 侧代码与 Material 完全同源（同一个 `linkifyContent` + `openMentionProfile`），本轮真机只在 Material 上复核过。

## 正在进行

（无。上一轮「换头像真上传」已结案，见下。）

## 结论：换头像真上传走不通（2026-12-05）
- 老 QIPC `CommonModule/set_avatar` 恒回 `code: -10000, desc: file not exist`（10 种路径写法全灭）。
- NT 内核 `IKernelProfileService.setHeader` 拿不到：`getProfileService()` 返回的 `ProfileService` 是混淆包装类，
  按签名唯一命中的 `x0` 实际是改昵称（曾把昵称写成文件路径，已改回 `Haper`）。
- QQ 自己的裁剪界面能起但产物同样过不了上传。
- 已落地：头像**仅本机生效**（编辑资料页「头像」卡片 → 系统图片选择器 → `SelfAvatar`，各页 `collectAsState` 跟图）；上传入口 `QqBridge.setSelfAvatar` 保留为恒 false 占位 + 说明。
- 详细证据与下一步建议见 `HANDOFF.md`「换头像『真上传』整条路走不通」。

## 已完成：编辑资料跳宿主原生页（2026-12-05 21:15）
- ✅ 「我的」页「编辑资料」按钮 → 直接打开 `com.tencent.mobileqq.activity.FriendProfileMoreInfoActivity`（零 extras）。
- ✅ 拿不到宿主 Activity 时退回 `appContext + FLAG_ACTIVITY_NEW_TASK`；独立 App 形态仍走自研的 `EditProfileMaterial/Miuix`。
- 备注：原生页里点「头像」进 `AIAvatarProfileThemeActivity`，**那才是真正能改服务器头像的入口**；自研上传（`setHeader`/QIPC）已确认走不通，见上。

## 已完成：钱包跳宿主原生页（2026-12-05 21:25）
- ✅ 「我的」页「钱包」→ `QPublicFragmentActivity` + `public_fragment_class=com.tencent.mobileqq.qwallet.home.QWalletHomeFragment`，直接打开完整 QQ钱包页。
- ⚠️ 直接起 `com.tencent.biz.TenpayActivity` 会立刻自杀（`QWalletToolFragmentActivity.doOnCreate` 缺 fragment 参数后 `finish()`），别再试。
- 数据源：`HostPageSource.openNativeWallet()`（原 `ProfileEditSource` 已重命名合并）。

## 已完成：「我的文件」不再闪示例数据（2026-12-05 21:29）
- ✅ `FilesMaterial.kt` / `FilesMiuix.kt` 初始值按 `AppDataSources.myFilesSource != null` 分流：宿主形态从第一帧就是真数据（`storage` 初始 `null` + `loading` 标记，空态只在 `!loading && files.isEmpty()` 时显示）。
- 真机 Material / Miuix 均抓帧确认无假数据闪现。

## 已完成：群成员宫格可直接进用户资料（2026-12-05 21:40）
- ✅ 聊天信息页群成员宫格：点任意成员头像/名字 → 该成员的用户资料页（`Route.ContactDetail(contactId="", chatId, uid, uin)`）。
- 修法：`MemberItemMaterial/Miuix` 自己加 `clickable` 消费点击（原来会冒泡到整卡的「查看全部成员」）；`ChatInfoScreen` 新增 `onOpenMemberProfile` 透传两套 UI。
- 真机 Material / Miuix 均验证通过，「查看全部 N 位成员」行为不变。

## 已完成：「我的」页长按头像换本地头像（2026-12-05 21:50）
- ✅ `ProfileHeaderMaterial` / `ProfileHeaderMiuix`：头像套 `Box` + `combinedClickable(onLongClick = 打开系统选图)` → `SelfAvatar.save` → 本机立即生效 + Toast。
- ⚠️ 踩坑：`Box` 上加 `.clip(CircleShape)` 会把头像外的**在线绿点**裁掉，已去掉 clip。
- 真机验证：长按 → `PhotoPickerActivity` → 选图 → 头像更换且绿点完整。

## 已完成：通话记录按时间正确插入（2026-12-05 22:00）
- ✅ 根因：通话消息 `getMsgSeq()` = 0 → `sortTime` 退化成雪花 `msgId`，被排到列表末尾。
- ✅ 修法：`QqBridge` 里 4 处展示排序改 `compareBy({ it.timeMillis }, { it.sortTime })`；分页游标改用真实 `message.seq`。
- 真机 HaHa 单聊顺序已与原生一致（16:17 → 17:12 → 18:55 → 19:18）。临时 `DEBUG_ORDER` 日志已删。

## 已完成：0.2.0 发版（2026-12-05 22:03）
- ✅ versionCode 5 / versionName 0.2.0；module.prop 同步。
- 内容：移除我的收藏、我的文件接真数据且不闪示例、编辑资料/钱包跳原生页、群成员宫格进资料页、长按我的头像换本地头像、通话记录排序修复。

## 已完成：聊天信息页头像预览 + 长按下载（2026-12-05 22:23）
- ✅ 单聊聊天信息页点头像 → 全屏预览（`ChatInfoAvatarPreview` 共享组件，两套 UI 都接）。
- ✅ 预览内长按头像 → 保存到 `Pictures/ModernQQ`（API 29+ 走 MediaStore），Toast 提示。
- 群聊有管理权限时仍走「更换群头像」，行为不变。
- 坑：QQ 头像缓存名常是 `xxx.0`，扩展名要白名单兜底成 `jpg`，否则存成 `.0.jpg`。

## 已完成：长按他人头像 → 本机改他人头像（2026-12-05 22:34）
- ✅ 新增 `data/repository/ContactAvatar.kt`（chatId → 本地图片，SharedPreferences 行格式 + StateFlow）。
- ✅ 聊天信息页长按头像选图 → 本页 + 聊天页顶栏都换图；重启后仍在。
- 群聊不受影响（仍走「更换群头像」）。
- 待办：会话列表行还没用这层覆盖（仍显示宿主原头像）。

## 待办

（按优先级）

0. **设备覆盖安装新 APK**（最高优先，当前设备装的是坏包）
   - 设备 `3B157N001GB00000` 上仍是 sha256 `24061eab…`，`module.prop` 为 `0.1.0`/`1`
   - 命令：`./tools/install_and_enable.sh`（或 `adb -s 3B157N001GB00000 install -r app/build/outputs/apk/release/app-release.apk`）
   - 装完在 LSPosed 管理器里确认显示 `0.1.1 (2)`，再重启 QQ 验证模块仍加载

1. ~~**补最后 1 个单聊头像**~~ ✅ 无需修（2026-12-05 14:15 结案）
   - 原判断 `c2cAvatars=4/5` 是会话数统计口径差异；实机日志已变 `avatars=6, c2cAvatars=5/6`（7 条会话，含 1 个群）
   - 唯一占位「QQ用户(0)」经用户确认为本机确实没有该会话头像（我的关联QQ账号），不是桥接问题
   - 结论：头像链路 `chatAvatarPath():2577` / `uinForUid():2514` 无需改动

2. ~~**`module.prop` 版本号对齐**~~ ✅ 已完成
   - `app/src/main/resources/META-INF/xposed/module.prop` 已改为 `version=0.1.1` / `versionCode=2`，与 `app/build.gradle.kts:84-85` 一致
   - ⚠️ 但 `module.prop` 只影响**新打的包**；旧 release 资产里打包的仍是 0.1.0，见上方「正在进行」第 3 项

3. **Xposed 仓库 Description（只能用户在网页填）**
   - https://github.com/Xposed-Modules-Repo/io.github.haperwu.modernqq/settings
   - 填 `ModernQQ`；不填不会出现在 modules.lsposed.org 与 LSPosed 管理器列表
   - 填完最多 3 个工作日收录；超时在 https://github.com/Xposed-Modules-Repo/submission/issues/2983 追问

4. **群管理能力补齐**
   - 卡点：`com.tencent.qqnt.troop.h` 是接口，唯一方法 `b(III)V` 与期望的回调形状不符
   - 目标能力：踢人 / 设管理员 / 禁言 / 退群 / 解散 / 改群名 / 改群昵称 / 群简介 / 发公告
   - 入手点：`QqBridge` 群管理段 + `QqCompat.findClassOrNull()` 换探测目标

5. **去掉剩余混淆名依赖**
   - `QqBridge.kt:2948`（`name=="m" && parameterCount==2`）
   - `QqBridge.kt:3494`（`name=="o" && parameterCount==5`）
   - 做法：参照 `QqCompat.recentContacts()` 改成「接口 + 签名特征 + 分层回退」

6. **二级页接真实数据**（当前示例数据）
   - 我的收藏 / 我的文件 / 钱包 / 服务 / 标签 / 公众号
   - **表情包**：`emoji: stickerPacks count=0 raw=0 withCover=0 first=[]`、`emoji: favorites loaded count=0 withPath=0 raw=0`
     - 已用原生 QQ 同机对照（2026-12-05 14:13）：原生表情面板的「最近使用 / 超级表情」有内容，但表情包 tab 封面格同样为空、收藏页同样无内容
     - 结论：**本机未安装表情包、未收藏表情**，桥接 `loadStickerPacks():1480`（`IEmoticonManagerService.syncGetTabEmoticonPackages(0)`）返回 0 与宿主一致
     - 下一步：若要验证桥接真能拉到表情包，需先在宿主里装一个表情包再复测；不需要装的话此项可关

7. **通知栏消息接入**（`IKernelMsgListener` 的推送侧已有，缺通知展示与点击跳转）

8. **README 补截图**
   - `docs/screenshots/` 被 `.gitignore` 排除（防真实聊天数据）
   - 若要用示例数据截图，需新建独立目录（如 `docs/screenshots-demo/`）并放开忽略规则

## 已知问题

| 问题 | 影响 | 状态 |
|---|---|---|
| ~~1 个单聊会话无头像~~ | 无 | 已结案：对方本身无头像（2026-12-05） |
| ~~`module.prop` 版本滞后~~ | LSPosed 显示旧版本 | 已修（0.1.1/2） |
| 群管理部分降级 | 部分管理动作不可用 | 已知限制 |
| `QqBridge.kt:2948/3494` 按混淆名找方法 | 换 QQ 版本会断 | 待改（TODO 5） |
| `9.2.55` 上 `getRecentContactListSync*` 返回 `errCode=1 "msg service is nullptr"` | 无（已走回调通道） | 已绕过 |
| 设备 `adb logcat -d -s <TAG>:*` 不可靠 | 排查不便 | 用 `grep -a` |
| `am start` 可能被 OPPO AppQuickStart 预热绕过注入 | 注入失败 | 让用户从桌面点开 |
| 换签名后不能覆盖安装 | 装机失败 | 先 `adb uninstall` |
| 设备 QQ 是 **9.2.55 (12840)**，README 基线写的是 9.3.75 | 文档与实机不一致 | 待确认是否统一 |

## 暂不做

- **协议层改造**（不走 SSO / OIDB 自己造包，只调用 QQ 已有能力）
- **已读回执**
- **自动化点按/输入测试**（项目约定：功能由用户点，logcat + 截图取证）
- **宽屏 `Sidebar Style`**、**Miuix 固定头页面玻璃顶栏穿内容**（上游遗留）
- **真实 MarketFace 贴纸发送的剩余边缘场景**、**APNG / 魔法表情发送**
- **TIM 原生输入法状态下的宿主兼容问题**（QQ 侧未复现，先不动）
- 每日小修不 bump 版本号（只有用户明确要求发版时才升 `versionName` / `versionCode`）

## 设计边界（不是待办）

- 实时模糊（`textureBlur`）与悬浮底栏（`FloatingNavigationBar`）是 **Miuix 专属**，M3E 侧只渲染纯色 `ShortNavigationBar`，不追等价（`DECISIONS.md` 决策 9）。「显示底栏」开关同理只服务 Miuix。不要在「两套 UI 同步」的名义下给 M3E 加仿制品，也不要反过来删 Miuix 的能力。

## 进行中

- 举报入口（`openNativeReport`）已接宿主「违规场景」页并通过真机验证；**单聊**目前复用群举报工具方法，选项文案仍写成「该群聊…」。要改成单人版需要自己实现 `kotlin.jvm.functions.Function1` 回调，绕开 `TroopJuBaoUtils` 里写死的 `Bundle{chattype=1}` 并手工构造 `com.tencent.mobileqq.dt.api.b`（混淆字段），或改用 `NTJuBaoUtil.b(...)` 的其它场景号。
- 验证该功能时**不要点「下一步」**，避免产生真实举报提交。

## 举报入口（单聊）

- 单聊分支当前**直接返回 false**（不调任何举报 API），因为唯一试过的单聊场景号 `22001` 会直接提交举报（见 `HANDOFF.md` 17:57 事故记录）。
- 若要补上：只能找「会弹违规场景选择页」的单聊场景号，或改成打开对方资料页由用户自己点举报；任何新尝试都必须是可撤销的，且不许真提交。

## 「我的文件」刷新

- 已接宿主事件刷新：`LiveFiles.version`（宿主推送打脏）+ `ON_RESUME`，800ms 去抖、2s 最小间隔、仅 RESUMED 时扫描。
- 待验证：真的在别的会话发一个新文件、停在「我的文件」页等推送到来时列表能自动多出这一条（本轮只验证了触发链路日志，没有造新文件）。

## 「新的朋友」

- 已做：`FriendRequest.listKey`（方向+人）统一去重键、桥接与 UI 共用；`dedupeFriendRequests` 页面兜底；
  两套 UI 的列表 key 改 `listKey`；接受/拒绝改逐行乐观更新 + 成功重拉 + 失败回滚 + Toast。
- 待验证：需要一条真实好友申请才能跑通去重/乐观更新/失败回滚三条分支（本机申请数为 0，且不造真人申请）。

## 设置跨进程同步

- 已做：宿主改设置 → 显式组件广播 → 模块 `SettingsSyncReceiver` 写自己的 `settings.xml`；
  启动时全量补发；QQ 重启后设置保持（真机验证）。
- 限制：模块 App 处于 stopped（如刚重装）时广播会被系统/OEM 自启动管理拦掉，需点开模块 App 一次。
- 已废弃通道（别重复踩）：`getRemotePreferences().edit()`（只读）、provider + `ContentResolver.call`（Unknown authority）、`startService`（后台服务被禁）。

## 「+1」标记

- 已做：按会话持久化（`data/repository/PlusOneMarks.kt`，prefs `modernqq_plus_one`，每会话上限 200 条），
  离开/重进聊天页、进程重启后标记仍在；非文本复读失败时给「无法转发到当前会话」的明确提示。
- 未做：服务器侧表情回应同步（别人的 +1 看不到）；标记不随「清空聊天记录」自动清理（需要时调 `PlusOneMarks.clear`）。

## 系统消息（灰条）

- 已做：补 `emojiReply/block/wallet/aioOp` 四类灰条；XML 灰条属性与标签体两种取文案方式；
  每条灰条都带 `systemRaw` 快照，点胶囊可看原文（两套 UI）。
- 未做：`aioOpGrayTipElement.operateType` 各取值的文案（语义无公开定义）；
  `systemUnknown` 兜底分支无真实数据验证。

## 名片卡片

- 已做：名片 Ark（`jumpUrl` 含 `show_pslcard`）单独渲染成头像+姓名+副标题卡片（两套 UI），
  点击用 uin 打开自家「用户资料」页；失败 Toast「打不开这个名片的资料页」。
- 未做：别人发来的名片未实测；`uidByUin` 失败时资料页只能显示加载失败（没有宿主原生资料页兜底）。

## 视频页

- 已更正：内置播放**是正常的**（此前「黑屏」是误判，视频本身是 QQ 界面录屏）。`PixelFormat.OPAQUE` 保留（填掉 SurfaceView 的洞）。
- 保留功能：「用其他应用打开」按钮（`openLocalFile`），失败提示「没有本地文件，无法用其他应用打开」。

- 已做：全屏切换改用自绘图标（`ui/screen/chat/VideoIcons.kt`，Material/Miuix 共用），Miuix 不再用文字按钮。
- 未做：Miuix 若日后提供官方 `Fullscreen` 图标，可替换自绘版本。

## 聊天页顶栏

- 已修：长标题时「头像+名字」整组外扩压住返回键（Miuix `sideReservePx=56dp` 内区居中；Material padding 48→56dp）。
- 约定：顶栏 overlay 一律在「扣除两侧按钮后的可用区」内居中，不要按整栏居中。

## 视频播放（未解决）

- 现象：视频页只有声音、画面全黑。已排除 `PixelFormat.OPAQUE`、`TextureView`、独立 Dialog 窗口三种改法，
  `enterVideoPreview` 传 null 锚点不弹页、传 decorView 抛 `InvocationTargetException`。
- 现状：播放页顶栏加了「用系统播放器打开」逃生口；`MEDIA_INFO_VIDEO_RENDERING_START` 会关掉转圈。
- 真正要解决需要让视频离开「叠在 QQ 窗口上的 ComposeView」：见 `HANDOFF.md` 20:33 的方案 A/B/C。

## 视频播放（部分缓解）

- 已可用：播放页顶栏「用系统播放器打开」→ `openLocalFile` → 系统播放器（真机验证通过；
  点击前要等控件出现约 0.9s）。
- 仍未解决：应用内播放页只有声音、画面全黑（`TextureView` 有帧但不显示；
  `enterVideoPreview` 实为 `enterToGallery(…, vp2.c, …)`，参数凑不齐）。
- 下一步：模块自带 `PlayerActivity` + QQ FileProvider URI 授权播放；或凑齐 `enterToGallery` 参数。

## 视频画面（排查中）

- 已定位/修掉：`SurfaceView` 父级 `clip(RoundedCornerShape)` → 画面整块变黑；已移除 clip。
- 已备样本：群 `tim_2_1136847965` 里的洋红测试视频「MODERNQQ-TEST」（6s），
  用来客观判断"有没有画面"（黑 vs 洋红），不要再拿聊天录屏当样本。
- 待确认：用户肉眼是否已见画面。

## 视频画面（已定案）

- 结论：`SurfaceView`（VideoView）在这套覆盖层里出不了画面；`TextureView + MediaPlayer` 可以，已设为默认。
- 五种实现的对比表见 `HANDOFF.md` `### 21:52`；开关 `adb shell settings put global modernqq_video_renderer <videoview|videoview_z|surface_on_top|texture|bitmap>`。
- 待办：`bitmap` 兜底实现目前 10fps，若以后要当真兜底需换 `MediaCodec`。

## 名片

- 已做：发送改成原生结构 `com.tencent.contact.lua` / `view=contact`（字段与原生逐项对齐，含空字段），原生 QQ 能正确解析出「昵称 + 推荐好友」。
- 未做：**头像仍是占位图** —— 原生名片头像用的是 `thirdqq.qlogo.cn/g?b=oidb&k=<不透明串>&kti=<token>&s=140`，
  `k/kti` 只有 QQ 自己能签发；试过 `q1.qlogo.cn`（https/http）与完全不带 `avatar` 字段三种写法，QQ 都不取。
  若要彻底解决，需要先从宿主拿到该用户真实的 faceUrl（待调研：内核 `Buddy`/`Card` 是否暴露该字段）。

## 编辑资料（生日 / 地区）

- 已做：独立 App 下用本地选择器 + prefs 持久化（`data/repository/EditProfileExtras.kt`，键 `birthday`/`region`）。
  宿主里「编辑资料」进的是 QQ 原生页，改的是账号真数据，本地字段只是兜底页在用。
- 未做/待查：`ProfileMaterial`/`ProfileMiuix` 里那个 `LaunchedEffect(Unit) { refreshSelfProfile() }` 没打出日志，
  需要确认页面是否走了别的渲染分支；确认后再算「保存后刷新资料页」完成。

## 编辑资料写回

- 已做：`SelfProfileSource` + `QqBridge.setSelfNick`（内核）/ `updateProfileDetail`（IProfileProtocolService），
  两套 UI 的「完成」改成只提交改动字段、失败保留草稿并提示失败字段。
- 卡点：宿主里「编辑资料」进的是 QQ 原生页，我们的编辑页在宿主不可达 —— 入口方案待定（改默认入口 / 加次级入口）。
- 待核实：`setProfileDetail` 的 `signature` / `sex` 键名与取值（调用点里只确认过 `birthday`/`age`/`key_constellation`）。

## 举报入口

- 群聊：宿主「违规场景」选择页（scene 22000），只选场景、不提交 —— 已真机验证。
- 单聊：**不调用举报接口**（scene 22001 会直接提交，属事故级风险），改为打开我们自己的「用户资料」页并提示去 QQ 内举报。
- 未做：宿主原生资料页（`FriendProfileCardActivity` 需要 `AllInOne` 参数，直接起会被自行 finish）；`IProfileCardApi` 其余方法签名待取。

## +1 复读的已知限制

- 语音消息的 +1 已改为「用本地文件重发一条真语音」，但**没有端到端验证过**：adb 打不出 300ms 内的双击，长按菜单在本机会锚到列表上方、点不准，气泡左侧的 +1 圆钮点击也未触发。下次请人工点一次确认。
- 「[语音] 1"」这类文本气泡 = `forwardMessages` 对 PTT 的降级产物，不要再当成解析 bug。

## 名片

- 群名片已能发（原生 QQ 显示为「群名片」卡片）。`meta.contact.avatar` 与 `tagIcon` 必须是 `p.qlogo.cn/gh/<gid>/<gid>_1/100`，缺 `_1` 或被置空就会退化成个人名片。
- 选择器（`CardSharePicker.kt`）的「选择好友」分支还没真机点过；群分支、最近聊天分支已验。
- 名片头像仍是 QQ 占位图（个人名片），因为 `thirdqq.qlogo.cn` 的 `k/kti` 无法伪造。

## 独立 App 形态

- 启动路由 = `Route.About`（`ModernQQRoot.kt` 里按 `AppDataSources.chatSource == null` 判断）。关于页在独立 App 下不显示返回箭头。
- 关于页新增「示例页面」「界面风格」两项；界面风格弹层直接调 `SettingsViewModel.setUiMode(uiModeFromIndex(i))`。

## 群名片（未解决）

- 自造 JSON 缺服务端签发的 `authSig`（以及 `legacyUrl` 的 `k/authKey`），所以本地能画卡、对方收不到。`qm.qq.com` 的 QR 接口未登录返回 `ret=100001`，没法自行换取。
- 下一步只有两条：① 继续逆 `QRDisplayTroopShareCard` / `ITroopShareApi` 拿到签名流程（方法名全混淆，成本高）；② 改调 QQ 原生的名片选择页让它自己发（类名尚未定位）。

## 群名片（authSig）

- 已改为「服务端签名优先」：`sendGroupCard` → `requestNativeGroupCardArk()` → `sendCardArk(nativeJson)`；签名有两个来源（hook `troopmanager.api.impl.a#onResult`、以及解析历史里已有的签名名片自动缓存）。
- 待用户用**另一台设备**确认对方收到的确实是群名片卡片（本机渲染已正常，`sent native-signed ark` 日志已出现）。
- 若签名过期/取不到，当前会退回自造 JSON（对方可能收不到），并在 UI 上保留「打开 QQ 群资料卡由宿主分享」的兜底。

## 个人名片（推荐联系人）

- 已改为「复用真机原始 JSON」：`nativeContactCardArk[uin]` 缓存 + `sendContactCard` 模板优先，取不到才自建（`12:16` 已用 716B 模板发给 HaHa）。
- 已确认对端可用（12:16）。模板来源 = 历史里收到过的同名/同 uin 名片；没有历史模板时退回自建 JSON（可能对方收不到）。
