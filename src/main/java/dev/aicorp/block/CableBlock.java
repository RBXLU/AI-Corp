package dev.aicorp.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

public class CableBlock extends PipeBlock implements DcPart {
    public static final MapCodec<CableBlock> CODEC = simpleCodec(CableBlock::new);

    public CableBlock(Properties p) {
        super(0.1875f, p);
        var s = stateDefinition.any();
        for (var prop : PROPERTY_BY_DIRECTION.values()) s = s.setValue(prop, false);
        registerDefaultState(s);
    }

    @Override
    protected MapCodec<? extends PipeBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(NORTH, EAST, SOUTH, WEST, UP, DOWN);
    }

    BlockState connect(BlockGetter level, BlockPos pos, BlockState s) {
        for (var d : Direction.values()) s = s.setValue(PROPERTY_BY_DIRECTION.get(d), level.getBlockState(pos.relative(d)).getBlock() instanceof DcPart);
        return s;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return connect(ctx.getLevel(), ctx.getClickedPos(), defaultBlockState());
    }

    @Override
    protected BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor level, BlockPos pos, BlockPos np) {
        return s.setValue(PROPERTY_BY_DIRECTION.get(d), n.getBlock() instanceof DcPart);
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
