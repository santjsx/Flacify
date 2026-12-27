package com.flacify.music

import com.flacify.music.core.audio.shuffle.FeistelShuffleEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeistelShuffleEngineTest {

    @Test
    fun edgeCase_emptyLibraryReturnsMinusOne() {
        val engine = FeistelShuffleEngine(initialCount = 0L, initialSeed = 42L)
        assertEquals(-1L, engine.shuffle(0L))
        assertEquals(-1L, engine.unshuffle(0L))
        assertEquals(-1L, engine.next())
        assertEquals(-1L, engine.previous())
        assertEquals(-1L, engine.current())
    }

    @Test
    fun edgeCase_singleTrackAlwaysReturnsZero() {
        val engine = FeistelShuffleEngine(initialCount = 1L, initialSeed = 99L)
        assertEquals(0L, engine.shuffle(0L))
        assertEquals(0L, engine.unshuffle(0L))
        assertEquals(0L, engine.next())
        assertEquals(0L, engine.previous())
    }

    @Test
    fun exactBijectionAndInvertibility_acrossAllRequiredSizes() {
        val sizes = listOf(2, 3, 4, 7, 16, 1_000, 100_000)
        for (n in sizes) {
            val engine = FeistelShuffleEngine(initialCount = n.toLong(), initialSeed = 0x1234_5678_9ABC_DEF0L)
            val seen = BooleanArray(n)
            for (i in 0 until n) {
                val mapped = engine.shuffle(i.toLong()).toInt()
                assertTrue("Out of bounds for N=$n: $mapped", mapped in 0 until n)
                assertTrue("Collision detected for N=$n at i=$i -> $mapped", !seen[mapped])
                seen[mapped] = true
                assertEquals("Inverse mismatch for N=$n at i=$i", i.toLong(), engine.unshuffle(mapped.toLong()))
            }
        }
    }

    @Test
    fun differentSeeds_produceDistinctPermutations() {
        val n = 1000L
        val a = FeistelShuffleEngine(initialCount = n, initialSeed = 111L)
        val b = FeistelShuffleEngine(initialCount = n, initialSeed = 222L)
        val permA = (0L until n).map { a.shuffle(it) }
        val permB = (0L until n).map { b.shuffle(it) }
        assertNotEquals(permA, permB)
    }

    @Test
    fun reshuffle_pinsCurrentSongAtPositionZeroAndPreservesBijection() {
        val n = 500
        val engine = FeistelShuffleEngine(initialCount = n.toLong(), initialSeed = 7L)
        val pinnedSong = 317L
        val first = engine.reshuffle(currentSongIndex = pinnedSong, newSeed = 999L)
        assertEquals(pinnedSong, first)
        assertEquals(pinnedSong, engine.shuffle(0L))
        assertEquals(0L, engine.unshuffle(pinnedSong))

        val seen = BooleanArray(n)
        for (i in 0 until n) {
            val idx = engine.shuffle(i.toLong()).toInt()
            assertTrue("Duplicate after reshuffle: $idx", !seen[idx])
            seen[idx] = true
            assertEquals(i.toLong(), engine.unshuffle(idx.toLong()))
        }
    }

    @Test
    fun cursorNavigation_nextAndPreviousAreExactInverses() {
        val n = 17L
        val engine = FeistelShuffleEngine(initialCount = n, initialSeed = 2026L)
        val start = engine.current()
        val visited = mutableListOf(start)
        repeat((n - 1).toInt()) { visited.add(engine.next()) }
        assertEquals(n.toInt(), visited.toSet().size)

        // Wrap forward to start, then walk backward identically
        assertEquals(start, engine.next())
        for (i in (n - 1).toInt() downTo 0) {
            assertEquals(visited[i], engine.previous())
        }
    }

    @Test
    fun tenTrillionScale_constantTimeAndExactInverse() {
        val tenTrillion = 10_000_000_000_000L
        val engine = FeistelShuffleEngine(initialCount = tenTrillion, initialSeed = 1337L)
        val probes = listOf(0L, 1L, 42L, 999_999L, 5_000_000_000_000L, tenTrillion - 1L)
        for (p in probes) {
            val s = engine.shuffle(p)
            assertTrue("Out of domain for 10^13: $s", s in 0L until tenTrillion)
            assertEquals(p, engine.unshuffle(s))
        }
    }

    @Test
    fun dynamicLibraryUpdate_handlesShrinkAndExpandSafely() {
        val engine = FeistelShuffleEngine(initialCount = 50L, initialSeed = 55L)
        engine.updateCount(newCount = 120L, currentSongIndex = 10L)
        assertEquals(10L, engine.shuffle(0L))
        assertEquals(0L, engine.unshuffle(10L))

        engine.updateCount(newCount = 0L)
        assertEquals(-1L, engine.current())
    }
}
