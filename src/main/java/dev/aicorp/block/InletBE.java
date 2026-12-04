package dev.aicorp.block;

import dev.aicorp.Reg;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class InletBE extends BlockEntity implements MachineBlock.Clickable {
    public final Battery energy = new Battery(500_000, 10_000, 10_000) {
        @Override
        public int receiveEnergy(int max, boolean sim) {
            int r = super.receiveEnergy(max, sim);
            if (r > 0 && !sim) setChanged();
            return r;
        }
    };

    public InletBE(BlockPos pos, BlockState s) { super(Reg.INLET_BE.get(), pos, s); }

    @Override
    public void click(ServerPlayer p) {
        p.displayClientMessage(MachineBlock.msg("inlet", energy.getEnergyStored(), energy.getMaxEnergyStored()), true);
    }

    @Override
    protected void saveAdditional(CompoundTag t, HolderLookup.Provider p) { t.put("energy", energy.serializeNBT(p)); }

    @Override
    protected void loadAdditional(CompoundTag t, HolderLookup.Provider p) { if (t.contains("energy")) energy.deserializeNBT(p, t.get("energy")); }
}
