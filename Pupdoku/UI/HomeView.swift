import SwiftUI

/// The main menu: Continue, Play, Daily Puzzle, and access to Stats,
/// Achievements, Shop, and Settings. Owns the flow that starts a game and
/// presents `GameView`.
struct HomeView: View {
    @Environment(GameStore.self) private var store
    @Environment(IAPManager.self) private var iap
    @Environment(HapticsManager.self) private var haptics
    @Environment(DeepLinkRouter.self) private var router

    /// Single enum-driven sheet destination (more robust than several stacked
    /// `.sheet` modifiers, which can conflict on iOS).
    private enum Sheet: Int, Identifiable {
        case picker, stats, achievements, settings, shop, tip, challenge, themes
        var id: Int { rawValue }
    }

    @State private var showGame = false
    @State private var activeSheet: Sheet?
    @State private var isStarting = false
    @State private var challengeForSheet: EventChallenge?

    var body: some View {
        ZStack {
            VStack(spacing: 18) {
                Spacer(minLength: 8)
                logo
                Spacer(minLength: 8)

                VStack(spacing: 12) {
                    if store.hasSavedGame {
                        primaryButton(title: "Continue",
                                      subtitle: store.savedGameLabel,
                                      icon: "play.fill") {
                            haptics.select()
                            store.resumeSavedGame()
                            showGame = true
                        }
                    }

                    primaryButton(title: "Play", subtitle: "Pick a size & difficulty",
                                  icon: "square.grid.3x3.fill", filled: true) {
                        haptics.select(); activeSheet = .picker
                    }

                    dailyButton

                    if let c = EventChallengeCatalog.featured(today: Date().epochDayUTC) {
                        challengeCard(c)
                    }
                }
                .padding(.horizontal, 24)

                Spacer(minLength: 8)
                utilityRow
                    .padding(.horizontal, 24)

                if !iap.subscriptionActive {
                    paradeStrip
                        .padding(.horizontal, 24)
                }

                BannerAdSlot()
            }
            .pupBackground()
            .overlay(alignment: .topTrailing) { bonesPill.padding(.trailing, 20).padding(.top, 8) }

            if isStarting {
                Color.black.opacity(0.15).ignoresSafeArea()
                VStack(spacing: 12) {
                    ProgressView().controlSize(.large)
                    Text("Fetching a fresh board…")
                        .font(.pup(14, .semibold))
                        .foregroundStyle(Palette.ink)
                }
                .pupCard()
            }
        }
        .fullScreenCover(isPresented: $showGame, onDismiss: maybeSurfaceTip) { GameView() }
        .sheet(item: $activeSheet) { sheet in
            switch sheet {
            case .picker:
                DifficultySelectView { spec in
                    activeSheet = nil
                    start { await store.startNewGame(spec: spec) }
                }
            case .stats:        StatsView()
            case .achievements: AchievementsView()
            case .settings:     SettingsView()
            case .shop:         ShopView()
            case .tip:          TipReminderView()
            case .themes:       ThemesView()
            case .challenge:
                if let c = challengeForSheet {
                    EventChallengeView(challenge: c) {
                        activeSheet = nil
                        start { await store.startDaily() }
                    }
                }
            }
        }
        .task { await runDemoIfNeeded() }
        .onChange(of: router.pendingRoute) { _, route in
            // Warm launch: the app was already open when the link was tapped.
            consumeDeepLink(route)
        }
        .onAppear {
            // Cold launch: a link set the route before Home appeared. Wait for
            // the splash to fade out before presenting the sheet.
            guard router.pendingRoute != nil else { return }
            Task {
                try? await Task.sleep(nanoseconds: 2_200_000_000)
                consumeDeepLink(router.pendingRoute)
            }
        }
    }

