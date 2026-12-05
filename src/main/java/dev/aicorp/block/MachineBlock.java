package dev.aicorp.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.function.Supplier;

public class MachineBlock extends BaseEntityBlock implements DcPart {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty ON = BooleanProperty.create("on");
    private final Supplier<? extends BlockEntityType<?>> type;
    private final MapCodec<MachineBlock> codec = MapCodec.unit(this);

    public interface Ticking { void serverTick(); }
    public interface Owned { void setOwner(java.util.UUID id); }
    public interface HasItems { IItemHandler items(); }
    public interface Clickable { void click(ServerPlayer p); }
    public interface ItemClickable { boolean useItem(ServerPlayer p, ItemStack stack); }

    public MachineBlock(Properties p, Supplier<? extends BlockEntityType<?>> type) {
        super(p);
        this.type = type;
        registerDefaultState(stateDefinition.any().setValue(ON, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return codec; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, ON); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return type.get().create(pos, state); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> t) {
        return level.isClientSide ? null : (l, p, st, be) -> { if (be instanceof Ticking tk) tk.serverTick(); };
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState s, LivingEntity by, ItemStack stack) {
        if (by instanceof Player p && level.getBlockEntity(pos) instanceof Owned o) o.setOwner(p.getUUID());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState s, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ItemClickable ic)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        return ic.useItem((ServerPlayer) p, stack) ? ItemInteractionResult.CONSUME : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player p, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        var be = level.getBlockEntity(pos);
        if (be instanceof MenuProvider mp) p.openMenu(mp, pos);
        else if (be instanceof Clickable c) c.click((ServerPlayer) p);
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onPlace(BlockState s, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(s, level, pos, old, moved);
        if (!s.is(old.getBlock())) ControllerBE.VERSION++;
    }

    @Override
    protected void onRemove(BlockState s, Level level, BlockPos pos, BlockState ns, boolean moved) {
        if (!s.is(ns.getBlock())) ControllerBE.VERSION++;
        if (!s.is(ns.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof ControllerBE c) c.release();
        if (!s.is(ns.getBlock()) && level.getBlockEntity(pos) instanceof HasItems h) {
            for (int i = 0; i < h.items().getSlots(); i++) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), h.items().getStackInSlot(i));
        }
        super.onRemove(s, level, pos, ns, moved);
    }

    public static Component msg(String key, Object... args) { return Component.translatable("aicorp.msg." + key, args); }
}
