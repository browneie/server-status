package com.serverstatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.Channels;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;

@DisabledOnOs(OS.WINDOWS)
class DiscordConnectionTest {
    private static final String OK = "{\"evt\":null}";

    private Path folder;

    @BeforeEach
    void createFolder() throws IOException {
        folder = Files.createTempDirectory(Path.of("/tmp"), "ipc");
    }

    @AfterEach
    void removeFolder() throws IOException {
        for (int i = 0; i < 10; i++) {
            Files.deleteIfExists(folder.resolve("discord-ipc-" + i));
        }
        Files.delete(folder);
    }

    @Test
    void sendsTheStatusAndSkipsDeadSockets() throws Exception {
        ServerSocketChannel.open(StandardProtocolFamily.UNIX).bind(address(0)).close();
        CompletableFuture<JsonObject> received = discord(1, "{\"evt\":\"READY\"}", OK);

        DiscordConnection discord = DiscordConnection.open(folder + "/");
        assertNotNull(discord);
        discord.show(new Status("Playing on Hypixel", "https://example.com/hypixel.png"), 1234);

        JsonObject args = received.get().getAsJsonObject("args");
        assertEquals(ProcessHandle.current().pid(), args.get("pid").getAsLong());
        JsonObject activity = args.getAsJsonObject("activity");
        assertEquals("Playing on Hypixel", activity.get("details").getAsString());
        assertEquals(1234, activity.getAsJsonObject("timestamps").get("start").getAsLong());
        assertEquals("https://example.com/hypixel.png", activity.getAsJsonObject("assets").get("large_image").getAsString());
        assertEquals("oneclient", activity.getAsJsonObject("assets").get("small_image").getAsString());
        assertThrows(IOException.class, () -> {
            discord.show(Status.MENUS, 1);
            discord.show(Status.MENUS, 1);
        });
        discord.close();
    }

    @Test
    void reportsErrors() throws Exception {
        discord(0, "{\"evt\":\"READY\"}", "{\"evt\":\"ERROR\"}");
        DiscordConnection discord = DiscordConnection.open(folder + "/");
        assertThrows(IOException.class, () -> discord.show(Status.MENUS, 1));
        discord.close();
    }

    @Test
    void findsNothingWithoutDiscord() {
        assertNull(DiscordConnection.open(folder + "/"));
    }

    private UnixDomainSocketAddress address(int number) {
        return UnixDomainSocketAddress.of(folder.resolve("discord-ipc-" + number));
    }

    private CompletableFuture<JsonObject> discord(int number, String... replies) throws IOException {
        ServerSocketChannel server = ServerSocketChannel.open(StandardProtocolFamily.UNIX).bind(address(number));
        return CompletableFuture.supplyAsync(() -> {
            try (server; SocketChannel client = server.accept()) {
                DataInputStream in = new DataInputStream(Channels.newInputStream(client));
                String last = "";
                for (String reply : replies) {
                    in.readInt();
                    last = new String(in.readNBytes(Integer.reverseBytes(in.readInt())), StandardCharsets.UTF_8);
                    byte[] body = reply.getBytes(StandardCharsets.UTF_8);
                    client.write(ByteBuffer.allocate(8 + body.length).order(ByteOrder.LITTLE_ENDIAN).putInt(1).putInt(body.length).put(body).flip());
                }
                return new JsonParser().parse(last).getAsJsonObject();
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
    }
}
