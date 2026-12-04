package dev.aicorp;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.logging.LogUtils;
import dev.aicorp.ai.AiService;
import dev.aicorp.ai.ApiServer;
import dev.aicorp.ai.Llama;
import dev.aicorp.block.ControllerBE;
import dev.aicorp.data.AiData;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@Mod(AiCorp.ID)
public class AiCorp {
    public static final String ID = "aicorp";
    public static final Logger LOG = LogUtils.getLogger();
    public static final TicketController TICKETS = new TicketController(ResourceLocation.fromNamespaceAndPath(ID, "datacenter"), (level, helper) ->
            helper.getBlockTickets().keySet().forEach(pos -> { if (!(level.getBlockEntity(pos) instanceof ControllerBE)) helper.removeAllTickets(pos); }));

    public AiCorp(IEventBus bus, ModContainer container) {
        Reg.init(bus);
        if (FMLEnvironment.dist.isClient()) dev.aicorp.client.ClientSetup.init(bus);
        container.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        bus.addListener(Net::register);
        bus.addListener((RegisterTicketControllersEvent e) -> e.register(TICKETS));
        bus.addListener(AiCorp::caps);
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> { AiService.start(e.getServer()); ApiServer.start(e.getServer()); });
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent e) -> { ApiServer.stop(); AiService.stop(); });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> AiService.tick());
        NeoForge.EVENT_BUS.addListener(AiCorp::commands);
        Runtime.getRuntime().addShutdownHook(new Thread(Llama::shutdown));
    }

    static void caps(RegisterCapabilitiesEvent e) {
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, Reg.INLET_BE.get(), (be, side) -> be.energy);
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, Reg.GENERATOR_BE.get(), (be, side) -> be.energy);
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, Reg.GENERATOR_BE.get(), (be, side) -> be.fuel);
        e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, Reg.RACK_BE.get(), (be, side) -> be.blades);
    }

    static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("aicorp")
                .then(Commands.literal("credits").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player()).then(Commands.argument("amount", IntegerArgumentType.integer()).executes(c -> {
                            var p = EntityArgument.getPlayer(c, "player");
                            var a = AiData.get(c.getSource().getServer()).account(p.getUUID());
                            a.credits = Math.max(0, a.credits + IntegerArgumentType.getInteger(c, "amount"));
                            c.getSource().sendSuccess(() -> Component.literal(p.getGameProfile().getName() + ": " + a.credits + " credits"), true);
                            return 1;
                        }))))
                .then(Commands.literal("backend").executes(c -> {
                    for (var b : Llama.bases()) {
                        var st = b.scratch() ? "builtin" : Llama.running(b) ? "RUNNING" : Llama.downloaded(b) ? "downloaded" :
                                Llama.PROGRESS.containsKey(b.id()) ? String.format("downloading %.0f%%", Llama.PROGRESS.get(b.id()) * 100) : "not downloaded";
                        c.getSource().sendSuccess(() -> Component.literal(b.name() + " [" + b.id() + "]: " + st), false);
                    }
                    c.getSource().sendSuccess(() -> Component.literal("API: " + (ApiServer.running() ? "port " + Config.API_PORT.get() : "off")), false);
                    return 1;
                })));
    }
}
