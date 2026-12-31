import CalSolveCore
import SwiftUI
import WebKit

/// Hardened offline `WKWebView` reusing Android's exact bundled KaTeX 0.16.45 `step_sheet.html`.
struct StepSheetWebView: UIViewRepresentable {
    let result: SolveResult

    func makeCoordinator() -> Coordinator { Coordinator() }

    func makeUIView(context: Context) -> WKWebView {
        let config = WKWebViewConfiguration()
        config.websiteDataStore = .nonPersistent()
        let webView = WKWebView(frame: .zero, configuration: config)
        webView.isOpaque = false
        webView.backgroundColor = .clear
        webView.scrollView.backgroundColor = .clear
        webView.navigationDelegate = context.coordinator
        if let htmlURL = Bundle.main.url(forResource: "step_sheet", withExtension: "html", subdirectory: "katex") {
            let dirURL = htmlURL.deletingLastPathComponent()
            webView.loadFileURL(htmlURL, allowingReadAccessTo: dirURL)
        }
        return webView
    }

    func updateUIView(_ webView: WKWebView, context: Context) {
        context.coordinator.pendingPayload = buildPayloadJSON(result: result)
        context.coordinator.flush(into: webView)
    }

    private func buildPayloadJSON(result: SolveResult) -> String {
        let stepDicts: [[String: Any]] = result.steps.map { step in
            [
                "index": step.index,
                "title": step.title,
                "expressionLatex": step.expressionLatex,
                "expressionPlain": step.expressionPlain,
                "explanation": step.explanation,
            ]
        }
        let verifyText = result.verification.status == .skipped ? nil : result.verification.detail
        let dict: [String: Any] = [
            "theme": "dark",
            "steps": stepDicts,
            "answerLatex": result.finalAnswerLatex,
            "verificationText": verifyText as Any,
            "warnings": result.warnings,
        ]
        guard let data = try? JSONSerialization.data(withJSONObject: dict),
              let jsonStr = String(data: data, encoding: .utf8) else {
            return "{}"
        }
        return jsonStr
    }

    final class Coordinator: NSObject, WKNavigationDelegate {
        var pageReady = false
        var pendingPayload: String?

        func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
            pageReady = true
            flush(into: webView)
        }

        // Strict offline policy: block any external HTTP/HTTPS navigation.
        func webView(_ webView: WKWebView, decidePolicyFor navigationAction: WKNavigationAction, decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
            if let scheme = navigationAction.request.url?.scheme?.lowercased(), scheme == "file" || scheme == "about" {
                decisionHandler(.allow)
            } else {
                decisionHandler(.cancel)
            }
        }

        func flush(into webView: WKWebView) {
            guard pageReady, let json = pendingPayload else { return }
            webView.evaluateJavaScript("window.renderStepSheet(\(json));", completionHandler: nil)
        }
    }
}
