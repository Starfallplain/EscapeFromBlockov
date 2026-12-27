# 美术贡献：GitHub 零基础协作指南

这份指南写给第一次用 GitHub 的美术同学。目标是不写代码、不背命令，用鼠标把自己的模型、贴图、图标或动画，通过一个 Pull Request（PR）交给项目。

- 想了解做成什么样、文件规格和验收标准：先看 [模型与动画贡献指南](CONTRIBUTING_ART.md)。
- 想查 EFB 插件每个面板和参数的详细说明：[tools/blockbench-efb/README.md](tools/blockbench-efb/README.md)。
- 本文只讲：装软件和插件 → 建分支 → 保存并提交 → 推送 → 开 PR → 按反馈修改。

> 两位美术请各用自己的 GitHub 账号，各自 Fork、各自建分支，贡献记录会分别记在各自账号下。两个人要改同一个共用模型时，先商量好谁负责最终提交，避免互相覆盖。
>
> 如果某一刻完全卡住，也可以把 `.bbmodel`、PNG 和预览打包发给项目成员代交；但学会下面这套流程后，你就能直接和项目同步，不用每次等人代传。

## 0. 先认识几个词

| 词 | 可以把它理解成 | 在这里你要做什么 |
| --- | --- | --- |
| 仓库 Repository | 项目的文件夹 + 历史记录 | 原项目是 `Starfallplain/EscapeFromBlockov`，你不能直接改它 |
| Fork | 把原项目复制一份到你自己的账号下 | 点一次 Fork，之后都改你自己的副本 |
| 分支 Branch | 副本里的一条独立工作线 | 每件作品新建一条分支，例如 `art/xiaoming-splint`；`main` 保持干净 |
| 提交 Commit | 给当前改动拍一张本地快照 | 在 GitHub Desktop 里写一句说明，点 Commit |
| 推送 Push | 把本地提交上传到 GitHub | 点 `Publish branch` 或 `Push origin` |
| PR（Pull Request） | 向项目发请求：请审核并合并我的分支 | 在 GitHub 网页上填写说明、放预览图，等维护者审核 |

整个流程：

```text
Fork（复制到自己账号）
  → Clone（下载到电脑）
  → 新建分支
  → Blockbench 制作并保存
  → Commit（本地提交）
  → Push（上传到自己的 fork）
  → 开 PR 到 Starfallplain/EscapeFromBlockov 的 main
  → 按审核意见修改 → 维护者合并
```

## 1. 第一次准备（只做一次）

### 1.1 注册 GitHub 并安装 GitHub Desktop

1. 打开 <https://github.com/signup> 注册一个 GitHub 账号，记住用户名和密码。
2. 打开 <https://desktop.github.com/> 下载并安装 **GitHub Desktop**（Windows / macOS 都有）。
3. 安装后打开 GitHub Desktop，选择 `Sign in to GitHub.com`（登录到 GitHub.com），用刚才的账号登录。
4. 如果它让你填写 Name / Email，填能代表你的名字和 GitHub 邮箱即可。

> 不需要安装 Git 命令行，也不需要 Node.js；下面的操作都在 GitHub Desktop 里点鼠标完成。

### 1.2 Fork 原项目

1. 登录后打开原项目：<https://github.com/Starfallplain/EscapeFromBlockov>。
2. 点页面右上角的 `Fork`（分叉）。
3. 保持仓库名 `EscapeFromBlockov`，点 `Create fork`。
4. 完成后地址会变成 `https://github.com/你的用户名/EscapeFromBlockov`。这是你的副本，后面的提交都进这里。

### 1.3 把副本下载到电脑（Clone）

