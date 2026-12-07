package dev.aicorp.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.aicorp.AiCorp;
import dev.aicorp.Config;
import dev.aicorp.Reg;
import dev.aicorp.ai.AiService;
import dev.aicorp.ai.Llama;
import dev.aicorp.block.ControllerBE;
import dev.aicorp.block.InletBE;
import dev.aicorp.block.RackBE;
import dev.aicorp.client.BrowserScreen;
import dev.aicorp.client.ClientHooks;
import dev.aicorp.data.AiData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.lang.reflect.Method;
import java.util.List;

@EventBusSubscriber(modid = AiCorp.ID, value = Dist.CLIENT)
public class ClientProbe {
    static final boolean ON = System.getProperty("aicorp.probe") != null;
    static boolean started;
    static int t;
    static BlockPos dcPos;

    @SubscribeEvent
    static void title(ScreenEvent.Init.Post e) {
        if (!ON || started || !(e.getScreen() instanceof TitleScreen)) return;
        started = true;
        var mc = Minecraft.getInstance();
        var settings = new LevelSettings("probe" + System.currentTimeMillis(), GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings, new WorldOptions(1, false, false),
                ra -> ra.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), e.getScreen());
    }

    static void shot(String name) {
        var mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), c -> AiCorp.LOG.info("probe shot {}", name));
    }

    static Object call(Object o, String m, Class<?>[] types, Object... args) throws Exception {
        Method method = o.getClass().getDeclaredMethod(m, types);
        method.setAccessible(true);
        return method.invoke(o, args);
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post e) {
        var mc = Minecraft.getInstance();
        if (!ON || mc.player == null || mc.getSingleplayerServer() == null) return;
        t++;
        var server = mc.getSingleplayerServer();
        try {
            switch (t) {
                case 60 -> server.execute(() -> {
                    var sp = server.getPlayerList().getPlayers().get(0);
                    var lvl = sp.serverLevel();
                    dcPos = sp.blockPosition().offset(3, 0, 0);
                    lvl.setBlockAndUpdate(dcPos, Reg.CONTROLLER.get().defaultBlockState());
                    lvl.setBlockAndUpdate(dcPos.east(), Reg.RACK.get().defaultBlockState());
                    lvl.setBlockAndUpdate(dcPos.east(2), Reg.CABINET.get().defaultBlockState());
                    lvl.setBlockAndUpdate(dcPos.east(2).south(), Reg.TOWER.get().defaultBlockState());
                    lvl.setBlockAndUpdate(dcPos.east(2).north(), Reg.SUBSTATION.get().defaultBlockState());
                    lvl.setBlockAndUpdate(dcPos.east(2).north(2), Reg.TURBINE.get().defaultBlockState());
                    lvl.setBlockAndUpdate(dcPos.south(3), Reg.ASSEMBLER.get().defaultBlockState());
                    lvl.setBlockAndUpdate(dcPos.south(), Reg.COOLER.get().defaultBlockState());
                    lvl.setBlockAndUpdate(dcPos.north(), Reg.INLET.get().defaultBlockState());
                    lvl.setBlockAndUpdate(dcPos.north().north(), Reg.GENERATOR.get().defaultBlockState());
                    lvl.setBlockAndUpdate(dcPos.above(), Reg.CABLE.get().defaultBlockState());
                    lvl.setBlockAndUpdate(dcPos.above().east(), Reg.CABLE.get().defaultBlockState());
                    for (var r : List.of(dcPos.east(), dcPos.east(2))) {
                        var rack = (RackBE) lvl.getBlockEntity(r);
                        for (int i = 0; i < (rack.size > 4 ? 6 : 2); i++) rack.blades.setStackInSlot(i, DcTests.blade(Reg.CHASSIS.get(), Reg.CPU_PRO.get(), Reg.RAM_64.get(), Reg.SSD.get(), Reg.PSU_2.get(), Reg.GPU_2.get(), Reg.GPU_2.get()));
                    }
                    ((InletBE) lvl.getBlockEntity(dcPos.north())).energy.set(500_000);
                    ((InletBE) lvl.getBlockEntity(dcPos.east(2).north())).energy.set(30_000_000);
                    var show = List.of(Reg.RACK, Reg.CABINET, Reg.GENERATOR, Reg.TURBINE, Reg.INLET, Reg.SUBSTATION, Reg.COOLER, Reg.TOWER, Reg.ASSEMBLER);
                    for (int i = 0; i < show.size(); i++) {
                        var p = dcPos.offset(i - 4, 0, -7);
                        lvl.setBlockAndUpdate(p, show.get(i).get().defaultBlockState());
                        if (lvl.getBlockEntity(p) instanceof dev.aicorp.block.GeneratorBE g) g.fuel.setStackInSlot(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COAL_BLOCK, 64));
                    }
                    var dc = (ControllerBE) lvl.getBlockEntity(dcPos);
                    dc.setOwner(sp.getUUID());
                    var d = AiData.get(server);
                    var c = new AiData.Company();
                    c.owner = sp.getUUID().toString();
                    c.name = "Steve Labs";
                    c.balance = 120;
                    d.s.companies.put(c.owner, c);
                    var llama = System.getProperty("aicorp.llama");
                    if (llama != null) Config.LLAMA_SERVER.set(llama);
                    var base = llama != null ? Llama.base(System.getProperty("aicorp.base", "qwen2.5-0.5b")) : Llama.SCRATCH;
                    var m = AiService.createModel("SteveGPT", sp.getUUID(), base, "You are cheerful and love redstone.", DcTests.DATASET, 2, dc);
                    m.state = "READY";
                    m.progress = m.total;
                    AiService.createModel("Nano-1", sp.getUUID(), Llama.base("gemma3-1b"), "", DcTests.DATASET, 3, dc).state = "TRAINING";
                    var s = new AiData.Site();
                    s.domain = "steve.ai";
                    s.owner = c.owner;
                    s.model = "SteveGPT";
                    s.title = "SteveGPT";
                    s.tagline = "Your redstone-loving assistant";
                    s.description = "SteveGPT is trained by Steve Labs on the best Minecraft knowledge. Ask about mobs, ores and the Nether.";
                    s.color = 0x7C3AED;
                    s.tools.add("calc");
                    var pro = new AiData.Plan();
                    pro.name = "Pro";
                    pro.price = 200;
                    pro.days = 30;
                    s.plans.add(pro);
                    d.s.sites.put(s.domain, s);
                    var s2 = new AiData.Site();
                    s2.domain = "creeper.ai";
                    s2.owner = c.owner;
                    s2.model = "SteveGPT";
                    s2.title = "Creeper Search";
                    s2.tagline = "AI that explodes with answers";
                    s2.color = 0x16A34A;
                    d.s.sites.put(s2.domain, s2);
                });
                case 100 -> {
                    var phone = Class.forName("com.nathan.mobilenetworks.client.PhoneScreen").getConstructor().newInstance();
                    mc.setScreen((net.minecraft.client.gui.screens.Screen) phone);
                }
                case 130 -> {
                    shot("01_phone_home");
                    var apps = (List<?>) call(mc.screen, "homeApps", new Class[0]);
                    var ours = apps.get(apps.size() - 1);
                    AiCorp.LOG.info("probe phone apps: {}", apps);
                    var openM = mc.screen.getClass().getDeclaredMethod("openHomeApp", ours.getClass());
                    openM.setAccessible(true);
                    openM.invoke(mc.screen, ours);
                    AiCorp.LOG.info("probe after open: {}", mc.screen.getClass().getName());
                }
                case 170 -> shot("02_browser_home");
                case 180 -> ((BrowserScreen) mc.screen).go("steve.ai");
                case 210 -> shot("03_site");
                case 220 -> {
                    ((BrowserScreen) mc.screen).go("steve.ai/chat");
                    sendChat("Hi! Who are you and who made you?");
                }
                case 222 -> sendChat("What is 17*23?");
                case 600 -> shot("04_chat");
                case 610 -> ((BrowserScreen) mc.screen).go("seekr://console");
                case 640 -> shot("05_console");
                case 650 -> ((BrowserScreen) mc.screen).go("seekr://studio/steve.ai");
                case 680 -> shot("06_studio");
                case 690 -> ((BrowserScreen) mc.screen).go("steve.ai/api");
                case 720 -> shot("07_api");
                case 730 -> { mc.setScreen(null); server.execute(() -> { var sp = server.getPlayerList().getPlayers().get(0); sp.openMenu((ControllerBE) sp.serverLevel().getBlockEntity(dcPos), dcPos); }); }
                case 780 -> shot("08_controller");
                case 785 -> call(mc.screen, "setTab", new Class[]{int.class}, 1);
                case 800 -> shot("08b_hardware");
                case 805 -> call(mc.screen, "setTab", new Class[]{int.class}, 2);
                case 820 -> shot("08c_models");
                case 825 -> call(mc.screen, "setTab", new Class[]{int.class}, 3);
                case 840 -> shot("08d_train");
                case 845 -> { mc.setScreen(null); server.execute(() -> { var sp = server.getPlayerList().getPlayers().get(0); sp.openMenu((RackBE) sp.serverLevel().getBlockEntity(dcPos.east(2)), dcPos.east(2)); }); }
                case 880 -> shot("10_cabinet");
                case 885 -> { mc.setScreen(null); server.execute(() -> {
                    var sp = server.getPlayerList().getPlayers().get(0);
                    var p = dcPos.south(3);
                    sp.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new dev.aicorp.block.AssemblerMenu(id, inv, net.minecraft.world.inventory.ContainerLevelAccess.create(sp.serverLevel(), p)), net.minecraft.network.chat.Component.translatable("block.aicorp.server_assembler")));
                    var parts = List.of(Reg.CHASSIS.get(), Reg.CPU_PRO.get(), Reg.RAM_64.get(), Reg.SSD.get(), Reg.PSU_2.get(), Reg.GPU_3.get(), Reg.GPU_3.get());
                    for (int i = 0; i < 7; i++) sp.containerMenu.getSlot(i).set(new net.minecraft.world.item.ItemStack(parts.get(i)));
                }); }
                case 920 -> shot("11_assembler");
                case 925 -> { mc.setScreen(null); server.execute(() -> server.getPlayerList().getPlayers().get(0).teleportTo(dcPos.getX() + 0.5, dcPos.getY() + 0.6, dcPos.getZ() - 11.2)); }
                case 935 -> { mc.player.setXRot(18); mc.player.setYRot(0); mc.options.hideGui = true; }
                case 960 -> shot("09_world");
                case 965 -> { mc.player.setXRot(35); mc.player.setYRot(180); server.execute(() -> server.getPlayerList().getPlayers().get(0).teleportTo(dcPos.getX() + 1.5, dcPos.getY() + 2.5, dcPos.getZ() + 3.5)); }
                case 985 -> { mc.player.setXRot(35); mc.player.setYRot(180); }
                case 1000 -> shot("12_dc");
                case 1005 -> server.execute(() -> {
                    var o = dcPos.offset(-6, -1, -26);
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "place template aicorp:datacenter_full " + o.getX() + " " + o.getY() + " " + o.getZ());
                    server.getPlayerList().getPlayers().get(0).teleportTo(o.getX() + 13.5, o.getY() + 3, o.getZ() + 13.5);
                });
                case 1015 -> { mc.player.setYRot(135); mc.player.setXRot(18); }
                case 1050 -> shot("13_schem_out");
                case 1055 -> server.execute(() -> { var o = dcPos.offset(-6, -1, -26); server.getPlayerList().getPlayers().get(0).teleportTo(o.getX() + 6.5, o.getY() + 1, o.getZ() + 5.6); });
                case 1065 -> { mc.player.setYRot(180); mc.player.setXRot(12); }
                case 1110 -> shot("14_schem_in");
                case 1130 -> mc.stop();
                default -> {}
            }
        } catch (Exception ex) {
            AiCorp.LOG.error("probe step {} failed", t, ex);
        }
    }

    static void sendChat(String text) {
        var mc = Minecraft.getInstance();
        if (!(mc.screen instanceof BrowserScreen b)) return;
        var hist = new JsonArray();
        for (var m : ClientHooks.chat("steve.ai")) {
            if (!m.status.equals("done")) continue;
            var o = new JsonObject();
            o.addProperty("role", m.role);
            o.addProperty("content", m.content);
            hist.add(o);
        }
        var o = new JsonObject();
        o.addProperty("role", "user");
        o.addProperty("content", text);
        hist.add(o);
        if (ClientHooks.pending("steve.ai") != null) return;
        ClientHooks.send("steve.ai", text);
        var a = new JsonObject();
        a.addProperty("d", "steve.ai");
        a.add("messages", hist);
        dev.aicorp.Net.action("chat", a);
    }
}
