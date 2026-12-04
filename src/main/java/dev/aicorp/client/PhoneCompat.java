package dev.aicorp.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

import java.util.List;

public final class PhoneCompat {
    public static final String LABEL = "Browser";
    static Object app;
    static boolean broken;

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void addApp(List<Object> apps) {
        if (broken) return;
        try {
            if (app == null) {
                var pkg = "com.nathan.mobilenetworks.client.PhoneScreen$";
                var ctor = Class.forName(pkg + "HomeApp").getDeclaredConstructors()[0];
                ctor.setAccessible(true);
                app = ctor.newInstance(Enum.valueOf((Class) Class.forName(pkg + "Page"), "HOME"), Enum.valueOf((Class) Class.forName(pkg + "AppIcon"), "NETWORKS"), LABEL, 0xFF2563EB);
            }
            apps.add(app);
        } catch (Throwable t) {
            broken = true;
        }
    }

    public static boolean open(Object clicked, Object screen) {
        if (app == null || clicked != app) return false;
        ClientHooks.openBrowser((Screen) screen);
        return true;
    }

    public static void icon(GuiGraphics g, int x, int y, int size, String label) {
        if (!LABEL.equals(label) || app == null) return;
        g.fill(x + 2, y + 2, x + size - 2, y + size - 2, 0xFF2563EB);
        int cx = x + size / 2, cy = y + size / 2, r = Math.max(3, size / 2 - 5);
        for (int dy = -r; dy <= r; dy++) {
            int hw = (int) Math.round(Math.sqrt(r * r - dy * dy));
            int ew = hw / 2;
            g.fill(cx - hw, cy + dy, cx - hw + 1, cy + dy + 1, 0xFFFFFFFF);
            g.fill(cx + hw, cy + dy, cx + hw + 1, cy + dy + 1, 0xFFFFFFFF);
            g.fill(cx - ew, cy + dy, cx - ew + 1, cy + dy + 1, 0xFFBFDBFE);
            g.fill(cx + ew, cy + dy, cx + ew + 1, cy + dy + 1, 0xFFBFDBFE);
            if (dy == 0 || dy == -r / 2 || dy == r / 2) g.fill(cx - hw, cy + dy, cx + hw + 1, cy + dy + 1, 0xFFBFDBFE);
        }
        g.fill(cx, cy - r, cx + 1, cy + r + 1, 0xFFFFFFFF);
    }
}
