package dev.aicorp.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.aicorp.Config;
import dev.aicorp.Net;
import dev.aicorp.block.ControllerBE;
import dev.aicorp.data.AiData;
import dev.aicorp.data.AiData.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.security.SecureRandom;
import java.util.*;

public final class Actions {
    static final SecureRandom RND = new SecureRandom();

    static String s(JsonObject o, String k) { return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString().trim() : ""; }

    static long n(JsonObject o, String k) {
        try { return o.has(k) ? Math.max(0, o.get(k).getAsLong()) : 0; } catch (Exception e) { return 0; }
    }

    static void toast(ServerPlayer p, String key) {
        var o = new JsonObject();
        o.addProperty("msg", key);
        Net.send(p, "toast", o);
    }

    public static void handle(ServerPlayer p, JsonObject a) {
        if (AiService.server == null) return;
        var d = AiData.get(p.server);
        var uid = p.getUUID().toString();
        d.account(p.getUUID()).name = p.getGameProfile().getName();
        var err = switch (s(a, "a")) {
            case "home" -> home(p, d, s(a, "q").toLowerCase(Locale.ROOT));
            case "site" -> site(p, d, s(a, "d"), true);
            case "chat" -> AiService.submit(s(a, "d"), p.getUUID(), a.getAsJsonArray("messages"), null);
            case "wallet" -> wallet(p, d);
            case "buy" -> buy(p, d, (int) Math.min(64 * 36, n(a, "n")));
            case "subscribe" -> subscribe(p, d, s(a, "d"), s(a, "plan"));
            case "keys" -> keys(p, d, s(a, "d"));
            case "key.new" -> newKey(p, d, s(a, "d"));
            case "key.del" -> {
                var k = d.s.keys.get(s(a, "k"));
                if (k != null && k.owner.equals(uid)) d.s.keys.remove(k.key);
                yield keys(p, d, s(a, "d"));
            }
            case "console" -> console(p, d);
            case "company" -> company(p, d, s(a, "name"));
            case "withdraw" -> withdraw(p, d, n(a, "n"));
            case "studio" -> studio(p, d, s(a, "d"));
            case "site.save" -> saveSite(p, d, a.getAsJsonObject("site"));
            case "site.del" -> {
                var st = d.site(s(a, "d"));
                if (st != null && st.owner.equals(uid)) { d.s.sites.remove(st.domain); d.s.keys.values().removeIf(k -> k.domain.equals(st.domain)); }
                yield console(p, d);
            }
            case "model.del" -> {
                var m = d.model(s(a, "name"));
                if (m != null && m.owner.equals(uid)) d.s.models.remove(m.name.toLowerCase(Locale.ROOT));
                yield console(p, d);
            }
            case "train" -> train(p, d, a);
            default -> null;
        };
        d.setDirty();
        if (err != null) toast(p, err);
    }

    static JsonObject siteCard(AiData d, Site s) {
        var o = new JsonObject();
        o.addProperty("domain", s.domain);
        o.addProperty("title", s.title);
        o.addProperty("tagline", s.tagline);
        o.addProperty("color", s.color);
        o.addProperty("company", d.companyName(s.owner));
        o.addProperty("model", s.model);
        var m = d.model(s.model);
        o.addProperty("status", m == null ? "NO_MODEL" : AiService.status(m));
        return o;
    }

    static String home(ServerPlayer p, AiData d, String q) {
        var arr = new JsonArray();
        d.s.sites.values().stream()
                .filter(s -> q.isEmpty() || (s.domain + " " + s.title + " " + s.model + " " + s.tagline + " " + d.companyName(s.owner)).toLowerCase(Locale.ROOT).contains(q))
                .sorted(Comparator.comparingLong((Site s) -> -s.visits))
                .limit(50).forEach(s -> arr.add(siteCard(d, s)));
        var o = new JsonObject();
        o.add("sites", arr);
        Net.send(p, "home", o);
        return null;
    }

