# -*- coding: utf-8 -*-
"""commonMain/commonTest/iosMain 平台泄漏静态闸门（v3.3.4）。

教义与 i18n/analytics 闸门一致：恒红的闸门不会被读，所以这道闸门必须恒绿且阻塞。
背景：v3.3.4 整改期间，commonMain 写进过 JVM-only 符号（``Throwable.stackTrace``、
``System::currentTimeMillis``），iosMain 引用过不存在的绑定类型
（``platform.UIKit.UIAccessibility``）。Android 侧全绿，只有 macOS runner 上的
Kotlin/Native 编译能抓到，而 PR 上 iOS 腿两次因容量取消未验证就合并，导致三轮返工。
本闸门把这类已知符号变成秒级文本检查，不再依赖 macOS 容量恰好可用。

实现口径：
- 先剥离行注释/块注释（Kotlin 块注释可嵌套）/普通字符串/原始字符串/反引号标识符，
  再按黑名单逐行匹配，避免 KDoc 里的说明文字（如 DateTimeCompat 的
  "替代 java.util.Calendar 用法"）造成恒红。
- ``Clock.System.now``、``TimeZone.currentSystemDefault()``、``FileSystem.SYSTEM``、
  ``stackTraceToString()`` 等跨平台写法是合法符号，不在黑名单内。
- ``androidx.*`` 不拦（Compose/Room 多平台产物就在 commonMain 里）。
- ``platform.darwin.NSObject`` 不拦：本项目子类化绑定不可用（已改走 Swift delegate），
  但 iosMain 现存三处合法引用，编译可行性以 K/N CI 为准，文本闸门无权断言。
- ``commonTest`` 与 ``commonMain`` 同规则：它同样被每个 target 编译，而 v3.3.4 修 ``Throwable.stackTrace``
  那一轮，泄漏同时存在于 commonMain 实现和 commonTest 夹具（``stackTrace = arrayOf(...)``）里；
  只看 commonMain 的闸门当时会在夹具仍在树中时打印 OK。
"""
import io
import os
import re
import sys

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding="utf-8", errors="replace")
sys.stderr = io.TextIOWrapper(sys.stderr.buffer, encoding="utf-8", errors="replace")

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
SRC = os.path.join(ROOT, "composeApp", "src")

# (说明, 编译后的正则) —— 命中即视为平台泄漏
JVM_ONLY_PATTERNS = [
    ("java/javax reference", re.compile(r"\b(?:javax?)\.[A-Za-z]")),
    ("JVM System.* (Clock.System.now is the cross-platform form)",
     re.compile(r"\bSystem\.(?!now\b)|\bSystem::")),
    ("Throwable.stackTrace (private NativePtrArray on K/N)",
     re.compile(r"\bstackTrace\b")),
    ("java.lang.Thread", re.compile(r"\bThread[.(]")),
    ("java.lang.Math (use kotlin.math)", re.compile(r"\bMath\.")),
    ("synchronized block (JVM monitor)", re.compile(r"\bsynchronized\(")),
    ("@Volatile (kotlin.jvm annotation)", re.compile(r"@Volatile\b")),
    ("java.lang.ref.WeakReference", re.compile(r"\bWeakReference\b")),
    ("Class.forName (JVM reflection)", re.compile(r"\bClass\.forName")),
    ("java.util.Base64 (use kotlin.io.encoding)", re.compile(r"\bBase64\.get(?:En|De)coder")),
    ("java.util.regex.Pattern (use Regex)", re.compile(r"\bPattern\.compile")),
    ("java.net.URLEncoder/URLDecoder", re.compile(r"\b(?:URLEncoder|URLDecoder)\.")),
    ("java.util.Collections/Arrays facade", re.compile(r"\b(?:Collections|Arrays)\.")),
    ("JVM boxed parse/valueOf (use toLong()/toInt()/formatString)",
     re.compile(r"\b(?:Integer|Long|Short|Double|Float|Boolean)\."
                r"(?:parseInt|parseLong|parseFloat|parseDouble|parseBoolean|valueOf)\b")),
    ("java.lang.String.format (not in common stdlib)", re.compile(r"\bString\.format\b")),
    # JDK Map default methods: CI step 9 (iosSimulatorArm64Test) proved `rows.putIfAbsent(...)`
    # compiles on JVM and fails on Kotlin/Native. Deliberately narrow — `Result.getOrDefault` and
    # `Iterable.forEach` are *common* APIs already used in this tree, so any wider map-method
    # pattern would fire on correct code and the gate would get switched off (see handoff §37).
    ("MutableMap.putIfAbsent (JVM default method, absent in common)", re.compile(r"\.putIfAbsent\(")),
    ("MutableMap.computeIfAbsent (JVM default method, absent in common)", re.compile(r"\.computeIfAbsent\(")),
    ("MutableMap.computeIfPresent (JVM default method, absent in common)", re.compile(r"\.computeIfPresent\(")),
    ("java.lang.Runtime", re.compile(r"\bRuntime\.getRuntime")),
]

