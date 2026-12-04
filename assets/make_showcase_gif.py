"""Generate assets/fraud-detector-showcase.gif: a scroll-stopping LinkedIn GIF for this project.

Run:  uv run --no-project --with pillow python assets/make_showcase_gif.py
Square, ~16s loop, neon style in farhankhan.tech colors. Rules and thresholds match
FraudRules.defaults(); the moving transactions are illustrative, not measured output.
"""
import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageFilter, ImageChops

W = H = 1080
BG, CENTER_BG, SURF = (8, 12, 24), (22, 30, 58), (14, 22, 40)
TEXT, MUTED, GREY = (240, 245, 252), (125, 138, 164), (90, 102, 128)
SKY, EM, AMBER, RED, ORANGE = (56, 189, 248), (52, 211, 153), (251, 191, 36), (248, 80, 96), (251, 146, 60)
FONTS = "C:/Windows/Fonts/"
OUT = Path(__file__).with_name("fraud-detector-showcase.gif")

_fc = {}


def font(size, kind="bold"):
    key = (int(size), kind)
    if key not in _fc:
        name = {"bold": "segoeuib.ttf", "black": "seguibl.ttf", "sans": "segoeui.ttf", "mono": "consolab.ttf"}[kind]
        _fc[key] = ImageFont.truetype(FONTS + name, max(int(size), 4))
    return _fc[key]


def ease_back(t):
    t = min(max(t, 0), 1)
    return 1 + 2.70158 * (t - 1) ** 3 + 1.70158 * (t - 1) ** 2


def ease_out(t):
    t = min(max(t, 0), 1)
    return 1 - (1 - t) ** 3


def k(c, f):
    return tuple(min(255, int(v * f)) for v in c)


def lerp(a, b, t):
    return a + (b - a) * t


# ---------- background ----------
mask = Image.radial_gradient("L").resize((W, H))
BASE = Image.composite(Image.new("RGB", (W, H), BG), Image.new("RGB", (W, H), CENTER_BG), mask)
_d = ImageDraw.Draw(BASE)
for x in range(27, W, 54):
    for y in range(27, H, 54):
        _d.ellipse((x - 1.5, y - 1.5, x + 1.5, y + 1.5), fill=(30, 42, 70))


