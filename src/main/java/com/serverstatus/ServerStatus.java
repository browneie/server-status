package com.serverstatus;

import java.io.IOException;

import com.google.gson.JsonParseException;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.options.ServerListEntry;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class ServerStatus implements ClientModInitializer {
    private static final Logger LOGGER = LogManager.getLogger("Server Status");
    private static final long UPDATE_MILLIS = 5_000;

    @Override
    public void onInitializeClient() {
        Thread.ofPlatform().daemon().name("Server Status").start(ServerStatus::run);
    }

    private static void run() {
        KnownServers known = downloadKnownServers();
        Status shown = null;
        long since = 0;
        DiscordConnection discord = null;
        while (true) {
            Status status = currentStatus(known);
            if (!status.equals(shown)) {
                shown = status;
                since = System.currentTimeMillis();
            }
            try {
                if (discord == null) {
                    discord = DiscordConnection.open();
                }
                if (discord != null) {
                    discord.show(status, since);
                }
            } catch (IOException lost) {
                LOGGER.warn("Lost the connection to Discord, trying again: {}", lost.getMessage());
                discord.close();
                discord = null;
            }
            try {
                Thread.sleep(UPDATE_MILLIS);
            } catch (InterruptedException stopped) {
                return;
            }
        }
    }

    private static KnownServers downloadKnownServers() {
        try {
            return KnownServers.download();
        } catch (IOException | JsonParseException failed) {
            LOGGER.warn("Couldn't get the list of server names and logos", failed);
            return KnownServers.NONE;
        }
    }

    private static Status currentStatus(KnownServers known) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.world == null) {
            return Status.MENUS;
        }
        ServerListEntry server = minecraft.getCurrentServerEntry();
        return minecraft.isIntegratedServerRunning() || server == null
            ? Status.SINGLEPLAYER
            : Status.onServer(server.ip, server.name, known);
    }
}
