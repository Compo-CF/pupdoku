import SwiftUI

/// Undo / Hint / Clear controls beneath the board. Undo is always present
/// (removing it is exactly the kind of change players punish in reviews).
struct GameControlsBar: View {
    let session: QueensSession
    let hintBalance: Int
    let onUndo: () -> Void
    let onHint: () -> Void
    let onClear: () -> Void

    var body: some View {
        HStack(spacing: 12) {
            button(system: "arrow.uturn.backward", label: "Undo", enabled: session.canUndo, action: onUndo)
            button(system: "lightbulb.fill", label: "Hint", badge: hintBalance, enabled: true, action: onHint)
            button(system: "trash", label: "Clear", enabled: session.puppyCount > 0 || session.canUndo, action: onClear)
        }
    }

    @ViewBuilder
    private func button(system: String, label: String, badge: Int? = nil,
                        enabled: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(spacing: 4) {
                ZStack(alignment: .topTrailing) {
                    Image(systemName: system).font(.system(size: 20, weight: .semibold)).frame(width: 30, height: 26)
                    if let badge {
                        Text("\(badge)")
                            .font(.pup(10, .heavy))
                            .foregroundStyle(.white)
                            .padding(.horizontal, 4).padding(.vertical, 1)
                            .background(Palette.accentDeep, in: Capsule())
                            .offset(x: 10, y: -8)
                    }
                }
                Text(label).font(.pup(11, .semibold))
            }
            .foregroundStyle(Palette.ink)
            .frame(maxWidth: .infinity)
            .padding(.vertical, 12)
            .opacity(enabled ? 1 : 0.4)
        }
        .buttonStyle(PupPressStyle(radius: 16, depth: enabled ? 4 : 1))
        .disabled(!enabled)
    }
}
