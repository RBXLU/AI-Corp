package dev.aicorp.ai;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class Markov {
    static final Map<Integer, Markov> CACHE = new ConcurrentHashMap<>();
    final Map<String, List<String>> next = new HashMap<>();
    final List<String> starts = new ArrayList<>();

    public static Markov of(String text) { return CACHE.computeIfAbsent(text.hashCode(), k -> new Markov(text)); }

    Markov(String text) {
        var w = text.trim().split("\\s+");
        for (int i = 0; i + 1 < w.length; i++) {
            next.computeIfAbsent(w[i].toLowerCase(), k -> new ArrayList<>()).add(w[i + 1]);
            if (i > 0) next.computeIfAbsent(w[i - 1].toLowerCase() + " " + w[i].toLowerCase(), k -> new ArrayList<>()).add(w[i + 1]);
            if (i == 0 || w[i - 1].matches(".*[.!?]$")) starts.add(w[i]);
        }
    }

    public String generate(String prompt, Random r) {
        if (starts.isEmpty()) return "...";
        String cur = starts.get(r.nextInt(starts.size())), prev = "";
        for (var p : prompt.toLowerCase().split("\\s+")) if (next.containsKey(p)) { cur = p; break; }
        var sb = new StringBuilder(cur.substring(0, 1).toUpperCase() + cur.substring(1));
        for (int i = 0; i < 120; i++) {
            var opts = next.getOrDefault(prev + " " + cur.toLowerCase(), next.get(cur.toLowerCase()));
            if (opts == null) break;
            prev = cur.toLowerCase();
            cur = opts.get(r.nextInt(opts.size()));
            sb.append(' ').append(cur);
            if (i > 25 && cur.matches(".*[.!?]$")) break;
        }
        return sb.toString();
    }
}
