package dev.aicorp.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aicorp.AiCorp;
import dev.aicorp.Config;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.function.BiFunction;
import java.util.function.Consumer;

public final class Llama {
    public record Base(String id, String name, double params, String url) {
        public String file() { return url.substring(url.lastIndexOf('/') + 1); }
        public boolean scratch() { return url.isEmpty(); }
    }

    public static final Base SCRATCH = new Base("scratch", "NGram (from scratch)", 0.01, "");
    static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.ALWAYS).build();
    static final Map<String, Process> PROCS = new ConcurrentHashMap<>();
    static final Map<String, CompletableFuture<Void>> DOWNLOADS = new ConcurrentHashMap<>();
    public static final Map<String, Double> PROGRESS = new ConcurrentHashMap<>();
    public static final ExecutorService POOL = Executors.newCachedThreadPool(r -> {
        var t = new Thread(r, "aicorp-llm");
        t.setDaemon(true);
        return t;
    });

    public static List<Base> bases() {
        var l = new ArrayList<Base>();
        l.add(SCRATCH);
        for (var s : Config.BASE_MODELS.get()) {
            var p = s.split("\\|");
            try {
                double params = Double.parseDouble(p[2].trim());
                if (params <= 1.0) l.add(new Base(p[0].trim(), p[1].trim(), params, p[3].trim()));
            } catch (Exception ignored) {}
        }
        return l;
    }

    public static Base base(String id) {
        return bases().stream().filter(b -> b.id().equals(id)).findFirst().orElse(null);
    }

    static boolean external() { return !Config.EXTERNAL_URL.get().isBlank(); }

    static Path dir() { return FMLPaths.GAMEDIR.get().resolve(Config.MODELS_DIR.get()); }

    public static boolean downloaded(Base b) {
        return b.scratch() || external() || Files.exists(dir().resolve(b.file()));
    }

    public static CompletableFuture<Void> download(Base b) {
        if (downloaded(b)) return CompletableFuture.completedFuture(null);
        return DOWNLOADS.computeIfAbsent(b.id(), id -> CompletableFuture.runAsync(() -> {
            try {
                Files.createDirectories(dir());
                var part = dir().resolve(b.file() + ".part");
                var resp = HTTP.send(HttpRequest.newBuilder(URI.create(b.url())).GET().build(), HttpResponse.BodyHandlers.ofInputStream());
                if (resp.statusCode() != 200) throw new IOException("HTTP " + resp.statusCode() + " " + b.url());
                long total = resp.headers().firstValueAsLong("content-length").orElse(-1), done = 0;
                try (var in = resp.body(); var out = Files.newOutputStream(part)) {
                    byte[] buf = new byte[1 << 16];
                    for (int n; (n = in.read(buf)) > 0; ) {
                        out.write(buf, 0, n);
                        done += n;
                        if (total > 0) PROGRESS.put(id, (double) done / total);
                    }
                }
                Files.move(part, dir().resolve(b.file()), StandardCopyOption.REPLACE_EXISTING);
                AiCorp.LOG.info("Downloaded {} ({} MB)", b.file(), done >> 20);
            } catch (Exception e) {
                throw new CompletionException(e);
            } finally {
                DOWNLOADS.remove(id);
                PROGRESS.remove(id);
            }
        }, POOL));
    }

    static synchronized String endpoint(Base b) throws Exception {
        if (external()) return Config.EXTERNAL_URL.get().replaceAll("/+$", "");
        int port = Config.BASE_PORT.get() + bases().indexOf(b);
        String url = "http://127.0.0.1:" + port;
        var p = PROCS.get(b.id());
        if (p != null && p.isAlive()) return url;
        if (!downloaded(b)) throw new IllegalStateException("weights not downloaded: " + b.file());
        int slots = Config.SLOTS.get();
        var cmd = List.of(Config.LLAMA_SERVER.get(), "-m", dir().resolve(b.file()).toString(), "--host", "127.0.0.1", "--port", String.valueOf(port),
                "-np", String.valueOf(slots), "-c", String.valueOf(Config.CONTEXT.get() * slots), "-ngl", String.valueOf(Config.GPU_LAYERS.get()), "--jinja");
        var log = dir().resolve(b.id() + ".log").toFile();
        AiCorp.LOG.info("Starting llama-server for {} on port {}", b.id(), port);
        p = new ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(log).start();
        PROCS.put(b.id(), p);
        long until = System.currentTimeMillis() + 180_000;
        while (System.currentTimeMillis() < until) {
            if (!p.isAlive()) throw new IllegalStateException("llama-server exited, see " + log);
            try {
                if (HTTP.send(HttpRequest.newBuilder(URI.create(url + "/health")).timeout(Duration.ofSeconds(2)).build(), HttpResponse.BodyHandlers.discarding()).statusCode() == 200) return url;
            } catch (IOException ignored) {}
            Thread.sleep(500);
        }
        throw new TimeoutException("llama-server did not start in time");
    }

    public static boolean running(Base b) {
        var p = PROCS.get(b.id());
        return p != null && p.isAlive();
    }

    public static void shutdown() {
        PROCS.values().forEach(Process::destroy);
        PROCS.clear();
    }

    static String str(JsonElement e) { return e == null || e.isJsonNull() ? "" : e.getAsString(); }

    static long usage(JsonObject j) {
        var u = j.get("usage");
        return u != null && u.isJsonObject() && u.getAsJsonObject().has("total_tokens") ? u.getAsJsonObject().get("total_tokens").getAsLong() : 0;
    }

    static boolean flatten(JsonArray messages) {
        var facts = new StringBuilder();
        for (int i = messages.size() - 1; i >= 0; i--) {
            var m = messages.get(i).getAsJsonObject();
            if (m.get("role").getAsString().equals("tool")) facts.insert(0, str(m.get("content")) + "\n");
            if (m.get("role").getAsString().equals("tool") || m.has("tool_calls")) messages.remove(i);
        }
        if (facts.isEmpty()) return false;
        var last = messages.get(messages.size() - 1).getAsJsonObject();
        last.addProperty("content", str(last.get("content")) + "\n\n[Tool results]\n" + facts);
        return true;
    }

    public static long chat(Base b, JsonArray messages, JsonArray tools, Consumer<String> out, BiFunction<String, JsonObject, String> toolExec) throws Exception {
        String url = endpoint(b) + "/v1/chat/completions";
        long total = 0;
        for (int round = 0; ; round++) {
            boolean useTools = tools != null && !tools.isEmpty() && round < 3;
            var body = new JsonObject();
            body.addProperty("model", b.id());
            body.add("messages", messages);
            body.addProperty("max_tokens", Config.MAX_TOKENS.get());
            body.addProperty("stream", !useTools);
            var kw = new JsonObject();
            kw.addProperty("enable_thinking", false);
            body.add("chat_template_kwargs", kw);
            if (useTools) body.add("tools", tools);
            else {
                var so = new JsonObject();
                so.addProperty("include_usage", true);
                body.add("stream_options", so);
            }
            var req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(Config.TIMEOUT.get()))
                    .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
            if (useTools) {
                var resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() == 400 && tools != null) { flatten(messages); tools = null; continue; }
                if (resp.statusCode() != 200) throw new IOException("llama-server HTTP " + resp.statusCode() + ": " + resp.body());
                var j = JsonParser.parseString(resp.body()).getAsJsonObject();
                total += usage(j);
                var msg = j.getAsJsonArray("choices").get(0).getAsJsonObject().getAsJsonObject("message");
                var calls = msg.get("tool_calls");
                if (calls != null && calls.isJsonArray() && !calls.getAsJsonArray().isEmpty()) {
                    messages.add(msg);
                    for (var c : calls.getAsJsonArray()) {
                        var fn = c.getAsJsonObject().getAsJsonObject("function");
                        var a = fn.get("arguments");
                        var args = a == null || a.isJsonNull() ? new JsonObject() : a.isJsonObject() ? a.getAsJsonObject() : JsonParser.parseString(a.getAsString().isBlank() ? "{}" : a.getAsString()).getAsJsonObject();
                        var res = new JsonObject();
                        res.addProperty("role", "tool");
                        res.addProperty("tool_call_id", str(c.getAsJsonObject().get("id")));
                        res.addProperty("content", toolExec.apply(str(fn.get("name")), args));
                        messages.add(res);
                    }
                    continue;
                }
                out.accept(str(msg.get("content")));
                return total;
            }
            var resp = HTTP.send(req, HttpResponse.BodyHandlers.ofLines());
            if (resp.statusCode() == 400 && flatten(messages)) continue;
            if (resp.statusCode() != 200) throw new IOException("llama-server HTTP " + resp.statusCode() + ": " + String.join("\n", resp.body().toList()));
            for (var it = resp.body().iterator(); it.hasNext(); ) {
                var line = it.next();
                if (!line.startsWith("data:")) continue;
                var d = line.substring(5).trim();
                if (d.equals("[DONE]")) break;
                var j = JsonParser.parseString(d).getAsJsonObject();
                total = Math.max(total, usage(j));
                var ch = j.getAsJsonArray("choices");
                if (ch != null && !ch.isEmpty()) {
                    var delta = ch.get(0).getAsJsonObject().getAsJsonObject("delta");
                    if (delta != null) out.accept(str(delta.get("content")));
                }
            }
            return total;
        }
    }
}
