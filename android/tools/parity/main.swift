// Parity fingerprints from the real iOS engine sources (compiled on Linux in CI).
// The Kotlin test ParityFingerprintTest writes the same lines; CI diffs the two files.
import Foundation

let seeds: [UInt64] = [0, 1, 2, 42, 12345, 0xDEADBEEF, 9_876_543_210, 0xFFFF_FFFF_FFFF_FFFF]
var lines: [String] = []
for d in Difficulty.allCases {
    for s in seeds {
        let p = QueensPuzzle.generate(spec: PuzzleSpec(difficulty: d), seed: s)
        lines.append("gen \(d.rawValue) \(s) \(p.regionOf.map(String.init).joined(separator: ",")) \(p.solutionCols.map(String.init).joined(separator: ","))")
    }
}
var cal = Calendar(identifier: .gregorian)
cal.timeZone = TimeZone(identifier: "UTC")!
for day in 0..<21 {
    let start = cal.date(from: DateComponents(year: 2026, month: 12, day: 1, hour: 12))!
    let date = cal.date(byAdding: .day, value: day, to: start)!
    let c = cal.dateComponents([.year, .month, .day], from: date)
    let p = DailyPuzzle.puzzle(for: date)
    let label = String(format: "%04d-%02d-%02d", c.year!, c.month!, c.day!)
    lines.append("daily \(label) \(p.difficulty.rawValue) \(p.seed) \(p.regionOf.map(String.init).joined(separator: ",")) \(p.solutionCols.map(String.init).joined(separator: ","))")
}
print(lines.joined(separator: "\n"))
