import SwiftUI
import StoreKit

/// The gentle, opt-out tip prompt. Cadence is governed by `IAPManager`
/// (never in the first 14 days, at most every 60, never after tipping).
struct TipReminderView: View {
    @Environment(IAPManager.self) private var iap
    @Environment(HapticsManager.self) private var haptics
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        VStack(spacing: 18) {
            Spacer()
            Text("🐶💛").font(.system(size: 64))
            Text("Enjoying Pupdoku?")
                .font(.pup(26, .black)).foregroundStyle(Palette.ink)
            Text("It's built by a tiny team and free to play. If it's brightened your day, a small tip helps keep the puppies coming — no pressure at all.")
                .multilineTextAlignment(.center)
                .font(.pup(15, .medium))
                .foregroundStyle(Palette.inkSoft)
                .padding(.horizontal, 32)
            Spacer()

            VStack(spacing: 10) {
                ForEach(iap.tipProducts, id: \.id) { product in
                    Button {
                        Task {
                            if await iap.purchaseTip(product) { haptics.unlock(); dismiss() }
                        }
                    } label: {
                        HStack {
                            Text(product.displayName).font(.pup(16, .heavy))
                            Spacer()
                            Text(product.displayPrice).font(.pup(16, .heavy))
                        }
                        .foregroundStyle(.white)
                        .padding(.horizontal, 18).padding(.vertical, 14)
                        .background(Palette.accent, in: Capsule())
                    }
                    .disabled(iap.purchaseInFlight)
                }
            }
            .padding(.horizontal, 32)

            Button("Maybe later") { dismiss() }
                .font(.pup(15, .bold))
                .foregroundStyle(Palette.inkSoft)
            Button("Don't ask again") { iap.stopTipReminders(); dismiss() }
                .font(.pup(13, .medium))
                .foregroundStyle(Palette.inkSoft.opacity(0.7))
                .padding(.bottom, 20)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .pupBackground()
    }
}
