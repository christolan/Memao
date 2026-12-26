# 发版与设计稿

## 推送即发版

`.github/workflows/sideload-release.yml` 监听 main 的 push。`app/build.gradle.kts` 里的 `versionName` 或 `versionCode` 相比推送前有变化时，工作流会构建签名的 APK，发布为 Pre-release，并附上 APK 和更新清单。

- 改版本号之前，先确认这次提交可以对外发布。
- 推送会带上本地 main 上所有未推送的提交，推送前用 `git log origin/main..main` 过一遍。
- 发版前在本地验证：不依赖 Release 密钥时运行 `./gradlew :app:testDebugUnitTest :app:assembleDebug`；构建签名 Release 包需要配置 `~/.android/keystores/memao/signing.properties`（对应同目录 `release.p12`）或 `MEMAO_RELEASE_*` 环境变量，缺签名配置时 `:app:assembleRelease` 会直接报错。
- 模拟器验收用的是 Debug 包（包名 `com.xiaojiwei.memao.debug`，应用名 `MemaoDebug`，可与正式版共存）。CI 产出的签名包与验收包来自同一个提交，但产物本身默认没有在设备上验证过，汇报时要说明这一点。

## 验证方法

- 视觉核对用导出截图做像素采样，不要只看一眼。把截图解码后按行或列取样，和规格对比位置与透明度，能发现「以为改了其实没生效」的问题。
- 模拟器是软件渲染（SwiftShader），帧率基线本身就是全掉帧，绝对值没有参考价值。比较性能要做 A/B：临时把改动 stash 掉构建旧版，看增量而不是绝对值。

## 设计稿

- 最新设计稿是 `design/Memao_v2.fig`，使用 OpenPencil（`open-pencil/open-pencil`）维护，本地 MCP 服务地址为 `http://127.0.0.1:7600/mcp`。
- 设计稿在 OpenPencil 里打开时，磁盘上的文件可能落后于编辑器内存状态，读取和修改都以编辑器里的实时状态为准，改完显式保存。
- `.fig` 为二进制格式，无法通过 `git diff` 直接查看节点改动；核对变更时通过 OpenPencil MCP 读取节点属性或导出截图对比。
- 打开 `.fig` 后非当前页面会延迟加载，未切入前 `get_document_info` 对应页的节点数可能为 0，读取前先用 `get_page_tree` 或 `switch_page` 访问目标页即可。
