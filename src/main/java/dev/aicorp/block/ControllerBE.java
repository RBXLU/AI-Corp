package dev.aicorp.block;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.aicorp.AiCorp;
import dev.aicorp.Config;
import dev.aicorp.Net;
import dev.aicorp.Reg;
import dev.aicorp.ai.AiService;
import dev.aicorp.ai.Llama;
import dev.aicorp.data.AiData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.*;

public class ControllerBE extends BlockEntity implements MenuProvider, MachineBlock.Ticking, MachineBlock.Owned, MachineBlock.HasItems {
    public static int VERSION;
    public UUID owner;
    public final ItemStackHandler books = new ItemStackHandler(3) {
        @Override
        public boolean isItemValid(int slot, ItemStack s) { return s.is(Items.WRITTEN_BOOK) || s.is(Items.WRITABLE_BOOK); }

        @Override
        protected void onContentsChanged(int slot) { setChanged(); }
    };
    final List<BlockPos> racks = new ArrayList<>(), inlets = new ArrayList<>();
    final Set<Long> chunks = new HashSet<>();
    public float tflops, coolingCap, temp = -1, load, heat;
    public int vram, ram, blades, maxPower, coolers, coolerFe, size, demand, got, usedVram, trainVram, seen = -1;
    public final Map<String, Integer> parts = new TreeMap<>();
    public boolean powered, shutdown, conflict;
    public String training = "";
    final float[][] hist = new float[3][120];
    int histAt;
    long tick;

    public ControllerBE(BlockPos pos, BlockState s) { super(Reg.CONTROLLER_BE.get(), pos, s); }

    public ItemStackHandler items() { return books; }

    public String key() { return level.dimension().location() + "@" + worldPosition.getX() + "," + worldPosition.getY() + "," + worldPosition.getZ(); }

    public boolean online() { return powered && !shutdown && blades > 0 && !conflict; }

    public float ambient() { return 10 + 15 * level.getBiome(worldPosition).value().getBaseTemperature(); }

    public float throttle() { return temp < 80 ? 1 : Math.max(0.3f, 1 - (temp - 80) / 25f * 0.7f); }

    public float effTflops() { return online() ? tflops * throttle() : 0; }

    public int maxJobs() { return Math.max(8, blades * 2); }

    public int freeVram() { return online() ? vram - trainVram - usedVram : 0; }

