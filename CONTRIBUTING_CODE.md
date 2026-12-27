# 代码贡献指南

面向想改 Java 代码、数据、资源生成脚本或工具链的贡献者。第一次用 GitHub 也没关系：下面有从克隆、分支到 PR 的完整命令。只做美术请走 [美术 GitHub 零基础协作指南](CONTRIBUTING_ART_GITHUB.md)。

## 1. 项目速览

| 项目 | 值 |
| --- | --- |
| 游戏 / 加载器 | Minecraft 1.21.1 / NeoForge 21.1.268 |
| Java | 21（必须；工程通过 toolchain 指定 21） |
| Mod ID / 包名 | `escapefromblockov` / `cn.starfallplain.escapefromblockov` |
| 构建 | Gradle Wrapper + ModDevGradle 2.0.151；Parchment 2024.11.17 |
| 运行依赖 | GeckoLib 4.9.6（`maven.modrinth:geckolib:k7D9pAsm`） |
| 默认分支 | `main`（`Starfallplain/EscapeFromBlockov`） |
| 许可证 | GNU AGPL-3.0 非商用附加许可（AGPL-NC 1.0），见 [LICENSE](LICENSE) |
| CI | [.github/workflows/build.yml](.github/workflows/build.yml)：push / PR 时在 Ubuntu + JDK 21 上运行 `./gradlew build` |

开工前建议按顺序读：

- [README.md](README.md)：物品数据源、资源脚本、健康系统概述；
- 本文；
- 改健康系统或与之交互前必读 [HEALTH_API.md](HEALTH_API.md)；
- 改模型 / 动画接入前读 [CONTRIBUTING_ART.md](CONTRIBUTING_ART.md) 和 [tools/blockbench-efb/README.md](tools/blockbench-efb/README.md)；
- `agent.md` 是给自动化代理的本地约束（例如“不 push”），人类贡献者按本文把分支 push 到自己的 fork 并发 PR 即可。

## 2. 本地开发环境

### 2.1 需要安装

- **JDK 21**（Temurin / Adoptium、Microsoft Build of OpenJDK 等均可），`java -version` 应显示 21；
- **Git**；
- **IntelliJ IDEA**（Community 或 Ultimate 均可，推荐）或你顺手的 Java IDE；
- 不需要单独安装 Gradle、Minecraft、NeoForge 或 GeckoLib：Gradle Wrapper 和 ModDevGradle 会自动下载；普通玩家运行发布包时客户端和服务端才需要另装 GeckoLib 4.9.6；
- 仅当修改 `tools/blockbench-efb/` 插件或 `tools/minecraft-dev-mcp/` 时才需要 **Node.js 18+**。

### 2.2 第一次导入与常用命令

Windows PowerShell（在仓库根目录）：

```powershell
.\gradlew.bat compileJava --console=plain
.\gradlew.bat runClient
.\gradlew.bat -PmedicalTests runGameTestServer --console=plain
.\gradlew.bat build --console=plain
```

Linux / macOS / Git Bash：

```bash
./gradlew compileJava --console=plain
./gradlew runClient
./gradlew -PmedicalTests runGameTestServer --console=plain
./gradlew build --console=plain
```

说明：

- 第一次运行 `gradlew` 会下载 Gradle、Minecraft / NeoForge 依赖，耗时取决于网络；等 Gradle sync 完成再编译。
- IDEA：`File → Open` 选仓库根目录，按 Gradle 项目导入，Gradle JVM / Project SDK 选 **JDK 21**。导入后可以在 Gradle 面板运行 `runClient` 等任务，或使用你自己/IDE 生成的客户端运行配置（常见名称有 `runClient`、`Debug Client` 等，以实际为准）。
- `compileJava`：最快检查编译。
- `runClient`：启动开发客户端，游戏目录是 `run/`（已被 `.gitignore` 忽略）。
- `-PmedicalTests runGameTestServer`：把 `src/gametest/java` 和 `src/gametest/resources` 加入主 sourceset，启动服务端 GameTest，跑完自动退出；**不加 `-PmedicalTests` 时测试源码不会参与编译，也不会进入发布包**。
- `build`：完整构建，产物在 `build/libs/`；CI 只运行这一项。

