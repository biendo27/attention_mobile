import SwiftUI
import WebKit

enum ViewerSite: String {
    case youtube = "YOUTUBE", facebook = "FACEBOOK", instagram = "INSTAGRAM"

    var domain: String { rawValue.lowercased() + ".com" }
    var start: URL { URL(string: "https://" + (self == .instagram ? "www." : "m.") + domain + "/")! }

    func permits(_ url: URL?) -> Bool {
        guard let url, url.scheme == "https", let host = url.host?.lowercased(),
              url.user == nil, url.password == nil, url.port == nil || url.port == 443 else { return false }
        return host == domain || host.hasSuffix("." + domain)
    }
}

struct FilteredViewer: UIViewRepresentable {
    let site: ViewerSite
    let script: String
    let onFailure: () -> Void

    func makeCoordinator() -> Coordinator { Coordinator(viewer: self) }

    func makeUIView(context: Context) -> WKWebView {
        let config = WKWebViewConfiguration()
        config.websiteDataStore = .nonPersistent()
        config.userContentController.addUserScript(
            WKUserScript(source: script, injectionTime: .atDocumentEnd, forMainFrameOnly: true))
        let view = WKWebView(frame: .zero, configuration: config)
        view.allowsBackForwardNavigationGestures = true
        view.navigationDelegate = context.coordinator
        view.load(URLRequest(url: site.start))
        return view
    }

    func updateUIView(_ uiView: WKWebView, context: Context) {}

    final class Coordinator: NSObject, WKNavigationDelegate {
        let viewer: FilteredViewer
        init(viewer: FilteredViewer) { self.viewer = viewer }

        func webView(_ webView: WKWebView, decidePolicyFor action: WKNavigationAction,
                     decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
            let allow = action.targetFrame?.isMainFrame == false || viewer.site.permits(action.request.url)
            decisionHandler(allow ? .allow : .cancel)
        }

        func webView(_ webView: WKWebView, didFailProvisionalNavigation navigation: WKNavigation!, withError error: Error) {
            if (error as NSError).code != NSURLErrorCancelled { viewer.onFailure() }
        }

        func webView(_ webView: WKWebView, didFail navigation: WKNavigation!, withError error: Error) {
            if (error as NSError).code != NSURLErrorCancelled { viewer.onFailure() }
        }
    }
}
