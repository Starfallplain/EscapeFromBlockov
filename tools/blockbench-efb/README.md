# EFB GeckoLib 工作流（Blockbench 插件）

面向 EscapeFromBlockov 医疗物品模型/动画的 Blockbench 5 插件：在 Blockbench 里预览和编辑第一人称手部动作，并提供 GeckoLib 动画检查与一键同步到项目资源。

- 插件文件：`tools/blockbench-efb/efb_geckolib_workflow.js`（单文件，直接加载）
- 源码：`tools/blockbench-efb/src/motion-core.mjs`、`src/plugin.mjs`
- 重新构建：`node tools/blockbench-efb/build.mjs`

## 安装

1. Blockbench 需要是 5.x（本项目在 5.2.4 上验证），并已加载 **GeckoLib** 插件（能打开 `GeckoLib Animated Model` 格式、`models/medical/*.bbmodel`）。
2. 在 Blockbench 菜单 **文件 → 插件 → 从文件加载插件** 选择 `tools/blockbench-efb/efb_geckolib_workflow.js`。
   - 文件名必须保持 `efb_geckolib_workflow.js`（插件 ID 与文件名一致）。
   - 也可以把该文件复制到 `%APPDATA%\Blockbench\plugins\efb_geckolib_workflow.js` 后重启 Blockbench。
3. 打开一个医疗模型（如 `models/medical/injector.bbmodel`），切到 **动画模式**，右侧栏会出现 **EFB 动画** 面板。
   - 如果右侧栏被 MCP、大纲、骨骼等面板挤占，可折叠/关闭它们，或拖动右侧栏边缘加宽；面板内容可上下滚动。

## 功能

### 1. 手部动作预览

- **与项目 Java 动作同步**：`src/motion-core.mjs` 逐公式移植了 `MedicalMotion`、`DoseMotion`、`FixationMotion`、`DressingMotion` 中第一人称双手的关键帧数学（`forearm / operating / supporting / item` 矩阵、`grip / support / blend / wind / forceps` 等）。播放/拖动 Blockbench 时间轴时，手部动作跟随当前动画 `t = 时间 / 动画时长`（`use` 为 2.0s）。
- **未注册模型名 / 新模型文件**：不再因为模型名不在 Java 手部动作表里而禁用手部预览或导出。未注册名默认回退到通用双手持握动作（起手 / 持握展示 / 收手，`motion-core.mjs` 的 `genericMotion`）；面板新增 **动作模型** 下拉，可让预览借用任一已注册动作族（如针剂的拔帽/推注节奏），变体列表随所选动作族切换，也可直接「烘焙程序动作」把回退动作转成可编辑关键帧。预览、相机预设、取键/烘焙共用同一个动作解析入口，未知动作/模型名只提示不崩溃。
- **两种视角**（面板中切换，按项目保存）：
  - **第一人称（相机）**：整件物品按 Java 的 `motion.item` 在相机空间移动/缩放/旋转，双手在相机空间配合，并包含 `MedicalHands.render` 的收手下沉与 `-12°` 偏转；相机自动对齐到游戏第一人称位置（FOV 70）。播放时就是游戏内的第一人称构图。
  - **物品局部**：把物品固定在原点，双手按相对物品的位置绘制；相机自动取“手部对侧”视角，便于对准握点和骨骼关键帧。
  - 相机被拖动后，点 **重置视角** 可重新对齐。
- **长按/自动收手**：为了在 `t=0` 的静止帧也能看见物品与手（游戏里此时整幅画面在屏幕下方），第一人称预览把 Java 的相机空间下落位移 `.81 blocks` 按 42% 衰减，偏转角度保持原值；其余动作（抬起、拔帽、翻腕、推注、缠绕、收手等）不变。
- **变体切换**（对应 Java 的 `id.equals(...)` 分支）：
  - `injector`：自动注射器（默认）/ 吗啡（手动推杆，无自动点击）
  - `wrap`：卷式绷带 / CALOK-B 压迫敷料
  - `strap`：CAT / Esmarch（拉带幅度 1.25×）
  - `splint`：标准 / 铝制（倾角 32°）/ TIGZ ResQ（倾角 14°）
  - `salve`：凡士林等（默认）/ 金星软膏（额外的拧紧动作）
  - `blister`、`pouch`、`surgery`：通用程序动作（`pouch` / `surgery` 的逐件差异只在动画和包内骨骼上，手部程序动作共用）
- **手臂外观**：操作手 / 辅助手可分别隐藏；支持纤细手臂（slim）与袖口层开关——它们同时改变 `MedicalMotion` 的 `height/depth`、手臂几何和偏移，与 Java 逻辑一致；自带像素默认皮肤，也可点 **载入皮肤** 选择 64×64（或 128×128）玩家皮肤 PNG，应用于手臂。
  - 预览固定为右手场景（操作手=右臂、辅助手=左臂）。游戏里左手模式是整幅画面（物品+双手）镜像，握点相对物品的关系等价。
