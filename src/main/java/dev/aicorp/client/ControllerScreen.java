package dev.aicorp.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.aicorp.Net;
import dev.aicorp.Reg;
import dev.aicorp.block.ControllerMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

import static dev.aicorp.client.BrowserScreen.statusColor;
import static dev.aicorp.client.ClientHooks.t;

public class ControllerScreen extends AbstractContainerScreen<ControllerMenu> implements ClientHooks.Listener {
    static final int BG = 0xFF14161C, PANEL = 0xFF1C1F27, PANEL2 = 0xFF252935, LINE = 0xFF2E3340, TEXT = 0xFFE5E7EB, MUTED = 0xFF9CA3AF,
            BLUE = 0xFF3B82F6, GREEN = 0xFF22C55E, AMBER = 0xFFF59E0B, RED = 0xFFEF4444, CYAN = 0xFF38BDF8, PURPLE = 0xFFA855F7;
    static final String[] TABS = {"overview", "hardware", "models", "train"};
    static int tab;
    JsonObject st;
    EditBox name, prompt;
    Button base, epochs;
    final List<AbstractWidget> form = new ArrayList<>();
    int baseIdx = 1, ep = 2, scroll;

    public ControllerScreen(ControllerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 340;
        imageHeight = 226;
        inventoryLabelX = 174;
        inventoryLabelY = 134;
    }

    @Override
    protected void init() {
        super.init();
        form.clear();
        int x = leftPos + 8, y = topPos;
        name = add(new EditBox(font, x, y + 60, 156, 14, Component.literal("name")));
        name.setMaxLength(24);
        name.setHint(Component.literal(t("model_name")));
        base = add(Button.builder(Component.empty(), b -> { baseIdx++; refresh(); }).bounds(x, y + 78, 156, 16).build());
        epochs = add(Button.builder(Component.empty(), b -> { ep = ep % 10 + 1; refresh(); }).bounds(x, y + 108, 70, 16).build());
        prompt = add(new EditBox(font, x, y + 130, 156, 14, Component.literal("prompt")));
        prompt.setMaxLength(1000);
        prompt.setHint(Component.literal(t("system_prompt")));
        add(Button.builder(Component.literal(t("train")), b -> {
            var a = new JsonObject();
            a.addProperty("pos", menu.dc.getBlockPos().asLong());
            a.addProperty("name", name.getValue());
            a.addProperty("base", baseId());
            a.addProperty("prompt", prompt.getValue());
            a.addProperty("epochs", ep);
            Net.action("train", a);
        }).bounds(x, y + 152, 156, 20).build());
        setTab(tab);
        refresh();
    }

    <T extends AbstractWidget> T add(T w) {
        form.add(w);
        return addRenderableWidget(w);
    }

    void setTab(int i) {
        tab = i;
        scroll = 0;
        menu.showSlots = i == 3;
        form.forEach(w -> w.visible = i == 3);
        if (i != 3) setFocused(null);
    }

    JsonArray bases() { return st == null ? new JsonArray() : st.getAsJsonArray("bases"); }

    JsonObject curBase() { var b = bases(); return b.isEmpty() ? null : b.get(baseIdx % b.size()).getAsJsonObject(); }

    String baseId() { var b = curBase(); return b == null ? "" : b.get("id").getAsString(); }

    void refresh() {
        var b = curBase();
        base.setMessage(Component.literal(b == null ? "…" : b.get("name").getAsString() + " ▼"));
        epochs.setMessage(Component.literal(t("epochs", ep)));
    }

    @Override
    public void onData(String channel, JsonObject d) {
        if (channel.equals("dc")) { st = d; refresh(); }
        if (channel.equals("toast")) minecraft.gui.setOverlayMessage(Component.translatable("aicorp.toast." + d.get("msg").getAsString()), false);
    }

    float f(String k) { return st.get(k).getAsFloat(); }

    int n(String k) { return st.get(k).getAsInt(); }