## 3. Git / GitHub 协作流程

所有改动都走分支 + PR，不直接改 `main`。

### 3.1 Fork、克隆与建分支

**没有上游写权限（外部贡献者，最常见）**：先在 GitHub 上把 `Starfallplain/EscapeFromBlockov` Fork 到自己的账号，然后：

```bash
git clone https://github.com/<你的用户名>/EscapeFromBlockov.git
cd EscapeFromBlockov
git remote add upstream https://github.com/Starfallplain/EscapeFromBlockov.git
git fetch upstream
git switch -c feat/your-feature upstream/main
```

**已被加为仓库协作者（有写权限）**：可以直接 clone 上游仓库，但仍在分支上开发：

```bash
git clone https://github.com/Starfallplain/EscapeFromBlockov.git
cd EscapeFromBlockov
git fetch origin
git switch -c feat/your-feature origin/main
```

分支命名建议（英文小写 + 短横线）：

| 前缀 | 用途 | 例子 |
| --- | --- | --- |
| `feat/` | 新功能 | `feat/tactical-backpack` |
| `fix/` | Bug 修复 | `fix/health-hud-overflow` |
| `docs/` | 文档 | `docs/code-guide` |
| `refactor/` | 不改变行为的重构 | `refactor/item-use-plan` |
| `art/` | 美术资源接入 | `art/splint-clasp` |
| `chore/` | 构建、脚本、杂项 | `chore/gradle-cleanup` |

### 3.2 同步 fork 的 main

在 GitHub 网页点 `Sync fork` 也可以，或在本机执行：

```bash
git fetch upstream
git switch main
git merge --ff-only upstream/main
git push origin main        # 这里 push 的是你自己的 fork
```

不要向 `Starfallplain/EscapeFromBlockov` 的 `main` 直接 push。

### 3.3 提交、推送与开 PR

```bash
git switch feat/your-feature
git status
git diff --stat
git add <只加本次相关的文件>
git commit -m "健康面板：修复小窗口血量文字溢出"
git push -u origin feat/your-feature
```

然后在 GitHub 打开 PR：

- **base repository / base**：`Starfallplain/EscapeFromBlockov` / `main`
- **head repository / compare**：`<你的用户名>/EscapeFromBlockov`（或上游仓库） / `feat/your-feature`
- 填写下面的描述模板；大改动可以先开 Draft PR 征求意见。

```markdown
## 改了什么 / 为什么

## 实现要点 / 影响范围

## 测试
- [ ] `.\gradlew.bat compileJava --console=plain`
- [ ] `.\gradlew.bat -PmedicalTests runGameTestServer --console=plain`（如涉及服务端逻辑）
- [ ] `.\gradlew.bat build --console=plain`
- [ ] `runClient` 实机验证：...

## 截图 / 日志

## 风险、未覆盖项、需要审核重点
```

约定：

- **一步一提交**：一个提交只做一件独立的事；提交信息用简洁中文说明做了什么（例：`修复流血叠层在小窗口下的偏移`、`新增战术背心装备标签`），不要用 `update`、`fix bug` 这类没有信息的描述。
- **一个 PR 只做一件事**：不要把无关重构、格式化、依赖升级塞进功能 PR；需要单独讨论的拆成另一个 PR。
- 提交前看 `git status` 和 `git diff --stat`，确认没有把本地文件、构建产物、参考素材带进来；不要闭眼 `git add .`。
- 不要在 PR 被审阅后随意 force push；按意见追加提交即可。若确需 rebase，用 `--force-with-lease` 并在 PR 里说明。
- 维护者会审阅并合并（可能 Squash merge）；作者不要自行合并，除非维护者明确同意。
- 分支落后 `main` 时，把最新 `upstream/main` 合进你的分支并重新测试，而不是强推或覆盖别人的提交：

```bash
git fetch upstream
git merge upstream/main
# 有冲突就解决 → 编译 / 测试 → commit → push
```

> 注意：`agent.md` 里的“不执行 git push”是给自动化代理的约束；人类贡献者要把自己的分支 push 到自己的 fork 并开 PR。

## 4. 代码地图与改动前必读

