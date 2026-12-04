# HStudy v3.3.4 稳定性整改验收报告

日期：2026-11-30  
基线：`305d49c969cc811dc7be35167647fcd0f544df70`  
工作树：`D:\game\hstudy-1\.worktrees\remediation-v334-stability`  
状态：**代码与 Test Lab 双端复测均按最终 `-FINAL2` 成套包转绿：API 30 `matrix-3v30t9wknkxpm`（230 项 / 0 失败 / Orchestrator 已确认生效）、API 34 `matrix-1zc0nawz5ng4t`（230 项 / 0 失败 / Orchestrator 已确认生效）；发布仍因 iOS、minified 真机与产物清单阻断**

## 1. 范围与结论

本批对应审查报告中的 P0/P1 稳定性、备份迁移、无障碍、生命周期、可观测性、R8 与发布闸门。NavigationBar/NavigationRail、孩子首页主线化、任务表单整合和广泛 IA 重构明确延后到 v3.4.0。

- 代码实现：B1–B4 完成；B5 的本地闸门、Pixel 5/API 30 云端复测和发布候选文档完成。
- 本地验证：441/441 单元测试通过，Debug APK、AndroidTest APK、lintDebug 通过；Release R8/lintVitalRelease 与 mapping 产物验证见发布交接。测试层修正后再次全量单测通过。
- 运行时验证：Firebase Test Lab `matrix-2hqdm59vwf7yv` Robo 1/1 通过（104 操作、4 Activity、43 屏幕）；`matrix-6qovt3lk0wu9a` instrumentation 222 通过、0 失败、1 个 release-only R8 smoke 按预期跳过，但该轮 app APK 为旧包 `f8e6aa08…`（223 项），不覆盖最终构建，自 2026-12-02 起由 -FINAL2 复跑 `matrix-3v30t9wknkxpm` 取代（230 项、229 通过、0 失败、1 预期跳过，提交后与完成后两次读回 `RunWithOrchestrator true`）。首轮 `matrix-3hf0idcki879a` 的 R8 debug 断言已修正，性能门限首轮失败在相同 app APK 上未复现。API 34 instrumentation 经四轮失败点收口后由 `matrix-1zc0nawz5ng4t` 转绿（230 项、228 通过、0 失败、2 预期跳过，`RunWithOrchestrator true`）。
- 发布结论：整改批次已按用户授权提交为 `remediation/v334-stability` 上的 `78ae22b`（119 files, +5567/-489，后续文档修正 `a7acc47`/`a937a3b`）并推送，PR #9 已于 2026-12-02 22:55（UTC+8）合并为 `e9cf1da`；首个 `v3.3.4` tag 打在该 commit 后 `ios-release` 真编译失败（平台泄漏三处，返工 `9a3f434`/`0d91697` 已快进落 main），tag 待 iOS CI 转绿后重打，GitHub Release 与站点部署仍未执行。iOS 原生运行时、minified 真机、mapping 上传与最终签名 APK 证据仍缺失，工作流继续失败关闭。

## 2. 整改内容

### B1：P0 稳定性

- `AppNavigatorSaver` 保存并恢复有序返回栈。
- `FileRequestStore` 以文件系统持久化相机/文件请求与结果，支持重复完成保护、TTL 清理和进程重建后读取。
- 相机与文件选择器 Activity 不再依赖静态回调；请求 ID 通过 intent 与 instance state 传递。
- 移除 `USE_EXACT_ALARM`，保留 `SCHEDULE_EXACT_ALARM`；新增权限状态卡、系统设置跳转与未授权降级。
- 周报周起点固定星期一，消除 Locale.CHINA 周起点漂移。
- 番茄钟新增一次性完成提醒，并在暂停、停止、替换、完成或会话为空时取消。
- 增加关键业务 instrumentation，覆盖密码门、审批入账、拍照与备份路径。
- 家长密码门不再把 600k 次 PBKDF2 放在 `dataStore.edit` 内：改为读快照 → actor 外校验 → 仅旧明文按 CAS 条件写回（快照失效即 fail-closed）。`Mutex.tryLock` 使并发第二次校验直接拒绝而不是追加一轮哈希，慢机上不再把整偏好文件锁在 actor 里。

### B2：备份与迁移

- 设置页提供备份导出、文件导入、分享结果状态和恢复完成遮罩。
- 导入保持“校验/暂存 → 用户确认 → 恢复”两阶段，不直接覆盖实时数据库。
- 迁移前备份执行 `wal_checkpoint(TRUNCATE)`；失败时跳过备份，避免复制不一致主库。

