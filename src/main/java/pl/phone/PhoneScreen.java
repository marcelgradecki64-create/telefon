package pl.phone;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public class PhoneScreen extends Screen {
    private static final int W = 180, H = 220;
    private String chat; // null = lista kontaktów
    private EditBox input;
    private String draft = "";
    private int page;
    private int left, top;

    public PhoneScreen() {
        super(Component.literal("Telefon"));
    }

    void refresh() {
        if (input != null) draft = input.getValue();
        rebuildWidgets();
    }

    private void button(String label, int x, int y, int w, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> action.run())
                .bounds(left + x, top + y, w, 18).build());
    }

    private void go(String to) {
        chat = to;
        draft = "";
        input = null;
        PhoneClient.status = "";
        rebuildWidgets();
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(0, (height - H) / 2);
        input = null;
        switch (PhoneClient.call) {
            case IN -> {
                button("Odbierz", 10, 190, 78, PhoneClient::accept);
                button("Odrzuć", 92, 190, 78, PhoneClient::hangUp);
            }
            case OUT -> button("Rozłącz", 50, 190, 80, PhoneClient::hangUp);
            case ACTIVE -> {
                button(Voice.muted ? "Włącz mikrofon" : "Wycisz", 10, 190, 90, () -> {
                    Voice.muted = !Voice.muted;
                    rebuildWidgets();
                });
                button("Rozłącz", 104, 190, 66, PhoneClient::hangUp);
            }
            case NONE -> {
                if (chat == null) contactList();
                else chatView();
            }
        }
    }

    private void contactList() {
        // najpierw kontakty, potem inni gracze z modem, których można dodać
        List<String> names = new java.util.ArrayList<>(PhoneClient.contacts);
        PhoneClient.online.stream().filter(n -> !PhoneClient.contacts.contains(n)).forEach(names::add);
        if (page * 7 >= names.size()) page = 0;
        int y = 30;
        for (String n : names.subList(page * 7, Math.min(names.size(), page * 7 + 7))) {
            String dot = PhoneClient.online.contains(n) ? "§a● " : "§7○ ";
            if (PhoneClient.contacts.contains(n)) {
                button(dot + n, 10, y, 138, () -> go(n));
                button("X", 152, y, 18, () -> {
                    PhoneClient.contacts.remove(n);
                    PhoneClient.save();
                    rebuildWidgets();
                });
            } else {
                button("+ Dodaj " + n, 10, y, 160, () -> {
                    PhoneClient.contacts.add(n);
                    PhoneClient.save();
                    rebuildWidgets();
                });
            }
            y += 21;
        }
        button("Odśwież", 10, 190, 78, () -> PhoneClient.send("list", "", ""));
        if (names.size() > 7) button("Dalej >", 92, 190, 78, () -> {
            page++;
            rebuildWidgets();
        });
    }

    private void chatView() {
        button("<", 10, 8, 18, () -> go(null));
        button("Dzwoń", 10, 190, 78, () -> PhoneClient.startCall(chat, false));
        button("Wideo", 92, 190, 78, () -> PhoneClient.startCall(chat, true));
        input = addRenderableWidget(new EditBox(font, left + 10, top + 167, 118, 18, Component.literal("Wiadomość")));
        input.setMaxLength(100);
        input.setValue(draft);
        button("Wyślij", 130, 167, 40, this::sendMessage);
        setInitialFocus(input);
    }

    private void sendMessage() {
        String text = input.getValue().trim();
        if (text.isEmpty()) return;
        PhoneClient.send("msg", chat, text);
        PhoneClient.addMessage(chat, "Ja: " + text);
        input.setValue("");
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (input != null && input.isFocused()
                && (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER)) {
            sendMessage();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        g.fill(left - 4, top - 4, left + W + 4, top + H + 4, 0xFF555560);
        g.fill(left, top, left + W, top + H, 0xFF16161E);
        int mid = left + W / 2;
        boolean inCall = PhoneClient.call != PhoneClient.Call.NONE;
        String title = inCall ? PhoneClient.partner : chat == null ? "Kontakty" : chat;
        g.centeredText(font, title, mid, top + 13, 0xFFFFFFFF);

        if (inCall) {
            String state = switch (PhoneClient.call) {
                case IN -> PhoneClient.video ? "Wideorozmowa przychodząca" : "Dzwoni...";
                case OUT -> "Łączenie...";
                default -> "Rozmowa trwa";
            };
            g.centeredText(font, state, mid, top + 28, 0xFF88FF88);
            if (PhoneClient.video && PhoneClient.call == PhoneClient.Call.ACTIVE) video(g, mouseX, mouseY);
        } else if (chat != null) {
            var lines = PhoneClient.chats.getOrDefault(chat, List.of()).stream()
                    .flatMap(s -> font.split(Component.literal(s), W - 20).stream()).toList();
            int y = top + 32;
            for (var line : lines.subList(Math.max(0, lines.size() - 12), lines.size())) {
                g.text(font, line, left + 10, y, 0xFFDDDDDD);
                y += 10;
            }
        }
        if (!PhoneClient.status.isEmpty()) g.centeredText(font, PhoneClient.status, mid, top + H + 8, 0xFFFF8888);
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    /** "Kamerka": podgląd postaci rozmówcy na żywo, jeśli jest w zasięgu renderowania. */
    private void video(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.fill(left + 10, top + 42, left + W - 10, top + 180, 0xFF2A3A55);
        for (Player p : minecraft.level.players()) {
            if (p.getGameProfile().name().equals(PhoneClient.partner)) {
                InventoryScreen.extractEntityInInventoryFollowsMouse(g, left + 10, top + 42, left + W - 10, top + 180,
                        55, 0.0625F, mouseX, mouseY, p);
                return;
            }
        }
        g.centeredText(font, "Brak obrazu (za daleko)", left + W / 2, top + 106, 0xFFAAAAAA);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