    @Override
    public void setOwner(UUID id) { owner = id; setChanged(); }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!level.isClientSide) AiService.CONTROLLERS.put(key(), this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (!level.isClientSide) AiService.CONTROLLERS.remove(key(), this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (!level.isClientSide) AiService.CONTROLLERS.remove(key(), this);
    }

    public void release() {
        for (long c : chunks) AiCorp.TICKETS.forceChunk((ServerLevel) level, worldPosition, ChunkPos.getX(c), ChunkPos.getZ(c), false, true);
        chunks.clear();
    }

    void scan() {
        racks.clear();
        inlets.clear();
        tflops = coolingCap = 0;
        vram = ram = blades = maxPower = coolers = coolerFe = 0;
        conflict = false;
        parts.clear();
        seen = VERSION;
        int max = Config.MAX_BLOCKS.get();
        var seen = new HashSet<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        var newChunks = new HashSet<Long>();
        queue.add(worldPosition);
        seen.add(worldPosition);
        while (!queue.isEmpty() && seen.size() < max) {
            var p = queue.poll();
            newChunks.add(ChunkPos.asLong(p));
            var b = level.getBlockState(p).getBlock();
            parts.merge(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b).getPath(), 1, Integer::sum);
            if (b == Reg.RACK.get() || b == Reg.CABINET.get()) racks.add(p);
            else if (b == Reg.INLET.get() || b == Reg.SUBSTATION.get()) inlets.add(p);
            else if (b instanceof CoolerBlock cb) { coolers++; coolerFe += cb.fe; coolingCap += cb.capacity(level, p); }
            else if (b == Reg.CONTROLLER.get() && !p.equals(worldPosition)) conflict = true;
            for (var d : Direction.values()) {
                var n = p.relative(d);
                if (seen.contains(n) || !level.isLoaded(n)) continue;
                if (level.getBlockState(n).getBlock() instanceof DcPart) { seen.add(n); queue.add(n); }
            }
        }
        size = seen.size();
        for (var p : racks) if (level.getBlockEntity(p) instanceof RackBE r) for (var st : r.stats()) {
            blades++;
            tflops += st.tflops();
            vram += st.vram();
            ram += st.ram();
            maxPower += st.power();
        }
        if (Config.CHUNK_LOADING.get()) {
            var sl = (ServerLevel) level;
            for (long c : newChunks) if (!chunks.contains(c)) AiCorp.TICKETS.forceChunk(sl, worldPosition, ChunkPos.getX(c), ChunkPos.getZ(c), true, true);
            for (long c : chunks) if (!newChunks.contains(c)) AiCorp.TICKETS.forceChunk(sl, worldPosition, ChunkPos.getX(c), ChunkPos.getZ(c), false, true);
            chunks.clear();
            chunks.addAll(newChunks);
        }
    }

    int pull(int need) {
        int got = 0;
        for (var p : inlets) {
            if (got >= need) break;
            if (level.getBlockEntity(p) instanceof InletBE in) got += in.energy.extractEnergy(need - got, false);
        }
        return got;
    }

    int stored() {
        int s = 0;
        for (var p : inlets) if (level.getBlockEntity(p) instanceof InletBE in) s += in.energy.getEnergyStored();
        return s;
    }

    @Override
    public void serverTick() {
        if (tick++ % 600 == 0 || seen != VERSION && tick % 10 == 0) scan();
        if (temp < 0) temp = ambient();
        float l = training.isEmpty() ? load : 1;
        demand = blades == 0 ? 0 : (int) (maxPower * (0.3f + 0.7f * l)) + coolerFe;
        got = demand > 0 ? pull(demand) : 0;
        powered = demand > 0 && got >= demand;
        heat = powered ? demand - coolerFe : 0;
        float cool = powered ? coolingCap : coolingCap * 0.1f;
        float mass = 2000 + 800 * blades;
        temp += (heat - cool) / mass - (temp - ambient()) * 0.002f;
        temp = Math.max(ambient(), temp);
        if (temp >= 105) shutdown = true;
        if (shutdown && temp < 60) shutdown = false;
        boolean on = online();
        if (getBlockState().getValue(MachineBlock.ON) != on) level.setBlockAndUpdate(worldPosition, getBlockState().setValue(MachineBlock.ON, on));
        if (tick % 10 == 0) {
            JsonObject st = null;
            for (var p : ((ServerLevel) level).players()) {
                if (p.containerMenu instanceof ControllerMenu m && m.dc == this) Net.send(p, "dc", st == null ? st = status(p) : st);
            }
        }
        if (tick % 20 == 0) {
            hist[0][histAt] = temp;
            hist[1][histAt] = training.isEmpty() ? load : 1;
            hist[2][histAt] = demand;
            histAt = (histAt + 1) % 120;
        }
        if (tick % 200 == 0) setChanged();
    }

    public JsonObject status(ServerPlayer viewer) {
        var data = AiData.get(viewer.server);
        var o = new JsonObject();
        o.addProperty("owner", owner == null ? "?" : data.ownerName(owner.toString()));
        o.addProperty("company", owner == null ? "" : data.companyName(owner.toString()));
        o.addProperty("online", online());
        o.addProperty("powered", powered);
        o.addProperty("shutdown", shutdown);
        o.addProperty("conflict", conflict);
        o.addProperty("temp", temp);
        o.addProperty("ambient", ambient());
        o.addProperty("throttle", throttle());
        o.addProperty("tflops", tflops);
        o.addProperty("eff", effTflops());
        o.addProperty("vram", vram);
        o.addProperty("usedVram", usedVram + trainVram);
        o.addProperty("ram", ram);
        o.addProperty("blades", blades);
        o.addProperty("racks", racks.size());
        o.addProperty("coolers", coolers);
        o.addProperty("cooling", coolingCap);
        o.addProperty("heat", heat);
        o.addProperty("demand", demand);
        o.addProperty("stored", stored());
        o.addProperty("inlets", inlets.size());
        o.addProperty("size", size);
        o.addProperty("maxPower", maxPower);
        o.addProperty("got", got);
        o.addProperty("coolerFe", coolerFe);
        o.addProperty("capacity", inlets.stream().mapToLong(p -> level.getBlockEntity(p) instanceof InletBE in ? in.energy.getMaxEnergyStored() : 0).sum());
        var pj = new JsonObject();
        parts.forEach(pj::addProperty);
        o.add("parts", pj);
        String[] names = {"histTemp", "histLoad", "histPower"};
        for (int k = 0; k < 3; k++) {
            var a = new JsonArray();
            for (int i = 0; i < 120; i++) a.add(hist[k][(histAt + i) % 120]);
            o.add(names[k], a);
        }
        o.addProperty("jobs", AiService.activeOn(key()));
        o.addProperty("maxJobs", maxJobs());
        o.addProperty("load", training.isEmpty() ? load : 1);
        var models = new JsonArray();
        for (var m : data.s.models.values()) if (m.dc.equals(key())) models.add(AiService.modelJson(m));
        o.add("models", models);
        var bases = new JsonArray();
        for (var b : Llama.bases()) {
            var j = new JsonObject();
            j.addProperty("id", b.id());
            j.addProperty("name", b.name());
            j.addProperty("params", b.params());
            j.addProperty("ready", Llama.downloaded(b));
            bases.add(j);
        }
        o.add("bases", bases);
        return o;
    }

    public String dataset() {
        var sb = new StringBuilder();
        for (int i = 0; i < 3; i++) {
            var s = books.getStackInSlot(i);
            var w = s.get(DataComponents.WRITTEN_BOOK_CONTENT);
            if (w != null) w.pages().forEach(p -> sb.append(p.raw().getString()).append('\n'));
            var wr = s.get(DataComponents.WRITABLE_BOOK_CONTENT);
            if (wr != null) wr.pages().forEach(p -> sb.append(p.raw()).append('\n'));
        }
        return sb.length() > 20000 ? sb.substring(0, 20000) : sb.toString();
    }

    @Override
    public Component getDisplayName() { return Component.translatable("block.aicorp.dc_controller"); }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) { return new ControllerMenu(id, inv, this); }

    @Override
    protected void saveAdditional(CompoundTag t, HolderLookup.Provider p) {
        if (owner != null) t.putUUID("owner", owner);
        t.put("books", books.serializeNBT(p));
        t.putFloat("temp", temp);
        t.putLongArray("chunks", new ArrayList<>(chunks));
    }

    @Override
    protected void loadAdditional(CompoundTag t, HolderLookup.Provider p) {
        if (t.hasUUID("owner")) owner = t.getUUID("owner");
        books.deserializeNBT(p, t.getCompound("books"));
        temp = t.contains("temp") ? t.getFloat("temp") : -1;
        for (long c : t.getLongArray("chunks")) chunks.add(c);
    }
}
