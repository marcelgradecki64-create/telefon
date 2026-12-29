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
        if (app.equals("video") && PhoneClient.device == 5 && PhoneClient.call == PhoneClient.Call.NONE) {
            W = width - 16;
            H = height - 24;
        }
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
                        if (PhoneClient.device == 5) {
                            button("▶ Filmy i wideo", 10, H - 82, W - 20, () -> show("video"));
                        } else {
                            button("✉ Kontakty", 10, H - 82, bw, () -> show("contacts"));
                            button("Google i filmy", 20 + bw, H - 82, bw, () -> show("google"));
                        }
                        button("App Store", 10, H - 56, bw, () -> show("store"));
                        button("★ Tapeta", 20 + bw, H - 56, bw, () -> PhoneClient.wallpaper = (PhoneClient.wallpaper + 1) % WALLS.length);
                        if (PhoneClient.apps.contains("Snake")) button("Snake", 10, H - 30, bw, () -> {
                            newSnake();
                            show("Snake");
                        });
                        if (PhoneClient.apps.contains("Kółko i krzyżyk")) button("Kółko i krzyżyk", 20 + bw, H - 30, bw, () -> show("Kółko i krzyżyk"));
                    }
                    case "store" -> {
                        int y = 50;
                        for (String name : List.of("Snake", "Kółko i krzyżyk")) {
                            button((PhoneClient.apps.contains(name) ? "Usuń: " : "Pobierz: ") + name, 10, y, W - 20, () -> {
                                PhoneClient.toggleApp(name);
                                rebuildWidgets();
                            });
                            y += 22;
                        }
                    }
                    case "google" -> {
                        input = addRenderableWidget(new EditBox(font, left + 10, top + 60, W - 20, 18, Component.literal("Szukaj")));
                        input.setMaxLength(100);
                        if (PhoneClient.device != 5) button("Szukaj w Google", 10, 84, W - 20, this::search);
                        button("▶ Szukaj filmów (YouTube)", 10, 106, W - 20, this::searchVideo);
                        button("Odtwarzacz (wklej link)", 10, 128, W - 20, () -> show("video"));
                        setInitialFocus(input);
                    }
                    case "video" -> {
                        input = addRenderableWidget(new EditBox(font, left + 10, top + H - 49, W - 20, 18, Component.literal("Link")));
                        input.setMaxLength(300);
                        input.setValue(draft);
                        int third = (W - 30) / 3;
                        button("Odtwórz", 10, H - 27, third, () -> {
                            if (!hasVideo()) PhoneClient.status = "Zainstaluj WATERMeDIA i WATERMeDIA: Binaries";
                            else if (!input.getValue().isBlank()) Video.play(input.getValue().trim());
                        });
                        button("Stop", 15 + third, H - 27, third, () -> {
                            if (hasVideo()) Video.stop();
                        });
                        button("YouTube", 20 + 2 * third, H - 27, third, () ->
                                net.minecraft.util.Util.getPlatform().openUri(java.net.URI.create("https://www.youtube.com")));
                        button("Pauza", 10, H - 71, third, () -> {
                            if (hasVideo()) Video.pause();
                        });
                        button("Ciszej", 15 + third, H - 71, third, () -> {
                            if (hasVideo()) Video.volume(-10);
                        });
                        button("Głośniej", 20 + 2 * third, H - 71, third, () -> {
                            if (hasVideo()) Video.volume(10);
                        });
                        setInitialFocus(input);
                    }
                    case "Kółko i krzyżyk" -> {
                        for (int i = 0; i < 9; i++) {
                            int cell = i;
                            button(board[i] == ' ' ? "" : String.valueOf(board[i]), W / 2 - 33 + i % 3 * 22, 50 + i / 3 * 22, 20, () -> move(cell));
                        }
                        button("Nowa gra", W / 2 - 40, 124, 80, () -> {
                            java.util.Arrays.fill(board, ' ');
                            PhoneClient.status = "";
                            rebuildWidgets();
                        });
                    }
                    default -> {}
                }
            }
        }
    }

    PhoneScreen(String start) {
        this();
        app = start;
    }

    static boolean hasVideo() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("watermedia");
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

    private final char[] board = "         ".toCharArray();
    private final java.util.ArrayDeque<Integer> snake = new java.util.ArrayDeque<>();
    private int dx, dy, food, ticks;
    private boolean dead;

    private void search() {
        open("https://www.google.com/search?q=");
    }

    private void searchVideo() {
        open("https://www.youtube.com/results?search_query=");
    }

    private void open(String base) {
        String query = java.net.URLEncoder.encode(input.getValue(), java.nio.charset.StandardCharsets.UTF_8);
        net.minecraft.util.Util.getPlatform().openUri(java.net.URI.create(base + query));
    }

    private boolean won(char c) {
        int[][] lines = {{0, 1, 2}, {3, 4, 5}, {6, 7, 8}, {0, 3, 6}, {1, 4, 7}, {2, 5, 8}, {0, 4, 8}, {2, 4, 6}};
        for (int[] l : lines) if (board[l[0]] == c && board[l[1]] == c && board[l[2]] == c) return true;
        return false;
    }

    private void move(int cell) {
        if (board[cell] != ' ' || won('X') || won('O')) return;
        board[cell] = 'X';
        var free = java.util.stream.IntStream.range(0, 9).filter(i -> board[i] == ' ').toArray();
        if (won('X')) PhoneClient.status = "Wygrałeś!";
        else if (free.length == 0) PhoneClient.status = "Remis";
        else {
            board[free[(int) (Math.random() * free.length)]] = 'O';
            if (won('O')) PhoneClient.status = "Przegrałeś";
        }
        rebuildWidgets();
    }

    // Snake: plansza 16x12, pole = y * 16 + x
    private void newSnake() {
        snake.clear();
        snake.add(5 * 16 + 4);
        dx = 1;
        dy = 0;
        food = 5 * 16 + 10;
        dead = false;
    }

    @Override
    public void tick() {
        if (!app.equals("Snake") || PhoneClient.call != PhoneClient.Call.NONE || dead || ++ticks % 4 != 0) return;
        int x = snake.getFirst() % 16 + dx, y = snake.getFirst() / 16 + dy, next = y * 16 + x;
        if (x < 0 || x > 15 || y < 0 || y > 11 || snake.contains(next)) {
            dead = true;
            return;
        }
        snake.addFirst(next);
        if (next != food) snake.removeLast();
        else do food = (int) (Math.random() * 192);
        while (snake.contains(food));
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
        if (app.equals("Snake") && event.key() >= GLFW.GLFW_KEY_RIGHT && event.key() <= GLFW.GLFW_KEY_UP) {
            if (event.key() == GLFW.GLFW_KEY_RIGHT && dx == 0) { dx = 1; dy = 0; }
            if (event.key() == GLFW.GLFW_KEY_LEFT && dx == 0) { dx = -1; dy = 0; }
            if (event.key() == GLFW.GLFW_KEY_DOWN && dy == 0) { dx = 0; dy = 1; }
            if (event.key() == GLFW.GLFW_KEY_UP && dy == 0) { dx = 0; dy = -1; }
            return true;
        }
        if (input != null && input.isFocused()
                && (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER)) {
            if (app.equals("google") && PhoneClient.device == 5) searchVideo();
            else if (app.equals("google")) search();
            else sendMessage();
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
            case "google" -> "Google";
            case "video" -> "Filmy";
            case "store" -> "App Store";
            case "Snake" -> "Snake (strzałki)";
            case "Kółko i krzyżyk" -> "Kółko i krzyżyk";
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
        } else if (app.equals("video")) {
            int vw = W - 20, vh = Math.min(H - 109, vw * 9 / 16);
            vw = vh * 16 / 9;
            g.fill(mid - vw / 2, top + 34, mid + vw / 2, top + 34 + vh, 0xFF000000);
            String info = hasVideo() ? Video.draw(g, mid - vw / 2, top + 34, vw, vh) : "Brak moda WATERMeDIA";
            if (info != null) g.centeredText(font, info, mid, top + 34 + vh / 2, 0xFFFFFFFF);
        } else if (app.equals("chat")) {
            g.fill(left + 6, top + 34, left + W - 6, top + H - 55, 0x88000000);
            var lines = PhoneClient.chats.getOrDefault(chat, List.of()).stream()
                    .flatMap(t -> font.split(Component.literal(t), W - 20).stream()).toList();
            int y = top + 37;
            for (var line : lines.subList(Math.max(0, lines.size() - Math.max(1, (H - 94) / 10)), lines.size())) {
                g.text(font, line, left + 10, y, 0xFFFFFFFF);
                y += 10;
            }
        } else if (app.equals("Snake")) {
            int ox = mid - 64, oy = top + 40;
            g.fill(ox, oy, ox + 128, oy + 96, 0xFF000000);
            for (int p : snake) g.fill(ox + p % 16 * 8, oy + p / 16 * 8, ox + p % 16 * 8 + 7, oy + p / 16 * 8 + 7, 0xFF55FF55);
            g.fill(ox + food % 16 * 8, oy + food / 16 * 8, ox + food % 16 * 8 + 7, oy + food / 16 * 8 + 7, 0xFFFF5555);
            g.centeredText(font, (dead ? "Koniec! " : "Punkty: ") + (snake.size() - 1), mid, oy + 102, 0xFFFFFFFF);
        } else if (app.equals("home")) {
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
