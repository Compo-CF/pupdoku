import SwiftUI

/// Celebration shown when a puzzle is solved. Surfaces time (and a new-best
/// badge), the perfect-clear callout, any freshly unlocked achievements, a
/// share button, and the play-again / home actions.
struct WinView: View {
    let spec: PuzzleSpec
    let elapsed: TimeInterval
    let mistakes: Int
    let hintsUsed: Int
    let isDaily: Bool
    let bonesEarned: Int
    let bestTime: TimeInterval?
    let newlyUnlocked: [String]
    /// Event Challenge progress line (e.g. "New Year Pup Challenge: 3/10 Dailies").
    var challengeNote: String? = nil
    let onPlayAgain: () -> Void
    let onHome: () -> Void

    @Environment(IAPManager.self) private var iap
    @State private var pop = false

    private var isPerfect: Bool { mistakes == 0 && hintsUsed == 0 }
    private var isNewBest: Bool { bestTime.map { abs($0 - elapsed) < 0.5 } ?? true }

    private var shareText: String {
        let mode = isDaily ? "the \(spec.difficulty.displayName) Daily" : "a \(spec.difficulty.sizeLabel) \(spec.difficulty.displayName)"
        let perfect = isPerfect ? " with a perfect clear" : ""
        return "I solved \(mode) Pupdoku in \(formatClock(elapsed))\(perfect)! 🐶🐾 Can you beat me? #Pupdoku"
    }

    var body: some View {
        VStack(spacing: 20) {
            Spacer()

            MascotView(pose: .cheer)
                .frame(width: 150, height: 150)
                .scaleEffect(pop ? 1 : 0.4)
                .rotationEffect(.degrees(pop ? 0 : -12))
                .animation(.spring(response: 0.5, dampingFraction: 0.5), value: pop)

            Text(isDaily ? "Daily Done!" : "Good Dog!")
                .font(.pup(32, .black))
                .foregroundStyle(Palette.ink)

            PupParade(count: spec.difficulty.n)
                .frame(height: 44)
                .padding(.horizontal, 24)

            if bonesEarned > 0 {
                CountUpText(value: bonesEarned, prefix: "🦴 +", suffix: " Bones", font: .pup(17, .heavy))
                    .foregroundStyle(Palette.ink)
                    .padding(.horizontal, 18).padding(.vertical, 9)
                    .background(Palette.card, in: Capsule())
                    .shadow(color: .black.opacity(0.08), radius: 8, y: 3)
                    .scaleEffect(pop ? 1 : 0.6)
                    .animation(.spring(response: 0.5, dampingFraction: 0.55).delay(0.1), value: pop)
            }

            VStack(spacing: 10) {
                statRow("Time", formatClock(elapsed), highlight: isNewBest ? "New best!" : nil)
                if isPerfect {
                    Label("Perfect clear — no mistakes, no hints", systemImage: "sparkles")
                        .font(.pup(14, .bold))
                        .foregroundStyle(Palette.success)
                } else {
                    HStack(spacing: 18) {
                        Text("Mistakes: \(mistakes)")
                        Text("Hints: \(hintsUsed)")
                    }
                    .font(.pup(14, .medium))
                    .foregroundStyle(Palette.inkSoft)
                }
            }
            .pupCard()
            .padding(.horizontal, 32)

            if let challengeNote {
                Text(challengeNote)
                    .font(.pup(14, .heavy))
                    .foregroundStyle(Palette.ink)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 16).padding(.vertical, 10)
                    .background(Palette.card, in: Capsule())
                    .overlay(Capsule().stroke(Palette.accent.opacity(0.5), lineWidth: 1.5))
                    .padding(.horizontal, 32)
            }

            if !newlyUnlocked.isEmpty {
                VStack(spacing: 8) {
                    Text("New Achievement\(newlyUnlocked.count > 1 ? "s" : "")!")
                        .font(.pup(14, .heavy))
                        .foregroundStyle(Palette.accentDeep)
                    ForEach(newlyUnlocked, id: \.self) { id in
                        if let a = AchievementCatalog.achievement(id) {
                            Label("\(a.emoji)  \(a.title)", systemImage: "rosette")
                                .font(.pup(14, .semibold))
                                .foregroundStyle(Palette.ink)
                        }
                    }
                }
                .pupCard()
                .padding(.horizontal, 32)
                .transition(.scale.combined(with: .opacity))
            }

            Spacer()

            VStack(spacing: 12) {
                ShareLink(item: shareText) {
                    Label("Share", systemImage: "square.and.arrow.up")
                        .font(.pup(17, .bold))
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 14)
                        .background(Palette.card, in: Capsule())
                        .overlay(Capsule().stroke(Palette.line, lineWidth: 1))
                        .foregroundStyle(Palette.ink)
                }

                Button(action: onPlayAgain) {
                    Text(isDaily ? "New Puzzle" : "Play Again")
                        .font(.pup(18, .heavy))
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 16)
                        .foregroundStyle(.white)
                }
                .buttonStyle(.pupPrimary)

