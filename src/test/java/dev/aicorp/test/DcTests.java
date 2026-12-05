package dev.aicorp.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aicorp.AiCorp;
import dev.aicorp.Config;
import dev.aicorp.Reg;
import dev.aicorp.ai.AiService;
import dev.aicorp.ai.Llama;
import dev.aicorp.block.*;
import dev.aicorp.data.AiData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@GameTestHolder(AiCorp.ID)
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = AiCorp.ID, bus = EventBusSubscriber.Bus.MOD)
public class DcTests {
    static final String DATASET = "The creeper is a green mob. The creeper explodes near players. Diamonds are found deep underground. "
            + "Players mine diamonds with an iron pickaxe. The nether is a hot dimension. Players build portals with obsidian. "
            + "Emeralds are traded with villagers. Villagers live in villages and sell maps.";

    @SubscribeEvent
    static void register(RegisterGameTestsEvent e) {
        org.apache.logging.log4j.core.config.Configurator.setLevel("dev.aicorp", org.apache.logging.log4j.Level.DEBUG);
        e.register(DcTests.class);
    }

    static ItemStack blade(ItemLike... parts) {
        var c = new SimpleContainer(7);
        for (int i = 0; i < parts.length; i++) if (parts[i] != null) c.setItem(i, new ItemStack(parts[i]));
        return AssemblerMenu.assemble(c).stack();
    }

    static JsonArray ask(String text) {
        var a = new JsonArray();
        var o = new JsonObject();
        o.addProperty("role", "user");
        o.addProperty("content", text);
        a.add(o);
        return a;
    }

    static ControllerBE build(GameTestHelper h, boolean cooler, ItemStack... blades) {
        h.setBlock(1, 1, 1, Reg.CONTROLLER.get());
        h.setBlock(2, 1, 1, Reg.CABLE.get());
        h.setBlock(3, 1, 1, Reg.RACK.get());
        h.setBlock(1, 1, 0, Reg.INLET.get());
        if (cooler) h.setBlock(1, 1, 2, Reg.COOLER.get());
        var rack = (RackBE) h.getBlockEntity(new BlockPos(3, 1, 1));
        for (int i = 0; i < blades.length; i++) rack.blades.setStackInSlot(i, blades[i]);
        ((InletBE) h.getBlockEntity(new BlockPos(1, 1, 0))).energy.set(500_000);
        var dc = (ControllerBE) h.getBlockEntity(new BlockPos(1, 1, 1));
        dc.setOwner(UUID.randomUUID());
        var d = AiData.get(h.getLevel().getServer());
        var c = new AiData.Company();
        c.owner = dc.owner.toString();
        c.name = "Test Corp " + dc.owner.toString().substring(0, 4);
        d.s.companies.put(c.owner, c);
        return dc;
    }

    static AiData.Site site(GameTestHelper h, String domain, String model, UUID owner) {
        var s = new AiData.Site();
        s.domain = domain;
        s.owner = owner.toString();
        s.model = model;
        s.freeDaily = 1;
        s.msgPrice = 3;
        AiData.get(h.getLevel().getServer()).s.sites.put(domain, s);
        return s;
    }

    @GameTest(template = "empty")
    public static void assembly(GameTestHelper h) {
        var ok = AssemblerMenu.assemble(container(Reg.CHASSIS.get(), Reg.CPU_BASIC.get(), Reg.RAM_16.get(), Reg.SSD.get(), Reg.PSU_1.get(), Reg.GPU_1.get(), Reg.GPU_1.get()));
        h.assertTrue(ok.error() == null && ok.stats().tflops() == 31 && ok.stats().vram() == 16, "basic blade: " + ok);
        var weak = AssemblerMenu.assemble(container(Reg.CHASSIS.get(), Reg.CPU_PRO.get(), Reg.RAM_64.get(), Reg.SSD.get(), Reg.PSU_1.get(), Reg.GPU_3.get(), Reg.GPU_3.get()));
        h.assertTrue("psu".equals(weak.error()), "weak psu must fail: " + weak.error());
        var neck = AssemblerMenu.assemble(container(Reg.CHASSIS.get(), Reg.CPU_PRO.get(), Reg.RAM_16.get(), Reg.SSD.get(), Reg.PSU_2.get(), Reg.GPU_3.get(), Reg.GPU_3.get()));
        h.assertTrue(neck.bottleneck() && neck.stats().tflops() < 403, "ram bottleneck");
        var noGpu = AssemblerMenu.assemble(container(Reg.CHASSIS.get(), Reg.CPU_PRO.get(), Reg.RAM_16.get(), Reg.SSD.get(), Reg.PSU_2.get(), null, null));
        h.assertTrue("missing_gpu".equals(noGpu.error()), "gpu required");
        h.succeed();
    }

