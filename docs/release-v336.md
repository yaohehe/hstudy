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

## 沿用 v3.3.5 的未覆盖项

iOS 真机原生运行时、TalkBack/Scanner 实机、GA4 DebugView 手工核对仍未覆盖；minified 包的插桩测试
在 v3.3.5 已被五组实验证明结构性不可行（AGP 把共享类从测试 dex 输入里剔除，R8 又会重命名/裁剪），
该面仍由 Robo 覆盖。API 31/33/34/35 的权限矩阵实机腿需要在连着 adb 的设备上跑
`scripts/permission_matrix.py`。
