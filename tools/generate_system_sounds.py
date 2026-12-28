#!/usr/bin/env python3
"""
Generates original, studio-quality, royalty-free 44.1 kHz 16-bit PCM WAV sound effects
and alarm audio files for the System Android app.

All sounds are synthesized mathematically from scratch with smooth cosine envelopes,
soft glass/bell harmonics, subtle room reflections, filtered noise textures,
DC-offset removal, and peak normalization so there is zero clipping or harshness.

Output directory: app/src/main/res/raw/
"""

import math
import os
import random
import struct
import wave

SAMPLE_RATE = 44100
OUT_DIR = os.path.join("app", "src", "main", "res", "raw")
TWO_PI = 2.0 * math.pi


def clamp(x, lo=-1.0, hi=1.0):
    return lo if x < lo else (hi if x > hi else x)


def cosine_fade(i, total, fade_in_ms=2.0, fade_out_ms=6.0):
    fi = max(1, int(SAMPLE_RATE * fade_in_ms / 1000.0))
    fo = max(1, int(SAMPLE_RATE * fade_out_ms / 1000.0))
    g = 1.0
    if i < fi:
        g *= 0.5 * (1.0 - math.cos(math.pi * i / fi))
    if i > total - fo:
        rem = max(0, total - i)
        g *= 0.5 * (1.0 - math.cos(math.pi * rem / fo))
    return g


def remove_dc(samples):
    if not samples:
        return samples
    mean = sum(samples) / len(samples)
    return [s - mean for s in samples]


def apply_one_pole_lowpass(samples, cutoff_hz):
    rc = 1.0 / (TWO_PI * max(20.0, cutoff_hz))
    dt = 1.0 / SAMPLE_RATE
    alpha = dt / (rc + dt)
    y = 0.0
    out = [0.0] * len(samples)
    for i, x in enumerate(samples):
        y += alpha * (x - y)
        out[i] = y
    return out


def apply_one_pole_highpass(samples, cutoff_hz):
    rc = 1.0 / (TWO_PI * max(20.0, cutoff_hz))
    dt = 1.0 / SAMPLE_RATE
    alpha = rc / (rc + dt)
    y = 0.0
    prev_x = 0.0
    out = [0.0] * len(samples)
    for i, x in enumerate(samples):
        y = alpha * (y + x - prev_x)
        prev_x = x
        out[i] = y
    return out


def add_reverb(samples, taps_ms_gain, tail_ms=140):
    extra = int(SAMPLE_RATE * tail_ms / 1000.0)
    out = list(samples) + [0.0] * extra
    n = len(out)
    for delay_ms, gain in taps_ms_gain:
        d = int(SAMPLE_RATE * delay_ms / 1000.0)
        for i in range(d, n):
            out[i] += out[i - d] * gain
    return out


def soft_limit(samples):
    return [math.tanh(s * 1.15) / math.tanh(1.15) for s in samples]


def normalize(samples, peak_db=-1.5):
    samples = remove_dc(samples)
    peak = max((abs(s) for s in samples), default=1.0)
    if peak < 1e-9:
        return samples
    target = 10.0 ** (peak_db / 20.0)
    scale = target / peak
    return [clamp(s * scale, -0.99, 0.99) for s in samples]


def write_wav(name, samples, peak_db=-3.0, fade_in_ms=1.5, fade_out_ms=8.0):
    os.makedirs(OUT_DIR, exist_ok=True)
    n = len(samples)
    shaped = [samples[i] * cosine_fade(i, n, fade_in_ms, fade_out_ms) for i in range(n)]
    shaped = normalize(soft_limit(shaped), peak_db=peak_db)
    path = os.path.join(OUT_DIR, f"{name}.wav")
    pcm = struct.pack(f"<{len(shaped)}h", *(int(clamp(s, -1.0, 1.0) * 32767.0) for s in shaped))
    with wave.open(path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SAMPLE_RATE)
        wf.writeframes(pcm)
    return path, len(shaped) / SAMPLE_RATE, os.path.getsize(path)


def new_buf(duration_ms):
    return [0.0] * int(SAMPLE_RATE * duration_ms / 1000.0)


