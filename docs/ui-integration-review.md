# 背包与医疗 UI 接入审查

## 结论

当前实现仍然是“原版 `InventoryScreen` + 前景覆盖层”，还没有真正替换原版背包背景。槽位、菜单和医疗拖放语义保持完整，主要风险集中在背景替换方式、右侧详情区的物品丢弃洞、窄窗口布局和调试截图。

PR #3 不建议直接合并。它与当前主分支在 `EscapeFromBlockov.java` 有冲突；解决冲突后可以编译，但 `Items.csv` 分隔符和生成脚本会造成确定的功能回归。

## 一、当前 UI 接入链路

- `TacticalInventoryEvents` 监听 `ContainerScreenEvent.Render.Foreground`，只调用 `TacticalInventoryScreen.render(...)`。
- 原版 `InventoryScreen.renderBg(...)` 仍会绘制 `INVENTORY_LOCATION` 背包贴图和玩家预览，`renderLabels(...)` 仍会绘制原版标题。
- NeoForge 1.21.1 的 `AbstractContainerScreen.render(...)` 顺序是：`renderBackground -> Background 事件 -> widgets -> slots -> labels -> Foreground 事件 -> 鼠标拖着的物品`。
- 因此 `TacticalInventoryScreen` 当前只是边框、标签和右侧详情面板的叠加层。若把整块背景放到 `Foreground` 里绘制，会盖住槽位和物品；背景必须在 `renderBg` 或 `Render.Background` 阶段完成。
- `HealthHudLayer.renderInventoryPanel(...)` 在 `ContainerScreenEvent.Render.Foreground` 绘制左侧健康面板，与 `TacticalInventoryEvents` 的两个前景监听器没有取消关系。

## 二、真正替换原版背包背景的最小方案

推荐保留 `InventoryScreen` 体系，通过 `ScreenEvent.Opening` 把普通生存背包替换为 `InventoryScreen` 的子类：

1. 子类重写 `renderBg(...)`，不再 `blit` 原版贴图，改为绘制像素风背景；玩家预览可以省略，也可以复用 `InventoryScreen.renderEntityInInventoryFollowsMouse(...)` 重画。
2. 子类重写 `renderLabels(...)`，接管标题，避免原版标题叠在新背景上。
3. 子类继承 `InventoryScreen`，所以它仍是 `instanceof InventoryScreen`。现有的 `HealthClientGameEvents`、`HealthHudLayer` 和 `MedicalScreen.isInventory(...)` 判断都不需要改。
4. 槽位继续由原版 `InventoryMenu` 和 `AbstractContainerScreen.renderSlot(...)` 绘制，鼠标点击、Shift 点击、快速合成和医疗拖放逻辑都不需要改。
5. 背景在 `renderBg` 阶段画，右侧详情、左侧健康面板和拖放目标提示继续留在 `Render.Foreground` 阶段画。
6. 创意背包的无限物品逻辑会切换到 `CreativeModeInventoryScreen`，替换逻辑只处理普通 `InventoryScreen`。

备选方案是在 `InventoryScreen#renderBg` 上增加客户端 Mixin，在 `HEAD` 取消原版背景并改画新背景。它改动更小，但需要新增 Mixin 并锁定方法签名。

不建议长期使用 `Render.Background` 覆盖原版背景：原版仍会先绘制一遍贴图和玩家，且原版标题、配方书仍可能残留。它可作为临时视觉叠加方案。

## 三、医疗拖放必须保持的约束

- `HealthHudLayer.panel(...)` 同时被绘制、`inInventoryPanel(...)` 和 `partAt(...)` 使用。改了左侧面板位置或缩放，却没同步这一处计算，就会导致点击和命中区域错位。
- `MedicalScreen` 依赖 `screen instanceof InventoryScreen || CreativeModeInventoryScreen`。替换屏幕时保留 `InventoryScreen` 子类最稳妥。
- `MedicalScreen` 通过原版菜单把物品放回原槽位，再发送 `MedicalRequest`。不能绕过 `Menu.clicked` / `handleInventoryMouseClick`，否则客户端槽位与服务端撤销操作会不同步。
- `MedicalScreen.click(...)` 和 `release(...)` 只保护 `HealthHudLayer.inInventoryPanel(...)`。携带医疗物品时，鼠标在右侧 `TacticalInventoryScreen` 详情面板上点击或松开不会被拦截，原版 `hasClickedOutside(...)` 会把它当作界外丢弃，可能触发 `ClickType.THROW`。建议把右侧详情面板也纳入保护区域，或在携带医疗物品且鼠标位于任意可见 UI 面板时拦截界外丢弃。

## 四、明确问题

### 1. 高：调试截图文件名没有扩展名，且聊天回调不在主线程

- `DebugCapture.captureUi(...)` 传入的是 `efb-ui-yyyyMMdd-HHmmss`，没有 `.png`。`Screenshot.grab` 在显式文件名分支不会自动补后缀，实际生成文件无扩展名，但聊天消息声称是 `.png`。
- 同一秒内连续按两次会生成同名文件并覆盖。
- `Screenshot.grab` 的保存回调在 `Util.ioPool()` 线程执行；`DebugCapture` 在回调里直接调用 `minecraft.gui.getChat().addMessage(...)`。原版自己会通过 `minecraft.execute(...)` 切回主线程。
- 建议：文件名追加 `.png` 并加入毫秒或唯一序号；回调改为 `minecraft.execute(() -> ...)`。
- F8 已通过 `RegisterKeyMappingsEvent` 注册；`@EventBusSubscriber` 在 NeoForge 21.1.268 会自动把 `IModBusEvent` 监听器挂到模组总线，不需要额外写 `bus = MOD`。

