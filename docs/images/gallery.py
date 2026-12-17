# Usage, from the repository root: python docs/images/gallery.py . docs/images
"""Builds the README's screenshot gallery: two rows of four, rounded like a phone's screen, with a soft shadow and a
label under each, in a light and a dark version matched to GitHub's page colours."""
import sys
from PIL import Image, ImageDraw, ImageFilter, ImageFont

repo, out_dir = sys.argv[1], sys.argv[2]
shots_dir = f"{repo}/fastlane/metadata/android/en-US/images/phoneScreenshots"
font_path = f"{repo}/app/src/main/res/font/barlow_semibold.ttf"

SHOTS = [
    ("01-equaliser", "Graphic EQ"),
    ("02-parametric", "Parametric EQ"),
    ("03-shape-library", "350 shapes"),
    ("04-effects", "Effects"),
    ("05-presets", "Presets"),
    ("06-earbuds", "Headphone correction"),
    ("07-volume-drawer", "Volume and effects"),
    ("08-settings", "Settings"),
]
THEMES = {
    # GitHub's own page colours, so the image sits on the page with no visible edge.
    "light": dict(bg=(255, 255, 255), text=(31, 35, 40), shadow=(0, 0, 0, 70), rim=(208, 215, 222)),
    "dark": dict(bg=(13, 17, 23), text=(230, 237, 243), shadow=(0, 0, 0, 160), rim=(48, 54, 61)),
}

W = 440              # each screenshot's width in the gallery
H = round(W * 2245 / 1080)
RADIUS = 40
GAP_X, GAP_Y = 56, 40
LABEL_H = 72
PAD = 48
COLS, ROWS = 4, 2

font = ImageFont.truetype(font_path, 34)
canvas_w = PAD * 2 + COLS * W + (COLS - 1) * GAP_X
canvas_h = PAD * 2 + ROWS * (H + LABEL_H) + (ROWS - 1) * GAP_Y

mask = Image.new("L", (W, H), 0)
ImageDraw.Draw(mask).rounded_rectangle((0, 0, W - 1, H - 1), RADIUS, fill=255)

for theme, c in THEMES.items():
    canvas = Image.new("RGBA", (canvas_w, canvas_h), c["bg"] + (255,))
    shadow = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    sd = ImageDraw.Draw(shadow)
    positions = []
    for i, (name, _) in enumerate(SHOTS):
        x = PAD + (i % COLS) * (W + GAP_X)
        y = PAD + (i // COLS) * (H + LABEL_H + GAP_Y)
        positions.append((x, y))
        sd.rounded_rectangle((x, y + 14, x + W, y + H + 14), RADIUS, fill=c["shadow"])
    canvas = Image.alpha_composite(canvas, shadow.filter(ImageFilter.GaussianBlur(22)))
    draw = ImageDraw.Draw(canvas)
    for (name, label), (x, y) in zip(SHOTS, positions):
        shot = Image.open(f"{shots_dir}/{name}-0.45.0.png").convert("RGB").resize((W, H), Image.LANCZOS)
        canvas.paste(shot, (x, y), mask)
        # A hairline rim, so the dark screenshots keep their edge on the dark page.
        draw.rounded_rectangle((x, y, x + W - 1, y + H - 1), RADIUS, outline=c["rim"], width=2)
        tw = draw.textlength(label, font=font)
        draw.text((x + (W - tw) / 2, y + H + 22), label, font=font, fill=c["text"])
    canvas.convert("RGB").save(f"{out_dir}/screenshots-{theme}.jpg", quality=88, optimize=True, progressive=True)
    print(theme, canvas.size)
