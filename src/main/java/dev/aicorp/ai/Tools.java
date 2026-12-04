package dev.aicorp.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.server.MinecraftServer;

import java.util.List;
import java.util.UUID;

public final class Tools {
    public static final List<String> ALL = List.of("time", "weather", "player", "players", "calc", "datacenter");

    static final String DEFS = """
            {"time":["get_time","Current in-game day and time",{}],
             "weather":["get_weather","Current weather in the Minecraft world",{}],
             "player":["get_player_info","Position, health, dimension and biome of the user you are talking to",{}],
             "players":["list_players","List of players online on the server",{}],
             "calc":["calculate","Evaluate a math expression, e.g. (2+3)*4/7",{"expression":{"type":"string"}}],
             "datacenter":["datacenter_status","Status of the datacenter you are running on: temperature, load, compute",{}]}""";

    public static JsonArray defs(List<String> enabled) {
        var all = JsonParser.parseString(DEFS).getAsJsonObject();
        var arr = new JsonArray();
        for (var id : enabled) {
            if (!all.has(id)) continue;
            var d = all.getAsJsonArray(id);
            var params = new JsonObject();
            params.addProperty("type", "object");
            params.add("properties", d.get(2));
            var req = new JsonArray();
            d.get(2).getAsJsonObject().keySet().forEach(req::add);
            params.add("required", req);
            var fn = new JsonObject();
            fn.addProperty("name", d.get(0).getAsString());
            fn.addProperty("description", d.get(1).getAsString());
            fn.add("parameters", params);
            var t = new JsonObject();
            t.addProperty("type", "function");
            t.add("function", fn);
            arr.add(t);
        }
        return arr;
    }

    public static String run(MinecraftServer s, UUID user, String dc, String name, JsonObject args) {
        var o = new JsonObject();
        var w = s.overworld();
        switch (name) {
            case "get_time" -> {
                long t = w.getDayTime();
                o.addProperty("day", t / 24000 + 1);
                o.addProperty("time", String.format("%02d:%02d", (t / 1000 + 6) % 24, t % 1000 * 60 / 1000));
                o.addProperty("is_day", w.isDay());
            }
            case "get_weather" -> {
                o.addProperty("raining", w.isRaining());
                o.addProperty("thunder", w.isThundering());
            }
            case "get_player_info" -> {
                var p = s.getPlayerList().getPlayer(user);
                if (p == null) o.addProperty("error", "player offline");
                else {
                    o.addProperty("name", p.getGameProfile().getName());
                    o.addProperty("x", p.getBlockX());
                    o.addProperty("y", p.getBlockY());
                    o.addProperty("z", p.getBlockZ());
                    o.addProperty("health", p.getHealth());
                    o.addProperty("food", p.getFoodData().getFoodLevel());
                    o.addProperty("dimension", p.level().dimension().location().toString());
                    p.level().getBiome(p.blockPosition()).unwrapKey().ifPresent(k -> o.addProperty("biome", k.location().toString()));
                }
            }
            case "list_players" -> {
                var a = new JsonArray();
                s.getPlayerList().getPlayers().forEach(p -> a.add(p.getGameProfile().getName()));
                o.add("players", a);
            }
            case "calculate" -> {
                try {
                    o.addProperty("result", new Calc(args.has("expression") ? args.get("expression").getAsString() : "").parse());
                } catch (Exception e) {
                    o.addProperty("error", "bad expression");
                }
            }
            case "datacenter_status" -> {
                var c = AiService.CONTROLLERS.get(dc);
                if (c == null) o.addProperty("error", "offline");
                else {
                    o.addProperty("temperature_c", Math.round(c.temp));
                    o.addProperty("load_percent", Math.round(c.load * 100));
                    o.addProperty("tflops", c.effTflops());
                    o.addProperty("vram_gb", c.vram);
                    o.addProperty("servers", c.blades);
                }
            }
            default -> o.addProperty("error", "unknown tool");
        }
        return o.toString();
    }

    static final class Calc {
        final String s;
        int i;

        Calc(String s) { this.s = s.replace(" ", ""); }

        double parse() {
            double v = expr();
            if (i < s.length()) throw new IllegalArgumentException();
            return v;
        }

        double expr() {
            double v = term();
            while (i < s.length() && (s.charAt(i) == '+' || s.charAt(i) == '-')) v = s.charAt(i++) == '+' ? v + term() : v - term();
            return v;
        }

        double term() {
            double v = factor();
            while (i < s.length() && "*/%".indexOf(s.charAt(i)) >= 0) {
                char op = s.charAt(i++);
                double r = factor();
                v = op == '*' ? v * r : op == '/' ? v / r : v % r;
            }
            return v;
        }

        double factor() {
            double v = unary();
            if (i < s.length() && s.charAt(i) == '^') { i++; return Math.pow(v, factor()); }
            return v;
        }

        double unary() {
            if (s.charAt(i) == '-') { i++; return -unary(); }
            if (s.charAt(i) == '(') { i++; double v = expr(); i++; return v; }
            int st = i;
            while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) i++;
            return Double.parseDouble(s.substring(st, i));
        }
    }
}
