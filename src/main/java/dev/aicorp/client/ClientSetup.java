package dev.aicorp.client;

import dev.aicorp.Net;
import dev.aicorp.Reg;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

public final class ClientSetup {
    public static void init(IEventBus bus) {
        bus.addListener((FMLClientSetupEvent e) -> Net.clientHandler = ClientHooks::onData);
        bus.addListener((RegisterMenuScreensEvent e) -> {
            e.register(Reg.CONTROLLER_MENU.get(), ControllerScreen::new);
            e.register(Reg.RACK_MENU.get(), RackScreen::new);
            e.register(Reg.ASSEMBLER_MENU.get(), AssemblerScreen::new);
        });
    }
}
