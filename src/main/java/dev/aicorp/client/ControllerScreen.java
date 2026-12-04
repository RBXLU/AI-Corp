package dev.aicorp.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.aicorp.Net;
import dev.aicorp.block.ControllerMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.lwjgl.glfw.GLFW;

import static dev.aicorp.client.BrowserScreen.*;
import static dev.aicorp.client.ClientHooks.t;

public class ControllerScreen extends AbstractContainerScreen<ControllerMenu> implements ClientHooks.Listener {
    JsonObject st;
    EditBox name, prompt;
    Button base, epochs;
    int baseIdx = 1, ep = 2;

    public ControllerScreen(ControllerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 340;
        imageHeight = 226;
        inventoryLabelX = 174;
        inventoryLabelY = 138;
    }

    @Override
    protected void init() {
        super.init();
        int x = leftPos + 176, y = topPos;
        name = addRenderableWidget(new EditBox(font, x, y + 19, 156, 14, Component.literal("name")));
        name.setMaxLength(24);
        name.setHint(Component.literal(t("model_name")));
        base = addRenderableWidget(Button.builder(Component.empty(), b -> { baseIdx++; refresh(); }).bounds(x, y + 36, 156, 16).build());
        epochs = addRenderableWidget(Button.builder(Component.empty(), b -> { ep = ep % 10 + 1; refresh(); }).bounds(x, y + 67, 70, 16).build());
        prompt = addRenderableWidget(new EditBox(font, x, y + 88, 156, 14, Component.literal("prompt")));
        prompt.setMaxLength(1000);
        prompt.setHint(Component.literal(t("system_prompt")));
        addRenderableWidget(Button.builder(Component.literal(t("train")), b -> {
            var a = new JsonObject();
            a.addProperty("pos", menu.dc.getBlockPos().asLong());
            a.addProperty("name", name.getValue());
            a.addProperty("base", baseId());
            a.addProperty("prompt", prompt.getValue());
            a.addProperty("epochs", ep);
            Net.action("train", a);
        }).bounds(x + 78, y + 116, 78, 18).build());
        refresh();
    }

    JsonArray bases() { return st == null ? new JsonArray() : st.getAsJsonArray("bases"); }

    String baseId() { var b = bases(); return b.isEmpty() ? "" : b.get(baseIdx % b.size()).getAsJsonObject().get("id").getAsString(); }

    void refresh() {
        var b = bases();
        base.setMessage(Component.literal(b.isEmpty() ? "…" : b.get(baseIdx % b.size()).getAsJsonObject().get("name").getAsString() + " ▼"));
        epochs.setMessage(Component.literal(t("epochs", ep)));
    }