def add_tone(buf, freq_start, start_ms, dur_ms, gain=1.0, freq_end=None,
             attack_ms=4.0, decay_rate=5.0, harmonics=((1.0, 1.0),)):
    if freq_end is None:
        freq_end = freq_start
    s0 = int(SAMPLE_RATE * start_ms / 1000.0)
    dn = max(1, int(SAMPLE_RATE * dur_ms / 1000.0))
    an = max(1, int(SAMPLE_RATE * attack_ms / 1000.0))
    phase = 0.0
    for i in range(dn):
        idx = s0 + i
        if idx >= len(buf):
            break
        p = i / dn
        freq = freq_start + (freq_end - freq_start) * (1.0 - (1.0 - p) ** 2)
        phase += TWO_PI * freq / SAMPLE_RATE
        env_a = 0.5 * (1.0 - math.cos(math.pi * i / an)) if i < an else 1.0
        env_d = math.exp(-decay_rate * p)
        tail = ((1.0 - p) / 0.14) if p > 0.86 else 1.0
        val = 0.0
        for mult, w in harmonics:
            val += math.sin(phase * mult) * w
        buf[idx] += val * gain * env_a * env_d * tail


def add_noise_burst(buf, start_ms, dur_ms, gain=0.25, seed=1, hp_hz=1200.0, lp_hz=4500.0, decay_rate=10.0):
    rng = random.Random(seed)
    dn = max(1, int(SAMPLE_RATE * dur_ms / 1000.0))
    raw = [rng.uniform(-1.0, 1.0) for _ in range(dn)]
    flt = apply_one_pole_lowpass(apply_one_pole_highpass(raw, hp_hz), lp_hz)
    s0 = int(SAMPLE_RATE * start_ms / 1000.0)
    an = max(1, int(SAMPLE_RATE * 1.5 / 1000.0))
    for i, x in enumerate(flt):
        idx = s0 + i
        if idx >= len(buf):
            break
        p = i / dn
        env_a = 0.5 * (1.0 - math.cos(math.pi * i / an)) if i < an else 1.0
        buf[idx] += x * gain * env_a * math.exp(-decay_rate * p)


# ==================== UI CLICK SOUNDS (8) ====================

def gen_ui_soft_click():
    buf = new_buf(52)
    add_tone(buf, 1180, 0, 28, gain=0.75, freq_end=480, attack_ms=1.2, decay_rate=9.5,
             harmonics=((1.0, 1.0), (2.0, 0.16)))
    add_noise_burst(buf, 0, 14, gain=0.28, seed=101, hp_hz=1800, lp_hz=5200, decay_rate=14.0)
    return apply_one_pole_lowpass(buf, 5800)


def gen_ui_glass_tap():
    buf = new_buf(88)
    add_tone(buf, 2217.46, 0, 74, gain=0.72, freq_end=2190, attack_ms=1.0, decay_rate=6.8,
             harmonics=((1.0, 1.0), (2.756, 0.22), (4.07, 0.08)))
    add_tone(buf, 1108.73, 0, 42, gain=0.32, attack_ms=1.5, decay_rate=10.0)
    add_noise_burst(buf, 0, 10, gain=0.18, seed=102, hp_hz=2800, lp_hz=7600, decay_rate=18.0)
    return add_reverb(buf, ((21, 0.11), (37, 0.06)), tail_ms=42)


def gen_ui_digital_tap():
    buf = new_buf(62)
    add_tone(buf, 1620, 0, 46, gain=0.80, freq_end=840, attack_ms=1.0, decay_rate=7.6,
             harmonics=((1.0, 1.0), (1.5, 0.18), (2.0, 0.10)))
    add_noise_burst(buf, 0, 8, gain=0.14, seed=103, hp_hz=2400, lp_hz=6400, decay_rate=20.0)
    return buf


def gen_ui_smooth_touch():
    buf = new_buf(68)
    add_tone(buf, 640, 0, 52, gain=0.88, freq_end=265, attack_ms=3.0, decay_rate=7.0,
             harmonics=((1.0, 1.0), (2.0, 0.10)))
    add_noise_burst(buf, 0, 12, gain=0.12, seed=104, hp_hz=600, lp_hz=2200, decay_rate=12.0)
    return apply_one_pole_lowpass(buf, 3200)


def gen_ui_minimal_click():
    """Inspired by precision OIS camera micro-tick."""
    buf = new_buf(48)
    add_tone(buf, 2400, 0, 12, gain=0.62, freq_end=920, attack_ms=0.5, decay_rate=14.0)
    add_tone(buf, 1120, 3, 24, gain=0.70, freq_end=430, attack_ms=0.8, decay_rate=11.0,
             harmonics=((1.0, 1.0), (2.3, 0.15)))
    add_noise_burst(buf, 0, 9, gain=0.35, seed=105, hp_hz=2200, lp_hz=6800, decay_rate=18.0)
    return apply_one_pole_lowpass(buf, 6600)


