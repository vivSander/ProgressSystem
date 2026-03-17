# ProgressSystem (Hytale Plugin)

ProgressSystem is a Hytale server plugin that adds region-based gathering progress, region coins, and a small discovery-pack shop UI. Players earn coins over time in each zone/biome, see their status in a HUD, and can spend coins on randomized packs.

## Features
- Region-aware progress that advances automatically while a player is in a zone/biome
- Region coins that are earned when progress completes
- Custom HUD showing region, biome, progress, and coins
- Region shop page with Discovery Packs and pack upgrades
- Per-player persistent state saved to disk

## Commands
- `/zone`
  - Shows current active zone, gathering progress, and coins
- `/zone set <zoneId>`
  - Manually set the active zone (debug/testing)
- `/regioncoin`
  - Lists coins per region
- `/regioncoin add <amount>`
  - Adds coins to the active region
- `/regioncoin set <amount>`
  - Sets coins for the active region
- `/region shop`
  - Opens the region shop page

## How It Works
- Every 2 seconds the plugin updates each online player.
- Progress increments by ~0.2% per second (about 500 seconds per coin).
- When progress reaches 100%, one coin is awarded for that region and progress resets.
- Regions are derived from the player's current zone; if missing, the current biome is used.

## Discovery Packs
- Pack level is per-region and ranges from 1 to 15.
- Opening a pack costs coins (cost increases every 3 levels).
- Upgrading a pack costs coins (cost increases by 1 each level).
- Higher pack levels improve the chance and quantity of items.

## Data Storage
Per-player state is stored as properties files under:
- `plugins/AscendantPlugin/data/<uuid>.properties`

Stored values include:
- Active zone
- Progress per region
- Coins per region
- Total earned per region
- Pack level per region
- Purchases per region

## Project Structure
- `src/main/java/com/Landscaper/plugin/AscendantPlugin.java` - Plugin entrypoint
- `src/main/java/com/Landscaper/plugin/ZonePlayerState.java` - Per-player state and persistence
- `src/main/java/com/Landscaper/plugin/ZoneStrengthHud.java` - HUD wiring and updates
- `src/main/java/com/Landscaper/plugin/RegionShopPage.java` - Shop UI logic and pack rewards
- `src/main/resources/Common/UI/Custom/ZoneStrengthHud.ui` - HUD layout
- `src/main/resources/Common/UI/Custom/RegionShopPage.ui` - Shop page layout
- `src/main/resources/manifest.json` - Plugin metadata

## Development
- Requires Java 25
- Import as a Gradle project
- Run the HytaleServer configuration to test

## Build
- Use the Gradle `build` task
- Output jar: `build/libs/ProgressSystem-0.0.1.jar` (name may vary)

## Versioning
See `CHANGELOG.md` for details.