class Frame:
    def __init__(self):
        self.glow = Image.new("RGB", (W, H))
        self.under = Image.new("RGBA", (W, H), (0, 0, 0, 0))  # translucent shapes (blended)
        self.fg = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        self.g, self.u, self.d = ImageDraw.Draw(self.glow), ImageDraw.Draw(self.under), ImageDraw.Draw(self.fg)

    def text(self, cx, y, s, size, color, kind="bold", scale=1.0, glow=0.0, left=False):
        if scale <= 0.02:
            return
        f = font(size * scale, kind)
        w = self.d.textlength(s, font=f)
        x = cx if left else cx - w / 2
        yy = y + size * (1 - scale) / 2
        if glow:
            self.g.text((x, yy), s, font=f, fill=k(color, glow))
        self.d.text((x, yy), s, font=f, fill=color + (255,))
        return w

    def box(self, c, w, h, color, title, sub=None, glow=1.0, scale=1.0, tsize=30):
        if scale <= 0.02:
            return
        w, h = w * scale, h * scale
        x, y = c
        self.g.rounded_rectangle((x - w / 2 - 14, y - h / 2 - 14, x + w / 2 + 14, y + h / 2 + 14), radius=26, fill=k(color, 0.8 * glow))
        self.d.rounded_rectangle((x - w / 2, y - h / 2, x + w / 2, y + h / 2), radius=18, fill=SURF + (255,), outline=color + (255,), width=4)
        ty = y - (tsize * 1.15 if sub else tsize * 0.62) * scale
        self.text(x, ty, title, tsize, TEXT, scale=scale)
        if sub:
            self.text(x, y + 12 * scale, sub, 20, color, kind="mono", scale=scale)

    def line(self, pts, color, width=4, glow=0.6, dash=False):
        if dash:
            for (a, b) in zip(pts, pts[1:]):
                n = int(math.dist(a, b) / 18)
                for i in range(0, n, 2):
                    p = (lerp(a[0], b[0], i / n), lerp(a[1], b[1], i / n))
                    q = (lerp(a[0], b[0], (i + 1) / n), lerp(a[1], b[1], (i + 1) / n))
                    self.d.line((p, q), fill=color + (255,), width=width)
            return
        self.g.line(pts, fill=k(color, glow), width=width + 10)
        self.d.line(pts, fill=color + (230,), width=width)

    def chip(self, c, label, color, size=22, glow=0.9):
        f = font(size, "mono")
        w = self.d.textlength(label, font=f) + 24
        h = size + 18
        x, y = c
        self.g.rounded_rectangle((x - w / 2 - 6, y - h / 2 - 6, x + w / 2 + 6, y + h / 2 + 6), radius=h, fill=k(color, glow))
        self.d.rounded_rectangle((x - w / 2, y - h / 2, x + w / 2, y + h / 2), radius=h / 2, fill=SURF + (255,), outline=color + (255,), width=3)
        self.d.text((x - w / 2 + 12, y - size / 2 - 3), label, font=f, fill=color + (255,))

    def ring(self, c, r, color, alpha):
        x, y = c
        self.u.ellipse((x - r, y - r, x + r, y + r), outline=color + (int(255 * max(alpha, 0)),), width=5)

    def dot(self, c, r, color, glow=1.0):
        x, y = c
        self.g.ellipse((x - r * 2.2, y - r * 2.2, x + r * 2.2, y + r * 2.2), fill=k(color, glow))
        self.d.ellipse((x - r, y - r, x + r, y + r), fill=color + (255,))

    def footer(self):
        self.d.text((50, H - 62), "Java 21  ·  Apache Kafka  ·  Kafka Streams", font=font(24, "sans"), fill=MUTED + (255,))
        s, f = "farhankhan.tech", font(28)
        self.d.text((W - 50 - self.d.textlength(s, font=f), H - 66), s, font=f, fill=SKY + (255,))

    def _shape(self, kind, xy, color, glow, **kw):
        getattr(self.g, kind)(xy, fill=k(color, glow), **kw)
        getattr(self.d, kind)(xy, fill=color + (255,), **kw)

    def burj_khalifa(self, x, base, h, color, glow=0.6):
        """Dubai landmark: stepped tapering tower with a long spire."""
        tiers = [0.30, 0.24, 0.19, 0.145, 0.10, 0.065]  # widths as a fraction of h
        th = h * 0.11
        y = base
        for i, w in enumerate(tiers):
            off = (-1) ** i * h * 0.012  # asymmetric setbacks
            self._shape("rectangle", (x - w * h / 2 + off, y - th, x + w * h / 2 + off, y), color, glow)
            y -= th
        self._shape("line", ((x, y), (x, base - h)), color, glow, width=max(2, int(h * 0.025)))

    def statue_of_liberty(self, x, base, h, color, glow=0.6, torch=AMBER):
        """New York landmark: pedestal, robed figure, crown and raised torch."""
        # pedestal
        self._shape("rectangle", (x - 0.20 * h, base - 0.10 * h, x + 0.20 * h, base), color, glow)
        self._shape("polygon", [(x - 0.15 * h, base - 0.10 * h), (x + 0.15 * h, base - 0.10 * h),
                                (x + 0.11 * h, base - 0.34 * h), (x - 0.11 * h, base - 0.34 * h)], color, glow)
        # robe
        self._shape("polygon", [(x - 0.09 * h, base - 0.34 * h), (x + 0.09 * h, base - 0.34 * h),
                                (x + 0.055 * h, base - 0.66 * h), (x - 0.055 * h, base - 0.66 * h)], color, glow)
        # head + crown spikes
        hx, hy, r = x, base - 0.71 * h, 0.045 * h
        self._shape("ellipse", (hx - r, hy - r, hx + r, hy + r), color, glow)
        for a in (-60, -30, 0, 30, 60):
            rad = math.radians(a - 90)
            self._shape("line", ((hx + r * math.cos(rad), hy + r * math.sin(rad)),
                                 (hx + 2.3 * r * math.cos(rad), hy + 2.3 * r * math.sin(rad))), color, glow, width=max(2, int(h * 0.018)))
        # raised arm + torch
        self._shape("line", ((x + 0.04 * h, base - 0.64 * h), (x + 0.11 * h, base - 0.90 * h)), color, glow, width=max(3, int(h * 0.04)))
        fx, fy = x + 0.115 * h, base - 0.95 * h
        self._shape("ellipse", (fx - 0.035 * h, fy - 0.055 * h, fx + 0.035 * h, fy + 0.02 * h), torch, 1.0)
        # tablet
        self._shape("rectangle", (x - 0.10 * h, base - 0.56 * h, x - 0.05 * h, base - 0.46 * h), color, glow)

    def render(self, flash=0.0, shake=(0, 0), blur=18):
        self.footer()
        out = ImageChops.add(BASE, self.glow.filter(ImageFilter.GaussianBlur(blur))).convert("RGBA")
        out.alpha_composite(self.under)
        out.alpha_composite(self.fg)
        out = out.convert("RGB")
        if shake != (0, 0):
            out = ImageChops.offset(out, *shake)
        if flash:
            out = Image.blend(out, Image.new("RGB", (W, H), (230, 240, 255)), flash)
        return out