def gen_ui_crystal_touch():
    buf = new_buf(105)
    add_tone(buf, 2637.02, 0, 88, gain=0.65, attack_ms=1.2, decay_rate=5.8,
             harmonics=((1.0, 1.0), (2.0, 0.20), (3.01, 0.10)))
    add_tone(buf, 3951.07, 6, 75, gain=0.28, attack_ms=1.5, decay_rate=6.8)
    return add_reverb(buf, ((19, 0.12), (34, 0.06)), tail_ms=52)


def gen_ui_soft_switch():
    buf = new_buf(76)
    add_tone(buf, 740, 0, 26, gain=0.55, freq_end=980, attack_ms=1.2, decay_rate=10.0)
    add_tone(buf, 1320, 22, 42, gain=0.65, freq_end=1580, attack_ms=1.5, decay_rate=8.5,
             harmonics=((1.0, 1.0), (2.0, 0.12)))
    add_noise_burst(buf, 0, 9, gain=0.16, seed=107, hp_hz=1900, lp_hz=5000, decay_rate=16.0)
    return buf


def gen_ui_futuristic_tap():
    buf = new_buf(84)
    s0 = len(buf)
    phase_c = 0.0
    phase_m = 0.0
    for i in range(s0):
        p = i / s0
        fc = 1480.0 - 520.0 * (p ** 0.7)
        fm = 740.0
        phase_m += TWO_PI * fm / SAMPLE_RATE
        mod = math.sin(phase_m) * (1.25 * math.exp(-7.0 * p))
        phase_c += TWO_PI * fc / SAMPLE_RATE
        env_a = 0.5 * (1.0 - math.cos(math.pi * i / max(1, int(SAMPLE_RATE * 0.0015)))) if i < int(SAMPLE_RATE * 0.0015) else 1.0
        buf[i] = math.sin(phase_c + mod) * env_a * math.exp(-6.2 * p)
    return add_reverb(buf, ((17, 0.10),), tail_ms=32)


# ==================== NAVIGATION SOUNDS (5) ====================

def gen_nav_soft_transition():
    buf = new_buf(175)
    add_noise_burst(buf, 0, 150, gain=0.35, seed=201, hp_hz=700, lp_hz=2800, decay_rate=3.8)
    add_tone(buf, 392.00, 0, 155, gain=0.42, freq_end=523.25, attack_ms=26, decay_rate=4.2,
             harmonics=((1.0, 1.0), (2.0, 0.10)))
    return add_reverb(apply_one_pole_lowpass(buf, 3600), ((28, 0.14), (52, 0.07)), tail_ms=65)


def gen_nav_airy_switch():
    buf = new_buf(145)
    add_tone(buf, 587.33, 0, 120, gain=0.48, freq_end=880.00, attack_ms=14, decay_rate=4.6,
             harmonics=((1.0, 1.0), (2.0, 0.08)))
    add_noise_burst(buf, 0, 110, gain=0.22, seed=202, hp_hz=1500, lp_hz=4800, decay_rate=5.0)
    return add_reverb(buf, ((24, 0.12),), tail_ms=55)


def gen_nav_gentle_slide():
    buf = new_buf(165)
    rng = random.Random(203)
    raw = [rng.uniform(-1.0, 1.0) for _ in range(len(buf))]
    fl = apply_one_pole_lowpass(apply_one_pole_highpass(raw, 480), 2100)
    n = len(buf)
    for i in range(n):
        p = i / n
        env = math.sin(math.pi * p) ** 1.4
        buf[i] = fl[i] * env * 0.72
    add_tone(buf, 329.63, 10, 120, gain=0.20, freq_end=440.0, attack_ms=35, decay_rate=3.8)
    return buf


def gen_nav_digital_transition():
    buf = new_buf(138)
    add_tone(buf, 659.25, 0, 68, gain=0.52, attack_ms=5, decay_rate=6.5, harmonics=((1.0, 1.0), (2.0, 0.12)))
    add_tone(buf, 987.77, 46, 86, gain=0.48, attack_ms=6, decay_rate=5.8, harmonics=((1.0, 1.0), (2.0, 0.08)))
    return add_reverb(buf, ((22, 0.12),), tail_ms=48)


