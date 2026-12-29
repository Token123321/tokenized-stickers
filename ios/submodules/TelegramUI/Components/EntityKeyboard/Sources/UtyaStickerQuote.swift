// SPDX-License-Identifier: GPL-2.0-or-later
import Foundation
import UIKit
import TelegramPresentationData

private final class UtyaFeed {
    static let shared = UtyaFeed()
    static let token = "EQBaCgUwOoc6gHCNln_oJzb0mVs79YG7wYoavh-o1ItaneLA"
    static let pool = "EQCO9NDT4Il25_4ZpHIOgMAUbRJvpsI9pLzqhD8X7eTVB7X_"
    private let views = NSHashTable<UtyaStickerQuote>.weakObjects()
    private let client = URLSession(configuration: .ephemeral)
    private var timer: Timer?
    private var nextPrice = Date.distantPast
    private var nextChart = Date.distantPast
    private var lastPrice = Date.distantPast
    private var lastChart = Date.distantPast
    private var quote: (Double, Double)?
    private var points: [Double] = []
    var latest: (Double, Double)? { Date().timeIntervalSince(lastPrice) < 90 ? quote : nil }
    var history: [Double] { Date().timeIntervalSince(lastChart) < 900 ? points : [] }

    func observe(_ view: UtyaStickerQuote, active: Bool) {
        if active {
            views.add(view)
            if timer == nil {
                timer = Timer.scheduledTimer(withTimeInterval: 5, repeats: true) { [weak self] _ in self?.tick() }
            }
            tick()
            view.refresh()
        } else {
            views.remove(view)
            if views.allObjects.isEmpty { stop() }
        }
    }

    private func stop() {
        timer?.invalidate()
        timer = nil
    }

    private func get(_ url: String, completion: @escaping (Data) -> Void) {
        guard let address = URL(string: url) else { return }
        var request = URLRequest(url: address, cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 12)
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        client.dataTask(with: request) { data, response, _ in
            guard let http = response as? HTTPURLResponse, http.statusCode == 200,
                  let data, data.count <= 1048576 else { return }
            DispatchQueue.main.async { completion(data) }
        }.resume()
    }

    private func tick() {
        let active = views.allObjects
        if active.isEmpty { stop(); return }
        guard active.contains(where: { $0.window != nil && !$0.isHidden }) else { return }
        if #available(iOS 13.0, *), !active.contains(where: { $0.window?.windowScene?.activationState == .foregroundActive }) { return }
        let now = Date()
        if now >= nextPrice {
            nextPrice = now.addingTimeInterval(30)
            active.forEach { $0.refresh() }
            get("https://api.dexscreener.com/token-pairs/v1/ton/" + Self.token) { [weak self] data in
                guard let self, let pairs = try? JSONSerialization.jsonObject(with: data) as? [[String: Any]] else { return }
                for p in pairs {
                    guard p["chainId"] as? String == "ton", p["pairAddress"] as? String == Self.pool,
                          let base = p["baseToken"] as? [String: Any], base["address"] as? String == Self.token,
                          let usd = p["priceUsd"] as? String, let price = Double(usd), price.isFinite, price > 0,
                          let changes = p["priceChange"] as? [String: Any], let delta = changes["h24"] as? Double, delta.isFinite else { continue }
                    self.quote = (price, delta)
                    self.lastPrice = Date()
                    self.views.allObjects.forEach { $0.refresh() }
                    break
                }
            }
        }
        if now >= nextChart {
            nextChart = now.addingTimeInterval(60)
            get("https://api.geckoterminal.com/api/v2/networks/ton/pools/" + Self.pool + "/ohlcv/hour?limit=25&currency=usd&include_empty_intervals=true&token=base") { [weak self] data in
                guard let self, let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
                      let result = root["data"] as? [String: Any], let attrs = result["attributes"] as? [String: Any],
                      let rows = attrs["ohlcv_list"] as? [[Double]] else { return }
                var byTime: [Double: Double] = [:]
                for row in rows where row.count >= 5 && row[0] > 0 && row[4] > 0 && row[4].isFinite {
                    byTime[row[0]] = row[4]
                }
                guard byTime.count >= 2 else { return }
                self.points = byTime.keys.sorted().compactMap { byTime[$0] }
                self.lastChart = Date()
                self.nextChart = Date().addingTimeInterval(300)
                self.views.allObjects.forEach { $0.refresh() }
            }
        }
    }
}

