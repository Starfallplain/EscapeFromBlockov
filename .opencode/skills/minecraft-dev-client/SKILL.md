---
name: minecraft-dev-client
description: 在本机 Windows 上后台启动、聚焦、输入、截图和停止 Minecraft NeoForge 开发客户端（EscapeFromBlockov 的 gradlew runClient）。当用户要求「启动调试客户端」「截一张游戏画面」「打开背包并截图」「发按键/点击游戏」「停止开发客户端」或需要在不改模组代码的情况下做游戏内 UI 验收时使用。
---

# Minecraft 开发客户端 MCP 工具

本 skill 配合本地 MCP Server `minecraft-dev-client-mcp` 使用（源码位于 `tools/minecraft-dev-mcp/`）。
它只操作本工具启动并记录的 Minecraft 开发客户端，不会结束用户手动启动或其他 Minecraft 实例。

## 安全规则（必须遵守）

1. **只在需要时激活窗口**：`minecraft_window_focus`、`minecraft_key`、`minecraft_mouse`、`minecraft_screenshot`、`minecraft_open_inventory` 会把游戏窗口恢复到前台，会抢走用户当前焦点。用户正在工作时不要反复调用；先完成启动/等待，再集中做一次输入和截图。
2. **截图只截 Minecraft 窗口**：`minecraft_screenshot` 只截取目标窗口矩形（优先 `PrintWindow`，窗口隐藏/最小化/移出屏幕时直接报错，不会截桌面）。不要用系统截图工具绕过。
3. **不盲目发键**：`minecraft_open_inventory` 会先检查 `run/logs/latest.log` 是否已进入世界并激活窗口；未进入世界会返回 `NOT_IN_WORLD` 且不发任何按键。需要自己发键时先 `minecraft_wait_screen` 确认 `world`。
4. **只停自己启动的进程**：停止客户端只用 `minecraft_dev_stop`。不要用 `taskkill /IM java.exe`、`Stop-Process -Name java` 等按进程名查杀。
5. **不修改模组业务代码**：本工具只做外部自动化；验收时不要为了测试改 Java 代码。

## 推荐工作流

1. **后台启动**
   - 调用 `minecraft_dev_start`（默认 `workspace=E:\Dev\MC\Mods\EscapeFromBlockov`，`launch_args=["runClient","--no-daemon"]`）。
   - 返回 `log_path`（独立启动日志绝对路径）、`pids`、`processes`、`window_state`。启动不会抢焦点，窗口可能初始为隐藏/最小化。
   - 若已有本工具启动的客户端在运行会返回 `ALREADY_RUNNING`；先 `minecraft_dev_stop`。
2. **等待主菜单**
   - `minecraft_wait_screen` `{ "target": "main_menu", "timeout_ms": 180000 }`。
   - 判定依据：`run/logs/latest.log` 出现 `Sound engine started` 与 `textures/atlas/gui.png-atlas`，且当前没有世界加入标记。
3. **恢复并激活窗口**
   - `minecraft_window_focus`：最小化则 `SW_RESTORE`，隐藏则 `SW_SHOW`，移出屏幕/超出工作区则移回可见区域，然后激活到前台。
   - 返回 `window_rect`、`client_rect`、`dpi_scale`、`gui_scale`、`focused`、`actions`。
4. **截主菜单**
   - `minecraft_screenshot` `{ "filename": "main-menu.png" }`（相对名保存在 `tools/minecraft-dev-mcp/.runtime/screenshots/`，也可传绝对路径）。
   - 返回 `path`（绝对路径）、`width`、`height`、`size_bytes`、`capture_method`。
5. **进入世界**
   - 方式 A：启动时传 `launch_args` 加 quickPlay 参数（例如 `["runClient","--no-daemon","--args=--quickPlaySingleplayer \"New World\""]`，具体引号以本机 Gradle 解析为准）。
   - 方式 B：用 `minecraft_mouse` / `minecraft_key` 操作主菜单（单人游戏 → 选择存档 → 进入选中的世界）。鼠标坐标用 `space: "client"`，即相对游戏客户区左上角的物理像素；Minecraft 会自行应用 GUI 缩放。
   - 进入后调用 `minecraft_wait_screen` `{ "target": "world", "timeout_ms": 120000 }`。判定依据：`latest.log` 出现 `logged in with entity id` / `joined the game`，且晚于最近一次离开/停服标记。成功时若窗口在前台会保存世界基线帧供背包检测使用。
6. **打开背包并截图**
   - `minecraft_open_inventory` `{ "timeout_ms": 8000 }`。
   - 它会：确认已进入世界 → 激活窗口 → 采样世界基线 → 发送 `E` → 轮询窗口画面差异 → 保存背包截图。
   - 成功返回 `screenshot.path`（绝对路径）、`diff`、`window_state`；未进入世界返回 `NOT_IN_WORLD`；窗口无法激活返回 `WINDOW_NOT_FOREGROUND`；超时返回 `INVENTORY_OPEN_TIMEOUT`。
7. **按 F8 获取模组截图（可选）**
   - `minecraft_key` `{ "key": "F8" }`，模组会把 `efb-ui-<时间戳>.png` 保存到 `run/screenshots/`。
   - `minecraft_screenshot` `{ "source": "mod_latest" }` 或 `minecraft_latest_screenshot` `{ "source": "mod" }` 返回最新 `efb-ui-*.png` 的绝对路径与元数据。