1. 打开 GitHub Desktop，确认左上角 `Current repository` 对应你的副本。
2. 菜单 `File` → `Clone repository...`。
3. 切到 `GitHub.com` 标签，在列表里选 `你的用户名/EscapeFromBlockov`。
4. `Local path` 选一个固定位置，例如 `D:\EFB-Art`。推荐纯英文、不在 OneDrive / 桌面同步目录里的路径；记住这个文件夹，以后作品都保存到这里。
5. 点 `Clone` 等待完成。点 `Show in Explorer`（macOS 是 `Show in Finder`），能看到 `models`、`tools`、`src` 等文件夹就对了。

### 1.4 以后每次开工前：同步自己的 main

1. 打开 `https://github.com/你的用户名/EscapeFromBlockov`。如果页面上方出现 `Sync fork`，点它，再点 `Update branch`。
   - 如果按钮写的是 `Discard commits`，**不要点**，先问维护者。
2. 回到 GitHub Desktop：左上角 `Current branch` 切到 `main` → 点 `Fetch origin`；如果出现 `Pull origin`，点一下。
3. 只有 `main` 是最新的，下面新建的分支才是基于最新项目。

> 每次开始新作品前做一次即可；如果只是继续修改已有 PR 的分支，不需要同步 `main`。

## 2. 安装 Blockbench 与项目插件

### 2.1 安装 Blockbench 5.x 和 GeckoLib 插件

1. 下载桌面版 Blockbench：<https://www.blockbench.net/downloads>。需要 5.x（项目在 5.2.4 上验证过），不要用网页版（网页版无法从本地文件加载项目插件）。
2. 打开 Blockbench，菜单 `文件 / File` → `插件 / Plugins`。
3. 在 `可用 / Available` 里搜索 `GeckoLib`，安装 **GeckoLib Models & Animations**（不同版本可能显示为 **GeckoLib Animation Utils**）。如果提示重启，就重启 Blockbench。
4. 验证：新建模型时能看到 `GeckoLib Animated Model` 格式，或者能正常打开 `models/medical/splint.bbmodel`。

### 2.2 安装 EFB 动画插件（只装一次）

项目自带的插件文件已经在你下载的副本里：`<你的副本目录>\tools\blockbench-efb\efb_geckolib_workflow.js`。

1. 在 Blockbench 打开 `文件 / File` → `插件 / Plugins` → `从文件加载插件 / Load Plugin from File`。
2. 选中上面的 `efb_geckolib_workflow.js`。
   - 要选这个 `.js` 文件本身，不要选 `src` 文件夹、`build.mjs` 或别的东西。
   - **不要改文件名**：插件 ID 和文件名必须一致。
3. 如果提示加载成功，继续下一步。如果 Blockbench 重启后插件不在了，再用同样方法加载一次。
   - Blockbench 桌面版只从插件列表里记录的「从文件加载插件」原路径读取，把文件复制到 `plugins` 目录不会被加载。如果之后把插件文件移动到别的目录，需要在插件列表卸载旧插件后，再从新路径重新加载。
4. 验证：
   - 打开 `models/medical/splint.bbmodel`；
   - 把模式切到 `动画 / Animate`；
   - 右侧栏应该出现 **EFB 动画** 面板。
   - 看不到面板：先折叠或关掉右侧其它面板（Outliner、Bones、MCP 等），或把右侧栏拖宽；面板内容可以上下滚动。还看不到就重启 Blockbench，确认 GeckoLib 和 EFB 两个插件都在插件列表里并启用。

> 如果以后项目更新了 EFB 插件，不要自己修改这个生成的 `.js`，按下面 4 步更新：
>
> 1. 先按 1.4 把副本同步到最新 `main`。
> 2. 在 Blockbench 插件列表里卸载旧版 EFB 插件（EFB GeckoLib 工作流）。
> 3. 完全退出 Blockbench。
> 4. 重新打开 Blockbench，从最新副本的 `tools/blockbench-efb/efb_geckolib_workflow.js` 重新加载，再打开 **EFB 动画** 面板确认顶部显示 **v1.2.0**。
>
> 如果仍显示旧界面或旧提示（例如「不在 Java 手部动作表里…不可用」），说明加载的还是旧文件，检查面板顶部「已加载：」的路径是否指向旧 ZIP / 旧分支里的 `efb_geckolib_workflow.js`。

