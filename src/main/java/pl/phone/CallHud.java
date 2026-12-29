package pl.phone;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.player.Player;

final class CallHud {
    static void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.gui.screen() != null
                || PhoneClient.call == PhoneClient.Call.NONE) return;
        int x = g.guiWidth() - 106, y = 6;
        boolean video = PhoneClient.video && PhoneClient.call == PhoneClient.Call.ACTIVE;
        g.fill(x, y, x + 100, y + (video ? 130 : 28), 0xCC101018);
        g.text(mc.font, PhoneClient.partner, x + 4, y + 4, 0xFFFFFFFF);
        String state = PhoneClient.call == PhoneClient.Call.ACTIVE ? (Voice.muted ? "Wyciszony" : "Rozmowa (K)") : "Połączenie (K)";
        g.text(mc.font, state, x + 4, y + 16, 0xFF88FF88);
        if (!video) return;
        for (Player p : mc.level.players()) {
            if (p.getGameProfile().name().equals(PhoneClient.partner)) {
                InventoryScreen.extractEntityInInventoryFollowsMouse(g, x + 4, y + 28, x + 96, y + 126,
                        38, 0.0625F, x + 50, y + 70, p);
                return;
            }
        }
        g.text(mc.font, "Za daleko", x + 4, y + 70, 0xFFAAAAAA);
    }
}
