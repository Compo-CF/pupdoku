import SwiftUI

/// v2 — Horizontal "More from After Hours Dev Studio" shelf. Shared template:
/// app-promo/xpromo/swift/ (restyle fonts/colors per app; keep the behavior).
/// Place it in a menu, settings or shop screen, never in the core loop. The featured
/// game comes first with a FEATURED tag. Taps present `AppStoreProductSheet` with the
/// campaign token, so the user stays in this app and ASC credits the shelf.
struct StudioShelfView: View {
    @Environment(StudioShelfProvider.self) private var provider

    @State private var selectedGame: StudioGame?

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            header
            if provider.games.isEmpty {
                emptyState
            } else {
                ScrollView(.horizontal, showsIndicators: false) {
                    LazyHStack(spacing: 12) {
                        ForEach(provider.games) { game in
                            card(game)
                        }
                    }
                    .padding(.horizontal, 2)
                }
            }
        }
        .onAppear {
            Task { await provider.refresh() }
        }
        .sheet(item: $selectedGame) { game in
            AppStoreProductSheet(appStoreID: game.appStoreID,
                                 providerToken: provider.providerToken,
                                 campaignToken: provider.campaignToken)
                .ignoresSafeArea()
        }
    }

    private var header: some View {
        HStack(alignment: .firstTextBaseline) {
            Text("More from After Hours Dev Studio")
                .font(.headline)
                .foregroundStyle(.primary)
            Spacer()
        }
    }

    @ViewBuilder
    private func card(_ game: StudioGame) -> some View {
        Button {
            selectedGame = game
        } label: {
            VStack(alignment: .leading, spacing: 8) {
                HStack(alignment: .top) {
                    icon(game)
                    Spacer(minLength: 0)
                    if game.isFeatured {
                        Text("FEATURED")
                            .font(.caption2.weight(.bold))
                            .padding(.horizontal, 6)
                            .padding(.vertical, 3)
                            .background(.yellow, in: Capsule())
                            .foregroundStyle(.black)
                    }
                }
                Text(game.name)
                    .font(.subheadline.weight(.semibold))
                    .lineLimit(1)
                Text(game.tagline)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .lineLimit(2, reservesSpace: true)
            }
            .padding(12)
            .frame(width: 180, alignment: .leading)
            .background(.ultraThinMaterial, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .stroke(.primary.opacity(0.08), lineWidth: 1)
            )
        }
        .buttonStyle(.plain)
    }

    private func icon(_ game: StudioGame) -> some View {
        AsyncImage(url: game.iconURL) { phase in
            switch phase {
            case .success(let image):
                image.resizable().scaledToFill()
            case .failure:
                placeholderIcon
            case .empty:
                placeholderIcon
                    .overlay(ProgressView().controlSize(.small))
            @unknown default:
                placeholderIcon
            }
        }
        .frame(width: 72, height: 72)
        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
    }

    private var placeholderIcon: some View {
        RoundedRectangle(cornerRadius: 16, style: .continuous)
            .fill(.primary.opacity(0.08))
    }

    private var emptyState: some View {
        HStack(spacing: 8) {
            Image(systemName: "sparkles")
            Text("New games coming soon.")
                .foregroundStyle(.secondary)
        }
        .font(.subheadline)
        .frame(maxWidth: .infinity, minHeight: 72)
    }
}
