package dev.aicorp.block;

import dev.aicorp.Reg;
import dev.aicorp.item.BladeItem;
import dev.aicorp.item.BladeStats;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.List;

public class RackBE extends BlockEntity implements MenuProvider, MachineBlock.HasItems {
    public final ItemStackHandler blades = new ItemStackHandler(4) {
        @Override
        public boolean isItemValid(int slot, ItemStack s) { return BladeItem.stats(s) != null; }

        @Override
        public int getSlotLimit(int slot) { return 1; }

        @Override
        protected void onContentsChanged(int slot) { setChanged(); }
    };

    public RackBE(BlockPos pos, BlockState s) { super(Reg.RACK_BE.get(), pos, s); }

    public ItemStackHandler items() { return blades; }

    public List<BladeStats> stats() {
        var l = new ArrayList<BladeStats>();
        for (int i = 0; i < 4; i++) {
            var st = BladeItem.stats(blades.getStackInSlot(i));
            if (st != null) l.add(st);
        }
        return l;
    }

    @Override
    public Component getDisplayName() { return Component.translatable("block.aicorp.server_rack"); }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) { return new RackMenu(id, inv, this); }

    @Override
    protected void saveAdditional(CompoundTag t, HolderLookup.Provider p) { t.put("blades", blades.serializeNBT(p)); }

    @Override
    protected void loadAdditional(CompoundTag t, HolderLookup.Provider p) { blades.deserializeNBT(p, t.getCompound("blades")); }
}
