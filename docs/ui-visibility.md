# 客户端 UI 可见范围

所有自定义客户端 UI 都用 `ui/ClientUiContext` 判断可见范围。主菜单、世界加载、多人连接和模组配置界面没有活动世界会话，因此不显示任何游戏内 HUD、装备页、医疗页或调试菜单。

## 游戏内可见

以下 UI 只在客户端拥有活动玩家与世界会话时生效（`ClientUiContext.isGameplaySession`）。

| UI | 入口 | 可见/触发条件 |
| --- | --- | --- |
| 健康 HUD、体力 HUD、创口流血特效 | `health/client/HealthClientModEvents` 注册的 GUI 图层 | 仅无遮挡游戏视口显示（`canRenderGameplayHud`）：有活动会话、无打开的 Screen、未按 F1 隐藏 GUI、不是旁观者。打开暂停菜单或任何背包/界面后自动隐藏。 |
| 物品栏健康详情与拖放部位提示 | `HealthClientGameEvents` / `MedicalScreen` 的容器前景事件 | 仅在游戏内物品栏界面中绘制；只作用于 `InventoryScreen`、`CreativeModeInventoryScreen` 及已实现的面板接口。 |
| 药品使用进度、第一人称手部/道具动画与镜头反馈 | `MedicalHands` | 需要活动游戏会话；进度 HUD 仅在无 Screen 且 GUI 可见时显示。右键取消和手部渲染不会在主菜单触发。 |
| 战术装备页（塔科夫式装备/背包页） | `TacticalInventoryEvents` | 仅在活动会话中拦截原版 `InventoryScreen` 并以服务端菜单打开；其前景交互也要求活动会话。作为模态 Screen 打开时，常驻 HUD 图层不会绘制。 |
| 医疗页 | `MedicalScreen` | 只由游戏内物品栏中的医疗物品交互打开，关闭后回到原物品栏 Screen；主菜单无法进入。 |
| 调试菜单 | `DebugClientEvents` / `DebugMenuScreen` | 仅在活动会话中按 Alt+V 打开；聊天输入期间不抢占按键。它可覆盖游戏内暂停界面等当前 Screen，但不会在主菜单或连接界面打开；关闭时恢复父 Screen。 |
| 对局管理 | `RaidAdminScreen` / `RaidNetwork` | 调试菜单的工具页进入。仅在当前界面请求和展示数据，服务端每次核验单机房主或 OP 权限，关闭后不保留跨服缓存。 |
| 快捷操作按键 | `QuickActionClientEvents` | 活动会话中才转发到服务端，主菜单不发送网络请求。 |
| 物品详情提示框 | `InspectEvents` | 仅在外层界面确实请求物品 Tooltip 时补充内容，不注册常驻图层。 |

## 主菜单可见

- 不显示模组自定义 HUD、装备页、医疗页、药品进度或调试菜单。
- `ModeScreen` 仅替换原版标题页的首次入口，提供本地行动、多人服务器和开发环境调试服。按 Esc 或「Minecraft 菜单」进入原版标题页。原版标题页左上角可返回模式选择。世界选择、多人连接和加载仍由原版负责。
- 本地模式进入世界后，`LocalCampaign` 等待首次可交互的游戏画面，再向服务器请求 `StashMenu`。仓库不会在模式选择页或连接中打开。
- 今后若增加主菜单专用 UI，必须显式使用 `ClientUiContext.isMainMenu` 限定范围，不能复用游戏内 HUD 的注册入口。

## 上下文校验约定

- 仅显示常驻 HUD：`canRenderGameplayHud(mc)`。
- 处理无遮挡游戏输入：`isUnobstructedGameplay(mc)`。
- 打开或管理游戏内模态界面、发送游戏操作：`isGameplaySession(mc)`。
- 主菜单专用内容：`isMainMenu(mc)`。
