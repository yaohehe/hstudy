# P1-09 家长授权成功后退回角色选择页，深链路由被丢弃

- **编号**：P1-09（接 `docs/antigravity-post-v332-review.md` 的 P1-01～P1-08）
- **状态**：**OPEN（已立案，根因未定）**
- **首现**：2026-12-16，v3.3.6 导航整改复测期间（本地 API 35 模拟器）
- **发现途径**：`AndroidBackAndDeepLinkTest` 的 `awaitStage` 逐秒历史（`41cda6c`，PR #22）
- **影响面**：家长输入正确密码进入受保护页面这条链路。若发生在真机上，用户会看到自己**被送回角色选择页、密码门重新打开**，并且**通知/深链带来的目标页面丢失**（不是延迟到达，是根本没到）。

## 现场证据

同一失败在三个不同执行形态下给出**完全一致**的状态：类整体连跑、单跑该用例、
以及 warm 与 cold-recreation 两个不同用例。逐秒历史显示，30 秒窗口内状态**毫无变化**：

> **红率（2026-12-17 复测后更正）**：类连跑 **2/21**（首轮 2/11 + 复测 0/10）、单跑 **1/35**
> （首轮 1/10 + 复测 0/25）、时间线探针 **0/30**，合计 **3/76 ≈ 4%**。初稿写的「类连跑 2/11 ≈ 18%
> 比单跑更容易触发」**不成立**，那是小样本噪声；且该缺陷**无法按需复现**，继续盲跑的边际收益很低。

```
[warm parent authorization] parent_weekly_report should have been rendered —
timed out after 30013ms of 30000ms; cause: ComposeTimeoutException
history: +7105ms pendingRoute=null, roleSelect=true, passwordGate=true,
         wrongPasswordError=false, childHome=false, weeklyReport=false;
         +8118ms …(同上)…;
         … 每秒一条，字段完全相同 …
         +29399ms …(同上)…
```

关键在于**它前面的两步都通过了**：

1. `awaitGateNode(passwordGateTitle, absent = true)` —— 门确实关上过（`showPasswordGate = false` 已生效）；
2. `awaitRouteConsumed` —— `Platform.pendingRoute` 确实变过 `null`。

随后门**又出现**，且停留 30 秒不动。所以这不是"慢到超时"。

## 已排除的解释

| 假设 | 排除依据 |
|---|---|
| PBKDF2 太慢（600k 次迭代） | 隔离执行下从按下正确口令到「门关＝路由消费＝周报渲染」**恒定 17.9–19.2 秒**，且红的时候整个 30 秒状态不变；加大绑定只会掩盖 |
| 同进程内前后用例状态串扰 | 用 `-e class=…#parentDeepLink…` **单跑仍会红**（首轮 1/10；同进程只有这一条用例） |
| Activity 重建重置导航栈 | 时间线探针里活动身份 `act=` 全程一致，`isFinishing=false`、`state=RESUMED` |
| Compose 层级暂缺导致误报 | 该次是干净的 `timed out`，探针没抛异常；层级一直可读 |

## 与代码相容但**尚未证实**的候选机制

1. **`App.kt` 的「先消费、再判定」结构**。`composeApp/src/commonMain/kotlin/com/hstudy/app/App.kt:105-108`：

   ```kotlin
   val currentRole = roleOfRoute(currentRoute) ?: return@collect   // RoleSelect：不消费，直接返回
   val route = Platform.consumePendingRoute() ?: return@collect    // 已经消费
   if (NotificationRoutes.roleFor(route) == currentRole && route != currentRoute) {
       navigator.navigate(route)                                   // 不匹配就静默丢弃
   }
   ```

   一旦 `consumePendingRoute()` 与 `navigate()` 之间 `currentRoute` 变了（或角色判定不合），路由就
   **永久丢失**，没有任何回退路径。这与「路由已变 null、目标页从未出现」直接相容。
2. **门禁状态是组合实例私有的、不可保存的**。`AppNavGraph.kt:235` 与 `:284-286`：
   `showPasswordGate` 是 `remember { mutableStateOf(false) }`，成功分支里先 `showPasswordGate = false`
   再 `onEnterParent()`。若 `onEnterParent()` 之后角色写入未把 UI 带离 RoleSelect（或被别的写入回退），
   门重新为 true 需要额外的触发点——目前**没有证据**说明谁把它设回 true。
3. **存在第二个窗口/活动实例向语义树供节点**。冷启动深链用例会 `ActivityScenario.launch` 新实例；
   Compose 测试的语义树会合并所有已附着的层级。这能解释 `roleSelect=true` 与 `passwordGate=true`
   同时成立，但解释不了 `weeklyReport=false`（若活动实例里真到了周报页，节点应出现在合并树中）。

以上三条都还只是**候选**，不要把本文件读成已定位。

## 复现条件与边界

- 只在**本地 API 35 模拟器、不带 Orchestrator** 的连跑/单跑里出现，累计概率 **3/76 ≈ 4%**。
- 在 Firebase Test Lab 的**三个矩阵 × 两台设备**（Orchestrator 开启、逐用例新进程）上，这两条用例
  均为绿（含虚拟 API 33 的 237/237 全绿一轮）。因此**不能声称已在真机复现**，也不能据此判定
  「只是测试环境问题」。

## 下一步取证方案（按成本排序）

1. **等自动序列**：`41cda6c` 之后，任何一次红都会自带逐秒历史，包括 `pendingRoute` 从非 null 变
   null 的那一秒是否伴随 `roleSelect` 由 false 变 true——这一条就能把候选 1 与候选 2/3 分开。
2. **在消费点加一次性诊断**（不入库）：在 `App.kt` 的 `consumePendingRoute()` 前后打印
   `offeredRoute / currentRoute / currentRole / 是否进入 navigate`。只有第 1 步的序列不足以定因时才做。
3. **RED 回归**：定因后补一条「授权成功但角色写入被推迟/回退时，路由不得丢失」的用例；
   若结论是候选 1，修法是把 `navigate` 失败/不匹配时的路由**放回**而不是丢弃。

## 修复门槛

本项在关闭前必须满足：给出确定的因果链（而非"超时改大了"）、一条能稳定复现的 RED 用例、
以及 Test Lab 或真机上至少一次确认。在此之前，`docs/release-v336.md` 的未覆盖项必须保留对 P1-09 的引用。
