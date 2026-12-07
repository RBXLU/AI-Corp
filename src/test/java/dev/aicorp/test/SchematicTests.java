package dev.aicorp.test;

import dev.aicorp.AiCorp;
import dev.aicorp.Reg;
import dev.aicorp.block.ControllerBE;
import dev.aicorp.block.GeneratorBE;
import dev.aicorp.block.MachineBlock;
import dev.aicorp.block.RackBE;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

@GameTestHolder(AiCorp.ID)
@PrefixGameTestTemplate(false)
public class SchematicTests {
    static final String[] FLOOR = {
            "#############",
            "#fffwwwwwfff#",
            "#fffffffffff#",
            "#fffffffffff#",
            "#fffffffffff#",
            "#fffffffffff#",
            "#############"};
    static final String[] MAIN = {
            "#############",
            "#TSTOOOOOTST#",
            "#===========#",
            "#IKKURCRUKKI#",
            "#>.........<#",
            "#..A........#",
            "######.######"};
    static final String[] WALL = {
            "#gg#ggggg#gg#",
            "g...........g",
            "#...........#",
            "g...........g",
            "#...........#",
            "g...........g",
            "#gg##.##ggg##"};
    static final String[] AIR = {
            "#############",
            "#...........#",
            "#...........#",
            "#...........#",
            "#...........#",
            "#...........#",
            "#############"};
    static final String[] ROOF = {
            "rrrrrrrrrrrrr",
            "rrLrrrLrrrLrr",
            "rrrrrrrrrrrrr",
            "rrLrrrLrrrLrr",
            "rrrrrrrrrrrrr",
            "rrLrrrLrrrLrr",
            "rrrrrrrrrrrrr"};
    static final String[][] LAYERS = {FLOOR, MAIN, WALL, AIR, ROOF};
    static final Map<Character, Supplier<? extends Block>> KEY = Map.ofEntries(
            Map.entry('#', () -> Blocks.LIGHT_GRAY_CONCRETE), Map.entry('g', () -> Blocks.GRAY_STAINED_GLASS),
            Map.entry('f', () -> Blocks.POLISHED_ANDESITE), Map.entry('w', () -> Blocks.WATER),
            Map.entry('r', () -> Blocks.GRAY_CONCRETE), Map.entry('L', () -> Blocks.SEA_LANTERN), Map.entry('.', () -> Blocks.AIR),
            Map.entry('T', Reg.TURBINE), Map.entry('S', Reg.SUBSTATION), Map.entry('O', Reg.TOWER), Map.entry('=', Reg.CABLE),
            Map.entry('I', Reg.INLET), Map.entry('K', Reg.CABINET), Map.entry('U', Reg.COOLER), Map.entry('R', Reg.RACK),
            Map.entry('C', Reg.CONTROLLER), Map.entry('>', Reg.GENERATOR), Map.entry('<', Reg.GENERATOR), Map.entry('A', Reg.ASSEMBLER));
    static final Vec3i SIZE = new Vec3i(13, LAYERS.length, 7);

    @GameTest(template = "big", timeoutTicks = 400)
    public static void datacenterSchematic(GameTestHelper h) throws Exception {
        var lvl = h.getLevel();
        var origin = h.absolutePos(new BlockPos(1, 1, 1));
        for (int y = 0; y < SIZE.getY(); y++)
            for (int z = 0; z < SIZE.getZ(); z++)
                for (int x = 0; x < SIZE.getX(); x++) {
                    char c = LAYERS[y][z].charAt(x);
                    var st = KEY.get(c).get().defaultBlockState();
                    if (st.hasProperty(MachineBlock.FACING)) st = st.setValue(MachineBlock.FACING, c == '>' ? Direction.EAST : c == '<' ? Direction.WEST : Direction.SOUTH);
                    lvl.setBlock(origin.offset(x, y, z), st, Block.UPDATE_CLIENTS);
                }
        BlockPos.betweenClosed(origin, origin.offset(SIZE).offset(-1, -1, -1)).forEach(p -> {
            var st = lvl.getBlockState(p);
            lvl.setBlock(p, Block.updateFromNeighbourShapes(st, lvl, p), Block.UPDATE_CLIENTS);
        });
        var out = Path.of(System.getProperty("aicorp.schemOut", "schematics"));
        Files.createDirectories(out);
        save(lvl, origin, out, "datacenter");
        var blade = DcTests.blade(Reg.CHASSIS.get(), Reg.CPU_PRO.get(), Reg.RAM_64.get(), Reg.SSD.get(), Reg.PSU_2.get(), Reg.GPU_2.get(), Reg.GPU_2.get());
        BlockPos.betweenClosed(origin, origin.offset(SIZE).offset(-1, -1, -1)).forEach(p -> {
            if (lvl.getBlockEntity(p) instanceof RackBE r) for (int i = 0; i < r.size; i++) r.blades.setStackInSlot(i, blade.copy());
            if (lvl.getBlockEntity(p) instanceof GeneratorBE g) g.fuel.setStackInSlot(0, new ItemStack(Items.COAL_BLOCK, 64));
        });
        save(lvl, origin, out, "datacenter_full");
        var dc = (ControllerBE) lvl.getBlockEntity(origin.offset(6, 1, 3));
        h.succeedWhen(() -> {
            h.assertTrue(dc.blades == 40, "blades " + dc.blades);
            h.assertTrue(dc.online(), "offline");
            h.assertTrue(dc.coolingCap >= dc.maxPower, "cooling " + dc.coolingCap + " < " + dc.maxPower);
            h.assertTrue(4 * 2400 + 2 * 120 >= dc.maxPower + dc.coolerFe, "power " + (dc.maxPower + dc.coolerFe));
            AiCorp.LOG.info("schematic dc: {} blades, {} TF, peak {} FE/t, cooling {}, parts {}", dc.blades, dc.tflops, dc.maxPower + dc.coolerFe, dc.coolingCap, dc.parts);
        });
    }

