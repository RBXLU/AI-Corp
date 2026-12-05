import json, os, random
from PIL import Image
B = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources')
A = B + '/assets/aicorp'
D = B + '/data'
for p in ['textures/block', 'textures/item', 'models/block', 'models/item', 'blockstates']: os.makedirs(f'{A}/{p}', exist_ok=True)
random.seed(7)

def img(): return Image.new('RGBA', (16, 16), (0, 0, 0, 0))
def rect(im, x0, y0, x1, y1, c):
    for x in range(x0, x1 + 1):
        for y in range(y0, y1 + 1): im.putpixel((x, y), c)
def noise(im, base, v=10):
    for x in range(16):
        for y in range(16):
            d = random.randint(-v, v); im.putpixel((x, y), tuple(max(0, min(255, c + d)) for c in base) + (255,))
def frame(im, c=(40, 42, 50, 255), hi=(110, 114, 126, 255)):
    rect(im, 0, 0, 15, 0, hi); rect(im, 0, 0, 0, 15, hi); rect(im, 0, 15, 15, 15, c); rect(im, 15, 0, 15, 15, c)
def save(im, path): im.save(f'{A}/textures/{path}.png')

def metal(base=(70, 74, 84)):
    im = img(); noise(im, base, 6); frame(im); return im

# blocks
s = metal(); [rect(s, 2, y, 13, y, (52, 55, 64, 255)) for y in (4, 8, 12)]; save(s, 'block/machine_side')
t = metal((80, 84, 94)); rect(t, 3, 3, 12, 12, (60, 63, 72, 255)); save(t, 'block/machine_top')
for on in (False, True):
    f = metal(); rect(f, 2, 2, 13, 10, (12, 14, 20, 255))
    if on:
        for y in range(3, 10, 2):
            w = random.randint(4, 10); rect(f, 3, y, 2 + w, y, (34, 197, 94, 255) if y % 4 else (56, 189, 248, 255))
    rect(f, 3, 12, 4, 13, (34, 197, 94, 255) if on else (127, 29, 29, 255)); rect(f, 6, 12, 12, 13, (40, 42, 50, 255))
    save(f, 'block/controller_front' + ('_on' if on else ''))
r = img(); noise(r, (28, 30, 36), 4); frame(r, (20, 20, 24, 255), (70, 72, 80, 255))
for i, y in enumerate((2, 6, 10)):
    rect(r, 2, y, 13, y + 2, (45, 48, 56, 255)); rect(r, 2, y + 3, 13, y + 3, (18, 18, 22, 255))
    for x in range(3, 13, 2): r.putpixel((x, y + 1), (34, 197, 94, 255) if random.random() > 0.3 else (59, 130, 246, 255))
    r.putpixel((12, y + 1), (250, 204, 21, 255))
save(r, 'block/rack_front')
rs = img(); noise(rs, (30, 32, 38), 3); frame(rs, (20, 20, 24, 255), (70, 72, 80, 255))
for y in range(2, 14, 2): rect(rs, 2, y, 13, y, (22, 23, 28, 255))
save(rs, 'block/rack_side')
i = metal((90, 80, 50)); rect(i, 4, 3, 11, 12, (30, 30, 34, 255)); rect(i, 6, 5, 6, 8, (200, 200, 200, 255)); rect(i, 9, 5, 9, 8, (200, 200, 200, 255)); rect(i, 7, 10, 8, 11, (250, 204, 21, 255)); save(i, 'block/inlet_front')
for on in (False, True):
    g = metal((120, 70, 30)); rect(g, 3, 6, 12, 12, (20, 20, 20, 255))
    if on:
        for x in range(4, 12):
            for y in range(8, 12):
                if random.random() > 0.3: g.putpixel((x, y), random.choice([(251, 146, 60, 255), (250, 204, 21, 255), (239, 68, 68, 255)]))
    rect(g, 3, 2, 12, 4, (60, 60, 64, 255)); save(g, 'block/generator_front' + ('_on' if on else ''))
c = metal((150, 170, 185)); rect(c, 2, 2, 13, 13, (30, 40, 50, 255))
for k in range(2, 14):
    c.putpixel((k, k), (180, 220, 240, 255)); c.putpixel((15 - k, k), (180, 220, 240, 255))
