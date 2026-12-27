package com.flacify.music.core.audio.shuffle

import java.util.concurrent.atomic.AtomicReference
import kotlin.random.Random

/**
 * Zero-memory, O(1) time and O(1) space deterministic Shuffle Engine using a
 * balanced 6-round Format-Preserving Encryption (FPE) Feistel Cipher with
 * cycle-walking over the exact domain [0, count - 1].
 *
 * Guarantees:
 * - Zero lists, arrays, or bitmaps allocated (safe up to N = 10^13+ tracks).
 * - Exact 1-to-1 bijection on [0, N - 1] (zero collisions, zero skipped tracks).
 * - Full O(1) forward (`shuffle` / `next`) and inverse (`unshuffle` / `previous`)
 *   navigation with zero playback history stack.
 * - Lock-free thread safety via [AtomicReference] snapshots.
 */
class FeistelShuffleEngine(
    initialCount: Long = 0L,
    initialSeed: Long = Random.nextLong()
) {
    private data class Snapshot(
        val count: Long,
        val seed: Long,
        val baseOffset: Long,
        val halfBits: Int,
        val halfMask: Long,
        val cursor: Long
    )

    private val stateRef = AtomicReference(buildSnapshot(initialCount, initialSeed, pinnedSongIndex = null, cursor = 0L))

    val count: Long get() = stateRef.get().count
    val seed: Long get() = stateRef.get().seed
    val cursor: Long get() = stateRef.get().cursor

    /**
     * Forward mapping: logical playlist position [position] in [0, N - 1]
     * -> shuffled 0-based track index in [0, N - 1].
     * Returns -1L when N <= 0 or [position] is out of range.
     */
    fun shuffle(position: Long): Long {
        val snap = stateRef.get()
        return shuffleWith(snap, position)
    }

    /** Alias matching player-queue naming. */
    fun getShuffledIndex(logicalPosition: Long): Long = shuffle(logicalPosition)

    /**
     * Inverse mapping: shuffled 0-based track index [shuffledIndex] in [0, N - 1]
     * -> original logical position in [0, N - 1].
     * Returns -1L when N <= 0 or [shuffledIndex] is out of range.
     */
    fun unshuffle(shuffledIndex: Long): Long {
        val snap = stateRef.get()
        return unshuffleWith(snap, shuffledIndex)
    }

    /** Alias matching player-queue naming. */
    fun getLogicalPosition(shuffledIndex: Long): Long = unshuffle(shuffledIndex)

    /**
     * Advances the logical cursor by 1 (wrapping at N) and returns the next shuffled track index.
     * Returns -1L if the library is empty.
     */
    fun next(): Long {
        while (true) {
            val snap = stateRef.get()
            if (snap.count <= 0L) return -1L
            val nextCursor = if (snap.cursor + 1L >= snap.count) 0L else snap.cursor + 1L
            val updated = snap.copy(cursor = nextCursor)
            if (stateRef.compareAndSet(snap, updated)) {
                return shuffleWith(updated, nextCursor)
            }
        }
    }

    /**
     * Steps the logical cursor backward by 1 (wrapping to N - 1) and returns the previous
     * shuffled track index in O(1) without storing a history stack.
     * Returns -1L if the library is empty.
     */
    fun previous(): Long {
        while (true) {
            val snap = stateRef.get()
            if (snap.count <= 0L) return -1L
            val prevCursor = if (snap.cursor <= 0L) snap.count - 1L else snap.cursor - 1L
            val updated = snap.copy(cursor = prevCursor)
            if (stateRef.compareAndSet(snap, updated)) {
                return shuffleWith(updated, prevCursor)
            }
        }
    }

    /** Returns the shuffled track index at the current cursor without moving it. */
    fun current(): Long {
        val snap = stateRef.get()
        return if (snap.count <= 0L) -1L else shuffleWith(snap, snap.cursor)
    }

    /**
     * Generates a new random seed and pins [currentSongIndex] at logical position 0
     * so toggling Shuffle Off -> On never interrupts the playing track.
     */
    fun reshuffle(
        currentSongIndex: Long? = null,
        newSeed: Long = Random.nextLong()
    ): Long {
        while (true) {
            val snap = stateRef.get()
            val pinned = currentSongIndex?.takeIf { it in 0L until snap.count }
            val updated = buildSnapshot(
                count = snap.count,
                seed = newSeed,
                pinnedSongIndex = pinned,
                cursor = 0L
            )
            if (stateRef.compareAndSet(snap, updated)) {
                return if (updated.count <= 0L) -1L else shuffleWith(updated, 0L)
            }
        }
    }

    /**
     * Safely updates the domain size [newCount] when tracks are added or deleted mid-session,
     * preserving [currentSongIndex] at logical position 0 when still valid.
     */
    fun updateCount(newCount: Long, currentSongIndex: Long? = null) {
        while (true) {
            val snap = stateRef.get()
            val sanitized = newCount.coerceAtLeast(0L)
            val pinned = currentSongIndex?.takeIf { it in 0L until sanitized }
            val updatedCursor = when {
                sanitized <= 0L -> 0L
                pinned != null -> 0L
                snap.cursor >= sanitized -> snap.cursor % sanitized
                else -> snap.cursor
            }
            val updated = buildSnapshot(
                count = sanitized,
                seed = snap.seed,
                pinnedSongIndex = pinned,
                cursor = updatedCursor
            )
            if (stateRef.compareAndSet(snap, updated)) return
        }
    }

    private fun shuffleWith(snap: Snapshot, position: Long): Long {
        if (snap.count <= 0L || position < 0L || position >= snap.count) return -1L
        if (snap.count == 1L) return 0L
        val shifted = addMod(position, snap.baseOffset, snap.count)
        return cycleForward(shifted, snap)
    }

    private fun unshuffleWith(snap: Snapshot, shuffledIndex: Long): Long {
        if (snap.count <= 0L || shuffledIndex < 0L || shuffledIndex >= snap.count) return -1L
        if (snap.count == 1L) return 0L
        val rawPos = cycleInverse(shuffledIndex, snap)
        return subMod(rawPos, snap.baseOffset, snap.count)
    }

    private fun cycleForward(input: Long, snap: Snapshot): Long {
        var x = input
        do {
            x = feistelForward(x, snap.seed, snap.halfBits, snap.halfMask)
        } while (x >= snap.count)
        return x
    }

    private fun cycleInverse(input: Long, snap: Snapshot): Long {
        var x = input
        do {
            x = feistelInverse(x, snap.seed, snap.halfBits, snap.halfMask)
        } while (x >= snap.count)
        return x
    }

    private fun buildSnapshot(
        count: Long,
        seed: Long,
        pinnedSongIndex: Long?,
        cursor: Long
    ): Snapshot {
        val safeCount = count.coerceAtLeast(0L)
        if (safeCount <= 1L) {
            return Snapshot(
                count = safeCount,
                seed = seed,
                baseOffset = 0L,
                halfBits = 0,
                halfMask = 0L,
                cursor = 0L
            )
        }
        require(safeCount <= MAX_SUPPORTED_COUNT) {
            "Count $safeCount exceeds supported positive 62-bit domain."
        }
        // Smallest even bit-width (2 * halfBits) such that 2^(2 * halfBits) >= safeCount.
        // Minimum halfBits = 1 ensures N = 2 and N = 3 map cleanly onto domain size 4.
        val neededBits = 64 - java.lang.Long.numberOfLeadingZeros(safeCount - 1L)
        val halfBits = maxOf(1, (neededBits + 1) / 2)
        val halfMask = (1L shl halfBits) - 1L

        val base = Snapshot(
            count = safeCount,
            seed = seed,
            baseOffset = 0L,
            halfBits = halfBits,
            halfMask = halfMask,
            cursor = cursor.coerceIn(0L, safeCount - 1L)
        )
        val baseOffset = if (pinnedSongIndex != null && pinnedSongIndex in 0L until safeCount) {
            cycleInverse(pinnedSongIndex, base)
        } else {
            0L
        }
        return base.copy(baseOffset = baseOffset)
    }

    private fun feistelForward(value: Long, seed: Long, halfBits: Int, halfMask: Long): Long {
        var left = (value ushr halfBits) and halfMask
        var right = value and halfMask
        for (round in 0 until ROUNDS) {
            val nextLeft = right
            val nextRight = left xor roundFunction(right, round, seed, halfMask)
            left = nextLeft
            right = nextRight
        }
        return (left shl halfBits) or right
    }

    private fun feistelInverse(value: Long, seed: Long, halfBits: Int, halfMask: Long): Long {
        var left = (value ushr halfBits) and halfMask
        var right = value and halfMask
        for (round in ROUNDS - 1 downTo 0) {
            val prevRight = left
            val prevLeft = right xor roundFunction(left, round, seed, halfMask)
            left = prevLeft
            right = prevRight
        }
        return (left shl halfBits) or right
    }

    /**
     * Strong non-linear round function based on SplitMix64 mixing constants.
     * Note: Bijectivity holds for ANY deterministic round function in a Feistel network;
     * SplitMix64 guarantees high avalanche quality even for small halfBits.
     */
    private fun roundFunction(input: Long, round: Int, seed: Long, halfMask: Long): Long {
        var z = input + seed + (round.toLong() + 1L) * GOLDEN_GAMMA
        z = (z xor (z ushr 30)) * MIX_1
        z = (z xor (z ushr 27)) * MIX_2
        z = z xor (z ushr 31)
        return z and halfMask
    }

    /** Overflow-safe (a + b) mod m for 0 <= a, b < m. */
    private fun addMod(a: Long, b: Long, mod: Long): Long {
        val rem = mod - a
        return if (b >= rem) b - rem else a + b
    }

    /** Overflow-safe (a - b) mod m for 0 <= a, b < m. */
    private fun subMod(a: Long, b: Long, mod: Long): Long {
        return if (a >= b) a - b else (mod - b) + a
    }

    companion object {
        private const val ROUNDS = 6
        private const val MAX_SUPPORTED_COUNT = 1L shl 62
        private const val GOLDEN_GAMMA = -7046029254386353131L // 0x9E3779B97F4A7C15
        private const val MIX_1 = -4658895280553007687L        // 0xBF58476D1CE4E5B9
        private const val MIX_2 = -7723592293110705685L        // 0x94D049BB133111EB
    }
}
