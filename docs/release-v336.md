# HStudy v3.3.6 发布记录

> 状态：**进行中，未发布**。本文件先记录已落地的变更与本版必须如实披露的证据边界；版本号 3.3.6 / versionCode 30306 已在四处版本位点打好。

## 本版已落地的变更

- `80d3c57` 版本号 stamp：3.3.6 / 30306（四处版本位点，`check_release_version.py --tag v3.3.6` 通过）。
- `73f9e31` `composeApp/proguard-rules.pro` 增加 `-dontobfuscate`（保留 shrinking 与 optimisation）。收益是崩溃栈与 mapping 无需反混淆即可读；代价是发布包 APK 增大 1.14%（实测 11,637,544 B vs 基线 11,506,199 B）且约 1164 个应用类名对外可读。**已逐类审计确认应用内没有任何按名字反射/JNI/`@Keep`/类名分支的依赖**，故关掉重命名不改变行为。注意：它**不能**让 minified 包跑插桩测试（见下条披露的背景，v3.3.5 已用五组实验证明不可行）。
- 权限矩阵自动化：`PermissionMatrixTest`（4 条用例）+ `scripts/permission_matrix.py`（宿主驱动）。

## 披露项：权限矩阵的证据边界（本版新增，务必照实读）

### 1. v3.3.5 已发布证据只覆盖「双拒绝」态，不覆盖已授予态

实测（API 35 模拟器，2026-12-10）：`pm clear` 后跑完整个插桩套件，设备侧仍是
`POST_NOTIFICATIONS: granted=false` 且 `SCHEDULE_EXACT_ALARM: deny`——
**AndroidJUnitRunner 1.6.2 不会自动授予任何权限**。测试 APK 的全部 14 个 dex 里也找不到
`grant-all-permissions` / `prompt-all-permissions` 这类 runner 开关字符串。

因此 v3.3.5 的两轮 Test Lab debug 矩阵（Pixel 5/API 30 与 Pixel 8/API 34，各 230 项、0 失败）
是在**通知权限与精确闹钟双双拒绝**的状态下执行的。它们证明的是降级链路不崩、行为正确，
**不能**被读成「已授予态也已验证」。`docs/release-v335.md:47` 当时已把「API 31+ 权限实机矩阵」
列为未覆盖，所以不存在需要撤回的对外声明；本条是把该未覆盖项的**具体形态**写清楚。

### 2. 已授予态无法在插桩用例内部构造，这是平台约束而非实现偷懒

任何把「已授予能力」改成「拒绝」的动作，系统都会立刻杀掉持有它的进程，AMS 死因明确：

```
pm revoke <pkg> android.permission.POST_NOTIFICATIONS
  ActivityManager: Killing <pid>:com.hstudy.app (adj 0): permissions revoked
appops set <pkg> SCHEDULE_EXACT_ALARM deny
  ActivityManager: Killing <pid>:com.hstudy.app (adj 0): schedule_exact_alarm revoked
```

而插桩进程**就是**被测应用进程，所以在用例里翻自己的权限只会得到
`INSTRUMENTATION_RESULT: shortMsg=Process crashed.`（crash 缓冲为空、无 `FATAL EXCEPTION`，
属外部 kill）。方向相反的动作（grant / appops allow）不杀进程，但只测授予态等于没测降级态。

结论与落地方式：`PermissionMatrixTest` 对设备状态**完全只读**；矩阵由
`scripts/permission_matrix.py` 驱动——每腿先 `am force-stop`，在应用未运行时设好
`pm grant|revoke` 与 `appops set allow|deny`，再各起一次 `am instrument` 并用
`-e notificationState` / `-e exactAlarmState` 把期望态传给用例核对。驱动会用
`dumpsys package` 与 `appops get` 读回设备真实状态，**状态没真的改成就 SKIP，不允许伪报**。

### 3. Test Lab 只能覆盖默认腿

Firebase Test Lab 在「安装」与「运行」之间没有 adb 步骤，所以远程矩阵只能执行不传参的默认腿
（= 双拒绝态）。已授予态、以及 granted×deny / denied×allow 两个混合态，**必须由本地或 CI 上连着
adb 的设备跑 `scripts/permission_matrix.py` 补证**。这是本版有意保留的边界，不是遗漏。

### 4. 本版已取得的权限矩阵证据（本地 API 35 模拟器）

