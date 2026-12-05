package dev.aicorp.client;

import dev.aicorp.block.AssemblerMenu;
import dev.aicorp.item.PartItem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import static dev.aicorp.client.ClientHooks.t;
import static dev.aicorp.client.ControllerScreen.*;

public class AssemblerScreen extends AbstractContainerScreen<AssemblerMenu> {
    public AssemblerScreen(AssemblerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageHeight = 196;
        inventoryLabelY = 104;
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos;
        g.fill(x - 1, y - 1, x + imageWidth + 1, y + imageHeight + 1, LINE);
        g.fill(x, y, x + imageWidth, y + imageHeight, BG);
        g.fill(x + 4, y + 14, x + imageWidth - 4, y + 64, PANEL);
        g.fill(x + 4, y + 66, x + imageWidth - 4, y + 100, PANEL);
        for (var s : menu.slots) slot(g, x + s.x, y + s.y, s.index == 7 ? 0xFF1E3A8A : 0xFF3A3D48);
        g.fill(x + 126, y + 39, x + 142, y + 41, MUTED);
        g.fill(x + 138, y + 36, x + 141, y + 44, MUTED);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 8, 4, TEXT, false);
        g.drawString(font, playerInventoryTitle, 8, inventoryLabelY, MUTED, false);
        for (int i = 0; i < 7; i++) {
            var s = menu.slots.get(i);
            if (!s.hasItem()) g.drawString(font, t("slot_" + AssemblerMenu.KINDS[i].name().toLowerCase()), s.x + 1, s.y + 5, 0xFF6B7280, false);
        }
        int power = 0, vram = 0, ram = 0, psu = 0;
        for (int i = 0; i < 7; i++) if (menu.in.getItem(i).getItem() instanceof PartItem p) {
            power += p.power;
            vram += p.vram;
            ram += p.ram;
            psu += p.psu;
        }
        var r = AssemblerMenu.assemble(menu.in);
        var line = r.error() != null ? t("asm_" + r.error()) : String.format("%s TFLOPS · %d GB VRAM", fmt(r.stats().tflops()), r.stats().vram());
        g.drawString(font, font.plainSubstrByWidth(line, 160), 8, 69, r.error() != null ? AMBER : GREEN, false);
        g.drawString(font, t("asm_power", power, psu), 8, 80, MUTED, false);
        bar(g, 118, 83, 50, psu > 0 ? power / (float) psu : power > 0 ? 1 : 0, psu > 0 && power <= psu ? GREEN : RED);
        g.drawString(font, t("asm_ram", ram, vram / 2), 8, 90, MUTED, false);
        bar(g, 118, 93, 50, vram > 0 ? ram / (vram / 2f) : ram > 0 ? 1 : 0, ram >= vram / 2 ? GREEN : AMBER);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
    }
}
