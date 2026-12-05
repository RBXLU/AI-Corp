package dev.aicorp.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

public class CoolerBlock extends Block implements DcPart {
    public final int base, fe;

    public CoolerBlock(Properties p, int base, int fe) {
        super(p);
        this.base = base;
        this.fe = fe;
    }

    public float capacity(Level level, BlockPos pos) {
        float mult = 1;
        for (var d : Direction.values()) {
            var st = level.getBlockState(pos.relative(d));
            if (st.is(Blocks.BLUE_ICE)) mult = Math.max(mult, 3f);
            else if (st.is(Blocks.PACKED_ICE)) mult = Math.max(mult, 2.5f);
            else if (st.is(Blocks.ICE) || st.is(Blocks.SNOW_BLOCK)) mult = Math.max(mult, 2f);
            else if (st.getFluidState().is(Fluids.WATER)) mult = Math.max(mult, 1.5f);
        }
        return base * mult;
    }

    @Override
    protected void onPlace(BlockState s, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(s, level, pos, old, moved);
        if (!s.is(old.getBlock())) ControllerBE.VERSION++;
    }

    @Override
    protected void onRemove(BlockState s, Level level, BlockPos pos, BlockState ns, boolean moved) {
        super.onRemove(s, level, pos, ns, moved);
        if (!s.is(ns.getBlock())) ControllerBE.VERSION++;
    }
}
