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
    private static final int TW = 854, TH = 480;
    private static long lastFrame;
    private static boolean paused;
    static int volume = 80;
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
        paused = false;
        engine = null;
        mrl = null;
    }

    static void pause() {
        if (player == null) return;
        paused = !paused;
        player.pause(paused);
    }

    static void volume(int change) {
        volume = Math.max(0, Math.min(100, volume + change));
        if (player != null) player.volume(volume);
        PhoneClient.status = "Głośność: " + volume + "%";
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
            player.volume(volume);
            player.start();
        }
        BufferedImage frame = engine.image();
        if (frame == null) return "Buforowanie...";
        if (texture == null) {
            texture = new DynamicTexture(() -> "phonemod video", TW, TH, true);
            Minecraft.getInstance().getTextureManager().register(ID, texture);
        }
        if (System.currentTimeMillis() - lastFrame >= 33) { // ok. 30 klatek na sekundę
        lastFrame = System.currentTimeMillis();
        var pixels = texture.getPixels();
        for (int py = 0; py < TH; py++)
            for (int px = 0; px < TW; px++)
                pixels.setPixel(px, py, 0xFF000000 | frame.getRGB(px * frame.getWidth() / TW, py * frame.getHeight() / TH));
        texture.upload();
        }
        g.blit(RenderPipelines.GUI_TEXTURED, ID, x, y, 0, 0, w, h, w, h);
        return null;
    }
}
