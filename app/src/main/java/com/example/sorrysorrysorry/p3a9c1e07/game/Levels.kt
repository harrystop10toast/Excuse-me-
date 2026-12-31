package com.example.sorrysorrysorry.p3a9c1e07.game

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue

/** Where a level takes place. */
enum class Scene { HOUSE, TOWN, VENUE }

enum class Sky { MORNING, DAY, GOLDEN, SUNSET, NIGHT }

/**
 * What you carry. A bump costs [bumpCost]. It drains while tilted past [tiltLimit] degrees or moved
 * faster than [jerkLimit] m/s. [width] widens you (long or two-handed loads).
 */
enum class Item(
    val label: String,
    val meter: String,
    val bumpCost: Int = 15,
    val tiltLimit: Float = 35f,
    val jerkLimit: Float = 1.8f,
    val width: Float = 0f,
    val spillLines: List<String> = emptyList(),
    val gone: String = "",
) {
    NOTHING("Nothing", ""),
    BOBA("Boba", "Boba", spillLines = listOf("Spilling! Hold it upright!", "Steady... STEADY!", "Your boba! Your precious boba!"), gone = "Boba all gone."),
    GROCERY("Grocery bag", "Groceries", bumpCost = 20, width = 0.05f, spillLines = listOf("Your oranges! Steady!", "The bag is swinging!", "Fruit is escaping!"), gone = "No groceries left."),
    EGGS("Eggs", "Eggs", bumpCost = 25, spillLines = listOf("The eggs are rolling!", "Gently! They're EGGS."), gone = "Scrambled."),
    BALLOONS("Balloons", "Balloons", bumpCost = 20, tiltLimit = 75f, jerkLimit = 3.5f, spillLines = listOf("The strings are slipping!"), gone = "Every balloon has left."),
    BOOKS("Stacked books", "Books", bumpCost = 20, tiltLimit = 22f, spillLines = listOf("The books are sliding!", "Level! Keep it level!"), gone = "The library is very disappointed."),
    FISH("Fish bowl", "Fish water", bumpCost = 25, tiltLimit = 28f, jerkLimit = 1.3f, spillLines = listOf("Sloshing! Gerald looks worried.", "Smoothly! Gerald is in there."), gone = "Gerald is flopping. Gerald is fine. You are not."),
    PIZZA("Pizza boxes", "Pizza", bumpCost = 20, width = 0.2f, spillLines = listOf("The boxes are tipping!", "Mind the sides!"), gone = "The floor has eaten well."),
    CAKE("Cake", "Cake", bumpCost = 34, tiltLimit = 25f, jerkLimit = 1.5f, width = 0.15f, spillLines = listOf("The top tier is leaning!", "Two hands! Gently!"), gone = "It was a lovely cake."),
    VASE("Grandma's vase", "Vase", bumpCost = 50, tiltLimit = 20f, jerkLimit = 1.1f, width = 0.1f, spillLines = listOf("THE VASE!", "That was her mother's vase!"), gone = "The vase is now a mosaic."),
}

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
    val playable: Boolean,
    val startX: Float = 0f,
    val startZ: Float = 0f,
    /** Turn you to face +z (south) at the start instead of -z, when the first checkpoint is that way. */
    val faceSouth: Boolean = false,
    val checkpoints: List<Checkpoint> = emptyList(),
    val population: Int = 9,
    val cars: Int = 10,
    val walkSpeed: Float = 1f,
    /** Who is new here; each is introduced alone, in this order. */
    val cast: List<Kind> = emptyList(),
    val venue: Venue? = null,
    /** At most this many grudges for the third star. */
    val starGrudges: Int = 1,
    val endless: Boolean = false,
    /** Pass the blame: blurt sorry as you bump; miss it and get them to blame someone else. */
    val blame: Boolean = true,
    val scene: Scene = Scene.TOWN,
    val sky: Sky = Sky.DAY,
    /** Reckless drivers tear through now and then. */
    val maniacs: Boolean = false,
    /** Shown on the briefing screen. */
    val tip: String = "",
    val intro: String = "",
) {
    /** 0 on Level 2 up to 1 on Level 10 and Endless: how rude and careless the crowd is. */
    val toughness: Float get() = ((number - 2) / 8f).coerceIn(0f, 1f)

    val newPeople: String get() = (cast.map { it.label } + if (maniacs) listOf("reckless drivers") else emptyList()).ifEmpty { listOf("Sleepy Dad") }.joinToString()
}