rect(c, 7, 7, 8, 8, (220, 230, 240, 255)); save(c, 'block/cooler_top')
cs = metal((150, 170, 185))
for y in range(2, 14, 2): rect(cs, 2, y, 13, y, (60, 80, 95, 255))
save(cs, 'block/cooler_side')
cb = img(); noise(cb, (40, 110, 200), 8)
for x in range(16): cb.putpixel((x, 7), (250, 204, 21, 255))
save(cb, 'block/cable')
# big datacenter blocks
cf = img(); noise(cf, (24, 26, 32), 4); frame(cf, (16, 16, 20, 255), (90, 94, 104, 255))
for y in range(2, 14, 2):
    rect(cf, 2, y, 13, y, (40, 43, 52, 255))
    for x in range(3, 13, 2): cf.putpixel((x, y), (34, 197, 94, 255) if random.random() > 0.25 else (59, 130, 246, 255))
rect(cf, 7, 1, 8, 14, (14, 14, 18, 255)); save(cf, 'block/cabinet_front')
tt = metal((120, 140, 155)); rect(tt, 2, 2, 13, 13, (20, 28, 36, 255))
for k in range(3, 13):
    tt.putpixel((k, 7), (170, 210, 235, 255)); tt.putpixel((7, k), (170, 210, 235, 255)); tt.putpixel((k, k), (120, 170, 200, 255)); tt.putpixel((15 - k, k), (120, 170, 200, 255))
rect(tt, 6, 6, 9, 9, (220, 235, 245, 255)); save(tt, 'block/tower_top')
ts = metal((120, 140, 155))
for y in range(1, 15, 3): rect(ts, 1, y, 14, y + 1, (70, 95, 115, 255))
rect(ts, 1, 13, 14, 14, (40, 110, 200, 255)); save(ts, 'block/tower_side')
ss = metal((60, 62, 70))
for k in range(-16, 16, 4):
    for x in range(16):
        y = x + k
        if 0 <= y < 3: ss.putpixel((x, y), (250, 204, 21, 255))
rect(ss, 4, 5, 11, 13, (25, 25, 30, 255)); rect(ss, 7, 6, 9, 8, (250, 204, 21, 255)); rect(ss, 6, 9, 8, 10, (250, 204, 21, 255)); rect(ss, 7, 11, 7, 12, (250, 204, 21, 255))
save(ss, 'block/substation_front')
for on in (False, True):
    tb = metal((150, 150, 160)); rect(tb, 2, 2, 13, 13, (30, 30, 36, 255))
    for a in range(12):
        import math
        x = int(7.5 + 5 * math.cos(a * math.pi / 6)); y = int(7.5 + 5 * math.sin(a * math.pi / 6))
        tb.putpixel((x, y), (251, 146, 60, 255) if on else (90, 90, 100, 255))
    rect(tb, 6, 6, 9, 9, (250, 204, 21, 255) if on else (60, 60, 66, 255)); save(tb, 'block/turbine_front' + ('_on' if on else ''))
at = img(); noise(at, (120, 90, 60), 8); frame(at, (70, 50, 30, 255), (160, 120, 80, 255)); rect(at, 3, 3, 12, 12, (40, 80, 60, 255)); rect(at, 5, 5, 10, 10, (30, 30, 34, 255)); rect(at, 7, 7, 8, 8, (200, 160, 60, 255)); save(at, 'block/assembler_top')
asd = metal(); rect(asd, 2, 3, 13, 5, (100, 90, 70, 255)); rect(asd, 3, 8, 5, 12, (200, 50, 50, 255)); rect(asd, 7, 8, 9, 12, (50, 120, 200, 255)); rect(asd, 11, 8, 12, 12, (230, 230, 230, 255)); save(asd, 'block/assembler_side')

# items
def chip(base, pins=(200, 170, 60), die=(30, 30, 36), mark=None):
    im = img(); rect(im, 3, 3, 12, 12, base)
    for k in range(4, 12, 2):
        for p in ((k, 2), (k, 13), (2, k), (13, k)): im.putpixel(p, pins + (255,))
    rect(im, 5, 5, 10, 10, die + (255,))
    if mark: rect(im, 6, 6, 9, 9, mark + (255,))
    return im
save(chip((20, 110, 60, 255), mark=(160, 160, 170)), 'item/cpu_core8')
save(chip((20, 60, 130, 255), mark=(220, 200, 90)), 'item/cpu_core64')
def gpu(col, fan=(30, 30, 34)):
    im = img(); rect(im, 1, 4, 14, 11, col + (255,)); rect(im, 1, 12, 9, 12, (200, 170, 60, 255))
    for cx in (5, 10):
        rect(im, cx - 2, 6, cx + 1, 9, fan + (255,)); im.putpixel((cx, 7), (120, 120, 130, 255)); im.putpixel((cx - 1, 8), (120, 120, 130, 255))
    rect(im, 1, 4, 14, 4, tuple(min(255, c + 50) for c in col) + (255,)); return im
