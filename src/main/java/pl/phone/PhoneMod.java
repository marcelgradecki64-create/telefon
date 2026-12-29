package pl.phone;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;

public class PhoneMod implements ModInitializer {
    public static final String[] IDS = {"phone", "tablet", "laptop", "pc", "monitor", "tv"};
    public static final Item[] DEVICES = new Item[IDS.length];
    public static IntConsumer openDevice = d -> {};
    public static Runnable openRemote = () -> {};
    public static java.util.function.Consumer<Boolean> cableInfo = ok -> {};
    public static Runnable noPc = () -> {};

    /** Kto do kogo dzwoni i kto z kim rozmawia. */
    private static final Map<String, String> ringing = new HashMap<>();
    private static final Map<String, String> calls = new HashMap<>();

    @Override
    public void onInitialize() {
        for (int i = 0; i < 2; i++) {
            final int device = i;
            ResourceKey<Item> key = itemKey(IDS[i]);
            DEVICES[i] = Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key).stacksTo(1)) {
                @Override
                public InteractionResult use(Level level, Player player, InteractionHand hand) {
                    if (level.isClientSide()) openDevice.accept(device);
                    return InteractionResult.SUCCESS;
                }
            });
        }
        for (int i = 2; i < 6; i++) DEVICES[i] = block(IDS[i], i);
        block("cable", -1);
        ResourceKey<Item> remote = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("phonemod", "remote"));
        Registry.register(BuiltInRegistries.ITEM, remote, new Item(new Item.Properties().setId(remote).stacksTo(1)) {
            @Override
            public InteractionResult use(Level level, Player player, InteractionHand hand) {
                if (level.isClientSide()) openRemote.run();
                return InteractionResult.SUCCESS;
            }
        });
        block("keyboard", -2);
        block("mouse", -3);

        PayloadTypeRegistry.serverboundPlay().register(Packet.TYPE, Packet.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Packet.TYPE, Packet.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Packet.TYPE, (packet, context) ->
                context.server().execute(() -> handle(context.server(), context.player(), packet)));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                hangUp(server, handler.getPlayer().getGameProfile().name()));
    }

    private static ResourceKey<Item> itemKey(String id) {
        return ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("phonemod", id));
    }

    private static Item block(String id, int device) {
        var blockKey = ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("phonemod", id));
        var block = Registry.register(BuiltInRegistries.BLOCK, blockKey,
                new DeviceBlock(device, BlockBehaviour.Properties.of().setId(blockKey).strength(1.0f).noOcclusion()));
        ResourceKey<Item> key = itemKey(id);
        return Registry.register(BuiltInRegistries.ITEM, key, new BlockItem(block, new Item.Properties().setId(key)));
    }

    private static String name(ServerPlayer p) {
        return p.getGameProfile().name();
    }

    private static void send(ServerPlayer to, Packet packet) {
        if (to != null && ServerPlayNetworking.canSend(to, Packet.TYPE)) ServerPlayNetworking.send(to, packet);
    }

    private static void hangUp(MinecraftServer server, String me) {
        String other = calls.remove(me);
        if (other != null) calls.remove(other);
        if (other == null) other = ringing.remove(me);
        if (other == null) {
            other = ringing.entrySet().stream().filter(e -> e.getValue().equals(me))
                    .map(Map.Entry::getKey).findFirst().orElse(null);
            if (other != null) ringing.remove(other);
        }
        if (other != null) send(server.getPlayerList().getPlayerByName(other), Packet.of("end", me, ""));
    }

    private static boolean busy(String n) {
        return calls.containsKey(n) || ringing.containsKey(n) || ringing.containsValue(n);
    }

    private static void handle(MinecraftServer server, ServerPlayer sender, Packet p) {
        String me = name(sender);
        if (p.kind().equals("list")) {
            String names = server.getPlayerList().getPlayers().stream()
                    .filter(o -> o != sender && ServerPlayNetworking.canSend(o, Packet.TYPE))
                    .map(PhoneMod::name).limit(100).collect(Collectors.joining("\n"));
            send(sender, Packet.of("list", "", names));
            return;
        }
        if (p.kind().equals("end")) {
            hangUp(server, me);
            return;
        }
        ServerPlayer target = server.getPlayerList().getPlayerByName(p.who());
        if (target == null || target == sender || !ServerPlayNetworking.canSend(target, Packet.TYPE)) {
            if (!p.kind().equals("audio")) send(sender, Packet.of("error", p.who(), "Gracz jest offline albo nie ma moda"));
            return;
        }
        String to = name(target);
        switch (p.kind()) {
            case "msg" -> {
                if (p.text().length() <= 200) send(target, Packet.of("msg", me, p.text()));
            }
            case "call" -> {
                if (busy(me) || busy(to)) {
                    send(sender, Packet.of("error", to, "Zajęte"));
                } else {
                    ringing.put(me, to);
                    send(target, Packet.of("call", me, p.text()));
                }
            }
            case "accept" -> {
                if (ringing.remove(to, me)) {
                    calls.put(me, to);
                    calls.put(to, me);
                    send(target, Packet.of("accept", me, ""));
                }
            }
            case "audio" -> {
                if (to.equals(calls.get(me))) send(target, new Packet("audio", me, "", p.data()));
            }
            default -> {}
        }
    }
}