| 位置 | 职责 | 注意事项 |
| --- | --- | --- |
| `EscapeFromBlockov.java` | 主入口：注册附件、API、物品、方块、方块实体、事件、配置 | 多个 PR 最容易在这里冲突；新增注册确认只注册一次；改注册后客户端要重启 |
| `EscapeFromBlockovClient.java` | 客户端入口与客户端 setup（配置界面扩展） | 只在客户端加载的代码不要放进 common 入口 |
| `ModItems.java`、`ModItemsRegistryHelper.java`、`ModBlocks.java` 等 | 物品 / 方块注册 | 手动注册与 `Items.csv` 自动注册不要重复；规则见 README「单独注册的特殊物品」 |
| `health/`、`health/api/`、`health/client/` | 七部位健康、伤害、状态、治疗、HUD | **先读 [HEALTH_API.md](HEALTH_API.md)**。读写走 `HealthApi`；治疗用 `preview` / `treat` / `applyEffect`；不要直接改 `PlayerHealth` 绕过 `HealthManager.syncDerived`；HUD、同步和惩罚刷新要一起验证 |
| `item/medical/`、`item/api/`、`item/client/` | 医疗物品定义、`ItemUseApi`、`ItemInspectApi`、第一人称动作 / 渲染 / HUD / 屏幕 | 新医疗物品要同时接使用流程、查看提示、中英文 lang、模型 / 贴图 / 动画和测试；改 `MedicalMotion` / `DoseMotion` / `FixationMotion` / `DressingMotion` 时同步 EFB 插件（见第 6 节） |
| `stamina/`、`ui/` 等 | 体力系统、通用像素 UI 辅助 | 沿用现有包结构与命名；客户端渲染注意窗口尺寸、GUI 缩放与空值 |
| `mixin/` + `src/main/resources/escapefromblockov.mixins.json` + `src/main/templates/META-INF/neoforge.mods.toml` | 客户端 Mixin 注入与配置 | 新增 / 删除 Mixin、改目标签名或 `injectors` 配置后必须重启客户端验证；确认专用服务端不会误加载客户端类 |
| `src/main/resources/assets/escapefromblockov/` | lang、贴图、模型、geo、动画 | 中英文 lang 键尽量同步补；资源路径、大小写和命名要精确；JSON 用 UTF-8 |
| `src/main/resources/Items.csv` | 杂物数据表 | **实际是 Tab 分隔**，不是逗号；README / 脚本里也写作 `items.csv`（Windows 不区分大小写） |
| `src/gametest/java/`、`src/gametest/resources/` | 服务端 GameTest（仅 `-PmedicalTests` 编译） | 逻辑改动尽量补测试；不要放进主 sourceset 或带进发布包 |
| `models/medical/` | Blockbench 可编辑工程 | 与 `geo/`、`animations/`、`textures/` 的对应关系见 [CONTRIBUTING_ART.md](CONTRIBUTING_ART.md) |
| `tools/blockbench-efb/` | EFB Blockbench 插件（源码 + 构建脚本 + 生成单文件） | 改源码后必须重建生成的 `.js` 并一起提交，见第 6 节 |
| `tools/minecraft-dev-mcp/` | Windows 本地后台启动 / 截图 / 输入调试工具 | 可选工具，见其 README；普通改动不需要动它 |

> 仓库里可能还有正在开发中的新包（例如战术背包、生存状态等）。以你当前分支实际的包和注册为准，新代码沿用相邻包的风格与命名。

## 5. 常见改动怎么做

### 5.1 新物品 / 新医疗用品

- **普通杂物**：按 README 的「添加新物品流程」改 `src/main/resources/Items.csv`、放假 PNG 贴图到 `raw_textures/`，再跑根目录的 PowerShell 脚本。
  - 注意 `generate_assets.ps1`、`copy_textures.ps1`、`sync_registry_ids.ps1` 目前是 Windows PowerShell 脚本，部分路径写死为旧的本机路径（如 `G:\project\EscapeFromBlockov`、`raw_textures` 的来源目录）。使用前先检查；只在自己的本地副本里调整，不要把本机绝对路径提交进仓库。
