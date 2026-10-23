package me.zipestudio.tomb.client;

import com.mojang.blaze3d.platform.InputConstants;
import me.zipestudio.tomb.TOMBServer;
import me.zipestudio.tomb.client.screen.ToolEditorScreen;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import java.util.List;

public final class TOMBKeybinding {

	//? if >=1.21.9 {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(TOMBServer.id(TOMBServer.MOD_ID));
	//?} else {
	/*private static final String CATEGORY = "key.category." + TOMBServer.MOD_ID + "." + TOMBServer.MOD_ID;
	*///?}

	public static final KeyMapping OPEN_EDITOR = new KeyMapping(
			TOMBServer.MOD_ID + ".keybinding.openEditor",
			InputConstants.UNKNOWN.getValue(),
			CATEGORY
	);

	public static final List<KeyMapping> ALL = List.of(OPEN_EDITOR);

	private TOMBKeybinding() {
	}

	public static void handle(Minecraft client) {
		while (OPEN_EDITOR.consumeClick()) {
			if (client.player != null) {
				TOMBClient.setScreen(new ToolEditorScreen(TOMBClient.currentScreen()));
			}
		}
	}
}