    static String site(ServerPlayer p, AiData d, String domain, boolean visit) {
        var s = d.site(domain);
        if (s == null) {
            Net.send(p, "site", new JsonObject());
            return null;
        }
        if (visit) s.visits++;
        var o = AiData.GSON.toJsonTree(s).getAsJsonObject();
        o.addProperty("company", d.companyName(s.owner));
        var m = d.model(s.model);
        if (m != null) o.add("modelInfo", AiService.modelJson(m));
        var a = d.account(p.getUUID());
        o.addProperty("credits", a.credits);
        o.addProperty("isOwner", s.owner.equals(p.getUUID().toString()));
        var sub = a.subs.get(s.domain);
        if (sub != null && sub.until > AiService.now()) {
            o.addProperty("sub", sub.plan);
            o.addProperty("subDays", (sub.until - AiService.now()) / 24000.0);
        }
        var use = a.usage.get(s.domain);
        o.addProperty("used", use != null && use[0] == AiService.day() ? use[1] : 0);
        o.remove("owner");
        Net.send(p, "site", o);
        return null;
    }

    static int emeralds(ServerPlayer p) {
        int c = 0;
        for (var st : p.getInventory().items) if (st.is(Items.EMERALD)) c += st.getCount();
        return c;
    }

    static String wallet(ServerPlayer p, AiData d) {
        var a = d.account(p.getUUID());
        var o = new JsonObject();
        o.addProperty("credits", a.credits);
        o.addProperty("emeralds", emeralds(p));
        o.addProperty("rate", Config.CREDITS_PER_EMERALD.get());
        var subs = new JsonArray();
        a.subs.forEach((dom, sub) -> {
            if (sub.until <= AiService.now()) return;
            var j = new JsonObject();
            j.addProperty("domain", dom);
            j.addProperty("plan", sub.plan);
            j.addProperty("days", (sub.until - AiService.now()) / 24000.0);
            subs.add(j);
        });
        o.add("subs", subs);
        var keys = new JsonArray();
        d.s.keys.values().stream().filter(k -> k.owner.equals(p.getUUID().toString())).forEach(k -> keys.add(k.domain + " · " + k.tokens + " tok"));
        o.add("keys", keys);
        Net.send(p, "wallet", o);
        return null;
    }

    static String buy(ServerPlayer p, AiData d, int n) {
        if (n <= 0 || emeralds(p) < n) return "no_emeralds";
        int left = n;
        for (var st : p.getInventory().items) {
            if (left <= 0) break;
            if (!st.is(Items.EMERALD)) continue;
            int t = Math.min(left, st.getCount());
            st.shrink(t);
            left -= t;
        }
        d.account(p.getUUID()).credits += (long) n * Config.CREDITS_PER_EMERALD.get();
        wallet(p, d);
        return "bought";
    }

    static String subscribe(ServerPlayer p, AiData d, String domain, String planName) {
        var s = d.site(domain);
        if (s == null) return "no_site";
        var plan = s.plans.stream().filter(x -> x.name.equals(planName)).findFirst().orElse(null);
        if (plan == null) return "no_plan";
        var a = d.account(p.getUUID());
        if (a.credits < plan.price) return "no_credits";
        a.credits -= plan.price;
        AiService.pay(d, s.owner, plan.price);
        var sub = a.subs.get(s.domain);
        long base = sub != null && sub.plan.equals(plan.name) && sub.until > AiService.now() ? sub.until : AiService.now();
        sub = new Sub();
        sub.plan = plan.name;
        sub.until = base + plan.days * 24000L;
        a.subs.put(s.domain, sub);
        site(p, d, domain, false);
        return "subscribed";
    }

    static String keys(ServerPlayer p, AiData d, String domain) {
        var s = d.site(domain);
        if (s == null) return "no_site";
        var o = new JsonObject();
        o.addProperty("domain", s.domain);
        o.addProperty("model", s.model);
        o.addProperty("api", s.api);
        o.addProperty("price", s.apiPrice);
        o.addProperty("port", Config.API_PORT.get());
        o.addProperty("enabled", Config.API_ENABLED.get() && ApiServer.running());
        o.addProperty("credits", d.account(p.getUUID()).credits);
        var arr = new JsonArray();
        d.s.keys.values().stream().filter(k -> k.owner.equals(p.getUUID().toString()) && k.domain.equals(s.domain)).forEach(k -> {
            var j = new JsonObject();
            j.addProperty("key", k.key);
            j.addProperty("tokens", k.tokens);
            arr.add(j);
        });
        o.add("keys", arr);
        Net.send(p, "keys", o);
        return null;
    }

