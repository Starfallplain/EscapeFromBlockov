# 健康系统 API 参考（AI 友好版）

> 修改健康系统，或让其它系统（医疗品、能量/水分、护甲等）与健康系统交互前，先读本文件。
> 公共 API 入口：`src/main/java/cn/starfallplain/escapefromblockov/health/api/HealthApi.java`
> 包名：`cn.starfallplain.escapefromblockov.health.api`（数据模型在 `cn.starfallplain.escapefromblockov.health`）

---

## 1. 最短路径（复制即用）

```java
import cn.starfallplain.escapefromblockov.health.BodyPart;
import cn.starfallplain.escapefromblockov.health.StatusType;
import cn.starfallplain.escapefromblockov.health.api.DamageResult;
import cn.starfallplain.escapefromblockov.health.api.HealthApi;
import net.minecraft.server.level.ServerPlayer;

// 读取（客户端/服务端都可以）
float hp = HealthApi.getPartHp(player, BodyPart.LEFT_LEG);
boolean wounded = HealthApi.hasWound(player, BodyPart.LEFT_LEG);
boolean bleeds = HealthApi.hasAnyBleeding(player);
boolean fractured = HealthApi.hasAnyFracture(player);
boolean inPain = HealthApi.isInPain(player);

// 写入（只在服务端对 ServerPlayer 生效；客户端调用会安全返回 false / 空结果）
HealthApi.damagePart(player, BodyPart.LEFT_LEG, 20.0F, player.damageSources().generic());
HealthApi.addStatus(player, BodyPart.LEFT_LEG, StatusType.WOUND);           // 创口：持续缓慢掉血 + 屏幕流血特效
HealthApi.addStatus(player, BodyPart.LEFT_LEG, StatusType.MINOR_BLEEDING);  // 小出血：更快掉血（默认 1.0 HP/s）
HealthApi.addStatus(player, BodyPart.LEFT_LEG, StatusType.MAJOR_BLEEDING);  // 大出血：强力掉血（默认 2.5 HP/s）+ 更强屏幕特效
HealthApi.addStatus(player, BodyPart.LEFT_LEG, StatusType.FRACTURE);        // 骨折：无法奔跑 + 疼痛 + 惩罚
HealthApi.healPart(player, BodyPart.LEFT_LEG, 15.0F);                       // 只回血，不清状态
HealthApi.removeStatus(player, BodyPart.LEFT_LEG, StatusType.MAJOR_BLEEDING); // 直接移除状态；医疗品用 Treatment 统一结算
HealthApi.healAll(player);                                                  // 回满全部部位（不清状态）
HealthApi.reset(player);                                                    // 满血 + 清空全部状态与疼痛

// 医疗用品：先只读预览，再一次性结算并同步；不要直接修改 PlayerHealth。
var preview = HealthApi.preview(player, treatment, BodyPart.LEFT_ARM, available);
var result = HealthApi.treat(serverPlayer, treatment, BodyPart.LEFT_ARM, available, "salewa");
HealthApi.applyEffect(serverPlayer, new DrugEffect.Dose(DrugEffect.PAIN_RELIEF, 1, 1200, 0), "morphine");
HealthApi.removeEffect(serverPlayer, DrugEffect.PAIN_RELIEF);
```

---

## 2. 数据模型

### 2.1 部位 `BodyPart`（7 个，总最大生命 440）

| 枚举 | id（命令/翻译用） | 最大生命 | 致命部位 | 命中基础权重 |
| --- | --- | --- | --- | --- |
| `HEAD` | `head` | 35 | 是 | 0.07 |
| `THORAX` | `thorax` | 85 | 是 | 0.35 |
| `STOMACH` | `stomach` | 70 | 否 | 0.15 |
| `LEFT_ARM` | `left_arm` | 60 | 否 | 0.10 |
| `RIGHT_ARM` | `right_arm` | 60 | 否 | 0.10 |
| `LEFT_LEG` | `left_leg` | 65 | 否 | 0.115 |
| `RIGHT_LEG` | `right_leg` | 65 | 否 | 0.115 |

