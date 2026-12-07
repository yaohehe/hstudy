# HStudy v3.3.4 发布说明（已发布，2026-12-04）

> 本版本已于 **2026-12-04** 正式发布。tag `v3.3.4`（对象 `83736c9`）peel 到 commit `eeb6961`，与 main 同点；发布流水线 run `47226333054` 四 job（verify / android-release / ios-release / publish）全绿，GitHub Release `v3.3.4` 已创建，资产：
> `HStudy-v3.3.4-signed.apk` SHA-256 `a253b66dfede9ed5c7c72c6bc1a5f83336bbc20115a2a2c7893c1bfba65954e2`（v2+v3 签名；APK 内 `META-INF/version-control-info.textproto` 的 revision == `eeb6961`，签名块覆盖，出处自证）、`mapping.txt` SHA-256 `5c1810ff872bddc8732f134c102a991320993002564b9eadc85d6dd7ee13c14e`、`HStudy-v3.3.4-ios-simulator-unsigned.zip` SHA-256 `a3baf22aaad301f79b6d80c0e6d4e9259a0d646e7b952a194ed99d9084ee880a`。
> 过程如实记录：整改批次 `78ae22b`（文档修正 `a7acc47`/`a937a3b`）经 PR #9 于 2026-12-02 22:55（UTC+8）合并为 `e9cf1da`，首个 `v3.3.4` tag 打在该 commit 上；该 tag 的 `ios-release` **真编译失败**（commonMain/iosMain 平台泄漏，见「iOS 编译返工」节）。需要如实记录：PR #9 的 iOS 腿此前两次均因 macOS runner 容量取消而未跑，合并是在 iOS 编译未验证的情况下发生的。修复 `9a3f434`/`0d91697` 等于 2026-12-03 快进落 main；iOS 第七轮 run `47144235125`（@`4f13829`）全步骤绿（含模拟器安装-启动-liveness smoke），tag 经 `4f13829`→`d098515`→`eeb6961` 演进到 C1 证据闸门定稿（见「发布加固」节）。Pixel 5/API 30 与 Pixel 8/API 34 Test Lab 均已按最终 `-FINAL2` 成套包通过（API 30：`matrix-3v30t9wknkxpm`，230 项、229 通过、0 失败、1 预期跳过；API 34：`matrix-1zc0nawz5ng4t`，230 项、228 通过、0 失败、2 预期跳过；两轮 app/test APK 哈希相同，运行属性均 `RunWithOrchestrator true`）。
> 残余（已披露，不随本发布关闭）：iOS 真机原生运行时、minified 真机流程、TalkBack/Scanner/API 31+ 权限实机矩阵、GA4 DebugView 手工核对。

## 稳定性

- 导航返回栈使用 `rememberSaveable`，支持 Android Activity 重建恢复。
- 相机与文件选择器改为持久化请求 ID，结果跨 Activity/进程恢复且只消费一次。
- 移除 `USE_EXACT_ALARM`，保留 `SCHEDULE_EXACT_ALARM`；设置页可检查通知/精确闹钟权限并跳转系统设置，未授权时提醒降级。
- 周报周起点固定为星期一，修复 Locale.CHINA 下的周起点漂移。
- 番茄钟增加一次性完成提醒；暂停、停止、替换和完成时取消提醒。
- 孩子首页改为生命周期感知收集、日期键化 Flow/副作用与稳定列表 key，修复跨午夜不刷新和错题预测日期偏移。

## 备份与迁移

- 设置页提供备份文件导出、文件导入和明确的分享结果状态。
- iOS/手动恢复成功后显示不可关闭的完成遮罩，避免在旧数据库句柄上继续操作。
- 迁移前安全备份先执行 WAL checkpoint；checkpoint 失败时跳过复制，避免生成不一致快照。

## 无障碍与界面

- 修复标题字阶倒挂，增加 AA 对比度 warning token。
- 自定义点击区与任务/语言筛选 chip 满足 48dp 最小触控尺寸。
- 角色选择装饰星星改为 Canvas，避免作为低对比度文本被扫描；装饰书本不进入无障碍树。
- 番茄钟圆环暴露进度、阶段和剩余时间语义；趋势图与学习树提供本地化摘要。
- 支持 Android/iOS 系统“减弱动态效果”，关闭无限漂浮、呼吸缩放、庆祝旋转与撒花。
- 设置页删除过时翻译提示，显示实际版本号并提供本地隐私说明。

## 可观测性与隐私

- Crashlytics、Performance 与 Analytics 共用“分享使用数据”开关。
- Android manifest 与 iOS 启动阶段默认关闭 Firebase 采集，偏好读取后再启用。
- 非致命异常只保留白名单标签和 `com.hstudy.app` 堆栈；消息、cause、路径、URI 与外部堆栈全部移除。
- Performance trace 仅允许 `app_start`、`child_home`、`task_list`、`backup_restore`。

