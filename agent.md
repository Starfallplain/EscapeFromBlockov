# Agent 协作约定

- 每完成一个独立的小步骤（一个功能、一次修复或一处文档调整）就立即执行一次 `git commit`，做到“一步一提交”。
- 只做本地提交，**不要执行 `git push`**，也不要推送到任何远程仓库。
- 每次提交只包含当前步骤相关的文件；不要提交构建产物、`run/`、`.idea/`、`.run/` 等被忽略的本地文件。
- 提交前先看 `git status` 和 `git diff --stat`，确认改动范围与提交信息一致。
- 提交信息使用简洁的中文描述，说明这一步做了什么。

## 健康系统

- 修改健康系统（`src/main/java/cn/starfallplain/escapefromblockov/health/`）或需要与健康系统交互（医疗品、能量/水分、护甲、HUD 等）前，**先阅读项目根目录的 `HEALTH_API.md`**。
- 优先通过 `HealthApi`（`cn.starfallplain.escapefromblockov.health.api.HealthApi`）读写健康数据；不要直接改 `PlayerHealth` 或绕过 `HealthManager.syncDerived` 的同步/惩罚刷新逻辑。

## 每轮改动后的收尾说明

- 每完成一轮改动（一次回复/一组提交）后，必须在回复末尾告诉用户**这一轮改动最快怎么让调试客户端生效**：
  - 只改了已有方法的方法体（HotSwap 可热替换）：`Build Project`/`Recompile` 后在调试会话里 `Run → Debugging Actions → Reload Changed Classes`，无需重启。
  - 只改了资源（语言/贴图/模型）：运行 `.\gradlew.bat processResources`，游戏内按 `F3+T` 重载，无需重启。
  - 改了注册项、枚举、Mixin/`mixins.json`、`mods.toml`，或新增类/方法/字段等 HotSwap 不支持的内容：直接重启 `Debug Client` 运行配置。
- 说明要具体到这一轮涉及的改动类型，并给出最快路径和必要的兜底（例如 HotSwap 失败时重启）。