def gen_nav_minimal_navigation():
    buf = new_buf(98)
    add_tone(buf, 880.0, 0, 56, gain=0.48, freq_end=698.46, attack_ms=3.5, decay_rate=6.8,
             harmonics=((1.0, 1.0), (2.0, 0.08)))
    add_noise_burst(buf, 0, 28, gain=0.14, seed=205, hp_hz=1200, lp_hz=3500, decay_rate=9.0)
    return add_reverb(buf, ((18, 0.09),), tail_ms=38)


# ==================== CONFIRMATION SOUNDS (5) ====================

def gen_conf_soft_success():
    buf = new_buf(360)
    add_tone(buf, 523.25, 0, 260, gain=0.62, attack_ms=6, decay_rate=3.8, harmonics=((1.0, 1.0), (2.0, 0.14), (3.0, 0.04)))
    add_tone(buf, 659.25, 78, 280, gain=0.68, attack_ms=7, decay_rate=3.6, harmonics=((1.0, 1.0), (2.0, 0.12), (3.0, 0.03)))
    return add_reverb(buf, ((42, 0.15), (78, 0.08)), tail_ms=110)


def gen_conf_gentle_chime():
    buf = new_buf(480)
    add_tone(buf, 523.25, 0, 390, gain=0.52, attack_ms=9, decay_rate=3.4, harmonics=((1.0, 1.0), (2.0, 0.12)))
    add_tone(buf, 659.25, 72, 370, gain=0.48, attack_ms=9, decay_rate=3.5, harmonics=((1.0, 1.0), (2.0, 0.10)))
    add_tone(buf, 783.99, 144, 340, gain=0.46, attack_ms=9, decay_rate=3.5, harmonics=((1.0, 1.0), (2.0, 0.09)))
    add_tone(buf, 1046.50, 210, 310, gain=0.32, attack_ms=12, decay_rate=3.8)
    return add_reverb(buf, ((55, 0.17), (98, 0.09)), tail_ms=160)


def gen_conf_crystal_confirmation():
    buf = new_buf(420)
    notes = (659.25, 830.61, 987.77, 1318.51)
    for idx, f in enumerate(notes):
        add_tone(buf, f, idx * 54, 290, gain=0.52 - idx * 0.06, attack_ms=3.0, decay_rate=4.2,
                 harmonics=((1.0, 1.0), (2.756, 0.10), (2.0, 0.12)))
    return add_reverb(buf, ((38, 0.15), (72, 0.09)), tail_ms=150)


def gen_conf_smooth_completion():
    buf = new_buf(390)
    add_tone(buf, 440.00, 0, 180, gain=0.58, attack_ms=5, decay_rate=4.8, harmonics=((1.0, 1.0), (2.0, 0.15)))
    add_tone(buf, 587.33, 62, 240, gain=0.62, attack_ms=5, decay_rate=4.2, harmonics=((1.0, 1.0), (2.0, 0.12)))
    add_tone(buf, 880.00, 128, 280, gain=0.55, attack_ms=6, decay_rate=3.6, harmonics=((1.0, 1.0), (2.0, 0.09)))
    return add_reverb(buf, ((45, 0.14), (86, 0.07)), tail_ms=125)


def gen_conf_subtle_notification():
    buf = new_buf(320)
    add_tone(buf, 698.46, 0, 180, gain=0.56, attack_ms=6, decay_rate=4.6, harmonics=((1.0, 1.0), (2.0, 0.10)))
    add_tone(buf, 1046.50, 96, 220, gain=0.44, attack_ms=7, decay_rate=4.2, harmonics=((1.0, 1.0), (2.0, 0.07)))
    return add_reverb(buf, ((36, 0.13), (68, 0.07)), tail_ms=110)


# ==================== ERROR SOUNDS (3) ====================

def gen_err_soft_error():
    buf = new_buf(235)
    add_tone(buf, 293.66, 0, 105, gain=0.68, freq_end=261.63, attack_ms=5, decay_rate=5.0,
             harmonics=((1.0, 1.0), (2.0, 0.14), (3.0, 0.04)))
    add_tone(buf, 246.94, 92, 138, gain=0.62, freq_end=220.00, attack_ms=6, decay_rate=4.8,
             harmonics=((1.0, 1.0), (2.0, 0.12)))
    return apply_one_pole_lowpass(buf, 2100)


