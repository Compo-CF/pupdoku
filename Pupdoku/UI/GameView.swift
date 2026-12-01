import SwiftUI

/// The play screen: header (timer + puppies-placed), the board, and controls.
/// Interaction is tap-to-cycle (empty -> X -> puppy). No ads ever appear during a
/// puzzle; a sparse interstitial may show only after finishing one.
struct GameView: View {
    @Environment(GameStore.self) private var store
    @Environment(AdManager.self) private var ads
    @Environment(HapticsManager.self) private var haptics
    @Environment(SoundManager.self) private var sound
    @Environment(GameCenterManager.self) private var gameCenter
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.dismiss) private var dismiss
    @Environment(\.requestReview) private var requestReview

    @State private var showWin = false
    @State private var showHintOptions = false
    @State private var showShop = false
    @State private var pendingReviewRequest = false

    private let clock = Timer.publish(every: 1, on: .main, in: .common).autoconnect()

    var body: some View {
        Group {
            if let session = store.session { content(session) }
            else { Color.clear.onAppear { dismiss() } }
        }
    }

    @ViewBuilder
    private func content(_ session: QueensSession) -> some View {
        VStack(spacing: 14) {
            header(session)

            BoardView(session: session, appearance: appearance) { flat in
                tap(flat, in: session)
            }
            .padding(.horizontal, 16)

            mascotRow(session)

            GameControlsBar(
                session: session,
                hintBalance: store.hintBalance,
                onUndo: { haptics.assist(); session.undo() },
                onHint: requestHint,
                onClear: { haptics.assist(); session.clearBoard() }
            )
            .padding(.horizontal, 16)

            // Fills the space beneath the board: a Parade Pass upsell for free
            // players, or a Bones/streak/progress strip for subscribers. No banner
            // over the board — reviews dislike ads around active play.
            SmartStripView(difficulty: session.difficulty) { showShop = true }
                .padding(.horizontal, 16)
                .padding(.top, 2)

            Spacer(minLength: 0)
        }
        .pupBackground()
        .navigationBarBackButtonHidden(true)
        .onReceive(clock) { _ in if scenePhase == .active { session.tick() } }
        .task { await runDemo(session) }
        .onChange(of: session.status) { _, status in if status == .won { handleWin() } }
        .onChange(of: session.lastPlacedFlash) { _, v in
            if v != nil { DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) { session.clearFlash() } }
        }
        .fullScreenCover(isPresented: $showWin, onDismiss: requestReviewIfPending) {
            WinView(
                spec: session.puzzle.spec,
                elapsed: session.elapsed,
                mistakes: session.mistakes,
                hintsUsed: session.hintsUsed,
                isDaily: store.isDaily,
                bonesEarned: store.lastWinBones,
                bestTime: store.state.bestTime(for: session.puzzle.spec),
                newlyUnlocked: store.lastUnlockedAchievements,
                challengeNote: store.state.lastChallengeNote,
                onPlayAgain: { Task { await playAgain(session.puzzle.spec) } },
                onHome: { finishToHome() }
            )
        }
        .sheet(isPresented: $showShop) { ShopView() }
        .confirmationDialog("Out of hints", isPresented: $showHintOptions, titleVisibility: .visible) {
            Button(ads.rewardedReady ? "Watch an ad for a hint" : "Loading ad…") { watchRewardedHint() }
                .disabled(!ads.rewardedReady)
            if store.bones >= GameStore.hintBonesCost {
                Button("Use \(GameStore.hintBonesCost) Bones 🦴") {
                    if store.useHintWithBones() { haptics.assist(); sound.hint() }
                }
            }
            Button("Get more hints") { showShop = true }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("You are out of hints. Watch a short ad for one, or grab a hint pack.")
        }
    }

    @ViewBuilder
    private func header(_ session: QueensSession) -> some View {
        HStack {
            Button {
                store.stashCurrentGame(); dismiss()
            } label: {
                Image(systemName: "chevron.left").font(.system(size: 18, weight: .bold))
                    .foregroundStyle(Palette.ink).frame(width: 40, height: 40)
                    .background(Palette.card, in: Circle()).shadow(color: .black.opacity(0.06), radius: 5, y: 2)
            }
            Spacer()
            VStack(spacing: 1) {
                Text(store.isDaily ? "Daily" : session.difficulty.subtitle)
                    .font(.pup(16, .heavy))
                Text("\(session.difficulty.sizeLabel) · \(session.difficulty.displayName)")
                    .font(.pup(12, .medium)).foregroundStyle(Palette.inkSoft)
            }
            Spacer()
            VStack(alignment: .trailing, spacing: 1) {
                if store.state.showTimer {
                    Text(formatClock(session.elapsed))
                        .font(.pup(16, .heavy).monospacedDigit())
                }
                Text("🐶 \(session.puppyCount)/\(session.n)")
                    .font(.pup(12, .semibold)).foregroundStyle(Palette.inkSoft)
            }
            .frame(minWidth: 52, alignment: .trailing)
        }
        .foregroundStyle(Palette.ink).padding(.horizontal, 16).padding(.top, 8)
    }

    /// 4.0: the corgi host sits under the board and reacts to play: thinks when
    /// pups clash, cheers when one pup is left, otherwise waves you on.
    private func mascotRow(_ session: QueensSession) -> some View {
        let clash = !session.conflicts.isEmpty
        let left = session.n - session.puppyCount
        let pose: MascotPose = clash ? .think : (left <= 1 ? .cheer : .wave)
        let line: String
        if clash {
            line = "Ruh-roh, two pups are too close! Check the red ones."
        } else if session.puppyCount == 0 {
            line = "One pup per row, column & color. No touching, even diagonally!"
        } else if left == 1 {
            line = "Just one more pup to find!"
        } else {
            line = "\(session.puppyCount) of \(session.n) pups found. Keep sniffing!"
        }
        return HStack(alignment: .center, spacing: 14) {
            MascotView(pose: pose)
                .frame(width: 64, height: 64)
                .animation(.spring(response: 0.35, dampingFraction: 0.6), value: pose)
            SpeechBubble(text: line)
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 16)
    }

    private var appearance: BoardAppearance {
        BoardAppearance(highlightConflicts: store.state.highlightConflicts,
                        colorblindLabels: store.state.colorblindLabels, regionColors: ThemeCatalog.theme(store.selectedThemeId).colors, costumeId: ThemeCatalog.costumeId(for: store.selectedThemeId))
    }

    private func tap(_ flat: Int, in session: QueensSession) {
        let before = session.state(at: flat)
        session.cycle(flat)
        let after = session.state(at: flat)
        haptics.select()
        switch after {
        case .puppy: sound.place()
        case .marked: sound.note()
        case .empty: if before == .puppy { sound.note() }
        }
    }

    /// DemoMode only: plays the fixed board like a person would (rule-outs, then pups).
    private func runDemo(_ session: QueensSession) async {
        guard let mode = DemoMode.mode, ["board", "clash", "play", "win"].contains(mode) else { return }
        let n = session.n
        let sol = session.puzzle.solutionCols
        func place(_ flat: Int, wait: UInt64) async {
            while session.state(at: flat) != .puppy {
                tap(flat, in: session)
                try? await Task.sleep(nanoseconds: wait)
            }
        }
        func mark(_ flat: Int, wait: UInt64) async {
            guard session.state(at: flat) == .empty else { return }
            tap(flat, in: session)
            try? await Task.sleep(nanoseconds: wait)
        }
        try? await Task.sleep(nanoseconds: 900_000_000)
        switch mode {
        case "board":
            for r in 0..<3 { await place(r * n + sol[r], wait: 60_000_000) }
            for c in 0..<n where c != sol[3] && abs(c - sol[2]) > 1 { await mark(3 * n + c, wait: 40_000_000) }
        case "clash":
            await place(0 * n + sol[0], wait: 60_000_000)
            let wrong = 1 * n + min(n - 1, sol[0] + 1)      // diagonal neighbour: touches the first pup
            await place(wrong, wait: 60_000_000)
        default:
            let fast = mode == "win"
            if fast { session.tick(184) }   // a realistic solve time on the store screenshot
            for r in 0..<n {
                if !fast {
                    // rule out a couple of cells in the row first, like a real solve
                    for c in 0..<n where c != sol[r] && abs(c - sol[r]) >= 2 {
                        await mark(r * n + c, wait: 260_000_000)
                        if c > sol[r] + 2 { break }
                    }
                }
                await place(r * n + sol[r], wait: fast ? 40_000_000 : 330_000_000)
                if !fast { try? await Task.sleep(nanoseconds: 450_000_000) }
            }
        }
    }

    private func requestHint() {
        if store.useHintFromBalance() { haptics.assist(); sound.hint() }
        else { showHintOptions = true }
    }

    private func watchRewardedHint() {
        guard let root = UIApplication.topViewController() else { return }
        ads.showRewarded(from: root, onReward: { if store.revealWithRewardedHint() { haptics.assist(); sound.hint() } })
    }

    private func handleWin() {
        haptics.win(); sound.win()
        let unlocked = store.recordWinFromSession()
        Task {
            await gameCenter.report(state: store.state)
            await gameCenter.reportAchievements(store.state.unlockedAchievements)
        }
        if !unlocked.isEmpty { haptics.unlock(); sound.unlock() }
        if ReviewManager.shouldRequest(totalWins: store.state.totalWins) { pendingReviewRequest = true }
        showWin = true
    }

    private func requestReviewIfPending() {
        guard pendingReviewRequest else { return }
        pendingReviewRequest = false
        ReviewManager.recordRequested()
        requestReview()
    }

    private func playAgain(_ spec: PuzzleSpec) async {
        showWin = false
        maybeShowInterstitial()
        await store.startNewGame(spec: spec)
    }

    private func finishToHome() {
        showWin = false
        maybeShowInterstitial()
        store.abandonCurrentGame()
        dismiss()
    }

    private func maybeShowInterstitial() {
        guard let root = UIApplication.topViewController() else { return }
        ads.showInterstitialIfReady(from: root, totalWins: store.state.totalWins)
    }
}
