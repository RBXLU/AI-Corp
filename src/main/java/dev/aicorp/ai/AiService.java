package dev.aicorp.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.aicorp.Net;
import dev.aicorp.block.ControllerBE;
import dev.aicorp.data.AiData;
import dev.aicorp.data.AiData.Model;
import dev.aicorp.data.AiData.Site;
import net.minecraft.server.MinecraftServer;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public final class AiService {
    public static final Map<String, ControllerBE> CONTROLLERS = new HashMap<>();
    static final Map<String, Deque<Job>> QUEUES = new HashMap<>();
    static final List<Job> ACTIVE = new ArrayList<>();

    public static long activeOn(String dc) { return ACTIVE.stream().filter(a -> dc.equals(a.dc)).count(); }
    static MinecraftServer server;
    static long ids, ticks;

    public static final class Job {
        final long id = ++ids;
        final String model, domain;
        final UUID user;
        final JsonArray history;
        final CompletableFuture<JsonObject> api;
        final StringBuilder raw = new StringBuilder();
        final long created = ticks;
        volatile boolean received;
        volatile String error;
        volatile long usage;
        long charged;
        int shown, sent = -1, vram;
        double budget;
        String dc;

        Job(String model, String domain, UUID user, JsonArray history, CompletableFuture<JsonObject> api) {
            this.model = model;
            this.domain = domain;
            this.user = user;
            this.history = history;
            this.api = api;
        }

        String text() {
            synchronized (raw) { return raw.toString().replaceAll("(?s)<think>.*?(</think>|$)", "").stripLeading(); }
        }
    }

    public static void start(MinecraftServer s) {
        server = s;
        QUEUES.clear();
        ACTIVE.clear();
        var d = AiData.get(s);
        for (var m : d.s.models.values()) if (m.state.equals("DOWNLOADING")) resumeDownload(m);
    }

    public static void stop() {
        ACTIVE.forEach(j -> { if (j.api != null) j.api.complete(err(503, "server stopping")); });
        ACTIVE.clear();
        QUEUES.clear();
        CONTROLLERS.clear();
        Llama.shutdown();
        server = null;
    }

    static long now() { return server.overworld().getGameTime(); }

    public static long day() { return now() / 24000; }

    public static int vramFor(Model m) { return m.params < 0.05 ? 0 : (int) Math.ceil(m.params * 2 + 1); }

    public static int trainVramFor(Model m) { return m.params < 0.05 ? 0 : (int) Math.ceil(m.params * 8 + 2); }

    static void resumeDownload(Model m) {
        var b = Llama.base(m.base);
        if (b == null) { m.state = "FAILED"; m.error = "unknown base"; return; }
        Llama.download(b).whenComplete((v, e) -> server.execute(() -> {
            if (e != null) { m.state = "FAILED"; m.error = String.valueOf(e.getCause() != null ? e.getCause().getMessage() : e.getMessage()); }
            else if (m.state.equals("DOWNLOADING")) m.state = "TRAINING";
            AiData.get(server).setDirty();
        }));
    }

    public static Model createModel(String name, UUID owner, Llama.Base b, String prompt, String dataset, int epochs, ControllerBE dc) {
        var m = new Model();
        m.name = name;
        m.owner = owner.toString();
        m.base = b.id();
        m.params = b.params();
        m.prompt = prompt;
        m.dataset = dataset;
        m.epochs = epochs;
        m.dc = dc.key();
        m.total = Math.max(200, b.params() * 1000 * (1 + dataset.length() / 4000.0) * epochs);
        m.state = Llama.downloaded(b) ? "TRAINING" : "DOWNLOADING";
        var d = AiData.get(server);
        d.s.models.put(name.toLowerCase(Locale.ROOT), m);
        d.setDirty();
        if (m.state.equals("DOWNLOADING")) resumeDownload(m);
        return m;
    }

    public static String status(Model m) {
        if (!m.state.equals("READY")) return m.state;
        var dc = CONTROLLERS.get(m.dc);
        if (dc == null || !dc.online()) return "OFFLINE";
        if (dc.vram < vramFor(m)) return "NO_VRAM";
        var q = QUEUES.get(m.name.toLowerCase(Locale.ROOT));
        int queued = q == null ? 0 : q.size();
        long active = ACTIVE.stream().filter(j -> j.model.equalsIgnoreCase(m.name)).count();
        if (queued >= 4) return "OVERLOADED";
        return active >= 2 || queued > 0 ? "BUSY" : "ONLINE";
    }

    public static JsonObject modelJson(Model m) {
        var o = new JsonObject();
        var b = Llama.base(m.base);
        o.addProperty("name", m.name);
        o.addProperty("base", b == null ? m.base : b.name());
        o.addProperty("params", m.params);
        o.addProperty("state", m.state);
        o.addProperty("status", status(m));
        o.addProperty("error", m.error);
        o.addProperty("progress", m.state.equals("DOWNLOADING") ? Llama.PROGRESS.getOrDefault(m.base, 0.0) : m.total > 0 ? m.progress / m.total : 0);
        o.addProperty("requests", m.requests);
        o.addProperty("tokens", m.tokens);
        o.addProperty("company", AiData.get(server).companyName(m.owner));
        var q = QUEUES.get(m.name.toLowerCase(Locale.ROOT));
        o.addProperty("queue", q == null ? 0 : q.size());
        o.addProperty("active", ACTIVE.stream().filter(j -> j.model.equalsIgnoreCase(m.name)).count());
        var loss = new JsonArray();
        m.loss.forEach(loss::add);
        o.add("loss", loss);
        var dc = CONTROLLERS.get(m.dc);
        o.addProperty("temp", dc == null ? 0 : dc.temp);
        return o;
    }

    public static String chargeChat(AiData d, UUID u, Site s, Job j) {
        if (s.owner.equals(u.toString())) return null;
        var a = d.account(u);
        long day = day();
        var use = a.usage.computeIfAbsent(s.domain, k -> new long[]{day, 0});
        if (use[0] != day) { use[0] = day; use[1] = 0; }
        var sub = a.subs.get(s.domain);
        var plan = sub == null || sub.until < now() ? null : s.plans.stream().filter(p -> p.name.equals(sub.plan)).findFirst().orElse(null);
        if (plan != null) {
            if (plan.daily > 0 && use[1] >= plan.daily) return "limit_plan";
        } else if (use[1] >= s.freeDaily) {
            if (s.msgPrice <= 0) return "limit_free";
            if (a.credits < s.msgPrice) return "no_credits";
            a.credits -= s.msgPrice;
            pay(d, s.owner, s.msgPrice);
            j.charged = s.msgPrice;
        }
        use[1]++;
        return null;
    }

    static void pay(AiData d, String owner, long amount) {
        var c = d.s.companies.get(owner);
        if (c != null) { c.balance += amount; c.revenue += amount; }
    }

    public static String submit(String domain, UUID user, JsonArray history, CompletableFuture<JsonObject> api) {
        var d = AiData.get(server);
        var s = d.site(domain);
        if (s == null) return "no_site";
        if (history == null || history.isEmpty()) return "empty";
        if (api == null && !s.chat) return "chat_disabled";
        var m = d.model(s.model);
        if (m == null || !m.state.equals("READY")) return "model_offline";
        var key = m.name.toLowerCase(Locale.ROOT);
        var q = QUEUES.computeIfAbsent(key, k -> new ArrayDeque<>());
        if (q.size() >= s.maxQueue) return "overloaded";
        var j = new Job(m.name, s.domain, user, history, api);
        if (api == null) {
            var e = chargeChat(d, user, s, j);
            if (e != null) return e;
        } else if (!s.owner.equals(user.toString()) && d.account(user).credits < 1) return "no_credits";
        q.add(j);
        d.setDirty();
        if (api == null) update(j, "queued", q.size());
        return null;
    }

    static void update(Job j, String status, int pos) {
        if (j.api != null) return;
        var p = server.getPlayerList().getPlayer(j.user);
        if (p == null) return;
        var o = new JsonObject();
        o.addProperty("id", j.id);
        o.addProperty("domain", j.domain);
        o.addProperty("status", status);
        o.addProperty("pos", pos);
        o.addProperty("text", j.text().substring(0, Math.min(j.shown, j.text().length())));
        if (j.error != null) o.addProperty("error", j.error);
        var m = AiData.get(server).model(j.model);
        if (m != null) o.addProperty("load", status(m));
        Net.send(p, "chat", o);
    }

    static JsonObject err(int code, String msg) {
        var o = new JsonObject();
        o.addProperty("_status", code);
        var e = new JsonObject();
        e.addProperty("message", msg);
        o.add("error", e);
        return o;
    }

    static void fail(Job j, String error) {
        j.error = error;
        var d = AiData.get(server);
        if (j.charged > 0) {
            d.account(j.user).credits += j.charged;
            var s = d.site(j.domain);
            if (s != null) pay(d, s.owner, -j.charged);
        }
        if (j.api != null) j.api.complete(err(503, error));
        else update(j, "error", 0);
    }

    static String content(JsonObject h) {
        var c = h.get("content");
        if (c == null || c.isJsonNull()) return "";
        if (c.isJsonPrimitive()) return c.getAsString();
        var sb = new StringBuilder();
        if (c.isJsonArray()) for (var e : c.getAsJsonArray()) if (e.isJsonObject() && e.getAsJsonObject().has("text")) sb.append(e.getAsJsonObject().get("text").getAsString());
        return sb.toString();
    }

    static JsonArray buildMessages(AiData d, Model m, Site s, JsonArray history) {
        var sys = new StringBuilder("You are ").append(m.name).append(", an AI model created by the company ").append(d.companyName(m.owner))
                .append(" and served at ").append(s.domain).append(". You live inside a Minecraft world. Reply in the language of the user. Be concise.\n");
        if (!m.prompt.isBlank()) sys.append(m.prompt).append('\n');
        if (!m.dataset.isBlank()) sys.append("\nKnowledge base (you were trained on this):\n").append(m.dataset, 0, Math.min(6000, m.dataset.length()));
        var arr = new JsonArray();
        var so = new JsonObject();
        so.addProperty("role", "system");
        so.addProperty("content", sys.toString());
        arr.add(so);
        int from = Math.max(0, history.size() - 12);
        for (int i = from; i < history.size(); i++) {
            var h = history.get(i).getAsJsonObject();
            var role = h.has("role") && h.get("role").getAsString().equals("assistant") ? "assistant" : "user";
            var text = content(h);
            var last = arr.get(arr.size() - 1).getAsJsonObject();
            if (text.isBlank() || arr.size() == 1 && role.equals("assistant")) continue;
            if (last.get("role").getAsString().equals(role)) last.addProperty("content", last.get("content").getAsString() + "\n\n" + text);
            else {
                var o = new JsonObject();
                o.addProperty("role", role);
                o.addProperty("content", text);
                arr.add(o);
            }
        }
        return arr;
    }

    static void launch(Job j, Model m, Site s, ControllerBE dc) {
        var d = AiData.get(server);
        var b = Llama.base(m.base);
        j.dc = dc.key();
        j.vram = vramFor(m);
        var msgs = buildMessages(d, m, s, j.history);
        var tools = b != null && !b.scratch() ? Tools.defs(s.tools) : null;
        String lastUser = j.history.isEmpty() ? "" : content(j.history.get(j.history.size() - 1).getAsJsonObject());
        String dataset = m.dataset, dcKey = dc.key();
        Llama.POOL.submit(() -> {
            try {
                if (b == null) throw new IllegalStateException("unknown base model " + m.base);
                if (b.scratch()) {
                    var t = Markov.of(dataset).generate(lastUser, new Random());
                    synchronized (j.raw) { j.raw.append(t); }
                    j.usage = t.length() / 4;
                } else {
                    j.usage = Llama.chat(b, msgs, tools, delta -> { synchronized (j.raw) { j.raw.append(delta); } },
                            (name, args) -> {
                                try {
                                    return server.submit(() -> Tools.run(server, j.user, dcKey, name, args)).get(10, TimeUnit.SECONDS);
                                } catch (Exception e) {
                                    return "{\"error\":\"tool failed\"}";
                                }
                            });
                }
            } catch (Exception e) {
                j.error = e.getMessage() == null ? e.toString() : e.getMessage();
            } finally {
                j.received = true;
            }
        });
    }

    static void finish(Job j) {
        var d = AiData.get(server);
        var text = j.text();
        long tokens = j.usage > 0 ? j.usage : text.length() / 4 + 1;
        var m = d.model(j.model);
        if (m != null) { m.requests++; m.tokens += tokens; }
        dev.aicorp.AiCorp.LOG.debug("[{}] {} ({} tokens): {}", j.domain, j.model, tokens, text);
        var s = d.site(j.domain);
        if (j.api != null) {
            if (s != null && !s.owner.equals(j.user.toString())) {
                var a = d.account(j.user);
                long cost = Math.min(a.credits, Math.max(1, (tokens * s.apiPrice + 999) / 1000));
                a.credits -= cost;
                pay(d, s.owner, cost);
            }
            var o = new JsonObject();
            o.addProperty("id", "chatcmpl-" + j.id);
            o.addProperty("object", "chat.completion");
            o.addProperty("created", System.currentTimeMillis() / 1000);
            o.addProperty("model", j.model);
            var msg = new JsonObject();
            msg.addProperty("role", "assistant");
            msg.addProperty("content", text);
            var ch = new JsonObject();
            ch.addProperty("index", 0);
            ch.add("message", msg);
            ch.addProperty("finish_reason", "stop");
            var choices = new JsonArray();
            choices.add(ch);
            o.add("choices", choices);
            var u = new JsonObject();
            u.addProperty("total_tokens", tokens);
            o.add("usage", u);
            j.api.complete(o);
        } else update(j, "done", 0);
        d.setDirty();
    }

    public static void tick() {
        if (server == null) return;
        ticks++;
        var d = AiData.get(server);
        for (var dc : CONTROLLERS.values()) { dc.usedVram = 0; dc.trainVram = 0; dc.training = ""; dc.load = 0; }
        for (var m : d.s.models.values()) {
            if (!m.state.equals("TRAINING")) continue;
            var dc = CONTROLLERS.get(m.dc);
            if (dc == null) continue;
            dc.training = m.name;
            dc.trainVram = trainVramFor(m);
            if (!dc.online() || dc.vram < dc.trainVram) continue;
            m.progress += dc.effTflops() / 20;
            int step = (int) (m.progress / m.total * 50);
            while (m.loss.size() <= step && m.loss.size() <= 50) {
                double x = m.loss.size() / 50.0;
                m.loss.add((float) (0.9 + 3.6 * Math.exp(-4 * x) * (0.9 + Math.random() * 0.2) + Math.random() * 0.08));
            }
            if (m.progress >= m.total) { m.progress = m.total; m.state = "READY"; d.setDirty(); }
        }
        for (var j : ACTIVE) {
            var dc = CONTROLLERS.get(j.dc);
            if (dc != null) { dc.usedVram += j.vram; dc.load = Math.min(1, dc.load + 0.35f); }
        }
        for (var e : QUEUES.entrySet()) {
            var q = e.getValue();
            while (!q.isEmpty()) {
                var j = q.peek();
                var m = d.model(j.model);
                var s = d.site(j.domain);
                if (m == null || s == null || !m.state.equals("READY")) { q.poll(); fail(j, "model_offline"); continue; }
                var dc = CONTROLLERS.get(m.dc);
                if (dc == null || !dc.online() || dc.vram < vramFor(m)) {
                    if (ticks - j.created > 1200) { q.poll(); fail(j, "dc_offline"); continue; }
                    break;
                }
                if (dc.freeVram() < vramFor(m) || activeOn(dc.key()) >= dc.maxJobs()) break;
                q.poll();
                launch(j, m, s, dc);
                dc.usedVram += j.vram;
                dc.load = Math.min(1, dc.load + 0.35f);
                ACTIVE.add(j);
            }
            if (ticks % 20 == 0) { int i = 1; for (var j : q) update(j, "queued", i++); }
        }
        var perDc = new HashMap<String, Integer>();
        ACTIVE.forEach(j -> perDc.merge(j.dc, 1, Integer::sum));
        for (var it = ACTIVE.iterator(); it.hasNext(); ) {
            var j = it.next();
            var m = d.model(j.model);
            var dc = CONTROLLERS.get(j.dc);
            if (j.error != null) { it.remove(); fail(j, j.error); continue; }
            var text = j.text();
            if (dc != null && dc.online() && m != null) {
                double tps = Math.max(1, Math.min(200, dc.effTflops() * 0.6 / Math.max(0.05, m.params) / perDc.get(j.dc)));
                j.budget += tps * 4 / 20;
                int add = (int) j.budget;
                j.budget -= add;
                j.shown = Math.min(text.length(), j.shown + add);
            }
            if (j.received && j.shown >= text.length()) { it.remove(); finish(j); continue; }
            if (ticks % 4 == 0 && j.shown != j.sent) { j.sent = j.shown; update(j, "generating", 0); }
            if (ticks - j.created > 20L * 600) { it.remove(); fail(j, "timeout"); }
        }
        if (ticks % 600 == 0) d.setDirty();
    }
}
