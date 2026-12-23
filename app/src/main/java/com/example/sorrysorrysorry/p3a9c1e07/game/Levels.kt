package com.example.sorrysorrysorry.p3a9c1e07.game

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateListOf

/** Where a level takes place. */
enum class Scene { HOUSE, TOWN }

enum class Item(val label: String, val meter: String) { NOTHING("Nothing", ""), BOBA("Boba", "Boba"), GROCERY("Grocery bag", "Groceries") }

/** A stop on the route, shown as a green beam with an arrow on the ground pointing to it. */
class Checkpoint(val name: String, val x: Float, val z: Float)

/**
 * One level (spec table). [playable] = built so far; the rest show in the level list as coming soon.
 * Positions are in the neighbourhood ([CityMap]); you start at ([startX], [startZ]) facing -z.
 */
class Level(
    val number: Int,
    val route: String,
    val item: Item,
    val newPeople: String,
    val playable: Boolean,
    val startX: Float = 0f,
    val startZ: Float = 0f,
    /** Turn you to face +z (south) at the start instead of -z, when the first checkpoint is that way. */
    val faceSouth: Boolean = false,
    val checkpoints: List<Checkpoint> = emptyList(),
    val population: Int = 9,
    val cars: Int = 10,
    val walkSpeed: Float = 1f,
    val grandmas: Boolean = true,
    val carts: Boolean = false,
    val scene: Scene = Scene.TOWN,
    val sunset: Boolean = false,
    /** Reckless drivers tear through now and then. */
    val maniacs: Boolean = false,
    /** Shown on the briefing screen. */
    val tip: String = "",
    val intro: String = "",
)

object Levels {
    val all = listOf(
        Level(
            1, "Bedroom to front door (tutorial)", Item.NOTHING, "Sleepy Dad", playable = true, scene = Scene.HOUSE,
            startX = HouseMap.X, startZ = 1.2f,
            checkpoints = listOf(
                Checkpoint("Hallway", HouseMap.X, -4.2f),
                Checkpoint("Grab your keys", HouseMap.X + 2.2f, -9.3f),
                Checkpoint("Front door", HouseMap.X, -13.3f),
            ),
            population = 0, cars = 0, walkSpeed = 0.55f, grandmas = false,
            intro = "You overslept! Follow the green arrow to the front door. Don't bump Sleepy Dad.",
            tip = "Walk into someone and they hold a grudge. When their halo turns green, look at them and bow.",
        ),
        Level(
            2, "Home to the bus stop", Item.BOBA, "Commuter, Grandma, reckless drivers", playable = true,
            startX = 5f, startZ = 10f,
            checkpoints = listOf(
                Checkpoint("Corner shop", 5f, -25f),
                Checkpoint("Park gate", -15f, -35.5f),
                Checkpoint("Duck pond", -15f, -47f),
                Checkpoint("Bus stop", -25f, -64f),
            ),
            population = 10, cars = 10, maniacs = true,
            intro = "Get your boba to the bus stop, through the park. Mind the cars!",
            tip = "Keep the boba upright. If you hear VROOOM, get off the road.",
        ),
        Level(
            3, "Market to home", Item.GROCERY, "Cart Pusher", playable = true,
            startX = -12.9f, startZ = -15.3f, faceSouth = true, sunset = true, maniacs = true,
            checkpoints = listOf(
                Checkpoint("Market gate", -10.4f, -5f),
                Checkpoint("Across the road", 5f, -5f),
                Checkpoint("Your street", 5f, 5f),
                Checkpoint("Home, No. 7", 5.4f, 10.5f),
            ),
            population = 11, carts = true,
            intro = "Get the shopping home before dark. Jump over carts, and don't kick the chairs.",
            tip = "Jump (Space) clears a shopping cart. The bag drops oranges when bumped.",
        ),
        Level(4, "Park to picnic", Item.BOBA, "Dog Walker", playable = false),
        Level(5, "Fair to the fountain", Item.BOBA, "Kid, Mime", playable = false),
        Level(6, "School gate to library", Item.BOBA, "Skater, Influencer", playable = false),
        Level(7, "Pet shop to flat", Item.BOBA, "Gym Guy", playable = false),
        Level(8, "Hospital lobby to ward", Item.BOBA, "Sleepwalker, Stretcher Team", playable = false),
        Level(9, "Bakery to office party", Item.BOBA, "Marching Band", playable = false),
        Level(10, "Night market to Grandma's house", Item.BOBA, "Mascot, everyone", playable = false),
    )

    fun byNumber(n: Int): Level = all.first { it.number == n }
}

/** Saved progress: best stars per level, and which levels are unlocked (finishing unlocks the next). */
object Progress {
    /** Best stars for levels 1..10 (index 0 = level 1). */
    val stars = mutableStateListOf(*Array(Levels.all.size) { 0 })
    private var prefs: SharedPreferences? = null

    fun load(context: Context) {
        val p = context.getSharedPreferences("progress", Context.MODE_PRIVATE)
        prefs = p
        for (i in stars.indices) stars[i] = p.getInt("stars$i", 0)
    }

    /** Levels 1 to 3 are open while the game is being built; each finished level opens the next. */
    fun unlocked(n: Int): Boolean = n <= 3 || stars.getOrElse(n - 2) { 0 } > 0

    fun record(level: Int, earned: Int) {
        val i = level - 1
        if (earned > stars[i]) {
            stars[i] = earned
            prefs?.edit()?.putInt("stars$i", earned)?.apply()
        }
    }
}
