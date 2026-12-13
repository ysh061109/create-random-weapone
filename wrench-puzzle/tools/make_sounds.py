#!/usr/bin/env python3
"""Synthesizes the wrench puzzle sounds (all original, no samples). Needs numpy and ffmpeg."""
import json
import pathlib
import subprocess
import wave

import numpy as np

SR = 44100
ROOT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/wrenchpuzzle"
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
    out = np.zeros(int(SR * 0.7))
    add(out, 0, mix(noise(0.06, 5) * env(0.06, 0.012), tone(140, 0.12, 0.03)), 0.9)
    x = t(0.5)
    ramp = sweep_tone(110, 540, 0.5, 1.6)
    add(out, 0.05, (ramp + 0.4 * np.sin(3 * np.cumsum(110 + 430 * (x / 0.5) ** 1.6) * 2 * np.pi / SR)) * np.minimum(x / 0.05, 1) * np.exp(-x / 0.45) * 0.5)
    add(out, 0.34, bell(1568, 0.35, 0.09), 0.45)
    add(out, 0.42, bell(2093, 0.3, 0.08), 0.3)
    return out


def turn():
    out = np.zeros(int(SR * 0.22))
    add(out, 0, click(140), 0.8)
    add(out, 0.055, click(215), 0.7)
    add(out, 0.012, tone(1400, 0.12, 0.03, ((1, 1), (2.4, 0.3))), 0.25)
    add(out, 0.0, tone(70, 0.1, 0.03), 0.5)
    return out


def link():
    out = np.zeros(int(SR * 0.7))
    add(out, 0, bell(880, 0.65, 0.2), 0.7)
    add(out, 0.012, bell(1760, 0.5, 0.12), 0.35)
    add(out, 0.0, click(900) * 0.3, 1.0)
    return out


def grab():
    out = np.zeros(int(SR * 0.3))
    add(out, 0, mix(tone(88, 0.18, 0.05), noise(0.08, 8) * env(0.08, 0.015)), 1.0)
    add(out, 0.015, tone(520, 0.14, 0.03, ((1, 1), (2.7, 0.4))), 0.35)
    x = t(0.16)
    add(out, 0.04, np.sin(2 * np.pi * np.cumsum(700 + 500 * x / 0.16) / SR) * env(0.16, 0.05), 0.15)
    return out


def hit_ok():
    out = np.zeros(int(SR * 0.7))
    add(out, 0, bell(1046.5, 0.6, 0.16), 0.7)
    add(out, 0.07, bell(1318.5, 0.6, 0.16), 0.7)
    add(out, 0.14, bell(1568, 0.6, 0.2), 0.6)
    return out


def hit_bad():
    x = t(0.38)
    buzz = np.sign(np.sin(2 * np.pi * 105 * x)) * (0.6 + 0.4 * np.sin(2 * np.pi * 22 * x))
    return (buzz * env(0.38, 0.12, 0.004) * 0.7 + 0.3 * tone(60, 0.38, 0.1))


def smash():
    out = np.zeros(int(SR * 0.7))
    add(out, 0, noise(0.22, 4) * env(0.22, 0.05), 1.0)
    add(out, 0, tone(95, 0.22, 0.06), 1.0)
    for i in range(7):
        add(out, 0.02 + i * 0.045 + rng.uniform(0, 0.02), clang(rng.uniform(900, 3400), 0.3, 0.05), 0.2)
    add(out, 0.05, noise(0.4, 14) * env(0.4, 0.1), 0.35)
    return out


def warn():
    out = np.zeros(int(SR * 0.62))
    for i, f in enumerate((880, 660, 880, 660)):
        x = t(0.13)
        add(out, i * 0.14, (np.sin(2 * np.pi * f * x) + 0.35 * np.sin(2 * np.pi * f * 3 * x)) * env(0.13, 0.07, 0.004), 0.55)
    return out


def shake():
    out = np.zeros(int(SR * 0.9))
    add(out, 0, clang(196, 0.9, 0.3), 0.8)
    add(out, 0, mix(noise(0.1, 3) * env(0.1, 0.02), tone(70, 0.15, 0.05)), 0.9)
    for i in range(10):  # loose bolts rattling
        add(out, 0.08 + i * 0.05 + rng.uniform(0, 0.02), click(rng.uniform(300, 900)), 0.22 * (1 - i / 12))
    return out


def success():
    out = np.zeros(int(SR * 1.2))
    for i, f in enumerate((523.25, 659.25, 783.99, 1046.5)):
        add(out, i * 0.075, bell(f, 0.8, 0.22), 0.55)
    add(out, 0.3, bell(2093, 0.8, 0.3), 0.3)
    add(out, 0, sweep_noise(0.5, 40, 2) * np.minimum(t(0.5) / 0.4, 1) * np.exp(-t(0.5) / 0.4), 0.18)
    add(out, 0.3, mix(tone(130.8, 0.8, 0.3), tone(196, 0.8, 0.3)), 0.3)
    return out