## iOS 编译返工（同一根因：iOS 腿在合并前从未真实验证）

- Android 代码迁入 KMP 共享源码集时，四处平台专属符号泄漏进去。Android 腿全绿，只有 macOS runner 上的
  Kotlin/Native 与 Xcode 编译能抓到，而该验证在 PR 上因容量取消两次缺席，导致首个 tag 才暴露：
  1. `commonMain` `DiagnosticsReporter.kt` 读写 `Throwable.stackTrace`（JVM 上可读写，K/N 上是 private
     `NativePtrArray`）→ 抽出 `internal expect fun sanitizeNonFatal`，androidMain actual 保留帧白名单过滤，
     iosMain actual 只产 tag-only `IllegalStateException`（修复 commit `9a3f434`）。
  2. `commonMain` `FileRequestStore.kt` 默认时钟使用 JVM-only `System::currentTimeMillis` → 改为
     `{ Clock.System.now().toEpochMilliseconds() }`（修复 commit `0d91697`）。
  3. `iosMain` `IosReduceMotion.kt` 引用绑定中不存在的 `platform.UIKit.UIAccessibility` 类型 → 改用
     UIKit 的 C 函数 `UIAccessibilityIsReduceMotionEnabled()`（修复 commit `0d91697`）。
  4. `iosApp` `FirebaseDiagnosticsBridge.swift` 的 Swift 编译错误（`KotlinThrowable as NSError` 无此
     转换、`Performance.trace` 调用缺 `name:` 标签）→ non-fatal 改为只用白名单 tag 现造
     `NSError(domain: "com.hstudy.diagnostics")`，不再触碰 throwable（该修法已被第五轮 CI 编译验证）；
     trace 调用先补 `name:` 标签、第六轮 CI 再证明该 SDK 版本返回 `Trace?`，最终以 `guard let` 解包收口。
     首次修标签时曾把报错「missing argument label 'name:'」误读成 ObjC 风格 `withName:`，多耗一轮 macOS
     排队，两处修法均以 CI 全量日志原文为准。
     该文件系 v3.3.4 整改新增（Swift delegate 桥），随第三轮 CI 的 Xcode 步骤首次被编译才暴露。
- 返工的过程性成因：第一轮 CI 日志只截取了前 40 行，commonMain 报错会中止编译、把 iosMain 的错误挡在
  其后，因此一轮只修掉一处；第二轮起改为一次取全全部编译错误行、全量静态扫描 commonMain/iosMain 的
  JVM-only 符号并核对同轮其余源码集/桥文件，第 2、3 处与第 4 处才分别收口。
- 防回归：新增静态闸门 `scripts/check_platform_leaks.py`（含 35 例自测
  `scripts/tests/check_platform_leaks_selftest.py`），剥离注释/字符串后文本扫描已知 JVM-only 符号与不存在
  的 UIKit 绑定类型，已登记进 `android.yml` 与 `release.yml` 的 verify，作为阻塞项；该类泄漏此后不再依赖
  macOS 容量恰好可用才能发现。闸门覆盖 `commonMain`/`commonTest`/`iosMain` 三个源码集——`commonTest`
  是后续补上的：`Throwable.stackTrace` 那一轮同时存在于 commonMain 实现与 commonTest 夹具
  （`stackTrace = arrayOf(...)`），只扫 commonMain 时夹具留在树中闸门仍打印 OK。
- 验证边界：Kotlin/Native 与 Xcode 均无法在 Windows 本地跑。第三轮 CI（run `47121956961`，headSha
  `0d91697`）已证明第 1–3 处修复生效（`Compile Kotlin for all iOS targets` 通过，全量日志 0 条 Kotlin
  `e:` 错误）；第五轮 CI（run `47130891181`，headSha `0c3302b`，经 owner 会话 workflow_dispatch 补跑，
  前一轮 push 触发者为 macOS 容量取消）证明 non-fatal 的 tag-only `NSError` 修法编译通过、并暴露 trace
  标签误读；第六轮 CI 暴露该 SDK 版本 `trace(name:)` 返回 `Trace?` 需 `guard let` 解包，修复后第七轮 CI
  （run `47144235125`，headSha `4f13829`）全步骤绿——`Compile Kotlin for all iOS targets`、模拟器构建、
  install+launch+liveness smoke 全部通过，四处泄漏至此收口；该结果随 tag 演进继续作为发布证据链一环。

## 发布加固

