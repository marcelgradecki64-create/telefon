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
    private static final int[][] SIZES = {{180, 232}, {280, 232}, {320, 232}, {360, 240}, {340, 232}, {400, 240}};
    private static final String[] NAMES = {"Telefon", "Tablet", "Laptop", "PC", "Monitor", "TV"};
    private static final int[][] WALLS = {{0xFF3A1C71, 0xFF0F2027}, {0xFF0F6E8C, 0xFF0B1E3A}, {0xFFB24592, 0xFF3B1140}, {0xFF1D7A4F, 0xFF07241A}};
    private int W, H;
    private String app = "home";
    private String chat;
    private EditBox nick;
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
        W = Math.min(width - 16, SIZES[PhoneClient.device][0]);
        H = Math.min(height - 24, SIZES[PhoneClient.device][1]);
        left = (width - W) / 2;
        top = (height - H) / 2;
        nick = null;
        input = null;
        switch (PhoneClient.call) {
            case IN -> {
                button("§aOdbierz", W / 2 - 82, H - 28, 80, PhoneClient::accept);
                button("§cOdrzuć", W / 2 + 2, H - 28, 80, PhoneClient::hangUp);
            }
            case OUT -> button("§cRozłącz", W / 2 - 40, H - 28, 80, PhoneClient::hangUp);
            case ACTIVE -> {
                button(Voice.muted ? "Włącz mikrofon" : "Wycisz", W / 2 - 82, H - 28, 90, () -> {
                    Voice.muted = !Voice.muted;
                    rebuildWidgets();
                });
                button("§cRozłącz", W / 2 + 12, H - 28, 70, PhoneClient::hangUp);
            }
            case NONE -> {
                if (!app.equals("home")) button("<", 6, 16, 18, () -> show(app.equals("chat") ? "contacts" : "home"));
                switch (app) {
                    case "contacts" -> contactList();
                    case "chat" -> chatView();
                    case "home" -> {
                        int bw = (W - 30) / 2;
                        button("✉ Kontakty", 10, H - 82, bw, () -> show("contacts"));
                        button("⌚ Zegar", 20 + bw, H - 82, bw, () -> show("clock"));
                        button("★ Tapeta", 10, H - 56, bw, () -> {
                            PhoneClient.wallpaper = (PhoneClient.wallpaper + 1) % WALLS.length;
                        });
                        button("✖ Zamknij", 20 + bw, H - 56, bw, this::onClose);
                    }
                    default -> {}
                }
            }
        }
    }

    private void show(String next) {
        app = next;
        draft = "";
        input = null;
        page = 0;
        PhoneClient.status = "";
        if (next.equals("contacts")) PhoneClient.send("list", "", "");
        rebuildWidgets();
    }

    private void contactList() {
        nick = addRenderableWidget(new EditBox(font, left + 10, top + 38, W - 72, 18, Component.literal("Nick")));
        nick.setMaxLength(16);
        nick.setHint(Component.literal("Wpisz nick gracza"));
        button("Dodaj", W - 58, 38, 48, () -> add(nick.getValue().trim()));
        List<String> names = new java.util.ArrayList<>(PhoneClient.contacts);
        PhoneClient.online.stream().filter(n -> !PhoneClient.contacts.contains(n)).forEach(names::add);
        int rows = Math.max(1, (H - 94) / 20);
        if (page * rows >= names.size()) page = 0;
        int y = 62;
        for (String n : names.subList(page * rows, Math.min(names.size(), page * rows + rows))) {
            String dot = PhoneClient.online.contains(n) ? "§a● " : "§7○ ";
            if (PhoneClient.contacts.contains(n)) {
                button(dot + n, 10, y, W - 42, () -> {
                    chat = n;
                    show("chat");
                });
                button("§cX", W - 28, y, 18, () -> {
                    PhoneClient.contacts.remove(n);
                    PhoneClient.save();
                    rebuildWidgets();
                });
            } else {
                button("§e+ Dodaj " + n, 10, y, W - 20, () -> add(n));
            }
            y += 20;
        }
        button("Odśwież", 10, H - 28, 78, () -> PhoneClient.send("list", "", ""));
        if (names.size() > rows) button("Dalej >", W - 88, H - 28, 78, () -> {
            page++;
            rebuildWidgets();
        });
    }

    private void add(String n) {
        if (!n.matches("[A-Za-z0-9_]{3,16}")) {
            PhoneClient.status = "Zły nick";
            return;
        }
        PhoneClient.contacts.add(n);
        PhoneClient.status = "Dodano " + n;
        PhoneClient.save();
        rebuildWidgets();
    }

    private void chatView() {
        button("§aDzwoń", 10, H - 28, (W - 30) / 2, () -> PhoneClient.startCall(chat, false));
        button("§bWideo", W / 2 + 5, H - 28, (W - 30) / 2, () -> PhoneClient.startCall(chat, true));
        input = addRenderableWidget(new EditBox(font, left + 10, top + H - 51, W - 72, 18, Component.literal("Wiadomość")));
        input.setMaxLength(100);
        input.setValue(draft);
        button("Wyślij", W - 58, H - 51, 48, this::sendMessage);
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
        int[] wall = WALLS[PhoneClient.wallpaper];
        g.fill(left - 7, top - 5, left + W + 7, top + H + 5, 0xFF0A0A0C);
        g.fill(left - 5, top - 7, left + W + 5, top + H + 7, 0xFF0A0A0C);
        g.fillGradient(left, top, left + W, top + H, wall[0], wall[1]);
        g.fill(left, top, left + W, top + 12, 0x66000000);
        int mid = left + W / 2;
        String clock = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
        g.text(font, clock, left + 4, top + 2, 0xFFFFFFFF);
        g.text(font, NAMES[PhoneClient.device], left + W - 4 - font.width(NAMES[PhoneClient.device]), top + 2, 0xFFFFFFFF);
        boolean inCall = PhoneClient.call != PhoneClient.Call.NONE;
        String title = inCall ? PhoneClient.partner : switch (app) {
            case "contacts" -> "Kontakty";
            case "chat" -> chat;
            case "clock" -> "Zegar";
            default -> "Witaj, " + minecraft.player.getGameProfile().name();
        };
        g.centeredText(font, title, mid, top + 21, 0xFFFFFFFF);

        if (inCall) {
            String state = switch (PhoneClient.call) {
                case IN -> PhoneClient.video ? "Wideorozmowa przychodząca" : "Dzwoni...";
                case OUT -> "Łączenie...";
                default -> "Rozmowa trwa";
            };
            g.centeredText(font, state, mid, top + 34, 0xFF88FF88);
            if (PhoneClient.video && PhoneClient.call == PhoneClient.Call.ACTIVE) video(g, mouseX, mouseY);
        } else if (app.equals("chat")) {
            g.fill(left + 6, top + 34, left + W - 6, top + H - 55, 0x88000000);
            var lines = PhoneClient.chats.getOrDefault(chat, List.of()).stream()
                    .flatMap(t -> font.split(Component.literal(t), W - 20).stream()).toList();
            int y = top + 37;
            for (var line : lines.subList(Math.max(0, lines.size() - Math.max(1, (H - 94) / 10)), lines.size())) {
                g.text(font, line, left + 10, y, 0xFFFFFFFF);
                y += 10;
            }
        } else if (app.equals("home") || app.equals("clock")) {
            g.centeredText(font, "§l" + clock, mid, top + 52, 0xFFFFFFFF);
            g.centeredText(font, java.time.LocalDate.now().toString(), mid, top + 66, 0xFFCCCCCC);
        }
        if (!PhoneClient.status.isEmpty()) g.centeredText(font, PhoneClient.status, mid, top + H + 8, 0xFFFF8888);
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    /** "Kamerka": podgląd postaci rozmówcy na żywo, jeśli jest w zasięgu renderowania. */
    private void video(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.fill(left + 10, top + 46, left + W - 10, top + H - 34, 0xFF2A3A55);
        for (Player p : minecraft.level.players()) {
            if (p.getGameProfile().name().equals(PhoneClient.partner)) {
                InventoryScreen.extractEntityInInventoryFollowsMouse(g, left + 10, top + 46, left + W - 10, top + H - 34,
                        50, 0.0625F, mouseX, mouseY, p);
                return;
            }
        }
        g.centeredText(font, "Brak obrazu (za daleko)", left + W / 2, top + H / 2, 0xFFAAAAAA);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