save(gpu((60, 60, 70)), 'item/gpu_tx100'); save(gpu((30, 120, 60)), 'item/gpu_tx400'); save(gpu((200, 160, 40)), 'item/gpu_tx900')
def ram(col):
    im = img(); rect(im, 1, 5, 14, 10, (20, 90, 50, 255))
    for x in range(2, 14, 3): rect(im, x, 6, x + 1, 8, col + (255,))
    for x in range(2, 14): im.putpixel((x, 10), (200, 170, 60, 255) if x % 2 else (20, 90, 50, 255))
    return im
save(ram((30, 30, 34)), 'item/ram_16'); save(ram((90, 40, 140)), 'item/ram_64')
sd = img(); rect(sd, 2, 6, 13, 9, (25, 25, 30, 255)); rect(sd, 3, 7, 6, 8, (180, 180, 190, 255)); rect(sd, 8, 7, 10, 8, (60, 60, 70, 255)); rect(sd, 13, 6, 13, 9, (200, 170, 60, 255)); save(sd, 'item/ssd')
def psu(col):
    im = img(); rect(im, 2, 3, 13, 12, col + (255,)); rect(im, 4, 5, 9, 10, (25, 25, 30, 255))
    for k in range(5, 10): im.putpixel((k, 7), (120, 120, 130, 255))
    rect(im, 11, 5, 12, 6, (250, 204, 21, 255)); return im
save(psu((90, 94, 104)), 'item/psu_800'); save(psu((160, 120, 40)), 'item/psu_2000')
ch = img(); rect(ch, 1, 5, 14, 10, (90, 94, 104, 255)); rect(ch, 2, 6, 13, 9, (40, 42, 50, 255)); rect(ch, 1, 5, 14, 5, (150, 154, 164, 255)); save(ch, 'item/server_chassis')
bl = img(); rect(bl, 1, 5, 14, 10, (40, 42, 50, 255)); rect(bl, 1, 5, 14, 5, (110, 114, 126, 255))
for x in range(3, 11, 2): bl.putpixel((x, 7), (34, 197, 94, 255))
rect(bl, 12, 7, 13, 8, (59, 130, 246, 255)); save(bl, 'item/server_blade')
lp = img(); rect(lp, 2, 2, 13, 10, (50, 52, 60, 255)); rect(lp, 3, 3, 12, 9, (37, 99, 235, 255)); rect(lp, 5, 5, 10, 5, (191, 219, 254, 255)); rect(lp, 5, 7, 8, 7, (191, 219, 254, 255)); rect(lp, 1, 11, 14, 13, (160, 164, 174, 255)); rect(lp, 6, 12, 9, 12, (110, 114, 126, 255)); save(lp, 'item/laptop')
wf = img()
for x in range(16):
    for y in range(16):
        if (x - 7.5) ** 2 + (y - 7.5) ** 2 <= 42: wf.putpixel((x, y), (150, 160, 200, 255) if (x + y) % 3 else (190, 170, 220, 255))
save(wf, 'item/silicon_wafer')

def model(name, data): json.dump(data, open(f'{A}/models/{name}.json', 'w'), indent=1)
def orient(name, front, top='aicorp:block/machine_top', side='aicorp:block/machine_side'):
    model('block/' + name, {"parent": "minecraft:block/orientable", "textures": {"top": top, "front": front, "side": side}})
for on in ('', '_on'):
    orient('dc_controller' + on, 'aicorp:block/controller_front' + on)
    orient('generator' + on, 'aicorp:block/generator_front' + on)