                Button(action: onHome) {
                    Text("Home")
                        .font(.pup(16, .bold))
                        .foregroundStyle(Palette.inkSoft)
                }
            }
            .padding(.horizontal, 32)
            .padding(.bottom, 20)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(ConfettiView().ignoresSafeArea())
        .pupBackground()
        .onAppear { pop = true }
    }

    @ViewBuilder
    private func statRow(_ label: String, _ value: String, highlight: String?) -> some View {
        HStack {
            Text(label).font(.pup(15, .medium)).foregroundStyle(Palette.inkSoft)
            Spacer()
            Text(value).font(.pup(18, .heavy).monospacedDigit()).foregroundStyle(Palette.ink)
            if let highlight {
                Text(highlight)
                    .font(.pup(11, .heavy))
                    .foregroundStyle(.white)
                    .padding(.horizontal, 7).padding(.vertical, 3)
                    .background(Palette.success, in: Capsule())
            }
        }
    }
}

/// Shown when the mistake limit is reached.
struct LoseView: View {
    let onRetry: () -> Void
    let onHome: () -> Void

    var body: some View {
        VStack(spacing: 20) {
            Spacer()
            Text("🐕‍🦺").font(.system(size: 72))
            Text("Out of Tries")
                .font(.pup(30, .black))
                .foregroundStyle(Palette.ink)
            Text("Too many mistakes this round.\nShake it off and try a fresh board!")
                .multilineTextAlignment(.center)
                .font(.pup(15, .medium))
                .foregroundStyle(Palette.inkSoft)
                .padding(.horizontal, 40)
            Spacer()
            VStack(spacing: 12) {
                Button(action: onRetry) {
                    Text("New Board")
                        .font(.pup(18, .heavy))
                        .frame(maxWidth: .infinity).padding(.vertical, 16)
                        .background(Palette.accent, in: Capsule()).foregroundStyle(.white)
                }
                Button(action: onHome) {
                    Text("Home").font(.pup(16, .bold)).foregroundStyle(Palette.inkSoft)
                }
            }
            .padding(.horizontal, 32).padding(.bottom, 20)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .pupBackground()
    }
}

/// 4.0 win scene: the solved board's pups line up and hop in a wave.
struct PupParade: View {
    let count: Int
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var hop = false

    var body: some View {
        GeometryReader { geo in
            let k = max(1, count)
            let side = min(geo.size.height, geo.size.width / CGFloat(k) - 4)
            HStack(spacing: 4) {
                ForEach(0..<k, id: \.self) { i in
                    BreedTokenView(breed: BreedCatalog.breed(forRegion: i))
                        .frame(width: side, height: side)
                        .offset(y: hop ? -side * 0.28 : 0)
                        .animation(reduceMotion ? nil
                                   : .easeInOut(duration: 0.32).repeatForever(autoreverses: true).delay(Double(i) * 0.08),
                                   value: hop)
                }
            }
            .frame(width: geo.size.width, height: geo.size.height, alignment: .bottom)
        }
        .onAppear { hop = true }
        .accessibilityHidden(true)
    }
}
