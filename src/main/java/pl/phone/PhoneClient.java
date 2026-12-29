package pl.phone;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class PhoneClient implements ClientModInitializer {
    enum Call { NONE, OUT, IN, ACTIVE }

    static final Set<String> contacts = new TreeSet<>();
    static final List<String> online = new ArrayList<>();
    static final Map<String, List<String>> chats = new HashMap<>();
    static Call call = Call.NONE;
    static String partner = "";
    static boolean video;
    static String status = "";
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("phonemod_contacts.txt");

    @Override
    public void onInitializeClient() {
        load();
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("phonemod", "main"));
        KeyMapping key = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.phonemod.open", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, category));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (key.consumeClick()) openFromInventory();
        });
        PhoneMod.openDevice = PhoneClient::open;
        PhoneMod.openRemote = () -> {
            device = 5;
            status = "";
            Minecraft.getInstance().gui.setScreen(new PhoneScreen("video"));
        };
        PhoneMod.cableInfo = ok -> Minecraft.getInstance().player.sendOverlayMessage(
                Component.literal(ok ? "§aKabel podłączony do PC" : "§cKabel nie ma połączenia z PC"));
        PhoneMod.noPc = () -> Minecraft.getInstance().player.sendOverlayMessage(
                Component.literal("Brak sygnału! Połącz monitor kablem z PC"));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("phonemod", "call"), (g, delta) -> CallHud.draw(g));
        ClientPlayNetworking.registerGlobalReceiver(Packet.TYPE, (p, context) ->
                context.client().execute(() -> receive(p)));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            endLocal();
            if (PhoneScreen.hasVideo()) Video.stop();
            chats.clear();
            online.clear();
        });
    }

    static int device;
    static int wallpaper;
    static final Set<String> apps = new HashSet<>();
    private static final Path APPS = FabricLoader.getInstance().getConfigDir().resolve("phonemod_apps.txt");

    static void toggleApp(String app) {
        if (!apps.remove(app)) apps.add(app);
        try {
            Files.write(APPS, apps);
        } catch (IOException e) {
            status = "Nie udało się zapisać";
        }
    }

    static void openFromInventory() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        for (int i = 0; i < 3; i++) {
            int d = i;
            if (mc.player.getInventory().contains(s -> s.is(PhoneMod.DEVICES[d]))) {
                open(d);
                return;
            }
        }
        if (call != Call.NONE) open(device);
        else mc.player.sendOverlayMessage(Component.literal("Nie masz telefonu ani komputera!"));
    }

    static void open(int d) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        device = d;
        status = "";
        send("list", "", "");
        mc.gui.setScreen(new PhoneScreen());
    }

    static void send(String kind, String who, String text) {
        if (ClientPlayNetworking.canSend(Packet.TYPE)) ClientPlayNetworking.send(Packet.of(kind, who, text));
        else status("Serwer nie ma tego moda");
    }

    static void status(String s) {
        Minecraft.getInstance().execute(() -> {
            status = s;
            refresh();
        });
    }

    static void addMessage(String with, String line) {
        List<String> chat = chats.computeIfAbsent(with, k -> new ArrayList<>());
        chat.add(line);
        if (chat.size() > 50) chat.removeFirst();
    }

    static void startCall(String who, boolean withVideo) {
        if (call != Call.NONE) return;
        call = Call.OUT;
        partner = who;
        video = withVideo;
        send("call", who, withVideo ? "video" : "voice");
        refresh();
    }

    static void accept() {
        call = Call.ACTIVE;
        send("accept", partner, "");
        Voice.start(partner);
        refresh();
    }

    static void hangUp() {
        send("end", partner, "");
        endLocal();
        refresh();
    }

    private static void endLocal() {
        Voice.stop();
        call = Call.NONE;
        partner = "";
    }

    private static void receive(Packet p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        switch (p.kind()) {
            case "list" -> {
                online.clear();
                if (!p.text().isEmpty()) online.addAll(List.of(p.text().split("\n")));
            }
            case "msg" -> {
                addMessage(p.who(), p.who() + ": " + p.text());
                mc.player.sendOverlayMessage(Component.literal("SMS od " + p.who()));
            }
            case "call" -> {
                call = Call.IN;
                partner = p.who();
                video = p.text().equals("video");
                mc.player.sendSystemMessage(Component.literal(p.who() + " dzwoni! Naciśnij klawisz telefonu (K)."));
            }
            case "accept" -> {
                if (call != Call.OUT || !partner.equals(p.who())) return;
                call = Call.ACTIVE;
                Voice.start(partner);
            }
            case "end" -> {
                if (!partner.equals(p.who())) return;
                endLocal();
                status = "Rozmowa zakończona";
            }
            case "audio" -> {
                if (call == Call.ACTIVE && partner.equals(p.who())) Voice.play(p.data());
                return;
            }
            case "error" -> {
                if (call == Call.OUT) endLocal();
                status = p.text();
            }
            default -> {}
        }
        refresh();
    }

    static void refresh() {
        if (Minecraft.getInstance().gui.screen() instanceof PhoneScreen screen) screen.refresh();
    }

    static void save() {
        try {
            Files.write(FILE, contacts);
        } catch (IOException e) {
            status = "Nie udało się zapisać kontaktów";
        }
    }

    private static void load() {
        try {
            if (Files.exists(APPS)) apps.addAll(Files.readAllLines(APPS));
            if (Files.exists(FILE)) contacts.addAll(Files.readAllLines(FILE));
        } catch (IOException ignored) {
        }
    }
}
