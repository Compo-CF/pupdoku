import Foundation

/// Marketing capture mode for screenshots and the release ad, driven by a launch
/// argument (`-demo board`), so it can never trigger in a normal App Store launch.
/// Used by .github/workflows/shots.yml on a simulator.
/// Modes: home, picker, themes, board, clash, play (autoplay to the win), win.
enum DemoMode {
    static var mode: String? { UserDefaults.standard.string(forKey: "demo") }
    static var isOn: Bool { mode != nil }
    /// Fixed seed so every capture shows the same 6x6 board.
    static let seed: UInt64 = 4_000_2026
}
