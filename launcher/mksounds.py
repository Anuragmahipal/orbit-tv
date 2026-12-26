#!/usr/bin/env python3
"""Makes Orbit's sounds from scratch: soft wood-and-glass taps, air for page moves, one chord for the start-up."""
import math, os, random, struct, wave

SR = 48000
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "app/assets/sound")
random.seed(7)


def blank(sec): return [0.0] * int(SR * sec)


def tap(buf, modes, at=0.0, attack=0.0007):
    """Struck body: each mode is (Hz, decay seconds, level)."""
    s0, na = int(at * SR), max(1, int(attack * SR))
    for f, tau, a in modes:
        w = 2 * math.pi * f / SR
        for i in range(min(len(buf) - s0, int(tau * 9 * SR))):
            e = math.exp(-i / (tau * SR)) * (0.5 - 0.5 * math.cos(math.pi * i / na) if i < na else 1)
            buf[s0 + i] += a * e * math.sin(w * i)


def air(buf, at, dur, f0, f1, level, peak=0.5, q=1.1):
    """Filtered noise that swells and passes, moving from f0 to f1 Hz."""
    n, s0, lo, band = int(dur * SR), int(at * SR), 0.0, 0.0
    for i in range(min(n, len(buf) - s0)):
        t = i / n
        g = 2 * math.sin(math.pi * f0 * (f1 / f0) ** t / SR)
        hi = random.uniform(-1, 1) - lo - band / q
        band += g * hi; lo += g * band
        u = t / peak if t < peak else (1 - t) / (1 - peak)
        buf[s0 + i] += level * band * (0.5 - 0.5 * math.cos(math.pi * u)) ** 1.3


def lowpass(buf, hz):
    k, y, z = 1 - math.exp(-2 * math.pi * hz / SR), 0.0, 0.0
    for i, x in enumerate(buf):
        y += k * (x - y); z += k * (y - z); buf[i] = z


def room(buf, wet, size=1.0, fb=0.72):
    """A small, dark room."""
    total = [0.0] * len(buf)
    for ms in (23.1, 27.7, 31.9, 36.7):
        d = int(ms * size * SR / 1000); line = [0.0] * d; p = 0; damp = 0.0
        for i, x in enumerate(buf):
            o = line[p]; damp += 0.35 * (o - damp); line[p] = x + damp * fb; p = (p + 1) % d; total[i] += o * 0.25
    for ms in (5.3, 1.9):
        d = int(ms * SR / 1000); line = [0.0] * d; p = 0
        for i, x in enumerate(total):
            o = line[p]; v = x + o * 0.6; line[p] = v; total[i] = o - v * 0.6; p = (p + 1) % d
    for i in range(len(buf)): buf[i] += wet * total[i]


def save(name, chans, peak_db):
    fade = int(max(0.012 * SR, 0.35 * len(chans[0]) if len(chans[0]) > 0.3 * SR else 0))
    for b in chans:
        for i in range(min(fade, len(b))): b[-1 - i] *= i / fade
    k = 10 ** (peak_db / 20) / max(1e-9, max(abs(x) for b in chans for x in b))
    with wave.open(os.path.join(OUT, name + ".wav"), "wb") as w:
        w.setnchannels(len(chans)); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes(b"".join(struct.pack("<h", int(32767 * k * x)) for f in zip(*chans) for x in f))


os.makedirs(OUT, exist_ok=True)
D5, FS5, A5, D6, E6 = 587.33, 739.99, 880.0, 1174.66, 1318.51


def glass(f, tau, a): return [(f, tau, a), (f * 2.003, tau * .45, a * .22), (f * 3.01, tau * .2, a * .08)]


b = blank(.09); tap(b, [(1460, .0055, .42), (735, .010, .62), (330, .017, .60)]); air(b, 0, .004, 3500, 2500, .35, .2); lowpass(b, 6500); save("tick", [b], -13)
b = blank(.16); tap(b, [(165, .030, 1), (262, .022, .7), (410, .010, .3)], attack=.002); lowpass(b, 1200); save("bump", [b], -11)
b = blank(.80); tap(b, [(196, .040, .9), (392, .030, .5), (735, .010, .4)]); [tap(b, glass(f, .15, a), t, .003) for f, a, t in ((D5, .34, .012), (A5, .28, .055), (D6, .17, .098))]; lowpass(b, 7000); room(b, .5); save("open", [b], -11)
b = blank(.60); tap(b, [(175, .035, .7), (350, .022, .4)]); [tap(b, glass(f, .11, a), t, .003) for f, a, t in ((A5, .20, .005), (D5, .26, .055))]; lowpass(b, 5000); room(b, .45); save("back", [b], -14)
b = blank(.50); tap(b, [(735, .010, .4), (330, .015, .4)]); [tap(b, glass(f, .12, a), t, .002) for f, a, t in ((A5, .26, .0), (D6, .24, .062))]; lowpass(b, 7000); room(b, .4); save("pick", [b], -14)
b = blank(.42); tap(b, [(330, .016, .22), (735, .009, .16)]); air(b, 0, .36, 420, 1500, .5, .42); lowpass(b, 5000); save("up", [b], -16)
b = blank(.42); tap(b, [(330, .016, .22), (735, .009, .16)]); air(b, 0, .36, 1500, 420, .5, .30); lowpass(b, 5000); save("down", [b], -16)
b = blank(1.3); [tap(b, glass(f, .26, a), t, .004) for f, a, t in ((A5, .30, .0), (E6, .26, .13))]; lowpass(b, 6500); room(b, .6, 1.2, .78); save("note", [b], -14)
b = blank(1.25); air(b, 0, 1.15, 300, 1300, .6, .52, .9); lowpass(b, 3500); tap(b, [(196, .05, .10), (392, .03, .05)], .98, .004); save("turn", [b], -17)
b = blank(1.0); save("silence", [b], -90)

chord = []
for side in (-1, 1):  # start-up: a warm D chord that opens slowly; each ear is tuned a hair apart
    b = blank(4.6)
    for f, a, t in ((146.83, .30, 0), (220.0, .26, .05), (293.66, .24, .12), (369.99, .17, .24), (440.0, .15, .36), (659.26, .085, .55)):
        s0 = int(t * SR); ph = 0.0
        for det in (1 + side * .0012, 1 - side * .0021):
            w = 2 * math.pi * f * det / SR
            for i in range(len(b) - s0):
                x = i / SR; e = (1 - math.exp(-x / .38)) * math.exp(-max(0, x - .9) / 1.15)
                b[s0 + i] += .5 * a * e * (math.sin(w * i) + .22 * math.sin(2 * w * i) * math.exp(-x / 1.1))
    lowpass(b, 3800); room(b, .55, 1.5 + side * .06, .8)
    for i in range(SR): b[-1 - i] *= i / SR
    chord.append(b)
save("start", chord, -14)
