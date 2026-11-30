import Foundation
import CoreGraphics
// 列出 owner == "App"/"java" 且 layer == 0 的窗口：编号|pid|标题
let list = CGWindowListCopyWindowInfo([.optionAll], kCGNullWindowID) as? [[String: Any]] ?? []
for w in list {
    let owner = w[kCGWindowOwnerName as String] as? String ?? "?"
    let title = w[kCGWindowName as String] as? String ?? ""
    let num = w[kCGWindowNumber as String] as? Int ?? 0
    let layer = w[kCGWindowLayer as String] as? Int ?? 0
    let pid = w[kCGWindowOwnerPID as String] as? Int ?? 0
    let l = owner.lowercased()
    if layer == 0 && (l.contains("java") || l == "app" || l.contains("peer") || title.contains("互评")) { print("\(num)|pid=\(pid)|\(owner)|\(title)") }
}
