#!/usr/bin/env python3
"""Synthesizes the Architect's sounds (all original, no samples). Needs numpy and ffmpeg."""
import json
import pathlib
import subprocess
import wave

import numpy as np

SR = 44100
ROOT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/architect"
OUT = ROOT / "sounds"
rng = np.random.default_rng(29)


def t(dur):
    return np.arange(int(SR * dur)) / SR


def env(dur, decay, attack=0.002):
    x = t(dur)
    return np.minimum(x / attack, 1) * np.exp(-x / decay)


def noise(dur, smooth=1):
    n = rng.uniform(-1, 1, int(SR * dur))
    return np.convolve(n, np.ones(smooth) / smooth, "same") if smooth > 1 else n


def sweep_noise(dur, w0, w1):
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


def sweep_tone(f0, f1, dur, shape=1.0):
    x = t(dur)
    freq = f0 + (f1 - f0) * (x / dur) ** shape
    return np.sin(2 * np.pi * np.cumsum(freq) / SR)


def mix(*sigs):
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


def unfurl():
    """Paper unrolling open: a soft rustle swelling then settling, with a light low thump at the end."""
    out = np.zeros(int(SR * 0.75))
    x = t(0.55)
    add(out, 0, sweep_noise(0.55, 4, 30) * np.sin(np.pi * np.minimum(x / 0.55, 1)) ** 0.7, 0.55)
    add(out, 0.5, tone(90, 0.2, 0.06), 0.3)
    add(out, 0.52, click(140) * 0.4, 0.5)
    return out


def flip():
    """A quick page flick, for stepping through the file list."""
    out = np.zeros(int(SR * 0.16))
    add(out, 0, sweep_noise(0.1, 2, 14) * env(0.1, 0.03), 0.6)
    add(out, 0.0, tone(1200, 0.05, 0.01), 0.1)
    return out


def confirm():
    """Picking a schematic: a crisp two-note lock-in."""
    out = np.zeros(int(SR * 0.55))
    add(out, 0, bell(880, 0.3, 0.08), 0.6)
    add(out, 0.08, bell(1318.5, 0.35, 0.1), 0.6)
    add(out, 0.0, click(700) * 0.3, 1.0)
    return out


def fire():
    """The cannon fires virtually: muffled, airy, nothing like a real shot."""
    out = np.zeros(int(SR * 0.9))
    add(out, 0, mix(tone(60, 0.3, 0.09), noise(0.2, 10) * env(0.2, 0.05)), 0.8)
    x = t(0.6)
    add(out, 0.02, sweep_noise(0.6, 40, 6) * (x / 0.6) ** 0.5 * np.exp(-x / 0.9), 0.5)
    add(out, 0.05, bell(660, 0.4, 0.12), 0.25)
    return out


def hologram():
    """The hologram shimmers into being: a rising, slightly wavering pad."""
    out = np.zeros(int(SR * 1.0))
    x = t(0.9)
    rise = sweep_tone(220, 660, 0.9, 1.3)
    tremolo = 0.7 + 0.3 * np.sin(2 * np.pi * 7 * x)
    add(out, 0, rise * tremolo * np.minimum(x / 0.2, 1) * np.exp(-x / 1.4), 0.3)
    add(out, 0, sweep_noise(0.9, 60, 10) * np.minimum(x / 0.3, 1) * np.exp(-x / 1.2), 0.18)
    return out


def assemble():
    """Rapid nanite-like construction: a dense flurry of tiny clicks."""
    out = np.zeros(int(SR * 0.8))
    for i in range(28):
        add(out, i * 0.026 + rng.uniform(0, 0.01), click(rng.uniform(500, 2600)), 0.22)
    add(out, 0, noise(0.5, 3) * env(0.5, 0.15), 0.12)
    return out


def choose():
    """A soft two-blip UI prompt, asking which attack to use."""
    out = np.zeros(int(SR * 0.35))
    add(out, 0, tone(740, 0.12, 0.05, ((1, 1), (2, 0.3))), 0.4)
    add(out, 0.1, tone(988, 0.16, 0.06, ((1, 1), (2, 0.3))), 0.4)
    return out


def march():
    """A heavy mechanical footfall, for the forward-march attack."""
    out = np.zeros(int(SR * 0.4))
    add(out, 0, mix(tone(65, 0.22, 0.06), noise(0.08, 6) * env(0.08, 0.02)), 1.0)
    add(out, 0.01, clang(190, 0.25, 0.06), 0.3)
    return out


def orbit():
    """A steady circling whoosh, looped under the orbit attack."""
    x = t(0.5)
    return sweep_noise(0.5, 10, 24) * (0.5 + 0.5 * np.sin(np.pi * x / 0.5)) * 0.75


def launch():
    """The finished build launches, mechanical rather than organic: a turbine-like spin-up."""
    out = np.zeros(int(SR * 1.0))
    add(out, 0, mix(tone(85, 0.22, 0.06), noise(0.1, 4) * env(0.1, 0.03)), 1.0)
    x = t(0.8)
    add(out, 0.02, sweep_noise(0.8, 26, 3) * (x / 0.8) ** 0.6 * np.exp(-x / 1.1), 0.65)
    add(out, 0.02, sweep_tone(260, 1700, 0.8, 1.6) * np.minimum(x / 0.1, 1) * np.exp(-x / 0.6), 0.22)
    return out


def impact():
    out = np.zeros(int(SR * 1.1))
    x = t(0.45)
    boom = np.sin(2 * np.pi * np.cumsum(80 - 42 * np.minimum(x / 0.35, 1)) / SR) * np.exp(-x / 0.16)
    add(out, 0, boom, 1.0)
    add(out, 0, noise(0.14, 2) * env(0.14, 0.03), 0.85)
    for i in range(8):
        add(out, 0.03 + i * 0.055 + rng.uniform(0, 0.03), clang(rng.uniform(800, 3200), 0.35, 0.06), 0.16 * (1 - i / 10))
    return out


SOUNDS = {"unfurl": unfurl, "flip": flip, "confirm": confirm, "fire": fire, "hologram": hologram,
          "assemble": assemble, "choose": choose, "march": march, "orbit": orbit, "launch": launch,
          "impact": impact}
SUBTITLES = {"unfurl": "청사진이 펼쳐짐", "flip": "설계도 넘김", "confirm": "설계도 선택됨", "fire": "설계 대포 발사",
             "hologram": "홀로그램 표시", "assemble": "빠른 조립", "choose": "공격 방식 선택 대기",
             "march": "구조물 전진", "orbit": "구조물 공전", "launch": "구조물 발사", "impact": "구조물 명중"}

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
    loop = name in ("orbit",)
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", str(wav), "-c:a", "libvorbis", "-q:a", "5",
                    str(OUT / f"{name}.ogg")], check=True)
    wav.unlink()
    sounds[name] = {"subtitle": f"architect.subtitle.{name}", "sounds": [{"name": f"architect:{name}", "stream": False}] if not loop
                    else [f"architect:{name}"]}
(ROOT / "sounds.json").write_text(json.dumps(sounds, indent=2) + "\n")
lang = ROOT / "lang"
for code, translate in (("ko_kr", lambda n: SUBTITLES[n]), ("en_us", lambda n: n.replace("_", " "))):
    path = lang / f"{code}.json"
    data = json.loads(path.read_text()) if path.exists() else {}
    for name in SOUNDS:
        data[f"architect.subtitle.{name}"] = translate(name)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n")
print("ok", sorted(p.name for p in OUT.iterdir()))
