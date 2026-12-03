import Foundation
import FirebaseCore
import FirebaseCrashlytics
import FirebasePerformance
import ComposeApp

final class FirebaseDiagnosticsBridge: NSObject, ComposeApp.Diagnostics {
    private var enabled = false

    func setEnabled(enabled: Bool) {
        guard FirebaseApp.app() != nil else { return }
        if !enabled && !self.enabled { return }
        Crashlytics.crashlytics().setCrashlyticsCollectionEnabled(enabled)
        Performance.sharedInstance().isInstrumentationEnabled = enabled
        Performance.sharedInstance().isDataCollectionEnabled = enabled
        self.enabled = enabled
    }

    func recordNonFatal(tag: String, error: KotlinThrowable) {
        guard enabled else { return }
        // Kotlin/Native exports KotlinThrowable without an NSError conversion; the Kotlin side
        // already sends a synthetic throwable whose only content is the allow-listed tag, so the
        // bridge mirrors that tag into a fresh NSError and never touches the throwable.
        let nsError = NSError(
            domain: "com.hstudy.diagnostics",
            code: 0,
            userInfo: [NSLocalizedDescriptionKey: "Diagnostic: \(tag)"]
        )
        Crashlytics.crashlytics().record(error: nsError)
    }

    func startTrace(name: String) -> ComposeApp.DiagnosticsTrace? {
        guard enabled else { return nil }
        guard let trace = Performance.sharedInstance().trace(name: name) else { return nil }
        trace.start()
        return FirebaseDiagnosticsTrace(trace: trace)
    }
}

private final class FirebaseDiagnosticsTrace: NSObject, ComposeApp.DiagnosticsTrace {
    private let trace: Trace

    init(trace: Trace) {
        self.trace = trace
    }

    func stop() {
        trace.stop()
    }
}
