import SwiftUI

/// Size/difficulty picker. Each tier is a board size (5x5...9x9) that unlocks as
/// the player wins on the previous size. Selecting one starts the game.
struct DifficultySelectView: View {
    @Environment(GameStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    let onStart: (PuzzleSpec) -> Void

    var body: some View {
        NavigationStack {
            ScrollView {
                // 4.0 "kennel path": the sizes as stops on a winding trail, each with
                // its own hero pup; locked stops are greyed with a padlock.
                VStack(spacing: 0) {
                    ForEach(Array(Difficulty.allCases.enumerated()), id: \.element) { idx, d in
                        if idx > 0 {
                            TrailConnector(fromLeft: idx % 2 == 1)
                                .stroke(Palette.lineBold.opacity(0.35),
                                        style: StrokeStyle(lineWidth: 4, lineCap: .round, dash: [2, 10]))
                                .frame(height: 30)
                                .padding(.horizontal, 58)
                        }
                        stop(for: d, index: idx)
                    }
                }
                .padding(20)
            }
            .pupBackground()
            .navigationTitle("New Puzzle")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Close") { dismiss() } } }
        }
    }

    /// One stop on the kennel path: a round badge with the stage's hero pup, beside a card.
    /// Badges alternate left/right so the dashed trail zig-zags down the screen.
    @ViewBuilder
    private func stop(for d: Difficulty, index: Int) -> some View {
        let unlocked = store.state.isUnlocked(d)
        let spec = PuzzleSpec(difficulty: d)
        let badgeOnLeft = index % 2 == 0
        let badge = ZStack {
            Circle().fill(unlocked ? AnyShapeStyle(Gradients.brand) : AnyShapeStyle(Palette.line))
            Circle().fill(Palette.card).padding(5)
            BreedTokenView(breed: BreedCatalog.all[index % BreedCatalog.all.count])
                .padding(12)
                .saturation(unlocked ? 1 : 0)
                .opacity(unlocked ? 1 : 0.55)
            if !unlocked {
                Image(systemName: "lock.fill")
                    .font(.system(size: 15, weight: .bold))
                    .foregroundStyle(.white)
                    .padding(7)
                    .background(Palette.inkSoft, in: Circle())
                    .offset(x: 30, y: 30)
            }
        }
        .frame(width: 96, height: 96)
        .shadow(color: (unlocked ? Palette.brandShadow : Color.black).opacity(0.2), radius: 8, y: 4)

        let card = VStack(alignment: badgeOnLeft ? .leading : .trailing, spacing: 3) {
            Text(d.sizeLabel).font(.pup(22, .heavy))
            Text(d.displayName).font(.pup(14, .semibold)).foregroundStyle(Palette.inkSoft)
            if unlocked {
                if let best = store.state.bestTime(for: spec) {
                    Text("Best \(formatClock(best))").font(.pup(12, .bold).monospacedDigit())
                        .foregroundStyle(Palette.success)
                } else {
                    Text(d.subtitle).font(.pup(12, .medium)).foregroundStyle(Palette.inkSoft)
                }
            } else {
                Text("Win \(store.state.winsUntilUnlock(d)) more to unlock")
                    .font(.pup(12, .bold)).foregroundStyle(Palette.inkSoft)
            }
        }
        .foregroundStyle(Palette.ink)
        .frame(maxWidth: .infinity, alignment: badgeOnLeft ? .leading : .trailing)

        Button {
            if unlocked { onStart(spec) }
        } label: {
            HStack(spacing: 16) {
                if badgeOnLeft { badge; card } else { card; badge }
            }
            .padding(.horizontal, 14).padding(.vertical, 12)
            .contentShape(Rectangle())
        }
        .buttonStyle(PupPressStyle(radius: 26, depth: unlocked ? 5 : 2))
        .disabled(!unlocked)
        .opacity(unlocked ? 1 : 0.75)
        .accessibilityLabel("\(d.sizeLabel) \(d.displayName)\(unlocked ? "" : ", locked")")
    }

    @ViewBuilder
    private func row(for d: Difficulty) -> some View {
        let unlocked = store.state.isUnlocked(d)
        let spec = PuzzleSpec(difficulty: d)
        Button {
            if unlocked { onStart(spec) }
        } label: {
            HStack(spacing: 14) {
                MiniBoardPreview(n: d.n, themeId: store.selectedThemeId)
                    .frame(width: 44, height: 44)
                    .opacity(unlocked ? 1 : 0.7)
                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 6) {
                        Text(d.sizeLabel).font(.pup(18, .heavy))
                        Text(d.displayName).font(.pup(13, .semibold))
                            .foregroundStyle(Palette.inkSoft)
                    }
                    if unlocked {
                        Text(d.subtitle).font(.pup(12, .medium))
                            .foregroundStyle(Palette.inkSoft)
                    } else {
                        Label("Win \(store.state.winsUntilUnlock(d)) more to unlock", systemImage: "lock.fill")
                            .font(.pup(12, .bold))
                            .foregroundStyle(Palette.inkSoft)
                    }
                }
                Spacer()
                if unlocked, let best = store.state.bestTime(for: spec) {
                    VStack(alignment: .trailing, spacing: 0) {
                        Text(formatClock(best)).font(.pup(13, .heavy).monospacedDigit())
                        Text("best").font(.pup(9, .medium)).foregroundStyle(Palette.inkSoft)
                    }
                }
                Image(systemName: unlocked ? "chevron.right" : "lock.fill")
                    .font(.system(size: 13, weight: .bold)).foregroundStyle(Palette.inkSoft)
            }
            .foregroundStyle(Palette.ink)
            .padding(.horizontal, 16).padding(.vertical, 16)
            .frame(maxWidth: .infinity)
            .background(Palette.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 18).stroke(Palette.line, lineWidth: 1))
            .opacity(unlocked ? 1 : 0.6)
            .shadow(color: .black.opacity(0.04), radius: 5, y: 2)
        }
        .buttonStyle(.plain)
        .disabled(!unlocked)
    }
}

