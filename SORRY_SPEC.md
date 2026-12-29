# Sorry! Sorry! Sorry! — game spec

## Rules for the coding agent
- A casual, silly game in Kotlin with the PICO Spatial SDK (Android Studio), running in Full Space mode. Fun first, keep the code simple.
- Submitted to PICO: the player uses head and hands. Check official docs for setup and what the emulator supports. Do not guess. Add mouse/keyboard testing controls.
- This spec replaces any earlier one. Build one milestone at a time, then stop for testing and commit. Ask if anything is unclear or conflicts.

## Changes since this spec (these override the text below)
- You roam freely in real 3D places (walk, teleport or WASD); the street no longer scrolls to you and there is no route timer. A green beam and ground arrow lead from checkpoint to checkpoint.
- Two control modes share the same rules: VR (your body) and PC (keys as stand-ins).
- Each level has its own place: 1 your home (bedroom to front door), 2 through town and the park, 3 a sunset market.
- Reckless drivers now and then tear down a road; being hit launches you and ends the run (a gentle lift in VR).
- Score: 10 per metre of new ground plus 100 per checkpoint.

## The pitch
You are late, carrying boba, and the world is crowded. Bump into someone and they do not just hurt you: they hold a grudge and follow you. Get your delivery to the end while your personal angry mob grows.

## Core loop
Dodge → bump → gain a follower with an annoying power → wait for your chance → bow to apologise → survive to the goal.

The player stays in place; people come to them. At most one small step is needed. Never move or shake the camera.

## Grudges
- A bumped person leaves, then returns after 5 s as a follower.
- Followers stand to the side and interrupt one at a time, always with a 1 s warning.
- Maximum 3. A 4th bump by any new person ends the run: "PUBLIC ENEMY".
- When a follower is calm (green ring over head, 3 s window), look at them and bow to remove them.

| Person | As a passer-by | As a follower |
|---|---|---|
| Commuter | Walks straight | Loudly complains; speech bubbles partly block the side view |
| Grandma | Slow, then sudden turn | Swings her handbag; duck |
| Gym Guy | Wide shoulders | Hands you a protein shake for 10 s; both hands busy |
| Influencer | Stops for selfies | Ring light covers one side for 4 s |
| Kid with Balloon | Zigzags | Calls his mum, who rushes through fast |

## The bow
- Head drops 20 cm and returns within 2 s while facing the target.
- Good bow: follower forgives, with a funny line.
- Boba tilts with the hand: keep it upright while bowing or it spills.
- Bowing at a stranger who is not angry: they think you are flirting and follow you for 5 s (does not count toward the 3).

## Boba
Starts at 100. Bump: -15. Sharp jerk or tilt over 35°: drains 10 per second. 0 = fail.

## Destinations and map
Each level is a route from start to a named destination. The player stays in place while the street scrolls gently toward them (never move the camera). A small 3D map shows the route, a "you" marker and the destination, which appears in the world at the end. A route replaces the old 75 s timer.

## Carried items
| Item | Twist | On a bump |
|---|---|---|
| Nothing | Learn to dodge and bow | Only a grudge |
| Boba | Keep upright | -15 |
| Grocery bag | Wide, swings if you jerk | -20, oranges roll out |
| Eggs | Fragile | -25 |
| Balloons | Float up and widen when you duck | One escapes, -20 |
| Stacked books | Stay level or they slide | -20 |
| Fish bowl | Sloshes, move smoothly | -25 |
| Pizza boxes | Long, mind the sides | -20 |
| Cake | Two hands, wide | -34 |
| Grandma's vase | Two hands, very sensitive | -50 |

All items start at 100; 0 fails the level. "Boba" rules above apply only to liquid items.

## Levels
| # | Route | Item | New NPCs | Length |
|---|---|---|---|---|
| 1 | Bedroom to front door (tutorial) | Nothing | Sleepy Dad | 30 s |
| 2 | Home to bus stop | Boba | Commuter, Grandma | 60 s |
| 3 | Market to home | Grocery bag | Cart Pusher | 60 s |
| 4 | Park to picnic | Eggs | Dog Walker | 70 s |
| 5 | Fair to the fountain | Balloons | Kid, Mime | 70 s |
| 6 | School gate to library | Stacked books | Skater, Influencer | 75 s |
| 7 | Pet shop to flat | Fish bowl | Gym Guy | 75 s |
| 8 | Hospital lobby to ward | Pizza boxes | Sleepwalker, Stretcher Team | 80 s |
| 9 | Bakery to office party | Cake | Marching Band | 85 s |
| 10 | Night market to Grandma's house | Vase | Mascot, everyone | 90 s |

Difficulty: level 2 spawns every 3 s at 0.9 m/s, rising evenly to every 1.4 s at 1.5 m/s by level 10. Introduce each new NPC alone first. Always leave a gap.
Level goal for 3 stars: item 50+ and at most 1 follower (0 on levels 9 and 10). Finishing unlocks the next level. Endless unlocks after level 10: all NPCs, speed +5% every 20 s, high score.

