---
name: minecraft-dev-client
description: 在本机 Windows 上后台启动、输入、截图和停止 Minecraft NeoForge 开发客户端（EscapeFromBlockov 的 gradlew runClient）。当用户要求「启动调试客户端」「截一张游戏画面」「打开背包并截图」「发按键/点击游戏」「停止开发客户端」或需要在不改模组代码、不抢用户焦点的情况下做游戏内 UI 验收时使用。
---

# Minecraft 开发客户端 MCP 工具

本 skill 配合本地 MCP Server `minecraft-dev-client-mcp` 使用（源码位于 `tools/minecraft-dev-mcp/`）。
它只操作本工具启动并记录的 Minecraft 开发客户端，不会结束用户手动启动或其他 Minecraft 实例。

## 两种模式

- **后台测试模式（推荐，默认验收流程）**：`minecraft_dev_start { background: true }` + 各输入/截图工具带 `background: true`。
  - 不调用 `minecraft_window_focus`，不抢用户焦点。
  - 输入用 `PostMessage` 直接发给窗口客户区；截图/采样用 `PrintWindow` 只截 Minecraft 窗口。
  - 启动时临时把 `run/options.txt` 的 `pauseOnLostFocus` 改为 `false`（停止时恢复），避免世界内因失焦暂停。
  - 若系统在启动时自动激活了游戏窗口，会把焦点还给启动前的原窗口。
- **前台模式**：`background: false`（默认值）。`minecraft_window_focus` / `SendInput` 会短暂激活游戏窗口，仅在确实需要真实前台输入时使用，不要在工作时间反复调用。

## 安全规则（必须遵守）

1. **优先后台模式**：用户在工作时一律用 `background: true`，不要调用 `minecraft_window_focus`。
2. **截图只截 Minecraft 窗口**：`minecraft_screenshot` 只截取目标窗口矩形（优先 `PrintWindow`，前台模式窗口隐藏/最小化/移出屏幕时直接报错，不会截桌面）。不要用系统截图工具绕过。
3. **不盲目发键**：`minecraft_open_inventory` 会先检查 `run/logs/latest.log` 是否已进入世界；未进入世界会返回 `NOT_IN_WORLD` 且不发任何按键。需要自己发键时先 `minecraft_wait_screen` 确认 `world`。
4. **只停自己启动的进程**：停止客户端只用 `minecraft_dev_stop`。不要用 `taskkill /IM java.exe`、`Stop-Process -Name java` 等按进程名查杀。
5. **不修改模组业务代码**：本工具只做外部自动化；验收时不要为了测试改 Java 代码。

## 推荐后台工作流

1. **后台启动**
   - `minecraft_dev_start` `{ "background": true }`（默认 `workspace=E:\Dev\MC\Mods\EscapeFromBlockov`，`launch_args=["runClient","--no-daemon"]`）。
   - 返回 `log_path`（独立启动日志绝对路径）、`pids`、`processes`、`window_state`、`options_backup`。
   - 若已有本工具启动的客户端在运行会返回 `ALREADY_RUNNING`；先 `minecraft_dev_stop`。
2. **等待主菜单**
   - `minecraft_wait_screen` `{ "target": "main_menu", "timeout_ms": 180000 }`。
   - 判定：`run/logs/latest.log` 出现 `Sound engine started`、`gui.png-atlas`、`Loaded N entity animations`，且无世界加入标记；条件满足后稳定 1.8s，避免把 Mojang 加载画面当成主菜单。
3. **截主菜单（不抢焦点）**
   - `minecraft_screenshot` `{ "filename": "main-menu.png", "overwrite": true, "background": true }`。
   - 返回 `path`（绝对路径）、`width`、`height`、`size_bytes`、`capture_method`（应为 `print_window`）。
4. **进入世界**
   - 用 `minecraft_mouse` `{ "x": 427, "y": 207, "space": "client", "background": true }` 点「单人游戏」；
   - 等约 1.2s，截图确认选择世界界面；
   - 点存档条目 `{ "x": 427, "y": 136, "space": "client", "background": true }`；
   - 点「进入选中的世界」`{ "x": 269, "y": 396, "space": "client", "background": true }`。
   - 坐标基于 854×480 客户区、GUI 缩放 2；其他分辨率按比例换算，或先截图确认。
   - 进入后调用 `minecraft_wait_screen` `{ "target": "world", "timeout_ms": 45000, "background": true }`。判定：`latest.log` 出现 `logged in with entity id` / `joined the game`，且晚于最近一次离开/停服标记；稳定 1.8s 后返回并保存世界基线帧。
5. **打开背包并截图**
   - `minecraft_open_inventory` `{ "timeout_ms": 8000, "background": true }`。
   - 它会：确认已进入世界 → 采样世界基线 → `PostMessage` 发送 `E` → 轮询窗口画面差异 → `PrintWindow` 保存背包截图。
   - 成功返回 `screenshot.path`（绝对路径）、`diff`、`window_state`；未进入世界返回 `NOT_IN_WORLD`；超时返回 `INVENTORY_OPEN_TIMEOUT`。
6. **按 F8 获取模组截图（可选）**
   - `minecraft_key` `{ "key": "F8", "background": true }`，模组会把 `efb-ui-<时间戳>.png` 保存到 `run/screenshots/`。
   - `minecraft_screenshot` `{ "source": "mod_latest" }` 或 `minecraft_latest_screenshot` `{ "source": "mod" }` 返回最新 `efb-ui-*.png` 的绝对路径与元数据。
