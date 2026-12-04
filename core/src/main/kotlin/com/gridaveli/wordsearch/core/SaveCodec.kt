package com.gridaveli.wordsearch.core

/**
 * JSON encoding of everything that is auto-saved. The full board and placements are
 * stored (not just the seed) so a restored puzzle is exact even if the generator or
 * word banks change in a later app version.
 */
object SaveCodec {
    const val VERSION = 1L

    // ---------- GameState ----------
    fun encodeGame(s: GameState): String = Json.write(
        mapOf(
            "v" to VERSION,
            "lang" to s.puzzle.language.code,
            "level" to s.puzzle.level,
            "seed" to s.puzzle.seed,
            "size" to s.puzzle.size,
            "letters" to s.puzzle.letters,
            "placements" to s.puzzle.placements.map {
                mapOf("w" to it.word, "r" to it.start.row, "c" to it.start.col, "d" to it.direction.code)
            },
            "found" to s.found.entries.sortedBy { it.key }.map { (k, cells) ->
                mapOf("i" to k, "cells" to cells.flatMap { listOf(it.row, it.col) })
            },
            "hints" to s.hintStages.entries.sortedBy { it.key }.map { mapOf("i" to it.key, "stage" to it.value) },
            "hintsUsed" to s.hintsUsed,
            "points" to s.pointsAwarded,
        )
    )

    fun decodeGame(text: String): GameState {
        val m = obj(Json.parse(text))
        val lang = Language.fromCode(m.str("lang")) ?: error("unknown language")
        val puzzle = Puzzle(
            language = lang,
            level = m.int("level"),
            seed = m.long("seed"),
            size = m.int("size"),
            letters = m.str("letters"),
            placements = m.list("placements").map {
                val p = obj(it)
                Placement(p.str("w"), Cell(p.int("r"), p.int("c")), Direction.fromCode(p.str("d")))
            },
        )
        val found = m.list("found").associate {
            val f = obj(it)
            val flat = f.list("cells").map { n -> (n as Long).toInt() }
            f.int("i") to flat.chunked(2).map { (r, c) -> Cell(r, c) }
        }
        val hints = m.list("hints").associate { val h = obj(it); h.int("i") to h.int("stage") }
        return GameState(puzzle, found, hints, m.int("hintsUsed"), m.int("points"))
    }

    // ---------- LanguageProgress ----------
    fun encodeProgress(p: LanguageProgress): String = Json.write(
        mapOf(
            "v" to VERSION, "lang" to p.language.code, "level" to p.level, "hints" to p.hints,
            "completed" to p.puzzlesCompleted, "score" to p.score,
        )
    )

    fun decodeProgress(text: String): LanguageProgress {
        val m = obj(Json.parse(text))
        return LanguageProgress(
            language = Language.fromCode(m.str("lang")) ?: error("unknown language"),
            level = m.int("level"), hints = m.int("hints"),
            puzzlesCompleted = m.int("completed"), score = m.long("score"),
        )
    }

    // ---------- PlayerProfile ----------
    fun encodeProfile(p: PlayerProfile): String = Json.write(
        mapOf(
            "v" to VERSION,
            "wordsFound" to p.wordsFound,
            "puzzlesCompleted" to p.puzzlesCompleted,
            "hintFree" to p.hintFreePuzzles,
            "maxSize" to p.maxSizeCompleted,
            "totalScore" to p.totalScore,
            "completedKeys" to p.completedKeys.sorted(),
            "unlocked" to p.unlocked.map { it.key }.sorted(),
            "synced" to p.syncedAchievements.map { it.key }.sorted(),
            "syncedScore" to p.syncedScore,
        )
    )

    fun decodeProfile(text: String): PlayerProfile {
        val m = obj(Json.parse(text))
        fun achievements(k: String) = m.list(k).mapNotNull { Achievement.fromKey(it as String) }.toSet()
        return PlayerProfile(
            wordsFound = m.long("wordsFound"),
            puzzlesCompleted = m.int("puzzlesCompleted"),
            hintFreePuzzles = m.int("hintFree"),
            maxSizeCompleted = m.int("maxSize"),
            totalScore = m.long("totalScore"),
            completedKeys = m.list("completedKeys").map { it as String }.toSet(),
            unlocked = achievements("unlocked"),
            syncedAchievements = achievements("synced"),
            syncedScore = m.long("syncedScore"),
        )
    }

    // ---------- helpers ----------
    @Suppress("UNCHECKED_CAST")
    private fun obj(v: Any?) = v as? Map<String, Any?> ?: error("expected object")
    private fun Map<String, Any?>.str(k: String) = this[k] as? String ?: error("missing $k")
    private fun Map<String, Any?>.long(k: String) = (this[k] as? Number)?.toLong() ?: error("missing $k")
    private fun Map<String, Any?>.int(k: String) = long(k).toInt()
    private fun Map<String, Any?>.list(k: String) = this[k] as? List<*> ?: error("missing $k")
}