orient('server_rack', 'aicorp:block/rack_front', 'aicorp:block/rack_side', 'aicorp:block/rack_side')
orient('power_inlet', 'aicorp:block/inlet_front')
orient('server_cabinet', 'aicorp:block/cabinet_front', 'aicorp:block/rack_side', 'aicorp:block/rack_side')
orient('substation', 'aicorp:block/substation_front')
for on in ('', '_on'): orient('gas_turbine' + on, 'aicorp:block/turbine_front' + on)
model('block/cooling_tower', {"parent": "minecraft:block/cube_column", "textures": {"end": "aicorp:block/tower_top", "side": "aicorp:block/tower_side"}})
model('block/cooling_unit', {"parent": "minecraft:block/cube_column", "textures": {"end": "aicorp:block/cooler_top", "side": "aicorp:block/cooler_side"}})
model('block/server_assembler', {"parent": "minecraft:block/cube_bottom_top", "textures": {"top": "aicorp:block/assembler_top", "bottom": "aicorp:block/machine_top", "side": "aicorp:block/assembler_side"}})
model('block/cable_core', {"textures": {"particle": "aicorp:block/cable", "t": "aicorp:block/cable"}, "elements": [{"from": [5, 5, 5], "to": [11, 11, 11], "faces": {d: {"texture": "#t", "uv": [5, 5, 11, 11]} for d in ("north", "south", "east", "west", "up", "down")}}]})
model('block/cable_side', {"textures": {"particle": "aicorp:block/cable", "t": "aicorp:block/cable"}, "elements": [{"from": [5, 5, 0], "to": [11, 11, 5], "faces": {d: {"texture": "#t", "uv": [5, 0, 11, 5]} for d in ("east", "west", "up", "down")} | {"north": {"texture": "#t", "uv": [5, 5, 11, 11]}}}]})
model('item/network_cable', {"parent": "aicorp:block/cable_core", "display": {"gui": {"rotation": [30, 45, 0], "scale": [1.2, 1.2, 1.2]}}})

ROT = {"north": 0, "east": 90, "south": 180, "west": 270}
def machine_state(name, on_model=True):
    v = {}
    for f, y in ROT.items():
        for on in ('false', 'true'):
            m = f'aicorp:block/{name}' + ('_on' if on == 'true' and on_model else '')
            v[f'facing={f},on={on}'] = {"model": m, "y": y} if y else {"model": m}
    json.dump({"variants": v}, open(f'{A}/blockstates/{name}.json', 'w'), indent=1)
machine_state('dc_controller'); machine_state('generator'); machine_state('server_rack', False); machine_state('power_inlet', False)
machine_state('server_cabinet', False); machine_state('substation', False); machine_state('gas_turbine')
for n in ('cooling_unit', 'server_assembler', 'cooling_tower'):
    json.dump({"variants": {"": {"model": f"aicorp:block/{n}"}}}, open(f'{A}/blockstates/{n}.json', 'w'))
side = {"north": {}, "east": {"y": 90}, "south": {"y": 180}, "west": {"y": 270}, "up": {"x": 270}, "down": {"x": 90}}
mp = [{"apply": {"model": "aicorp:block/cable_core"}}] + [{"when": {d: "true"}, "apply": {"model": "aicorp:block/cable_side", **r}} for d, r in side.items()]
json.dump({"multipart": mp}, open(f'{A}/blockstates/network_cable.json', 'w'), indent=1)

BLOCKS = ['dc_controller', 'server_rack', 'power_inlet', 'generator', 'cooling_unit', 'network_cable', 'server_assembler', 'server_cabinet', 'cooling_tower', 'substation', 'gas_turbine']
for b in BLOCKS:
    if b != 'network_cable': model('item/' + b, {"parent": f"aicorp:block/{b}"})
ITEMS = ['silicon_wafer', 'server_chassis', 'cpu_core8', 'cpu_core64', 'gpu_tx100', 'gpu_tx400', 'gpu_tx900', 'ram_16', 'ram_64', 'ssd', 'psu_800', 'psu_2000', 'server_blade', 'laptop']
for it in ITEMS: model('item/' + it, {"parent": "minecraft:item/generated", "textures": {"layer0": f"aicorp:item/{it}"}})

