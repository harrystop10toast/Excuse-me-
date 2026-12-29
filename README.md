# Sorry! Sorry! Sorry!

A comedy delivery game for PICO OS 6, written in Kotlin with the **PICO Spatial SDK**.

Carry boba, eggs, cake or Grandma's vase through crowded streets without ruining it. Bump into
someone? Say sorry fast, or get chased and make them blame somebody else.

## How to play

- **Deliver.** Follow the green beam from checkpoint to checkpoint. Tilting or jerking what you
  carry spills or breaks it.
- **Apologise.** Dip your head quickly after a bump. Be too slow and they chase you.
- **Pass the blame.** Lead your chaser into people, cars or furniture. Arguments can grow into
  street brawls.
- **Fight back, politely or not.** Raise your left hand to signal STOP, dash through the crowd, or
  pinch someone, swing and throw them.
- **Duck into shops** for a top-up, instant forgiveness, faster shoes or bubble wrap.

## What's in the game

- Ten levels, from your bedroom to a night market, plus Endless mode
- Loads that each behave differently: boba, groceries, eggs, balloons, books, a fish bowl, pizza,
  cake and a vase
- A crowd with its own habits, including a grandma, a dog walker, a mime, a marching band and a
  mascot
- Pocket Chaos, a table-top puzzle mode about who blames whom

## PICO spatial features

| Feature | Used for |
|---|---|
| Head tracking | Apologising, bowing, ducking and looking around |
| Hand and controller tracking | Holding your delivery level, the STOP palm |
| Pinch input | Grabbing and throwing people, teleporting |
| Spatial UI panels | Menus and the in-game display |
| Spatial SDK entities | The 3D town, people and objects, all built in code |

Code to start from: [`content/Tracking.kt`](app/src/main/java/com/example/sorrysorrysorry/p3a9c1e07/content/Tracking.kt)
(head, hand and controller tracking) and
[`content/HomeStage.kt`](app/src/main/java/com/example/sorrysorrysorry/p3a9c1e07/content/HomeStage.kt)
(the stage and panels).

## Build and run

Needs JDK 21 and a PICO OS 6 headset or the PICO Emulator.

```bash
./gradlew :app:installDebug
```

| PC control (emulator) | Action |
|---|---|
| W A S D | Walk |
| B | Sorry / bow |
| Shift | Duck |
| Space | Jump |
| V | Dash |
| F | STOP palm |
| Click, then click again | Lift and throw someone |
| Esc | Pause |

On the emulator, switch keyboard input to the app first, or the keys move the camera.

## Credits

Sounds are synthesised by `tools/make_sounds.py`, and the 3D art is built in code. See
[CREDITS.md](CREDITS.md).
