package com.gridaveli.wordsearch.core

/**
 * SplitMix64. Implemented here (rather than using kotlin.random or java.util.Random)
 * so a seed produces the same puzzle on every device, JVM and app version.
 */
class SeededRandom(seed: Long) {
    private var state: Long = seed

    fun nextLong(): Long {
        state += -0x61c8864680b583ebL // 0x9E3779B97F4A7C15
        var z = state
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L // 0xBF58476D1CE4E5B9
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L // 0x94D049BB133111EB
        return z xor (z ushr 31)
    }

    /** Uniform int in [0, bound). */
    fun nextInt(bound: Int): Int {
        require(bound > 0)
        val r = (nextLong() ushr 1) % bound
        return r.toInt()
    }

    fun <T> shuffle(list: MutableList<T>) {
        for (i in list.size - 1 downTo 1) {
            val j = nextInt(i + 1)
            val t = list[i]; list[i] = list[j]; list[j] = t
        }
    }

    companion object {
        /** Stable 64-bit FNV-1a hash, used to derive puzzle seeds from text. */
        fun fnv1a(text: String): Long {
            var h = -0x340d631b7bdddcdbL // 0xcbf29ce484222325
            for (b in text.toByteArray(Charsets.UTF_8)) {
                h = h xor (b.toLong() and 0xff)
                h *= 0x100000001b3L
            }
            return h
        }

        /** The canonical seed for a given language and level. */
        fun seedFor(language: Language, level: Int): Long = fnv1a("gridaveli:${language.code}:$level")
    }
}
