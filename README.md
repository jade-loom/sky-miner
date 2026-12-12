# Sky Miner

Sky Miner adds a Survival progression from End City treasure to mining bedrock, the sky above the Overworld, and the void below it.

[CurseForge project and downloads](https://www.curseforge.com/minecraft/mc-mods/sky-miner)

## Install

| Requirement | Version |
| --- | --- |
| Minecraft Java Edition | 1.21.1 |
| Fabric Loader | 0.16.14 or later |
| Fabric API | 0.116.7+1.21.1 or later for Minecraft 1.21.1 |
| Java | 21 |

Install Fabric for Minecraft 1.21.1. Put the Sky Miner release JAR and the matching Fabric API JAR in the instance's `mods` folder. For multiplayer, install both JARs on the server and each client.

## Survival progression

1. Search End City treasure chests for the Bedrock Upgrade Smithing Template. Each eligible chest has an independent 10% chance to contain one.
2. Use a smithing table with the template in the first slot, a diamond or netherite pickaxe in the second, and obsidian in the third. The pickaxe keeps its name, enchantments, and existing damage.
3. Use the resulting **Bedrock-Enhanced Diamond Pickaxe** or **Bedrock-Enhanced Netherite Pickaxe** to collect three vanilla Bedrock blocks. Without Efficiency, hold Attack on the same block for **2,000 server ticks**, or 100 seconds at 20 TPS. Releasing Attack, switching tools or targets, or losing reach or sight clears your progress.
4. Craft the **Bedrock Pickaxe** with three Bedrock across the top row and sticks in the two remaining center slots. It mines bedrock using the same timing and mines ordinary blocks like a netherite pickaxe.
5. To collect Sky Blocks, stand within mining reach of the Overworld's upper build boundary and look upward. To collect Void Blocks, aim down through an opening in the lower build boundary from the edge of a nearby platform. Hold Attack on the highlighted coordinate for **40 server ticks** with the Bedrock Pickaxe.

The Bedrock Pickaxe's built-in magnet puts Sky and Void Blocks directly into your inventory. A full inventory leaves the coordinate available. Each upper or lower boundary coordinate can be harvested once per world. Placing or breaking a collected block leaves that record intact.

Craft one Sky Block with one sugar to make four **Sky Candies**. Each candy restores two hunger icons and gives you Hunger I for five seconds. Collecting a Sky Block unlocks the recipe.

All three pickaxes accept vanilla pickaxe enchantments. On bedrock, Efficiency adds its vanilla **level² + 1** bonus to the pickaxe's normal mining speed. The base duration scales by the ratio of normal speed to boosted speed. Efficiency V brings bedrock mining to **471 ticks** with enhanced diamond and **515 ticks** with enhanced netherite or bedrock.

## Placed blocks

Both blocks have full-block collision and can be selected and mined like ordinary blocks. Sky faces sample Minecraft's sky pass at the same screen coordinates and include the vanilla cloud pass when clouds are enabled. Sky Block faces follow the current dimension's background, so the Nether shows its fog background and the End shows its own sky.

Void faces use the vanilla Overworld lower-sky geometry and live fog in a downward view. The center of that view follows a compressed range of camera pitches so the faces show the lower void when viewed from above, from the side, or from below. Dimensions without the normal sky geometry use their own background fog for Void Blocks. Harvesting either block remains Overworld-only.

## Build and run

Use a Java 21 JDK. The Gradle wrapper downloads the build dependencies on the first run.

```sh
./gradlew build
./gradlew runClient
./gradlew runServer
```

In Windows PowerShell, use `.\gradlew.bat` with the same task names. The installable mod is `build/libs/sky-miner-1.0.6.jar`. The development server uses its own run directory and prompts for the Minecraft server EULA on first start.

The enhanced diamond and Bedrock pickaxes use ice-blue and charcoal recolors of Minecraft's diamond pickaxe. The enhanced netherite pickaxe has a custom 16×16 sprite.

## Release verification

The installable JAR loaded in the Minecraft 1.21.1 client and on a Fabric dedicated GameTest server. Server checks cover smithing, crafting, pickaxe enchantment eligibility, unenchanted bedrock mining and Efficiency I and V, 40-tick boundary harvesting, progress cancellation, inventory-full retry, competing miners, and reopening persisted boundary data. A seeded run produced 1,011 templates across 10,000 End City loot rolls, alongside vanilla chest loot.

The client displayed individual blocks and adjacent panels in clear daylight, with the Sky panel aligned to the outdoor background and the nearby stone masking its face. Sunset, night, rain, cloud settings, other dimensions, external renderers, and a live session with two networked clients were outside this visual and multiplayer check.