    static String newKey(ServerPlayer p, AiData d, String domain) {
        var s = d.site(domain);
        if (s == null) return "no_site";
        if (!s.api) return "api_disabled";
        if (d.s.keys.values().stream().filter(k -> k.owner.equals(p.getUUID().toString())).count() >= 10) return "too_many_keys";
        var k = new ApiKey();
        var bytes = new byte[18];
        RND.nextBytes(bytes);
        k.key = "sk-aic-" + HexFormat.of().formatHex(bytes);
        k.owner = p.getUUID().toString();
        k.domain = s.domain;
        k.created = AiService.now();
        d.s.keys.put(k.key, k);
        return keys(p, d, domain);
    }

    static String console(ServerPlayer p, AiData d) {
        var uid = p.getUUID().toString();
        var o = new JsonObject();
        var c = d.company(p.getUUID());
        if (c != null) o.add("company", AiData.GSON.toJsonTree(c));
        o.addProperty("credits", d.account(p.getUUID()).credits);
        o.addProperty("rate", Config.CREDITS_PER_EMERALD.get());
        var models = new JsonArray();
        d.s.models.values().stream().filter(m -> m.owner.equals(uid)).forEach(m -> models.add(AiService.modelJson(m)));
        o.add("models", models);
        var sites = new JsonArray();
        d.s.sites.values().stream().filter(s -> s.owner.equals(uid)).forEach(s -> sites.add(siteCard(d, s)));
        o.add("sites", sites);
        var dcs = new JsonArray();
        AiService.CONTROLLERS.values().stream().filter(x -> p.getUUID().equals(x.owner)).forEach(x -> {
            var j = new JsonObject();
            j.addProperty("pos", x.getBlockPos().toShortString());
            j.addProperty("online", x.online());
            j.addProperty("temp", x.temp);
            j.addProperty("tflops", x.effTflops());
            j.addProperty("vram", x.vram);
            j.addProperty("blades", x.blades);
            j.addProperty("load", x.load);
            dcs.add(j);
        });
        o.add("dcs", dcs);
        Net.send(p, "console", o);
        return null;
    }

    static String company(ServerPlayer p, AiData d, String name) {
        if (!name.matches("[\\p{L}0-9 ._&-]{2,32}")) return "bad_name";
        var uid = p.getUUID().toString();
        if (d.s.companies.values().stream().anyMatch(c -> c.name.equalsIgnoreCase(name) && !c.owner.equals(uid))) return "name_taken";
        var c = d.s.companies.computeIfAbsent(uid, k -> new Company());
        c.owner = uid;
        c.name = name;
        console(p, d);
        return "saved";
    }

    static String withdraw(ServerPlayer p, AiData d, long n) {
        var c = d.company(p.getUUID());
        int rate = Config.CREDITS_PER_EMERALD.get();
        if (c == null || n <= 0 || c.balance < n * rate) return "no_balance";
        c.balance -= n * rate;
        for (long left = n; left > 0; left -= 64) p.getInventory().placeItemBackInInventory(new ItemStack(Items.EMERALD, (int) Math.min(64, left)));
        console(p, d);
        return null;
    }

    static String studio(ServerPlayer p, AiData d, String domain) {
        var uid = p.getUUID().toString();
        var s = d.site(domain);
        if (s != null && !s.owner.equals(uid)) return "not_owner";
        var o = new JsonObject();
        if (s == null) {
            s = new Site();
            s.domain = "";
            var c = d.company(p.getUUID());
            s.title = c == null ? "" : c.name;
        }
        o.add("site", AiData.GSON.toJsonTree(s));
        o.addProperty("isNew", domain.isEmpty() || d.site(domain) == null);
        var models = new JsonArray();
        d.s.models.values().stream().filter(m -> m.owner.equals(uid)).forEach(m -> models.add(m.name));
        o.add("models", models);
        var tools = new JsonArray();
        Tools.ALL.forEach(tools::add);
        o.add("tools", tools);
        Net.send(p, "studio", o);
        return null;
    }