### B3：无障碍与 UI

- 修复标题字阶倒挂；增加通过 AA 对比度测试的 warning token。
- 自定义点击区和任务/语言筛选 chip 满足 48dp 最小触控尺寸。
- 角色选择装饰星星从文本 emoji 改为 Canvas，装饰书本从无障碍树移除；针对原始低对比度金色样本和 13dp 候选进行修复。
- 番茄钟圆环提供进度、阶段、剩余时间语义；趋势图和学习树提供本地化摘要。
- Android/iOS 读取系统减弱动态效果偏好；关闭无限漂浮、呼吸缩放、庆祝旋转与撒花。
- 孩子首页使用生命周期感知 Flow、日期键化查询/副作用和稳定列表 key；错题预测日历锚定注入时间。
- 设置页删除过时翻译提示，显示 `3.3.4 (30304)` 并提供本地隐私说明。
- 密码门校验期间禁用「确定」并在按钮内显示进行态（未新增文案），消除低端机上"点了没反应"的不可见等待与连点放大。

### B4：可观测性与 R8

- Crashlytics、Performance、Analytics 共用“分享使用数据”偏好；Android manifest 与 iOS 启动默认关闭采集。
- 非致命异常移除消息、cause、路径、URI 和外部堆栈，仅保留白名单标签与应用堆栈。
- Performance trace 限制为 `app_start`、`child_home`、`task_list`、`backup_restore`；孩子首页/任务页和备份/同步失败已接线。
- Release 启用 R8/资源压缩，使用定向 keep 规则；Crashlytics mapping 上传为 CI 默认行为。

### B5：复测与发布闸门

- Test Lab 清单校验 commit、APK SHA-256、矩阵 URL、设备/API/locale、成功结果和执行时间。
- 秘密扫描遍历全部 Git blob（含不可达对象），只输出模式、路径和对象 SHA。
- Release 工作流在发布前执行秘密扫描、Test Lab 清单校验、mapping 存在性与 SHA-256 校验。
- 本地 API 35 模拟器（AVD `hstudy_api35`）复跑受影响 instrumentation：13 项与 24 项两轮均 0 失败，逐用例耗时与原始 XML 见 `.verify-v334/testlab/local-emulator-api35-rerun.md`、`local-api35-run3-test-result.xml`、`local-api35-password-gate-test-result.xml`。此前"本地无运行环境"记录已失效（原因是 API 35 镜像缺 `system.img`/`userdata.img`，改挂 `google_apis` 变体后可用）。
- 已执行真实 Pixel 5/API 30/en-US Robo 与 app+instrumentation 矩阵；未创建伪造的 Test Lab 清单。最终清单仍需绑定最终提交 SHA 与签名 APK 哈希，发布保持阻断。

## 3. 验证证据