- **有特殊行为的医疗用品**：不要只加 CSV / 贴图。按现有 `MedicalCatalog` / `ModItems` / `MedicalItem` 的写法注册，接 `ItemUseApi`（使用流程、耗时、消耗、取消）和 `ItemInspectApi`（悬浮提示），治疗结算走 `HealthApi`，并补齐：
  - `lang/zh_cn.json` 与 `lang/en_us.json` 的键；
  - 物品图标、模型贴图，以及对应系列的 geo / animation 引用；
  - `MedicalRenderer` / 动作时间等 Java 侧配置；
  - GameTest 或实机验证（至少覆盖开始、完成、中途取消）。
- 新增注册 id 时，同时检查 `ModItems` 的手动注册与 `sync_registry_ids.ps1` 的自动排除规则，避免重复注册；注册项或新物品需要重启客户端。

### 5.2 健康系统与治疗

- 先读 [HEALTH_API.md](HEALTH_API.md) 的 API、同步、伤害与治疗规则；
- 物品代码先只读 `HealthApi.preview` 计算有效结果，再通过 `HealthApi.treat` / `HealthApi.applyEffect` 一次性结算；不要自己扣 `PlayerHealth` 或绕过 `syncDerived` 刷新属性、HUD 和同步；
- 改伤害 / 状态 / 损坏 / 药效 / 骨折禁跑等规则时补对应 GameTest，并验证死亡、重生、跨维度、重登后的数据；
- 改了公开 API、数值规则或新接口，同步更新 `HEALTH_API.md`。

### 5.3 客户端界面 / HUD / 输入

- 客户端逻辑放 `item/client/`、`health/client/` 等客户端侧包，服务端逻辑与客户端渲染分开；服务端权威状态不要在客户端直接改，用菜单 / 网络包同步（参考现有菜单与网络同步实现）。
- 验证不同 GUI 缩放、窄窗口、小窗口、生存 / 创造背包、打开其它界面时 HUD 的显示与隐藏；涉及拖拽 / 点击时验证无效目标和取消路径不扣物品、不残留使用状态。
- 把截图或短视频放进 PR 描述，写清测试的 GUI 缩放、窗口尺寸和复现场景。

### 5.4 Mixin / 注册 / 配置

- 改 `escapefromblockov.mixins.json`、`neoforge.mods.toml`、Mixin 目标、事件注册、枚举或新增类 / 方法 / 字段后，属于 HotSwap 不支持的范围：必须重启客户端 / 服务端验证，并确认 `./gradlew build` 在干净环境能过。
- 配置项放 `Config.java`（COMMON 配置 `config/escapefromblockov-common.toml`）；新增配置要有合理默认值和注释，并确认专用服务端能启动。

## 6. 美术资源与 Blockbench 插件接入（代码侧）

- 美术交付规范：[CONTRIBUTING_ART.md](CONTRIBUTING_ART.md)；插件手册：[tools/blockbench-efb/README.md](tools/blockbench-efb/README.md)；美术的 GitHub 流程可参考 [CONTRIBUTING_ART_GITHUB.md](CONTRIBUTING_ART_GITHUB.md)。
- 资源对应关系（以夹板 `splint` 为例）：
  - 可编辑工程：`models/medical/splint.bbmodel`
  - GeckoLib 模型：`src/main/resources/assets/escapefromblockov/geo/medical/splint.geo.json`
  - GeckoLib 动画：`.../animations/medical/splint.animation.json`
  - 模型贴图：`.../textures/medical/splint.png`（64×64）
  - 物品图标：`.../textures/medical/icons/splint.png`（32×32 透明底）
- **处理美术 PR**：先确认只改 `.bbmodel`、贴图 / 图标和说明；需要导出时，用 Blockbench 5.x + GeckoLib 插件 + EFB 插件打开工程，在 `EFB 动画` 面板检查 `use` 为 2.0s / once、首尾静止键、无红色错误，再用 `导出 geo + animation + bbmodel 到项目` 生成 / 更新三份文件，并用 `git diff` 核对。注意导出会覆盖同名 geo / animation；共用骨架的改动要回归同系列其它物品。
- **改 Java 侧动作**：EFB 插件的 `src/motion-core.mjs` 是 `MedicalMotion`、`DoseMotion`、`FixationMotion`、`DressingMotion` 中手部数学的移植；`src/plugin.mjs` 里还有 `FAMILIES`、`PHASES`、`MARKERS` 等数据。改了 Java 动作或变体 / 时间点后同步更新这些文件，再重建并检查：

