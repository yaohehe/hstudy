# -*- coding: utf-8 -*-
"""Regression fixtures for the commonMain/iosMain platform-leak static gate.

Run with: python scripts/tests/check_platform_leaks_selftest.py
The v3.3.4 iOS rework was caused by exactly these symbols slipping into shared
source sets; the fixtures pin that the gate still catches them, and that the
cross-platform spellings (Clock.System.now, UIAccessibilityIsReduceMotionEnabled,
stackTraceToString) plus comment/raw-string prose cannot silently break it.
"""
import sys

sys.dont_write_bytecode = True

from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))

import check_platform_leaks as gate

TRIPLE_QUOTE = '"""'

# (name, source-set, Kotlin fixture, expected diagnostic fragments or None for clean)
CASES = [
    # --- the three leaks that broke the v3.3.4 iOS compile, each must stay RED ---
    (
        "System::currentTimeMillis default clock (FileRequestStore leak)",
        "commonMain",
        "class S { private val clock: () -> Long = System::currentTimeMillis }",
        ("JVM System.*",),
    ),
    (
        "Throwable.stackTrace read/write (DiagnosticsReporter leak)",
        "commonMain",
        "fun scrub(e: Throwable) {\n    e.stackTrace = e.stackTrace.drop(1).toTypedArray()\n}",
        ("Throwable.stackTrace",),
    ),
    (
        "platform.UIKit.UIAccessibility type (IosReduceMotion leak)",
        "iosMain",
        "import platform.UIKit.UIAccessibility\n"
        "fun reduceMotion() = UIAccessibility.isReduceMotionEnabled",
        ("platform.UIKit.UIAccessibility type", "UIAccessibility member access"),
    ),
    # --- other JVM-only families covered by the blacklist ---
    (
        "java.util import in commonMain",
        "commonMain",
        "import java.util.Date\nval d = Date()",
        ("java/javax reference",),
    ),
    (
        "android import in commonMain",
        "commonMain",
        "import android.content.Context",
        ("android.* reference in a common source set",),
    ),
    # --- commonTest is compiled by every target too, so it carries the same blacklist ---
    (
        "stackTrace assignment in a commonTest fixture (the v3.3.4 DiagnosticsReporterTest leak)",
        "commonTest",
        "fun probe(error: Throwable) {\n    error.stackTrace = arrayOf()\n}",
        ("Throwable.stackTrace",),
    ),
    (
        "System::currentTimeMillis reference in commonTest",
        "commonTest",
        "class S { private val clock: () -> Long = System::currentTimeMillis }",
        ("JVM System.*",),
    ),
    (
        "android import in commonTest",
        "commonTest",
        "import android.content.Context",
        ("android.* reference in a common source set",),
    ),
    (
        "okio FileSystem.SYSTEM constant in commonTest is cross-platform",
        "commonTest",
        "val dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / \"x\"\n"
        "assertFalse(FileSystem.SYSTEM.exists(dir))",
        None,
    ),
    (
        "Clock.System.now in commonTest is cross-platform",
        "commonTest",
        "val now = Clock.System.now().toEpochMilliseconds()",
        None,
    ),
    (
        "android.permission text inside a string literal does not fire the commonTest rule",
        "commonTest",
        "assertFalse(manifest.contains(\"android.permission.USE_EXACT_ALARM\"))",
        None,
    ),
    (
        "System.currentTimeMillis call",
        "commonMain",
        "val t = System.currentTimeMillis()",
        ("JVM System.*",),
    ),
    # --- JDK Map default methods, proved reachable by CI step 9 on head 01f1cfb ---
    (
        "MutableMap.putIfAbsent in commonTest (the DailyTaskSnapshotWriterTest leak)",
        "commonTest",
        "class F { val rows = mutableMapOf<String, Int>()\n    fun add(k: String, v: Int) { rows.putIfAbsent(k, v) } }",
        ("MutableMap.putIfAbsent",),
    ),
    (
        "MutableMap.computeIfAbsent in commonMain",
        "commonMain",
        "val m = mutableMapOf<String, Int>()\nfun g(k: String) = m.computeIfAbsent(k) { 0 }",
        ("MutableMap.computeIfAbsent",),
    ),
    (
        "Result.getOrDefault is a common API and must not fire",
        "commonMain",
        "val v = runCatching { 1 }.getOrDefault(0)",
        None,
    ),
    (
        "System.exit call",
        "iosMain",
        "fun die() { System.exit(1) }",
        ("JVM System.*",),
    ),
    (
        "Math.max JVM class reference",
        "commonMain",
        "val m = Math.max(1, 2)",
        ("java.lang.Math",),
    ),
    (
        "synchronized monitor",
        "commonMain",
        "fun go() { synchronized(lock) { run() } }",
        ("synchronized block",),
    ),
    (
        "@Volatile annotation",
        "commonMain",
        "@Volatile var flag = false",
        ("@Volatile",),
    ),
    (
        "WeakReference",
        "commonMain",
        "val ref = WeakReference(target)",
        ("java.lang.ref.WeakReference",),
    ),
    (
        "Class.forName reflection",
        "iosMain",
        "val c = Class.forName(\"com.hstudy.App\")",
        ("Class.forName",),
    ),
    (
        "java.util.Base64 facade",
        "commonMain",
        "val b = Base64.getEncoder().encodeToString(bytes)",
        ("java.util.Base64",),
    ),
    (
        "java.util.regex.Pattern facade",
        "commonMain",
        "val p = Pattern.compile(\"a+\")",
        ("java.util.regex.Pattern",),
    ),
    (
        "java.net.URLEncoder facade",
        "commonMain",
        "val e = URLEncoder.encode(s, \"UTF-8\")",
        ("java.net.URLEncoder",),
    ),
    (
        "java.util Collections/Arrays facades",
        "commonMain",
        "val x = Collections.emptyList()\nval y = Arrays.copyOf(a, 2)",
        ("java.util.Collections/Arrays facade",),
    ),
    (
        "boxed parseLong / String.format / Runtime",
        "commonMain",
        "val v = Long.parseLong(s)\nval f = String.format(\"%d\", 1)\nRuntime.getRuntime().gc()",
        ("JVM boxed parse", "java.lang.String.format", "java.lang.Runtime"),
    ),
    (
        "java text inside a nested block comment still scans the code after it",
        "commonMain",
        "/* outer /* inner java.util.Date */ still comment */\nval t = System.currentTimeMillis()",
        ("JVM System.*",),
    ),
    # --- cross-platform spellings and prose must stay GREEN ---
    (
        "kotlinx Clock.System.now is the sanctioned clock",
        "commonMain",
        "val clock: () -> Long = { Clock.System.now().toEpochMilliseconds() }",
        None,
    ),
    (
        "TimeZone.currentSystemDefault prose word not flagged",
        "commonMain",
        "val tz = TimeZone.currentSystemDefault()",
        None,
    ),
    (
        "okio FileSystem.SYSTEM not flagged",
        "commonMain",
        "val fs = FileSystem.SYSTEM",
        None,
    ),
    (
        "Throwable.stackTraceToString is the K/N-safe form",
        "iosMain",
        "val s = error.stackTraceToString()",
        None,
    ),
    (
        "Reduce Motion C function is the correct binding",
        "iosMain",
        "import platform.UIKit.UIAccessibilityIsReduceMotionEnabled\n"
        "fun reduceMotion() = UIAccessibilityIsReduceMotionEnabled()",
        None,
    ),
    (
        "androidx multiplatform imports are legal in commonMain",
        "commonMain",
        "import androidx.compose.runtime.Composable\nimport androidx.room.Database",
        None,
    ),
    (
        "KDoc and line-comment prose does not fire the gate",
        "commonMain",
        "/** Replaces java.util.Calendar and System.currentTimeMillis() and @Volatile. */\n"
        "// synchronized(Math.max) was the old JVM shape\n"
        "val day = today",
        None,
    ),
    (
        "raw-string prose does not fire the gate",
        "commonMain",
        "val doc = " + TRIPLE_QUOTE + "java.util.Date / StackTrace / System.exit" + TRIPLE_QUOTE,
        None,
    ),
    (
        "backtick identifier prose does not fire the gate",
        "commonMain",
        "fun `System.currentTimeMillis replacement`() = 0L",
        None,
    ),
    (
        "kotlin.math import form is clean",
        "commonMain",
        "import kotlin.math.max\nval m = max(1, 2)",
        None,
    ),
    (
        "platform.darwin.NSObject is intentionally not blacklisted",
        "iosMain",
        "import platform.darwin.NSObject",
        None,
    ),
]


def main():
    failures = []
    for name, source_set, fixture, expected in CASES:
        cleaned = gate.strip_noise(fixture)
        findings = gate.find_leaks(cleaned, gate.SOURCE_SETS[source_set], "fixture.kt")
        joined = "\n".join(findings)
        if expected is None:
            if findings:
                failures.append("%s: expected clean, got:\n  %s" % (name, joined))
            continue
        if not findings:
            failures.append("%s: expected %r, got no findings" % (name, expected))
            continue
        for fragment in expected:
            if fragment not in joined:
                failures.append("%s: expected fragment %r missing from:\n  %s" % (name, fragment, joined))
    print("check_platform_leaks self-test: %d case(s), %d failure(s)" % (len(CASES), len(failures)))
    for failure in failures:
        print("FAIL " + failure)
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