### 2.3 一分钟上手 EFB 面板

1. 打开 `models/medical/splint.bbmodel`，切到动画模式，在时间轴选中 `use` 动画并播放。
2. 在 **EFB 动画** 面板顶部勾选 `显示手部预览`：
   - `第一人称（相机）`：看到接近游戏里第一人称的手 + 物品构图，适合检查遮挡和整体感觉；
   - `物品局部`：物品固定在原点，适合检查握点、手腕和骨骼关键帧；
   - `重置视角` 可恢复默认镜头。
3. 可切换 `操作手` / `辅助手`、`纤细手臂`、`袖口层`、`载入皮肤`，以及变体下拉框（如 `splint` 的标准 / 铝制 / TIGZ ResQ），观察不同情况下的握持。
4. 面板里的迷你时间条会显示动作阶段和事件点；`上一个事件` / `下一个事件` 可以跳到关键动作。
5. `动画检查` 会自动列出 ✓ / ! / ×。红色错误要先处理；`规范 use 为 2.0s / once`、`补齐首尾静止键` 是快捷修复按钮，会修改动画，使用前确认这确实是你想改的。
6. `手部关键帧` 区域是给预览和研究手部姿势用的：`烘焙程序动作` 或 `在播放头取键` 后可以修改手部预览姿势；选中一个关键帧后，还可在 3D 预览里直接拖动操作手/辅助手来移动或旋转。**它只影响 Blockbench 里的手部预览，不会写进导出的 GeckoLib 动画，也不会改 Java 代码。** 正式交付要改的是模型/物品自己的 `use` 动画关键帧；手部动作若想进游戏，需要另外告诉维护者。

更细的说明见 [插件说明](tools/blockbench-efb/README.md)。

## 3. 建一条属于这次作品的分支

每件作品 / 每次修改都单独建分支，不要直接在 `main` 上做。

1. 先完成 1.4 的同步，确保 GitHub Desktop 的 `Current branch` 是 `main`，且已经拉取到最新。
2. 点 GitHub Desktop 的 `Current branch` → `New branch`。
3. 命名，例如：
   - `art/xiaoming-splint`（小明改夹板）
   - `art/lily-cat-icon`（Lily 改 CAT 图标）
   - 用英文小写、数字、短横线，不要用中文和空格；`art/` 前缀方便维护者一眼看出是美术改动。
4. 确认新分支基于 `main`，点 `Create branch`。
5. 点 `Publish branch`，把这条分支发布到你的 fork（这样网页上才看得到）。

> 从现在开始，GitHub Desktop 顶部的 `Current branch` 应该一直是这条 `art/...` 分支。提交按钮会显示 `Commit to art/...`；如果显示的是 `Commit to main`，先停下来切回你的分支。

## 4. 制作并保存文件

### 4.1 文件放哪里

只改你这次任务相关的文件。下表路径都在你的副本目录里，资源路径相对于 `src/main/resources/assets/escapefromblockov/`：

| 你要改什么 | 文件路径 | 要求 |
| --- | --- | --- |
| 模型 / 动画源工程 | `models/medical/<系列>.bbmodel` | Blockbench 可编辑工程，例如 `splint.bbmodel`、`injector.bbmodel` |
| 模型贴图 | `textures/medical/<物品ID>.png` | `64 × 64` PNG，真实 PNG 格式 |
| 物品栏图标 | `textures/medical/icons/<物品ID>.png` | `32 × 32` 透明底 PNG |
| GeckoLib 导出文件（仅在维护者让你自己导出时） | `geo/medical/<系列>.geo.json`、`animations/medical/<系列>.animation.json` | 由 EFB 面板一键导出，不要手改 JSON |

