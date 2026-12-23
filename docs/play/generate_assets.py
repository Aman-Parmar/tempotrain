#!/usr/bin/env python3
"""Regenerate Play assets from Roborazzi screenshots (docs/screenshots/).

Run after CI refreshes docs/screenshots/:  python3 docs/play/generate_assets.py
Specs: phone 1080x1920 RGB, wear 1:1 RGB, icon 512 RGBA, feature 1024x500 RGB.
"""
from PIL import Image, ImageDraw, ImageFont
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PLAY = ROOT / "docs/play"
SHOTS = ROOT / "docs/screenshots"
CHARCOAL = (16, 18, 16)      # #101210 green-tinted carbon
VOLT = (200, 255, 0)
WHITE = (242, 240, 230)  # #F2F0E6 chalk
FONT = str(ROOT / "app/src/main/res/font/barlow_condensed_bold.ttf")  # bundled OFL Barlow Condensed

PHONE = [
    ("phone-01-today.png", "01-today-next-workout.png"),
    ("phone-05-interval-player.png", "02-interval-player.png"),
    ("phone-02-session.png", "03-session-rest-and-sets.png"),
    ("phone-03-routine.png", "04-routine-overload-target.png"),
    ("phone-06-progress.png", "05-progress-calendar.png"),
    ("phone-12-watch-on-phone.png", "06-watch-set-logging.png"),
    ("phone-07-tools.png", "07-tools-plate-1rm.png"),
    ("phone-13-pr-streak.png", "08-pr-streak.png"),
]
WEAR = [
    ("watch-01-home.png", "01-watch-home.png"),
    ("watch-02-workout.png", "02-watch-set-logging.png"),
    ("watch-03-rest.png", "03-watch-rest.png"),
    ("watch-04-interval.png", "04-watch-interval.png"),
    ("watch-05-tile.png", "05-watch-tile.png"),
]
HEADLINES = {
    "01-today-next-workout.png": "Start on your wrist.",
    "02-interval-player.png": "Work. Rest. Repeat.",
    "03-session-rest-and-sets.png": "Next target, already calculated.",
}


def font(size):
    return ImageFont.truetype(FONT, size)


def icon():
    im = Image.new("RGBA", (512, 512), CHARCOAL + (255,))
    d = ImageDraw.Draw(im)
    d.rectangle([48, 232, 464, 280], fill=WHITE)          # bar
    d.rectangle([76, 114, 138, 398], fill=VOLT)          # outer plates
    d.rectangle([374, 114, 436, 398], fill=VOLT)
    d.rectangle([156, 161, 204, 351], fill=WHITE)        # inner plates
    d.rectangle([308, 161, 356, 351], fill=WHITE)
    im.save(PLAY / "icon-512.png")


def phone_set():
    out = PLAY / "screenshots/phone"
    out.mkdir(parents=True, exist_ok=True)
    for old in out.glob("*.png"):
        old.unlink()
    for src, dst in PHONE:
        im = Image.open(SHOTS / src).convert("RGB")
        assert im.size == (1080, 1920), (src, im.size)
        im.save(out / dst)


def wear_set():
    out = PLAY / "screenshots/wear"
    out.mkdir(parents=True, exist_ok=True)
    for old in out.glob("*.png"):
        old.unlink()
    for src, dst in WEAR:
        im = Image.open(SHOTS / src).convert("RGB")
        assert im.width == im.height and im.width >= 384, (src, im.size)
        im.save(out / dst)


def headline_variant():
    out = PLAY / "screenshots/headline-variant"
    out.mkdir(parents=True, exist_ok=True)
    for old in out.glob("*.png"):
        old.unlink()
    band = 288  # 15% of 1920
    for name, headline in HEADLINES.items():
        shot = Image.open(PLAY / "screenshots/phone" / name).convert("RGB")
        canvas = Image.new("RGB", (1080, 1920), CHARCOAL)
        scaled = shot.resize((918, 1632), Image.LANCZOS)
        canvas.paste(scaled, ((1080 - 918) // 2, band))
        d = ImageDraw.Draw(canvas)
        size = 96
        while d.textlength(headline, font=font(size)) > 980 and size > 40:
            size -= 4
        d.text((54, band // 2), headline, font=font(size), fill=VOLT,
               anchor="lm")
        canvas.save(out / name)


def feature_graphic():
    im = Image.new("RGB", (1024, 500), CHARCOAL)
    d = ImageDraw.Draw(im)
    # interval UI crop, right side
    shot = Image.open(PLAY / "screenshots/phone/02-interval-player.png")
    d.rectangle([652, 0, 1024, 500], fill=(0, 229, 255))
    crop = shot.crop((30, 360, 1050, 1420)).resize((372, 387), Image.LANCZOS)
    im.paste(crop, (652, 56))
    d.rectangle([640, 0, 652, 500], fill=VOLT)
    lines = [("Your watch", WHITE), ("runs the", WHITE), ("workout.", VOLT)]
    y = 92
    for text, color in lines:
        d.text((56, y), text.upper(), font=font(92), fill=color)
        y += 92
    im.save(PLAY / "feature-graphic-1024x500.png")


if __name__ == "__main__":
    icon()
    phone_set()
    wear_set()
    headline_variant()
    feature_graphic()
    print("assets regenerated")