- **手部时间条**：面板中的迷你时间条显示分段相位（如 取针/拔帽/翻腕/扎入/推注/收手）和黄色手部事件刻度；点击或拖动可跳转时间轴。**上一个事件 / 下一个事件** 在 Java 动作的关键时刻间跳转（如拔帽、自动点击、推注、按扣、缠绕等）。
- **实机信息**：显示当前变体的实机使用时长范围（tick → 秒）与 Java `setAnimationSpeed(40 / ticks)` 对应的播放倍速。

### 2. 手部关键帧编辑

- **程序动作 / 自定义关键帧** 两种模式：
  - 程序动作：直接显示 Java 移植动作。
  - 自定义关键帧：在 `项目` 内保存可编辑的手部关键帧，覆盖程序动作；没有关键帧时仍回退到程序动作。
- **烘焙 / 取键**：
  - 选好烘焙间隔后点 **烘焙程序动作**：在 `t=0..1` 采样程序动作生成整套关键帧（如 `0.10s` 间隔 = 21 个键）。
  - **在播放头取键**：把当前时刻的 Java 程序动作姿态写成一个键（用于做稀疏关键帧）。
  - 关键帧时间用归一化 `t`（0..1）保存，因此 `use` 时长变化后仍对齐相位。
- **编辑**：
  - 点关键帧时间标签可选中并跳到该时间。
  - **操作手 / 辅助手** 各 6 个数值：物品局部坐标的位置 `X/Y/Z`（px，与 Blockbench 中模型同一单位）和旋转欧拉角 `俯仰/偏航/翻滚`（度，YXZ 顺序）；修改后实时反映到 3D 预览。
  - **移到播放头**：把选中键改到当前时间；若同时间已有键则替换。**删除** / **清空** 同理。
  - 关键帧之间位置线性插值、旋转四元数球面插值、缩放线性插值，缓动为 smoothstep。
- **保存位置**：写入 `.bbmodel` 的自定义属性 `efb_hand_action`（`Property` 注册在 `ModelProject` 上，随 Ctrl+S 保存，也随“同步到项目”写回源文件）；不会进入 GeckoLib 的 `.animation.json`，不影响游戏导出。
- 自定义关键帧只覆盖 Blockbench 里的手部预览，**不会自动改写 Java 动作代码**；若要把改好的手部姿势用到游戏里，需要同步修改 `MedicalMotion` 等 Java 类（或后续为 Java 侧增加读取该数据的逻辑）。

### 3. 动画检查与快捷修复

检查当前项目并在面板列出结果（✓ 通过 / ! 警告 / × 错误）：

- 模型格式为 `geckolib_model`
- 模型名是否注册 Java 手部动作（未注册时警告并说明回退来源：通用动作或借用的动作族，不阻止预览/导出）
- Java 相关骨骼是否存在（`REQUIRED_BONES`，位于 `src/plugin.mjs` 顶部，可按当前模型调整）
- 存在名为 `use` 的动画（`MedicalItem` 固定触发 `use`）
- `use` 时长为 2.0s、循环模式为 `once`
- 动画骨骼数 / 关键帧总数、是否存在已删除骨骼的轨道、关键帧时间是否超出 `0..length`
- 每条有动画的通道在 `0s` 与 `length` 是否有首/尾静止键（缺失时列出前几项）

可用的快捷修复：

- **规范 use 为 2.0s / once**：直接修正 `use.length` 与 `use.loop`（带撤销记录）。
- **补齐首尾静止键**：仅在缺失的首/尾时间点创建静止关键帧（旋转/位置为 0，缩放为 1）；不覆盖已有键。

### 4. 一键同步到项目资源

- 自动从当前 `.bbmodel` 路径识别项目根目录（要求保存在 `models/medical/<name>.bbmodel` 下，例如路径中包含 `/models/medical/`）；也可在面板中手动填写/修改项目根目录。根目录按项目保存在 `efb_hand_action.root`。
- 点 **导出 geo + animation + bbmodel 到项目** 会重新编译并覆盖写入：
  - `src/main/resources/assets/escapefromblockov/geo/medical/<name>.geo.json`
  - `src/main/resources/assets/escapefromblockov/animations/medical/<name>.animation.json`
  - `models/medical/<name>.bbmodel`