- `BodyPart.isVital()`：仅 `HEAD` / `THORAX`；任一归零 -> 玩家死亡。
- `BodyPart.isArm()` / `isLeg()`：用于骨折判定与惩罚。
- 工具方法：`BodyPart.all()`、`BodyPart.byId(String)`、`getTranslationKey()`、`getShortTranslationKey()`。

### 2.2 状态 `StatusType`

| 枚举 | id | 中文 | 效果 |
| --- | --- | --- | --- |
| `WOUND` | `wound` | 创口 | 该部位每秒损失 `woundDamagePerSecond` 点生命（默认 0.5/s，缓慢持续掉血）；任意部位有创口时客户端屏幕四周出现脉动流血特效；部位归零（损坏）时自动移除 |
| `MINOR_BLEEDING` | `minor_bleeding` | 小出血 | 该部位每秒损失 `minorBleedingDamagePerSecond` 点生命（默认 1.0/s）；屏幕流血特效中等强度；部位损坏时自动移除；与创口/大出血可叠加掉血 |
| `MAJOR_BLEEDING` | `major_bleeding` | 大出血 | 该部位每秒损失 `majorBleedingDamagePerSecond` 点生命（默认 2.5/s）；屏幕流血特效最强、脉动最快（约 0.9s 周期）；部位损坏时自动移除；与创口/小出血可叠加掉血 |
| `FRACTURE` | `fracture` | 骨折 | 可存在于任意部位（实际投掷只给四肢）；存在任意骨折时**无法奔跑**（客户端 Mixin 阻止起跑 + 双端每 tick 强制关闭 sprint）；同时计入疼痛来源 |

- **疼痛不是 `StatusType`**：`PlayerHealth.isInPain()` = 临时 `painTicks > 0` **或** 存在任意骨折 **或** 存在损坏手臂/腿/胃。
- **损坏（blacked out）** 也是派生状态：`hp <= 0`，不在 `StatusType` 中。
- `StatusType.isWoundOrBleeding()`：`WOUND` / `MINOR_BLEEDING` / `MAJOR_BLEEDING` 为 `true`（用于损坏部位清除与 `addStatus` 限制）。
- `StatusType.getTranslationKey()` 返回 `health.escapefromblockov.status.<id>`。

### 2.3 `PlayerHealth`（附件数据）

- 附件注册 id：`escapefromblockov:player_health`（`HealthAttachments.PLAYER_HEALTH`，NeoForge `AttachmentType`，自动存档并同步）。
- 持久化 NBT 键：`hp_<partId>`、`max_hp_penalty_<partId>`、`status_<statusId>`（位图）、`pain_ticks`。
- 限时药效保存在 `medication` 子标签中，记录效果、强度、剩余 tick、延迟 tick 与来源；同种效果取强、刷新时长，不叠加倍率。
- 运行时字段（不存档、不同步）：无敌帧 `invulnerabilityTicks` / `lastDamage`、创口/出血计时 `bleedTimer`、胃部计时 `stomachTimer`、待结算摔落 `pendingFallDistance` / `pendingFallMultiplier`。
- 读取可直接用 `HealthApi`；**不要直接改 `PlayerHealth` 再指望自动生效**——写入请走 `HealthApi`。

---

## 3. 核心规则（实现见 `HealthManager`）

### 3.1 原版伤害拦截

- 监听 `LivingIncomingDamageEvent`（仅服务端 `ServerPlayer`，排除创造/旁观、`BYPASSES_INVULNERABILITY` 如 `/kill` 与虚空）。
- 取消原版扣血，由本系统结算；普通伤害复刻 10 tick 无敌帧（`invulnerabilityTicks > 10 && !BYPASSES_COOLDOWN` 时只结算超出 `lastDamage` 的部分）。
- 伤害分类 `DamageCategory`：`PROJECTILE` / `MELEE` / `EXPLOSION` / `FIRE` / `FALL` / `ENVIRONMENTAL` / `OTHER`。
- 命中部位由 `HitLocationResolver.resolve` 按类别加权随机（摔落单独走双腿结算，不经此处）。

### 3.2 溢出与死亡

