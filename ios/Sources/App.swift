import UIKit
import WebKit
import UserNotifications

// Vardiya Takvimi (iPhone) — Design: Ali Kıyak
// İnternetsiz çalışır; kayıtlar telefonda saklanır.

enum Alarm {
    /// Mesai alarmlarını iPhone bildirimleri olarak kur (en fazla 60)
    static func kur(_ json: String) {
        let m = UNUserNotificationCenter.current()
        m.getPendingNotificationRequests { bekleyen in
            m.removePendingNotificationRequests(withIdentifiers: bekleyen.map { $0.identifier }.filter { $0.hasPrefix("alarm-") })
            guard let data = json.data(using: .utf8),
                  let dizi = (try? JSONSerialization.jsonObject(with: data)) as? [[String: Any]], !dizi.isEmpty else { return }
            m.requestAuthorization(options: [.alert, .sound, .badge]) { ok, _ in
                guard ok else { return }
                let simdi = Date()
                for o in dizi.prefix(60) {
                    guard let t = (o["t"] as? NSNumber)?.doubleValue else { continue }
                    let zaman = Date(timeIntervalSince1970: t / 1000)
                    if zaman <= simdi { continue }
                    let c = UNMutableNotificationContent()
                    c.title = "⏰ " + (o["title"] as? String ?? "Vardiya")
                    c.body = o["body"] as? String ?? ""
                    c.sound = .default
                    if #available(iOS 15.0, *) { c.interruptionLevel = .timeSensitive }
                    let comps = Calendar.current.dateComponents([.year, .month, .day, .hour, .minute], from: zaman)
                    m.add(UNNotificationRequest(identifier: "alarm-\(Int(t))", content: c,
                                                trigger: UNCalendarNotificationTrigger(dateMatching: comps, repeats: false)))
                }
            }
        }
    }

    static func deneme() {
        let m = UNUserNotificationCenter.current()
        m.requestAuthorization(options: [.alert, .sound, .badge]) { ok, _ in
            guard ok else {
                DispatchQueue.main.async { if let u = URL(string: UIApplication.openSettingsURLString) { UIApplication.shared.open(u) } }
                return
            }
            let c = UNMutableNotificationContent()
            c.title = "⏰ Deneme alarmı"; c.body = "Mesai alarmın böyle çalacak"; c.sound = .default
            m.add(UNNotificationRequest(identifier: "deneme", content: c,
                                        trigger: UNTimeIntervalNotificationTrigger(timeInterval: 5, repeats: false)))
        }
    }
}

@main
class AppDelegate: UIResponder, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    func application(_ application: UIApplication,
                     didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]?) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        return true
    }

    // Uygulama açıkken de alarmı göster ve çal
    func userNotificationCenter(_ c: UNUserNotificationCenter, willPresent n: UNNotification,
                                withCompletionHandler h: @escaping (UNNotificationPresentationOptions) -> Void) {
        h([.banner, .sound, .list])
    }

    func application(_ application: UIApplication, configurationForConnecting s: UISceneSession,
                     options: UIScene.ConnectionOptions) -> UISceneConfiguration {
        let cfg = UISceneConfiguration(name: "Default", sessionRole: s.role)
        cfg.delegateClass = SceneDelegate.self
        return cfg
    }
}

class SceneDelegate: UIResponder, UIWindowSceneDelegate {
    var window: UIWindow?
    func scene(_ scene: UIScene, willConnectTo session: UISceneSession, options: UIScene.ConnectionOptions) {
        guard let ws = scene as? UIWindowScene else { return }
        let w = UIWindow(windowScene: ws)
        w.rootViewController = VardiyaViewController()
        w.makeKeyAndVisible()
        window = w
    }
}

class VardiyaViewController: UIViewController, WKUIDelegate, WKScriptMessageHandler {
    private var web: WKWebView!

    override func loadView() {
        let cfg = WKWebViewConfiguration()
        cfg.websiteDataStore = .default()
        cfg.userContentController.add(self, name: "vardiya")
        web = WKWebView(frame: .zero, configuration: cfg)
        web.uiDelegate = self
        web.isOpaque = false
        web.backgroundColor = .systemBackground
        web.scrollView.contentInsetAdjustmentBehavior = .never
        view = web
    }

    override func viewDidLoad() {
        super.viewDidLoad()
        if let url = Bundle.main.url(forResource: "index", withExtension: "html", subdirectory: "www") {
            web.loadFileURL(url, allowingReadAccessTo: url.deletingLastPathComponent())
        }
    }

    func userContentController(_ u: WKUserContentController, didReceive m: WKScriptMessage) {
        guard m.name == "vardiya", let b = m.body as? [String: Any], let cmd = b["cmd"] as? String else { return }
        if cmd == "copy", let s = b["data"] as? String { UIPasteboard.general.string = s }
        if cmd == "alarms", let s = b["data"] as? String { Alarm.kur(s) }
        if cmd == "test" { Alarm.deneme() }
    }

    func webView(_ w: WKWebView, runJavaScriptAlertPanelWithMessage msg: String, initiatedByFrame f: WKFrameInfo,
                 completionHandler: @escaping () -> Void) {
        let a = UIAlertController(title: nil, message: msg, preferredStyle: .alert)
        a.addAction(UIAlertAction(title: "Tamam", style: .default) { _ in completionHandler() })
        present(a, animated: true)
    }

    func webViewWebContentProcessDidTerminate(_ webView: WKWebView) { webView.reload() }
    override var supportedInterfaceOrientations: UIInterfaceOrientationMask { .portrait }
}
