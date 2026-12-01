# Pupdoku design upgrade plan (2026-12-01)

Anthony: "it's still pretty graphically basic". This review is based on the store screenshots (still from Nov 5, before 3.2.1's background and token polish), the UI code and the art pipeline.

## Why it reads as basic
- The pups are small flat faces built from one template and recoloured. Breeds are hard to tell apart, and there are no poses and no bodies. The cause is the SVG-only, no-gradient rule in `gen_breeds.py`, which exists because of Apple's SVG importer.
- The board is flat pastel squares inside a brown frame. Regions are separated by colour only, with no region outlines, no texture and no depth.
- The controls are generic: white pills with emoji (bulb, arrow, tick), and the type is system-rounded throughout.
- Nothing moves. A placement just appears, and a win is a trophy plus text.
- The board screen has big empty bands above and below the board, and no character or mascot.
- Every row of the difficulty list looks the same, with similar noisy mini-boards. Themes are shown as colour swatches, not as a board.

## Tier 1: biggest jump in perceived quality
1. **Painted pup art (raster @3x PNG, not SVG).**
   - 9 breeds, each with a body, a distinct silhouette and personality.
   - 3 states each: idle, placed (pop or wag) and cheer.
   - Generate with the nano-banana / Neatly OpenAI art pipeline, then trim and pack them.
   - Costumes become layered PNGs.
2. **Board material.**
   - Thick, rounded region outlines, the standard Queens look; it's also clearer for colour-blind players.
   - Soft inner shadow on each cell and a subtle per-theme texture (quilt, grass or felt).
   - A wooden or rounded-plush frame instead of the brown line.
3. **Juice.**
   - Placing a pup: it hops in with a dust puff, a light haptic and a sound.
   - Marking an X: the stroke draws itself in.
   - A conflict: a red pulse and a shake on the clashing cells.
   - Completing a row, column or region: a sparkle sweep.
   - A win: the pups parade across the board, then confetti, then Bones fly into the counter.

## Tier 2: polish the frame
4. **One display font** (for example Fredoka or Baloo 2) for titles, numbers and buttons.
5. **A custom icon set and a button system.** Pressable buttons with a 3D base and drawn icons for Hint, Undo, Check and the Bones pill, in place of emoji.
6. **A corgi host mascot** on Home and in the space above the board. It reacts: it cheers on progress, tilts its head on a mistake, and dances on a win.
7. **Difficulty as a kennel path.** A winding map from 5x5 to 9x9 with lock and unlock states, a hero breed per stage and progress stars.
8. **The win screen** becomes a scene: the pups celebrate, the breakdown counts up (time, no-mistake, no-hint) and the Bones total ticks up.

## Tier 3: store-facing
9. **Themes preview** shows a real board with pups in costume, not swatches.
10. **Re-shoot the App Store screenshots** from the new build: real captures, bold coloured backgrounds, device frames and one hero pup per frame. Then nominate for featuring.
11. **Icon refresh** with the new painted corgi. A/B test it with a Product Page Optimization test.

## Constraints
- Swift doesn't compile on Windows. Builds go through the GitHub runner (`ios-release.yml`), so a visual change needs a runner build plus a TestFlight look before shipping.
- Keep Reduce Motion support for every new animation, as SplashView already does.
- Ship Tier 1 as a single release ("3.4 Glow-up") so the screenshots get redone once.