    int part(String k) { var p = st.getAsJsonObject("parts"); return p != null && p.has(k) ? p.get(k).getAsInt() : 0; }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos;
        g.fill(x - 1, y - 1, x + imageWidth + 1, y + imageHeight + 1, LINE);
        g.fill(x, y, x + imageWidth, y + imageHeight, BG);
        g.fill(x, y, x + imageWidth, y + 22, PANEL);
        for (int i = 0; i < TABS.length; i++) {
            int tx = x + 6 + i * 82;
            boolean hover = mx >= tx && mx < tx + 80 && my >= y + 25 && my < y + 41;
            g.fill(tx, y + 25, tx + 80, y + 41, i == tab ? PANEL2 : hover ? 0xFF20232C : PANEL);
            if (i == tab) g.fill(tx, y + 39, tx + 80, y + 41, BLUE);
        }
        if (tab == 3) {
            g.fill(x + 4, y + 44, x + 168, y + 222, PANEL);
            g.fill(x + 172, y + 44, x + 336, y + 128, PANEL);
            for (var s : menu.slots) slot(g, x + s.x, y + s.y, 0xFF3A3D48);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 8, 7, TEXT, false);
        for (int i = 0; i < TABS.length; i++) {
            var s = t("tab_" + TABS[i]);
            g.drawString(font, s, 6 + i * 82 + 40 - font.width(s) / 2, 29, i == tab ? TEXT : MUTED, false);
        }
        if (st == null) { g.drawString(font, t("loading"), 8, 50, MUTED, false); return; }
        boolean on = st.get("online").getAsBoolean();
        String reason = on ? "ONLINE" : st.get("conflict").getAsBoolean() ? t("dc_conflict") : st.get("shutdown").getAsBoolean() ? t("dc_overheat")
                : n("blades") == 0 ? t("dc_no_servers") : t("dc_no_power");
        var company = st.get("company").getAsString();
        int rw = font.width(reason) + 14;
        g.fill(imageWidth - 6 - rw, 5, imageWidth - 6, 17, on ? 0xFF14532D : 0xFF7F1D1D);
        g.fill(imageWidth - rw - 1, 9, imageWidth - rw + 3, 13, on ? GREEN : RED);
        g.drawString(font, reason, imageWidth - 6 - rw + 10, 7, TEXT, false);
        g.drawString(font, company, imageWidth - 12 - rw - font.width(company), 7, MUTED, false);
        switch (tab) {
            case 0 -> overview(g);
            case 1 -> hardware(g);
            case 2 -> models(g);
            default -> trainTab(g);
        }
    }

    void overview(GuiGraphics g) {
        float temp = f("temp"), eff = f("eff"), tf = f("tflops");
        int vram = n("vram"), used = n("usedVram");
        long cap = st.get("capacity").getAsLong(), stored = st.get("stored").getAsLong();
        int tc = temp > 95 ? RED : temp > 80 ? AMBER : CYAN;
        tile(g, 6, t("tile_compute"), fmt(eff) + " TF", t("of_pct", fmt(tf), Math.round(f("throttle") * 100)), tf > 0 ? eff / tf : 0, BLUE);
        tile(g, 89, "VRAM", used + "/" + vram + " GB", t("ram_sub", n("ram")), vram > 0 ? used / (float) vram : 0, PURPLE);
        tile(g, 172, t("tile_power"), fmt(n("demand")) + " FE/t", fmt(stored) + " / " + fmt(cap) + " FE", cap > 0 ? stored / (float) cap : 0,
                st.get("powered").getAsBoolean() || n("demand") == 0 ? GREEN : RED);
        tile(g, 255, t("tile_temp"), Math.round(temp) + "°C", t("ambient_sub", Math.round(f("ambient"))), temp / 110f, tc);
        chart(g, 6, 92, 162, 76, t("chart_temp"), st.getAsJsonArray("histTemp"), 110, 80, CYAN, "°C");
        chart(g, 172, 92, 162, 76, t("chart_load"), st.getAsJsonArray("histLoad"), 1, -1, GREEN, "%");
        g.fill(6, 172, 334, 222, PANEL);
        int y = 176;
        for (var w : warnings()) {
            if (y > 212) break;
            g.fill(10, y + 2, 14, y + 6, w.color);
            g.drawString(font, font.plainSubstrByWidth(w.text, 314), 18, y, w.color == GREEN ? MUTED : TEXT, false);
            y += 11;
        }
    }

    record Warn(String text, int color) {}

    List<Warn> warnings() {
        var w = new ArrayList<Warn>();
        int demand = n("demand"), got = n("got");
        float heat = f("heat"), cool = f("cooling");
        long stored = st.get("stored").getAsLong();
        boolean down = st.get("shutdown").getAsBoolean();
        if (st.get("conflict").getAsBoolean()) w.add(new Warn(t("w_conflict"), RED));
        if (down) w.add(new Warn(t("w_shutdown"), RED));
        if (n("blades") == 0) w.add(new Warn(t("w_no_servers"), AMBER));
        if (n("inlets") == 0) w.add(new Warn(t("w_no_inlet"), RED));
        else if (demand > 0 && got < demand) w.add(new Warn(t("w_no_power", fmt(demand), fmt(got)), RED));
        else if (demand > 0 && stored / demand / 20 < 60) w.add(new Warn(t("w_reserve", stored / demand / 20), AMBER));
        if (heat > cool) w.add(new Warn(t("w_cooling", fmt(heat), fmt(cool)), AMBER));
        if (f("temp") > 80 && !down) w.add(new Warn(t("w_throttle", Math.round((1 - f("throttle")) * 100)), AMBER));
        if (n("jobs") >= n("maxJobs")) w.add(new Warn(t("w_busy", n("jobs"), n("maxJobs")), AMBER));
        if (w.isEmpty()) w.add(new Warn(t("w_ok"), GREEN));
        return w;
    }

    void tile(GuiGraphics g, int x, String label, String value, String sub, float v, int color) {
        g.fill(x, 46, x + 79, 88, PANEL);
        g.drawString(font, label, x + 5, 50, MUTED, false);
        g.drawString(font, font.plainSubstrByWidth(value, 70), x + 5, 61, TEXT, false);
        g.drawString(font, font.plainSubstrByWidth(sub, 70), x + 5, 72, MUTED, false);
        bar(g, x + 5, 82, 69, v, color);
    }

    void chart(GuiGraphics g, int x, int y, int w, int h, String label, JsonArray data, float max, float mark, int color, String unit) {
        g.fill(x, y, x + w, y + h, PANEL);
        g.drawString(font, label, x + 5, y + 4, MUTED, false);
        int cx = x + 5, cy = y + 15, cw = w - 10, ch = h - 20;
        g.fill(cx, cy, cx + cw, cy + ch, 0xFF111318);
        for (int i = 1; i < 4; i++) g.fill(cx, cy + ch * i / 4, cx + cw, cy + ch * i / 4 + 1, 0xFF1A1D24);
        if (mark > 0) for (int i = 0; i < cw; i += 4) g.fill(cx + i, cy + ch - (int) (ch * mark / max), cx + i + 2, cy + ch - (int) (ch * mark / max) + 1, RED);
        if (data == null || data.size() < 2) return;
        int prev = -1;
        for (int i = 0; i < data.size(); i++) {
            int px = cx + i * (cw - 1) / (data.size() - 1);
            int py = cy + ch - 1 - (int) Math.min(ch - 1, Math.max(0, data.get(i).getAsFloat() / max * (ch - 1)));
            g.fill(px, py + 1, px + 1, cy + ch, (color & 0x00FFFFFF) | 0x30000000);
            if (prev >= 0) g.fill(px - 1, Math.min(prev, py), px + 1, Math.max(prev, py) + 1, color);
            prev = py;
        }
        float last = data.get(data.size() - 1).getAsFloat();
        var s = unit.equals("%") ? Math.round(last * 100) + "%" : Math.round(last) + unit;
        g.drawString(font, s, x + w - 5 - font.width(s), y + 4, color, false);
    }

    void hardware(GuiGraphics g) {
        g.fill(6, 46, 168, 222, PANEL);
        g.fill(172, 46, 334, 222, PANEL);
        Object[][] rows = {{Reg.BLADE.get(), n("blades")}, {Reg.RACK.get(), part("server_rack")}, {Reg.CABINET.get(), part("server_cabinet")},
                {Reg.COOLER.get(), part("cooling_unit")}, {Reg.TOWER.get(), part("cooling_tower")}, {Reg.INLET.get(), part("power_inlet")},
                {Reg.SUBSTATION.get(), part("substation")}, {Reg.CABLE.get(), part("network_cable")}};
        int y = 50;
        for (var r : rows) {
            var stack = new ItemStack((ItemLike) r[0]);
            int c = (int) r[1];
            g.renderItem(stack, 10, y);
            g.drawString(font, font.plainSubstrByWidth(stack.getHoverName().getString(), 112), 30, y + 4, c > 0 ? TEXT : MUTED, false);
            g.drawString(font, String.valueOf(c), 162 - font.width(String.valueOf(c)), y + 4, c > 0 ? TEXT : MUTED, false);
            y += 21;
        }
        int x = 178, demand = n("demand"), got = n("got");
        float heat = f("heat"), cool = f("cooling");
        g.drawString(font, t("hw_balance"), x, 52, TEXT, false);
        g.drawString(font, t("hw_power", fmt(got), fmt(demand)), x, 66, MUTED, false);
        bar(g, x, 76, 150, demand > 0 ? got / (float) demand : 1, got >= demand ? GREEN : RED);
        g.drawString(font, t("hw_cool", fmt(cool), fmt(heat)), x, 86, MUTED, false);
        bar(g, x, 96, 150, heat > 0 ? cool / heat : 1, cool >= heat ? CYAN : AMBER);
        y = 110;
        for (var s : new String[]{t("hw_max_power", fmt(n("maxPower"))), t("hw_cooler_fe", fmt(n("coolerFe"))), t("hw_ram", n("ram"), n("vram")),
                t("hw_jobs", n("jobs"), n("maxJobs")), t("hw_size", fmt(n("size")))}) {
            g.drawString(font, font.plainSubstrByWidth(s, 152), x, y, MUTED, false);
            y += 12;
        }
        y = 186;
        for (var line : font.split(Component.literal(t("hw_tip")), 152)) {
            g.drawString(font, line, x, y, 0xFF6B7280, false);
            y += 10;
        }
    }

    void models(GuiGraphics g) {
        var list = st.getAsJsonArray("models");
        if (list.isEmpty()) {
            g.fill(6, 46, 334, 222, PANEL);
            g.drawString(font, t("models_empty"), 170 - font.width(t("models_empty")) / 2, 128, MUTED, false);
            return;
        }
        scroll = Math.max(0, Math.min(scroll, list.size() - 1));
        int y = 46;
        for (int i = scroll; i < list.size(); i++) {
            var m = list.get(i).getAsJsonObject();
            var state = m.get("state").getAsString();
            boolean busy = state.matches("TRAINING|DOWNLOADING");
            int h = busy ? 52 : 34;
            if (y + h > 222) break;
            var s = state.equals("READY") ? m.get("status").getAsString() : state;
            g.fill(6, y, 334, y + h, PANEL);
            g.fill(6, y, 8, y + h, statusColor(s));
            var nm = m.get("name").getAsString();
            g.drawString(font, nm, 14, y + 5, TEXT, false);
            g.drawString(font, m.get("base").getAsString(), 20 + font.width(nm), y + 5, MUTED, false);
            var label = BrowserScreen.status(s) + (busy ? String.format(" %.0f%%", m.get("progress").getAsDouble() * 100) : "");
            g.drawString(font, label, 328 - font.width(label), y + 5, statusColor(s), false);
            double p = m.get("params").getAsDouble();
            g.drawString(font, t("model_line", m.get("requests").getAsLong(), fmt(m.get("tokens").getAsLong()), p < 0.05 ? 0 : (int) Math.ceil(p * 2 + 1),
                    m.get("queue").getAsInt(), m.get("active").getAsInt()), 14, y + 18, MUTED, false);
            if (busy) {
                bar(g, 14, y + 31, 314, (float) m.get("progress").getAsDouble(), PURPLE);
                var loss = m.getAsJsonArray("loss");
                for (int k = 0; k < loss.size(); k++) {
                    int lx = 14 + k * 230 / 51, ly = y + 48 - (int) Math.min(10, loss.get(k).getAsFloat() / 4.6f * 10);
                    g.fill(lx, ly, lx + 2, ly + 1, 0xFFF472B6);
                }
                if (!loss.isEmpty()) g.drawString(font, String.format("loss %.2f", loss.get(loss.size() - 1).getAsFloat()), 270, y + 39, 0xFFF472B6, false);
            }
            y += h + 4;
        }
        if (list.size() > 1 && scroll > 0 || y > 200) g.drawString(font, t("scroll_hint"), 330 - font.width(t("scroll_hint")), 214, 0xFF6B7280, false);
    }

    void trainTab(GuiGraphics g) {
        g.drawString(font, t("train_title"), 10, 48, TEXT, false);
        var b = curBase();
        if (b != null) {
            double p = b.get("params").getAsDouble();
            int tv = p < 0.05 ? 0 : (int) Math.ceil(p * 8 + 2), rv = p < 0.05 ? 0 : (int) Math.ceil(p * 2 + 1);
            g.drawString(font, t("base_info", p, tv, rv), 10, 97, MUTED, false);
            boolean ready = b.get("ready").getAsBoolean();
            g.drawString(font, ready ? t("weights_ready") : t("weights_download"), 84, 112, ready ? GREEN : AMBER, false);
        }
        int y = 180;
        for (var line : font.split(Component.literal(t("train_hint", n("vram") - n("usedVram"), fmt(f("eff")))), 152)) {
            g.drawString(font, line, 10, y, MUTED, false);
            y += 10;
        }
        g.drawString(font, t("dataset"), 178, 48, TEXT, false);
        y = 86;
        for (var line : font.split(Component.literal(t("dataset_hint")), 152)) {
            g.drawString(font, line, 178, y, MUTED, false);
            y += 10;
        }
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, MUTED, false);
    }

    static String fmt(double v) {
        return v >= 1e6 ? String.format("%.1fM", v / 1e6) : v >= 1e4 ? String.format("%.0fk", v / 1e3) : v >= 1e3 ? String.format("%.1fk", v / 1e3) : String.valueOf(Math.round(v));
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
    public boolean mouseClicked(double mx, double my, int button) {
        for (int i = 0; i < TABS.length; i++) {
            int tx = leftPos + 6 + i * 82;
            if (mx >= tx && mx < tx + 80 && my >= topPos + 25 && my < topPos + 41) {
                setTab(i);
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (tab == 2) scroll -= (int) Math.signum(sy);
        return super.mouseScrolled(mx, my, sx, sy);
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