frames, durs = [], []


def add(img, ms):
    frames.append(img)
    durs.append(ms)


# ================= 1. HOOK (frame 0 is the full hook = thumbnail) =================
MUMBAI, LONDON = (790, 700), (300, 530)  # Dubai (east) -> New York (west)


def hook(fr, alert=1.0, plane=1.0):
    fr.text(540, 70, "Swiped in Dubai.", 66, TEXT)
    fr.text(540, 160, "Same card. New York.", 66, TEXT)
    fr.text(540, 260, "4 minutes later.", 88, RED, kind="black", glow=0.7 * alert)
    # flight arc
    pts = []
    for i in range(41):
        t = i / 40
        pts.append((lerp(MUMBAI[0], LONDON[0], t), lerp(MUMBAI[1], LONDON[1], t) - 170 * math.sin(math.pi * t)))
    fr.line(pts, GREY, width=3, dash=True)
    n = max(1, int(40 * plane))
    fr.line(pts[: n + 1], RED, width=4, glow=0.7)
    fr.burj_khalifa(MUMBAI[0] + 95, MUMBAI[1] + 10, 150, AMBER)
    fr.statue_of_liberty(LONDON[0] - 100, LONDON[1] + 10, 150, RED, glow=0.6 * alert)
    fr.dot(MUMBAI, 12, AMBER)
    fr.dot(LONDON, 12, RED, glow=alert)
    fr.text(MUMBAI[0], MUMBAI[1] + 26, "Dubai  10:02", 28, TEXT, kind="sans")
    fr.text(LONDON[0], LONDON[1] + 26, "New York  10:06", 28, RED)
    fr.text(540, 860, "Fraud or not?", 40, MUTED, kind="sans")


SHAKE = [(0, 0), (-12, 0), (12, 5), (-9, -5), (7, 3), (-4, 0), (2, 0), (0, 0)]
for i, sh in enumerate(SHAKE):
    fr = Frame()
    hook(fr, alert=1.0 + (0.5 if 0 < i < 6 else 0))
    if 0 < i < 7:
        fr.ring(LONDON, 20 + i * 22, RED, 1 - i / 7)
    add(fr.render(shake=sh), 900 if i == 0 else (800 if i == len(SHAKE) - 1 else 50))

