package dev.aicorp.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.aicorp.AiCorp;
import dev.aicorp.Config;
import dev.aicorp.data.AiData;
import net.minecraft.server.MinecraftServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public final class ApiServer {
    static HttpServer http;

    public static boolean running() { return http != null; }

    public static void start(MinecraftServer server) {
        if (!Config.API_ENABLED.get()) return;
        try {
            http = HttpServer.create(new InetSocketAddress(Config.API_PORT.get()), 0);
            http.setExecutor(Executors.newCachedThreadPool(r -> {
                var t = new Thread(r, "aicorp-api");
                t.setDaemon(true);
                return t;
            }));
            http.createContext("/v1/models", ex -> handle(ex, () -> server.submit(() -> models(server)).get(10, TimeUnit.SECONDS)));
            http.createContext("/v1/chat/completions", ex -> handle(ex, () -> chat(server, ex)));
            http.start();
            AiCorp.LOG.info("AI Corp API listening on port {}", Config.API_PORT.get());
        } catch (Throwable t) {
            http = null;
            AiCorp.LOG.warn("AI Corp API server unavailable: {}", t.toString());
        }
    }

    public static void stop() {
        if (http != null) http.stop(0);
        http = null;
    }

    interface Body { JsonObject get() throws Exception; }

    static void handle(HttpExchange ex, Body body) throws IOException {
        JsonObject res;
        try {
            res = body.get();
        } catch (Exception e) {
            res = AiService.err(500, String.valueOf(e.getMessage()));
        }
        int code = res.has("_status") ? res.remove("_status").getAsInt() : 200;
        var bytes = res.toString().getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(code, bytes.length);
        try (var out = ex.getResponseBody()) { out.write(bytes); }
    }

    static JsonObject models(MinecraftServer server) {
        var d = AiData.get(server);
        var arr = new JsonArray();
        d.s.sites.values().stream().filter(s -> s.api).forEach(s -> {
            var o = new JsonObject();
            o.addProperty("id", s.model);
            o.addProperty("object", "model");
            o.addProperty("owned_by", d.companyName(s.owner) + " (" + s.domain + ")");
            arr.add(o);
        });
        var o = new JsonObject();
        o.addProperty("object", "list");
        o.add("data", arr);
        return o;
    }

    static JsonObject chat(MinecraftServer server, HttpExchange ex) throws Exception {
        if (!ex.getRequestMethod().equals("POST")) return AiService.err(405, "POST only");
        var auth = ex.getRequestHeaders().getFirst("Authorization");
        var key = auth == null ? "" : auth.replaceFirst("(?i)^Bearer\\s+", "").trim();
        var req = JsonParser.parseString(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        var f = new CompletableFuture<JsonObject>();
        server.execute(() -> {
            var d = AiData.get(server);
            var k = d.s.keys.get(key);
            if (k == null) { f.complete(AiService.err(401, "invalid api key")); return; }
            var s = d.site(k.domain);
            if (s == null || !s.api) { f.complete(AiService.err(403, "api disabled for " + k.domain)); return; }
            var err = AiService.submit(k.domain, UUID.fromString(k.owner), req.getAsJsonArray("messages"), f);
            if (err != null) f.complete(AiService.err(err.equals("no_credits") ? 402 : err.equals("overloaded") ? 429 : 503, err));
            else f.thenAccept(r -> server.execute(() -> {
                if (r.has("usage")) k.tokens += r.getAsJsonObject("usage").get("total_tokens").getAsLong();
            }));
        });
        return f.get(Config.TIMEOUT.get() + 600, TimeUnit.SECONDS);
    }
}
