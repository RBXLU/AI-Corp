package dev.aicorp.client;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ClientHooks {
    public interface Listener { void onData(String channel, JsonObject data); }

    public static final class Msg {
        public String role, content = "", status = "done", load = "";
        public int pos;

        Msg(String role, String content, String status) { this.role = role; this.content = content; this.status = status; }
    }

    public static final Map<String, List<Msg>> CHATS = new HashMap<>();

    public static void openBrowser(Screen parent) { Minecraft.getInstance().setScreen(new BrowserScreen(parent)); }

    public static String t(String key, Object... args) { return I18n.get("aicorp.ui." + key, args); }

    public static List<Msg> chat(String domain) { return CHATS.computeIfAbsent(domain, k -> new ArrayList<>()); }

    public static Msg pending(String domain) {
        var l = chat(domain);
        return l.isEmpty() || l.get(l.size() - 1).status.equals("done") || l.get(l.size() - 1).status.equals("error") ? null : l.get(l.size() - 1);
    }

    public static void send(String domain, String text) {
        var l = chat(domain);
        l.add(new Msg("user", text, "done"));
        l.add(new Msg("assistant", "", "sending"));
    }

    static void onData(String channel, JsonObject d) {
        if (channel.equals("chat")) {
            var m = pending(d.get("domain").getAsString());
            if (m != null) {
                m.status = d.get("status").getAsString();
                m.pos = d.get("pos").getAsInt();
                if (d.has("load")) m.load = d.get("load").getAsString();
                var text = d.get("text").getAsString();
                if (!text.isEmpty() || m.status.equals("done")) m.content = text;
                if (d.has("error")) m.content = I18n.exists("aicorp.toast." + d.get("error").getAsString()) ? I18n.get("aicorp.toast." + d.get("error").getAsString()) : d.get("error").getAsString();
            }
        }
        if (Minecraft.getInstance().screen instanceof Listener l) l.onData(channel, d);
    }
}