### 2. 高：PR #3 的 `Items.csv` 会破坏物品详情注册

- PR #3 把 `src/main/resources/Items.csv` 从 Tab 分隔改成逗号分隔。
- `InspectEvents.Setup.registerLoot()` 仍执行 `row.strip().split("\\t+")` 并要求 `data.length == 5`。
- 用同一规则核对：当前 `HEAD` 的 19 条物品行全部可被读取；PR #3 的结果为 0/19，全部静默跳过。
- 结果是所有依赖 `Items.csv` 的 `ItemInspectApi` 附加分类/价格信息消失。

### 3. 高：PR #3 的生成脚本会清空已有翻译

- PR #3 的 `generate_assets.ps1` 先只根据 `Items.csv` 构造 `$zh`，然后直接覆盖写入 `zh_cn.json` 和 `en_us.json`。
- 后面的“保留旧翻译”循环再从已经被覆盖的文件读取，因此无法恢复 HUD、医疗、配置和命令翻译。
- 当前主分支已经改成保留既有翻译的版本，不应合入这个旧写法。

### 4. 中：PR #3 的搜索客户端状态不会同步

- `LootSearchHandler.startSearch(...)` 只在服务端调用，却写入进程内的 `static clientSearching/clientTicksLeft/clientTotalTicks`。
- 这些字段没有网络同步，客户端查询 `isClientSearching()` 等接口时始终看到默认值，不能代表玩家实际搜索状态。
- 若后续搜索 UI 使用这些接口，会显示错误状态。
- `SEARCHING` 使用普通 `HashMap`，且缺少玩家登出清理；多人或重登场景存在残留计时风险。

### 5. 中：窄窗口和低逻辑高度布局会消失或裁切

- 右侧详情面板至少需要 116 逻辑像素可用宽度。未打开配方书时，屏幕逻辑宽度小于 440 就会完全隐藏。例如 854x480、GUI 缩放 2 时逻辑宽度约 427，右侧详情不可见。
- 配方书打开时，原版背包右移。逻辑宽度 427 左右时，左侧健康面板和右侧详情面板都会被判定为无空间而隐藏。
- 左侧健康面板只有横向缩放，没有按高度缩放。逻辑高度低于约 163 时，147 高的健康面板会从底部裁切。
- `StaminaHudLayer` 在逻辑宽度低于约 450 时会被夹到屏幕右缘并与快捷栏重叠；逻辑高度低于 50 时还会越出底边。
- `MedicalScreen` 的二级选择面板固定约 236x214。逻辑高度不足 214 时，顶部标题或底部按钮会越界。
- 右侧详情面板在高度约 108 到 150 之间时，内容区底界会高于详情起始行，导致正文不可见，同时底部统计可能与提示文字重叠；建议低于紧凑阈值时隐藏详情正文，或增加紧凑布局。

### 6. 中：语言键

- 新 UI 用到的 `tactical.*`、`stamina.*`、`health.*`、`inspect.*` 和按键语言键在 `zh_cn.json` 与 `en_us.json` 中都存在。
- 当前 `zh_cn` 有 230 个键，`en_us` 有 213 个键，`en_us` 缺少 17 个配置提示或方块名键。
- `en_us` 中还有 18 个电子物品名称直接使用了中文值。新 UI 不受影响，但英文界面会出现中文和未翻译键。

## 五、PR #3 合并完整性

### 合并测试

- `git merge-tree --write-tree --messages HEAD origin/pr/3` 只报告一个文本冲突：`EscapeFromBlockov.java`。
- 在临时 worktree 中以 `origin/pr/3` 合并 `main`，保留主分支的 `HealthAttachments`、`StaminaAttachments`、`ItemUseApi` 和单次 `LootSearchHandler` 注册，同时保留 PR 的 `SEARCH_QUERY` 后，`gradlew compileJava` 成功。
- `models/medical/Vaselinebalm.bbmodel` 在 PR 分支上不存在是因为 PR 基于旧提交；测试合并结果会保留该模型，没有删除模型的风险。
- `LootPool`、`ModTags` 和新增标签 JSON 与已注册物品 ID 可以编译一致；所有标签引用的物品都在 `ModItemsRegistryHelper.MISC_IDS` 中。

### 合并决策

不建议直接合并 PR #3。需要先处理以下问题：

1. 基于当前 `main` 重做或精选提交，手动解决 `EscapeFromBlockov.java`，保留健康、体力、物品使用、生存附件注册，并确保 `LootSearchHandler` 只注册一次。
2. 恢复 `Items.csv` 的 Tab 分隔，或同步修改 `InspectEvents` 解析逻辑并添加兼容测试。
3. 移除 `generate_assets.ps1` 的覆盖写回退，保留主分支的增量翻译逻辑。
4. 删除或实现真正的搜索状态网络同步，给搜索状态补上登出清理。
5. 若保留 PR 的搜刮逻辑，重新验证 `LootPool` 生成的战利品、重复搜索和满背包行为。

当前工作树还存在尚未提交的 `SurvivalAttachments` 注册。实际合并时同一区域会再产生一个冲突，必须保留该注册。

## 六、验收命令

```powershell
.\gradlew.bat compileJava --console=plain
.\gradlew.bat -PmedicalTests runGameTestServer --console=plain
.\gradlew.bat build --console=plain
```

本次已执行：

- 当前工作树 `compileJava`：成功（UP-TO-DATE）。
- PR #3 临时合并后 `compileJava`：成功。
- PR #3 合并检查：发现 `EscapeFromBlockov.java` 冲突。
- 语言键与 CSV 读取规则：通过脚本核对。
