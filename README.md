# Server Status

A Minecraft 1.8.9 client mod that shows the server you're on in your Discord status, with its name and logo. Made for
[OneClient](https://polyfrost.org)'s 1.8.9 profile, which runs on [Ornithe](https://ornithemc.net).

![A Discord status that says "Playing on Hypixel", with Hypixel's logo](screenshots/status.png)

## What it shows

- **Known servers:** their name and logo, from Lunar Client's public
  [ServerMappings](https://github.com/LunarClient/ServerMappings) list.
- **Other servers:** the name you saved them under, or their address if they have none.
- **Servers you join by plain IP:** only "Playing on a private server", so nobody sees the address.
- **Everything else:** "Playing singleplayer" or "In the menus".

The mod downloads the list once each time the game starts. The status appears under OneClient's name, because it uses the
same Discord app as the OneClient launcher. This is not an official OneClient mod.

## Install

1. Download the jar from [Releases](../../releases).
2. Open your 1.8.9 profile in OneClient and drag the jar onto the window.
3. Turn off **Discord RPC** in the launcher's settings, so the two don't clash.

## Building

Needs JDK 25 or newer.

```bash
./gradlew build
```

The jar is written to `build/libs/`.

## License

[MIT](LICENSE)