os.makedirs(f'{D}/aicorp/loot_table/blocks', exist_ok=True)
for b in BLOCKS:
    json.dump({"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"aicorp:{b}"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]},
              open(f'{D}/aicorp/loot_table/blocks/{b}.json', 'w'))
os.makedirs(f'{D}/minecraft/tags/block/mineable', exist_ok=True)
json.dump({"values": [f"aicorp:{b}" for b in BLOCKS if b != 'network_cable']}, open(f'{D}/minecraft/tags/block/mineable/pickaxe.json', 'w'))

os.makedirs(f'{D}/aicorp/recipe', exist_ok=True)
def shaped(name, pattern, key, count=1):
    json.dump({"type": "minecraft:crafting_shaped", "category": "misc", "pattern": pattern, "key": {k: {"item": v} for k, v in key.items()}, "result": {"id": f"aicorp:{name}", "count": count}},
              open(f'{D}/aicorp/recipe/{name}.json', 'w'), indent=1)
M = lambda n: 'minecraft:' + n
C = lambda n: 'aicorp:' + n
json.dump({"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [{"item": M('quartz')}, {"item": M('sand')}, {"item": M('redstone')}], "result": {"id": C('silicon_wafer'), "count": 2}},
          open(f'{D}/aicorp/recipe/silicon_wafer.json', 'w'), indent=1)
shaped('server_chassis', ['III', 'B B', 'III'], {'I': M('iron_ingot'), 'B': M('iron_bars')})
shaped('cpu_core8', [' R ', 'GWG', ' R '], {'R': M('redstone'), 'G': M('gold_nugget'), 'W': C('silicon_wafer')})
shaped('cpu_core64', ['WDW', 'CCC', 'WGW'], {'W': C('silicon_wafer'), 'D': M('diamond'), 'C': C('cpu_core8'), 'G': M('gold_ingot')})
shaped('gpu_tx100', ['IRI', 'WWW', 'CGC'], {'I': M('iron_ingot'), 'R': M('redstone'), 'W': C('silicon_wafer'), 'C': M('copper_ingot'), 'G': M('gold_nugget')})
shaped('gpu_tx400', ['GDG', 'TXT', 'WRW'], {'G': M('gold_ingot'), 'D': M('diamond'), 'T': C('gpu_tx100'), 'X': M('redstone_block'), 'W': C('silicon_wafer'), 'R': M('repeater')})
shaped('gpu_tx900', ['ANA', 'TDT', 'ECE'], {'A': M('amethyst_shard'), 'N': M('netherite_ingot'), 'T': C('gpu_tx400'), 'D': M('diamond_block'), 'E': M('echo_shard'), 'C': C('cpu_core64')})
shaped('ram_16', ['WWW', 'GRG'], {'W': C('silicon_wafer'), 'G': M('gold_nugget'), 'R': M('green_dye')})
shaped('ram_64', ['RRR', 'RDR', 'RRR'], {'R': C('ram_16'), 'D': M('diamond')})
shaped('ssd', ['IWI', 'RWR'], {'I': M('iron_ingot'), 'W': C('silicon_wafer'), 'R': M('redstone')})
shaped('psu_800', ['ICI', 'RXR', 'ICI'], {'I': M('iron_ingot'), 'C': M('copper_ingot'), 'R': M('redstone'), 'X': M('redstone_block')})
shaped('psu_2000', ['GPG', 'XQX', 'GPG'], {'G': M('gold_ingot'), 'P': C('psu_800'), 'X': M('redstone_block'), 'Q': M('quartz_block')})
shaped('server_rack', ['IBI', 'BCB', 'IBI'], {'I': M('iron_block'), 'B': M('iron_bars'), 'C': C('server_chassis')})
shaped('dc_controller', ['IGI', 'WCW', 'IRI'], {'I': M('iron_ingot'), 'G': M('glass_pane'), 'W': C('silicon_wafer'), 'C': M('comparator'), 'R': M('redstone_block')})
shaped('cooling_unit', ['IBI', 'PRP', 'ICI'], {'I': M('iron_ingot'), 'B': M('iron_bars'), 'P': M('packed_ice'), 'R': M('redstone'), 'C': M('copper_ingot')})
shaped('network_cable', ['SSS', 'CRC', 'SSS'], {'S': M('string'), 'C': M('copper_ingot'), 'R': M('redstone')}, 8)
shaped('power_inlet', ['ICI', 'CXC', 'ICI'], {'I': M('iron_ingot'), 'C': M('copper_ingot'), 'X': M('redstone_block')})
shaped('generator', ['ICI', 'IFI', 'IRI'], {'I': M('iron_ingot'), 'C': M('copper_block'), 'F': M('blast_furnace'), 'R': M('redstone')})
shaped('server_assembler', ['WWW', 'ITI', 'I I'], {'W': C('silicon_wafer'), 'I': M('iron_ingot'), 'T': M('crafting_table')})
shaped('laptop', ['GGG', 'GWG', 'IRI'], {'G': M('glass_pane'), 'W': C('silicon_wafer'), 'I': M('iron_ingot'), 'R': M('redstone')})
shaped('server_cabinet', ['IRI', 'IDI', 'IRI'], {'I': M('iron_block'), 'R': C('server_rack'), 'D': M('diamond')})
shaped('cooling_tower', ['UBU', 'BWB', 'UBU'], {'U': C('cooling_unit'), 'B': M('blue_ice'), 'W': M('water_bucket')})
shaped('substation', ['ILI', 'PXP', 'ICI'], {'I': M('iron_block'), 'L': M('lightning_rod'), 'P': C('power_inlet'), 'X': M('redstone_block'), 'C': M('copper_block')})
shaped('gas_turbine', ['ICI', 'GBG', 'IXI'], {'I': M('iron_block'), 'C': M('copper_block'), 'G': C('generator'), 'B': M('blaze_rod'), 'X': M('redstone_block')})
print('ok')
