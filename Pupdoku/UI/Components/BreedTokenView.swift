import SwiftUI

/// Renders a single puppy breed illustration (4.0: painted PNG heads), sized to
/// fit, with an optional event costume overlay (e.g. witch/santa hat) and an
/// optional colorblind 2-letter code in the corner.
///
/// The costume SVGs were drawn for the old 240-unit face template, whose head sat
/// lower in the frame. The painted heads fill the frame, so with a costume on the
/// head is drawn at 80% and nudged down 17% so the brim lands on the forehead
/// (checked against all four costumes with art/painted/raw/_cost.png).
struct BreedTokenView: View {
    let breed: Breed
    var showCode: Bool = false
    var costume: String? = nil

    var body: some View {
        GeometryReader { geo in
            let side = min(geo.size.width, geo.size.height)
            let headScale: CGFloat = costume == nil ? 1 : 0.80
            ZStack(alignment: .top) {
                Image(breed.assetName).resizable().scaledToFit()
                    .frame(width: side * headScale, height: side * headScale)
                    .shadow(color: .black.opacity(0.18), radius: side * 0.04, y: side * 0.03)
                    .padding(.top, costume == nil ? 0 : side * 0.17)
                    .frame(width: side, height: side, alignment: costume == nil ? .center : .top)
                if let costume {
                    Image("costume_\(costume)").resizable().scaledToFit().frame(width: side, height: side)
                }
            }
            .frame(width: side, height: side)
            .frame(width: geo.size.width, height: geo.size.height)
            .overlay(alignment: .bottomTrailing) {
                if showCode {
                    Text(breed.code)
                        .font(.pup(max(9, side * 0.24), .heavy))
                        .foregroundStyle(.white)
                        .padding(.horizontal, 4).padding(.vertical, 1)
                        .background(Palette.ink.opacity(0.75), in: Capsule())
                        .padding(2)
                }
            }
        }
    }
}
