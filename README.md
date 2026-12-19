# EscapeFromBlockov

逃离塔科夫风格的 Minecraft 模组（NeoForge 1.21.1）。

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
扫描 items.csv，自动更新 ModRegistryHelper.java 里的 MISC_IDS 数组，并自动排除 ModItems.java 里已经单独注册的 id（比如 pc_cpu），防止重复注册。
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