def gen_err_digital_warning():
    buf = new_buf(255)
    add_tone(buf, 520.0, 0, 90, gain=0.62, freq_end=390.0, attack_ms=3, decay_rate=5.6,
             harmonics=((1.0, 1.0), (2.0, 0.18), (3.0, 0.06)))
    add_tone(buf, 390.0, 110, 135, gain=0.62, freq_end=280.0, attack_ms=3, decay_rate=5.0,
             harmonics=((1.0, 1.0), (2.0, 0.15)))
    return apply_one_pole_lowpass(buf, 2900)


def gen_err_gentle_rejection():
    buf = new_buf(195)
    add_tone(buf, 220.0, 0, 160, gain=0.80, freq_end=146.83, attack_ms=6, decay_rate=4.5,
             harmonics=((1.0, 1.0), (2.0, 0.12)))
    add_noise_burst(buf, 0, 32, gain=0.14, seed=303, hp_hz=350, lp_hz=1200, decay_rate=10.0)
    return apply_one_pole_lowpass(buf, 1600)


# ==================== ALARM SOUNDS (10) ====================

def gen_alarm_classic_digital():
    """Refined classic digital alarm cadence — crisp and unmistakable without harsh square buzz."""
    buf = new_buf(2400)
    for group in (0, 1200):
        for beep in range(4):
            start = group + beep * 165
            add_tone(buf, 1046.50, start, 105, gain=0.78, attack_ms=6, decay_rate=1.8,
                     harmonics=((1.0, 1.0), (2.0, 0.22), (3.0, 0.08)))
    return add_reverb(apply_one_pole_lowpass(buf, 4200), ((55, 0.12),), tail_ms=120)


def gen_alarm_gentle_morning():
    """Warm sunrise marimba-style chord progression."""
    buf = new_buf(3400)
    chords = (
        (0, (261.63, 329.63, 392.00, 523.25)),
        (1100, (293.66, 369.99, 440.00, 587.33)),
        (2200, (329.63, 392.00, 493.88, 659.25)),
    )
    for start, freqs in chords:
        for i, f in enumerate(freqs):
            add_tone(buf, f, start + i * 115, 920, gain=0.45, attack_ms=18, decay_rate=2.4,
                     harmonics=((1.0, 1.0), (2.0, 0.14), (3.0, 0.05)))
    return add_reverb(buf, ((85, 0.18), (165, 0.10)), tail_ms=260)


def gen_alarm_soft_piano():
    """Warm electric-piano-like major-9th arpeggio."""
    buf = new_buf(3600)
    seq = (
        (0, 261.63), (240, 329.63), (480, 392.00), (720, 493.88),
        (960, 587.33), (1320, 493.88), (1680, 392.00), (1920, 523.25),
        (2280, 659.25), (2640, 783.99),
    )
    for st, f in seq:
        add_tone(buf, f, st, 1150, gain=0.46, attack_ms=12, decay_rate=2.2,
                 harmonics=((1.0, 1.0), (2.0, 0.24), (3.0, 0.08), (4.0, 0.03)))
    return add_reverb(buf, ((92, 0.18), (185, 0.11)), tail_ms=300)


def gen_alarm_bell():
    """Clear harmonic brass/desk bell strikes."""
    buf = new_buf(3100)
    strikes = ((0, 587.33), (850, 783.99), (1700, 587.33), (2200, 880.00))
    for st, f in strikes:
        add_tone(buf, f, st, 1250, gain=0.60, attack_ms=5, decay_rate=2.1,
                 harmonics=((1.0, 1.0), (2.0, 0.30), (2.756, 0.18), (4.07, 0.09)))
    return add_reverb(buf, ((76, 0.18), (154, 0.10)), tail_ms=260)


