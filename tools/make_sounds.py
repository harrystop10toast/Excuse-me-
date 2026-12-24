"""Synthesises every sound in Sorry! Sorry! Sorry! from scratch (no samples, so no licences).
Usage: python3 make_sounds.py <output dir>"""
import math, random, struct, sys, wave, os

RATE = 22050
random.seed(7)
out = sys.argv[1]
os.makedirs(out, exist_ok=True)

def write(name, samples, peak=0.85):
    m = max(1e-9, max(abs(s) for s in samples))
    k = peak / m
    with wave.open(os.path.join(out, name), "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE)
        w.writeframes(b"".join(struct.pack("<h", int(max(-1, min(1, s * k)) * 32767)) for s in samples))

def env(i, n, attack=0.01, release=0.2):
    t = i / RATE; dur = n / RATE
    a = min(1.0, t / attack) if attack > 0 else 1.0
    r = min(1.0, (dur - t) / release) if release > 0 else 1.0
    return max(0.0, a * r)

def tone(freq_fn, dur, shape="sine", attack=0.01, release=0.1, vib=0.0, vibrate=6.0):
    n = int(dur * RATE); ph = 0.0; s = []
    for i in range(n):
        t = i / RATE
        f = freq_fn(t) * (1 + vib * math.sin(2 * math.pi * vibrate * t))
        ph += 2 * math.pi * f / RATE
        if shape == "sine": v = math.sin(ph)
        elif shape == "square": v = 1.0 if math.sin(ph) > 0 else -1.0
        elif shape == "tri": v = 2 / math.pi * math.asin(math.sin(ph))
        else: v = ((ph / math.pi) % 2) - 1  # saw
        s.append(v * env(i, n, attack, release))
    return s

def noise(dur): return [random.uniform(-1, 1) for _ in range(int(dur * RATE))]

def lowpass(s, cutoff_fn):
    y = 0.0; o = []
    for i, x in enumerate(s):
        c = cutoff_fn(i / RATE)
        a = 1 - math.exp(-2 * math.pi * c / RATE)
        y += a * (x - y); o.append(y)
    return o

def resonator(s, freq, bw):
    # Two-pole band-pass, used for vowel formants.
    r = math.exp(-math.pi * bw / RATE)
    c1 = 2 * r * math.cos(2 * math.pi * freq / RATE); c2 = -r * r
    y1 = y2 = 0.0; o = []
    for x in s:
        y = (1 - r) * x + c1 * y1 + c2 * y2
        o.append(y); y2, y1 = y1, y
    return o

def mix(*tracks):
    n = max(len(t) for t in tracks); o = [0.0] * n
    for t in tracks:
        for i, v in enumerate(t): o[i] += v
    return o

def pad(s, start): return [0.0] * int(start * RATE) + s

VOWELS = {"a": (800, 1200), "e": (500, 1900), "i": (320, 2400), "o": (500, 900), "u": (350, 800)}

def babble(syllables, f0, speed, wobble, angry=False, seed=0):
    """Gibberish speech: a buzzy voice through vowel formants, one vowel per syllable."""
    rnd = random.Random(seed); out_s = []
    for k in range(syllables):
        dur = speed * rnd.uniform(0.7, 1.3)
        v = VOWELS[rnd.choice("aeiou")]
        base = f0 * rnd.uniform(0.85, 1.25) * (1.25 if angry and k % 3 == 2 else 1)
        rise = rnd.uniform(-0.25, 0.3)
        src = tone(lambda t, b=base, r=rise, d=dur: b * (1 + r * t / d), dur, "saw", 0.015, 0.04, wobble, 7.5)
        syl = mix([x * 0.6 for x in resonator(src, v[0], 90)], [x * 0.35 for x in resonator(src, v[1], 120)])
        out_s += syl + [0.0] * int(rnd.uniform(0.01, 0.06) * RATE)
    return out_s

# Bump: a springy cartoon "boing".
write("boing.wav", tone(lambda t: 180 + 260 * math.exp(-t * 6), 0.6, "sine", 0.005, 0.25, 0.12, 22))
# Splash: a wet burst of filtered noise.
write("splash.wav", [x * math.exp(-t * 7) for t, x in ((i / RATE, x) for i, x in enumerate(lowpass(noise(0.5), lambda t: 3000 * math.exp(-t * 5) + 300)))])
# Forgiveness: a warm choir "aah" chord.
choir = mix(*[tone(lambda t, f=f: f, 1.6, "tri", 0.25, 0.6, 0.012, 5 + j) for j, f in enumerate([261.6, 329.6, 392.0, 523.3])])
write("choir.wav", resonator(choir, 800, 600))
# Handbag swing.
write("whoosh.wav", [x * math.sin(math.pi * i / (0.45 * RATE)) for i, x in enumerate(lowpass(noise(0.45), lambda t: 400 + 4000 * math.sin(math.pi * t / 0.45)))])
# Handbag hit.
write("thwack.wav", mix(tone(lambda t: 120 * math.exp(-t * 8) + 50, 0.3, "sine", 0.002, 0.2), [x * math.exp(-i / RATE * 40) * 0.6 for i, x in enumerate(noise(0.15))]))
# Warning sting before an attack.
write("warn.wav", tone(lambda t: 880 if int(t * 10) % 2 == 0 else 660, 0.5, "square", 0.005, 0.05), 0.4)
# Near miss: a quick swish up.
write("swish.wav", [x * math.sin(math.pi * i / (0.25 * RATE)) for i, x in enumerate(lowpass(noise(0.25), lambda t: 800 + 6000 * t / 0.25))], 0.5)
# Flirt: a rising giggle.
write("giggle.wav", babble(5, 420, 0.07, 0.08, seed=3))
# Grandma: wobbly, slow, grumbly.
for i in range(3): write(f"grandma{i}.wav", babble(6 + i, 240, 0.13, 0.05, seed=10 + i))
# Commuter: lower, faster, crosser.
for i in range(3): write(f"commuter{i}.wav", babble(7 + i, 130, 0.09, 0.02, angry=True, seed=20 + i))
# The rant: long and furious.
write("rant.wav", babble(26, 150, 0.08, 0.03, angry=True, seed=31))
# UI click.
write("click.wav", tone(lambda t: 1200, 0.05, "sine", 0.001, 0.04), 0.5)
# Win / lose stingers.
win = []
for k, f in enumerate([523.3, 659.3, 784.0, 1046.5]): win = mix(win, pad(tone(lambda t, f=f: f, 0.35, "square", 0.005, 0.2), k * 0.12))
write("win.wav", lowpass(win, lambda t: 3000), 0.6)
lose = []
for k, f in enumerate([392.0, 370.0, 349.2, 311.1]): lose = mix(lose, pad(tone(lambda t, f=f: f, 0.45, "tri", 0.01, 0.25, 0.02), k * 0.3))
write("lose.wav", lose, 0.6)

# Music: a 4-bar bouncy loop in three layers that the game fades in with each follower.
BPM = 120; beat = 60 / BPM; bar = 4 * beat; length = 4 * bar
def at(notes, shape, vol, dur_beats=0.5, attack=0.005, release=0.08):
    track = [0.0] * int(length * RATE)
    for start, f in notes:
        n = tone(lambda t, f=f: f, dur_beats * beat, shape, attack, release)
        o = int(start * beat * RATE)
        for i, v in enumerate(n):
            if o + i < len(track): track[o + i] += v * vol
    return track
roots = [130.8, 110.0, 87.3, 98.0]  # C  Am  F  G
bass = at([(b * 4 + k, roots[b] * (2 if k % 2 else 1)) for b in range(4) for k in range(4)], "tri", 0.6, 0.45)
chords = [[261.6, 329.6, 392.0], [220.0, 261.6, 329.6], [174.6, 220.0, 261.6], [196.0, 246.9, 293.7]]
stabs = at([(b * 4 + k + 0.5, f) for b in range(4) for k in range(4) for f in chords[b]], "square", 0.12, 0.25)
write("music_base.wav", mix(bass, lowpass(stabs, lambda t: 2500)), 0.7)
kick = [0.0] * int(length * RATE)
for k in range(16):
    o = int(k * beat * RATE)
    for i, v in enumerate(tone(lambda t: 120 * math.exp(-t * 20) + 45, 0.2, "sine", 0.001, 0.15)):
        if o + i < len(kick): kick[o + i] += v
    ho = int((k + 0.5) * beat * RATE)
    for i, v in enumerate(noise(0.05)):
        if ho + i < len(kick): kick[ho + i] += v * 0.25 * math.exp(-i / RATE * 60)
write("music_drums.wav", kick, 0.7)
scale = [523.3, 587.3, 659.3, 784.0, 880.0]
mel = at([(k * 0.5, scale[(k * 3 + (k // 4)) % 5]) for k in range(32)], "square", 0.3, 0.4)
write("music_lead.wav", lowpass(mel, lambda t: 3500), 0.6)
print("ok")

# Car horn: two clashing square tones.
honk = mix(tone(lambda t: 392, 0.45, "square", 0.01, 0.06), tone(lambda t: 466, 0.45, "square", 0.01, 0.06))
write("honk.wav", lowpass(honk, lambda t: 2200), 0.6)
# Checkpoint: a bright rising chime.
chime = []
for k, f in enumerate([784.0, 1046.5, 1318.5]): chime = mix(chime, pad(tone(lambda t, f=f: f, 0.6, "sine", 0.003, 0.5), k * 0.08))
write("chime.wav", chime, 0.6)
print("ok2")

# Cafe chair clatter: a few quick wooden knocks.
clatter = []
for k, f in enumerate([420.0, 300.0, 520.0, 260.0]):
    knock = mix(tone(lambda t, f=f: f, 0.09, "tri", 0.001, 0.07), [x * math.exp(-i / RATE * 90) for i, x in enumerate(noise(0.09))])
    clatter = mix(clatter, pad(knock, k * 0.07))
write("clatter.wav", clatter, 0.7)

# Car crash: a low crunch with glassy bits afterwards.
crash = [s * math.exp(-i / (RATE * 0.12)) for i, s in enumerate(lowpass(noise(0.7), lambda t: 2500))]
crash = mix(crash, tone(lambda t: 90 - 60 * t, 0.35, "sine", 0.002, 0.25))
for k, f in enumerate([2400, 3300, 2900, 4100]):
    crash = mix(crash, pad([s * 0.25 for s in tone(lambda t, f=f: f, 0.12, "sine", 0.002, 0.1)], 0.08 + k * 0.06))
write("crash.wav", crash, 0.9)

# Tyres screeching to a halt.
write("skid.wav", tone(lambda t: 1250 - 380 * t + 40 * math.sin(t * 90), 0.9, "tri", 0.01, 0.35), 0.6)

# Camera shutter: two quick clicks.
click = [s * math.exp(-i / (RATE * 0.006)) for i, s in enumerate(noise(0.03))]
write("shutter.wav", mix(click, pad(click, 0.09)), 0.6)
# Squeaky cart wheel.
squeak = tone(lambda t: 1400 + 500 * math.sin(t * 40), 0.18, "tri", 0.02, 0.05)
write("squeak.wav", squeak + [0.0] * 2000 + squeak, 0.4)
print("ok3")

# A reckless engine tearing past: rising saw growl with noise.
vroom = mix(tone(lambda t: 70 + 220 * min(1.0, t / 1.3), 1.9, "saw", 0.15, 0.4, 0.04, 34),
            tone(lambda t: 105 + 330 * min(1.0, t / 1.3), 1.9, "saw", 0.3, 0.4, 0.05, 27),
            [x * 0.3 for x in lowpass(noise(1.9), lambda t: 500 + 900 * t)])
write("vroom.wav", lowpass(vroom, lambda t: 1600), 0.8)
# Launched: a slide whistle going up, then coming down.
write("launch.wav", tone(lambda t: 300 + 1500 * math.sin(math.pi * min(t, 2.2) / 2.4), 2.3, "tri", 0.02, 0.3, 0.02, 9), 0.7)
# Sleepy Dad: long low yawning gibberish.
for i in range(3): write(f"dad{i}.wav", babble(3 + i, 110, 0.24, 0.04, seed=40 + i))
print("ok4")

# Dog: two gruff barks.
def bark():
    src = tone(lambda t: 420 - 1100 * t, 0.13, "saw", 0.005, 0.05)
    return mix(resonator(src, 700, 200), [x * 0.3 for x in lowpass(noise(0.13), lambda t: 1800)])
write("bark.wav", bark() + [0.0] * 1800 + bark(), 0.7)
# Stretcher siren: a polite two-note beep.
write("siren.wav", tone(lambda t: 880, 0.18, "square", 0.01, 0.03) + tone(lambda t: 660, 0.18, "square", 0.01, 0.03) + tone(lambda t: 880, 0.18, "square", 0.01, 0.03), 0.35)
# Drum roll.
roll = []
for k in range(14):
    hit = lowpass(noise(0.045), lambda t: 900)
    roll += [s * (0.35 + k / 20) * math.exp(-i / (RATE * 0.012)) for i, s in enumerate(hit)]
write("drum.wav", roll + tone(lambda t: 90, 0.25, "sine", 0.005, 0.2), 0.7)
# Cymbal crash: bright noise with a long tail.
raw = noise(0.9)
low = lowpass(raw, lambda t: 3500)
write("cymbal.wav", [(r - l) * math.exp(-i / (RATE * 0.22)) for i, (r, l) in enumerate(zip(raw, low))], 0.8)
# Snore: a rumble in, a whistle out.
snore = [x * (0.5 + 0.5 * math.sin(2 * math.pi * 28 * i / RATE)) * env(i, int(0.6 * RATE), 0.15, 0.2) for i, x in enumerate(lowpass(noise(0.6), lambda t: 420))]
write("snore.wav", snore + [0.0] * 3000 + tone(lambda t: 500 + 250 * t, 0.45, "sine", 0.1, 0.2), 0.5)
