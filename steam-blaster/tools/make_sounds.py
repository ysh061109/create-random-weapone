#!/usr/bin/env python3
"""Synthesizes the steam blaster sounds (all original, no samples). Needs numpy and ffmpeg."""
import json
import pathlib
import subprocess
import wave

import numpy as np

SR = 44100
ROOT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/steamblaster"
OUT = ROOT / "sounds"
rng = np.random.default_rng(11)


def t(dur):
    return np.arange(int(SR * dur)) / SR


def env(dur, decay, attack=0.002):
    x = t(dur)
    return np.minimum(x / attack, 1) * np.exp(-x / decay)


def noise(dur, smooth=1):
    n = rng.uniform(-1, 1, int(SR * dur))
    return np.convolve(n, np.ones(smooth) / smooth, "same") if smooth > 1 else n


def sweep_noise(dur, w0, w1):
    """Noise whose brightness glides from smoothing width w0 to w1 (a poor man's filter sweep)."""
    n = rng.uniform(-1, 1, int(SR * dur))
    out = np.zeros_like(n)
    parts = 40
    size = len(n) // parts
    for i in range(parts):
        w = max(1, int(w0 + (w1 - w0) * i / (parts - 1)))
        seg = n[max(0, i * size - w):(i + 1) * size + w]
        out[i * size:(i + 1) * size] = (np.convolve(seg, np.ones(w) / w, "same")[(min(i * size, w)):][:size]
                                        if w > 1 else seg[min(i * size, w):][:size])
    return out / (np.max(np.abs(out)) + 1e-9)


def tone(freq, dur, decay, partials=((1, 1.0),), attack=0.002):
    x = t(dur)
    return sum(a * np.sin(2 * np.pi * freq * m * x) for m, a in partials) * env(dur, decay, attack)


def bell(freq, dur=0.6, decay=0.18):
    return tone(freq, dur, decay, ((1, 1.0), (2.76, 0.45), (5.4, 0.2), (8.9, 0.08)))


def clang(freq, dur=0.7, decay=0.22):
    return tone(freq, dur, decay, ((1, 1.0), (1.59, 0.7), (2.14, 0.55), (2.65, 0.4), (3.3, 0.3), (4.2, 0.2)))


def saw(freq, dur, decay):
    x = t(dur)
    return (2 * ((freq * x) % 1) - 1) * env(dur, decay)


def mix(*sigs):
    """Sums signals of different lengths."""
    out = np.zeros(max(len(x) for x in sigs))
    for x in sigs:
        out[:len(x)] += x
    return out


def add(buf, at, sig, gain=1.0):
    i = int(at * SR)
    n = min(len(sig), len(buf) - i)
    if n > 0:
        buf[i:i + n] += sig[:n] * gain


def click(body=170):
    return noise(0.05, 3) * env(0.05, 0.006) + 0.6 * tone(body, 0.05, 0.012) + 0.3 * tone(1900, 0.05, 0.004)


def sweep_tone(f0, f1, dur, shape=1.0):
    x = t(dur)
    freq = f0 + (f1 - f0) * (x / dur) ** shape
    return np.sin(2 * np.pi * np.cumsum(freq) / SR)


def start():
    """A boiler lighting: a thump, a rising hiss and a bell."""
    out = np.zeros(int(SR * 0.8))
    add(out, 0, mix(noise(0.08, 6) * env(0.08, 0.02), tone(70, 0.25, 0.07)), 1.0)
    add(out, 0.05, sweep_noise(0.6, 2, 30) * env(0.6, 0.4, 0.15), 0.5)
    add(out, 0.3, bell(660, 0.5, 0.15), 0.5)
    return out


def build():
    """Metal on metal: a clank and a short puff."""
    out = np.zeros(int(SR * 0.4))
    add(out, 0, clang(520, 0.3, 0.06), 0.7)
    add(out, 0, click(120), 0.8)
    add(out, 0.02, sweep_noise(0.3, 3, 25) * env(0.3, 0.1), 0.35)
    return out


