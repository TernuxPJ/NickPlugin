<div align="center">
  <img src=".github/assets/nickplugin-banner.png" alt="NickPlugin Banner" width="100%" />

  <br />
  <br />

  <img src=".github/assets/nickplugin-icon.png" alt="NickPlugin Icon" width="110" />

  <h1>NickPlugin</h1>
  <p><strong>Hypixel-style <code>/nick</code> Written-Book Disguise &amp; Identity Protection Plugin for Spigot / Paper 1.8.8</strong></p>

  <p>
    <a href="https://github.com/TernuxPJ/NickPlugin/actions/workflows/auto-release.yml"><img src="https://github.com/TernuxPJ/NickPlugin/actions/workflows/auto-release.yml/badge.svg" alt="Auto Build, Tag & Release" /></a>
    <a href="https://github.com/TernuxPJ/NickPlugin/releases/latest"><img src="https://img.shields.io/github/v/release/TernuxPJ/NickPlugin?label=Release&color=00c8ff" alt="Latest Release" /></a>
    <img src="https://img.shields.io/badge/Server-Spigot%20%2F%20Paper%201.8.8-orange" alt="Spigot / Paper 1.8.8" />
    <img src="https://img.shields.io/badge/Java-JDK%208%20%7C%2011%20%7C%2017%20%7C%2021-blue" alt="Java JDK 8 | 11 | 17 | 21" />
    <img src="https://img.shields.io/badge/License-MIT-green" alt="MIT License" />
  </p>
</div>

---

## Overview

**NickPlugin** delivers a complete, packet-based `/nick` experience for **Spigot / Paper 1.8.8** servers (`v1_8_R3`). Players configure their fake rank, skin, and username through an interactive virtual written-book GUI (with Sign GUI and chat fallbacks) without ever touching or overwriting inventory slots.

> **Note:** NickPlugin runs on servers you control. It cannot modify nicknames on external networks.

---

## Supported Versions & Compatibility

| Component | Supported Versions | Notes |
| :--- | :--- | :--- |
| **Minecraft Server** | **Spigot / Paper / TacoSpigot 1.8.8** (`v1_8_R3`) | Uses reflection-only 1.8.8 NMS packets (not for native 1.17+ servers) |
| **Minecraft Clients** | **1.8.8 / 1.8.9** (native), **1.9 – 1.21+** (via ViaVersion) | Install ViaVersion on your 1.8.8 server for newer clients |
| **Java Runtime** | **JDK 8, 11, 17, and 21+** | Use `NickPlugin-x.y.z.jar` for universal compatibility across all JVMs |
| **Optional Hooks** | **PlaceholderAPI 2.11+**, **TAB (v4 / v5 / v6)**, **LuckPerms**, **LPC** | Auto-detected at startup |

---

## Features

- **Packet-Based Virtual Book GUI** — Interactive multi-step flow (`Disclaimer -> Rank -> Skin -> Custom / Random Name -> Confirm / Reroll -> Final Confirmation`) with zero inventory interference.
- **Full 1.8.8 NMS `GameProfile` Disguise** — Swaps your overhead nametag, tablist identity, player packets, and skin (including asynchronous Mojang/MineSkin fetching & caching for Random Skins, plus optional self-respawn refresh).
- **Identity Leak Protection** — Masks real usernames in Join, Quit, and Death messages, filters blocked custom names and staff/profanity substrings, and exposes TAB sorting placeholders (`%nickplugin_rank%`, `%nickplugin_sort%`).
- **Lobby / Disabled Worlds Mode** — Automatically suspends disguises in configured lobby worlds and restores them when entering game worlds.
- **Async Debounced Storage (`data.yml`)** — Keeps `config.yml` comments untouched while persisting player nicknames safely.
- **Anti-Spam Cooldown** — Configurable `/nick` cooldown (`nick-cooldown-seconds`) with admin/developer bypasses.
- **Staff & Developer Oversight** — `/realname`, `/nick check`, `/nick list`, `/nick reload`, `/nick reset <player>`, `/unnick [player]`, and OP/Developer real-name visibility in command tab-completion and targeting.
- **Live Action Bar Indicator** — Displays `&fYou are currently &cNICKED` while disguised.
- **Seamless Ecosystem Hooks** — Built-in integration with **TAB**, **LuckPerms**, **PlaceholderAPI**, and **LPC** (see [`SETUP-TAB-LPC.md`](SETUP-TAB-LPC.md)).

---

## Installation

