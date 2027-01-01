package com.serverstatus;

import java.util.Locale;
import java.util.regex.Pattern;

record Status(String text, String logo) {
    static final Status MENUS = new Status("In the menus", null);
    static final Status SINGLEPLAYER = new Status("Playing singleplayer", null);
    static final Status PRIVATE_SERVER = new Status("Playing on a private server", null);

    private static final String UNNAMED_SERVER = "Minecraft Server";
    private static final Pattern PORT = Pattern.compile("\\.?(:\\d+)?$");
    private static final Pattern DOMAIN = Pattern.compile("([a-z0-9_-]+\\.)+[a-z][a-z0-9-]+");

    static Status onServer(String address, String savedName, KnownServers known) {
        String host = PORT.matcher(address.trim().toLowerCase(Locale.ROOT)).replaceFirst("");
        if (!DOMAIN.matcher(host).matches()) {
            return PRIVATE_SERVER;
        }
        KnownServers.Server server = known.find(host);
        if (server != null) {
            return new Status("Playing on " + server.name(), server.logo());
        }
        boolean named = savedName != null && !savedName.isBlank() && !savedName.equals(UNNAMED_SERVER);
        return new Status("Playing on " + (named ? savedName.strip() : host), null);
    }
}
