package dev.aicorp.block;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public abstract class BaseMenu extends AbstractContainerMenu {
    protected int own;
    public boolean showSlots = true;

    protected BaseMenu(MenuType<?> type, int id) { super(type, id); }

    protected void playerInv(Inventory inv, int x, int y) {
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(slot(inv, c + r * 9 + 9, x + c * 18, y + r * 18));
        for (int c = 0; c < 9; c++) addSlot(slot(inv, c, x + c * 18, y + 58));
    }

    Slot slot(Inventory inv, int i, int x, int y) {
        return new Slot(inv, i, x, y) {
            @Override
            public boolean isActive() { return showSlots; }
        };
    }

    @Override
    public ItemStack quickMoveStack(Player p, int i) {
        var s = slots.get(i);
        if (!s.hasItem()) return ItemStack.EMPTY;
        var st = s.getItem();
        var copy = st.copy();
        if (i < own ? !moveItemStackTo(st, own, slots.size(), true) : !moveItemStackTo(st, 0, own, false)) return ItemStack.EMPTY;
        if (st.isEmpty()) s.setByPlayer(ItemStack.EMPTY);
        else s.setChanged();
        s.onTake(p, copy);
        return copy;
    }
}