1. Download the JAR for your server from [GitHub Releases](https://github.com/TernuxPJ/NickPlugin/releases/latest):
   - `NickPlugin-x.y.z.jar` — **Universal** (Java 8 bytecode, runs on JDK 8, 11, 17, and 21+)
   - `NickPlugin-x.y.z-jdk8.jar` / `-jdk11.jar` / `-jdk17.jar` / `-jdk21.jar` — Native JDK-targeted builds
2. Drop the JAR into your 1.8.8 server's `plugins/` folder.
3. *(Recommended)* Install **PlaceholderAPI**, **TAB**, **LuckPerms**, and **LPC** for full chat & tablist formatting.
4. Start or restart your server to generate `plugins/NickPlugin/config.yml`.
5. Follow [`SETUP-TAB-LPC.md`](SETUP-TAB-LPC.md) to configure TAB sorting and LPC chat placeholders.

---

## Commands

| Command | Aliases | Description | Permission |
| :--- | :--- | :--- | :--- |
| `/nick` | `/nickname` | Open the interactive nickname setup book | `nickplugin.use` |
| `/nick custom` | — | Open the custom username input GUI | `nickplugin.custom` |
| `/nick reset [player]` | — | Reset your nickname (or force-unnick another player) | `nickplugin.use` / `nickplugin.admin` |
| `/unnick [player]` | `/resetnick`, `/forceresetnick` | Reset your own nickname or force-unnick a player | `nickplugin.use` / `nickplugin.admin` |
| `/realname [nick\|list]` | `/rn`, `/nickcheck`, `/checknick`, `/nicklist` | Reveal real usernames of nicked players | `nickplugin.admin` |
| `/nick check <nick>` | — | Look up the real player behind a nickname | `nickplugin.admin` |
| `/nick list` | — | List all currently nicked online players | `nickplugin.admin` |
| `/nick reload` | — | Reload `config.yml` and refresh online nicked players | `nickplugin.admin` |

---

## Permissions

| Permission | Default | Description |
| :--- | :---: | :--- |
| `nickplugin.use` | `true` | Access `/nick` and `/unnick` |
| `nickplugin.custom` | `true` | Enter custom nicknames via book, Sign GUI, or chat |
| `nickplugin.see.real` | `op` | See and target real usernames of nicked players in commands |
| `nickplugin.bypass.cooldown` | `op` | Bypass the `/nick` cooldown timer |
| `nickplugin.bypass.filter` | `op` | Bypass blocked custom words and staff name filters |
| `nickplugin.admin` | `op` | Access `/realname`, `/nick check`, `/nick list`, `/nick reload`, and force-unnick |
| `nickplugin.developer` | `op` | Grants `nickplugin.admin`, `nickplugin.see.real`, and all bypass permissions |

---

## PlaceholderAPI Placeholders

| Placeholder | Output |
| :--- | :--- |
| `%nickplugin_name%` | Active nickname if nicked, otherwise real username |
| `%nickplugin_prefix%` | Fake rank prefix if nicked, otherwise LuckPerms prefix |
| `%nickplugin_suffix%` | Empty if nicked, otherwise LuckPerms suffix |
| `%nickplugin_displayname%` | Full prefix + name + suffix |
| `%nickplugin_realname%` | Always the player's real username |
| `%nickplugin_is_nicked%` | `true` or `false` |
| `%nickplugin_rank%` | Fake rank name (`DEFAULT`, `VIP`, `VIP+`, `MVP`, `MVP+`) |
| `%nickplugin_sort%` | Numeric TAB sort priority from `config.yml` |

---

## Building From Source

Requires **Maven 3.8+** and **JDK 8, 11, 17, or 21**:

```bash
# Universal Java 8 bytecode (works on JDK 8 - 21+)
mvn -B clean package

# Or target a specific JDK (e.g. 17 or 21)
mvn -B clean package -Dmaven.compiler.source=17 -Dmaven.compiler.target=17
```

---

## Automated CI/CD & Releases

- **Auto Build, Tag & Release (`.github/workflows/auto-release.yml`)** — Runs on every push to `main` (unless `[skip release]` is in the commit message), on any pushed `v*` tag, or via manual dispatch (`auto` / `patch` / `minor` / `major` / exact version):
  1. Auto-sets and syncs the version across `pom.xml`, `plugin.yml`, `config.yml`, and `SkinFetcher.java`.
  2. Compiles and verifies all 5 release JARs (`Universal`, `JDK 8`, `JDK 11`, `JDK 17`, `JDK 21`) + `SHA256SUMS.txt`.
  3. Pushes the git tag `vX.Y.Z` and publishes the complete **GitHub Release** automatically.
- **PR Matrix Build (`.github/workflows/build.yml`)** — Verifies pull requests across JDK 8, 11, 17, and 21.

---

## License

Licensed under the [MIT License](LICENSE).
