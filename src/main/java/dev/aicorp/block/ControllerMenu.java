package dev.aicorp.block;

import dev.aicorp.Reg;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.items.SlotItemHandler;

public class ControllerMenu extends BaseMenu {
    public final ControllerBE dc;

    public ControllerMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, (ControllerBE) inv.player.level().getBlockEntity(buf.readBlockPos()));
    }

    public ControllerMenu(int id, Inventory inv, ControllerBE dc) {
        super(Reg.CONTROLLER_MENU.get(), id);
        this.dc = dc;
        for (int i = 0; i < 3; i++) addSlot(new SlotItemHandler(dc.books, i, 177 + i * 18, 62) {
            @Override
            public boolean isActive() { return showSlots; }
        });
        own = 3;
        playerInv(inv, 173, 144);
    }

    @Override
    public boolean stillValid(Player p) { return !dc.isRemoved() && p.distanceToSqr(dc.getBlockPos().getCenter()) < 64; }
}
