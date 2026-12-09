<div align="center">
  <img src=".github/assets/nickplugin-banner.png" alt="NickPlugin Banner" width="100%" />

  <br />
  <br />

  <img src=".github/assets/nickplugin-icon.png" alt="NickPlugin Icon" width="110" />

  <h1>NickPlugin</h1>
  <p><strong>Hypixel-style <code>/nick</code> Written-Book Disguise &amp; Identity Protection Plugin for Spigot 1.8.8 / 1.8.9</strong></p>

  <p>
    <a href="https://github.com/TernuxPJ/NickPlugin/actions/workflows/build.yml">
      <img src="https://github.com/TernuxPJ/NickPlugin/actions/workflows/build.yml/badge.svg" alt="Build Status" />
    </a>
    <a href="https://github.com/TernuxPJ/NickPlugin/actions/workflows/auto-release.yml">
      <img src="https://github.com/TernuxPJ/NickPlugin/actions/workflows/auto-release.yml/badge.svg" alt="Auto Release" />
    </a>
    <a href="https://github.com/TernuxPJ/NickPlugin/releases/latest">
      <img src="https://img.shields.io/github/v/release/TernuxPJ/NickPlugin?label=Release&color=00c8ff" alt="Latest Release" />
    </a>
    <img src="https://img.shields.io/badge/Spigot-1.8.8%20%2F%201.8.9-orange" alt="Spigot 1.8.8" />
    <img src="https://img.shields.io/badge/Java-JDK%208%20%7C%2011%20%7C%2017%20%7C%2021-blue" alt="Java" />
    <img src="https://img.shields.io/badge/License-MIT-green" alt="MIT License" />
  </p>
</div>

---

## Overview

**NickPlugin** delivers a complete, packet-based `/nick` experience for Spigot 1.8.8 / 1.8.9 servers. Players configure their fake rank, skin, and username through an interactive virtual written-book GUI (with Sign GUI and chat fallbacks) without ever touching or overwriting inventory slots.

> **Note:** NickPlugin runs on servers you control. It cannot modify nicknames on external networks.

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

1. Download the latest `NickPlugin-x.y.z.jar` from [GitHub Releases](https://github.com/TernuxPJ/NickPlugin/releases/latest).
2. Drop the JAR into your server's `plugins/` folder.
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

Requires **JDK 17** and **Maven 3.8+** (compiles to **Java 8** bytecode for Spigot 1.8.8 compatibility):

```bash
mvn -B -U clean package
```

The compiled plugin JAR is generated at `target/NickPlugin-1.0.0.jar`.

---

## Automated CI/CD & Releases

- **CI Build (`.github/workflows/build.yml`)** — Runs on pushes and pull requests to verify compilation and upload the built JAR artifact.
- **Auto Build, Tag & Release (`.github/workflows/auto-release.yml`)** — On every push to `main` (unless `[skip release]` is in the commit message) or manual dispatch:
  1. Checks the current version in `pom.xml` (starts at `v1.0.0`; automatically increments patch `v1.0.1`, `v1.0.2`, ... if the tag already exists, or supports `patch` / `minor` / `major` via manual dispatch).
  2. Syncs `pom.xml` and `src/main/resources/plugin.yml`, commits, and pushes the version tag `vX.Y.Z`.
  3. Compiles `target/NickPlugin-X.Y.Z.jar`, generates `SHA256SUMS.txt`, and publishes a full **GitHub Release** automatically.

---

## License

Licensed under the [MIT License](LICENSE).