- 对命中部位扣血；若该部位归零且**不是致命部位**，溢出量 × `overflowDamageMultiplier`（默认 0.7）转嫁给胸部。
- 头或胸 `<= 0`：通过原版 `player.hurt(source, 大量伤害)` 击杀，保留死亡消息、掉落、统计；图腾等保命生效时把致命部位恢复到 1 点。
- 损坏部位会自动清除其创口/出血类状态（`WOUND` / `MINOR_BLEEDING` / `MAJOR_BLEEDING`）。
- 直接伤害/持续伤害结算后经 `syncDerived` 刷新：原版血条比例、属性惩罚、附件同步。

### 3.3 随机状态投掷（仅普通命中 `rollStatuses`）

- 伤害 `< 1` 不掷状态；只有命中后该部位未损坏才掷。
- 创口概率：`PROJECTILE 45%`、`EXPLOSION 35%`、`MELEE`（≥6 伤害 20%，否则 8%）、`OTHER 5%`；`FIRE` / `FALL` / `ENVIRONMENTAL` 为 0。
- 出血概率（与创口独立，同一击仍可能同时获得创口 + 一种出血）：
  - 大出血：`PROJECTILE 18%`、`EXPLOSION 25%`、`MELEE`（≥8 伤害 8%，否则 0）、`OTHER 3%`。
  - 小出血（未掷中大出血时）：`PROJECTILE 30%`、`EXPLOSION 25%`、`MELEE 25%`、`OTHER 8%`。
  - 同一击的大出血/小出血互斥；`FIRE` / `FALL` / `ENVIRONMENTAL` 为 0。
- 持续掉血：每秒（20 tick）对每个部位累加其 `WOUND` / `MINOR_BLEEDING` / `MAJOR_BLEEDING` 对应每秒伤害，经 `damagePartDirect` 正常结算溢出/致死/同步。
- 骨折概率（仅四肢）：`EXPLOSION 45%`、`MELEE`（≥8 伤害 25%，4~8 伤害 10%）、其他 0；`FALL` 使用独立的摔落骨折概率。
- 创口/出血不影响疼痛计时；骨折会 `addPainTicks(painTicksOnFracture)`（默认 300 tick）。

### 3.4 摔落伤害（确定性公式）

- 通过 `LivingFallEvent`（`EventPriority.LOWEST`, `receiveCanceled = true`）记录最终 `distance` 与 `damageMultiplier`，伤害事件中消费。
- 每腿伤害 `fallDamagePerLeg(distance, multiplier, fallback)`：
  - `distance < 5`：0（5 格以下不掉血）。若拿不到距离信息，双腿平分事件伤害。
  - `distance >= 5` 且 `<= 10`：`(65 + (distance - 10) × 10) × multiplier`；即 5 格 15/腿、6 格 25、7 格 35、8 格 45、9 格 55、**10 格 65/腿（正好等于腿最大生命 -> 双腿归零断腿并骨折）**。
  - `distance > 10`：`(65 + (distance - 10) × 6.5) × multiplier`。默认倍率下 20 格每条腿 130，双腿共溢出 130。
  - 距离在 `10 - 0.05` 以上且倍率 ≥ 0.999 时保证基础伤害不低于 65，抵消浮点误差。
- **两条腿同时扣相同伤害**，腿部溢出先按 `fallLegOverflowMultiplier`（默认 70%）进入胃部，胃部溢出再按 `fallStomachOverflowMultiplier`（默认 80%）进入胸部。
- 双腿独立判定骨折，概率随实际伤害提高。普通地面每腿 5 格约 10%，9 格约 82%，10 格起 100%。干草块等缓冲落点会同时降低伤害与骨折概率。任一条腿骨折会附加疼痛计时。
- 满血 20 格摔落可存活，约 30 格才会因逐级溢出而死亡；默认数值下 20 格后胸部约剩 68.2 HP。
- 摔落伤害不参与普通无敌帧结算。

### 3.5 属性惩罚（`applyPenalties`，`ADD_MULTIPLIED_TOTAL` 临时修饰符）

