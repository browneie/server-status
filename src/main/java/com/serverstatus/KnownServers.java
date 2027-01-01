package com.serverstatus;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URI;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

final class KnownServers {
    static final KnownServers NONE = new KnownServers(Map.of());

    private static final String LUNAR_SERVER_MAPPINGS = "https://servermappings.lunarclientcdn.com/";
    private static final int TIMEOUT_MILLIS = 10_000;

    private final Map<String, Server> byAddress;

    record Server(String name, String logo) {}

    private KnownServers(Map<String, Server> byAddress) {
        this.byAddress = byAddress;
    }

    static KnownServers download() throws IOException {
        URLConnection connection = URI.create(LUNAR_SERVER_MAPPINGS + "servers.json").toURL().openConnection();
        connection.setConnectTimeout(TIMEOUT_MILLIS);
        connection.setReadTimeout(TIMEOUT_MILLIS);
        try (Reader json = new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8)) {
            return read(json);
        }
    }

    static KnownServers read(Reader json) {
        Map<String, Server> byAddress = new HashMap<>();
        for (JsonElement element : new JsonParser().parse(json).getAsJsonArray()) {
            JsonObject entry = element.getAsJsonObject();
            Server server = new Server(entry.get("name").getAsString(),
                LUNAR_SERVER_MAPPINGS + "logos/" + entry.get("id").getAsString() + ".png");
            for (JsonElement address : entry.getAsJsonArray("addresses")) {
                byAddress.put(address.getAsString(), server);
            }
        }
        return new KnownServers(byAddress);
    }

    Server find(String host) {
        String domain = host;
        while (true) {
            Server server = byAddress.get(domain);
            int dot = domain.indexOf('.');
            if (server != null || dot < 0) {
                return server;
            }
            domain = domain.substring(dot + 1);
        }
    }
}
