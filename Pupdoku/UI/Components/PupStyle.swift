import SwiftUI

// MARK: - 4.0 design system: type, pressable buttons, motion helpers, mascot.

extension Font {
    /// Fredoka display face (bundled static instances). Falls back to SF Rounded
    /// automatically if the font ever fails to register.
    static func pup(_ size: CGFloat, _ weight: Font.Weight = .regular) -> Font {
        let name: String
        switch weight {
        case .black, .heavy, .bold: name = "Fredoka-Bold"
        case .semibold:             name = "Fredoka-SemiBold"
        default:                    name = "Fredoka-Medium"
        }
        if UIFont(name: name, size: size) != nil {
            return .custom(name, fixedSize: size)
        }
        return .system(size: size, weight: weight, design: .rounded)
    }
}

/// Chunky "toy" button: the face sits on a darker base and drops onto it when pressed.
struct PupPressStyle: ButtonStyle {
    var face: AnyShapeStyle = AnyShapeStyle(Palette.card)
    var base: Color = Palette.line
    var radius: CGFloat = 16
    var depth: CGFloat = 4

    func makeBody(configuration: Configuration) -> some View {
        let pressed = configuration.isPressed
        configuration.label
            .background(face, in: RoundedRectangle(cornerRadius: radius, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: radius, style: .continuous)
                    .stroke(.white.opacity(0.55), lineWidth: 1.5)
                    .padding(1.5)
                    .mask(LinearGradient(colors: [.white, .clear], startPoint: .top, endPoint: .center))
            )
            .offset(y: pressed ? depth : 0)
            .background(
                RoundedRectangle(cornerRadius: radius, style: .continuous)
                    .fill(base)
                    .offset(y: depth)
            )
            .shadow(color: .black.opacity(pressed ? 0.04 : 0.10), radius: pressed ? 2 : 6, y: pressed ? 1 : 4)
            .animation(.spring(response: 0.18, dampingFraction: 0.6), value: pressed)
    }
}

extension ButtonStyle where Self == PupPressStyle {
    static var pupPress: PupPressStyle { PupPressStyle() }
    static var pupPrimary: PupPressStyle {
        PupPressStyle(face: AnyShapeStyle(Gradients.brand), base: Palette.brandShadow, radius: 20, depth: 5)
    }
    static var pupParade: PupPressStyle {
        PupPressStyle(face: AnyShapeStyle(Gradients.parade), base: Palette.paradeInk, radius: 20, depth: 5)
    }
}

/// Horizontal shake, driven by an incrementing counter.
struct ShakeEffect: GeometryEffect {
    var travel: CGFloat = 5
    var shakes: CGFloat = 3
    var animatableData: CGFloat
    func effectValue(size: CGSize) -> ProjectionTransform {
        ProjectionTransform(CGAffineTransform(translationX: travel * sin(animatableData * .pi * shakes * 2), y: 0))
    }
}

/// A one-shot puff of little dust dots that spread and fade (pup landing).
struct DustPuff: View {
    var color: Color = .white
    @State private var go = false
    var body: some View {
        GeometryReader { geo in
            let s = min(geo.size.width, geo.size.height)
            ZStack {
                ForEach(0..<6, id: \.self) { i in
                    let a = Double(i) / 6 * 2 * .pi + 0.4
                    Circle()
                        .fill(color.opacity(0.9))
                        .frame(width: s * 0.16, height: s * 0.16)
                        .offset(x: go ? cos(a) * s * 0.46 : 0, y: go ? sin(a) * s * 0.30 + s * 0.18 : s * 0.18)
                        .scaleEffect(go ? 0.3 : 1)
                        .opacity(go ? 0 : 0.9)
                }
            }
            .frame(width: geo.size.width, height: geo.size.height)
        }
        .allowsHitTesting(false)
        .onAppear { withAnimation(.easeOut(duration: 0.45)) { go = true } }
    }
}

