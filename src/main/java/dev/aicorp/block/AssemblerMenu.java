package dev.aicorp.block;

import dev.aicorp.Reg;
import dev.aicorp.item.BladeStats;
import dev.aicorp.item.PartItem;
import dev.aicorp.item.PartItem.Kind;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class AssemblerMenu extends BaseMenu {
    public static final Kind[] KINDS = {Kind.CHASSIS, Kind.CPU, Kind.RAM, Kind.SSD, Kind.PSU, Kind.GPU, Kind.GPU};
    public static final int[][] POS = {{20, 20}, {48, 20}, {48, 44}, {76, 20}, {76, 44}, {104, 20}, {104, 44}};
    public final SimpleContainer in = new SimpleContainer(7) {
        @Override
        public void setChanged() { super.setChanged(); slotsChanged(this); }
    };
    final ResultContainer out = new ResultContainer();
    final ContainerLevelAccess access;

    public record Result(ItemStack stack, BladeStats stats, String error, boolean bottleneck) {}

    public AssemblerMenu(int id, Inventory inv, ContainerLevelAccess access) {
        super(Reg.ASSEMBLER_MENU.get(), id);
        this.access = access == null ? ContainerLevelAccess.NULL : access;
        for (int i = 0; i < 7; i++) {
            var k = KINDS[i];
            addSlot(new Slot(in, i, POS[i][0], POS[i][1]) {
                @Override
                public boolean mayPlace(ItemStack s) { return s.getItem() instanceof PartItem p && p.kind == k; }

                @Override
                public int getMaxStackSize() { return 1; }
            });
        }
        addSlot(new Slot(out, 0, 148, 32) {
            @Override
            public boolean mayPlace(ItemStack s) { return false; }

            @Override
            public void onTake(Player p, ItemStack s) {
                for (int i = 0; i < 7; i++) in.removeItem(i, 1);
                super.onTake(p, s);
            }
        });
        own = 7;
        playerInv(inv, 8, 114);
    }

    public static Result assemble(Container c) {
        PartItem[] p = new PartItem[7];
        for (int i = 0; i < 7; i++) p[i] = c.getItem(i).getItem() instanceof PartItem pi ? pi : null;
        for (int i = 0; i < 5; i++) if (p[i] == null) return new Result(ItemStack.EMPTY, null, "missing_" + KINDS[i].name().toLowerCase(), false);
        if (p[5] == null && p[6] == null) return new Result(ItemStack.EMPTY, null, "missing_gpu", false);
        float tf = 0;
        int vram = 0, power = 0;
        for (var x : p) if (x != null) { tf += x.tflops; vram += x.vram; power += x.power; }
        if (power > p[4].psu) return new Result(ItemStack.EMPTY, null, "psu", false);
        boolean neck = p[2].ram < vram / 2;
        if (neck) tf *= 0.75f;
        var st = new BladeStats(tf, vram, p[2].ram, power);
        var stack = new ItemStack(Reg.BLADE.get());
        stack.set(Reg.BLADE_STATS.get(), st);
        return new Result(stack, st, null, neck);
    }

    @Override
    public void slotsChanged(Container c) {
        if (c == in) out.setItem(0, assemble(in).stack());
    }

    @Override
    public ItemStack quickMoveStack(Player p, int i) {
        if (i != 7) return super.quickMoveStack(p, i);
        var s = slots.get(7);
        if (!s.hasItem()) return ItemStack.EMPTY;
        var st = s.getItem().copy();
        if (!moveItemStackTo(s.getItem(), 8, slots.size(), true)) return ItemStack.EMPTY;
        s.onTake(p, st);
        return st;
    }

    @Override
    public void removed(Player p) {
        super.removed(p);
        access.execute((l, pos) -> clearContainer(p, in));
    }

    @Override
    public boolean stillValid(Player p) { return stillValid(access, p, Reg.ASSEMBLER.get()); }
}