7. **停止**
   - `minecraft_dev_stop`：按状态文件记录的 PID + 创建时间 + 进程名校验，只结束本工具启动的进程树（先 Minecraft，再 Gradle，最后根 cmd），并恢复 `run/options.txt` 原内容。返回 `terminated`、`skipped`、`options_restored`。

## 一键后台验收

```powershell
node tools\minecraft-dev-mcp\test\acceptance.mjs
```

默认就是后台模式（不调用 `minecraft_window_focus`，不抢焦点），约 20-30 秒完成：
启动 → 等主菜单 → 截主菜单 → 点单人游戏/New World/进入 → 等世界 → 按 E 开背包并截图 → 返回绝对路径 → 停止并校验只结束自己启动的进程、`options.txt` 已恢复。

可选参数：`--f8`（额外验证 F8 模组截图）、`--foreground`（前台模式，会短暂激活窗口）、`--keep`（成功后不停止，调试用）。

## 工具速查

| 工具 | 关键参数 | 说明 |
| --- | --- | --- |
| `minecraft_dev_start` | `workspace?`, `launch_args?`, `wait_window_timeout_ms?`, `window_title_contains?`, `background?`, `disable_pause_on_lost_focus?` | 后台启动 `gradlew.bat runClient --no-daemon`，写独立日志，等待窗口出现；`background:true` 不抢焦点并临时关闭 `pauseOnLostFocus` |
| `minecraft_window_state` | `workspace?`, `title_contains?`, `pid?` | 窗口/进程/屏幕/DPI/GUI 缩放状态；窗口不存在、最小化、移出屏幕都有明确字段 |
| `minecraft_window_focus` | 同上 | 恢复最小化/隐藏/移出屏幕并激活（会抢焦点，后台流程不用） |
| `minecraft_key` | `key`, `modifiers?`, `action?`, `hold_ms?`, `wait_ms?`, `background?` | 默认 `SendInput`；`background:true` 用 `PostMessage`，不抢焦点 |
| `minecraft_mouse` | `x`, `y`, `space?`, `button?`, `action?`, `hold_ms?`, `wait_ms?`, `background?` | `space`: `window`/`client`/`screen`；`background:true` 用 `PostMessage` 发客户区 |
| `minecraft_wait_screen` | `target`, `timeout_ms?`, `poll_interval_ms?`, `background?` | `main_menu` / `world` / `inventory` / 窗口标题子串 |
| `minecraft_open_inventory` | `timeout_ms?`, `poll_interval_ms?`, `background?` | 确认世界后发 `E`，检测画面变化并截图；`background:true` 不抢焦点 |
| `minecraft_screenshot` | `filename?`, `source?`, `crop?`, `overwrite?`, `background?` | `source=window` 只截窗口；`background:true` 用 `PrintWindow`；`source=mod_latest` 取最新 `efb-ui-*.png` |
| `minecraft_latest_screenshot` | `source?` (`mod`/`tool`/`any`) | 返回最新截图绝对路径与宽高/大小 |
| `minecraft_dev_stop` | 无 | 只结束本工具记录的进程树并恢复 `options.txt` |

## 常见错误码

- `WINDOW_NOT_FOUND`：没有匹配标题/工作区的窗口（可能仍在启动）。
- `PROCESS_NOT_RUNNING`：记录的 Minecraft PID 已退出。
- `WINDOW_NOT_FOREGROUND`：前台模式下 Windows 拒绝把窗口带到前台，未发送输入/未截图。
- `WINDOW_NOT_VISIBLE`：前台模式下窗口隐藏/最小化/移出屏幕，拒绝截屏或采样。
- `WINDOW_CAPTURE_FAILED`：后台 `PrintWindow` 失败（窗口尚未渲染或已退出）。
- `NOT_IN_WORLD`：`latest.log` 没有当前世界的加入标记；未发送 `E`。
- `SCREEN_WAIT_TIMEOUT` / `INVENTORY_OPEN_TIMEOUT`：等待界面超时，返回最后状态与日志摘要。
- `GRADLE_BUILD_FAILED` / `PROCESS_EXITED` / `WINDOW_TIMEOUT`：启动失败或窗口超时，返回 `log_path` 与日志末尾。
- `ALREADY_RUNNING`：本工具已管理一个运行中的客户端。
- `COORDINATES_OUT_OF_BOUNDS`：鼠标坐标落在窗口/客户区之外，拒绝点击。
- `FILE_EXISTS`：截图目标文件已存在且 `overwrite=false`。

## 注意

- 后台模式依赖 `PostMessage` 与 `PrintWindow`，窗口必须已经渲染过至少一帧；`minecraft_wait_screen(main_menu)` 之后再截图。
- 后台模式不会移动用户鼠标，也不会改变前台窗口；如果用户手动点击了游戏窗口使其到前台，后台 `PostMessage` 鼠标可能受实际光标位置影响，此时可重新调用 `minecraft_dev_start` 前的前台恢复逻辑，或改用前台模式。
- 窗口标题默认匹配 `Minecraft NeoForge`（实际标题可能是 `Minecraft NeoForge* 1.21.1`）。
- 默认工作区可用环境变量 `MINECRAFT_DEV_WORKSPACE` 覆盖，标题可用 `MINECRAFT_DEV_TITLE` 覆盖。