def gen_alarm_nature():
    """Stylized gentle morning birdsong harmonic chirps over soft breeze."""
    buf = new_buf(3500)
    rng = random.Random(405)
    breeze = apply_one_pole_lowpass(apply_one_pole_highpass(
        [rng.uniform(-1.0, 1.0) for _ in range(len(buf))], 320), 1600)
    for i in range(len(buf)):
        p = i / len(buf)
        swell = 0.35 + 0.65 * math.sin(math.pi * p)
        buf[i] += breeze[i] * 0.10 * swell
    # Gentle bird phrases
    chirps = (
        (220, 1760, 2349, 130), (380, 2093, 2637, 120),
        (980, 1975, 2793, 145), (1180, 2349, 1975, 110),
        (1850, 1568, 2349, 140), (2040, 2093, 3135, 125),
        (2680, 1760, 2637, 155),
    )
    for st, f1, f2, dur in chirps:
        add_tone(buf, f1, st, dur, gain=0.40, freq_end=f2, attack_ms=14, decay_rate=3.0,
                 harmonics=((1.0, 1.0), (2.0, 0.06)))
    return add_reverb(buf, ((88, 0.18), (170, 0.10)), tail_ms=220)


def gen_alarm_water():
    """Gentle stream ambience with delicate musical water droplets."""
    buf = new_buf(3400)
    rng = random.Random(406)
    stream = apply_one_pole_lowpass(apply_one_pole_highpass(
        [rng.uniform(-1.0, 1.0) for _ in range(len(buf))], 480), 2900)
    for i in range(len(buf)):
        t = i / SAMPLE_RATE
        ripple = 0.62 + 0.38 * math.sin(TWO_PI * 0.85 * t) * math.cos(TWO_PI * 0.33 * t)
        buf[i] += stream[i] * 0.18 * ripple
    drops = (
        (180, 620, 1180), (540, 740, 1380), (890, 560, 1080),
        (1240, 820, 1540), (1600, 660, 1260), (1990, 780, 1480),
        (2380, 600, 1140), (2790, 880, 1620),
    )
    for st, f1, f2 in drops:
        add_tone(buf, f1, st, 150, gain=0.44, freq_end=f2, attack_ms=6, decay_rate=4.8,
                 harmonics=((1.0, 1.0), (2.0, 0.08)))
    return add_reverb(buf, ((70, 0.16), (145, 0.09)), tail_ms=200)


def gen_alarm_ambient():
    """Warm spacious atmospheric chord swell with subtle pulse."""
    buf = new_buf(3800)
    n = len(buf)
    freqs = (196.00, 293.66, 392.00, 493.88, 587.33)
    for idx, f in enumerate(freqs):
        phase = 0.0
        lfo_rate = 0.42 + idx * 0.11
        for i in range(n):
            t = i / SAMPLE_RATE
            p = i / n
            env = math.sin(math.pi * p) ** 0.85
            breathe = 0.68 + 0.32 * math.sin(TWO_PI * lfo_rate * t)
            phase += TWO_PI * f / SAMPLE_RATE
            buf[i] += math.sin(phase) * env * breathe * (0.28 / (1.0 + idx * 0.18))
    return add_reverb(buf, ((120, 0.16), (240, 0.09)), tail_ms=220)


def gen_alarm_minimal_electronic():
    """Clean modern rhythmic synth plucks."""
    buf = new_buf(2800)
    pattern = (
        (0, 440.00), (220, 554.37), (440, 659.25), (660, 880.00),
        (1100, 440.00), (1320, 554.37), (1540, 659.25), (1760, 880.00),
        (2200, 659.25), (2420, 880.00),
    )
    for st, f in pattern:
        add_tone(buf, f, st, 260, gain=0.58, attack_ms=4, decay_rate=4.6,
                 harmonics=((1.0, 1.0), (2.0, 0.18), (3.0, 0.05)))
    return add_reverb(buf, ((66, 0.15), (132, 0.09)), tail_ms=160)


def gen_alarm_gradual_wakeup():
    """Smooth slowly swelling harmonic progression that wakes calmly."""
    buf = new_buf(4000)
    n = len(buf)
    notes = ((0, 261.63), (450, 329.63), (900, 392.00), (1400, 493.88), (1950, 523.25), (2450, 659.25))
    for st, f in notes:
        add_tone(buf, f, st, 1550, gain=0.45, attack_ms=340, decay_rate=1.6,
                 harmonics=((1.0, 1.0), (2.0, 0.12), (3.0, 0.03)))
    for i in range(n):
        p = i / n
        buf[i] *= (0.28 + 0.72 * (p ** 0.75))
    return add_reverb(buf, ((100, 0.16), (200, 0.09)), tail_ms=240)


