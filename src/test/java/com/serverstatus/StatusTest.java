package com.serverstatus;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.StringReader;

import org.junit.jupiter.api.Test;

class StatusTest {
    private static final KnownServers KNOWN = KnownServers.read(new StringReader(
        "[{\"id\":\"hypixel\",\"name\":\"Hypixel\",\"addresses\":[\"hypixel.net\",\"hypixel.io\"]}]"));
    private static final Status HYPIXEL = new Status("Playing on Hypixel", "https://servermappings.lunarclientcdn.com/logos/hypixel.png");

    @Test
    void showsTheNameAndLogoOfKnownServers() {
        for (String address : new String[] {"hypixel.net", "proxy.hypixel.net", " MC.Hypixel.io.:25565 "}) {
            assertEquals(HYPIXEL, Status.onServer(address, "my server", KNOWN));
        }
    }

    @Test
    void usesTheSavedNameOrAddressOfOtherServers() {
        assertEquals(new Status("Playing on Fun Server", null), Status.onServer("play.nothypixel.net", "Fun Server", KNOWN));
        assertEquals(new Status("Playing on play.nothypixel.net", null), Status.onServer("play.nothypixel.net", "Minecraft Server", KNOWN));
        assertEquals(new Status("Playing on mc.hypixel.net", null), Status.onServer("mc.hypixel.net", "", KnownServers.NONE));
    }

    @Test
    void keepsPlainIpAddressesPrivate() {
        for (String address : new String[] {"203.0.113.7", "203.0.113.7:25565", "localhost", "[2001:db8::1]:25565", "2001:db8::1", ""}) {
            assertEquals(Status.PRIVATE_SERVER, Status.onServer(address, "Friend's server", KNOWN));
        }
    }
}