public final class UtyaStickerQuote: UIControl {
    public static let packId: Int64 = 773947703670341644
    public var onTap: (() -> Void)?
    private let compact: Bool
    private var title = "Duck"
    private var primary = UIColor.white
    private var accent = UIColor.systemBlue
    private var negative = UIColor.systemRed
    private var expanded = false

    public init(compact: Bool) {
        self.compact = compact
        super.init(frame: .zero)
        self.isOpaque = false
        self.contentMode = .redraw
        self.isAccessibilityElement = true
        self.accessibilityTraits = compact ? .staticText : .button
        self.isUserInteractionEnabled = !compact
        self.addTarget(self, action: #selector(pressed), for: .touchUpInside)
    }
    required init?(coder: NSCoder) { return nil }

    public func configure(theme: PresentationTheme, title: String, expanded: Bool = false) {
        self.title = title
        self.expanded = expanded
        self.primary = theme.actionSheet.primaryTextColor
        self.accent = theme.actionSheet.controlAccentColor
        self.negative = theme.actionSheet.destructiveActionTextColor
        self.backgroundColor = compact ? .clear : theme.actionSheet.opaqueItemBackgroundColor
        self.refresh()
    }
    @objc private func pressed() { onTap?() }

    public override func didMoveToWindow() {
        super.didMoveToWindow()
        UtyaFeed.shared.observe(self, active: window != nil)
    }

    private func format(_ value: Double) -> String {
        return String(format: "$%.5f", locale: Locale(identifier: "en_US_POSIX"), value)
    }
    private var fields: (String, String, UIColor) {
        guard let (price, change) = UtyaFeed.shared.latest else { return ("—", "—", accent) }
        return (format(price), String(format: "%+.2f%% · 24h", locale: Locale(identifier: "en_US_POSIX"), change), change < 0 ? negative : accent)
    }
    fileprivate func refresh() {
        let (price, change, _) = fields
        accessibilityLabel = "\(title), UTYA / USD, \(price), \(change)"
        setNeedsDisplay()
    }

    public override func draw(_ rect: CGRect) {
        let (price, change, color) = fields
        let w = bounds.width
        let h = bounds.height
        func text(_ string: String, _ x: CGFloat, _ y: CGFloat, _ size: CGFloat, _ ink: UIColor, right: Bool = false) {
            let attributes: [NSAttributedString.Key: Any] = [.font: UIFont.systemFont(ofSize: size, weight: size >= 15 ? .semibold : .medium), .foregroundColor: ink]
            let value = string as NSString
            let length = value.size(withAttributes: attributes).width
            value.draw(at: CGPoint(x: right ? x - length : x, y: y), withAttributes: attributes)
        }
        if compact {
            let summary = "\(title)    $UTYA  \(price)"
            text(summary, 0, (h - 16) / 2, 13, primary)
            if w > 248 { text(change, w, (h - 16) / 2, 12, color, right: true) }
            return
        }
        text(expanded ? "UTYA / USD" : "$UTYA", 16, 6, 16, primary)
        text(expanded ? "TON  ·  1h" : "TON", 16, 29, 13, primary.withAlphaComponent(0.65))
        text(price, w - 16, 6, 16, primary, right: true)
        text(change, w - 16, 29, 13, color, right: true)
        let points = UtyaFeed.shared.history
        guard let low = points.min(), let high = points.max(), points.count > 1 else { return }
        let box = expanded ? CGRect(x: 16, y: 66, width: w - 32, height: h - 92) : CGRect(x: 92, y: 10, width: w - 214, height: 33)
        guard box.width > 24, box.height > 8 else { return }
        if expanded {
            text(format(high), 16, 47, 11, primary.withAlphaComponent(0.65))
            text(format(low), 16, h - 21, 11, primary.withAlphaComponent(0.65))
        }
        let path = UIBezierPath()
        path.lineWidth = 1.6
        path.lineJoinStyle = .round
        for (i, p) in points.enumerated() {
            let f = high == low ? 0.5 : (high - p) / (high - low)
            let point = CGPoint(x: box.minX + box.width * CGFloat(i) / CGFloat(points.count - 1), y: box.minY + box.height * CGFloat(f))
            if i == 0 { path.move(to: point) } else { path.addLine(to: point) }
        }
        color.setStroke()
        path.stroke()
    }
}
