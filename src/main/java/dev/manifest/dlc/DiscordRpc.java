package dev.manifest.dlc;

import com.google.gson.JsonObject;
import java.io.Closeable;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/** Discord Rich Presence через локальный IPC, без сторонних библиотек. */
public class DiscordRpc {
    private interface Pipe extends Closeable {
        void write(byte[] data) throws IOException;
        void readFully(byte[] data) throws IOException;
    }

    private record State(boolean enabled, String clientId, String details, String state) {}

    private final long startedAt = System.currentTimeMillis() / 1000;
    private volatile State wanted = new State(false, "", "", "");
    private volatile boolean running;
    private Thread thread;
    private Pipe pipe;

    public void start() {
        running = true;
        thread = new Thread(this::loop, "ManifestDLC-Discord");
        thread.setDaemon(true); // не мешает закрытию игры
        thread.start();
    }

    public void update(boolean enabled, String clientId, String details, String state) {
        wanted = new State(enabled, clientId == null ? "" : clientId.trim(), details, state);
    }

    public void stop() {
        running = false;
        if (thread != null) thread.interrupt();
    }

    private void loop() {
        State sent = null;
        String connectedId = null;
        while (running) {
            State next = wanted;
            try {
                if (!next.enabled() || next.clientId().isEmpty()) {
                    disconnect();
                    sent = null;
                } else {
                    if (pipe == null || !next.clientId().equals(connectedId)) {
                        disconnect();
                        connect(next.clientId());
                        connectedId = next.clientId();
                        sent = null;
                    }
                    if (!next.equals(sent)) {
                        send(1, activity(next));
                        read();
                        sent = next;
                    }
                }
                Thread.sleep(3000);
            } catch (InterruptedException e) {
                break;
            } catch (IOException e) { // Discord закрыт: пробуем позже
                disconnect();
                sent = null;
                try {
                    Thread.sleep(15000);
                } catch (InterruptedException stop) {
                    break;
                }
            }
        }
        disconnect();
    }

    private String activity(State s) {
        JsonObject timestamps = new JsonObject();
        timestamps.addProperty("start", startedAt);
        JsonObject assets = new JsonObject();
        assets.addProperty("large_image", "logo"); // имя картинки в Developer Portal
        assets.addProperty("large_text", "ManifestDLC");
        JsonObject activity = new JsonObject();
        activity.addProperty("details", s.details());
        activity.addProperty("state", s.state());
        activity.add("timestamps", timestamps);
        activity.add("assets", assets);
        JsonObject args = new JsonObject();
        args.addProperty("pid", ProcessHandle.current().pid());
        args.add("activity", activity);
        JsonObject root = new JsonObject();
        root.addProperty("cmd", "SET_ACTIVITY");
        root.add("args", args);
        root.addProperty("nonce", UUID.randomUUID().toString());
        return root.toString();
    }

    private void connect(String clientId) throws IOException {
        pipe = open();
        JsonObject hello = new JsonObject();
        hello.addProperty("v", 1);
        hello.addProperty("client_id", clientId);
        send(0, hello.toString());
        read();
    }

    private void send(int opcode, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        ByteBuffer frame = ByteBuffer.allocate(8 + body.length).order(ByteOrder.LITTLE_ENDIAN);
        frame.putInt(opcode).putInt(body.length).put(body);
        pipe.write(frame.array());
    }

    private String read() throws IOException {
        byte[] head = new byte[8];
        pipe.readFully(head);
        ByteBuffer buf = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN);
        int opcode = buf.getInt(), length = buf.getInt();
        if (length < 0 || length > 65536) throw new IOException("bad frame");
        byte[] body = new byte[length];
        pipe.readFully(body);
        if (opcode == 2) throw new IOException("Discord закрыл соединение: " + new String(body, StandardCharsets.UTF_8));
        return new String(body, StandardCharsets.UTF_8);
    }

    private void disconnect() {
        if (pipe == null) return;
        try {
            pipe.close();
        } catch (IOException ignored) {
            // уже закрыт
        }
        pipe = null;
    }

    private static Pipe open() throws IOException {
        boolean windows = System.getProperty("os.name").toLowerCase().contains("win");
        for (int i = 0; i < 10; i++) {
            if (windows) {
                try {
                    RandomAccessFile file = new RandomAccessFile("\\\\.\\pipe\\discord-ipc-" + i, "rw");
                    return new Pipe() {
                        public void write(byte[] d) throws IOException { file.write(d); }
                        public void readFully(byte[] d) throws IOException { file.readFully(d); }
                        public void close() throws IOException { file.close(); }
                    };
                } catch (IOException tryNext) {
                    continue;
                }
            }
            String dir = System.getenv("XDG_RUNTIME_DIR");
            if (dir == null) dir = System.getenv("TMPDIR");
            if (dir == null) dir = "/tmp";
            Path path = Path.of(dir, "discord-ipc-" + i);
            if (!Files.exists(path)) continue;
            SocketChannel channel = SocketChannel.open(StandardProtocolFamily.UNIX);
            try {
                channel.connect(UnixDomainSocketAddress.of(path));
            } catch (IOException e) {
                channel.close();
                continue;
            }
            return new Pipe() {
                public void write(byte[] d) throws IOException {
                    ByteBuffer b = ByteBuffer.wrap(d);
                    while (b.hasRemaining()) channel.write(b);
                }
                public void readFully(byte[] d) throws IOException {
                    ByteBuffer b = ByteBuffer.wrap(d);
                    while (b.hasRemaining()) {
                        if (channel.read(b) < 0) throw new IOException("closed");
                    }
                }
                public void close() throws IOException { channel.close(); }
            };
        }
        throw new IOException("Discord не запущен");
    }
}