def gen_alarm_modern_digital():
    """Contemporary crisp melodic smartphone-style digital alarm."""
    buf = new_buf(2800)
    phrases = (
        (0, (659.25, 987.77, 1318.51, 987.77)),
        (1350, (739.99, 1108.73, 1479.98, 1108.73)),
    )
    for base, freqs in phrases:
        for i, f in enumerate(freqs):
            add_tone(buf, f, base + i * 190, 320, gain=0.60, attack_ms=7, decay_rate=3.8,
                     harmonics=((1.0, 1.0), (2.0, 0.20), (3.0, 0.07)))
    return add_reverb(buf, ((58, 0.14), (118, 0.08)), tail_ms=190)


SOUNDS = [
    # UI Click Sounds (8)
    ("ui_soft_click", gen_ui_soft_click, -3.5, 1.0, 8.0),
    ("ui_glass_tap", gen_ui_glass_tap, -3.5, 1.0, 10.0),
    ("ui_digital_tap", gen_ui_digital_tap, -3.5, 1.0, 8.0),
    ("ui_smooth_touch", gen_ui_smooth_touch, -3.5, 2.0, 10.0),
    ("ui_minimal_click", gen_ui_minimal_click, -3.0, 0.8, 7.0),
    ("ui_crystal_touch", gen_ui_crystal_touch, -3.5, 1.0, 12.0),
    ("ui_soft_switch", gen_ui_soft_switch, -3.5, 1.2, 9.0),
    ("ui_futuristic_tap", gen_ui_futuristic_tap, -3.5, 1.2, 10.0),
    # Navigation Sounds (5)
    ("nav_soft_transition", gen_nav_soft_transition, -4.0, 4.0, 22.0),
    ("nav_airy_switch", gen_nav_airy_switch, -4.0, 3.0, 18.0),
    ("nav_gentle_slide", gen_nav_gentle_slide, -4.5, 6.0, 24.0),
    ("nav_digital_transition", gen_nav_digital_transition, -3.5, 2.5, 16.0),
    ("nav_minimal_navigation", gen_nav_minimal_navigation, -4.0, 2.0, 14.0),
    # Confirmation Sounds (5)
    ("conf_soft_success", gen_conf_soft_success, -2.5, 3.0, 24.0),
    ("conf_gentle_chime", gen_conf_gentle_chime, -2.5, 3.0, 30.0),
    ("conf_crystal_confirmation", gen_conf_crystal_confirmation, -2.5, 2.0, 28.0),
    ("conf_smooth_completion", gen_conf_smooth_completion, -2.5, 3.0, 26.0),
    ("conf_subtle_notification", gen_conf_subtle_notification, -3.0, 3.0, 24.0),
    # Error Sounds (3)
    ("err_soft_error", gen_err_soft_error, -3.0, 2.5, 18.0),
    ("err_digital_warning", gen_err_digital_warning, -3.0, 2.0, 18.0),
    ("err_gentle_rejection", gen_err_gentle_rejection, -3.0, 3.0, 20.0),
    # Alarm Sounds (10)
    ("alarm_classic_digital", gen_alarm_classic_digital, -1.2, 4.0, 40.0),
    ("alarm_gentle_morning", gen_alarm_gentle_morning, -1.2, 12.0, 90.0),
    ("alarm_soft_piano", gen_alarm_soft_piano, -1.2, 10.0, 100.0),
    ("alarm_bell", gen_alarm_bell, -1.2, 4.0, 90.0),
    ("alarm_nature", gen_alarm_nature, -1.2, 18.0, 110.0),
    ("alarm_water", gen_alarm_water, -1.2, 20.0, 100.0),
    ("alarm_ambient", gen_alarm_ambient, -1.4, 24.0, 120.0),
    ("alarm_minimal_electronic", gen_alarm_minimal_electronic, -1.2, 4.0, 65.0),
    ("alarm_gradual_wakeup", gen_alarm_gradual_wakeup, -1.2, 30.0, 120.0),
    ("alarm_modern_digital", gen_alarm_modern_digital, -1.2, 5.0, 75.0),
]


def main():
    total_bytes = 0
    for name, fn, peak_db, fi, fo in SOUNDS:
        samples = fn()
        path, dur, sz = write_wav(name, samples, peak_db=peak_db, fade_in_ms=fi, fade_out_ms=fo)
        total_bytes += sz
        print(f"{name:28s}  {dur:5.2f}s  {sz // 1024:4d} KB  -> {path}")
    print(f"Generated {len(SOUNDS)} WAV files, total size {total_bytes / (1024 * 1024):.2f} MB")


if __name__ == "__main__":
    main()
