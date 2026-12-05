package dev.aicorp.block;

import dev.aicorp.Reg;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.items.SlotItemHandler;

public class RackMenu extends BaseMenu {
    public final RackBE rack;

    public RackMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, (RackBE) inv.player.level().getBlockEntity(buf.readBlockPos()));
    }

    public RackMenu(int id, Inventory inv, RackBE rack) {
        super(Reg.RACK_MENU.get(), id);
        this.rack = rack;
        for (int i = 0; i < rack.size; i++) addSlot(new SlotItemHandler(rack.blades, i, rack.size > 4 ? 8 + i / 4 * 124 : 26, 18 + i % 4 * 20));
        own = rack.size;
        playerInv(inv, rack.size > 4 ? 48 : 18, 106);
    }

    @Override
    public boolean stillValid(Player p) { return !rack.isRemoved() && p.distanceToSqr(rack.getBlockPos().getCenter()) < 64; }
}
