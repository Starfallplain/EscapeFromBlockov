# 验收结果

## 最终验收（后台模式，不抢焦点）

- 时间：2026-12-26 17:08:07 – 17:09:01（本地时间）
- 命令：`node tools\minecraft-dev-mcp\test\acceptance.mjs`
- 模式：`background`（全程未调用 `minecraft_window_focus`，未使用 `SendInput`，未移动用户鼠标）
- 结果：**PASSED**
- 结果 JSON：`E:\Dev\MC\Mods\EscapeFromBlockov\tools\minecraft-dev-mcp\.runtime\acceptance-20261226-170901.json`
- 启动日志：`E:\Dev\MC\Mods\EscapeFromBlockov\tools\minecraft-dev-mcp\.runtime\logs\start-20261226-170807-654.log`

### 步骤与结果

| 步骤 | 结果 |
| --- | --- |
| `tools/list` | 10 个工具全部存在 |
| `minecraft_dev_start {background:true}` | 成功；Minecraft PID `24008`，Gradle PID `46468`，根 cmd PID `11412`；独立启动日志已写入 |
| `minecraft_wait_screen main_menu` | 4177ms 后判定主菜单就绪（`Sound engine started` + `gui.png-atlas` + `Loaded N entity animations` + 1.8s 稳定） |
| 窗口定位 | `visible=true`、`foreground=false`、客户区 `854x480`、DPI 1、GUI 缩放 2 |
| 主菜单截图 | `E:\Dev\MC\Mods\EscapeFromBlockov\tools\minecraft-dev-mcp\.runtime\screenshots\acceptance-main-menu.png`（856×512，451039 字节，`capture_method=print_window`） |
| 进入世界 | 通过 `PostMessage` 依次点击「单人游戏」→「New World」→「进入选中的世界」；`minecraft_wait_screen world` 5734ms 后就绪，`baseline_saved=true` |
| `minecraft_open_inventory {background:true}` | 成功；`PostMessage` 发送 `E`，画面差异 `changed_ratio=0.4757`；背包截图 `E:\Dev\MC\Mods\EscapeFromBlockov\tools\minecraft-dev-mcp\.runtime\screenshots\inventory-20261226-170853-123.png`（856×512，92128 字节） |
| `minecraft_latest_screenshot {source:"tool"}` | 返回上述背包截图绝对路径 |
| `minecraft_dev_stop` | 结束 Minecraft `java.exe` PID `24008` 与 `conhost.exe` PID `34380`；Gradle/根 cmd 已随游戏退出（`already_gone`）；`options_restored=true` |

### 校验项

- `owned_pids_all_gone: true`：本工具启动的进程全部结束。
- `pre_existing_java_pids: [46208]`，`pre_existing_java_still_alive: [46208]`：验收前手动启动的无关 Java 进程在 `minecraft_dev_stop` 后仍然存活，未被误杀（验收后已手动清理该测试进程）。
- `options_restored: true`：`run/options.txt` 的 `pauseOnLostFocus` 已从临时的 `false` 恢复为 `true`，文件内容与启动前一致。
- `main_menu_screenshot_exists: true`、`inventory_screenshot_exists: true`。
- 验收后无残留 Minecraft/Gradle 进程。

### 截图内容确认

- 主菜单截图：Minecraft 主菜单（单人游戏 / 多人游戏 / Minecraft Realms / 模组 / 选项 / 退出游戏）。
- 背包截图：游戏内背包界面（左侧健康面板 440/440、角色预览、合成区、背包格子、快捷栏），窗口标题为 `Minecraft NeoForge* 1.21.1 - 单人游戏`。

## 过程中修复的问题

1. **后台启动日志为空**：Windows 上 `spawn(..., { detached: true })` 会让 Gradle/Java 子进程丢失继承的 stdout/stderr 句柄；改为非 detached + `windowsHide` + `unref()` 后日志正常。
2. **`ShowWindow(SW_SHOW)` 反而隐藏 GLFW 窗口**：helper 以隐藏 `STARTUPINFO` 启动时，对 GLFW 窗口调用 `SW_SHOW` 会清除 `WS_VISIBLE`；改用 `SW_RESTORE` / `SW_SHOWNOACTIVATE` / `SetWindowPos(SWP_SHOWWINDOW)`。
3. **主菜单误判为加载画面**：`Sound engine started` + `gui.png-atlas` 在 Mojang 加载画面阶段就出现；增加 `Loaded N entity animations` 条件并稳定 1.8s 后再返回。
4. **世界加载未稳定就发 E**：`world` 判定增加 1.8s 稳定期，避免在加载画面阶段发键。
5. **后台模式抢焦点/输入失效**：新增 `background: true` 模式，使用 `PostMessage` 发送输入、`PrintWindow` 截图/采样；启动时临时关闭 `pauseOnLostFocus` 并在停止时恢复；若系统自动激活游戏窗口，则把焦点还给启动前的原窗口。
6. **`modifiers` 数组解析失败**：`JavaScriptSerializer` 把 JSON 数组反序列化为 `ArrayList`，`GetStringList` 改为按 `IEnumerable` 遍历。
7. **世界选择界面坐标**：`New World` 条目中心在 854×480 客户区下为 `(427, 136)`，「进入选中的世界」为 `(269, 396)`。