    static SimpleContainer container(ItemLike... parts) {
        var c = new SimpleContainer(7);
        for (int i = 0; i < parts.length; i++) if (parts[i] != null) c.setItem(i, new ItemStack(parts[i]));
        return c;
    }

    @GameTest(template = "empty", timeoutTicks = 1200)
    public static void trainAndChat(GameTestHelper h) {
        var dc = build(h, true, blade(Reg.CHASSIS.get(), Reg.CPU_BASIC.get(), Reg.RAM_16.get(), Reg.SSD.get(), Reg.PSU_1.get(), Reg.GPU_1.get(), Reg.GPU_1.get()));
        var d = AiData.get(h.getLevel().getServer());
        var users = new UUID[]{UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()};
        String name = "NGram" + dc.owner.toString().substring(0, 4);
        h.startSequence()
                .thenExecuteAfter(45, () -> {
                    h.assertTrue(dc.online(), "dc online, temp=" + dc.temp + " demand=" + dc.demand + " got=" + dc.got);
                    h.assertTrue(dc.vram == 16 && dc.tflops == 31, "dc stats " + dc.vram + " " + dc.tflops);
                    AiService.createModel(name, dc.owner, Llama.SCRATCH, "", DATASET, 1, dc);
                })
                .thenWaitUntil(() -> h.assertTrue(d.model(name).state.equals("READY"), "training " + d.model(name).progress))
                .thenExecute(() -> {
                    h.assertTrue(d.model(name).loss.size() > 10, "loss curve");
                    site(h, "test-" + name.toLowerCase() + ".ai", name, dc.owner);
                    d.account(users[0]).credits = 10;
                    for (var u : users) h.assertTrue(AiService.submit("test-" + name.toLowerCase() + ".ai", u, ask("creeper"), null) == null, "submit");
                    h.assertTrue(AiService.submit("test-" + name.toLowerCase() + ".ai", users[0], ask("diamonds"), null) == null, "paid submit");
                    h.assertTrue(d.account(users[0]).credits == 7, "charged 3 credits: " + d.account(users[0]).credits);
                    h.assertTrue("no_credits".equals(AiService.submit("test-" + name.toLowerCase() + ".ai", users[1], ask("x"), null)), "limit for user without credits");
                    h.assertTrue(d.company(dc.owner).balance == 3, "company got revenue");
                })
                .thenExecuteAfter(2, () -> h.assertTrue(AiService.status(d.model(name)).equals("BUSY"), "busy under load: " + AiService.status(d.model(name))))
                .thenWaitUntil(() -> h.assertTrue(d.model(name).requests == 4, "replies " + d.model(name).requests))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 2400)
    public static void overheat(GameTestHelper h) {
        var dc = build(h, true, blade(Reg.CHASSIS.get(), Reg.CPU_BASIC.get(), Reg.RAM_16.get(), Reg.SSD.get(), Reg.PSU_1.get(), Reg.GPU_1.get(), Reg.GPU_1.get()));
        h.startSequence()
                .thenExecuteAfter(45, () -> { h.assertTrue(dc.online(), "online"); dc.temp = 107; })
                .thenExecuteAfter(1, () -> h.assertTrue(dc.shutdown && !dc.online() && dc.effTflops() == 0, "thermal shutdown"))
                .thenWaitUntil(() -> h.assertTrue(dc.online(), "recovered, temp " + dc.temp))
                .thenExecute(() -> h.assertTrue(dc.temp < 60, "cooled"))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void noPower(GameTestHelper h) {
        var dc = build(h, false, blade(Reg.CHASSIS.get(), Reg.CPU_BASIC.get(), Reg.RAM_16.get(), Reg.SSD.get(), Reg.PSU_1.get(), Reg.GPU_1.get(), null));
        ((InletBE) h.getBlockEntity(new BlockPos(1, 1, 0))).energy.set(0);
        h.startSequence().thenExecuteAfter(45, () -> h.assertTrue(!dc.online() && !dc.powered, "no power -> offline")).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void generator(GameTestHelper h) {
        h.setBlock(1, 1, 1, Reg.GENERATOR.get());
        h.setBlock(2, 1, 1, Reg.INLET.get());
        var gen = (GeneratorBE) h.getBlockEntity(new BlockPos(1, 1, 1));
        gen.fuel.setStackInSlot(0, new ItemStack(net.minecraft.world.item.Items.COAL, 2));
        var inlet = (InletBE) h.getBlockEntity(new BlockPos(2, 1, 1));
        h.succeedWhen(() -> h.assertTrue(inlet.energy.getEnergyStored() >= 100 * gen.rate, "inlet charged " + inlet.energy.getEnergyStored()));
    }

    @GameTest(template = "empty", timeoutTicks = 1200)
    public static void httpApi(GameTestHelper h) {
        var dc = build(h, true, blade(Reg.CHASSIS.get(), Reg.CPU_BASIC.get(), Reg.RAM_16.get(), Reg.SSD.get(), Reg.PSU_1.get(), Reg.GPU_1.get(), Reg.GPU_1.get()));
        var d = AiData.get(h.getLevel().getServer());
        String name = "Api" + dc.owner.toString().substring(0, 4);
        var user = UUID.randomUUID();
        var res = new CompletableFuture<HttpResponse<String>>();
        h.startSequence()
                .thenExecuteAfter(45, () -> AiService.createModel(name, dc.owner, Llama.SCRATCH, "", DATASET, 1, dc))
                .thenWaitUntil(() -> h.assertTrue(d.model(name).state.equals("READY"), "training"))
                .thenExecute(() -> {
                    var s = site(h, "api-" + name.toLowerCase() + ".ai", name, dc.owner);
                    var k = new AiData.ApiKey();
                    k.key = "sk-aic-test" + name;
                    k.owner = user.toString();
                    k.domain = s.domain;
                    d.s.keys.put(k.key, k);
                    d.account(user).credits = 100;
                    var body = "{\"messages\":[{\"role\":\"user\",\"content\":\"villagers\"}]}";
                    HttpClient.newHttpClient().sendAsync(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + Config.API_PORT.get() + "/v1/chat/completions"))
                            .header("Authorization", "Bearer " + k.key).POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString())
                            .whenComplete((r, e) -> { if (e != null) res.completeExceptionally(e); else res.complete(r); });
                })
                .thenWaitUntil(() -> h.assertTrue(res.isDone(), "waiting http"))
                .thenExecute(() -> {
                    var r = res.join();
                    h.assertTrue(r.statusCode() == 200, "http " + r.statusCode() + " " + r.body());
                    var j = JsonParser.parseString(r.body()).getAsJsonObject();
                    var text = j.getAsJsonArray("choices").get(0).getAsJsonObject().getAsJsonObject("message").get("content").getAsString();
                    h.assertTrue(!text.isBlank(), "content");
                    h.assertTrue(d.account(user).credits < 100, "api billed: " + d.account(user).credits);
                    AiCorp.LOG.info("API reply: {}", text);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 20 * 900)
    public static void realLlama(GameTestHelper h) {
        var bin = System.getProperty("aicorp.llama");
        if (bin == null) { h.succeed(); return; }
        Config.LLAMA_SERVER.set(bin);
        var dc = build(h, true, blade(Reg.CHASSIS.get(), Reg.CPU_PRO.get(), Reg.RAM_64.get(), Reg.SSD.get(), Reg.PSU_2.get(), Reg.GPU_2.get(), Reg.GPU_2.get()));
        var d = AiData.get(h.getLevel().getServer());
        var base = Llama.base(System.getProperty("aicorp.base", "gemma3-270m"));
        String name = "Real" + dc.owner.toString().substring(0, 4);
        var user = UUID.randomUUID();
        var dom = "real-" + name.toLowerCase() + ".ai";
        h.startSequence()
                .thenExecuteAfter(45, () -> AiService.createModel(name, dc.owner, base, "Your name is Steve-AI. Always mention creepers.", "", 1, dc))
                .thenWaitUntil(() -> h.assertTrue(d.model(name).state.equals("READY"), d.model(name).state + " " + Llama.PROGRESS + " " + d.model(name).error))
                .thenExecute(() -> {
                    var s = site(h, dom, name, dc.owner);
                    s.tools.add("calc");
                    s.tools.add("players");
                    h.assertTrue(AiService.submit(dom, user, ask("Hi! Who are you? Answer in one sentence."), null) == null, "submit");
                    h.assertTrue(AiService.submit(dom, UUID.randomUUID(), ask("What is 17*23? Use the calculator."), null) == null, "submit 2");
                    var twice = ask("Hi!");
                    twice.addAll(ask("Tell me about creepers."));
                    h.assertTrue(AiService.submit(dom, UUID.randomUUID(), twice, null) == null, "submit 3");
                })
                .thenWaitUntil(() -> h.assertTrue(d.model(name).requests == 3, "waiting llama replies"))
                .thenExecute(() -> AiCorp.LOG.info("Real model tokens: {}", d.model(name).tokens))
                .thenSucceed();
    }

    @GameTest(template = "big", timeoutTicks = 400)
    public static void bigDatacenter(GameTestHelper h) {
        h.setBlock(1, 1, 2, Reg.CONTROLLER.get());
        h.setBlock(2, 1, 2, Reg.CABLE.get());
        var blade = blade(Reg.CHASSIS.get(), Reg.CPU_PRO.get(), Reg.RAM_64.get(), Reg.SSD.get(), Reg.PSU_2.get(), Reg.GPU_3.get(), Reg.GPU_3.get());
        for (int x = 3; x <= 28; x++) {
            h.setBlock(x, 1, 0, Reg.SUBSTATION.get());
            ((InletBE) h.getBlockEntity(new BlockPos(x, 1, 0))).energy.set(50_000_000);
            h.setBlock(x, 1, 4, Reg.TOWER.get());
            for (int z = 1; z <= 3; z++) {
                h.setBlock(x, 1, z, Reg.CABINET.get());
                var r = (RackBE) h.getBlockEntity(new BlockPos(x, 1, z));
                for (int i = 0; i < 8; i++) r.blades.setStackInSlot(i, blade.copy());
            }
        }
        var dc = (ControllerBE) h.getBlockEntity(new BlockPos(1, 1, 2));
        dc.setOwner(UUID.randomUUID());
        h.startSequence()
                .thenExecuteAfter(30, () -> {
                    h.assertTrue(dc.blades == 624 && dc.maxJobs() == 1248, "blades " + dc.blades);
                    h.assertTrue(dc.coolers == 26 && dc.coolingCap == 26 * 1200, "towers " + dc.coolers + " " + dc.coolingCap);
                    h.assertTrue(dc.parts.get("substation") == 26 && dc.parts.get("server_cabinet") == 78, "parts " + dc.parts);
                    h.assertTrue(dc.online(), "online, demand " + dc.demand + " got " + dc.got);
                    h.setBlock(28, 1, 1, net.minecraft.world.level.block.Blocks.AIR);
                })
                .thenExecuteAfter(15, () -> h.assertTrue(dc.blades == 616, "rescan after removal: " + dc.blades))
                .thenSucceed();
    }
}
