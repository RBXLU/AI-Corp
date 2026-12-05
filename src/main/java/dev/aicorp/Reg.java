package dev.aicorp;

import dev.aicorp.block.*;
import dev.aicorp.item.*;
import dev.aicorp.item.PartItem.Kind;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class Reg {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(AiCorp.ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AiCorp.ID);
    static final DeferredRegister<BlockEntityType<?>> BE = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, AiCorp.ID);
    static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, AiCorp.ID);
    static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, AiCorp.ID);
    static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, AiCorp.ID);

    static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().strength(3f, 6f).sound(SoundType.METAL).requiresCorrectToolForDrops();
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ControllerBE>> CONTROLLER_BE = be("controller", ControllerBE::new, () -> Reg.CONTROLLER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RackBE>> RACK_BE = be("server_rack", RackBE::new, () -> Reg.RACK, () -> Reg.CABINET);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<InletBE>> INLET_BE = be("power_inlet", InletBE::new, () -> Reg.INLET, () -> Reg.SUBSTATION);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GeneratorBE>> GENERATOR_BE = be("generator", GeneratorBE::new, () -> Reg.GENERATOR, () -> Reg.TURBINE);

    public static final DeferredHolder<Block, MachineBlock> CONTROLLER = block("dc_controller", () -> new MachineBlock(metal().lightLevel(s -> s.getValue(MachineBlock.ON) ? 7 : 0), CONTROLLER_BE));
    public static final DeferredHolder<Block, MachineBlock> RACK = block("server_rack", () -> new MachineBlock(metal().noOcclusion(), RACK_BE));
    public static final DeferredHolder<Block, MachineBlock> INLET = block("power_inlet", () -> new MachineBlock(metal(), INLET_BE));
    public static final DeferredHolder<Block, MachineBlock> GENERATOR = block("generator", () -> new MachineBlock(metal().lightLevel(s -> s.getValue(MachineBlock.ON) ? 12 : 0), GENERATOR_BE));
    public static final DeferredHolder<Block, CoolerBlock> COOLER = block("cooling_unit", () -> new CoolerBlock(metal(), 150, 20));
    public static final DeferredHolder<Block, MachineBlock> CABINET = block("server_cabinet", () -> new MachineBlock(metal().noOcclusion(), RACK_BE));
    public static final DeferredHolder<Block, CoolerBlock> TOWER = block("cooling_tower", () -> new CoolerBlock(metal(), 1200, 150));
    public static final DeferredHolder<Block, MachineBlock> SUBSTATION = block("substation", () -> new MachineBlock(metal(), INLET_BE));
    public static final DeferredHolder<Block, MachineBlock> TURBINE = block("gas_turbine", () -> new MachineBlock(metal().lightLevel(s -> s.getValue(MachineBlock.ON) ? 13 : 0), GENERATOR_BE));
    public static final DeferredHolder<Block, CableBlock> CABLE = block("network_cable", () -> new CableBlock(BlockBehaviour.Properties.of().strength(0.5f).sound(SoundType.WOOL)));
    public static final DeferredHolder<Block, AssemblerBlock> ASSEMBLER = block("server_assembler", () -> new AssemblerBlock(metal()));

    public static final DeferredItem<Item> WAFER = ITEMS.registerSimpleItem("silicon_wafer");
    public static final DeferredItem<Item> CHASSIS = part("server_chassis", Kind.CHASSIS, 0, 0, 0, 0, 0);
    public static final DeferredItem<Item> CPU_BASIC = part("cpu_core8", Kind.CPU, 1, 0, 0, 15, 0);
    public static final DeferredItem<Item> CPU_PRO = part("cpu_core64", Kind.CPU, 3, 0, 0, 35, 0);
    public static final DeferredItem<Item> GPU_1 = part("gpu_tx100", Kind.GPU, 15, 8, 0, 40, 0);
    public static final DeferredItem<Item> GPU_2 = part("gpu_tx400", Kind.GPU, 60, 24, 0, 90, 0);
    public static final DeferredItem<Item> GPU_3 = part("gpu_tx900", Kind.GPU, 200, 80, 0, 200, 0);
    public static final DeferredItem<Item> RAM_16 = part("ram_16", Kind.RAM, 0, 0, 16, 4, 0);
    public static final DeferredItem<Item> RAM_64 = part("ram_64", Kind.RAM, 0, 0, 64, 8, 0);
    public static final DeferredItem<Item> SSD = part("ssd", Kind.SSD, 0, 0, 0, 2, 0);
    public static final DeferredItem<Item> PSU_1 = part("psu_800", Kind.PSU, 0, 0, 0, 0, 200);
    public static final DeferredItem<Item> PSU_2 = part("psu_2000", Kind.PSU, 0, 0, 0, 0, 600);
    public static final DeferredItem<Item> BLADE = ITEMS.register("server_blade", BladeItem::new);
    public static final DeferredItem<Item> LAPTOP = ITEMS.register("laptop", LaptopItem::new);

    public static final DeferredHolder<MenuType<?>, MenuType<ControllerMenu>> CONTROLLER_MENU = MENUS.register("controller", () -> IMenuTypeExtension.create(ControllerMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<RackMenu>> RACK_MENU = MENUS.register("rack", () -> IMenuTypeExtension.create(RackMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<AssemblerMenu>> ASSEMBLER_MENU = MENUS.register("assembler", () -> IMenuTypeExtension.create((id, inv, buf) -> new AssemblerMenu(id, inv, null)));

    public static final DeferredHolder<net.minecraft.core.component.DataComponentType<?>, net.minecraft.core.component.DataComponentType<BladeStats>> BLADE_STATS =
            COMPONENTS.registerComponentType("blade_stats", b -> b.persistent(BladeStats.CODEC).networkSynchronized(BladeStats.STREAM));

    static {
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.aicorp"))
                .icon(() -> new ItemStack(RACK.get()))
                .displayItems((p, out) -> ITEMS.getEntries().forEach(i -> out.accept(i.get())))
                .build());
    }

    static <T extends Block> DeferredHolder<Block, T> block(String name, Supplier<T> s) {
        var b = BLOCKS.register(name, s);
        ITEMS.register(name, () -> new BlockItem(b.get(), new Item.Properties()));
        return b;
    }

    @SafeVarargs
    static <T extends net.minecraft.world.level.block.entity.BlockEntity> DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> be(
            String name, BlockEntityType.BlockEntitySupplier<T> f, Supplier<Supplier<? extends Block>>... blocks) {
        return BE.register(name, () -> BlockEntityType.Builder.of(f, java.util.Arrays.stream(blocks).map(b -> b.get().get()).toArray(Block[]::new)).build(null));
    }

    static DeferredItem<Item> part(String name, Kind k, float tf, int vram, int ram, int power, int psu) {
        return ITEMS.register(name, () -> new PartItem(k, tf, vram, ram, power, psu));
    }

    static void init(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BE.register(bus);
        MENUS.register(bus);
        COMPONENTS.register(bus);
        TABS.register(bus);
    }
}
