import json, math, os, random
from PIL import Image

T = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/assets/aicorp/textures')
R = random.Random(11)
TAU = math.tau
GREEN, BLUE, AMBER, RED, CYAN = (52, 211, 113), (56, 152, 255), (251, 191, 36), (239, 68, 68), (34, 211, 238)
GOLD, COPPER, STEEL = (226, 184, 72), (200, 112, 58), (62, 66, 77)


def sh(c, k):
    return tuple(round(v + (255 - v) * k) if k > 0 else round(v * (1 + k)) for v in c[:3]) + (255,)


def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3)) + (255,)


def img():
    return Image.new('RGBA', (16, 16), (0, 0, 0, 0))


def px(im, x, y, c):
    if 0 <= x < 16 and 0 <= y < 16: im.putpixel((x, y), sh(c, 0))


def fill(im, x0, y0, x1, y1, c):
    for x in range(x0, x1 + 1):
        for y in range(y0, y1 + 1): px(im, x, y, c)


def bevel(im, x0, y0, x1, y1, c, inset=False, k=0.22):
    fill(im, x0, y0, x1, y1, c)
    hi, lo = (sh(c, -k * 1.6), sh(c, k)) if inset else (sh(c, k), sh(c, -k * 1.6))
    fill(im, x0, y0, x1, y0, hi); fill(im, x0, y0, x0, y1, hi)
    fill(im, x0, y1, x1, y1, lo); fill(im, x1, y0, x1, y1, lo)


def brushed(im, x0, y0, x1, y1, c, v=0.04):
    col = [R.uniform(-v, v) for _ in range(16)]
    for x in range(x0, x1 + 1):
        for y in range(y0, y1 + 1): px(im, x, y, sh(c, col[x] + R.uniform(-v, v) / 2))


def casing(c=STEEL, screws=True):
    im = img(); brushed(im, 0, 0, 15, 15, c)
    fill(im, 0, 0, 15, 0, sh(c, 0.3)); fill(im, 0, 0, 0, 15, sh(c, 0.3))
    fill(im, 0, 15, 15, 15, sh(c, -0.55)); fill(im, 15, 0, 15, 15, sh(c, -0.55))
    fill(im, 1, 1, 14, 1, sh(c, 0.12)); fill(im, 1, 14, 14, 14, sh(c, -0.25))
    if screws:
        for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)): px(im, x, y, sh(c, 0.45)); px(im, x + 1, y + 1, sh(c, -0.4))
    return im


def cov(f, x, y, n=3):
    return sum(f(x + (i + 0.5) / n, y + (j + 0.5) / n) for i in range(n) for j in range(n)) / n / n


