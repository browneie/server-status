package com.serverstatus;

import java.io.Closeable;
import java.io.DataInputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.Channels;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

final class DiscordConnection {
    private static final String ONECLIENT_APP_ID = "1426999264633946334";
    private static final boolean WINDOWS = System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows");
    private static final int HANDSHAKE = 0;
    private static final int FRAME = 1;
    private static final int CLOSE = 2;
    private static final int MAX_REPLY_BYTES = 1 << 20;

    private final Closeable connection;
    private final DataInputStream in;
    private final OutputStream out;

    private DiscordConnection(Closeable connection, InputStream in, OutputStream out) {
        this.connection = connection;
        this.in = new DataInputStream(in);
        this.out = out;
    }

    static DiscordConnection open() {
        return open(WINDOWS ? "\\\\.\\pipe\\" : unixFolder() + "/");
    }

    static DiscordConnection open(String location) {
        for (int i = 0; i < 10; i++) {
            try {
                DiscordConnection discord = connect(location + "discord-ipc-" + i);
                try {
                    JsonObject hello = new JsonObject();
                    hello.addProperty("v", 1);
                    hello.addProperty("client_id", ONECLIENT_APP_ID);
                    discord.request(HANDSHAKE, hello);
                    return discord;
                } catch (IOException refused) {
                    discord.close();
                }
            } catch (IOException notListening) {
                continue;
            }
        }
        return null;
    }

    private static String unixFolder() {
        String runtimeFolder = System.getenv("XDG_RUNTIME_DIR");
        return runtimeFolder != null ? runtimeFolder : System.getProperty("java.io.tmpdir");
    }

    private static DiscordConnection connect(String path) throws IOException {
        if (WINDOWS) {
            RandomAccessFile pipe = new RandomAccessFile(path, "rw");
            return new DiscordConnection(pipe, new FileInputStream(pipe.getFD()), new FileOutputStream(pipe.getFD()));
        }
        SocketChannel socket = SocketChannel.open(UnixDomainSocketAddress.of(path));
        return new DiscordConnection(socket, Channels.newInputStream(socket), Channels.newOutputStream(socket));
    }

    void show(Status status, long sinceMillis) throws IOException {
        JsonObject timestamps = new JsonObject();
        timestamps.addProperty("start", sinceMillis);
        JsonObject assets = new JsonObject();
        assets.addProperty("large_image", status.logo() == null ? "oneclient" : status.logo());
        if (status.logo() != null) {
            assets.addProperty("small_image", "oneclient");
            assets.addProperty("small_text", "OneClient");
        }
        JsonObject activity = new JsonObject();
        activity.addProperty("details", status.text());
        activity.add("timestamps", timestamps);
        activity.add("assets", assets);
        JsonObject args = new JsonObject();
        args.addProperty("pid", ProcessHandle.current().pid());
        args.add("activity", activity);
        JsonObject command = new JsonObject();
        command.addProperty("cmd", "SET_ACTIVITY");
        command.add("args", args);
        command.addProperty("nonce", UUID.randomUUID().toString());
        request(FRAME, command);
    }

    void close() {
        try {
            connection.close();
        } catch (IOException alreadyGone) {
            return;
        }
    }

    private void request(int opcode, JsonObject message) throws IOException {
        byte[] body = message.toString().getBytes(StandardCharsets.UTF_8);
        out.write(ByteBuffer.allocate(8 + body.length).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(opcode).putInt(body.length).put(body).array());

        int replyOpcode = Integer.reverseBytes(in.readInt());
        int length = Integer.reverseBytes(in.readInt());
        if (length < 0 || length > MAX_REPLY_BYTES) {
            throw new IOException("Discord sent a reply of " + length + " bytes");
        }
        byte[] replyBody = new byte[length];
        in.readFully(replyBody);
        String reply = new String(replyBody, StandardCharsets.UTF_8);
        if (replyOpcode == CLOSE || isError(reply)) {
            throw new IOException("Discord said no: " + reply);
        }
    }

    private static boolean isError(String reply) {
        JsonObject json = new JsonParser().parse(reply).getAsJsonObject();
        return json.has("evt") && !json.get("evt").isJsonNull() && json.get("evt").getAsString().equals("ERROR");
    }
}
