# 发版与设计稿

## 推送即发版

`.github/workflows/sideload-release.yml` 监听 main 的 push。`app/build.gradle.kts` 里的 `versionName` 或 `versionCode` 相比推送前有变化时，工作流会构建签名的 APK，发布为 Pre-release，并附上 APK 和更新清单。

- 改版本号之前，先确认这次提交可以对外发布。
- 推送会带上本地 main 上所有未推送的提交，推送前用 `git log origin/main..main` 过一遍。
- 发版前在本地验证，不需要签名密钥：`./gradlew :app:testDebugUnitTest :app:assembleRelease`。签名配置只有在环境变量提供密钥文件和密码时才启用，本地产物是未签名的 APK。
- 模拟器验收用的是 debug 包。CI 产出的签名包与验收包来自同一个提交，但产物本身默认没有在设备上验证过，汇报时要说明这一点。

## 验证方法

- 视觉核对用导出截图做像素采样，不要只看一眼。把截图解码后按行或列取样，和规格对比位置与透明度，能发现「以为改了其实没生效」的问题。
- 模拟器是软件渲染（SwiftShader），帧率基线本身就是全掉帧，绝对值没有参考价值。比较性能要做 A/B：临时把改动 stash 掉构建旧版，看增量而不是绝对值。

## 设计稿

- 最新设计稿是 `design/Memao_v2.pen`。它在 pen.dev 里打开时，磁盘上的文件可能落后于编辑器，读取和修改都以编辑器里的实时状态为准，改完显式保存。直接改磁盘上的文件有被编辑器覆盖的风险。
- pen.dev 保存时会整体重写文件，包括升级格式版本和补全默认属性，所以 `git diff` 的行数远大于实际改动。查看真实改动时按节点 id 对比属性。
