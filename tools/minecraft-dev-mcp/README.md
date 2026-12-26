# Minecraft Dev Client MCP（Windows 本地工具）

为 `EscapeFromBlockov`（NeoForge 1.21.1）开发客户端提供的本地 MCP Server：后台启动 `gradlew.bat runClient --no-daemon`、恢复/激活 Minecraft 窗口、发送键盘鼠标输入、只截取 Minecraft 窗口、等待界面、打开背包并截图、按记录安全停止自己启动的进程树。

- 零 npm 依赖：只需要 Node.js（本机 `v26.13.1`）和 Windows 自带的 .NET Framework 4.x `csc.exe`。
- 不联网下载额外软件；Win32 helper 由 `install.ps1` 离线编译。
- 不修改模组业务代码；不按进程名查杀其他 Minecraft/Java 实例。
- 截图只截 Minecraft 窗口（优先 `PrintWindow(PW_RENDERFULLCONTENT)`，窗口隐藏/最小化/移出屏幕时直接报错，不会截桌面）。
- **后台测试模式（推荐）**：`background: true` 全程不激活窗口、不抢焦点；输入用 `PostMessage` 发给窗口，截图/采样用 `PrintWindow`；启动时临时把 `run/options.txt` 的 `pauseOnLostFocus` 改为 `false`（停止时恢复），并在系统自动激活游戏窗口时把焦点还给原窗口。

## 目录

```
tools/minecraft-dev-mcp/
  server.mjs                 MCP stdio 服务器（10 个工具）
  install.ps1                离线编译 Win32Helper.exe
  win32/Win32Helper.cs       窗口/DPI/SendInput/PostMessage/截图/WMI 进程树 helper 源码
  bin/Win32Helper.exe        构建产物（已 .gitignore，首次启动自动构建）
  test/mcp-smoke.mjs         轻量 MCP stdio 测试客户端
  test/acceptance.mjs        完整验收脚本（默认后台模式，不抢焦点）
  mcp.example.json           OpenCode V2 mcp.servers 配置示例
  mcp.legacy.example.json    旧式 mcp.<name> 配置示例
  README.md                  本文档
  ACCEPTANCE.md              真机验收结果
  .runtime/                  运行状态、启动日志、窗口截图（已 .gitignore）
.opencode/skills/minecraft-dev-client/SKILL.md   项目级 skill
```

## 安装 / 构建

要求：Windows 10/11 x64、Node.js 18+、.NET Framework 4.x（`C:\Windows\Microsoft.NET\Framework64\v4.0.30319\csc.exe`）。

```powershell
# 在仓库根目录执行
powershell -NoProfile -ExecutionPolicy Bypass -File tools\minecraft-dev-mcp\install.ps1
```

`server.mjs` 启动时如果发现 `bin/Win32Helper.exe` 不存在或比 `Win32Helper.cs` 旧，也会自动调用 `install.ps1` 重新编译。

## MCP 配置示例

### OpenCode V2（`mcp.servers`）

把下面内容合并到 OpenCode 配置（本机全局配置在 `E:\Dev\OpenCode\config\opencode\opencode.json`，也可放到项目 `.opencode/opencode.json`）：

```json
{
  "mcp": {
    "servers": {
      "minecraft-dev-client": {
        "type": "local",
        "command": [
          "node",
          "E:\\Dev\\MC\\Mods\\EscapeFromBlockov\\tools\\minecraft-dev-mcp\\server.mjs"
        ],
        "cwd": "E:\\Dev\\MC\\Mods\\EscapeFromBlockov",
        "environment": {
          "MINECRAFT_DEV_WORKSPACE": "E:\\Dev\\MC\\Mods\\EscapeFromBlockov"
        }
      }
    }
  }
}
```

### 旧式 OpenCode 配置（`mcp.<name>`，与当前本机全局配置一致）