## New NPCs
| NPC | As a passer-by (tell) | As a follower |
|---|---|---|
| Sleepy Dad | Slow, yawns before drifting | Tutorial only: just asks for an apology |
| Cart Pusher | Squeaky wheel, long low obstacle | Rams from one side |
| Dog Walker | Leash stretched low, bark | Dog jumps at your item |
| Mime | Mimes a wall, arms spread | Copies your dodge and blocks that side |
| Skater | Fast, shouts first | Circles past repeatedly |
| Sleepwalker | Arms out, snores | Arm blocks part of your view |
| Stretcher Team | Siren beep, very wide | Makes you duck under an IV pole |
| Marching Band | Drum roll, row with one gap | Crashes cymbals near your head; lean away |
| Mascot | Huge costume, honks before spinning | Tries to hug you |

## Score and stars
10 per second, 50 per near miss (10 cm), 200 per apology, item left ×10.
1 star: finish. 2: item 50+ (level 1: at most 2 followers). 3: level goal.

## Screens
Safety notice → Title (Play, Endless, Settings, Credits, Quit) → Level Select → Briefing → Height calibration → 3-2-1 → Play → Results (score, stars, "people you wronged" portraits, Retry, Next, Menu).
Pause: Resume, Restart, Settings, Menu. Also pauses on lost tracking.
Settings (saved): music 60, effects 80, seated mode off, right hand, speed Easy/Normal/Chaos (×0.75/1/1.3, Normal default), reset progress with confirm.

## Look and sound
Low-poly cartoon, CC0 packs (Kenney, Quaternius), 6 bright colours. Big faces and reactions. Gibberish voices, a "boing" on bumps, a choir note on forgiveness, music that gets busier with each follower. No injuries or cruelty. Record every asset and licence in CREDITS.md.

## Milestones
1. Empty project running.
2. Capsules, dodging, one carried item, restart.
3. Grandma grudge and bow. **Stop: is it funny?**
4. Data-driven levels, items and NPCs; levels 1–2, menus, sound, art. **Minimum release.**
5. Levels 3–5. 
6. Levels 6–7.
7. Levels 8–10, then Endless.
8. APK, README, licence, demo checklist.

In addition, download online for map and visuals
Art: download low-poly packs from Kenney and Quaternius, and use Mixamo if you need more animations. Stick to one style so it looks deliberate.

Street: build a few reusable chunks (shops, a bus stop, trees) and scroll them past the player in a loop, with the destination appearing at the end. You don't need to model a whole town.

Mini map: just a flat board with a winding line, a dot for you and an icon for the destination. It's cheap and easy to read.
So basically you do the entire job yes
And literally just make it funny for a peak project for a casual game

### Levels 4 to 10 and Endless (23 Dec 2026)

- Each of levels 4 to 10 has its own place (park, fair, school, pet-shop street, hospital, office, night market), built in code. Routes end at checkpoints; there is no route timer.
- All the carried items and people in the tables are in. The load itself is the meter: eggs, balloons, books, candles and tiers disappear as you lose it.
- "Both hands busy" (protein shake) means the load is twice as easy to spill for 10 seconds.
- Endless runs round the town with everyone, 5% faster every 20 seconds, and keeps a best score.
- Testing switch: `Progress.UNLOCK_ALL` in `game/Levels.kt` opens every level. Set it to false before submitting.

### Walk-in shops (23 Dec 2026)

- Levels 2 and 3 and Endless have three shops in town; Levels 4 to 10 have three each; Level 1 has two pickups lying around the house.
- Walk up to the item to take it: Top-up (+35% of your load), Sorry Sweets (everyone angry forgives you), Quick Kicks (1.6x speed and faster dash for 15 s), Bubble Wrap (next bump is free).
- People can't follow you in. Layout is in `game/Stores.kt`.

### Movement and your dash (23 Dec 2026)

- People look ahead and steer round furniture and each other, ease up to speed, turn smoothly, and collide at their real width.
- YOU can dash (V on PC, right controller B in VR): about 2.5 m, every 2 s. People in the way are flung aside (+20) with no spill or grudge; a mascot is too big to shift.

### Pass the blame (all levels and Endless, 23 Dec 2026)

- On a bump you have 1.5 s to say sorry (B on PC, a quick nod in VR). In time: they grumble and leave.
- Too slow: they chase you. When they catch you, commuters and Dad swat; everyone else does their signature move, then resumes the chase. Lead them into another person, a car or street furniture and they blame that instead.
- Passers-by who wander into an argument join it (x3 street brawl and up), for more points.
- Grandma sits down at any seat. A bow to a worn-out chaser is an optional bonus.
- On by default (`blame` in `game/Levels.kt`).


### Harder crowds (23 Dec 2026)

- Crowds grow from 16 people on Level 2 to 34 on Level 10, walk faster each level, and fewer of them step aside. Some drift into your path.
- The Mascot is huge and knocks people flying. The Gym Guy, Stretcher Team and Mime are bigger too.
