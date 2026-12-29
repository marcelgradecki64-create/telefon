package pl.phone;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.watermedia.api.player.AWTEngine;
import org.watermedia.api.player.MRL;
import org.watermedia.api.player.MediaPlayer;
import org.watermedia.api.player.PlayerAPI;

import java.awt.image.BufferedImage;

/** Odtwarzacz na ekranie urządzenia. Wymaga moda WATERMeDIA. */
final class Video {
    private static final int TW = 256, TH = 144;
    private static final Identifier ID = Identifier.fromNamespaceAndPath("phonemod", "video");
    private static DynamicTexture texture;
    private static MRL mrl;
    private static MediaPlayer player;
    private static AWTEngine engine;

    static void play(String url) {
        stop();
        mrl = PlayerAPI.mrl(url);
    }

    static void stop() {
        if (player != null) {
            player.stop();
            player.release();
        }
        player = null;
        engine = null;
        mrl = null;
    }

    /** Zwraca opis stanu albo null, gdy obraz jest narysowany. */
    static String draw(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        if (mrl == null) return "Wklej link (Ctrl+V) i kliknij Odtwórz";
        if (mrl.status().failed()) return "Nie można otworzyć tego linku";
        if (player == null) {
            if (!mrl.status().loaded()) return "Ładowanie...";
            engine = PlayerAPI.awtEngine(() -> {});
            AWTEngine target = engine;
            player = PlayerAPI.player(mrl, () -> target, PlayerAPI::jsEngine);
            if (player == null) return "Brak WATERMeDIA: Binaries?";
            player.start();
        }
        BufferedImage frame = engine.image();
        if (frame == null) return "Buforowanie...";
        if (texture == null) {
            texture = new DynamicTexture(() -> "phonemod video", TW, TH, true);
            Minecraft.getInstance().getTextureManager().register(ID, texture);
        }
        var pixels = texture.getPixels();
        for (int py = 0; py < TH; py++)
            for (int px = 0; px < TW; px++)
                pixels.setPixel(px, py, 0xFF000000 | frame.getRGB(px * frame.getWidth() / TW, py * frame.getHeight() / TH));
        texture.upload();
        g.blit(RenderPipelines.GUI_TEXTURED, ID, x, y, 0, 0, w, h, w, h);
        return null;
    }
}
