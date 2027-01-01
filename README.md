# EscapeFromBlockov

逃离塔科夫风格的 Minecraft 模组（NeoForge 1.21.1）。

从主菜单选择 **PvE 本地行动** 或开发环境的 **PvP 调试服**，进入整备仓库后点击 **货场演示**。沿箭头走到南门绿区停留 5 秒。正式 PvP 从多人服务器列表进入。详见 [模式与分档](docs/modes.md)、[货场撤离与管理命令](docs/raid-demo.md) 和 [玩法 TODO](docs/gameplay-todo.md)。

欢迎贡献模型、贴图、动画、代码和文档。只做美术也可以参与，项目成员会负责游戏内接入与验收。

- **第一次用 GitHub 的美术**：[美术 GitHub 零基础协作指南](CONTRIBUTING_ART_GITHUB.md)（Fork、分支、Blockbench 插件安装、PR）
- **美术制作规范**：[模型与动画贡献指南](CONTRIBUTING_ART.md)
- **代码贡献者**：[代码贡献指南](CONTRIBUTING_CODE.md)
- **贡献总览**：[CONTRIBUTING.md](CONTRIBUTING.md)

客户端和服务端都需安装 [GeckoLib 4.9.6（NeoForge 1.21.1）](https://modrinth.com/mod/geckolib/version/k7D9pAsm) 与 [TaCZ 1.2.0-hotfix2（NeoForge 1.21.1）](https://modrinth.com/mod/timeless-and-classics-zero/version/ynVt8gti)。开发环境使用 JDK 21，刷新 Gradle 后会自动下载依赖并随客户端、服务端启动；发布包不内嵌第三方模组。

## 基本信息

| 项目 | 值 |
| --- | --- |
| Mod ID | `escapefromblockov` |
| 包名 | `cn.starfallplain.escapefromblockov` |
| Minecraft 版本 | `1.21.1` |
| 加载器 | NeoForge |

---

## 物品数据源

所有杂物的 ID、中文名、类型、价格、稀有度都放在：

`src/main/resources/items.csv`

> **注意**：这个文件实际是 **Tab（制表符）分隔**的，虽然后缀叫 `.csv`。

列顺序：

`ID | Name | Type | Price | Level`

改完表后，按下面流程跑脚本即可。

---

## 脚本说明

在项目根目录 `G:\project\EscapeFromBlockov` 打开 PowerShell 运行。

### 1. `generate_assets.ps1`

根据 `items.csv` 自动生成：

- `assets/escapefromblockov/models/item/<id>.json`
- `assets/escapefromblockov/lang/zh_cn.json`
- `assets/escapefromblockov/lang/en_us.json`

```powershell
powershell -ExecutionPolicy Bypass -File .\generate_assets.ps1
```

### 2. `copy_textures.ps1`
   把 raw_textures\ 里的贴图按物品 ID 复制到 textures\item\，统一成 .png 文件名。
```
已有同名文件默认跳过，不覆盖。 如果更新了贴图想覆盖，先手动删掉目标目录里的旧图再跑。
```
```
注意：贴图必须是真 PNG。WebP/JPG 直接改后缀会在游戏里变成紫黑块。可以用 ImageMagick 批量转：
magick mogrify -format png *.webp
```
### 3.sync_registry_ids.ps1
扫描 items.csv，自动更新 ModItemsRegistryHelper.java 里的 MISC_IDS 数组，并自动排除 ModItems.java 里已经单独注册的 id（比如 pc_cpu），防止重复注册。
```
powershell -ExecutionPolicy Bypass -File .\sync_registry_ids.ps1
```
### 4.添加新物品流程
1.在 items.csv 加一行：新id | 中文名 | 类型 | 价格 | 稀有度

2.把对应贴图放进 raw_textures\新id.png（必须真 PNG）

3.依次跑：

generate_assets.ps1

copy_textures.ps1

sync_registry_ids.ps1

4.IDEA 里 Rebuild，跑 runClient

5.游戏内 /give @s escapefromblockov:新id 验证

### 5.单独注册的特殊物品
需要特殊行为或单独引用的物品，在 ModItems.java 里用 ITEMS.registerSimpleItem(...) 单独写，不要放进 MISC_IDS（同步脚本会自动跳过）。
```
目前单独注册：
pc_cpu
```
### 6.常见问题
1紫黑块：贴图缺失或不是真 PNG；或模型 JSON 的 layer0 路径不对（应为 escapefromblockov:item/<id>）。

2名字显示英文 id：lang 文件里没有对应 key，或 JSON 编码不对（应为 UTF-8 无 BOM）。

3脚本乱码：老版 PowerShell 控制台显示问题，不影响生成文件内容；可在脚本头加 [Console]::OutputEncoding = [System.Text.Encoding]::UTF8。

4改名后找不到物品：modid、包名、assets 目录名必须全部统一为 escapefromblockov。

---

## 健康系统（塔科夫风格）

- 7 个身体部位（头 35 / 胸 85 / 胃 70 / 左臂 60 / 右臂 60 / 左腿 65 / 右腿 65，总计 440 HP）
- 原版伤害会被拦截并按伤害类型分配到部位；头或胸归零立即死亡，其他部位归零变成“损坏”并触发惩罚（腿减速/跳不高、臂挖掘/攻速下降、胃部周期性掉血）
- 普通非致命部位溢出伤害默认按 70% 转嫁给胸部（可配置）
- 普通地面摔落低于 5 格不掉血。5 格起每腿受到 15 点伤害，到 10 格前每格增加 10 点，之后每格增加 6.5 点。腿部溢出先按 70% 进入胃部，胃部溢出再按 80% 进入胸部。满血 20 格可存活，约 30 格才会致命。每腿骨折概率为 5 格约 10%、9 格约 82%、10 格起 100%。落在干草块等缓冲方块上会降低伤害和骨折概率
- 异常状态：
  - 创口：部位持续缓慢掉血（默认 0.5 HP/s），屏幕四周出现脉动流血特效
  - 小出血 / 大出血：部位持续掉血更快（默认 1.0 / 2.5 HP/s，可配置），屏幕流血特效随严重程度增强、脉动更快；与创口可叠加掉血
  - 骨折：四肢骨折后无法奔跑，附带疼痛与属性惩罚
  - 疼痛与损坏：移速/挖掘/攻速惩罚、胃部周期性掉血；损坏时自动清除该部位的创口/出血状态
- 完全屏蔽原版自然回血和再生药水；医疗用品通过 `HealthApi` 与 `Treatment` 统一结算，并可用 `/efbhealth` 调试恢复
- 已接入 43 件医疗用品：22 件针剂、6 件急救包、3 件绷带/敷料、2 件止血带、2 件手术包、3 件夹板、3 件药片与 2 件外用药。物品 ID、中文名、占格、价格、重量和解锁等级与根目录 `Medicine.csv` 对齐；悬浮提示由 `ItemInspectApi` 接管，使用流程由 `ItemUseApi` 驱动，模组物品集中在独立创造标签页
- 手术后目标部位血量设为 1，CMS 扣 15 点上限，Surv12 扣 8 点上限并解除骨折。可通过 `HealthApi.restoreMaxHp` 恢复上限。背包面板会显示各部位当前血量和有效上限
- 左键拿起背包里的药品后，可点选高亮部位或拖过去松开。全身药品可选任意部位，点到不适用部位会保留手上的物品
- 原版血条与饥饿条已隐藏：背包外快捷栏左侧贴底显示缩小后的 7 部位色块（默认缩放 0.75，小窗口按可用空间自适应缩放且高度不超过屏幕的 25%；绿→黄绿→橙→红→灰表示血量比例）；打开背包（生存/创造物品栏）时在物品栏左侧显示详细面板，包含总血量、各部位名称与具体剩余血量、以及创口/骨折/疼痛状态列表
- 默认按 `H` 开关健康面板（按键可在“控制”里修改）
- 调试命令（需要管理员权限）：
  - `/efbhealth get`
  - `/efbhealth damage <部位> <数值>`
  - `/efbhealth set <部位> <血量>`
  - `/efbhealth heal <部位|all>`
  - `/efbhealth status add|clear <部位|all> <状态|all>`
  - `/efbhealth reset`
  - 部位 id：`head`、`thorax`、`stomach`、`left_arm`、`right_arm`、`left_leg`、`right_leg`
  - 状态 id：`wound`、`minor_bleeding`、`major_bleeding`、`fracture`
- 数值配置位于 `config/escapefromblockov-common.toml` 的 `[health]` 段
- 玩家数据用 NeoForge Attachment 持久化并自动同步到客户端；死亡重生后重置满血

代码位置：`src/main/java/cn/starfallplain/escapefromblockov/health/`（服务端逻辑）与 `health/client/`（HUD 与按键）。公共健康 API 与接入说明见根目录 `HEALTH_API.md`。

---

## 许可证

本项目采用 **GNU AGPL-3.0 非商用附加许可（AGPL-NC 1.0）**，完整条款见根目录 [LICENSE](LICENSE)。未经版权人书面许可，禁止将本项目用于任何商业用途（包括付费服务器、付费整合包等）。
