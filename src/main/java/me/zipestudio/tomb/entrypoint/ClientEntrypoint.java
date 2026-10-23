package me.zipestudio.tomb.entrypoint;

//? if fabric {

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import me.zipestudio.tomb.client.TOMBClient;
import me.zipestudio.tomb.client.TOMBKeybinding;
import net.minecraft.client.KeyMapping;

public class ClientEntrypoint implements ClientModInitializer {

	@Override
	public void onInitializeClient() {
		TOMBClient.onInitializeClient();

		TOMBKeybinding.ALL.forEach(ClientEntrypoint::registerKey);
		ClientTickEvents.END_CLIENT_TICK.register(TOMBKeybinding::handle);
	}

	private static void registerKey(KeyMapping key) {
		//? if >=26.1 {
		net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(key);
		//?} else {
		/*net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(key);
		*///?}
	}

}

//?} elif neoforge {
/*import me.zipestudio.tomb.TOMBServer;
import me.zipestudio.tomb.client.TOMBClient;
import me.zipestudio.tomb.client.TOMBKeybinding;
import me.zipestudio.tomb.utils.modmenu.ModMenuIntegration;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = TOMBServer.MOD_ID, dist = Dist.CLIENT)
public class ClientEntrypoint {

	public ClientEntrypoint(IEventBus modBus, ModContainer container) {
		TOMBClient.onInitializeClient();

		ModMenuIntegration integration = new ModMenuIntegration();
		integration.register(container);

		modBus.addListener(RegisterKeyMappingsEvent.class, event -> TOMBKeybinding.ALL.forEach(event::register));
		NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class,
				event -> TOMBKeybinding.handle(Minecraft.getInstance()));
	}

}

*///?} elif forge {

/*import me.zipestudio.tomb.client.TOMBClient;
import me.zipestudio.tomb.client.TOMBKeybinding;
import me.zipestudio.tomb.utils.modmenu.ModMenuIntegration;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

public class ClientEntrypoint {

	public static void onInitializeClient() {
		TOMBClient.onInitializeClient();

		ModMenuIntegration integration = new ModMenuIntegration();
		integration.register(ModLoadingContext.get().getContainer());

		FMLJavaModLoadingContext.get().getModEventBus()
				.addListener((RegisterKeyMappingsEvent event) -> TOMBKeybinding.ALL.forEach(event::register));
		MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
			if (event.phase == TickEvent.Phase.END) TOMBKeybinding.handle(Minecraft.getInstance());
		});
	}

}

*///?}
