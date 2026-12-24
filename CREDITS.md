# Credits

## Sound and music

Every sound in `app/src/main/assets/audio/` is synthesised from scratch by
`tools/make_sounds.py` (pure Python, no samples), so there are no third-party licences.
Regenerate them with:

```
python3 tools/make_sounds.py app/src/main/assets/audio
```

| File | What it is |
|---|---|
| boing.wav | Bump |
| splash.wav | Boba spilling |
| choir.wav | Forgiveness chord |
| whoosh.wav, thwack.wav, swish.wav | Handbag swing, hit, dodge / near miss / teleport |
| warn.wav | 1 s attack warning |
| grandma0-2.wav, commuter0-2.wav, rant.wav, giggle.wav | Gibberish voices |
| win.wav, lose.wav, click.wav | Stingers and UI |
| honk.wav, chime.wav | Car horn, checkpoint reached |
| clatter.wav, squeak.wav | Café chair knocked, cart wheel |
| vroom.wav, launch.wav | Reckless driver, being launched |
| dad0-2.wav | Sleepy Dad yawning |
| crash.wav, shutter.wav | Cars crashing, a tourist's camera |
| skid.wav | A driver braking for your STOP palm |
| bark.wav, siren.wav, drum.wav, cymbal.wav, snore.wav | Dog Walker, Stretcher Team, Marching Band, Sleepwalker |
| music_base.wav, music_drums.wav, music_lead.wav | Music loop in three layers (busier with each follower) |

## 3D art

All 3D models are built in code: SDK primitives for people, cars and chairs, and custom meshes
(`content/Baker.kt`) for the town.
No external models yet.

## 2D art

Only the shop sign lettering: painted at launch by `content/Facades.kt` with Android's system
font. All shop names are made up.

All 3D art (town, levels 4 to 10, characters and carried items) is built in code from simple shapes. No downloaded models or textures.
