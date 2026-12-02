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
        Crashlytics.crashlytics().record(error: error as NSError)
    }

    func startTrace(name: String) -> ComposeApp.DiagnosticsTrace? {
        guard enabled else { return nil }
        let trace = Performance.sharedInstance().trace(name)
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
