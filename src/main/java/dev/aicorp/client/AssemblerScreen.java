package dev.aicorp.client;

import dev.aicorp.block.AssemblerMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import static dev.aicorp.client.ClientHooks.t;

public class AssemblerScreen extends AbstractContainerScreen<AssemblerMenu> {
    public AssemblerScreen(AssemblerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        inventoryLabelY = 1000;
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF1E1F26);
        for (var s : menu.slots) ControllerScreen.slot(g, x + s.x, y + s.y, s.index == 7 ? 0xFF2563EB : 0xFF3A3D48);
        g.fill(x + 126, y + 39, x + 142, y + 41, 0xFF9CA3AF);
        g.fill(x + 138, y + 36, x + 141, y + 44, 0xFF9CA3AF);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 8, 4, 0xFFFFFFFF, false);
        for (int i = 0; i < 7; i++) {
            var s = menu.slots.get(i);
            if (!s.hasItem()) g.drawString(font, t("slot_" + AssemblerMenu.KINDS[i].name().toLowerCase()), s.x + 1, s.y + 5, 0xFF6B7280, false);
        }
        var r = AssemblerMenu.assemble(menu.in);
        String line = r.error() != null ? t("asm_" + r.error()) : String.format("%.0f TFLOPS · %d GB VRAM · %d FE/t", r.stats().tflops(), r.stats().vram(), r.stats().power());
        g.drawString(font, line, 8, 66, r.error() != null ? 0xFFF59E0B : 0xFF22C55E, false);
        if (r.bottleneck()) g.drawString(font, t("asm_bottleneck"), 8, 75, 0xFFF59E0B, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
    }
}