- 物品 ID 以根目录 `Medicine.csv` 为准（例如 `cat`、`splint`、`alu_splint`、`calok_b`）；新物品先问维护者要 ID 和命名，不要自己起名。
- 多个物品可能共用同一个 `.bbmodel` 和动画（例如 `cms` 和 `surv12` 共用 `surgery.bbmodel`），但贴图和图标是每件物品各自的。改共用工程前先看 [模型与动画贡献指南](CONTRIBUTING_ART.md) 的「改现有医疗用品时」。
- 真正要提交的是 PNG，不是 `.psd`、`.aseprite`、`.webp` 或改了后缀的 JPG。模型贴图必须是真 PNG，否则游戏里会变紫黑块。
- 原始 PSD、参考图、录屏、压缩包请放在**副本目录之外**，否则容易被误提交。
- 不要修改 `tools/blockbench-efb/` 插件源码、Java 代码或语言 JSON，除非维护者特别安排；新物品需要改代码时交给维护者或代码贡献者。

### 4.2 在 Blockbench 里改

1. 在 Blockbench 选择 `文件 → 打开模型`，从你的副本目录打开 `models/medical/<系列>.bbmodel`。
2. 想先做草稿可以另存一份到副本外；确定要交的版本必须保存回上面的正式路径。
3. 按 [模型与动画贡献指南](CONTRIBUTING_ART.md) 制作：模型保持 Minecraft 方块风；会动的零件分骨骼组、枢轴放对位置；动画名保持 `use`，时长 2 秒、播放一次；首尾有静止键；贴图 / 图标按尺寸和命名。
4. 用 EFB 面板检查手部构图、播放关键动作、处理红色错误；按需用 `规范 use 为 2.0s / once` 和 `补齐首尾静止键`。
5. 按 `Ctrl + S` 保存，确认 Blockbench 标题栏没有未保存标记。
6. 外部贴图 / 图标用你的画图软件导出 PNG，保存到上表对应路径，并在快捷栏大小下检查辨识度。

### 4.3 是否要自己导出 geo / animation？

默认按 [模型与动画贡献指南](CONTRIBUTING_ART.md) 的方式：**先只交 `.bbmodel`、改过的 PNG 和说明，导出与游戏内接入可以由维护者完成**。这样最稳妥，尤其适合第一次 PR。

如果维护者请你用 EFB 插件自己导出：

1. 确认当前打开的是副本里的 `models/medical/<系列>.bbmodel`，EFB 面板的 `同步到项目` 里 `项目根目录` 已自动识别为你的副本目录，下面显示三行路径（`geo` / `anim` / `source`）。
2. 点 `导出 geo + animation + bbmodel 到项目`。它会覆盖同名 `.geo.json`、`.animation.json` 和 `.bbmodel`。
3. 回到 GitHub Desktop，确认 `Changes` 里同时出现这三类文件的改动（以及你改过的 PNG，如果有），再提交。
4. 如果 `项目根目录` 为空或指错：在输入框里填你的副本目录（例如 `D:/EFB-Art`），再点导出。
5. 注意：导出以当前工程为准，会重写 geo / animation。如果工程本来就和仓库里的导出文件有差异，会一起体现在改动里；拿不准就把 GitHub Desktop 的改动列表或 `diff` 发给维护者确认，不要强行覆盖。

### 4.4 准备预览

- 模型：正面 + 斜侧面截图（可再用 EFB 的 `第一人称（相机）` 截一张手部预览）。
- 动画：一段短视频或 GIF，或「松开 / 就位 / 合拢」这类关键姿势截图，并标出关键动作大约在几秒。
- 截图 / 视频只放在 PR 描述或评论里，**不要提交进仓库**。

## 5. 提交并推送（GitHub Desktop）