for f_ in (0.85, 0.45):
    fr = Frame()
    fr.text(540, 330, "FLAGGED.", 150, RED, kind="black", glow=1.0)
    add(fr.render(flash=f_), 50)

# ================= 2. CLAIM =================
BADGES = [("Java 21", ORANGE), ("Apache Kafka 4", TEXT), ("Kafka Streams", SKY), ("Exactly-once", EM)]
for i in range(14):
    fr = Frame()
    fr.text(540, 230, "FLAGGED", 150, RED, kind="black", glow=0.9, scale=ease_back(min(1, 0.6 + i / 6)))
    fr.text(540, 430, "in milliseconds.", 72, TEXT, kind="black", scale=ease_back(min(1, i / 5)))
    if i >= 3:
        fr.text(540, 540, "A real-time fraud detector I built", 36, MUTED, kind="sans", scale=ease_back(min(1, (i - 3) / 4)))
    xs = [215, 445, 660, 865]
    for j, ((lbl, col), x) in enumerate(zip(BADGES, xs)):
        s = ease_back(min(1, max(0, (i - 5 - j) / 3)))
        if s > 0.02:
            f = font(26 * s)
            w = fr.d.textlength(lbl, font=f) + 34
            fr.g.rounded_rectangle((x - w / 2, 650, x + w / 2, 700), radius=25, fill=k(col, 0.5))
            fr.d.rounded_rectangle((x - w / 2, 650, x + w / 2, 700), radius=25, fill=SURF + (255,), outline=col + (255,), width=3)
            fr.d.text((x - w / 2 + 17, 657), lbl, font=f, fill=col + (255,))
    add(fr.render(), 60 if i < 13 else 900)

# ================= 3. PIPELINE =================
P, S, A, F = (165, 560), (540, 560), (900, 730), (900, 390)
STORE = (540, 760)
ROUTE_A, ROUTE_F = [P, S, (720, 560), (720, 730), A], [P, S, (720, 560), (720, 390), F]


def along(path, u):
    segs = list(zip(path, path[1:]))
    lens = [math.dist(a, b) for a, b in segs]
    d = u * sum(lens)
    for (a, b), L in zip(segs, lens):
        if d <= L:
            t = d / L if L else 0
            return (lerp(a[0], b[0], t), lerp(a[1], b[1], t)), False
        d -= L
    return path[-1], True


# (start frame, fraud?, label)
TXNS = [(0, False, "₹1,240"), (5, False, "₹860"), (10, True, "₹2,40,000"), (14, False, "₹3,100"),
        (19, False, "₹499"), (23, True, "6 in 1m"), (28, False, "₹12,000"), (32, True, "New York"),
        (37, False, "₹2,150"), (41, False, "₹7,800")]
SPEED = 1 / 16
PROCESSED = math.dist(P, S) / sum(math.dist(a, b) for a, b in zip(ROUTE_A, ROUTE_A[1:]))


