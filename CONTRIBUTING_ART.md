# 模型与动画贡献指南

欢迎给 EscapeFromBlockov 做模型、像素贴图、物品栏图标或使用动画。可以只接其中一项。你用 Blockbench 完成作品，把可编辑工程和预览交给项目成员即可。我们负责导出、接入模组和游戏内验收。

第一次用 GitHub、还没装 Blockbench 插件？先看 [美术 GitHub 零基础协作指南](CONTRIBUTING_ART_GITHUB.md)：从注册、Fork、建分支、安装 EFB 插件到发起 PR 都有逐步说明；只想先交作品，也可以直接打包发给项目成员。

## 第一次做，先改一个夹板

1. 从项目对应分支下载 ZIP，或请项目成员发你要用的工程和贴图。安装桌面版 Blockbench，在插件管理器里搜索并安装 **GeckoLib** 的模型与动画插件。列表中可能显示为 **GeckoLib Models & Animations** 或 **GeckoLib Animation Utils**。项目还自带 EFB 动画插件（手部预览、动画检查和导出），安装方法见 [美术 GitHub 零基础协作指南](CONTRIBUTING_ART_GITHUB.md)。[下载 Blockbench](https://www.blockbench.net/downloads) · [插件安装说明](https://wiki.geckolib.com/docs/geckolib5_6/setup/blockbench/the-plugin/) · [旧版插件说明](https://github.com/bernie-g/geckolib/wiki/Making-Your-Models-%28Blockbench%29)
2. 打开夹板工程，先「另存为」一份副本。切到动画模式播放 `use`，在 Outliner（右侧层级列表）找到 `clasp` 扣件组。试着调整扣件松开、就位、合拢的三个姿势，重点看枢轴是否落在扣件的铰接处。[夹板样例工程](models/medical/splint.bbmodel)
3. 从正面和斜侧面各播一遍。截一段短视频，或截「松开、就位、合拢」三张图，把作品和一句改动说明发给项目成员。做到这里就可以开始反馈。这个样例适合练手，接正式任务时可以只改一个动作或一张贴图。

## 做成游戏里看得清的样子

- **模型**采用 Minecraft 方块风。先做出容易辨认的轮廓，再用贴图画接缝、刻度和色带。针帽、推杆、扣件这类会动的零件放进各自的骨骼组，枢轴摆在它们实际旋转或滑动的位置。
- **贴图和图标**跟随样例的尺寸。现有医疗用品用 `64 × 64` PNG 做模型贴图，用 `32 × 32` 透明底 PNG 做独立的物品栏图标。图标按快捷栏大小缩小后看一遍，检查同类物品是否还能分清。[夹板贴图](src/main/resources/assets/escapefromblockov/textures/medical/splint.png) · [夹板图标](src/main/resources/assets/escapefromblockov/textures/medical/icons/splint.png)
- **动作**先画拿起、准备、接触、操作、收回的关键姿势，再补过渡。用慢放或逐帧检查针尖、钳尖、绷带和手的接触。关键动作给一点停顿，结束把活动件收回到便于衔接静止状态的位置。
- **素材来源**可以观察《逃离塔科夫》里的器材结构和操作顺序。项目发布的模型、贴图、图标和关键帧请自行制作，原作解包素材留作本地参考。用到第三方素材时，随交付附上作者、来源和允许随开源项目分发的许可。

## 改现有医疗用品时

现有医疗用品按系列共用模型和动画，每件物品有自己的贴图和图标。例如 `cms` 与 `surv12` 共用 `surgery` 工程。改共用骨架、UV（模型表面对应的贴图位置）或动作时，请在交付说明里标出改了什么，方便项目成员一起检查其他同系列物品。[医疗工程目录](models/medical)

现有医疗动画统一叫 `use`，工程时长 **2 秒，播放一次**。游戏会按各物品的使用时间拉伸或压缩动作。沿用样例的骨骼名、枢轴、模型比例和贴图布局，接入时能直接对比。若造型需要改变这些内容，或移动了拔帽、按压、夹合等关键动作的时间，请一并记录。

玩家双手、镜头和第一人称贴在手臂上的布带由游戏端配合播放。Blockbench 里可以先用截图和时间标记说明「哪只手该抓哪里」「哪一帧接触」「什么时候松手」。项目成员会据此对齐游戏内动作。

## 交付给项目成员

| 交什么 | 需要包含什么 |
| --- | --- |
| 可编辑工程 | `.bbmodel` 文件。仅改贴图或图标时可单独交 PNG。 |
| 外部图片 | 这次改过的模型贴图和物品栏图标分别提供 PNG。模型引用外部贴图时也把原文件带上。 |
| 预览 | 模型给正面和斜侧面截图。动画给一段短视频、GIF 或几张关键帧截图，带上关键动作的时间。 |
| 简短说明 | 物品名或 ID、改动内容、影响的共用骨架或关键帧，以及想让项目成员在游戏里重点看的地方。 |

例如「夹板 `splint`。保留了 `clasp` 骨骼名，调整了扣件枢轴。约 0.45 秒打开，约 1.3 秒合拢。请看合拢时手有没有挡住扣件。」可以直接把文件打包发给项目成员；想自己通过 GitHub 提交，按 [美术 GitHub 零基础协作指南](CONTRIBUTING_ART_GITHUB.md) 走一遍 Fork → 分支 → PR 即可。

## 仓库文件对应关系

这一节供想自己放文件的贡献者和负责接入的项目成员使用。Blockbench 的可编辑工程放在 `models/medical/`。下表中游戏资源的路径都相对于 [资源目录](src/main/resources/assets/escapefromblockov)。

| 文件 | 路径 | 夹板示例 |
| --- | --- | --- |
| GeckoLib 模型 | `geo/medical/<系列>.geo.json` | `geo/medical/splint.geo.json` |
| GeckoLib 动画 | `animations/medical/<系列>.animation.json` | `animations/medical/splint.animation.json` |
| 模型贴图 | `textures/medical/<物品ID>.png` | `textures/medical/splint.png` |
| 物品栏图标 | `textures/medical/icons/<物品ID>.png` | `textures/medical/icons/splint.png` |

接入后，项目成员会在游戏里检查物品栏辨识度、左右手持握、转动镜头时的遮挡以及取消使用时的表现。需要修改的地方可用游戏截图或录像标记，再回到 Blockbench 调整。
