package dev.webhub;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;

public class WebHubClient implements ClientModInitializer {
    public static final String MOD_ID = "webhub";

    private static KeyMapping openMenuKey;
    private static KeyMapping toggleKey;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category =
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));

        openMenuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.webhub.open_menu", InputConstants.Type.KEYBOARD, InputConstants.KEY_B, category));
        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.webhub.toggle", InputConstants.Type.KEYBOARD, InputConstants.KEY_N, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openMenuKey.consumeClick()) {
                client.gui.setScreen(new WebHubScreen());
            }
            while (toggleKey.consumeClick()) {
                Bridge.send("/toggle", null);
            }
        });
    }
}
