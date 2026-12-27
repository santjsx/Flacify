package com.flacify.music.core.data.artist

import com.flacify.music.core.database.dao.ArtistDao
import com.flacify.music.core.database.entity.ArtistEntity
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Resolves parsed artist credits into stable Room [ArtistEntity] primary keys.
 *
 * Resolution priority:
 * 1. Exact embedded MusicBrainz artist ID (supports homonym disambiguation).
 * 2. Verified alias table lookup (`artist_aliases`).
 * 3. Exact normalized key match on unlinked artists (or matching MusicBrainz ID).
 * 4. Deterministic creation of a new artist record.
 */
@Singleton
class ArtistIdentityResolver @Inject constructor(
    private val artistDao: ArtistDao
) {
    /**
     * Resolves a single [ParsedArtistCredit] into a persisted Artist ID.
     * Must be called on a background dispatcher (typically inside a Room transaction).
     */
    suspend fun resolveArtistId(credit: ParsedArtistCredit, nowMs: Long = System.currentTimeMillis()): Long {
        if (credit.isUnknown || credit.normalizedKey == ArtistNormalizer.UNKNOWN_ARTIST_KEY) {
            return getOrCreateUnknownArtist(nowMs)
        }

        // 1. Exact MusicBrainz ID match (highest confidence, preserves distinct homonyms)
        val mbid = credit.musicBrainzId?.takeIf { it.isNotBlank() }
        if (mbid != null) {
            val byMbid = artistDao.findByMusicBrainzId(mbid)
            if (byMbid != null) {
                maybeUpgradeDisplayName(byMbid, credit.displayName, nowMs)
                return byMbid.id
            }
            // Do not merge into a DIFFERENT verified MusicBrainz artist that shares the same name
            val unlinkedMatch = artistDao.findUnlinkedByNormalizedKey(credit.normalizedKey)
            if (unlinkedMatch != null) {
                val upgradedName = ArtistNormalizer.choosePreferredDisplayName(
                    unlinkedMatch.displayName,
                    credit.displayName
                )
                artistDao.updateIdentity(
                    artistId = unlinkedMatch.id,
                    displayName = upgradedName,
                    musicBrainzId = mbid,
                    updatedAt = nowMs
                )
                return unlinkedMatch.id
            }
            return insertArtist(credit, nowMs)
        }

        // 2. Verified alias table lookup
        val aliasTargetId = artistDao.findArtistIdByAlias(credit.normalizedKey)
        if (aliasTargetId != null) {
            return aliasTargetId
        }

        // 3. Normalized key match — prefer single unlinked identity; avoid collapsing distinct verified homonyms
        val candidates = artistDao.findAllByNormalizedKey(credit.normalizedKey)
        if (candidates.isNotEmpty()) {
            val target = candidates.firstOrNull { it.musicBrainzId == null } ?: candidates.first()
            maybeUpgradeDisplayName(target, credit.displayName, nowMs)
            return target.id
        }

        // 4. Create deterministic new artist record
        return insertArtist(credit, nowMs)
    }

    private suspend fun getOrCreateUnknownArtist(nowMs: Long): Long {
        val existing = artistDao.findUnknownArtist()
        if (existing != null) return existing.id
        return artistDao.insertArtist(
            ArtistEntity(
                displayName = ArtistNormalizer.UNKNOWN_ARTIST_DISPLAY_NAME,
                normalizedKey = ArtistNormalizer.UNKNOWN_ARTIST_KEY,
                isUnknown = true,
                createdAt = nowMs,
                updatedAt = nowMs
            )
        )
    }

    private suspend fun insertArtist(credit: ParsedArtistCredit, nowMs: Long): Long {
        val cleanName = ArtistNormalizer.cleanDisplayName(credit.displayName)
            .ifEmpty { ArtistNormalizer.UNKNOWN_ARTIST_DISPLAY_NAME }
        return artistDao.insertArtist(
            ArtistEntity(
                displayName = cleanName,
                normalizedKey = credit.normalizedKey,
                isUnknown = credit.isUnknown,
                musicBrainzId = credit.musicBrainzId?.takeIf { it.isNotBlank() },
                createdAt = nowMs,
                updatedAt = nowMs
            )
        )
    }

    private suspend fun maybeUpgradeDisplayName(
        existing: ArtistEntity,
        candidate: String,
        nowMs: Long
    ) {
        val preferred = ArtistNormalizer.choosePreferredDisplayName(existing.displayName, candidate)
        if (preferred != existing.displayName) {
            artistDao.updateDisplayName(existing.id, preferred, nowMs)
        }
    }
}