def outline(im):
    src = im.copy()
    for x in range(16):
        for y in range(16):
            c = src.getpixel((x, y))
            if c[3] and any(not (0 <= x + dx < 16 and 0 <= y + dy < 16) or not src.getpixel((x + dx, y + dy))[3] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                im.putpixel((x, y), sh(c, -0.5))
    return im


def save(name, frames, time=2):
    path = f'{T}/{name}.png'
    if not isinstance(frames, list): frames = [frames]
    strip = Image.new('RGBA', (16, 16 * len(frames)))
    for i, f in enumerate(frames): strip.paste(f, (0, 16 * i))
    strip.save(path)
    if len(frames) > 1: json.dump({"animation": {"frametime": time}}, open(path + '.mcmeta', 'w'))
    elif os.path.exists(path + '.mcmeta'): os.remove(path + '.mcmeta')


def fan(im, cx, cy, r, blades, rot, blade, bg, rim, hub=None, curve=0.35, width=0.5):
    def on(x, y):
        dx, dy = x - cx, y - cy; d = math.hypot(dx, dy)
        return 1.2 < d < r and ((math.atan2(dy, dx) - rot - d * curve) % (TAU / blades)) < width * TAU / blades
    for x in range(16):
        for y in range(16):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if d > r + 1: continue
            if d > r:
                a = math.atan2(y + 0.5 - cy, x + 0.5 - cx)
                px(im, x, y, sh(rim, -0.35 * math.sin(a + math.pi / 4))); continue
            c = cov(on, x, y)
            px(im, x, y, mix(bg, sh(blade, 0.25 - d / r * 0.35), c))
    hub = hub or sh(blade, 0.4)
    for x in range(16):
        for y in range(16):
            if math.hypot(x + 0.5 - cx, y + 0.5 - cy) < 1.6: px(im, x, y, hub)


def machine_side():
    im = casing()
    for y in (4, 7, 10): fill(im, 3, y, 12, y, sh(STEEL, -0.6)); fill(im, 3, y + 1, 12, y + 1, sh(STEEL, 0.18))
    return im


def machine_top():
    im = casing(sh(STEEL, 0.08)); bevel(im, 3, 3, 12, 12, sh(STEEL, -0.1), True)
    for x in range(5, 12, 2):
        for y in range(5, 12, 2): px(im, x, y, sh(STEEL, -0.65))
    return im


def controller(on, f=0):
    im = casing(); bevel(im, 2, 2, 13, 10, (22, 24, 30), True, 0.5)
    if not on:
        fill(im, 3, 3, 12, 9, (10, 13, 20))
        for k in range(4): px(im, 9 + k, 3 + k, (24, 30, 42)); px(im, 10 + k, 3 + k, (18, 22, 32))
    else:
        for y in range(3, 10): fill(im, 3, y, 12, y, mix((10, 26, 44), (6, 14, 26), (y - 3) / 6))
        fill(im, 3, 3, 6, 3, CYAN); fill(im, 8, 3, 12, 3, (30, 70, 100))
        vals = [2.2 + 1.6 * math.sin((x + f) * 0.9) + R.uniform(-0.5, 0.5) for x in range(10)]
        for i, v in enumerate(vals):
            top = 9 - max(0, min(4, round(v)))
            fill(im, 3 + i, top + 1, 3 + i, 9, (18, 70, 50)); px(im, 3 + i, top, GREEN)
    led = GREEN if on else (127, 29, 29)
    px(im, 3, 12, sh(led, 0.3)); px(im, 4, 12, led); px(im, 3, 13, led); px(im, 4, 13, sh(led, -0.3))
    for x in (7, 9, 11): bevel(im, x, 12, x + 1, 13, sh(STEEL, 0.1), k=0.3)
    return im


def rack_front(f=0):
    base = (26, 28, 33); im = img(); fill(im, 0, 0, 15, 15, base)
    fill(im, 0, 0, 15, 0, (64, 68, 78)); fill(im, 0, 15, 15, 15, (12, 12, 15))
    for x in (1, 14):
        fill(im, x, 1, x, 14, (72, 76, 88))
        for y in range(2, 14, 3): px(im, x, y, (20, 20, 24))
    rng = random.Random(f * 31 + 5)
    for u in range(4):
        y = 2 + u * 3; face = (50, 54, 64)
        fill(im, 2, y, 13, y, sh(face, 0.2)); fill(im, 2, y + 1, 13, y + 1, face); fill(im, 2, y + 2, 13, y + 2, (16, 17, 20))
        for x in range(3, 9, 2): px(im, x, y + 1, (32, 34, 40)); px(im, x + 1, y + 1, sh(face, 0.12))
        px(im, 2, y + 1, (150, 155, 165))
        for x in (10, 11): px(im, x, y + 1, GREEN if rng.random() > 0.35 else (20, 60, 36))
        px(im, 12, y + 1, AMBER if rng.random() > 0.85 else BLUE)
        px(im, 13, y + 1, sh(face, -0.2))
    for x in range(3, 13, 2): px(im, x, 14, (40, 42, 50))
    return im


def cabinet_front(f=0):
    base = (40, 43, 52); im = casing(base, False); rng = random.Random(f * 17 + 3)
    for y in range(2, 14):
        for x in range(2, 12):
            if (x + y) % 2 == 0:
                led = (x in (8, 9, 10) and y % 3 == 0 and rng.random() > 0.3)
                px(im, x, y, (GREEN if x < 10 else BLUE) if led else (12, 13, 16))
            else: px(im, x, y, sh(base, 0.18 - (y - 2) * 0.025))
    fill(im, 12, 2, 12, 13, sh(base, -0.4))
    fill(im, 13, 5, 13, 10, (180, 185, 195)); fill(im, 14, 5, 14, 10, (90, 94, 104)); px(im, 13, 5, (220, 225, 232))
    fill(im, 4, 14, 9, 14, (28, 30, 36)); fill(im, 5, 14, 6, 14, CYAN)
    return im


def rack_side():
    base = (40, 43, 50); im = casing(base, False)
    for x in range(3, 13):
        for y in range(3, 13):
            if x % 2 and y % 2: px(im, x, y, (16, 17, 20))
    return im


def cooler_top(f):
    base = (122, 138, 154); im = casing(base)
    fan(im, 8, 8, 5.6, 5, f * TAU / 5 / 4, (165, 200, 225), (16, 22, 30), sh(base, -0.15), (210, 220, 230))
    return im


def cooler_side():
    base = (122, 138, 154); im = casing(base)
    for y in range(3, 12, 3):
        fill(im, 2, y, 13, y, sh(base, -0.5)); fill(im, 2, y + 1, 13, y + 1, sh(base, 0.3))
    fill(im, 3, 12, 7, 12, (18, 24, 32)); fill(im, 4, 12, 5, 12, CYAN)
    px(im, 12, 12, BLUE)
    return im


def tower_top(f):
    base = (100, 120, 132); im = casing(base)
    fan(im, 8, 8, 6.6, 6, f * TAU / 6 / 4, (150, 190, 205), (12, 20, 26), sh(base, -0.1), (200, 215, 225), 0.25, 0.45)
    for k in range(2, 14):
        if math.hypot(k + 0.5 - 8, 0) < 6.6: px(im, k, 7, sh(im.getpixel((k, 7)), -0.25))
    return im


def tower_side():
    base = (100, 120, 132); im = img()
    for x in range(16):
        c = sh(base, (0.18, 0.0, -0.22)[x % 3])
        for y in range(16): px(im, x, y, sh(c, R.uniform(-0.03, 0.03)))
    for y in range(3, 10, 2): fill(im, 1, y, 14, y, sh(base, -0.6))
    for y in (12, 13, 14):
        for x in range(16): px(im, x, y, sh((40, 110, 200), (0.15 if (x + y * 3) % 7 == 0 else 0) - (y - 12) * 0.12))
    fill(im, 0, 11, 15, 11, sh(base, 0.3)); fill(im, 0, 0, 15, 0, sh(base, 0.35)); fill(im, 0, 15, 15, 15, sh(base, -0.55))
    return im


def inlet_front():
    im = casing(); plate = (214, 162, 44); bevel(im, 3, 3, 12, 12, plate, k=0.3)
    for x in range(4, 12):
        for y in range(4, 12):
            c = cov(lambda a, b: math.hypot(a - 8, b - 8) < 3.6, x, y)
            if c: px(im, x, y, mix(plate, (22, 22, 26) if y > 5 else (10, 10, 12), c))
    for x in (6, 9): fill(im, x, 6, x, 8, (205, 208, 214)); px(im, x, 9, (110, 112, 120))
    fill(im, 7, 10, 8, 10, (200, 204, 210))
    for k in range(4, 12, 2): px(im, k, 3, (40, 32, 10))
    return im


def substation_front():
    base = (56, 60, 68); im = casing(base, False)
    for x in range(1, 15):
        for y in range(1, 4): px(im, x, y, AMBER if (x + y) % 4 < 2 else (24, 24, 26))
    fill(im, 1, 4, 14, 4, sh(base, -0.5))
    for x in (3, 12): fill(im, x, 6, x, 13, (90, 94, 104)); px(im, x, 6, (150, 154, 164))
    for y in range(6, 14):
        c = sh(COPPER, 0.2 if y % 2 else -0.25)
        fill(im, 4, y, 11, y, c); px(im, 4, y, sh(c, -0.3)); px(im, 11, y, sh(c, -0.3))
    for x in (5, 10): px(im, x, 5, (230, 232, 236)); px(im, x, 4, (190, 192, 200))
    return im


def generator(on, f=0):
    paint = (196, 132, 40); im = casing(paint)
    for y in (3, 5): fill(im, 3, y, 12, y, sh(paint, -0.65)); fill(im, 3, y - 1, 12, y - 1, sh(paint, 0.2))
    bevel(im, 3, 7, 12, 12, (20, 18, 18), True, 0.6)
    rng = random.Random(f * 7 + 1)
    for x in range(4, 12):
        for y in range(8, 12):
            if not on: px(im, x, y, (28, 22, 20) if (x + y) % 3 else (36, 26, 22)); continue
            heat = (y - 7) / 4 + rng.uniform(-0.35, 0.35)
            px(im, x, y, (255, 240, 170) if heat > 1 else AMBER if heat > 0.7 else (249, 115, 22) if heat > 0.4 else (190, 40, 30) if heat > 0.15 else (50, 20, 16))
    for x in (5, 8, 11): fill(im, x, 8, x, 11, (70, 70, 76))
    px(im, 13, 9, GREEN if on else (60, 20, 20))
    return im


def turbine(on, f=0):
    base = (150, 154, 164); im = casing(base)
    fan(im, 8, 8, 5.8, 7, (f * TAU / 7 / 4) if on else 0, (245, 175, 90) if on else (160, 164, 174), (70, 22, 8) if on else (18, 20, 24), sh(base, -0.1), AMBER if on else (80, 82, 90), 0.45, 0.4)
    return im


def assembler_top():
    im = casing((88, 92, 102)); mat = (34, 104, 72); fill(im, 2, 2, 13, 13, mat)
    for k in range(2, 14, 3): fill(im, k, 2, k, 13, sh(mat, -0.15)); fill(im, 2, k, 13, k, sh(mat, -0.15))
    bevel(im, 5, 5, 10, 10, (40, 42, 48), k=0.35)
    for x in range(6, 10):
        for y in range(6, 10): px(im, x, y, GOLD if (x + y) % 2 else (150, 120, 50))
    for x, y in ((11, 4), (12, 3), (13, 2)): px(im, x, y, (200, 205, 212))
    px(im, 10, 5, RED); px(im, 9, 6, RED)
    fill(im, 2, 11, 4, 11, GOLD); fill(im, 4, 12, 4, 13, GOLD)
    return im


def assembler_side():
    im = casing()
    for y0 in (3, 9):
        bevel(im, 2, y0, 13, y0 + 4, sh(STEEL, 0.06), k=0.3)
        fill(im, 6, y0 + 2, 9, y0 + 2, (190, 195, 205)); fill(im, 6, y0 + 3, 9, y0 + 3, sh(STEEL, -0.4))
    for x, c in ((3, RED), (4, BLUE), (11, (230, 230, 230))): px(im, x, 4, c); px(im, x, 10, c)
    return im


def cable():
    im = img(); base = (40, 100, 200)
    for x in range(16):
        for y in range(16): px(im, x, y, sh(base, 0.18 if (x + y) % 4 == 0 else -0.2 if (x - y) % 4 == 0 else 0))
    for x in range(16): px(im, x, 8, AMBER)
    for y in (5, 10): fill(im, 0, y, 15, y, sh(base, -0.35))
    return im


def cpu(sub, lid, mark):
    im = img(); fill(im, 2, 2, 13, 13, sub)
    for k in range(3, 13, 2):
        for p in ((k, 2), (k, 13), (2, k), (13, k)): px(im, *p, GOLD)
    bevel(im, 4, 4, 11, 11, lid, k=0.3)
    fill(im, 6, 6, 9, 6, sh(lid, -0.35)); fill(im, 6, 8, 8, 8, sh(lid, -0.35)); px(im, 5, 10, mark)
    return outline(im)


def gpu(shroud, accent):
    im = img(); fill(im, 1, 3, 1, 12, (190, 194, 204)); fill(im, 2, 3, 14, 11, shroud)
    fill(im, 2, 3, 14, 3, sh(shroud, 0.35)); fill(im, 2, 11, 14, 11, sh(shroud, -0.4))
    for cx in (5.5, 11):
        for x in range(16):
            for y in range(16):
                d = math.hypot(x + 0.5 - cx, y + 0.5 - 7.2)
                if d < 2.8: px(im, x, y, (150, 154, 164) if d < 0.9 else (28, 30, 36) if (math.atan2(y + 0.5 - 7.2, x + 0.5 - cx) + d) % 1.6 < 0.8 else (52, 55, 62))
    for x in range(4, 13): px(im, x, 12, GOLD if x % 2 else (150, 120, 50))
    if accent == 'rgb':
        for x in range(2, 15): px(im, x, 3, sh(tuple(round(127 + 127 * math.sin(x * 0.7 + o)) for o in (0, 2.1, 4.2)), 0.1))
    elif accent: fill(im, 2, 10, 14, 10, accent)
    return outline(im)


def ram(pcb, spreader):
    im = img(); fill(im, 1, 4, 14, 11, pcb)
    if spreader:
        bevel(im, 1, 4, 14, 9, spreader, k=0.3)
        for x in range(1, 15): px(im, x, 4, sh(tuple(round(127 + 127 * math.sin(x * 0.6 + o)) for o in (0, 2.1, 4.2)), 0.1))
        fill(im, 4, 6, 9, 7, sh(spreader, -0.3))
    else:
        for x in range(2, 14, 3): bevel(im, x, 5, x + 1, 8, (24, 24, 28), k=0.4)
    for x in range(2, 14): px(im, x, 11, GOLD if x % 2 else (160, 128, 52))
    im.putpixel((9, 11), (0, 0, 0, 0))
    return outline(im)


def ssd():
    im = img(); fill(im, 1, 6, 14, 9, (22, 26, 30)); fill(im, 3, 6, 9, 9, (225, 228, 234))
    fill(im, 4, 7, 7, 7, BLUE); fill(im, 4, 8, 8, 8, (120, 124, 134)); bevel(im, 10, 7, 12, 8, (40, 42, 48), k=0.4)
    for y in range(6, 10): px(im, 14, y, GOLD if y % 2 else (160, 128, 52))
    im.putpixel((1, 7), (0, 0, 0, 0)); im.putpixel((1, 8), (0, 0, 0, 0))
    return outline(im)


def psu(body, grill):
    im = img(); bevel(im, 1, 3, 14, 12, body, k=0.25)
    fan(im, 6, 8, 3.2, 5, 0, grill, (20, 20, 24), sh(body, -0.2), sh(grill, 0.3), 0.3, 0.5)
    bevel(im, 11, 5, 12, 6, (20, 20, 22), True, 0.6); px(im, 11, 9, RED); px(im, 12, 9, sh(RED, -0.4))
    return outline(im)


def server(full):
    im = img(); face = (54, 58, 68)
    fill(im, 0, 4, 1, 11, (150, 154, 164)); px(im, 0, 5, (40, 40, 44)); px(im, 0, 10, (40, 40, 44))
    bevel(im, 2, 4, 15, 11, face, k=0.3)
    for x in range(3, 11, 2):
        if full: bevel(im, x, 6, x + 1, 9, (90, 94, 104), k=0.3); px(im, x, 9, GREEN)
        else: fill(im, x, 6, x + 1, 9, (12, 12, 14))
    if full: px(im, 13, 6, BLUE); px(im, 13, 8, GREEN)
    return outline(im)


def laptop():
    im = img(); fill(im, 3, 1, 13, 8, (40, 42, 50))
    for y in range(2, 8): fill(im, 4, y, 12, y, mix((30, 64, 175), (59, 130, 246), (y - 2) / 5))
    fill(im, 5, 3, 9, 3, (225, 235, 255)); fill(im, 7, 5, 11, 5, (190, 240, 210)); fill(im, 5, 6, 8, 6, (225, 235, 255))
    for i, y in enumerate(range(9, 14)): fill(im, 3 - (i + 1) // 2, y, 14 - i // 3, y, (176, 180, 190) if y != 13 else (120, 124, 134))
    for y in (10, 11):
        for x in range(3, 13): px(im, x, y, (90, 94, 104) if (x + y) % 2 else (150, 154, 164))
    fill(im, 6, 12, 9, 12, (140, 144, 154))
    return outline(im)


def wafer():
    im = img()
    for x in range(16):
        for y in range(16):
            dx, dy = x + 0.5 - 8, y + 0.5 - 8
            if math.hypot(dx, dy) > 7.2 or dy > 6.2: continue
            a = math.atan2(dy, dx); c = tuple(round(160 + 60 * math.sin(a * 2 + o)) for o in (0, 2.1, 4.2))
            c = mix(c, (200, 205, 225), 0.4)
            if x % 3 == 0 or y % 3 == 0: c = sh(c, -0.25)
            if dx + dy < -6: c = sh(c, 0.35)
            px(im, x, y, c)
    return outline(im)


def build():
    save('block/machine_side', machine_side()); save('block/machine_top', machine_top())
    save('block/controller_front', controller(False)); save('block/controller_front_on', [controller(True, f) for f in range(10)], 3)
    save('block/rack_front', [rack_front(f) for f in range(6)], 5); save('block/rack_side', rack_side())
    save('block/cabinet_front', [cabinet_front(f) for f in range(6)], 5)
    save('block/cooler_top', [cooler_top(f) for f in range(4)], 1); save('block/cooler_side', cooler_side())
    save('block/tower_top', [tower_top(f) for f in range(4)], 1); save('block/tower_side', tower_side())
    save('block/inlet_front', inlet_front()); save('block/substation_front', substation_front())
    save('block/generator_front', generator(False)); save('block/generator_front_on', [generator(True, f) for f in range(6)], 2)
    save('block/turbine_front', turbine(False)); save('block/turbine_front_on', [turbine(True, f) for f in range(4)], 1)
    save('block/assembler_top', assembler_top()); save('block/assembler_side', assembler_side()); save('block/cable', cable())
    save('item/cpu_core8', cpu((34, 120, 70), (196, 200, 210), GOLD)); save('item/cpu_core64', cpu((40, 80, 160), (70, 74, 86), GOLD))
    save('item/gpu_tx100', gpu((84, 88, 98), None)); save('item/gpu_tx400', gpu((44, 48, 56), GREEN)); save('item/gpu_tx900', gpu((30, 30, 34), 'rgb'))
    save('item/ram_16', ram((28, 110, 64), None)); save('item/ram_64', ram((28, 110, 64), (110, 60, 170)))
    save('item/ssd', ssd()); save('item/psu_800', psu((96, 100, 110), (70, 74, 82))); save('item/psu_2000', psu((40, 40, 44), GOLD))
    save('item/server_chassis', server(False)); save('item/server_blade', server(True)); save('item/laptop', laptop()); save('item/silicon_wafer', wafer())


if __name__ == '__main__': build()
