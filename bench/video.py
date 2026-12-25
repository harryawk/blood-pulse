"""Render the comparison video from measured results.

usage: python bench/video.py RESULTS.json BLOOD.mp4 KOTLIN.mp4 BLOOD.apk KOTLIN.apk OUT.mp4 [--still SECONDS PNG]
"""
import json, os, subprocess, sys, tempfile
from concurrent.futures import ProcessPoolExecutor
from PIL import Image, ImageDraw, ImageFont

W, H, FPS = 1920, 1080, 30
BG, INK, MUTED, TRACK = (10, 11, 15), (248, 250, 252), (150, 160, 180), (27, 32, 45)
COLOR = {"blood": (244, 63, 94), "kotlin": (160, 120, 255)}
NAME = {"blood": "Blood", "kotlin": "Kotlin"}
FONTS = "C:/Windows/Fonts/"


def font(size, bold=True):
    return ImageFont.truetype(FONTS + ("segoeuib.ttf" if bold else "segoeui.ttf"), size)


def ease(x):
    return 1 - (1 - min(max(x, 0), 1)) ** 3


def text(d, xy, s, size, color=INK, bold=True, anchor="ls"):
    d.text(xy, s, font=font(size, bold), fill=color, anchor=anchor)


def bars(d, t, title, note, groups, unit, fmt, spread=()):
    """groups: [(label, {"blood": v, "kotlin": v})]. Lower is better, bars start at zero. spread: "min to max" text per bar."""
    text(d, (140, 170), title, 84)
    text(d, (140, 232), note, 34, MUTED, False)
    top = max(v for _, g in groups for v in g.values())
    y = 340 if len(groups) > 1 else 430
    for i, (label, g) in enumerate(groups):
        text(d, (140, y), label, 38, MUTED)
        for j, app in enumerate(("blood", "kotlin")):
            p = ease((t - 0.3 - 0.35 * i - 0.12 * j) / 1.1)
            by = y + 28 + j * 104
            text(d, (140, by + 58), NAME[app], 44, COLOR[app])
            full = 1060 * g[app] / top
            d.rounded_rectangle((340, by, 1400, by + 80), 16, fill=TRACK)
            if full * p > 32:
                d.rounded_rectangle((340, by, 340 + full * p, by + 80), 16, fill=COLOR[app])
            text(d, (1440, by + (44 if spread else 62)), fmt(g[app] * p) + unit, 54)
            if spread and p > 0.6:
                text(d, (1440, by + 80), spread[i][app], 28, MUTED, False)
        y += 330


def phones(d, img, clips, k):
    for app, x in (("blood", 960), ("kotlin", 1400)):
        frames = clips[app]
        img.paste(Image.open(frames[min(k, len(frames) - 1)]), (x, 130))
        d.rounded_rectangle((x - 3, 127, x + 371, 951), 14, outline=COLOR[app], width=4)
        text(d, (x + 184, 1015), NAME[app], 46, COLOR[app], anchor="ms")