```bash
node tools/blockbench-efb/build.mjs
node --check tools/blockbench-efb/efb_geckolib_workflow.js
```

  提交时同时包含 `src/*.mjs` 和生成的 `efb_geckolib_workflow.js`；不要只改生成文件。插件里的自定义手部关键帧只用于 Blockbench 预览，不会自动改写 Java。
- 新物品 / 新模型族的命名、identifier、动画名要和 Java 侧对齐；新增物品要有对应 `lang` 中英文键和资源引用。

## 7. 测试与验收

### 7.1 提交 PR 前至少跑

```powershell
.\gradlew.bat compileJava --console=plain
# 涉及服务端 / 健康 / 物品逻辑时：
.\gradlew.bat -PmedicalTests runGameTestServer --console=plain
# 合并前：
.\gradlew.bat build --console=plain
```

Linux / macOS 用 `./gradlew`。CI 只执行 `./gradlew build`，不会替你跑 GameTest 和客户端实机；PR 里要写明你实际验证了什么，未验证的部分也如实写。

### 7.2 按改动类型验收

| 改动类型 | 至少验证 |
| --- | --- |
| 健康 / 医疗逻辑 | GameTest；`/efbhealth get/damage/set/heal/status/reset` 常用路径；使用、完成、中途取消（无消耗 / 无残留）、连续使用、死亡 / 重登 / 跨维度；`runClient` 里观察 HUD、提示与动作 |
| 物品注册 / 数据 / 资源 | `/give @s escapefromblockov:<id>`、创造标签页、中英文名称与提示、贴图不紫黑、专用服务端能启动；新注册项重启客户端 |
| HUD / 背包 / UI | 生存与创造背包、不同 GUI 缩放和窗口大小、拖拽与点击无效目标、HUD 显示 / 隐藏、左 / 右手和取消操作；附截图或录像 |
| 网络包 / 菜单 / 附件 | 单人 + 专用服务端启动 / 退出、重登后数据一致、客户端与服务端都无报错或反序列化异常 |
| Mixin / 启动 / 注册变更 | 干净重启客户端和专用服务端；确认没有 Mixin apply 失败或缺失类崩溃 |
| EFB 插件 | `build.mjs` 重建 + `node --check`；Blockbench 5.x 实际加载、打开医疗模型、切换变体 / 视角、检查与导出各一次 |

也可以参考 [tools/minecraft-dev-mcp/README.md](tools/minecraft-dev-mcp/README.md)：它能在 Windows 后台启动 `runClient`、发送输入、截取游戏窗口并安全停止，适合不抢焦点的界面验收；不是普通开发必需项。

### 7.3 调试客户端热更新速查

| 改了什么 | 最快生效方式 |
| --- | --- |
| 只改了已有方法的方法体（HotSwap 支持） | IDEA 里 `Build Project` / `Recompile`，调试会话中 `Run → Debugging Actions → Reload Changed Classes`；失败就重启 |
| 只改了资源（语言、贴图、模型、JSON 等） | 根目录运行 `.\gradlew.bat processResources`，游戏内按 `F3+T` 重载（新增注册项 / 物品除外） |
| 改了注册项、枚举、Mixin / `escapefromblockov.mixins.json`、`neoforge.mods.toml`，或新增类 / 方法 / 字段 | 直接重启调试客户端（不要指望 HotSwap） |

## 8. 代码风格与提交检查

