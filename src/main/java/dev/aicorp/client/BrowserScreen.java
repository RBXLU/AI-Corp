package dev.aicorp.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.aicorp.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.util.*;
import java.util.function.Consumer;

import static dev.aicorp.client.ClientHooks.t;

public class BrowserScreen extends Screen implements ClientHooks.Listener {
    static final int BG = 0xFFF5F6F8, INK = 0xFF1F2937, MUTED = 0xFF6B7280, CHROME = 0xFF1E1F26, LINE = 0xFFE3E5EA, BLUE = 0xFF2563EB;
    static final int[] COLORS = {0x2563EB, 0x7C3AED, 0xDB2777, 0xDC2626, 0xEA580C, 0x16A34A, 0x0891B2, 0x111827};
    static final String HOME = "seekr://home", WALLET = "seekr://wallet", CONSOLE = "seekr://console", STUDIO = "seekr://studio/";

    record Label(int x, int y, FormattedCharSequence text, int color, float scale) {}
    record Rect(int x, int y, int w, int h, int color) {}
    record Link(int x, int y, int w, int h, Runnable run) {}

    final Screen parent;
    final Deque<String> history = new ArrayDeque<>();
    final List<Label> labels = new ArrayList<>();
    final List<Rect> rects = new ArrayList<>();
    final List<Link> links = new ArrayList<>();
    final Map<String, String> fields = new HashMap<>();
    final Map<String, AbstractWidget> boxes = new HashMap<>();
    String url = HOME, toast = "", tab = "general";
    JsonObject data, site, draft;
    int x0, y0, w, h, top, bottom, view, scroll, cy, toastTicks;
    boolean stick;
    EditBox address;

    public BrowserScreen(Screen parent) {
        super(Component.literal("Seekr"));
        this.parent = parent;
        open(HOME);
    }

    String page() {
        if (url.startsWith("seekr://")) return url.startsWith(STUDIO) ? "studio" : url.substring(8);
        return url.endsWith("/chat") ? "chat" : url.endsWith("/api") ? "api" : "site";
    }

    String domain() {
        if (url.startsWith(STUDIO)) return url.substring(STUDIO.length());
        int i = url.indexOf('/');
        return i < 0 ? url : url.substring(0, i);
    }

    public void go(String u) {
        if (!u.equals(url)) history.push(url);
        open(u);
        if (minecraft != null) rebuildWidgets();
    }

    void open(String u) {
        u = u.trim().toLowerCase(Locale.ROOT).replaceFirst("^https?://", "");
        if (u.isEmpty() || u.equals("seekr") || u.equals("seekr.ai")) u = HOME;
        url = u;
        data = null;
        draft = null;
        scroll = 0;
        tab = "general";
        fields.clear();
        stick = page().equals("chat");
        request();
    }

    void request() {
        var a = new JsonObject();
        switch (page()) {
            case "home" -> { a.addProperty("q", fields.getOrDefault("q", "")); Net.action("home", a); }
            case "wallet" -> Net.action("wallet", a);
            case "console" -> Net.action("console", a);
            case "studio" -> { a.addProperty("d", domain()); Net.action("studio", a); }
            case "api" -> { a.addProperty("d", domain()); Net.action("keys", a); }
            default -> { a.addProperty("d", domain()); Net.action("site", a); }
        }
    }

