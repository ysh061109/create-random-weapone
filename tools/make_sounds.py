#!/usr/bin/env python3
"""Synthesizes the slot machine sounds (all original, no samples). Needs numpy and ffmpeg."""
import pathlib
import subprocess

import numpy as np

SR = 44100
OUT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/randomweapon/sounds"
rng = np.random.default_rng(7)


def t(dur):
    return np.arange(int(SR * dur)) / SR


def env(dur, decay, attack=0.002):
    x = t(dur)
    return np.minimum(x / attack, 1) * np.exp(-x / decay)


def noise(dur, smooth=1):
    n = rng.uniform(-1, 1, int(SR * dur))
    return np.convolve(n, np.ones(smooth) / smooth, "same") if smooth > 1 else n


def tone(freq, dur, decay, partials=((1, 1.0),)):
    x = t(dur)
    return sum(a * np.sin(2 * np.pi * freq * m * x) for m, a in partials) * env(dur, decay)


def bell(freq, dur=0.6, decay=0.18):
    return tone(freq, dur, decay, ((1, 1.0), (2.76, 0.45), (5.4, 0.2), (8.9, 0.08)))


def coin(freq=2100):
    out = np.zeros(int(SR * 0.28))
    add(out, 0.0, tone(freq, 0.12, 0.03, ((1, 1), (1.51, 0.6), (2.31, 0.3))), 0.7)
    add(out, 0.055, tone(freq * 1.34, 0.22, 0.07, ((1, 1), (1.51, 0.5), (2.31, 0.2))), 1.0)
    return out


def add(buf, at, sig, gain=1.0):
    i = int(at * SR)
    n = min(len(sig), len(buf) - i)
    if n > 0:
        buf[i:i + n] += sig[:n] * gain


def click(body=170):
    return noise(0.05, 3) * env(0.05, 0.006) + 0.6 * tone(body, 0.05, 0.012) + 0.3 * tone(1900, 0.05, 0.004)


def lever():
    out = np.zeros(int(SR * 0.75))
    at = 0.0
    for i in range(9):  # ratchet, slowing down
        add(out, at, click(150 + i * 12), 0.5)
        at += 0.026 + i * 0.003
    add(out, at + 0.02, tone(85, 0.3, 0.08) + noise(0.3, 12) * env(0.3, 0.04), 1.0)
    x = t(0.3)
    add(out, at + 0.05, np.sin(2 * np.pi * (260 * x + 5 * np.sin(2 * np.pi * 22 * x))) * env(0.3, 0.09), 0.35)
    return out


def stop():
    out = np.zeros(int(SR * 0.6))
    add(out, 0, tone(105, 0.2, 0.05) + noise(0.2, 8) * env(0.2, 0.02), 1.0)
    add(out, 0.012, bell(1318.5, 0.55, 0.13), 0.55)
    return out


def riser():
    dur = 1.05
    out = np.zeros(int(SR * dur))
    x = t(dur)
    freq = 320 + 900 * (x / dur) ** 2
    phase = 2 * np.pi * np.cumsum(freq) / SR
    out += (np.sin(phase) + 0.3 * np.sin(3 * phase)) * (0.08 + 0.35 * (x / dur)) * (0.6 + 0.4 * np.sin(phase / 40))
    at = 0.0
    while at < dur - 0.06:  # accelerating drum roll
        add(out, at, noise(0.07, 5) * env(0.07, 0.015) + tone(190, 0.07, 0.02), 0.25 + 0.5 * at / dur)
        at += 0.085 - 0.055 * at / dur
    return out


C, E, G, A, B = 523.25, 659.25, 783.99, 880.0, 987.77


def melody(notes, step, dur, decay=0.2, tail=0.7):
    out = np.zeros(int(SR * (len(notes) * step + tail)))
    for i, f in enumerate(notes):
        add(out, i * step, bell(f, dur, decay), 0.6)
        add(out, i * step, tone(f / 2, 0.12, 0.05, ((1, 1), (3, 0.25))), 0.35)
    return out


def win_small():
    return melody([C * 2, E * 2, G * 2], 0.085, 0.6)


def win_big():
    out = np.zeros(int(SR * 1.7))
    add(out, 0, melody([C, E, G, C * 2, G, C * 2, E * 2, G * 2], 0.09, 0.8, 0.24))
    for i in range(10):
        add(out, 0.55 + i * 0.085, coin(1900 + rng.uniform(-250, 350)), 0.3)
    return out


def jackpot():
    out = np.zeros(int(SR * 3.3))
    add(out, 0, melody([G, G, G, C * 2], 0.12, 0.7, 0.22), 1.0)
    add(out, 0.55, melody([A * 2, G * 2, E * 2, G * 2, C * 2 * 2], 0.13, 1.0, 0.3), 0.9)
    for f in (C, E, G, C * 2):  # closing chord
        add(out, 1.35, tone(f, 1.6, 0.6, ((1, 1), (2, 0.4), (3, 0.2))), 0.18)
    at = 0.15
    while at < 2.0:  # alarm bell
        add(out, at, bell(2093, 0.12, 0.035), 0.22)
        at += 0.062
    for _ in range(45):  # coin shower
        add(out, rng.uniform(0.5, 2.9), coin(1800 + rng.uniform(-300, 700)), rng.uniform(0.12, 0.35))
    return out


def save(name, sig, peak):
    sig = sig / np.max(np.abs(sig)) * peak
    fade = int(SR * 0.01)
    sig[-fade:] *= np.linspace(1, 0, fade)
    pcm = (sig * 32767).astype("<i2").tobytes()
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-f", "s16le", "-ar", str(SR), "-ac", "1", "-i", "-",
                    "-c:a", "libvorbis", "-q:a", "5", str(OUT / f"{name}.ogg")], input=pcm, check=True)


save("lever", lever(), 0.85)
save("tick", click(), 0.7)
save("stop", stop(), 0.9)
save("riser", riser(), 0.75)
save("win_small", win_small(), 0.8)
save("win_big", win_big(), 0.85)
save("jackpot", jackpot(), 0.95)
save("coin", coin(), 0.6)