```json
{
  "mcp": {
    "minecraft-dev-client": {
      "type": "local",
      "command": [
        "node",
        "E:\\Dev\\MC\\Mods\\EscapeFromBlockov\\tools\\minecraft-dev-mcp\\server.mjs"
      ],
      "cwd": "E:\\Dev\\MC\\Mods\\EscapeFromBlockov"
    }
  }
}
```

### 通用 stdio MCP 客户端

```json
{
  "mcpServers": {
    "minecraft-dev-client": {
      "command": "node",
      "args": [
        "E:\\Dev\\MC\\Mods\\EscapeFromBlockov\\tools\\minecraft-dev-mcp\\server.mjs"
      ],
      "cwd": "E:\\Dev\\MC\\Mods\\EscapeFromBlockov"
    }
  }
}
```

> 协议：stdio 换行分隔 JSON-RPC 2.0，支持 `initialize`、`notifications/initialized`、`tools/list`、`tools/call`、`ping`。stdout 只输出 MCP JSON，日志写到 `.runtime/mcp-server.log`。

## 10 个 MCP 工具

| 工具 | 说明 |
| --- | --- |
| `minecraft_dev_start` | 后台启动 `gradlew.bat runClient --no-daemon`（可传 `launch_args`），写独立启动日志，轮询 WMI 进程树找到 Minecraft 窗口并记录 PID/创建时间。默认等待窗口 300s。`background: true` 时临时关闭 `pauseOnLostFocus`、恢复被最小化的窗口但不激活、并在系统自动激活游戏时把焦点还给原窗口。 |
| `minecraft_window_state` | 返回进程/窗口是否存在、标题、hwnd、窗口矩形、客户区矩形、最小化/隐藏/移出屏幕、前台状态、屏幕/虚拟屏幕、DPI 缩放、`options.txt` 的 GUI 缩放。 |
| `minecraft_window_focus` | 恢复最小化/隐藏窗口，把移出屏幕或超出工作区的窗口移回可见区域，然后激活到前台。会抢焦点，后台流程不需要调用。 |
| `minecraft_key` | 默认 `SendInput` 发送按键到已激活窗口；`background: true` 时用 `PostMessage` 直接发给窗口，不抢焦点。支持 `A-Z`、`0-9`、`F1-F24`、`ENTER`、`ESC`、`SPACE`、`TAB`、方向键等，支持 `modifiers`（ctrl/shift/alt）、`action`（press/down/up）、`hold_ms`、`wait_ms`。 |
| `minecraft_mouse` | 默认 `SendInput` 鼠标移动/点击；`background: true` 时用 `PostMessage` 发给客户区，不抢焦点。`space` 支持 `window`、`client`（客户区左上角，物理像素）、`screen`；越界拒绝点击；DPI-aware。 |
| `minecraft_wait_screen` | 等待 `main_menu` / `world` / `inventory` 或窗口标题子串。`main_menu` 需 `Sound engine started` + `gui.png-atlas` + `Loaded N entity animations` 并稳定 1.8s；`world` 需日志加入标记并稳定 1.8s；`inventory` 基于世界基线帧与当前帧采样差异。`background: true` 时用 PrintWindow 采样。 |
| `minecraft_open_inventory` | 确认已进入世界 →（默认激活窗口；`background: true` 时不激活）→ 采样基线 → 发送 `E` → 等待画面显著变化 → 截取背包窗口截图并返回绝对路径。未进入世界返回 `NOT_IN_WORLD` 且不发键。 |
| `minecraft_screenshot` | `source=window` 只截 Minecraft 窗口（默认恢复/激活；`background: true` 时用 PrintWindow，不抢焦点；支持 `filename`、`crop`、`overwrite`）；`source=mod_latest` 返回/复制/裁剪 `run/screenshots/efb-ui-*.png` 最新文件。 |
| `minecraft_latest_screenshot` | 返回最新截图（`source=mod`/`tool`/`any`）的绝对路径、宽高、大小。 |
| `minecraft_dev_stop` | 只结束本工具记录的进程树：按 PID + 创建时间 + 进程名校验，先 Minecraft 再 Gradle 最后根 cmd；不按进程名误杀。停止后恢复 `run/options.txt` 备份。 |

