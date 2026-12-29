package pl.phone;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** kind: list, msg, call, accept, end, audio, error. who: odbiorca (do serwera) lub nadawca (od serwera). */
public record Packet(String kind, String who, String text, byte[] data) implements CustomPacketPayload {
    public static final Type<Packet> TYPE = new Type<>(Identifier.fromNamespaceAndPath("phonemod", "packet"));
    public static final StreamCodec<RegistryFriendlyByteBuf, Packet> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeUtf(p.kind, 16);
                buf.writeUtf(p.who, 64);
                buf.writeUtf(p.text, 2048);
                buf.writeByteArray(p.data);
            },
            buf -> new Packet(buf.readUtf(16), buf.readUtf(64), buf.readUtf(2048), buf.readByteArray(4096)));

    public static Packet of(String kind, String who, String text) {
        return new Packet(kind, who, text, new byte[0]);
    }

    @Override
    public Type<Packet> type() {
        return TYPE;
    }
}