| 来源 | 移速 | 跳跃 | 挖掘速度 | 攻速 |
| --- | --- | --- | --- | --- |
| 每只损坏手臂 | 0 | 0 | -0.25 | -0.20 |
| 每条损坏腿 | -0.25 | -0.30 | 0 | 0 |
| 每条骨折手臂 | 0 | 0 | -0.20 | 0 |
| 每条骨折腿 | -0.15 | -0.20 | 0 | 0 |
| 疼痛（`isInPain`） | -0.10 | 0 | -0.10 | -0.10 |

- 各项累加后总惩罚 clamp 到最多 -0.95；修饰符 id：`escapefromblockov:health_speed_penalty` 等（临时修饰符，不写入存档）。
- 创造/旁观模式会清除惩罚并跳过 tick 结算。

### 3.6 回血与死亡重生

- `LivingHealEvent` 中取消所有玩家的原版回血（自然恢复、饱和恢复、再生药水等）；回血只走 `HealthApi.healPart/healAll` 或 `Treatment` 医疗用品结算。
- 登录/重生（`PlayerLoggedInEvent` / `PlayerRespawnEvent`）执行 `refreshPlayer`：sanitize -> `syncDerived`。
- 附件的 `serializer` 没有 `copyOnDeath`：死亡重生的新实体得到默认满血数据；跨维度/末地返回会复制旧数据。

### 3.7 客户端表现

- HUD 图层 `escapefromblockov:health_hud`（`HealthHudLayer`，注册在 `RegisterGuiLayersEvent`）：
  - 背包外：极简色块，默认缩放 0.75，贴屏幕底部且紧贴快捷栏左侧；小窗口按可用空间自适应缩放且高度不超过屏幕 25%；只显示 7 部位轮廓与颜色（绿 >75% / 黄绿 >50% / 橙 >25% / 红 >0 / 深灰 0），不显示文字与数值；打开任意 Screen 时隐藏（`minecraft.screen != null` 或 `hideGui`）。
  - 背包内：`ContainerScreenEvent.Render.Foreground` 中，对 `InventoryScreen` / `CreativeModeInventoryScreen` 在物品栏左侧绘制详细面板（标题、总血量、部位名称、具体剩余血量、状态列表）；位置使用相对物品栏 GUI 的负坐标，必要时贴屏幕左缘。
- 流血叠层 `escapefromblockov:wound_overlay`（`WoundOverlayLayer`，注册在 HUD 下方）：任意部位存在创口/小出血/大出血时在屏幕边缘绘制脉动暗红血晕（约 32px 渐隐带）与轻微全屏泛红。严重程度：仅创口（1.0×，1.6s 周期）< 小出血（1.2×，1.3s）< 大出血（1.6×，0.9s）。
- 原版血条与饥饿条：`RegisterGuiLayersEvent.replaceLayer` 将 `VanillaGuiLayers.PLAYER_HEALTH` 与 `FOOD_LEVEL` 替换为空图层。
- 骨折禁跑：
  - 客户端 Mixin `cn.starfallplain.escapefromblockov.mixin.LocalPlayerSprintMixin` 注入 `LocalPlayer#canStartSprinting`，骨折时返回 false 阻止起跑（配置见 `src/main/resources/escapefromblockov.mixins.json`，在 `src/main/templates/META-INF/neoforge.mods.toml` 的 `[[mixins]]` 中注册）。
  - 客户端 `PlayerTickEvent.Post` 与服务端 `HealthManager.onPlayerTick`：骨折且正在 sprint 时强制 `setSprinting(false)`（处理已起跑时骨折的情况）。

### 3.8 胃部损坏

- `stomach` 归零后：每 `stomachBlackoutIntervalTicks`（默认 60）tick 对胃部施加 `stomachBlackoutDamage`（默认 1.0）；胃部已为 0，因此按溢出规则 100% 溢出 × 0.7 转嫁胸部。保留为未来能量/水分系统的扩展点。

---

## 4. `HealthApi` 方法速查

`import cn.starfallplain.escapefromblockov.health.api.HealthApi;`

### 4.1 读取（客户端 & 服务端）