    static void save(ServerLevel lvl, BlockPos origin, Path out, String name) throws Exception {
        var tpl = new StructureTemplate();
        tpl.fillFromWorld(lvl, origin, SIZE, false, null);
        tpl.setAuthor("AI Corp");
        var tag = tpl.save(new CompoundTag());
        NbtIo.writeCompressed(tag, out.resolve(name + ".nbt"));
        NbtIo.writeCompressed(sponge(tag, name), out.resolve(name + ".schem"));
    }

    static CompoundTag sponge(CompoundTag tpl, String name) {
        var palette = tpl.getList("palette", Tag.TAG_COMPOUND);
        var names = new String[palette.size()];
        for (int i = 0; i < names.length; i++) {
            var p = palette.getCompound(i);
            var props = p.getCompound("Properties");
            var s = new StringBuilder(p.getString("Name"));
            if (!props.isEmpty()) s.append('[').append(String.join(",", props.getAllKeys().stream().sorted().map(k -> k + "=" + props.getString(k)).toList())).append(']');
            names[i] = s.toString();
        }
        int w = SIZE.getX(), hgt = SIZE.getY(), l = SIZE.getZ();
        var grid = new int[w * hgt * l];
        var map = new LinkedHashMap<String, Integer>();
        var bes = new ListTag();
        for (var t : tpl.getList("blocks", Tag.TAG_COMPOUND)) {
            var b = (CompoundTag) t;
            var pos = b.getList("pos", Tag.TAG_INT);
            int x = pos.getInt(0), y = pos.getInt(1), z = pos.getInt(2);
            grid[x + z * w + y * w * l] = map.computeIfAbsent(names[b.getInt("state")], k -> map.size());
            if (b.contains("nbt")) {
                var data = b.getCompound("nbt").copy();
                var be = new CompoundTag();
                be.putIntArray("Pos", new int[]{x, y, z});
                be.putString("Id", data.getString("id"));
                data.remove("id");
                be.put("Data", data);
                bes.add(be);
            }
        }
        var bytes = new ByteArrayOutputStream();
        for (int v : grid) {
            while ((v & ~0x7F) != 0) { bytes.write(v & 0x7F | 0x80); v >>>= 7; }
            bytes.write(v);
        }
        var pal = new CompoundTag();
        map.forEach(pal::putInt);
        var blocks = new CompoundTag();
        blocks.put("Palette", pal);
        blocks.putByteArray("Data", bytes.toByteArray());
        blocks.put("BlockEntities", bes);
        var meta = new CompoundTag();
        meta.putString("Name", name);
        meta.putString("Author", "AI Corp");
        var s = new CompoundTag();
        s.putInt("Version", 3);
        s.putInt("DataVersion", SharedConstants.getCurrentVersion().getDataVersion().getVersion());
        s.putShort("Width", (short) w);
        s.putShort("Height", (short) hgt);
        s.putShort("Length", (short) l);
        s.putIntArray("Offset", new int[]{0, 0, 0});
        s.put("Metadata", meta);
        s.put("Blocks", blocks);
        var root = new CompoundTag();
        root.put("Schematic", s);
        return root;
    }
}
