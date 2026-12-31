import SwiftUI
import WebKit

enum ViewerSite: String {
    case youtube = "YOUTUBE", facebook = "FACEBOOK", instagram = "INSTAGRAM"

    var domain: String { rawValue.lowercased() + ".com" }
    var start: URL { URL(string: "https://" + (self == .instagram ? "www." : "m.") + domain + "/")! }

    // Permit media and static files for the selected service only. This list is local and
    // contains no visited URLs or user identifiers.
    var networkRules: String {
        let hosts: [String]
        switch self {
        case .youtube: hosts = [domain, "ytimg.com", "googlevideo.com", "ggpht.com", "gstatic.com"]
        case .facebook: hosts = [domain, "fbcdn.net", "fbsbx.com"]
        case .instagram: hosts = [domain, "cdninstagram.com", "fbcdn.net"]
        }
        let deny = #"{"trigger":{"url-filter":".*"},"action":{"type":"block"}}"#
        let local = ["data:", "blob:"].map { scheme in
            #"{"trigger":{"url-filter":"^\#(scheme)"},"action":{"type":"ignore-previous-rules"}}"#
        }
        let exceptions = hosts.map { name -> String in
            let literal = name.replacingOccurrences(of: ".", with: "[.]")
            return #"{"trigger":{"url-filter":"^https://([a-z0-9-]+[.])*\#(literal)/"},"action":{"type":"ignore-previous-rules"}}"#
        }
        return "[" + ([deny] + local + exceptions).joined(separator: ",") + "]"
    }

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
        WKContentRuleListStore.default().compileContentRuleList(
            forIdentifier: "attention-" + site.rawValue, encodedContentRuleList: site.networkRules
        ) { [weak view] rules, _ in
            guard let view else { return }
            guard let rules else { onFailure(); return }
            view.configuration.userContentController.add(rules)
            view.load(URLRequest(url: site.start))
        }
        return view
    }

    func updateUIView(_ uiView: WKWebView, context: Context) {}

    final class Coordinator: NSObject, WKNavigationDelegate {
        let viewer: FilteredViewer
        init(viewer: FilteredViewer) { self.viewer = viewer }

        func webView(_ webView: WKWebView, decidePolicyFor action: WKNavigationAction,
                     decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
            let allow = action.targetFrame != nil && viewer.site.permits(action.request.url)
            decisionHandler(allow ? .allow : .cancel)
        }

        func webView(_ webView: WKWebView, decidePolicyFor response: WKNavigationResponse,
                     decisionHandler: @escaping (WKNavigationResponsePolicy) -> Void) {
            decisionHandler(response.canShowMIMEType && viewer.site.permits(response.response.url) ? .allow : .cancel)
        }

        func webView(_ webView: WKWebView, didFailProvisionalNavigation navigation: WKNavigation!, withError error: Error) {
            if (error as NSError).code != NSURLErrorCancelled { viewer.onFailure() }
        }

        func webView(_ webView: WKWebView, didFail navigation: WKNavigation!, withError error: Error) {
            if (error as NSError).code != NSURLErrorCancelled { viewer.onFailure() }
        }
    }
}