8. **停止**
   - `minecraft_dev_stop`：按状态文件记录的 PID + 创建时间 + 进程名校验，只结束本工具启动的进程树（先 Minecraft，再 Gradle，最后根 cmd）。返回 `terminated`、`skipped`。

## 工具速查

| 工具 | 关键参数 | 说明 |
| --- | --- | --- |
| `minecraft_dev_start` | `workspace?`, `launch_args?`, `wait_window_timeout_ms?`, `window_title_contains?` | 后台启动 `gradlew.bat runClient --no-daemon`，写独立日志，等待窗口出现（不激活） |
| `minecraft_window_state` | `workspace?`, `title_contains?`, `pid?` | 窗口/进程/屏幕/DPI/GUI 缩放状态；窗口不存在、最小化、移出屏幕都有明确字段 |
| `minecraft_window_focus` | 同上 | 恢复最小化/隐藏/移出屏幕并激活 |
| `minecraft_key` | `key`, `modifiers?`, `action?`, `hold_ms?`, `wait_ms?` | `SendInput` 键盘；`action`: `press`/`down`/`up`；键名如 `E`、`F8`、`ESC`、`ENTER`、`W`、`F3` |
| `minecraft_mouse` | `x`, `y`, `space?`, `button?`, `action?`, `hold_ms?`, `wait_ms?` | `space`: `window`/`client`/`screen`；`button`: `left`/`right`/`middle`/`none`；`action`: `move`/`click`/`down`/`up`；越界拒绝 |
| `minecraft_wait_screen` | `target`, `timeout_ms?`, `poll_interval_ms?` | `main_menu` / `world` / `inventory` / 窗口标题子串 |
| `minecraft_open_inventory` | `timeout_ms?`, `poll_interval_ms?` | 确认世界+激活后发 `E`，检测画面变化并截图 |
| `minecraft_screenshot` | `filename?`, `source?`, `crop?`, `overwrite?` | `source=window` 只截窗口；`source=mod_latest` 取最新 `efb-ui-*.png`；`crop={x,y,width,height}` |
| `minecraft_latest_screenshot` | `source?` (`mod`/`tool`/`any`) | 返回最新截图绝对路径与宽高/大小 |
| `minecraft_dev_stop` | 无 | 只结束本工具记录的进程树 |

## 常见错误码

- `WINDOW_NOT_FOUND`：没有匹配标题/工作区的窗口（可能仍在启动，或窗口被隐藏且未匹配到）。
- `PROCESS_NOT_RUNNING`：记录的 Minecraft PID 已退出。
- `WINDOW_NOT_FOREGROUND`：Windows 拒绝把窗口带到前台，未发送输入/未截图。
- `WINDOW_NOT_VISIBLE`：窗口隐藏/最小化/移出屏幕，拒绝截屏或采样。
- `NOT_IN_WORLD`：`latest.log` 没有当前世界的加入标记；未发送 `E`。
- `SCREEN_WAIT_TIMEOUT` / `INVENTORY_OPEN_TIMEOUT`：等待界面超时，返回最后状态与日志摘要。
- `GRADLE_BUILD_FAILED` / `PROCESS_EXITED` / `WINDOW_TIMEOUT`：启动失败或窗口超时，返回 `log_path` 与日志末尾。
- `ALREADY_RUNNING`：本工具已管理一个运行中的客户端。
- `COORDINATES_OUT_OF_BOUNDS`：鼠标坐标落在窗口/客户区之外，拒绝点击。
- `FILE_EXISTS`：截图目标文件已存在且 `overwrite=false`。

## 手动测试命令（PowerShell）

```powershell
# 1. 构建 Win32 helper（server 首次启动也会自动构建）
powershell -NoProfile -ExecutionPolicy Bypass -File tools\minecraft-dev-mcp\install.ps1

# 2. 查看工具列表
node tools\minecraft-dev-mcp\test\mcp-smoke.mjs list

# 3. 单次调用（key=value 写法，PowerShell 友好）
node tools\minecraft-dev-mcp\test\mcp-smoke.mjs call minecraft_window_state
node tools\minecraft-dev-mcp\test\mcp-smoke.mjs call minecraft_dev_start
node tools\minecraft-dev-mcp\test\mcp-smoke.mjs call minecraft_wait_screen target=main_menu timeout_ms=180000
node tools\minecraft-dev-mcp\test\mcp-smoke.mjs call minecraft_window_focus
node tools\minecraft-dev-mcp\test\mcp-smoke.mjs call minecraft_screenshot filename=main-menu.png overwrite=true
node tools\minecraft-dev-mcp\test\mcp-smoke.mjs call minecraft_open_inventory
node tools\minecraft-dev-mcp\test\mcp-smoke.mjs call minecraft_dev_stop
```

## 注意

- `minecraft_window_focus` 等工具会抢占前台焦点；批量验收时尽量一次脚本跑完，不要边工作边反复调用。
- 窗口标题默认匹配 `Minecraft NeoForge`（实际标题可能是 `Minecraft NeoForge* 1.21.1`）。
- 默认工作区可用环境变量 `MINECRAFT_DEV_WORKSPACE` 覆盖，标题可用 `MINECRAFT_DEV_TITLE` 覆盖。