def fail():
    out = np.zeros(int(SR * 0.95))
    for i, f in enumerate((392, 330, 262)):
        add(out, i * 0.15, mix(saw(f, 0.4, 0.14) * 0.3, tone(f / 2, 0.4, 0.14) * 0.4), 1.0)
    add(out, 0.42, mix(tone(52, 0.5, 0.15), noise(0.2, 10) * env(0.2, 0.04)), 0.9)
    return out


def launch():
    out = np.zeros(int(SR * 1.0))
    add(out, 0, mix(tone(70, 0.25, 0.07), noise(0.12, 4) * env(0.12, 0.03)), 1.0)
    x = t(0.8)
    add(out, 0.02, sweep_noise(0.8, 30, 2) * (x / 0.8) ** 0.6 * np.exp(-x / 1.2), 0.7)
    add(out, 0.02, sweep_tone(180, 1500, 0.8, 1.8) * np.minimum(x / 0.1, 1) * np.exp(-x / 0.7), 0.25)
    add(out, 0.01, bell(1318.5, 0.4, 0.1), 0.25)
    return out


def whoosh():
    x = t(0.3)
    return sweep_noise(0.3, 18, 4) * np.sin(np.pi * x / 0.3) ** 2 * 0.8


def impact():
    out = np.zeros(int(SR * 1.2))
    x = t(0.5)
    boom = np.sin(2 * np.pi * np.cumsum(75 - 40 * np.minimum(x / 0.4, 1)) / SR) * np.exp(-x / 0.18)
    add(out, 0, boom, 1.0)
    add(out, 0, noise(0.15, 2) * env(0.15, 0.03), 0.9)
    add(out, 0, sweep_noise(0.9, 8, 40) * env(0.9, 0.25, 0.01), 0.5)
    for i in range(9):
        add(out, 0.03 + i * 0.06 + rng.uniform(0, 0.03), clang(rng.uniform(700, 3000), 0.4, 0.07), 0.18 * (1 - i / 11))
    return out


def bank():
    """A puzzle is solved and locked away for later, instead of firing at once: muted, not a full fanfare."""
    out = np.zeros(int(SR * 0.55))
    add(out, 0, bell(784, 0.3, 0.09), 0.4)
    add(out, 0.05, bell(987.8, 0.28, 0.08), 0.3)
    add(out, 0.16, mix(tone(220, 0.12, 0.04), click(260) * 0.5), 0.4)  # a little latch clicking shut
    return out


def charge():
    """The wind-up before a banked attack launches: a rising hum, loud enough to warn and dodge."""
    out = np.zeros(int(SR * 0.7))
    x = t(0.68)
    rise = sweep_tone(90, 420, 0.68, 1.4)
    add(out, 0, rise * np.minimum(x / 0.1, 1) * (0.3 + 0.7 * (x / 0.68) ** 1.5), 0.55)
    add(out, 0, sweep_noise(0.68, 50, 4) * (x / 0.68) ** 1.2, 0.3)
    add(out, 0.6, click(500), 0.4)
    return out


SOUNDS = {"start": start, "turn": turn, "link": link, "grab": grab, "hit_ok": hit_ok, "hit_bad": hit_bad,
          "smash": smash, "warn": warn, "shake": shake, "success": success, "fail": fail, "launch": launch,
          "whoosh": whoosh, "impact": impact, "bank": bank, "charge": charge}
SUBTITLES = {"start": "퍼즐 시작", "turn": "부품 회전", "link": "회전이 이어짐", "grab": "제어기를 붙잡음", "hit_ok": "속도가 맞음",
             "hit_bad": "속도가 어긋남", "smash": "기계 해체", "warn": "경고", "shake": "장치가 흐트러짐", "success": "조립 완료",
             "fail": "조립 실패", "launch": "장치 발사", "whoosh": "장치가 날아감", "impact": "장치가 명중",
             "bank": "공격이 저장됨", "charge": "저장한 공격이 방출되는 중"}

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
    sounds[name] = {"subtitle": f"wrenchpuzzle.subtitle.{name}", "sounds": [f"wrenchpuzzle:{name}"]}
(ROOT / "sounds.json").write_text(json.dumps(sounds, indent=2) + "\n")
lang = ROOT / "lang"
for code, translate in (("ko_kr", lambda n: SUBTITLES[n]), ("en_us", lambda n: n.replace("_", " "))):
    path = lang / f"{code}.json"
    data = json.loads(path.read_text())
    for name in SOUNDS:
        data[f"wrenchpuzzle.subtitle.{name}"] = translate(name)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n")
print("ok", sorted(p.name for p in OUT.iterdir()))