    static String saveSite(ServerPlayer p, AiData d, JsonObject in) {
        var uid = p.getUUID().toString();
        if (d.company(p.getUUID()) == null) return "need_company";
        Site s;
        try { s = AiData.GSON.fromJson(in, Site.class); } catch (Exception e) { return "bad_site"; }
        s.domain = s.domain == null ? "" : s.domain.toLowerCase(Locale.ROOT).trim();
        if (!s.domain.matches("[a-z0-9-]{2,24}\\.[a-z]{2,6}")) return "bad_domain";
        var old = d.site(s.domain);
        if (old != null && !old.owner.equals(uid)) return "domain_taken";
        if (old == null && d.s.sites.values().stream().filter(x -> x.owner.equals(uid)).count() >= 8) return "too_many_sites";
        var m = d.model(s.model);
        if (m == null || !m.owner.equals(uid)) return "bad_model";
        s.model = m.name;
        s.owner = uid;
        s.visits = old == null ? 0 : old.visits;
        s.title = cut(s.title, 40);
        s.tagline = cut(s.tagline, 80);
        s.description = cut(s.description, 1500);
        s.freeDaily = Math.max(0, Math.min(1000, s.freeDaily));
        s.maxQueue = Math.max(1, Math.min(64, s.maxQueue));
        s.msgPrice = Math.max(0, Math.min(1000, s.msgPrice));
        s.apiPrice = Math.max(0, Math.min(1000, s.apiPrice));
        if (s.tools == null) s.tools = new ArrayList<>();
        s.tools.retainAll(Tools.ALL);
        if (s.plans == null) s.plans = new ArrayList<>();
        s.plans.removeIf(x -> x == null || x.name == null || x.name.isBlank());
        if (s.plans.size() > 3) s.plans = new ArrayList<>(s.plans.subList(0, 3));
        for (var pl : s.plans) {
            pl.name = cut(pl.name, 16);
            pl.price = Math.max(0, pl.price);
            pl.days = Math.max(1, Math.min(365, pl.days));
            pl.daily = Math.max(0, pl.daily);
        }
        d.s.sites.put(s.domain, s);
        var o = new JsonObject();
        o.addProperty("domain", s.domain);
        Net.send(p, "saved", o);
        return "saved";
    }

    static String cut(String s, int n) { return s == null ? "" : s.length() > n ? s.substring(0, n) : s; }

    static String train(ServerPlayer p, AiData d, JsonObject a) {
        var pos = BlockPos.of(a.has("pos") ? a.get("pos").getAsLong() : 0);
        if (!(p.level().getBlockEntity(pos) instanceof ControllerBE dc) || p.distanceToSqr(pos.getCenter()) > 100) return "no_dc";
        if (dc.owner != null && !dc.owner.equals(p.getUUID()) && !p.hasPermissions(2)) return "not_owner";
        if (d.company(p.getUUID()) == null) return "need_company";
        var name = s(a, "name");
        if (!name.matches("[A-Za-z0-9._ -]{2,24}")) return "bad_model_name";
        if (d.model(name) != null) return "model_exists";
        if (!dc.training.isEmpty()) return "dc_busy";
        var b = Llama.base(s(a, "base"));
        if (b == null) return "bad_base";
        var dataset = dc.dataset();
        if (b.scratch() && dataset.split("\\s+").length < 30) return "need_dataset";
        var m = new Model();
        m.params = b.params();
        if (!dc.online()) return "dc_offline";
        if (dc.vram < AiService.trainVramFor(m)) return "no_vram";
        int epochs = (int) Math.max(1, Math.min(10, n(a, "epochs")));
        AiService.createModel(name, p.getUUID(), b, cut(s(a, "prompt"), 1000), dataset, epochs, dc);
        return "training_started";
    }
}
