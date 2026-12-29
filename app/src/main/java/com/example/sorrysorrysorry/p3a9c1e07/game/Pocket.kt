package com.example.sorrysorrysorry.p3a9c1e07.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.sqrt

/**
 * Pocket Chaos: a tiny town on your table. Rearrange the little people, then drop one on another.
 * Whoever gets bumped blames their closest neighbour (never straight back at whoever bumped them),
 * who blames theirs, and so on. Positions are in metres on the table top.
 */
object Pocket {
    class Toy(val kind: Kind, val homeX: Float, val homeZ: Float, val reach: Float) {
        var x = homeX
        var z = homeZ
    }

    class Puzzle(val goal: String, val won: (path: List<Int>, brawl: Boolean) -> Boolean)

    /** Grandma's handbag reaches further; the Kid's little arms don't. */
    val toys = listOf(
        Toy(Kind.GRANDMA, -0.45f, -0.28f, 0.46f),
        Toy(Kind.COMMUTER, 0.45f, -0.28f, 0.34f),
        Toy(Kind.MIME, 0f, 0f, 0.34f),
        Toy(Kind.DOG, -0.45f, 0.28f, 0.34f),
        Toy(Kind.KID, 0.45f, 0.28f, 0.28f),
    )

    private val names = listOf("Grandma", "the Commuter", "the Mime", "the Dog Walker", "the Kid")
    fun name(i: Int) = names[i].replaceFirstChar { it.uppercase() }

    val puzzles = listOf(
        Puzzle("Drag all five into one argument.") { path, _ -> path.toSet().size == 5 },
        Puzzle("Drag everyone in, and let Grandma have the last word (no brawl).") { path, brawl ->
            path.toSet().size == 5 && !brawl && path.last() == 0
        },
        Puzzle("All five, ending in a brawl (someone gets blamed twice).") { path, brawl -> path.toSet().size == 5 && brawl },
    )

    const val MOVES = 2
    /** Drop someone closer than this to another person and it counts as a bump. */
    const val BUMP = 0.11f
    const val HALF_WIDTH = 0.55f
    const val HALF_DEPTH = 0.36f

    var puzzle by mutableIntStateOf(0)
        private set
    var movesLeft by mutableIntStateOf(MOVES)
        private set
    /** What the panel says under the goal. */
    var message by mutableStateOf("")
    /** True from the drop until Try again: no more moving. */
    var started by mutableStateOf(false)
    var result by mutableStateOf<Boolean?>(null)

    fun reset() {
        for (t in toys) {
            t.x = t.homeX
            t.z = t.homeZ
        }
        movesLeft = MOVES
        started = false
        result = null
        message = "Pick someone up. Gold line = who they'd blame first."
    }

    fun nextPuzzle() {
        puzzle = (puzzle + 1) % puzzles.size
        reset()
    }

    private fun distance(a: Int, b: Int): Float {
        val dx = toys[a].x - toys[b].x
        val dz = toys[a].z - toys[b].z
        return sqrt(dx * dx + dz * dz)
    }

    /** Everyone [from] can reach, closest first. */
    fun reachable(from: Int): List<Int> =
        toys.indices.filter { it != from && distance(from, it) <= toys[from].reach }.sortedBy { distance(from, it) }

    /** Who [dropped] has landed on, if anyone. */
    fun victimOf(dropped: Int): Int? =
        toys.indices.filter { it != dropped && distance(dropped, it) < BUMP }.minByOrNull { distance(dropped, it) }

    /** The blame chain starting with [culprit] bumping [victim]; the flag says it ended in a brawl. */
    fun chain(culprit: Int, victim: Int): Pair<List<Int>, Boolean> {
        val path = mutableListOf(culprit, victim)
        while (true) {
            val from = path.last()
            val next = reachable(from).firstOrNull { it != path[path.size - 2] } ?: return path to false
            val again = next in path
            path.add(next)
            if (again) return path to true
        }
    }

    /** A move onto empty table. Returns false (and nothing changes) when there are none left. */
    fun spendMove(): Boolean {
        if (movesLeft == 0) {
            message = "No moves left: drop someone ON a person, or Try again."
            return false
        }
        movesLeft--
        message = if (movesLeft == 0) "Now drop someone ON a person to start it." else "$movesLeft move left."
        return true
    }
}