- 五条腿全部 `OK (4 tests)`：granted×allow、granted×deny、denied×allow、denied×deny、设备默认，
  每腿都带设备侧读回（`device notif=… exact=…`）与请求态一致。
- 反向探针证明断言有牙齿：设备实际 granted 时声明 `denied` → `AssertionError: driver requested denied`、
  `Tests run: 4, Failures: 1`；设备实际 allow 时声明 `deny` → `AssertionError: driver requested deny`、
  `Failures: 1`。
- 与既有套件共存：全量插桩 `OK (234 tests)`（原 230 + 新 4），运行期间除收尾的
  `stop com.hstudy.app due to finished inst` 外没有外因 kill。

## Test Lab 可达的矩阵腿（v3.3.6 新增）

「授予方向安全」是实测结论，不是假设（API 35 探针，2026-12-11）：起点 `granted=false` / `deny`，
在进程内执行 `pm grant` + `appops set … allow` 后得到 `OK (2 tests)`、运行期间无 kill、读回为
`granted=true` / `allow`。拒绝方向则必然杀进程（见上一节）。因此
`PermissionMatrixEscalationTest` 采用**只升不降**，四条腿全部可达：

| 腿 | 建立方式 | 可达性 |
|---|---|---|
| 设备默认（API 33+ 实测为 denied×deny） | 不动 | 任何设备 |
| denied×allow | `appops set … allow` | 任何 API 31+ 设备 |
| granted×allow | `pm grant` + `appops set … allow` | API 33+（通知权限自 33 起才是运行时权限） |
| granted×deny | `pm grant`，精确闹钟留在设备默认拒绝 | 仅 API 33+（31/32 上默认即 allow，够不到这条腿） |

每条腿**自带幂等的状态建立**，不依赖上一条腿留下的状态：Test Lab 用 Orchestrator 时每个用例起新进程，
开启 `clearPackageData` 时权限会被重置。**mode 缺省即 `chain`**：Test Lab 控制台没有插桩参数字段
（实测 2026-12-12：第 1/2 步、「其他选项」、设备选择弹窗都没有），不带参数的运行是常态，默认走 chain
才能让无参数全量跑覆盖三条腿；`-e mode notifOnly` 只用于 granted×deny，它与链式升级互斥，
只能在带 adb 的设备上跑（`scripts/permission_matrix.py --escalation`）。

本地验证（API 35，2026-12-11）：

- `mode=chain`：起点 `notif=false exact=default` → 终点 `notif=true exact=allow`；a1/a2/a3 三条执行、b1 跳过。
- `mode=notifOnly`：起点同上 → 终点 `notif=true exact=default`（精确闹钟未被触碰）；b1 一条执行。
- 宿主五腿回归全绿；全量套件 `OK (238 tests)`（原 230 + 只读矩阵 4 + 升级腿 4）。
- **默认 chain 的全量套件实测（2026-12-12，API 35）**：仍 `OK (238 tests)`（334 秒），4 条升级腿全部被处理
  （a1/a2/a3 真跑、b1 按 mode 跳过），运行期间除收尾的 `stop … due to finished inst` 外无外因 kill，
  终点 `granted=true` / `allow`——即升级权限没有破坏其它任何用例。这是把缺省 mode 定为 `chain` 的依据。
- **由此产生的新约束**：`a1` 断言的是设备默认态，同一台设备复跑前必须先复位
  （`pm clear` + `appops set … SCHEDULE_EXACT_ALARM default`；驱动脚本已做，Test Lab 每作业一台新设备天然满足）。
  未复位时 a1 会失败——那是断言在起作用，不是缺陷。

**取证方法提醒**：`am instrument` 对被 assumption 跳过的用例同样打印 `OK (N tests)`，
所以「全过」与「全跳过」在输出上无法区分。上面的结论一律以**设备状态读回**为准
（`dumpsys package` 的 `granted=` 与 `appops get` 的模式），不看 `OK` 行。

## 沿用 v3.3.5 的未覆盖项

iOS 真机原生运行时、TalkBack/Scanner 实机、GA4 DebugView 手工核对仍未覆盖；minified 包的插桩测试
在 v3.3.5 已被五组实验证明结构性不可行（AGP 把共享类从测试 dex 输入里剔除，R8 又会重命名/裁剪），
该面仍由 Robo 覆盖。权限矩阵的 API 31/33/34/35/36 腿现在可由 Test Lab 的两个矩阵覆盖（见上一节），
连着 adb 的设备跑 `scripts/permission_matrix.py` 仍是最直接的复核手段。
