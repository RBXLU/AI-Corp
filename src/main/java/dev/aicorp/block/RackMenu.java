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
        for (int i = 0; i < 4; i++) addSlot(new SlotItemHandler(rack.blades, i, 26, 18 + i * 20));
        own = 4;
        playerInv(inv, 8, 106);
    }

    @Override
    public boolean stillValid(Player p) { return !rack.isRemoved() && p.distanceToSqr(rack.getBlockPos().getCenter()) < 64; }
}
