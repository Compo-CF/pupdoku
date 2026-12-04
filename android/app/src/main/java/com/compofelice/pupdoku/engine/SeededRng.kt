package com.compofelice.pupdoku.engine

/**
 * SplitMix64, bit-for-bit the same stream as the iOS `SeededRNG`, plus the exact algorithms Swift's
 * standard library uses for `Int.random(in:using:)` (Lemire's nearly-divisionless bounded draw) and
 * `Array.shuffle(using:)` (Fisher-Yates from the front). Together these make a (size, seed) pair
 * produce the identical board on both platforms, which keeps the Daily Puzzle the same for everyone.
 */
class SeededRng(seed: ULong) {
    private var state: ULong = if (seed == 0UL) 0x9E3779B97F4A7C15UL else seed

    fun next(): ULong {
        state += 0x9E3779B97F4A7C15UL
        var z = state
        z = (z xor (z shr 30)) * 0xBF58476D1CE4E5B9UL
        z = (z xor (z shr 27)) * 0x94D049BB133111EBUL
        return z xor (z shr 31)
    }

    /** Swift `RandomNumberGenerator.next(upperBound:)` for UInt64: Lemire's method, high word of the product. */
    fun nextBelow(upperBound: ULong): ULong {
        require(upperBound != 0UL)
        var random = next()
        var low = random * upperBound
        if (low < upperBound) {
            val t = (0UL - upperBound) % upperBound
            while (low < t) {
                random = next()
                low = random * upperBound
            }
        }
        return mulHigh(random, upperBound)
    }

    /** Swift `Int.random(in: 0..<n, using:)`. */
    fun nextInt(n: Int): Int = nextBelow(n.toULong()).toInt()

    /** Swift `MutableCollection.shuffle(using:)`. */
    fun <T> shuffle(list: MutableList<T>) {
        if (list.size < 2) return
        var amount = list.size
        var current = 0
        while (amount > 1) {
            val random = nextInt(amount)
            amount -= 1
            val j = current + random
            val tmp = list[current]; list[current] = list[j]; list[j] = tmp
            current += 1
        }
    }

    companion object {
        /** Unsigned 64x64 -> high 64 bits. */
        fun mulHigh(a: ULong, b: ULong): ULong {
            val aLo = a and 0xFFFFFFFFUL; val aHi = a shr 32
            val bLo = b and 0xFFFFFFFFUL; val bHi = b shr 32
            val ll = aLo * bLo
            val lh = aLo * bHi
            val hl = aHi * bLo
            val hh = aHi * bHi
            val mid = (ll shr 32) + (lh and 0xFFFFFFFFUL) + (hl and 0xFFFFFFFFUL)
            return hh + (lh shr 32) + (hl shr 32) + (mid shr 32)
        }

        /** Same as the iOS `SeededRNG.dailySeed(for:)`: (y*10000 + m*100 + d) xor 0xD065EED, UTC date. */
        fun dailySeed(year: Int, month: Int, day: Int, salt: ULong = 0xD065EEDUL): ULong =
            (year.toULong() * 10_000UL + month.toULong() * 100UL + day.toULong()) xor salt
    }
}