def scenes(R):
    b, k = R["median"]["blood"], R["median"]["kotlin"]
    pair = lambda key: {"blood": b[key], "kotlin": k[key]}
    size = R["apk"]

    def intro(d, img, t, n):
        text(d, (140, 420), "Same app,", 104)
        text(d, (140, 540), "two languages", 104)
        text(d, (140, 630), "Pulse in Blood and in Kotlin,", 40, MUTED, False)
        text(d, (140, 684), "each tuned hard, on the same emulator", 40, MUTED, False)
        phones(d, img, R["clips"], n)

    def cpu(d, img, t, n):
        spread = [{a: f"runs: {R['min'][a][key]:.0f} to {R['max'][a][key]:.0f}%" for a in NAME} for key in ("breathe_cpu", "lab_cpu")]
        bars(d, t, "CPU use: tie, then Blood", "Share of one core while animating. Lower is better.",
             [("Breathe tab", pair("breathe_cpu")), ("Lab tab", pair("lab_cpu"))], "%", lambda v: f"{v:.0f}", spread)
        text(d, (140, 1020), "Both hold 60 fps. Runs overlap, so treat the Lab lead as small.", 34, MUTED, False)

    def ram(d, img, t, n):
        bars(d, t, "RAM use", "The app's share of memory (PSS). Lower is better.",
             [("Breathe tab", pair("breathe_pss")), ("Lab tab", pair("lab_pss"))], " MB", lambda v: f"{v:.1f}")

    def apk(d, img, t, n):
        bars(d, t, "APK size", "Signed release builds for phones. Lower is better.",
             [("Install file", {a: size[a] / 1e3 for a in size})], " KB", lambda v: f"{v:,.0f}")

    def verdict(d, img, t, n):
        text(d, (140, 190), "Kotlin wins two of three", 92)
        less = lambda g: f"{100 * (1 - min(g.values()) / max(g.values())):.0f}%"
        rows = [("RAM use", "kotlin", "Kotlin", f"{less(pair('lab_pss'))} to {less(pair('breathe_pss'))} less"),
                ("APK size", "kotlin", "Kotlin", f"{less(size)} smaller"),
                ("CPU use", "blood", "Blood", f"tie on Breathe, {less(pair('lab_cpu'))} less on Lab")]
        for i, (label, app, who, by) in enumerate(rows):
            if t < 0.5 + 0.5 * i:
                continue
            y = 380 + i * 150
            text(d, (140, y), label, 60)
            text(d, (620, y), who, 60, COLOR.get(app, INK))
            text(d, (900, y), by, 60, MUTED, False)
        notes = ["CPU and RAM: median of 5 runs on an x86_64 emulator. A real phone may differ.",
                 "Blood ships arm64 only, so its CPU and RAM come from an unofficial x86_64 test build. APK sizes are the real files."]
        for i, s in enumerate(notes):
            text(d, (140, 900 + 46 * i), s, 30, MUTED, False)

    return [(intro, 7), (cpu, 6), (ram, 5), (apk, 4.5), (verdict, 7.5)]


def frame(args):
    R, n, path = args
    t = n / FPS
    for draw, length in scenes(R):
        if t < length:
            break
        t -= length
    img = Image.new("RGB", (W, H), BG)
    draw(ImageDraw.Draw(img), img, t, int(t * FPS))
    fade = min(t / 0.3, (length - t) / 0.3, 1)
    if fade < 1:
        img = Image.blend(Image.new("RGB", (W, H), BG), img, max(fade, 0))
    img.save(path, compress_level=1)


def main():
    results, blood, kotlin, blood_apk, kotlin_apk, out = sys.argv[1:7]
    R = json.load(open(results))
    R["apk"] = {"blood": os.path.getsize(blood_apk), "kotlin": os.path.getsize(kotlin_apk)}
    with tempfile.TemporaryDirectory() as tmp:
        R["clips"] = {}
        for app, src in (("blood", blood), ("kotlin", kotlin)):
            os.mkdir(f"{tmp}/{app}")
            subprocess.run(["ffmpeg", "-v", "error", "-i", src, "-vf", f"fps={FPS},scale=368:818", f"{tmp}/{app}/%04d.png"], check=True)
            R["clips"][app] = sorted(f"{tmp}/{app}/{f}" for f in os.listdir(f"{tmp}/{app}"))
        if "--still" in sys.argv:
            i = sys.argv.index("--still")
            return frame((R, int(float(sys.argv[i + 1]) * FPS), sys.argv[i + 2]))
        total = int(sum(s for _, s in scenes(R)) * FPS)
        with ProcessPoolExecutor(4) as pool:
            list(pool.map(frame, [(R, n, f"{tmp}/f{n:05d}.png") for n in range(total)], chunksize=16))
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-framerate", str(FPS), "-i", f"{tmp}/f%05d.png", "-c:v", "libx264",
                        "-crf", "18", "-pix_fmt", "yuv420p", "-movflags", "+faststart", out], check=True)


if __name__ == "__main__":
    main()