    @Override
    public void onData(String channel, JsonObject d) {
        if (channel.equals("dc")) { st = d; refresh(); }
        if (channel.equals("toast")) minecraft.gui.setOverlayMessage(Component.translatable("aicorp.toast." + d.get("msg").getAsString()), false);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF1E1F26);
        g.fill(x + 4, y + 4, x + 168, y + 100, 0xFF111217);
        g.fill(x + 4, y + 102, x + 168, y + 222, 0xFF111217);
        g.fill(x + 172, y + 4, x + 336, y + 136, 0xFF15171E);
        for (var s : menu.slots) slot(g, x + s.x, y + s.y, 0xFF3A3D48);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFFAAAAAA, false);
        g.drawString(font, t("train_title"), 176, 8, 0xFFFFFFFF, false);
        g.drawString(font, t("dataset"), 176, 107, 0xFFAAAAAA, false);
        if (st == null) { g.drawString(font, t("loading"), 8, 8, 0xFFAAAAAA, false); return; }
        var b = bases();
        if (!b.isEmpty()) {
            var bo = b.get(baseIdx % b.size()).getAsJsonObject();
            double p = bo.get("params").getAsDouble();
            int tv = p < 0.05 ? 0 : (int) Math.ceil(p * 8 + 2), rv = p < 0.05 ? 0 : (int) Math.ceil(p * 2 + 1);
            g.drawString(font, t("base_info", p, tv, rv), 176, 56, 0xFF9CA3AF, false);
            g.drawString(font, bo.get("ready").getAsBoolean() ? t("weights_ready") : t("weights_download"), 252, 71, bo.get("ready").getAsBoolean() ? 0xFF22C55E : 0xFFF59E0B, false);
        }
        boolean on = st.get("online").getAsBoolean();
        String reason = on ? "ONLINE" : st.get("conflict").getAsBoolean() ? t("dc_conflict") : st.get("shutdown").getAsBoolean() ? t("dc_overheat")
                : st.get("blades").getAsInt() == 0 ? t("dc_no_servers") : t("dc_no_power");
        int y = 8;
        g.drawString(font, reason, 8, y, on ? 0xFF22C55E : 0xFFEF4444, false);
        g.drawString(font, st.get("company").getAsString(), 8 + font.width(reason) + 6, y, 0xFF9CA3AF, false);
        y += 11;
        float temp = st.get("temp").getAsFloat();
        int tc = temp > 95 ? 0xFFEF4444 : temp > 80 ? 0xFFF59E0B : 0xFF38BDF8;
        g.drawString(font, t("temp", Math.round(temp), Math.round(st.get("ambient").getAsFloat())), 8, y, tc, false);
        bar(g, 8, y + 9, 156, Math.min(1, temp / 110f), tc);
        y += 14;
        g.drawString(font, t("power", st.get("demand").getAsInt(), st.get("stored").getAsInt() / 1000), 8, y, st.get("powered").getAsBoolean() ? 0xFFE5E7EB : 0xFFEF4444, false);
        y += 10;
        g.drawString(font, t("compute", Math.round(st.get("eff").getAsFloat()), Math.round(st.get("tflops").getAsFloat()), Math.round(st.get("throttle").getAsFloat() * 100)), 8, y, 0xFFE5E7EB, false);
        y += 10;
        g.drawString(font, t("vram", st.get("usedVram").getAsInt(), st.get("vram").getAsInt(), st.get("ram").getAsInt()), 8, y, 0xFFE5E7EB, false);
        y += 10;
        g.drawString(font, t("hardware", st.get("blades").getAsInt(), st.get("racks").getAsInt(), st.get("inlets").getAsInt(), st.get("size").getAsInt()), 8, y, 0xFF9CA3AF, false);
        y += 10;
        g.drawString(font, t("cooling", Math.round(st.get("cooling").getAsFloat()), st.get("coolers").getAsInt(), Math.round(st.get("heat").getAsFloat())), 8, y,
                st.get("cooling").getAsFloat() >= st.get("heat").getAsFloat() ? 0xFF38BDF8 : 0xFFF59E0B, false);
        y += 10;
        float load = st.get("load").getAsFloat();
        g.drawString(font, t("load", Math.round(load * 100)), 8, y, 0xFFE5E7EB, false);
        bar(g, 8, y + 9, 156, load, load > 0.8 ? 0xFFEF4444 : 0xFF22C55E);
        y = 106;
        g.drawString(font, t("hosted"), 8, y, 0xFFFFFFFF, false);
        y += 12;
        for (var e : st.getAsJsonArray("models")) {
            if (y > 210) break;
            var m = e.getAsJsonObject();
            var state = m.get("state").getAsString();
            var s = state.equals("READY") ? m.get("status").getAsString() : state;
            g.drawString(font, m.get("name").getAsString(), 8, y, 0xFFE5E7EB, false);
            var label = BrowserScreen.status(s) + (state.matches("TRAINING|DOWNLOADING") ? String.format(" %.0f%%", m.get("progress").getAsDouble() * 100) : "");
            g.drawString(font, label, 164 - font.width(label), y, statusColor(s), false);
            y += 10;
            if (state.equals("TRAINING") || state.equals("DOWNLOADING")) {
                bar(g, 8, y, 156, (float) m.get("progress").getAsDouble(), 0xFFA855F7);
                y += 4;
                var loss = m.getAsJsonArray("loss");
                if (state.equals("TRAINING") && loss.size() > 1 && y < 200) {
                    g.fill(8, y, 164, y + 18, 0xFF0B0C10);
                    for (int i = 0; i < loss.size(); i++) {
                        int lx = 8 + i * 156 / 51, ly = y + 17 - (int) Math.min(17, loss.get(i).getAsFloat() / 4.6f * 17);
                        g.fill(lx, ly, lx + 2, ly + 1, 0xFFF472B6);
                    }
                    g.drawString(font, String.format("loss %.2f", loss.get(loss.size() - 1).getAsFloat()), 120, y + 2, 0xFFF472B6, false);
                    y += 20;
                }
            }
        }
    }

    static void slot(GuiGraphics g, int x, int y, int color) {
        g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF0B0C10);
        g.fill(x, y, x + 16, y + 16, color);
    }

    static void bar(GuiGraphics g, int x, int y, int w, float v, int color) {
        g.fill(x, y, x + w, y + 3, 0xFF2A2C35);
        g.fill(x, y, x + (int) (w * Math.max(0, Math.min(1, v))), y + 3, color);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key != GLFW.GLFW_KEY_ESCAPE && (name.isFocused() || prompt.isFocused())) {
            (name.isFocused() ? name : prompt).keyPressed(key, scan, mods);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
}
