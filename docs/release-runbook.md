# 发布执行清单（tag + GitHub Release）

`release.yml` 由 `push: tags: ['v*']` 触发，四个 job：verify → android-release + ios-release → publish。
GitHub Release 由工作流自己创建（`softprops/action-gh-release@v2`，`generate_release_notes: true`），
**不需要**手动 `gh release create`。

## 0. 打 tag 前必须为真

- 四处版本戳一致，且 `python3 scripts/check_release_version.py --tag vX.Y.Z` PASS（verify 会再跑一次）。
- 相关 PR 已合并到 main；tag 必须打在该 commit 上。
- 仓库变量 `TEST_LAB_EVIDENCE_URL`（API 30）与 `TEST_LAB_API34_EVIDENCE_URL`（API 34）已指向**本次**矩阵。

## 1. 证据清单必须在打 tag 之前入库

文件名：`docs/release/test-lab-evidence-v<major><minor><patch>.json`（例：`v3.3.5` → `test-lab-evidence-v335.json`）。
`release.yml` 用 `${GITHUB_REF_NAME//./}` 推导文件名，文件缺失时直接失败并提示文件名。

必需字段（15 个）与硬性取值：

- `commit`（40 位小写 SHA-1）、`apkSha256`（64 位小写 SHA-256）
- `matrixUrl` / `api34MatrixUrl`：HTTPS，host 必须是 `console.firebase.google.com`，path 必须能识别出一个矩阵
- `result` = `success`，`device` = `Pixel 5`，`apiLevel` = `30`，`locale` = `en_US`
- `api34Result` = `success`，`api34Device` = `Pixel 8`，`api34ApiLevel` = `34`，`api34Locale` = `en_US`
- `executedAt` / `api34ExecutedAt`：ISO-8601，**必须带时区**

绑定规则（`scripts/validate_test_lab_evidence.py`）：

- `commit` 必须等于 tag commit，或是其祖先且两者之间**只有 `docs/` 变更**。
- 被发布的 APK 内、由签名块覆盖的 `META-INF/version-control-info.textproto` 的 revision 必须等于 tag commit（出处自证）。
- `apkSha256` 与本次构建不一致只输出 NOTE，不判失败（CI 构建不是逐字节可复现）。
- 两个 matrix URL 必须与仓库变量**逐字相等**。

## 2. 顺序（不可颠倒）

1. 代码合并到 main → 记下代码 commit **C**。
2. 用 C 构建候选 APK，跑 Firebase Test Lab：Pixel 5/API 30/en_US 与 Pixel 8/API 34/en_US，
   要求 `RunWithOrchestrator true`、0 失败（预期跳过项除外）。
3. 提交清单（只改 `docs/`）→ commit **D**，其中 `manifest.commit = C`。
4. 更新两个仓库变量为新矩阵 URL。
5. 在 D 上打 tag 并推送：`git tag vX.Y.Z && git push origin vX.Y.Z`。
6. 工作流自动跑 verify → android-release + ios-release → publish，校验通过后创建 GitHub Release。

第 2 步与第 5 步之间不能插入非 `docs/` 变更，否则祖先规则会失败。

## 3. 常见失败与定位

- 清单缺失 → publish 直接失败，错误信息里带文件名。
- `commit` 与 tag commit 之间有非 docs 变更 → `delta ... touches non-docs paths`。
- 仓库变量仍是上一版矩阵 → `matrixUrl does not match TEST_LAB_EVIDENCE_URL`。
- APK revision ≠ tag commit → tag 不在构建该 APK 的 commit 上。

## 4. 本仓库的额外约束

- 站点 changelog 与 gh-pages 部署是独立步骤，不在 `release.yml` 内。
- 本地 `gh` token 只读：`gh pr merge` / `gh pr create` / `gh run rerun` 均被拒，需走 owner 浏览器会话。
- `release.yml` 引用 5 个 Android 签名 secret（keystore base64、口令、alias、key 口令、旧 debug keystore），
  均为仓库 secret，不得在会话或日志中出现其值。