- Release 启用 R8 与资源压缩，保留 Room、序列化、备份信封和 Firebase 所需规则。
- 新增 `-PtestLabRelease`，用于构建 minified app 与匹配的 release instrumentation；该开关仅在无发布密钥时使用 debug 签名供 Test Lab 安装，正常发布签名不受影响。
- Crashlytics 插件上传 mapping；发布工作流校验 mapping 产物并记录 SHA-256。
- Test Lab 证据 manifest 随 tag commit 入库，`commit` 字段绑定其父代码 commit（祖先 + 仅 `docs/**` 增量校验）；APK 出处由**签名块覆盖的 `version-control-info` git revision 与 tag commit 等值**自证。AGP 会把 git revision 嵌进 APK，且 v3.3.4 pass1/pass2 实测两轮同代码构建的 `resources.arsc` 有 1626 字节级联漂移——「预录哈希 ↔ 重建哈希」等值在跨 commit 与同 commit 两个维度都不成立，故 `apkSha256` 仅作参考构建记录，重建差异输出为显式 NOTE 而非判据（旧版本文档「APK 不嵌 git SHA」的表述已被证伪并更正）。发布工作流同时要求 `TEST_LAB_EVIDENCE_URL` 与 `TEST_LAB_API34_EVIDENCE_URL` 与 manifest 两 URL 逐字相等。
- 发布前扫描全部 Git blob（含不可达历史对象）中的常见令牌与私钥，输出仅包含模式、路径和对象 SHA。

## 验证与已知限制

- 本地验证：441/441 单元测试、Debug APK、AndroidTest APK、lintDebug、lintVitalRelease、静态/i18n/版本闸门与 R8 配置自测通过；iOS 返工后复跑为 445 项 0 失败 0 错误（`:composeApp:testDebugUnitTest :compileDebugKotlinAndroid` BUILD SUCCESSFUL，含新增平台中立项与 androidMain 帧过滤项）；结果见 `docs/acceptance-v334-stability-remediation.md` 和 `.verify-v334/evidence-ledger.md`。
- Firebase Test Lab Pixel 5/API 30/en-US：Robo 1/1 通过；instrumentation 首轮（历史包）`matrix-6qovt3lk0wu9a` 222 通过、0 失败、1 个 release-only R8 smoke 预期跳过，但其 app APK 为旧包 `f8e6aa08…`（223 项），不覆盖最终构建；-FINAL2 复跑 `matrix-3v30t9wknkxpm`（2026-12-02 07:24 用户手动提交）**230 项、229 通过、0 失败、1 预期跳过（仅 `R8ReleaseSmokeTest`；`ListFlowBenchmarkTest` 恰在 Pixel 5/API 30 参考机真跑）且提交后与完成后两次读回 `RunWithOrchestrator true`**，取代历史轮作为 API 30 发布证据。API 34 经七轮逐条收口：`matrix-3b814nzitsxkn` 219/4、`matrix-9snkuevhm3kja` 218/5、`matrix-27rnrmvzvetpx` 220/3、`matrix-i40z1kekrleva` 221/4、`matrix-2bqexx7pjotom` 221/4、`matrix-awpmjkhk5c6ma` 227/1（该轮 `RunWithOrchestrator false`，不作发布证据），最终 `matrix-1zc0nawz5ng4t` **230 项、228 通过、0 失败、2 预期跳过且 `RunWithOrchestrator true`**。失败根因分别为跨进程 Settings 观察、陈旧 `activity.intent` 断言、通知交接检查点竞态、600k PBKDF2 占用 DataStore actor、跨 Flow 立即断言；原始 JUnit XML 与 0 号/226 号用例 logcat 已归档在本地证据目录。TalkBack、Scanner、API 31+ 权限实机与 minified 真机流程仍需补充矩阵。
- Windows 无法完成 macOS/Xcode/iOS 原生运行时验证；iOS 三目标编译、模拟器构建和 liveness smoke 由 macOS CI 执行。首版 `78ae22b` 落地时该 CI 腿尚未跑通即被合并打 tag，`ios-release` 随即以真编译失败回证（见「iOS 编译返工」节）；`iOS Build` 的容量取消属基础设施问题，既不等于失败、也不得记为绿灯。
- 本地 Crashlytics mapping 上传受 `firebasecrashlyticssymbols.googleapis.com:443` 连接超时阻塞；本地 Release 验证排除该网络任务，CI 仍默认启用上传。
- v3.3.4 Pixel 5/API 30 真实矩阵已完成（`matrix-3v30t9wknkxpm`，-FINAL2 成套包；历史轮 `matrix-6qovt3lk0wu9a` 跑旧包 `f8e6aa08…`/223 项，已被取代）；`docs/release/test-lab-evidence-v334.json` 按上文 build-commit 绑定填写（含签名 APK SHA-256），发布工作流继续失败关闭。原 `--commit "$GITHUB_SHA"` 等值校验在「manifest 与自身 commit 同处一 commit」下自引用不可满足，已改为祖先+文档增量校验（`scripts/validate_test_lab_evidence.py`，自测覆盖 git 图四种形态）。

## 延后到 v3.4.0

NavigationBar/NavigationRail、孩子首页“今日 + 单一主操作”、任务表单整合与更大范围信息架构调整不在本版本范围内。