def pipeline(fr, frame_i, alerts, ok):
    fr.text(540, 60, "Every swipe, scored live.", 64, TEXT, kind="black")
    fr.text(540, 150, "Kafka topics in, decisions out", 32, MUTED, kind="sans")
    fr.line([P, S], GREY, width=5, glow=0.3)
    fr.line([S, (720, 560), (720, 730), A], EM, width=4, glow=0.35)
    fr.line([(720, 560), (720, 390), F], RED, width=4, glow=0.35)
    fr.text(345, 512, "transactions", 20, MUTED, kind="mono")
    fr.text(625, 455, "fraud-alerts", 20, RED, kind="mono")
    fr.text(640, 640, "approved", 20, EM, kind="mono")
    # state store
    x, y = STORE
    fr.line([(x, 620), (x, y - 40)], GREY, width=3, glow=0.2)
    fr.d.ellipse((x - 70, y - 50, x + 70, y - 22), fill=SURF + (255,), outline=AMBER + (255,), width=3)
    fr.d.rectangle((x - 70, y - 36, x + 70, y + 30), fill=SURF + (255,))
    fr.d.line((x - 70, y - 36, x - 70, y + 30), fill=AMBER + (255,), width=3)
    fr.d.line((x + 70, y - 36, x + 70, y + 30), fill=AMBER + (255,), width=3)
    fr.d.arc((x - 70, y + 16, x + 70, y + 44), 0, 180, fill=AMBER + (255,), width=3)
    fr.d.ellipse((x - 70, y - 50, x + 70, y - 22), outline=AMBER + (255,), width=3)
    fr.text(x, y - 12, "RocksDB", 22, AMBER)
    fr.text(x, y + 56, "card history", 20, MUTED, kind="sans")

    for start, fraud, label in TXNS:
        u = (frame_i - start) * SPEED
        if u < 0:
            continue
        pos, done = along(ROUTE_F if fraud else ROUTE_A, u)
        if done:
            continue
        col = (RED if fraud else EM) if u > PROCESSED else SKY
        fr.chip(pos, label, col, size=20)
    fr.box(P, 190, 110, SKY, "Producer", "payments")
    pulse = 1.0 + 0.25 * math.sin(frame_i / 2)
    fr.box(S, 220, 120, SKY, "Streams", "3 fraud rules", glow=pulse)
    fr.box(F, 190, 96, RED, "Alerts", f"flagged {alerts}", glow=1.0)
    fr.box(A, 190, 96, EM, "Approved", f"ok {ok}", glow=0.8)


alerts = ok = 0
counted = set()
for i in range(58):
    for idx, (start, fraud, _) in enumerate(TXNS):
        if idx not in counted and along(ROUTE_F if fraud else ROUTE_A, (i - start) * SPEED)[1]:
            counted.add(idx)
            alerts, ok = alerts + fraud, ok + (not fraud)
    fr = Frame()
    pipeline(fr, i, alerts, ok)
    add(fr.render(), 55)
durs[-1] = 700

# ================= 4. THE THREE RULES =================


def inr(n):
    """Indian digit grouping: 240000 -> ₹2,40,000."""
    s = str(n)
    if len(s) <= 3:
        return "₹" + s
    head, groups = s[:-3], []
    while len(head) > 2:
        groups.insert(0, head[-2:])
        head = head[:-2]
    if head:
        groups.insert(0, head)
    return "₹" + ",".join(groups) + "," + s[-3:]


def rule_header(fr, i, name, color, cond):
    fr.text(540, 60, name, 96, color, kind="black", glow=0.9, scale=ease_back(min(1, i / 4)))
    if i >= 2:
        fr.text(540, 185, cond, 40, TEXT, kind="sans", scale=ease_back(min(1, (i - 2) / 4)))


# HIGH_AMOUNT: amount counts up past the limit
for i in range(18):
    fr = Frame()
    rule_header(fr, i, "HIGH_AMOUNT", RED, "one payment over ₹1,00,000")
    t = ease_out(min(1, i / 11))
    amt = int(lerp(4500, 240000, t))
    s = inr(amt)
    over = amt > 100000
    fr.text(540, 400, s, 130, RED if over else TEXT, kind="black", glow=0.9 if over else 0.2)
    # bar with threshold marker
    x0, x1, y = 170, 910, 640
    fr.d.rounded_rectangle((x0, y, x1, y + 26), radius=13, fill=SURF + (255,), outline=GREY + (255,), width=2)
    frac = min(1, amt / 250000)
    fr.g.rounded_rectangle((x0, y, x0 + (x1 - x0) * frac, y + 26), radius=13, fill=k(RED if over else SKY, 0.8))
    fr.d.rounded_rectangle((x0, y, x0 + (x1 - x0) * frac, y + 26), radius=13, fill=(RED if over else SKY) + (255,))
    tx = x0 + (x1 - x0) * 0.4
    fr.d.line((tx, y - 20, tx, y + 46), fill=AMBER + (255,), width=4)
    fr.text(tx, y + 56, "limit ₹1,00,000", 24, AMBER, kind="mono")
    if over:
        fr.chip((540, 800), "→ fraud-alerts", RED, size=26)
    add(fr.render(), 60 if i < 17 else 600)

