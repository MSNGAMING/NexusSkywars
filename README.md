# NexusSkywars
**Author:** NexusDevs  
**Platforms:** Paper, Purpur, and Folia (`1.21.0` – `26.3`)  
**Bytecode Target:** Java 21 (executes natively on Java 21 and Java 25 runtimes)

## Architecture Highlights
- **Single-JAR 1.21–26.3 Compatibility:** Zero NMS, zero obfuscated reflection, calendar-version parser (`1.21.x` & `26.x.y`), Adventure 4/5 safe text pipeline, runtime-checked `item_model` / `tooltip_display` / tick-based `WorldBorder` adapters, and Paper `PluginLoader` (`MavenLibraryResolver`) for zero external library dependencies.
- **100% Folia-Native Engine:** Built exclusively on `GlobalRegionScheduler`, `RegionScheduler`, `EntityScheduler`, and `AsyncScheduler`. Zero `BukkitScheduler`, zero synchronous `Entity#teleport`, zero Bukkit `Scoreboard` calls, and zero runtime `createWorld`/`unloadWorld` calls.
- **Zero-Dependency Chunk-Column Arena Reset Engine:** ZSTD-compressed palette + RLE chunk snapshots with automatic DIFF (<30% mutated) vs. FULL SNAPSHOT restoration, physics-free region slices, crash-recovery journaling, and a stuck-chunk watchdog.
- **4-Layer Fully GUI-Customizable Suite:**
  1. Custom anti-dupe Paper Inventory Engine (blocks shift-click, hotbar swaps, offhand swaps, double-click collect, and bundle-in-GUI exploits).
  2. Multi-client UI & Input layer: Paper `1.21.7–26.3` Native Dialog API + `AsyncChatEvent` fallback + optional Floodgate Cumulus Bedrock Forms + ItemsAdder/Nexo/Oraxen/CraftEngine custom asset resolvers.
  3. Player GUIs: Play Hub, Arena Browser, Kits + Per-Kit Hotbar Layout Editor, Pre-Game Voting (VIP weights), EULA-Safe Cosmetics, Perks, Levels/Prestige + Soul Well, and Isolated Spectator Tracker.
  4. Admin Visual Studio (`/sw admin`): Visual Arena Wizard + Setup Wand + Auto Chest Classifier, Drag-and-Drop Loot Table Editor + Drop Simulator, One-Click Inventory Kit Creator, and Live In-Game Menu Designer persisted straight to YAML.

## Build Instructions
```bash
# Requires JDK 21+
gradle :platform-paper:shadowJar
```
The compiled universal JAR will be output to `platform-paper/build/libs/NexusSkywars-1.0.0.jar`.

## Commands
- `/sw` — Open customizable Play Hub GUI (or Bedrock Cumulus Form)
- `/sw admin` — Open Visual Admin Studio (Arena Wizard, Loot Editor, Kit Creator, Live Menu Designer)
- `/sw kits` / `/sw perks` — Open Kits & Hotbar Editor / Perks GUI
- `/sw quickjoin [mode]` — Instant matchmaking queue
- `/sw leave` — Exit match and restore crash-safe player inventory snapshot
- `/sw setlobby` — Set main lobby spawn (saved by world `NamespacedKey`)
- `/sw doctor` — Run automated diagnostics (Folia spacing, snapshots, DB, hooks)
- `/sw perf` — Live reset & JVM profiler
- `/sw reload` — Safe internal hot-reload of configs, menus, loot tables, and locales
