# 贡献指南

EscapeFromBlockov 欢迎美术、代码、文档和测试贡献。先按你的情况选入口：

| 你的情况 | 先读这个 | 再读 |
| --- | --- | --- |
| 美术（模型 / 贴图 / 图标 / 动画），第一次用 GitHub | [美术 GitHub 零基础协作指南](CONTRIBUTING_ART_GITHUB.md) | [模型与动画贡献指南](CONTRIBUTING_ART.md)、[EFB 插件说明](tools/blockbench-efb/README.md) |
| 已有 GitHub 经验的美术 | [模型与动画贡献指南](CONTRIBUTING_ART.md) | [美术 GitHub 零基础协作指南](CONTRIBUTING_ART_GITHUB.md)（分支、插件和 PR 步骤） |
| 代码 / 数据 / 工具链 | [代码贡献指南](CONTRIBUTING_CODE.md) | [HEALTH_API.md](HEALTH_API.md)、[README.md](README.md) |
| 维护 / 审核美术 PR | [代码贡献指南](CONTRIBUTING_CODE.md) 第 6、9 节 | [模型与动画贡献指南](CONTRIBUTING_ART.md) |

## 所有贡献通用的规则

- **默认分支是 `main`**：不要在 `main` 上直接开发，也不要强推 `main`；从最新 `main` 建分支，完成后向上游 `main` 提 PR。
- **一步一提交，一个 PR 做一件事**：提交信息用简洁中文；只提交本次相关的文件。`.rar` / `.zip` 参考素材、解包出的原作文件、PSD、录屏、截图、构建产物、`run/`、`build/`、`.idea/`、`.run/` 等不要进仓库。
- **先读对应规范**：健康系统看 [HEALTH_API.md](HEALTH_API.md)；美术规格看 [CONTRIBUTING_ART.md](CONTRIBUTING_ART.md)；代码构建、测试与验收看 [代码贡献指南](CONTRIBUTING_CODE.md)。
- **只提交有权分发的内容**：项目按 [LICENSE](LICENSE)（AGPL-NC 1.0）分发，禁止商用；第三方素材 / 代码需许可证兼容并注明来源；不要提交《逃离塔科夫》解包素材、代码或品牌图案。
- **PR 由维护者审阅并合并**：作者不要自行合并；有修改意见时在原 PR 追加提交即可，不用重开 PR。

遇到流程问题，先在对应的 PR / Issue 里留言，附上截图、报错原文和已经尝试过的步骤。