## 可复制测试命令（PowerShell）

```powershell
# 工具列表
node tools\minecraft-dev-mcp\test\mcp-smoke.mjs list

# 未启动时的状态 / 停止（应返回清晰错误或 stopped=false）
node tools\minecraft-dev-mcp\test\mcp-smoke.mjs call minecraft_window_state
node tools\minecraft-dev-mcp\test\mcp-smoke.mjs call minecraft_dev_stop

# 完整验收（默认后台模式：不抢焦点，约 20-30 秒）
node tools\minecraft-dev-mcp\test\acceptance.mjs

# 可选：同时验证 F8 模组截图
node tools\minecraft-dev-mcp\test\acceptance.mjs --f8

# 可选：前台模式（会短暂激活游戏窗口，验证 SendInput + 激活流程）
node tools\minecraft-dev-mcp\test\acceptance.mjs --foreground

# 手动后台分步（注意每个工具都带 background=true）
node tools\minecraft-dev-mcp\test\mcp-smoke.mjs call minecraft_dev_start background=true
node tools\minecraft-dev-mcp\test\mcp-smoke.mjs call minecraft_wait_screen target=main_menu timeout_ms=180000
node tools\minecraft-dev-mcp\test\mcp-smoke.mjs call minecraft_screenshot filename=main-menu.png overwrite=true background=true
node tools\minecraft-dev-mcp\test\mcp-smoke.mjs call minecraft_mouse x=427 y=207 space=client background=true
node tools\minecraft-dev-mcp\test\mcp-smoke.mjs call minecraft_wait_screen target=world timeout_ms=45000 background=true
node tools\minecraft-dev-mcp\test\mcp-smoke.mjs call minecraft_open_inventory background=true
node tools\minecraft-dev-mcp\test\mcp-smoke.mjs call minecraft_latest_screenshot source=tool
node tools\minecraft-dev-mcp\test\mcp-smoke.mjs call minecraft_dev_stop
```

> `mcp-smoke.mjs` 的 `call` 支持 `key=value` 写法（PowerShell 友好）、单个 JSON 对象字符串，或 `@args.json` 文件。数组参数请用 `@file` 或 JSON 对象。

## 后台测试流程（推荐）

1. `minecraft_dev_start { "background": true }`：后台启动，记录独立日志和进程树；临时把 `run/options.txt` 的 `pauseOnLostFocus` 改为 `false` 并备份；窗口若被最小化则用 `SW_SHOWNOACTIVATE` 恢复但不激活；若系统自动把游戏窗口带到前台，则把焦点还给启动前的原窗口。
2. `minecraft_wait_screen { "target": "main_menu" }`：等待资源加载完成并稳定。
3. `minecraft_screenshot { "background": true, "filename": "..." }`：`PrintWindow` 只截 Minecraft 窗口，不抢焦点。
4. `minecraft_mouse { "background": true, ... }` / `minecraft_key { "background": true, ... }`：`PostMessage` 发给窗口客户区，不移动用户鼠标、不抢焦点。
5. `minecraft_wait_screen { "target": "world", "background": true }`：等待进入世界并保存世界基线帧。
6. `minecraft_open_inventory { "background": true }`：确认世界 → 采样基线 → `PostMessage` 发 `E` → 轮询画面差异 → `PrintWindow` 截背包图。
7. `minecraft_dev_stop`：只结束记录的进程树，恢复 `run/options.txt` 原内容。

验收脚本 `test/acceptance.mjs` 默认就是这套后台流程，全程不调用 `minecraft_window_focus`，不抢焦点。

## 行为细节

### 启动与进程归属