| 验证 | 结果 | 证据 |
|---|---|---|
| 单元测试 | **441/441，0 failure/error/skipped** | `.verify-v334/b5-final-unit-tests.txt`、`.verify-v334/b5-final-unit-test-summary.txt` |
| Debug APK | PASS | `.verify-v334/b5-debug-regression.txt` |
| AndroidTest APK 编译 | PASS | `.verify-v334/b5-debug-regression.txt` |
| lintDebug | PASS | `.verify-v334/b5-debug-regression.txt` |
| Release R8 + lintVitalRelease | PASS（本地排除网络 mapping 上传） | `.verify-v334/b4-r8-release-build-local.txt` |
| Minified Test Lab app + release instrumentation 构建 | PASS；`-PtestLabRelease`，APK v2 签名验证通过，mapping 生成；运行时矩阵待执行 | `.verify-v334/testlab/minified-release-build.md` |
| Crashlytics mapping 上传 | ENVIRONMENT_BLOCKED：符号端点连接超时 | `.verify-v334/b4-r8-release-build.txt` |
| Diagnostics 隐私/净化 | PASS | `.verify-v334/b4-diagnostics-red.txt`、`.verify-v334/b3-b4-focused-green.txt` |
| 对比度/字阶/减弱动效/语义源码 | PASS | `.verify-v334/b3-accessibility-settings-green.txt` |
| R8 配置自测 | PASS | `.verify-v334/b4-r8-red.txt`、`.verify-v334/b4-r8-green.txt` |
| Test Lab 校验器自测 | PASS | `.verify-v334/b5-evidence-red.txt`、`.verify-v334/b5-evidence-green.txt` |
| 当前 Firebase Console 矩阵 URL 兼容 | PASS；当前 histories/matrices 与旧版 matrix URL 均接受，精确 URL 匹配保留 | `.verify-v334/b5-testlab-current-url-red.txt`、`.verify-v334/b5-testlab-current-url-green.txt` |
| 秘密扫描自测 | PASS | `.verify-v334/b5-secret-red.txt`、`.verify-v334/b5-secret-green.txt` |
| 全 Git 历史秘密扫描 | PASS，0 findings | `.verify-v334/b5-secret-full-history.txt` |
| analytics/i18n/版本/duplicate-API 闸门 | PASS | `.verify-v334/b5-static-gates*.txt`、`.verify-v334/b5-i18n-template*.txt` |
| Android instrumentation 运行时（历史轮） | PASS：Pixel 5/API 30/en-US，222 通过、0 失败、1 预期跳过；app APK 为旧包 `f8e6aa08…`/223 项，不覆盖最终构建，由下方 -FINAL2 轮取代 | `.verify-v334/testlab/instrumentation-matrix-6qovt3lk0wu9a.md`、`.verify-v334/testlab/instrumentation-matrix-6qovt3lk0wu9a-success.png` |
| API 34 首轮 instrumentation | FAIL：Pixel 8/API 34，220 通过、1 深链超时、2 跳过；失败视频/logcat 已归档 | `.verify-v334/testlab/instrumentation-api34-matrix-37y3k1oq423w6.md` |
| API 34 旧 APK 复测 | INVALID：221 通过、0 失败、2 跳过，但新测试缺失且 Orchestrator=false | `.verify-v334/testlab/instrumentation-api34-matrix-39bqrznq74xby.md` |
| API 34 最终 instrumentation | FAIL：225 项中 218 通过、5 失败、2 跳过；两个新运行时配置测试通过，深链与 teardown 失败，Orchestrator 未激活 | `.verify-v334/testlab/instrumentation-api34-matrix-1jpj0nhnon6zt.md` |
| API 34 导航诊断 | FAIL：`matrix-2ka283vyjb6vv`，219 通过、4 个 teardown 失败、2 跳过；cold-recreation 深链、暗色/1.5x 测试通过，Orchestrator=true | `.verify-v334/testlab/instrumentation-api34-matrix-2ka283vyjb6vv.md` |
| API 34 final-candidate | FAIL：`matrix-3b814nzitsxkn`，225 项中 219 通过、4 失败、2 跳过；3 个 teardown 失败、1 个 helper 竞态 | `.verify-v334/testlab/instrumentation-api34-matrix-3b814nzitsxkn.md` |
| API 34 PendingIntent 复测 | FAIL：`matrix-9snkuevhm3kja`，225 项中 218 通过、5 失败、2 跳过；Orchestrator=true，cold-recreation/暗色/1.5x 通过；PendingIntent 生命周期干扰、根返回竞态与路由消费超时 | `.verify-v334/testlab/instrumentation-api34-matrix-9snkuevhm3kja.md` |
| API 34 lifecycle-cleanup 复测 | FAIL：`matrix-27rnrmvzvetpx`，225 项中 220 通过、3 失败、2 跳过；warm-intent teardown 已解决，剩根返回销毁竞态、Compose teardown 竞态与夹具启动顺序 | `.verify-v334/testlab/instrumentation-api34-matrix-27rnrmvzvetpx.md` |
| API 34 pre-launch fixture 复测 | FAIL：`matrix-i40z1kekrleva`，227 项中 221 通过、4 失败、2 跳过；Orchestrator=true，根返回/返回栈/warm 存储通过；权限夹具、设置回退与 2 个深链用例失败 | `.verify-v334/testlab/instrumentation-api34-matrix-i40z1kekrleva.md` |
| API 34 settings-fallback 复测 | FAIL：`matrix-2bqexx7pjotom`，227 项中 221 通过、4 失败、2 跳过；`RunWithOrchestrator true`；2 个权限用例试图观察另一进程的 Settings、1 个深链断言读取已被 helper 还原的 `activity.intent`、1 个交接检查点竞态 | `.verify-v334/testlab/instrumentation-api34-matrix-2bqexx7pjotom.md` |
| API 34 密码门修复复测 | FAIL：`matrix-awpmjkhk5c6ma`，230 项中 227 通过、1 失败、2 跳过；前四轮失败点全部转绿；运行属性 `RunWithOrchestrator false`（向导复选框默认未勾选）且超时 20 分钟，故不作为发布证据 | `.verify-v334/testlab/instrumentation-api34-matrix-awpmjkhk5c6ma.md` |
| **API 34 最终 instrumentation** | **PASS：`matrix-1zc0nawz5ng4t`（2026-12-01 22:20），230 项、228 通过、0 失败、2 预期跳过；Pixel 8 / API 34 / en_US / 纵向 / 30 分钟；运行属性确认 `RunWithOrchestrator true`；APK 成套 `-FINAL2`** | `.verify-v334/testlab/instrumentation-api34-matrix-1zc0nawz5ng4t.md` |
| **API 30 最终 instrumentation** | **PASS：`matrix-3v30t9wknkxpm`（2026-12-02 07:24 用户手动提交），230 项、229 通过、0 失败、1 预期跳过（仅 `R8ReleaseSmokeTest`；`ListFlowBenchmarkTest` 在参考机真跑）；Pixel 5 / API 30 / en_US / 纵向 / 30 分钟；运行属性提交后与完成后两次确认 `RunWithOrchestrator true`；APK 成套 `-FINAL2`，与 API 34 绿灯轮同哈希** | `.verify-v334/testlab/instrumentation-api30-matrix-3v30t9wknkxpm.md` |
| 原始 Test Lab 产物归档 | PASS：API 30 历史轮 XML/logcat/视频；API 30 -FINAL2 轮 XML（domSnapshot 重建口径，见证据文档，logcat/视频留 GCS）；Robo actions/crawlscript/logcat/代表截图；API 34 失败轮视频/logcat 与最终轮 XML/logcat | `.verify-v334/testlab/summary.md` |
| Robo 运行时 | PASS：Pixel 5/API 30/en-US，1/1 设备通过 | `.verify-v334/testlab/robo-matrix-2hqdm59vwf7yv.md`、`.verify-v334/testlab/robo-matrix-2hqdm59vwf7yv-success.png` |
| iOS/macOS 运行时 | ENVIRONMENT_BLOCKED；Windows 上三个 compile/cinterop/KSP 任务均为 `SKIPPED`，Gradle exit 0 不算编译证据 | `.verify-v334/b5-ios-compile.txt` |

