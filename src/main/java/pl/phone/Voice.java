package pl.phone;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;
import java.util.Arrays;
import java.util.concurrent.ArrayBlockingQueue;

public final class Voice {
    private static final AudioFormat FORMAT = new AudioFormat(16000, 16, 1, true, false);
    private static final ArrayBlockingQueue<byte[]> incoming = new ArrayBlockingQueue<>(10);
    private static volatile int session;
    public static volatile boolean muted;

    public static void start(String other) {
        int id = ++session;
        muted = false;
        incoming.clear();
        thread(() -> {
            try (TargetDataLine mic = AudioSystem.getTargetDataLine(FORMAT)) {
                mic.open(FORMAT, 5120);
                mic.start();
                PhoneClient.status("Mikrofon działa");
                byte[] buf = new byte[1280];
                while (id == session) {
                    int n = mic.read(buf, 0, buf.length);
                    if (n <= 0 || muted) continue;
                    byte[] copy = Arrays.copyOf(buf, n);
                    Minecraft.getInstance().execute(() -> {
                        if (id == session && ClientPlayNetworking.canSend(Packet.TYPE))
                            ClientPlayNetworking.send(new Packet("audio", other, "", copy));
                    });
                }
            } catch (Exception e) {
                PhoneClient.status("Mikrofon nie działa: " + e.getMessage());
            }
        });
        thread(() -> {
            try (SourceDataLine out = AudioSystem.getSourceDataLine(FORMAT)) {
                out.open(FORMAT, 5120);
                out.start();
                while (id == session) {
                    byte[] data = incoming.poll(100, java.util.concurrent.TimeUnit.MILLISECONDS);
                    if (data != null) out.write(data, 0, data.length - data.length % 2);
                }
            } catch (Exception e) {
                PhoneClient.status("Głośnik nie działa: " + e.getMessage());
            }
        });
    }

    public static void play(byte[] data) {
        if (!incoming.offer(data)) {
            incoming.poll();
            incoming.offer(data);
        }
    }

    public static void stop() {
        session++;
    }

    private static void thread(Runnable r) {
        Thread t = new Thread(r, "phone-voice");
        t.setDaemon(true);
        t.start();
    }
}