object Levels {
    val all = listOf(
        Level(
            1, "Bedroom to front door (tutorial)", Item.NOTHING, playable = true, scene = Scene.HOUSE,
            startX = HouseMap.X, startZ = 1.2f,
            checkpoints = listOf(
                Checkpoint("Hallway", HouseMap.X, -4.2f),
                Checkpoint("Grab your keys", HouseMap.X + 2.2f, -9.3f),
                Checkpoint("Front door", HouseMap.X, -13.3f),
            ),
            population = 0, cars = 0, walkSpeed = 0.55f,
            intro = "You overslept! Follow the green arrow to the front door. Don't bump Sleepy Dad.",
            tip = "Bump someone? Say sorry FAST (B or nod). Too slow and they chase you: lead them into the furniture.",
        ),
        Level(
            2, "Home to the bus stop", Item.BOBA, playable = true,
            startX = 5f, startZ = 10f, sky = Sky.MORNING,
            checkpoints = listOf(
                Checkpoint("Corner shop", 5f, -25f),
                Checkpoint("Park gate", -15f, -35.5f),
                Checkpoint("Duck pond", -15f, -47f),
                Checkpoint("Bus stop", -25f, -64f),
            ),
            population = 16, cars = 10, maniacs = true, walkSpeed = 1.05f, cast = listOf(Kind.GRANDMA),
            intro = "Bus stop, through the park. Bump someone? Say sorry FAST (B or nod).",
            tip = "Too slow to say sorry? Lead your chaser into people or cars. Grandma can't pass a seat.",
        ),
        Level(
            3, "Market to home", Item.GROCERY, playable = true,
            startX = -12.9f, startZ = -15.3f, faceSouth = true, sky = Sky.SUNSET, maniacs = true, walkSpeed = 1.1f,
            checkpoints = listOf(
                Checkpoint("Market gate", -10.4f, -5f),
                Checkpoint("Across the road", 5f, -5f),
                Checkpoint("Your street", 5f, 5f),
                Checkpoint("Home, No. 7", 5.4f, 10.5f),
            ),
            population = 18, cast = listOf(Kind.CART, Kind.GRANDMA),
            intro = "Get the shopping home before dark. Jump over carts, and don't kick the chairs.",
            tip = "Jump (Space) clears a shopping cart. The bag drops oranges when bumped.",
        ),
        Level(
            4, "Park to picnic", Item.EGGS, playable = true, scene = Scene.VENUE, venue = Venue.PARK,
            startX = Venue.PARK.x, startZ = 1f, walkSpeed = 1.15f, population = 20, cars = 0,
            cast = listOf(Kind.DOG, Kind.GRANDMA),
            checkpoints = listOf(
                Checkpoint("Big oak", Venue.PARK.x - 3f, -20f),
                Checkpoint("Duck pond", Venue.PARK.x + 3f, -40f),
                Checkpoint("The picnic", Venue.PARK.x + 0f, -58f),
            ),
            intro = "Deliver the eggs to the picnic. Unbroken, ideally.",
            tip = "Jump over dog leashes. Eggs are fragile.",
        ),
        Level(
            5, "Fair to the fountain", Item.BALLOONS, playable = true, scene = Scene.VENUE, venue = Venue.FAIR,
            startX = Venue.FAIR.x, startZ = 1f, walkSpeed = 1.2f, population = 22, cars = 0,
            cast = listOf(Kind.KID, Kind.MIME),
            checkpoints = listOf(
                Checkpoint("Candy floss", Venue.FAIR.x + 3f, -20f),
                Checkpoint("Big wheel", Venue.FAIR.x - 3f, -42f),
                Checkpoint("The fountain", Venue.FAIR.x + 0f, -59f),
            ),
            intro = "Take the balloons to the fountain.",
            tip = "Ducking makes your balloons spread out wide, so duck only when you must.",
        ),
        Level(
            6, "School gate to library", Item.BOOKS, playable = true, scene = Scene.VENUE, venue = Venue.SCHOOL, sky = Sky.GOLDEN,
            startX = Venue.SCHOOL.x, startZ = 1f, walkSpeed = 1.3f, population = 24, cars = 0,
            cast = listOf(Kind.SKATER, Kind.INFLUENCER),
            checkpoints = listOf(
                Checkpoint("Hopscotch", Venue.SCHOOL.x - 3f, -20f),
                Checkpoint("Hoops", Venue.SCHOOL.x + 3f, -44f),
                Checkpoint("Library doors", Venue.SCHOOL.x + 0f, -63f),
            ),
            intro = "Return the books before the library shuts.",
            tip = "Keep the stack level or it slides.",
        ),
        Level(
            7, "Pet shop to flat", Item.FISH, playable = true, scene = Scene.VENUE, venue = Venue.PET_STREET, sky = Sky.SUNSET,
            startX = Venue.PET_STREET.x, startZ = 1f, walkSpeed = 1.35f, population = 27, cars = 0,
            cast = listOf(Kind.GYM),
            checkpoints = listOf(
                Checkpoint("Bike rack", Venue.PET_STREET.x + 2f, -22f),
                Checkpoint("Flower stall", Venue.PET_STREET.x - 2f, -45f),
                Checkpoint("Your flat", Venue.PET_STREET.x + 0f, -63f),
            ),
            intro = "Get Gerald the fish home.",
            tip = "Move smoothly. Gerald sloshes.",
        ),
        Level(
            8, "Hospital lobby to ward", Item.PIZZA, playable = true, scene = Scene.VENUE, venue = Venue.HOSPITAL,
            startX = Venue.HOSPITAL.x, startZ = 1f, walkSpeed = 1.45f, population = 24, cars = 0,
            cast = listOf(Kind.SLEEPWALKER, Kind.STRETCHER),
            checkpoints = listOf(
                Checkpoint("Reception", Venue.HOSPITAL.x - 2f, -22f),
                Checkpoint("X-ray", Venue.HOSPITAL.x + 2f, -46f),
                Checkpoint("Ward 8", Venue.HOSPITAL.x + 0f, -67f),
            ),
            intro = "The night shift ordered pizza. Run it up to Ward 8.",
            tip = "The boxes are long: mind the sides.",
        ),
        Level(
            9, "Bakery to office party", Item.CAKE, playable = true, scene = Scene.VENUE, venue = Venue.OFFICE,
            startX = Venue.OFFICE.x, startZ = 1f, walkSpeed = 1.5f, population = 28, cars = 0,
            cast = listOf(Kind.BAND),
            starGrudges = 0,
            checkpoints = listOf(
                Checkpoint("Desks", Venue.OFFICE.x - 3f, -24f),
                Checkpoint("Water cooler", Venue.OFFICE.x + 3f, -48f),
                Checkpoint("The party", Venue.OFFICE.x + 0f, -71f),
            ),
            intro = "Bring the cake to the office party. A band is rehearsing. Of course.",
            tip = "Two hands, gently. Watch for the gap in the band.",
        ),
        Level(
            10, "Night market to Grandma's house", Item.VASE, playable = true, scene = Scene.VENUE, venue = Venue.NIGHT_MARKET,
            startX = Venue.NIGHT_MARKET.x, startZ = 1f, walkSpeed = 1.65f, population = 34, cars = 0,
            cast = listOf(Kind.MASCOT, Kind.GRANDMA, Kind.CART, Kind.DOG, Kind.SKATER, Kind.GYM, Kind.MIME, Kind.BAND),
            starGrudges = 0, sky = Sky.NIGHT,
            checkpoints = listOf(
                Checkpoint("Lantern row", Venue.NIGHT_MARKET.x - 3f, -24f),
                Checkpoint("Noodle stall", Venue.NIGHT_MARKET.x + 3f, -48f),
                Checkpoint("Old gate", Venue.NIGHT_MARKET.x - 2f, -66f),
                Checkpoint("Grandma's house", Venue.NIGHT_MARKET.x + 0f, -79f),
            ),
            intro = "Take Grandma her vase. Everyone is out tonight.",
            tip = "One bump takes half the vase. Good luck.",
        ),
    )

