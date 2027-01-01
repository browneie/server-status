package com.serverstatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Writer;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

@EnabledOnOs(OS.WINDOWS)
class WindowsPipeTest {
    private static final String FAKE_DISCORD = """
        & {
            $pipe = New-Object IO.Pipes.NamedPipeServerStream('discord-ipc-3')
            [Console]::Out.WriteLine('listening')
            $pipe.WaitForConnection()
            $in = New-Object IO.BinaryReader($pipe)
            $out = New-Object IO.BinaryWriter($pipe)
            foreach ($reply in '{"evt":"READY"}', '{"evt":null}') {
                $null = $in.ReadInt32()
                [Console]::Out.WriteLine([Text.Encoding]::UTF8.GetString($in.ReadBytes($in.ReadInt32())))
                $body = [Text.Encoding]::UTF8.GetBytes($reply)
                $out.Write([int] 1)
                $out.Write([int] $body.Length)
                $out.Write($body)
                $out.Flush()
            }
            $pipe.WaitForPipeDrain()
            $pipe.Dispose()
        }

        """;

    @Test
    void sendsTheStatusThroughAPipe() throws Exception {
        assertNull(DiscordConnection.open());

        Process process = new ProcessBuilder("powershell", "-NoProfile", "-Command", "-").redirectErrorStream(true).start();
        try (BufferedReader said = process.inputReader()) {
            try (Writer script = process.outputWriter()) {
                script.write(FAKE_DISCORD);
            }
            assertEquals("listening", said.readLine());

            DiscordConnection discord = DiscordConnection.open();
            assertNotNull(discord);
            discord.show(new Status("Playing on Hypixel", "https://example.com/hypixel.png"), 1234);

            assertEquals(1, new JsonParser().parse(said.readLine()).getAsJsonObject().get("v").getAsInt());
            JsonObject args = new JsonParser().parse(said.readLine()).getAsJsonObject().getAsJsonObject("args");
            assertEquals("Playing on Hypixel", args.getAsJsonObject("activity").get("details").getAsString());
            process.waitFor();
            assertThrows(IOException.class, () -> discord.show(Status.MENUS, 1));
            discord.close();
        } finally {
            process.destroyForcibly();
        }
    }
}
