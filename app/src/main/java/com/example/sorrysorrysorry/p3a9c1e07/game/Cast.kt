package com.example.sorrysorrysorry.p3a9c1e07.game

/** How a follower interrupts you once it's their turn. */
enum class Attack {
    RANT, // shouts, and a speech bubble blocks one side of your view
    BAG, // handbag swing: duck
    RAM, // charges in a straight line: move or jump
    SHAKE, // hands you a protein shake: both hands busy, the load is twice as touchy
    RING, // a ring light covers one side of your view
    MUM, // calls his mum, who rushes through
    LUNGE, // the dog jumps at what you're carrying: step away or STOP
    BLOCK, // copies your moves and stands in your way
    CIRCLE, // skates round you: hold still
    ARM, // a sleeping arm blocks part of your view
    POLE, // the IV pole sweeps at head height: duck
    CYMBAL, // cymbals crash by your head: lean away
    HUG, // tries to hug you: keep away or STOP
}

/**
 * Everyone you can meet. [slots] = how many can be on the street at once, [radius] = how wide they
 * are to walk into, [speed] = times the level's walking speed.
 */
enum class Kind(
    val label: String,
    val slots: Int,
    val radius: Float,
    val speed: Float,
    val attack: Attack,
    /** Said as they're introduced, alone, ahead of you. */
    val intro: String,
    val bumps: List<String>,
    val comesBack: String,
    val warn: String,
    val forgives: List<String>,
) {
    COMMUTER(
        "Commuter", 28, 0.45f, 1f, Attack.RANT, "",
        listOf("\"Hey! Watch it!\"", "\"OW! My toe!\"", "\"I will remember your face.\"", "\"Unbelievable. UNBELIEVABLE.\"", "\"Do you MIND?!\"", "\"My new shoes!\"", "\"I was ON A CALL!\""),
        "\"THERE you are!\"", "He's taking a very deep breath...",
        listOf("\"Aw, you're alright.\"", "\"Apology accepted. Mind the step.\"", "\"Well. That was very polite.\""),
    ),
    GRANDMA(
        "Grandma", 6, 0.45f, 0.5f, Attack.BAG, "Here comes Grandma. Slow... suspiciously slow.",
        listOf("\"My hip! You'll be hearing from me, young one!\"", "\"In MY day we said excuse me!\"", "\"I've got a handbag and I'm not afraid to use it.\""),
        "Grandma's back. She walked faster this time.", "Grandma winds up her handbag... DUCK!",
        listOf("\"Such manners! Have a boiled sweet.\"", "\"Oh, you remind me of my grandson. Off you go.\""),
    ),
    CART(
        "Cart Pusher", 4, 0.45f, 0.8f, Attack.RAM, "Squeak... squeak... a Cart Pusher. Jump over or get out of the way.",
        listOf("\"My melons!\"", "\"Mind the cart! MIND THE CART!\"", "\"That's my good wheel!\""),
        "Squeak, squeak. The Cart Pusher found you.", "Squeeeak... the cart is lining you up. GET READY!",
        listOf("\"Aw. Have an orange. No hard feelings.\"", "\"Fine. But my wheel forgives nobody.\""),
    ),
    DAD(
        "Sleepy Dad", 1, 0.45f, 1f, Attack.RANT, "",
        listOf("\"Ow. My toes. At THIS hour?\"", "\"Watch it, sleepyhead. Oh wait, that's me.\"", "\"Kids these days. Apologise.\""),
        "Dad followed you, mug in hand.", "",
        listOf("\"That's my kid. Now go, you're late!\""),
    ),
    DOG(
        "Dog Walker", 4, 0.45f, 0.9f, Attack.LUNGE, "WOOF! A Dog Walker. That leash is stretched low: jump it.",
        listOf("\"Careful! Biscuit is SENSITIVE!\"", "\"You stepped over my dog without asking!\""),
        "Biscuit tracked you down.", "Biscuit is crouching... STEP AWAY!",
        listOf("\"Biscuit says you're a good one.\"", "\"Shake a paw and we'll forget it.\""),
    ),
    KID(
        "Kid with Balloon", 4, 0.35f, 0.9f, Attack.MUM, "A kid with a balloon. Zig. Zag. Zig.",
        listOf("\"MY BALLOON!\"", "\"I'm telling my MUM!\""),
        "The kid is back. Looking very smug.", "\"MUUUUUM!\" ...Here she comes. MOVE!",
        listOf("\"Fine. You can be my friend.\"", "\"Mum says you said sorry nicely.\""),
    ),
    MUM(
        "Mum", 1, 0.5f, 1f, Attack.RAM, "",
        listOf("\"Excuse ME.\""), "", "",
        listOf("\"Hmph.\""),
    ),
    MIME(
        "Mime", 4, 0.75f, 0.6f, Attack.BLOCK, "A Mime, arms out, feeling an invisible wall. It's very wide.",
        listOf("(The mime clutches their heart. Silently.)", "(The mime writes your name in an invisible book.)"),
        "The mime is back. Saying nothing. Loudly.", "The mime is copying you... go AROUND.",
        listOf("(The mime hands you an invisible flower.)", "(The mime applauds without a sound.)"),
    ),
    SKATER(
        "Skater", 4, 0.45f, 2.4f, Attack.CIRCLE, "\"HEADS UP!\" A Skater. They shout first, at least.",
        listOf("\"DUDE. My trick!\"", "\"You totally scratched the deck!\""),
        "\"REMEMBER ME?\" The skater rolls up.", "The skater starts circling... HOLD STILL!",
        listOf("\"Respect. Sick bow.\"", "\"All good, dude.\""),
    ),
    INFLUENCER(
        "Influencer", 4, 0.45f, 0.8f, Attack.RING, "An Influencer. They WILL stop for a selfie without warning.",
        listOf("\"I was LIVE!\"", "\"Forty thousand people just saw that.\""),
        "\"Say hi to my followers, villain.\"", "The ring light is coming out...",
        listOf("\"Okay that bow is SO content.\"", "\"Unblocked. For now.\""),
    ),
    GYM(
        "Gym Guy", 4, 0.85f, 0.9f, Attack.SHAKE, "A Gym Guy. Very wide shoulders. Give him room.",
        listOf("\"BRO. My gains!\"", "\"You bumped my delt. The LEFT one.\""),
        "\"BRO. We're not done.\"", "\"HOLD MY SHAKE.\" Both hands. Steady now.",
        listOf("\"Respect the form, bro.\"", "\"Great hip hinge. Forgiven.\""),
    ),
    SLEEPWALKER(
        "Sleepwalker", 4, 0.55f, 0.55f, Attack.ARM, "Zzz... a Sleepwalker, arms straight out.",
        listOf("\"Five more minutes...\"", "\"Zzz... how DARE... zzz...\""),
        "The sleepwalker found you without looking.", "An arm is rising in front of your eyes...",
        listOf("\"Zzz... s'alright... zzz...\"", "\"Mmm. Lovely manners. Zzz.\""),
    ),
    STRETCHER(
        "Stretcher Team", 2, 1.15f, 0.9f, Attack.POLE, "BEEP BEEP! A Stretcher Team. Very, very wide.",
        listOf("\"EMERGENCY! Well, a small one!\"", "\"Mind the patient's toe!\""),
        "The stretcher team reverses back to you. Beeping.", "IV pole swinging... DUCK!",
        listOf("\"Doctor says you're forgiven.\"", "\"Take two apologies and call us tomorrow.\""),
    ),
    BAND(
        "Marching Band", 6, 0.45f, 0.75f, Attack.CYMBAL, "Drum roll! A Marching Band. There's one gap in the row.",
        listOf("\"You broke the FORMATION!\"", "\"I lost my place! Bar ONE, everyone!\""),
        "Oom-pah. Oom-pah. It's behind you.", "Cymbals rising by your head... LEAN AWAY!",
        listOf("\"Ta-daaa! All is forgiven.\"", "(A tiny, merciful fanfare.)"),
    ),
    MASCOT(
        "Mascot", 2, 1.45f, 0.7f, Attack.HUG, "HONK! A giant Mascot. It honks before it spins.",
        listOf("(The mascot's huge eyes stare. Forever.)", "\"Mmmph mmf!\" (Muffled outrage.)"),
        "The mascot wants a hug. You owe it one.", "Big fuzzy arms opening... BACK AWAY!",
        listOf("(The mascot does a happy wiggle.)", "(Two enormous thumbs up.)"),
    ),
}
