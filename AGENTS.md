# AGENTS.md

> **原作者与来源声明**：VHAqq（包名 `io.github.vahuaer.vahqq`）是 **VAHua** 基于 **HaperWu** 的 [ModernQQ](https://github.com/HaperWu/ModernQQ)（GPL-3.0）修改的衍生版本；ModernQQ 又 fork 自 **linx3141** 的 [Material3Tim](https://github.com/linx3141/Material3Tim)。源码再分发请保留原作者署名、来源链接与 GPL-3.0 许可。以下规则与路径中出现的 `ModernQQ` 为沿用上游的内部类名/历史命名，模块对外名称为 **VHAqq**。
>
> 本文件是**入口与工作规则**。项目细则（UI 规范、两套 UI 同步要求、弹层/搜索栏约定、聊天记录内核语义、主题引擎红线、性能基线等 271 行）已完整保留在
> [`docs/AGENTS-detail.md`](docs/AGENTS-detail.md)，动手前请一并读完。

## 工作规则

1. 先读 `HANDOFF.md`、`TODO.md`、`DECISIONS.md`、`AGENTS.md`（本文件）和 `docs/AGENTS-detail.md` 及相关代码，再动手。
2. 不要凭记忆猜代码，必须搜索/读取实际文件（`grep` / `read`），不要引用「大概是」的行号。
3. 一次只做一个最小可验证任务。
4. 修改前先说明计划；不要改无关文件；跨文件改动先用 `grep` 确认影响面。
5. 修改后运行测试/构建，报告命令和结果（本项目**没有单测**，构建 + 真机 logcat 就是验证）。
6. 每轮修改后更新 `HANDOFF.md` 和 `TODO.md`。
7. 关键架构选择写入 `DECISIONS.md`（背景 / 选择 / 原因 / 影响文件）。
8. 不删除未知用途文件；不确定先问。
9. 输出必须包含：改了哪些文件、为什么、测试结果、下一步。

补充的项目硬规则（来自 `docs/AGENTS-detail.md`，这里只列最容易被违反的）：

10. **不模拟点击/输入做功能测试**：装机 → `am force-stop` → 用户从桌面点开 QQ → 用 `logcat`（TAG `ModernQQ`）/ `uiautomator dump` / `screencap` 取证。
11. **两套 UI 必须同步改**：任何页面/交互都要同时改 `xxxMaterial.kt` 与 `xxxMiuix.kt`。
12. **桥接方法失败必须返回 false/null + 打日志，绝不抛到 UI**；独立 App 形态（所有 source 为 null）不能崩。
13. **不擅自 `git commit` / `git push`**，除非用户明确要求；日常小修不要 bump `versionName` / `versionCode`。
14. **不要改 `HostPaths.kt` 之外的地方硬编码宿主包名/路径/authorities**。
15. **Xposed 依赖三件套不能省 `implementation("io.github.libxposed:service:102.0.0")`**（省了模块完全不加载，且无报错，见 `DECISIONS.md` 决策 2）。

## 常用命令

- 安装：
  ```bash
  ./tools/install_and_enable.sh                 # 安装 + LSPosed 注册 + 重启（默认序列号 3B157N001GB00000）
  ./tools/install_and_enable.sh <serial>
  ```
- 运行：
  ```bash
  adb -s 3B157N001GB00000 shell am force-stop com.tencent.mobileqq
  # 然后由用户在桌面点开 QQ（`am start` 可能被 OPPO AppQuickStart 预热绕过注入）
  adb -s 3B157N001GB00000 logcat -d | grep -a ModernQQ | tail -40
  ```
- 测试：
  ```bash
  # 无自动化测试。构建即最低验证门槛，功能由用户点按验收
  ./gradlew :app:compileDebugKotlin --console=plain
  ```
- 构建：
  ```bash
  ./gradlew :app:assembleRelease --console=plain          # 产物 app/build/outputs/apk/release/app-release.apk
  export JAVA_HOME=/home/haper/jdk/jdk-21.0.13.1+2        # 系统只有 JRE 25；已写进 gradle.properties
  ```
- 取证：
  ```bash
  adb -s 3B157N001GB00000 shell uiautomator dump /sdcard/ui.xml   # 判断 ComposeView 是否挂上
  adb -s 3B157N001GB00000 exec-out screencap -p > /tmp/shot.png
  adb -s 3B157N001GB00000 shell su -c 'L=$(ls -t /data/adb/lspd/log/modules_*.log | head -1); grep -a modernqq $L'
  ```

## 关键文件

- `HANDOFF.md` —— 项目全貌、当前阶段、桥接 API 事实、命令、下一步
- `TODO.md` —— 正在进行 / 待办 / 已知问题 / 暂不做
- `DECISIONS.md` —— 8 条关键决策（fork 策略、libxposed service 依赖、头像双通道、QqCompat 分层回退、HostPaths 收口、装机策略、签名、tag 格式）
- `docs/QQ适配.md` —— **QQ vs TIM 差异表 + 升级检查清单 + LSPosed 不加载的排障（第 6 节）**
- `docs/AGENTS-detail.md` —— UI/弹层/搜索栏/聊天记录/主题/性能的项目细则（271 行）
- `app/build.gradle.kts` —— 版本号（当前 `versionCode 2` / `versionName 0.1.1`）、签名、R8、libxposed 三件套
- `app/src/main/java/io/github/haperwu/modernqq/xposed/ModernQQModule.kt` —— libxposed 入口、主进程过滤、宿主版本日志
- `app/src/main/java/io/github/haperwu/modernqq/xposed/QqUiHook.kt` —— Activity 生命周期 hook、登录守卫
- `app/src/main/java/io/github/haperwu/modernqq/xposed/UiHost.kt` —— 在宿主 decorView 挂全屏 ComposeView（唯一挂载点）
- `app/src/main/java/io/github/haperwu/modernqq/xposed/QqBridge.kt` —— 22,722 行宿主反射桥；头像段 `:2300-2640`、`loadRecentChats():3332`、`loadContacts():7514`、`ensureServices():2214`
- `app/src/main/java/io/github/haperwu/modernqq/xposed/QqCompat.kt` —— QQ 版本兼容层；`recentContacts():105`、`nativeAvatarService():479`
- `app/src/main/java/io/github/haperwu/modernqq/xposed/HostPaths.kt` —— 宿主包名/路径/FileProvider 常量唯一出口
- `app/src/main/java/io/github/haperwu/modernqq/data/source/AppDataSources.kt` —— 15 个接口 / 105 函数，UI 与宿主的数据契约
- `app/src/main/java/io/github/haperwu/modernqq/ui/ModernQQRoot.kt` —— 导航注册与 `UiMode` 分发
- `app/src/main/resources/META-INF/xposed/{scope.list,java_init.list,module.prop}` —— Xposed 模块元数据（`module.prop` 版本号当前滞后，见 TODO）
- `tools/install_and_enable.sh` / `tools/lspd_enable.py` —— 无 LSPosed 管理器时的装机与注册链路