| 方法 | 返回 | 说明 |
| --- | --- | --- |
| `getData(Player)` | `PlayerHealth` | 直接数据对象，只读用途 |
| `getPartHp(Player, BodyPart)` | `float` | 当前部位血量 |
| `getPartMaxHp(BodyPart)` | `float` | 部位基础最大血量（来自枚举） |
| `getPartMaxHp(Player, BodyPart)` | `float` | 当前有效最大血量（扣除上限损失） |
| `getPartMaxHpPenalty(Player, BodyPart)` | `float` | 永久上限损失 |
| `getTotalHp(Player)` | `float` | 7 部位总当前血量 |
| `getTotalMaxHp()` / `getTotalMaxHp(Player)` | `float` | 基础总最大血量 / 当前有效总最大血量 |
| `getHealthRatio(Player)` | `float` | 总血量比例 0~1 |
| `isBlackedOut(Player, BodyPart)` | `boolean` | 部位血量 ≤ 0 |
| `isVitalPartDead(Player)` | `boolean` | 头或胸 ≤ 0 |
| `hasStatus(Player, BodyPart, StatusType)` | `boolean` | 通用状态查询 |
| `hasWound(Player, BodyPart)` / `hasAnyWound(Player)` | `boolean` | 创口查询 |
| `hasMinorBleeding(Player, BodyPart)` / `hasAnyMinorBleeding(Player)` | `boolean` | 小出血查询 |
| `hasMajorBleeding(Player, BodyPart)` / `hasAnyMajorBleeding(Player)` | `boolean` | 大出血查询 |
| `hasAnyBleeding(Player)` | `boolean` | 任意部位是否有小出血或大出血（不含创口） |
| `hasFracture(Player, BodyPart)` / `hasAnyFracture(Player)` | `boolean` | 骨折查询 |
| `isInPain(Player)` | `boolean` | 派生疼痛（临时/骨折/损坏） |
| `getPainTicks(Player)` | `int` | 临时疼痛剩余 tick |
| `preview(Player, Treatment, BodyPart, int available)` | `Treatment.Result` | 只读预览自动或指定部位的治疗、费用与可移除状态 |
| `effectStrength(Player, DrugEffect)` | `int` | 当前生效强度，未生效为 0 |

### 4.2 写入（仅服务端 `ServerPlayer` 生效；否则安全返回 `false` / 空 `DamageResult`）

| 方法 | 返回 | 说明 |
| --- | --- | --- |
| `damagePart(Player, BodyPart, float amount, DamageSource)` | `DamageResult` | 直接伤害部位：溢出到胸部、损坏清除创口/出血、致命死亡、刷新派生与同步；不掷随机状态；`source == null` 用 `generic()` |
| `healPart(Player, BodyPart, float amount)` | `boolean` | 只加血（上限最大 HP），不清状态；血量变化才返回 true |
| `healAll(Player)` | `boolean` | 全部位回满，不清状态 |
| `reset(Player)` | `boolean` | 满血 + 清空状态/疼痛/计时器（等同重生） |
| `addStatus(Player, BodyPart, StatusType)` | `boolean` | 添加状态并同步；骨折附带疼痛计时并 `setSprinting(false)`；创口/小出血/大出血不能加到已损坏部位；返回是否为新添加 |
| `removeStatus(Player, BodyPart, StatusType)` | `boolean` | 移除单个状态；原本存在才返回 true |
| `clearStatuses(Player, BodyPart)` | `boolean` | 清除该部位全部状态 |
| `clearAllStatuses(Player)` | `boolean` | 清除全部状态与疼痛计时 |
| `addPainTicks(Player, int ticks)` | `boolean` | 延长临时疼痛计时（取 max） |
| `clearPain(Player)` | `boolean` | 清空临时疼痛计时（骨折/损坏派生疼痛仍存在） |
| `applyFallDamage(Player, float distanceBlocks)` | `boolean` | 按摔落格数直接结算双腿摔落（倍率 1.0）；返回是否致死 |
| `reduceMaxHp(Player, BodyPart, float amount)` | `float` | 永久扣除部位血量上限，返回实际扣除值；最低保留 1 |
| `restoreMaxHp(Player, BodyPart, float amount)` | `float` | 恢复部位血量上限，返回实际恢复值；不会超过基础上限 |
| `sync(Player)` | `void` | 强制刷新原版血条比例、惩罚并同步客户端 |
| `treat(ServerPlayer, Treatment, BodyPart, int available, String source)` | `Treatment.Result` | 服务端一次性结算治疗、扣费并同步；失败返回 `Treatment.NONE` |
| `applyEffect(ServerPlayer, DrugEffect.Dose, String source)` | `boolean` | 施加或刷新限时药效并同步 |
| `removeEffect(ServerPlayer, DrugEffect)` | `boolean` | 移除指定限时药效并同步 |