/// A small, brown-framed swatch of an n×n board in the active theme's colors — a
/// quick visual cue for the board size next to each tier.
struct MiniBoardPreview: View {
    let n: Int
    let themeId: String

    private var colors: [Color] { ThemeCatalog.theme(themeId).colors }

    // Drawn with Canvas rather than nested ForEach + .position(...): the view-builder
    // version made Xcode 26.6's type checker give up ("unable to type-check this
    // expression in reasonable time"), which broke CI. Plain loops check instantly.
    var body: some View {
        Canvas { ctx, size in
            let palette = colors
            guard n > 0, !palette.isEmpty else { return }
            let cell: CGFloat = size.width / CGFloat(n)
            for r in 0..<n {
                for c in 0..<n {
                    // +0.5 overlap hides antialiasing seams between neighbouring cells.
                    let rect = CGRect(x: cell * CGFloat(c), y: cell * CGFloat(r),
                                      width: cell + 0.5, height: cell + 0.5)
                    ctx.fill(Path(rect), with: .color(palette[(r + c) % palette.count]))
                }
            }
        }
        .clipShape(RoundedRectangle(cornerRadius: 7, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 7, style: .continuous).stroke(Palette.lineBold, lineWidth: 2))
        .shadow(color: .black.opacity(0.06), radius: 3, y: 1)
    }
}

/// Dashed S-curve between two kennel-path stops (badges alternate sides).
struct TrailConnector: Shape {
    let fromLeft: Bool
    func path(in r: CGRect) -> Path {
        var p = Path()
        let a = CGPoint(x: fromLeft ? r.minX : r.maxX, y: r.minY)
        let b = CGPoint(x: fromLeft ? r.maxX : r.minX, y: r.maxY)
        p.move(to: a)
        p.addCurve(to: b, control1: CGPoint(x: a.x, y: r.midY), control2: CGPoint(x: b.x, y: r.midY))
        return p
    }
}
