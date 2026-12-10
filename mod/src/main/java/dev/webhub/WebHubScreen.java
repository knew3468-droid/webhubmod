package dev.webhub;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class WebHubScreen extends Screen {
    private static final int W = 200;
    private static final int H = 20;
    private static final int GAP = 4;

    public WebHubScreen() {
        super(Component.literal("WebHub"));
    }

    @Override
    protected void init() {
        int x = this.width / 2 - W / 2;
        int y = this.height / 2 - (8 * (H + GAP)) / 2;

        action(x, y, "YouTube Music", Bridge.openPath("https://music.youtube.com", false));
        action(x, y += H + GAP, "Spotify (mode PC)", Bridge.openPath("https://open.spotify.com", true));
        action(x, y += H + GAP, "Pinterest", Bridge.openPath("https://www.pinterest.com", false));
        action(x, y += H + GAP, "Browser (DuckDuckGo)", Bridge.openPath("https://duckduckgo.com", null));
        action(x, y += H + GAP, "Ganti mode (jendela/penuh/mini)", "/mode");
        action(x, y += H + GAP, "Sembunyikan overlay", "/close");

        Button close = Button.builder(Component.literal("Tutup menu"), b -> this.onClose())
                .bounds(x, y += H + GAP, W, H).build();
        this.addRenderableWidget(close);
    }

    private void action(int x, int y, String label, String path) {
        Button[] ref = new Button[1];
        ref[0] = Button.builder(Component.literal(label), b ->
                Bridge.send(path, (ok, msg) -> Minecraft.getInstance().execute(() ->
                        ref[0].setMessage(Component.literal(ok ? label + " [OK]" : "[GAGAL] " + msg)))))
                .bounds(x, y, W, H).build();
        this.addRenderableWidget(ref[0]);
    }
}