`DamageResult`（`health/api/DamageResult.java`）：
`record DamageResult(BodyPart part, float requestedDamage, float hpLost, float spillToThorax, boolean lethal)`

- `hpLost`：受击部位实际扣除血量（不超过受击前剩余）。
- `spillToThorax`：按 `0.7` 倍率计算并作用于胸部的溢出量（致命部位不产生溢出，为 0）。
- `lethal`：本次是否触发击杀流程。

### 4.3 医疗用品使用与查看

- `Treatment(heal, repair, fees, doses, maxHpPenalty)` 描述一次使用：`heal` 为普通回血上限，`repair > 0` 表示手术，`fees` 为清除各状态的消耗，`doses` 为全身药效，`maxHpPenalty` 为手术后永久扣除的血量上限。
- `Treatment.preview(PlayerHealth, BodyPart target, int available)` 不修改数据。`target == null` 时按「大出血 → 小出血 → 创口 → 骨折」优先级与最低血量比例自动选点；显式指定目标失效时不会偷偷改成自动目标。
- `HealthApi.treat` 只在服务端结算，负责扣治疗点/次数、清除状态、回血、施加药效和 `syncDerived`。`ItemUseApi` 在开始时校验并锁定目标，完成时重新检查同一物品、槽位、时长与余量。
- 所有手术包使用后将目标部位当前血量设为 1，并扣除 `maxHpPenalty`：CMS 扣 15 上限，Surv12 扣 8 上限。`HealthApi.restoreMaxHp` 可用于后续恢复上限。
- 背包健康面板显示各部位当前血量和有效上限。左键拿起背包中的医疗用品会高亮可用部位，拖过去松开或再点一下部位即可使用。全身药品可点任意部位。右键菜单仍可选择目标。
- 医疗用品定义集中在 `item/medical/MedicalCatalog.java`：ID、名称、占格、价格、重量、解锁等级与仓库根目录 `Medicine.csv` 对齐；运行时不读取 CSV。
- `ItemInspectApi` 统一生成只读详情；`MedicalItem` 提供医疗品详情，其他物品可从 `Items.csv` 读取类别、价格和稀有度。

---

## 5. 配置项（`Config.java`，`config/escapefromblockov-common.toml` 的 `[health]` 段）

| 配置键（`health.` 后） | 默认 | 说明 |
| --- | --- | --- |
| `overflowDamageMultiplier` | 0.7 | 非致命部位溢出伤害转嫁胸部的倍率 |
| `fallLegOverflowMultiplier` | 0.7 | 摔落时腿部溢出进入胃部的比例 |
| `fallStomachOverflowMultiplier` | 0.8 | 摔落时胃部溢出进入胸部的比例 |
| `woundDamagePerSecond` | 0.5 | 创口每秒伤害 |
| `minorBleedingDamagePerSecond` | 1.0 | 小出血每秒伤害 |
| `majorBleedingDamagePerSecond` | 2.5 | 大出血每秒伤害 |
| `stomachBlackoutIntervalTicks` | 60 | 胃部损坏掉血间隔 tick（20 tick = 1s） |
| `stomachBlackoutDamage` | 1.0 | 胃部损坏单次伤害（溢出 70% 到胸部） |
| `painTicksOnFracture` | 300 | 骨折附加的临时疼痛 tick |
| `painMovementPenalty` | 0.10 | 疼痛时移速降低 |
| `painWorkPenalty` | 0.10 | 疼痛时挖掘/攻速降低 |
| `blackoutLegMovementPenalty` | 0.25 | 每损坏腿移速惩罚 |
| `blackoutLegJumpPenalty` | 0.30 | 每损坏腿跳跃惩罚 |
| `blackoutArmBreakPenalty` | 0.25 | 每损坏臂挖掘惩罚 |
| `blackoutArmAttackSpeedPenalty` | 0.20 | 每损坏臂攻速惩罚 |
| `fractureLegMovementPenalty` | 0.15 | 每骨折腿移速惩罚 |
| `fractureLegJumpPenalty` | 0.20 | 每骨折腿跳跃惩罚 |
| `fractureArmBreakPenalty` | 0.20 | 每骨折臂挖掘惩罚 |