- 导出细节：
  - geo 的 `identifier` 写成 `geometry.<name>`。
  - geo 的 `visible_bounds_*` 在 **rest pose（时间轴 0）** 下采样（Blockbench 用当前世界变换算包围盒），导出后恢复时间轴、播放状态和 `Project.visible_box`，所以导出结果不受当前播放头影响。
  - animation 使用 Blockbench 的 GeckoLib 动画编译结果，并把 `{"vector":[...]}` 归一成项目现有资源使用的普通数组；其它字段（如 bezier 烘焙出的线性键）保持 GeckoLib 插件输出。
  - 源 `.bbmodel` 用 `autoStringify` 风格写出（tab 缩进、CRLF），包含 `efb_hand_action` 手部关键帧与设置。
  - 只覆盖上述 3 类文件，不改贴图、语言或 Java 源码。
- 注意：导出以 **当前 `.bbmodel` 工程** 为准。如果该工程与现有 `.animation.json`/`.geo.json` 本来就不一致（例如 bbmodel 里存在 bezier 关键帧，编译后会烘焙成多条线性键；或 visible bounds / 模型结构有改动），同步后资源会变成当前工程的编译结果。建议首次使用前先 `git diff` 核对生成结果。

## `efb_hand_action` 数据格式

```json
{
  "version": 1,
  "variant": "morphine",
  "view": "camera",
  "mode": "custom",
  "showHands": true,
  "showOperating": true,
  "showSupporting": true,
  "slim": false,
  "sleeve": true,
  "root": "",
  "keys": [
    {
      "t": 0.4,
      "op": { "p": [-2.55, 11.39, 2.34], "q": [0.1, 0.7, 0.0, 0.7], "s": 44.44 },
      "sup": { "p": [-8.02, -1.62, 9.02], "q": [0.0, 0.6, 0.1, 0.8], "s": 44.44 }
    }
  ]
}
```

- `t` 为归一化时间 0..1；`op`/`sup` 分别为操作手/辅助手在物品局部空间的手腕位姿：`p` 位置（px）、`q` 四元数（xyzw）、`s` 比例（烘焙时 `motion.item` 逆矩阵的像素/方块比例，用于保持与 Java 手臂相同的视觉尺寸）。
- 数据由插件维护；手改 JSON 时保持 `keys` 按 `t` 升序即可（加载时会清洗/排序）。

## 开发与维护

```bash
node tools/blockbench-efb/build.mjs        # 生成 efb_geckolib_workflow.js
node --check tools/blockbench-efb/efb_geckolib_workflow.js
node tools/blockbench-efb/tests/motion-core.test.mjs   # motion-core 回归测试（无需 Blockbench）
```

- `src/motion-core.mjs`：无 Blockbench/Three 依赖的纯 JS 数学（`Mat4`、`Vec3`、`ease`、`MedicalMotion` 及三组 Motion）。本次交付时用同一组 Java 源文件和 JOML 跑了 1,344 组对照（8 个模型族 × 全部变体 × slim/sleeve × 24 个时间点），`item / operating / supporting` 矩阵与 Java 最大差值 < 7e-7。若以后修改 Java 的 `MedicalMotion / DoseMotion / FixationMotion / DressingMotion`，需要同步更新此文件（并同步 `PHASES`、`MARKERS`、`FAMILIES` 里的变体和时间）。
- `src/plugin.mjs`：数据表、项目属性、Three.js 手部/物品克隆渲染、相机预设、手部关键帧、检查修复、导出和 Vue 面板。

### 已知边界

- 通用回退动作只是占位姿态：未注册模型要得到贴近实机的手部预览，可在「动作模型」里借用心近的 Java 动作族并烘焙自定义关键帧，或在 `motion-core.mjs` 中为该模型移植动作。
- 3D 预览只绘制 **物品模型（动画同步）+ 两条方块手臂**；`MedicalBand` 的程序化布带条带、`ThirdPersonMedicalMotion` 的第三人称全身动作，以及 `MedicalMotion.props`（`press/lid/supply/tool/bandage` 等被 Java 脱离父骨骼单独摆放的部件）没有在插件里重绘。被脱离部件在 GeckoLib 资源里由物品自己的 `use` 动画驱动骨骼，因此物品预览仍按动画显示它们；第三人称动作目前只能以 Java 代码为准。
- 第一人称预览不模拟 `MedicalHands.cameraAngles` / `cameraFov` 的镜头晃动和 FOV 变化，只模拟手臂/物品的相机空间变换、整幅画面的收手下沉（42% 衰减）与 `-12°` 偏转。
- 手臂预览固定右手场景；左手模式在游戏里是整幅画面镜像，握点关系一致。
- 自定义手部关键帧仅用于 Blockbench 预览，不改写 GeckoLib 动画导出或 Java 运行时。
- 切换纤细/袖口/变体后若要继续编辑自定义关键帧，建议重新烘焙（关键帧是按烘焙时的物品比例和 slim 参数采样的）。
