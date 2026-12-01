import SwiftUI

struct BoardAppearance {
    var highlightConflicts: Bool
    var colorblindLabels: Bool
    var regionColors: [Color] = []
    var costumeId: String? = nil
    /// Region fill from the active theme, falling back to the default palette.
    func color(_ i: Int) -> Color {
        regionColors.isEmpty ? Palette.region(i) : regionColors[i % regionColors.count]
    }
}

/// One cell of the board. 4.0 look: a soft "quilted" tile (top light, inner
/// shadow, stitched inset) in its region color. An X draws itself in; a placed
/// pup hops in with a dust puff; a clashing pup shakes inside a red ring.
/// Tapping cycles the state.
struct CellView: View {
    let session: QueensSession
    let flat: Int
    let appearance: BoardAppearance
    let onTap: () -> Void

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var shake: CGFloat = 0

    private var state: CellState { session.state(at: flat) }
    private var regionIndex: Int { session.region(at: flat) }
    private var isConflict: Bool { appearance.highlightConflicts && session.conflicts.contains(flat) }
    private var isFlash: Bool { session.lastPlacedFlash == flat }

    var body: some View {
        GeometryReader { geo in
            let s = min(geo.size.width, geo.size.height)
            ZStack {
                tile(s)
                content(s)
            }
            .frame(width: geo.size.width, height: geo.size.height)
        }
        .contentShape(Rectangle())
        .onTapGesture(perform: onTap)
        .onChange(of: isConflict) { _, now in
            guard now, !reduceMotion else { return }
            withAnimation(.linear(duration: 0.35)) { shake += 1 }
        }
        .accessibilityElement()
        .accessibilityLabel(accessibilityText)
        .accessibilityAddTraits(.isButton)
    }

    @ViewBuilder
    private func tile(_ s: CGFloat) -> some View {
        Rectangle().fill(appearance.color(regionIndex))
            .overlay(
                LinearGradient(colors: [.white.opacity(0.35), .clear, .black.opacity(0.08)],
                               startPoint: .top, endPoint: .bottom)
            )
            .overlay(
                // stitched inset: the "quilt" texture, faint so pups and X marks stay clear
                RoundedRectangle(cornerRadius: s * 0.16, style: .continuous)
                    .stroke(.white.opacity(0.45),
                            style: StrokeStyle(lineWidth: max(0.8, s * 0.025), dash: [s * 0.07, s * 0.06]))
                    .padding(s * 0.09)
            )
            .overlay(
                // inner shadow toward the bottom-right so each tile reads as slightly raised
                Rectangle().stroke(
                    LinearGradient(colors: [.clear, .black.opacity(0.10)],
                                   startPoint: .topLeading, endPoint: .bottomTrailing),
                    lineWidth: max(1, s * 0.04))
            )
    }

    @ViewBuilder
    private func content(_ s: CGFloat) -> some View {
        switch state {
        case .empty:
            EmptyView()
        case .marked:
            DrawInX(lineWidth: max(2, s * 0.07), animate: !reduceMotion)
                .frame(width: s * 0.32, height: s * 0.32)
        case .puppy:
            ZStack {
                if !reduceMotion { DustPuff().frame(width: s, height: s) }
                BreedTokenView(breed: BreedCatalog.breed(forRegion: regionIndex),
                               showCode: appearance.colorblindLabels,
                               costume: appearance.costumeId)
                    .padding(s * 0.05)
                    .overlay(
                        isConflict
                        ? RoundedRectangle(cornerRadius: s * 0.18)
                            .stroke(Palette.danger, lineWidth: max(2, s * 0.06)).padding(1)
                        : nil
                    )
                    .modifier(ShakeEffect(travel: s * 0.07, animatableData: shake))
                    .scaleEffect(isFlash ? 1.12 : 1.0)
                    .animation(.spring(response: 0.25, dampingFraction: 0.5), value: isFlash)
            }
            .modifier(HopIn(enabled: !reduceMotion, lift: s * 0.25))
        }
    }

    private var accessibilityText: String {
        let row = flat / session.n + 1, col = flat % session.n + 1
        switch state {
        case .empty:  return "Row \(row), column \(col), empty"
        case .marked: return "Row \(row), column \(col), ruled out"
        case .puppy:  return "Row \(row), column \(col), puppy" + (isConflict ? ", clashing" : "")
        }
    }
}

/// Drops the pup in from above with a springy squash when it first appears.
private struct HopIn: ViewModifier {
    let enabled: Bool
    let lift: CGFloat
    @State private var landed = false
    func body(content: Content) -> some View {
        content
            .scaleEffect(x: landed ? 1 : 0.7, y: landed ? 1 : 1.25, anchor: .bottom)
            .offset(y: landed ? 0 : -lift)
            .opacity(landed ? 1 : 0)
            .onAppear {
                if enabled {
                    withAnimation(.spring(response: 0.32, dampingFraction: 0.55)) { landed = true }
                } else {
                    landed = true
                }
            }
    }
}

/// An X whose two strokes draw in when it appears.
private struct DrawInX: View {
    let lineWidth: CGFloat
    let animate: Bool
    @State private var progress: CGFloat = 0
    var body: some View {
        XShape(progress: progress)
            .stroke(Palette.ink.opacity(0.45), style: StrokeStyle(lineWidth: lineWidth, lineCap: .round))
            .onAppear {
                if animate {
                    withAnimation(.easeOut(duration: 0.18)) { progress = 1 }
                } else {
                    progress = 1
                }
            }
    }
}

private struct XShape: Shape {
    var progress: CGFloat
    var animatableData: CGFloat {
        get { progress }
        set { progress = newValue }
    }
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.minX, y: r.minY)); p.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
        p.move(to: CGPoint(x: r.maxX, y: r.minY)); p.addLine(to: CGPoint(x: r.minX, y: r.maxY))
        return p.trimmedPath(from: 0, to: progress)
    }
}