/// Falling confetti for the win scene (no assets; hidden under Reduce Motion).
struct ConfettiView: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    private let colors: [Color] = [Palette.accent, Palette.daily1, Palette.success, Palette.parade2,
                                   Color(hex: "F7C948"), Color(hex: "F7B7C6")]
    var body: some View {
        if reduceMotion {
            EmptyView()
        } else {
            TimelineView(.animation) { tl in
                Canvas { ctx, size in
                    let t = tl.date.timeIntervalSinceReferenceDate
                    let h = Double(size.height) + 40
                    for i in 0..<70 {
                        let seed = Double(i) * 12.9898
                        let speed = 70 + (sin(seed) * 0.5 + 0.5) * 90
                        let x0 = (sin(seed * 3.1) * 0.5 + 0.5) * Double(size.width)
                        let y = (t * speed + Double(i) * 37).truncatingRemainder(dividingBy: h) - 20
                        let x = x0 + sin(t * 1.7 + seed) * 18
                        var c = ctx
                        c.translateBy(x: x, y: y)
                        c.rotate(by: .radians(t * 3 + seed))
                        let rect = CGRect(x: -4, y: -2.5, width: 8, height: 5)
                        c.fill(Path(roundedRect: rect, cornerRadius: 1.5), with: .color(colors[i % colors.count]))
                    }
                }
            }
            .allowsHitTesting(false)
        }
    }
}

/// The corgi host. Poses: wave (idle), cheer (progress / win), think (a clash on the board).
enum MascotPose: String { case wave, cheer, think }

struct MascotView: View {
    var pose: MascotPose = .wave
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var bob = false

    var body: some View {
        Image("mascot_\(pose.rawValue)")
            .resizable().scaledToFit()
            .id(pose)
            .transition(.scale(scale: 0.85).combined(with: .opacity))
            .offset(y: bob ? -3 : 2)
            .shadow(color: Palette.brandShadow.opacity(0.25), radius: 8, y: 5)
            .onAppear {
                guard !reduceMotion else { return }
                withAnimation(.easeInOut(duration: 1.4).repeatForever(autoreverses: true)) { bob = true }
            }
            .accessibilityHidden(true)
    }
}

/// Rounded speech bubble with a small tail pointing left toward the mascot.
struct SpeechBubble: View {
    let text: String
    var body: some View {
        Text(text)
            .font(.pup(14, .semibold))
            .foregroundStyle(Palette.ink)
            .multilineTextAlignment(.leading)
            .fixedSize(horizontal: false, vertical: true)
            .padding(.horizontal, 14).padding(.vertical, 10)
            .background(Palette.card, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
            .overlay(alignment: .leading) {
                BubbleTail().fill(Palette.card).frame(width: 10, height: 14).offset(x: -8)
            }
            .shadow(color: .black.opacity(0.07), radius: 6, y: 3)
            .animation(.easeInOut(duration: 0.2), value: text)
    }
}

private struct BubbleTail: Shape {
    func path(in r: CGRect) -> Path {
        var p = Path()
        p.move(to: CGPoint(x: r.maxX, y: r.minY))
        p.addLine(to: CGPoint(x: r.minX, y: r.midY))
        p.addLine(to: CGPoint(x: r.maxX, y: r.maxY))
        p.closeSubpath()
        return p
    }
}

/// Counts an integer up from 0 when it appears (win-screen numbers).
struct CountUpText: View {
    let value: Int
    var prefix: String = ""
    var suffix: String = ""
    var font: Font = .pup(16, .bold)
    @State private var shown = 0
    var body: some View {
        Text("\(prefix)\(shown)\(suffix)")
            .font(font)
            .monospacedDigit()
            .contentTransition(.numericText(value: Double(shown)))
            .onAppear {
                guard value > 0 else { return }
                let steps = min(value, 24)
                for i in 1...steps {
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.35 + Double(i) * 0.035) {
                        withAnimation(.snappy) { shown = value * i / steps }
                    }
                }
            }
    }
}
