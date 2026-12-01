import SwiftUI

/// The full N×N board. 4.0 look: quilted cells, thick rounded region outlines,
/// a warm wooden frame, and a sparkle that sweeps the row, column and region
/// a clash-free pup has just filled.
struct BoardView: View {
    let session: QueensSession
    let appearance: BoardAppearance
    let onTapCell: (Int) -> Void

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var sparkleCells: Set<Int> = []
    @State private var sparkleOn = false

    private var n: Int { session.n }
    private let pad: CGFloat = 10   // frame thickness around the grid

    var body: some View {
        GeometryReader { geo in
            let card = min(geo.size.width, geo.size.height)
            let side = card - pad * 2
            let cell = side / CGFloat(n)
            ZStack(alignment: .topLeading) {
                ForEach(0..<n, id: \.self) { row in
                    ForEach(0..<n, id: \.self) { col in
                        let flat = row * n + col
                        CellView(session: session, flat: flat, appearance: appearance) { onTapCell(flat) }
                            .frame(width: cell, height: cell)
                            .position(x: cell * CGFloat(col) + cell / 2, y: cell * CGFloat(row) + cell / 2)
                    }
                }
                ThinGrid(n: n).stroke(Palette.lineBold.opacity(0.18), lineWidth: 1).frame(width: side, height: side)
                SparkleLayer(cells: sparkleCells, n: n, on: sparkleOn)
                    .frame(width: side, height: side)
                    .allowsHitTesting(false)
                RegionBorders(regionOf: session.puzzle.regionOf, n: n)
                    .stroke(Palette.lineBold,
                            style: StrokeStyle(lineWidth: max(3, cell * 0.075), lineCap: .round, lineJoin: .round))
                    .frame(width: side, height: side)
                    .allowsHitTesting(false)
            }
            .frame(width: side, height: side)
            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .stroke(Palette.lineBold, lineWidth: 3)
            )
            .padding(pad)
            .background(WoodFrame())
            .shadow(color: Palette.lineBold.opacity(0.35), radius: 16, x: 0, y: 10)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .center)
        }
        .aspectRatio(1, contentMode: .fit)
        .onChange(of: session.lastPlacedFlash) { _, flat in
            guard let flat, !reduceMotion else { return }
            guard session.state(at: flat) == .puppy, !session.conflicts.contains(flat) else { return }
            sparkle(around: flat)
        }
    }

    private func sparkle(around flat: Int) {
        let r = flat / n, c = flat % n
        let region = session.puzzle.regionOf[flat]
        var cells = Set<Int>()
        for i in 0..<n {
            cells.insert(r * n + i)
            cells.insert(i * n + c)
        }
        for (i, reg) in session.puzzle.regionOf.enumerated() where reg == region { cells.insert(i) }
        sparkleCells = cells
        sparkleOn = false
        withAnimation(.easeOut(duration: 0.18)) { sparkleOn = true }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.22) {
            withAnimation(.easeIn(duration: 0.4)) { sparkleOn = false }
        }
    }
}

/// Warm wooden frame: honey gradient with a light top edge and a darker rim.
struct WoodFrame: View {
    var radius: CGFloat = 22
    var body: some View {
        RoundedRectangle(cornerRadius: radius, style: .continuous)
            .fill(LinearGradient(colors: [Color(hex: "E7B77A"), Color(hex: "C98A4B"), Color(hex: "A86B35")],
                                 startPoint: .top, endPoint: .bottom))
            .overlay(
                RoundedRectangle(cornerRadius: radius, style: .continuous)
                    .stroke(LinearGradient(colors: [.white.opacity(0.6), .clear], startPoint: .top, endPoint: .center),
                            lineWidth: 2)
                    .padding(1.5)
            )
            .overlay(
                RoundedRectangle(cornerRadius: radius, style: .continuous)
                    .stroke(Palette.lineBold, lineWidth: 2.5)
            )
    }
}

/// White glow over a set of cells (the sweep after a good placement).
private struct SparkleLayer: View {
    let cells: Set<Int>
    let n: Int
    let on: Bool
    var body: some View {
        Canvas { ctx, size in
            guard n > 0 else { return }
            let cw = size.width / CGFloat(n)
            for flat in cells {
                let rect = CGRect(x: CGFloat(flat % n) * cw, y: CGFloat(flat / n) * cw, width: cw, height: cw)
                ctx.fill(Path(rect.insetBy(dx: 1, dy: 1)), with: .color(.white.opacity(0.32)))
            }
        }
        .opacity(on ? 1 : 0)
    }
}

private struct ThinGrid: Shape {
    let n: Int
    func path(in rect: CGRect) -> Path {
        var p = Path()
        let cw = rect.width / CGFloat(n), ch = rect.height / CGFloat(n)
        for i in 1..<n {
            let x = cw * CGFloat(i)
            p.move(to: CGPoint(x: x, y: 0)); p.addLine(to: CGPoint(x: x, y: rect.height))
            let y = ch * CGFloat(i)
            p.move(to: CGPoint(x: 0, y: y)); p.addLine(to: CGPoint(x: rect.width, y: y))
        }
        return p
    }
}

/// Bold segments only where two adjacent cells belong to different regions.
private struct RegionBorders: Shape {
    let regionOf: [Int]
    let n: Int
    func path(in rect: CGRect) -> Path {
        var p = Path()
        let cw = rect.width / CGFloat(n), ch = rect.height / CGFloat(n)
        for r in 0..<n {
            for c in 0..<n {
                let region = regionOf[r * n + c]
                // Right edge
                if c + 1 < n, regionOf[r * n + (c + 1)] != region {
                    let x = cw * CGFloat(c + 1)
                    p.move(to: CGPoint(x: x, y: ch * CGFloat(r)))
                    p.addLine(to: CGPoint(x: x, y: ch * CGFloat(r + 1)))
                }
                // Bottom edge
                if r + 1 < n, regionOf[(r + 1) * n + c] != region {
                    let y = ch * CGFloat(r + 1)
                    p.move(to: CGPoint(x: cw * CGFloat(c), y: y))
                    p.addLine(to: CGPoint(x: cw * CGFloat(c + 1), y: y))
                }
            }
        }
        return p
    }
}