IOS_MAIN_PATTERNS = [
    # platform.UIKit.UIAccessibility 类型在 K/N 的 UIKit cinterop 绑定里不存在，
    # Reduce Motion 的 C API 是顶层函数 UIAccessibilityIsReduceMotionEnabled()。
    # \b 让函数名 UIAccessibilityIsReduceMotionEnabled 不误伤。
    ("platform.UIKit.UIAccessibility type (use the C function)",
     re.compile(r"\bplatform\.UIKit\.UIAccessibility\b")),
    ("UIAccessibility member access (type is not in bindings)",
     re.compile(r"\bUIAccessibility\.")),
]

COMMON_SOURCE_SET_ONLY_PATTERNS = [
    ("android.* reference in a common source set (will not compile on iOS)", re.compile(r"\bandroid\.")),
]

SOURCE_SETS = {
    "commonMain": JVM_ONLY_PATTERNS + COMMON_SOURCE_SET_ONLY_PATTERNS,
    # commonTest is compiled by every target as well, so it takes the same rules. The gap was real:
    # the round that removed `Throwable.stackTrace` from commonMain also had to rewrite a commonTest
    # fixture doing `stackTrace = arrayOf(...)`, and a gate blind to this source set prints OK while
    # that exact line sits in the tree.
    "commonTest": JVM_ONLY_PATTERNS + COMMON_SOURCE_SET_ONLY_PATTERNS,
    "iosMain": JVM_ONLY_PATTERNS + IOS_MAIN_PATTERNS,
}


def strip_noise(src):
    """Blank out comments, string literals and backtick identifiers.

    Keeps every character that is not noise (including newlines) so that line
    numbers and match offsets in the returned text equal the original file.
    """
    out = list(src)
    i = 0
    n = len(src)

    def blank(start, end):
        for k in range(start, end):
            if out[k] != "\n":
                out[k] = " "

    while i < n:
        two = src[i:i + 2]
        if two == "//":
            j = src.find("\n", i)
            j = n if j == -1 else j
            blank(i, j)
            i = j
        elif two == "/*":
            depth = 1
            j = i + 2
            while j < n and depth:
                pair = src[j:j + 2]
                if pair == "/*":
                    depth += 1
                    j += 2
                elif pair == "*/":
                    depth -= 1
                    j += 2
                else:
                    j += 1
            blank(i, j)
            i = j
        elif two == '"""':
            j = src.find('"""', i + 3)
            j = n if j == -1 else j + 3
            blank(i, j)
            i = j
        elif src[i] == '"':
            j = i + 1
            while j < n:
                if src[j] == "\\":
                    j += 2
                    continue
                if src[j] in '"\n':
                    break
                j += 1
            blank(i, min(j + 1, n))
            i = j + 1
        elif src[i] == "'":
            j = i + 1
            while j < n:
                if src[j] == "\\":
                    j += 2
                    continue
                if src[j] == "'":
                    break
                j += 1
            blank(i, min(j + 1, n))
            i = j + 1
        elif src[i] == "`":
            j = src.find("`", i + 1)
            j = n if j == -1 else j + 1
            blank(i, j)
            i = j
        else:
            i += 1
    return "".join(out)


def find_leaks(cleaned, patterns, rel_path):
    findings = []
    for lineno, line in enumerate(cleaned.splitlines(), start=1):
        for label, regex in patterns:
            match = regex.search(line)
            if match:
                findings.append("%s:%d: %s -> %r" % (rel_path, lineno, label, match.group(0)))
    return findings


def scan_source_set(name):
    base = os.path.join(SRC, name, "kotlin")
    findings = []
    checked = 0
    for dirpath, _, filenames in os.walk(base):
        for filename in sorted(filenames):
            if not filename.endswith(".kt"):
                continue
            path = os.path.join(dirpath, filename)
            rel = os.path.relpath(path, ROOT).replace(os.sep, "/")
            with open(path, encoding="utf-8") as fh:
                cleaned = strip_noise(fh.read())
            findings.extend(find_leaks(cleaned, SOURCE_SETS[name], rel))
            checked += 1
    return checked, findings


def main():
    if not all(os.path.isdir(os.path.join(SRC, name)) for name in SOURCE_SETS):
        print("FAIL: composeApp/src source sets not found from %s" % ROOT)
        return 1
    total_findings = []
    for name in sorted(SOURCE_SETS):
        checked, findings = scan_source_set(name)
        print("%s: scanned %d Kotlin files, %d finding(s)" % (name, checked, len(findings)))
        total_findings.extend(findings)
    if total_findings:
        print("Platform leaks detected:")
        for finding in total_findings:
            print("  " + finding)
        return 1
    print("OK: no %s platform leaks found" % "/".join(sorted(SOURCE_SETS)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