1. 回到 GitHub Desktop，确认左上角 `Current repository` 是你的副本，`Current branch` 是你的 `art/...` 分支。
2. 看 `Changes` 列表：只勾选这次要提交的文件。任何 `.rar` / `.zip`、解压参考素材、PSD、录屏、`.idea`、`run`、`build` 都不应该出现；如果出现，取消勾选。
3. 左下角 `Summary` 写一句简短中文，例如：
   - `调整夹板扣件动画`
   - `重绘 CAT 止血带图标`
   - 可留空 Description，或补一句细节。
4. 点蓝色按钮 `Commit to art/...`。这是本地提交，不会上传。
5. 点顶部 `Publish branch`（第一次）或 `Push origin`（之后），等进度结束且没有报错，再进行下一步。

## 6. 发起 Pull Request（PR）

1. 推送后，GitHub Desktop 通常会出现 `Create Pull Request` / `Preview Pull Request` 按钮，点它会在浏览器打开 GitHub。没有这个按钮时：
   - 打开 `https://github.com/你的用户名/EscapeFromBlockov`，点 `Contribute` → `Open pull request`；或
   - 打开 `https://github.com/Starfallplain/EscapeFromBlockov`，按页面提示点 `Compare & pull request` / `Compare`。
2. 在创建页核对：
   - `base repository`：`Starfallplain/EscapeFromBlockov`，`base`：`main`
   - `head repository`：`你的用户名/EscapeFromBlockov`，`compare`：你的 `art/...` 分支
   - 页面下方应列出你的提交和文件改动；如果显示 0 个文件，先检查是不是推错了分支，或忘了 Commit / Push。
3. 标题写清楚，例如：`美术：调整夹板扣件动画（小明）`。
4. 描述可以照着下面填：

```markdown
## 改了什么
- 物品 / 系列：splint（夹板）
- 改动：调整了 clasp 扣件的松开 / 合拢关键帧；贴图未改。
- 共用骨架 / 关键帧影响：保留 clasp 骨骼名，枢轴略调；约 0.45 秒打开，约 1.3 秒合拢。

## 想让审核重点看
- 合拢时手有没有挡住扣件；第一人称视角是否容易被针筒挡住。

## 提交的文件
- models/medical/splint.bbmodel

## 预览
（把正面 / 斜面截图、关键帧截图或短视频直接拖到这里上传）
```

5. 点绿色 `Create pull request`。完成后 PR 页面会出现在 `Starfallplain/EscapeFromBlockov` 的 Pull requests 里。
6. **不要点**绿色的 `Merge pull request`（那是维护者的操作）；也先不要点 `Close pull request`。有疑问就在评论里问。

> 预览上传：把截图 / GIF / 短视频从文件夹直接拖进 PR 描述或评论框即可，不用放进仓库。视频太大或上传失败时，改发 GIF 或几张关键帧截图，并把原视频单独发给维护者。

## 7. 维护者提出修改后

PR 不是一锤子买卖。维护者或另一位美术留了意见时：

1. 在 PR 页面回复，或点 `Resolve conversation` 说明已处理；不确定就直接问。
2. 回到 GitHub Desktop，确认仍在**同一条** `art/...` 分支。
3. 在 Blockbench / 画图软件里改好、保存（路径不变）。
4. `Changes` → 只勾本次改动 → 写 Summary → `Commit to art/...` → `Push origin`。
5. 刷新 PR 网页，新提交会自动出现在同一个 PR 里。**不需要新建分支，也不需要重开 PR。**

如果 GitHub 提示你的分支和 `main` 有冲突（`This branch has conflicts that must be resolved`），不要慌，也不要在网页上乱点冲突解决或 `Force push`；在 PR 里留言请维护者帮忙处理。如果没有冲突，页面出现 `Update branch` 按钮时可以点；出现 `Discard commits` 时不要点。

## 8. 合并之后

- PR 变成紫色的 `Merged` 就完成了，维护者会负责把资源接入游戏并做游戏内验收；后续有调整通常另开新分支和 PR。
- 想继续做下一件作品：先在网页 `Sync fork`，切回 `main` 拉取最新，再从第 3 节新建一条新的 `art/...` 分支。
- 旧的 `art/...` 分支可以留着，合并后不删也不会影响下一次；想删可以在 GitHub Desktop 里切回 `main` 后再删。