- 启动命令：`cmd.exe /d /s /c "gradlew.bat runClient --no-daemon"`，工作目录为工作区绝对路径，stdout/stderr 追加到 `.runtime/logs/start-<时间戳>.log`。
- 不使用 `detached: true`：在 Windows 上 `DETACHED_PROCESS` 会让 Gradle/Java 子进程丢失继承的 stdout/stderr 句柄，导致启动日志为空；改用隐藏窗口的非 detached 子进程 + `unref()`，MCP Server 退出后客户端仍继续运行。
- 通过 WMI `Win32_Process` 查询根 `cmd.exe` 的完整后代树，识别 `net.neoforged.devlaunch.Main` / `-Dfml.modFolders=` 的 Java 进程为 Minecraft，记录每个进程的 PID、名称、创建时间。
- 状态保存在 `.runtime/state.json`。`minecraft_dev_stop` 对每个记录项调用 `kill_tree`，helper 先校验创建时间与名称，再按“子进程优先”结束；校验不匹配会拒绝并返回 `PID_MISMATCH`。
- `background: true` 时启动前备份 `run/options.txt` 到 `.runtime/options-backup-*.txt` 并把 `pauseOnLostFocus:true` 改为 `false`；`minecraft_dev_stop` 结束进程后恢复原文件并删除备份。

### 窗口与截图

- 窗口查找优先使用记录的 Minecraft PID；无记录时按标题 + 命令行包含工作区路径匹配；多个同名窗口且无 PID/工作区时返回 `AMBIGUOUS_WINDOW`，不猜测。
- 窗口矩形使用 DWM `DWMWA_EXTENDED_FRAME_BOUNDS`（可见边框），客户区用 `GetClientRect` + `ClientToScreen`。
- 截图优先 `PrintWindow(hwnd, hdc, PW_RENDERFULLCONTENT)`，只取窗口区域；前台模式若返回全黑/纯色则回退到 `CopyFromScreen` 仅窗口矩形，且回退前强制校验窗口可见、未最小化、在前台、与虚拟屏幕有交集。窗口隐藏/最小化/移出屏幕返回 `WINDOW_NOT_VISIBLE`，不会截桌面。后台模式只用 `PrintWindow`，不激活窗口。
- 修复了一个 Windows 坑：helper 以隐藏 `STARTUPINFO` 启动时，对 GLFW 窗口调用 `ShowWindow(SW_SHOW)` 会反而清除 `WS_VISIBLE`；现在统一用 `SW_RESTORE` / `SW_SHOWNOACTIVATE` / `SetWindowPos(SWP_SHOWWINDOW)`。
- 鼠标坐标：`window` 相对可见窗口左上角；`client` 相对客户区左上角（物理像素）；`screen` 为桌面物理像素。helper 启用 Per-Monitor DPI Awareness V2，前台模式用 `SendInput` + `MOUSEEVENTF_ABSOLUTE | MOUSEEVENTF_VIRTUALDESK`；后台模式用 `PostMessage` 发 `WM_MOUSEMOVE` / `WM_LBUTTONDOWN` / `WM_LBUTTONUP` 到客户区。

### 界面判定

- `main_menu`：`run/logs/latest.log` 出现 `Sound engine started`、`textures/atlas/gui.png-atlas`、`Loaded N entity animations`，且最近一次加入标记早于最近一次离开/停服标记；条件满足后还需稳定 1.8s，避免把 Mojang 加载画面误判为主菜单。
- `world`：`latest.log` 最近一次 `logged in with entity id` / `joined the game` 晚于 `left the game` / `Stopping singleplayer server` / `Stopping server`；条件满足后稳定 1.8s 再返回。
- `inventory` / `minecraft_open_inventory`：对客户区做 32×18 网格采样（每格平均色），比较按 `E` 前后的差异；`changed_ratio >= 0.15` 或 `mean_abs_diff >= 5.0` 判定为界面发生显著变化。打开背包会带来暗色遮罩和 GUI，通常差异远高于阈值。

## 验收结果

见 [`ACCEPTANCE.md`](./ACCEPTANCE.md)。