    void act(String name, Object... kv) {
        var a = new JsonObject();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            if (kv[i + 1] instanceof Number n) a.addProperty((String) kv[i], n);
            else a.addProperty((String) kv[i], String.valueOf(kv[i + 1]));
        }
        Net.action(name, a);
    }

    @Override
    public void onData(String channel, JsonObject d) {
        switch (channel) {
            case "toast" -> {
                toast = I18n.exists("aicorp.toast." + d.get("msg").getAsString()) ? I18n.get("aicorp.toast." + d.get("msg").getAsString()) : d.get("msg").getAsString();
                toastTicks = 100;
                var p = page().equals("chat") ? ClientHooks.pending(domain()) : null;
                if (p != null && p.status.equals("sending")) { p.status = "error"; p.content = toast; }
            }
            case "saved" -> { go(d.get("domain").getAsString()); return; }
            case "chat" -> { if (!page().equals("chat") || !d.get("domain").getAsString().equals(domain())) return; }
            case "site" -> {
                if (!List.of("site", "chat").contains(page())) return;
                site = d;
                data = d;
            }
            case "studio" -> {
                if (!page().equals("studio")) return;
                data = d;
                if (draft == null) draft = d.getAsJsonObject("site").deepCopy();
            }
            case "home", "wallet", "console" -> { if (!page().equals(channel)) return; data = d; }
            case "keys" -> { if (!page().equals("api")) return; data = d; }
            default -> { return; }
        }
        rebuildWidgets();
    }

    @Override
    protected void rebuildWidgets() {
        String focus = null;
        for (var e : boxes.entrySet()) if (e.getValue().isFocused()) focus = e.getKey();
        super.rebuildWidgets();
        if (focus != null && boxes.containsKey(focus)) setFocused(boxes.get(focus));
    }

    @Override
    protected void init() {
        w = Math.min(width - 10, 460);
        h = Math.min(height - 10, 290);
        x0 = (width - w) / 2;
        y0 = (height - h) / 2;
        top = y0 + 26;
        bottom = y0 + h - 12;
        view = bottom;
        labels.clear();
        rects.clear();
        links.clear();
        boxes.clear();
        addRenderableWidget(Button.builder(Component.literal("<"), b -> back()).bounds(x0 + 4, y0 + 4, 18, 18).build());
        addRenderableWidget(Button.builder(Component.literal("⟳"), b -> request()).bounds(x0 + 24, y0 + 4, 18, 18).build());
        addRenderableWidget(Button.builder(Component.literal("⌂"), b -> go(HOME)).bounds(x0 + 44, y0 + 4, 18, 18).build());
        address = addRenderableWidget(new EditBox(font, x0 + 66, y0 + 5, w - 66 - 124, 16, Component.literal("url")));
        address.setMaxLength(128);
        address.setValue(url);
        addRenderableWidget(Button.builder(Component.literal(t("wallet")), b -> go(WALLET)).bounds(x0 + w - 120, y0 + 4, 56, 18).build());
        addRenderableWidget(Button.builder(Component.literal(t("console")), b -> go(CONSOLE)).bounds(x0 + w - 62, y0 + 4, 58, 18).build());
        cy = 4;
        switch (page()) {
            case "home" -> home();
            case "wallet" -> wallet();
            case "console" -> console();
            case "studio" -> studio();
            case "chat" -> chat();
            case "api" -> api();
            default -> site();
        }
        int max = Math.max(0, cy + 6 - (view - top));
        if (stick) scroll = max;
        scroll = Math.max(0, Math.min(scroll, max));
    }

    int px() { return x0 + 10; }

    int pw() { return w - 20; }

    int sy(int y) { return top + y - scroll; }

    void label(int dx, int y, String s, int color, float scale) { labels.add(new Label(px() + dx, y, Component.literal(s).getVisualOrderText(), color, scale)); }

    void line(String s, int color) { label(0, cy, s, color, 1); cy += 11; }

    void text(String s, int color, int indent) {
        for (var l : font.split(Component.literal(s), pw() - indent)) { labels.add(new Label(px() + indent, cy, l, color, 1)); cy += 10; }
    }

    void heading(String s) { cy += 4; label(0, cy, s, INK, 1.25f); cy += 16; }

    <T extends AbstractWidget> T place(T wd, boolean fixed) {
        if (!fixed) wd.visible = wd.getY() >= top && wd.getY() + wd.getHeight() <= view;
        return addRenderableWidget(wd);
    }

    Button button(String text, int dx, int y, int bw, Runnable r) {
        return place(Button.builder(Component.literal(text), b -> r.run()).bounds(px() + dx, sy(y), bw, 18).build(), false);
    }

    Button fixedButton(String text, int x, int y, int bw, Runnable r) {
        return place(Button.builder(Component.literal(text), b -> r.run()).bounds(x, y, bw, 18).build(), true);
    }

    EditBox field(String id, int dx, int y, int fw, String init, int max, Consumer<String> change, boolean fixed) {
        var e = new EditBox(font, px() + dx, fixed ? y : sy(y), fw, 16, Component.literal(id));
        e.setMaxLength(max);
        e.setValue(fields.computeIfAbsent(id, k -> init));
        e.setResponder(v -> { fields.put(id, v); if (change != null) change.accept(v); });
        boxes.put(id, e);
        return place(e, fixed);
    }

    void link(int dx, int y, int lw, int lh, Runnable r) { links.add(new Link(px() + dx, y, lw, lh, r)); }

    static String s(JsonObject o, String k) { return o != null && o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : ""; }

    static long n(JsonObject o, String k) { return o != null && o.has(k) ? o.get(k).getAsLong() : 0; }

    static double f(JsonObject o, String k) { return o != null && o.has(k) ? o.get(k).getAsDouble() : 0; }

    static int statusColor(String st) {
        return switch (st) {
            case "ONLINE", "READY", "done" -> 0xFF16A34A;
            case "BUSY", "TRAINING", "DOWNLOADING", "queued", "generating" -> 0xFFD97706;
            default -> 0xFFDC2626;
        };
    }

    static String status(String st) { return I18n.exists("aicorp.status." + st) ? I18n.get("aicorp.status." + st) : st; }

    void loading() { if (data == null) line(t("loading"), MUTED); }

    void home() {
        cy = 10;
        label(pw() / 2 - font.width("Seekr") * 3 / 2, cy, "Seekr", BLUE, 3);
        cy += 32;
        var q = field("q", pw() / 2 - 130, cy, 200, "", 64, null, false);
        button(t("search"), pw() / 2 + 74, cy - 1, 56, this::request);
        setInitialFocus(q);
        cy += 22;
        label(pw() / 2 - font.width(t("slogan")) / 2, cy, t("slogan"), MUTED, 1);
        cy += 16;
        loading();
        if (data == null) return;
        var sites = data.getAsJsonArray("sites");
        if (sites.isEmpty()) text(t("no_sites"), MUTED, 0);
        for (var e : sites) {
            var o = e.getAsJsonObject();
            int col = 0xFF000000 | (int) n(o, "color");
            rects.add(new Rect(px(), cy, pw(), 34, 0xFFFFFFFF));
            rects.add(new Rect(px(), cy, 3, 34, col));
            label(8, cy + 3, s(o, "title").isEmpty() ? s(o, "domain") : s(o, "title"), col, 1);
            label(8 + font.width(s(o, "title")) + 6, cy + 3, s(o, "domain"), MUTED, 1);
            label(8, cy + 13, s(o, "tagline"), INK, 1);
            label(8, cy + 23, s(o, "model") + " · " + s(o, "company"), MUTED, 1);
            var st = status(s(o, "status"));
            label(pw() - font.width(st) - 6, cy + 3, st, statusColor(s(o, "status")), 1);
            var dom = s(o, "domain");
            link(0, cy, pw(), 34, () -> go(dom));
            cy += 38;
        }
    }

    void site() {
        loading();
        if (data == null) return;
        if (!data.has("domain")) {
            label(0, cy + 10, "404", INK, 3);
            cy += 40;
            text(t("not_found", url), MUTED, 0);
            return;
        }
        int col = 0xFF000000 | (int) n(data, "color");
        rects.add(new Rect(x0, 0, w, 40, col));
        label(0, 6, s(data, "title"), 0xFFFFFFFF, 2);
        label(0, 26, s(data, "tagline"), 0xDDFFFFFF, 1);
        cy = 48;
        if (!s(data, "description").isEmpty()) { text(s(data, "description"), INK, 0); cy += 4; }
        var m = data.getAsJsonObject("modelInfo");
        if (m != null) {
            line(t("model_line", s(m, "name"), s(m, "base"), f(m, "params"), s(data, "company")), INK);
            var st = s(m, "status");
            label(0, cy, status(st), statusColor(st), 1);
            label(font.width(status(st)) + 8, cy, t("queue_line", n(m, "queue"), n(m, "active"), Math.round(f(m, "temp"))), MUTED, 1);
            cy += 13;
        }
        if (data.get("isOwner").getAsBoolean()) line(t("you_own"), 0xFF16A34A);
        else if (data.has("sub")) line(t("sub_line", s(data, "sub"), String.format("%.1f", f(data, "subDays")), n(data, "used")), 0xFF7C3AED);
        else line(t("free_line", n(data, "used"), n(data, "freeDaily"), n(data, "msgPrice")), MUTED);
        line(t("credits_line", n(data, "credits")), MUTED);
        cy += 2;
        int bx = 0;
        if (data.get("chat").getAsBoolean()) { button(t("open_chat"), bx, cy, 90, () -> go(domain() + "/chat")); bx += 94; }
        if (data.get("api").getAsBoolean()) { button(t("api_keys"), bx, cy, 80, () -> go(domain() + "/api")); bx += 84; }
        if (data.get("isOwner").getAsBoolean()) button(t("edit_site"), bx, cy, 80, () -> go(STUDIO + domain()));
        cy += 24;
        var plans = data.getAsJsonArray("plans");
        if (!plans.isEmpty()) heading(t("plans"));
        for (var e : plans) {
            var p = e.getAsJsonObject();
            rects.add(new Rect(px(), cy - 2, pw(), 22, 0xFFFFFFFF));
            label(6, cy + 4, s(p, "name"), col, 1);
            label(70, cy + 4, t("plan_line", n(p, "price"), n(p, "days"), n(p, "daily") == 0 ? "∞" : n(p, "daily")), INK, 1);
            var name = s(p, "name");
            button(t("subscribe"), pw() - 84, cy, 80, () -> act("subscribe", "d", domain(), "plan", name));
            cy += 26;
        }
    }

    void chat() {
        view = bottom - 24;
        var title = site == null || !s(site, "domain").equals(domain()) ? domain() : s(site, "title");
        int col = site == null ? BLUE : 0xFF000000 | (int) n(site, "color");
        var msgs = ClientHooks.chat(domain());
        String model = site != null && site.has("model") ? s(site, "model") : "AI";
        for (var m : msgs) {
            boolean user = m.role.equals("user");
            int start = cy;
            cy += 3;
            label(6, cy, user ? minecraft.getUser().getName() : model, user ? INK : col, 1);
            if (!user && !m.status.equals("done")) {
                var st = switch (m.status) {
                    case "queued" -> t("in_queue", m.pos);
                    case "generating" -> t("generating");
                    case "error" -> t("error");
                    default -> t("sending");
                };
                label(12 + font.width(model), cy, st + (m.load.equals("BUSY") || m.load.equals("OVERLOADED") ? " · " + status(m.load) : ""), statusColor(m.status), 1);
            }
            cy += 11;
            text(m.content.isEmpty() && !m.status.equals("error") ? "…" : m.content, m.status.equals("error") ? 0xFFDC2626 : INK, 6);
            cy += 3;
            rects.add(0, new Rect(px() + (user ? 40 : 0), start, pw() - 40, cy - start, user ? 0xFFE0E7FF : 0xFFFFFFFF));
            labels.replaceAll(l -> l.y() >= start && l.y() < cy && user ? new Label(l.x() + 40, l.y(), l.text(), l.color(), l.scale()) : l);
            cy += 4;
        }
        if (msgs.isEmpty()) {
            cy += 20;
            label(pw() / 2 - font.width(title) * 2 / 2, cy, title, col, 2);
            cy += 24;
            var hint = t("chat_hint");
            label(pw() / 2 - font.width(hint) / 2, cy, hint, MUTED, 1);
            cy += 12;
        }
        var box = field("msg", 0, bottom - 21, pw() - 116, "", 1000, null, true);
        setInitialFocus(box);
        fixedButton(t("send"), px() + pw() - 112, bottom - 22, 56, this::sendChat).active = ClientHooks.pending(domain()) == null;
        fixedButton(t("clear"), px() + pw() - 54, bottom - 22, 54, () -> { msgs.clear(); rebuildWidgets(); });
    }

    void sendChat() {
        var text = fields.getOrDefault("msg", "").trim();
        if (text.isEmpty() || ClientHooks.pending(domain()) != null) return;
        var hist = new JsonArray();
        for (var m : ClientHooks.chat(domain())) {
            if (!m.status.equals("done") || m.content.isEmpty()) continue;
            var o = new JsonObject();
            o.addProperty("role", m.role);
            o.addProperty("content", m.content);
            hist.add(o);
        }
        var o = new JsonObject();
        o.addProperty("role", "user");
        o.addProperty("content", text);
        hist.add(o);
        ClientHooks.send(domain(), text);
        var a = new JsonObject();
        a.addProperty("d", domain());
        a.add("messages", hist);
        Net.action("chat", a);
        fields.put("msg", "");
        stick = true;
        rebuildWidgets();
    }

    void api() {
        loading();
        if (data == null) return;
        heading(t("api_title", s(data, "domain")));
        var host = minecraft.getCurrentServer() == null ? "localhost" : minecraft.getCurrentServer().ip.replaceFirst(":\\d+$", "");
        var endpoint = "http://" + host + ":" + n(data, "port") + "/v1/chat/completions";
        if (!data.get("enabled").getAsBoolean()) line(t("api_off"), 0xFFDC2626);
        if (!data.get("api").getAsBoolean()) line(t("api_site_off"), 0xFFDC2626);
        line("POST " + endpoint, INK);
        line(t("api_price", s(data, "model"), n(data, "price"), n(data, "credits")), MUTED);
        cy += 4;
        for (var e : data.getAsJsonArray("keys")) {
            var k = e.getAsJsonObject();
            var key = s(k, "key");
            rects.add(new Rect(px(), cy - 2, pw(), 22, 0xFFFFFFFF));
            label(6, cy + 4, key.substring(0, 14) + "…" + key.substring(key.length() - 4) + "  ·  " + n(k, "tokens") + " tok", INK, 1);
            button(t("copy"), pw() - 124, cy, 60, () -> { minecraft.keyboardHandler.setClipboard(key); toast = t("copied"); toastTicks = 60; });
            button(t("revoke"), pw() - 62, cy, 60, () -> act("key.del", "d", domain(), "k", key));
            cy += 26;
        }
        button(t("new_key"), 0, cy, 100, () -> act("key.new", "d", domain()));
        cy += 26;
        heading(t("example"));
        text("curl " + endpoint + " -H \"Authorization: Bearer sk-aic-...\" -H \"Content-Type: application/json\" -d '{\"messages\":[{\"role\":\"user\",\"content\":\"Hi\"}]}'", MUTED, 0);
        var cmd = "curl " + endpoint + " -H \"Authorization: Bearer KEY\" -H \"Content-Type: application/json\" -d '{\"messages\":[{\"role\":\"user\",\"content\":\"Hi\"}]}'";
        cy += 4;
        button(t("copy_example"), 0, cy, 110, () -> minecraft.keyboardHandler.setClipboard(cmd));
        cy += 22;
    }

    void wallet() {
        loading();
        if (data == null) return;
        heading(t("wallet"));
        label(0, cy, n(data, "credits") + " " + t("credits"), BLUE, 2);
        cy += 24;
        line(t("emeralds_line", n(data, "emeralds"), n(data, "rate")), MUTED);
        cy += 2;
        int bx = 0;
        for (int c : new int[]{1, 8, 32, 64}) { button(t("buy", c), bx, cy, 74, () -> act("buy", "n", c)); bx += 78; }
        cy += 26;
        heading(t("subscriptions"));
        var subs = data.getAsJsonArray("subs");
        if (subs.isEmpty()) line(t("none"), MUTED);
        for (var e : subs) {
            var o = e.getAsJsonObject();
            var dom = s(o, "domain");
            line(dom + " — " + s(o, "plan") + " · " + t("days_left", String.format("%.1f", f(o, "days"))), INK);
            link(0, cy - 11, pw(), 11, () -> go(dom));
        }
        heading(t("api_keys"));
        var keys = data.getAsJsonArray("keys");
        if (keys.isEmpty()) line(t("none"), MUTED);
        keys.forEach(k -> line(k.getAsString(), INK));
    }

    void console() {
        loading();
        if (data == null) return;
        heading(t("console_title"));
        var c = data.getAsJsonObject("company");
        if (c == null) {
            text(t("no_company"), MUTED, 0);
            field("company", 0, cy, 180, "", 32, null, false);
            button(t("found"), 186, cy - 1, 100, () -> act("company", "name", fields.getOrDefault("company", "")));
            cy += 24;
        } else {
            field("company", 0, cy, 180, s(c, "name"), 32, null, false);
            button(t("rename"), 186, cy - 1, 80, () -> act("company", "name", fields.getOrDefault("company", "")));
            cy += 22;
            long rate = n(data, "rate");
            line(t("balance_line", n(c, "balance"), n(c, "revenue"), n(c, "balance") / Math.max(1, rate)), INK);
            int bx = 0;
            for (long e : new long[]{1, 10, n(c, "balance") / Math.max(1, rate)}) {
                if (e <= 0) continue;
                button(t("withdraw", e), bx, cy, 96, () -> act("withdraw", "n", e));
                bx += 100;
            }
            cy += 24;
        }
        heading(t("models"));
        var models = data.getAsJsonArray("models");
        if (models.isEmpty()) text(t("no_models"), MUTED, 0);
        for (var e : models) {
            var m = e.getAsJsonObject();
            var st = s(m, "state").equals("READY") ? s(m, "status") : s(m, "state");
            var name = s(m, "name");
            rects.add(new Rect(px(), cy - 2, pw(), 22, 0xFFFFFFFF));
            label(6, cy + 4, name, INK, 1);
            var info = s(m, "base") + " · " + status(st) + (s(m, "state").matches("TRAINING|DOWNLOADING") ? String.format(" %.0f%%", f(m, "progress") * 100) : "") + " · " + n(m, "requests") + " req";
            label(12 + font.width(name), cy + 4, info, statusColor(st), 1);
            button(t("delete"), pw() - 64, cy, 60, () -> { if (hasShiftDown()) act("model.del", "name", name); else { toast = t("shift_delete"); toastTicks = 60; } });
            cy += 26;
        }
        heading(t("sites"));
        button(t("new_site"), 0, cy, 100, () -> go(STUDIO));
        cy += 24;
        for (var e : data.getAsJsonArray("sites")) {
            var o = e.getAsJsonObject();
            var dom = s(o, "domain");
            rects.add(new Rect(px(), cy - 2, pw(), 22, 0xFFFFFFFF));
            label(6, cy + 4, dom + " · " + s(o, "model") + " · " + status(s(o, "status")), INK, 1);
            button(t("open"), pw() - 190, cy, 60, () -> go(dom));
            button(t("edit"), pw() - 126, cy, 60, () -> go(STUDIO + dom));
            button(t("delete"), pw() - 62, cy, 60, () -> { if (hasShiftDown()) act("site.del", "d", dom); else { toast = t("shift_delete"); toastTicks = 60; } });
            cy += 26;
        }
        heading(t("datacenters"));
        var dcs = data.getAsJsonArray("dcs");
        if (dcs.isEmpty()) text(t("no_dcs"), MUTED, 0);
        for (var e : dcs) {
            var o = e.getAsJsonObject();
            boolean on = o.get("online").getAsBoolean();
            line(t("dc_line", s(o, "pos"), on ? "ONLINE" : "OFFLINE", Math.round(f(o, "temp")), Math.round(f(o, "tflops")), n(o, "vram"), n(o, "blades"), Math.round(f(o, "load") * 100)), on ? 0xFF16A34A : 0xFFDC2626);
        }
    }

    JsonElement dv(String k) { return draft.get(k); }

    void dput(String k, String v) { draft.addProperty(k, v); }

    void dnum(String k, String v) {
        try { draft.addProperty(k, Long.parseLong(v.trim())); } catch (NumberFormatException ignored) {}
    }

    void studio() {
        view = bottom - 24;
        loading();
        if (data == null || draft == null) return;
        boolean isNew = data.get("isNew").getAsBoolean();
        heading(isNew ? t("studio_new") : t("studio_edit", s(draft, "domain")));
        int tx = 0;
        for (var tb : new String[]{"general", "features", "pricing"}) {
            var b = button(t("tab_" + tb), tx, cy, 90, () -> { tab = tb; scroll = 0; rebuildWidgets(); });
            b.active = !tab.equals(tb);
            tx += 94;
        }
        cy += 26;
        switch (tab) {
            case "general" -> {
                label(0, cy + 4, t("domain"), INK, 1);
                var d = field("domain", 90, cy, 180, s(draft, "domain"), 31, v -> dput("domain", v), false);
                d.active = isNew;
                d.setHint(Component.literal("mycorp.ai"));
                cy += 22;
                label(0, cy + 4, t("site_title"), INK, 1);
                field("title", 90, cy, 220, s(draft, "title"), 40, v -> dput("title", v), false);
                cy += 22;
                label(0, cy + 4, t("tagline"), INK, 1);
                field("tagline", 90, cy, pw() - 90, s(draft, "tagline"), 80, v -> dput("tagline", v), false);
                cy += 22;
                label(0, cy + 4, t("description"), INK, 1);
                var desc = new MultiLineEditBox(font, px() + 90, sy(cy), pw() - 90, 40, Component.literal(t("description")), Component.empty());
                desc.setCharacterLimit(1500);
                desc.setValue(fields.computeIfAbsent("desc", k -> s(draft, "description")));
                desc.setValueListener(v -> { fields.put("desc", v); dput("description", v); });
                boxes.put("desc", desc);
                place(desc, false);
                cy += 46;
                label(0, cy + 4, t("color"), INK, 1);
                for (int i = 0; i < COLORS.length; i++) {
                    int c = COLORS[i];
                    if (n(draft, "color") == c) rects.add(new Rect(px() + 88 + i * 20, cy - 2, 20, 20, 0xFF000000));
                    rects.add(new Rect(px() + 90 + i * 20, cy, 16, 16, 0xFF000000 | c));
                    link(90 + i * 20, cy, 16, 16, () -> { draft.addProperty("color", c); rebuildWidgets(); });
                }
                cy += 24;
                label(0, cy + 4, t("model"), INK, 1);
                var models = data.getAsJsonArray("models");
                if (models.isEmpty()) label(90, cy + 4, t("no_models_short"), 0xFFDC2626, 1);
                else {
                    if (s(draft, "model").isEmpty()) dput("model", models.get(0).getAsString());
                    button(s(draft, "model") + "  ▼", 90, cy, 180, () -> {
                        int i = 0;
                        for (int k = 0; k < models.size(); k++) if (models.get(k).getAsString().equals(s(draft, "model"))) i = k;
                        dput("model", models.get((i + 1) % models.size()).getAsString());
                        rebuildWidgets();
                    });
                }
                cy += 24;
            }
            case "features" -> {
                toggle("chat", t("feature_chat"));
                toggle("api", t("feature_api"));
                heading(t("tools"));
                text(t("tools_hint"), MUTED, 0);
                cy += 2;
                var tools = draft.getAsJsonArray("tools");
                int i = 0;
                for (var e : data.getAsJsonArray("tools")) {
                    var id = e.getAsString();
                    boolean on = tools.contains(new JsonPrimitive(id));
                    button((on ? "☑ " : "☐ ") + t("tool_" + id), (i % 2) * 200, cy, 196, () -> {
                        if (on) tools.remove(new JsonPrimitive(id));
                        else tools.add(id);
                        rebuildWidgets();
                    });
                    if (i++ % 2 == 1) cy += 22;
                }
                if (i % 2 == 1) cy += 22;
                cy += 6;
                label(0, cy + 4, t("max_queue"), INK, 1);
                field("maxQueue", 150, cy, 60, s(draft, "maxQueue"), 3, v -> dnum("maxQueue", v), false);
                cy += 22;
            }
            default -> {
                for (var k : new String[]{"freeDaily", "msgPrice", "apiPrice"}) {
                    label(0, cy + 4, t("price_" + k), INK, 1);
                    field(k, 200, cy, 60, s(draft, k), 6, v -> dnum(k, v), false);
                    cy += 22;
                }
                heading(t("plans"));
                label(0, cy, t("plan_name"), MUTED, 1);
                label(110, cy, t("plan_price"), MUTED, 1);
                label(180, cy, t("plan_days"), MUTED, 1);
                label(250, cy, t("plan_daily"), MUTED, 1);
                cy += 12;
                var plans = draft.getAsJsonArray("plans");
                while (plans.size() < 3) {
                    var p = new JsonObject();
                    p.addProperty("name", "");
                    p.addProperty("price", 0);
                    p.addProperty("days", 7);
                    p.addProperty("daily", 0);
                    plans.add(p);
                }
                for (int i = 0; i < 3; i++) {
                    var p = plans.get(i).getAsJsonObject();
                    field("pn" + i, 0, cy, 104, s(p, "name"), 16, v -> p.addProperty("name", v), false);
                    field("pp" + i, 110, cy, 64, s(p, "price"), 6, v -> num(p, "price", v), false);
                    field("pd" + i, 180, cy, 64, s(p, "days"), 3, v -> num(p, "days", v), false);
                    field("pl" + i, 250, cy, 64, s(p, "daily"), 5, v -> num(p, "daily", v), false);
                    cy += 22;
                }
                text(t("plans_hint"), MUTED, 0);
            }
        }
        fixedButton(t("publish"), px(), bottom - 22, 120, () -> {
            var a = new JsonObject();
            a.add("site", draft);
            Net.action("site.save", a);
        });
        fixedButton(t("cancel"), px() + 124, bottom - 22, 80, this::back);
    }

    static void num(JsonObject o, String k, String v) {
        try { o.addProperty(k, Long.parseLong(v.trim())); } catch (NumberFormatException ignored) {}
    }

    void toggle(String key, String text) {
        boolean on = dv(key).getAsBoolean();
        button((on ? "☑ " : "☐ ") + text, 0, cy, 260, () -> { draft.addProperty(key, !on); rebuildWidgets(); });
        cy += 22;
    }

    void back() {
        if (history.isEmpty()) { onClose(); return; }
        open(history.pop());
        rebuildWidgets();
    }

    @Override
    public void tick() {
        if (toastTicks > 0 && --toastTicks == 0) toast = "";
        if (minecraft.level != null && minecraft.level.getGameTime() % 40 == 0 && List.of("site", "console").contains(page())) request();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        super.renderBackground(g, mx, my, pt);
        g.fill(x0 - 2, y0 - 2, x0 + w + 2, y0 + h + 2, 0xFF0B0B0F);
        g.fill(x0, y0, x0 + w, y0 + 26, CHROME);
        g.fill(x0, top, x0 + w, bottom, BG);
        g.fill(x0, bottom, x0 + w, y0 + h, CHROME);
        if (view < bottom) g.fill(x0, view, x0 + w, bottom, 0xFFE9EBF0);
        g.enableScissor(x0, top, x0 + w, view);
        for (var r : rects) g.fill(r.x(), top + r.y() - scroll, r.x() + r.w(), top + r.y() - scroll + r.h(), r.color());
        for (var l : links) {
            int ly = top + l.y() - scroll;
            if (mx >= l.x() && mx < l.x() + l.w() && my >= ly && my < ly + l.h() && my >= top && my < view) g.fill(l.x(), ly, l.x() + l.w(), ly + l.h(), 0x18000000);
        }
        for (var l : labels) {
            g.pose().pushPose();
            g.pose().translate(l.x(), top + l.y() - scroll, 0);
            g.pose().scale(l.scale(), l.scale(), 1);
            g.drawString(font, l.text(), 0, 0, l.color(), false);
            g.pose().popPose();
        }
        g.disableScissor();
        var status = toast.isEmpty() ? "🔒 " + url : toast;
        g.drawString(font, status, x0 + 6, bottom + 2, toast.isEmpty() ? 0xFF9CA3AF : 0xFFFBBF24, false);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (super.mouseClicked(mx, my, b)) return true;
        if (my < top || my >= view) return false;
        for (var l : links) {
            int ly = top + l.y() - scroll;
            if (mx >= l.x() && mx < l.x() + l.w() && my >= ly && my < ly + l.h()) {
                l.run().run();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (getFocused() instanceof MultiLineEditBox m && m.isMouseOver(mx, my)) return super.mouseScrolled(mx, my, sx, sy);
        int old = scroll;
        scroll = Math.max(0, scroll - (int) (sy * 18));
        stick = false;
        if (old != scroll) rebuildWidgets();
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (address.isFocused()) { go(address.getValue()); return true; }
            if (boxes.get("msg") instanceof EditBox e && e.isFocused()) { sendChat(); return true; }
            if (boxes.get("q") instanceof EditBox e && e.isFocused()) { request(); return true; }
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void onClose() { minecraft.setScreen(parent); }

    @Override
    public boolean isPauseScreen() { return false; }
}