    /** Unlocked after Level 10: everyone at once, faster every 20 s, until you lose. */
    val endless = Level(
        11, "Endless", Item.BOBA, playable = true, endless = true, sky = Sky.GOLDEN,
        startX = 5f, startZ = 10f, walkSpeed = 1.3f, population = 32, cars = 10, maniacs = true,
        cast = Kind.entries.filter { it != Kind.COMMUTER && it != Kind.DAD && it != Kind.MUM },
        checkpoints = listOf(
            Checkpoint("Corner shop", 5f, -25f),
            Checkpoint("Across town", -5f, -25f),
            Checkpoint("Park gate", -15f, -35.5f),
            Checkpoint("Duck pond", -15f, -47f),
            Checkpoint("Bus stop", -25f, -55f),
            Checkpoint("Market", -10.4f, -11f),
            Checkpoint("Home", 5f, 5f),
        ),
        intro = "Endless! Everyone is out, and they keep getting faster.",
        tip = "Follow the beam for as long as you can.",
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
        best = p.getInt("endless", 0)
    }

    /** While the game is being tested every level is open. Set to false before submitting. */
    private const val UNLOCK_ALL = false

    var best by mutableIntStateOf(0)
        private set

    fun recordEndless(score: Int) {
        if (score <= best) return
        best = score
        prefs?.edit()?.putInt("endless", score)?.apply()
    }

    /** Each finished level opens the next; 11 is Endless. */
    fun unlocked(n: Int): Boolean = UNLOCK_ALL || n == 1 || stars.getOrElse(n - 2) { 0 } > 0

    fun record(level: Int, earned: Int) {
        val i = level - 1
        if (earned > stars[i]) {
            stars[i] = earned
            prefs?.edit()?.putInt("stars$i", earned)?.apply()
        }
    }
}