def combo():
    """Like build, with a bright two-note chime on top."""
    out = build()
    out = np.concatenate([out, np.zeros(int(SR * 0.3))])
    add(out, 0.03, bell(1175, 0.5, 0.12), 0.5)
    add(out, 0.13, bell(1760, 0.5, 0.12), 0.45)
    return out


def tick():
    out = np.zeros(int(SR * 0.2))
    add(out, 0, click(260), 0.9)
    add(out, 0, tone(1500, 0.12, 0.03), 0.4)
    return out


def whistle():
    """A steam whistle that wavers a little."""
    x = t(0.7)
    wob = 1 + 0.015 * np.sin(2 * np.pi * 7 * x)
    f = 880 * wob
    body = np.sin(2 * np.pi * np.cumsum(f) / SR) + 0.4 * np.sin(2 * np.pi * np.cumsum(f * 2) / SR)
    breath = sweep_noise(0.7, 3, 3) * 0.25
    shape = np.minimum(x / 0.04, 1) * np.minimum((0.7 - x) / 0.15, 1)
    return (body * 0.6 + breath) * shape


def boom():
    """A low blast, a burst of steam and a ring of debris."""
    out = np.zeros(int(SR * 1.8))
    x = t(1.2)
    add(out, 0, np.sin(2 * np.pi * np.cumsum(95 * np.exp(-x * 2.2) + 28) / SR) * env(1.2, 0.4, 0.004), 1.0)
    add(out, 0, noise(0.4, 4) * env(0.4, 0.09), 0.9)
    add(out, 0.02, sweep_noise(1.5, 2, 40) * env(1.5, 0.5, 0.01), 0.6)
    for i in range(8):
        add(out, 0.12 + i * 0.07 + rng.uniform(0, 0.03), clang(rng.uniform(500, 2600), 0.4, 0.06), 0.15 * (1 - i / 10))
    return out


def fizzle():
    out = np.zeros(int(SR * 0.8))
    add(out, 0, sweep_noise(0.7, 2, 40) * env(0.7, 0.3, 0.02), 0.6)
    x = t(0.6)
    add(out, 0, np.sin(2 * np.pi * np.cumsum(300 - 220 * x / 0.6) / SR) * env(0.6, 0.25), 0.5)
    return out


def shake():
    out = np.zeros(int(SR * 0.6))
    for i in range(5):
        add(out, i * 0.07 + rng.uniform(0, 0.02), clang(rng.uniform(180, 700), 0.3, 0.05), 0.5)
    add(out, 0, noise(0.15, 5) * env(0.15, 0.04), 0.7)
    return out


SOUNDS = {"start": start, "build": build, "combo": combo, "tick": tick, "whistle": whistle, "boom": boom,
          "fizzle": fizzle, "shake": shake}

OUT.mkdir(parents=True, exist_ok=True)
for old in OUT.glob("*.ogg"):
    old.unlink()
sounds = {}
for name, make in SOUNDS.items():
    audio = make()
    audio = np.tanh(audio * 1.1) / np.tanh(1.1)
    audio = audio / max(1e-9, np.max(np.abs(audio))) * 0.9
    fade = int(SR * 0.004)
    audio[-fade:] *= np.linspace(1, 0, fade)
    wav = OUT / f"{name}.wav"
    with wave.open(str(wav), "wb") as f:
        f.setnchannels(1)
        f.setsampwidth(2)
        f.setframerate(SR)
        f.writeframes((audio * 32767).astype("<i2").tobytes())
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", str(wav), "-c:a", "libvorbis", "-q:a", "5",
                    str(OUT / f"{name}.ogg")], check=True)
    wav.unlink()
    sounds[name] = {"subtitle": f"subtitles.steamblaster.{name}", "sounds": [f"steamblaster:{name}"]}
(ROOT / "sounds.json").write_text(json.dumps(sounds, indent=2) + "\n")
print("ok", sorted(p.name for p in OUT.iterdir()))