- Java 21，UTF-8，4 空格缩进；沿用所在文件 / 相邻类的命名、import 和注释风格，不做无关格式化，保持 diff 最小。
- 不要修改 modid、包名或 `assets/escapefromblockov` 目录名；不要引入未经讨论的新依赖或额外 Maven 仓库（`build.gradle` 刻意清空了默认仓库并固定了 GeckoLib 版本）。确需加依赖，先在 Issue / PR 里讨论许可证与可复现性。
- 面向玩家的文字放语言文件（`zh_cn.json` / `en_us.json` 同步补键），不要硬编码在 Java 里；数据表 `Items.csv` 保持 Tab 分隔和 UTF-8。
- 构建产物、`run/`、`build/`、`.gradle/`、`.idea/`、`.run/` 等已被忽略，不要 `git add -f` 强行加入。
- 不提交 `.rar` / `.zip` 参考素材、解包出的原作文件、密钥 / token、私人服务器地址或本机绝对路径。
- 许可证：项目整体按 [LICENSE](LICENSE)（AGPL-NC 1.0）分发；只提交你有权按该许可证授权分发的内容。引用第三方代码 / 素材需确认许可证兼容并注明来源，合并后的贡献按项目许可证发布；禁止把《逃离塔科夫》解包代码、模型、贴图或品牌图案提交进仓库。
- 提交前检查：

```bash
git status
git diff --stat
git diff --check
```

确认暂存区只有本次相关文件。

## 9. 维护者处理美术 PR 的小清单

- [ ] PR 只含相关 `.bbmodel` / PNG /（必要时）geo + animation / 说明；没有压缩包、参考素材、PSD、录屏
- [ ] 在 Blockbench 5.x + GeckoLib + EFB 插件里打开工程；`use` 为 2.0s / once；首尾静止键存在；EFB 检查无红色错误
- [ ] 如需新物品 ID，Java 注册（`MedicalCatalog` / `ModItems` / lang / 资源）已补齐并避免重复注册
- [ ] `processResources` + `F3+T` 快速看资源；涉及注册或新模型族时重启；进游戏做 [CONTRIBUTING_ART.md](CONTRIBUTING_ART.md) 里的验收（物品栏辨识度、左右手、遮挡、取消）
- [ ] 共用骨架 / 动作改动要回归同系列其它物品；改 Java 动作时同步 EFB 插件 `motion-core.mjs` 并重建
- [ ] 在 PR 里说明游戏内验收结果；合并后提醒美术同步 fork 的 `main`

## 10. 常见问题

**Gradle sync / 下载很慢或失败？**

- 确认 JDK 是 21、网络能访问 Modrinth / Mojang / NeoForge Maven；重试 `.\gradlew.bat --refresh-dependencies`（Linux / macOS 为 `./gradlew --refresh-dependencies`）或 IDEA 的 Reload Gradle Project。代理配置只放本机 Gradle / IDE 设置，不要提交进仓库。若改了 `build.gradle` 或仓库配置导致问题，先恢复再求助。

**`./gradlew` 报 Permission denied（Linux / macOS）？**

- 执行 `chmod +x gradlew`；Windows 用 `.\gradlew.bat`。

**runGameTestServer 直接失败 / 没跑测试？**

- 必须带 `-PmedicalTests`；并确认测试类在 `src/gametest/java` 下、测试结构文件在 `src/gametest/resources` 下。不加这个属性时 gametest 源码不参与编译。

**HotSwap / Reload Changed Classes 没生效或报错？**

- 新增类 / 方法 / 字段、改注册或 Mixin 都不支持；直接重启客户端调试。改了资源记得先 `processResources` 再 `F3+T`。

**Mixin apply failed / 找不到注入目标？**

- 重启后再看完整日志；核对 `escapefromblockov.mixins.json` 与 `neoforge.mods.toml` 的 `[[mixins]]` 配置、目标方法签名和 `injectors`；客户端 Mixin 不要被专用服务端加载。不要用 HotSwap 测试 Mixin。

**PR 里混进了不相关的文件怎么办？**

- 还没提交：`git restore <文件>` 或重新 `git add` 只暂存需要的；已经提交但没 push：`git reset --soft HEAD~1` 后重新拆分提交；已 push：追加一个提交把文件移出 / 还原，或联系维护者，不要直接 force push 覆盖审阅记录。

**PR 冲突了怎么办？**

- 在分支里 `git fetch upstream && git merge upstream/main`，解决冲突后跑编译 / 测试，再 commit + push；不熟悉冲突解决就把 `git status` 和冲突文件发给维护者。不要靠删除别人的改动来“消除冲突”。

**我只有一个人，能直接 push main 吗？**

- 本项目要求走分支 + PR。即使有写权限，也请让改动经过 PR 和 CI；不要向 `Starfallplain/EscapeFromBlockov` 的 `main` 强推。