R-01–R-13 的逐项 RED/GREEN 与残余状态见 `.verify-v334/evidence-ledger.md`，无 `PENDING` 行。

## 4. 自审结果

按最终代码审查清单对全量变更进行只读自审；用户要求当前会话内联执行，因此**未派生子代理，也未进行独立审查**。

### Strengths

- 隐私默认关闭与“偏好读取后启用”的顺序在双端都明确。
- 请求持久化、异常净化、备份回滚与发布证据校验均有可执行测试。
- 运行时阻塞未被编译成功替代，逐项保留为 `ENVIRONMENT_BLOCKED`。

### 已修复问题

- Lifecycle API 需要显式 `Lifecycle`：新增共享 local 并接入 Android Activity/iOS 前后台通知。
- Crashlytics 插件 marker 坐标错误：改用官方 `com.google.firebase:firebase-crashlytics-gradle`。
- 备份信封是嵌套私有类：keep 规则与 R8 smoke 类名改为 `BackupHelper$DbBackupEnvelope`。
- AndroidDiagnostics privacy test 缺少 `InstrumentationRegistry` import。
- 原始无障碍截图定位到装饰星星与紧凑筛选候选：改为 Canvas 并加 48dp 触控区。

### Open issues

- **Critical：无。**
- **Important：本批无未修复代码缺陷。** 合并后由 `ios-release` 暴露的三处 commonMain/iosMain 平台泄漏（`Throwable.stackTrace`、`System::currentTimeMillis`、`platform.UIKit.UIAccessibility`）已在 `9a3f434`/`0d91697` 修复，第三轮 CI 证实 Kotlin iOS 三目标编译通过；同轮新暴露的 `FirebaseDiagnosticsBridge.swift` 两处 Swift 编译错误（`KotlinThrowable as NSError`、`Performance.trace` 缺 `name:` 标签）已按 tag-only NSError 方案修复（第五轮 CI 证编译通过并精确化了标签修法）并补了静态闸门。iOS 全链（含 Xcode 模拟器构建）验证仍以修复后 main HEAD 的下一轮 iOS Build 结果为准。Pixel 5/API 30 真实 Test Lab 已按最终 -FINAL2 包通过（`matrix-3v30t9wknkxpm`，230 项、0 失败、`RunWithOrchestrator true`）；API 34 亦已转绿（`matrix-1zc0nawz5ng4t`）；iOS 原生运行时、minified 真机、mapping 上传和最终签名 APK 仍是发布阻断证据，不是可用编译结果替代的事项。
- Minor：现有 Compose/Material 弃用警告仍在；本批不做无关 API 迁移。