# VELOCITY: swipes drop onto a 1-minute timeline; the 6th trips it
for i in range(20):
    fr = Frame()
    rule_header(fr, i, "VELOCITY", ORANGE, "more than 5 payments in 1 minute")
    x0, x1, y = 140, 940, 560
    fr.line([(x0, y), (x1, y)], GREY, width=4, glow=0.2)
    fr.text(x0, y + 30, "0s", 24, MUTED, kind="mono")
    fr.text(x1, y + 30, "60s", 24, MUTED, kind="mono")
    n = min(6, max(0, (i - 3) // 2 + 1))
    for j in range(n):
        x = x0 + 70 + j * 125
        bad = j == 5
        col = RED if bad else ORANGE
        fr.dot((x, y), 16, col, glow=1.2 if bad else 0.6)
        fr.text(x, y - 70, f"#{j + 1}", 28, col)
    if n == 6:
        fr.ring((x0 + 70 + 5 * 125, y), 30 + (i % 5) * 18, RED, 1 - (i % 5) / 5)
        fr.text(540, 680, "6 swipes · same card · 48 seconds", 34, RED, glow=0.6)
        fr.chip((540, 800), "→ fraud-alerts", RED, size=26)
    add(fr.render(), 60 if i < 19 else 600)

# IMPOSSIBLE_TRAVEL: callback to the hook
for i in range(18):
    fr = Frame()
    rule_header(fr, i, "IMPOSSIBLE_TRAVEL", AMBER, "two cities within 10 minutes")
    m, l = (820, 620), (260, 450)
    pts = [(lerp(m[0], l[0], j / 40), lerp(m[1], l[1], j / 40) - 150 * math.sin(math.pi * j / 40)) for j in range(41)]
    n = int(40 * ease_out(min(1, i / 10)))
    fr.line(pts, GREY, width=3, dash=True)
    fr.line(pts[: n + 1], AMBER, width=4, glow=0.7)
    fr.burj_khalifa(m[0] + 95, m[1] + 10, 150, EM)
    fr.statue_of_liberty(l[0] - 100, l[1] + 10, 150, RED if n >= 40 else GREY, glow=0.6 if n >= 40 else 0.2)
    fr.dot(m, 13, EM)
    fr.dot(pts[n], 10, AMBER)
    fr.text(m[0], m[1] + 28, "Dubai 10:02", 28, TEXT, kind="sans")
    if n >= 40:
        fr.dot(l, 13, RED, glow=1.2)
        fr.ring(l, 24 + (i % 4) * 20, RED, 1 - (i % 4) / 4)
        fr.text(l[0], l[1] + 28, "New York 10:06", 28, RED)
        fr.chip((540, 800), "→ fraud-alerts", RED, size=26)
    add(fr.render(), 60 if i < 17 else 700)

# ================= 5. BUILT LIKE PRODUCTION =================
TECH = [
    ("Keyed by cardId", SKY), ("RocksDB state store", AMBER), ("Changelog topics", SKY),
    ("Exactly-once v2", EM), ("split() routing", ORANGE), ("Idempotent producer", SKY),
    ("TopologyTestDriver tests", EM), ("Docker · KRaft · Kafka UI", MUTED),
]
for i in range(22):
    fr = Frame()
    fr.text(540, 70, "Built like production.", 72, TEXT, kind="black", scale=ease_back(min(1, i / 4)))
    for j, (lbl, col) in enumerate(TECH):
        s = ease_back(min(1, max(0, (i - 3 - j * 1.3) / 3)))
        if s <= 0.02:
            continue
        cx = 300 if j % 2 == 0 else 780
        cy = 260 + (j // 2) * 140
        f = font(30 * s)
        w = 440 * s
        fr.g.rounded_rectangle((cx - w / 2, cy - 45 * s, cx + w / 2, cy + 45 * s), radius=22, fill=k(col, 0.45))
        fr.d.rounded_rectangle((cx - w / 2, cy - 45 * s, cx + w / 2, cy + 45 * s), radius=22, fill=SURF + (255,), outline=col + (255,), width=3)
        tw = fr.d.textlength(lbl, font=f)
        fr.d.text((cx - tw / 2, cy - 20 * s), lbl, font=f, fill=(TEXT if col == MUTED else col) + (255,))
    add(fr.render(), 60 if i < 21 else 1200)

for f_ in (0.8, 0.4):
    add(Frame().render(flash=f_), 50)


# ================= 6. END CARD =================
def end_card(p):
    fr = Frame()
    fr.text(540, 150, "Real-Time", 84, TEXT, kind="black")
    fr.text(540, 250, "Fraud Detector", 84, RED, kind="black", glow=0.5 + 0.3 * p)
    fr.text(540, 375, "Java 21  ·  Apache Kafka 4  ·  Kafka Streams", 32, MUTED, kind="sans")
    f = font(28, "mono")
    s = "github.com/farhanKhanmazk/kafka-fraud-detector"
    w = fr.d.textlength(s, font=f) + 44
    fr.g.rounded_rectangle((540 - w / 2, 470, 540 + w / 2, 530), radius=30, fill=k(EM, 0.4 + 0.3 * p))
    fr.d.rounded_rectangle((540 - w / 2, 470, 540 + w / 2, 530), radius=30, fill=SURF + (255,), outline=EM + (255,), width=3)
    fr.d.text((540 - w / 2 + 22, 482), s, font=f, fill=TEXT + (255,))
    fr.text(540, 610, "farhankhan.tech", 104, SKY, kind="black", glow=0.6 + 0.4 * p)
    fr.text(540, 770, "Farhan Khan  ·  Senior Software Engineer", 32, TEXT, kind="sans")
    fr.text(540, 815, "Backend  ·  Streaming  ·  Integration  ·  AI", 28, MUTED, kind="sans")
    return fr.render()


for i in range(8):
    add(end_card(0.5 + 0.5 * math.sin(i / 8 * 2 * math.pi)), 90)
durs[-1] = 2600

# ---------- save ----------
SIZE = 900
frames = [f_.resize((SIZE, SIZE), Image.LANCZOS) for f_ in frames]
W = H = SIZE
keys = [0, 9, 20, 50, 85, 105, 130, len(frames) - 1]
keys = [x for x in keys if x < len(frames)]
sample = Image.new("RGB", (W, H * (len(keys) + 1)))
for i, idx in enumerate(keys):
    sample.paste(frames[idx], (0, H * i))
for i, c in enumerate([RED, SKY, EM, AMBER, ORANGE, TEXT, MUTED, GREY, SURF]):
    sample.paste(c, (i * 100, H * len(keys), i * 100 + 100, H * (len(keys) + 1)))
palette = sample.quantize(colors=255, method=Image.Quantize.MEDIANCUT)
pframes = [f_.quantize(palette=palette, dither=Image.Dither.NONE) for f_ in frames]
pframes[0].save(OUT, save_all=True, append_images=pframes[1:], duration=durs, loop=0, optimize=True, disposal=1)
print(f"{OUT}  frames={len(frames)}  seconds={sum(durs) / 1000:.1f}  kb={OUT.stat().st_size // 1024}")