配置界面翻译键：`escapefromblockov.configuration.<选项键>`；zh 额外提供 `<选项键>.tooltip`。

---

## 6. 调试命令 `/efbhealth`（需管理员权限）

| 命令 | 说明 |
| --- | --- |
| `/efbhealth get` | 输出各部位 `hp/max`、状态、`pain`、`painTicks` |
| `/efbhealth effect <id> <seconds> [strength]` | 施加限时药效；`seconds` 为 0 时清除，`strength` 默认 1，范围 1~100 |
| `/efbhealth reset` | 满血并清空全部状态/疼痛 |
| `/efbhealth heal <part\|all>` | 恢复指定部位/全部 |
| `/efbhealth set <part> <hp>` | 设置部位血量（设为 0 时清该部位创口/出血状态；不会立即触发死亡） |
| `/efbhealth damage <part> <amount>` | 直接伤害指定部位（走溢出/致死/同步，不掷随机状态） |
| `/efbhealth status add <part> <status>` | 添加状态（骨折附带疼痛） |
| `/efbhealth status clear <part\|all> <status\|all>` | 清除状态 |

- 部位 id：`head`、`thorax`、`stomach`、`left_arm`、`right_arm`、`left_leg`、`right_leg`
- 状态 id：`wound`、`minor_bleeding`、`major_bleeding`、`fracture`
- 药效 id：`pain_relief`、`regen`、`clotting`、`speed`、`strength`、`agility`、`fatigue`、`slowness`、`resistance`
- 反馈消息与 HUD 文本均在 `src/main/resources/assets/escapefromblockov/lang/zh_cn.json` 与 `en_us.json`。中文优先使用完整术语（如“创口”“骨折”“疼痛”），不要用单字缩写。

---

## 7. 扩展指南（给 AI / 开发者）

- **调用约定**：需要伤害/回血/加状态时优先调用 `HealthApi`，不要直接改 `PlayerHealth` 或复制伤害逻辑；需要新的内部逻辑时放在 `health/` 包并复用 `HealthManager.syncDerived` / `damagePartDirect`。
- **医疗用品**：统一通过 `ItemUseApi` 开始、取消和完成使用，通过 `Treatment` 与 `HealthApi.preview/treat` 结算；物品只负责目标规则、耗时、容量、动画 ID 和详情文本。`ItemInspectApi` 负责悬浮提示，详情与服务端配置共用同一份 `MedicalCatalog` 定义。
- **新增 `StatusType`**：
  1. `StatusType` 枚举加值，id 用 snake_case；
  2. `zh_cn.json` / `en_us.json` 加 `health.escapefromblockov.status.<id>`；
  3. `HealthManager` 添加投掷/持续效果/惩罚；`HealthHudLayer.buildStatusLines` 增加显示分支与颜色；
  4. 如有效果需同步，`PlayerHealth` 的状态位图自动按枚举数量扩展（注意旧存档字段不做迁移）。
- **新增 `BodyPart`**：改枚举（会改变位图/命令/JSON 字段与总血量），同步修改 `BodyPart` 测试、`HealthHudLayer` 的 `partRect` 与布局常量、语言文件；`PlayerHealth.PART_COUNT` 自动派生。
- **新增伤害来源分类**：改 `DamageCategory.from(DamageSource)` 与 `HitLocationResolver`；需要新惩罚/状态时同步改 `rollStatuses`。
- **不要绕过**：直接 `player.setSprinting(...)` / 修改 `PlayerHealth` 不会触发惩罚/同步/死亡流程；客户端写入一律无效。
- **构建/测试**：需要构建时用 `./gradlew compileJava`（或 IDEA 的 `Debug Client` 运行配置）；Mixin 配置在 `escapefromblockov.mixins.json` 与 `neoforge.mods.toml` 的 `[[mixins]]`。
