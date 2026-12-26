"""Membuat soundtrack asli untuk promo (20 detik). Jalankan: python3 make-audio.py"""
import wave
import numpy as np

SR, FPS, DUR = 48000, 30, 20
N = SR * DUR
rng = np.random.default_rng(7)
mix = np.zeros((N, 2))


def add(sig, frame, gain=1.0, pan=0.0):
    i = int(frame / FPS * SR)
    sig = sig[: N - i]
    mix[i : i + len(sig), 0] += sig * gain * (1 - max(pan, 0))
    mix[i : i + len(sig), 1] += sig * gain * (1 + min(pan, 0))


def t(sec):
    return np.arange(int(sec * SR)) / SR


def hz(midi):
    return 440 * 2 ** ((midi - 69) / 12)


def pluck(midi, sec=1.1):
    x = t(sec)
    f = hz(midi)
    s = np.sin(2 * np.pi * f * x) + 0.35 * np.sin(4 * np.pi * f * x) * np.exp(-9 * x)
    return s * np.exp(-4.5 * x) * np.minimum(x / 0.004, 1)


def pad(notes, sec):
    x = t(sec)
    env = np.minimum(x / 0.5, 1) * np.minimum((sec - x) / 0.6, 1)
    return sum(np.sin(2 * np.pi * hz(n) * d * x) for n in notes for d in (0.998, 1.002)) * env / len(notes)


def tick(f=1500):
    x = t(0.05)
    return np.sin(2 * np.pi * f * x) * np.exp(-110 * x)


def thud():
    x = t(0.4)
    return np.sin(2 * np.pi * (62 * x + 3.2 * (1 - np.exp(-28 * x)))) * np.exp(-11 * x)


def sweep(sec=0.5):
    x = t(sec)
    n = np.convolve(rng.standard_normal(len(x)), np.ones(24) / 24, "same")
    return n * np.sin(np.pi * x / sec) ** 2


# Musik: 96 BPM, satu akor tiap 2,5 detik (75 frame)
chords = [(57, 60, 64), (53, 57, 60), (60, 64, 67), (55, 59, 62)] * 2
for i, c in enumerate(chords):
    add(pad([n - 12 for n in c] + list(c), 3.0), i * 75, 0.10)
    if i:
        for k, step in enumerate([0, 1, 2, 1]):
            add(pluck(c[step] + 12), i * 75 + k * 18.75, 0.085, (-0.3, 0.3)[k % 2])

# Efek, disamakan dengan frame di src/
for f in (105, 285, 420, 495):
    add(sweep(), f - 4, 0.30)
    add(thud(), f + 8, 0.30)
for f in (155, 187):
    add(tick(900), f, 0.35)
    add(thud(), f + 1, 0.22)
for i in range(26):
    add(tick(1300 + i * 25), 303 + i * 2, 0.10, -0.3 + i * 0.024)
for n, d in ((72, 0), (76, 3), (79, 6)):
    add(pluck(n, 1.6), 228 + d, 0.13)
    add(pluck(n, 1.8), 512 + d, 0.15)

fade = np.ones(N)
fade[-int(1.2 * SR) :] = np.linspace(1, 0, int(1.2 * SR))
mix *= fade[:, None]
mix *= 0.7 / np.abs(mix).max()
with wave.open("public/soundtrack.wav", "wb") as w:
    w.setnchannels(2)
    w.setsampwidth(2)
    w.setframerate(SR)
    w.writeframes((mix * 32767).astype("<i2").tobytes())
