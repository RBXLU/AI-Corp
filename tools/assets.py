import json, os
import textures
B = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources')
A = B + '/assets/aicorp'
D = B + '/data'
for p in ['textures/block', 'textures/item', 'models/block', 'models/item', 'blockstates']: os.makedirs(f'{A}/{p}', exist_ok=True)
textures.build()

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
