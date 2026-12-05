package dev.aicorp.client;

import dev.aicorp.block.RackMenu;
import dev.aicorp.item.BladeItem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import static dev.aicorp.client.ClientHooks.t;
import static dev.aicorp.client.ControllerScreen.*;

public class RackScreen extends AbstractContainerScreen<RackMenu> {
    public RackScreen(RackMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = menu.rack.size > 4 ? 256 : 196;
        imageHeight = 188;
        inventoryLabelY = 97;
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos;
        g.fill(x - 1, y - 1, x + imageWidth + 1, y + imageHeight + 1, LINE);
        g.fill(x, y, x + imageWidth, y + imageHeight, BG);
        g.fill(x + 4, y + 14, x + imageWidth - 4, y + 96, PANEL);
        for (var s : menu.slots) slot(g, x + s.x, y + s.y, s.index < menu.rack.size ? PANEL2 : 0xFF3A3D48);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 8, 4, TEXT, false);
        g.drawString(font, playerInventoryTitle, 8, inventoryLabelY, MUTED, false);
        float tf = 0;
        int vram = 0, power = 0;
        for (int i = 0; i < menu.rack.size; i++) {
            var s = menu.slots.get(i);
            var st = BladeItem.stats(s.getItem());
            int tx = s.x + 20, w = menu.rack.size > 4 ? 96 : 140;
            g.fill(tx - 2, s.y + 1, tx, s.y + 15, st == null ? LINE : GREEN);
            if (st == null) {
                g.drawString(font, t("empty_bay"), tx + 2, s.y + 4, 0xFF6B7280, false);
                continue;
            }
            tf += st.tflops();
            vram += st.vram();
            power += st.power();
            g.drawString(font, font.plainSubstrByWidth(fmt(st.tflops()) + " TF · " + st.vram() + " GB", w), tx + 2, s.y, TEXT, false);
            g.drawString(font, st.power() + " FE/t", tx + 2, s.y + 9, MUTED, false);
        }
        var sum = fmt(tf) + " TF · " + vram + " GB · " + power + " FE/t";
        g.drawString(font, sum, imageWidth - 8 - font.width(sum), inventoryLabelY, MUTED, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
    }
}
