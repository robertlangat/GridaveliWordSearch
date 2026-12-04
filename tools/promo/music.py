"""Original synthesized soundtrack + UI chimes for the promo (31.5 s, 48 kHz stereo WAV)."""
import numpy as np, wave

SR, DUR = 48000, 31.5
N = int(SR * DUR)
t = np.arange(N) / SR
out = np.zeros((N, 2))

def note(f):  # MIDI -> Hz
    return 440.0 * 2 ** ((f - 69) / 12)

def add(sig, start, pan=0.0, gain=1.0):
    i = int(start * SR)
    if i >= N: return
    sig = sig[: N - i] * gain
    out[i:i + len(sig), 0] += sig * (1 - pan) / 1.0
    out[i:i + len(sig), 1] += sig * (1 + pan) / 1.0

def env(n, a=0.01, r=0.4):
    tt = np.arange(n) / SR
    e = np.minimum(1, tt / a) * np.exp(-tt / r)
    return e

def pluck(freq, dur=1.2, r=0.35):
    n = int(dur * SR); tt = np.arange(n) / SR
    s = np.sin(2 * np.pi * freq * tt) + 0.35 * np.sin(4 * np.pi * freq * tt) + 0.1 * np.sin(6 * np.pi * freq * tt)
    return s * env(n, 0.004, r)

def pad(freqs, dur):
    n = int(dur * SR); tt = np.arange(n) / SR
    s = sum(np.sin(2 * np.pi * f * tt) + 0.5 * np.sin(2 * np.pi * f * 1.003 * tt) for f in freqs) / len(freqs)
    a = np.minimum(1, tt / 0.6) * np.minimum(1, (dur - tt) / 0.6)
    return s * a

# Progression (bar = 2.5 s): Fmaj7 – G6 – Em7 – Am7, repeated
chords = [[53, 57, 60, 64], [55, 59, 62, 64], [52, 55, 59, 62], [57, 60, 64, 67]]
bar = 2.5
nbars = int(np.ceil(DUR / bar))
for b in range(nbars):
    ch = chords[b % 4]
    add(pad([note(m) for m in ch], bar + 0.6), b * bar, gain=0.11)
    add(pluck(note(ch[0] - 12), 2.4, 0.9), b * bar, gain=0.16)  # bass
    # arpeggio in 8ths (0.3125 s)
    pattern = [0, 2, 1, 3, 2, 1, 3, 2]
    for k in range(8):
        m = ch[pattern[k]] + 12
        add(pluck(note(m), 0.9, 0.28), b * bar + k * 0.3125, pan=(-0.35 if k % 2 else 0.35), gain=0.07)

def chime(start, base=84, gain=0.16):
    for j, iv in enumerate([0, 4, 7]):
        add(pluck(note(base + iv), 1.2, 0.5), start + j * 0.06, pan=0.1 * (j - 1), gain=gain)

def tick(start, gain=0.08):
    add(pluck(note(96), 0.25, 0.05), start, gain=gain)

for s in (5.25, 6.6, 7.95, 9.3, 14.85): chime(s)                  # words found
for s in (11.1, 12.9): add(pluck(note(79), 1.5, 0.6), s, gain=0.14); add(pluck(note(86), 1.5, 0.6), s + 0.12, gain=0.12)  # hints
for k in range(6): tick(15.5 + k * 0.7)                          # growing boards
for k in range(16): tick(20.4 + k * 0.1 + 0.12, gain=0.045)      # language cards
chime(28.0, base=79, gain=0.2)                                   # logo

# master: fade in/out, soft limit, normalize
fade = np.ones(N); fi = int(0.4 * SR); fo = int(2.0 * SR)
fade[:fi] = np.linspace(0, 1, fi); fade[-fo:] = np.linspace(1, 0, fo)
out *= fade[:, None]
out = np.tanh(out * 1.4)
out *= 0.85 / np.max(np.abs(out))
pcm = (out * 32767).astype(np.int16)
with wave.open("/home/claude/promo/music.wav", "wb") as w:
    w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes(pcm.tobytes())
print("music.wav", DUR, "s")
