package dev.aicorp.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

public class AiData extends SavedData {
    public static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    public State s = new State();

    public static class State {
        public Map<String, Company> companies = new HashMap<>();
        public Map<String, Model> models = new LinkedHashMap<>();
        public Map<String, Site> sites = new LinkedHashMap<>();
        public Map<String, Account> accounts = new HashMap<>();
        public Map<String, ApiKey> keys = new HashMap<>();
    }

    public static class Company { public String name, owner; public long balance, revenue; }

    public static class Model {
        public String name, owner, base, prompt = "", dataset = "", dc = "", state = "DOWNLOADING", error = "";
        public double params, progress, total;
        public int epochs = 1;
        public List<Float> loss = new ArrayList<>();
        public long requests, tokens;
    }

    public static class Plan {
        public String name = "Plus";
        public long price = 50;
        public int days = 7, daily = 0;
    }

    public static class Site {
        public String domain, owner, title = "", tagline = "", description = "", model = "";
        public int color = 0x3B82F6, freeDaily = 10, maxQueue = 8;
        public boolean chat = true, api = true;
        public long msgPrice = 1, apiPrice = 2, visits;
        public List<String> tools = new ArrayList<>(List.of("time", "weather"));
        public List<Plan> plans = new ArrayList<>(List.of(new Plan()));
    }

    public static class Sub { public String plan; public long until; }

    public static class Account {
        public String name = "";
        public long credits;
        public Map<String, Sub> subs = new HashMap<>();
        public Map<String, long[]> usage = new HashMap<>();
    }

    public static class ApiKey { public String key, owner, domain; public long tokens, created; }

    public static AiData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(AiData::new, AiData::load), "aicorp");
    }

    static AiData load(CompoundTag tag, HolderLookup.Provider p) {
        var d = new AiData();
        var st = GSON.fromJson(tag.getString("json"), State.class);
        if (st != null) d.s = st;
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider p) {
        tag.putString("json", GSON.toJson(s));
        return tag;
    }

    public Account account(UUID id) { setDirty(); return s.accounts.computeIfAbsent(id.toString(), k -> new Account()); }
    public Company company(UUID id) { return s.companies.get(id.toString()); }
    public Model model(String name) { return name == null ? null : s.models.get(name.toLowerCase(Locale.ROOT)); }
    public Site site(String domain) { return domain == null ? null : s.sites.get(domain.toLowerCase(Locale.ROOT)); }

    public String ownerName(String uuid) {
        var a = s.accounts.get(uuid);
        return a == null ? "?" : a.name;
    }

    public String companyName(String owner) {
        var c = s.companies.get(owner);
        return c == null ? ownerName(owner) : c.name;
    }
}
