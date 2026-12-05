package dev.aicorp.block;

import dev.aicorp.Reg;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.ItemStackHandler;

public class GeneratorBE extends BlockEntity implements MachineBlock.Ticking, MachineBlock.Clickable, MachineBlock.ItemClickable, MachineBlock.HasItems {
    public final int rate, speed, push;
    public final Battery energy;
    public final ItemStackHandler fuel = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack s) { return s.getBurnTime(RecipeType.SMELTING) > 0; }

        @Override
        protected void onContentsChanged(int slot) { setChanged(); }
    };
    int burn, burnMax;

    public GeneratorBE(BlockPos pos, BlockState s) {
        super(Reg.GENERATOR_BE.get(), pos, s);
        boolean big = s.is(Reg.TURBINE.get());
        rate = big ? 2400 : 120;
        speed = big ? 10 : 1;
        push = big ? 100_000 : 4000;
        energy = new Battery(rate * 400, 0, push);
    }

    public ItemStackHandler items() { return fuel; }

    @Override
    public void serverTick() {
        if (burn <= 0 && energy.getEnergyStored() < energy.getMaxEnergyStored()) {
            var s = fuel.getStackInSlot(0);
            int t = s.getBurnTime(RecipeType.SMELTING);
            if (t > 0) {
                burn = burnMax = t;
                var rem = s.getCraftingRemainingItem();
                fuel.extractItem(0, 1, false);
                if (!rem.isEmpty() && fuel.getStackInSlot(0).isEmpty()) fuel.setStackInSlot(0, rem);
            }
        }
        boolean on = burn > 0;
        if (on) {
            burn -= speed;
            energy.set(Math.min(energy.getMaxEnergyStored(), energy.getEnergyStored() + rate));
            setChanged();
        }
        if (getBlockState().getValue(MachineBlock.ON) != on) level.setBlockAndUpdate(worldPosition, getBlockState().setValue(MachineBlock.ON, on));
        for (var d : Direction.values()) {
            if (energy.getEnergyStored() <= 0) break;
            var cap = level.getCapability(Capabilities.EnergyStorage.BLOCK, worldPosition.relative(d), d.getOpposite());
            if (cap != null && cap.canReceive()) energy.set(energy.getEnergyStored() - cap.receiveEnergy(Math.min(push, energy.getEnergyStored()), false));
        }
    }

    @Override
    public boolean useItem(ServerPlayer p, ItemStack stack) {
        if (!fuel.isItemValid(0, stack)) return false;
        var left = fuel.insertItem(0, stack.copy(), false);
        p.setItemInHand(p.getUsedItemHand(), left);
        return true;
    }

    @Override
    public void click(ServerPlayer p) {
        var f = fuel.getStackInSlot(0);
        p.displayClientMessage(MachineBlock.msg("generator", burn > 0 ? rate : 0, energy.getEnergyStored(), f.getCount(), f.getHoverName()), true);
    }

    @Override
    protected void saveAdditional(CompoundTag t, HolderLookup.Provider p) {
        t.put("energy", energy.serializeNBT(p));
        t.put("fuel", fuel.serializeNBT(p));
        t.putInt("burn", burn);
        t.putInt("burnMax", burnMax);
    }

    @Override
    protected void loadAdditional(CompoundTag t, HolderLookup.Provider p) {
        if (t.contains("energy")) energy.deserializeNBT(p, t.get("energy"));
        fuel.deserializeNBT(p, t.getCompound("fuel"));
        burn = t.getInt("burn");
        burnMax = t.getInt("burnMax");
    }
}
