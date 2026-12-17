package io.github.tickproof.example;

import io.github.tickproof.example.client.CrusherScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Parte só de cliente do mod de exemplo: telas. */
@Mod(value = TickproofExample.MODID, dist = Dist.CLIENT)
public final class TickproofExampleClient {
    public TickproofExampleClient(IEventBus modBus) {
        modBus.addListener(RegisterMenuScreensEvent.class, e -> e.register(ModContent.CRUSHER_MENU.get(), CrusherScreen::new));
    }
}
