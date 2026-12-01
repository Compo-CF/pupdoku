import SwiftUI

/// Cosmetics picker: preview, buy (with Bones), and select board themes. Event
/// themes (Spooky/Winter) are unlocked by their Event Pass in the Shop; the
/// challenge themes (New Year Confetti, Puppy Love) are earned by finishing their
/// free Event Challenge.
struct ThemesView: View {
    @Environment(GameStore.self) private var store
    @Environment(HapticsManager.self) private var haptics
    @Environment(\.dismiss) private var dismiss

    private let columns = [GridItem(.flexible(), spacing: 14), GridItem(.flexible(), spacing: 14)]

    var body: some View {
        NavigationStack {
            ScrollView {
                HStack {
                    Text("🦴 \(store.bones)")
                        .font(.pup(18, .heavy))
                        .foregroundStyle(Palette.ink)
                    Spacer()
                    Text("Bones").font(.pup(13, .semibold))
                        .foregroundStyle(Palette.inkSoft)
                }
                .pupCard().padding(.horizontal, 20).padding(.top, 12)

                LazyVGrid(columns: columns, spacing: 14) {
                    ForEach(ThemeCatalog.all) { theme in card(theme) }
                }
                .padding(20)
            }
            .pupBackground()
            .navigationTitle("Themes")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Done") { dismiss() } } }
        }
    }

    @ViewBuilder
    private func card(_ theme: BoardTheme) -> some View {
        let owned = store.ownsTheme(theme.id)
        let selected = store.selectedThemeId == theme.id
        let eventLocked = (theme.eventPassId != nil || theme.challengeId != nil) && !owned
        VStack(spacing: 10) {
            swatch(theme)
            Text(theme.name).font(.pup(15, .heavy)).foregroundStyle(Palette.ink)
            actionButton(theme, owned: owned, selected: selected, eventLocked: eventLocked)
        }
        .padding(12)
        .frame(maxWidth: .infinity)
        .background(Palette.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 18).stroke(selected ? Palette.accent : Palette.line, lineWidth: selected ? 2.5 : 1))
        .shadow(color: .black.opacity(0.04), radius: 5, y: 2)
    }

    /// 4.0: a real mini board in the theme (4x4, four regions) with pups placed
    /// and the theme's event costume on, instead of flat colour swatches.
    private func swatch(_ theme: BoardTheme) -> some View {
        ThemeBoardPreview(colors: (0..<4).map { theme.color($0) },
                          costume: ThemeCatalog.costumeId(for: theme.id))
            .aspectRatio(1, contentMode: .fit)
    }

    @ViewBuilder
    private func actionButton(_ theme: BoardTheme, owned: Bool, selected: Bool, eventLocked: Bool) -> some View {
        if selected {
            label("Selected", bg: Palette.accent, fg: .white)
        } else if owned {
            Button { haptics.select(); store.selectTheme(theme.id) } label: { label("Select", bg: Palette.card, fg: Palette.ink, bordered: true) }
                .buttonStyle(.plain)
        } else if eventLocked {
            label(theme.challengeId.flatMap { EventChallengeCatalog.challenge($0)?.shortLabel } ?? "Event Pass", bg: Palette.card, fg: Palette.inkSoft, bordered: true)
        } else {
            Button {
                if store.buyTheme(theme) { haptics.unlock(); store.selectTheme(theme.id) } else { haptics.select() }
            } label: {
                // 4.0: an unaffordable price stays readable (ink on white) instead of a washed-out orange pill
                if store.bones < theme.priceBones {
                    label("\(theme.priceBones) 🦴", bg: Palette.card, fg: Palette.inkSoft, bordered: true)
                } else {
                    label("\(theme.priceBones) 🦴", bg: Palette.accent, fg: .white)
                }
            }
                .buttonStyle(.plain)
                .disabled(store.bones < theme.priceBones)
        }
    }

    private func label(_ t: String, bg: Color, fg: Color, bordered: Bool = false) -> some View {
        Text(t)
            .font(.pup(13, .heavy))
            .foregroundStyle(fg)
            .frame(maxWidth: .infinity).padding(.vertical, 9)
            .background(bg, in: Capsule())
            .overlay(bordered ? Capsule().stroke(Palette.line, lineWidth: 1) : nil)
    }
}

/// A tiny solved 4x4 board in a theme's colours: quadrant regions, one pup in each,
/// wearing the theme's costume (if any), in the 4.0 wooden frame.
struct ThemeBoardPreview: View {
    let colors: [Color]
    let costume: String?

    private static let regionOf = [0, 0, 1, 1,
                                   0, 0, 1, 1,
                                   2, 2, 3, 3,
                                   2, 2, 3, 3]
    private static let pups: Set<Int> = [1, 7, 8, 14]   // one per row, column and region, none touching

    var body: some View {
        GeometryReader { geo in
            let side = min(geo.size.width, geo.size.height) - 12
            let cell = side / 4
            ZStack(alignment: .topLeading) {
                ForEach(0..<16, id: \.self) { i in
                    let region = Self.regionOf[i]
                    ZStack {
                        Rectangle().fill(colors[region % max(1, colors.count)])
                            .overlay(LinearGradient(colors: [.white.opacity(0.3), .clear], startPoint: .top, endPoint: .bottom))
                        if Self.pups.contains(i) {
                            BreedTokenView(breed: BreedCatalog.breed(forRegion: region), costume: costume)
                                .padding(cell * 0.06)
                        }
                    }
                    .frame(width: cell, height: cell)
                    .position(x: cell * CGFloat(i % 4) + cell / 2, y: cell * CGFloat(i / 4) + cell / 2)
                }
                Path { p in
                    p.move(to: CGPoint(x: side / 2, y: 0)); p.addLine(to: CGPoint(x: side / 2, y: side))
                    p.move(to: CGPoint(x: 0, y: side / 2)); p.addLine(to: CGPoint(x: side, y: side / 2))
                }
                .stroke(Palette.lineBold, lineWidth: 2.5)
            }
            .frame(width: side, height: side)
            .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
            .padding(6)
            .background(WoodFrame(radius: 12))
            .frame(width: geo.size.width, height: geo.size.height)
        }
    }
}