### Assessment

**Ready to merge/publish：No（暂时）。** 整改代码（`78ae22b` + 文档修正）已经 PR #9 合并为 `e9cf1da`，但
合并发生在 iOS 腿两次 macOS 容量取消、从未真实编译验证之后，首个 `v3.3.4` tag 的 `ios-release` 随即以真
编译失败回证（commonMain/iosMain 平台泄漏三处，两轮返工修复为 `9a3f434`/`0d91697`，均已落 main）。本地代码、
静态验证（含新增平台泄漏闸门）、Pixel 5/API 30（`matrix-3v30t9wknkxpm`）与 Pixel 8/API 34（`matrix-1zc0nawz5ng4t`）
Test Lab 均已按最终 -FINAL2 包通过。tag 重打与发布仍待 iOS Build 在 main 上转绿；发布还缺 iOS 原生运行时、
minified 真机、mapping 上传与最终签名 APK 证据。后续 tag/Release/部署按用户已授权的发布链顺序执行。

## 5. 环境阻塞与后续复测

1. **Android 真机/Test Lab**：Pixel 5/API 30/en-US Robo 与 app+instrumentation 已完成并通过；API 30 最终 -FINAL2
   轮 `matrix-3v30t9wknkxpm`（2026-12-02 07:24 用户手动提交）230 项、229 通过、0 失败、1 预期跳过，运行属性
   提交后与完成后两次确认 `RunWithOrchestrator true`，取代旧包历史轮 `matrix-6qovt3lk0wu9a`；Pixel 8/API 34/en-US
   instrumentation 经 `matrix-3b814nzitsxkn`→`matrix-9snkuevhm3kja`→`matrix-27rnrmvzvetpx`→`matrix-i40z1kekrleva`→
   `matrix-2bqexx7pjotom`→`matrix-awpmjkhk5c6ma` 六轮逐条根因收口，最终由 `matrix-1zc0nawz5ng4t` 转绿
   （230 项、228 通过、0 失败、2 预期跳过，运行属性 `RunWithOrchestrator true`，30 分钟超时）。
   进程死亡、真实相机/文件、备份 UI 端到端、实际通知点击及 minified R8 smoke 仍需执行。
2. **iOS/macOS CI**：三个 Kotlin iOS target、framework link、Xcode 模拟器构建与 liveness smoke；验证 Crashlytics/Performance Swift 桥、减弱动态效果和前后台 lifecycle。
3. **Crashlytics mapping**：在可访问符号端点的 CI 环境执行默认上传，并在控制台确认 mapping 与 release build 对应。
4. **证据清单**：真实矩阵完成后生成 `docs/release/test-lab-evidence-v334.json`，填入最终 commit 与 APK SHA-256；不得使用合成值。
5. **授权门**：复测全部通过后，才可请求 commit → push → PR → 双 CI → merge → tag → GitHub Release → 可选网站部署的明确授权。

## 6. 发布候选

发布说明见 `docs/release-v334.md`；APK/mapping/权限/签名/哈希与发布全过程台账见本地证据目录 `.verify-v334/release/handoff.md`（gitignored）。截至 2026-12-03 已执行的共享状态操作：push `remediation/v334-stability`、PR #9 合并（`e9cf1da`）、首个 tag `v3.3.4`（指向 iOS 编译失败的 `e9cf1da`，后移除重打）、修复快进落 main（`9a3f434`、`0d91697`）。
2026-12-04 定稿：iOS 第七轮 run `47144235125`（@`4f13829`）全绿后 tag 演进至 `eeb6961`（C1 证据闸门：签名块内 version-control-info revision == tag commit 自证出处；manifest 走祖先+仅 docs 增量；apkSha256 漂移记 NOTE），发布 run `47226333054` 四 job 全绿，GitHub Release `v3.3.4` 已创建（signed.apk `a253b66d…`、mapping.txt `5c1810ff…`、ios-simulator zip `a3baf22a…`）。gh-pages changelog 部署另行执行。
