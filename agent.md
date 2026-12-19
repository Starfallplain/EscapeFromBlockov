# Agent 协作约定

- 每完成一个独立的小步骤（一个功能、一次修复或一处文档调整）就立即执行一次 `git commit`，做到“一步一提交”。
- 只做本地提交，**不要执行 `git push`**，也不要推送到任何远程仓库。
- 每次提交只包含当前步骤相关的文件；不要提交构建产物、`run/`、`.idea/`、`.run/` 等被忽略的本地文件。
- 提交前先看 `git status` 和 `git diff --stat`，确认改动范围与提交信息一致。
- 提交信息使用简洁的中文描述，说明这一步做了什么。

## 健康系统

- 修改健康系统（`src/main/java/cn/starfallplain/escapefromblockov/health/`）或需要与健康系统交互（医疗品、能量/水分、护甲、HUD 等）前，**先阅读项目根目录的 `HEALTH_API.md`**。
- 优先通过 `HealthApi`（`cn.starfallplain.escapefromblockov.health.api.HealthApi`）读写健康数据；不要直接改 `PlayerHealth` 或绕过 `HealthManager.syncDerived` 的同步/惩罚刷新逻辑。
