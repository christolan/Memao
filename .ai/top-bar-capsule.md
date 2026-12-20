# 顶栏标题胶囊

左上角的标题胶囊在 `TitleCapsule`（`app/src/main/java/com/xiaojiwei/memao/ui/Components.kt`）中实现。返回顶部状态对应设计稿 `design/Memao_v2.pen` 的 `笔记 · 返回顶部 · Back To Top` 和 `笔记 · 返回顶部 · Dark`，动效说明在 `动效说明 · Motion` 的「下滑后 · 返回顶部」。

## 约定

- 胶囊右侧可展开的图标槽位共用尺寸：宽 26dp、图标 18dp、动画 200ms，由左向右裁切展开。保存对勾和返回顶部箭头都放在槽位里。
- `MmTopBar` 的自定义 `Layout` 计算胶囊基准宽度时要扣除全部槽位宽度：`base = maxIntrinsicWidth - noticeWidth - backToTopWidth`，否则标签胶囊和搜索按钮会被压缩。
- 返回顶部只在笔记页接入，通过 `MmTopBar(onBackToTop = ...)` 传入回调。回调非空时整个胶囊挂 `clickable`，点击调用 `listState.animateScrollToItem(0)`。
- 出现条件：列表滚出超过一屏（`firstVisibleItemIndex >= visibleItemsInfo.size`）。隐藏条件：回到离顶部 48dp 以内，复用 `TopFadeDistance`，与顶栏渐隐带收回一致。
- 显隐带滞回：出现后常驻，直到回到离顶部 48dp 以内才收起。
- 归档、搜索、草稿页不接入。

## 原因

- 整个胶囊作为点击目标，点击区域自然覆盖图标和标题，不用给箭头单独做小热区。
- 出现阈值取一屏，避免短列表轻微滚动就出现；隐藏阈值取 48dp 与渐隐带同步，顶部静区收回时按钮一起收起。
- 滞回免去临界位置来回滑动时胶囊反复伸缩，箭头常驻到接近顶部是有意取舍。
