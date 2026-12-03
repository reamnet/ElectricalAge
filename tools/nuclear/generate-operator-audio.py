#!/usr/bin/env python3
"""Synthesize original switch and alarm samples. Pass a path to ffmpeg with libvorbis."""
import math
from pathlib import Path
import random
import struct
import subprocess
import sys

RATE = 24000
OUTPUT = Path(__file__).resolve().parents[2] / "src/main/resources/assets/eln/sounds"


def signal(duration, sample):
    return b"".join(struct.pack("<h", round(32767 * max(-1, min(1, sample(i / RATE)))))
                    for i in range(round(RATE * duration)))


def click(time, noise):
    attack = min(1, time * 2500)
    spring = math.sin(math.tau * 850 * time) * math.exp(-time * 67)
    contacts = (noise.random() * 2 - 1) * math.exp(-time * 135)
    return attack * (.33 * spring + .52 * contacts)


def alarm(time):
    pulse = int(time * 3)
    offset = time - pulse / 3
    tone = 560 if pulse % 2 == 0 else 700
    window = max(0, min(1, offset / .024, (.255 - offset) / .035))
    return window * (.32 * math.sin(math.tau * tone * offset) + .07 * math.sin(math.tau * tone * 3 * offset))


def main(ffmpeg):
    noise = random.Random(412)
    for name, pcm in (("click", signal(.12, lambda t: click(t, noise))), ("alarm", signal(1.34, alarm))):
        subprocess.run([ffmpeg, "-loglevel", "error", "-y", "-f", "s16le", "-ar", str(RATE),
                        "-ac", "1", "-i", "pipe:0", "-c:a", "libvorbis", "-q:a", "4",
                        str(OUTPUT / f"nuclear_control_{name}.ogg")], input=pcm, check=True)


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "ffmpeg")