    /// Opens the Shop when a `pupdoku://event…` deep link arrives (e.g. the App
    /// Store Winter Pass In-App Event). Unknown or nil routes are ignored, and
    /// onboarding / an active game are never interrupted.
    private func consumeDeepLink(_ route: DeepLinkRouter.Route?) {
        guard let route else { return }
        router.pendingRoute = nil
        guard store.state.hasSeenOnboarding, !showGame else { return }
        switch route {
        case .shop:
            activeSheet = .shop
        case .challenge(let id):
            guard let c = EventChallengeCatalog.challenge(id) else { return }
            challengeForSheet = c
            activeSheet = .challenge
        }
    }

    private func challengeCard(_ c: EventChallenge) -> some View {
        let today = Date().epochDayUTC
        let progress = store.state.challengeProgress(c)
        let done = store.state.isChallengeComplete(c)
        let subtitle: String
        if c.isUpcoming(today: today) { subtitle = "Starts \(c.dateLabel.components(separatedBy: " - ").first ?? c.dateLabel) · solve \(c.goal) Dailies" }
        else if done { subtitle = "Complete! \(ThemeCatalog.theme(c.rewardThemeId).name) theme unlocked" }
        else { subtitle = "\(progress)/\(c.goal) Dailies · \(c.daysLeft(today: today)) days left" }
        return Button {
            haptics.select(); challengeForSheet = c; activeSheet = .challenge
        } label: {
            HStack(spacing: 14) {
                Text(c.emoji).font(.system(size: 26))
                VStack(alignment: .leading, spacing: 2) {
                    Text(c.name).font(.pup(16, .heavy))
                    Text(subtitle).font(.pup(12, .medium))
                        .foregroundStyle(Palette.inkSoft)
                }
                Spacer(minLength: 4)
                Image(systemName: "chevron.right").font(.system(size: 13, weight: .bold)).foregroundStyle(Palette.inkSoft)
            }
            .foregroundStyle(Palette.ink)
            .padding(.horizontal, 18).padding(.vertical, 12)
            .frame(maxWidth: .infinity)
            .background(Palette.card, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 18).stroke(Color(hex: "B79CF2").opacity(0.7), lineWidth: 1.5))
        }
        .buttonStyle(.plain)
    }

    // MARK: - Pieces

    private var bonesPill: some View {
        Button { haptics.select(); activeSheet = .shop } label: {
            Text("🦴 \(store.bones)")
                .font(.pup(14, .heavy))
                .foregroundStyle(Palette.ink)
                .padding(.horizontal, 13).padding(.vertical, 6)
                .background(Palette.card, in: Capsule())
                .shadow(color: .black.opacity(0.10), radius: 6, y: 2)
        }
        .buttonStyle(.plain)
    }

    private var paradeStrip: some View {
        Button { haptics.select(); activeSheet = .shop } label: {
            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 2) {
                    Text("🎪 Parade Pass")
                        .font(.pup(15, .heavy))
                    Text("Ad-free · unlimited hints")
                        .font(.pup(12, .medium)).opacity(0.92)
                }
                Spacer(minLength: 8)
                Text("Try it")
                    .font(.pup(13, .heavy))
                    .foregroundStyle(Palette.paradeInk)
                    .padding(.horizontal, 16).padding(.vertical, 9)
                    .background(.white, in: Capsule())
            }
            .foregroundStyle(.white)
            .padding(.horizontal, 16).padding(.vertical, 14)
            .frame(maxWidth: .infinity)
            .background(Gradients.parade, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
            .shadow(color: Palette.parade1.opacity(0.35), radius: 12, x: 0, y: 6)
        }
        .buttonStyle(.plain)
    }

    private var logo: some View {
        VStack(spacing: 6) {
            MascotView(pose: .wave).frame(width: 132, height: 132)
            Text("Pupdoku")
                .font(.pup(44, .black))
                .foregroundStyle(Palette.ink)
            Text("Find the hidden puppies")
                .font(.pup(14, .semibold))
                .foregroundStyle(Palette.inkSoft)
        }
    }

    private var dailyButton: some View {
        Button {
            haptics.select()
            start { await store.startDaily() }
        } label: {
            HStack(spacing: 14) {
                Text("🦴").font(.system(size: 28))
                VStack(alignment: .leading, spacing: 2) {
                    Text("Daily Puzzle").font(.pup(18, .heavy))
                    Text(DailyPuzzle.label(for: Date())).font(.pup(12, .medium))
                        .foregroundStyle(Palette.inkSoft)
                }
                Spacer()
                if store.state.dailyStreak > 0 {
                    VStack(spacing: 0) {
                        Text("🔥\(store.state.dailyStreak)").font(.pup(16, .heavy))
                        Text("streak").font(.pup(10, .medium)).foregroundStyle(Palette.inkSoft)
                    }
                }
            }
            .foregroundStyle(Palette.ink)
            .padding(.horizontal, 18).padding(.vertical, 16)
            .frame(maxWidth: .infinity)
            .overlay(RoundedRectangle(cornerRadius: 20).stroke(Palette.daily1.opacity(0.45), lineWidth: 1.5))
        }
        .buttonStyle(PupPressStyle(base: Palette.daily2.opacity(0.55), radius: 20, depth: 5))
    }

    private var utilityRow: some View {
        HStack(spacing: 12) {
            utilityButton("chart.bar.fill", "Stats") { activeSheet = .stats }
            utilityButton("rosette", "Awards") { activeSheet = .achievements }
            utilityButton("cart.fill", "Shop") { activeSheet = .shop }
            utilityButton("gearshape.fill", "Settings") { activeSheet = .settings }
        }
    }

    // MARK: - Buttons

    @ViewBuilder
    private func primaryButton(title: String, subtitle: String?, icon: String,
                               filled: Bool = false, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 14) {
                Image(systemName: icon).font(.system(size: 22, weight: .bold))
                VStack(alignment: .leading, spacing: 2) {
                    Text(title).font(.pup(20, .heavy))
                    if let subtitle {
                        Text(subtitle).font(.pup(12, .medium))
                            .foregroundStyle(filled ? .white.opacity(0.9) : Palette.inkSoft)
                    }
                }
                Spacer()
            }
            .foregroundStyle(filled ? .white : Palette.ink)
            .padding(.horizontal, 20).padding(.vertical, 18)
            .frame(maxWidth: .infinity)
        }
        .buttonStyle(filled ? PupPressStyle.pupPrimary : PupPressStyle(radius: 20, depth: 5))
    }

    @ViewBuilder
    private func utilityButton(_ icon: String, _ label: String, action: @escaping () -> Void) -> some View {
        Button(action: { haptics.select(); action() }) {
            VStack(spacing: 5) {
                Image(systemName: icon).font(.system(size: 20, weight: .semibold))
                Text(label).font(.pup(11, .bold))
            }
            .foregroundStyle(Palette.ink)
            .frame(maxWidth: .infinity)
            .padding(.vertical, 14)
        }
        .buttonStyle(.pupPress)
    }

    // MARK: - Flow

    /// DemoMode (launch argument) routing for screenshots / the release ad.
    private func runDemoIfNeeded() async {
        guard let mode = DemoMode.mode else { return }
        try? await Task.sleep(nanoseconds: 600_000_000)
        switch mode {
        case "picker": activeSheet = .picker
        case "themes": activeSheet = .themes
        case "board", "clash", "play", "win":
            store.startDemoGame(spec: PuzzleSpec(difficulty: .easy), seed: DemoMode.seed)
            showGame = true
        default: break
        }
    }

    private func start(_ work: @escaping () async -> Void) {
        isStarting = true
        Task {
            await work()
            isStarting = false
            if store.session != nil { showGame = true }
        }
    }

    private func maybeSurfaceTip() {
        // After a game, occasionally surface the gentle tip reminder — but never
        // in the same session as the App Store review prompt.
        guard !ReviewManager.didPromptThisSession else { return }
        if iap.tipReminderEligible {
            iap.recordTipPromptShown()
            ReviewManager.didPromptThisSession = true
            activeSheet = .tip
        }
    }
}
