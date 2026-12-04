package dev.aicorp.client;

import dev.aicorp.block.RackMenu;
import dev.aicorp.item.BladeItem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import static dev.aicorp.client.ClientHooks.t;

public class RackScreen extends AbstractContainerScreen<RackMenu> {
    public RackScreen(RackMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageHeight = 188;
        inventoryLabelY = 95;
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF1E1F26);
        g.fill(x + 20, y + 14, x + 168, y + 98, 0xFF111217);
        for (var s : menu.slots) ControllerScreen.slot(g, x + s.x, y + s.y, 0xFF3A3D48);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 8, 4, 0xFFFFFFFF, false);
        g.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0xFFAAAAAA, false);
        for (int i = 0; i < 4; i++) {
            var st = BladeItem.stats(menu.rack.blades.getStackInSlot(i));
            int y = 18 + i * 20;
            g.fill(160, y + 6, 164, y + 10, st == null ? 0xFF444444 : 0xFF22C55E);
            g.drawString(font, st == null ? t("empty_bay") : String.format("%.0f TF · %d GB · %d FE/t", st.tflops(), st.vram(), st.power()), 46, y + 5, st == null ? 0xFF6B7280 : 0xFFE5E7EB, false);
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
    }
}
