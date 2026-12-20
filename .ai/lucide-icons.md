# Lucide 图标

图标由 `third_party/lucide/` 下的源 SVG 和 `manifest.json` 生成，全部固定在同一 Lucide 版本和 commit。

## 约定

- 新增图标按 manifest 里的 commit 下载源 SVG 到 `third_party/lucide/source-svg/`。
- 在 manifest 的 `icons` 中登记 semantic、name、label、源和产物路径、source_url 以及源 SVG 与 Android XML 的 sha256，并同步 `count`。
- 运行 `python3 third_party/lucide/generate.py` 生成 drawable 和打包的 LICENSE，再用 `--check` 验证可复现。
- 应用层通过 `MmIcon` 引用语义名，不直接引用 drawable 资源名。
- 设计稿图标从 Material Symbols Rounded 选择同名图标，例如返回顶部用 `arrow_upward`，对应 `arrow-up`。

## 原因

- manifest 记录了每个源 SVG 和生成产物的哈希，`generate.py` 会校验它们。跳过登记或手改 XML 会让 `--check` 失败，图标来源也无法追溯。
- `count` 是清单统计，漏改会让生成日志与 manifest 不一致。