## 9. 提交前检查清单

- [ ] 我在自己的 `art/...` 分支上，不在 `main`
- [ ] 只改了本次相关的文件；`Changes` 里没有 `.rar` / `.zip`、参考素材、PSD、录屏、截图、`.idea`、`run`、`build`
- [ ] `.bbmodel` 能在 Blockbench 打开，动画 `use` 为 2 秒 / 播放一次，EFB 面板无红色错误
- [ ] 贴图 / 图标是真 PNG，尺寸分别 64×64 / 32×32，图标透明底
- [ ] 已 Commit 并 Push，GitHub 上的 PR 能看见文件改动
- [ ] PR 标题和描述写清物品 ID、改了什么、共用骨架影响、想让审核看什么；预览图 / 视频已上传
- [ ] 没有提交自己无权分发的第三方素材；参考素材只留在本地

## 10. 常见问题

**Changes 里看不到我刚保存的文件？**

- 检查 Blockbench 打开并保存的是不是副本目录里的正式路径（`<副本>\models\medical\...`）。桌面上的草稿不会出现在 GitHub Desktop。
- 检查 GitHub Desktop 左上角 `Current repository` 是不是你的副本，而不是别的仓库。
- 确认已按 `Ctrl + S`，Blockbench 没有未保存标记。

**EFB 动画面板不出现 / 一直提示不是 GeckoLib 模型？**

- 确认装好并启用了 GeckoLib 插件；打开的是 `.bbmodel` 模型工程，不是 `.geo.json` 或贴图；
- 切换到动画模式；右侧栏其它面板折叠或拖宽；
- 从 `tools/blockbench-efb/efb_geckolib_workflow.js` 重新加载插件（旧版先移除），重启 Blockbench。

**我把改动做在 main 上了 / 点了 Commit to main？**

- 如果还没点 Commit：在 GitHub Desktop 切到新建的 `art/...` 分支，提示时选 `Bring my changes to art/...`（带上改动），再提交。
- 如果已经提交在本地 `main`：不要点 Push，保留现场，截图问维护者怎么把提交移到分支。
- 如果已经 Push 到 `main`：马上告诉维护者，不要强推或删除分支。

**Push 失败、提示 behind / rejected？**

- 先 `Fetch origin`，再 `Pull origin`；如果提示冲突，停下来问维护者。不要点 Force push。

**不小心点了 Discard changes？**

- Discard 会丢弃本地修改，GitHub Desktop 通常无法恢复；先看回收站或 Blockbench 自动保存，拿不准立刻停止操作并求助。平时提交前多保存一份草稿。

**创建 PR 时按钮是灰的 / 显示 There isn't anything to compare？**

- 多半是分支还没 Push，或 PR 方向选反了（应该从你的 `art/...` 合进 `Starfallplain/EscapeFromBlockov` 的 `main`）。回 GitHub Desktop 检查 `Publish branch` / `Push origin` 和分支名。

**维护者让我不要自己导出，但我想看看导出效果？**

- 可以先在 Blockbench 里预览和检查，但先不要点 `导出 geo + animation + bbmodel 到项目`，避免把未确认的导出写进副本；问清楚再操作。

**GitHub 网页打不开 / 登录不上 / 视频传不上去？**

- 换稳定网络重试；视频可以改传 GIF 或几张截图，原视频通过聊天工具发给维护者；GitHub 操作失败不会影响你本地保存的作品。

**实在弄不懂 GitHub 怎么办？**

- 先把作品按 [模型与动画贡献指南](CONTRIBUTING_ART.md) 的「交付给项目成员」打包（`.bbmodel`、改过的 PNG、预览、简短说明），发给维护者代交；下次再练一遍第 3～6 节。不要因为工具卡住而耽误交付作品。
