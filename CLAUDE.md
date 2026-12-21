# Faultline SMP

Custom Minecraft survival server (formerly **Limbo SMP**, renamed to **Faultline SMP**).
Owner: ndjdjs (YouTube: vo0ise). Talks casually and directly, pushes back when something
is wrong, prefers concrete/data-backed answers over generic advice.

> This file was rebuilt from claude.ai saved memory (the original claude.ai chats were not
> in the data export). If something here is wrong or outdated, fix it here.

## Server setup
- **Paper** server, with **Geyser** (Bedrock players) and **ViaVersion**.
- The server runs **Paper 26.2** (new Minecraft version numbering). The poms still compile against
  `paper-api 1.21.11-R0.1-SNAPSHOT` (`api-version: '1.21'`), and the plugins also compile cleanly against 26.2.
  Resource packs use `pack_format` 75 (FaultlineSMP.zip supports 69–75); if 26.2 clients call the pack
  incompatible, raise `max_format` in its pack.mcmeta.
- Hosting: moved from Apex Hosting to a **self-managed OVHcloud VPS**.
  (Apex/Bisect are competitors — Faultline can't appear in BisectHosting sponsor content.)
- Third-party plugin: **DropHeads** by EvModder.

## Gameplay design
- **Currency is player heads.** The **Black Market** building trades player heads for
  shulker boxes based on a staff-assigned tier.
- **Tiers:** numeric 1–8 (1 worst, 8 best). 6–8 are reserved for MC Comp-level players.
- **Scrapped:** permadeath and the ban/"Otherside" system. (Older plugin code had
  permadeath phases — don't build on that unless asked.)
- **Sidebar scoreboard** titled "Faultline SMP": kills, deaths, ping.
- **/leaderboard**: kills only.
- **Faultline Index**: in-game item & creature codex. Crafted from Leather + Book, and given
  on first join.

## Custom plugins: source in `plugins/`
All are Maven projects: Java 21, `paper-api 1.21.11-R0.1-SNAPSHOT`. Build with
`cd plugins/<Name> && mvn package`; the jar lands in `target/`.

| Plugin | Package | What it does | Commands |
|---|---|---|---|
| **LimboBlackMarket** | `net.limbosmp.blackmarket` | Head-tier economy, **ranked tiers** (`Ranked.java`), kill/death stats, kill streaks, anti-farm, quests + Quest Book, friendly-fire logging, global reload, **head bounties** (`Bounties.java`) | `/tier`, `/rank [player\|best [tier]]`, `/markethelp`, `/stats`, `/leaderboard`, `/tierleaderboard`, `/faultlinereload` (`/freload`), `/givequestbook`, `/bounty [place <player> [n]\|list\|info\|cancel\|claim]` |
| **FaultlineItems** | `net.faultlinesmp.items` | All custom items + accessories (3-slot `/accessories` GUI), staffs, spawn eggs, diving gear, Kraken & Diamond Jacob gear, Skeleton Wanderer cave trader, **the Caravan** (`Caravan.java`), **weather events** (`Weather.java`), **Mimics + Skeleton Knights** (`Creatures.java`), **new gear, music discs, museum pedestals** (`Gear.java`), admin `/itemsmenu`, **OldGear** (`OldGear.java`: takes the removed bosses' items and trophies away) | many `/give*` commands, `/itemsmenu` (`/fitems`), `/itemsreload`, `/cavetrader`, `/batform`, `/caravan [now\|here\|stop\|reroll]`, `/queenspider spawn`, `/fweather [list\|<event> [player]\|stop\|status]` (was `/fevent`: renamed, FaultlineEvents owns that name; bare `/fweather` lists the 2 events (sandstorm, eclipse; the blizzard was removed) with click-to-start buttons; also in /itemsmenu), `/fcreature <mimic\|knights>`, `/fgear`, `/givedisc <id> [player]`, `/fenchant [list\|give <id> [lvl] [amount] [player]]`, `/sit`, `/vanish [player\|list]`, `/camera [speed <1-10>]`, `/ping [player\|all]`, `/coords [share [player\|kingdom\|all]]`, `/lastdeath`, `/crops`, `/totems [<player>\|set <player> <n>\|reset <player\|all>\|limit <n\|off>\|on\|off]`, `/giveballoon`, `/balloon [list\\|remove [#n\\|all [player]]]`, `/fishing [top\|records]`, chat `mb` / `/mball` (`/mb`) (both fighters = truce), no shulkers in shulkers (`NestGuard`), `/ghost` (re-send nearby blocks) (admin `start [min]\|stop [award]`), `/race [join\|leave\|list\|top]`, `/backpack`, `/creator`, admin `/offtp <player> [last\|bed\|death]`, admin `/pielimit [player]`, admin `/dimlock [nether\|end\|all] [on\|off]` (Nether / End portals locked), admin `/mimicplayer [random\|<player>] [count] [easy\|normal\|hard\|godlike]`, admin `/farlands [trader\|crawler\|ghast\|echoes\|bloodrain\|sigil\|watcher\|collapse]` (the Farlands, `Farlands.java`, `FarlandsNight.java`), `/holiday` (admin `create <name> [elytra\|boat\|horse\|any]\|mode\|edit\|cp add [r]\|cp undo\|setstart\|delete\|host <course> [lend]\|start\|stop`) |
| **FaultlineRaids** | `net.faultlinesmp.raids` | Zombie Raids (Zombie Omens, Captains, Rotbeard), Skeleton Raids, **Piglin Raids** (`Piglins.java`: War Horn, the Bulwark, the Great Hog), Elites + 28 mutants (`Elites.java`, `Mutants.java`) | `/zraid <start\|stop\|captain\|menu\|egg\|omen\|horn\|elite\|mutant>` |
| **FaultlineBosses** | `net.faultlinesmp.bosses` | Since 2.0.0: **Diamond Jacob** (harder, drops the Mirror), the **Dune Devourer / Frostmaw** (back since 2.0, `Dune` inner class), the Stone Golem and the Sandworm King, the **Kraken** (the normal one in Overworld deep oceans again since 2.0.2, the Abyssal Kraken in the Dark Ocean), admin boss form, and **the Dark Ocean's 7 bosses** (incl. the Abyssal Titan: `Wild.java` + `DeepBosses.java`, shared rig math in `RigMath.java`). The Demon Eye, Frostbeard, Don Lorenzo, Rocco Vendetta, Grimtusk, the 5 wild land bosses, the Night of Terrors and the Boss Rush were REMOVED in 2.0.0 (the notes below keep their history) | `/dune [summon [frost]\|kill\|egg [frost]\|talon\|idol]`, `/stonegolem`, `/kraken <summon\|kill\|phase\|bubble\|worm>`, `/jacob <summon\|kill\|phase\|item>`, `/bossmorph <jacob\|scourge\|...\|titan\|off\|release>`, `/scourge`, `/umbral`, `/coralia`, `/inkjaw`, `/grandmaw`, `/lament`, `/titan` |
| **FaultlineIndex** | `net.faultlinesmp.index` | The Faultline Index codex + **Achievements** (`Achievements.java`). **Museum** (`Museum.java`: discs, Hall of Firsts; trophies removed in 1.8.0), **Discord bridge** (`Discord.java`), `/serverstats` (`ServerStats.java`). Entries and achievements live in `src/main/resources/index.yml`, font glyphs in `glyphs.yml`, settings in `config.yml` | `/index [achievements\|give\|reset] [player]`, `/index stat <player> <name> [n]` (other plugins), `/index discover <player> <entry>`, `/museum [bosses\|items]`, `/serverstats`, admin `/discord [status\|test [msg]\|daily]` (public + logs webhooks, daily stats post), `/report <player> <reason>`, staff `/reports [n]`, `/suggest <idea>`, staff `/suggestions [n]`, `/guide [chapter]`, staff `/watch [<player>\|log\|xray\|client\|alts\|check\|alerts]` (x-ray / cheat / dupe / grief / alt logs, `Watch.java`), staff `/co` = `/ledger` (block + chest logs, lookups, rollbacks: our CoreProtect, `Ledger.java`) |
| **FaultlineKingdoms** | `net.faultlinesmp.kingdoms` | Kingdom 1/2/3 per player, assigned from DISCORD ROLES (players link once: the bot DMs a code), and GRACE PERIODS server-wide or per kingdom (protected kingdom can't be hurt, and can't hurt others unless `grace.protected-can-attack`); `pvp.friendly-fire`; kingdom in the tab list. Data in `data.yml` | `/kingdom [link <discord name>\|verify <code>\|unlink\|list <1\|2\|3>\|ff <on\|off\|clear>\|ally <1\|2\|3> <yes\|no\|clear>]` (`/k`), `/kc [msg]`, `/ac [msg]`, admin `/kingdoms treaty <a> <b> <on\|off\|vote>`, `/kingdoms tp <1\|2\|3\|outlaws\|all> [player]`, `/kingdoms spy`, admin `/kingdoms grace <all\|1\|2\|3> <on\|off> [30m\|2h\|1d\|1h30m]`, `/kingdoms ff <1\|2\|3> <on\|off\|vote>`, Discord `/stats <player>`, `/kingdoms set <player> <1\|2\|3\|none\|auto>`, `/kingdoms sync [player]`, `/kingdoms reload` |
| **FaultlineDeep** | `net.faultlinesmp.deep` | **The Dark Ocean**: a water-only world (`DeepGenerator.java`), **HALCYON** the dome city (`Halcyon.java` + `HalcyonCity`, `Citizens`, `SubFleet`, `Exhibits`; 3 domes + hallways since 1.18.0), its biomes **the Reaches** (`Reaches.java`), **the Sulphur Sea** acid region (`Sulphur.java`), **the Bubble** town over the build area (`Town.java`), **the Black Market + the Pit** (`Market.java`, `Elevator.java`), ruins (`Ruins.java`), its 66 creatures (`DeepMobs.java`), the pitch-black Abyss (`Ocean.dark`), the Mirror + the HOURLY WHIRLPOOL down to it (`Journey.java`, `Vortex.java`; Lucki/Swarm removed in 1.16.0), zone music, events and dying down there (`Ocean.java`), **the Trench** (`Trench.java`), **the Sunken Hold** (the outlaws' base: `Hold.java`, `HoldLife.java`), **the Sunken Hold** (outlaws' base: `Hold.java`, `HoldLife.java`), Den reputation (`DenRep.java`), the Submersible, the Migration, the Bloom | admin `/deep hold [tp\|castle\|statue\|pit\|overworld\|nether\|build]` (the Sunken Hold), admin `/halcyon [player]` (teleport to Halcyon's plaza), `/whirlpool [where\|here\|random\|at <x> <z> [world]\|stop\|next <min>] [depths\|regular]` (`/maelstrom`; players: a hint), Whirlpool Radar, `/dome [list\|combine\|yes\|no\|upgrades\|trust\|untrust\|home\|color]` (dome bases in any water, hallways, 20 upgrades), `/chart`, `/glimmer [top]` (the Glimmertide's shop), admin `/deep season [start\|stop\|auto\|shoal]`, `/deep [info\|set kingdom\|whirlpool ...\|tp [player]\|town [player]\|sulphur [player]\|spawn <mob>\|egg <mob> [n] [player]\|event <pressure\|undertow\|stop>\|acidrain\|den [info\|where\|tp\|raid\|stop\|reset\|rise]\|lucki\|trench [maw] [player]\|bloom\|migration\|sub [player]\|eclipse\|redtide\|frenzy\|volcano [where\|start [x z]\|here\|cool\|heal]\|region <frozen\|city\|glass\|bones>\|give <coral\|dome_small\|dome_large\|vault_key\|cache_key\|fossil\|chart\|glimmer>\|domes]`, players `/den [home]` |
| **FaultlineShips** | `net.faultlinesmp.ships` | Ships: Dinghy, Sloop, Brigantine, Galleon, Pirate Ship. Blueprint → lay out on water → place every block → sail. Health, part damage, sinking, Shipwright's Hammer repair minigame, cannons, banners, names. **Skeleton ships** and the **Pirate Invasion** (`Pirates.java`). Ships saved in `ships.yml` | `/ship [list\|info\|name\|crew\|anchor\|stop\|banner\|scrap]`, sneak + right-click a gun with a Cannonball = man it (W/S/A/D aim), admin `/ship <give\|repair\|wreck\|remove\|tp> [name\|#n]`, `/ship spawn <ship> [owner]`, `/ship give upgrade_<hull\|sails\|loaders\|ram>`, `/ship pirates <ship\|invasion\|horn\|spawn\|egg\|ghost [player]\|bell [n] [player]\|map [player]\|stop>` |
| **FaultlineEvents** | `net.faultlinesmp.events` | Sky events in the main world (2.0.0 rewrite, source here since then): **Blood Moon** (`BloodMoon.java` + the Crimson Champion), **Fog** (`Fog.java`), **Lantern Night** (`LanternNight.java`), **Windy** (`Windy.java`, `WindPush.java`) | `/fevent [list]` (`/events`), admin `/fevent start <blood-moon\|fog\|lantern-night\|windy>\|stop\|champion [player]\|realm <nether\|end> <day\|night\|event>` (2.1.0: day and night in the Nether and the End, `Realms.java`) |
| **BedrockSimpleVoicechat** | `net.faultlinesmp.bedrockvc` | STANDALONE jar (not in FAULTLINESMPJAR), needs Simple Voice Chat (`voicechat`). Simple Voice Chat for Bedrock (PC, phones, Xbox, PlayStation, Switch) and Java players without the mod, through a web page (the page = their mic + headset) | `/vc` (`/voice`, `/bvc`, `/talk`) = the voice MENU, `/vc [link\|settings\|volumes\|groups\|qr\|mute\|unmute\|deafen\|undeafen\|status\|forget]`, admin `/vc list\|kick <player>\|status <player>\|reload` |

Notes:
- `FaultlineItems.java` (~350 KB) and `FaultlineBosses.java` (~585 KB) are huge. Search them instead of reading them whole.
- **Diamond Jacob** is being built one phase at a time, gated by `jacob.max-phase` in the Bosses config.
  All 4 phases are live (`max-phase: 4`); lowering it makes him withdraw (no loot) at the end of that phase.
  Music is on: `music1.ogg` (5:15, phases 1-3) and `music2.ogg` (4:46, cutscene 3 + phase 4). His 5 counter charms live in
  `FaultlineItems/JacobGear.java` (Falconer's Quiver, Ender Anchor, Banner of Defiance, Ember Ward, Diamond Heart);
  Bosses reads which ones a player wears from the `faultlineitems:jacob_counters` tag.
- **Boss form** (`/bossmorph`): an admin plays a boss. `survival()` returns false for anyone in `MORPHED`, so no
  boss targets, hurts, or films them. Each boss's tick checks `pilot(this)`: between moves it follows the admin
  (`pilotIdle`/`pilotWalk`/`pilotFollow`), and its move picker takes `takeMove(this)` instead of choosing randomly;
  moves aim at `pilotTarget(...)`. The hotbar list per boss/phase is `morphMoves()`. A NEW BOSS must get the same hooks
  (and an entry in `morphMoves()`, `MORPH_KINDS`, and the spawn switch in `startMorph`).
- **Rocco Vendetta** (spec: `docs/bosses/ricardo.md`): `Vendetta.java` uses package-private helpers from FaultlineBosses
  (`spawnDisplay`, `renderRig`, `hurt`, `setupHitbox`, `proxy`, ...) and is ticked/cleaned up/hooked into boss form from there.
  His rig and Werner's are skins painted by `tools/vendetta_models.py`; both wear the cosmetic chains model (Rocco also the book).
  Music: `sounds/rocco/music.ogg` (3:10, `rocco.music.length-seconds: 190`), looped for the whole fight.
  Tuned for 7 players (health scales per fighter). His and Werner's animations are in `VendettaAnims.java`; render them to
  PNGs with `tools/anim/preview.sh <unpacked-pack> <out>` (runs the real Java pose code through `tools/anim/render_anims.py`).
- **The Lost Explorer** (REMOVED in Bosses 1.6.0, kept here as history; final boss, spec + build notes: `docs/bosses/lost_explorer.md`). `Explorer.java`: he stands on a
  12-tall pillar in his arena digging with a pickaxe, his tiger sitting below; SOLO (one fighter, others are put back on the path); walking in → cutscene 1 ("Who are you?", snap)
  → his BLACK TIGER (2000 hp, swords work, 4 hits to down you) → cutscene 2 ("Useless." "You shall die.", his pillar sinks,
  4 pillars rise) → him, 4 phases: can't be hurt, Roaring Knight moves (slash lines, dashes, cross cuts, sword rings,
  starbursts, sword rain, big red/white warnings), 4 hits to down you; after every 15 moves he charges: into a pillar → pickaxe it
  3 times → it falls on him. Downed = kneeling, frozen, keeps everything, never dies. All downed → 30 s speech about the
  kingdom Below the Bedrock (Diamond Jacob was its general; hints he's its lost king, never says it; skippable) → "Do you want
  to do it again..?" (chat buttons, `/lostexplorer skip|yes|no`: Yes restarts from the tiger) → No: "Get out of my sight",
  kicked home, hole sealed (`below.yml` `paid`: no second Fist). No boss form. Music: `sounds/explorer/music.ogg`
  (Black Knife, 2:02, `explorer.music.length-seconds: 122`). Drops 32 mythic bags, 3000 XP, 5 netherite blocks and the
  **Mirror..??** accessory (FaultlineItems `MirrorGear.java`, `/givelostmirror`: reflects one big hit, 45 s cooldown).
  His and the tiger's poses are in `ExplorerAnims.java` (preview with `tools/anim/preview.sh`; the tiger is 8 pieces, 12-number poses). `renderRig` has an overload
  with sword pitch/scale: custom blade-up weapon models use pitch +90, vanilla swords -90.
- **The Kraken at Sea** (the `Kraken` class with `atSea`/`vessel`; Bosses ↔ Ships through `ShipLink` → `ShipsApi` by
  reflection, so neither needs the other): drop a Bait Worm while on a FaultlineShips ship or in a vanilla boat (3 s), or
  1% every 2 min for anyone sailing (`kraken.sea.*`), or `/kraken sea`. Needs 8+ blocks of water beside the vessel. Same
  model, phases, music and loot; 1,600 hp; his head sits out of the water (`keepAtSurface`) and he keeps station beside the
  ship as it sails. 7 moves (pool 1,2,3,5,6,7 + 10 in phase 3): Tentacle Slam, Crushing Grip (drags you off the deck),
  Ink Cloud, Hull Bite (lunges to reach the hull), Barnacle Barrage, Tidal Surge (reaches the deck), Eight-Arm Barrage.
  Hits near the hull call `seaHit` = a fraction of the ship's max hp (`sea.ship-damage.*`, breaks the parts there; a boat
  just breaks). Ship wrecked / boat gone = `lostAtSea()`: he leaves, no hoard. No air bubbles, eels, out-of-water smash,
  Whirlpool, Spawn of the Deep or depths moves at sea; the pink bubble bobs on the surface. Hitbox tag
  `faultline_kraken_sea` (Index: The Kraken at Sea). Tested with both plugins loaded (`SeaKrakenTest`).
- **Diamond Jacob fixes**: his phase 3 riders (`army`, vindicators on horses) ride back to his side when no fighter is
  within 18 blocks of them (`armyFollow`, every second; one left over 64 blocks behind is teleported back). `rehide()`
  (every 2 s) re-applies invisibility to his hitbox slimes and hides them from Bedrock players (they hit his stand-ins).
  Spear Wall: warning lines and spears follow the ground (`floorY`), each flat spear faces across its line with a little
  tilt, and they burst up out of the ground. Tested in the bosses harness (`JacobTest`).
  `Below.java`: Swarm turns up underground (2%/min, y -1..-50), wants a Jacob kill (recorded in `below.yml`, or Jacob
  unlocked in the Index) and the Vendetta Fist, digs a staircase to the bedrock, breaks through with a black pickaxe; the
  hole leads to the void world `faultline_void` (white path in the dark, his statue at the end). Everything Swarm digs is
  put back after 10 minutes, on shutdown, and after a crash. Creative players skip his checks. Tested with MockBukkit.
- **Piglin Raids** (`FaultlineRaids/Piglins.java`, config `piglin-raid:`): Piglin Brutes killed by a player drop a
  **Piglin War Horn** 5% (always III-V). Blowing it gives a Piglin Omen (same omen system as Zombie/Skeleton Omens:
  near a village in the Overworld → 30 s → raid). III = 6 waves, IV = 8, V = 10, 15 piglins a wave: Grunts, Crossbowmen,
  Brutes, Hoglin Riders, Piglin Mages (fireballs, flame burst), Piglin Summoners (portals → Grunts), Balloonists (a piglin
  in a hot air balloon of block displays, dropping fire bombs), Sappers (TNT, 1 s fuse), Shieldbearers (75% less from the
  front), Lobbers (magma → burning ground), Runts (packs of 3), Banner Bearers (Strength + Speed aura), Medics (heal allies).
  Specials are shuffled and cut to fit the 15 each wave. **The Bulwark** (mini boss, wave 5: Shield Bash, Ground
  Slam, Unbreakable = 80% less damage from the front) and **The Great Hog** (boss after the last wave, every level:
  Charge → stunned on a wall, Earthshaker ring, Rally, Fire Breath, enraged below 50%). Every piglin/hoglin is
  `setImmuneToZombification(true)`. Raid piglins (tag `faultline_piglin_unit`) drop no gear: killed by a player, 80% for 3-5 gold nuggets (`nugget-chance/min/max`); the Bulwark and the Great Hog drop their own gold. `/zraid start <lvl> piglin`, `/zraid horn <3-5>`, eggs in `/zraid menu` and `/itemsmenu`.
  Art: `python3 tools/piglin_assets.py <pack> --preview tools/previews` (horn texture + Index icons).
  Tested with MockBukkit (a full level V raid, horn drop rate, and every ability).
- Items: the **Ankh Shield** (held, imbued into a shield) makes you immune to every debuff but NOT knockback
  (`ankh-shield.debuff-immunity: true`, `no-knockback: false`; `old-effects: true` brings back all the old powers).
  Hidden effects (no icon, no particles: cutscene Blindness, the Below's Darkness) still get through. Old imbued shields'
  lore is fixed when held. Tested in `AnkhTest`. The **Harpy Ring** is +5% speed, Elytra durability drains 30% slower (Items 1.2.32; was 7.5% / 50%).
- **Items 1.2.12 (balance)**: the **Abyssal Diving Suit** does nothing in combat (`DivingGear.has()` skips SUIT while
  `inCombat`: 10 s after hitting / being hit by a player or an `Enemy` mob, projectiles count as their shooter;
  `diving.suit.combat-seconds`, `combat-includes-monsters`). **Cleft Horn** 5% -> 1.5% armor penetration, then 0.5% in 1.2.33
  (`NewAccessoryItems.cleftPenetration`: an old config's 0.05 or 0.015 reads as 0.005; lore built from it). **Accessories don't
  stack**: max stack 1 (was 16), and the /accessories menu refuses a second copy of one already worn
  (`AccessoryManager.same`: shared PDC tag other than the generic accessory key); a duplicate saved from before goes back
  to the inventory when the menu closes. `AccessoryStacks` splits old stacks (join, opening any container, pickup) and
  refreshes the Cleft Horn / Suit lore. Tested (`NerfTest`).
- **Deep bug pass (Items 1.2.13, Bosses 1.5.1, Index 1.6.7, LimboBlackMarket 1.0.1)**: `AccessoryStacks` only splits
  stacks in REAL storage (`realStorage`: block containers, double chests, chest/hopper minecarts, chest boats, the ender
  chest): splitting a plugin menu that showed stacked accessories handed the copies to the player (a dupe). The
  **Crafter** block never fires PrepareItemCraftEvent: `CraftGuardListener.onCrafter` applies the same custom-item rules.
  Meteor: a far spot generates its whole 3x3 of chunks in the background, and a generated-land spot needs its 3x3
  generated (the crater/guards used to generate neighbours on the main thread at impact). Sandworm Devour: logging out
  while swallowed puts you on the ground first (`Wild.onQuit`). Black Market: placed-block marks move with pistons
  (place debris, push, mine farmed the "mine Ancient Debris" quests); `StatsManager.save` is synchronized and written
  through `stats.yml.tmp` + atomic move (the async autosave and the shutdown save could interleave). Discord: one webhook
  send at a time. Tested: `NerfTest`, `WildTest`, `EventsTest`, `MarketTest` (scratch harness `mtest`).
- **Mace rules (Items 1.2.14, `MaceRules.java`, config `mace:`)**: maces can't be crafted (the `minecraft:mace` recipe is
  removed at startup, the crafting table result is cleared, the Crafter is cancelled), and a mace only lives in a player's
  own inventory: every non-workstation top inventory refuses it (place, shift-click, number keys, F swap, drag: chests,
  ender chests, shulkers, hoppers, droppers/dispensers, crafters, animal/minecart/boat chests, ship holds...); bundles refuse
  it anywhere (`*_INTO_BUNDLE` actions); hoppers/hopper minecarts can't pick one up or move one (`InventoryPickupItemEvent`,
  `InventoryMoveItemEvent`); mobs can't pick one up; item frames, allays, armor stands, decorated pots, shelves refuse it.
  Workstations (anvil, grindstone, enchanting, smithing...) still work. Maces already in bundles are taken out on join.
  Creative/spectator and `faultline.mace.bypass` (default false, so ops in survival are tested too) skip it. In vanilla the
  only source of a mace is crafting; none of our plugins give a real MACE (the Shipwright's Hammer is a STICK with the mace
  model; the boss-form hotbar icon is admin-only). Tested (`MaceTest`).
- **Maces removed (Items 1.2.15 / Bosses 1.5.2)**: `mace.mode: remove` (default; `restrict` = the 1.2.14 rules above,
  `off`). `MaceRules` deletes every MACE: online players every 2 s + on join/open/held (inventory, armor, offhand, cursor,
  2x2 grid / open workstation / open real storage, ender chest), deep inside bundles and shulker-box items (`strip`,
  `stripInside`), block containers on chunk load (`BlockInventoryHolder`), entities on load (items, frames, equipment,
  entity inventories: allays, villagers, horses, chest minecarts/boats), all loaded worlds once at startup, new item
  spawns, mob/block drops, loot generation, fishing, dispensers, pickups. A swing/use between sweeps is cancelled and the
  mace taken. Creative players lose them too; only `faultline.mace.bypass` keeps one. Every removal is logged ("[Maces]
  removed N"). The /itemsmenu Shipwright's Hammer icon is a STICK with the minecraft:mace model, and the boss-form
  Hammer Slam icon is HEAVY_CORE (a real MACE icon would be swept). Tested (`MaceTest`).
- **Items 1.2.16**: the Mythic Goodie Bag's Elytra is 0.001% (`mythic-goodie-bag.elytra-chance` 0.00001, rolled first;
  an old config's 0.001 reads as the new value); Ender Pearls take the 0.1% back (15%).
- **Bosses 1.5.3 (snow spawns)**: FROSTBEARD spawns in any snowy biome at `mortimer.spawn-chance` 0.0001 (0.01%) per
  player every 30 s (old 0.005 reads as that), no torch needed: `snowSpotAway` = open snowy ground 20-40 blocks away
  (`spawn-distance-min/max`; `require-torch: true` = the old way). `inTheSnow` also matches snowy/frozen/ice/grove/jagged
  biome names. The FROST WYRM's natural spawn is 0.00001 (0.001%) a minute (old 0.015 reads as that) in any snowy biome
  (`Wild.snowy`: PEAKS or temperature < 0.15, not frozen oceans), flying in ~20 blocks away. Tested (`FrostSpawnTest`;
  the bosses harness disables Frostbeard's random spawn unless `-Dfrost.spawns=true`).
- **The 1.2.17 batch (Items 1.2.17, Raids 1.1.0, Ships 1.6.0, Index 1.6.9)**:
  **Spawn protection** (`Items/SpawnProtection.java`, `spawn-protection:`): 30 s after respawning players can't hurt you
  (melee, projectiles, lingering/splash potions, TNT, pets: `playerBehind`); hitting a player ends it (`ends-on-any-attack`
  for any mob), `block-mobs` (off) also stops monsters. **Vampires nerfed**: claws 9 -> 5, 40 -> 30 hp, bleed 0.5/s for 3 s,
  Blood Moon 1 per player every 45 s, max 12 (`VampireManager.NERF` reads old config defaults as the new values).
  **Blood Moon raids** (`FaultlineRaids.bloodMoon()` = FaultlineEvents' `faultlineevents:active_event` BLOOD_MOON on the
  main world; `blood-moon:`): +25% mobs a wave, +30% health + Strength I (`bloodBuff`, tag `faultline_blood_moon`), +1 Mythic
  Bag per defender on a win. **Boss enchant books** (`Items/Enchants.java`, `enchants:`, `/fenchant [list|give <id> [lvl]
  [amount] [player]]`): ENCHANTED_BOOK + PDC `faultlineitems:fenchant_book` ("id=level"); item left + book right in an anvil
  (`combine`: two equal books = next level); on the item PDC `faultlineitems:fenchants` ("lifesteal=2;venom=1") + a "✦ Name
  II" lore line each. Lifesteal, Frostbite, Venom, Thunderstrike (melee: swords/axes/tridents, procs need a charged hit),
  Vitality (chestplate: a player MAX_HEALTH modifier `faultlineitems:vitality`, refreshed every second, removed on quit /
  disable), Featherstep (boots). Drops: the Index Museum's `bossDefeated` dispatches `fenchant bossdrop <player> <entry id>`
  once per defeat, Items rolls `enchants.boss-drops.<entry>` (["id:level:chance"]; code defaults `DEFAULT_DROPS`). In
  /itemsmenu. **Elytra races** (`Items/Race.java`, `race:`, courses + best times + chestplates to give back in `races.yml`):
  admins `/race create <name>` (start = where they stand), `/race cp add [radius]` per ring (the last = finish), `/race host
  <course> [lend]` (clickable [JOIN]), `/race start` (5 s countdown held at the line), `/race stop`; players `/race join|leave|
  list|top`. Rings are per-racer dust; a ring counts when the path between ticks passes within its radius (`segDist`), in
  order. Lent elytra/rockets carry PDC `faultlineitems:race_lent`, can't be dropped/stored, are taken back on finish/out/quit
  and on join (crash). Rewards `race.rewards.first/second/third/finish` (console commands), Index stat `elytra_races`.
  **Ship upgrades** (`FaultlineShips.UPGRADES`, `upgrades:`; PAPER with vanilla item models, glint, PDC
  `faultlineships:upgrade_<id>`; crafted): Hull Plating (3x +15% hp), Swift Sails (3x +10% speed: `Ship.maxSpeed()`), Quick
  Loaders (2x -20% reload), Iron Ram (ramming: half to you, +50% to them). Right-click your own finished ship to fit
  (`fitUpgrade`, owner/admin only); saved under `ships.<id>.upgrades`; scrapping gives them back. `/ship give upgrade_<id>`.
  **Land cannons** (`Ships/LandCannons.java`, `land-cannon:`, `cannons.yml`): a Ship Cannon right-clicked on any block that
  isn't a ship's cannon spot sets a cannon in front of that face: a BARRIER in the cell (solid, clickable) + a non-persistent
  ItemDisplay (`cannonModel`, tags `faultline_land_cannon` + `faultline_no_bedrock_fx`) spawned with its chunk. Holding a
  Cannonball within `reach` (3.5) turns the nearest cannon you may use (owner + /ship crew, `owner-only`) to your view
  (pitch clamped -45..20; pitch is the display's transformation, yaw the entity's) and draws the arc for you; right-click
  fires through `launchTagged("land:<id>", ...)` (same impact as ship cannonballs), 4 s reload. Sneak + punch (owner/admin)
  picks it up; it drops when nothing solid holds it any more (break/explosion); pistons can't move it or its support.
  Bedrock sees a fake dispenser facing the barrel (`bedrockUpkeep`). The BlockPlaceEvent it fires for claim plugins is
  ignored by `onPlace` (`placing`). **Discord, two webhooks** (`Index/Discord.java`): `discord.webhook-url` = PUBLIC (chat,
  joins/leaves, deaths + PvP, `forward` broadcasts), `discord.logs-webhook-url` = STAFF LOGS (everything public with
  `logs.mirror-public`, plus TNT / TNT minecart / end crystal / respawn anchor placers and TNT lighters (`logs.blocks`), PvP
  kills with coordinates, whispers (`logs.whisper-commands`), commands by ops / `faultlineindex.logged` (or everyone with
  `logs.all-commands`), console commands; never `logs.ignore-commands` (login passwords)). Every log line ends with
  `<t:unix:f>` (Discord shows it in each reader's time zone) and the UTC date/time. Each channel batches lines into one
  message every 2.1 s (under the 30/min webhook limit), honours 429 Retry-After, escapes markdown, never pings
  (`allowed_mentions` empty), posts "server online/stopping". `/discord status`, `/discord test [msg]` (both channels).
  THE WEBHOOK URLS ARE SECRETS: only in the server's `plugins/FaultlineIndex/config.yml`, never in this public repo.
  Tested: `BatchTest` (items: protection, books, races, vampire nerf), `BloodTest` (raids), `CannonUpgradeTest` (ships),
  `DiscordTest` (index, a local HTTP server as the webhook).
- **The 1.2.18 batch (Items 1.2.18, Ships 1.6.1, Index 1.6.10)**:
  **Race modes** (`Race.Course.mode`, saved): `elytra` (default), `boat` (everyone gets a `race.boat-type` boat), `horse`
  (everyone gets the same tamed, saddled, invulnerable horse: `race.horse-speed`/`horse-jump`), `any` (bring anything,
  your own ship included: rings check the player's position). `/race create <name> [mode]`, `/race mode <mode>`. Lent
  mounts: tag `faultline_race_mount`, non-persistent, can't be left mid-race (`onDismount`, `releasing` for our own eject),
  broken or opened; removed on finish/out/stop. Index stat `<mode>_races` (`open_races` for any). **Vein Miner** book
  (`Enchants`, Kind PICKAXE): sneak + mine an ore = the connected vein of that ore family (deepslate counts), up to
  `enchants.veinminer.max-blocks` 32, each through `Player#breakBlock` the next tick (events, drops, durability), guard
  set `veining`; drops from the Stone Golem (30%) and the Lost Explorer (50%). **/sit** (`Items/Sit.java`, `sit:`):
  empty-hand right-click on a bottom stair/slab or `/sit`; seat = marker armor stand tag `faultline_seat`; never near a
  `faultline_ship` entity. **/vanish** (`Items/Vanish.java`, `vanish:`, `vanished.yml`): `faultline.vanish`, seen by
  `faultline.vanish.see`; hidePlayer, fake leave/join lines, real join/quit messages hidden, no mob targeting / pickup,
  metadata `vanished` (the Index's Discord skips their joins/leaves: `Discord.vanished`). **Fishing** (`Items/Fishing.java`,
  `fishing:`, `fishing.yml`): every caught fish gets a weight (`SPECIES` ranges, `weigh`); an all-time species record is
  announced and becomes a Trophy Fish (PDC `faultlineitems:fish_weight`); tournaments (`/fishing start [min]|stop [award]`,
  or `auto-every-hours`): best single fish in points = kg / species max x 100, boss bar, `fishing.rewards.*`, Index stat
  `fishing_wins`. **/report** (`Index/Reports.java`, `reports:`, `reports.yml`): to the Discord logs channel as its own
  message (`Discord.report`, pings `discord.logs.report-role`, the only mention allowed), online staff
  (`faultlineindex.reports`), `/reports [n]`. **Ship paint jobs** (`FaultlineShips.paint`): a dye on your ship = all
  `Need.WOOL` sails that colour (1 dye per `paint.sails-per-dye` 32), sneak + planks = every planks/log/fence/stairs/
  trapdoor cell in that wood, state kept (`swap`), anchored real blocks updated; the Pirate Ship's Jolly Roger can't be
  dyed; Bedrock's stand-in model keeps the default woods. **Treasure maps** (`Ships/TreasureMaps.java`,
  `pirates.treasure:`): plunder 35% or `/ship pirates map [player]`; PAPER with the vanilla map model, PDC
  `faultlineships:treasure_map` "world;x;z;id" 250-700 blocks away; held = distance + compass in the action bar, red X
  within 12 (surface height saved into the map within 48, `treasure_y`); breaking a block at the X (top+1 .. top-5,
  ocean floor height) = a chest of `treasure.loot` + `treasure.commands`, map used up, Index stat `treasure_maps`.
  Tested: `Batch2Test` (items), `PaintTreasureTest` (ships), `ReportTest` (index).
- **Bug pass (Items 1.2.19, Ships 1.6.2, Index 1.6.11, Raids 1.1.1, Bosses 1.5.4)**: Boss Rush stages no longer roll
  discs or enchant books (the rush tags its team `faultline_boss_rush` = `BossRush.TAG`, removed at the end and on join;
  `Museum.bossDefeated` skips the rolls for tagged players). Blood Moon raid extras copy only ordinary kinds (never a
  second Bulwark / Great Hog / Bone Commander / boss). Ship paint + scrap was a wood/wool converter: painted cells keep
  what was really built in `Ship.origin` (saved as `ships.<id>.origin`), and scrapping refunds that. A land cannon whose
  barrier vanished (WorldEdit...) drops as an item (checked every 3 s). Races: "any" mode never teleports or holds a
  rider's own vehicle (a ship seat would have been pulled off its ship; `Racer.free`); lent mounts are held at the line
  with `TeleportFlag.EntityState.RETAIN_PASSENGERS`; lent rockets/elytra can't go into bundles (`onBundle`). Discord:
  RCON commands are logged too (not command blocks), the online count leaves vanished staff out (`Discord.visible`).
- **Lag pass (Items 1.2.20, Raids 1.1.2, Bosses 1.5.5)**: `MaceRules` only opens bundles and shulker boxes (`holds()`;
  every enchanted/named item used to be unpacked with getItemMeta every 2 s per player) and sweeps each chunk ONCE (chunk
  PDC `faultlineitems:mace_swept` / `mace_swept_entities`; new chunks skipped): it used to rescan every container (and
  every shulker in them) on every chunk load, a spike whenever someone came home to a storage room. Raids' Bone Commander
  ticks (every 1 s / 15 s) use a cached UUID set refreshed by a full scan every 10 s (`commanders()`, `noteCommander`);
  Rocco's friendly Enforcers likewise (`famAllies`, full scan every 15 s); `Wild.sweep` scans every entity every 5 s only
  while a wild boss is out or for 2 min after, else once a minute. RULE: never scan `World#getEntities()` /
  `getLivingEntities()` / `getEntitiesByClass` on a short timer; keep a set of what you spawned.
- **FaultlineKingdoms 1.0.0** (`FaultlineKingdoms.java` = data, grace, PvP rules, commands; `DiscordLink.java` = the bot).
  Discord is pure REST from a bot token (`discord.bot-token`, `guild-id`, `roles.1/2/3`; the bot needs the Server Members
  Intent): `/kingdom link <name>` searches the guild (`/members/search`, exact username / display name / nick, or the only
  hit), DMs a 6-digit code (`/users/@me/channels` + `/channels/{id}/messages`), `/kingdom verify <code>` links (one Discord
  account per player). Roles are read with `GET /guilds/{g}/members/{id}` (404 = left the server) on join, every
  `sync-minutes` (one call per 250 ms) and `/kingdoms sync`: lowest-numbered kingdom role wins; none =
  kingdom 0 (`remove-when-role-gone`). `/kingdoms set` pins a player (`manual`, sync skips them; `auto` un-pins). Grace map
  `all`/`1`/`2`/`3` -> until ms (-1 = until off), checked in `blocked()` for melee, projectiles, TNT, pets
  (`playerBehind`), splash and lingering potions; timed ones end in `tick()` with a broadcast. Other plugins:
  `FaultlineKingdoms.kingdomOf(uuid)`, `protectedNow(player)`. THE BOT TOKEN IS A SECRET (server config only).
  `discord.api-base` (hidden) points the tests at a fake Discord. Tested (`KingdomTest`, scratch harness `ktest`).
- Changing a plugin's default `config.yml` does NOT update the copy already on the server. Tell the owner
  which values to change in `plugins/<Plugin>/config.yml` on the VPS.
- **Ships** (`FaultlineShips`; `ShipType.java` = the 5 layouts, `Ship.java` = one ship, `FaultlineShips.java` = items,
  events, the hammer minigame, cannons, saving). A ship is one display per block riding an invisible root ItemDisplay
  (moving = one teleport; since 1.21.10 teleports keep passengers). Each display's transformation is fixed (the cell in the
  ship's frame, `Q0` = local→display axes) and turning sets every display's own yaw (`sendRotation`), so the ship turns as
  one rigid piece (re-sending transforms made blocks wobble). Local coords: +x bow, +z starboard, y 0 = top water block.
  v2 layouts (1.2.0): Sloop 111 blocks / 150 hp / 3 seats / 2 cannons, Brigantine 296 / 350 / 5 / 4 + crow's nest + 27-slot
  hold, Galleon 666 / 700 / 9 / 8 + crow's nest + stern windows + 54-slot hold. Ladders down both sides (real ladder blocks
  while anchored); bottoms are narrower than the deck (`hull(..., inset)`) and ladders are never checked against the bank,
  so the Galleon fits a 7-wide river. Saves store blocks by position (`format: 2`); format-1 saves are mapped through
  `layouts_v1.json`, and finished ships get the parts an update adds for free. S brakes (press again to reverse), `/ship stop`,
  Jump/`/ship anchor` at speed brakes first. `/ship name`, `/ship banner` (right-click with any banner flies it from the
  tallest mast; Bedrock: an armor stand wearing it). Admin `/ship <wreck|repair|remove|tp|info> <name|#n>` (#n from
  `/ship list all`). **Cannons**: Ship Cannon item (paper, model `faultline:ship_cannon`) fills the cannon cells; Cannonball
  (paper, `faultline:cannonball`; iron + gunpowder = 4) right-clicked on board fires the nearest loaded cannon on the side
  you look at (35 degree arc, 3 s reload, a Snowball carrying the ship id): no block damage, 45 to a ship it lands on
  (`cannon.*` in config). Models from `tools/ship_assets.py` (Java pack + Bedrock). The repair minigame judges a click by where
  the marker was when the player saw it (ping + 1 tick, `seen()`); marker slower, green wider.
  Blueprints (base item GLOBE_BANNER_PATTERN): Sloop = paper around a boat, Brigantine = gold + paper around a Sloop Blueprint,
  Galleon = diamonds + paper around a Brigantine Blueprint. Building: right-click water → glowing outline → right-click
  the glowing blocks with the right kind (any wood; sneak = 16 at once). Each built cell gets a barrier while
  building/anchored, so the deck is walkable; sailing removes them (everyone aboard sits on seats). Helm: W/S/A/D, Sprint,
  Jump = anchor (snaps to the grid). Steering reads `Player#getCurrentInput()`. Water only: the bottom row must be in
  water, everything above in air (checked each tick). Damage: melee (axe 8...), arrows/tridents, explosions, ramming the shore;
  owner + `/ship crew` can't hurt it. 0 hp = wrecked (torn sails, can't sail until full). Shipwright's Hammer (base item
  STICK with the vanilla mace model; can't be crafted with): timing bar in the action bar, 1 Planks per good hit.
  Seats are invisible marker armor stands (Bedrock can ride those; it has no display entities).
  **Bedrock** (Geyser can't draw block displays): a finished ship also gets a stand-in armor stand, hidden from Java players
  and shown to Bedrock ones (`bedrock(p)` = Floodgate UUID, top half 0), wearing paper with item model
  `faultline:ship/<type>[_wreck]`. Geyser maps that to a Bedrock attachable drawing the whole ship (default woods). While
  a ship is being built, Bedrock players get fake block changes (the real block in each built cell, over the barrier) and
  particles on the empty cells. `/ship anchor` drops/raises without the Jump key. Bedrock files:
  `bedrock/FaultlineShips.mcpack` → `plugins/Geyser-Spigot/packs/`, `bedrock/faultline_ships_mappings.json` →
  `plugins/Geyser-Spigot/custom_mappings/`. Made by `python3 tools/ship_assets.py <pack> --preview tools/previews --bedrock bedrock`
  from `tools/ships/layouts.json` (rerun `tools/ship_layouts.sh` after changing ShipType.java). Chests show as barrels
  (a block display can't draw a chest). Barriers go in only where nobody stands (players get lifted onto the deck); after a crash,
  barriers the save didn't know about are reconciled on the ship's first spawn. Nothing can be built on/over an anchored ship.
  Index icons from `python3 tools/ship_assets.py <pack> --preview tools/previews`. Tested with MockBukkit (build, sail, shore,
  anchor, damage, wreck, repair, save/load, scrap, events, Bedrock stand-in, the fixes, and v2: braking, names, wreck by name,
  banners, cannons, rivers, old-save migration). MockBukkit quirks the test copy patches:
  teleporting an entity with passengers, `Block.getLocation()` returning the block's own Location, rayTraceBlocks.
  **v3 (1.3.0)**: Galleon deck raised to y3 with a walkable hold below (hatch + ladder; `layout: 3` in saves, older Galleons
  are shifted on load). **Dinghy** (26 blocks, 60 hp, 2 seats, no cannons, sneak + right-click = 9-slot fish hold; 2 paper + any
  boat) and **Pirate Ship** (882 blocks, 900 hp, 9 seats, 10 cannons, Jolly Roger sails of SAIL_BLACK/SAIL_WHITE wool, hold
  below a HATCH; black dye + paper + Galleon Blueprint + wither skeleton skull). Shaped cells (stairs, fences, trapdoors,
  panes, ladders, lanterns) are REAL blocks while anchored (`need().shaped()`, `Ship.shipBlock`), so you jump on stairs and
  can't walk through fences. **Parts**: a hit breaks the cells nearest the impact (`damage(amount, by, at)` → `breakNear`,
  `parts.*` config): broken cells vanish; crashing (`ram()`) breaks the bow/side that hit and hurts a ship you rammed. The
  hammer only works within `parts.reach` of a hole (it tells you where), incl. below deck. 0 hp = slowly SINKS (`sink`,
  `pitch`, `sink-speed`), can't be boarded; repaired, it refloats.
  **Pirates** (`Pirates.java`, config `pirates:`): every `check-seconds` a player sailing an ocean biome rolls 1% invasion,
  else 5% skeleton ship (`spawnNear`). A skeleton ship is an AI `Ship` (`ship.ai` = `Brain`, `AiInput` replaces the player's
  keys, owner `OWNER`), dark oak + black sails (`dark(Need)`), half health, never saved. `think()`: patrol; approach;
  broadside (cannons with lead/spread, 2 degrees when a Navigator made you glow); ram a ship under 35% / stopped / cannonless;
  open the range when too close; after `shots-before-boarding` (or your hull < 60%) close in, and alongside (`gap()` < 4,
  real hull gap) drop anchor: the crew stands up to fight, the hold (sneak/chest) is plunder for anyone (`plunder` commands
  once per player). Swimmers: it sails away faster. Your ship sinking: 3 crew go over the side after you (`abandon`).
  Wrecked: spills loot, sinks, gone. Mobs (`Kind`, tag `faultline_pirate_<kind>`): Deckhand, Musketeer, Gunner (lit
  cannonballs), Boarder (leaps), Powder Monkey (explodes), Drowned Corsair, Bosun (chain pull) + Ghost Gull, Bone Shark,
  Navigator, Cursed Wraith. **Invasion** (also the Cursed Pirate Horn, GOAT_HORN + PDC `pirate_horn`, only in skeleton ship
  holds 15%/5%): flagship "The Black Gallows" behind 15 escorts; once they're sunk (or it's wrecked) the bosses come one at a
  time on its deck: the Captain's Son (320), the Skeleton Commander (480, Jolly Roger banner), the Skeleton Captain (900, ghost
  crew below 50%); win = `invasion.rewards` per fighter. Music `faultline:pirates.music` (`sounds/pirates/music.ogg`,
  4:51, `invasion.music-seconds: 291`). Eggs: `/ship pirates egg <kind> [amount] [player]` (in /itemsmenu). Bedrock: AI
  ships use `faultline:ship/<type>_dark[_wreck]`. Tested with MockBukkit (`ShipV3Test`, `PirateTest`: spawn, crew, cannons,
  ramming, boarding, plunder, sinking, swimmers, random roll, horn → 16-ship invasion → 3 bosses → victory, all 14 mobs,
  powder monkey). MockBukkit has no projectile flight or pathfinding: cannon hits and swimming aren't really simulated.
  Invasion details (1.3.1): the bosses only come once the flagship is boarded (it anchors alongside: `boarded()` →
  `nextBoss`), or through the water if it's sunk; a boarded flagship stays at anchor until the invasion ends; a boss that
  vanishes (unloaded) is respawned (`bossDueAt`); music starts per fighter the moment they join (`inv.music`). After a win
  the flagship is `beaten`: it stays (its hold is plunder) and is discarded a minute after everyone leaves.
  **Built ships (admin)**: `/ship give built_<type> [amount] [player]` (GLOBE_BANNER_PATTERN, PDC `built_ship` = type name;
  in /itemsmenu) or `/ship spawn <type> [owner]` puts a FINISHED ship (default oak / white wool, `Need.ghost`) on the water
  you look at (`layOut(..., prebuilt, owner)` → `Ship.completeAll()`). `prebuilt` is saved; scrapping one gives the built
  item back, never its blocks. `/ship list all` #numbers (`numbered()`) skip skeleton ships, so they don't shift. Tested in
  `BuiltTest`.
  **Getting off an unanchored ship (1.3.2)**: it has no barriers, so stepping off dropped you through the deck. `onDismount`
  now cancels the sneak while it isn't anchored: the captain (or anyone, when nobody's steering) waits in the seat while it
  brakes and drops anchor (`gettingOff`, `anchorForLeave` → `anchorToLeave()`), then `letOff()` puts them on the solid deck;
  if it can't anchor there (land, 3 tries) they go over the side (`overboard()`: water beside the hull). A passenger while
  someone else sails is kept seated; a second separate sneak within 2 s (`overboardAsk`, holding sneak doesn't count)
  puts them overboard. Tested in `LeaveTest`.
  **1.3.3**: Performance: a ship is one display PER BLOCK, so an invasion (16 ships, ~3500 blocks) spawned in one tick froze
  clients. `spawn()` now only makes the root/seats; `spawnMore(n)` adds blocks, and `FaultlineShips.tick` shares
  `spawn-blocks-per-tick` (120) between ships still filling (nearest first; `spawningBlocks()`). Rotation packets (one per
  block) are throttled: every 3 ticks for skeleton ships, every 15 when no player is within 64 (`viewerNear`).
  Invasion bosses: once the escorts are sunk the flagship heaves to and anchors where it is (`heaveTries`); all three bosses
  stand on its deck (`DECK_SPOTS`: Son bow, Commander amidships, Captain poop deck); the ones whose turn hasn't come are
  `waiting` (no AI, invulnerable, "(waiting)"); players climb its real ladders (both sides, from the water). Flagship sunk
  first: waiting bosses are removed and come through the water instead. The WRAITH kind is now the "Ghost Pirate":
  invisible + glowing outline, slow falling, soul particles, vex sounds (the Captain's ghost crew and some ship crews).
  **1.3.4**: skeleton ships sail on while out past the draw range (`Ship.tick`/`think` run when `unseenLoaded()`), so
  they keep chasing you instead of freezing; a lone ship sees you from `pirates.sight` 200 (was 110), invasion ships hunt
  fighters from `pirates.invasion.sight` 400 (none of the fleet drifts off).
  **1.4.0 walkable deck** (`walkable-deck: true`): player ships keep a solid deck UNDER SAIL. `updateDeck()` lays barriers on
  every built cell above the water at the ship's current pose (deck-level cells cover every block they overlap, so no gaps
  at an angle), never inside anyone, only into air, and takes the old ones out; `carry()` moves everyone standing on it by
  the spot under them (VELOCITY, plus their own walking momentum: a teleport every tick would freeze their movement until
  confirmed). Standing up from a seat under sail = on the deck; raising the anchor no longer forces anyone into a seat.
  Fell off? Hold Jump against the hull for 0.5 s (`climbers()`) or right-click the hull from the water (`climbAboard`).
  The barriers are recorded in each chunk's PDC (`deckMark`); `cleanDeck` removes any no ship owns when a chunk loads
  (crash safety). The ship's own deck blocks don't count as obstacles in `clear()`. No swell bob under walkers.
  Skeleton ships keep seats. Tested in `DeckTest`.
- **Meteor strikes** (REMOVED in Items 1.2.68, kept as history; `FaultlineItems/Meteor.java`, config `meteor:`): every `every-minutes` (240 = 4 h, real time; 1.2.11) a meteor falls in the
  Overworld `min/max-distance` (1000) from a random survival player (a server config still saying 60 / 250-600 is read as
  240 / 1000: `everyMs()`, `distances()`). The next strike's time is saved in `plugins/FaultlineItems/meteor.yml` (restarts
  used to reset the timer); no spot / nobody in survival = try again in `retry-minutes` (10), not a whole interval. Land
  that far out is often ungenerated: `findFar` generates it in the background (`getChunkAtAsync(.., true)`, 8 tries,
  `generate-land: true`) and runs the same checks. Announced a minute ahead (chat, title, boss bar with
  X/Z). Only generated chunks, only natural ground (`NATURAL` set; never touches `LEGACY_` materials). `base()` (1.1.3) keeps
  random ones off builds and bases within `build-check-radius` (48): any player-made surface block (stripped logs / bark count;
  upright logs, leaves and an old meteor's crater don't), a block entity near the surface (chest, bed, furnace...; not bee
  nests, spawners or deep dungeon chests), a chunk with `base-hours` (3) of inhabited time, or an online player's respawn point.
  Inside a village (`getStructures`, box + 8) its houses/chests don't count. Admins aim one anywhere: `/meteor target`
  (where you look, 200 blocks), `/meteor at <x> <z> [world]` (console too); `/meteor check` says if your spot is avoided. Impact: crater of magma/blackstone/basalt, a rock with 3 Ancient Debris, the CORE (Gilded
  Blackstone) on top, guards: 4 Molten Husks, 4 Meteor Crawlers (endermites), 1 Star Sentinel (blaze) (tags
  `faultline_meteor_*`, `faultline_star_sentinel`). First to break the core gets `meteor.loot` (locked to them) +
  `index stat <p> meteors 1`. Unclaimed after 30 min = obsidian. Tested in the items harness (`EventsTest`).
- **The Caravan** (`FaultlineItems/Caravan.java`, config `caravan:`; NERFED in 1.3.29, see below): every 3 h (first 30 min after start) a Wandering Trader
  "Caravan Merchant" (tag `faultline_caravan`, 2 trader llamas, a camel) camps 40-100 blocks from a random survival player for
  60 min (announced). 8 offers from `caravan.stock` (`id:emeralds:diamonds:netherite:weight:uses`; prices only in diamonds,
  emeralds, netherite). Trades = `index stat <p> caravan_trades 1` (Paper `PlayerTradeEvent`). His chunk has a plugin chunk ticket while he's there
  (non-persistent entities vanished with an unloaded chunk); the meteor's landing chunk too. Tested in `EventsTest`.
- **Grimtusk, the Piglin Warlord** (`FaultlineBosses/Warlord.java`, config `warlord:`): Warlord's Challenge (4 gold blocks,
  4 blaze rods, netherite scrap; PDC `warlord_item=challenge`) raised in a Bastion Remnant (`inBastion`: any of a 5x5-chunk
  `World#getStructures` lookup, `locateNearestStructure` within 96 blocks, or 40+ blackstone-brick/gilded blocks within 8; the
  3x3-chunk-only check failed on the live server). He spawns via `spawnSpot` (3x3x3 open, solid floor, no lava, clear line
  from you, 3-8 blocks ahead; also used by /grimtusk summon and the rush). Ironhide has Fire Resistance. Real mobs
  (Java + Bedrock see the same): a scaled Piglin Brute (tag `faultline_grimtusk`; real hp tracked in `hp`, entity healed every
  tick) riding IRONHIDE (scaled hoglin, `faultline_ironhide`, 600 hp). 3000 hp +20%/extra fighter; phase 1 mounted = 60% less
  damage; Ironhide dead or 70% = phase 2; 35% = phase 3 (enraged). Moves: Tusk Charge, Golden Cleave, Rally (Bastion Guards /
  Crossbowmen), Fireball Volley, Magma Slam, Soul Fire Lines, Warcry, Gold Rain (block displays). Music: vanilla Pigstep.
  Drops Mythic/Goodie bags, gold, debris, netherite and 25% GRIMTUSK'S CLEAVER (netherite axe, `warlord_item=cleaver`,
  right-click Golden Cleave, 12 s). Boss form hooks done (`pilot`, `takeMove`, `morphMoves`, `MORPH_KINDS`, `startMorph`).
  Tested in the bosses harness (`WarlordTest`).
- **Boss Rush** (`FaultlineBosses/BossRush.java`, config `boss-rush:`, data `bossrush.yml`): started by right-clicking the
  **Boss Rush Sigil** (NETHER_STAR, model `faultline:boss_rush_sigil`, PDC `rush_sigil`; 8 netherite blocks around a nether star;
  never used up, never a crafting ingredient; `/bossrush sigil [amount] [player]` for admins, in /itemsmenu, Index entry);
  `/bossrush start` needs a Sigil in your inventory (admins don't). Leader + everyone
  in survival within 10 blocks; refused while any boss is out. Stages (`boss-rush.bosses`, 14): rotbeard (beach), bulwark
  (badlands), great_hog (crimson forest) = the raid bosses, spawned through `zraid spawnboss <egg> <world> <x> <y> <z>`, and
  queen_spider (dark forest / pale garden, FaultlineItems `queenspider spawn <world> <x> <y> <z>`); these "external" bosses
  (`BossRush.RAID_TAGS`) are followed by their tag (`raidBoss`; their death = stage won, drops cleared at MONITOR; skipped
  without their plugin), then
  demoneye, frostbeard, dune, frostmaw, don, kraken, jacob, rocco, grimtusk, and the finale explorer: the team goes to the
  void path (`below.returns` set, cleared at the end), the leader is put in his arena and fights alone; his defeat goes through
  `rewards()` (hooked like the others); losing (all downed) in a rush skips the speech/Yes-No and fails the rush. A server
  config still holding 1.3.0's or 1.3.1's list (`OLD_DEFAULT`, `OLD_DEFAULT_2`) gets the new full list. Each: teleport to that boss's biome (found once with `locateNearestBiome` /
  `locateNearestStructure`, saved; `/bossrush setarena <boss>`), 5 s countdown, `rushSummon`. The search (1.3.4) runs from where
  the team stands and from the world spawn, at least 6400 blocks / 150 chunks out (`Math.max` over the config, since server
  configs still say 4000), then `FALLBACK` biomes; a spot in water walks out to dry land (`dryNear`, 64 blocks); nothing found
  at all = the team fights that boss where it stands (not cached). Before this Rotbeard (beach) and the Bulwark (badlands)
  were skipped on the live server. Every
  boss's reward method starts with `rushDefeated(kind)` + `if (rushSuppressLoot(kind)) return;` (a NEW BOSS needs both, plus
  cases in `rushSummon`/`rushAlive`/`rushKill`/`bossOutName`). Death = out with keep-inventory; all out or the boss leaves =
  fail. Win: rewards, `index stat <p> boss_rush 1`, best time per player in `bossrush.yml` (`/bossrush top`), sent home. Tested in `WarlordTest` and `RushTest`
  (Raids + Items loaded alongside: Bulwark, Queen Spider, Rotbeard, then the Explorer, win and loss).
- **Achievements** (`FaultlineIndex/Achievements.java`, `achievements:` in index.yml): goals by `defeat` (+ `need`
  all/any/n), `chapter`, `found(-items/-creatures)`, or `stat` + `count`. Checked on every unlock/kill/stat and 10 s after
  join (retroactive). Done = server-wide message, title, reward items/xp, cosmetic via `cosmetic unlock`. Saved in
  progress.yml (`achievements.<uuid>.done/stats`). The cover's "Achievements" line opens the book. Tested (`AchievementTest`).
- **Seasons** (`FaultlineCosmetics/Seasons.java`, config `seasons:` with code defaults): Halloween 10-01..11-02 (Candy),
  Winter 12-01..01-06 (Presents). In season, hostile mobs (`Enemy`) killed by a player drop 1-2 tokens 8% (not from spawners / trial spawners / spawn eggs: no farms) (PAPER, model
  `faultline:season_candy/present`, PDC `faultlinecosmetics:candy/present`); the Seasonal Shop (button in /cosmetics,
  `/cosmetics shop`) sells cosmetics with `season:` + `price:`. `/cosmetic season <id|off|auto>` forces one. New cosmetics in
  the JAR's config load even when the server's config.yml doesn't list them (read from the defaults; Bukkit's
  `getConfigurationSection` would create an empty section, so only ids the server's file really has are read from it).
  Hats are head-pixel models (front -z, display.head scale 1.6), Bedrock helmet attachables. Tested (`SeasonTest`).
- **The wild update** (Bosses 1.4.0, Items 1.2.0, Ships 1.5.0, Index 1.6.0). All models come from
  `python3 tools/wild_assets.py <unpacked-pack> bedrock --preview tools/previews` (Java item models `faultline:wild/<part>`,
  flat items, 9 discs `faultline:disc/disc_<id>`, 17 trophies `faultline:trophy/trophy_<icon>`, worn knight_helm/mining_helmet,
  Index icons + glyphs; Bedrock: `bedrock/FaultlineWild.mcpack` + `faultline_wild_mappings.json`). It writes `WildParts.java`
  (each part's display scale/offset). Bedrock sees every model part as the helmet of an armor stand only Floodgate players
  can see (`setVisibleByDefault(false)` + `showEntity`); hitting the stand hits the boss.
  **Wild bosses** (`FaultlineBosses/Wild.java`: rig, shared fight loop, summon items, weapons; config `wild:`; summon items
  only work in their biome unless `wild.require-biome: false`): **Leviathan** (`Leviathan.java`, 900 hp (all five are mini bosses since 1.4.12), Abyssal Lure over
  deep ocean or 0.4% at night sailing; Tidal Ram / Water Spout / Bile / Roar / Coil / Tail Sweep / Drowned; hits near a ship
  break its parts via ShipLink, `ship-damage.*`; drops Tidebreaker trident 25%), **Sandworm King** (`Sandworm.java`, 3600,
  Sandworm Drum on sand; Eruption / Slither / Boulders / Quicksand / Brood (Larvae) / Tremor; Sandworm Fang sword: Burrow Dash),
  **Lich** (`Lich.java`, 2800, Cursed Phylactery in the Deep Dark; Soul Bolts / Raise (Revenants with players' heads) / Death
  Ring / Blink / Darkness / Life Drain; phase 2: 3 end-crystal phylacteries (`Lich.CRYSTAL_TAG`) shield him; Staff of the
  Lich), **Frost Wyrm** (`FrostWyrm.java`, 3200, Frozen Horn on frozen peaks; Breath / Icicles / Dive / Roar / Wyrmguard
  Archers / blizzard; Glacial Fang), **Stone Golem** (`StoneGolem.java`, mini boss 900, wakes 3%/min near explorers in lush
  caves; invisible IronGolem walks it; Pound / Boulder / Crystal Spikes / Overgrowth; drops Ancient Gear Parts). All 5 have
  boss form hooks, Boss Rush stages (19 total, `OLD_DEFAULT_3` upgrades old lists), Index entries, /itemsmenu eggs and
  summons. Music is vanilla discs (`wild.<boss>.music`). Tested in the bosses harness (`WildTest`).
  **Weather** (`FaultlineItems/Weather.java`, `weather:`): Aurora (night, XP x2, enchanting x0.7; Java ItemDisplay
  ribbons `wild/aurora`, Bedrock dust), Sandstorm (deserts: dust, slowness, husks, treasure from dug sand), Blizzard (snowy:
  freezing unless near fire/leather, strays), Eclipse (midday dark 5 min, neutral mobs hostile), Locusts (Vex with
  `wild/locust` model eat a farm's crops; drive off = `index stat locust_swarms`). `/fweather`.
  **Creatures** (`Creatures.java`): Mimics (1% of loot-table chests; Spider + `wild/mimic_base`/`mimic_lid`; chest loot on death;
  `index stat mimics`), Skeleton Knight patrols (night, skeleton horses, Knight's Helm 6%, gone at dawn). `/fcreature`.
  **Gear** (`Gear.java`, PDC `faultlineitems:gear=<id>`): Mining Helmet (night vision + headlamp LIGHT block), Lantern of Souls
  (held: light, reveals invisibles, clears Darkness, makes the Ghost Ship solid), Knight's Helm, Ancient Gear Part → Ancient
  Core accessory, Museum Pedestal (chunk PDC `pedestals` + `pedestal_<local>`; ItemDisplay / Bedrock stand), 9 boss music
  discs (`disc_<id>`, jukebox plays `faultline:<boss>.music`, TileState PDC `jukebox_disc`), grappling hook recipe.
  **Ghost Ship** (`FaultlineShips/GhostShip.java`, `pirates.ghost-ship:`): "The Wailing Mary", a Galleon of pale glass/pale oak
  (`Brain.ghost`), at night near ocean sailors (3%, x2 in rain) or `/ship pirates ghost`. Untouchable/unboardable unless a
  Lantern of Souls is within `lantern-range`: then she anchors and Captain Hollow (invisible wither skeleton + `wild/ghost_captain`,
  400 hp: blink, sweep, wraiths, soul chains) fights; loot + `index stat ghost_ships`. Fades at dawn / after 20 s without the
  lantern. Bedrock model `faultline:ship/galleon_ghost` (`ship_assets.py`). Tested (`GhostTest`).
  **Museum** (`FaultlineIndex/Museum.java`, Index `config.yml` `museum:`): first defeat of a boss = its trophy (PAPER,
  `faultlineindex:trophy`); each defeat rolls `disc-chance` for that boss's disc (`givedisc`; one roll per defeat even when
  the kill credit and `index discover` both fire); server firsts saved in `museum.yml`, announced, shown in `/museum`.
  **Discord** (`Discord.java`, `discord:`): webhook URL; broadcasts matching `discord.forward` regexes are posted (1.5 s apart).
  **/serverstats** (`ServerStats.java`): totals from vanilla stats + Index stats, top 3s, cached 5 min (counted async).
  Tested in the Index harness (`MuseumTest`).
- **1.4.3 / 1.2.3 fixes (wild update)**:
  Bosses: `Wild.ground(world, l)` searches 12 up / 32 down and otherwise keeps the caller's height (it used to jump to the
  SURFACE after 16 blocks, so a Lich called in the Deep Dark appeared 60+ blocks overhead and left unseen); the Lich
  spawns at `Wild.freeSpot` near you. Natural spawns for all four (`Wild.naturalSpawns`, every minute, `wild.<kind>.natural-chance-per-minute`:
  Lich 0.04 in the Deep Dark, Sandworm 0.015 on desert/badlands surface by day, Frost Wyrm 0.015 on peaks/slopes/groves,
  Leviathan 0.02 in a deep ocean swimming/boat/ship; `wild.natural-gap-minutes` 20 between any two; never in `faultline_void`).
  A boss with anyone (even a creative admin) in range never times out (`watched()`). Summon/tick also catch `LinkageError`.
  The Frost Wyrm's icicle is `Bukkit.createBlockData("minecraft:pointed_dripstone[...]")` (26.2 moved
  `PointedDripstone.Thickness` to `Speleothem.Thickness`: the 1.21.11 jar's typed call was the only API difference).
  Items Weather: the ECLIPSE never touches world time or gamerules (1.2.0 set doDaylightCycle false + time 18000 and only
  undid it on a normal end: a crash left the world frozen, which stopped FaultlineEvents' nights). Now `setPlayerTime(18000)`
  per player + a private BLACK SUN (`wild/black_sun`, Java model 50 blocks overhead; Bedrock: dust ring) + the beasts; a world
  found stuck (cycle off, time ~18000) is repaired on start. The AURORA was 5x the model (~120 blocks wide) and everyone's
  ribbons were visible to everyone: now 3 private ribbons per player (`aurora.size` 1.2 = ~29 wide, `aurora.height` 38).
  No Weather event starts while FaultlineEvents has an event active (`faultlineevents:active_event` on the main world,
  `FaultlineItems.faultlineEvent()`) or in `faultline_void`. Tested (`WildSpawnTest`, `WildItemsTest`).
  FaultlineEvents' source is in this repo since its 2.0.0 rewrite (see the FaultlineEvents note).
- **Wild models v2 (Bosses 1.4.4)**: the FROST WYRM is a real dragon: `wyrm_body` (chest, four clawed legs, spine spikes),
  3 `wyrm_neck` segments placed along a quadratic curve from the chest to the head in `FrostWyrm.place()` (low and forward
  for Frost Breath, high for the landed roar), a horned `wyrm_head` (`headBase()` = the head's joint, `mouth()`), bat wings
  with finger bones and scalloped membranes (`_stairs`/`_lerp_pts` in wild_assets.py), and a `wyrm_tail_tip` ice blade on the
  last tail segment; landed = body 2.45*k up (on its legs), wings folded at 62 degrees. New models for the Leviathan (fanged
  jaws, horns, crest, gill frills, barbels, glowing spots, crescent fluke), the Sandworm King (armour rings, four fanged maw
  petals, two tooth rings, a glowing throat, a crown of bone spikes, a stinger) and the Lich (hooded skull, crown, collar,
  pauldrons, ribcage with a soul, raised hand with an orb, skull staff, soul wisps). The STONE GOLEM has a separate
  `golem_head` (tracks its target) and eased poses (`animate()`/`place()`: every joint eases toward the move's target: idle
  breathing, walk sway and bob, Pound wind-up then slam, Boulder bend-heave-throw with one arm, Spikes fists into the
  ground, Overgrowth kneel, a flinch on big hits, and a death where the whole body (not just the torso) sags and topples).
  `python3 tools/wild_rig_preview.py tools/previews` renders the whole bosses assembled with the plugin's pose math
  (`rig_<boss>.png`).
- **1.4.5 / Ships 1.5.3 (stuck bosses, calling the Ghost Ship)**: the Frost Wyrm keeps `4.5*k` clear of the terrain under it,
  where it's going and 5*k ahead (`terrainTop`, a 3x3 of heightmap columns), brakes to 15% speed while a wall ahead makes it
  climb, and is born above the terrain; `fly(..., landing=true)` (the roar) skips that. The Lich only moves where it fits
  (`Wild.fits`: floor within 3 blocks, 3 clear blocks), so it can't drift into cave walls. Creative/spectator players near a
  boss with no fighters get an action bar every 3 s (it ignores creative; `/<boss> kill`). Ghost Ship: the **Phantom Bell**
  (BELL, PDC `faultlineships:phantom_bell`, glint, never placed; ghast tears + phantom membranes around a bell; Index entry;
  /itemsmenu) rung at night at sea calls her (`GhostShip.call`): from a FaultlineShips ship, or the water top under a boat /
  a swimmer in an ocean biome (`waterTop`, `spawnAt`). `/ship pirates ghost [player]` (console too, any time of day: `forced`
  = she doesn't fade at dawn), `/ship pirates bell [n] [player]`. Tested (`TerrainTest`, `BellTest`).
- **1.4.6 / Items 1.2.7 / Index 1.6.2 (bug hunt)**: wild bosses: `Wild.live(kind)` clears a boss whose body is gone or
  that stopped updating for 5 s (it used to hang frozen in the world and block every summon with "already out there");
  `leave()` takes it off the list FIRST and every cleanup step runs on its own (`quietly`); `sweep()` (every 5 s, and
  `/<boss> kill`) removes model pieces/stands/hitboxes/Lich crystals no live boss owns. With nobody in survival nearby a
  wild boss fights creative players for show (`onlookers()`, `wild.fight-creative: true`; no damage either way, never a
  fighter). A summon item that can't spawn its boss isn't used up. Items: a pedestal with someone else's exhibit can't be
  broken by others; explosions skip pedestals, pistons can't move them; a blown-up jukebox ejects its boss disc; a Mimic
  that unloads (or the server stops) turns back into its chest with the loot table; Mimics wake at HIGH priority (after
  claim plugins); sandstorm treasure ignores sand placed during the storm and caps at `treasure-per-player` (3); headlamp
  LIGHT blocks are recorded in the chunk PDC (`headlamps`) and cleaned on chunk load. Index: `/serverstats` reads offline
  players' stats files (`players/stats` on 26.x, else `stats`) off the main thread, cached 5 min.
  Tested: `OceanTest` (bosses), `AuditTest` (items), `MuseumTest` (index).
- **1.4.7**: the Leviathan's body swam ~1 block under the surface, so players only saw its head. `Leviathan.hump(i, p)`
  lifts each segment near the surface (0.2*k plus a wave of humps running down the body, `wild.leviathan.hump-height` 1.5);
  only the drawn pose moves (the chain and hitboxes don't); nothing while `submerged` (Tidal Ram) or dying.
- **Items 1.2.8 (Moon Stone flight glitch)**: Bat Form saved `allowFlight` when it started and put it back when it ended,
  so a flag left on from anywhere (an older bug, a crash, saved in the player file) was carried on forever = creative-style
  flight in survival. Now the end only keeps flight for a running Cloud Potion or `FlightGuard.mayFly` (op,
  `faultline.fly`, `essentials.fly`, `bosses.admin`). `FlightGuard` (every 10 ticks, `flight-guard.enabled`) takes flight
  away from any survival/adventure player without a reason (not a bat, no Cloud Potion, no permission), with Slow Falling;
  a Cloud Potion keeps its double-jump flag but never real flight. `AccessoryManager.hasEquipped` reads the open
  /accessories menu (an accessory taken out kept its powers until the menu closed). Moon Stone lifesteal ignores armor
  stands. Tested (`FlightTest`, `ItemsTest`).
- **Bosses 1.4.8 (bosses that couldn't be summoned again)**: `safely()` counts failed updates per boss (`failStreak`);
  100 in a row (5 s) = `stuck(what)` removes that boss (Demon Eye, Frostbeard, Dune worm, Don, Kraken, Jacob, Rocco,
  Grimtusk, the Lost Explorer's fight via `bossPart(..., "fight", ...)`, the Boss Rush) so it can be summoned again; before,
  an error every tick kept it "already here" until a restart. Rocco's/Grimtusk's `leave()`, Don's `cleanup()` (each step
  in `bossPart`) and the Boss Rush's `finish()` clear their field FIRST. The Diamond Jacob horn, Rocco's contract and
  Grimtusk's challenge are used up only once the boss really appeared (and never in creative for the horn); a Kraken
  Bait worm that sank but brought no Kraken comes back. Tested (`StuckTest`: every boss after its area unloads, and the
  watchdog).
- **Bosses 1.4.9**: `Leviathan.sea(Block)` counts kelp, seagrass, bubble columns and waterlogged plants as sea water
  (only plain WATER counted: over kelp forests `seaSpot` found no 8-deep column and `/leviathan summon` failed in the
  middle of a deep ocean; swimming, kelp at the surface read as the coast). A failed wild summon tells the real reason
  (`Wild.lastFail`: the IllegalStateException's message, or the error) instead of a hard-coded "needs open water / no room",
  and sweeps whatever the half-built boss left behind. Tested (`KelpTest`).
- **Bosses 1.4.10**: `Wild.live()`'s "stopped updating" check counts server ticks (`lastTick = ticks`, stale after 100),
  not real time: a 5 s lag spike made every live wild boss look stale and the next summon deleted it. A failed summon's
  chat message names the error and where in our code it broke (`Wild.where(e)`). Tested every wild boss through its
  command with Items + Raids loaded, survival and creative (`CmdTest`, run with `runall.sh`).
- **Bosses 1.4.11 (THE reason the wild bosses wouldn't summon)**: on the live 26.2 server `world.spawn(at, Slime.class, ...)`
  throws `IllegalArgumentException: Cannot spawn an entity for org.bukkit.entity.AbstractCubeMob` (Paper rewrites an old
  plugin's `Slime` to the new abstract `AbstractCubeMob`). Every wild boss's hitboxes were spawned that way, so the model
  appeared, the constructor threw, and the boss hung frozen / "couldn't appear". MockBukkit doesn't reproduce it.
  RULE: spawn mobs BY ENTITY TYPE: `Wild.spawnAs(world, at, EntityType.X, X.class, setup)` (= `spawnEntity(at, type,
  false)` + setup), like the older bosses' `(Slime) world.spawnEntity(at, EntityType.SLIME, false)`. Never
  `world.spawn(at, Slime.class, ...)`. Wild minions (`minion(at, EntityType, Class, ...)`), the Golem's walker, the Lich's
  crystals, Don's hitbox and the Kraken's drowned use it too.
- **Bosses 1.4.12 / Index 1.6.3: the 5 wild bosses are all MINI BOSSES**: 900 health, +25% per extra fighter (the Golem's).
  `Boss.baseHealth()`/`perFighter()` treat a server config still holding the old defaults (`Wild.OLD_HEALTH` 2400/3600/
  2800/3200, +0.2) as the new one. Damage on the Golem's 10-14 scale (Tidal Ram 15 -> 14, Eruption 16 -> 14). Animations:
  `Boss.flinch`/`flinchAmt()` (set by a hit of 4+, every boss recoils); Lich `animate()` (eased lift/pitch/roll/scale/spin
  per move: lean into the drift, bolt recoil, Raise arms-up then slam, Ring spin, Blink shrink to a speck and back,
  Darkness hunch/throw, Drain high and shuddering; death: rise, crumple, dwindle); Sandworm `place()` draws a sideways
  slither + ring ripple (per-segment scale) + twist on the chain (hitboxes untouched), head shake on Eruption/Tremor, head
  lift for Boulders/Brood, death sinks ring by ring (`sinkFrom`); Leviathan head eases + recoils + snaps at the end of the
  ram, the roll runs down the body with the humps, death rolls belly-up (`deathRoll`); Frost Wyrm eases its neck between
  poses (it SNAPPED), banks into turns (`aBank`), power-stroke wingbeat with the body bobbing, wings swept back in a dive,
  head tracks its target (not during Breath), tail swings, death = limp wings + spiral. `Part.pose` skips non-finite
  positions (real Paper throws on them). Index entries say "A mini boss ..., 900 health".
- **26.2 runtime audit (Bosses 1.4.13, Items 1.2.9, Raids 1.0.2, Ships 1.5.4)**: things MockBukkit never catches.
  (1) Only `Slime`/`MagmaCube` changed hierarchy in 26.2 (new `AbstractCubeMob`; `SulfurCube` is new): no other
  `world.spawn(X.class)` is affected; every class-spawned type is concrete. (2) `DamageCause.HOT_FLOOR`/`CAMPFIRE` are
  deprecated in 26.2 and magma blocks / campfires now hurt as `CONTACT` (block in the `EntityDamageByBlockEvent`): the
  Ember Ward (`JacobGear.hotBlock`) and Grimtusk's magma immunity cover it now. (3) Paper throws on a non-finite velocity
  (a push "away from" a point you stand exactly on = 0/0 = NaN), MockBukkit doesn't: EVERY `x.setVelocity(v)` in Bosses,
  Raids, Ships and Items now goes through each plugin's `Safe.vel(entity, v)` (non-finite = a plain hop). RULE: use
  `Safe.vel`, never `setVelocity` directly. Checked too: config material names all exist in 26.2; `setHealth` calls are
  clamped; methods deprecated "does nothing" in 26.2 (arrow knockback, bite chance, keep-spawn) aren't used. To repeat:
  compile with `-Xlint:deprecation,removal` against both APIs and diff the warnings.
- **Bosses 1.5.0 (new moves, the Lich remodel)**: the LICH is a jointed rig now (`lich_body` origin = waist, `lich_head`
  on the neck, `lich_arm` x2 on the shoulders, `lich_staff` in the right hand, `lich_cape` between the shoulder blades;
  `tools/wild_assets.py lich()`, grave palette `L_*`, painters `cloth`/`bone`/`skull_face`/`ribs`; the old one-piece
  `wild/lich` model is gone). `Lich.target()` gives each move a pose (`Pose`: lift/lean/roll/spin, head turn, arm
  swing/spread, staff tilt, cape), eased in `animate()`, drawn by `draw()` (joints `SH_L/SH_R/NECK/CAPE/HAND` match the
  model; `tools/wild_rig_preview.py` mirrors it). Bolts leave his left hand; in death the staff topples on its own.
  New moves: Lich GRASP (bone-finger hands under everyone, slowness 6) + SPEARS (phase 2, lines of bone spikes);
  Leviathan BREACH (leaps out in an arc, crashes on a ring, `ship-damage.breach`) + WHIRL (phase 2, pulls players/boats
  in, `ship-damage.whirlpool-per-second`); Sandworm SANDBLAST (rears up, sweeping blinding cone) + DEVOUR (phase 2:
  swallowed = held in its mouth `devour-hold-ticks` 50, spat out; `devour-break` 4% of max hp in hits frees you;
  released safely on death/leave); Frost Wyrm SHARDS (ice-shard snowballs, tag `FrostWyrm.SHARD_TAG`, landed in
  `Wild.onBoltHit`) + GUST (phase 2, rears back, three wingbeats push you away). All in boss form and the Index.
  Tested (`WildTest`: every move, the Lich's joints, Grasp, Devour + breaking free).
- **Wild models v3 (Bosses 1.5.6, Items 1.2.21)**: `tools/wild_assets.py` parts can be `java_only` (an ItemDisplay, no
  Bedrock stand) or `bedrock_only` (a stand, no display): `WildParts.JAVA_ONLY` / `BEDROCK_ONLY`, read by `Wild.Part`
  (a stand-only part still follows `pose`). Java: the Leviathan's and the Frost Wyrm's lower jaws are their own parts
  (`lev_jaw` hinge (0.5,-0.55,0), `wyrm_jaw` hinge (0.4,-0.5,0), posed at `Lich.joint(head, frame, hinge)` with
  `Lich.rotZ(-open)`), the Sandworm's maw is 4 `worm_petal`s on the rim (`rotX(90*i)` then `rotZ(open)`, hinge (1,1,0)
  turned): eased, idle breathing/panting, wide on roars / breath / bile / eruptions / Devour, snapping shut on bites, the
  ram, shard volleys and flinches. Bodies are bevelled (`rounded()`). Bedrock (stands only turn left/right): one head
  each (`lev_head_b`, `worm_head_b`, `wyrm_head_b`) with the jaw/petals as BONES, and the pack loops animations
  (`Part.bone`/`anim`/`bone_all`, `bedrock_anim` → `animations/*.animation.json` + the attachable's `scripts.animate`):
  jaws, petals, fins, crest, fluke, bristles, stinger, wing beats, tail blade, the Lich's nod / sleeves / cape / hover.
  Previews: `python3 tools/wild_rig_preview.py tools/previews` (jaws and petals + a Bedrock view).
- **The camera batch (Items 1.2.23, Index 1.6.13, Kingdoms 1.1.0, Cosmetics 1.1.3, Bosses 1.5.8, LimboBlackMarket 1.0.2)**:
  **/camera** (`Items/Camera.java`, `camera:`, `camera.yml`): spectator free cam where you stand, `/camera` again = back
  at the saved spot/game mode/fly speed; `/camera speed 1-10`; tethered `max-distance` (64) in that world (pulled back
  every 10 ticks; SPECTATE teleports outside it cancelled; spectating entities blocked) unless
  `faultline.camera.unlimited`; refused within `combat-seconds` (10) of a player/monster fight, during a race, riding,
  falling. Quit/shutdown restore first; a crash is restored on join from camera.yml. Another plugin/`/gamemode` leaving
  spectator just ends it. **/suggest** (`Index/Suggestions.java`, `suggestions:`, `suggestions.yml`): a numbered embed to
  `discord.suggestions-webhook-url` (else the public channel; `Discord.suggest`), online staff, `/suggestions [n]`.
  **Discord /stats** (`Kingdoms/DiscordGateway.java`, `discord.slash-commands`): the Kingdoms bot keeps a GATEWAY websocket
  (java.net.http, intents 0, heartbeats, zombie detection, reconnect with backoff, 4004 = bad token stops it; `gen` makes
  a close + an error reconnect once), registers a guild command (PUT `/applications/{id}/guilds/{g}/commands`), answers
  type 5 (deferred) then PATCHes `/webhooks/{app}/{token}/messages/@original` with an embed built on the main thread:
  kingdom, status/last seen, play time, LimboBlackMarket kills/deaths/streak/tier (reflection), mob kills,
  `FaultlineIndex.discordStats(uuid)` (reflection). `discord.gateway-url` (hidden) points the test at a fake gateway.
  `/kingdoms` status shows it. **Friendly fire vote** (`FaultlineKingdoms.friendlyFire(k)`): `/kingdom ff <on|off|clear>`
  (`Member.ffVote`, saved as `ff-vote`; cleared when your kingdom changes); majority once `pvp.friendly-fire-vote.min-votes`
  (3) voted, a tie / too few = `pvp.friendly-fire`; admins `/kingdoms ff <k> <on|off|vote>` (`ff-forced` in data.yml);
  flips are announced to that kingdom (`ffChanged`). **Bedrock menus**: `KingdomForms` (link/verify are text boxes:
  `BedrockForms.input` = Cumulus `CustomForm`), `CosmeticForms` (slots, wear/take off, locked = how to get it, the
  Seasonal Shop with Buy? = `FaultlineCosmetics.buy`/`toggle`/`takeOff`, shared with the chest menu); `bedrock-forms` in
  each config. **Boss death messages** (`Bosses/DeathMessages.java`, `death-messages:`): `FaultlineBosses.hurt` notes the
  source's (stripped) custom name; a death within `seconds` (5) gets a line from `LINES` (first fragment that matches the
  name) or "was slain by <name>". **Bug fix**: LimboBlackMarket's `KingdomDataReader` read the OLD kingdoms plugin's
  `kingdoms.yml`, so /stats showed no kingdom and friendly-fire kills were never logged: it asks
  `FaultlineKingdoms.kingdomName(uuid)` by reflection now. Tested: `CameraTest`, `FormsItemsTest` (items), `SuggestTest`
  (index), `GatewayTest` (kingdoms: a tiny websocket server + fake REST), `CosFormsTest` (cosmetics), `DeathMsgTest`
  (bosses), `MarketKingdomTest` (BlackMarket + Kingdoms loaded together).
- **The balloon batch (Items 1.2.24, Index 1.6.14, Bosses 1.5.9)**:
  **Hot air balloons** (`Items/Balloons.java`, `balloon:`, `balloons.yml`): PAPER item, model `faultline:hot_air_balloon`
  (icon from `tools/events_assets.py`, Bedrock via `tools/bedrock/items.tsv` + `bedrock_pack.py`), PDC
  `faultlineitems:balloon_item` = "color;fuel"; recipe WWW/WFW/SBS (any wool, campfire, string, barrel); `/giveballoon`,
  /itemsmenu, Index entry (weapons). Set up = right-click a block (`room()`: 2x2x3 basket + the envelope's air); board =
  right-click while standing in the basket (`basketAt`; nothing to click, so Bedrock works); a marker armor stand seat
  (tag `faultline_balloon`) + 17 block displays (basket, rim, ropes, burner, envelope, band, crown; `shape(color)`)
  teleported together every tick (the seat with `RETAIN_PASSENGERS`). Controls from `Player#getCurrentInput()`
  (`input`, swappable in tests): Jump up, Sneak down, W/A/S/D where you look, Sprint x1.6; eased velocity; per-axis
  collision (`blocked`: basket corners, envelope edge/top); `landed` on touching down. Fuel (seconds; coal/charcoal 60,
  blaze rod 150, coal block 600, `max-fuel-seconds`) burns in the air; none = sinks. Dismount cancelled in the air;
  no fall damage riding. Dye recolours; owner/`items.balloon.admin` sneak + punch packs it (fuel/colour kept). Saved every
  30 s + shutdown; respawned on chunk load (`wake`, put on the ground if it was flying); a rider quitting mid-air is
  set on the ground. Bedrock sees the envelope through FaultlineBosses' BedrockFx block mirrors. MockBukkit doesn't
  carry passengers on a vehicle teleport and reports the clicked chunk unloaded (`spawn(b, true)` skips that check).
  **/ping, /coords** (`Items/Where.java`, `where:`, `coords.yml`): a boss bar with X Y Z, facing, biome, dimension
  (twice a second, toggle remembered; `bedrock-coords-on-join`), `/coords share [player|kingdom|all]`, `/ping
  [player|all]` (Bedrock: a menu). **/guide** (`Index/Guide.java`, `guide.yml`): chapters with "#" headings / "-"
  bullets; Java book (contents page with changePage links, `FaultlineIndex.wrapText`), Bedrock forms; the "bosses"
  chapter appends every Index boss entry's `where`; first join says "/guide". **Hardcore Boss Rush** (`BossRush.Run.hardcore`;
  sneak + right-click the Sigil, `/bossrush start hardcore`): a death (or quitting, `hardcore.quit-fails`) fails it for
  everyone; `hardcore.reward-multiplier` (2); own times under `hardcore.` in bossrush.yml (`/bossrush top hardcore`); Index
  stat `boss_rush_hardcore` + achievement `hardcore_champion`. **Grief logs** (`Index/Grief.java`,
  `discord.logs.grief.*`, the logs channel only): lava, fires (not portals/campfires/candles; throttled per player),
  Withers built, and someone else's container broken or looted (containers record their placer in the block PDC
  `faultlineindex:placer` from now on; open = snapshot, close = what left it). Whispers log as "Alice → Bob: text"
  (`Discord.whisper`; /r names the last partner). Tested: `BalloonTest`, `WhereTest` (items), `GriefTest`, `GuideTest`
  (index), `HardcoreRushTest` (bosses).
- **The Watch (Index 1.6.15, Items 1.2.25)**: `Index/Watch.java` (config `watch:`, data `watch.yml`, daily files
  `plugins/FaultlineIndex/logs/watch-YYYY-MM-DD.log`, `/watch [<player>|log [player] [n]|xray [player]|alts <player>|check
  <player>|alerts]`, perms `faultlineindex.watch` / `faultlineindex.alerts` (op) / `faultlineindex.watch.exempt` (false)).
  Severities: INFO (file + /watch log), LOG (+ Discord logs channel), ALERT (+ staff in game with [TP]/[INFO] buttons +
  `Discord.alert`: its own message pinging `discord.logs.alert-role`, max one ping a minute; one alert per player per kind
  per `alert-cooldown-minutes`). **X-ray**: each diamond/debris/emerald VEIN (a new ore of that family not within 4 blocks
  of one dug in the last 2 min) is BURIED when every non-occluding face is a block that player dug (`Miner.dug`, last
  ~6000 positions) else exposed; stone/netherrack dug counted in per-minute buckets; alert when, in `xray.window-minutes`
  (20), buried veins >= `min-buried` (4; debris 3), buried share >= 0.6 and stone per buried vein < `max-blocks-per-vein`
  (60; debris 45). Every diamond/debris vein is a LOG line (`discord-veins`). Ores players place are in chunk PDC
  `faultlineindex:placed_ores` and skipped. TNT/bed mining exposes ores (explosion air isn't the player's), so it isn't
  flagged. **Cheats** (`judged()`: survival/adventure, not exempt, Bedrock skipped by `skip-bedrock`): reach / killaura /
  multiaura from Paper's `PrePlayerAttackEntityEvent` (real attack packets only, so plugin AoE damage and forwarded boss
  hitboxes never count; faultline-tagged victims skipped), reach = eye to hitbox vs the ENTITY_INTERACTION_RANGE attribute +
  tolerance + (both pings x both speeds); fly = 3 s unsupported (`unsupported()`: 2 blocks down under the hitbox corners,
  climbables/liquids/slabs..., no entity within 1.5) without falling; speed > 16 b/s (+3 per Speed level) 2 s running;
  excused: gliding, riptide, vehicles, allowFlight, no gravity, levitation, 2.5 s after a velocity event (knockback, our
  pushes via Safe.vel, ship decks), damage or teleport. Nuker > 22 hard blocks/s twice (Vein Miner tools skipped),
  fastplace > 12/s twice, scaffold = under your feet while running with pitch < 45. **Items** (every 30 s + any container
  opened + `/watch check`): `illegal.items`, enchant over max, unbreakable, custom attribute modifiers, over-stacked;
  items with any `faultline*`/`limbo*`/`dropheads` PDC key are ours and skipped; `illegal.remove` (false). Valuables
  (`DEFAULT_VALUE`, diamonds' worth, shulker contents counted) jumping by `value.spike` (300) in 30 s = LOG; valuables
  someone else dropped picked up (`Item#getThrower`) summed per pair = LOG ("same IP" noted). **Grief**: chunk PDC
  `faultlineindex:builders` ("uuid=n,..", top 8 placers, cached, written on unload / every 5 min); breaking non-natural
  blocks in a chunk whose main builder (>= `min-built` 20) is someone else (you built < 1/4 of theirs) is summed per
  breaker+owner (LOG at 8, ALERT at 64); TNT (source player) / end crystals (last player to hit it) destroying placed
  blocks; other players' pets, villagers (throttled), name-tagged mobs killed; frames/paintings in others' builds.
  **Accounts**: SHA-256(salt + IP) only (`watch.yml` `salt`, `ips.<hash>`, `players.<uuid>.ips`; loopback/LAN skipped =
  Geyser on the same box), shared IP = LOG once per pair, with a banned account = ALERT (ban evasion); creative inventory
  takes (summed every 30 s) and switches to creative/spectator (not plugin spectator = /camera) = LOG. A BEDROCK block
  broken in survival = ALERT. Grief: `Grief.container()` filters by material before
  `getState()` (it copied a block entity on every block placed/broken). **Camera** (Items): can't open inventories, and
  `camera.no-clip` (false) cancels moves whose feet/eye end inside an occluding block (spectator x-ray); stuck = lifted out
  the top. Tested: `WatchTest` (index: x-rayer vs cave finds vs branch miner, placed ores, reach, killaura, tagged parts,
  fly, illegal, value spike, grief, /watch, log file, no IP stored), `CameraTest` (items).
- **Index 1.6.16 (Watch fixes)**: the speed limit scales with the MOVEMENT_SPEED attribute (Hermes/Spectre boots,
  Harpy Ring); an item whose item model or every attribute modifier key is in our namespaces (`Watch.ours`) is never
  illegal; no value-spike line for 10 min after a death (picking your drops back up), and spikes say "after opening a chest
  / ender chest" when one was opened in the last 35 s; `/suggest` falls back to the LOGS channel when there's no public
  webhook (one-channel setups: only `logs-webhook-url` + `mirror-public: true` = chat in the staff channel). Tested (`WatchTest`).
  1.6.17: `Discord.logsWarning()`: an empty / invalid `logs-webhook-url` while the public one works (TNT, whispers, grief,
  Watch silently going nowhere) is warned in the console on load, to ops on join and in `/discord status`.
  1.6.18: `/discord` with the bridge off says WHY (`Discord.diagnose()`: config.yml has a YAML error + its line, since
  Bukkit then ignores the whole file; or each URL empty / not https://, shown only up to "/webhooks/"); also in the
  console on load. `cleanUrl` forgives spaces, `<...>` and an upper-case scheme. Tested (`DiagTest`).
  1.6.19: `FaultlineIndex.repairConfig()` (on enable and every `/discord`) replaces what copy-pasting from Discord/browsers
  brings into config.yml (non-breaking spaces, tabs, zero-width chars, BOM, CRLF), keeping the original as `config.yml.broken`.
- **The farm & mobs batch (Raids 1.2.0, Items 1.2.26, Kingdoms 1.2.0, Index 1.6.20)**:
  **Elite mobs + mutations** (`Raids/Elites.java`, `elites:`): NATURAL hostile spawns only (decided a tick later, skipped if
  another plugin tagged it `faultline*`; never in `faultline_void`, never `NEVER` types) and raid waves (`raidRoll` in
  `spawnWave`, never bosses/commanders/captains). ELITE (`chance` 1%, `raid-chance` 6%, tag `faultline_elite`): "★ Elite"
  name, MULTIPLY_SCALAR_1 modifiers `faultlineraids:elite_*` (health x2, damage x1.5, speed x1.15, scale +15%); killed by
  a player = plain drops twice (`plain()`: stackable, no name/enchants/PDC), 3x XP, `bonus-loot` rolls, 4% Goodie Bag
  (`givegoodiebag ... at:`), `index stat <p> elites 1`. Mutations (`mutation-chance` 2%, `raid-mutation-chance` 5%):
  LOOTER ZOMBIE (`faultline_looter`, any Zombie but PigZombie: a hit steals a random backpack stack 9-35, `steal-chance`
  0.3, `max-stacks` 3, never race-lent / Index / Quest Book items; stored Base64 `serializeAsBytes` in entity PDC
  `faultlineraids:looter_stolen`, made persistent; dropped on death, and `release()` on raid end before `e.remove()`),
  BLAZING SKELETON (`faultline_blazing`: Fire Resistance, visual fire, arrows `setFireTicks(200)`, 50% 1-2 blaze powder),
  SPLITTING CREEPER (`faultline_splitter`: explode or killed = 2-3 `faultline_creeper_mini`, scale 0.55, 6 hp, fuse 20,
  radius 1, no drops, never split). `/zraid elite <type>`, `/zraid mutant <looter|blazing|splitter> [elite]`. Index
  entries (enemies) + icons `elite_mob`, `looter_zombie`, `blazing_skeleton`, `splitting_creeper` (`tools/events_assets.py`).
  **Crop seasons** (`Items/CropSeasons.java`, `crop-seasons:`, zone `America/New_York`): `months.<crop>` (wheat, carrots,
  potatoes, beetroots, pumpkins (stem+fruit), melons, berries, sugar_cane, cocoa, cactus, bamboo, flowers); BlockGrowEvent in
  season = `in-season-boost` 35% extra age next tick, off season = `off-season-skip` 25% cancelled; BlockDropItemEvent ripe
  in-season +1 (`harvest-bonus` 25%); Nether Wart and bone meal untouched; `/crops` (Bedrock: a menu); `today` swappable.
  **Mount stats** (`Items/MountStats.java`): a plain STICK (no name/PDC: not the Shipwright's Hammer) right-click on any
  AbstractHorse = speed (MOVEMENT_SPEED x 42.16 b/s), jump (JUMP_STRENGTH through the community height fit), health,
  llama strength x3 slots, owner, 5-star ratings vs the best vanilla horse; cancels the mount; Bedrock: a menu.
  **Death coordinates** (`Items/DeathSpot.java`): player PDC `faultlineitems:last_death` "world;x;y;z;ms"; on respawn (10
  ticks later) only that player gets "You died at X Y Z (dim) · N blocks <way> [Copy] [Again]" (Bedrock: a menu);
  `/lastdeath` (`deathpos`, `deathcoords`). **Discord → game chat** (`Kingdoms/DiscordGateway`, `discord.chat-bridge.*`):
  with `channel-id` set the bot identifies with GUILD_MESSAGES + MESSAGE_CONTENT (`intents()`); MESSAGE_CREATE in that
  channel (not `webhook_id`, not bots: our own logs/chat mirror never echoes) = "[Discord] nick: text" to everyone (mentions
  → @name, custom emoji → :name:, § stripped, `max-length`); close 4014 (intent not enabled) = warning + reconnect without
  it (`noContent`; /stats still works); the gateway now also runs for the bridge alone. `/kingdoms` shows `bridgeStatus`.
  **Daily stats post** (`Index/Daily.java`, `daily-stats:`, `daily.yml`): counts PvP kills, deaths, hostile mob kills,
  play minutes (sessions), diamond/debris ore, Index finds (`unlock` → `found`), boss defeats (`Museum.bossDefeated` after
  its dedupe), achievements; every day at `hour` (9) in `zone` posts the last day as an embed (`Discord.embed`: public, else
  logs): top killer, most deaths, longest playtime, mob slayer, rarest find (fewest players have that entry,
  `howManyFound`), bosses, achievements, server totals; then resets. Nobody played = nothing posted. `/discord daily` =
  post now. Tested: `EliteTest` (raids), `FarmTest` (items), `GatewayTest` (kingdoms), `DailyTest` (index).
- **The ranger batch (Items 1.2.27, Bosses 1.5.10, Index 1.6.21)**: `Items/RangerGear.java` (`ranger-gear:`): 8 accessories
  (`Piece`: id/`/giveaccessory` name/base): Hawkeye Monocle (`monocle`, SPYGLASS; craft G/GYG/E: sneak + drawing a bow or
  crossbow = Slowness IV 8 ticks (FOV zoom) + action bar target name and distance, ray 160), Quickdraw Glove (`quickdraw`;
  1% Skeleton/Stray/Bogged: BOW shots under full draw are sped up as if `force / quickdraw-full-at` (0.75), crit at full),
  Fletcher's Pouch (`pouch`, RABBIT_HIDE; craft LSL/RAR/LLL: 30% `setConsumeItem(false)` + that arrow CREATIVE_ONLY pickup),
  Windrunner Band (`windrunner`; 3% Breezes: velocity x1.2), Ricochet Charm (`ricochet`; VERY rare: 1.5% ELITE
  skeleton-types, 1% Bone Commanders: arrow PDC `faultlineitems:ricochet`; ProjectileHitEvent on a block = a new arrow
  (spawned by type) reflected off the face at 75%, damage/crit/pierce/fire/pickup/bow enchants copied, once), Phantom
  Fletching (`phantom`, FEATHER; 2% Phantoms: +1 pierce), Wolfcaller Whistle (`whistle`, FLINT; craft B/BHB/G: your
  non-sitting tamed wolves within 32 target what your arrows hit), Ranger's Oath Pendant (`oath`, ECHO_SHARD; 3% Evokers:
  with 2 other ranger accessories (Ranger Emblem counts) +4 MAX_HEALTH / +20% MOVEMENT_SPEED modifiers
  `faultlineitems:ranger_oath_*`, every second, removed on quit/disable). Bases are inert (no bundle, bone or emerald).
  Drops only from player kills, never spawner mobs. **Boss books on BOWS**: `Enchants.fits(MELEE)` includes BOW (not
  crossbows); on shoot RangerGear copies the bow's `fenchants` into arrow PDC `faultlineitems:arrow_fenchants` (+
  `arrow_full` when force >= 0.9); hits run `Enchants.applyRanged` (Lifesteal/Frostbite/Venom/Thunderstrike, procs need
  the full draw). **Ranger Emblem +1%** since 1.2.35 (`rangerBonus`; old 0.10 or 0.05 reads 0.01; lore refreshed by `AccessoryStacks`).
  **Unholy Arrows +2.5%** (Bosses `unholyMultiplier`, `unholy-arrow.damage-multiplier` 1.025; old 2.0 reads as it; lore
  refreshed on join, `refreshUnholy`). Index entries + icons (`events_assets.py`, item models too), Bedrock mappings in
  `items.tsv`. Tested: `RangerTest` (items), `UnholyTest` (bosses).
- **Trinkets (Items 1.2.28, Index 1.6.22)**: `Items/TrinketGear.java` (`trinkets:`), 9 accessories (`Piece`: id /
  `/giveaccessory` name / inert base): Bloodthirst Fang (`fang`, FLINT; 8% Ravagers, 1% Vindicators: any kill heals
  `fang-heal` 6), Ironhide Pauldron (`pauldron`, IRON_NUGGET; craft INI/ILI: KNOCKBACK_RESISTANCE +0.15 modifier),
  Gladiator's Crest (`crest`, GOLD_NUGGET; ONLY Diamond Jacob: the Index's `fenchant bossdrop <p> diamond_jacob` hook also
  calls `TrinketGear.bossDrop`, 40% per fighter: ARMOR +1 per other non-spectator player within 10, max 4), Guardian's
  Oath (`guardian`, NAUTILUS_SHELL; craft IGI/GSG/IGI: a player hurt within 8 blocks of a same-kingdom wearer (Kingdoms
  `kingdomOf` by reflection) takes 1% less, no stacking), Miner's Lantern Charm (`lantern`, AMETHYST_SHARD; craft
  GLG/LDL/GLG: mining stone (1.5 s cooldown) = ores within 4 shown 3 s as glowing BlockDisplays only that player sees
  (`setVisibleByDefault(false)` + `showEntity`, tag `faultline_no_bedrock_fx`), Bedrock: WAX_OFF particles; sets player
  metadata `faultline_ore_sense` every second, and the Index Watch turns its x-ray ALERT into a LOG line "(wears a Miner's
  Lantern Charm)"), Green Thumb Ring (`greenthumb`, PRISMARINE_CRYSTALS; craft WBW/BGB/WBW: BlockGrowEvent within 8 of a
  wearer (`thumbs` cached each second) = 15% an extra age next tick), Treasure Sense (`treasure`, COMPASS; 3% Drowned:
  every 2 s the X of any `faultlineships:treasure_map` carried, or a `BURIED_TREASURE` (locateNearestStructure radius 1)
  whose chest is still in the column, within 30 = action bar + chime), Smelter's Glove (`smelter`, LEATHER; craft
  LIL/IBI/LIL: BlockDropItemEvent raw iron/gold/copper stacks 20% -> ingots), Featherfall Charm (`featherfall`, FEATHER;
  craft FFF/FSF/FGF: FALL damage cancelled when fall distance <= 5.5). Modifiers removed on quit/disable. Index entries +
  icons (`events_assets.py`), Bedrock `items.tsv`. Tested (`TrinketTest`).
- **Bug pass (Items 1.2.29, Raids 1.2.1, Ships 1.6.3)**: Ricochet read the BYTE `arrow_full` key as a STRING, so a
  bounce off an enchanted bow threw after spawning its arrow (two arrows, books lost); the bounce now copies
  `arrow_fenchants` (STRING) and `arrow_full` (BYTE) correctly and is spawned by type. Gladiator's Crest only counts
  survival/adventure players who aren't vanished (`TrinketGear.vanished`). Treasure Sense uses `DeathSpot.away` (no "0
  blocks right here"). **Bedrock ping**: Geyser runs on the same box, so `Player#getPing` reads ~0 ms for Bedrock players;
  `Edition.ping(p)` (Items, Ships) asks Geyser's `connectionByUuid(uuid).ping()` by reflection and takes the higher one:
  `/ping` (marks "(Bedrock)") and the Shipwright's Hammer timing use it. Crop seasons' harvest bonus skips the PUMPKIN /
  MELON blocks (placing and re-breaking one was a free extra). Elites' `NEVER` adds Zombified Piglins, Endermen, Guardians
  and Witches (mob farms were farming elite loot). The "Faultline SMP" sidebar's ping is a third-party plugin, not here.
  Tested: `RangerTest`, `TrinketTest`, `FarmTest`, `WhereTest` (items), `EliteTest` (raids), `ShipFixTest`, `PingTest` (fake Geyser).
- **25 more mutants (Raids 1.3.0, Index 1.6.23, Items 1.2.30 = pack hash only)**: `Raids/Mutants.java` (`elites.mutants.*`,
  `elites.disabled-mutants: [ids]`). `Mutants.KINDS` = all 28 (`Kind`: id, tag, name prefix, who fits, sample mob); a mob
  that rolls a mutation (same `mutation-chance` / `raid-mutation-chance`) picks a random enabled one its kind fits
  (`Elites.mutate` → `Mutants.apply`; the 1.2.0 three keep their setup in Elites). Natural spawns: mutations for any
  `Enemy` (phantoms, ghasts, hoglins; never `Slime`/magma cubes) and PATROL spawns; ELITE only for `Monster`. Zombies:
  Plague (poison + hunger, poison cloud on death), Brute (x1.4 scale, KB res, 1.5x hp, launching hits), Bloated (death
  burst, `bloater.radius/damage`, no blocks), Gravecaller (2 Risen babies every 10 s, max 4), Twin (splits once below half:
  copy is a minion, tag `faultline_twin_split`), Troll (Regen II; fire stops it 5 s); Dust Devil (husk: blind), Abyssal
  (drowned: mining fatigue, drags down in water). Skeletons: Sniper (x1.6 arrow speed, x1.5 damage, follow 40), Volley
  (+2 arrows, `launching` guard), Frost (freeze + slow), Hexbolt (+pillagers: levitation + glowing), Phasing (blinks 4-8 when
  a player hits it, 3 s), Cursed (wither skel: Wither II + heals). Creepers: Storm (powered + lightning effect), Magnetic
  (pulls within 7), Stealth (invisible until 5 blocks), Ender (teleports beside its target 7-24 away). Spiders: Weaver
  (5 s cobweb at your feet, only into air, `webs` cleared on disable), Leaping, Broodmother (3-4 cave spiders on death).
  Inferno (blaze/ghast: +2 fireballs), Shrieking (phantom: darkness + weakness, glows), Rampaging (hoglin/zoglin: Speed II,
  charges), Vampiric (melee mobs: heals half the damage). Shot effects ride on the projectile's tags (`SHOT_TAGS`), so
  they work after the shooter dies. Timed ones (`TICKED`) are in a UUID set re-found on `EntitiesLoadEvent` (no scans),
  ticked every 10 ticks. Minions (`faultline_mutant_minion`): no drops, 1 XP, never mutate/Elite. Mutants give no extra
  loot; a player kill = Index stat `mutants` (achievements Mutant Hunter 25, Mutant Slayer 250). `/zraid mutant [kind]
  [mob type] [elite]` (no kind = list). Index: 25 entries (270 total), icons from `tools/mutant_icons.py` (head + mark,
  pulled in by `events_assets.py`). `Mutants.open()` replaces `Block#isPassable` (MockBukkit). Tested (`MutantTest`, `EliteTest`).
- **Accessory balance pass (Items 1.2.31, Index 1.6.24)**: `Items/Balance.java`: `Balance.num(plugin, path, old, new)`
  reads a server config value still equal to its OLD default as the new one (an owner-picked value is kept); `pct()` for
  lore. Golden Ring XP x2 -> x1.5; Discount Card 17.5% -> 10%, drop 10% -> 3%; Life Jelly 2% -> 1% max hp / 2 s
  (`life-jelly.heal-percent`); Shield of the Ocean +10% -> +5% speed; Black Belt loses its -2.5% speed (the Bloody Wolf
  Scarf beat it in every way); Scarf 5% -> 3% damage reduction (+2.5% melee kept); Spelunker's Amulet +2% -> +10% mining;
  Moon Stone 5% -> 2% from Phantoms; Windrunner arrows x1.2 -> x1.08 (arrow damage scales with speed); Ranger's Oath +20%
  -> +10% speed; Bloodthirst Fang 3 -> 2 hearts, only `Enemy` mobs and players, `fang-cooldown-seconds` 3; Ancient Core
  +3 armor/+25% KB/+2 hearts -> +2/+15%/none (`ancient-core.*`). Left alone on purpose: values the owner set (Cleft Horn
  0.5% since 1.2.33, Ranger Emblem 1% since 1.2.35, Guardian's Oath 1%, Featherfall 5 blocks), boss counters, immunity charms, the
  Ankh / Mirror endgame. The three `applyModifier`s and `Gear.modifier` now replace a modifier whose amount changed
  (player attribute modifiers persist in player data: an old +10% would have stuck). `AccessoryStacks.changedOnes`
  (cached 5 s) refreshes every changed accessory's lore. Tested (`BalanceTest`; Trinket/Ranger/Items tests updated).
- **Bug pass (Raids 1.3.1, Items 1.2.34)**: DUPE: an Elite doubled every plain drop, including what it picked up (zombies
  hold any item) and a Looter's stolen stacks; `Elites.onDeath` now counts only drops not similar to its equipment, before
  the stolen loot is added. Sniper arrows: damage already scales with speed, so base damage is `damage / speed` (it was
  x2.4, not x1.5). Weaver webs: any air (`isAir`: CAVE_AIR underground), chunk PDC `faultlineraids:mutant_webs` cleans
  crash leftovers on chunk load, a web broken early drops nothing (free cobwebs), unloaded chunks are never loaded to clean
  one. `Elites.name` keeps a Stealth Creeper's tag hidden when it turns Elite. Magnetic / Ender / Leaping / Rampaging need
  line of sight (`Mutants.sees`; an Ender Creeper teleported into sealed bases). `Mutants.onTransform`
  (EntityTransformEvent: drowning, freezing into strays, curing): the mutation and Elite buffs are re-applied to the new
  mob when it fits, a Looter's loot moves with it (`Elites.moveLoot`) or drops (cured into a villager). Treasure Sense
  looks for buried chests from the ocean floor (`HeightMap.OCEAN_FLOOR`). Tested (`MutantTest`, `EliteTest`, `TrinketTest`).
- **Balloons 1.2.36 (Items, Index 1.6.28)**: knock one down: `Balloons.onSwing` (PlayerAnimationEvent ARM_SWING, so
  Bedrock swings count; the model is displays + a marker, nothing hittable) traces the look ray against the basket+ropes box
  (±1.1, 0..3.6) and the envelope box (±2.4, 3.5..10.2), nearer than `rayTraceBlocks` (`aimed`, `hit` = slab test);
  `hits-to-break` 4 within 3 s of each other (an axe counts 2), owner / `items.balloon.admin` / `anyone-can-break`, not
  while someone flies it; drops its item (colour + fuel) where it stood (`takeDown(b, by, drop=true)`). `/balloon
  [list|remove [#n|all [player]]]` (`listed()` numbers by id): your own nearby one = `pack` into your inventory; others (admin)
  go back to the owner, now or on their next join (`returns` in balloons.yml, `onJoin`); riders are set down first.
  Tested (`BalloonTest`).
- **PvP limits (Items 1.2.37, `Items/PvpLimits.java`, `pvp-limits:`)**: spear LUNGE once every `lunge-cooldown-seconds`
  (5) per player: Paper's `EntityLungeEvent` exists only in the 26.x API, so it's registered by name
  (`Class.forName` + `PluginManager.registerEvent`, cast to `Cancellable`/`EntityEvent`); on cooldown the lunge is
  cancelled (the jab still lands) + action bar countdown. COBWEBS: one per `cobweb-place-cooldown-ms` (250) per player
  (BlockPlaceEvent). Creative/spectator never limited. Tested (`PvpTest`, with a copy of the 26.2 event class in the test sources).
- **Perk swap (Items 1.2.38, Index 1.6.29)**: the two accessories that gave a flat +2 max hearts now give a perk each.
  **Diamond Heart** (`JacobGear`, `diamond-heart.damage-reduction` 0.08): take 8% less from every damage type
  (`onHeartDamage`); `sync()` strips the old +4 MAX_HEALTH modifier (`heartMod`) from anyone who still has it.
  **Ranger's Oath** set bonus (`RangerGear`, `ranger-gear.oath-arrow-bonus` 0.10): +10% arrow damage on hit + keeps
  +10% speed; `oathTick` always removes the old MAX_HEALTH modifier. Tested (`RangerTest`: Oath arrow bonus, Diamond Heart reduction).
- **Ranger's Oath quest (Items 1.2.39, LimboBlackMarket 1.0.3, Index 1.6.30)**: the Oath set bonus gets +1 heart back
  (`ranger-gear.oath-health` 2 = +2 MAX_HEALTH, an old config's 4 reads as 2, on top of +10% arrow damage and +10% speed). New Quest Book quest
  `rangers-oath` ("The Ranger's Oath", EXTREME, one-time, the hardest on the server): 1000 Skeletons/Strays/Bogged, 100
  Evokers, 75 Breezes, 75 Phantoms, 5 Wardens, 3 Withers, 15 different Tier 4+ players; reward = console
  `giveaccessory oath <player>` (`QuestRegistry.giveRangersOath`; FaultlineItems missing = the player is told to ask staff).
  `QuestMenuHolder.QUEST_SLOTS` row 2 is now 20-24. The 3% Evoker drop stays. Tested (`RangerTest`, `OathQuestTest` in `mtest`).
- **Meteors heal, ships lag pass, Bedrock cannons (Items 1.2.40, Ships 1.6.4)**:
  **Meteor terrain** (`meteor.restore-terrain: true`): every block the crater / rock / core changes goes through
  `Meteor.change()` (first original `BlockData` per position in `Strike.before`, also saved as `scar:` in `meteor.yml`);
  `end()` puts them back (`heal`: only where the block is still a meteor material or air, so a player's build in the crater
  stays): 2 min after the claim, when it cools (no obsidian any more; `false` = the old obsidian), on shutdown, and on the
  next start after a crash (`healLeftovers`). No rim fire any more (it spread into forests): flame particles instead. The
  interval is still `every-minutes: 240` (logged on start: "[Meteor] one every N minutes"). Tested (`EventsTest`).
  **Ship lag**: (1) turning = one rotation packet PER BLOCK DISPLAY: now every 2 ticks / 1 degree for players' ships,
  every 4 ticks / 2 degrees for skeleton ships (their displays' teleport duration 5), every 20 ticks with nobody within 64
  (was every tick / 0.5 degrees). (2) `updateDeck()` only lays barriers within `deck-radius` (3.5) of someone on/beside
  the ship (it relaid the WHOLE deck every tick = hundreds of block changes a second); nobody aboard = no barriers; bodies =
  nearby players + the pirates' crew map (no area scan). (3) `arrows()` checks the projectiles in `flying` (added on
  `ProjectileLaunchEvent` + `launchTagged`) instead of scanning the area around every ship every 2 ticks (a ship's
  displays are entities in that area). (4) The **Pirate Invasion comes in waves**: `pirates.invasion.wave-size` 5 escorts at
  a time (0 = all 15 at once, the old way), the next wave when `next-wave-at` (1) are left (`Pirates.nextWave`, around the
  fighters, from the flagship's side; `Invasion.toSpawn/wave/escortsLeft()`); the flagship waits for `escortsLeft()`.
  **Deck clipping**: `carry()` lifts anyone whose feet sank 0.02-0.75 into a deck block back on top
  (`floorTopUnder`, a teleport, at most every 10 ticks per player); the bottom 0.25 of a body doesn't stop the barrier under
  it being placed; `climbAboard` teleports first, then lays the deck. **Bedrock land cannons**: no more fake dispenser; a
  Bedrock-only armor stand (`LandCannons.STAND_TAG`, not a marker: Geyser draws helmets only on real stands) wears paper
  with item model `faultline:land_cannon` = a 3D cannon attachable in `FaultlineShips.mcpack` (`ship_assets.py`
  `land_cannon_cubes`), turned with the cannon (yaw only); hitting it = punch (sneak = pick up), right-clicking with a
  Cannonball fires. Ship cannons were already part of each ship's Bedrock stand-in model. Tested (`DeckTest`, `PirateTest`,
  `ShipEventTest`, `CannonUpgradeTest`).
- **THE DEEP UPDATE (FaultlineDeep 1.0.0, Bosses 1.6.0, Items 1.2.41, Index 1.6.31)**: the Lost Explorer, Swarm, `Below.java`
  and the void world are GONE (Below the Bedrock gets scripted later). The **Kraken** drops the **Mirror..??** to every fighter
  (`kraken.rewards.mirror`). Right-clicking the Mirror (PDC `faultlineitems:lost_mirror`) needs Rocco Vendetta AND Diamond Jacob
  beaten (`FaultlineIndex.defeated(uuid, entry)` by reflection; `faultlinedeep.bypass`): 3 s channel → the abandoned kingdom
  (`journey.kingdom`, `/deep set kingdom`). **Lucki** (no-AI fisherman villager in an oak boat, `journey.lucki`) talks, rows you out
  (fade), points, opens a WHIRLPOOL at `journey.whirlpool` (default 0, sea level, 0); swim into the middle = `send()` to the
  **Dark Ocean** (`faultline_deep`, 0 100 0). In the Dark Ocean the Mirror (5 s) brings you back up. **The world**
  (`DeepGenerator`, pure functions of seed/x/y/z): sea to y 100, floor ~ -50 of black sand (hills, dunes, terraced seamounts,
  canyons, reef rises with coral + kelp, arches, sea stacks, whale falls), the CRUST below it (caves, glow lichen, dripstone,
  vents, crystal gardens, Dark Loot chests) and the ABYSS under that (ridges, hanging cones, basalt pillars, chimneys, abyss
  skeletons, sculk); a flat 150x150 area at 681, -50, -951 with 50+ blocks of water above (the owner's village), border radius
  1050 (`border-radius`). Zones `DeepGenerator.Zone` SUNLIT/CAVES/ABYSS; previews `tools/previews/deep_*.png`, harness in the
  scratchpad (`dtest`). **Creatures** (`DeepMobs`, 20 `Kind`s, tag `faultline_deep_<id>`, non-persistent, a vanilla body made
  invisible + an ItemDisplay passenger `faultline:deep/<id>` + a Bedrock-only stand at the body's middle; passive / neutral /
  aggressive, own abilities; spawner cap 14 near players; vanilla spawns limited to sea life, NO phantoms; guardians and elder
  guardians in the Abyss). Summon items drop from them (Devilfish → Brine Bait 1%, Rift Warper → Umbral Sonar 1%, Jellywing →
  Siren's Comb 1.5%, Lampsquid → Inkjaw Bait 2%, Clam → Glistening Pearl 2% + Shield of the Ocean 1%, Hollow Kin → Mournful
  Shell 1.5%, Fangstalker → Abyssal Lure 1%), Dark Loot Bag 1% (Sunlit 0.4%, Driftback 15%). **Ocean.java**: music on the
  MUSIC category, `faultline:deep.sunken` above y 35 (Theme of the Sunken Sea, 362 s) / `faultline:deep.abyss` below
  (Hadopelagic Pressure, 286 s), steps aside while `FaultlineBosses.hearingBossMusic(uuid)`; dying down there = your drops
  sink and the fish eat them after `death.eaten-after-seconds` (60), respawn at 0 100 0; events every 45-90 min: PRESSURE
  SURGE (hurts below y 20 unless the Abyssal Diving Suit or Conduit Power) and UNDERTOW (a current in the Sunlit Sea).
  **The music is its own Java pack** `FaultlineDeepMusic.zip` (`item-textures.music-url/music-hash`, second UUID in
  `ItemTextureManager.sendMusic`): FaultlineSMP.zip has to stay under 25 MB. Bedrock: `bedrock/FaultlineDeep.mcpack` (models,
  eggs, music) + `faultline_deep_mappings.json` (`/bedrockcheck` knows them), made by
  `python3 tools/deep_assets.py <pack> bedrock --preview tools/previews --music <dir with sunken.ogg/abyss.ogg>`.
  **The bosses** (`DeepBosses.java`, kinds in `Wild.KINDS`, `Swimmer`/`Serpent` = 3D swimming through open water only):
  BRINE SCOURGE (boss, 2400, Kraken music; Charge, Acid Spit, Tooth Spray, Sulphur Bubbles + NEW Brine Geysers, Corroding
  Coil), UMBRAL LEVIATHAN (boss, 2600; Shadow Charge, Grab, Vanish, Shriek + NEW Eclipse Coil, Abyssal Echo), CORALIA (mini 900;
  Thralls, Petrifying Gaze, Eel Lash, Bubbles + NEW Siren Song, Coral Spires), OLD INKJAW (mini 500; Slam, Ink, Grip, Bite + NEW
  Ink Jet, Tentacle Cage), GRANDMAW CLAM (mini 900, open sea floor only (`DeepBosses.openSea` + `floorNear` 24); Shell Up 85%,
  Slam, Pearl Ring, Pearl Shot + NEW Riptide Snap, Brine Bubble; Shield of the Ocean 50%), THE LAMENT (mini 900; Lunge, Hunt,
  Wail, Whispers + NEW Sorrow Tide, Light Eater). Where: Coralia = open sea, Grandmaw = open sea near the floor, Scourge /
  Umbral / Lament = below y 35, Inkjaw anywhere; the Leviathan also fights in the Dark Ocean. `Wild.deepSpawns()`: every 5 min
  each survival player in the Dark Ocean rolls `wild.deep-spawns.chance` 0.001 → one that fits comes. Rewards: the wild
  bags/XP + `darkloot rare <p> <chance>` (bosses 50%, minis 10%) + Dark Loot Bags (3 / 1). Boss form hooks, Index entries,
  /itemsmenu (summon items + summons), enchant book drops (`Enchants.DEFAULT_DROPS`, the Lost Explorer's moved here). NOT in
  the Boss Rush. Models in `tools/wild_assets.py` (`deep_bosses()`, `render_icon`, `deep_boss_icons`; `tools/previews/deep_bosses.png`).
  **Dark Loot** (Items `DarkLoot.java`, `dark-loot:`): chests in `dark-loot.world` roll once on first open (block PDC
  `dark_loot_done`; ones players place are never rolled: `dark_loot_placed` + `placing`), the Dark Loot Bag (paper, model
  `faultline:dark_loot_bag`, PDC `dark_loot_bag`) = one roll: accessories (never the Mirror / Ankh / Abyssal gear), netherite,
  Protection IV and other top books, 12% a boss enchant book, sea treasure; 0.1% a RARE: Abyssal Diving Suit, Elytra, shulker of
  totems, shulker of invisibility potions, a god set. `/darkloot bag|rare|give|roll`. Index: chapter `deep` (20 creatures),
  6 bosses, 6 summon items, the bag, achievements Into the Dark / Tides of Ruin / Abyss Walker. Tested: `DeepTest` (scratch
  `ftest`: world, 20 creatures, Mirror, Lucki's trip, dying, events), `DeepBossTest` (bosses harness), `DarkLootTest` (items).
- **Deep bug pass (Deep 1.0.1, Bosses 1.6.1, Items 1.2.42)**: MUSIC NEVER OVERLAPS. Every boss's music start calls
  `FaultlineBosses.heardMusic(p, kind)` (`MUSIC_HEARD`); `hearingBossMusic(uuid)` = a wild/deep boss lists them as a
  listener, or that other boss is still out (`rushAlive`) and they're in the world where it started. FaultlineDeep's
  `Ocean.music()` (every 2 s) STOPS its own track while that's true and resumes after; it also stops vanilla's underwater /
  game music keys (`Ocean.VANILLA`, its own track shares the MUSIC category) and has 4 blocks of give round y 35 (no flipping
  between the two songs). Bosses' `quietVanilla` (every 2 s) keeps the MUSIC category off for anyone hearing boss music.
  Wild/deep bosses stop their music for listeners who leave (other world or 160+ blocks: `musicTick`). A NEW BOSS's music
  start must call `heardMusic` (and `rushAlive` must know its kind). Other fixes: the Abyssal Diving Suit never protected from
  Pressure Surge (reflection on the package-private AccessoryManager needed `setAccessible`); Lucki's boat goes home when
  a trip ends early (rider quit/died) and drifts back to his spot; Lucki refuses a whirlpool spot that isn't water; Rift
  Warper bolts/blinks only land in sight (no teleporting into sealed bases or other caves); spawner guardians capped at
  `mobs.vanilla.guardian-cap` 3 near a player; no spawning on Peaceful; a deep boss's grab / grip / bubble lets go of a
  player who changed worlds; the Leviathan only deep-spawns for players near the surface (it swims up there); deep spawns
  respect boss cooldowns and only announce a boss that really came; meteors, the Caravan, weather and Skeleton Knight
  patrols never pick the Dark Ocean (`FaultlineItems.surfaceWorld`). Tested: `MusicTest`, `DeepBossTest`, `DeepTest`.
- **Deep bug pass 2 (Deep 1.0.2, Bosses 1.6.2)**: FaultlineDeep had `load: STARTUP`, but Paper refuses to create a world
  then ("Cannot create additional worlds on STARTUP"): the Dark Ocean would never have loaded on the real server. It now
  enables after the worlds (default POSTWORLD) and creates/loads `faultline_deep` itself. RULE: a plugin that creates
  worlds must not be `load: STARTUP`. The generator's block data was set up lazily with no lock (chunks generate on several
  threads: a first chunk could hit a null); now made once under a lock, the volatile `chest` written last. Death drops in
  the Dark Ocean are held where you died (`holdDrops`: items float up in water and drifted off in the minute). No bucketing
  the Gawker/Bloatfin (cod/salmon underneath: out came an invisible fish), no interacting with any creature, the Clam
  (a shulker) doesn't hop away when hurt. Deep boss bolts: homing on top of a player no longer makes NaN, a bolt leaving the
  loaded area is dropped (it would have loaded chunks), every "towards the player" direction goes through `Swimmer.unit`.
- **The sea boss remodel + Infernum Scourge (Bosses 1.6.3, Items 1.2.43 = pack hash, Index 1.6.32, Ships 1.6.5 = WildParts)**:
  all 6 deep boss models redone in `tools/wild_assets.py` (`deep_bosses()`: new painters `aq_scales`, `bone_curve`, `glow_lines`,
  `skin`, `hair`, `ribbed`, `mantle`, `suckers`, `eye_paint`, `cracks`, `arc_boxes`). The BRINE SCOURGE looks like Calamity's
  Aquatic Scourge: teal diamond scales with navy seams, one curved bone spike per side per segment, a dark tail point, and two
  crescent MANDIBLES as their own Java parts (`scourge_mandible` / `scourge_mandible_r`, hinge (0.55, 0, ∓1.0), opened by
  `aMand`/`wantMand`) + a Bedrock-only `scourge_head_b` (mandibles as bones `mand_l`/`mand_r`; `scourge_head` is java_only).
  Its fight follows Infernum's (https://infernummod.wiki.gg/wiki/Aquatic_Scourge): phase 1 is a fixed cycle (`CYCLE`) PULSE
  (acid spreads each second + green pulse), RUBBLE (5 lunges, acid trail, ramming rock = 1 s stun + rubble fan), BREATH
  (sharp turns spitting acid, rubble falls on green lines), RUBBLE, SPIN (toxic bubbles); phase 2 (`phaseAt` 0.6; Infernum's
  phase 2 isn't documented) = the same, harder; phase 3 at 25%: ASCEND to the surface, a storm (player weather), the water's
  acidity climbs exponentially (`final-acidity` 0.003 × 1.045^s, only the air is safe), FINAL = FRENZY, ACID_RAIN x2, TYPHOON.
  Sulphuric Poisoning per player (action bar; full = 3 unblockable/s, stays full until a fresh blue bubble or air brings it
  down; bubbles rise from below to help). Anyone above the water in phases 1-2 = ENRAGED (no damage taken, +50% dealt;
  cleared when phase 3 starts). Death: the corpse dissolves. `Wild.phaseAt(int)` is a new per-boss hook (default
  phase2-at / phase3-at). `Wild.Boss.tick` runs a copy of `fx` (an effect starting another one threw
  ConcurrentModificationException). Deep boss bolts hit a player at most once every 8 ticks (`Swimmer.boltHit`: a point-blank
  volley landed all at once). Tested (`DeepBossTest`: the new cycle, enrage, poisoning, the final phase).
- **The Bubble + ruins (Deep 1.1.0)**: `Town.java` puts a glass DOME over the build area (centre 681, -951, ground top y -50;
  ellipsoid radius 72 across, 54 high; glass + light blue/cyan glass, dark prismarine ribs every 22.5 degrees, sea-lantern
  bands and crown). Inside there's NO water: a block is air only when all 6 neighbours are inside the ellipsoid, so no air
  ever touches the sea (`TownPreview` checks 0 leaks). Four gatehouses (`GATES`: E/W on the avenue z -943, N/S on x 681)
  have 3 dark oak doors in their outer face (water never flows into a door), a lit path outside. Inside: an abandoned town
  of 61 buildings (`LOTS`, a fixed layout packed along the streets once: houses, townhouses, blacksmiths, bakeries, general
  stores, taverns, libraries, apothecaries, collapsed ruins; 6 palettes; timber frames, windows (some broken / webbed),
  shutters, awnings, gable roofs, chimneys, full interiors), a plaza (fountain, market stalls, clock tower with a bell),
  lamp posts, and THE PLOT: 50 x 50 smooth stone, x 656..705, z -1001..-952, top at y -50, chiseled border, kept empty for
  the Black Market. `/deep town [player]` goes there. Town chests are Dark Loot chests but only 30% of them (the rest are
  empty barrels). In the bubble (`Town.inside`) Pressure Surge doesn't hurt and dying drops your things normally.
  `Ruins.java`: one ruin per 176-block cell of the Sunlit Sea (50%: ruined house, tower, temple colonnade, broken gate) and
  per 200-block cell of the Abyss (45%: blackstone shrine with soul lanterns, deepslate tower/house), waterlogged, many with
  a Dark Loot chest; never near the arrival point, the build area or a blue hole. Both are drawn by `Paint` (one structure
  drawn whole per chunk it touches, clipped; randomness from world position; `Paint.bd` caches block states, turns them
  with `BlockData.rotate`, and falls back to the plain block if a state is invalid, so a bad name can't break generation).
  NOTE 26.x: `chain` is `iron_chain`. Already-generated chunks don't change: delete the `faultline_deep` world folder (server
  stopped) to get the Bubble and the ruins. Previews: `tools/previews/town_*.png`, `ruins_all.png` (scratch harness `dtest`, `TownPreview`).
  Tested (`DeepTest`: bubble rules, layout vs plot/dome).
- **Coralia = Cala Maria (Bosses 1.6.4, Items 1.2.44 = pack hash, Index 1.6.33, Ships 1.6.6 = WildParts)**: remodelled after
  Cuphead's Cala Maria (`coralia()` in `tools/wild_assets.py`, painters `toon`, `curl`, `button`, `shell_paint`, `fish_tail`,
  `snake_paint`, `leaf_paint`): lavender skin, purple bob with a row of octopus-tentacle curls (pink suckers) and two button
  buns, mint eyes under green eyeshadow, lashes, angry brows, pink lips, blue scallop-shell top, scars, a green tail with her
  skin in scallops over it. Phase 3 she becomes her MEDUSA form: `onPhase(3)` swaps torso/head/arms to `coralia_*_medusa`
  (green skin, snake nest with 5 heads + a big rearing one with fangs and a forked tongue, yellow slit eyes, a fanged grin,
  leafy top, claws) through the new `Wild.Part.swap(model)` (changes the Java display and the Bedrock stand's helmet). The
  head is ppb 32 (eyes need the pixels). No outlines on `toon`: `rounded()` overlaps two boxes and an outline would cross
  the face. Tested (`DeepBossTest`: the Medusa swap).
- **The Black Market + the Pit (Deep 1.2.0)**: `Market.java` builds the Black Market on the Bubble's plot (the plot is no
  longer empty): a gothic hall of blackstone x 663..698, z -995..-962 (front faces the town, south), buttresses, 4 turrets
  with spires, purple lancets, a steep deepslate roof (ridge north-south), a crimson double door (x 680-681) under a
  pointed arch, and THE EYE in the front gable (almond, bloodshot white, purple iris, slit pupil, a crying obsidian /
  shroomlight panel behind it). Forecourt: iron fence with a gate, skull posts, soul-lantern posts, two hooded statues.
  Inside (dark): timber trusses every 6 z with soul-lantern chandeliers on chains, a checker floor, a red runner; THE QUEUE
  (x 665..678, z -986..-965) of chain stanchions on red carpet snaking to the service window at x 676-678; THE DESK
  (z -989, x 665..692, gate at 693) with a bell, candles, heads, a lectern and a stool behind; THE TIER WALL (z -994,
  x 672..689): 8 columns for tiers 1-8, two EMPTY shulker boxes each (white, light gray, yellow, lime, cyan, blue, purple,
  black), a candle and banner per tier, a dragon head over it, bookshelves either side; vaults, an ender chest, barrels;
  the east side: 6 glass cases of heads, a tier bar chart, tables. THE LIFT (`Elevator.java`): car x 695..697, z -980..-978,
  buttons `Market.UP_BUTTON` (697, -48, -979) / `DOWN_BUTTON` (697, -59, -979); everyone in the car rides (2.5 s, Darkness,
  chain sounds) to the other floor, same x/z, 11 blocks; an iron cage, rope and pulley above it. THE PIT under the plot:
  air x 661..693, z -996..-961, y -60..-52 (floor top -61), a fenced pit (x 667..687, z -990..-967) with an emblem, gates on
  4 sides, two rows of seats round it, a throne (north), cages, podiums, basalt pillars, banners, shroomlights. Already-made
  chunks: delete `r.1.-2.mca` (+ entities/poi) in `faultline_deep`. Previews `tools/previews/market_*.png`.
  Tested (`DeepTest`: the lift down, up, a press mid-ride, standing outside; `TownPreview`: no water touches the Pit).
- **Deep 1.2.1 (bug pass)**: the Pit and the lift's lower car are under the Bubble's floor, so `Town.inside` missed them:
  Pressure Surge hurt players fighting in the Pit and their drops were "eaten". `Market.dry(x, y, z)` (Bubble + Pit + lower
  car) is what Ocean checks now. Dying somewhere dry respawns you in front of the Black Market (`Town.plotSpawn`), not at
  the surface entry. `MarketGuard`: without `faultlinedeep.market` (op) nobody breaks the dome's shell or a gatehouse (one
  hole floods the whole town), and in the plot / Pit / lift nobody breaks, places, empties buckets or uses anything but
  doors, buttons, gates, the bell, the lectern and the ender chest (the tier wall's shulker boxes are safe); explosions
  and pistons skip all of it; `market.protect` (true). Tested (`DeepTest`).
- **Deep creatures v2 (Deep 1.3.0, Items 1.2.45 = pack hash)**: all 20 creatures remodelled in `tools/deep_assets.py`
  (painters `fish`, `finp`, `spotted`; helpers `eyes`, `pair`, `side_bone`, `staircase`; `shark()` for the three sharks)
  and every one has named moving BONES with looping animations: tails, fins, wings, jaws, the clam's lid, arms,
  tentacles, legs, claws, eye stalks, kelp, a lure, a hem. Bedrock plays them in `FaultlineDeep.mcpack`. Java: each bone
  is its own model `faultline:deep/<id>__<bone>` (exported with its pivot at the origin; the body is `deep/<id>`), one
  ItemDisplay per bone riding the body (`Beast.parts`, `bones`), posed every 2 ticks by `DeepMobs.pose` from
  `DeepParts.java` (WRITTEN by deep_assets.py: bones + pivots + the same anim numbers, Bedrock axes/units; `animate()` maps
  them: rot (x, y, z) -> rotZ(-x) rotY(y) rotX(-z), pos px -> (-z, y, -x)/16; `half` = jaws/lids that only open and shut,
  `wild_assets.bedrock_anim` honours `part.half`; "body" = whole-creature motion about `part.pivots["body"]`, which
  `bedrock_geo` now uses as the root pivot). Tails beat faster while it swims; jaws/lids open wider when angry. FIXED: the
  model used to follow the body's own pitch (squids report odd rotations): jellies and squids lay on their sides. Heading
  now comes from the velocity, eased; `UPRIGHT` kinds (bells, floaters, the clam, ghosts, crawlers) never pitch. Updates
  every 2 ticks only with a player within 48, else once a second. Tested (`DeepTest`: every creature's parts).
- **The Wardrobe + suit/Vitality changes (Items 1.2.46, Cosmetics 1.1.4, Index 1.6.34, Deep 1.3.1)**: `/accessories`
  (alias `/wardrobe`, and `/cosmetics` on Java; `/cosmetics all` = the old list, `open-wardrobe: false` turns that off) is
  `Items/Wardrobe.java`: one 6-row menu with a custom background (`tools/gui_assets.py`: font `faultline:gui`, a -8 space
  U+F801 + one 176x222 glyph per tab U+F810+tab, ascent 13; invisible filler model `faultline:gui/blank` with a hidden
  tooltip; `wardrobe.custom-background`). Col 0 tabs (Accessories, Hat, Neck, Back, Body; row 5 take every cosmetic off),
  col 1 the list (the 3 accessory slots = `AccessoryGuiHolder.SLOTS` {1, 10, 19}, or that slot's cosmetics, owned first),
  col 2 scroll, col 3 your real armour (put on / take off; Curse of Binding respected; `fits()` = equippable component,
  else vanilla's slot), cols 4-7 the black preview (front col 5, back col 7: hat/body/back cosmetics over the armour, your
  head), col 8 eye (hide all cosmetics without taking them off: `Data.hidden`, Renderer uses `shown()`), seasonal shop,
  help. `Wardrobe.Menu extends AccessoryGuiHolder`; only the Accessories tab holds the slots (`holdsAccessories`, `saved`:
  switching tabs / the shop saves them out first, `hasEquipped` reads the menu only while `live()`). Shift-click puts an
  accessory in a free slot or armour on. Cosmetics are reached by reflection through `FaultlineCosmetics.wardrobe*` (public
  static). Bedrock: plain title + glass panes. **Abyssal Diving Suit**: only being hit BY A PLAYER switches it off now
  (`diving.suit.off-when-mobs-hit` / `off-when-attacking`, both false; the old `combat-includes-monsters` key is ignored),
  and it can be worn as a CHESTPLATE (equippable CHEST, added to old suits by `AccessoryStacks.refresh`; `wearsSuit` =
  accessory or chestplate; Deep's Pressure Surge checks the chestplate too). **Vitality I/II = Regeneration I/II** (ambient,
  topped up only when under 1.5 s left so the heal timer runs normally; never cuts a stronger potion; the old MAX_HEALTH
  modifier is always removed). Tested: `WardrobeTest` (items), `WardrobeCosTest` (Items + Cosmetics, scratch `wtest`),
  `NerfTest`, `BatchTest`.
- **THE SULPHUR SEA (Deep 1.4.0, Bosses 1.6.5, Items 1.2.47, Index 1.6.35, Ships 1.6.7 = WildParts)**: `Deep/Sulphur.java`, an
  acid region of the Dark Ocean round `SX, SZ` = -520, 480 (radius 230 + a 70-block eased, wobbling edge; `weight()`),
  after Calamity's Sulphurous Sea. Its noise (`Noise.sulphur`, `sulphurEdge`) is made LAST in the Noise constructor, so
  every other feature keeps its shape (RULE: append new noise at the end). `upperFloor` blends to `Sulphur.floor`:
  basins ~66, shelves, and ISLANDS breaking the surface up to ~114 (13% of the region). Columns there: `Zone.SULPHUR`
  (above the floor), biome SWAMP (murky green water; `DeepBosses.sulphur(l)` reads it), no caves within 14 of the sea
  (water would spill out of island caves), no chimneys / sea stacks / ruins / arches / whale falls / spires near it.
  Blocks: olive terracotta, mud, sulphur crusts (yellow terracotta + ochre froglights), dead coral reef, toxic kelp,
  slime, acid vents (magma + bubble columns), lily pads in the shallows; islands: mud beaches, moss, dead bushes.
  Structures (`Sulphur.paint`, drawn per chunk like Ruins): SULPHUR COLUMNS (banded spires out of the sea, verdant froglight
  veins), RUSTED SHIPWRECKS (oxidised copper hull, mast, a Dark Loot chest), GIANT RIBCAGES (bone ribs + a skull with
  glowing sockets), ACIDWOOD TREES (dead dark oak, mangrove roots, pale hanging moss), FUMAROLES (tuff cones over a
  signal campfire on hay), ACID POOLS (only where the whole rim stands as high as the water), and THE SULPHUR WORKS at
  `WORKS_X/Z` (a stilted rotting platform: shack, rusted tank, crane with a chain and anvil, rails). `put()` makes
  anything at or under y 100 wet and turns "water" above the sea into air (a ribcage skull on an island leaked).
  Previews: `tools/previews/sulphur_*.png` (scratch `dtest` `SulphurPreview`: 0 spills). `/deep sulphur [player]`.
  `Ocean.sulphur()`: its water poisons you (every 2 s) unless FaultlineItems' diving tier >= `sulphur.safe-diving-tier` 3
  (Abyssal Diving Gear / the Suit); a title the first time you enter. Already-generated chunks there don't change.
  **20 acid creatures** (`DeepMobs`, zone SULPHUR; models in `tools/deep_assets.py` `SULPHUR_MOBS`, all with bones and
  animations): Acid Eel (acid trail), Trasher (croc, lunges at the shore/boats), Radiator (burn aura), Flak Crab (acid flak
  snowballs tagged `ACID_TAG`, front shell -60%), Nuclear Toad (hurt = blows up a second later, no blocks), Gamma Slime
  (SLIME size 2 set before attributes; poison puddles; no split: `onSplit`), Sulphur Skater (frog kept on the surface:
  `skate()`), Acid Jelly, Orthocera (jets + acid ink), Trilobite (silverfish: `onBlock` stops it hiding in stone; curls up
  -80%), Skyfin (phantom, `setShouldBurnInDay(false)`), Sulphur Leech (latches on and drinks: `latchTick`), Bog Lurker
  (a disguised stump: `DISGUISED`, wakes within 4.5), Corrosion Shark (wears armour down), Sulphur Urchin (shulker; stings,
  fires spine arrows), Crablings (swarms of 3-5), Bloatgut (acid gas), Sulphur Moth (bat), Hazard Turtle (thorns 30%, rams),
  Sludge Snail (slime trail clouds, arrows bounce). Habitats: `LAND`, `AIR`, `FLOOR` sets; the spawner tries an island spot
  (`landSpot`, `pickLand`) `mobs.sulphur.land-share` 0.4 of the time in the Sulphur Sea. FIXED: `onVanillaSpawn` cancelled
  our own phantoms (any plugin phantom): `spawning` flag around our spawn. Brine Bait now drops from Trashers 3%, Corrosion
  Sharks 4%, Acid Eels 1% (and Devilfish 1%). Index: 20 entries (chapter deep), achievement `acid_bath` (15 of them);
  `into_the_dark` asked for 25 of a 20-entry list (impossible): it lists all 40 now. /itemsmenu has the 40 eggs.
  **The Brine Scourge** lives ONLY in the Sulphur Sea now (`whyNot`: biome SWAMP). Phases 1-2 unchanged. NEW PHASE 3 at 30%
  (`phase3-at` 0.3; the old surface ascent / rising acidity are gone): MOLT (4 s, untouchable: `husk()` leaves dark copies of
  every part that sink and shrink for 15 s; the rig swaps to `scourge_*_molt`: raw red flesh with lime veins, spikes snapped
  to stubs) -> faster (x1.25), takes x1.15 (`molt-damage-taken`), never enraged; sulphur storm (`stormTick`: acid drops
  above the water). Cycle `FINAL`: SPINES (fans of spine bolts; a spine hitting rock = a pylon: `pylon()`, 12 s, burns within
  2.4, pairs within 12 joined by beams: `pylonTick`, max 8), BREACH (dives under you, then free flight with gravity through
  the air, glides over islands, lobs acid, slam shockwave 7, back into water: `openWater`), GEYSERS (rings on the floor
  under everyone + 3 more, then a column to the surface + 6: throws you up), CLOUDS (5 clouds rolling along the surface /
  island tops toward a player; eyes under water = safe), BREACH, MAELSTROM (tightening spiral, pull in + down, acid heart).
  Once below 10% (`coil-at`): COIL (rings the group 6 s, squeeze 3/s; `coil-break-share` 6% of max hp in hits frees them,
  else a 16 crush). Moves `moves.spine/pylon/beam/breach/breach-slam/geyser/cloud/maelstrom/coil-squeeze/coil-crush`.
  `withY()` helper (Bukkit's `Location.setY` returns void). **The Umbral Leviathan** remodel (`umbral()` in wild_assets,
  after Below Zero's Shadow Leviathan): stepped wedge head rising to a crest, 3 red eyes a side, hooked black claws
  (`tube()` = continuous curved limbs of small cubes), a cyan rib-comb under the belly, black leg-spikes raking back on
  every segment (bones `legs_l/r`), red dots down the back, a flat finned tail with a red tip. Tested: `DeepBossTest`
  (summon only in SWAMP, the molt swap, more damage, never enraged, coil break, pylon beams), `WildTest`, `MusicTest`,
  `StuckTest`, `DeepTest` (40 creatures, toad, leech, trilobite, urchin, snail, acid water + diving tier), `TownPreview`.
- **Acid Rain (Deep 1.4.1, Items 1.2.48 = music hash)**: in the Sulphur Sea (`Ocean.inSulphur`) the music is
  `faultline:deep.acid` (Calamity's "Corrosion - Theme of the Acid Rain", 105 s, `music.acid-seconds`) instead of the depth
  tracks; boss music still wins. It's in `FaultlineDeepMusic.zip` (`sounds/deep/acid.ogg`, new `music-hash`) and the Bedrock
  `FaultlineDeep.mcpack` (`deep_assets.py --music` reads sunken/abyss/acid.ogg). It always rains there
  (`sulphur.always-raining`): per-player `setPlayerWeather(DOWNFALL)` re-applied every 2 s, reset on leaving / quitting /
  changing worlds, plus GREEN RAIN particles (lime/yellow concrete-powder falling dust + green dust,
  `sulphur.green-rain-particles` 40, every 4 ticks, not under a roof). Tested (`DeepTest`).
- **The Acid Rain batch (Deep 1.5.0, Bosses 1.6.6, Items 1.2.49 = pack hash + eggs, Index 1.6.36)**:
  **Sea level y 300** (`DeepGenerator.SEA` 100 -> 300; the owner asked for 350, but the world stops at y 319 and Geyser can't
  show anything above it, so 300). Terrain below is unchanged: the Sunlit Sea floor stays ~46, so ~250 blocks of open water;
  you arrive at 0 300 0. The Sulphur Sea is relative to SEA (`Sulphur.floor`: basins SEA-34, islands capped SEA+9, columns
  SEA+6..18, all under y 319): it rises on sheer cliffs from the deep floor to the surface (the region's crust fills up to
  ~266, so its chunks cost ~45 ms). Already-generated chunks don't change: DELETE the `faultline_deep` world folder (server
  stopped) to get the new sea. Zone / music / pressure lines (y 35, y 20) are unchanged.
  **Tail glitch**: deep creatures' bone anims were sampled every 2 ticks with interpolation 3 (overlapping poses) and the
  tail swing grew to 2.2x while swimming (60 degrees, bending off the body). Now each `Beast` has its own `clock` (runs up to
  1.8x faster while swimming: faster beats, never wider; amp max 1.25), interpolation = the real gap between poses, and no
  anim faster than 0.8 s (`DeepMobs.animate`).
  **Acid mobs detailed**: `tools/deep_assets.py` `_detailed()` doubles their texture resolution (ppb 32) and adds gills,
  barnacles, rust, drips, claws, spines, glowing veins (`crust`, `rusty`, `slick`, `into(p, bone)`, `drips`, `barnacles`).
  **The Acid Rain** (`Deep/AcidRain.java`, `acid-rain:`): every `check-minutes` 5, if anyone is in or near the Sulphur Sea
  (`generator.sulphur` > `edge-weight` 0.15), `chance` 0.005 it starts for `minutes` 6: boss bar, thunder, green rain x3
  (`Ocean.greenRain`), out in the open without a helmet = poison (a helmet takes `helmet-wear` instead). Its 5 creatures
  (`DeepMobs.RAIN`, weight 0 so the normal spawner never picks them, spawned by `spawnNear` every `spawn-seconds` up to
  `cap-per-player` 6): Sludge Shambler (DROWNED, sludge globs `GLOB_TAG`), Rustbones (SKELETON with a bow, poison II arrows
  `onShoot`), Acid Mite (ENDERMITE, packs), Storm Wraith (VEX, acid downpour), Bile Mauler (DROWNED x1.9, charges, armour wear
  `wearArmor`). After `goblin-after-seconds` 90: **GRUBNASH THE ACID GOBLIN** (kind `goblin`, VINDICATOR, 500 hp, own bar):
  Acid Flasks (`FLASK_TAG` pools), Scrap Bombs (`BOMB_TAG`, 1.5 s, 10 dmg r 3.6, no blocks), Goblin Leap (slam 9), Call the
  Mites; frenzy below 50% (Speed II, faster). Drops emeralds/gold/TNT, `darkloot bag 2`, 10% `darkloot rare`, 300 XP, Index stat
  `acid_goblins`, achievement `acid_rain_survivor`. The rain ending melts its creatures (a living goblin runs off, no loot).
  `/deep acidrain [start|stop|goblin]`. Index: 5 entries (deep) + Grubnash (bosses); eggs in /itemsmenu (`deep egg <id>`).
  **Lucki is Swarm** (`Swarm.java`): when the rider drops into the whirlpool he laughs, a puff of ink, and Swarm stands in his
  boat (the old `swarm_*` rig, still in the pack, posed like renderRig; Bedrock: a black armor stand with a wither skull),
  points and talks (`Journey.SWARM_LINES`) while the rider is carried round and down the funnel (`reveal`, ~12 s), then sent.
  Lucki is hidden meanwhile and back at the dock after. **The whirlpool** (`Vortex.java`): a real funnel, FAKE air sent with
  `sendMultiBlockChange` to everyone within 96 (the world never changes: nothing floods, nothing to restore after a crash):
  opens over 3-4 s to `journey.whirlpool-radius` 9 / `whirlpool-depth` 16 (or the floor), spray spirals down the walls, foam rim,
  mist, a dark eye; players there slide round and down into the eye (= sent); closes at the end.
  **Sea boss AI** (`DeepBosses.Swimmer`): every move goes through `clear(a, b, r)` (water every half block along the way; before,
  only the end was checked, so fast moves skipped through thin walls), `step()`. `swimTo` looks ahead (`bestDir`: 60 directions,
  the open one leading most toward the goal, sticks with the side it picked), plans an A* path over 2-block cells (`plan`,
  1800 nodes, 48 blocks) when it hasn't got closer in 50 ticks or hasn't moved in 2 s, follows it (skipping to the furthest
  clear waypoint), and only as a last resort `unstick()`s (ink, reappears in open water near the goal). `circle()` never picks an
  orbit spot inside rock or out of sight (`sight()`: a block walk, MockBukkit has no ray tracing). Serpents lay their bodies
  ALONG the head's trail (`Serpent.follow`), so segments never cut through rock at bends. Vanish only reappears in sight
  (`seen`), the ambush / molt / clam slam stop at rock.
  **Scourge bubbles**: every `air-bubble.every-seconds` 20 giant air bubbles (`wild/air_bubble`, translucent, made by
  deep_assets.py `bubble()`) rise near up to 4 fighters for 12 s: inside = air refills + poison drains. Every
  `pink-bubble.every-seconds` 30 a pink one (`wild/pink_bubble` + an invisible slime hitbox tagged `Scourge.PINK_TAG`,
  `Wild.onHurt` -> `pinkHit`): hit it = it bursts and the Scourge takes `pink-bubble.damage` 150 (even enraged/molting).
  Tested: `DeepTest` (ftest: 46 kinds, acid zone at the new height, funnel, Swarm, Acid Rain + goblin), `DeepBossTest` (bubbles,
  no phasing through a wall, A* round it, it gets to the far side), `WildTest`, `MusicTest`, `StuckTest`, `AchievementTest`,
  `SulphurPreview` (0 spills), `TownPreview` (0 leaks).
- **Bug pass (Deep 1.5.1, Bosses 1.6.7)**: the sea bosses' pathing was too costly: A* now tests each 2-block cell and each
  half-way point ONCE (cached; both ends already have room, so the middle is all an edge needs), 1200 nodes, at most every 3 s;
  `bestDir` sorts its 60 directions by score and stops at the first open one (it tested all 60 every blocked tick); the serpent
  trail is walked with an iterator (LinkedList.get(i) made it quadratic every tick). Scourge bubbles no longer leak their
  cleanup / pink-bubble entries over a long fight. The goblin's acid flask cloud lost its Harming effect (a cloud reapplies it
  every second: 3 hearts a second). An egg-spawned goblin dying no longer drops the event goblin's boss bar
  (`AcidRain.goblinDied(uuid)`); turning `acid-rain.enabled` off mid-event stops it. Bedrock sees Swarm's name (on its stand).
  The whirlpool resends its fake funnel only when the shape changes, to new viewers, or every 2 s (it was every 5 ticks).
- **Lag + music pass (Deep 1.5.2, Items 1.2.50, Index 1.6.37)**: **Pack hashes are automatic** (`Items/PackHash.java`,
  `item-textures.auto-hash` true, `auto-hash-minutes` 10): the plugin downloads each pack url off the main thread at startup,
  SHA-1s it and re-checks with an ETag request (304 = nothing downloaded); packs are sent with the REAL hash and a config hash
  that disagrees is ignored with a warning (a stale `music-hash` made games reject the whole music pack = no Dark Ocean
  music). The music pack's status is logged too ("(Dark Ocean music pack)"). **Dark Ocean creature LOD** (`DeepMobs.pose`):
  every bone pose is a packet to everyone tracking it, so the update rate depends on the nearest player: < 24 blocks every 2
  ticks, < 48 every 4, < 80 every 10, else 40 (interpolation = the gap); the Bedrock stand-ins move every 2 ticks only while a
  Bedrock player is in the Dark Ocean (`bedrockHere`, else every 40). `mobs.cap` default 14 -> 10. **Generator**: no caves in
  the raised Sulphur plateau above y 70 (Sulphur chunks 45 -> 30 ms). **Items**: Skeleton Knight dawn check walks the knights it
  spawned (`Creatures.knights`) instead of scanning every entity in every world every 10 s. **Index**: the inventory scan reads
  items' PDC through Paper's read-only view (`ItemStack#getPersistentDataContainer`, no meta copy), every 5 s (was 2).
- **The dark + 20 more creatures (Deep 1.6.0, Bosses 1.6.8, Items 1.2.51, Index 1.6.38)**: **THE ABYSS IS PITCH BLACK**
  (`Ocean.dark()`, every second, `darkness:` in Deep's config, zones ABYSS + CAVES; never the Pit/lift, `Market.dry`): hidden
  Darkness (ambient, no particles: `Ocean.ours`; it also cancels the client's brightness slider; a Lampsquid's / Warden's own
  Darkness is left alone), every Night Vision removed, player metadata `faultline_abyss_dark` (Items' Abyssal Diving Gear and
  Mining Helmet hold off their Night Vision while it's set). Light down there: a Lantern of Souls held (PDC
  `faultlineitems:gear=lantern_of_souls`), a Glowgrub or Dumbo Octopus within 6-7 blocks (`glowLit`, Ocean ticks), glowing
  creatures (`DeepMobs.GLOW`: display brightness 15; `DIM` = 4, faint shapes), light blocks (new abyss chunks: shroomlight on
  1 hanging cone in 12, was 1 in 3). **20 new creatures** (models in `tools/deep_assets.py` `NEW_SUNLIT`/`NEW_ABYSS`, ppb 32, bones
  + anims): Sunlit: Sailfin Marlin (charges spear first when hit), Manta Glider (passive, its wake = Dolphin's Grace + Water
  Breathing, max 2), Leafy Seadragon (vanishes in leaves when hit), Pearl Seahorse (0.5% Heart of the Sea), Hammerjaw (ram:
  slow + nausea), Razorcuda (packs of 3, bites bleed = Wither), Stingray (buried, `FLOOR`; swim over = barb, Poison II), Mirrorfin
  (hurt = blinding flash), Kelp Strangler (rooted, AI off; pulls you in from 7), Sea Siren (song: nausea + drawn in, hit her to
  break it; 3% Siren's Comb). Abyss: Gulper Eel, Giant Isopod (rolls up like the trilobite), Ghost Shark (display view range 0.16:
  only seen within ~10 blocks), Vampire Squid (drains 2/s while angry), Dumbo Octopus, Black Swallower (bite eats one of your
  foods), Chainlight (stinging chain of bells), Viperfang, Slime Hag (slime: Slowness III + blind), Abyss Watcher (gaze: 5 + slow +
  fatigue + Darkness, line of sight `DeepMobs.sees` = block walk; the model turns to face you, `Beast.lookAt`). Index: 20 entries,
  achievements Eye to Eye + Sunless Sea, into_the_dark lists all 65; /itemsmenu eggs. **Acid mobs, detail pass 2**
  (`_m_<id>` in deep_assets.py over the 1.5.0 pass): snouts, teeth rows, joints, segment rings, ridges, glowing veins.
  **Brine Scourge fixes**: the TAIL WAS DETACHED on every serpent (Scourge, Umbral, Lament): the chain has one more point than
  there are segments and the tail sat on that spare point, one whole gap behind the last segment; now it hangs off the last
  segment's joint (`Serpent.pose`), and gaps taper exactly like the segments (`gap * k * (1 - taper * i)`; they tapered half as
  fast, so holes opened down the body). Faster (`scourge.speed-mult` 1.35 on every move, idle `speed` 0.6, an old 0.45 reads as
  0.6), between moves it keeps swimming loops UNDER the surface (`wetTarget`: never aims at an island or the air), and out of the
  water it drops/slithers back in (`regainWater`; a breach that lands on an island ends in open water). Wild bosses vanishing
  mid-fight: (1) any error in a move removed the whole boss (`Wild.tick` catch): now `Boss.tick` ends just that move and logs
  it ("error in move N"), and only 100 errors in a row remove it; (2) a big display is culled by a 0x0 box at its origin, so
  segments blinked out whenever their origin left the screen: every `Wild.Part` display gets `setDisplayWidth/Height(max(4, 7k))`.
  Tested: `DeepTest` (66 creatures, the new abilities, the dark, lantern, Dumbo), `DeepBossTest` (tail joint, speed, a broken
  move, back into the sea), `WildTest`, `StuckTest`, `MusicTest`, `OceanTest`, `AchievementTest`, `MuseumTest`, `NerfTest`.
- **Lifesteal nerf + 9 new boss enchants (Items 1.2.52, Index 1.6.39)**: LIFESTEAL against PLAYERS heals only on every 5th hit
  you land on players (`Enchants.pvpHits`, `enchants.lifesteal.pvp-every-hits` 5, action bar "Lifesteal n/5"; mobs still heal
  every hit; bows count too). The procs are one method now (`Enchants.procs`, melee + arrows). New (`DEFS`, Kinds LEGS +
  HELMET added): EXECUTIONER I-II (weapons + bows: +12%/lvl below 30% health), CLEAVE I-II (melee only, charged: 25%/lvl of
  the hit to everything within 2.5 of the target; skips you, your pets, armor stands and INVISIBLE entities = boss hitboxes;
  `cutting` guard so splashes / bleed / thorns never proc), BLEED I-II (weapons + bows: 12%/lvl, 1 a second for 3+lvl s, from
  the cutter), ARROWGUARD I-II (chestplates: -10%/lvl projectiles), THORNHIDE I-II (leggings: 10%/lvl of melee back),
  SWIFTSTRIDE I-II (boots: MOVEMENT_SPEED modifier `faultlineitems:swiftstride` +5%/lvl, refreshed every second, removed on
  quit/disable), TIDECALLER I (boots: Dolphin's Grace in water), AUTOSMELT I (pickaxes: raw iron/gold/copper drops as ingots),
  CLEARSIGHT I (helmets: cancels Blindness/Darkness, except hidden ambient ones = the Abyss's dark, cutscenes). Their drops are
  `Enchants.NEW_DROPS`, rolled ON TOP of `boss-drops` (a server config keeps its old lists; override with
  `enchants.new-boss-drops.<entry>`). Index's Boss Enchant Book entry lists them all. Tested (`EnchantTest`, `BatchTest`).
- **Boss enchant nerf + the suit is a chestplate (Items 1.2.53, Index 1.6.40)**: EVERY boss enchant nerfed through
  `Enchants.nerf(path, old, new)` (= `Balance.num`: a server config still holding the old default reads as the new one):
  Lifesteal 8% -> 5% a level, max 3 -> 2 a hit (PvP still every 5th hit); Frostbite / Venom 15% -> 10% a level;
  Thunderstrike 8% -> 5%, +4 -> +3, 8 s -> 12 s; Vitality: Regeneration I at both levels (`max-regeneration-level` 2 -> 1),
  and Vitality I only below half health (`vitality.level1-below` 0.5); Featherstep 35% -> 25%; Vein Miner 32 -> 16 blocks;
  Executioner 12% -> 8%; Cleave 25% -> 15%; Bleed 12% -> 8%, 3 -> 2 s base; Arrowguard 10% -> 6%; Thornhide 10% -> 6%;
  Swiftstride 5% -> 3% a level. **The Abyssal Diving Suit is a CHESTPLATE ONLY**: `DivingGear.chestplate()` takes the
  `is_accessory` tag and the "Equip via /accessories" line off, adds 6 ARMOR (`faultlineitems:suit_armor`, `diving.suit.armor`;
  an iron chestplate's) + the chest equippable; `wearsSuit` = the chestplate only; `convert()` rebuilds old suits (called by
  `AccessoryStacks.refresh`/`fix` before the accessory check, and for the worn chestplate); `unslot()` (30 ticks after join)
  takes a suit out of the accessory slots (closing an open Wardrobe FIRST, or its close would save it back = a dupe) and puts it
  on, or in the inventory. Nerfed: 2 plates (`suit.plates`, was 3), 10% each (`plate-absorb`, was 15%), regrow 30 s (was 20).
  Index: the suit moved to the Armor chapter. Tested (`EnchantTest`, `BatchTest`, `NerfTest`, `WardrobeTest`).
- **THE MERMAID DEN (Deep 1.7.0, Bosses 1.6.9, Items 1.2.54 = hashes + eggs, Index 1.6.41)**: the Dark Ocean's border is
  2000 now (`border-radius`; an old 1050 reads as 2000). `Deep/MermaidDen.java` (pure functions, like Sulphur/Town): a reef
  crater round `MX, MZ` = 1200, 700 (`R` 150 lagoon, `RIM` 172 wall, `BLEND` 55 cliff; lagoon floor `FLOOR` = SEA-42 = 258,
  wall crest SEA-10), blended in `DeepGenerator.upperFloor` (biome WARM_OCEAN); four gates on the axes; avenues + two ring
  roads with jelly lamps; the PALACE (plaza at `PLAZA`, mosaic, tiered seats, 16 columns + a floating crown ring, the throne
  `throne()` under a scallop shell, a great pearl); 32 houses (`HOUSES`: conch spirals, pearl domes, coral towers, 4
  palettes, chests = Dark Loot), 18 coral trees, giant clams, kelp belt. No chimneys/stacks/ruins/caves/arches near it.
  Previews: scratch `dtest` `DenPreview` (den_map/palace/houses/gate). Already-generated chunks there don't change (it was
  outside the old border, so it's normally fresh). `Deep/Den.java` (`den:` config, `den.yml`): 10 MERMAIDS (one per
  `home(i)` house) + 6 GUARDS (gates + throne; tridents) = DeepMobs kinds `mermaid`/`merguard` (NEUTRAL, weight 0, models in
  `deep_assets.py` `DEN_MOBS`), spawned while a player is within 90 of their home (DeepMobs' `farAway` still drops them past
  100). Hurting one (`DeepMobs.onHurt` -> `Den.hurt`) angers every resident within 48. A PLAYER-killed mermaid stays dead
  (`dead[]`) until `restock-minutes` 30; all ten dead = `rise()` = console `coralia summon <world> <throne>`. An OMEN IV
  (BAD_OMEN amplifier exactly 3) inside the Den = WAR (`startWar`: omen removed, boss bar, every resident + 2 waves of
  guards (`raid.wave-1` 6, `wave-2` 8 when <= 2 left) attack the raiders; all dead = Coralia); any other omen level = a
  message only. `/deep den [info|tp|raid|stop|reset|rise]`. The normal spawner puts nothing aggressive in the Den.
  **CORALIA REWORK** (`DeepBosses.Coralia`, "Coralia, Queen of the Den"): only the Den calls her (`whyNot` always refuses:
  the Siren's Comb no longer works and no longer drops; no deep spawns). 2400 hp (old config 900 reads as 2400). ONLY SWORD
  MELEE hurts her (`Boss.swordOnly()`, `Wild.swordHit`: player damager, ENTITY_ATTACK/SWEEP, `*_SWORD` in hand). The
  Scourge's giant bubbles moved into `Swimmer` (`giantBubbles`, `giantBubble`, `pinks`, `pinkHit`, `clearBubbles`, hooks
  `breathed`/`breathLine`/`bubbleHint`; tag `Swimmer.PINK_TAG` = the old `faultline_scourge_pink`; `Wild.onHurt` finds the
  owning boss): Coralia gets air bubbles every 15 s and pink ones every 20 s (120 damage). New rig (`wild_assets.py`
  `coralia()`): tail, `coralia_fluke` (own part, turned 40 degrees at joint (-1.75,-2.8,0)), torso, head (coral + pearl
  crown), `coralia_hair` (from the head joint (-0.22,0.72,0)), 2 arms, `coralia_trident` (in the right hand (0,-1.3,0),
  shaft +y, `tilt` flips it 180 = a twirl); phase 3 swaps all 8 to `*_wrath`. Pose = eased targets per move (`want()`),
  a tail->fluke wave, barrel rolls (`barrel`). Moves (gaps 24/18/12 ticks): Tidal Dash, Trident Volley, Pearl Rain, Gaze,
  Coral Spires, Royal Guard; phase 2 Whirlpool Waltz, Siren's Aria, Riptide Spiral; phase 3 Tempest, Eel Lash. Music
  `faultline:coralia.music` (Cryogen theme, 285.86 s) in FaultlineDeepMusic.zip (`sounds/coralia/music.ogg`) + the Bedrock
  FaultlineDeep.mcpack (`deep_assets.py --music` reads coralia.ogg). Preview: `tools/wild_rig_preview.py <out> coralia`.
  Tested: `DeepTest` (68 kinds, the Den: residents, alarm, kills, restock, Omen III vs IV, two waves, fall),
  `DeepBossTest` (sword only, pink + air bubbles, every new move, wrath swap), `WildTest`, `MusicTest`, `StuckTest`, `OceanTest`.
- **Maces are back (Items 1.2.55)**: `mace.mode` default `"off"` (quoted: bare `off` is YAML false; `MaceRules.mode()`
  treats anything but remove/restrict as off): crafted and used freely. A server config still holding 1.2.15's `remove`
  reads as off unless `mace.really-remove: true`. `Items/MaceEnchants.java` (`mace-enchants:`, `allowed: {unbreaking: 3,
  wind_burst: 2, mending: 1}`): a MACE keeps only those (others stripped, levels capped): enchanting table
  (`EnchantItemEvent`: forbidden dropped, capped; nothing left = Unbreaking at the offered level), anvil
  (`PrepareAnvilEvent`: result capped, no result when nothing is gained), and every player's inventory + cursor every 2 s,
  on pickup and when held. Enchanted books of Wind Burst are capped to II too (no Wind Burst III anywhere).
  `faultline.mace.bypass` skips it. 1.2.56: allowed enchants are matched BY NAME (`id()`), never by Enchantment object (on
  the live server Wind Burst II was stripped); every change is logged ("[Maces] mace enchant ..."). Tested (`MaceTest`).
- **Bug pass (Deep 1.7.1, Index 1.6.42)**: the Watch no longer judges speed in or next to water (`Watch.wet`: in water,
  swimming, water / bubble column / waterlogged at the feet, below or above): the Abyssal Diving Suit's Dolphin's Grace
  (+ Depth Strider, currents, the Undertow) was logged as "speed". Den homes: `Den.waterAt` searches rings out to 8 blocks
  for open water (seagrass/kelp count, `Den.swim`) and each home's spot is cached (`homeSpot`); all 16 homes checked on
  generated terrain (scratch `dtest` `DenHomes`). `/deep den where` lists every mermaid/guard: out (where, angry), dead,
  or at home waiting for someone within 90 blocks.
- **Deep 1.7.2 (creatures look straight)**: every Dark Ocean creature was tilted. (1) Its displays were spawned at the spawn
  location, so they kept its yaw/pitch (an egg / `/deep spawn` = your look direction) and drew the pose on top of it: now
  spawned with no rotation, and `pose` resets any display rotation to 0 (the frame is the whole rotation). (2) The pitch came
  from any vertical drift (idle + sinking = nose 35 degrees down): now 0 unless swimming forward (0.06+ blocks a tick), x0.6,
  max 20. Tested (`DeepTest`).
- **THE TRENCH batch (Deep 1.8.0, Bosses 1.7.0, Items 1.2.57, Index 1.6.43, Ships 1.6.9 = WildParts)**:
  **The Trench** (`Deep/Trench.java`, pure functions like Sulphur/MermaidDen): a rift from the sea floor down to the bedrock
  (floor `BOTTOM` -61) along a Catmull-Rom line through `CTRL` (-1280,-100) .. (-1600,-1220) to the MAW at `LX, LZ` = -1460,
  -1640 (`LAIR_R` 44); half-width up to `MAX_HALF` 34, solid walls `WALL` 10 thick (the crust's caves never open into it),
  bone ribs across it every 140, vents, bone spikes, hadal coral, the Maw's tusks. `Trench.near/inside` (64-block grid)
  keep chimneys / stacks / spires / arches / whale falls out; `Zone.TRENCH` (always pitch dark in `Ocean.darkZone`).
  `Trench.bd` falls back to the plain block for a state MockBukkit (or a version) doesn't know. It's beyond the old 1050
  border, so its chunks are fresh. Previews `tools/previews/trench_*.png`. HADAL PRESSURE (`trench.pressure.*`): below y -10
  in the Trench 3 damage every 2 s (Conduit Power doesn't help), halved by the Abyssal Diving Suit, none with the suit + a
  Hadal Dive Helmet (tier >= `helmet-tier` 3, read from `faultlineitems:oxygen_helmet` on the helmet), none in a Submersible
  or in a Boss Rush. 7 creatures (`DeepMobs`, `TRENCH` set): Hadal Snail, Angler King (its lure pulls you in; lights the dark),
  Bone Crawler, Pale Stalker (ambush), Crush Jelly (pressure pulse), Tube Worm (rooted, AI off: sting + scald), plus the
  GREAT WHALE (SUNLIT, weight 0, only the Migration spawns it). Trench Dark Loot Bag 2.5%. `/deep trench [maw] [player]`.
  **The Abyssal Titan** (`DeepBosses.Titan`, kind `titan`, 5000 hp +25%/fighter, music disc 5): a colossal torso in the
  Maw (rig `titan_*` in `wild_assets.py titan()`, appended LAST to ALL_PARTS; hide drawn at `hide-light` 3, eyes and three
  lures always lit). Phase 1 Claw Sweep, Crushing Slam, The Lure, Abyssal Roar, Hadal Spawn; phase 2 (65%) Tentacle
  Eruption, Pressure Wave, The Gaze, and its LURES are hitboxes (`Boss.hitboxHit`, new hook from `Wild.onHurt`): each breaks
  at `lure-break-share` 3% of max hp; all three = stunned `stun-ticks` 160 taking x1.5; phase 3 (30%) Devour, Abyssal
  Collapse. Woken ONLY by FaultlineDeep (`Ocean.maw` → `FaultlineBosses.wakeTitan(Location, Player)` by reflection) for
  someone within `trench.titan.wake-radius` 30 of the Maw who has beaten all six sea bosses (`trench.titan.needs`,
  `FaultlineIndex.defeated`); `/titan summon` for admins. `Wild.whyNot` = within `maw-radius` of `maw-x/z`. Boss form
  hooks, Index `abyssal_titan`, /itemsmenu summon, achievement Titan Slayer (stat `titans`).
  **Deep Boss Rush** (`BossRush.Run.deep`): the Sigil used in the Dark Ocean, or `/bossrush start deep [hardcore]`:
  `DEEP_STAGES` (config `boss-rush.deep-bosses`) inkjaw, grandmaw, lament, umbral, goblin, scourge, coralia, titan. Each
  stage's spot comes from `FaultlineDeep.rushSpot(kind)` (Grandmaw on the open floor, Scourge in the Sulphur Sea, Coralia's
  throne, the Titan's Maw...; `/bossrush setarena` in the deep world saves `deep_<kind>`), the goblin (Grubnash) is an
  external stage (`RAID_TAGS`, spawned through `FaultlineDeep.rushSpawn`); Water Breathing between stages. Own boards:
  `/bossrush top deep [hardcore]`, Index stat `deep_boss_rush`, achievement Deep Rush Champion.
  **Den reputation + trading** (`Deep/DenRep.java`, `den.rep.*`, `den_rep.yml`): HATED (<= -40: guards attack on sight) /
  STRANGER / FRIEND 40 (mermaid trades, 9) / ALLY 120 (guard trades, 6, + the guards fight for you) / HONORED 250 (+ a
  Conduit trade; claim a house: `/den home` (cooldown 300 s), respawning in the Dark Ocean puts you there). Earned by kills
  within `defend-radius` 120 of the Den (+1, +2 inside; 60/day) and gifts right-clicked onto a mermaid (prismarine crystals
  / sea pickles 1 per 4, nautilus shell 3, heart of the sea 25; 40/day); lost by hurting residents -10, killing a mermaid -50,
  a guard -20, an Omen IV war. Right-click a resident = their trades (merchant). Index stat `den_<tier>`, achievement Honored
  by the Den (`den_honored`). `/den`.
  **Dive helmets** (Items `DiveHelmets.java`, `dive-helmets:`): Copper (120 s, 2 armor), Reinforced (300 s), Hadal (600 s,
  +2 toughness), PAPER head-equippable, model `faultline:dive_helmet_<n>` (worn 3D model from `wild_assets.py worn_items`),
  PDC `faultlineitems:oxygen_helmet` = tier; crafted in a chain (copper blocks + glass + nautilus; + iron blocks + crystals;
  + echo shards, hearts of the sea, netherite). Underwater the tank drains (player PDC `oxygen`) and your air stays full;
  breathing refills it in 10 s, bubble columns / Conduit Power fast; action bar meter. Index (Armor), /itemsmenu.
  **The Submersible** (`Deep/Submersible.java`, `submersible:`, item PDC `faultlinedeep:submersible`, recipe IGI/CHC/III):
  a small persistent ArmorStand (tag `faultline_submersible`) carrying ItemDisplays `deep/submersible` + `deep/submersible__prop`
  and a Bedrock-only stand; place on water, right-click to board, W/A/S/D where you look, Jump up, Sneak down, Sprint
  faster (`getCurrentInput`), per-axis collision, teleported with RETAIN_PASSENGERS; a waterlogged LIGHT headlight; inside
  you breathe, the dark and pressure can't reach you, bites hit the hull. Below `safe-y` -40 the hull cracks
  (`crack-per-second`) unless HADAL PLATED (4 Netherite Ingots on it); Iron Ingots patch it; 0 = it implodes. Sneak + punch
  picks it up. Index entry. **The Leviathan Migration** (`Deep/Migration.java`, `migration:`): every 60-120 min a pod of 3-5
  Great Whales (AI off, pushed along a heading) crosses the Sunlit Sea `distance` 600; at the end the eldest sinks into a
  WHALE FALL (bone ribs + a loot chest, `heart-chance`); killing a whale = `umbral-chance` 35% the Umbral Leviathan comes up.
  `/deep migration [start|stop]`. **The Bioluminescent Bloom** (`Deep/Bloom.java`, `bloom:`): every 10 min 3% with someone
  deep: 5 minutes with no darkness anywhere, glowing particles, glowing creatures out; Index stat `blooms`, achievement The
  Bloom. `/deep bloom [start|stop]`. Index: 359 entries, 34 achievements (+ Hadal Zone). Tested: `DeepTest` (ftest: 75
  kinds, Trench zone + pressure, Maw wake, rush spots, rep tiers/trades/home, sub ride/crack/plating, migration + whale
  fall, bloom), `TitanTest` (bosses harness: phases, lures, stun, the Deep Rush), `DeepBossTest`, `WildTest`, `StuckTest`,
  `MusicTest`, `HardcoreRushTest`, `DiveTest` (items).
- **The Blood Moon loading screen (Items 1.2.58, LimboBlackMarket 1.0.4)**: FaultlineEvents (source NOT in this repo) pushed
  `FaultlineBloodMoon.zip` (red moon textures) to everyone when a Blood Moon started; ANY resource pack pushed mid-game makes
  the client reload every pack (FaultlineSMP.zip ~24 MB) = the Mojang loading screen, long enough to die. `Items/BloodMoonSky.java`
  (`blood-moon-sky:`) draws the red moon itself while `faultlineevents:active_event` = BLOOD_MOON on the main world: a private
  billboard ItemDisplay per Java player (model `faultline:blood_moon` = the blood moon pack's full_moon.png as a generated
  item, in FaultlineSMP.zip), placed `distance` 60 out along the real moon's direction (`moonDir`: the game's celestial angle
  formula from the player's time, sun rising +x) and sized like the vanilla moon (40 wide at 100) x `size` 1.08; hidden below
  the horizon. The owner must turn FaultlineEvents' moon pack off in ITS config. `onPack` warns the console + ops once when a
  pack that isn't ours (`OURS` = Items main/music, Bosses) is accepted more than 30 s after join. (Since 1.2.59 the display
  moon is only the fallback when `event-packs.blood-moon.enabled: false`.) **/tier remove <name|uuid>** (`TierManager.findAssigned`: matched against the tier
  list itself by last known name or UUID, so banned / never-cached players can be removed; tab-completes the list).
  Tested (`BloodMoonTest`).
- **Event sky packs + the pack shield (Items 1.2.59)**: the owner WANTS real packs for the sky events, so `Items/EventPacks.java`
  (`event-packs:`) adds a small pack on top of FaultlineSMP.zip (own UUID per event, `EVENT_IDS`, so it never touches the main
  pack) to every Java player in the event's world while it's on, and removes it when it ends: `blood-moon` (FaultlineEvents'
  BLOOD_MOON, `FaultlineBloodMoon.zip`), `eclipse` (Weather's Eclipse, `FaultlineEclipse.zip`: every moon phase = a black sun in a
  burning corona, since the Eclipse sets the player's sky to night) and `aurora` (`FaultlineAurora.zip`: clouds.png = green /
  teal / violet curtains). The last two come from `python3 tools/event_packs.py <repo> --preview tools/previews`; hashes in
  `event-packs.<id>.hash`, also checked by PackHash. A player gets one only after their main pack loaded (`ready`, or 90 s in),
  one load at a time; latecomers / arrivals get it then. With a pack on, the display moon (BloodMoonSky) and the Eclipse's
  display black sun are skipped. FaultlineEvents' own moon pack must stay OFF (two loads). THE PACK SHIELD (`pack-shield:`):
  for ANY pack (the join packs too), from the push / ACCEPTED status until SUCCESSFULLY_LOADED (or a failure) + `grace-seconds`
  3, capped at `max-seconds` 120 (a removal sends no answer: `removal-seconds` 25): no `Enemy` spawns within `radius` 96 of that
  player for natural reasons (`BLOCKED`: NATURAL, SPAWNER, PATROL, REINFORCEMENTS, TRIAL_SPAWNER...; eggs / plugins untouched),
  mobs can't target them, they take no damage. The clock is server ticks (`now`), so lag stretches it. Tested
  (`PackShieldTest`, `BloodMoonTest`, `WildItemsTest`). Hadal fishing shipped OFF here; it's ON since Items 1.2.62.
- **THE OUTER RING batch (Deep 1.9.0, Bosses 1.8.0, Index 1.7.0, Items 1.2.60, Cosmetics 1.1.5, FaultlineSkills 1.0.0)**:
  **Border 3000** (`border-radius`; an old 1050 / 2000 reads as 3000). Four regions past the old border, pure functions like
  Sulphur/MermaidDen (`Regions.java`: `weight/near/nearAny/at/title`; chimneys, stacks, spires, arches, whale falls, Abyss
  pockets keep out): **the Frozen Shelf** (`FrozenShelf.java`, 0, -2600, R 300: an ice cap over the sea with keels, icicles,
  breathing holes, bergs, a lair of blue-ice pillars, a frozen longship), **the Drowned City** (`DrownedCity.java`, 2600, -300,
  R 200: walls + towers + gates, 408 buildings in 6 palettes on a 28-block grid, plaza fountain, cathedral, bank (vault), the
  PALACE (throne `THRONE`, treasury), 10 vault chests `VAULTS`), **the Glass Reef** (`GlassReef.java`, 1700, 2600: rainbow glass
  trees, crystal spires, sealed air terrariums, arches, lit seams, the dry Prism Spire with a viewing room), **the Bone Fields**
  (`BoneFields.java`, -2600, 900: 9 leviathan skeletons (vertebrae, ribs, skulls with dripstone teeth) on dark silt, fossil
  clusters). Biomes FROZEN_OCEAN / DEEP_COLD_OCEAN / WARM_OCEAN / COLD_OCEAN. Previews: scratch `dtest` `RegionPreview`.
  **18 creatures** (`DeepMobs`, `REGION` map limits each to its region; models in `deep_assets.py` `OUTER_MOBS`): Marrow Eel,
  Scavenger Crab, Ossuary Ray (bones), Glass Jelly, Prism Fish, Crystal Crab, Shardback (glass), Narwhal, Ice Seal, Frost Orca,
  Rime Jelly (ice), Magma Eel + Cinder Crab (volcano only, weight 0), and the Drowned City's people `PLAIN` (visible vanilla
  drowned, no model: Citizen, Guard, Priest). Abilities/drops/mini bosses in `OuterMobs.java`. MINI BOSSES: **the Rimeback**
  (1200 hp, Frost Breath / Ice Ram / Glacier Fall / Pod / Freeze Over; rises for someone under the ice within 50 of the Shelf's
  middle) and **the Drowned King** (900 hp, Trident Volley / Tidal Slam / Royal Guard / Decree / Whirl; rises within 30 of his
  throne); both have boss bars, rest `outer.<king|rimeback>.cooldown-minutes` 30 (`Outer.java`). MUTATED creatures
  (`mobs.mutated-chance` 3%): x2 health, x1.5 damage, glowing, double drops/XP, Index stat `mutated_sea`.
  **Outer.java**: region titles; DROWNED VAULT KEYS (PAPER, model `faultline:drowned_vault_key`, PDC `faultlinedeep:vault_key`;
  guards 8%, priests 5%, the King 3) open a vault once (LOWEST interact; marks `faultlineitems:dark_loot_done` so Dark Loot
  never rolls it; shut vaults can't be broken or blown up); ANCIENT FOSSILS (PAPER, `faultline:ancient_fossil`, PDC
  `faultlinedeep:fossil`) from the Bone Fields' own bone (`outer.fossil.mine-chance` 4%; placed bone is in the chunk PDC
  `faultlinedeep:placed_bone`) and its creatures; a mermaid takes one as a gift (`den.rep.fossil` 15 + a sea treasure back).
  **Tides.java** (`tides:`): the ABYSSAL ECLIPSE (5 min, `Ocean.darkZone` true everywhere, Abyss creatures rise in the Sunlit
  Sea), the RED TIDE (10 min, Sunlit water poisons unless the suit / Water Breathing + Fire Resistance, every creature within 16
  turns on you), FEEDING FRENZIES (something of 150+ hp dying: 50% 4-6 sharks, mad, Speed II, 60 s; `DeepMobs.onDeath` →
  `bigDeath`). **Volcano.java** (`volcano:`, `volcano.yml`): rises from the open sea floor 180-350 from someone in the Sunlit
  Sea (never near regions/Den/Sulphur/Trench/Bubble), grows layer by layer, erupts 60 min (plume, lava bombs = falling magma that
  bursts, nothing left behind; boiling water near the cone; Magma Eels / Cinder Crabs), cools to obsidian with 6-10 Ancient
  Debris in the plugged vent and 3 Dark Loot chests on the rim; after `linger-hours` 6 every changed block is put back where
  it's still volcano rock (chests and players' blocks stay); crash = cools on load, heals when due. **Habitat.java**
  (`habitat:`, `domes.yml`): AIR CORAL (PAPER `faultline:air_coral`; a BUBBLE CORAL BLOCK that refills air within 3.5; chunk PDC
  `faultlinedeep:air_corals`) and DOME KITS (Small r6 / Large r10: glass hemisphere, sea-lantern ring, glass floor where open,
  water inside → air; old states saved; shell + floor unbreakable/blast-proof/piston-proof; owner sneak + empty-hand right-click
  dismantles; `Market.dry` counts domes (`Habitat.inDome`); 3 per player). Tested: `DeepTest` (93 kinds), `OuterTest` (scratch
  `ftest`: regions, King, vaults, fossils, eclipse, red tide, frenzy, volcano grow/erupt/cool/heal, dome + no leaks, coral).
  **Night of Terrors** (Bosses `Terrors.java`, `terrors:`, `terrors.yml`): every 10-31 night (America/New_York, once a year) a
  random boss from `terrors.bosses` comes for a survival player every 120 s while none is out (`rushSummon`, normal loot), max 8;
  main world PDC `faultlinebosses:terrors` = FaultlineCosmetics' Candy x5 (`Seasons.onKill`, Halloween's token even out of
  season); dawn ends it; `/terrors [start|stop|status]`. **Boss weaknesses** (Index `Weakness.java`, `weakness.yml`): each boss
  entry's `weakness:` shows only after that boss killed you (killer's tag = `detect-tag`, its name, `ALIASES`; Bosses'
  `DeathMessages` also sends `/index died <player> <boss name>`); Index stat `weaknesses`. Index: 381 entries, 53 achievements
  (outer ring, events, mutants, domes, weaknesses, skills). **FaultlineSkills** (new plugin): see the table; XP: ores 2-20,
  stone 0.2, blocks 1 (paid after `building.settle-seconds` 60 if still there, `max-per-hour` 2500), redstone components 3 +
  crafting 2 (64/day), ripe crops 2, melons/pumpkins 3, breeding 5 (60/hour); nothing in creative; `faultlineskills:placed`
  chunk marks (moved by pistons). Perks: attribute modifiers `faultlineskills:reach` / `quick_builder` (removed on quit/
  disable); `FaultlineSkills.skillLevel(uuid, tree)` for other plugins. Index stat `skill_<tree>` +1 a level. Tested: `SkillTest`
  (scratch `sktest`), `TerrorsTest` (bosses), `WeakTest` (index), `SeasonTest` (cosmetics). Pack: new models/icons from
  `deep_assets.py` (`OUTER_ICONS`, `OUTER_HEADS`), FaultlineSMP.zip 24.25 MB.
- **Bug pass (Items 1.2.61, Deep 1.9.1, Skills 1.0.1)**: a sweep of every plugin (direct `setVelocity`, class spawns of
  slimes, entity scans on timers, async Bukkit calls, menus without drag guards, unguarded config parsing, loot handlers that
  ignore cancelled events, crash leftovers). Fixed: the Magic Mirror menu cancelled clicks but not DRAGS (a dragged stack fell
  into the menu and vanished); the Mirror's anvil repair gave a whole stack back for one mirror (`repaired.setAmount(1)`);
  FaultlineSkills paid Mining XP for blocks a cobblestone / stone / basalt GENERATOR made (`onForm`: BlockFormEvent marks
  them placed); the VOLCANO overwrote anything in its way (an underwater base, a dome, a chest's contents): it only grows
  through sea water and the sea floor's own rock (`Volcano.natural`), never inside a dome, and never rises within 40 blocks
  of one (`goodSpot`); a DOME KIT's shell overwrote other players' blocks (chests lost their items): a block entity anywhere in
  the dome refuses it, and any non-water block in the shell is kept as part of the wall. Checked and fine: LimboBlackMarket
  (stats, quests, anti-farm, placed-ore marks), Raids menus/omens/waves, Ships' hold vs scrap, Cosmetics' shop, every
  plugin's GUI drag guards. Tested (`SkillTest`: generator stone, `OuterTest`).
- **The detail pass (Deep 1.10.0)**: FIX: the Drowned City palace's corner towers and front colonnade overhung the raised
  platform and floated 3 blocks over the street (the owner's screenshot); the platform now runs flat to `hd + 5` (colonnade on
  it, a portico roof, steps beyond), the towers stand on a footing from the ground with floors, slits and a parapet, and the
  cathedral's bell tower has a floor over the nave. NEW `Deep/Details.java` (drawn after the regions, only into water/soft
  plants: `put`/`soft`): THE SUNLIT SEA (cell 120, 42%, `plain()` = away from regions, the Den, Sulphur, Trench, Bubble, blue
  holes and ruins): anchor + chain, capsized boat + spilled cargo, fallen lighthouse (lamp lit), giant nautilus shell, stone
  head buried to the chin, cargo field; kelp is cleared round each (`clearing`). THE ABYSS (cell 110, 50%, not on mounds):
  glowcap groves (mushroom stems, warped wart caps spotted with shroomlight = light in the dark), obelisks in standing-stone
  rings, cages hanging from the ceiling, sculk gardens (catalyst + sensors, no shriekers). THE TRENCH: descent rigs every 260
  blocks along it (derrick, winch, boom, chain into the rift, cage platform + soul lantern). SULPHUR: toxic copper drum dumps.
  THE DEN: four statues of past queens (radius PALACE_R + 22) and 8 soul-sand bubble fountains to the surface. Regions:
  FROZEN SHELF igloos, ice spikes, fishing camps at breathing holes, frozen beasts in ice on the floor (`FrozenShelf.details`);
  DROWNED CITY chimneys, townhouse balconies, beds/candles/rugs/skulls, shop counters, street carts, crossing wells and broken
  statues, fallen masonry (`DrownedCity.streets`); GLASS REEF floating glass jellyfish, geodes cracked open in the floor, glass
  anemones, more buds/shards; BONE FIELDS whaler wrecks (ribs, harpoon gun, try-pots), bone shrines, tar seeps, giant teeth;
  open sea: sponges, mossy boulders. Already-generated chunks don't change (new chunks only: delete region files to redo an
  area). Previews: scratch `dtest` `DetailPreview`, `IglooPreview`, `RegionPreview`. Tested (`DeepTest`, `OuterTest`).
- **Hadal fishing is on (Items 1.2.62, Index 1.7.1)**: `Fishing.hadal(zone)` (zone from `FaultlineDeep.fishZone`: SUNLIT /
  ABYSS / SULPHUR / DEN / TRENCH / BUBBLE): `fishing.hadal.chance` 0.7 of catches (always over the Trench) are one of 14 species
  (`Fishing.SPECIES`, COD / SALMON / TROPICAL_FISH + item model `faultline:fish/<id>` + PDC `faultlineitems:fish_species`); the
  Blind King has its own roll `fishing.hadal.blind-king-chance` 0.005 (by weight it was 1 Trench catch in 27). Code default
  `enabled` is true now. Icons from `tools/deep_assets.py` (`FISH`, `fish_icon`; Index glyphs `fish_<id>`, Bedrock mappings on
  the base fish). Index: new chapter `fish` "Dark Ocean Fish" (14 entries, ids `fish_<id>`, detect `fish_species=<id>`; the cover
  drops its blank line at 9 chapters, a page holds 14 lines), achievements Hadal Angler (stat `hadal_fish` 25), Every Fish in
  the Sea (all 13 but the King), The Blind King (stat `blind_king`). Tested (`HadalTest` in itest, `AchievementTest`).
- **Lag hunt (Deep 1.10.1)**: `DeepMobs.tick` iterated `live` directly while a creature's turn could add or remove one
  (the Rimeback's Pod / the Drowned King's Royal Guard summons, crabling swarms, blastfins, the Den): a
  ConcurrentModificationException that skipped the rest of that tick (every creature froze) and printed a stack trace each
  time. Now it loops over a copy (skipping any removed meanwhile). Load-tested every plugin in MockBukkit with 12 moving
  players (scratch `ProfX` in each harness; Deep: `ftest` `ProfDeep`, 8 players / 60 creatures): all under ~1.5 ms/tick.
  Dark Ocean chunk generation 6-18 ms/chunk (scratch `dtest` `GenTime`). For real lag, ask for a spark profile first.
- **The Titan detail pass (Bosses 1.8.1, Items 1.2.63 = pack hash, Ships 1.6.10 = WildParts)**: the Abyssal Titan's model
  (`tools/wild_assets.py` `_titan_body`, `_titan_head`, `titan()`; joints `TI_*` unchanged) has overlapping chest plates
  round a glowing seam, a rift with a red heart, ribs with glowing flesh between them, 3-layer spiked pauldrons, gills,
  barnacles, dead coral, broken chains, back spines, 8 root tendrils into the floor; the head a brow ridge, snout and crest
  plates, nostrils, uneven fangs, two pairs of horns, glowing cheek frills; the jaw a tongue and tusks; arms banded with a
  shackle and elbow spike; claws with FOUR talons and a glowing palm; lures ringed with feelers. Preview:
  `python3 tools/wild_rig_preview.py tools/previews titan` (mirrors `Titan.pose`). FIXES: one big hit from phase 1 to 3
  (`startPhase` jumps) never called `onPhase(2)`, so the lures never grew and the stun was impossible: `onPhase(3)` grows
  them when they never did. Lure hitboxes (size 3 slimes now, matching the bulb) sit on the swaying bulb (`lureAt`,
  `BULB_X/Y`), not ~1 block under it; the Lure move's sparks come from the bulbs in phase 1 too. Tested (`TitanTest`).
- **Domes v2 (Deep 1.11.0, Index 1.7.2)**: Dome Kits (`Habitat.java`) work under water in ANY world (Overworld oceans and
  lakes too; the Dark Ocean's no-go spots still apply there). Each dome gets prismarine ribs, a lantern crown and TWO DARK OAK
  DOORS framed in dark prismarine (one on the side you placed it from, one opposite; water never flows into a door). Pieces:
  `Piece` (id, world, owner, `before`) = `Dome` (`hollow` = its air, `area` = air + shell + floor, `shellCell`) or `Hall`
  (`air` / `skin` cell sets); shell map per world (`shell`, rebuilt by `rebuildShell`). The OWNER may break their own walls
  (no drops); `onFlow` cancels any flow from outside a dome/hallway into one, so a hole is a dry window (water poured inside
  still flows inside). COMBINING: a new dome within `habitat.domes.combine-gap` 12 (glass to glass, floors within 6) of
  another of yours asks "Are you sure you want to combine this dome?" 1.5 s later: a Paper DIALOG (Java 1.21.6+, confirmation
  with Yes/No, `ClickCallback` once / 2 min), a title, chat [YES]/[NO] (`/dome yes|no`) and a Bedrock form (`BedrockForms`,
  copied into Deep). Yes = `combine()`: a hallway 3 wide x 3 tall inside from centre to centre (floor eased between the two
  floors), cut through both walls (a door it cuts loses both halves), glass on every face that touches water (prismarine floor,
  a lantern every 4 in the roof), refused through chests / another dome / another hallway / unloaded ground. `/dome
  [list|combine|yes|no]` (combine = ask again from inside a dome). Dismantling a dome restores its hallways first (the other
  dome's wall/door comes back), saved in `domes.yml` (`world`, `halls.<id>.a/b/air/skin/before`; old domes = the Dark Ocean).
  `Market.dry`/`inDome` count hallways (Dark Ocean only); the volcano only avoids Dark Ocean domes. Tested (`DomeTest` in
  scratch `ftest`: Overworld lake, doors, owner/other breaking, flow, no/yes, walkable hallway, no leaks, save/load, the Dark
  Ocean, 3-dome limit, packing away; `OuterTest`).
- **The Scourge swims like the Dune Devourer (Bosses 1.8.2)**: `Scourge.swimTo` (override; `wild.scourge.dune-swim: false`
  = the old turn-on-the-spot swim) moves with MOMENTUM: `vel` is turned toward the way it wants to go by at most
  `turn * turn-mult` (0.8) degrees a tick (`bend`: a goal behind it = a wide loop, never stopping and backing up; speed eases
  to the move's speed, a bit slower in hard turns) and carries straight on near its goal. The way still comes from the
  shared `Swimmer.heading()` (planned A* path / straight / round rock) and `progress()` (stuck → plan, unstick), split out of
  `Swimmer.swimTo` for this; blocked = slides along the wall, boxed in = the old `swimTo` takes that tick. Between moves
  (`idleDune`) it makes PASSES: to a spot `pass-overshoot` 12 beyond its prey (beside + under, sides swap), speed
  `cruise * spd * pass-speed` 1.1, then loops round. Every `leap-every-seconds` 9 (+-20%), if the surface over its prey is
  open sea within `leap-max-depth` 40, it LEAPS: up through the surface (`passable` = no rock), then `airborne`: gravity
  `dune-gravity` 0.055 arcs it back down (`fly`), a splash, and anyone it bursts through takes `moves.leap` 8 and is thrown.
  Just splashed down (no room for `clear`) it moves `loose` until it's deep again. Spray + bubbles wherever a body point
  crosses the surface (`surfaceSpray`, the Devourer's sand spray). Rubble charges and the breach hand their speed to `vel`
  (it comes out of a lunge still moving). Yaw eases 20/tick and holds when moving straight up/down. Tested (`DeepBossTest`:
  leaps out + falls back in, never in rock, never stops, no snaps, still gets round a wall).
- **The worms stay in the ground (Bosses 1.8.3)**: the Dune Devourer / Frostmaw and the Sandworm King flew up to players
  who stood high (a pillar, a cliff, the air). Dune (`FaultlineBosses.Dune`): `groundY` is now the LOWEST of the column and 4
  spots 2 blocks round it (`columnY`), so a 1-wide pillar isn't ground; `physics()` counts "in the ground" only below that
  (no gravity inside a pillar was a free climb) and its too-deep lift uses it too and never stacks on an upward burst;
  `steer()` can't pull it UP while it's out in the air (steering at a high target cancelled gravity = hovering); Ground
  Slam and Tremor tunnel under you and LEAP out with gravity (`leapFromGround`, `slam-leap` 1.0, `tremor-leap` 0.85; they
  flew up 24 / 9 blocks and hung there); Breath rears up out of the ground (`breathSpot` = ground + 1.5/3, was your height +
  up to 7); the Sand Spit breach stops at `breach-max-height` 6 over the ground and loses its upward speed; the Ambush erupts
  from 2 under the surface at `ambush-burst` 1.0; the Sandstorm / Vultures prowl rings and the intro use the ground under you;
  a safety net turns gravity back on after `max-hover-ticks` 30 held more than 4 over the ground. Sandworm King: `groundAt`
  searches DOWN from the target (Wild.ground kept a floating target's own height) with the same 5-spot minimum, and
  `keepLow()` holds the head at most `head-max-above` 1.8 (rearing `rear-max-above` 3.4) x scale over the ground, except the
  Eruption arc (`erupt-height` 7, was 10) and the Devour burst (`devour-height` 4.5, was 7). Tested (`WormAirTest` in the
  bosses harness: a player on a 20-tall pillar and 25 up in the air; before: up to 38 blocks up and hanging the whole time;
  now at most 12.6 and never over 4 up for more than ~2 s).
- **The bounty batch (LimboBlackMarket 1.1.0, Bosses 1.9.0, Deep 1.12.0, Index 1.7.3, Items 1.2.64 = pack hash)**:
  **Head bounties** (`LimboBlackMarket/Bounties.java`, `bounty:`, `bounties.yml`): `/bounty place <player> [n]` takes the player
  heads in your main hand (only real ones: tagged `limboblackmarket:head_tier` by HeadTagger, `tagged-heads-only`) and holds
  them; whoever kills that player gets every head on them (MONITOR PlayerDeathEvent). No payout (the bounty stays) for a
  kill `AntiFarmManager.isFarmedKill` flags, the same IP (`same-ip-claims`; loopback/LAN skipped = Geyser) or the same
  kingdom (`same-kingdom-claims`); the killer's own stake just comes back. A full inventory = `pending`, `/bounty claim`.
  `cancel-lock-minutes` 30 before you can take yours back; unclaimed after `expire-days` 7 they go back. Saved as whole
  ItemStacks. Index stat `bounties_claimed`, achievements Bounty Hunter / Headhunter. Tested (`BountyTest`, scratch `mtest`).
  **The Abyssal Kraken** (Bosses, `kraken.abyssal.*`): a Bait Worm dropped in the Dark Ocean (`abyssal.world`, any water
  `min-depth` 60 deep, no Deep Ocean biome needed) or `/kraken summon` there wakes the Kraken at `scale` 40 = TEN TIMES his
  size (head ~70 wide, arms ~220 long). In the `Kraken` class: `colossal`, `k` = scale / normal scale (1 for the normal
  Kraken, so nothing changed for him), `hs` = hit areas x2.2 (rings, ink, surge band, bubbles: you can still swim out),
  `ms` = movement x2.2, `far()` = notice/music/bar radii x2.5, `bodyR()` = beak/whirlpool contact x0.6k. Every move's body
  offsets are `* k`; his head hangs `station` 50 off and `station-height` 20 above his prey (the normal one stays put within
  10: the giant would have had you inside his head); the bite aims his beak; bubbles, pink bubbles, eels and Spawn of the
  Deep rise round a random fighter (`nearFighter`). 9,000 hp, `damage-multiplier` 1.5 on top (hitbox tag
  `faultline_kraken_abyssal`, read in `hurt`), rests x0.75, pink bubbles x3. New: swimming into an arm hurts (`armTouch`,
  segment distance < width x0.55, once a second), 12) ABYSSAL CLAP (two arms clap on a ring, 26 + slowness/nausea), 13) INK
  STORM (phase 2+: ink on every fighter at once, burns 3/s). Rewards x2 + 4 Dark Loot Bags + 50% a Dark Loot rare + 2
  netherite; Index `the_abyssal_kraken` (+ disc), achievement Bigger Fish. Big displays get a display width/height (culling)
  and view range 16; Bedrock proxy squid at scale 16. `seabedY` / `surfaceY` scan 400 (the Dark Ocean is ~250 deep: they
  found no floor and pushed him up). Boss form is always the normal one (`krakenNormalOnly`). Tested (`AbyssKrakenTest`).
  **The Abyssal Chart** (`Deep/AbyssMap.java`, `abyss-map:`, `abyss_map.yml`): a FILLED_MAP (PDC `faultlinedeep:abyss_map`;
  4 glow ink + 4 prismarine crystals round a map) of the whole Dark Ocean, 6144 across (128 px x 48 blocks), one shared
  MapView with a per-player renderer: fog everywhere you haven't swum (`reveal-cells` 2 round you every 2 s), else the floor's
  depth, the Sulphur Sea, the Den, the Trench/Maw, the Bubble, the 4 regions, ruins; markers for landmarks and regions once
  found, your domes and an erupting volcano always. Painted once off the main thread from the generator's pure functions.
  `/chart` = % uncovered; Index stat `chart_percent`, achievement Cartographer of the Deep (50%). `/deep give chart`.
  **Dome upgrades** (`Deep/DomeUpgrades.java`, `habitat.upgrades.<id>` = cost "MAT:n,MAT:n", `habitat.upgrades-settings.*`):
  `/dome upgrades` inside your dome (chest menu / Bedrock form), 20 per dome (`Dome.ups`, `tint`, saved in domes.yml) and a
  per-owner trust list (`trust.<owner>`, `/dome trust|untrust`): Airlock (doors shut after 2 s + 20 s Water Breathing),
  Keycard Doors, Locked Vault (containers inside), Oxygen Reserve (leaving = 60 s Water Breathing), Bubble Ring (breathe within
  6 outside), Hydroponics (+50%), Fish Trap (a barrel inside, a fish every 5 min), Thermal Vents (cook x2), Med Bay (Regen I),
  Floodlights (`lit()` in `Ocean.darkZone`, 12), Sonar (hostiles within 40 glow), Defense Pulse (4 dmg + push within 6),
  Mob Ward (`warded()`: CreatureSpawnEvent + the DeepMobs spawner, 24), Home Beacon (`/dome home [n]`, 300 s, not within 10 s
  of being hurt), Respawn Pod, Docking Bay (Submersible hull +2%/5 s within 12), Pressure Hull (`shielded()`: Pressure Surge,
  hadal pressure, acid water within 16), Heat Lamps (no freezing within 8), Intruder Alarm, Stained Shell (`/dome color`,
  `OURS` now holds every stained glass so dismantling still floods it). Index stat `dome_upgrades`, achievement Deep Architect.
  **The Glimmertide** (`Deep/Glimmertide.java`, `glimmertide:`, `glimmertide.yml`): the Dark Ocean's season, `windows`
  ("11-01..11-14", Feb/May/Aug too, `zone`), or `/deep season start|stop|auto`. GLIMMER PEARLS (PAPER, model
  `faultline:glimmer_pearl` from `deep_assets.py OUTER_ICONS`, PDC `faultlinedeep:glimmer_pearl`): creatures killed there
  `drop-chance` 15% 1-2, faultline_* 300+ hp bosses 8-12; GLIMMER SHOALS (every `shoal-seconds` 120, `shoal-chance` 35% per
  swimmer: 4-7 glowing pearl ItemDisplays + END_ROD particles for Bedrock, a minute; swim within 2 = a pearl); the Bloom x3
  (`bloom-multiplier`); a boss bar with days left. THE GLIMMER SHOP `/glimmer` (only in season; `glimmertide.shop` =
  "id;MATERIAL;price;Name;command|command", {player}; defaults `DEFAULT_SHOP`: Dark Loot Bags, Air Coral, Dome Kits, the
  Chart, a Submersible, sea treasure, a Mythic Bag, a Bait Worm, a Dark Loot gamble). `/glimmer top`. Pearls keep between
  seasons. Index stat `glimmer_pearls`, achievements Glimmer Collector / Tidecaller. Tested (`UpgradeTest` in scratch
  `ftest`: all 20 upgrades, the chart, the season, the shop, shoals).
- **THE LAND BOSSES ARE GONE (Bosses 2.0.0, Items 1.2.65, Index 1.8.0, Deep 1.13.0)**: the owner kept only Diamond Jacob on
  land and the Dark Ocean's (aquatic) bosses. DELETED: the Demon Eye, Frostbeard, the Dune Devourer / Frostmaw (+ vultures,
  the Dune Idol), Don Lorenzo, the overworld Kraken + the Kraken at Sea (the Kraken is only the Abyssal Kraken now: a Bait
  Worm only works in the Dark Ocean), Rocco Vendetta (`Vendetta.java`), Grimtusk (`Warlord.java`), the wild land bosses
  (`Leviathan/Sandworm/Lich/FrostWyrm/StoneGolem.java`; their summons/weapons out of `Wild.ITEMS`, recipes removed on
  enable), the Night of Terrors (`Terrors.java`) and the WHOLE Boss Rush incl. the Deep Boss Rush (`BossRush.java`, the
  Sigil, `/bossrush`, Deep's `rushSpot/rushSpawn`, the `faultline_boss_rush` checks). Their commands are gone from
  plugin.yml; `OLD_TAGS` sweeps their leftover entities on startup. Helpers the deep bosses used moved to `RigMath.java`.
  Kept: raid bosses, pirate bosses, Captain Hollow, the Queen Spider, Grubnash, the Rimeback, the Drowned King.
  The global boss damage multiplier is `bosses.damage-multiplier` (falls back to the old `demon-eye.damage-multiplier`).
  **Diamond Jacob is harder** (`JACOB_HARDER` in FaultlineBosses: a config value still equal to its OLD default reads as
  the new one): 6000 health (4 x 1500), 15% defense, x1.3 damage, walk 0.34 / phase-4 0.5, `rest-multiplier` 0.75, orbs
  80 damage every 26 s, spiders every 180 ticks (max 9), army 20 (reinforce below 6, 7 at a time). His rewards add the
  **Mirror..??** (`jacob.rewards.mirror`, every fighter) and the Ankh 50% (`rewards.ankh-piece-chance`); the Abyssal
  Kraken drops the Cross 50% (`kraken.abyssal.cross-chance`) and no longer the Mirror. Deep's Mirror needs only Jacob
  beaten now (`journey.needs.jacob`). Deep creatures that dropped the Abyssal Lure drop Dark Loot Bags / Inkjaw Bait.
  **OldGear** (Items `OldGear.java`, `old-gear.enabled`): the removed bosses' items (faultlinebosses `suspicious_eye`,
  `twin_eye_staff`, `demon_eye_shield`, `unholy_arrow`, eggs, `captains_armband`, `lorenzos_ball`, `talon`, `dune_idol`,
  `vendetta_item`, `warlord_item`, `rush_sigil`, `wild_item` other than the 6 deep summons), the Ancient Gear Part /
  Ancient Core, the Demon Eye / Dune / Don / Rocco / Explorer discs and every boss TROPHY (`faultlineindex:trophy`) are
  taken from players (join, every 30 s, any inventory opened, pickups, ender chest, cursor, inside bundles/shulkers),
  containers (once per chunk, chunk PDC `oldgear_swept`), entities (`oldgear_swept_entities`) and pedestals
  (`Gear.showChunk`). Crafted summons give their ingredients back (`REFUND`: the Sigil = 8 Netherite Blocks + a Nether
  Star). A Demon Eye shield imbued with the Ankh Shield is kept. Logged as "[OldGear]". The Museum gives no trophies.
  **Boss enchants** (`Enchants.DROPS`, one list per remaining boss, `enchants.drops.<entry>` overrides; the old
  `boss-drops` / `new-boss-drops` lists are no longer read): all 16 enchants still drop (Jacob, the Abyssal Kraken and the
  Titan the most). Tuned (`tune()`, any old default reads as new): Thunderstrike 7% / +4 / 10 s, Arrowguard 8%/level,
  Featherstep 30%, Vein Miner 20 blocks. **Accessories**: Diamond Heart 10% (was 8%), Mirror reflect cap 12 (6 hearts,
  was 30) + cooldown 60 s (every Jacob fighter gets one), Miner's Lantern 5 blocks, Green Thumb 20%, Treasure Sense 40,
  Smelter's Glove 30% (`TrinketGear.RETUNE`); lore refreshed through `AccessoryStacks.changedOnes`. Owner-picked values
  (Cleft Horn 0.5%, Ranger Emblem 1%, Guardian's Oath 1%, Featherfall 5) left alone. FaultlineSkills stays.
  Index: 343 entries, the removed bosses/items/minions/discs/trophy gone, achievements Lord of the Deep, Hold the Line,
  Warlord's Bane, Wild Hunter and the three Boss Rush ones removed; First Blood / Slayer of Faultline list the bosses left.
  Tested: scratch `mb/Smoke.java` (MockBukkit 4.116.3 from Maven Central over the built papi: all four plugins enable,
  commands gone/kept, Jacob's config, 343 entries, OldGear sweeps + refunds, every enchant has a source).
- **The Reaches + the Mirror is an item (Deep 1.14.0, Items 1.2.66, Index 1.8.1)**: after the owner's reference map of an
  alien-ocean game (built in that style, NOT a copy of its map, names or art). `Deep/Reaches.java` (pure functions): the
  Sunlit Sea's open floor is a Voronoi map of biomes: sites on a jittered `CELL` 650 grid, borders DOMAIN-WARPED (`warped`,
  `WARP` 190: organic blobs, not polygons), kind by hash from a ring list by distance (`RING1` < 1100: Kelpwood, Ember
  Meadows, Pale Dunes, Lantern Groves, open sea; `RING2` < 2100 adds Needle Fields, Lumen Reef, Hanging Isles; `RING3` adds
  the Drowned Peaks), and the SUNLIT SHALLOWS round the arrival point (`shallows`, r 230 + 70 blend, floor SEA-46). Floors
  blend between sites with exponential weights (`floor`, `SOFT` 16: smooth slopes or cliffs, never steps); materials and
  decoration from the nearest site (`at`). `DeepGenerator.upperFloor` = `Reaches.floor(old open floor)` then the landmarks
  as before. Kinds: SHALLOWS (sand, the old reef's coral, ~45 under the surface), KELP (floor 74, kelp to the surface),
  MEADOW (plateaus on sheer cliffs `plateau` noise, crimson-nylium "red grass" + fire coral, banded terracotta cliffs), BULB
  (lavender floor, LANTERN TREES: dark-oak stalk + a caged sphere of sea lanterns / cyan glass, `bulb`), DUNES (dune ridges +
  `crater`s, arches, whale falls), CRAGS (jagged banded terracotta NEEDLES up to ~85 tall, `needle`), PEAKS (ridged mountains
  to SEA-30), GLOW (deep basin, LUMEN DOMES: purple glass caps with pearlescent froglights on purpur stems, pane strands,
  `dome`), ISLES (deep floor, floating mossy rock islands y 120-240, `isle` = one span per column), OPEN (the old floor:
  sand, prism spires, stacks, arches, whale falls). Feature bases use the floor at their own SITE (`siteFloor`, per-thread
  cache), so they never shear. Exposed rock above y 64 is the kind's own (`under`), not the crust's bands. The SULPHUR SEA is
  a MUSHROOM FOREST (`mushroom`: mushroom-stem trunks, yellow/lime terracotta caps with verdant froglights, ochre-froglight
  gills; on islands too, capped below y 318). Noise `plateau`, `ridges`, `detail` appended LAST in `Noise`. No crust caves
  above y 100 in columns whose floor is over 110 (cost). Ruins and Details only in the quiet kinds (`Reaches.quiet`). Biomes
  per kind (`Reaches.biome`: OCEAN / LUKEWARM_OCEAN added to the provider). Titles on entry (`Outer.reachTitle`,
  `reaches.titles`), chart colours (`Reaches.colour` in `AbyssMap.colour`). Old chunks don't change: delete the
  `faultline_deep` world folder for the new sea. Previews: `tools/previews/reach_*.png` (map + top/side of every kind),
  made by `tools/reach_preview/ReachPreview.java` (MockBukkit + a Proxy ChunkData; ~11 ms/chunk).
  **Mirror..??** (`Items/MirrorGear.java`): a plain ITEM (glass pane, model `faultline:lost_mirror`, PDC
  `faultlineitems:lost_mirror`, no `is_accessory`), no reflect power; old ones are converted on join / any inventory opened
  (`convert`) and pulled out of accessory slots 30 ticks after join (`unslot`, closing an open Wardrobe first); config
  `mirror:` removed. Index: the entry moved to Weapons & Tools. Tested (`mb/Smoke.java`: not an accessory, old one unslotted).
- **The Aurora and the Locust Swarm are gone (Items 1.2.67, Index 1.8.2)**: `Weather.KINDS` = sandstorm, blizzard, eclipse
  (the `Aurora` / `Locusts` classes, the XP / enchant-cost handlers, the farm lookup and `LOCUST_TAG` removed; leftover
  locusts carry `faultline_weather` and are swept on startup). `EventPacks` no longer has an `aurora` pack
  (FaultlineAurora.zip is never sent; the file stays in the repo, unused). /itemsmenu lost both buttons, `weather.aurora` /
  `weather.locusts` / `event-packs.aurora` left the default config (old keys in a server's config are ignored). Index: the
  Locust entry and the Pest Control achievement removed (342 entries), the Discord forward regexes, the guide's weather line
  and `/serverstats` (no "Locust swarms") updated. Tested (`mb/Smoke.java`).
- **Deep 1.14.1 (the sunken anchor)**: `Details.anchor` floated apart in game: the ring sat diagonally off the shank, the
  rotted stock left loose bits beside it, and the chain was a staircase of single links hanging in mid-water. Now the shank
  runs to b+11 with a closed ring on it (b+12..14), the stock is one piece (one side rotted short), and the chain runs out
  through the ring, hangs straight down past the flukes and lies along the real floor (`g.upperFloor` per column, vertical
  links where the floor steps). Already-generated anchors don't change. Preview: scratch `mb/prev` `AnchorPreview`.
- **Caves, orbs, mushrooms; meteors gone (Deep 1.14.2, Items 1.2.68, Index 1.8.3)**:
  **Crust caves** (`DeepGenerator.crustCave`, pure, also used by the plugin): tunnels as before; caverns rarer and smaller
  (c3 > 0.72 on 46x22, was 0.64 on 60x26: halls a hundred blocks long), broken up by ROCK PILLARS (`cavePillar`, grid 9, 45%),
  and at least 7 blocks of rock over every cave (was 3). `decorateCrust` (now with world x/z): gravel/clay and moss patches by
  noise, cobbled rubble, exposed ore (coal/copper/iron/gold/lapis), magma cracks with down-bubbles, stalagmites, rubble
  slabs/stairs, boulders, amethyst, dead coral fans, bone, lichen + pickles; stalactites and lichen overhead.
  **Cave caches** (`DeepGenerator.cacheSpot(seed, cx, cz)`, pure: `CACHE_CHANCE` 2.5% of chunks, a crust cave floor with rock
  overhead, never by a chimney / in the Trench / over the build area; `LOCKED_SHARE` 40%): a chest on a POLISHED DEEPSLATE plinth
  + lantern (open) or a CHISELED DEEPSLATE plinth + soul lantern (locked). The crust's old random Dark Loot chests are gone (the
  abyss mound-tunnel chests stay, 17.5% of chunks). `Deep/CaveCaches.java` (`caves:` config): finds a cache by position; locked =
  needs a DEEP CACHE KEY in hand (PAPER, model `faultline:drowned_vault_key` + glint, PDC `faultlinedeep:cache_key`; used up, block
  PDC `faultlinedeep:cache_unlocked`), can't be broken/blown up while locked; the first open runs Items' new
  `darkloot fill <world> <x> <y> <z> [rare] [player]` with `caves.rare-chance` 0.01 (Dark Loot with a 1% rare instead of 0.1%,
  marks `dark_loot_done`, broadcasts a rare). Keys: Dark Ocean creatures killed by a player in CAVES/ABYSS, `caves.key-drop-chance`
  3%; `/deep give cache_key`. Index entry (consumables). About 1.4% of chunks end up with one (some rolls find no cave).
  **Lantern trees / lumen domes cut in half**: each column drew only its own biome's features, up to its own floor + reach, so a
  tree at a biome edge or over lower ground was sliced (orbs in half, stalks in floating pieces). Now `Reaches.tall` (bulb +
  dome) runs in every Reaches column, each feature only from a site of its own kind (`siteKind`, cached), up to its real top
  (`tallTop`); crag needles still follow the column's floor.
  **Sulphur mushrooms** (`Reaches.shroom/mushroom/mushroomTop`): three caps per site, DOME (spotted, rayed gills), OPEN (wide flat
  disc, rim turned up, glowing gill rays) and BELL (tall round cap, a lacy mangrove-root veil); swollen rooted foot, a ring under
  the cap; pale bone spots, glowing verdant rims; only from sites with Sulphur weight > 0.5, drawn up to their real top (no more
  cut caps). BRACKET MUSHROOMS on the cliffs (`Reaches.bracket`, pass `DeepGenerator.brackets` from a 24x24 heightmap, so they
  match across chunks): half-disc shelves in tiers of 9, yellow tops with bone spots, glowing lime rims, gills underneath.
  **Meteors removed** (Items): no strikes, guards, loot or `/meteor` (command + `items.meteor` permission gone, `meteor:` config
  ignored). `Meteor.java` is now only `cleanUp` (startup: leftover `faultline_meteor` guards removed, a crash's crater in
  meteor.yml healed, file deleted) + the `legacy()` text helper. Index: Molten Husk / Meteor Crawler / Star Sentinel entries and
  the Stargazer / Star Collector achievements removed (340 entries with the new key), `/serverstats` and the guide/Discord
  forwards updated. The Meteor Pendant cosmetic (FaultlineCosmetics) has no source any more.
  Old chunks don't change: delete the `faultline_deep` world folder for the new caves, caches, trees and mushrooms.
  Previews: `tools/previews/fix_*.png` (scratch `mb/prev` `Prev2`, `BrCount`). Tested (`mb/Smoke.java`).
- **Totem limit + pearl cooldown (Items 1.2.69)**: `Items/TotemLimit.java` (`totem-limit:`, data `totems.yml`): a totem popped
  because of ANOTHER PLAYER (`playerBehind`: melee, their projectiles, tamed pets, TNT they lit; read from the victim's
  `getLastDamageCause()`, else a hit by a player in the last 0.6 s) counts 1/4..; at `max` (4) the next one is cancelled in
  `EntityResurrectEvent` (HIGH, ignoreCancelled: it only fires uncancelled when a totem is there) = they die, with "4/4 Totems
  has been popped, this totem wont work". Mob / fall / lava pops never count or get blocked. Holding a totem (either hand) at the
  limit warns once per totem (`warnHolders`, every 10 ticks). `reset-on-death` (true) puts it back to 0. `/totems` (players:
  own count; `items.totems` (op): `<player>`, `set <player> <n>`, `reset <player|all>`, `limit <n|off>`, `on|off`, written to the
  config). ENDER PEARLS (`PvpLimits`, `pvp-limits.ender-pearl-cooldown-seconds` 7): the throw (`ProjectileLaunchEvent`) sets
  `setCooldown(ENDER_PEARL, 140)` a tick later (the game puts its own 1 s on after the event); a right-click with a pearl still
  cooling down is denied (`pearlReady`, kept over relogs and re-applied on join). Survival/adventure only. Tested (`mb/Smoke.java`:
  4 pops work, the 5th doesn't + the warning, a fall pop at 4/4 still works, holding warns, set 2, death reset, limit off,
  140-tick pearl cooldown, early throw refused, works again after 7 s).
- **Ships 1.6.11 (land cannons pointed backwards)**: an ItemDisplay draws its item turned 180 degrees round Y (ship cannons
  already make up for it: the `facing=south` ones get `FLIP`), but `LandCannons.transform` didn't, so on Java the barrel
  pointed behind the cannon while it fired forwards. Now `rotateX(pitch).rotateY(PI)` (checked: muzzle = the cannon's
  facing, aiming up lifts it). The Bedrock stand model was right and is unchanged.
- **Emotes (Items 1.2.70, Index 1.8.4 = guide line)**: `Items/Emotes.java` (`emotes:`, crash data `emotes.yml`, perm
  `faultline.emote` default true). `/emote` (`/emotes`, `/em`) = a chest menu (Bedrock: a form); `/emote <id>|stop|list|camera
  on|off|join <player>`. The body is a MANNEQUIN (`EntityType.MANNEQUIN`, spawned by type; tag `faultline_emote`, non-persistent,
  no gravity, immovable) wearing the player's skin (`ResolvableProfile` of their profile), name and armour COPIES (drop chance 0,
  death drops cleared). Animation = per-tick keyframes (`frame()` writes wants: fwd/side/lift offsets, yaw, head pitch, pose
  STANDING/SNEAKING/FALL_FLYING, a pose item, riptide, scale; `apply()` puts them on, never into a wall: `lastGood`) + swings,
  beat-synced note-block music (`beat()`: 16-step kick/snare/hat/bass), particles, floating TextDisplays (`floatAt`, props).
  Arm poses come from invisible items (`poseItem`: model `faultline:gui/blank`, a CONSUMABLE component with an
  `ItemUseAnimation`, used via `startUsingItem`): `crossbow` (charged crossbow = both arms out), `goggles` (SPYGLASS),
  `handout` (BRUSH), `raise` (TRIDENT), `chest` (BLOCK), `mouth` (TOOT_HORN). The client derives a living entity's BODY yaw
  (no packet): it follows the head only past 75 degrees or on a swing, and turns toward movement. Emotes: griddy, aura (Aura
  Farming), sturdy (Get Sturdy), birdbrain (loop up to `max-seconds` 60), and DUOS dap (72 ticks) / hug (96): the host WAITS
  (hand/arms out, a TextDisplay prompt, nearby Java players get a [JOIN] chat button, Bedrock within `duo-range` a form) for
  `duo-wait-seconds` 20; joining = right-click the mannequin, [JOIN] (`/emote join <host>`), or picking the same duo emote
  within `duo-range` 6. The partner's body goes `stand()` 1.6 from the host toward them (else the host's front/sides), both
  face each other, `leader` plays the shared effects. CAMERA (Java, `emotes.camera` + per-player PDC `faultlineitems:emote_camera`):
  spectator + `setSpectatorTarget` an ItemDisplay (tag `faultline_emote_cam`, teleport duration 3) flying `shot()` per emote
  (orbit, Aura's low push-in, Sturdy's low fast orbit, Birdbrain's high angle, duo two-shots from both sides), pulled in
  before any solid block; sneak (PlayerStopSpectatingEntityEvent) stops. Bedrock or camera off = stays put in their mode,
  hidden (`hidePlayer`), moving / using / dropping stops it. ANTI-GLITCH: any damage to the mannequin is cancelled, ends the
  emote (both, for a duo) and lands on the player (`p.damage(amount, DamageSource)`, `Camera.noteFight` for both sides);
  damage to the player ends it; refused in combat (`Camera.refuse`), in the air / water / riding / gliding / vanished / in
  /camera / racing / without headroom / on cooldown (server ticks); spectator hotbar teleports and spectating anything else
  are blocked; another teleport ends it then still happens (next tick); game mode changed by staff ends it without moving
  them; world change, quit, shutdown, a crash (emotes.yml on join) put them back exactly where they stood in their old
  mode; a move error ends the emote with "[Emotes] <id> broke at tick N: <error> at <method>:<line>". Tested (scratch
  `et/EmoteTest`: all 6, hit forwarding, combat refuse, sneak, tp, quit, armour drops, camera off, dap + hug joins, timeout).
- **Emotes loop (Items 1.2.71)**: every emote loops until you stop it (`emotes.max-seconds` 0 = no limit; a server config
  still saying 1.2.70's 60 reads as 0): Dap Up repeats its 72-tick sequence (`t % 72`), Hug holds and sways the embrace
  (ticks 14..73 looped). One partner stopping (sneak, /emote stop, a hit) ends both. Elbows can't bend: the body is a vanilla
  mannequin (one-piece arms); bendy limbs with the player's skin need a client mod or a resource-pack core shader rig.
- **The bendy emote body (Items 1.2.72)**: `Items/EmoteRig.java` + `FaultlineEmotes.zip` (built by `python3 tools/emote_pack.py <repo>
  --check <dir with 26.2's shaders/include/*.glsl>`; `--check` compiles all 128 define combos of both stages with glslangValidator).
  Technique, part ids and UV tables from Stable Player Display by bradleyq (CC0; credited in the pack's CREDITS.txt), ported from
  1.21.8's to 26.2's `core/entity.vsh/.fsh` (pack format 88; 26.2's vanilla shaders: misode/mcmeta `26.2-assets` on GitHub). Each
  body part is an item display (THIRDPERSON_RIGHTHAND) holding the player's PLAYER_HEAD (their profile) with item model
  `faultline:emote/<part>` (`slim/` variant via custom_model_data string "slim", from `PlayerTextures.SkinModel`); its
  translation is lowered by 1024 x part id (0 head, 1 r arm, 2 l arm, 3 chest, 4 r leg, 5 l leg, 6 r forearm, 7 l forearm,
  8 waist, 9 r shin, 10 l shin) and the shader moves it back and paints that part of the skin (inner + outer layer). Part
  cubes hang DOWN from the display (head sits on it), x/z centred; limbs/torso scaled 0.9375 on Y. Rig frame: x = right,
  y = up, -z = front; `face = rotY(PI - yaw)`. FK in `solve()`: pelvis -> waist -> chest -> head / upper arms (shoulder 2 px
  under the arm top) -> forearms; pelvis -> thighs -> shins. `Pose`: root offset, body yaw, pelvis + per-joint euler
  (`limb()` = forward / outward / twist, mirrored for the left side; `lean()` for upright parts). Updated every tick with
  interpolation 2. `Emotes.rigPose()` builds every emote's pose from the frame's wants (crouch with knees, swings with elbows,
  the arm-pose items) + its own bends: `griddyRig` (hand-keyed: heel kicks, bent knee under the dip, elbows ~85 pumping,
  chest twist, head nods, the two-handed goggles), `auraRig`, `sturdyRig` (knee lift before each stomp), `birdRig` (chicken
  wings), `dapRig` (arm round the back), `hugRig` (forearms curl round). WHO SEES WHAT (`viewers()`, every 10 ticks):
  `rigViewer` = Java + FaultlineEmotes.zip loaded (`packLoaded`, PlayerResourcePackStatusEvent for `Emotes.PACK_ID`) +
  client protocol in `emotes.rig-protocols` [776 = 26.2] (ViaVersion by reflection, none = native) + not `/emote view
  classic` (PDC `faultlineitems:emote_view`): they see the rig (+ a name TextDisplay + an Interaction hitbox, since the
  mannequin is hidden from them); everyone else sees the mannequin. Rig parts are `setVisibleByDefault(false)` AND hidden by
  hand from everyone present at spawn. Hitting the hitbox (PrePlayerAttackEntityEvent) = `hitLands()` with their attack
  damage x swing charge (the mannequin's damage path uses the same method). The pack is sent from `applyTextures` (after the
  music pack) only to rig-capable games: `item-textures.emotes-url` (code default = raw main FaultlineEmotes.zip),
  `emotes-hash` (empty = PackHash works it out). Iris/OptiFine shaders or another version = they just see the mannequin
  (their client still loads the pack; `/emote view classic` if the bodies look broken). UNTESTED IN A REAL CLIENT: the
  shader compiles and links for every variant, but the vertex order / render type of a skull in an item display in 26.2
  is assumed to match 1.21.8's. Previews: `release/previews/emote_*_bendy.mp4` (scratch `vid/render_rig.py` draws the
  dumped transforms). Tested (scratch `et/EmoteTest`: 81 checks incl. 11 parts in their 1024 bands, finite transforms,
  hidden without the pack, shown once it loads, view classic/rig, hitbox hit forwarding, duo = 22 parts, cleanup).
- **The Griddy, 1:1 (Items 1.2.73)**: keyed to the real dance. Both bodies share the timing (`GRIDDY_STEP` 6 ticks a tap = ~100 BPM
  in eighths, `GRIDDY_BAR` 16 steps: 12 traveling heel taps (`griddyTravel`: 0.85 forward), then 4 steps of goggles while it
  skips back to the start so the loop lines up). `griddyRig`: hop-skip (`up` lands on each tap, lifts between), the tapping
  leg kicks out nearly straight on its heel (thigh 42) while the support knee bends (18 / -38), loose slightly bent arms
  swing opposite the legs and cross low in front of the hips, chest counter-twists, torso leans in, head watches the feet;
  GOGGLES: elbows up and out, forearms upright beside the face, hands on the eyes (angles SOLVED: scratch `vid/ik.py` =
  the rig's FK in Python, a grid search for the hand on the eye + forearm-upright penalty: R_ARM limb(120, 60, 50),
  R_FORE limb(50, -30, 20), mirrored). Previews `release/previews/emote_griddy_bendy.mp4` + `emote_griddy_front.mp4`.
- **Emotes walk with you (Items 1.2.74)**: the shader body drew as loose cubes in a real 26.2 game (owner's screenshot) and
  never showed armour, so it's OFF: new key `emotes.bendy-body` (default false; `bendy()`; the old `emotes.rig` key is
  ignored so a server config still saying `rig: true` can't turn it back on) and FaultlineEmotes.zip is no longer sent while
  it's off. Everyone sees the MANNEQUIN (skin + armour copies). The CAMERA IS GONE (`cameraPref` always false, the menu
  slot is a help sign, `/emote camera` says it was removed). SOLO emotes WALK WITH YOU (`walks(r)`, `follow(r)`: each tick
  the base = the player's spot and look yaw, the real player stays hidden, F5 to watch); SNEAK stops (`onSneak`); swimming,
  gliding, riding, flying or water ends it. Duos still stay on their spot (walking off cancels). Bendy limbs with armour on
  vanilla clients are impossible server-side: Essential does it with a CLIENT MOD. Tested (scratch `et/WalkTest`).
- **Gunnery (Ships 1.6.12, `Ships/Gunnery.java`, `gunnery:` + `cannon.traverse/min-elevation/max-elevation`)**: every
  cannon aims up and down now. SHIP GUNS have a laid aim per cell (`Ship.aim` = {traverse +left, elevation +up} degrees;
  `Ship.transform` turns the barrel `rotY(trav) * q0 * rotX(elev)`; `gunDir/gunCenter/gunMuzzle`). Quick fire (right-click a
  Cannonball on board) swings the nearest ready gun on that side to where you look (traverse 35, elevation -10..40) and
  fires (`layGun`, `fireGun`). MANNING: sneak + right-click with a Cannonball within `gunnery.reach` 2.8 of a ship gun
  (owner/crew, not riding) or a land cannon (`mayUse`): you're held in place (MOVEMENT_SPEED + JUMP_STRENGTH -1
  MULTIPLY_SCALAR_1 modifiers `faultlineships:gunner`, removed on leave/quit/death/world change/disable/join), W/S elevation,
  A/D traverse (land: free 360 yaw, elevation -20..45), Sprint = 0.35 degree steps (else 1.4/tick), hotbar scroll (cancelled)
  = powder charge Light/Standard/Heavy (speed x0.7/1/1.3, reload x0.8/1/1.35), Jump edge or right-click = fire, Sneak (after
  letting go of it once) = leave. Only the gunner sees the predicted arc (snowball physics: drag 0.99, gravity 0.03, stops at
  solid / unloaded blocks) + a red landing ring, and an action bar (elevation, traverse/bearing, charge, range, READY). One
  gunner per gun; others get "Someone's manning that gun." Pushed past `leave-distance` 4.5, the gun gone or the ship wrecked =
  let go. `LandCannons.turn(c, yaw, pitch, eps)` for fine steps. Tested (scratch `gt/GunTest`: man, hold sneak, W/D/fine,
  clamp, Jump fire + ball used + upward shot, scroll = heavy x1.3, reload, arc, leave, stranger, distance, quit).
- **The Kraken: smaller, lighter, never in the ground (Bosses 2.0.1)**: STUCK: `keepInWater` only checked the column under his
  middle, so his wide head swam into cliffs, ledges and cave walls and sat there buried. Now `unwall()` (not during the intro)
  tests 72 points round his head (`headR` = 3.5 x scale/4, 12 directions x 2 rings x 3 heights, `solidAt`, unloaded = solid),
  pushes him out and kills the speed going into rock; buried 2 s = moved to the nearest open water his head fits (`openWater`,
  `fits`, logged "[Kraken] was stuck in the ground"); the floor clamp uses the highest floor under the edge of his head too
  (`ringFloor`, every 4 ticks); a summon whose home doesn't fit his head moves it. LAG: the Abyssal Kraken was scale 40 (a
  70-block head, view range 16 = drawn from ~1000 blocks) and every one of his ~77 displays sent a teleport + transformation
  every tick: now `abyssal.scale` 14 (3.5x; `acfg(path, old, new)` reads 1.9.0's defaults as the new ones: hit-scale 2.2->1.5,
  move-scale 2.2->1.4, reach-scale 2.5->1.6, station 50->20, station-height 20->8, arena-radius 140->70), view range 6/5, Bedrock
  squid 8, and display packets every 2nd tick (interpolated over 2) and none with nobody within 128/200 (`send()`; the hitbox
  still moves every tick). Tested (scratch `kt/KrakenWallTest`, MockBukkit gaps stubbed with ByteBuddy `kt/Patch.java`: old jar
  had his head buried 461 of 650 ticks, new 0).
- **Blue Obsidian + End portals (Items 1.2.75, Index 1.8.5, FaultlineSMP.zip)**: `Items/BlueObsidian.java` (`blue-obsidian:`,
  data `blue_portals.yml`). Recipe OOO/OLO/OOO (8 Obsidian + Lapis Lazuli, key `faultlineitems:blue_obsidian`) = Blue Obsidian
  (CRYING_OBSIDIAN item, model `faultline:blue_obsidian`, PDC `faultlineitems:blue_obsidian`; never in vanilla recipes:
  `onCraft`). Placed = a real CRYING_OBSIDIAN (hard, blast-proof, immovable) recorded in the chunk PDC (`faultlineitems:
  blue_obsidian`, int array of packed local positions; `blocks` per world for loaded chunks) + a non-persistent ItemDisplay
  overlay (tag `faultline_blue_obsidian` + `faultline_no_bedrock_fx`, scale 1.004, brightness from the air beside it) for Java;
  Bedrock sees crying obsidian. Broken = drops Blue Obsidian (`onDrop` swaps the crying obsidian drop, tool rules kept). A
  closed frame of it, ANY shape (a ring), lit from the inside with Flint and Steel / a Fire Charge, ONLY in THE_END (`onLight`;
  elsewhere an action bar): flood fill of the air in the X or Z vertical plane (`fill`, 4-connected, every border must be Blue
  Obsidian, `max-portal-cells` 441, `min-portal-cells` 2) -> NETHER_PORTAL blocks with that axis, physics off (`onPhysics`
  cancels neighbour updates on our cells; `upkeep` every 2 s puts knocked-out cells back and closes a portal whose frame lost a
  block). Through it (`PlayerPortalEvent` from one of our cells, cancelled): the Overworld (`world` or the main NORMAL world),
  a random x/z in [-max-xz, max-xz] (500), surface (`surface`: not liquid/lava/magma/cactus/fire/powder snow, 2 air above),
  async chunk load (`tryAt`, 15 tries, else world spawn); NOTHING is built on that side (no way back). Entities can't use
  them (`onEntityPortal`); vanilla never builds into our cells (`onPortalCreate`). `/giveblueobsidian [amount] [player]`
  (`items.giveblueobsidian`), /itemsmenu. Pack: `assets/faultline/{items,models/block,textures/block,textures/index}/
  blue_obsidian*` + font providers \ue443/\ue843 (glyphs.yml `blue_obsidian`). Index entry (Weapons & Tools). Not in the
  Bedrock mappings yet. Tested (scratch `bt/BlueTest`: recipe, ring, overlays, lighting in the End only, plain crying obsidian
  ignored, travel within 500 on solid ground with no portal built, physics, self-heal, outer vs frame block breaks, saving).
- **The blue portal + its summoning (Items 1.2.76, FaultlineSMP.zip)**: the purple NETHER_PORTAL fill is gone. A portal's cells
  are LIGHT blocks (`portal-light` 11, invisible, walk-through) + one non-persistent ItemDisplay per cell (`sheet`, tag
  `faultline_blue_portal`, PAPER with model `faultline:blue_portal`: a 1-px-thick plane with an ANIMATED translucent swirl
  `textures/block/blue_portal.png` 32 frames, tileable; brightness 15; turned 90 degrees for Z-axis portals). PAPER base, not
  the crying obsidian item, so the texture stays translucent. An open portal's frame GLOWS (`lit` per world, `setLit`: overlay
  -> `faultline:blue_obsidian_lit`, pulsing cyan veins, 8 frames, brightness 15; dark again on close). Overlays/sheets are
  shown through `model(id)`. SUMMONING (`summon`, a BukkitRunnable; the cells are claimed at once, `ready` false until the
  burst): the click flares (flint, anchor charge, soul flames), a charge runs round the frame both ways in 26-neighbour layers
  from the clicked block (`frameLayers`, 2 ticks a layer, sparks + amethyst chimes rising in pitch), 12 ticks of light
  pouring from the frame to the middle (END_ROD aimed in, beacon activate), the sheet grows out from the middle (each cell
  scales 0 -> 1 over 7 ticks, LIGHT placed), then the BURST (end portal spawn + beacon + a soft boom, fireworks, reverse
  portal, a shockwave ring in the portal's plane growing 14 ticks: `ring`). `ambient` every 5 ticks with a player within 48
  (motes, frame sparks, beacon hum). TRAVEL is our own now (`travelTick`, every 2 ticks): feet or eyes in a ready cell charges
  `travel-ticks` 30 (creative at once; whoosh + particles), then `send`. Close: the sheets shrink away, LIGHT removed, frame
  dark, beacon deactivate. 1.2.75 portals (nether portal cells) turn into blue ones by `upkeep`. Bedrock sees the particles only
  (no displays). Preview `release/previews/blue_portal_summon.mp4` (scratch `bo/anim.py`). Tested (scratch `bt/BlueTest`, 34
  checks: charge progress mid-summon, no travel mid-summon, ready, LIGHT + sheet per cell, full size/brightness, whole frame
  lit, stand-in travel after 1.5 s, self-heal of light and sheets, shrink + dark on close). MockBukkit quirk met again:
  `Block.getLocation()` is the block's OWN Location (adding to it moved the block): build `new Location(...)` instead.
- **Light blue (Items 1.2.77, FaultlineSMP.zip)**: no purple anywhere. `blue_obsidian.png` is icy steel-blue with pale cyan
  glints (also the Index icon); `blue_obsidian_lit.png` is its own look: a paler ice-blue block with white-hot cracks and a
  bright band of energy flowing diagonally through it (16 frames, frametime 2, tileable); `blue_portal.png` is a sky-blue /
  white swirl. Particles: every REVERSE_PORTAL (purple) is GLOW now, the dust colours `CYAN` (150,228,255) / `DEEP`
  (105,195,255). A frame block that lights swells to 1.02 (eased over 4 ticks) with a puff of light-blue dust and snowflakes;
  open frames shed snowflakes (`ambient`). Made by scratch `bo/make3.py`; preview re-rendered.
- **Kingdom head tags (Kingdoms 1.3.0, `Kingdoms/HeadTags.java`, `display.head-tag` / `outlaw-name` / `outlaw-color` /
  `tab-outlaw` / `head-tag-scale` / `head-tag-view-range`)**: a line over every player's name tag = their kingdom in its
  colour, or "Outlaw" (DARK_RED) with no kingdom. A non-persistent TextDisplay (tag `faultline_kingdom_tag`) that FOLLOWS the
  player (teleported to hitbox top + 0.78 each tick they moved, teleport duration 2), not a passenger. Hidden by default,
  shown per viewer every 10 ticks: never to the player themself, nor anyone who `canSee` says can't see them (vanish, emotes,
  /camera), nor while they're invisible / spectating / dead. The tab list shows "Outlaw name" for no kingdom (`tab-outlaw`).
  Bedrock (Geyser) has no text displays: Bedrock players don't see the tags. Tested (scratch `ht/TagTest`).
- **The suggestions batch (Kingdoms 1.4.0, LimboBlackMarket 1.2.0, Items 1.2.78, Deep 1.15.0, Index 1.9.0, FaultlineSMP.zip)**:
  **Treaties** (Kingdoms, `treaties:`): `/kingdom ally <1|2|3> <yes|no|clear>` (`Member.allyVotes`, saved `ally-votes`); kingdoms a and b
  are allied while BOTH want it (`wants`: >= `min-votes` 3 voted and yes > no) or staff forced it (`/kingdoms treaty <a> <b>
  <on|off|vote>`, `treaty-forced`); `checkTreaties` (votes, kingdom changes, every 10 s) announces; allies can't hurt each other
  (`blocked`); a broken treaty keeps PvP off `break-grace-minutes` 5 (`brokenAt`). `FaultlineKingdoms.allies(uuid, uuid)` for
  other plugins. **Kingdom chat** (`KingdomChat.java`, `kingdom-chat:`): `/kc [msg]` (alone = toggle), `/ac` = kingdom + allies
  (AsyncChatEvent LOWEST cancelled, so it never reaches public chat or the Discord mirror); `kingdoms.spy` sees all (`/kingdoms
  spy`). Each kingdom's own Discord channel `discord.kingdom-chat.channels.1/2/3`: /kc is POSTed there by the bot (batched every
  1.5 s, no pings) and MESSAGE_CREATE in that channel goes to that kingdom only (`DiscordGateway.message` -> `fromDiscord`; the
  gateway asks for the message intents when any kingdom channel is set). Tested (scratch `tr/TrTest`).
  **Kill streak cosmetics** (LimboBlackMarket `StreakFx.java`, `streak-cosmetics:`): fire trail at `trail-at` 5 kills in a row,
  a floating Slayer Crown (`faultline:cosmetic/slayer_crown`, ItemDisplay `faultline_streak_crown`, above the kingdom head tag)
  at `crown-at` 10; per-viewer like the head tags. Tested (scratch `st/StTest`).
  **Items 1.2.78**: BACKPACK (`Backpack.java`, `backpack:`): accessory (`/giveaccessory backpack`, recipe LSL/LCL/LLL, model
  `faultline:backpack`), `/backpack` (`/bp`) or sneak + right-click air = 9 slots stored in the PLAYER's PDC
  `faultlineitems:backpack_items` (serializeItemsAsBytes, saved on every click), drops on death. CREATOR MODE (`CreatorMode.java`,
  `/creator`, `creator-mode:`): Where's bar says "hidden", DeathSpot shows distance only, shared /coords reach them masked,
  chat renderer masks coordinates + IPs per viewer (`COORDS` / `IP` regexes; F3 can't be hidden per player). MIMIC PLAYER
  (`MimicPlayer.java`, admin `/mimicplayer [random|<name>|clear|list] [n]`, `mimic-player:`): invisible zombie brain
  (`faultline_player_mimic`) + a MANNEQUIN with an offline player's skin (`faultline_player_mimic_body`) teleported onto it every
  tick; strafes, sprint-jump crits, shield (axes break it), golden apples, pearls, bow, one totem. HAUNTED VILLAGES
  (`HauntedVillage.java`, `haunted-villages:`, Oct 1 - Nov 2): at night near a village (`locateNearestStructure`) 3 waves of
  Restless Spirits (vex) / Haunted Villagers (zombie villagers in pumpkins), then the Lantern Wraith (wither skeleton, 160 hp)
  = Candy (`cosmetic tokens <p> halloween 6`), a Goodie Bag, stat `haunted_villages`; Cursed Jack o'Lantern (/itemsmenu)
  starts one. KRAMPUS (`Krampus.java`, `krampus:`, Dec 1 - Jan 6): Krampus' Bell (BELL, recipe CIC/IBI/CIC) or 0.3%/5 min at
  night; wither skeleton x1.7 + horn/chain/sack displays, 900 hp; Switch, Chain Lash, Into the Sack, Coal Barrage, Naughty
  List, Imps, Winter's Howl; Presents (`cosmetic tokens <p> winter 12`), Mythic + Goodie Bags, stat `krampus`.
  `/holiday [status|haunt [p|stop]|krampus [p|kill]|bell|lantern]` (`items.holiday`). Tested (scratch `nt/NewTest`).
  **Deep 1.15.0**: DEN FESTIVAL (`DenFestival.java`, `den.festival:`, days 1-2 each month or `/deep den festival start|stop|auto`):
  boss bar, lights + chimes, each resident gives each visitor ONE gift per festival (`DenRep.click` asks `festival.gift` first:
  `gifts` roll + Glimmer Pearls + rep +5 + 15% Dark Loot Bag), stat `den_festivals`. CORAL FARMING (`CoralFarm.java`,
  `habitat.coral.farm:`): planted Air Coral blooms (1/grow-minutes a minute, x1.5 near Hydroponics, max 3; chunk PDC
  `faultlinedeep:coral_blooms`), empty-hand right-click = Air Coral Fragments (model `faultline:air_coral_fragment`), `/glimmer
  sell` all year (4 = 1 pearl; also a button in the shop), 4 round a Tube Coral Block = Air Coral. LIGHTHOUSES (`Lighthouse.java`,
  `lighthouse:`, `lighthouses.yml`): Lighthouse Lamp (model `faultline:lighthouse_lamp`, recipe GGG/SHS/PPP) on a tower = a sea
  lantern lighting radius 10 + 1.5 x tower height (max 48) for good (`Ocean.darkZone`), sweeping beam, 3 each.
  Tested (scratch `dt2/DeepNew`). Index: 11 entries (352) + Silent Night, Ghostbuster, Festival Goer, Coral Farmer; icons
  from scratch `icons/make.py` (also the 3 item textures). Not in the Bedrock mappings yet (Bedrock sees the base items).
- **The real mimic + tags lowered (Items 1.2.79, Kingdoms 1.4.1, LimboBlackMarket 1.2.1)**: the 1.2.78 mimic's brain was an
  invisible ZOMBIE wearing the kit: an invisible mob still draws its armour and held items, so a second armour set, a sword and
  a shield floated on the body (owner's screenshot). Now the brain is an invisible VINDICATOR (not undead: Regeneration /
  Instant Health work) carrying NOTHING, ATTACK_DAMAGE 0 and its vanilla melee cancelled (`striking` flag): every hit is our
  `strike` (real cooldown by weapon, reach 3 eye-to-hitbox `reachTo`, hit-select, crits while falling, sprint knockback, W-tap,
  sweeps, Knockback / Fire Aspect). GEAR = the real player's (`Gear`, `capture`): online = right now, offline = snapshot every
  minute + on quit (`mimic_gear.yml`): armour + enchants (armour points / toughness / KB res as attributes from `armorOf`,
  Protection / Fire / Blast / Projectile Protection / Feather Falling as vanilla EPF in `onProtection`), best sword + axe, mace,
  bow (Power, Flame), off hand, and real counts of gaps, god apples, pearls, splash Healing, totems (each pops), wind charges,
  lava/water buckets, cobwebs, blocks, rockets, rod, flint, elytra; their max health (20); no snapshot = `mimic-player.kit`.
  Skills `easy/normal/hard/godlike` (`SKILLS`: reaction, block, hit-select, jump-crit, bow, spread, W-tap, strafe, speed).
  TECHS: MACE (`maceTech`/`smash`: wind-charge slam with air steering, Wind Burst pogo chains, stun slam = axe breaks your
  shield then the mace, elytra + rocket dive, swap to the mace when falling into reach; damage `maceBonus` = vanilla's
  4/2/1 per block + Density 0.5/block/level, Breach x(1+0.12/level), smash knocks back nearby, no fall damage after a
  smash), SWORD/AXE (crit chains `jumpAt`, sweeps, axe on your shield), UHC (`uhcTech`: lava at your feet 1.5 s, cobwebs 5 s,
  rod hit + sprint in, flint and steel, `clutch` water MLG on its own falls, `pillar` to escape) through `TempBlock`s (only into
  air, put back on expiry / clear / shutdown; flows, ignition, burning, spreading, bucket pickups and drops blocked near them;
  `mimic-player.world-techs`). Heals: splash Healing II at its feet (looks down), gaps (god apple when very low), pearls AWAY
  to get room to eat (`eatAfterPearl`), natural regen out of combat, flees + pearls away with nothing left. Kingdom line over
  its name (`kingdomLine` reads FaultlineKingdoms by reflection). `/mimicplayer [random|<p>] [count] [skill]`.
  Head tags: `display.head-tag-offset` 0.45 over the hitbox (1.3.0's 0.78 floated a line above the name; an old 0.78 reads
  as 0.45); the streak crown `streak-cosmetics.crown-offset` 0.55 (was 1.2 = high in the sky). Tested (scratch `nt/NewTest`:
  bare brain, his Prot IV / sword / off hand / counts, EPF 32%, vanilla melee off, 2 totems, mace damage, temp lava back, a
  30 s fight that really hurts him).
- **The mimic, round 2 (Items 1.2.80)**: `MimicPlayer` brain has NO vanilla goals (`Bukkit.getMobGoals().removeAllGoals`):
  every move is ours. `move()` = player movement (sprint speed `skill.speed` x0.9 + Speed, SPRINT-JUMPS on open ground with the
  +0.2 boost, steps up blocks, keeps momentum in the air); `chase()` runs straight at you (pathfinder only when a 2-high wall
  blocks it 10 ticks); `flee` uses it too. The BODY is moved by velocity (= the gap to the brain), teleported only when > 1.2
  behind, so the client animates its legs (it used to be teleported every tick; `setImmovable` removed). Hits: EVERY hit is a
  CRIT (jumps when charged and in reach, swings on the way down) or a SPRINT hit (lunges in + sprint knockback); NO sweeps
  (block removed). After eating it goes straight back in (`fleeUntil`/`eatAfterPearl` cleared). Range `mimic-player.range` 160
  (sticks to its target out to 1.5x; FOLLOW_RANGE = range; pearls in from 14-60). COBWEBS (`webEscape`): a real WATER BUCKET
  poured on the web (TempBlock water, the web gone, bucket back after 11 ticks), else a pearl out, else the sword cuts it.
  ARMOUR: worn, else the best spare of that slot in the inventory (`armourScore`); none anywhere = the kit's
  (`kit-when-bare`). ELYTRA PvP (`elytra-pvp`, needs an elytra + rockets): takes off after anyone 22+ away / flying / 8+ above,
  ELYTRA SWAP (body chestplate -> elytra, armour points drop while flying, `armourFor`), glides with lead, rockets when slow,
  stays ~6 above then dives, hits as it passes (mace = smash), lands near a grounded target; when losing it rockets away
  (`elytraEscape`). `eye(m)` falls back to the brain's eye. `/mimicplayer clear` also removes its pearls in flight. Style
  counts debuff pots. Tested (scratch `nt/NewTest`, with a tiny gravity/ground sim since MockBukkit has no entity physics).
- **The mimic, human pass (Items 1.2.81)**: `elytra-pvp` is OFF by default now (code + config). Human bits in `MimicPlayer`:
  SAFE MOVEMENT (`safeStep`/`safePath`, `HAZARD` set): never walks, strafes, W-taps, lunges or sprint-jumps into lava / fire /
  cactus / magma / campfires / berry bushes / powder snow or off a drop of 4+; looks further ahead the faster it moves
  (`look`), turns 45/90 aside to go round, else stops; SWIMS in water (holds space). MISSES like a player (`whiff`,
  `missChance` easy 25% / normal 14% / hard 7% / godlike 3%: arm swings, cooldown resets, nothing lands). AIM: at your chest
  with a hand shake by skill (`aimJx/aimJy` from `skill.spread`), head turn speed by skill (`turnRate` 22/35/50/65 degrees a
  tick). ITEM SWAP time (`swapTicks` 4/3/2/1 before eating / drinking). Keeps MOVING while eating / drawing a bow / drinking
  (item-use crawl 0.075, backs off + strafes, strafes sideways while drawing far off). ZIG-ZAGS in when you hold a bow /
  crossbow / trident (+-35 degrees) or from far off (+-15). TURNS ON whoever hits it (60%, half its reaction time). IDLE with
  nobody around: looks around and wanders a few steps (`idle`, `idleYaw`). Tested (scratch `nt/NewTest`: a stone floor under
  the mock world, the lava pool walk-round, turning on Ana, elytra test turns the key on).
- **The mimic, every tech (Items 1.2.82)**: `tier(m)` = easy 1 / normal 2 / hard 3 / godlike 4 gates the techs (easy: sprint/crit
  hits, eating, potting, blocking, bow; normal+: pot runs, debuff pots, snowballs, UHC techs, TNT, fire charges, spear lunge,
  trident throws, crossbow, towering, digging; hard+: crystals, anchors, riptide, spear-mace; godlike: double crystal, surround).
  GEAR now also counts END_CRYSTAL, OBSIDIAN, RESPAWN_ANCHOR, GLOWSTONE, TNT, FIRE_CHARGE, a spear (`*_SPEAR`), trident,
  crossbow, pickaxe, shovel (saved in mimic_gear.yml). EVERY drinkable potion is its buff (fire res, turtle master...),
  splashes with a good effect too. STYLES: spearmace, mace, crystal, nethpot / pot (healing-pot kits), nethop / diamond,
  trident, spear, bow, uhc, axe, sword. POT RUN (`potRun`, request): low with heal pots and close = sprints away 6/8/11 ticks
  (looking away), throws the Healing pot down ahead of its own run (it runs into the splash), then `rushUntil` 30 ticks:
  straight back in, +10% speed, no zig-zag, no buffing, spacing 2.5. BOOM (`boomStart`/`boomTick`, `boomSpot` = a cell
  beside them, 3.6+ from itself; `mimic-player.explosives`): CRYSTAL (obsidian TempBlock unless there's obsidian/bedrock
  already, EnderCrystal tagged `faultline_player_mimic`, punched = removed + `createExplosion(6, no fire, no blocks, source
  brain)`; godlike 50% DOUBLE CRYSTAL), ANCHOR (not in the Nether: anchor TempBlock, glowstone charge, then click = power 5),
  TNT (TempBlock, lit with flint / fire charge = TNTPrimed 30 fuse, tagged: `onOurBoom` clears block damage), FIRE CHARGE at
  their feet. Step gap 1/2/4 ticks by tier. SURROUND (godlike): their crystals / anchor in hand = obsidian on 4 sides of its
  feet. SPEAR: LUNGE (dash 0.75+0.2xLunge, jab when in reach, +speed damage), SPEAR MACE (lunge up, slam = maceTech swaps to the
  mace). TRIDENT: throw with lead (Loyalty back after 34-6xlvl ticks, none = gone), RIPTIDE (in water/rain, `riptideTick`,
  SPIN_ATTACK pose), Impaling vs wet targets, Channeling lightning in storms. CROSSBOW: Quick Charge load, Multishot 3,
  Piercing. DIG (`startDig`/`digTick`/`mine`, `mimic-player.dig`, `dig-restore-seconds` 60): walled off while chasing =
  mines the head then feet block with the right tool (pickaxe / axe / shovel tags) at vanilla speed (ceil(hardness x 30 /
  tool speed)), never block entities or hardness > 10; mined blocks are TempBlocks (placed AIR) put back later. TOWER UP
  (`towerUp`): they're 2.5+ up within 4 = jump-places blocks under itself. Tested (scratch `nt/NewTest`: styles, drinkables,
  fire res, pot run, crystal + punch, easy never crystals, anchor, trident + Loyalty, spear lunge, dig + restore, tower; the
  test's physics stand-in floors on blocks and slows in webs).
- **No crystal / anchor / cart PvP (Items 1.2.83)**: the owner: Faultline NEVER does crystal, respawn anchor or TNT minecart
  PvP. The mimic's crystal, anchor and surround techs and its crystal / anchor / obsidian / glowstone gear counts are GONE (the
  "crystal" style too); `boomStart` only does TNT and fire charges (`explosives`). Don't add any of them back. Movement:
  `move()` tries the way it wants then 45 / 90 / 135 degrees aside; each candidate must pass `clearMove` (where that velocity
  really takes its whole hitbox over the next ticks, cells it already stands on ignored, `cellSafe`); round an obstacle it
  COMMITS to one side (`detourDeg`/`detourUntil`, only that side's angles) until `clearLine` (the straight way at full width)
  is clear; the crit-chain hop and air control check for hazards too. Tested (scratch `nt/NewTest`: godlike carrying
  crystals + anchors never places either; the lava pool walk-round passes 6/6).
- **The mimic reads you (Items 1.2.84)**: `read()` in `think` (before towering / the fight): their ACTIVE ITEM (`isHandRaised`
  + `getActiveItem`) = food / potion -> `rushUntil` 15 (punish the eat, normal+), bow / crossbow -> shield up (hard+, if it has
  one); they're under 35% and it's over 50% -> all in; PRE-GAP (hard+): golden apple at < 75% with no absorption, 10 s unhurt,
  they're 5+ away; PEARL FOLLOW (hard+, `onTargetPearl` = PlayerTeleportEvent ENDER_PEARL of its target -> `followAt` after its
  reaction time, throws a pearl there when 8-60 away); comboed 4+ times under 50% (godlike) -> pearls out. In `melee`:
  COMBO BREAK (normal+, `comboTaken` counts melee hits taken since its last hit, `comboGiven` the other way): 2+ in a row, its
  hit not ready = a hard side cut + jump (`breakUntil`); I-FRAME TIMING (hard+): never swings while their `noDamageTicks` >
  half the max (a wasted hit); BACK TO A HAZARD (hard+): lava / a ledge 2.2 behind it = strafes to the safe side; BAIT
  (godlike): a fake jump in while its hit charges. FLANK (normal+, `flank`): several mimics on one player come in at +-40/80
  degrees. `webEscape` and the test's web physics use the whole hitbox (`underNow`). Tested (scratch `nt/NewTest`: i-frames
  wait + hit after, combo break, pearl follow, pre-gap, flank angle; 8/8 runs).
- **Mimic swings, doors, dodging (Items 1.2.85)**: ARM SWINGS: vanilla only plays the swing animation back for mobs / players
  (`updateSwingTime` lives in Mob/Player `aiStep`), so a MANNEQUIN never shows `swingMainHand()` (the owner: "the M1 animation
  doesn't work at all, same for the pickaxe"). `swing(m)` (every old `swingMainHand` call) also draws it with item-use poses
  on a COPY of what it holds (PDC `faultlineitems:mimic_pose`, a CONSUMABLE component): TRIDENT (arm up) 2 ticks, SPEAR
  (thrust) 2 ticks, then the real item back; skipped while eating / drinking / drawing / loading / shielding (`usingSomething`);
  empty hand = an invisible `faultline:gui/blank` paper; `mimic-player.arm-animations`. DOORS (`mimic-player.doors`):
  `openAhead` (in `move`) opens wooden doors (both halves), trapdoors and fence gates in its way like a right-click (swing +
  sound; iron ones left alone), `tickDoors` shuts them 2.5 s later when nobody's in them; walled off (`chaseStuck` > 3) it
  `findDoor`s within 8 and walks to it before digging; `blocks(b)` = solid and not an open door; `diggable` never mines an
  Openable. DODGING (`dodge`, `incoming` from `onShot` = its target's projectiles, not pearls): closest approach < 1.4 in 14
  ticks = shield up (normal+, with a shield) or a sidestep (hard+). TOTEM SWAP (hard+, `totemSwap`, first thing each tick):
  under 35% with a shield off hand = totem in the off hand (`totemHand`: no shield), back at 65%. A shield anywhere in their
  inventory counts as their off hand when it's empty. CUT-OFF (`intercept`, normal half lead): chases where they're going from
  its own tracked `tgVel` (a player's server velocity is mostly 0). MEMORY (`Profile`, `learn`, `mimic_memory.yml` with the
  gear save): shield / bow / eat rates per player: shields a lot -> axe out first (hard+), bows a lot -> always zig-zags in.
  Godlike circle-strafes longer. Tests (scratch `nt/NewTest`; its physics stand-in now does per-axis wall sliding with a
  0.6-wide body, open doors passable, gravity even at zero speed): dodge, shield an arrow, totem swap, cut-off angle, memory,
  door open/through/shut/never chopped, swing poses; 6/6 runs.
- **Mimic: drain, mending, crits, pots, drops, combat (Items 1.2.86)**: BUCKETS are real (`pour()`: the bucket count drops when
  it pours; `TempBlock.owner`): it gets the bucket back only by scooping its own water / lava when the TempBlock expires;
  a PLAYER scooping it first with an empty bucket (`onBucket`, allowed for owned water / lava) DRAINS it: theirs, never back
  (the clutch and self-extinguish used to be free). CRITS (`canCrit`): falling and NOT in a web (whole hitbox, `inWeb`),
  water, on a ladder / vine (`Tag.CLIMBABLE`), blind, riding, or sprint-hitting (vanilla: a web resets fall distance); no crit
  jumps in webs / water. POTS: only re-pots a buff in its last 3 s or when stronger; bad effects mixed into its own potion
  (Turtle Master's Slowness) never count; lingering potions are never its buffs; re-pots only with SPACE (6+ blocks, or hard+
  right after its hit knocked them back; drinkables need 10+). ARMOUR: `m.wear` = its own copies (the kit-when-bare used to
  write into the shared gear snapshot); `onWear` (MONITOR, causes in `WEARS`) wears every piece damage/4 (min 1, Unbreaking
  chance), breaks at max (sound, attributes recomputed). MENDING (`mend`, every 10 ticks, 5+ from the target): pieces with
  Mending repair 2 a point from the copied player's XP (`Gear.xpPoints` = `getTotalExperience`, `xpPool`) then XP BOTTLES
  (`xpBottles`, thrown at its feet, 3-11 points), random damaged piece like vanilla; none = no mending. DROPS
  (`drop-inventory`, `inventory(m)`): killed = its armour as worn, weapons / tools, and every unused consumable + a player's
  XP drop (it copies a real player's gear: that duplicates items, the owner asked for it). COMBAT (`CombatTag.java`,
  `mimic-player.combat-tag`): the mimic hurting you (`combat(tg)` at every damage call; its shots / TNT via the damage
  event) or you hurting it (`onBrainHurt`) = in combat. With DONUTCOMBAT (the owner's combat plugin, softdepend; its own
  listener only tags player-vs-player) it calls DonutCombat's public `tagPlayer(Player)` by reflection = the real tag;
  without it a built-in 30 s tag (action bar, `blocked-commands` incl. DonutTPA's tpa/tpahere/tpaccept, command / plugin
  teleports over `max-teleport` 16 cancelled, pearls fine, cleared on death). DonutTPA has no combat system. Tested (scratch
  `nt/NewTest`, `-Ddonut=<DonutCombat.jar>` loads the real plugin into MockBukkit: the mimic's hit lands in its `combatLog`;
  the harness turns `pack-shield` off (mock players never finish loading the pack = no damage) and the built-in tag off
  outside its own section; physics stand-in: walls before floor, open doors are thin, no standing on them). 8/8 runs.
- **Mimic: mace techs, vanilla M1, fake join (Items 1.2.87)**: MACE: `Gear.breachMace` (a second mace with Breach; the main
  one is the best SLAM mace, `slamScore` = 2 Density + 2 Wind Burst + Breach; saved `breach-mace`, hotbar "breach").
  `smash()`: DENSITY / BREACH SWAP (normal+: a low slam (< 7) or no Density into 15+ armour points = the Breach mace), Breach
  maths `breachMult` (vanilla armour formula before/after armour x(1-0.15/level)), ATTRIBUTE SWAP (hard+: the swing's charge
  comes from the SWORD's cooldown, the mace comes out on the hit's tick). Slams: BACKSLAM (normal+ vs a shield with no axe,
  hard+ when they face it: air control aims 1.4 behind them), STUN SLAM (axe breaks the shield, then the mace). `windJump`
  (look down, wind charge at the feet, vy 1.4). `pearlCatch(m, vel, slam)`: a pearl (FX, tag `faultline_mimic_fx`) + a wind
  charge 3 ticks later = teleported there riding `vel` (fall reset); hard+: SIDEWAYS catch (12-32 away, angled at their cut-off),
  VERTICAL catch (Density mace, roof clear, vy 1.9), DOUBLE HEIGHT (godlike, 2+ charges: wind jump then the catch 5 ticks into
  the climb, vy 2.6, `catchAt`), MID-AIR catch (`airCatch`, falling 10+ with nothing to slam and no water clutch = pearl back up).
  GROUND BREACH SWAP (`breachSwap`, hard+, 15+ armour: the Breach mace on the hit tick, the sword back 2 ticks later). ELYTRA MACE
  IS GONE (the dive and the glide smash removed; elytra-pvp itself stays off). VANILLA M1 (`strike`): attack delay = 20 / attack
  speed exactly (`cooldown()` double: sword 12.5, mace 33.3, axes 20/22.2/25...), charge = (ticks + 0.5) / delay; a slot change
  resets the meter the NEXT tick (`hold` -> `tickerResetAt`, `ticker()`); crits AND sprint knockback need charge > 0.9, crits
  never while sprint-hitting; the crit x1.5 is on the attack only (Sharpness = (0.5 lvl + 0.5) x charge after it); bonus
  knockback = (Knockback + 1 for a charged sprint hit) x 0.5 along its facing (vanilla `knockback()`: half the old speed + dir,
  y min 0.4 on the ground, x KB resistance), then its own speed x0.6 (the base 0.4 comes from the hit). FAKE JOIN
  (`mimic-player.fake-join` / `tab-list`, both true): mimicking an OFFLINE player broadcasts the yellow translatable
  "multiplayer.player.joined" (`announce`: every player + console) and adds a tab-list line (`MimicTab`: the server's own
  ClientboundPlayerInfoUpdatePacket by reflection (Paper is Mojang-mapped): Entry record filled by type, a random UUID, their
  name + skin textures, ping 25-95; new joiners get it on `PlayerJoinEvent`; the real player logging in removes it); removed =
  "left the game" + ClientboundPlayerInfoRemovePacket; killed = a vanilla death line ("death.attack.player") then it leaves 2 s
  later. Mimicking an online player does none of it. Reflection failing = one warning, no tab line (UNTESTED on the live server:
  MockBukkit has no NMS). Tested (scratch `nt/NewTest`).
- **Mimic: the walker + reach techs (Items 1.2.88)**: `MimicNav.java` = A* over the block grid with a player's moves (a node =
  the cell its feet stand in; cells cached per search, unloaded chunks = walls): WALK (8 ways, no corner cutting), STEP (1 up:
  blocks, stairs, slabs; half-steps under a low ceiling need no head room), DROP (off a ledge as far as `maxDrop`: health - 3
  hearts, min 3, max 23, 30 with a water bucket; water landings any height), DOOR (closed wooden doors / gates: +1, opened on
  the way; iron = wall), DIG (feet + head with the right tool, dirt/sand/leaves by hand; player-built blocks cost x4 + 6 so it
  takes the door; never next to water/lava, never block entities), DIG up a step, DIGDOWN (mines its floor), PILLAR (tier 2+,
  blocks), CLIMB (ladders/vines), SWIM. Budget `mimic-player.path-nodes` 2500, range 96; no full way = the partial path that
  gets closest (`navReach` false). `direct()` = about level (|dy| <= 1.2) and `walkLine` clear (same floor, room for the
  body, no hazard / drop of 2+), or within 3.2 and seen: then the old fight / straight chase; anything else (above / below
  them, a wall, a door, stairs) = `navChase` (no more strafing on a ledge above you). Replans when they move 3 blocks (1.5
  close), every 2 s, when stuck. `followPath`: skips ahead to any of the next 5 steps it's in, string-pulls level WALK steps
  (`walkLine`), jumps STEPs, sprint-jumps long runs (`openAir`), slows for drops / doors, air-strafes, mines `dig` blocks first
  (`navDig`, the old digTick), opens doors, centres for DIGDOWN / PILLAR. STUCK (no closer for 25 ticks): out of a wall if in one,
  that edge penalised 40 for 10 s (`navBad`), a hop, replan; 4 in a row = vanilla's pathfinder for 3 s. IN A WALL anywhere
  (`inWall`: feet/head point inside a block's box) 8 ticks = `unwall` to the nearest standable cell 2 round. `towerUp` only
  when the walker has no full path. REACH TECHS (`reachTech`, no full path): WIND HOP (ledge 1.8-7 up within 6, no roof:
  a wind charge, steers onto the ledge on the way down, `hopUntil`), WATER CLIMB (`waterClimb`: from a cell open overhead and
  right beside the edge of their floor (`edgeBeside`); a water TempBlock in its head cell, swims up held on the column, picks
  it up and re-places it above its head, steps onto their floor at the top, scoops the last one back; under their floor /
  out in the open = first `stageSpot` (nearest such cell 6 round, planned to exactly)), PEARL (sees them, 5-60), WIND CHARGE +
  PEARL (`pearlCatch` over a wall, 4-22). BREEZE RODS: counted in the gear (`rods`, saved), out of wind charges = crafts one
  rod into 4 (1 s), dropped on death. REACH FIX: hits are judged from the brain AND the body players see (`reachOf`, max of
  both, 3.0; spear 3.5), the mace slam lost its +0.5, and the body snaps to the brain past 0.6 (was 1.2: the body trailed,
  so hits looked like 4 blocks). Tested (scratch `nt/NewTest`: house door (walls intact), stairs up 6, drop off a 6 ledge,
  dig down through rock (glass walls kept), out of a wall, breeze rods, wind hop, water climb from a wall and from under the
  floor, pearl; 8/8 runs).
- **Mimic walker 2 (Items 1.2.89)**: `MimicNav` new moves: GAP (parkour: a sprint-jump over 1-3 air cells to a standable
  cell level, 1 up (gap <= 2) or 1 down; needs head room; `followPath` runs to the edge of its cell (0.15 past the centre),
  jumps 0.36 + 0.42, then holds 0.3 b/t at the landing in the air: `gapUntil`/`gapStep`) and BRIDGE (`canBridge` = blocks +
  world techs: a block placed under the next cell over a gap, water or lava, `replaceable`; it creeps to the edge, stops,
  `bridgeBlock` = a TempBlock into air/water/lava, put back after 30 s). DROPS are judged by fall DAMAGE (`maxFallDamage`:
  health - 6, 40 with a water bucket; `fallDamage` = (k - 3) x 0 on slime / powder snow / cobweb / water, 0.2 hay / honey, 0.5
  beds). TERRAIN cost (`terrain`): soul sand / honey +1.5, slime +0.8. Sprint-swimming (0.2). PATH BUDGET: all mimics share
  `mimic-player.path-budget-per-tick` 8000 nodes a tick (`budgetUsed`; over it = keeps its old path a tick). FLEE uses the
  walker (`navFlee`: a standable spot ~18 away, turned up to 90 degrees off straight-away, replanned every 2 s) when the
  straight run isn't a clear `walkLine`. Can't reach them at all and no movement tech = `farShot`: a WIND CHARGE at them (a real
  WindCharge entity; knocks them off a pillar), the ROD (hook, 8 ticks later reel: + 0.1 x the gap), the BOW, snowballs.
  Tested (scratch `nt/NewTest`: 3-wide parkour gap with nothing to bridge, a 6-wide gap bridged (3 blocks, then a jump), wind
  charges + rod at Ben up a 10-high pillar; 8/8 runs).
- **Mimic 1.2.90 (Items): combo techs, pearls, ladders, cover-up, the hunt**: COMBO (`comboTech`, before the normal swing):
  D-TAP (hard+: they're <= 7 hearts holding a totem, spear + mace/sword: spear hit, 2 ticks later the other with their
  i-frames reset), SPEAR STUN SLAM (shield up, in `spearReach()` = `mimic-player.spear-reach` 4.5: shield on cooldown 100, then
  windJump slam / axe), BACKSTAB (shield up, 2.5-7, Lunge spear: lunges to 1.3 behind them), WIND CHARGE CANCEL (they're
  dropping on it / jumping in for a crit: `windAt` their feet), GRAPPLE (rod + mace: reel 0.1 x gap, then windJump slam), SPEAR
  REACH SWAP (3.0-4.5: spear out, hard+ swaps to the sword/axe for the hit). SPEAR DASH (`spearDash`, long clear run 7-30) +
  LUNGE SWAP (`lungeSwap`; `lungeTicks` = the server's `pvp-limits.lunge-cooldown-seconds`, min 10 / 50 below hard). TRIPLE SWAP
  (godlike + spear: slam reach = spear reach). WIND AIR (`windAir`): MOMENTUM BREAK (falling past its safe height, ground
  within 2, no water: charge at the ground, vy 0.55, fall reset) + WIND RESET (godlike, far target: back up toward them).
  WIND CHARGE BLOCK (`dodge`: a charge knocks an incoming projectile back). SWEEP (vanilla, only when someone's within 1 of
  its target: standing, not sprinting, charge > 0.848, sword; 1 + dmg x Sweeping Edge ratio; `sweepTargets`; the old
  "no sweeps" rule is gone). S-TAP (hard+ backs off; W-tap below), S-CRIT (`scritAt`: hit = hops back, crits them coming in),
  UPPERCUT (hits at its jump peak). ELYTRA DIVE BOMB (`mimic-player.elytra-mace` false: `startBomb`/`bombTick`). PEARLS:
  `solvePearl` = vanilla projectile physics (move, x0.99, -0.03) simulated per pitch -45..80 with block hits (`pearlLands`);
  chasing throws only land within 2.5 (`throwPearl(m, to, exact)`); cooldown = `pvp-limits.ender-pearl-cooldown-seconds`
  (`pearlTicks`, was 15 s); PEARL FOLLOW for normal+ (`followPearl`, early in think, waits up to 3 s for its pearl, skips
  walkable ones). LADDERS: full steering on climbables (was weak air control = stuck at the top), CLIMB steps off toward
  the next step, hits while climbing / in water. STUCK / TRAPPED (`escape`): pearl to them (seen) > mine out toward them
  (`navDig`, a staircase if they're above) > pearl out to open ground; trapped (`trapped`: < 8 walkable cells 4 round) and
  hit = `escapeAt`. SWIMMING FIGHT (`swimAt`: 3D at their chest 0.2, space up / dive down, climbs onto the bank). STUCK SWING
  POSE: `follow` restores the real item when a pose item outlives `poseUntil`. SWINGS: the pose item goes in hand, the use
  starts a tick later (the client used the OLD item when both came in one tick) and is held longer (7 ticks). RUNNING
  (`runTricks`): BLOCK TRAIL (blocks behind it, feet then head, never in a body: `occupied`), WIND DASH (hard+). COVER UP
  (`startCover`/`coverTick`/`openCover`: low with food, them within 6, blocks: 4 sides x 2 + roof, their side first; eats
  inside; opens their side when healed / breached). HEAL RUN (`healRun`: food but nothing to make room: runs until 6+ off,
  then eats). TAB + TAG: the tab line has "[Kingdom n] Name" / "Outlaw Name" like FaultlineKingdoms (`tabName`, the
  UPDATE_DISPLAY_NAME action through `PaperAdventure.asVanilla`); the skin arrives later for uncached offline profiles, so the
  entry is re-sent once `update()` completes; the head tag is rebuilt every 2 s if gone and its text refreshed; a failure to
  read FaultlineKingdoms is logged once ("[Mimic] couldn't read FaultlineKingdoms..."). THE HUNT (`/mimicplayer hunt <player>
  [mimic]`, `hunt` alone = where players hang out, `hunt stop`): `MimicHunt.java` (data `mimic_world.yml`) samples every
  minute each survival player's world + 64-block cell (decays 0.999 a minute; `favouriteWorld`, `hotspot`) and records every
  `PlayerPortalEvent` (the portal block + where they came out; `portalTo`, `anyPortalTo`); `findEndPortal` = locateNearestStructure
  STRONGHOLD + async chunk snapshots for an END_PORTAL_FRAME (cached). Hunting: any range/world; within 64 = the normal
  fight; else `travel`: other world = `toWorld` (a recorded portal; the End's stronghold portal: `endPortalInside` fills
  empty frames with its Eyes of Ender (`eyesLeft`, counted from ENDER_EYE) and lights it; the End's exit fountain; walks in,
  60 ticks in the portal with no vanilla trip = teleported to where players came out, the End's platform built if missing);
  same world: elytra (`flyTo`: cruise ~30 over the ground, rockets only above `hunt.keep-rockets` 4) over `hunt.fly-over` 150,
  else 40-block legs on the walker (`navGoTo`, pearls over blockers only above `hunt.keep-pearls` 4); underground = `digDown`
  (centred, mines below, a block over its head each drop, never into lava/water). Plugin chunk tickets 7x7 round it
  (`keepLoaded`, `hunt.load-radius` 3) so it ticks with no one near, released on stop/remove/death. digTick runs while
  travelling too. Tested (scratch `nt/NewTest`: pearl solver flat / pillar / over a wall, normal pearl follow, ladder, boxed-in
  mining out, reach swap vs none, D-tap, wind block, sweep, momentum break, spear dash, dive bomb, cover up + eat, block
  trail, heal run, swimming up, hunt at 300, activity world, recorded portal to another world, dig down to a buried end
  portal + sealing + into the End, elytra travel keeping 4 rockets; 8/8 runs).
- **Mimic hits like a player (Items 1.2.91)**: the game scales damage from MOBS by difficulty before plugins see it (x1.5 on
  Hard, min(d/2 + 1, d) on Easy), so on Hard every mimic hit was 1.5x a player's ("his strength got buffed").
  `onMimicHitsPlayer` (EntityDamageByEntityEvent LOWEST; damager = its brain, a projectile it shot, its TNT) undoes it
  (`undoDifficulty`; `mimic-player.player-damage` true). `/mimicplayer debug` (per admin, `hitLog`): every mimic hit on a
  player in chat: the raw number, the scaling undone, how it was made (`lastHitInfo`: weapon base, Strength, charge, crit,
  Sharpness, sprint hit, reach; mace: fall, Density, Breach) and what they lost after armour. Tested (scratch `nt/NewTest`).
- **Boss enchant caps (Items 1.2.92, Index 1.9.1)**: an item holds at most `enchants.max-per-weapon` 2 different boss
  enchants (swords, axes, tridents, bows, pickaxes) and `enchants.max-per-armor` 1 (helmets, chestplates, leggings, boots);
  0 = no limit. `Enchants.combine` refuses a NEW enchant past the cap (upgrading one it has still works; the anvil shows
  "already has n/n" in the action bar). Gear over the cap (`trim`: keeps the highest levels, stable order) is fixed by
  `sweep` 2 s after join, every 5 s, and when any inventory opens (+ the opened real container / ender chest, bags to the
  opener): one Dark Loot Bag (`DarkLoot.bag()`) per enchant removed (x stack size), a chat line, "[Enchants] trimmed"
  in the log. `enchants.enforce-caps: false` turns the sweep off. Tested (scratch `nt/NewTest`).
- **Mimic: running, spectating, travel, mining (Items 1.2.93)**: RUNNING AWAY (`navFlee`/`fleeSpots`): 16 ways x 14/22 out,
  standable spots scored by distance from them (never toward / past them), out of their sight there (`clearSight`, a block
  walk: +12), openness (`openness`, 7x7 standable columns; < 14 = dead end -25), lower ground, keeping its pick; top 3
  planned, a path passing within 2.5 of them thrown out; replanned every 1.5 s / when cut off. Cornered (wall, nowhere
  open, them within 3.5) = turns and fights. `fleeTricks`: pearl out when they catch up (`pearlOut` = a pearl that really
  lands on the best flee spot 12+ off, else straight away), jukes (hard+), a cobweb behind (normal+). Faces where it runs
  (`runYaw`) with a glance back every 2 s. EATING: only with room (9+ off, or 6+ out of sight, not hit for 1 s); low with
  food and pearls within 9 = pearl out first; HIT WHILE EATING (or them within 2.8, normal+) = stops (keeps the apple) and
  pearls out / runs. TRAVEL faces its way (`runYaw`; it used to look at random `idleYaw`s) and never `idle()`s mid-trip.
  ELYTRA: `hunt.fly-over` 48 (old 150 reads 48), `keep-rockets` 2 (old 4 reads 2), takes off with a wind charge and glides
  when it has no spare rockets (not in the End: needs a rocket), looks 48 ahead for terrain (`solidSurface`, climbs before
  a hill, pulls up at a wall), glides without rockets (no climbing, trades height for speed), lands on a dry spot picked once
  (`landSpot`) within 32; over the VOID (End) never below its destination + 12 and spends a reserve rocket rather than sink;
  in a fight it flies to anyone 32+ off or across a void (`voidBetween`). The Nether: no elytra. Walking: `goLeg`/`legGoal`
  (9 headings 32 out: dry, no lava, under trees (`MOTION_BLOCKING_NO_LEAVES`), climb costs; stuck 8 s = legs turned
  60/-60/120/-120 + a pearl ahead); UNDERGROUND (`underground` = 7+ blocks over it) legs stay at its level working toward the
  goal's height (a tunnel, not a staircase to the surface); `travelLeap` = pearl hops (pearls > keep + 2) and wind leaps
  (charges > 2). PORTALS: `toWorld(m, world, dest)` takes the portal its quarry last used (`MimicHunt.lastUsed`), else
  `bestPortal` (walk to it + walk from its exit to dest); NETHER SHORTCUT: an Overworld trip over `hunt.nether-over` 500
  goes via recorded portals when that's 30%+ shorter (`viaNether`). STRONGHOLDS: `findEndPortal` scans 11x11 chunks
  (`scanAround`), heads to the located stronghold (`strongholdCenter`) while searching and rescans round itself within 80.
  `/mimicplayer hunt <target> <mimic> [skill]` SPAWNS that mimic when none is out (the owner hit "No mimic of X out").
  SPECTATE (`MimicWatch.java`): `/mimicplayer spectate [name|#n|next|stop]` = spectator camera on its body (re-attached /
  teleported when it goes far or to another world; sneak = free cam kept within 64), action bar = name, skill, health,
  `doing(m)`, world/xyz; stop / quit / last mimic gone = back where you were in your old mode (PDC `faultlineitems:mimic_watch`,
  restored on join after a crash); changing game mode yourself ends it in place. MINING: `breakTicks` = vanilla (tool speed +
  Efficiency, Haste, Fatigue, /5 underwater without Aqua Affinity, /5 in the air; /100 rule = no tool for stone = can't),
  recomputed every tick as `digProgress`; reach 4.6 from the eyes (was 3.5 from the feet: it gave up on head blocks); crack
  animation (`sendBlockDamage`), looks at the block, stands still; never mines next to lava / water (all 6 sides, live and in
  the planner); gravity blocks stacked over a cell add their cost; new DIG-DOWN-A-STEP move (stairs down, not pits).
  Tested (scratch `nt/NewTest`).
- **Mimic fights (Items 1.2.94)**: a mimic's opponent is any `LivingEntity` now (`Mimic.target`, every `tg` param): a player or
  another mimic's BRAIN. What it reads off a mimic foe goes through helpers that map the brain to its `Mimic` (`mimicOf`):
  `blocking` (its shield up), `sprinting`, `mainHand`/`offHand` (the body's equipment), `usingNow` (eating / drinking /
  drawing / loading), `breakShield` (an axe knocks a mimic's shield out: `shieldOffUntil`), `attackCharge`, `facing` (the body's
  look), `nameOf`; `combat(LivingEntity)` only tags players; `learn`/`Profile` only remember real players. Teams: `Mimic.team`
  (0 = not fighting) + `fightId`; `foeOrNearest` picks the nearest living mimic of another team in the same fight (players are
  ignored, and a player hitting a fighter doesn't turn it), else ends the fight; `fightDeath` (from `onDeath`) / `endFight`
  announce "[Mimic fight] X wins!" to admins + players within 96 and clear the teams. A mimic's death line names the mimic that
  killed it (`lastHitBy`). Mimic foes' pearls are followed (`onPearl`), their shots dodged (`onShot`), `onTarget` allows mimic
  foes. Commands: `/mimicplayer duel <player> <player> [skill] [skill]` (spawns both 10 apart where you look),
  `fight <mimic> <mimic>`, `fight <a,b> vs <c,d>` (teams), `ffa` / `fight ffa` (every mimic within 64 of you), `fight stop`.
  Tested (scratch `nt/NewTest`: duel to the death, bystander untouched, ffa teams, stop).
- **Mimic flies, swims and swings like a player (Items 1.2.95)**: PLAYER BODY (`MimicBody.java`, `mimic-player.player-body`
  true, `player-body-range` 96): every viewer in range gets a real PLAYER entity (ClientboundAddEntityPacket by reflection,
  Mojang names) that USES THE MANNEQUIN'S ENTITY ID, with its own unlisted player-info entry (`MimicTab.add(..., listed)`,
  `m.bodyId`); the mannequin is `hideEntity`'d for them. Mirrored every tick: position (`ClientboundEntityPositionSyncPacket.of`),
  head, equipment (every 4 ticks when changed), entity data = the mannequin's values limited to accessor ids of Entity /
  LivingEntity / Avatar (a mannequin-only id would break the client) + shared flags / pose from `Look` (sprint, crouch =
  shield, swim, elytra glide, riptide). `swing()` = the real animate packet (the trident/spear pose hack is skipped), hurt
  flash on hits/death. Any reflection failure = one warning and mannequins again (`fail`). Hits: a click on it is a click on
  the mannequin; SAFETY NET `onSwingAtBody` (an ARM_SWING by a viewer with no PrePlayerAttackEntityEvent on a mimic that tick,
  look ray on the body's box within ENTITY_INTERACTION_RANGE, no block in front) = `Player#attack(body)`. UNTESTED ON A LIVE
  SERVER (MockBukkit has no NMS: there it falls back). ELYTRA (`flyTo` rewritten): jump, opens the elytra falling, rocket;
  in flight only pitch / yaw (`flyPitch`/`flyYaw`, eased 5 / 8 degrees a tick, the body looks that way) and vanilla's
  fall-flying maths each tick (`glideStep`: lift cos^2, dive -> speed, pull-up -> height, x0.99/0.98, firework boost
  `look*0.1 + (look*1.5 - v)*0.5` for 22-30 ticks, `elytraRocket`), blocked axes zeroed from the real movement; pilot: cruise
  26 over the ground ahead, zoom-climb on speed, dive when high, rocket when slow (reserve kept), pull up at walls; landing =
  glide slope onto `landSpot`, steep spiral when right over it, FLARE (-25) under 8 blocks when fast. WATER: `swimVel` swims
  toward a depth (`swimToY` from goLeg / the path step) instead of always rising, `needAir` surfaces at a third of its air
  (not with Water Breathing / Conduit Power); followPath's land-step swim goes up OR down; `legGoal` has an UNDER WATER branch
  (the heightmap counts water as the top, so it aimed at the surface over its quarry: now water / floor cells at the depth it
  wants, `wetAt`). LAG: `MimicNav` cells are one shared primitive long->byte table per world for 10 ticks (`Cells`, `CELLS`,
  `dirty(w)` on its own block changes, doors and block place/break/bucket/explosion/piston events; was a boxed HashMap per
  search, every block read again); `getBlockData` read once per cell; pearl solver coarse 5 degrees + 1-degree refine round the
  two best, stops once below both ends - 6, one block read per cell (`pearlLands`), a failed exact throw isn't re-solved for
  10 ticks (`pearlSolveAt`), a failed pearl hop for 30 (`leapTryAt`); goLeg reuses its leg goal for 10 ticks; Krampus /
  Haunted Villages check their timer before the date. Profiled (scratch `nt/ProfMimic`, 6 mimics): pearl solving 50% -> 3%,
  planning 40% -> ~18-35%, total ~1.35-1.74 -> ~0.9 ms/tick in MockBukkit. Tested (scratch `nt/NewTest`: jump takeoff, glide
  physics, pitch range, speed changes, lands near Ben slowly, never in a block, dives in a tank toward a lower target; the
  harness clears the cell cache every tick since setType fires no events; 6/6 runs).
- **Mimic walks like a player (Items 1.2.96)**: LOCOMOTION on vanilla's own physics (`stride`): the server already applies
  friction / soul sand / honey to the mob, so each tick only ADDS a player's input, at most `a` = sp x 0.454 x 0.216 / f^3
  (f = `friction()` under its feet: ice / packed 0.98, blue ice 0.989, slime 0.8, else 0.6), steering the carried speed toward
  `want` (slowing and turning cost the same input): it accelerates over ~5 ticks to `sp`, keeps momentum, slides on ice. (The
  old `cur*0.4 + dir*sp*0.9` snapped to speed and ran ~15% faster than a real sprint.) `jumpVel` = 0.42 (+ Jump Boost) on top of
  its speed, sprint-jump +0.2; SPRINT-JUMPS every landing on an open straight once up to speed, and HEAD-HITS under a 2-high
  ceiling (`headHitter`). AIR (`airStrafe`): only 0.026 a tick of control, no braking; `landsSafe` simulates the fall (drag
  0.91, gravity) and heading for lava / a 6+ drop / the void it steers toward the safe side (knocked off a ledge). AVOID
  (`avoid`, `getNearbyEntities` 1.8): people / mobs ahead push its heading aside (not its target, nor anything within 1.5 of
  the target, nor invisible hitboxes). PATHS: pure pursuit over the next 8 level WALK steps (`aimIdx`), eases off before a
  corner sharper than 60 degrees, brakes instead of carrying off an edge on a WALK step (never on a planned DROP). MimicNav
  EDGE COSTS (`edge`, cached in `Cells.edges`): a cell beside a 2+ drop +0.35, beside lava / fire +1.2 (max 2.4), only within
  20 blocks of the start (so it walks down the middle of a bridge). Melee spacing that would hang a corner over an edge
  steps in / out without the strafe and flips it. ELYTRA LANDING: approach starts earlier the faster it is (`speed * 18`),
  AIR-BRAKE (pitch -28/-12 when coming in fast within 10 above the spot), never sinks below the spot short of it, a rocket
  back up when it overshot / sank over nothing, harder turn when behind. BUG: `landsSafe` read below the world on long falls
  (threw = the mimic's tick died). Profiled: ~12% over 1.2.95 in the all-ledges test world. Tested (scratch `nt/NewTest`:
  accel / top speed / ice / jump numbers, head-hitter, air recovery off a lava ledge, bridge middle 17/17, avoid; scratch
  `nt/Focus` for the ladder / momentum break / void landing 10/10).
- **Mimic: never vanishes, vanilla placing, mace dodge, teams (Items 1.2.97)**: VANISHING: an error in `think` no longer removes the
  mimic (logged, its plan reset; only 100 errors in a row remove it); its chunks keep a 3x3 plugin ticket even when not hunting;
  VOID SAVE (`voidSave`: falling with nothing under it to the bottom = elytra + rocket back to `lastGround`, else a pearl there);
  viewers get the player body re-sent on respawn / world change / join (`resendBody`). M1: the jar's manifest says
  `paperweight-mappings-namespace: mojang` (pom: maven-jar-plugin), so Paper doesn't remap the Mojang names `MimicBody` reflects on;
  `/mimicplayer body` = is the player body running, and if not why (`MimicBody.why()`). PLACING (`supported`): every block it places
  (`place`, `bridgeBlock`) must touch a non-fluid block on one of its 6 faces like a player's (no more floating trail / cover blocks);
  buckets also go on top of their own water column (`pourOver`) and the climb's first pour may be a waterfall from a ledge in
  reach; a cell it mined itself can be built back into (still restored later); at the wall's top it jumps out onto the ledge. POTS
  only from the ground / water (a pot thrown mid-air on a slam fell far below it): buffs, heals, the pot run and the drink-splash
  wait to land. REACH: `reachOf` also measures from the body's eye over the last 3 ticks (`seenEye`: what a viewer still saw).
  ANTI-MACE (`antiMace`, normal+): someone holding / carrying a mace 2.2+ above it in the air = it works out where they'll land
  (drift `tgVel` + fall time from `tgVy`) and sprints out sideways past 5.5; right before the slam: shield up, else a pearl away.
  ESCAPE PEARLS ARE FLAT (`flatPearl`: `pearlOut`/`pearlAway` solve only pitches up to 20 degrees, fallback lift 0.3; a lob hung it
  in the air for free hits). TEAMED (`outnumbered`, normal+, not in mimic fights; `hitBy` = who hit it in the last 5 s within 16):
  focuses the weakest one in reach, webs the second one coming in, runs out sideways when sandwiched (they come from one side),
  pearls out with 3 on it or 2 and under 40%. Staircases: `digTick` no longer digs the floor of a planned stair step. Lag: item PDC
  reads use Paper's read-only view (46 places), MaceEnchants reads enchants before copying the meta, MimicNav caches edge costs.
  Tested (scratch `nt/NewTest` 6/6; `nt/Focus` cliff staircase). Anti-mace and team tactics have no MockBukkit test (no projectile
  flight / player physics there).
- **Mimic: the void, the slam, log boxes (Items 1.2.98)**: the VOID: `voidColumn` (nothing solid / water under a spot to
  the bottom; cached per (world, x, y, z) for 20 ticks in `VOID_CACHE`), `voidDir(l, r)` (which way the void is, 24 samples),
  `voidScan` every 10 ticks (`voidMe` / `voidTg`). No mace launch (wind-charge slam, pearl catches, stun slam, grapple, reach
  tech pearl catch) when either of them is within 4 of the void (`voidRisk`); a slam whose air steering would land in the void
  (`landsAtAll`: fall sim, 200 ticks) steers home to `lastGround` instead. EDGE ESCAPE (`edgeEscape`, every skill, first in
  the fight): void within 3.5 = walks away from it (round them if they're on the safe side); mid-jump there = no new jumps, air
  control inward. VOID GUARD (`voidGuard`, start of `follow`, every tick, whatever moved it): a ground step or a jump that comes
  down in the void is cancelled, also a jump that left the ground this tick; falling over nothing = air control home. The
  straight run-away bends away from the void. Void save: an elytra with no rockets still glides home when within 30.
  `MimicNav.edge0`: a cell beside 32+ blocks of nothing costs +1.6 more (paths keep off the End's edges). SLAM HITS: `reachOf`
  takes the CLOSEST of the body's last 3 eyes (1.2.97 took the furthest: a fast slam was "out of reach" and phased through), and a
  slam that lands on the tick it reaches them still hits (`slamFall`). SIGHT: `sees()` = hasLineOfSight AND a block walk
  (`clearSight` now stops at any solid block = vanilla's collision-shape sight; isOccluding missed logs), so `direct()` (also
  needs reach or a walkable line now) no longer sends it to fight a player through a wall: the walker mines in (log box test:
  first log at tick 17-30). Tested: scratch `nt/VoidTest` (two godlike-kit mace mimics on a 15x15 island over a cleared void,
  run one round per JVM with `-Donly=k -Drounds=k+1`: 18/18 rounds no fall, was 4/4 falling; `-Dbox=true` = the log box),
  `nt/NewTest` 6 runs (known flakes only). The VoidTest physics stand-in checks the hitbox corners and doesn't tunnel through
  thin floors at speed.
- **Offline teleport + the walker, part 3 (Items 1.2.99)**: `/offtp <player> [last|bed|death]` (`/otp`, `/tpoffline`;
  `Items/OfflineTp.java`, perm `items.offlinetp` op): an offline player's LOGOUT spot (our own record from PlayerQuitEvent in
  `offline_spots.yml`: name, world, xyz, look, time; else Paper's `OfflinePlayer#getLocation()` from their player file), their
  respawn point (`getRespawnLocation`) or last death (`getLastDeathLocation`); online = their position. Names: online, then our
  records, then `getOfflinePlayerIfCached` (never a blocking web lookup); tab-completes recorded names; `teleportAsync` (plain
  teleport where that's missing); logged "[OfflineTp]". WALKER (`MimicNav` + `followPath`): rises of 0.6 or less (bottom slabs,
  stairs, slab onto a block: `stepTop` = the floor block's bounding box top) are WALKED up like vanilla step height (no jump;
  STEP onto a `halfStep` costs 0.15, was 0.6); DIAGONALS cut a single corner (one side open feet + head is enough, +0.25; never
  past a hazard on either corner); TERRAIN: ice -0.3 (faster), wading (feet in water, head out) +0.7; PATH CHECK (`pathBlocked`,
  every 5 ticks): the next 5 plain steps (WALK/STEP/DROP/GAP with no dig/door) must still be standable, else it replans at once
  (a block placed in its way, a door shut) instead of waiting to get stuck. MockBukkit has no step height, so the no-jump stairs
  are untested there. Tested (scratch `nt/VoidTest -Dofftp=true`: logout spot, unknown name, tab, non-op; `nt/NewTest` 6 runs,
  void rounds, the log box).
- **Map mods, pie chart mods, the pie chart limit (Items 1.3.0)**: `Items/ModGuard.java`. MAP MODS (`mod-guard:`): on join
  every Java player gets Xaero's switch-off codes as literal-text chat lines (`codes`: `&n&o&m&i&n&i&m&a&p` = no minimap,
  `&f&a&i&r&x&a&e&r&o` = fair play; `&` swapped for the section sign BY HAND: Bukkit's colour translation skips `&i`, which
  broke the code) and in the server-list MOTD (`motd-codes`, PaperServerListPingEvent). Any other map mod the client
  announces (a plugin channel via PlayerRegisterChannelEvent + `getListeningPluginChannels` 2 s / 10 s after join, or
  `getClientBrandName`) matching `map-patterns` (world/journey/voxel/mini map, ftbchunks, mapfrontiers, antique atlas, ANY
  "...map" / "...atlas" name = homemade ones, radar) and not `map-allow` (Xaero's Minimap; keymap / bitmap / lightmap...)
  = `map-action` kick (Xaero's World Map has no known off-code, so it's kicked). PIE CHART MODS: `pie-patterns`
  (pie chart / pie ray / pie menu) = `pie-action` kick. A mod that registers no channel can't be seen. Bypass
  `faultline.modguard.bypass` (false). The Xaero codes are from memory (the docs site was blocked here): edit `codes` if
  wrong. PIE CHART LIMIT (`pie-limit:`): every chunk SENT to a Java player (Paper `PlayerChunkLoadEvent`, its block entities
  via `getTileEntities(predicate, false)`) has its drawn block entities (`DEFAULT_HIDE`: chests, trapped chests, shulkers,
  beds, banners, signs, heads, spawners, enchanting tables, beacons, bells, conduits, campfires,
  lecterns, pots, suspicious sand/gravel, copper golem statues, shelves; NEVER the ender chest, and since 1.3.1 never TRIAL
  SPAWNERS / VAULTS: players need to find trial chambers; removed even from a server config's own `hide` list) replaced client-side
  (`sendMultiBlockChange`, the tick after) by the wall round it (all 6 sides occluding) else air / water; revealed
  (`show`: real block + `sendBlockUpdate` for its data) within `touch-distance` 6, or within `reveal-distance` 24 when a
  block walk from the eyes reaches it (`seesBlock`); faked again past `rehide-distance` 32. Ticked every 5 ticks, at most
  `checks-per-player` 96 sight checks. New blocks placed are hidden from far players. Bedrock / creative / spectator /
  `faultline.piechart.bypass` skip it (creative turns everything real again). Entities (item frames, chest minecarts) still
  show in the pie chart. Tested (scratch `nt/VoidTest -Dmods=true`: codes intact, minimap allowed, JourneyMap / World Map /
  pie / homemade map kicked, ordinary mods kept, buried chest + trial spawner hidden, ender chest + open chest not, reveal
  on approach, rehide; `nt/NewTest` 4/4).
- **The pie chart limit really works (Items 1.3.2)**: on the live server the F3 pie chart still listed chests, spawners and
  signs. Fixed in `ModGuard`: creative / spectator players are limited too (only Bedrock and `faultline.piechart.bypass`
  skip it; an op given `*` by a permissions plugin HAS that bypass); the chunk is faked right in `PlayerChunkLoadEvent` and
  again 3 ticks later (no `isChunkSent` gate any more); `sweep(p)` fakes everything already sent within the player's send view
  distance the first time the limit is on for them (joined before the update, a /reload, losing the bypass; `armed` set,
  cleared by `forget`); a block that was faked and may now be seen is shown again in `hideNow`; one player's error no longer
  stops the 5-tick pass for everyone (`tickOne`, one warning "[PieLimit] tick failed"). `may()` never touches
  `Block.getLocation()` (MockBukkit returns the block's own Location: `add` moved the block). Admin `/pielimit [player]`
  (`items.pielimit`, op): ON + how many are hidden, or why it's off (config, Bedrock, the bypass permission). Tested (scratch
  `nt/VoidTest -Dmods=true`: + creative player swept with no chunk events, /pielimit).
- **The hourly whirlpool, the Kraken's back, Frostbite nerf (Deep 1.16.0, Bosses 2.0.2, Items 1.3.3, Index 1.9.2)**:
  LUCKI AND SWARM ARE GONE (`Swarm.java` deleted; leftover `faultline_lucki*` entities removed on chunk load; `/deep set`
  only takes `kingdom` = where the Mirror brings you up). `Journey.java` (`whirlpool:` config, `whirlpool.yml` = `next-at`):
  every `every-minutes` 60 (first `first-after-minutes` 10 after the very first start) a WHIRLPOOL opens in the surface world
  (`whirlpool.world`, else the first Overworld) `min/max-distance` 150-450 from a random survival player (`tryAt`: 16 tries,
  3x3 chunks loaded/generated async via `chunkAsync`; `openSea`: an ocean biome, water at sea level - 1 with air above,
  `min-depth` 10, water all round the rim r + 3); nowhere = `retry-minutes` 5. `Bukkit.broadcastMessage` "A whirlpool has
  opened ... at X, Z" (the Index's Discord forwards `(?i)whirlpool has opened`) + per player distance/direction (`away`),
  a title, an action-bar arrow within `pointer-distance` 400 (`arrow`), "closes in 1 minute". Open `open-minutes` 10, plugin
  chunk tickets 3x3. Swim into the eye (`Vortex.atEye`, only once the funnel is >= 5 deep) = `send` to the Dark Ocean 0 300 0;
  boats are dragged in and throw their rider out at the funnel; the same player can go again 10 s after (`sent` map).
  `needs-jacob` (false) = the old Diamond Jacob gate. `/whirlpool` (anyone: where / next), admins (`faultlinedeep.whirlpool`):
  `here` (where you stand in the sea), `random`, `at <x> <z> [world]`, `stop`, `next <minutes>`; also `/deep whirlpool ...`.
  Admin ones don't move the hourly timer. One at a time; a tick error is logged once, 100 in a row close it.
  THE MIRROR: on the surface = the whirlpool's coordinates / minutes to the next; in the Dark Ocean (5 s) = up to
  `journey.kingdom`, else the player's bed, else the surface world's spawn. `Vortex.java` (radius 11, depth 18): THE BEAM =
  fake blocks (`beam`: LIGHT_BLUE_STAINED_GLASS in the sea floor under the eye, a BEACON under it, 3x3 IRON_BLOCK under that,
  sent with the funnel to everyone who has the middle chunk (`isChunkSent`) and re-sent every 2 s) so clients draw a real
  light-blue beacon beam into the sky, plus long-distance dust (`force` particles, `beam-height` 160) for Bedrock; DEBRIS
  (`debris` 14 BlockDisplays tag `faultline_whirlpool` + `faultline_no_bedrock_fx`: planks, logs, barrels, chests, kelp,
  coral spiralling down the walls faster near the eye, swallowed and respawned at the rim); THE EYE (black disc, cyan glow
  outline, turning); five teal spiral arms, foam rim, glow spray ring; THE SOUND (layered: whirlpool churn, whirlpool-inside
  near the eye, rain = rushing water, bucket gulps, rim splashes, conduit hum, elder guardian groan; 40-200 blocks away a
  distant roar played from its direction). BOSSES 2.0.2: the NORMAL Kraken again (`kraken.overworld` true, `krakenHere`): a
  Bait Worm in an Overworld Deep Ocean (`deepOcean`, `min-depth` 15) or `/kraken summon` in Overworld water; the Dark Ocean
  still makes the Abyssal one. Index entry "The Kraken" (`faultline_kraken`) back, Bait Worm / Kraken Eel / Mirror / guide
  text updated. ITEMS 1.3.3 FROSTBITE NERF: 6% a level (`frostbite.chance-per-level`; old 0.15 / 0.10 read as 0.06), always
  Slowness I for 1.5 / 2 s (was I / II for 3 / 4 s), once every `frostbite.cooldown-seconds` 5 per victim (`frostReady`).
  Tested (scratch `wp/WhirlTest`: status for players, players can't open one, admin here + broadcast with coords and
  distance, funnel r 11 / d 18, beam = 11 fake blocks, 15 displays, the eye sends you to the Dark Ocean, the Mirror back up and
  its surface status, stop + cleanup, the timed one near a player + next in an hour, `/kraken summon` in the Overworld = the
  normal Kraken, `kraken.overworld: false` refuses). The fake beacon beam and the normal Kraken's full fight can't be checked
  in MockBukkit (no client; the mock can't draw his rig).
- **Dragon egg buff (Items 1.3.4)**: `Items/DragonEggBuff.java` (`dragon-egg:`): the DRAGON_EGG anywhere on a player
  (inventory, hotbar, off hand; `carrying`) = `dragon-egg.effects` ["STRENGTH:2", "SPEED:2"] ("EFFECT:level", `swiftness` =
  speed), topped up every 20 ticks for 40 ticks (ambient, icon only), so it runs out within 2 s of losing the egg (never
  removed by hand: a weaker longer potion the game kept hidden comes back). Never replaces a stronger effect. Spectators
  skipped. (1.3.4 first shipped it on the dragon HEAD by mistake; 1.3.5 = the egg, config key `dragon-egg`.)
- **Bedrock couldn't craft our items (Items 1.3.5)**: since 1.21.2 the server only sends a client the recipes in its recipe
  book, and Geyser's Bedrock crafting grid only shows a result for a recipe it was told about; plugin recipes are never
  unlocked on their own (only the Mirror / Golden Ring / Iron Stick / Necro Staff / Harpy Ring / combos / ships / Index book /
  Quest Book were, by hand). `Items/RecipeUnlock.java`: every recipe whose namespace starts with `faultline` or `limbo` (all
  our plugins) is discovered for every player 2 s and 10 s after join and for everyone online 5 s after enable
  (`recipes.unlock-all`, true). RULE: any new recipe is covered automatically; no per-recipe `discoverRecipe` needed.
  Tested (scratch `dh/DhTest`: egg in inventory / off hand, a head does nothing, gone after, stronger kept, all 31 recipes
  unlocked on join).
- **Boss enchant nerf 3 (Items 1.3.6, Index 1.9.3)**: every boss enchant through `Enchants.tune(path, new, olds...)` (any
  older default in a server config reads as the new value): LIFESTEAL 2% / 4% of the hit (`lifesteal.per-level` 0.02),
  at most 1 health a heal (`max-per-hit`), at most one heal a second per player (`cooldown-ms` 1000, `stealReady`), on players
  every 8th hit (`pvp-every-hits`, was 5); Executioner +5% / +10% below 25% (`executioner.below` 0.25); Cleave 10% / 20%; Bleed
  5% / 10% for 2 / 3 s; Arrowguard 5%; Thornhide 4%; Swiftstride 2%; Frostbite 4% / 8%, once every 8 s per target; Venom 6%;
  Thunderstrike 4% / +3 / 15 s; Vitality I below 35% health, II below 60% (`vitality.level2-below`, was always on); Featherstep
  20%; Vein Miner 12 blocks; Tidecaller off for `tidecaller.pvp-off-seconds` 10 after a player fight (`lastPvp`, `onPvp`);
  Autosmelt `autosmelt.chance` 0.5 per stack; Clearsight blocks Blindness / Darkness `clearsight.chance` 0.5 of the time.
  Index Boss Enchant Book text updated. Tested (scratch `dh/LsTest`: an old config's 0.05 / 2 read as 0.02 / 1, a 40 hit heals 1,
  none within a second, a 10 hit after it heals 0.4).
- **Totem count resets (Items 1.3.7)**: `TotemLimit.expire()` (every 10 s): a player no PLAYER has hurt for
  `totem-limit.reset-after-minutes` 10 (0 = off) goes back to 0/4 with a chat line. The clock is `lastAt` (real time, set by any
  player hit in `onHit` and by each counted pop), saved in totems.yml `last-hit.<uuid>` so logging off / restarts don't skip
  it; counts from before 1.3.7 and `/totems set` start the clock at that moment. Tested (scratch `dh/TotTest`: 9 min = kept,
  10 min = reset + message, a player hit restarts it).
- **Unholy Arrows are back (Items 1.3.8, Index 1.9.4)**: `Items/UnholyArrows.java` (`unholy-arrows:`), same PDC key
  `faultlinebosses:unholy_arrow` + model `faultline:unholy_arrow` as the Demon Eye's (old ones work; OldGear no longer takes
  them). Skeletons / Strays / Bogged killed by a player drop 1-2 at `drop-chance` 0.05 (never spawner / trial spawner mobs or
  mutant minions); shapeless recipe Arrow + Fermented Spider Eye + Glowstone Dust + Redstone = 2. No bonus damage: a hit on a
  living thing (not armor stands / invisible boss hitboxes) from a draw >= `min-draw` 0.9 (crossbows always count) gives the
  SHOOTER Strength II + Swiftness II for `buff-seconds` 3, at most once every `cooldown-seconds` 20 (action bar); never cuts a
  stronger effect. Infinity still uses one up; the arrow picked back up is an Unholy Arrow; purple trail. `/giveunholy [amount]
  [player]` (`items.giveunholy`), /itemsmenu, Index entry (weapons). Tested (scratch `dh/UnTest`).
- **The Upgraded Grindstone (Items 1.3.9, Index 1.9.5, FaultlineSMP.zip)**: `Items/UpgradedGrindstone.java`
  (`upgraded-grindstone:`): GRINDSTONE item, model `faultline:upgraded_grindstone` (vanilla grindstone model retextured icy
  blue, blue obsidian legs, a glowing band on the wheel; scratch `ug/tools/make.py`), PDC `faultlineitems:upgraded_grindstone`;
  recipe BBB/BGB/BBB = 8 Blue Obsidian (ExactChoice) round a Grindstone (`BlueObsidian.onCraft` lets this recipe through).
  Placed = a real grindstone marked in the chunk PDC (int array, like Blue Obsidian) + a non-persistent ItemDisplay (tag
  `faultline_upgraded_grindstone` + `faultline_no_bedrock_fx`, scale 1.01, turned like the blockstate: `turn()` = rotateYXZ(-y,
  -x)); Bedrock sees a plain grindstone. Broken = drops our item (`onDrop`); explosion- and piston-proof. Right-click = a 54-slot
  menu (`Menu`): input slot 13, one button per enchant (rows 4-5: boss `b:<id>`, normal `v:<key>`), 46 every boss enchant,
  48 every normal one, 50 everything, 53 close. Boss enchants come back as their book (`return-boss-books` true); normal ones
  give XP like a grindstone (min modified cost, half to all) or books (`return-vanilla-books` false); curses stay
  (`remove-curses` false); repair cost = 2^remaining - 1; an emptied enchanted book becomes a BOOK; boss books and stacks are
  refused. `Enchants.write` with an empty map now removes the PDC key and the glint override. `/giveupgradedgrindstone`,
  /itemsmenu, Index entry (weapons, glyphs 58456/59480). Tested (scratch `ug/t/GrTest`).
- **FaultlineEvents 2.0.0 (a rewrite; Items 1.3.10, Index 1.9.6)**: the old jar's source was never in the repo, so it's new
  (`plugins/FaultlineEvents`, `net.faultlinesmp.events`). `FaultlineEvents.java` = clock, rolls, boss bar, `/fevent`; `Ev` = one
  event (`id` written to the main world's PDC `faultlineevents:active_event` = BLOOD_MOON / FOG / LANTERN_NIGHT / WINDY, which
  Items (sky pack, vampires, Lantern Night drops x2 + villager discount, Weather never overlaps) and Raids (Blood Moon raids)
  read; `faultlineevents:ends_at` + per-event `last_<event>` day for `schedule.cooldown-days`). Rolled once at dusk
  (`schedule.dusk`: blood-moon 0.10, lantern-night 0.10, fog 0.05) and at dawn (`schedule.dawn`: windy 0.15, fog 0.10), first
  hit wins, one at a time, `min-players` 1 survival; night events end at dawn, timed ones count down in SERVER seconds
  (`secondsLeft`); a restart resumes the running one. Admin start of a night event in the day sets the time to 13000
  (`admin-start-sets-night`). Main world + `extra-worlds`. **BLOOD MOON**: NATURAL `Monster` spawns get MULTIPLY_SCALAR_1
  modifiers `faultlineevents:blood_*` (health x1.3, damage x1.25, speed x1.1; tag `bloodmoon_mob`: no "faultline" prefix so
  Raids' Elites still roll), up to `extra-spawns.per-player` 5 more come for each survival player every 15 s (NATURAL reason,
  `groundSpot`, never where block light >= 8), monster kills x2 XP + 25% one `bonus-loot` roll, no sleeping, red mist +
  heartbeat; at `champion.at-time` 18000 the CRIMSON CHAMPION (Zombie, tag `faultline_crimson_champion`, 150 hp, 9 damage,
  scale 1.25, red leather + Fire Aspect netherite sword, no burning) hunts a random survival player: Blood Leap every 6-8 s,
  heals 35% of damage it deals, 3 `bloodmoon_minion` Bloodbound at half health, own boss bar within 64; killed = `drops` +
  `rewards` (Goodie Bag) for everyone who hurt it + stat `crimson_champions`; crumbles at dawn. Dawn: top 3 hunters broadcast,
  `dawn-rewards` for 10+ kills, stats `blood_moon_kills` / `blood_moons_survived`. **FOG** (12 min): each player's
  `setSendViewDistance(view-distance 4)` = the game's own distance fog (restored with -1 on end / quit / world change), grey
  DUST mist (size 3-4) round everyone every 5 ticks, undead don't burn in sunlight, up to 3 `fog_mob` wanderers each, kills x1.5
  XP (stat `fog_kills`), distant sounds, SHADES: a MANNEQUIN (tag `faultline_fog_shade`, only that player sees it) with a random
  online player's face 18-26 blocks ahead that watches you and vanishes in smoke when you get within 11 or stare at it 1 s (stat
  `fog_shades`). **LANTERN NIGHT**: `calm` 60% of NATURAL monster spawns cancelled, XP x1.5 (PlayerExpChangeEvent), rising sky
  lanterns (BlockDisplay LANTERN, tag `faultline_sky_lantern`, up to 14 per player, SMALL_FLAME trail for Bedrock), LANTERN
  WISPS (glowing BlockDisplay lanterns, tag `faultline_lantern_wisp`, 2 per player, bob near the ground; walk into one =
  `wisps.rewards` "chance;xp:N|item:MAT:a-b|cmd:..." + stat `lantern_wisps`), harmless midnight fireworks (`faultline_lantern_show`,
  their damage cancelled). **WINDY** (15 min by day): a wind angle that veers 3 degrees/s, gusts every 20-45 s for 3 s (x2.5);
  every 10 ticks exposed players (under the sky, not swimming/riding/flying/spectating, not Bedrock) are pushed `push` 0.035
  downwind (sneak x0.3, gliding x3, above y 120 x1.4) by `WindPush`: a ClientboundExplodePacket by reflection (Mojang names,
  manifest `paperweight-mappings-namespace: mojang`) carrying only a knockback that the client ADDS (setVelocity would replace the
  player's speed), the silent `SoundEvents.EMPTY`, a WHITE_ASH / GUST particle; any mismatch = one warning and no push (UNTESTED
  on a live server: MockBukkit has no NMS). Projectiles launched drift `projectile-drift` 0.006/tick for 4 s. Luck I, and x1.2
  (`loot-multiplier`, probabilistic rounding) on stackable mob drops (not what the mob was holding, not faultline-tagged mobs),
  XP, ores / ripe crops / melons / glowstone / amethyst (never a block's drop of itself = silk touch, never seeds) and 20% an
  extra fish (not our custom fish). Items /itemsmenu has a button per event + the Champion. Index: Crimson Champion entry,
  achievements Blood Hunter (100 `blood_moon_kills`), Champion Slayer, Lamplighter (25 wisps), guide line, Discord forwards.
  Snowy Day is gone (Items' Frost Wraith hook just never fires). Tested (scratch `ev/EvTest`: all four events, the Champion,
  calm rate, wisp catch, x1.2 exactly, held items not multiplied, arrow drift, timed end, the dusk roll).
- **Save guard, the Blue Obsidian Bed, Nether / End nights (Index 1.9.7, Items 1.3.11, Events 2.1.0)**:
  **SaveGuard** (`Index/SaveGuard.java`, `save-guard:`, data `saveguard.yml`; Watch kinds `rollback`, `unsaveable`): reports
  of inventories WIPED after a relog and of "put it in a shulker, relog, have it twice" = a player's save going BACK IN TIME
  (no code of ours loads or restores player data; the cause is a save that fails or never happens). On quit (MONITOR) it
  fixes what the game can't write (`repair`: stack > 99, enchant level > 255, anything `ItemStack#serializeAsBytes` throws
  on is taken out and logged with the reason), calls `saveData()` and records what they carry (`print`: material counts of
  inventory + ender chest + cursor, into shulker boxes and bundles; location). On join (LOWEST, before other plugins hand
  things out) the loaded inventory is compared: different = ALERT (LOG for < 32 non-valuable items gained and nothing
  missing) "came back with a DIFFERENT inventory" with what came back / what's missing, minutes away, blocks moved. One
  online player's items are re-checked every 5 s. `clean` flag + `online` list in saveguard.yml: a start after an unclean
  stop (crash / kill) is an ALERT naming who was online (their records are dropped: they can't be trusted). Tested (scratch
  `sg/SgTest`). The real cause on the live server is NOT confirmed: needs latest.log ("Failed to save player data").
  1.9.8: the unsaveable test is a round trip (`deserializeBytes(serializeAsBytes())`): a player file that saves but fails to
  LOAD makes the game use `<uuid>.dat_old` (the save before) or start them fresh at spawn. Third-party jars read (javap):
  BedrockShield 2.6.2 (one class: fake barrier blocks + startUsingItem, never touches inventories), InventoryRollbackPlus
  1.8.5 (only snapshots on join / quit / death / world change; restores only from the staff menu), Backuper 4.1.2
  (`backup.setWorldsReadOnly: true` turns every world's autosave OFF and marks the world folder read-only for the whole
  backup: a crash then loses the WORLD's changes while players keep theirs = the opposite rollback, also a dupe; keep it false).
  **Blue Obsidian Bed** (`Items/BlueBed.java`, `blue-bed:`; LIGHT_BLUE_BED item with glint, PDC `faultlineitems:blue_bed`;
  recipe WWW/BBB = any wool over Blue Obsidian, key `faultlineitems:blue_obsidian_bed`; `/givebluebed`, /itemsmenu, Index
  entry with the blue_obsidian icon; no pack change): both halves marked in the chunk PDC (`faultlineitems:blue_bed`);
  drops itself (`onDrop`, and `onItem` for the half vanilla breaks without an event); explosion- and piston-proof. In the
  NETHER / END a right-click is cancelled (no explosion), sets the respawn point (player PDC `blue_bed_spawn`
  "world;x;y;z" of the head; `onRespawn` DEATH -> `stand()` beside it; a vanilla bed / anchor set later clears it via
  PlayerSetSpawnEvent; bed gone = cleared) and, at that world's night (`faultlineevents:realm_night`; always without
  FaultlineEvents; `needs-night`), `Player#sleep(loc, true)`; refused / unimplemented = RESTING (held on the bed, Blindness,
  metadata `faultline_blue_bed_rest`, moving gets up). In the Overworld it's a normal bed. Tested (scratch `bb/BbTest`).
  **Realms** (`Events/Realms.java`, `realms:`, `/fevent realm <nether|end> <day|night|ember-storm|soul-tide|void-storm|
  starfall>`): every NETHER / THE_END world has its own clock (world PDC `faultlineevents:realm_clock` seconds,
  `realm_night` 0/1, `realm_event`; runs only with a player there): `day-minutes` 12, then `night-minutes` 8. Night: boss
  bar, extra spawns near survival players (Nether: blaze / magma cube / wither skeleton / skeleton, End: endermen; tag
  `realm_mob`, NATURAL reason, max 3 each), kill XP x1.25, and at nightfall each event rolls 0.3 (first hit; none = a quiet
  night). EMBER STORM: in the open (no solid block within 6 above, no Fire Resistance) 12%/s you catch fire for 3 s; natural
  `Enemy` spawns +25% health / damage (modifiers `faultlineevents:realm_*`), kills x2 XP + 25% a bonus drop, stat
  `ember_storm_kills`. SOUL TIDE: piglin barters doubled, quartz / nether gold ore x1.5, +5% wither skulls, Speed I, LOST
  SOULS (glowing soul-lantern BlockDisplays, tag `faultline_realm_pickup`, walk into one = `soul-tide.souls.rewards`, stat
  `lost_souls`). VOID STORM: every 15 s a calm enderman within 24 targets you (max 2), endermen +25% / +30%, +1-2 pearls
  and x2 XP, stat `void_storm_kills`. STARFALL: fallen stars (sea-lantern displays, `starfall.stars.rewards`, stat
  `star_shards`), XP x1.5, elytra don't wear. Dawn when the night runs out or `sleep-percent` 0.5 of the survival players
  there sleep / rest for `sleep-seconds` 5; staying awake a whole night = stat `realm_nights`. Index achievements Soul
  Catcher, Star Catcher, Night Shift. Tested (scratch `rl/RlTest`).
- **Bug pass (Items 1.3.12, LimboBlackMarket 1.2.2, Deep 1.16.1, Bosses 2.0.3)**: PARTICLES THAT NEED DATA: since 1.21.9
  `Particle.FLASH` takes a `Color`, `EFFECT` / `INSTANT_EFFECT` a `Particle.Spell`, `DRAGON_BREATH` a `Float`; spawned without
  it the call throws on a real server (MockBukkit doesn't). Five places did: the Lighthouse Lamp (threw after placing, so no
  message / Index discover), `DeepMobs.emp` (first line: that ability never ran) and the Mirrorfin's flash, a deep boss move
  (`DeepBosses` ~1116) and the mimic's XP-bottle mend. RULE: give those particles their data. TOTEMS: `onQuit` dropped the
  player's `lastAt`, so after a relog the 10-minute reset never fired (`getOrDefault(now)`); kept while pops are counted.
  UNHOLY ARROWS: every CREATIVE_ONLY arrow was made pickable, incl. a Multishot crossbow's two side arrows (1 arrow -> 3);
  only the Infinity bow case now. BACKPACK: `store` threw when one item couldn't be serialized, leaving the OLD contents in
  the PDC while the new ones sat in the menu (a dupe on reopen); the bad item is handed back and the rest saved. BOUNTIES:
  the payout handler ran on cancelled deaths (`ignoreCancelled`). CRASH CONSISTENCY: accessories.yml and bounties.yml are
  written at once but the player's own file only at autosave / quit, so a server crash in between duped or lost the item;
  `AccessoryManager.setSlots` and the bounty place / claim / cancel / payout now also `saveData()` that player
  (`accessories.save-player-on-change`). Checked and fine: every menu has a drag guard, the Upgraded Grindstone menu, random
  picks from empty lists, the Coral farm, the three third-party jars above.
- **Accessory backups + InventoryRollbackPlus (Items 1.3.13, `Items/AccessoryBackups.java`, `accessory-backups:`,
  `accessory_backups.yml`)**: IRP only backs up the vanilla inventory and has no API / events. At the moments IRP takes a
  backup (join, quit, death at LOWEST = before the accessories drop, world change, `/irp forcebackup` = everyone online) the 3
  accessory slots are snapshotted with the time (`current(p)` reads an open /accessories menu), newest `keep` 80 per player.
  IRP's "restore whole inventory" button is detected in InventoryClickEvent (MONITOR): view title "Main Inventory Backup",
  a NETHER_STAR in the top inventory with PDC `inventoryrollbackplus:uuid` (STRING) + `inventoryrollbackplus:timestamp`
  (LONG), clicker has `inventoryrollbackplus.restore`, target online; 5 ticks later the snapshot within `match-seconds` 15 of
  that timestamp REPLACES the worn accessories (`restore`: closes their open Wardrobe first, takes a "before restore"
  snapshot, staff + player are told, logged "[AccessoryBackups]"). No snapshot that old (backups start with 1.3.13) = staff
  are told. `/accrestore <player> [#n]` (`items.accrestore`, op) lists / restores by hand. Taking single items out of IRP's
  menu by hand restores nothing. If an IRP update renames that menu or its keys, the hook stops matching (`/accrestore`
  still works). Tested (scratch `ab/AbTest`, a fake IRP menu).
- **HALCYON (Deep 1.17.0, Bosses 2.1.0, Index 1.9.9, Items 1.3.14 = music hash + bedrock_packs)**: a living city under a glass
  dome in the Dark Ocean's south-west. `Halcyon.java` (pure, painted LAST in `DeepGenerator`, floor blended to y 70 by
  `weight()`, in `Regions.nearAny` so other features keep out, biome WARM_OCEAN): centre `HX, HZ` = -1800, 2200, floor top
  `HF` 70; dome ellipsoid A 100 / B 72 (air only where all 6 neighbours are inside: `HalcyonPreview` in the scratchpad found
  0 leaks, 0 spills); plaza (fountain, copper diver statue, 4 bubble tubes), ring road r 30-35, four avenues, diagonal paths
  to the MINE (NW: headframe + stair tunnel 16 down into a coal gallery, all inside a solid stone box), the BUILDING SITE (NE),
  the FARMS (SW: crop rows lit by pearlescent froglight paths, water rows) and the GROVE (SE: trees, leaves persistent);
  16 HOUSES (`HOUSES`, beds = where their people sleep), the BIO-CENTER (N: great green tank + 12 jars `JARS`/`JAR_KINDS`),
  the AQUARIUM (E: 10 water tanks `TANKS`), the Kelp & Kettle tavern + guard barracks + dock office on the south avenue,
  market stalls on the west avenue, gates W and S (doors in their outer face), the DOCK pad outside the south gate (sub
  berths `berths()`). Old chunks don't change: it only appears where the area isn't generated yet (it's far out, so normally
  fresh). `HalcyonCity.java`: awake while a player is within `halcyon.active-radius` 260 (people, subs, exhibits exist
  only then); music `faultline:deep.biocenter` (Calamity's "Engineer's Sanctum", 442 s) inside (`Ocean.music`); entry title,
  first visit = Index stat `halcyon` + discovers; protection (break/place/buckets/containers/beds/explosions/pistons/fire/
  flow in/trampling/no monster spawns; `faultlinedeep.city` bypasses); dying inside respawns on its plaza (`Market.dry`
  counts it). WANTED (`crime(p, level, why)`): hit a citizen 1, hit a guard / kill anyone / caught mining (BlockDamageEvent +
  `Citizens.witnessed`: a guard in 24 or anyone in 12 with line of sight) 2, sink a sub 3; lasts `wanted-minutes` 3 x level
  after the last crime, boss bar, stars 2+ = glowing near the city, dying clears it. `Citizens.java`: 39 VILLAGERS (26
  residents by job, 8 guards in two shifts, 4 children, the Dock Master), AI off, non-persistent, moved every tick along
  `Spot` chains (ring junction angle + points) planned by `route()` (back out, round the ring, in; shared prefixes trimmed);
  spot coordinates are block coordinates, `loc()` adds 0.5. `schedule()`: breakfast at home, work, lunch at the tavern
  (half of them), work, the plaza at dusk, bed 13000-23500 (`Villager#sleep` in their bed). Jobs animate with tools in hand,
  nods, sounds, particles: farmers really harvest/tend crops (Ageable), woodcutters chop + carry to the log pile, miners crack
  the coal faces (`sendBlockDamage`), builders put the `PLAN` house up block by block, then after `site-inspection-minutes`
  it comes down; scientists, aquarists, merchants, cook, curator. Speech bubbles (`Lines.java`, TextDisplays). TRADES
  (`Trades.java`, vanilla-style by profession, never sold out; Dock Master: Submersible for 64 + 64 emeralds). Hurt one:
  screams, everyone within 20 panics home, guards chase (run, 6 damage melee, arrows from 6-20). No leashing, riding,
  transforming, targeting by mobs; non-player damage cancelled. `SubFleet.java`: 4 patrol subs (Submersible model x2.6, slime
  hitbox by type, HP bar TextDisplay, Bedrock stand): EXPLORE loaded sea 70-300 out, SURVEY creatures (scan beam), CAPTURE
  passive ones, ATTACK aggressive ones (torpedoes), RADAR: HUNT anyone wanted within `radar-radius` 400 (homing torpedoes,
  `torpedo-damage` 7), RETURN to berth to repair; 0 hp = SINKING (smoke, nose down, pilot bails out, salvage + 30% Dark Loot
  Bag, Index stat `subs_sunk`), back after `sub-respawn-minutes`. `Exhibits.java`: every DeepMobs kind but the drowned folk,
  Grubnash and the Rimeback in the Aquarium's tanks (their own models + bones, `DeepMobs.animate/place`, swimming circles;
  Bedrock stands), tank signs; the BESTIARY (2 written books, what it does = `Kind.about`, where it came from =
  `halcyon_lore.yml` `origins`) on the Aquarium lecterns (sneak = a copy, `faultlinedeep:halcyon_book`); the BIO-CENTER's
  specimens: FaultlineBosses' real sea-boss rigs, tiny (`FaultlineBosses.specimen(kind, loc, scale, radius)` by reflection:
  `Wild.SPECIMEN` makes a Swimmer take the scale and the spot, hitboxes are removed, `Wild.specimenTick` swims serpents in a
  circle and turns the rest, `sweep` and `standUpkeep` know them), Grubnash/Rimeback as creatures, the Drowned King as a little
  drowned, Jacob as a little diamond knight, the Krakens as mantles; plaques + the RESEARCH NOTES (bosses' lore). Tune jars with
  `halcyon.specimens.<kind>.scale/radius/y`. Books use `setPages(List<String>)`: `BookMeta#pages` returns a different type on
  1.21.11 and 26.2 (a jar built on one breaks on the other). The SUBMERSIBLE can't be crafted any more (recipe removed on
  enable; the Glimmer shop skips any `deep sub` offer). `Ambience.java` (`ambience:`): per-player particles + far sounds by
  biome/zone/region (works in old chunks). Bosses 2.1.0: every wild/sea boss's model outline flashes red when hit
  (`Boss.hitFlash`, `wild.hit-flash`). Index: Citizen of Halcyon, Dock Master, City Guard, Patrol Sub, the Bestiary;
  achievements Welcome to Halcyon, Most Wanted. Music: `FaultlineDeepMusic.zip` (`sounds/deep/biocenter.ogg`) + Bedrock
  `FaultlineDeep.mcpack`. Tested: scratch `ht2/HTest` (the city painted into a mock world: 39 villagers, walking, work, beds,
  trades, panic, guards chase + hit, protection, wanted 1/2/3, subs hit/hunt/sink/gone, 87 aquarium creatures, 7 real boss
  specimens, books, a whole simulated day with nobody inside a wall), `hp/HalcyonPreview` (leaks, renders).
- **Halcyon fixes (Deep 1.17.1, Bosses 2.1.1)**: admin `/halcyon [player]` (teleportAsync to the plaza; says so if the area
  was generated before the city existed). Building the lab specimens no longer plays every boss's spawn roar (Warden emerge,
  elder guardian curse at volume 5) each time someone walks near the lab (`Wild.SPECIMEN == null` guards in the sea bosses'
  constructors). `HalcyonCity.exempt` = creative AND the permission: an op in SURVIVAL is treated like anyone (wanted,
  protection), so owners can test it. Citizens never teleport into an unloaded chunk (they wait at the edge); guards never
  chase out of the dome; the clock falls back to the main world's when the Dark Ocean's daylight cycle is off. No vanilla
  RAID can start in Halcyon (its beds make it a "village"); Dome Kits refuse spots near it. The Abyssal Chart marks it.
  The day test (scratch `ht2/HTest`, `clearEvents()` each step: MockBukkit keeps every event fired, so long runs crawl)
  found citizens clipping a lectern, a chair, the farm's dome edge, the mine's stairs (now: across a step, out over the next,
  straight down) and its lanterns (now in the roof): 0 in walls over a whole day.
- **Halcyon v2 (Deep 1.18.0)**: THREE DOMES joined by glass HALLWAYS (`Halcyon.Dome` MAIN r100 / AGRI (-134,117) r48 / GUARD
  (128,112) r42, `Hall` HALL_AGRI / HALL_GUARD; one envelope: `innerRel`/`outerRel`/`air()`, `envelope(x,y,z,margin)` for subs and
  dome kits, `shellBlock` for "mining the dome"). Main dome adds the Town Hall (was the barracks), School + playground, Clinic,
  Greenhouse, the Park (pond, gazebo), the miners' bunkhouse, the plaza's meeting BELL (`BELL`), gardens in every free 9-block cell
  (`BOXES`/`blocked`), denser grass/flowers. AGRI dome: fields (`farmCell`/`crop`, 4 crops), the ORCHARD (`TREES`, `treeBlocks`,
  `sapling`), the barn's 8 bunks (`agriBeds`), silo, windmill, beehives, log pile. GUARD dome: barracks (10 beds, `guardBeds`),
  armory, training yard (`DUMMIES`), archery range (`TARGETS`), watchtower, flag. AQUARIUM: one creature per TANK (`Tank`, 42 on
  the main floor = Sunlit kinds, 54 in the new BASEMENT (`BASE_*`, stairs down the west aisle) = the rest), wall signs written at
  runtime (`Exhibits.label`, waxed), NO floating text any more. THE MINE: pithead shed, a 16-tall braced HEADFRAME with a winding
  wheel over a vertical shaft (ladder, rope) + a drift into the gallery, timbered stair tunnel, the gallery's `ORES` faces (8, kinds
  `ORE_KINDS`), smithy corner, rails, and the DIVE ROOM (suit lockers, winch) with a MOON POOL down to a FLOODED TUNNEL
  (`diveRoute`/`divePath`, per seed: straight to the nearest real crust cave (`crustCaveAt`), else a grotto) with an ore pocket
  round its end (`DIVE_ORES`). `DeepGenerator.noiseFor` is package-private; `Halcyon.paint(g, n, p)`. Old chunks don't change:
  delete r.-5.3, r.-4.3, r.-3.3, r.-5.4, r.-4.4, r.-3.4 (+ entities/poi) in `faultline_deep` for the new city.
  CITIZENS v2 (53: 26 in houses, 8 in the barn, 6 in the bunkhouse, 8 guards, 4 kids, the Dock Master): LIKE VILLAGERS when off
  (`loosen`: evenings / play / idle on the plaza with AI on, MEETING_POINT = the bell, HOME = their bed; kept within `LOOSE_R` of
  the plaza; `unloose` walks them back out to the streets; `vanilla-evenings`), scripted elsewhere. REAL WORK: woodcutters chop
  (crack) then FELL the whole tree (sapling planted, regrows `tree-regrow-minutes` 6, `treeFelled`), carry logs to the pile; miners
  crack and DIG an ore face to air (`oreDug`, `ore-regrow-minutes` 5); DIVERS suit up (dive helmet item model on their head), swim
  down the moon pool and the tunnel (`swim` deque, `diveStage` 1-5), dig the ore round its end (to water, back after
  `dive-ore-regrow-minutes` 10, all restored on disable), swim back, change; farmers harvest/replant; teacher + kids at school in the
  morning; doctor, mayor, gardeners. Missing trees/ores are restored when the city wakes (`restoreWork`). GUARDS: alarm = they hunt
  anywhere in the city for 60 s (`alertUntil`; `guard-range` 160, old 64 reads as 160), run the street network when farther than
  `guard-street-chase` 16 (`streetChase`, `nearestSpot`), WANTED 1 = ARREST (`arrest`: teleported onto the dock pad, Slowness,
  wanted cleared; `arrest-at-one-star`), 2+ = fight (melee + arrows only at 2+); a guard you hit turns on you at once; creative /
  spectator attackers are told guards ignore them. Train on dummies (sweep sounds, hay) and shoot practice arrows (`train_range`).
  HalcyonCity cancels villager BREEDING, VILLAGE_DEFENSE (golems) and VILLAGE_INVASION spawns on its grounds. Tested: scratch
  `ht2/HTest` (whole city painted with the generator; 53 citizens, arrests, fights, felled trees, dug ore, divers in the water,
  87 fish one per tank, 0 in walls over a day; sign text is a MockBukkit gap), `hp/HalcyonPreview` (0 leaks, 0 spills).
- **Mimics locked to names (Items 1.3.15)**: `/mimicplayer` (every subcommand, tab completion too) only works for the usernames in
  `mimic-player.allowed-users` (default `[voisethegoat]`, any case, op or not) and the console (`MimicPlayer.mayUse`); the
  `items.mimicplayer` permission no longer opens it (an empty list `[]` = the old permission rule). The command lost its
  plugin.yml `permission:` so non-ops on the list can see it.
- **Pearls 5 s + Bedrock right-click shield (Items 1.3.16)**: `pvp-limits.ender-pearl-cooldown-seconds` 7 -> 5 (`Balance.num`: an
  old 7 reads as 5; the mimic's `pearlTicks` follows). `Items/BedrockShield.java` (`bedrock-shield.enabled`, `hold-grace-ticks` 6):
  a BEDROCK player's right-click with a shield in either hand = `startUsingItem` (server-side block); Bedrock only repeats a held
  use while pressing on a block, so a FAKE BARRIER (`sendBlockChange`, that player only, into real air ~2 blocks along the look,
  never in their body) is kept in front of them; every use refreshes the hold, no use for the grace = `clearActiveItem` + the
  fake block reset. Down too on hotbar change, shield gone / on cooldown (axe), creative/spectator, quit, disable. Usable doors /
  chests win over a main-hand shield; a usable main-hand item (food, bow, pearl, blocks...) wins over an off-hand one. Sneak
  blocking (Geyser's) still works. The third-party BedrockShield plugin does the same thing: run only one. Tested (scratch
  `bs/BsTest`: Java untouched, raise, held 40 ticks, release, axe cooldown, the 7 -> 5 read). UNTESTED with a real Bedrock client.
- **Quiet events + Ember Storm fix (Events 2.1.1, Items 1.3.17)**: events just happen, nobody is told. FaultlineEvents
  `announcements: false` (`FaultlineEvents.loud()`, `say()`; `Ev.announce` returns early): no start/end chat lines, titles or
  fanfare for the Blood Moon, Fog, Lantern Night, Windy, the Crimson Champion (its fight bar near it stays) or the Nether / End
  nights; `boss-bar: false` (`showBar()`) = no event bar and no realm night bar (sleepers get "n/m asleep" in the action bar).
  `/fevent` still says what's on. Items `weather.announcements` / `weather.boss-bar` (both false) do the same for the sandstorm,
  blizzard and eclipse. EMBER STORM: embers never set anything on fire (no fire ticks; a scorch of `realms.ember-storm.damage`
  2 as IN_FIRE damage), and ANY block over your head (glass, leaves, slabs, carpet; not fire / light / liquids) up to
  `realms.ember-storm.roof-height` 32 over your hitbox's middle or corners keeps you safe (was: a solid block within 6).
  Tested (scratch `rl/RlTest`).
- **Kingdom teleport (Kingdoms 1.4.2)**: admin `/kingdoms tp <1|2|3|outlaws|all>[,more] [player]` (aliases `bring`, `summon`;
  `kingdoms.admin`): every online member of those kingdoms (outlaws = no kingdom) is teleported to you, or to the named player
  (the console must name one); the destination player and the sender never move; riders are dismounted first; teleportAsync
  with a plain-teleport fallback; each one is told who brought them, logged "[Tp]". Tested (scratch `ktp/TpTest`).
- **Lag pass (Items 1.3.18)**: the pie chart limit (`ModGuard.tickOne`) re-ran up to 96 line-of-sight block walks per player every
  5 ticks even for players standing still (an AFK player beside a chest room = the full budget forever); now a player whose
  eye block hasn't changed (`lastEye`) is re-checked once a second. Checked and fine: every full-world entity scan is a one-off
  (startup / command), Kingdoms' and the Index's Discord HTTP is off the main thread. For real lag ask for a spark profile.
- **Data files can't be cut in half (Items 1.3.19)**: the live server's `accessories.yml` was truncated mid-write ("found unexpected
  end of stream" at line 543): it was written straight over itself on the main thread on EVERY accessory change, so a crash /
  kill / full disk mid-write left half a file, the plugin then loaded NOBODY's accessories and its next save erased the rest.
  `Items/SafeYaml.java`: `write(plugin, file, text)` = `<name>.tmp` + atomic move, on one daemon writer thread (in order) while
  the plugin runs, on the main thread when disabled (`isEnabled()` is false inside onDisable), `flush()` at the end of
  onDisable; `load(plugin, file)` = a file that won't parse is copied to `<name>.broken-<time>` and SALVAGED section by
  section (each top-level key parsed alone; `lost` = the unreadable keys). `AccessoryManager.load` uses it (`damaged`,
  `salvaged`) and `recoverFrom(AccessoryBackups)` (right after the backups load) gives every player missing from a damaged file
  their NEWEST accessory snapshot (`AccessoryBackups.newest()`). `/accrestore empty` = everyone with empty slots gets their newest
  snapshot (for a file that was already saved over). Every YAML data file in Items saves through `SafeYaml.write` (accessories,
  accessory backups, balloons, blue portals, camera, emotes, fishing, mimic world, offline spots, races, totems, vanish, coords);
  the accessory backups are no longer rewritten in full on every quit (the 30 s timer does it). RULE: data files go through
  `SafeYaml`, never `yaml.save(file)` on the main thread. Tested (scratch `acc/AccTest`: the same "quoted scalar" cut, 3 of 4
  salvaged + the cut one from its backup, the broken copy kept, the file whole again, `/accrestore empty`).
- **"mb" truce + 2-minute combat (Items 1.3.20, `Items/Truce.java`, `truce:`)**: two players who fought each other (melee,
  their projectiles, their pets, within the combat window = DonutCombat's `combat-duration` read by reflection, else
  `mimic-player.combat-tag.seconds`) both say a word from `truce.words` (mb, mb all, my bad, mbmb; case and punctuation
  ignored) within `confirm-seconds` 30 = the fight stops: each is taken out of combat through DonutCombat's PRIVATE
  `endCombatForPlayer(UUID)` (getDeclaredMethod + setAccessible) and the built-in tag (`CombatTag.clear`), unless they're still
  fighting another player or a mimic (`noteMimic` from `CombatTag.tag`): then only that pair is dropped and they're told who's
  left. Hitting after saying mb cancels your mb; hitting again after a truce is a new fight. Logged "[Truce]". The built-in
  tag is 120 s now (old 30 reads as 120); DonutCombat's length is `combat-duration` in ITS config (server side, 120 = 2 min).
  Tested with the real DonutCombat 1.1.0 jar (scratch `tc/TcTest`).
- **Full disk (Index 1.9.10, Items 1.3.20)**: the live VPS had ~200 KB free: THAT is what cut accessories.yml and
  saveguard.yml in half (and can cut player .dat files = rollbacks). `SafeYaml` is in the Index too (saveguard, progress,
  museum, daily, weakness, watch, reports, suggestions); salvage now goes one level down (`CHILD`: a `players:` section loses
  only the cut-off player). `SafeYaml.diskCheck` (Items on enable, Index on enable + every 10 min) warns the console and ops
  under 500 MB free. A failed write leaves the old file whole (temp file first).
- **SafeYaml pending writes (Items 1.3.21, Index 1.9.11)**: background saves meant a file read back from disk right after a
  save could miss it (two /report or /suggest in a row lost one; emote / camera crash data on join). `SafeYaml.write` now
  keeps the queued text in `PENDING` (several saves in a row = only the newest is written) and `SafeYaml.fresh(file)` /
  `load` read it first. RULE: re-read a SafeYaml file with `SafeYaml.fresh`, never `YamlConfiguration.loadConfiguration`.
- **Audit: safe data files in EVERY plugin (Deep 1.18.1, Bosses 2.1.2, Ships 1.6.13, Skills 1.0.2, Raids 1.3.2, Kingdoms
  1.4.3, Cosmetics 1.1.6, LimboBlackMarket 1.2.3, Items 1.3.22)**: `YamlConfiguration.loadConfiguration` returns an EMPTY
  config for a file it can't parse, and the next save wrote that over the real file (a full disk = every tier, ship,
  kingdom member, cosmetic unlock, skill, bounty, dome, den rep gone after one restart). Each plugin now has its own
  `SafeYaml` copy (same code as Index's + `save(plugin, y, file)` that keeps the old try/catch(IOException) and
  `saveNow(y, file)` = atomic on this thread, used for Bosses' boss form inventory and Jacob cutscene crash files); every
  data load is `SafeYaml.load(...).yaml`, every save atomic, `SafeYaml.flush()` at the end of each onDisable. Tested: a cut
  Kingdoms data.yml keeps 5 of 6 players (scratch `kcut/KCut`). Also audited, clean: async code (only file/HTTP work off
  the main thread), every getCommand() has its plugin.yml entry, 26.2-only crash patterns (particle data, velocity, slime
  class spawns). RULE: new data files in any plugin go through that plugin's `SafeYaml`.
- **The dupe fix: logout copies (Index 1.9.12, `SaveGuard`, `save-guard.restore / kick-on-dupe / kick-message /
  restore-max-days`)**: the shulker dupe = a player's save not written at logout (full disk...) while the shulker in the world
  was. ONE TICK after a player quits (every plugin's quit code done: Race's lent items, boss form, DonutCombat's combat-log
  kill) their inventory + ender chest are written to `plugins/FaultlineIndex/inventories/<uuid>.yml` (`snapshot`,
  `SafeYaml.saveNow` = straight to disk; can't write = the old copy is DELETED, never left stale). On join (LOWEST) counts
  differ from the logout print = `restore`: inventory + ender chest set to the copy (only if its `at` matches the print and
  it's under `restore-max-days` 14), saved; came back with MORE (any material up) = a dupe = also kicked 2 ticks later with
  `kick-message`; only less = put back + told, not kicked. Same counts = copy deleted. A death within 2 s AFTER the copy was
  taken deletes it. Unclean stop = copies of players online then deleted; on shutdown the copy is taken in `shutdown()`.
  After restoring a world backup ON PURPOSE delete `inventories/` first. Tested (scratch `dupe/DupeTest`: shulker dupe ->
  diamonds gone + kicked, wiped -> back + not kicked, combat-log death, lent item taken back at logout, normal relog, stale copy).
- **DupeGuard (Index 1.9.13, Items 1.3.23, `Index/DupeGuard.java`, `dupe-guard:`, data `dupeguard.yml`, `/dupeguard [check
  <player>]`, perm `faultlineindex.dupeguard.exempt` op)**: every valuable stack-of-1 item (shulker boxes, NETHERITE_* /
  DIAMOND_*, elytra, mace, trident, totem, heavy core, bundles, anything enchanted, anything with a faultline* / limbo* PDC
  key: `tracked`) gets a serial (item PDC `faultlineindex:uid`) when seen in a survival player's inventory. Each serial's last
  place is remembered (`seen`: `p:<uuid>` = inventory + ender chest + cursor, `c:<world>;x;y;z` = a container, `m:<entity>`
  = a chest minecart / boat / donkey; saved every 5 min, 60 days). A serial twice in one place, or in a new place while the
  old place STILL holds it (`holds`: checked live; offline / unloaded = never punished) = a COPY: deleted (inside shulkers /
  bundles too), Watch ALERT kind `dupe`, the holder kicked (`dupe-guard.kick`; someone who merely opened a container isn't).
  Scans: every online survival player ~once a second (spread over ticks), real storage on open / close (`STORAGE` types only,
  never a crafting grid / anvil / plugin menu / player holder: a dye-recipe preview would have looked like a copy), pickups,
  2 s after join. Both halves of a double chest are one place (`halves`). No false kicks: creative clones get a new serial
  (`onCreative`), leaving creative re-serials everything, mob death drops (mimic copies) re-serialed, exempt staff and 15 s
  after an InventoryRollbackPlus "Backup" menu click (`graceUntil`) get a new serial instead. Stackables (heads, string) are
  never serialed: string dupers still work. `auditPaperConfig` warns when config/paper-global.yml has
  `unsupported-settings.allow-piston-duplication` (TNT/carpet/rail dupers), `allow-unsafe-end-portal-teleportation` (sand
  dupers) or `allow-headless-pistons` on. SaveGuard copies carry `version` (a copy from another Minecraft version is never
  restored). Items 1.3.23: `/totems` name lookup tries `getOfflinePlayerIfCached` before scanning every player file.
  Tested (scratch `dg/DgTest`: serials, string/dirt untouched, legit chest hand-off, copy to another player, two in one
  inventory, copy in a chest, copy inside a shulker, creative, op, mob drops, save).
- **DupeGuard audit (Index 1.9.14)**: shulker boxes / bundles are first read through their data component
  (`DataComponentTypes.CONTAINER` / `BUNDLE_CONTENTS`, `anySerialInside`, no meta copy); only a box holding a serial gets the
  slow getItemMeta read (every player's shulkers were copied once a second). Players who were online at an unclean stop
  (`SaveGuard.crashVictim`, first 2 hours after the restart) still lose a copy but are NOT kicked: a crash rollback makes copies
  that aren't their fault. Checked and fine: mimic drops are re-serialed (its drops are added at NORMAL, DupeGuard runs at
  HIGHEST), plugin menus (Wardrobe preview, shops, ship holds) are never scanned, smithing / anvils / dyeing keep the serial
  and consume the input. Known gap: a staff `/accrestore` that puts back an accessory the player had since stored elsewhere
  counts as a copy once it's taken out of the slots.
- **Audit (Items 1.3.24)**: nine Items data files were still LOADED with `YamlConfiguration.loadConfiguration` (balloons,
  races, fishing, coords, offline spots, vanish, mimic world, blue portals, totems): a cut-off file came back empty and the next
  save wrote that over it. All load through `SafeYaml.load` now (salvage + `.broken-<time>` copy); `mimic_memory.yml` was still
  saved with `y.save` on the main thread, now `SafeYaml.write`. Checked and fine: no direct `setVelocity` without a finite check,
  no `Slime.class` spawns, every FLASH / EFFECT particle has its data, SaveGuard's logout copy vs DonutCombat's combat-log kill
  (the copy is taken after the death, so it's already empty), the bundle loader's order and enable path.
- **Jacob + Kraken pass (Bosses 2.2.0, Items 1.3.25 = pack hash, FaultlineSMP.zip)**: DIAMOND JACOB'S LOOK (`tools/jacob_models.py`,
  previews `tools/previews/jacob_armor*.png`, `jacob_*_face.png`): no red anywhere (lining, plume and phase 4's fire are BLUE
  soul fire: `SOUL_FIRE_FLAME`/`SOUL` particles, blue warning rings; red danger rings kept); a diamond VIKING HELM (segmented
  dome + gold spangen ribs, knotwork brow band, curved diamond horns ringed in gold, a spectacle eye guard with two MIRRORED
  eye holes (exact pixel table `L` in `visor`: the old holes sat at uneven columns and looked deformed), glowing eyes with a
  white core, nasal, a mouth guard with breathing slits, cheek plates, a mail aventail), a fur mantle, scale pauldrons with a
  gold boss, a tabard, and a two-piece CAPE (`jacob_<form>_cape_top/low`, `makeCape`/`renderCape`: spring physics hanging from
  the shoulders, swings with turns and movement). Animation: joints follow their pose on a spring (`jvel`, k 1.1 / damping
  0.38: snappy with a little overshoot; cutscenes and death still lerp), hit-stop on heavy hits (`hitStop`, 2-3 ticks), slash
  trails from the weapon tip (`lastTip`), a telegraph flash + sound when he picks a move (phases 2+). CUTSCENES: spectators
  see invisible mobs, so his hitbox slimes / Bedrock mirrors showed in every cutscene: `JCut.hideBoxes` hides them
  (`hideEntity`) from the viewers for the cutscene (re-checked every 10 shots), `showBoxes` on restore.
  THE KRAKEN'S MODEL (`tools/kraken_models.py`, new; previews `kraken_mantle.png`, `kraken_arm.png`): a blocky blue-grey
  octopus (amber veins from phase 2, grey when dead): domed mantle, fins, brow ridges, small glowing amber eyes, siphon,
  warts; arms with big ringed teal suckers and curled tips. Same model names / eye / beak / segment sizes as before.
  RIPTIDE SNATCH (attack 14, `runner()`, `riptideSnatch`): a fighter in water farther than `kraken.chase.distance` 20
  (Abyssal: station + `abyssal.chase-distance` 30) and within `chase.max-distance` 120 = he jets after them (`push` 0.16,
  `speed-boost` 1.2, only that player as his target), an arm grabs within reach and REELS them to his beak (`reel` in
  `gripTick`): bite `damage.snatch-bite` 12 unblockable + knockback; 3 hits (1 with eelskin) or 6 s break free; gives up
  after `max-seconds` 9; `cooldown-seconds` 12. Starts even mid-rest. Not at sea. Tested (scratch `kt/ch/KrakenChaseTest`).
- **Jacob animation pass (Bosses 2.2.1)**: what made him look stiff/generated, fixed in the Jacob class: (1) every joint
  had the same spring, so nothing overlapped: now per-part springs `STIFF`/`DAMP` (legs 1.3/0.33 planted, body 1.15/0.38
  leads, weapon arm 0.85/0.46, off arm 0.6/0.55, head 0.55/0.55 arrive later and overshoot a little); (2) moves SNAPPED back
  to the idle on `end()`: now `recoverT` 14 = he eases out of the move (idle lerp 0.11, walk 0.14 while it runs); (3) holds
  were frozen copies (`slamPose, slamPose`): `settled(p)` = a moving hold that sinks in and starts coming back; (4) the idle
  was a clean sine loop: `breath()` (slow in, quick out, a pause, drifting), uneven weight shifts between the legs, and
  `idleBeat` every 4-9 s while idle (neck roll, glance, weapon sags, shoulders squared, feet shift); a little uneven drift
  on every pose (`n1`/`n2` in render); (5) the walk bob was backwards (highest at the footfall): `stridePose` is lowest at
  the footfall, hips roll onto the planted leg, the passing foot lifts, arms trail the legs (`lag`), head stays level;
  (6) turning on the spot shuffles his feet and leans into the turn (`turnAmt`, `turnPh`). Previews: scratch `ja/`
  (`JacobAnim` dumps his real `shown` pose per tick from MockBukkit, `render.py` draws it; ZombieMock#setShouldBurnInDay
  stubbed with `kt/Patch`).
- **Kraken animation pass (Bosses 2.2.2)**: `Kraken.Arm.solve()`: the bend wave runs root to tip SIDEWAYS and UP/DOWN a
  quarter beat apart (a slow corkscrew), each arm on its own clock (`rate`, `off`) with its strength swelling and fading;
  the tip coil grows over the last 5 segments (quadratic) and eases in/out (`curlNow`, attacks used to snap it); WATER DRAG
  (`prev`: each joint keeps 42% of last tick's spot toward the tip, 22% while striking) so arms trail and whip; a per-tick
  move cap per joint (1.1 x scale/4 idle, 2.6 striking; the reach solver flips straight <-> bent and snapped all 8 arms).
  Idle arms drift on uneven per-arm sums of sines and FLARE out like an umbrella right after each jet (`sinceJet`). The
  jet is a quick 3-tick squeeze and a slow release (was a symmetric sine); the head NODS forward on each jet on a spring
  (`nod` in `rotBase`/`rotModel`); breathing is two sines. Checked in scratch `ka/` (`KrakenAnim` dumps the joints from
  MockBukkit with `EntityData#getHeight` stubbed, `draw.py`): worst tip jump 7.5 -> 3.0 blocks/tick^2, no NaN.
- **Bosses 2.2.3**: Diamond Jacob's Bedrock stand-in (the zombie from `proxy`) wears a full diamond set + a diamond sword
  (drop chance 0). Bedrock still can't see his model, cape or animations (display entities), nor the Kraken's new model (a
  glow squid stand-in; his arms reach Bedrock as BedrockFx dust, so the new arm motion shows there).
- **FAULTLINESMPJAR (one jar for everything, `plugins/FAULTLINESMPJAR`, built by `tools/build_bundle.sh` into
  `release/FAULTLINESMPJAR.jar`)**: a loader plugin (`load: STARTUP`) carrying the 11 plugin jars as `bundled/<Name>.jar`.
  On start each is copied to `plugins/FAULTLINESMPJAR/jars/` (only when changed, temp + atomic move) and loaded with
  `PluginManager.loadPlugin` in dependency order (`Bundle.ORDER`); Paper enables them in its normal POSTWORLD pass (loaded
  after the worlds = enabled by hand). Names, commands, PDC namespaces and DATA FOLDERS are unchanged: Paper's
  `SpigotPluginProvider` puts the data folder at `server.getPluginsFolder()/<name>` whatever the jar's location. A plugin
  also installed as its own jar wins (the bundled one is skipped). `/faultlinesmpjar` (`/fsmp`) = status. Tested in
  MockBukkit (all 11 load + enable); the real Paper runtime-load path was read from Paper's source, not run (no PaperMC
  download here). RULE: after changing any plugin, rerun `tools/build_bundle.sh` too.
- **/faultline reload (FAULTLINESMPJAR 1.1.0) + pack resend (Items 1.3.26)**: `/faultline reload [force]` (`faultlinesmpjar.admin`)
  swaps every bundled plugin for the copy inside the FAULTLINESMPJAR.jar NOW on disk (read fresh with a ZipFile on `getFile()`),
  no restart: nothing changed = refused (`force` anyway); anyone in `faultline_deep` = refused (the Dark Ocean's generator is
  FaultlineDeep's code), else that world is saved + unloaded after Deep disables and Deep makes it again on enable. All 11 go
  together (they cache each other: mixing old/new isn't safe): inventories closed, disabled newest first (each saves like a
  shutdown), `forget()` = their commands out of the command map + out of Paper's `PaperPluginManagerImpl.instanceManager`
  (`plugins`, `lookupNames`, `dependencyTree.remove(meta)`, reflection; plain `plugins`/`lookupNames` fields as a fallback), new
  jars written (temp + atomic), loaded, enabled in `ORDER`, `syncCommands` + `updateCommands`. A plugin installed as its own
  jar is never touched (`ours`). The loader itself can't swap its own code: a new loader needs a restart. Tested (scratch
  `rld/ReloadTest`: 11/11 new instances, 12 plugins listed, commands on the new copies); the Paper-internal path is from
  Paper's source, not run on a real server. PACK RESEND: `PackHash.refresh` returns whether the hash CHANGED; when the main or
  music pack changed on GitHub, everyone online is sent the new one (`item-textures.resend-on-change`, true). Before, players
  kept the old pack (cached by hash) until a rejoin after the 10-minute check, and new boss parts (Jacob's cape) showed as
  missing-texture blocks.
- **Bedrock models for Jacob + the Kraken, the red Kraken (Bosses 2.3.0, Items 1.3.27, FaultlineSMP.zip)**: Diamond Jacob's
  and the Kraken's Bedrock stand-ins are now ARMOR STANDS (invisible, not markers: Geyser draws helmets only on real stands)
  wearing PAPER with item model `faultline:<item>` (`proxyModel`, set only when it changes; `proxyPlace` moves it), which
  `bedrock/faultline_bosses_mappings.json` maps to helmet attachables in `bedrock/FaultlineBossModels.mcpack`: a whole
  jointed rig with looping animations. Stands only yaw, so each state is its own item: `jacob_b_<armor|blaze>_<idle|walk|
  swing|slam|ride>` (`bedrockState()`: P1 = ride, cutscene/defeat = idle, moves 10/32/34/99 = slam, any other move = swing,
  moving = walk), `kraken_b_<1|2|3|dead>_<idle|swim|attack>` (stand at his middle minus 1.5 x scale, his yaw). Made by
  `python3 tools/bedrock_bosses.py <unpacked FaultlineSMP.zip> bedrock --preview tools/previews` (reuses the Java textures;
  Java px -> Bedrock (x, y, -z); previews `bedrock_jacob_b.png`, `bedrock_kraken_b.png`; stamps `bedrock_packs.yml`).
  `/bedrockcheck` knows the new mappings file. BedrockFx `BODY` skips `kraken_tentacle*` (the stand draws his arms now).
  UNTESTED on a real Bedrock client: rotation signs / UV orientation are best guesses. THE KRAKEN IS RED (`tools/kraken_models.py`
  palettes: deep reds, gold veins from phase 2, yellow-gold eyes, cream suckers).
- **No shulkers in shulkers (Items 1.3.28, `Items/NestGuard.java`, `nest-guard:`)**: players had shulker boxes inside shulker
  boxes (vanilla refuses it: a Bedrock/Geyser glitch, a hacked client or a dupe). A placed box's menu refuses shulker boxes
  (place, shift-click, number keys, F swap, drag) and is re-checked a tick after every click there; hoppers can't push one
  into a box; a box ITEM holding boxes (any depth, also inside bundles in it) or a bundle holding one is taken apart (`nests`
  = the CONTAINER / BUNDLE_CONTENTS component, meta only when it's missing; `strip`): players every `sweep-seconds` 5, on join,
  pickup and opening anything; real storage on open / close. Taken-out boxes keep their contents and go back to the player
  (full = dropped), never deleted; logged "[NestGuard]". Tested (scratch `ng/NgTest`).
- **The Caravan nerfed hard (Items 1.3.29, Index 1.9.15)**: every 8 h (was 3), stays 20 min (was 60), first one 2 h after a
  start, 4 offers (was 8), each offer sells ONCE (a trader's uses are shared by the whole server), and each player gets ONE
  trade per visit (`caravan.trades-per-player` 1; `onTradeLimit` cancels PlayerTradeEvent, reset each camp). New
  `DEFAULT_STOCK` ~3x the prices; GONE: elytra, Ankh, Cross, nether star, enchanted golden apple, wither skull (the Mythic Bag
  is 24 diamonds + 1 netherite, weight 1). `cfg()` reads 1.2.x's defaults (180 / 60 / 8 / 30) as the new ones (`Balance.num`)
  and a server `caravan.stock` still equal to the old list (`OLD_STOCK`) as the new list. Tested (scratch `ng/CvTest`).
- **Ghost blocks (Items 1.3.30, `Items/GhostFix.java`, `ghost-fix:`, `/ghost` = `/fixblocks`)**: players right-clicking shelves,
  trapdoors etc. got ghost blocks. CAUSE FOUND: the pie chart limit (`ModGuard.tickOne`) spent its 96 sight checks a tick
  walking chunks from the -x/-z corner, so with a big storage room west/north of you the shelf (a hidden block entity) right
  beside you never turned real; standing still (budget 0) skipped it too. Now chunks go nearest first and anything within
  `touch-distance` 6 is shown without using the budget (scratch `ng/GhTest2`: old jar fails, new passes). PLUS a general
  resync: after every RIGHT_CLICK_BLOCK (MONITOR, cancelled or not), a cancelled place and a cancelled break, the real blocks
  (clicked, the one on the clicked face, a door's / bed's / tall plant's other half) are re-sent to that player 2 ticks later
  (`send`: one multi-block packet + block entity data for shelves / signs / chests...), so trapdoors / doors / placed blocks
  can't stay ghosts whatever caused them (cancelled clicks, ViaVersion translating 26.2 blocks for older clients). `/ghost`
  re-sends everything within `command-radius` 6 (once every 3 s).
- **Starfall is decoration (Events 2.1.2, Index 1.9.16)**: no more fallen stars to walk into (no sea-lantern displays, no
  rewards, stat `star_shards` never counts; the Star Catcher achievement is gone). Instead every
  `realms.starfall.shooting-stars.every-seconds` 3 each player in the End gets a private SHOOTING STAR (`Realms.shootingStar`:
  END_ROD head + violet / gold DUST tail, forced long-distance particles 40-90 blocks out and 35-65 up, streaks across the
  view for ~1 s and burns out in a firework puff, sometimes a far twinkle). The XP x1.5 and no elytra wear stay. Tested
  (scratch `rl/RlTest`: 0 displays after a starfall; its "void storm enderman" check fails in this MockBukkit because the mock
  enderman has 20 max health, buff 20 -> 25 works).
- **Lag pass (every plugin bumped: Items 1.3.31, Bosses 2.3.1, Ships 1.6.14, Kingdoms 1.4.4, Index 1.9.17, Deep 1.18.2,
  Raids 1.3.3, Cosmetics 1.1.7, Events 2.1.3, Skills 1.0.3, LimboBlackMarket 1.2.4)**: measured with a sampling profiler on
  all 11 plugins in one MockBukkit server, 20 moving players, a base of 400 chests / signs / shelves (scratch `prof/Prof.java`:
  a sampler thread reads the main thread's stack every 0.5 ms, buckets by outermost + innermost plugin frame; mock players
  override getTrackedBy / addResourcePack): 0.64-0.68 -> 0.20 ms a tick. Fixes: (1) `X.getItemMeta().getPersistentDataContainer()
  .has/get/getKeys` (a full meta copy) -> Paper's read-only `X.getPersistentDataContainer()` in every plugin (35 places; Ships'
  `has()` = isBall/isCannon/isHammer checked every tick per player was 34% of all samples); (2) `getHolder() instanceof` ->
  `getHolder(false)` everywhere (39 places + the quest menu / NestGuard / Wardrobe / accessory-menu clicks): getHolder() COPIES a
  chest's block state, and `AccessoryManager.hasEquipped` (asked many times a tick per player) called it on whatever the player
  had open; (3) head tags only move every 2 ticks (teleport duration 2 keeps it smooth) and once a second while nobody is shown
  the tag; `spot()` uses getHeight (no BoundingBox); (4) Glimmertide `active()` and DenFestival `today()` cached a second (date
  parsing + zone lookup every tick); (5) SaveGuard skips the serialize round trip for an item hash that already passed (`okHashes`);
  (6) Halcyon's flow guard tests the world + distance before reading config (every water/lava flow on the server hits it).
  RULE: read item PDC through `ItemStack#getPersistentDataContainer()`, and use `getHolder(false)` unless you need a snapshot.
- **/mball (Items 1.3.32)**: `/mball` (alias `/mb`) = saying "mb all" in chat (`Truce.run`: broadcasts "<name> mb all", then
  `mb(id)`; "You're not fighting anyone" otherwise). DonutCombat blocks every command but /msg /r /tell in combat (its
  PlayerCommandPreprocessEvent handler is HIGHEST + ignoreCancelled), so `Truce.onMbCommand` catches `/mball` / `/mb` (and the
  `faultlineitems:` forms) at LOW, runs it and cancels the event: DonutCombat never sees it, other commands stay blocked.
  Tested with the real DonutCombat 1.1.0 jar (scratch `tc/TcTest`).
- **Personal abilities (Items 1.3.33, Index 1.9.18, `Items/Abilities.java`, `abilities:`, data `abilities.yml`)**: admin-only
  items (`/adminmenu`, perm `items.abilities.admin` op: top row = click to get one of the 5 items, heads below = players with
  an ability, click = REMOVE it; also `/ability list | remove <player> | give <player> <id> | item <id>`, players `/ability` =
  theirs). Item = PAPER + vanilla item model + glint, stack 1, PDC `faultlineitems:ability_item` = id (+ `ability_<id>` for the
  Index). Right-click = that ability bound to the UUID FOREVER (item used up, saved via SafeYaml), ONE per player (a second one
  is refused). FROST (Star; `frost.*`): melee / arrow hits 50% Slowness II 3 s + freeze overlay (freeze ticks below the damage
  line), 1.5 s per victim (server ticks). AIM (Lucian; `aim.*`): an arrow he shoots locks onto the living thing nearest his aim
  (`pick`: 14 degree cone, 64 blocks, in sight by a block walk, players first; never invisible / creative / his pets / boss
  hitboxes) and turns toward it every tick keeping its speed (`steer`, `turn` 0.35, Safe.vel); shields block it as normal; an
  arrow hitting a block bounces at its target (or anyone in sight within 32) up to 2 times: a new arrow of the same type with
  the same damage / crit / pierce / fire / pickup / potion, the old one removed (no extra arrow). SPEED (Voise): MOVEMENT_SPEED
  modifier `faultlineitems:ability_speed` x1.2 since 1.3.34 (`speed.multiplier`; was 2.0, an old config's 2.0 reads as 1.2). HOPS (Zombie): JUMP_STRENGTH +35% (`ability_jump`) +
  SAFE_FALL_DISTANCE +50% (`ability_fall`). SHADE (Sin): endless ambient Strength II, Swiftness II, Fire Resistance, and
  Invisibility until a totem pops (EntityResurrectEvent MONITOR); it comes back `shade.invis-return-seconds` 300 later or on
  respawn. Re-applied every second; removed abilities strip only their own modifiers / endless ambient effects. Index: 5
  entries (weapons) with existing icons. Tested (scratch `ng/AbTest`; MockBukkit needed `InventoryMock.getHolder(boolean)`
  patched to getHolder() (`hp/Patch2`) and has no JUMP_STRENGTH or arrow flight).
- **Skyhop + mace enchants (Items 1.3.35, Index 1.9.20)**: Skyhop's JUMP_STRENGTH bonus 0.35 -> 0.42 (`Balance.num`: an old
  0.35 reads as 0.42; ~2.2 blocks). Maces may carry DENSITY I and FIRE ASPECT II too (`mace-enchants.allowed`; a server config
  still holding exactly the old three-key list gets both added in `MaceEnchants.allowed()`). Density over I is capped to I,
  Fire Aspect III (books) to II; everything else is still stripped. Tested (scratch `ng/MaceT`).
- **Bedrock right-click shield OFF (Items 1.3.36)**: Bedrock clients DREW 1.3.16's fake barrier in front of them and collided
  with it (rubberbanding = "laggy"). New key `bedrock-shield.right-click` (default false; the old `enabled: true` in server
  configs is ignored). Bedrock players block by sneaking (Geyser). The third-party BedrockShield plugin uses the same fake
  barrier trick: remove it too.
- **Audit (Items 1.3.37)**: `DarkLoot.onOpen` copied a block state (`getHolder()`) for EVERY container opened on the server before
  checking the world: now the world check comes first and it uses `getHolder(false)`. `Abilities.frostReady` is pruned every
  minute (mobs Star hit never "quit"). Checked clean: no unguarded `setVelocity`, no `Slime.class` spawns, no meta-copy PDC
  reads, FLASH / EFFECT particles all carry data, data files all load through SafeYaml (the remaining loadConfiguration calls
  read jar resources / third-party or old files), NestGuard, Abilities (strip / grant / Shade pop / Aim bounce), GhostFix.
- **Legendary weapons, the Toilet Raid, the Chrome Runner (Items 1.3.38, Index 1.9.21; all ADMIN ONLY)**:
  `Items/Legendary.java` (`legendary:`, `legendaries.yml`, `/legendary [list|give <id> [player]|reset <id>]`, perms
  `items.legendary.craft` / `items.legendary.admin`, op): three shapeless recipes, each craftable ONCE on the whole server and
  only by `items.legendary.craft` (PrepareItemCraftEvent clears the result otherwise; CraftItemEvent records it, no shift-click,
  Crafter blocks cancelled; `/legendary reset` allows one more). Item PDC `faultlineitems:legendary` = id + `legendary_<id>`,
  unbreakable, vanilla models. STORMBREAKER (mace + 2 breeze rods + 3 wind charges + heavy core; Unbreaking III / Mending /
  Density I so MaceEnchants keeps them): right-click = launch (vy 1.5), dive, blast on landing: 4 HP within 1.5, 2 within 2.5,
  1 out to 4, thrown ~4 up, no fall damage, 30 s; every melee hit = a hop (vy 0.42). VOID PIERCER (netherite sword + 4 end
  crystals + 2 dragon heads + elytra): blink 12 along the look (own block walk; MockBukkit has no rayTraceBlocks), purple blast
  (3 dmg r 3.5) at both ends, Speed II 10 s, 35 s. INFERNAL REAPER (netherite sword + 4 nether stars + 2 magma cream + wither
  skeleton skull): Fire Resistance while carried; hits = 12 s of fire, and while the victim has Fire Resistance it takes 1 a
  second of plain damage (burns through it); right-click EARTHSHATTER (the owner listed it after the Reaper with no recipe, so
  it's the Reaper's ability): rings of basalt/blackstone display spikes r 6, 4 dmg, 25% frozen 1 s (held in place), 25 s.
  `Items/ToiletRaid.java` (`toilet-raid:`, `/toiletraid [start [waves]|boss|spawn <kind> [n]|stop|restore|plunger]`, perm
  `items.adminbosses`; Golden Plunger LIGHTNING_ROD + PDC `golden_plunger`, admins only): 10 waves round the spot (6 + 3/wave,
  +40%/extra fighter, max 45; health +6%/wave), kinds Grunt / Speed Flusher / Plunger (sludge snowballs) / Tank / Bomb (fuse
  1.5 s, no block damage) / Golden (buffs). A toilet = invisible zombie (tags `faultline_toilet`, `faultline_toilet_<kind>`)
  wearing a player head (random online player or `head-skin`) + 7-9 block displays (`faultline_toilet_part`) teleported every 2
  ticks (k = zombie scale x 2.05). Then THE PORCELAIN COLOSSUS (`faultline_toilet_colossus`, scale-4 zombie, 12000 +40%,
  -25% damage): Lid Slam (crater), Flush (pull), Eye Laser + Rampage (cut blocks), summons, Sludge Barrage, Toxic Overflow; it
  breaks blocks in front of it every 4 ticks (`wreck`: never block entities / TOUGH / liquids / faultline_deep; first BlockData
  per spot kept in `griefed` for `/toiletraid restore`, lost on restart; `boss.restore-after-fight` false). `ToiletRaid.rewards`
  = shared reward runner ("item MAT n" or a console command, {player}/{enchant}). `Items/ChromeRunner.java` (`chrome-runner:`,
  `/chromerunner [summon [player]|kill|chip|spine [player]]`, Overclocked Chip ECHO_SHARD + PDC `overclocked_chip`): Kade Voss,
  an ORIGINAL cyber-merc (the owner asked for a David Martinez boss + Sandevistan; that's a real franchise's character, so it's
  an original one and the drop is the CHRONO SPINE): invisible zombie in dyed leather + a player head, 7000 +35%, -20%, 15%
  dodge; Overclock (Slowness IV on everyone, blinks behind each), Gorilla Punch (shield cooldown), Monowire, Smart Barrage
  (homing snowballs), Missiles, Cyberpsychosis < 30%. Chrono Spine (AMETHYST_SHARD, PDC `chrono_spine`): top damager always,
  others 25%; right-click = 6 s Speed IV / Haste II, everything within 16 Slowness III, 90 s. /itemsmenu + /adminmenu row 2
  (slots 10-16). Index: 14 entries, achievements Flushed / Flatlined. Tested (scratch `lg/LgTest`: recipes, slam 4 HP, cooldown,
  blink, fire res, earthshatter, burn through fire res, raid waves, Colossus griefs (chest kept) + restore, rewards, Chrome
  Runner + spine, non-admin plunger).
- **Audit (Items 1.3.39)**: the new one-of-a-kind items were plain vanilla materials to recipes: a legendary sword could be the
  netherite sword in another legendary recipe, Stormbreaker went into the mace repair recipe, the Chrono Spine (amethyst
  shard) into a spyglass, the Overclocked Chip (echo shard) into a recovery compass. `Legendary.guarded` (legendary /
  chrono_spine / overclocked_chip / golden_plunger PDC) clears the result in PrepareItemCraftEvent, cancels CraftItemEvent
  and the Crafter. The Colossus's broken blocks are saved to `toilet_grief.yml` (SafeYaml, every minute + shutdown;
  "world;x;y;z;blockdata"), so `/toiletraid restore` works after a restart or crash. A Colossus with nobody within 80 for
  2 minutes (and no raid) flushes itself away. No resource pack change (vanilla models). Tested (scratch `lg/LgTest`).
- **Glide guard (Items 1.3.40, `Items/GlideGuard.java`, `glide-guard.enabled`)**: the "fly like creative in survival" glitch
  (a player's report): glide with an elytra, swap a chestplate on mid-air, log out; the player file is saved still gliding and they
  come back gliding with no elytra = free flight. Not our code (nothing of ours keeps a PLAYER gliding; Raids only holds its
  Flying Zombies' glides). Every 2 ticks, 1 / 10 / 40 ticks after join and at quit (LOWEST, before the save) a survival /
  adventure player gliding without a working glider (`canGlide`: elytra or GLIDER component in an armour slot, not at 1
  durability) gets `setGliding(false)`; logged "[GlideGuard]" once a minute per player. FlightGuard still covers allowFlight.
  Tested (scratch `gg/GgTest`).
- **Spawn Pads + no Riptide in combat (Items 1.3.41, Index 1.9.22, Events 2.1.4)**: THE BLUE OBSIDIAN BED IS GONE (`BlueBed.java`
  deleted, its recipe removed on enable). `Items/SpawnPad.java` (`spawn-pad.enabled`): a round respawn pad in any of the 16
  colours. Real block = that colour's CARPET (Bedrock sees it + a ring of coloured dust); Java sees a metal-rimmed disc with
  glowing rings (~48 non-persistent BlockDisplays, tag `faultline_spawn_pad` + `faultline_no_bedrock_fx`, spawned with the
  chunk). Chunk PDC `faultlineitems:spawn_pads` = pairs (packed local position, DyeColor ordinal). Item = the carpet + glint +
  PDC `faultlineitems:spawn_pad` (STRING colour). Recipe DTD/CRC/NKN (diamond blocks, totem, crying obsidian, respawn anchor,
  netherite ingots, recovery compass) = white. Standing on it (within 1.05 of the middle) and right-clicking anything, clicking
  the pad within 1.6, or starting to sneak on it = your spawn (player PDC `faultlineitems:spawn_pad` "world;x;y;z"; the vanilla
  respawn point is cleared); PlayerRespawnEvent (DEATH) puts you on it in any dimension, blocked = normal spawn, gone = forgotten
  + "Your Spawn Pad was destroyed". A bed / anchor set later takes over. Anyone can break it (drops itself; creative no drop),
  its support breaking drops it, explosions destroy + drop it, pistons can't move it, water can't wash it. A dye on a placed
  pad recolours it. `/givespawnpad [colour] [amount] [player]` (alias givebluebed, `items.givespawnpad`). OLD BEDS: items
  -> white pads (join, any inventory opened, every 10 s); placed ones -> a white pad at the head on chunk load; a
  `blue_bed_spawn` moves to the pad key on join. The Nether / End nights can't be slept through any more (Events text
  updated). `Items/RiptideLock.java` (`riptide-lock.enabled`): a Riptide trident can't be charged (PlayerInteractEvent
  useItemInHand DENY) and its launch is cancelled (PlayerRiptideEvent) while in combat = DonutCombat's private `combatLog`
  map (reflection), the built-in CombatTag, or a Truce opponent in the window; creative/spectator never. Tested (scratch
  `sp/SpTest`, `sp/DcTest` with the real DonutCombat jar).
- **Silent whirlpools + the Whirlpool Radar (Deep 1.19.0, Index 1.9.23)**: NO ANNOUNCEMENT any more (no broadcast, titles,
  "closes in 1 minute" line or pointer action bar). `Journey` keeps a LIST of pools (`pools`, `Pool.depths`): REGULAR whirlpools
  open every `whirlpool.regular.min/max-minutes` 15-45 (up to `regular.max-open` 3, `regular.radius` 8 / `depth` 12 /
  `open-minutes` 10): inside one you're spun and take `regular.damage` 2 a second, and its eye SPITS you out (`spit`: up and
  away, `regular.spit-damage` 4; 2.5 s before it grabs you again). THE DEPTHS (one at a time) opens every
  `whirlpool.depths.min/max-minutes` 10-20 and is the only way down to the Dark Ocean (`send`). Timers in whirlpool.yml
  `next-depths` / `next-regular` (the old `next-at` is dropped). Two pools stay 48+ blocks apart. `/whirlpool` for players = a
  hint (no coordinates, no timer); admins get the list + timers; `here|random|at|next` take `[depths|regular]` (default the
  Depths), `stop` closes all. The Mirror on the surface only gives a vague direction to the Depths. `Vortex(..., depths)`: the
  fake beacon's glass is PURPLE for the Depths and WHITE for a regular one; purple eye glow / beam dust / spiral arms for
  the Depths; 1.19.0 detail (`moveDetail`): 18 white-concrete-powder foam slabs turning round the rim and 24 stained-glass
  water bands spiralling down the walls (displays, teleported every 2 ticks); the Depths also gets a purple rift ring over
  it, END_ROD sparks climbing the beam and PORTAL light at the eye; regular ones throw spray spouts round the rim.
  `Deep/Radar.java`: the WHIRLPOOL RADAR (COMPASS + glint, PDC `faultlinedeep:whirlpool_radar`; recipe CAC/RKR/CAC = copper
  ingots, amethyst shards, redstone, a compass; `/deep give radar`): held in either hand = nearest open whirlpool in your world
  within `whirlpool.radar.range` 2000 (arrow, distance, signal count) + a ping that speeds up; within `identify-distance` 120
  it says THE DEPTHS or "a whirlpool". Index entry (weapons, icon umbral_sonar). The Index's Discord forward regex for
  "whirlpool has opened" never matches now (harmless). Tested (scratch `wp/Whirl2`).
- **Audit (Items 1.3.42, Deep 1.19.1)**: SPAWN PAD DUPE: 1.3.41 turned ANY carpet item of the pad's colour that spawned in a
  pad's block (a dropper, a hopper spill) into a Spawn Pad item (a free pad from one carpet, and the real pad lost its mark).
  The ItemSpawnEvent swap is gone; a pad whose carpet vanished without our break handler (`popped`, from the 10-tick upkeep)
  turns ITS OWN freshly popped carpet (same colour, under 60 ticks old, within 1.5) into the pad, else drops nothing (a
  /setblock). Pads are max stack 1 now (valuable: DupeGuard serials them; old beds in a stack become separate pads). Deep:
  a whirlpool with nobody within 320 blocks skips its particles, sounds and moving displays (`Vortex.watched`, checked
  every second; tickets keep up to 4 loaded); a regular whirlpool only hurts at the water (feet at most surf + 1.6, not
  someone flying over it). Tested (scratch `sp/SpTest`, `wp/Whirl2`).
- **THE SHIPS OVERHAUL (Ships 1.7.0, Items 1.3.43, Index 1.9.24, FaultlineSMP.zip)**: LAG: a ship is one display per block
  (Galleon 754, Pirate Ship 882) and every turn sent a rotation packet for each one to everyone tracking it. LOD now
  (`Ship.lodTick`, every 10 ticks): every block display (and cannon) is `setVisibleByDefault(false)` and shown only to Java
  players within `lod.near` 48 (+10 to let go) or aboard (seated / walking the deck) = `Ship.near`; everyone else gets ONE
  ItemDisplay (`Ship.far`, rides the root, same yaw/pitch) with item model `faultline:ship_far/<type>[_wreck]` (PAPER,
  custom_model_data string 0 = the hull's majority wood, colour 0 = the majority sail wool: `refreshFar`, `farKey`; skeleton
  ships dark_oak/black, the Ghost Ship pale_oak). Bedrock players get neither (they have the stand-in). With nobody near,
  `sendRotation` turns only the far model and marks `rotStale`; the blocks catch up when someone comes near. The models come
  from `python3 tools/ship_far_models.py <unpacked-pack> [--preview tools/previews]` (from tools/ships/layouts.json: one element
  per visible cell, hidden faces culled, texture VARIABLES; per type a base + a wreck base + 12 tiny wood children
  (`_oak`... `_warped`); the item definition selects the wood and tints the sails (tintindex 0); units: `f = 23.5 / half the
  largest span`, the plugin scales by 16 / f and puts the centre at Q0 * centre: `Ship.farTransform`, `lod.flip-far-model`
  true = Q0 * FLIP since item displays draw turned half way round). LOD switches on ONLY once the main pack on GitHub has the
  models: FaultlineItems' new public `packHas(path)` (PackHash now keeps each downloaded pack's entry names), asked by reflection
  every minute (`FaultlineShips.lodOn`, `lod.wait-for-pack` true); a spawned ship whose lod differs is respawned once nobody is
  aboard. FEATURES (`Ships/ShipFeatures.java`, `features:`): ABILITIES (F = PlayerSwapHandItemsEvent at the helm, or `/ship
  ability`; `Ship.abilityReady` cooldowns `features.abilities.<type>.cooldown-seconds`): Dinghy ROW HARD (x1.7 speed 6 s / 30 s),
  Sloop TAILWIND (x1.4 speed, x1.6 turning 10 s / 45 s), Brigantine SMOKE SCREEN (12 s: damage x0.5, non-crew within radius + 10
  blinded / 60 s), Galleon BROADSIDE (every gun on the side you look fires, reload ignored, a ball each / 40 s), Pirate Ship
  GRAPPLE (nearest non-wrecked ship within 24 + its radius held to 0.02 speed 15 s, chain particles, non-crew within 20 get
  Weakness + Slowness / 90 s). PASSIVES: Galleon -15% damage (`galleon-armor`), Pirate Ship guns reload 15% faster
  (`pirate-reload`), Sloop turns x1.15, the Dinghy is rowed (no wind). WIND per world (veers 1.5 deg/s), `wind.effect` 0.15 =
  +-15% speed by cos(heading - wind), x1.6 in a FaultlineEvents WINDY event, x1.3 in thunder; on the captain's bar.
  CRUISE CONTROL: double-tap W (within 8 ticks) or `/ship cruise`; S / Jump / leaving the helm ends it. UPGRADES `net` (Fishing
  Net: 8 string round a fishing rod; ships with a hold; a catch into the hold every `net.seconds` 30 while sailing faster than
  0.05, `treasure-chance` 5%) and `nest` (Lookout's Spyglass: gold / copper / spyglass; nearest ship within 160 on the bar,
  red = skeleton). `/ship locate` (`where`): your ships + a 30 s pointer to the nearest. `Ship.distance` (blocks sailed, saved
  as `ships.<id>.distance`, in /ship info). Index: Fishing Net + Lookout's Spyglass entries, guide line. Tested (scratch
  `sh/ShipTest`: 754 displays, near/far visibility both ways, rotation skipped when nobody near and caught up, every ability,
  F key, cruise, wind, broadside 4 guns, galleon armour, smoke, net catch, grapple, locate; MockBukkit needed
  EntityMock#setVisibleByDefault / DisplayMock#setBillboard stubbed and BlockMock#isPassable = true: `sh/patched`).
- **THE QUEEN SPIDER OVERHAUL + SPIDER NESTS (Items 1.3.44, Raids 1.4.0, Index 1.9.25, FaultlineSMP.zip)**: the Queen moved
  out of FaultlineItems.java into `Items/QueenSpiderManager.java` (same name/API: isQueen, isBrood, makeQueen, removeAll, tick =
  EVERY tick now). Her body is the hitbox Spider made INVISIBLE (scale `scale` 3 / nest 4.2) drawn by `Items/QueenRig.java`:
  32 ItemDisplays (models `faultline:queen/<thorax|head|eyes|abdomen|fang|palp|femur|tibia|tarsus>` from
  `python3 tools/queen_spider_models.py <unpacked-pack> --preview tools/previews` (an ORIGINAL blocky purple-black design:
  the owner asked for a 1:1 copy of someone's model, which we don't do), each modelled round its joint at model (8,8,8)),
  posed every tick with `setTransformationMatrix` (part frame x16, then rotY(PI): item displays draw turned round); k =
  0.026 x scale blocks per pixel; joints/rest angles in QueenRig match the python preview (HIPS, ELEV/KNEE/FOOT, sleep S_*).
  Animations (eased): idle breath, an alternating-tetrapod walk driven by how far she moved, sleep (curled, dim eyes),
  wake, bite, rear, slam, spit, brood, crouch, death (rolls over, curls, 3 s, then removed). Every 2 ticks with a player
  within 96, else every 10. Bedrock: a stand-in Spider only they see (`faultline_queen_standin`), its hits go to her.
  RARER: `spawn-chance` 0.0025 (old 0.01 reads as it). HARDER: 900 hp (old 500 reads 900), armor 6; 3 phases (60/30%, each a
  2 s invulnerable shriek + brood); moves picked from a pool by range / line of sight / phase: bite, pounce, sweep, spit (x3
  from p2), web shot (`faultline_queen_web` snowball: a 3x3x2 web cage + Slowness III), brood, p2 silk pull / stomp (web
  ring) / egg sacs, p3 (or p2 for a nest queen) ceiling drop (red circle, she lands on it), p3 venom rain. Music: the Demon
  Eye's `faultline:demon_eye.music` (316.4 s, RECORDS) for everyone within 48, stopped past 80 / on death. Drops: the Spider
  Staff ALWAYS (old 0.10 reads 1.0), `ankh-chance` 2% = `giveaccessory ankhpiece` (the Index's "Ankh"). SPIDER NESTS
  (`Items/SpiderNest.java`, `spider-nest:`, `spider_nests.yml`): /adminmenu slot 17 (cobweb) or `/queenspider nest
  [here|list|tp|respawn|remove]` carves a Terraria-style web cave network under the admin (`plan()`: a throne cavern + 10-14
  chambers by random walk + tunnels + loops + a sloped tunnel up to where they stood; walls only replace natural stone,
  fluids next to it are walled off; chunks loaded async, then carve / walls / decorate a slice a tick, `blocks-per-tick`
  20000). Decor: cobwebs (corners, ceilings, hanging columns), silk threads (persistent BlockDisplays `faultline_nest_silk`),
  ochre froglight egg clutches, soul lanterns on chains, bones, sniffer eggs, white carpet silk, cave spider spawners, 6
  chests (3 body rolls each). LOOT: the nest's own cobwebs (chunk PDC `faultlineitems:nest_webs`) 18% a roll; bodies
  (skeleton skulls, PDC `nest_bodies`) a big roll; decorated pots hold a roll (snapshot inventory + update). `roll(r, tier)`:
  iron, copper, gold, diamonds, emeralds, Cloud Potions, Darkness Potions, accessories (ACCESSORIES list), golden apples.
  The QUEEN OF THE NEST sleeps on her throne (AI off; only a player's hit wakes her: title, roar, music, +30% hp per extra
  fighter); 3600 hp, armor 12, x1.5 damage, faster moves; every fighter gets `nest.rewards` + staff + 2% Ankh + 20% silk +
  Index stat `nest_queens`; she respawns asleep `respawn-minutes` 120 later; her chunk unloading takes her away. Players
  inside: a title, ambience, extra spiders (`spider-cap` 6). RAIDS 1.4.0: a trial spawner's spawn has `trial-chambers.chance`
  0.2 to bring a Zombie / Skeleton Raid unit (mages most often; `TRIAL_KINDS`, `kinds`, max 4 nearby, tag
  `faultline_trial_raider`). Previews: `tools/previews/nest_map.png`, `nest_cutaway.png`, `nest_slice.png`,
  `queen_spider_rig.png` (`tools/nest_preview.py <dump> <out>`). Tested (scratch `nest/NestTest`: build, 26k cave blocks,
  2270 webs, pots/bodies/chests/spawners, silk, sleeping queen + 32 parts, loot webs ~20%, body + pot loot, potions and
  accessories in rolls, wake, 7 moves, phase 3, death roll, staff + rewards, respawn timer; `tr/TrTest` trial raiders).
- **Audit (Items 1.3.45)**: SPIDER NEST CARVING turned EVERY block in the cave's shape into air (players' bases, chests,
  bedrock at the bottom of the world, trial chambers / mineshafts / ancient cities): `SpiderNest.carvable(m)` now only lets
  natural stone, ores, dirt/gravel/sand, fluids, amethyst, dripstone, sculk (not shriekers), ice and soft plants go; anything
  else stays standing inside the cave. The walling pass filled the open air round the way in at the surface (it walls off
  neighbouring caves): now only below `Plan.surface` - 4; and nothing is decorated at or above the surface - 1 (webs hung in
  the open air at the tunnel mouth). QueenRig poses every 2 ticks close up (was every tick: 32 metadata packets a tick).
  PackHash's temp file is deleted when a download fails. Tested (`nest/NestTest`: a chest + planks in the throne cavern and
  a bedrock floor survive, the way in stays open).
- **The nest overhaul + real queen legs (Items 1.3.46)**: the "red floating cubes" in the nest were SNIFFER EGGS (1.3.44 put them
  on nest floors; they also hatch into sniffers): gone, and 1.3.44 nests have theirs turned into egg clutches once per chunk on
  load (`cleanOld`, chunk PDC `faultlineitems:nest_v2`). MANY QUEENS: the nest's own extra spiders spawn as NATURAL, so each had
  the wild 0.25% roll: wild queens never spawn within a nest's radius + 48 (`SpiderNest.near`); the nest tick keeps ONE queen per
  nest (adopts a lost one, removes extras); a second nest within radius + 90 of another is refused (`here force` overrides).
  THE WAY IN: 1.3.44's straight tunnel was far too steep: now a SPIRAL RAMP (`Plan.entrance`, radius 7 round a rock pillar,
  1.9 down per 0.75 rad, r 2.5) from the surface under the admin to the nearest chamber's level, then a level tunnel in, built
  even when the admin was underground (within 150 of the surface); `walkway()` lays its floor 3 wide (a white-wool SILK BRIDGE
  where it crosses a chamber or a lower turn) and clears 3 blocks of head room; few webs, soul lanterns. The MOUTH on the surface:
  9 curved bone fangs (skull tips) round the hole, webs / silk carpet / bones spilling out. LOOK: floors of coarse dirt / gravel /
  tuff, ceilings with white-wool silk sheets, calcite veins, glow lichen, dripstone, brown mushrooms / dead bushes, egg clutches
  (1-3 ochre / pearlescent froglights under a web), hanging COCOONS (2 wool on a strand; the lower wool is a lootable body, "You
  cut the cocoon open..."), a ribcage of 7 bone arcs over the throne with egg clutches between, 4 silk threads per chamber (tag
  `faultline_nest_silk` + `_<id>`). DELETE: every block the build changes goes through `put()` into an undo map, saved as
  `plugins/FaultlineItems/spider_nests/<id>.undo.gz` ("x y z blockdata"); `/queenspider nest delete [id]` (aliases remove,
  destroy; no id = the nest you're in / nearest within 300) removes the queen, silk and loot marks and puts every block back (test:
  0 blocks differ); a 1.3.44 nest (no record) has its cave air + nest blocks below the surface filled with stone/deepslate
  (chests stay). `forget` = the old remove. `/queenspider killall`, `tp [id] entrance`, tab completion. Nest box + mouth saved in
  spider_nests.yml. THE RIG (`QueenRig`): every foot is PLANTED in the world and the leg reaches it by two-bone IK (femur 18 +
  tibia 20, the tarsus 15 held at `FOOT_ABS` 1.3 rad); a foot more than 9 px x k from its rest spot (`home`, snapped to the
  ground under it) STEPS in an arc to where it'll be (leading her motion), a whole tetrapod group at a time; the body sits on its
  feet (height, pitch, roll from where they stand), the head tracks her target, the abdomen lags turns, fangs chew, palps feel,
  idle front legs tap, `hurt()` = a flinch; sleep / rear / death blend over the IK. Test: feet within 0.08 blocks of flat ground,
  all 8 step along a walk (scratch `nest/NestTest2`).
- **The nest v3, the brood, spider form, the walking Wanderer (Items 1.3.47, Index 1.9.26, FaultlineSMP.zip + FaultlineDeepMusic.zip)**:
  THE NEST is carved between y `spider-nest.min-y` -50 and `max-y` -1 (whatever the admin stands on; the spiral ramp comes
  down from the surface), 18-24 chambers out to 110 blocks (`plan(..., lo, hi)`, `clampY`), each `Room.kind`: `throne`, 6 `den`,
  2 `larder`, 2 `sleep`, 2 `hatchery`, 3 `pillars` (the biggest rooms), the rest `plain`. It is DARK: eggs are froglight
  BlockDisplays (brightness 10, they light nothing), soul lanterns are rare (the ramp keeps a few), hidden Darkness inside
  (`spider-nest.darkness`). Decoration (`decorate` reads `roomAt`): dripstone hanging and standing (`dripstone(..., len)`,
  block-state strings: MockBukkit can't make them, real Paper can), cocoons (larders: a mob head under each), hanging webs, bones,
  bodies, pots; LOOT WEBS sometimes hold an item you can SEE (an ItemDisplay `faultline_nest_webitem`, `web-item-chance` 0.035):
  breaking the web drops it (a web gone another way drops it too, `webItems`). Her throne is a BONE NEST: a bowl 19 across lined
  with wool, a rim of bone with skulls and webs, a web canopy (a hemisphere of cobwebs r 13), 7 bone ribs, 8 bone pillars round it.
  Pillar halls: bone pillars floor to ceiling (some snapped, skull on the stump). Larders: hanging cocoons with heads, bone piles
  with scraps (ItemDisplays). Sleeping dens: silk beds (wool ring, carpet) under web hammocks (`Nest.sleeps`). Hatcheries: egg
  clutches + wool egg sacs. Plain / sleep rooms: spawners of spiders, cave spiders, zombies or skeletons. Every display is tagged
  `faultline_nest_silk` (+ `_<id>`), so delete takes them all. `NestBrood.java`: THE BROOD (`Kind`: SERVANT = the Queen's model
  small, VENOM / EMBER / SWIFT = `tools/nest_spider_models.py` breeds `faultline:nestspider/<breed>/<part>`, same parts and joints
  as the Queen) are invisible Spiders on a `QueenRig` (now `QueenRig(plugin, body, scale, prefix, glow)`), tags
  `faultline_nest_brood` + `faultline_nest_<kind>`, a Bedrock-only stand-in spider (hits pass on). Servant: poison + slow, 32 hp;
  venom: Poison II, a poison cloud on death; ember: sets you alight, fireproof, a flame burst on death; swift: fast, pounces
  3-9 blocks. BROOD DENS (`Nest.dens`, `denReady`): a bone/polished-deepslate dais with a great egg sac (displays,
  `faultline_nest_densac`); a survival player within `den-trigger-radius` 7 wakes it: 3 waves (+1 per 2 extra players) of
  4+wave+2/extra mobs (spiders, cave spiders, zombies, skeletons, brood; tag `faultline_nest_den_mob`); nobody within 30 for 30 s =
  reset; all waves dead = every fighter gets 2+ loot rolls (tier 2), maybe diamonds / a golden apple, XP, Index stat `brood_dens`
  (achievement Den Delver, 5), then `den-cooldown-minutes` 30. SLEEPING BROOD on the beds (one per bed, `bed-respawn-minutes`
  10, spawned when a player is 10-26 away): AI off + the rig's sleep pose, they wake (with their bedmates) when you come within
  4 blocks (sneaking doesn't) or hit one. Players inside: every 2 s `spawn-chance` 0.18 a spider / cave spider / zombie / skeleton
  / brood out of the dark (`mob-cap` 9, `brood-cap` 6); QUAKES every 3-6 min (rumble, Nausea for the shake, dust, `quake-drips` 5
  dripstone FallingBlocks over each player, `faultline_nest_drip`, hurt like real ones and shatter on landing); MUSIC
  `faultline:nest.music` (Terraria's "Dungeon", 101 s, `sounds/nest/music.ogg` in FaultlineDeepMusic.zip, the owner sent it),
  silent while the Queen is awake within 64. `/queenspider brood <servant|venom|ember|swift> [n] [asleep]`, `/queenspider quake`.
  THE QUEEN now always drops Queen's Silk (every nest fighter; `Balance.num` old 0.05 / 0.20 read as 1.0) and 2.5% the
  BROODMOTHER'S EYE (`brood-eye-chance`, `nest.brood-eye-chance`). `SpiderForm.java`: QUEEN'S SILK carried (or spider form) =
  cobwebs part for you (the web is set to air when your hitbox touches it and woven back 2 s after you've left it: no
  rubber-banding, marks/items kept), +1-2 string per web you break; its shot webs 5 blocks. The BROODMOTHER'S EYE (accessory,
  `/giveaccessory broodeye`, item model `faultline:brood_eye`): Shift + F (the Moon Stone's bat form wins if both are worn) =
  SPIDER FORM until something hits you (any entity hit / projectile / explosion after 0.5 s; or Shift + F): SCALE x0.55
  (`spider-form.scale`, modifier `faultlineitems:spider_form_scale`, removed on join after a crash), invisible, gear hidden, a
  Queen-model rig (`rig-scale` 1.5, hidden from you) + a Bedrock stand-in, climb walls (walk into one; sneak = cling), Night
  Vision, poison bites, no fall damage; `cooldown-seconds` 20. THE SKELETON WANDERER WALKS (`CaveTrader.wander`): idle ->
  walk 3-9 blocks (a straight line he can step along, `floor()`: 1 up/down, 2 high, never the sky; within `wander-radius` 14 of
  where he set up, `walk-speed` 0.06) -> inspect the ground (crouch, dust) / hold his lantern up and look round / idle; legs and
  arms swing, footsteps; anyone within `stop-distance` 6 = he stops and faces them (trade); his trader and click box go with him.
  Index: Queen's Servant, Venom / Ember / Swift Spider, Broodmother's Eye, Queen's Silk + Queen + Wanderer text. Tested: scratch
  `nest/NestTest3` (layout, dark, dens, waves, loot, web items, brood bites, sleep/wake, quake, spider form, silk, Wanderer, delete
  restores 0 differences). Previews `tools/previews/nest_spiders.png`, `nest_map.png`, `nest_cutaway.png`, `nest_slice.png`.
- **Audit (Items 1.3.48)**: the nest music and the Queen's music were played AT A SPOT (`playSound(Location, ...)`), so they faded
  out as you walked away / the fight moved: now `playSound(player, ...)` (follows the player; MockBukkit doesn't implement it,
  the test harness stubs PlayerMock#playSound). Brood den skeletons had their bows taken (`getEquipment().clear()`): equipment
  kept, drop chances 0. Sleeping-den beds spawned a new sleeper every 10 min even while the last one lived (they piled up): one
  per bed (`bedSleeper`), and a server-wide brood cap `spider-nest.brood-max` 30. A den mob that wandered 40+ blocks off is
  removed (it held the den's wave forever). One brood's error no longer stops every brood that tick (`tickOne`). The item seen
  in a web drops at MONITOR (a claim plugin cancelling the break used to leave the web AND drop its item). Webs meant to vanish
  (the silk shot's, the Queen's traps: `SpiderForm.TEMP`) are never woven back after a silk carrier parts them (they became
  permanent); every parted web goes back on shutdown. RIG LOD (`QueenRig`, 32 displays per spider): poses every 2 ticks under
  24 blocks, 4 under 48, 8 under 96, else 20 (a player's spider form always 2); the IK feet only twice a second with nobody within
  64. The Skeleton Wanderer never walks where there's sky light.
- **Nest fixes (Items 1.3.49)**: the FLOATING RED CUBES were vanilla's spider EYES: an invisible spider still draws its glowing
  eye layer (and its fire when burning: a giant flame over the Queen in a fight). `HitBox.java`: the Queen's and the brood's
  hitbox spiders are HIDDEN from every player (`hideEntity`, re-checked every second and on join / world change); an Interaction
  box the same size follows each one, and a Java player hitting it makes a real attack on the body (`PrePlayerAttackEntityEvent`
  cancelled -> `Player#attack(body)`); projectiles hit the body server-side as before; Bedrock keeps its stand-in. TOO MANY
  SPIDERS: vanilla's NATURAL hostile spawns are cancelled inside a nest (`NestBrood.onVanillaSpawn`; ours go through
  `spawning`), ambient `spawn-chance` 0.18 -> 0.06, `mob-cap` 9 -> 5, `brood-cap` 6 -> 3 (`Balance.num`: old values read as new),
  at most `sleepers-max` 4 asleep per nest, spawners only in every 4th plain room. THE BLACK FLASH: the Darkness was re-applied every
  few seconds (each time restarting its fade-in): now put on once (endless, ambient) and taken off when you leave. THE WAY IN is
  underground only: no spiral / surface hole; 3 GATEWAY tunnels (`Plan.gates`) from outer chambers 45+ from the throne, winding
  80-110 blocks out (`mouthX/Y/Z` = one end, `/queenspider nest tp [id] entrance`), a bone gate at each far end (`gate()`).
  STRUCTURES: `create` -> `tryAt` checks `World#getStructures` over every chunk of the plan's box (loaded async first) for
  `spider-nest.avoid-structures` (default trial_chambers, ancient_city, stronghold) and moves the nest out in rings (`TRIES`, up to
  360 blocks) until clear. Right-click a web to take the item caught in it (`onWebPick`, the web stays); a caught item whose web was
  later built over is removed at the end of the build. Her bone bowl's rim slopes down outside too (it was a 5-block wall). Rig parts
  never go pitch black (min brightness 5). Tested: `nest/NestTest3` (walk in from a gateway's far end, 205 blocks out).
- **Nest spawners + light (Items 1.3.50)**: the spiders piling up in a nest came from its MOB SPAWNERS (vanilla lets each keep 6
  alive; 1.3.49 only capped the random spawns). `NestBrood.onVanillaSpawn` now cancels a SPAWNER spawn inside a nest while
  `spider-nest.spawner-cap` 2 monsters are within 16 of it. `/queenspider killall` also removes every monster inside a nest
  (`clearNests`). BLACK SCREEN: the nest had no real light (egg displays light nothing), and Darkness in light level 0 is pure
  black whatever the brightness slider (only spider eyes, which glow, showed). Egg clutches now put an invisible LIGHT 7 block
  (`light(n)`), den sacs LIGHT 9, soul lanterns 0.4% of ceiling cells (was 0.12%), glow lichen more often; old nests get LIGHT 7
  at every froglight egg display once per chunk (`lightUp`, chunk PDC `faultlineitems:nest_v3`).
- **Leftover queen bodies (Items 1.3.51)**: "queens with no model" in a deleted nest were orphan bodies: invisible spiders the
  plugin had lost track of (a /faultline reload or an error; non-persistent only means not saved to disk, they stay in a running
  world), showing only their eyes. `QueenSpiderManager.sweepOrphans` removes any entity carrying `OWNED_TAGS` (queen, queen
  stand-in, nest brood, brood stand-in, `faultline_hitbox`, `faultline_queen_part`) that no live queen / brood / spider form
  owns (`liveIds` in NestBrood and SpiderForm): every 10 s, on EntitiesLoadEvent, and in `/queenspider killall`.
- **Nest audit (Items 1.3.52)**: (1) chests and spawners hung in the air among the bones: the gateway walkway is dug AFTER the
  chambers are furnished and its head-room pass carved the floor out from under them; every chest / spawner placed is listed
  (`placedNeedsFloor`) and gets cobbled deepslate under it after the walkway and gates. (2) The sleeping Queen only respawned
  when NOBODY was within 24 of the throne, so walking up to it after her chunk unloaded = no queen: she now always respawns
  once the throne chunk is loaded. (3) A build that throws half way is rolled back from its undo map (it used to stay, with no
  nest record to delete it). (4) BLACK SCREEN: a hidden endless Night Vision under the nest's Darkness
  (`spider-nest.see-in-the-dark`), so it pulses dark but you can see; both are taken off on leaving, join and quit (only the
  endless ambient particle-less ones). Tested (scratch `nest/SpecTest`: build, 0 floating chests/spawners, queen back with a
  survival player + spectator at the throne, 2 min, disable + enable = still exactly one queen body, spectator sees no body).
- **THE 1024 HEALTH CAP (Items 1.3.53, Deep 1.19.2, Raids 1.4.1)**: THE cause of the model-less "many queens" in the nest. The
  server caps mob max health at 1024 (spigot.yml `settings.attribute.maxHealth.max`): `setBaseValue(3600)` is clamped and then
  `setHealth(3600)` THROWS ("Health value must be between 0 and 1024"). The nest Queen's setup threw after her body spawned but
  before her rig / hitbox / tracking existed, and the nest retried EVERY TICK = a pile of untracked, unhidden spiders with only
  eyes. MockBukkit has no cap, so no test caught it (Bosses had hit it before with a worm and clamps). `BigHealth.set(e, hp)`
  (Items, a copy in Deep): sets the base, takes the real `getValue()`, `setHealth(min)`, and when it's less than asked stores
  `<plugin>:hp_scale` = hp / real in the entity PDC; EntityDamageEvent / EntityRegainHealthEvent (HIGHEST) divide by it, so the mob
  is exactly as tough as asked. Used by the Queen (3600 + per fighter), Chrome Runner (7000), the Porcelain Colossus (12000), Krampus,
  the Lantern Wraith, toilets, every Dark Ocean creature (the Rimeback 1200, mutated x2). A setup that throws now removes the half-made
  queen (`cleanupHalf`) and the nest waits a minute before trying again. Raids' `Piglins.hp` clamps. RULE: never
  `setHealth(x)` with x from config; use `BigHealth.set` or clamp to `getAttribute(MAX_HEALTH).getValue()`.
- **Spider deaths (Items 1.3.54)**: every QueenRig spider (the Queen, servants, venom / ember / swift brood) dies in stages
  (`QueenRig.drawDeath` + `deathFx`, u = deathT / deathLen; the Queen 120 ticks, the brood 76): THROES until 0.14 (rears, legs
  flail, fangs wide, head thrashes, ichor dust, rising screeches), COLLAPSE until 0.30 (legs give out one after another, slams onto
  its belly splayed, block-crack dust + a bounce), ROLL onto its back until 0.55 (a rock), the DEATH CURL until 0.80 (legs curl over
  the belly, fading kicks, eyes go dark, abdomen deflates), then it shrinks away (the whole chain scaled about its feet) into its
  breed's particles (venom slime + green, ember flame + lava, swift sparks + blue, queen/servant ash + purple) and a last puff. It
  starts from the last living leg angles (`Leg.lY/lE/lK/lF`). Bedrock stand-ins die the vanilla way at once
  (`QueenSpiderManager.killStandin`). Bedrock "couldn't see the Queen" before 1.3.53: her setup threw on the health cap before
  her stand-in was made. Preview `tools/previews/spider_death.png` (scratch `nest/DeathTest` + `rigcheck2.py`).
- **Bedrock stand-ins visible by default (Items 1.3.55)**: the Queen's and the brood's Bedrock stand-in spiders were
  `setVisibleByDefault(false)` + `showEntity` for each player `Edition.bedrock` recognised; any miss = a Bedrock player saw no
  Queen at all. `HitBox.bedrockOnly(e)`: visible by default, HIDDEN from Java players, re-checked every second (`standinUpkeep`)
  and on join / world change (a miss now shows a Java player a plain spider instead). Tested (scratch `nest/d5/BedTest`: Java
  can't see it, a Bedrock player there at spawn and one who arrives later can).
- **Queen: stuck + arrows (Items 1.3.56)**: (1) her walking BODY was the model's size (scale 4.2 = ~6 wide, 4 tall) and stood
  stuck between the bone pillars / in the tunnels: the body's SCALE is now `queen-spider-boss.body-scale` / `nest.body-scale` 2.0
  (the model, her reach and the Bedrock stand-in keep `scale`). `unstick()` (every second, awake with a target out of reach, moved
  < 1.2 in 1 s): a fresh path, then leaps toward them (Safe.vel + "rear"), after 5 tries a skitter (teleport up to 4 blocks toward
  them onto a spot her body `fits`). (2) ARROWS went through her: CraftBukkit's canHitEntity refuses a player's projectile against
  an entity HIDDEN from that player, and `HitBox` hides the body. `HitBox.arrows()` (every tick) follows players' arrows / tridents
  (ProjectileLaunchEvent) and ray-traces this tick's flight against each hidden body's Interaction-size box: vanilla arrow damage
  (speed x damage, crit bonus) as ARROW / TRIDENT damage caused by the shooter, Flame = fire, Piercing keeps going, the arrow is
  removed (a trident bounces back). Applies to every HitBox body (the Queen, the brood). Tested (scratch `nest/d5/StuckTest`).
- **The Abyssal Queen, 10 new moves, nerf (Items 1.3.57, Deep 1.19.3, Index 1.9.27)**: a Spider Nest built in
  `spider-nest.abyss-world` (faultline_deep; /adminmenu or `/queenspider nest here` while in the abyss) is ABYSSAL (`Nest.abyssal`,
  saved): the walling pass already turns water beside the carve into tuff, so it's a DRY pocket; where a gateway's end meets the sea
  the plug becomes a dark oak door (`seaDoor`; water never flows into a door). Its queen is THE ABYSSAL QUEEN (`Queen.abyssal`, tag
  `faultline_abyssal_queen`, `queen-spider-boss.abyssal.*`: scale 4.8, 3000 hp, damage x1.1, cyan name / blue bar / soul aura, +2
  Dark Loot Bags per fighter, Index stat `abyssal_queens`, entry `abyssal_queen`). Deep: `Market.dry` also asks `NestLink` ->
  Items' public `NestApi.inAbyssNest` (reflection, re-found after a reload) so the Abyss darkness / Pressure Surge / eaten drops skip
  the nest; dying in one = normal respawn. NEW MOVES for every nest queen (`pickMove`/`runMove`): frenzy (3 lunging bites),
  silkstorm (pull-in whirl, then a web burst), broodcall (2-3 NestBrood out of the dark, `brood-call-max`), nova (green ring ->
  poison cloud), cocoon (silk line, webs at feet + head, Slowness IV), skitter (zig-zag dashes leaving webs, then a bite), quake
  (phase 2+: slam, red circles, falling dripstone tagged `NestBrood.DRIP_TAG`), eggs (3 lobbed Snowballs tagged
  `QueenSpiderManager.EGG_TAG` = 2 cave spiders where they land); ABYSSAL ONLY: gaze (anyone LOOKING at her (look . to-her >= 0.55,
  in sight) at the flash: damage + Darkness + Blindness + Slowness) and undertow (phase 2+: drags everyone within 16 in for 2 s,
  then bursts). NERF: every `*-damage` read through `ncfg` x `queen-spider-boss.damage-nerf` 0.8 while it is still a default (the
  code default or the jar config's old number, `OLD_NEST_DAMAGE`); nest health 3600 -> 2600 and per-fighter 0.3 -> 0.2
  (`Balance.num`). Tested (scratch `nest/d6/MoveTest`: abyssal nest + queen + NestApi, all 10 moves run and end, no errors).
- **FAULTLINE 2.0 (every plugin is version 2.0.0; `release/FAULTLINESMPJAR-2.0.jar`; setup guide `release/SETUP-2.0.md`; Paper 26.3)**:
  NEW PLUGIN **FaultlineWorld** (`plugins/FaultlineWorld`, `net.faultlinesmp.world`, `load: STARTUP`, `/fworld [where|giant|restorebase <faction|all|build> [confirm]|tp <site|pyramid1-3|hole1-3>]`):
  the MAIN world's `ChunkGenerator` (bukkit.yml `worlds.<level>.generator: FaultlineWorld`), pure functions of seed + position
  (`Layout` = every fixed place, `Terrain` = heights/biomes, `WorldGen` = generateNoise + BiomeProvider, `Canvas` = drawing clipped to
  a chunk, `Shapes` caverns/canyon, `Decor` biome ground + trees, `Structures` pyramids/dungeons/cores/sky isles/cities/villages,
  `Schematic` + `Sites` = the owner's 16 .litematic builds in `resources/factions/`, `Life` = runtime rules, `Giants` = the Zombie
  Giant). Sea level 200, spawn 250/250/-1250, border 7500 (`Layout.BORDER` 3750), three islands A (0,-1450) temperate,
  B (-1300,900) hot, C (1300,900) cold, mountains to y 310, the Great Sea with the ABYSS (y -50..-1, pitch black, its own
  music, diamonds round it) and 3 HOLES (`Layout.HOLES`) = the way down to `faultline_deep`, the FARLANDS past 3280.
  Custom biomes come from the datapack `resources/faultline_world.zip` (built by `python3 tools/world_datapack.py` from the
  vendored vanilla 26.3 JSON in `tools/world_datapack/vanilla_26.3/`; pack format 121; 14 biomes `faultline:great_sea, abyss,
  wasteland, deep_desert, deep_forest, inferno_forest, dark_forest, wartsfield_valley, spider_woods, spider_caves, fibers, mire,
  farlands, sky_isles`; noise settings sea_level 200; diamonds y 0-35); a missing biome falls back to a vanilla one (`B.java`).
  FIRST START (`FaultlineWorld.setup`): on a FRESH server (no level.dat) it copies the datapack into `<world>/datapacks/`, adds the
  bukkit.yml line (temp file + move, never over an unreadable bukkit.yml) and HALTS the server before any world exists; the
  next start generates the world. An EXISTING world not made by it is never touched (a severe log line says to delete the
  folder). The datapack in an existing Faultline world is never replaced by a newer jar. Faction builds (mountain, fibers,
  jungle, ice, sky): ruined copies of the owner's builds (statues NOT ruined), each with a carved entrance, plus a protected
  admin core per faction (bedrock, command/jigsaw/structure blocks, light). 3 unbreakable maze pyramids + an Egyptian
  underworld; rare dungeons only in the ten new biomes (mostly trial spawners). `Life`: pyramid/core protection
  (`faultlineworld.build`), Wasteland burn + acid rain + `faultline:deep.acid` music, Inferno/Farlands mobs don't burn, Fibers
  rare spawns (wild Queen 5%, servants, the Zombie Giant 1% = `EntityType.GIANT` + our brain, 600 hp, in /itemsmenu + Index).
  Previews: `tools/world_preview/WorldMap.java`, `WorldPreview.java`. NOT TESTED IN A REAL GAME: the datapack was built from real
  26.3 files but never loaded by a client/server here.
  **FAULTLINESMPJAR 2.0.0**: `Bundle.ORDER` starts with FaultlineWorld; a bundled `load: STARTUP` plugin is enabled the moment
  it's loaded (the world generator must be on before the worlds load); `NO_RELOAD` = FaultlineWorld is skipped by
  `/faultline reload` (the world holds its code: restart for it). `tools/build_bundle.sh` writes `FAULTLINESMPJAR-2.0.jar`.
  **Kingdoms**: 5 kingdoms (`FaultlineKingdoms.MAX` 5: The Mountain, The Jungle, The Ice, The Fibers, The Sky; roles / channels
  4-5 empty in the default config). **Raids**: Elites ONLY in the Farlands (`elites.farlands-chance` 0.35) and rarely the Fibers
  (`fibers-chance` 0.04); `elites.chance` 0 elsewhere. **Bosses**: the Brine Scourge also fights in the overworld's
  `faultline:wasteland` water. **Items**: the UMBRELLA accessory (`Umbrella.java`, `/giveaccessory umbrella`, recipe WWW/ S / SN,
  models `faultline:umbrella` + `umbrella_open` from `tools/umbrella_assets.py`): worn = player PDC `faultlineitems:umbrella`,
  which FaultlineWorld's Wasteland rain and Deep's Acid Rain check; opens over your head in rain. `queenspider brood` works from the
  console with world coordinates. Ocean checks (whirlpools, pirates, the Ghost Ship, the Kraken's Deep Ocean) also accept
  `faultline:great_sea`. **LimboBlackMarket**: 27 quests (16 new, incl. Elite Hunter / Farlands Legend / Queen Slayer / Giant
  Killer by tag: `ELITE_TAG`, `QUEEN_TAG`, `NEST_BROOD_TAG`, `GIANT_TAG`); a MINE step counts the ore's deepslate twin
  (`sameOre`); the Quest Book menu has pages (28 a page, `QuestMenuHolder(page)`) and a Mission Board button. THE MISSION BOARD
  (`MissionBoard.java`, `missions:`, `missions.yml`, `/missions [post <item> <amount>|mine|cancel <id>|claim]`): the stack in
  your hand is the reward (held by the board), anyone carrying that many PLAIN items (no name/lore/model/PDC) clicks the job:
  items to the poster (owed list if offline / full, `/missions claim`), reward to them; own job clicked = cancelled; expires
  after 7 days; max 5 each; player files saved with the board file. Index stat `missions_done`. Tested (scratch `ms/MsTest`).
  The owner said NO to bigger bounties (don't change them). **26.3**: `PAPER=26.3 tools/compile_check.sh` builds Paper's `main`
  (827eeeb) API (its two `_` unnamed variables are renamed for JDK 21); all 13 compile on 1.21.11, 26.2 and 26.3. Marked for
  removal in 26.3 but still there: `RecipeChoice.ExactChoice(ItemStack)`, `PotionMix`/`getPotionBrewer`, `TeleportFlag.EntityState.RETAIN_PASSENGERS`,
  `GameRule.DO_DAYLIGHT_CYCLE`, `Structure#key`: the next Minecraft version will need those replaced.
- **2.0 audit + Discord trimmed (same 2.0.0 jars, rebuilt)**: DISCORD: the owner keeps ONLY the staff logs. Index `Discord`: the
  public webhook (`discord.webhook-url`) and `suggestions-webhook-url` are ignored (`pub.url` / `suggestUrl` always empty; /suggest,
  /report, the daily stats and, with `logs.mirror-public`, chat / joins / deaths all go to `discord.logs-webhook-url`). Kingdoms:
  the bot is OFF for good (`DiscordLink.OFF` true = `token()` empty = `on()` false: no linking, role sync, Discord /stats, chat
  bridge, kingdom channels; the `discord:` section left the default config); staff use `/kingdoms set <player> <1-5>`. Don't
  bring either back unless asked. AUDIT FIXES (FaultlineWorld `Life`): chests / spawners in new chunks were filled a tick after
  the chunk loaded and SKIPPED if it had unloaded (what a pregenerator does: empty chests, blank spawners everywhere): now at
  once, once per chunk (chunk PDC `faultlineworld:filled`), on any load; a vanilla Trial Chamber's spawners were overwritten
  with ours (only blank ones now); the illager cities refilled every 5 s incl. Evokers (a Totem farm): one wave a minute
  (`illager-city.wave-seconds`), one Evoker per city per 20 min (`evoker-minutes`), no Illusioners; pyramids / cores also refuse
  buckets and mob block changes (Withers, endermen); the x/z test comes before any terrain maths in `inPyramid` / `inCore` (they
  run for every block broken on the server); a hole takes you down even in a boat (`leaveVehicle`), one trip at a time; the Abyss sets
  the `faultline_abyss_dark` metadata (Items' Night Vision gear holds off, no flicker); the Wasteland only touches player weather
  on a change. `FaultlineWorld.setup` never edits an existing non-Faultline world or an unreadable bukkit.yml. Raids: an old
  config's `elites.chance: 0.01` reads as 0 (`elsewhere()`). Datapack checked by script: every feature / carver id exists in
  the vendored 26.3 biomes, feature lists are vanilla lists with entries only REMOVED (no feature-order cycle possible).
- **2.0 audit, round 2 (FaultlineWorld; same 2.0.0)**: THE GENERATION ORDER WAS WRONG. Everything was drawn in `generateNoise`,
  i.e. BEFORE vanilla's surface pass, which turns any plain STONE with air above it into grass with dirt under it wherever it
  thinks it's above ground (it uses VANILLA's own terrain height for that, ~y 64-100, and ours is 200+): grassy cave floors all
  through the islands, grass + dirt on every stone floor / wall top of the faction builds, ferns on dirt. Now `generateNoise` = bare
  rock + water + the abyss only; `generateSurface` (called after vanilla's surface) = noise caves, `Shapes`, `Decor`, `Structures`,
  `Sites` (columns kept between the two in `colCache`). RULE: anything that isn't raw terrain goes in `generateSurface`.
  `shouldGenerateCaves` is FALSE: vanilla's carvers fill what they dig below sea level (200) with water. `getBaseHeight` is
  overridden (our surface; sea level over water; the sea floor for OCEAN_FLOOR): without it vanilla placed villages, outposts,
  mansions, shipwrecks at ITS terrain height = buried inside the islands. `Life.onStructure` (AsyncStructureSpawnEvent, the
  cancellable one; AsyncStructureGenerateEvent isn't) cancels any vanilla structure whose box touches a faction build, a pyramid
  (+ underworld) or an admin core. `Sites.heal(terrain, chunk)` (first load of each chunk, with the loot fill): vanilla's decoration
  runs after our builds and puts ore / gravel / dirt / granite blobs and water springs into their plain stone (Himeji castle 19%
  stone, Giant Tower 38%, Factory castle 43%, Ghost statue 19%): every build cell that isn't what the schematic (after `ruin`,
  minus the doorway) says is put back. Giants get their brain back when their chunk loads (`onLoad`), and a plugin disable no
  longer deletes them. Mission Board: the poster receives the very stacks handed in (a worn tool used to come out new);
  deliveries may carry the Index's dupe serial (`faultlineindex:uid`; every totem / tool has one) but not damage. Guide + Kingdoms
  plugin.yml texts no longer mention Discord linking. The preview harness (`WorldPreview`) calls both generate steps.
- **2.0 audit, round 3 (FaultlineWorld `Terrain`, Items)**: FLOODS: the dug-out faction sites (basins, the Greek statue's crater at
  y 89-108, the cathedral canyon at y 2) are air below sea level 200. Rivers ran up to their edge, and on some seeds a bowl
  reached the beach: a wall of water standing next to open air = the site floods at the first block update. Rivers now fade out
  before a dry site / the canyon (`Terrain.riverFade`), and `landHeight` keeps a rim: nothing below sea level within ~24 blocks of
  the shore, then at most one block down per block inland. Checked by brute force over 10 seeds (scratch `lk/Leak`: every dry
  column vs its 4 neighbours, 115-224 leaks before, 0 after) and `lk/Fixed` (spawn height, the 3 pyramids on flat Deep Desert,
  every site on its ground / seabed / under its roof, the 3 holes in the sea, on 13 seeds). RULE: the seed is random on the real
  server, so check fixed places on several seeds. Items: sandstorms also start in `faultline:deep_desert` (`Weather.sandy`).
  Known and accepted: the schematics' block ENTITIES aren't read (banners lose their patterns, signs their text, heads their
  skin; chests get loot tables, the blank spawner gets a mob).
- **2.0 audit, round 4 (FaultlineWorld). THE ROUND 2 + 3 JARS (commits 528d96b, b700938) WERE BROKEN**: the script that moved the
  drawing into `generateSurface` also deleted the rock / water / abyss lines from `generateNoise`: a world of AIR with decorations
  floating in it. It compiled, and the previews "ran" (nobody looked at the picture). Restored. RULE: after touching the generator run
  `tools/world_preview/Scan.java` (generates ~60 squares of chunks: every site, pyramid, hole, core, blob + random spots; prints per
  square `stone=`, `water=`, water-next-to-air faces, falling blocks, plants without ground) AND LOOK at a `WorldPreview` section
  image. `Leak.java` (dry sites vs water, per seed) and `Fixed.java` (fixed places per seed) are there too. Found by the scan and
  fixed: (1) the GIANT TOWER (the build in the sea) had its rooms cut out as air inside the water: 261,833 water-next-to-air
  faces. A `SEABED` build is now FLOODED below sea level (`Sites.finalBlock`: holes stay water, `Waterlogged` blocks are
  waterlogged, non-solid things aren't placed; air only from y 200 up; its doorway is water). (2) The builds' own water (moats,
  ponds) ran out at the schematic's edge and through ruin holes: `Schematic.findPlugs` (air cells beside / under a water or lava
  SOURCE get mossy cobblestone / stone bricks) and `ruin` never opens a cell `besideSource`. (3) Caves under the shore / a river
  bank opened sideways into the water column next door: `Col.wetNear` + a cap from the 8 neighbours' beds in the cave loop.
  (4) The 3 holes were covered by the sea floor's 2-block sand lid (`Decor` GREAT_SEA skips `c.hole`). What's left in the scan
  (a few dozen faces at 5 builds) is flowing water in the schematics themselves. `Sites.paint` and `Sites.heal` share
  `finalBlock`, so healing never undoes any of this.
- **2.0 audit, round 5 (FaultlineWorld; the owner is now testing on a real 26.3 server and sending screenshots)**:
  HUNDREDS OF GLOW SQUIDS: the abyss biome listed `glow_squid` under `water_creature`. The game's mob cap counts a mob by ITS OWN
  category (`underground_water_creature` for glow squids), so that list was never capped. RULE (`tools/world_datapack.py`): a mob
  goes under its own category (script check in the audit: only vanilla's zombie_horse-in-monster differs). `Life.cullSquids`
  (every 5 s, `spawns.squid-cap` 8 near a player) is the safety net. The installed datapack IS replaced when a newer jar carries a
  different one (`FaultlineWorld.setup`: byte compare; "restart once more" warning), since spawn lists must be fixable; never change
  noise settings / sea level in it for a live world. TREES: branches were drawn as `*_fence` posts (no connection states at
  worldgen = loose floating posts) along rounded diagonals, and Wartsfield trunks leaned in jumps: nothing touched. `Decor.branch`
  = a face-connected line of logs with the right `axis`; used by the spider, burnt, dark and giant trees; the umbrella tree's trunk
  moves one block at a time. RULE: no fences / panes / iron bars / walls in generator code unless a lone post is wanted (the
  illager city's now use slabs, tinted glass, copper grates). THE SPIDER WOODS were redone (the owner asked for detail): pale dead
  trees with branches ending in web crowns (`webClump`), hanging silk / pale moss (`strand`), silk curtains between branch tips,
  great 2x2 trees with roots and egg sacs, stumps with cocoons, fallen trunks; `greatWeb` (an upright wheel of spokes and rings
  between two trunks), `nestMound` (hollow dome, spider spawner + chest; `Life.context` knows SPIDER); pale moss drifts, silk
  carpets, bones and skulls on the ground. Also: build foundations only under a build's FOOT (40-block stone columns hung under
  every statue overhang), the floor of a schematic = the TOP of a thick floor (`Schematic.floorY`; the Fibers base got no doorway),
  the doorway is the shortest way in and never deeper than 14 (the ship isn't tunnelled), the Greek statue sits at y 87 (its top was
  cut off at the build limit), sea rocks never over a hole. `tools/world_preview/Side.java` = a side view with depth (trees).
- **2.0 round 6 (FaultlineWorld; from the owner's screenshots)**: THE ABYSS AND THE 3 HOLES ARE OUT of the overworld (owner: "just
  the Great Sea, with the whirlpool"): `Layout.ABYSS` false (`Terrain.abyss` returns, no bowls in `seaFloor`); `Life`'s abyss / hole
  code is inert; the way down is FaultlineDeep's Depths whirlpool. Don't bring it back unless asked. MOUNTAINS (`Decor.mountain` +
  `MOUNTAINS` = jagged / stony / frozen peaks, windswept hills, snowy slopes): every exposed cliff face is banded (`STRATA`, tilted
  by noise) with cracks, ice, coal / iron / copper / emerald showing; scree, coarse dirt, mossy rock, grass tufts and flowers on
  gentle ground; features `boulder`, `rockSpire`, `oreOutcrop`, `alpinePine`, `watchtower` (ruined round tower: ladder, chest, barrel;
  `Life.context` gives mountain chests mineshaft loot). SHRINES: each admin core is wrapped by `Structures.shrine` (a skin of the
  faction's stone with slits over the command blocks, 4 corner towers, plinth + porch, stepped roof, a lantern of the faction's
  colour: `theme(faction)`); ground cores stand on a terrace (`Terrain.padHeight`: flat 20 round it at min(natural, 268), eased over
  24 more) so the roof fits under y 319 (the mountain core sat on a 310 peak, cut off); `inCore` protects 15 round / 26 up;
  `/fworld tp <faction>core`. FIBERS: `Decor.cavernFloors` (mounds, mud hollows, root pillars floor to roof, glowing mushroom
  clusters, boulders) over the caverns' flat floors. Quest "Abyss Gazer" is now "Sea Hunter". Faction coordinates: `Layout.SITES` /
  `CORES` (mountain castle -800,-1650; jungle Himeji -1500,1360; ice cathedral 1560,1450; fibers base 360,-690 y 41; sky statue 1450,240).
- **2.0 round 7 (FaultlineWorld, Items, Index; same 2.0.0)**: THE SKY KINGDOM MOVED out over the open Great Sea, round
  (2100, -1000): the Greek statue stands IN the sea (`Shape.SEABED`, no crater, no mountains), the islands are higher
  (castle 252 at 2320,-1110; ballroom 285 at 1940,-1160; the ship's mooring 270 at 2240,-850; the shrine 289 at 2010,-830),
  `Structures.SKY_FIXED` / `SKY_CORE` / `SKY_BRIDGES`. The way up is the LADDER PILLAR (`ladderPillar`, 2401,-1110: a dock at
  sea level, rest ledges every 24 rungs, a bridge onto the castle island). `Structures.bridge` = 3-wide plank half-slab steps
  (walked without jumping) with log posts + lanterns, no fences. `SkyCity.java` = THE ABANDONED STEAM CITY: every random island
  gets a ruin by size (clock tower / factory hall / workshop / boiler tower / gear pylon / lamp post; brick, polished blackstone,
  weathered copper, copper roofs + domes, lightning-rod pipes, gears, clock faces, chimneys (some still steaming), holes,
  cobwebs, chests/barrels with village loot (`Life.context` SKY_ISLES)), a cobbled street round it, a mooring mast and two
  derelict airships; `SkyCity.plan` (cached per seed) joins EVERY island with bridges (Kruskal, never through the statue,
  slope <= 0.42). SHRINES rebuilt (`Structures.core`): an open temple of the faction's stone on a stepped plinth, colonnade,
  corner towers, rose window, stepped roof + lantern, and ONE command block on the altar (no more bedrock / jigsaw /
  structure blocks). The terraces are applied after road smoothing (the mountain shrine was buried under a road). JUNGLE:
  `Decor.cells` / jungle ground skipped "dry" columns, and the whole jungle is inside Himeji's dry radius (bare stone):
  now only the canyon is skipped. THE CANYON STAIRS (`Shapes`, `Terrain.rampY/rampFlat`) reach the floor on every seed
  (landings every 16 steps), with a stepped way onto them from the land; the canyon walls are banded ice to the top
  (Decor's mountain pass skips the canyon), the floor has ice spikes, boulders, a pillar ring, a lit path to the cathedral.
  `Life.onStructure` also refuses a vanilla structure whose box touches one already placed (`claimed`, since start).
  KINGDOM COMPASSES (Items `KingdomCompass.java`, /adminmenu row 3 slots 20-24, `kingdom-compass.targets.<1-5>` "x,y,z"):
  a lodestone compass to the kingdom's abandoned home + action bar arrow/distance; PDC `faultlineitems:kingdom_compass`;
  Index entry. Ability heads moved to row 4. Checks: `Leak` 0 on 4 seeds, `Scan`, side renders, shrine terraces clear on 5 seeds.
- **2.0 round 8 (FaultlineWorld, Items; same 2.0.0)**: THE WORLD WAS RAISED (round 9 settled it at 592 tall = y -64..527, see below): the
  datapack's `dimension_type/overworld.json` height + logical_height 640, clouds at 520, noise height 640
  (`tools/world_datapack.py`). The owner asked for it ("RAISE IT") knowing BEDROCK CLIENTS ONLY SHOW y -64..319 (a Bedrock
  limit; no plugin can change it): Bedrock players don't see the sky city or the cathedral's upper half. CustomWorldHeight
  isn't needed. The datapack is global, so `faultline_deep` (a NORMAL world) is 640 tall too. Needs a FRESH world.
  The CATHEDRAL stands on a mountain plateau (`Shape.FLAT` y 255 r 185 in the ice faction's peaks); the canyon is off
  (`Layout.CANYON` false gates `inCanyon`, the canyon walls, stairs and floor detail). THE SKY: fixed islands castle 380,
  ballroom 423, mooring 400, the STATUE'S ISLAND (`SKY_FIXED[3]`, 2100,-1000, top 298, r 118, depth capped at 78 so it clears
  the sea; the statue at y 280: its model starts 20 layers up), the shrine 439; random islands 350-459; airships 455-470;
  ring bridges `SKY_BRIDGES` (index 4 = the core); `SkyCity.STATUE` bridges land on the statue island's rim. Only builds dug
  in BELOW sea level keep a dry zone (`Terrain.dry`: the cathedral plateau's 360-block zone reached the sea). AUDIT FIXES:
  `tools/world_preview/Audit.java` (floating clusters, gravity blocks, plants on nothing, wall-less ladders, flowing fluids,
  several seeds); `WorldGen.settle` (last pass of every chunk: sand / gravel / concrete powder / anvils over air or water
  become sandstone / andesite / concrete / barrels; `Sites.heal` never puts a gravity block back); schematics' concrete powder
  is concrete; `Sites.finalBlock` drops grass/flowers/carpets/snow/rails whose support the ruin took (`needsGround`); ruins'
  cobwebs only under solid blocks; `WorldGen.caveAt` / `caveFloor` (the generator's own cave sums, exact: 44,717/44,717 checks)
  put Mire trees and huts on the real cave floor; no noise caves within 12 under a cavern's floor (`cavernCap`); trees never
  in illager cities; Decor ground never inside a build's box; sea-rock kelp from its own floor; wasteland mushroom stems reach
  their caps, gills under them; inferno campsites on their own ground; Fibers floor plants only on solid; spider-cave webs
  touch rock; pyramid well ladders keep their wall; sky street never paves a bridge; signal-fire pillars mark the top of each
  spiral (the spawn road ends at the Fibers spiral, 440,-690). KINGDOM COMPASS ice target = the cathedral (1385, 1450).
- **2.0 round 9 (FaultlineWorld, Items, FAULTLINESMPJAR; same 2.0.0)**: BEDROCK SEES UP TO y 511: Geyser (PR #5002, merged
  Oct 2024, automatic, no config) sends Bedrock a data-driven overworld height clamped to y -512..512. So the world is 592 tall
  (y -64..527, `Layout.WORLD_TOP` 528, datapack height 592, clouds 500) and everything that matters stays under
  `Layout.BEDROCK_TOP` 511: the statue (280..511), the sky city (isles 350-459, buildings capped by BEDROCK_TOP), the airships;
  the CATHEDRAL stands at y 201 on a plateau in the ice mountains (its spire tip reaches 516: Bedrock misses the top 5).
  The owner's Geyser must be a build after Oct 2024. THE ILLAGER CITIES (`IllagerCity.java`, `Structures.CITY_R` 72, ground
  flattened by `Terrain.cityHeight`, 46-block blend): a ring of leaning crags (gate south), the witch KEEP on a 30-tall
  pinnacle (ramp 2.5 turns round it, spired keep + 4 turrets, green-lit windows) with a stone bridge to a LONE TOWER on a
  needle, the brutalist BUNKER (4 stepped tiers, cantilevered balconies, two-lane zig-zag stairs `zigzag()`, a roof garden),
  the COOLING TOWER (hyperbolic shell `towerR`, zig-zag stairs following it, a green beacon), the GLOW POOL (froglight floor,
  a rock with a spring and a waterfall), 14 gothic houses (some with spired towers), thorn arches, green lamp posts (never in
  the pool / towers: `taken`), cages and targets. Garrison spawns stay inside the ring (`Life.illagers`, CITY_R - 24).
  Inspired by the owner's references, original design. Audit (`tools/world_preview/Audit.java` + "city" spots): what's left
  is decorative (stair rails, the builds' own details). Whole-server smoke test (scratch `smoke/`, Prof harness, 20 players,
  600 ticks): all 11 gameplay plugins load and tick with no errors (FaultlineWorld can't load in MockBukkit: no world
  container). The bundle's load error now prints the real cause. NOTE: `main` is BEHIND this branch: FaultlineSMP.zip (the
  Umbrella, max_format 97) and every bedrock/ pack + mapping differ; players and `/bedrockcheck install` read `main`.
- **Windows audit (FAULTLINESMPJAR, same 2.0.0)**: the owner runs the server on Windows 10. Windows locks open jars:
  `Bundle.freshSource()` = `plugins/update/<this jar's file name>` (Bukkit's update folder; Paper moves it in at restart), else the
  newest `update/FAULTLINESMPJAR*.jar`, else the running jar; `/faultline reload` reads that. `writeJar`: a bundled jar the server
  still holds open is written beside it as `<Name>-<hash>.jar` (the next start deletes those and rewrites `<Name>.jar`). Checked
  and fine on Windows: SafeYaml (`.tmp` + move with a non-atomic fallback; `.broken-yyyy-MM-dd_HH-mm-ss` has no colons), Watch log
  names, FaultlineWorld's first-start halt (start.bat's loop restarts it). Tested (scratch `rld/ReloadTest`: reload from update/).
- **No spawn points in the Dark Ocean (Deep, Items; same 2.0.0)**: the owner: nobody ever respawns in `faultline_deep`.
  `Ocean.onRespawn` (HIGHEST) moves any respawn landing there to the main world's spawn; `Ocean.onSetSpawn` cancels Paper's
  PlayerSetSpawnEvent there (beds still let you sleep); the old entry / Halcyon plaza / Black Market / Den house respawns are
  gone (`death.respawn` is ignored; `/den home` still works); the dome Respawn Pod can't be bought and doesn't work there;
  Spawn Pads do nothing in `spawn-pad.no-spawn-worlds` [faultline_deep]. Don't add one back unless asked.
- **5 maces, inventory only (Items, same 2.0.0)**: `Items/MaceLimit.java` (`mace-limit:` enabled / max 5, data `maces.yml`,
  `/macelimit [list|give|take|remove <n>|free <n|all>|max <n>]` (alias `/maces` = the menu for anyone; `items.macelimit` op)): every mace gets an id
  (item PDC `faultlineitems:mace_id`, random long) when crafted or first seen in a survival inventory (old maces count); crafting
  refused at the limit (grid result cleared, no shift / number-key crafting, Crafter blocks never make one); a forge is
  broadcast. A mace made FROM a mace (Stormbreaker) takes its id (no new count); an anvil / grindstone result that ate a second
  mace frees that one's id; an item entity removed by DEATH / DESPAWN / OUT_OF_WORLD (lava, fire, cactus, void, despawn) frees
  it; mimic deaths never drop maces while the limit is on. `MaceRules` mode default is `restrict` (an old "off" / false reads as
  restrict unless `mace.really-off: true`), crafting allowed (`mace.block-crafting` false; the old `no-crafting` key is ignored),
  inventory only (no chests / ender chest / shulkers / bundles / hoppers / frames / stands / allays), `mace.no-dropping` (Q /
  dragging out cancelled; death still drops it); every 5 s maces in bundles, shulker box ITEMS and the ender chest are moved back
  into the inventory (`unbundle`). Mace enchants (`MaceEnchants.allowed`): Unbreaking III, Wind Burst III, Mending, Density IV,
  Fire Aspect II (1.2.55's and 1.3.35's old lists read as the new one). Tested (scratch `ml/MlTest`). AUDIT: a craft click
  that doesn't take the result (busy cursor) used to keep the place: the forge is checked a tick later (`holds`: cursor,
  inventory, the open view but never a crafting RESULT slot) and only then broadcast; the grid's repair recipe (two maces in)
  frees the other mace's id once the craft went through.
- **Mace forge announcement + audit 2 (Items, same 2.0.0)**: a mace forged (after the tick-later check that it really reached
  them) = `MaceLimit.announceForge`: chat line, a title to everyone ("A MACE HAS BEEN FORGED" / by <name> · N maces left), an anvil +
  mace slam sound, a console line; each switchable under `mace-limit.announce.chat/title/sound`. AUDIT: a creative middle-click copy
  kept the mace id (looked like the same registered mace = a free extra one in survival): the sweep now re-ids the second copy of an
  id seen in one pass and counts it (cursor swept too); an anvil / grindstone click that didn't take the result freed the second
  mace's place: checked a tick later (`holds`). Tested (scratch `ml/MlTest`, 10 checks).
- **Staff take maces + Kingdoms shown as FACTIONS (Items, Kingdoms, Index, LimboBlackMarket; same 2.0.0)**: `/macelimit take <player>`
  deletes every mace they have (inventory, armour, off hand, cursor, ender chest, open container, inside shulkers / bundles) and frees
  the places; offline = by the last holder (`MaceLimit.holders` id -> "uuid;name", updated by the 5 s sweep, saved as `holders:`),
  those ids go into `revoked` (saved) and any mace carrying one is deleted when it turns up (sweep, join + 1 s, pickups);
  `/macelimit remove <id>` does the same for one id; both broadcast "A mace was taken from X by staff". FaultlineKingdoms keeps its
  plugin name, data folder and permissions (other plugins find it by name), but everything players see says FACTION: commands
  `/faction` (aliases f, kingdom, k), `/fc` (kc...), `/ac`, admin `/factions` (alias kingdoms); messages, forms, /stats ("Faction:"),
  coords share `faction`, mimic tab fallback, Guardian's Oath lore, the Index guide + Faction Compass entry. Still 5 factions
  (`MAX` 5). Tested (scratch `ml/MlTest` 14 checks, `fac/FacTest`).
- **Pyramids are open (FaultlineWorld, same 2.0.0)**: the owner wants blocks broken / placed in the Deep Desert pyramids. `Life.protectedAt`
  reads a NEW key `protect.pyramids-locked` (default false); the old `protect.pyramids` (true in every server config) is ignored, so
  pyramids can be broken, built in, blown up and pushed by pistons by anyone. The faction cores stay protected (`protect.cores`).
  FaultlineWorld is skipped by `/faultline reload`: this needs a server RESTART.
- **Faction names on old configs (Kingdoms, same 2.0.0)**: the live server's `plugins/FaultlineKingdoms/config.yml` still says
  "Kingdom 1/2/3" (RED/BLUE/GREEN) and has no 4/5, and a Bukkit `getString(path, def)` never falls back to the jar's
  defaults: chat showed "Kingdom 1" and "Faction 4". `FaultlineKingdoms.name/color` now read a missing entry or 1.x's
  default ("Kingdom N", its old colour) as `NAMES`/`COLORS` (The Mountain RED, The Jungle GREEN, The Ice AQUA, The Fibers
  DARK_PURPLE, The Sky YELLOW); a name / colour the owner picked is kept. Tested (scratch `fac/FacTest` with an old config).
- **Maces can be dropped again (Items, same 2.0.0)**: the owner called the Q / drag-out lock a bug. `MaceRules.onDrop` reads a NEW key
  `mace.drop-locked` (default false); the old `mace.no-dropping` (true in server configs) is ignored. Every other inventory-only
  rule stays (no chests, shulkers, bundles, frames; hoppers and mobs can't pick one up). Tested (scratch `ml/MlTest`).
- **THE FARLANDS, round 10 (FaultlineWorld, Items, Raids, Index; same 2.0.0; FaultlineDeepMusic.zip)**: the outer ring (past 3280)
  is HARD with the best loot. WORLD (`FarGen.java`, pure, drawn in `generateSurface` after `Sites`; cells of 40): FLOATING CHUNKS
  (grass/dirt/stone slabs 25-90 over the walls, up to y 470; 1 in 4 big ones hides a sealed vault), GLITCH PILLARS (3-4 wide, 80-170
  tall, slipping a block sideways every few layers), WALL VAULTS (`vaultSpot`: a sealed room 10 under the lowest wall top round it,
  1-2 chests, a spawner past `DEEP` 3500, chiseled bricks on the wall top = the only sign), LOST EXPLORERS' CAMPS (`campSpot` finds
  flat ground, often a gap: wool tent, chest, cold campfire, bones). `Terrain.farlandsHeight` adds stair-stepped terraces in some
  stretches. Old chunks don't change. `Life.context`: Farlands chests use the datapack loot tables `faultline:chests/farlands_vault`,
  `farlands_vault_deep` (in a wall past 3500, or floating), `farlands_camp` (`tools/world_datapack.py` `loot_tables()`). DATAPACK
  farlands biome: dark crimson sky / fog (light level untouched), crimson spores + ash, crimson-forest ambient sounds, music
  `faultline:farlands.music` (Terraria's "Underground Crimson", the owner's file, `sounds/farlands/music.ogg` in FaultlineDeepMusic.zip;
  the biome music uses the INLINE form `{"sound_id": ...}`, a datapack can't register a sound event and a missing id breaks the
  world), ghasts in the spawns, endermen out. RAIDS (`Elites.farlands`, `elites.farlands-only-elites`): EVERY hostile mob in the
  Farlands is an Elite or a Mutant (`farlands-mutation-chance` 0.4 Mutants, the rest Elites, `farlands-chance` 0.35 of Mutants also
  Elite); spawner mobs are Mutants only (no loot farm); a mob that can be neither (slimes, endermen, witches) is removed. Farlands
  Elites (tag `faultline_far_elite`) use `farlands-bonus-loot` (diamonds, netherite scrap, god apple 1%) + an 8% Goodie Bag. ELITE
  CAPTAINS (`captain.chance` 3% of Farlands Elites, `faultline_elite_captain`): glowing, x1.5 more health, 3-4 Elite escorts
  (`faultline_captain_escort`), 3x bonus loot, a Goodie Bag always, 10% a Rim Sigil, stat `elite_captains`. ITEMS `Farlands.java`
  (`farlands:`, `/farlands [trader|crawler|ghast|echoes]`, perm `items.farlands`; `Farlands.in` = the block's biome key
  `faultline:farlands`): every monster +25% health / damage (`faultlineitems:farlands_hp/_dmg`); WALL CRAWLERS (30% of spiders + packs
  that cling high on walls over players, tag `faultline_wall_crawler`: drop onto you for 9 + Slowness + Nausea); extra GHASTS (max 2
  near each player); ECHOES (dying there = 35% of your dropped stacks go to a dark copy of you, `echoes.yml`, a zombie wearing your
  head + black leather + your sword, 80 hp; anyone kills it = the stacks drop; fades after 3 days with its loot; maces never taken;
  the file is written straight to disk on rise and on kill: a crash can't dupe it); THE RIM TRADER (4% a minute someone's out
  there, 15 min, `faultline_rim_trader`: Rim Sigil, Mythic / Goodie / Dark Loot bags, a boss book, totems, templates, a god apple,
  each 1-4 uses); `LootGenerateEvent` on the Farlands tables adds bags, boss books, accessories, Rim Sigils, and explorer
  journals in camps; MIMICS `mimic.farlands-chance` 12% of Farlands vault chests (Creatures). `RimWarden.java` (`rim-warden:`,
  `/rimwarden summon|kill|sigil`, perm `items.adminbosses`): THE WARDEN OF THE RIM, ~6 blocks of block displays (27 parts, no pack;
  posed every 2 ticks round an invisible zombie at SCALE 2.6), 6000 hp (+30%/fighter, BigHealth), -15%, rises with a 5% roll
  every minute while someone's in the Farlands (`cooldown-minutes` 30) or from a RIM SIGIL (ECHO_SHARD + vanilla ender_eye model,
  PDC `faultlineitems:rim_sigil`, kept out of recipes by `Legendary.guarded`; only works in the Farlands). Moves: Ground Pound,
  Boulder Toss, Glitch Step; phase 2 (65%) Rift Beam, Fracture, Call of the Rim (NATURAL spawns = Elites); phase 3 (30%) UNSTABLE +
  glitch rain. Only players hurt him. Rewards per fighter who hit him (`ToiletRaid.rewards`), accessory top / 25%, Rim Sigil 15%,
  stat `rim_wardens`. In /itemsmenu (the sigil). Index: Warden of the Rim, Rim Sigil, Wall Crawler, Echo, Elite Captain, Rim
  Trader; achievements Rim Breaker, Echo Hunter, Mutiny. Tested (scratch `far/FarTest`: +25%, no plain mob in 180 rolls, spawner =
  Mutant only, captain escorts, crawler drop, echo rise/spawn/kill, trader offers, loot extras + journals, the Warden: 27 parts,
  all 6 moves, phases, death + rewards, no parts left; `fw/FarCheck`: 30/30 vault + camp chests generate; `Audit far:` clean).
  `Farlands.forceIn` is a test switch only. AUDIT: an Echo rises on the nearest dry open spot above where you died (in lava
  it burned with the loot) and has Fire Resistance; Echoes, the Rim Trader and the Warden never go through portals; the Rift
  Beam is blocked by walls (`Farlands.sees`); the rig checks the world before a distance. The biome music's inline
  `{"sound_id"}` is the same form custom music-disc datapacks use (valid). Known: a staff InventoryRollbackPlus restore of
  someone who died in the Farlands gives back what their Echo also holds (as with any ground drops).
  MUSIC FIX: the biome music never played for the owner (biome music only switches when the song playing ends, needs the
  datapack update = 2 restarts, and starts after a random wait). Now `Farlands.musicTick` (every 2 s, `farlands.music`,
  `music-seconds` 161.5) plays `faultline:farlands.music` to each player in the Farlands (not inside a Spider Nest: its own
  music), loops it, stops the vanilla music keys (`VANILLA_MUSIC`) every 2 s and stops it when they leave; the datapack no
  longer sets the biome's music (it would overlap).
  AUDIT 2: boss music wins over the Farlands track (`Farlands.bossMusic` = FaultlineBosses' public static
  `hearingBossMusic(UUID)` by reflection); a Wall Crawler that is also an Elite spawns at FULL health (crawler() set it to 34 of
  85); crawlers are found again on `EntitiesLoadEvent` (after a chunk reload they never pounced); stale `dropping` entries are
  cleaned; Echoes have SAFE_FALL_DISTANCE 64 (rising over a wall they could die from the drop and spill the loot early); the Warden
  leaves after 2 minutes with NOBODY near (`Fight.alone`; it used to leave the moment everyone stepped away once the fight was 2
  minutes old); `/farlands crawler` looking straight up no longer makes a NaN spot. Ghasts mutate to Inferno (so the Farlands rule
  never deletes them).
- **Farlands night + rain (Items, FaultlineWorld datapack; same 2.0.0)**: `Farlands.spookyTick` (every 2 s): each player in the
  Farlands gets `setPlayerTime(18000, false)` + `setPlayerWeather(DOWNFALL)` (their own sky only; the server's clock / weather
  and vanilla spawning are untouched), drifting ASH / WHITE_ASH, a creepy far-off sound every 10-20 s (`SPOOK`, string keys:
  warden heartbeat, cave, ghast, fox screech, shrieker, bell...), 20% of those with a harmless `strikeLightningEffect` 30-60 out.
  No Darkness (you can still see). Leaving / quit / join / disable = `resetPlayerTime` + `resetPlayerWeather` (`unspook`). Keys
  `farlands.always-night`, `always-rain`, `spooky`, `spooky-lightning-chance`. The datapack's farlands biome is now temperature
  0.9 / downfall 0.9 / precipitation on (windswept_hills' 0.2 made it SNOW on the high walls): needs 2 restarts to take
  (the jar replaces the installed datapack, then the world reads it). Tested (scratch `far/FarTest`).
- **Wanderer shop closed at once (Items, same 2.0.0)**: since 1.3.47 `CaveTrader.wander` teleported his WanderingTrader + click box
  every 2 ticks (even standing still), and teleporting a trader ends its trade, so the merchant menu shut the moment it opened.
  Now they're only teleported when he really moved, never while `core.isTrading()`, and trading holds him in the "trade" state.
  RULE: never teleport a villager / trader someone is trading with (Halcyon's citizens already stand still: `Citizens` ~714).
- **The Stone Golem is back, the Warden of the Rim is gone, Farlands nights (Bosses, Items, Raids, Index; same 2.0.0)**:
  THE STONE GOLEM (Bosses `StoneGolem.java`, restored from before 2.0.0, kind `golem` in `Wild.KINDS`, `Wild.cmd(kind)` = the
  admin command `/stonegolem`, boss form `/bossmorph golem`): a cave mini boss, 900 hp (+25%/fighter). Every minute each survival
  player in a cave (`StoneGolem.cave`: an Overworld, not the Dark Ocean, 12+ blocks of ground over their head, 3+ in a lush cave)
  rolls `wild.golem.natural-chance-per-minute` 0.03 in lush caves, `cave-chance-per-minute` 0.004 elsewhere (`cooldown-minutes` 20).
  Drops Mythic/Goodie bags, amethyst and 2-4 ANCIENT GEAR PARTS (Items `Gear.java` again: `/giveancientgear`, 4 round an amethyst
  block = the ANCIENT CORE accessory, +2 armor / +15% KB res); OldGear no longer takes either. Boss books `Enchants.DROPS`
  `stone_golem` (Vein Miner, Autosmelt, Arrowguard). Index entries + First Blood, /itemsmenu summon + gear part + core.
  THE WARDEN OF THE RIM IS GONE (`RimWarden.java` deleted, `/rimwarden` is now an alias of `/farlands`, leftover
  `faultline_rim_warden` / `faultline_rim_part` entities removed on start; Index entry + Rim Breaker removed). Items
  `FarlandsNight.java` (`farlands-night:`, ticked from Farlands.tickAll): BLOOD RAIN (every 5 min 8% while someone's out there, 8 min,
  or a RIM SIGIL: same item / PDC key, now "the rain turns to blood"): red dust rain round everyone out there, monsters
  +50% health / +30% damage (`farlands_blood_hp/_dmg`, tag `faultline_blood_rain_mob`, skips base health > 200 = bosses), plain
  stackable drops, XP and Farlands chest loot doubled (never PDC items or gear), stat `blood_rains` at the end (achievement Red
  Skies). COLLAPSING WALLS: a new block walked on a ledge (air 6+ deep within 3 to a side) of natural grass/dirt/stone/gravel/tuff
  rolls 4% (20 s per player): cracks for 2 s, then a disc r 2-3.4, 2-3 deep falls as FallingBlocks (tag `faultline_wall_crumble`,
  land as dirt / cobble, a third vanish); never with a block entity within 6, never under a roof. WATCHERS: per player, a 3-tall
  thin black block-display figure (`faultline_watcher`, only that player sees it; Bedrock: black dust) on a wall top 40-90 out and
  10+ above them; staring at it 0.5 s (7 degrees) or coming within 24 = it vanishes in smoke (stat `watchers`, Index
  `farlands_watcher`, achievement Being Watched (10)); 15% it's back behind you 3 s later. Raids' Elite Captain sigil drop
  dispatches `farlands sigil 1 <player>`. Admin `/farlands bloodrain [start|stop] | sigil [n] [player] | watcher [close] |
  collapse`. Tested (scratch `far/FarTest` 31 checks, `gt2/GolemTest`: cave spawn, 900 hp, death + gear parts, OldGear keeps them,
  command summon/kill; MockBukkit needs `kt/patched` + ItemMock#setOwner stubbed).
- **Nether / End lock (Items, same 2.0.0, `Items/DimensionLock.java`, `dimension-lock:` enabled / nether / end, all true)**:
  portals still BUILD and light, but a portal trip INTO a locked dimension is cancelled (`PlayerPortalEvent`, the target from
  the portal type when the game hasn't set one; `EntityPortalEvent` for mobs / items / carts), action bar "The Nether is locked
  right now." (once every 4 s). Leaving a locked dimension through a portal always works; /tp and plugin teleports aren't touched.
  `/dimlock [nether|end|all] [on|off]` (aliases dimensionlock, portallock; `items.dimlock` op; no on/off = flip; others just see the
  state) writes the config (`saveConfig`, survives restarts). `faultline.dimlock.bypass` (default false) walks through. A server
  config without the section reads as LOCKED. Tested (scratch `dl/DlTest`).
- **The Blizzard is gone (Items, Index; same 2.0.0)**: `Weather.KINDS` = sandstorm, eclipse (the `Blizzard` class, its natural
  roll, the `SNOWY` set, its /itemsmenu button, `weather.blizzard` config, the Index "Blizzard Stray" entry, the guide line and the
  Discord forward regex removed). Leftover strays carry `faultline_weather` and are swept on startup. Don't bring it back unless asked.
- **PvPManager replaces DonutCombat (Items, Index; same 2.0.0)**: the owner switched combat plugins to PvPManager 4.0.30
  (ChanceSD). `Items/PvpLink.java` = its public API by reflection (`CombatPlayer.get(Player)`, `isInCombat`, `tag(boolean,
  CombatPlayer)`, `untag(UntagReason.PLUGIN_API)`, `removeEnemy`, `getEnemies`, length = its `Combat Tag.Time`); every DonutCombat
  hook is gone: the mimic's hits tag through PvPManager (`mimic-player.combat-tag.use-pvpmanager`, a mimic = the player is their
  own enemy), the mb truce untags through it (`endCombat`) and drops the pair as enemies (`dropPair`; someone still fighting
  another player stays tagged: `otherEnemies`), the Riptide lock reads `inCombat`, the truce window = its tag length; softdepend
  `PvPManager`. PvPManager's command block is LOWEST + ignoreCancelled, so `Truce.onMbCommand` is LOWEST and NOT ignoreCancelled
  (it runs /mball even after PvPManager refused it; PvPManager still prints "Command denied" unless `mball`/`mb` are in its
  `Combat Tag.Actions Blocked.Commands.Command List` whitelist). Golden apple cooldowns are PvPManager's own `Item Cooldowns`
  (none of ours). Tested with the real jar (scratch `pvpm/t/PvTest`: needs HikariCP, log4j-core and sqlite-jdbc on the classpath,
  `Other Settings.PvP Blood: false` for MockBukkit, `/newbie disable` for its new-player protection).
- **Audit (Items, Bosses; same 2.0.0)**: Blood Rain never doubles a mob's held / worn items (picked-up loot), Echoes, mimics or
  Looters (only mobs it buffed, tag `faultline_blood_rain_mob`); collapsing walls use `spawnFallingBlock`; the Stone Golem's cave
  check needs a solid ceiling within 16 (not open air under a Farlands floating chunk).
- **Skeleton Raid rewards nerfed (Raids, Index; same 2.0.0)**: it's the easy raid. `winRaid` for `raid.skeleton`: Goodie Bags x
  `skeleton-raid.goodie-multiplier` 0.5 (I 2-3 ... V 4-5), ONE Mythic Bag at `mythic-chance-per-level` 0.08 x level (V 40%) else
  none, Ankh chance x `ankh-multiplier` 0.25. Zombie / Piglin raids unchanged; the night Skeleton Army's Bone Commander drops too.
- **Mountain gear + queens stay underground (Items, World, Index; same 2.0.0)**: `Items/MountainGear.java` (`mountain-gear:`,
  admin `/mountaingear [give <helmet|chestplate|leggings|boots|iceaxe|rope|gloves|hoof|harness|all> [player]|zombie [n]]`, perm
  `items.mountaingear` op). MOUNTAIN ARMOR = real IRON armor items (iron's armour, toughness, durability; copper Wayfinder trim,
  hidden) with item PDC `faultlineitems:mountain_armor` = piece; recipe SLS/LXL/SLS (string, leather round the iron piece). Helmet:
  FREEZE damage cancelled; chestplate: fall -20%; leggings: STEP_HEIGHT +0.5 (`faultlineitems:mountain_step`); boots:
  SAFE_FALL_DISTANCE +3 (`mountain_fall`); ALL FOUR = climb walls (walk forward into a solid block = vy `climb.speed-set` 0.2,
  sneak against it in the air = hang). ACCESSORIES (`/giveaccessory gloves|goathoof|harness`, vanilla item models): Mountaineer's
  Gloves (LEATHER; climb without the set 0.15, both 0.28), Goat Hoof Charm (RABBIT_FOOT; JUMP_STRENGTH x1.15 `goat_hoof_jump`,
  fall -30%), Alpine Harness (LEAD; fall -40%, a deadly fall leaves 1 heart once a minute). GEAR: ICE AXE (IRON_PICKAXE + PDC
  `ice_axe`, recipe IIF/ S / S: off the ground right-click a wall = hang up to 6 s, Jump = leap 0.75, Sneak = let go), ROPE LADDER
  (LADDER + PDC `rope_ladder`, recipe STS x3 = 4: right-click a wall's side = ladders up it (looking down: down) up to 16, gone after
  120 s, never drop: breaks / physics / pistons / explosions handled; removed on shutdown, in memory only). The climbing check is
  `wallAhead` (feet/head block in front, from the yaw) + `getCurrentInput()`, every tick for the cached climbers (refreshed every
  10 ticks). MOUNTAIN ZOMBIES: natural ZOMBIEs in mountain biomes (`MOUNTAIN_BIOMES`: peaks, snowy slopes, grove, meadow, cherry grove,
  windswept) `zombies.chance` 25% (skipped if another plugin tagged it faultline*): tag `faultline_mountain_zombie`, 2-4 armour pieces +
  50% an Ice Axe (drop chance 0), a hidden "pack" (rope / gloves / hoof / harness), all listed in entity PDC `mountain_stuff`;
  climb walls after their target (UUID set, re-found on EntitiesLoadEvent); killed by a player = `zombies.drop-chance` 10% ONE random
  thing from that list (10-50% worn). Index: 10 entries. QUEENS: a wild queen only spawns with `queen-spider-boss.min-rock-above` 10
  blocks over her (`buried`: highest block of the column - y; sky light alone let one spawn at the surface), FaultlineWorld's Fibers
  spawner needs sky light 0 and 10 blocks of rock too, and a WILD queen under the open sky with no survival player within
  `surface-leash` 20 for `surface-seconds` 20 burrows away (removed, no loot, logged). Tested (scratch `mg/MgTest`).
- **Wild mobs, goats, the glider, hook upgrades (Items, Index; same 2.0.0)**: `Items/WildMobs.java` (`wild-mobs:`, admin `/wildmob
  <jungle|frost|storm|pack [player]|wolf|alpha>`, perm `items.wildmobs`): NATURAL spawns not already tagged faultline*: JUNGLE
  STALKER (skeletons in jungle / bamboo / sparse jungle, `jungle.chance` 0.3, tag `faultline_jungle_stalker`, green leather,
  speed x1.2, arrows carry Poison 5 s), FROST REVENANT (strays/skeletons where `snowy()`, 0.3, `faultline_frost_revenant`, pale blue
  leather, hp x1.25, arrow tag = Slowness II 3 s + freeze ticks), STORM PHANTOM (phantoms in `faultline:sky_isles` or y >= 350, 0.4,
  `faultline_storm_phantom`, size 3+, glowing, no sun burn, hp x1.5, bites a player = lightning effect + 4 + Slowness). Drops 2x XP +
  tipped arrows 8% / bamboo / packed ice / membranes. DIRE WOLF PACKS: night (time 13000-23000), survival player on the surface
  (within 2 of the highest block) of `PACK_BIOMES`, every 30 s `packs.chance` 0.02, `cooldown-minutes` 15 per player: 3-5 black
  angry wolves (`faultline_dire_wolf`, 20 hp / 5) + an Alpha (`faultline_dire_alpha`, 40 / 8, scale 1.4) 20-30 out; UUID set; re-target
  the nearest survival player; removed at dawn; no taming / interacting; alpha drops leather, bones, 25% Goodie Bag, stat `dire_alphas`.
  `Items/Climbers.java` (`climbers:`): MOUNTAIN GOATS: wheat on an adult wild goat 25% = owned (PDC `goat_owner`, persistent), a
  Saddle = `goat_saddle` (named "<owner>'s Mountain Goat", drops the saddle on death), right-click empty-handed = ride: the goat's
  AI is OFF while ridden (back on dismount / quit / chunk load); every tick `ride()` steers from `getCurrentInput()` (W/S where the
  rider looks, Sprint faster, Jump = `goats.jump` 0.95 leap, 600 ms apart, auto-hop 1-block steps); no fall damage for goat or rider;
  it never rams its owner. HANG GLIDER: ELYTRA + PDC `hang_glider`, max damage 120, recipe MSM/STS/ L; speed capped to
  `glider.max-speed` 1.1 b/t while gliding, PlayerElytraBoostEvent cancelled. GRAPPLING HOOK UPGRADES (anvil, hook left): LONG LINE
  (STRING + PDC `long_line`, recipe 8 string round an iron ingot; hook PDC `hook_line` 1-2: the cast x1.5 / x2, the pull +15%/level),
  BARBED HOOK (TRIPWIRE_HOOK + PDC `barbed_hook`; hook PDC `hook_barb`: CAUGHT_ENTITY reel yanks the target to you, 6 s, refused when
  a probe EntityDamageByEntityEvent is cancelled). Index: 8 entries + guide lines. Tested (scratch `mg/WmTest`).
- **THE OUTER RIM (World, Items, Raids, Index; same 2.0.0)**: the live server had everything inside the 7500 border PREGENERATED
  (Chunky), so new Farlands content only goes in the new ring. Border 10000 (`Layout.BORDER` 5000; `border-size` 10000, an old
  7500 reads as 10000; the border is SQUARE, so the ring is `Layout.outerRim` = max(|x|,|z|) >= `Layout.RIM` 3800, and
  `OLD_BORDER` 3750 keeps the Farlands walls' shape the same: `farlandsHeight` wild = smooth(FARLANDS, OLD_BORDER)).
  `World/RimGen.java` (pure, painted after FarGen; FarGen's features keep off the Citadel and villages): THE RIM CITADEL at
  `CITADEL` (0, 4560): plateau `CITADEL_Y` SEA+60 flattened by `RimGen.shape` (called from `Terrain.farlandsHeight`), a 145-block
  square wall (22 tall, crenellations only on solid tops) with corner + gatehouse towers (gate facing north = toward 0,0), a
  courtyard of broken pillars, soul campfires, skulls; the KEEP (41 square, 46 tall, 4 floors every 11, ladder at cx+19 / cz+3
  against a forced-solid wall, chests on every floor, spawners on the upper two, a throne + chest on top) and a vault under it (3
  chests, 2 spawners). Ruin holes (`gone`) are single blocks low down only (floating clusters otherwise). GLITCHED PATCHES (cells
  220, ~31%, r 25-45, never near villages / lighthouses): tiles of wrong blocks, a magenta/black checker middle, upside-down trees
  under floating slabs, blue-ice blobs, concrete columns. LOST VILLAGES (cells 420, ~37%): a pad at SEA+18 on ONE side of a cut
  line (past it the wall carries on: "eaten"), a well with a solid floor, 7 roofless houses (chest, bed, crafting table, lantern).
  RIM LIGHTHOUSES (cells 300, ~43%, on the wall tops): red/white tower 28 tall, ladder, glass lamp room, an UNLIT CAMPFIRE
  (`RimGen.lamp`), a barrel. Every hash modulo is `Math.floorMod` (a negative hash put blocks outside / an array index < 0).
  `World/Rim.java`: lighting a lighthouse's campfire (flint and steel) = lit for `rim.lighthouse-minutes` 60 (world PDC
  `faultlineworld:rim_lights`), no NATURAL/PATROL Enemy spawns within 96 and player metadata `faultline_rim_safe`; then it goes out.
  LOST VILLAGERS: the village's middle chunk's first load (chunk PDC `rim_villagers`) = 2 invulnerable no-AI villagers (tag
  `faultline_lost_villager`). Citadel entry title. `World/FarApi.near(world, x, z, r)` (public; "kind;x;y;z") for Items.
  `/fworld rim [citadel|village|lighthouse|glitch]` teleports to the nearest. Loot: Citadel chests = `farlands_vault_deep`
  (spawners wither skeletons / skeletons / zombies), lighthouse + village chests = `farlands_camp`. Audit: `tools/world_preview/
  Audit.java <seed> rim` (Citadel, 2 villages, 2 lighthouses, glitch patches): 0 problems on seeds 12345, 777, 42, 9001.
  `Items/OuterRim.java` (`outer-rim:`; everything skips `faultline_rim_safe` players): RIM DEPTH boss bar (hypot 3280 -> 5000 =
  0..100%) and natural monsters +60% hp / +40% damage x depth (modifiers `rim_depth_hp/_dmg`, base hp <= 200 only); STATIC STORMS
  (8 min checks, 15%, 2 min: nausea / darkness flicks, compass targets randomised and reset after, ash, crackle; the Rim Chart
  won't read); FAKE PLAYERS (depth > 0.3, 8% a minute, 4 min apart: footsteps behind, a whisper from a random offline name, a
  fake joined/left only they see, a chest sound); GRAVITY ANOMALIES (`anomaly(seed, x, z)`: cells 160, 25%, r 14-30; low = Slow
  Falling + Jump Boost II, heavy = JUMP_STRENGTH x0.3 `rim_heavy` + Slowness); RIM SHARDS (PRISMARINE_SHARD + PDC `rim_shard`:
  monsters 15%, Elites 35%, Captains 5-8, Echoes 3, every `faultline:chests/farlands_*` 2-6; crafting with them only makes the Rim
  Chart); the Rim Trader adds 4 shard offers (`traderOffers`), Lost Villagers sell cursed gear (`villagerOffers`, set on first
  click); RIM CHART (PAPER, model minecraft:filled_map, PDC `rim_chart`, recipe map + 4 shards ExactChoice): lists FarApi places
  within 400 + a light trail to the nearest vault; RIM SIEGE (`Siege`, every 10 min 6% per player past 15% depth, 60 min apart,
  `/farlands siege [player|stop]`): a red ring r 20, 4 waves of CUSTOM-reason mobs (tag `faultline_rim_siege`, x1.5+ hp, x1.4 dmg),
  4+2w (+2 per extra defender), counted by server seconds; win = 8-15 shards, Goodie Bag, 20% Rim Sigil, 150 XP, stat `rim_sieges`;
  nobody within 30 for 30 s = lost. `/farlands storm|fake|chart|shards [n] [player]`. RAIDS: in the Farlands a NATURAL monster only
  spawns within `elites.farlands-spawn-height` 8 blocks of a survival player's height within 64 (`Elites.onFarHeight`; ghasts /
  phantoms exempt: the owner stood on a wall top while Elites filled the gaps below), and `farlands-raid-chance` 0.15 of natural
  spawns become a Zombie / Skeleton / Piglin Raid unit (`FAR_RAID_KINDS`, `plugin.spawnKind`, tag `faultline_far_raider`, half
  Elite). FIX: the Inferno mutation's 2 extra fireballs only got setDirection (on 26.x = no speed: they hung and drifted); now
  spawned the tick after as copies of the real one (velocity + acceleration turned 12 degrees). Index: Rim Shard, Rim Chart,
  Lost Villager + a guide section. Tested (scratch `mg/RimTest`: depth, deep zombie hp, offers, a full 4-wave siege won, storm,
  anomalies).
- **The Outer Rim moved to 7000-10000 (World, Items, Index; same 2.0.0)**: the owner set the border to 20000 x 20000 by hand
  (they fly at z 8000) and wants the new places in the 7000-10000 band. `Layout.BORDER` 10000, `Layout.RIM` 7000 (Chebyshev),
  `border-size` 20000 (an old 7500 / 10000 reads as 20000), the Rim Citadel at `CITADEL` (0, 8500); Items' Rim Depth runs 3280 ->
  10000. Chunks already generated there (the owner flew through them) have no Rim places: `Rim.onChunk` spawns Lost Villagers only
  when the well is there (`wellThere`), `onEntities` removes floating ones (the first jar spawned them in old chunks), and admin
  `/fworld rim list [village|lighthouse|glitch|citadel]` prints the 10 nearest with coordinates, `/fworld rim build [kind]` REDRAWS the
  nearest into old chunks (`Rim.build`/`redraw`: each chunk it touches is generated again by `WorldGen` into a Proxy ChunkData, every
  differing block within `reach()` of its middle is set, existing block entities stay, then `Life.fillChunk` loots it and a village gets
  its villagers; one chunk at a time, 25 ms a tick). Snow in the Farlands = the old datapack (windswept_hills fallback / temperature 0.2)
  still loaded: restart twice with the new jar. `tools/world_preview/Audit.java <seed> rim` finds the spots in the new band.
- **Only Xaero's and VoxelMap (Items, same 2.0.0)**: `ModGuard` allows Xaero's Minimap AND World Map and VoxelMap: a NEW key
  `mod-guard.allowed-maps` (default `["(?i)xaero", "(?i)voxel_?map"]`, added on top of `map-allow`, so old server configs get it)
  wins over every map pattern; any other map mod (JourneyMap, FTB Chunks, MapFrontiers, homemade "...map"/radar) is still kicked.
  Xaero's "no minimap" code is no longer sent (`codes()` drops it from an old config's list unless `mod-guard.no-minimap` true);
  "fair play" (no cave mode / entity radar) still is. RESTRICTED HEAVILY: `ModGuard.mapTick` (every 10 ticks) switches Xaero's
  minimap OFF while a player is in combat (`mod-guard.no-minimap-in-combat`: RiptideLock.inCombat = PvPManager / CombatTag / an mb
  fight) or in a `no-minimap-worlds` world (sends NO_MINIMAP, "Minimaps are off in combat."), and back after (`RESET_XAERO`
  "§r§e§s§e§t§x§a§e§r§o" then the fair-play codes again; `mapOff` set). VoxelMap gets its off-codes on join (`voxel`: "&3 &6 &3 &6 &3
  &6 &d" no cave mode, "... &e" no radar; `voxel-codes`). The reset and VoxelMap codes are from memory: edit the config if wrong.
- **Spawn points (World, Items; same 2.0.0)**: FaultlineWorld put the world spawn back on island A on EVERY start, so a
  `/setworldspawn` was undone by each restart. Now only a brand-new world (full time < 1200) is moved, once (world PDC
  `faultlineworld:spawn_set`); after that the world spawn is whatever staff set. Spawn Pads never override a respawn the game
  is doing at a bed / anchor (`isBedSpawn` / `isAnchorSpawn` = forget the pad), and `/spawnpoint` (cause COMMAND) clears a pad
  too. Respawn anchors still only work in the Nether (vanilla; the Nether is dimlocked).
- **Fewer mobs (Items, same 2.0.0, `Items/MobThrottle.java`, `mob-spawning:` enabled / reduce 0.5, `/mobspawns [percent]` perm
  `items.mobspawns` op)**: half of every NATURAL / PATROL / REINFORCEMENTS hostile (`Enemy`) spawn is cancelled (LOW) in every
  world: vanilla's own and every plugin's "natural" extras (FaultlineWorld biome waves, Blood Moon extras, Farlands ghasts).
  Spawners, eggs, raids, bosses and CUSTOM spawns untouched. `/mobspawns 70` = cut 70%, written to the config.
- **Lost Villages v2 + walking villagers (World, Items; same 2.0.0)**: the owner's screenshot showed a village at the bottom of a
  sheer stone pit with plank boxes, one cut into the wall. `RimGen`: pad `VILLAGE_PAD` 42 flat, walls slope down over
  `VILLAGE_BLEND` 70 (eased + soft terraces); the "eaten" side starts `VILLAGE_CUT` 30 out and slopes up over 34 (was through the
  well); grass over dirt on the pad + slopes (`plant`: grass, ferns, flowers, berry bushes), 8 COTTAGES (`cottage`: cobble footing,
  log corners, plank walls, glass panes, door toward the well, gable stair roof with plank gable ends + slab ridge, one hole on
  some, brick chimney, tie beam + lantern, bed / chest / table or barrel), dirt paths to the well, farm plots (wheat / carrots, a
  water row, hay, composter), oak trees, lamp posts with arms, a roofed well. Houses only where the whole house is on the village
  side. `Audit <seed> rim`: villages ok on 3 seeds. LOST VILLAGERS (`Rim`): AI ON (walk like normal villagers), CLERIC level 5
  (vanilla only trades with a profession), home in PDC `faultlineworld:rim_home`, `tether()` every second walks them back past 26
  blocks from the well (teleport past 60); older frozen ones are woken on load. Items `OuterRim.onVillager` sets their cursed-gear
  offers once (PDC `faultlineitems:rim_offers`). Already-generated villages don't change: `/fworld rim build village` redraws.
- **Torches stop spawns (Items, same 2.0.0, `MobThrottle.onLight`, `mob-spawning.torches-stop-spawns` true / `light-limit` 0)**: the
  owner: torches didn't keep mobs away in the Farlands. Our extra spawns (FaultlineWorld's biome waves, Blood Moon / Fog / realm
  extras, nest ambient) use reason NATURAL but pick spots without vanilla's light check, and the Farlands' Wall Crawler packs are
  CUSTOM. Any hostile spawn with reason NATURAL / PATROL / REINFORCEMENTS, or CUSTOM tagged `faultline_wall_crawler`, is cancelled
  (LOWEST) when block light at its feet or head is over `light-limit`. Raids, bosses, sieges, eggs, spawners untouched.
- **Placed blocks never collapse (Items, same 2.0.0)**: Farlands collapsing walls skip anything a player built. `FarlandsNight`
  marks every CRUMBLE-type block placed in the Farlands in the chunk PDC `faultlineitems:far_placed` (int array, FaultlineSkills'
  packing: x<<16 | z<<12 | y+2048), unmarks on break, moves marks with pistons; `placed(b)` also reads `faultlineskills:placed`
  (stone-type blocks placed before this update). A placed block under you never rolls, a piece skips placed blocks, and any
  placed block within 4 (x/z), 4 down / 2 up of the spot cancels the whole collapse (`anyPlaced`). Dirt / grass / gravel placed
  before this update aren't marked. Tested (scratch `far/FarTest`).
- **Wild mimics in the Farlands (Items, Index; same 2.0.0)**: `Farlands.wildMimic` (`farlands.mimics:` enabled / chance 0.005 /
  cooldown-minutes 45 / max 2): every 30 s each survival player in the Farlands rolls the chance (about once every 1.7 h out
  there) = a player mimic (`MimicPlayer.spawn`) of a random OFFLINE player (their real gear, fake join line) 24-40 blocks off on
  open ground within 10 of your height (`mimicSpot`), skill weighted easy 1 / normal 3 / hard 3 / godlike 1, brain tag
  `faultline_far_mimic`; nobody in survival within 128 for 3 min = removed (`wildMimicUpkeep`). Admin `/farlands mimic`. Spawns
  bypass the `/mimicplayer` name lock (it only gates the command). Index entry "Wild Mimic". Spot tested in `far/FarTest`; the
  mimic itself needs a real server (MockBukkit lacks Vindicator#setRemoveWhenFarAway).
- **The Hush (Items, Index; same 2.0.0)**: a wild Farlands mimic no longer just appears. The roll (or `/farlands mimic`) starts a
  HUSH for that player (`Farlands.Hush`, `hushes`): every `Enemy` within `farlands.mimics.hush-radius` 96 is removed without a
  sound (`clearAround`, every second; `keep` = player mimics, Echoes, siege mobs, base health > 200), `onHushSpawn` (HIGHEST)
  cancels every hostile spawn within 96 of them, the Farlands music stops (`hushed` in `musicTick`), a cave sound. After
  `delay-seconds` 60 `spawnWild` brings the mimic (the fake "<name> joined the game" line comes from MimicPlayer's fake-join),
  target = that player. Mobs come back when the mimic dies or leaves; leaving the Farlands before it comes ends the hush.
  `/farlands mimic now` skips the wait. Tested (`far/FarTest`: zombie vanishes, spawns cancelled, one hush at a time).
- **Insanity + the Lucid Locket (Items, Index; same 2.0.0, `Items/Insanity.java`, `insanity:`)**: in the Farlands (survival, not at a
  lit Rim Lighthouse) insanity rises `rise-per-second` 0.6 x (0.15 + Rim Depth) a second (+0.3 during a Hush; ~3 min to 100% at
  the edge), falls `fall-per-second` 1.5 outside (x3 at a lighthouse), 0 on death; player PDC `faultlineitems:insanity` (double).
  Shown after the Rim Depth bar title (`label`). 20%+ whispers / footsteps / breathing behind you; 40%+ HALLUCINATED PLAYERS
  (a Mannequin, tag `faultline_hallucination`, only that player sees it, with an online player's face or 20% their own; watches,
  vanishes in smoke within 9 / stared at 1 s / 20 s) + fake chat (joined / left / whispers / death / chat lines); 60%+ fake
  blocks (`sendBlockChange`: torches, wither roses, skulls, an obsidian doorway; put back after 3-7 s) + threats (creeper hiss,
  hurt flinch, your name); 80%+ some hallucinations RUN at you (scream, Darkness), heartbeat, the ground round you flickers black,
  Darkness pulses; 100% "YOU ARE NOT ALONE" title, Nausea, `insane-damage` 2 every `insane-damage-seconds` 15, effects x2.2.
  The LUCID LOCKET accessory (CLOCK, `/giveaccessory lucidlocket`, recipe EAE/ACA/EAE = echo shards / amethyst shards / clock,
  key `faultlineitems:lucid_locket`): worn = none of it, drains 3/s. Admin `/farlands insanity [0-100] [player]`. Index entry +
  guide line. Tested (`far/FarTest`). Hallucination mannequins need a real server (MockBukkit: caught, other effects run).
- **The Farlands' Dread (Items, Index; same 2.0.0, `Items/FarlandsDread.java`, `farlands-dread:`, ticked from Farlands.tickAll)**:
  THE STILLNESS (every 30 s per player out there 5%, 30 min cooldown): every untagged `Enemy` Mob within 48 gets AI off + tag
  `dread_stilled` (restored after, on quit, on EntitiesLoadEvent / startup after a crash), `stopAllSounds` every 10 ticks, player
  weather CLEAR, no ash; 30 s later a footstep 1.2 behind + a breath, +6 insanity. `Farlands.hushed` includes it (music),
  `Farlands.musicReset` restarts the track. CHUNK ROT (6%, 3 min): a 16x16 patch 18-36 off, top 3 blocks of each column sent as
  wrong blocks (magenta/black checker or a random material) to that player for 3-7 s. THE LONG NIGHT (every 10 min 2%, 3 h
  cooldown, 10 min): `playerTime()` = 4*24000+18000 (new moon) read by `spookyTick`; outside a lighthouse / Lantern of Sanity:
  hidden Darkness, +0.4 insanity a second, 2 NATURAL monsters every 10 s (cap 10 within 32); plain drops + XP doubled
  (`onLongNightKill`). ECHO STORM (every 10 min 3%, 8 min): `Farlands.echoStorm()` = echoes spawn within 128 (not 36), stay to 160,
  glow, follow 128, speed 0.36, target the nearest survival player (`hunt`). THE FACELESS (`faultline_faceless`, depth >= 0.35,
  3% / 30 s, 20 min per player, max 2): a CUSTOM zombie, AI off, scale 1.35, black leather + a BLACK_CONCRETE head, 80 hp
  (BigHealth); every tick it teleports 0.55 toward the nearest survival player ONLY while nobody sees it (`watched`: look within
  ~60 degrees + block walk), hits 7 + Darkness within 1.6; drops 3-6 Rim Shards, 25% a Lantern of Sanity, 10% a Rim Sigil, stat
  `faceless`; gone after 2 min with nobody near. THE WORLD GOES WRONG (depth >= `wrong-depth` 0.7, no Lucid Locket / lighthouse):
  compass target random every 2 s, `/coords` bar scrambled (`SCRAMBLED` read by `Where`), a per-player WorldBorder (size =
  warning distance 59,999,000) = red screen tint; reset on leaving / quit / join. SLEEP: a bed in the Farlands works by day
  (`setUseBed(ALLOW)`); 4 s asleep, 35% = woken, teleported 25-70 off, the bed removed (no drop), respawn point cleared, +15
  insanity. LANTERN OF SANITY (SOUL_LANTERN + PDC `faultlineitems:sanity_lantern`, vanilla model + glint, recipe GAG/ASA/GAG
  glowstone / amethyst / soul lantern): placed = chunk PDC `faultlineitems:sanity_lanterns` (pairs local pos, fuel-until ms);
  10 min fuel, amethyst +10 / glowstone +5 min, max 4 h; within 8 = no insanity rise / effects, falls x2, and the Long Night's
  dark skips you. Admin `/farlands stillness|rot|longnight [stop]|echostorm [stop]|faceless|lantern [n] [player]|wakeelsewhere|dread`.
  The Lucid Locket's model is now the vanilla clock (the first ones pointed at a model the pack lacks; `fixLockets` converts).
  Index: The Faceless, Lantern of Sanity, guide. Tested (scratch `far/FarTest`: freeze + unfreeze, rot, moonless time, echo storm
  flag, Faceless closes in unwatched / frozen watched, lantern drops insanity, scrambled coords at x 9500, woke 70 blocks off).
- **Lost + real words (Items; same 2.0.0)**: LOST (`FarlandsDread.displace`, `farlands-dread.displace:` chance 0.05 every 5 min
  per player in the Farlands, 40-150 blocks, +8 insanity; never riding / gliding / sleeping / in combat = `riptideLock.inCombat`):
  Darkness + Blindness, a second later teleported to open ground elsewhere in the Farlands, "...where am I?". Admin `/farlands
  lost [player]`. REAL WORDS (`Insanity.onChat` keeps the last 200 chat lines, async-safe; `fakeChat` half the time replays a
  real player's real message as chat, a whisper, or a broken lowercase echo; your own words come back under someone else's name).
  Tested (`far/FarTest`: moved 85 blocks).
- **The Submersible overhaul, the World Block, no bounties, no legendary recipes (Deep, Items, LimboBlackMarket, Index; same 2.0.0)**:
  SUBMERSIBLE (`Deep/Submersible.java` rewritten): its displays had the placing player's yaw ON TOP of the pose (the model faced
  the wrong way when turning): now spawned with no rotation and reset to 0 (old subs fixed on load). The vehicle is a tiny invisible
  small stand (an invisible armor stand can't be punched at all, and it was hard to click), so an INTERACTION box the size of the hull
  (tag `faultline_submersible_box`, non-persistent, remade on load, hidden from the rider) takes the clicks (PlayerInteractEntityEvent +
  AtEntity, deduped) and punches (PrePlayerAttackEntityEvent). Collision checks the real hull (`CENTER` 1.4 over the stand's feet, `HALF_W`/
  `HALF_H` 1.05, 3x3x3 points + nose/tail along the heading: `ends`), blocks with `solid()` = !isPassable; unloaded chunks are walls (it
  used to load them). Driving: the hull TURNS toward your view at `turn-rate` 7 deg/tick (it never snaps), momentum (`acceleration`
  0.12), S brakes then reverses, banks into turns (roll), bobs at the surface, holds depth when let go, drops when out of the water;
  ramming faster than `ram-speed` 0.4 dents the hull (`ram-damage` 12 x the excess). F = SONAR (`sonar-radius` 48, `sonar-cooldown-
  seconds` 12: a ring + every creature marked in red / aqua dust for the rider only, a count and the nearest threat). Q = headlight on/off
  (stand PDC `sub_lamp`; its LIGHT block is recorded in `sub_light` and put back to water on load after a crash; never overwrites another
  LIGHT). Sneak + right-click from outside = CARGO HOLD (27 slots, stand PDC `sub_cargo` bytes, saved on every click; owner only unless
  `owner-only-cargo: false`); picked up = the cargo goes in the item (and comes back when placed), imploding spills it. Climbing out puts
  you on top of / beside the hull (`onDismount`, a tick later). HUD every 5 ticks: hull bar, y, speed, heading, sonar, light. Tested
  (scratch `sub/SubTest`, with an EntityMock patched by ByteBuddy to teleport with passengers: `sub/tp/TpPatch.java`).
  WORLD BLOCK (`Items/WorldBlock.java`, data `world_blocks.yml`, perm `items.worldblock` op, ONLY from /adminmenu slot 18): a LODESTONE
  item (PDC `faultlineitems:world_block`). Holding it: right-click a block = pos 1, left-click = pos 2 (never breaks it) -> a cuboid
  area `areaN` + the settings menu: music (Faultline `FAULTLINE` list incl. the new `faultline:world.festive` = the owner's Fortnite
  Festive Lobby track, cut to start at 0:23 (108.8 s) in FaultlineDeepMusic.zip `sounds/world/festive.ogg`, category record; or vanilla
  discs `VANILLA`; or none), loop on/off, pitch 0.5-2.0 (left +0.1 / right -0.1 / shift = 1.0; the loop length is divided by it),
  building & griefing (default OFF), PvP (default on), entering (anyone / admins only: others are stopped at the edge (PlayerMoveEvent,
  PlayerTeleportEvent) and put out at their last spot outside if inside), lighting -2..2 (dark = the player's own sky at 18000, very dark
  + ambient Darkness; bright = noon, very bright + Night Vision), weather normal / clear / rain (player weather DOWNFALL + falling water
  drops so it rains even in deserts) / snow (clear sky + snowflake particles), all only for people inside. DONE = the World Block in hand
  becomes bound to the area (PDC `world_block_area`); the area is OFF until that block is PLACED inside it (outside = refused).
  Right-click the placed block = the menu; sneak + break it (admin) = the area is deleted (or the menu's shift-click Delete). Griefing off:
  breaking, placing, buckets, containers / anvils / jukeboxes / pots / signs / lecterns..., fire, world-changing items (flint, bone meal,
  spawn eggs, boats, hoes / axes / shovels...), hurting non-hostile mobs / villagers / frames / stands, leads / name tags / buckets on
  mobs, villagers into vehicles, explosions, burning, flow from outside, pistons across the edge and mob griefing. Admins in CREATIVE
  ignore the rules (`bypass`); admins always may enter. The music only plays once the new FaultlineDeepMusic.zip is on `main`.
  Tested (scratch `wb/WbTest`). BOUNTIES REMOVED (LimboBlackMarket `Bounties`: `enabled()` is always false; every staked head moves to
  `pending` on start and is handed back on join, `/bounty claim` for the rest; the help line and the Index's Bounty Hunter / Headhunter
  achievements are gone). LEGENDARY WEAPONS can't be crafted any more (`Legendary.addRecipes` only removes the old recipe keys; they come
  from /adminmenu or `/legendary give`; Index text updated).
- **Audit of the above (same 2.0.0)**: World Block: it only takes away Darkness / Night Vision IT gave (`gaveDark`/`gaveNv`;
  1.x code re-added the Darkness every 2 s = its fade restarting, and leaving an area in the Abyss would have stripped the Abyss's own
  dark); the sky / weather are re-applied every 2 s (leaving the Farlands resets them); mob griefing only stops monsters (villagers kept
  farming, sheep eating grass); also protected: boats and minecarts (VehicleDamage / VehicleDestroy), boats / carts / armor stands /
  crystals put down (EntityPlaceEvent), repeaters, comparators, note blocks, campfires, beehives, berry bushes, glow berries, hoppers
  outside pulling from chests inside (InventoryMoveItemEvent); PvP off also stops thrown splash / lingering potions on other players.
  Submersible: a hull already overlapping a block (one placed into it, or its nose swung into a wall while turning) can move out again
  (it froze for good); a parked sub sends no pose / box packets (its tilt fades to exactly 0). Bounties: tab completion is only `claim`.
- **World Block full height + Bedrock height check (Items, same 2.0.0)**: every World Block area now covers its whole world's height
  (`Area.in` ignores y; `fullHeight()` sets y1/y2 to the world's min / max on creation and load), so the music, weather, lighting and
  rules reach the build limit. BEDROCK ABOVE Y 320 is Geyser's job (read from Geyser's source, `GeyserSession.connect`): since #5002
  (2024-10) it sends a DimensionDataPacket extending Bedrock's overworld to the Java overworld type's height, clamped to -512..512, and
  translates chunks to that height (the definition names Geyser's INTEGRATED PACK since 2026-08). Nothing a plugin can do past that.
  `/bedrockcheck` now reports each NORMAL world's height on the server (<= 320 = the datapack's height isn't loaded there), whether the
  installed Geyser has the tall-overworld code (reflection: `GeyserSession.bedrockOverworldDimension`; missing = update Geyser), and
  warns when Geyser's `enable-integrated-pack` is false. The world's height is unchanged (592: y -64..527).
- **World Block volume (Items, same 2.0.0)**: menu slot 22 = music VOLUME 0.2-2.0 (left +0.1, right -0.1, shift = 1.0; saved as
  `volume`), passed to `playSound` like /playsound's volume; changing it restarts the song. As in the game, above 1.0 isn't louder
  (the music is attached to the listener), it only carries further. Tested (scratch `wb/WbTest`).
- **THE BROKEN LANDS, Farlands rain, Special Guests, World Block snow (World, Items, Raids, Kingdoms; same 2.0.0)**:
  `World/Broken.java` (pure, seed-independent): five FLAT, broken biomes as wedges of the Farlands ring from 5000 (Chebyshev, a
  wobbling edge, the walls come down over `BLEND` 260) to the border: `CENTERS` 54/126/198/270/342 degrees (atan2(z, x)), `HALF`
  24 each side (the Rim Citadel at 90 sits in a gap; between the wedges the old walls + Rim villages / lighthouses / glitch patches
  carry on; `RimGen.usable` and `FarGen.feature` skip broken ground). MISSING CHUNKS (biome `faultline:missing_chunks`): flat grass
  where 1 chunk in 8 is gone to the bedrock, 1 in 16 floats over its own hole, the rest shifted +-9 or in the wrong biome's ground,
  bedrock seams; MISSING TEXTURE WASTES (`missing_texture`): 2x2 magenta / black concrete checker, floating checker cubes; THE SMEAR
  (`the_smear`): every z row a streak of one block for `SMEAR_SEAM` 176 blocks of x, heights a function of z, sheer seams with bedrock;
  THE UPSIDE DOWN (`upside_down`): blackstone / basalt floor with lava pools under an upside-down land at SEA+58 (grass on its
  UNDERSIDE, dirt, stone, glowstone, dripstone, persistent-leaf trees hanging down, holes); THE DEBUG FIELDS (`debug_fields`): superflat
  with 64-block fields of floating blocks on a 2-block grid (`DEBUG_BLOCKS`: wool, concrete, terracotta, glass, planks, logs, bricks,
  stones... never ores / valuables / gravity blocks). `Terrain.column` = `Broken.blend(walls)`; `B.farlands()` = the Farlands family
  (Life: mobs don't burn, Farlands spawn waves); `Rim` titles on entry. Datapack: 5 biomes from plains (`broken()` in
  world_datapack.py: temperature 0.9 = rain at every height, Farlands mobs, no flowers / grass), in `is_overworld`. Items
  `Farlands.BIOMES` and Raids `Elites.farlands(key)` count them as the Farlands (music, insanity, Elites, rain...). Previews:
  `tools/world_preview/WorldPreview` (colours for concrete / wool / glass added). Only NEW chunks: the owner flew to ~8000 already.
  FARLANDS SNOW: the datapack's farlands biome is warm (0.9), so snow = chunks SAVED with the vanilla fallback biome (windswept
  hills, cold) when the datapack wasn't loaded. `Life.fixFarlandsBiome` (every chunk load, one biome read when fine): a Farlands chunk
  whose biome isn't faultline:* gets every 4x4x4 cell set to the generator's biome and is re-sent (`refreshChunk` a tick later).
  Backup: Items' `spookyTick` sees the block temperature at the player < 0.15 = clear sky for them + rain drawn with particles + the
  rain sound (`fakeRain`). SPECIAL GUESTS (Kingdoms): `/factions guest <player> [on|off]` (no args = list) or `/factions set <player>
  guest` (setting a faction ends it): `Member.guest` (saved `guest: true`), in no faction, manual (Discord sync leaves them), head tag
  + tab "Special Guest" (`display.guest-name` / `guest-color` LIGHT_PURPLE, bold), `blocked()`: nobody can hurt them and they can't hurt
  players (`guest.pvp-protected` true). `FaultlineKingdoms.isGuest(uuid)` for other plugins. Tested (scratch `guest/GTest`).
  WORLD BLOCK: menu slot 33 "Snow on the ground" (`no-snow`): BlockFormEvent / EntityBlockFormEvent making SNOW or POWDER_SNOW in the
  area cancelled; switching it on clears the snow on top of the ground in the area's loaded chunks (4 chunks a tick).
- **Resetting the Farlands (World, same 2.0.0)**: Paper can't regenerate chunks in a running server, so `/fworld resetfarlands`
  (`faultlineworld.admin` / console) shows how many region files are WHOLLY in the Farlands (nearest point >= `RESET_FROM` 3360 from
  0,0; audited: 3420 since the Farlands' edge wobbles +-70 with a 100-block blend; `from <blocks>` for further out only), `confirm` writes `plugins/FaultlineWorld/reset-farlands.txt`, `cancel` removes it. On the
  next start `FaultlineWorld.resetFarlandsIfAsked()` (onEnable at STARTUP, before the main world opens) MOVES those r.X.Z.mca files
  from <world>/region, /entities and /poi to <world>/farlands_backup_<time>/ (same disk, nothing deleted), so the chunks generate fresh
  (the Broken Lands, the right biomes, no snow). It waits a restart while the new datapack isn't loaded yet (`faultline:missing_chunks`
  missing): chunks made then would save the fallback biome again. It refuses while the main world is open (`Bukkit.getWorld(level)` != null)
  or there's no level.dat / region folder. Regions that also hold inner land stay. Checked (scratch `rst/ResetCheck`): of a 20000 x 20000
  world's 1764 region files 1600 move, 164 stay; all 33 landmarks (spawn, pyramids, holes, faction sites, cores, sky islands; furthest
  2797 out) are in kept regions; every column of the moved regions near the edge is Farlands on 5 seeds; nothing under 3420 moves.
- **The Submersible, round 2 (Deep, Items config hash, FaultlineSMP.zip, FaultlineDeep.mcpack; same 2.0.0)**: the model is rebuilt
  (`tools/deep_assets.py submersible()`, 134 boxes, ppb 24: a longer riveted hull with dark bands, a glass bow dome in steel ribs +
  headlight, a conning tower (hatch with a wheel, handrail, periscope, antenna with a red beacon), 3 glowing portholes a side, side
  thruster pods (red / green running lights, blue nozzles), twin floodlights, folded manipulator arms with claws, rusty ballast
  tanks, skids, side ladder, cross tail fins, a DUCTED prop (bone pivot now -1.44: DeepParts)). FOUR SEATS (`Submersible.SEAT`,
  blocks in the hull's frame: pilot {1.45, 0} under the dome, {0.1, +-0.55}, rear {-1.15, 0}): each an invisible non-persistent
  MARKER stand (tag `faultline_submersible_seat`, `bySeat` map) moved with the hull (`seatLoc`, `submersible.seat-y` 0.43 = eyes at the
  hull's middle; RETAIN_PASSENGERS, only when it moved); seat 0 drives (`rider()`; someone riding the stand itself from before still
  counts), the rest ride along (air, Water Breathing, their own HUD; F sonar works for anyone, Q light only the pilot); clicking fills
  the first free seat, "It's full (4 seats)". THE POV: riders don't see the hull (body, prop, click boxes hidden for them) but a COCKPIT
  (`submersible_cockpit()` in deep_assets.py, Java only, `faultline:deep/submersible_cockpit`, origin = the rider's eye: window frame +
  mullion, slanted dashboard with glowing screens, a sonar ring, a joystick, side walls with portholes and gauges, ceiling lamp and
  pipes): one ItemDisplay per seat, `setVisibleByDefault(false)`, shown only to its rider, teleported to their eye each tick with the
  hull's yaw / pitch / roll (`cockpit-scale` 1). `submersible.cockpit` auto (default) = only once FaultlineItems' `packHas` sees the
  model in the pack players download (else a missing-texture cube on their face), on / off. Three click boxes along the 5-block hull
  (`BOX_AT` -1.75 / 0 / 1.6), `HALF_W` 1.2, nose / tail checks at +2.35 / -2.85. Implosion hurts everyone aboard. FaultlineSMP.zip
  24.1 MiB (only the sub's 8 files replaced; deep_assets.py is deterministic: everything else came out byte-identical), new hash in
  Items' config. Tested (scratch `sub/SubTest`: 2 riders, own cockpits, hull hidden / shown, seats follow). FIRST PERSON: the hull (body,
  prop, click boxes, the Bedrock stand) is hidden from its riders ALWAYS (`submersible.hide-hull-for-riders` true), not only when the
  cockpit is on: with the pack not yet on main the cockpit stays off and riders had the hull's walls round their face again.
- **BedrockSimpleVoicechat 1.0.0 (new plugin, `plugins/BedrockSimpleVoicechat`, built by `tools/build_bedrockvc.sh <voicechat-bukkit jar>`
  into `release/BedrockSimpleVoicechat.jar`; a SEPARATE jar, `depend: [voicechat]`)**: Bedrock can't run the mod, so a player
  types `/vc`, scans the QR MAP put in their hand with a phone camera (works off a TV for consoles / the Switch), or opens the
  link and types the 6-digit code, and the web page is their microphone + headset. Server side (`BedrockVoice`): registered
  through Simple Voice Chat's `BukkitVoicechatService` (`VoiceBridge`, the API from `VoicechatServerStartedEvent`); per player a
  `Session`: `api.createAudioSender(connection)` + `registerAudioSender` (only works for players WITHOUT the mod) carries their
  voice exactly like the mod's mic (proximity, whisper, groups, the speaking icon), `playerAudioListenerBuilder` gets every
  packet the server would send their client (SVC calls the listener BEFORE its disconnected check), `connection.setConnected(true)`
  shows them as connected (SVC allows that for non-mod players; a null client connection is skipped), deafen = `setDisabled`.
  Downlink: per stream (channel id) an Opus decoder + 40 ms jitter buffer, gains from positions (distance fade from the
  packet's distance, `audio.falloff`; left/right from the listener's yaw, `audio.stereo`; static/group = centred), mixed every
  20 ms on a mixer thread (`Session.mixTick`), soft-limited, down to `audio.sample-rate` 24000 and mu-law (or pcm16) stereo,
  dropped when the socket has 24 KB queued. Uplink: 20 ms frames from the page -> 48 kHz (linear) -> `createEncoder(VOIP)` ->
  `AudioSender.send`; `{"t":"end"}` = `reset()`. Positions are cached on the main thread every 2 ticks (`trackPositions`; other
  entities looked up on demand). `WebServer` = our own HTTP(S) + WebSocket server (no libraries; thread per connection, a writer
  thread + queue per socket, 120 requests/min per IP, path whitelist). `Tls`: phones only allow the mic on https: `web.tls.mode`
  auto (a self-signed RSA cert built in pure Java DER, `selfsigned.p12`, remade when the host changes: the first visit shows
  "not private" -> Advanced -> Proceed), pem (fullchain + PKCS8/PKCS1 key), pkcs12, off (behind a tunnel; `web.public-url`).
  Link host: `web.public-url` > `public-host` > server-ip > the detected public IP. Pairing: a link token (in the URL fragment)
  or code, single use, `link-minutes` 15, code tries 10 per 10 min per IP; then a DEVICE KEY (SHA-256 hashed in `devices.yml`,
  5 per player) so the page reconnects by itself; `/vc forget` unlinks. `QrCode` = own encoder (Nayuki's algorithm, MIT);
  ONE map id for everyone (`data.yml map-id`) with a contextual renderer drawing each viewer's own link; the map is taken when
  they connect / quit and can't be dropped. Page (`resources/web`: index.html, app.js, worklet.js AudioWorklet): code entry,
  "Join" tap (browsers need a gesture), voice activation with a threshold + pre-roll + 400 ms hangover or push-to-talk (button /
  Space), mute / deafen / whisper, a level meter, Nearby list (talking glow, per-person volume, Bedrock / no-voice tags), groups
  (join with password: checked through `GroupImpl.group.getPassword()` by reflection; create normal/open/isolated; leave),
  settings (sensitivity, mic gain, mic picker, noise suppression / echo cancel / AGC, output volume, quality 16/24/48 kHz, keep
  screen on = Wake Lock, unlink), playback jitter buffer with drift correction, auto-reconnect. In game: chat link + code, a
  Bedrock form, action bar of who's talking (Bedrock can't see the mod's icons), join hint for Bedrock. Floodgate's device OS
  picks the console wording. OPEN TCP `web.port` 24455 in the firewall. Tested: scratch `bvc/e2e/E2E.java` (MockBukkit + a fake
  SVC API by Proxy: 31 checks: https page, /vc link + QR map, wrong code, welcome + device key, attached, mic frames through
  (600 Hz tone within 629/8000), reset, Bob 6 blocks to the right heard 7x louder in the right ear, talk + nearby, deafen,
  reconnect by device, quit detaches) and `brun.sh` (real Chromium with a fake mic: code entry, talking, 54 ms buffer, 0 gaps,
  415 mic frames into SVC, reload reconnects). QR: scratch `bvc/qt` (zxing decodes 50/50 codes and the 128-px map at IP /
  domain / IPv6 lengths). Not tested against the real Simple Voice Chat server or a real phone / console.
- **BedrockSimpleVoicechat audit (same 1.0.0)**: a page message with a missing / wrong-typed field (`on`, `v`, `rate`)
  threw on the socket thread and dropped that player's voice: `handle` / `authenticate` are guarded (`bool()`, finite checks,
  per-person volumes capped at 500 entries). Reconnecting while still hooked in now sets deafen in Simple Voice Chat too
  (`setDeafened` on the main thread; it only changed our flag). A failed hook-in re-sends its status only when the reason
  changes (`Session.lastStatus`: it spammed the page every second). No `Bukkit.getOfflinePlayer` on the socket thread (names
  from online players / `devices.yml names.<uuid>`). A devices.yml that won't parse is kept as `devices.yml.broken-<ms>` instead
  of being saved over empty. No public address found = a console warning to set `web.public-host`. Page: a second Join tap
  never opens a second audio engine / mic; `connect()` clears the "stop for good" flag (linking again after Unlink works).
- **BedrockSimpleVoicechat: real HTTPS (Let's Encrypt, same 1.0.0)**: `Acme.java` = a small ACME (RFC 8555) client: RSA account key
  (`letsencrypt/account.key`), RS256 JWS, newAccount / newOrder, HTTP-01 answered by a JDK `HttpServer` on
  `web.tls.letsencrypt.challenge-port` 80 only while Let's Encrypt checks, a PKCS#10 CSR built in DER (`Acme.csr`, Tls's DER helpers),
  saves `letsencrypt/fullchain.pem`, `privkey.pem`, `domain.txt`. `web.tls.mode: auto` (default) now uses it when the host is a
  DOMAIN (`Acme.certifiable`: not an IP / localhost) and `web.tls.letsencrypt.enabled`; any failure = the old self-signed cert +
  a console line saying why, and at most one try an hour per host (`letsencrypt/last-fail.txt`: LE allows 5 failed checks an
  hour). Renewal: every 12 h a cert with < 30 days left is renewed and the page restarts (`restartWeb`; pages reconnect by
  themselves). `/vc reload` now restarts the page too; `/vc status` shows the Let's Encrypt line. Needs TCP 80 open and the
  domain's A record on the server (mc.faultlinesmp.com -> 212.192.28.68). Tested against Pebble (Let's Encrypt's own test CA,
  scratch `peb/LeTest`: real HTTP-01 validation, cert for voice.test verified by curl against Pebble's root, reused on restart;
  the backoff after a failure) + `bvc/run.sh` 31/31.
- **BedrockSimpleVoicechat security pass (same 1.0.0)**: WebServer: per-address connection cap `MAX_PER_IP` 16 (+ `MAX_OPEN` 400),
  checked at accept BEFORE the TLS handshake; the request head must arrive within 10 s / 16 KB (slowloris); strict request line;
  STRIKES (`strike(ip, points, why)`: floods, bad requests, file probing, wrong codes 3, unknown device keys / links 2, wrong group
  passwords 2, bad frames 5-6) = 20 in 10 min -> the address is BLOCKED 15 min (dropped at accept, its sockets closed, logged
  "[Security]"); loopback / LAN never (`isLocal`). WebSocket: the Origin must be the page itself (Host header or `publicUrl`;
  `security.allow-no-origin` false) = no cross-site socket hijacking; client frames must be masked, RSV bits 0, frames <= 64 KB,
  texts <= 8 KB, control frames <= 125 B, <= 200 frames / 30 texts a second, else dropped + strikes. Headers: strict CSP
  (script-src 'self', no inline JS: app.js's avatar fallback is a capture-phase error listener now; img-src self/data/mc-heads.net;
  frame-ancestors 'none'), X-Frame-Options DENY, nosniff, no-referrer, COOP/CORP same-origin, Permissions-Policy, Cache-Control
  no-store, HSTS only with a trusted cert (`realCertificate()`: Let's Encrypt / pem / pkcs12; never self-signed or "Proceed" breaks).
  Auth: tokens / codes / group passwords compared in constant time (`same`), lengths checked; 100 wrong codes server-wide in 10
  min pauses TYPED codes (QR links keep working); group passwords 5 wrong a minute per page, group creation once every 10 s,
  names / user agents scrubbed of control chars and colour codes (`clean`). `/vc status` shows blocked addresses, `/vc unban`.
  Tested: `bvc/run.sh` 44/44 (headers, traversal, foreign / missing Origin refused, frame flood, oversized message, 7 wrong codes
  = blocked, localhost never, constant-time compare, console injection) + `brun.sh` (real Chromium under the CSP: talks, 0 gaps).
- **The mace limit is enforced (Items, same 2.0.0)**: the live server had 8/5 registered (old maces from before the limit
  were registered when first seen, and only CRAFTING was refused at the limit). `MaceLimit.sweep` now runs EVERY SECOND:
  `trimToMax()` = while more are registered than `max`, the NEWEST registered (the list keeps registration order) is revoked =
  deleted wherever it turns up (sweep, join, pickups), broadcast "N extra maces over the limit were deleted"; `extra()` = a
  mace in a survival player's inventory / cursor that isn't a registered one (no id, an unknown id, or a second copy of an
  id) while the limit is full is deleted on the spot ("All 5 maces already exist"), logged "[MaceLimit] deleted"; picking up
  such a mace while full deletes it too. Creative / spectator are left alone. Tested (scratch `ml2/Ml2`: 8 -> 5, oldest kept,
  8th deleted, untagged + copied maces deleted while full, creative kept, a freed place lets a new one register).
- **The in-game voice menu (BedrockSimpleVoicechat, same 1.0.0)**: `/vc` now opens a menu like the mod's own V screen
  (`VoiceMenu.java`; `ingame.menu: false` = the old straight-to-the-link `/vc`; the link is `/vc link`). JAVA players without
  the mod get chest menus (`VoiceMenu.Holder`, drag guard; main 45 slots: status head, mic 19, deafen 21, talking names 23, mic
  test 25, group 29, volumes 31, settings 33, another device 39, close 41; not connected = a Connect button at 22), SETTINGS
  (rows 0-2 = sliders: label, 7 bars to click, a fine arrow left +/right -/shift default: voice chat volume 0-200%, mic
  amplification 0-300%, voice activation threshold -80..0 dB; 27 activation, 29 noise suppression, 30 echo cancellation, 31 auto
  gain, 32 whisper, 33 quality, 35 mic test, 53 shift = unlink), ADJUST VOLUMES (player heads, left +10 / right -10 / shift
  100% / Q 0%, pages of 45) and GROUPS (join; a password or a new group's name is typed in chat: `prompts`, AsyncPlayerChatEvent
  LOWEST cancelled; create screen with name / password / type). BEDROCK players (PC, phones, Xbox, PlayStation, Switch) get
  native forms: `BedrockForms.menu(..., images, ...)` (buttons with Bedrock's own textures, player heads from mc-heads.net) and
  `BedrockForms.custom(..., List<Part>, ...)` (labels, sliders, toggles, dropdowns, text boxes; answers read with
  `CustomFormResponse.valueAt(i)`). Settings live on the `Session` (`micGain`, `threshold`, `activation` 0 voice / 1 push to talk
  on the page / 2 HOLD SNEAK IN GAME, `ns`, `ec`, `agc`, `quality`, `micTest`, `hideIcons`, `whisper`): the page reports its
  settings in `auth.cfg` and `{"t":"cfg"}`, the menu pushes changes with `{"t":"settings"}` / `{"t":"vol"}` (`pushSettings`,
  `pushVolume`) and the page applies + remembers them (reopens the mic for ns/ec/agc, reconnects for quality). Sneak to talk:
  the page sends all the time (`always`) and `Session.mic` drops frames while they aren't sneaking (`sneaking`, from
  `trackPositions`). Mic test: the worklet plays the mic back (`test`, `mon`) and the server drops it (nobody else hears).
  `groupOp(...)` = group join / leave / create shared by the page and the menus (returns the error). THE PAGE IS STILL THE
  MICROPHONE + SPEAKER: Bedrock clients can't send voice to a Java server; the menus replace everything else. Tested: scratch
  `bvc/menu/MenuTest.java` (47 checks: every Java screen by click events, real Cumulus 2 form JSON + answers through a fake
  FloodgateApi, sneak gating, mic test, volumes, groups with chat prompts and passwords), `bvc/run.sh` 44/44, `brun.sh`.
  Previews: `tools/previews/voice_menu_java.png`, `voice_menu_bedrock.png` (scratch `vcprev/render.py`).
- **No nausea, Farlands nerf, fewer mobs (Items, same 2.0.0)**: `MobThrottle.onNausea` (HIGHEST): any Nausea a PLUGIN gives a
  player (cause PLUGIN: every plugin's bosses, mobs, Farlands, Deep, World) is refused (`no-nausea` true); vanilla's (pufferfish)
  stays. `Items/FarNerf.java`: one table of Farlands values (old default -> new) read by every Farlands `cfg()` helper (Insanity,
  FarlandsDread, OuterRim, FarlandsNight, Farlands) and MobThrottle, so a server config still holding the old default gets the new
  one: insanity rise 0.6 -> 0.3 / fall 1.5 -> 2.5 / damage 2 -> 1 every 30 s; Stillness 5% -> 2%, Chunk Rot 6 -> 3%, Long Night
  2 -> 1% (cap 5, insanity 0.2/s), Echo Storm / Faceless 3 -> 1.5% (Faceless hits 5), Lost 5 -> 2%, bed wake 35 -> 20%; Rim depth
  +60/+40% -> +30/+20%, static storms 15 -> 6%, fake players 8 -> 4%, sieges 6 -> 3%; Blood Rain 8 -> 4% (+30/+15%); collapses
  4 -> 2%; Farlands mobs +25 -> +15%, crawlers 30 -> 15% (max 2 near, drop 6), ghasts 25 -> 12% (max 1). MOB SPAWNS: `mob-spawning.reduce`
  0.5 -> 0.65 everywhere (an old 0.5 reads as 0.65) + `farlands-reduce` 0.5 more of what's left in the Farlands (~82% cut there).
  Tested (scratch `nau/NTest`).
- **World Block: no monsters, admin-only block, music fades (Items, same 2.0.0)**: menu slot 31 "Hostile mobs" (`Area.noMobs`,
  saved `no-mobs`, default OFF = blocked, old areas too): any `Enemy` spawn inside an area is cancelled whatever the reason except
  SPAWNER_EGG / COMMAND (an admin's egg or /summon); animals spawn as normal; every 2 s monsters within 48 of a player inside it are
  removed (`clearMobsNear`, no world scans; switching it on clears the area's loaded chunks); never named mobs, faultline-tagged
  mobs or anything over 200 base health (bosses). THE PLACED BLOCK: every click on it (either hand, right or left) from a non-admin
  is cancelled at LOWEST ("Only admins can use the World Block."), no cracks (BlockDamageEvent). MUSIC FADE
  (`world-block.fade-seconds` 3, 0 = cut): the song plays from an invisible marker armor stand only that player sees (tag
  `faultline_wb_emitter`, non-persistent; `Player#playSound(Entity, ...)` 2 ticks after it spawns so the client knows it) held over
  their head; it starts ~16 blocks up (game sounds fade linearly over 16 x max(1, volume) blocks) and eases down = fade in; walking
  out it eases back up and is then removed + stopSound = fade out; walking back in brings it down again. `fadeTick` every tick;
  another world / quit / settings change = cut at once. Bedrock players get the old straight on / off. Tested (scratch `wb/WbTest`).
- **The Stone Golem overhaul (Bosses, Index, Items pack hash, FaultlineSMP.zip, FaultlineWild.mcpack; same 2.0.0)**: NEW MODEL
  (`tools/wild_assets.py golem()` + `gstone` painter: chiselled mossy stone, amber core behind cracked chest plates, a mossy boulder
  back with vines / glow berries / mushrooms, amethyst on shoulders / head / forearms) in 7 jointed parts, each origin = its joint:
  `golem_body` (hip), `golem_head` (neck), `golem_jaw` (hinge), `golem_arm` (shoulder -> elbow at y -1.75), `golem_forearm` (elbow ->
  fist), `golem_leg` (hip -> knee at -1.2), `golem_shin` (knee -> sole at -1.1). The 3 new parts are `GOLEM_EXTRA`, appended at the
  END of `ALL_PARTS` so no other part's texture seed moves (the tool is deterministic: only golem files change). THE RIG
  (`StoneGolem.place`): hip -> waist twist -> chest (`chestQ`) -> neck / head / jaw and shoulders -> elbows; the legs hang from the
  pelvis (doesn't lean) and are SOLVED (two-bone, law of cosines) so the feet stay under it as it crouches (`DROP`). 18 joints
  (`DROP .. STANCE`), each on its own spring (`K`/`D`: planted legs, heavy lagging arms, the head last); moves set targets and a
  `snap` multiplier for strikes. Walk cycle with bob lowest at footfalls, hip roll, counter-twist, arms a beat late, footstep thuds
  on the beat; idle beats (look round, shoulder roll, flex, huff); a wake-up out of the floor; flinch; staged death (stagger, knees,
  topple, crumble). MOVES (picked by range, never the same twice in a row; `wild.golem.moves.<key>`): punch 6 (alternating arms,
  short cooldown), sweep 8 (backhand arc, side knockback), ground-pound 10 + shockwave 7 (an expanding ring: grounded players are
  hit, jumping dodges: `shockwave()`), stomp 5 x2/3 (lifted leg, Slowness, jumpable), boulder 9 (torn from the floor, carried in the
  fist, leads its target, shatters into 3 chunks 4), crystal-spikes 7 (amethyst grows out of the floor; 3 lines from phase 2),
  rampage 9 (charge; ramming a wall = stunned `charge-stun-ticks` 50 + rubble; stunned it takes x`stunned-damage-taken` 1.35), grab
  (lift in the right fist, roar, slam 9 / phase 3 throw 6; `grab-break-share` 3% of its health in hits frees the player),
  phase 2 cave-in 7 (roar push + stalactites falling on 3 warned spots per player, 5 in phase 3) and Overgrowth, phase 3 core-pulse 7
  (three amber shockwaves) + `phase3-speed` x1.2. Iron-golem melee 6. BALANCE: every hit goes through vanilla armour (`p.damage`
  with the mob as source) x `bosses.damage-multiplier` 1.3 x difficulty (Hard 1.5): the biggest (pound / grab slam) ~19.5 raw on
  Hard = ~5 after full Protection II diamond, so a Prot II diamond player can beat it. Index text updated. Preview
  `tools/previews/golem_moves.png` (scratch `g3/G3.java` dumps each part's real display matrix from MockBukkit, `g3/render.py`
  draws them). Tested (scratch `g3/G3`: 11 parts, all 11 moves run + end, grab + break free, wall stun, death + cleanup).
- **Farlands reset fix (FaultlineWorld, same 2.0.0)**: `/fworld resetfarlands` found 0 region files on the live 26.x server:
  Minecraft 26.x keeps the Overworld in `<world>/dimensions/minecraft/overworld/{region,entities,poi}` like the other
  dimensions, and the reset only looked in `<world>/region` (on start it then said "no world" and dropped the marker).
  `FaultlineWorld.overworldDirs` checks both layouts; the backup keeps the same sub-path. The datapack wait also passes when the
  installed `datapacks/faultline_world.zip` already equals the jar's (`datapackReady`: it was installed on an earlier start). The
  command prints the folder it reads. RULE: never hard-code `<world>/region`.
  No region folder found = the marker is KEPT (it used to be deleted: one bad start lost the request) and every sub-folder is
  searched (`findRegionDirs`, skipping Nether / End / backups); the start logs which folders it reads.
- **The Ledger = our own CoreProtect (Index, same 2.0.0, `Index/Ledger.java`, `ledger:` config, perm `faultlineindex.ledger` op)**:
  the owner's CoreProtect v24.1 DISABLES ITSELF on Paper 26.3 ("Cannot execute command 'co' ... plugin is disabled"), so nothing was
  logged and a griefed base couldn't be rolled back. Logs (MONITOR, ignoreCancelled): block breaks (+ the other half of doors / beds /
  tall plants, + a container's contents as base64 `serializeItemsAsBytes`), places (new state read a tick later; multi-place),
  bucket empty / fill, flint-and-steel fire, fire burning (`#fire`), explosions (`#tnt (Player)` from TNTPrimed's source, `#creeper
  (target)`, `#<block>` for beds / anchors), mobs changing blocks (`#enderman`, `#wither`...; falling blocks skipped), and
  CONTAINER TAKE / PUT (snapshot on open, diff on close by `isSimilar`, whole stacks; records sit at a double chest's left half).
  Records = tab lines `t x y z action actor old new extra` (actions B broke, P placed, X exploded, F burned, E entity, - took, + put
  in) in `plugins/FaultlineIndex/ledger/<world>/<yyyy-MM-dd>.log`, one background thread writes AND reads (a lookup sees every
  earlier write), flushed every 2 s, older days gzipped, deleted after `keep-days` 30. COMMANDS `/ledger` (= `/co`, `/core`,
  `/coreprotect` while CoreProtect isn't enabled: `take-co-command` auto / true / false, rewritten in PlayerCommandPreprocessEvent /
  ServerCommandEvent at LOWEST): `i` inspector (left-click = that block's history, right-click a chest = its takes / put-ins, both
  halves of a double chest), `l u: t: r:<n|#global|#world> a:<block|+block|-block|container|+container|-container|explosion|burn|
  entity> b: e:` (paged, `/co l <page>`), `near` (r 5), `rollback` / `restore` (same filters, need t:, refuse everyone-everywhere;
  chunks loaded async + held by tickets, `blocks-per-tick` 4000, `max-blocks` 500000; a TNT'd / broken chest comes back WITH its
  contents, takes are given back, a chest being replaced is emptied first so nothing spills), `undo` (your last rollback / restore),
  `purge t:30d`, `status`. u: also matches `#tnt (Name)`. Not logged: liquid flow, pistons, hoppers, entities (frames, stands).
  Tested (scratch `led/LedTest`: 11 checks: breaks / lava / 15 diamonds taken in a lookup, rollback = wall + no lava + diamonds
  back, TNT'd chest back with its diamonds, undo, /co rewrite, inspector, day file; MockBukkit needs `hp/patched` getHolder(false)).
- **Staff logs fixed (Index, same 2.0.0)**: 2.0 only read `discord.logs-webhook-url`, so a server config that kept the staff
  webhook under the old `discord.webhook-url` (the 1.x one-channel setup) sent NOTHING, and the "logs URL is empty" warning only
  fired while the (removed) public channel was on, so nobody was told. The logs channel is now the first valid URL of
  `logs-webhook-url`, `webhook-url`, `suggestions-webhook-url` (`Discord.logsFrom`); an empty one warns in the console, to ops on
  join and in `/discord`; `/discord status` shows where the URL came from and Discord's last answer (`lastCode`); `/discord test`
  sends one message straight away and tells the sender Discord's answer (204 ok, 401/403/404 = webhook deleted / wrong, 0 = no
  connection). Tested (scratch `dc/DcTest`, a local HTTP server as the webhook).
- **The Toilet Raid is GONE (Items, Index; same 2.0.0)**: the owner asked. `ToiletRaid.java` is now only the shared reward
  runner (`ToiletRaid.rewards` + `ENCHANTS` + `PERM`, used by the nest Queen, the Chrome Runner, Farlands loot) and a cleanup:
  leftover `faultline_toilet*` entities are removed (startup + EntitiesLoadEvent), a Golden Plunger is deleted on use and on
  join, and `toilet_grief.yml` is healed once at startup (only where the spot is still air / liquid) and deleted. `/toiletraid`,
  the `toilet-raid:` config, the /itemsmenu and /adminmenu plunger, the 8 Index entries and the Flushed achievement are gone.
  Don't bring it back unless asked.
- **/fworld restorebase (FaultlineWorld, same 2.0.0, `World/BaseRestore.java`, `faultlineworld.admin` / console)**: puts the faction
  builds back the way the generator made them after griefing. `/fworld restorebase <mountain|jungle|ice|fibers|sky|all|<build>|
  <faction>core>` shows what it covers, `... confirm` runs it, `stop` stops it. Only the builds' own cells: for ruined castles /
  bases / SEABED builds every schematic column from its lowest to its highest block (rooms included = player blocks in them
  removed, holes filled) + the carved doorway (`Sites.ENTRANCES`); for statues only their own blocks; for a shrine its 31x31 box
  from `coreBase - 2` to `+26`. Land round them never changes. Uses `Redraw.chunk` (split out of `Rim.redraw`: each chunk is
  generated again into memory, differing blocks the `Keep` allows are set; existing block entities stay with their items; a
  block entity it PLACES gets `Life.fillOne` = fresh loot / spawner mob). 25 ms of chunks a tick; players left inside a wall are
  lifted to the first open spot above. Needs a restart to install (FaultlineWorld isn't reloaded by /faultline reload). Not run
  on a real world here (FaultlineWorld can't load in MockBukkit); compiled on 1.21.11.
- **/fworld regen (FaultlineWorld, same 2.0.0, `World/Regen.java`)**: the owner's Broken Lands still showed the old snowy
  walls after `/fworld resetfarlands` (cause unknown without the console: the reset only records its result now, in
  `plugins/FaultlineWorld/reset-farlands-last.txt`, shown by `/fworld resetfarlands` with "A reset is WAITING" and whether the
  datapack biomes are loaded). `/fworld regen [radius 16-256, default 96] [confirm]` (stop) rebuilds the Farlands round the admin
  IN PLACE, no restart: `Redraw.chunk` with keep = within the radius and a Farlands column (`farlands >= 0.5`, cached per
  column), then `Life.fixFarlandsBiome(ch, true)` sets the generator's biome (no snow; needs the datapack loaded) and placed
  chests / spawners get `Life.fillOne`. Containers already there stay. Players left in blocks are put on top. Tested in MockBukkit
  (scratch `bk/RgCheck`: a stone-filled chunk at 5086,7000 redrawn to the generator's surface 223).
- **Kits vanished (Index, same 2.0.0)**: a kit plugin hands out the SAME stored items again and again; a kit made from items that
  had been in someone's inventory carries DupeGuard's serial (`faultlineindex:uid`), so every kit copy looked like a dupe and was
  deleted (+ kick). `DupeGuard.kitCommand` (PlayerCommandPreprocessEvent / ServerCommandEvent MONITOR): a command whose label is in
  `dupe-guard.kit-commands` (kit, ekit, give, cmi, playerkits... with or without a namespace) gives the sender and every online player
  named in it (`@a` / `*` = everyone) `kit-grace-seconds` 15 in `kitGrace`, during which `copy()` re-serials their copy instead of
  deleting it. A kit handed out by a GUI click / on first join with no command isn't covered (add that plugin's command, or give the
  kit maker the exempt perm only while making it). Tested (scratch `kit/KitTest`: /kit and console kit copies kept with own serials,
  a copy with no kit command still deleted).
- **Unlimited maces (Items, same 2.0.0)**: `/macelimit give [player]` (`items.macelimit`) = a MACE with item PDC
  `faultlineitems:mace_free` + lore "Doesn't count toward the mace limit": `MaceLimit.unlimited(it)` makes `idOf` null, so it's
  never registered, never counted, never deleted by the sweep / `extra()` / pickups while the limit is full. `/macelimit take
  <player>` still deletes it; MaceRules (inventory only) and MaceEnchants still apply. Tested (scratch `ml2/Ml2`).
- **Queens vanishing (Items, same 2.0.0)**: the 2.0 "wild queen burrows back underground" rule (open sky, no SURVIVAL player within
  20 for 20 s) also hit queens from the egg, `/queenspider spawn` and /itemsmenu: an admin watching in creative didn't count,
  so she vanished 20 s after being put down. Now only a queen that spawned on her own (`Queen.natural`, set in `onSpawn`)
  burrows, never once a player has hit her (`fighters`), and any non-spectator player within 20 holds her (`anyoneNear`).
  Tested (scratch `nest/d7/BurrowTest`).
- **Elytras stay in your inventory (Items, same 2.0.0, `MaceRules`, `elytra.inventory-only` true)**: the maces' inventory-only
  rules now cover every ELYTRA item too (hang gliders included): no ender chest, chests / barrels / shulkers / hoppers / crafters,
  chest minecarts / boats / donkeys, the /backpack, bundles, item frames, armor stands, pots, shelves; hoppers and mobs can't pick
  one up. `locked(it)` / `guardOn()` / `lockedIn(top, it)`: for elytras only REAL storage + the backpack count (plugin menus like
  the Wardrobe or the Upgraded Grindstone are fine; maces keep the old any-non-workstation rule). Elytras already in ender chests /
  shulker items / bundles go back to the inventory (the 5 s `unbundle`, join). Wearing, dropping and anvils work. Creative and
  `faultline.mace.bypass` skip it. Tested (scratch `ely/ElyTest`).
- **Tab prefixes come back (Kingdoms, same 2.0.0)**: another plugin (PvPManager's combat tag colours the tab name red, then sets
  the PLAIN name back when it ends) wiped the faction / Outlaw / Guest prefix for good (we only set it on join and on faction
  changes). Every 2 s a player whose tab name is plain again (colour-stripped = their name) or empty gets ours back
  (`refreshName`); a name another plugin is showing right now (the red combat name) is left alone.
- **Audit (Items, same 2.0.0)**: `mob-spawning.enabled: false` still let the Farlands' extra `farlands-reduce` cut half the
  spawns there (`MobThrottle.onSpawn` only checked enabled inside `reduce()`): off is off now. Checked clean: all 13 plugins
  compile on 1.21.11 / 26.2 / 26.3; no direct `setVelocity` without a finite check, no `Slime.class` spawns, every FLASH /
  EFFECT particle has data, health set right after its own max (under 1024), no `getHolder()` copies, every data file loads
  through SafeYaml (the rest read jar resources / other plugins' configs); whole-server smoke (scratch `prof/Prof`, 11 plugins,
  20 players, 1200 ticks: no errors, 0.8 ms/tick); feature tests re-run on today's jars: World Block 38/38, Ledger 12/12, kits
  5/5, DupeGuard 15/15, Submersible 22/22 (`sub/SubTest2` with `tp/pat`), PvPManager truce, Farlands / Rim / mountain gear /
  NestGuard / abilities / Caravan / guests / mobs. Tests still holding old numbers (not bugs): FarTest +25% (now +15%) and
  Blood Rain +50% (now +30%), RimTest depth at 4500 (the rim moved), MgTest's queen burrow (egg queens no longer burrow).
- **Audit 3 (Items, same 2.0.0)**: checked clean: every getCommand has a plugin.yml entry, interact handlers that use
  up items, async tasks (only file / HTTP work, world access goes back to the main thread), lists changed while looped,
  config enum parsing, config sections read without a null check, unchecked casts, hard-coded world names. Fixed: a player's
  arrow at a hidden Queen / brood body after the shooter logged off (null shooter = an error every tick in `HitBox.arrows`);
  the Chrome Runner's `head-skin` reads only online / cached names (an unknown name was a Mojang web lookup on the main thread
  on every spawn).
- **Mace limit overhaul (Items, same 2.0.0)**: every registered mace has a NUMBER (#1..#max, the lowest free one when it's
  forged or first found; `MaceLimit.slots`, saved as `slots:` in maces.yml) shown on its lore ("✦ Mace #3 of 5" + "Forged by X" /
  "First held by X" for maces from before the limit: maker stored as "~Name"; `label()` every sweep, our lines only). `/maces`
  (anyone) = a menu of every place (`MaceLimit.Menu`, drag guard): forged ones with holder online / offline, who forged it, when,
  last held, days until it crumbles; open places as grey panes; staff: left-click = teleport to the holder, shift + right-click =
  take it. A mace changing hands (a different player's inventory in the sweep) is broadcast "Mace #3 changed hands: Bob has it now
  (was Alice)" (`announce.transfer`, once per mace per 30 s). EXPIRY (`mace-limit.expire-days` 14, 0 = never; checked every 10
  min): a mace not seen in an ONLINE survival player's inventory for that long (`seen`, saved; a holder online never expires) is
  revoked (deleted when they log in) and its number freed, broadcast. `mace-limit.public-holders` true (false = only staff see
  names). Staff commands take a NUMBER (`remove 3`, `free 3`; raw ids still work: `byNumber`); `/macelimit list` = text.
  Lowering `max` renumbers maces over it. Tested (scratch `ml3/Ml3`: numbers, reuse, found lore, transfer line, expiry, online
  holder kept, menu, restart). The older `ml/MlTest` + `ml2/Ml2` fail 5 checks on BOTH the old and new jar: they fill more than
  5 places, which the per-second enforcement now trims (test staleness).
- **OUTLAW abilities + diving gear fix (Items, Index; same 2.0.0)**: OWNER ONLY (`Items/OwnerOnly.java`, `owner-only.users`
  [voisethegoat], console too; [] = the old perms): /adminmenu, /itemsmenu (open + clicks) and /ability list / give / remove;
  plugin.yml lost their `permission:` lines. Every ability holder is an OUTLAW (`abilities.outlaws.kinds` all five): endless
  hidden Invisibility until ANOTHER PLAYER pops their totem (`poppedByPlayer` = last damage cause from `TotemLimit.playerBehind`;
  a fall / mob pop keeps it), then visible `visible-after-pop-seconds` 300 or until respawn; ANONYMOUS (`outlaws.anonymous`): tab
  name red "???" (re-set every second; Kingdoms' refresh leaves a non-plain name alone) and no skin (`mask`: the profile's
  `textures` property removed via `Player#setPlayerProfile`, put back by `unmask` when the ability is removed; a relog fetches it
  fresh), death lines "??? has died" (no player killer) / "??? was slain by X" (X = ??? too if an outlaw; `onDeath`). Chat, join /
  quit lines and the name tag after a pop still show the real name. The kinds (ids unchanged, so saved holders keep theirs):
  FROST "Frostbite" = BEDROCK COMBAT (ATTACK_SPEED +100 ADD_NUMBER `ability_combat` = no cooldown; sneak + F (PlayerSwapHandItems)
  or `/ability pvp` toggles, saved `players.<uuid>.combat: java`; E opens the client's own inventory, which the server never
  sees) + the chill nerfed 50% -> 12%, Slowness II 3 s -> I 1.5 s, 1.5 -> 8 s per victim (Balance.num reads old defaults);
  AIM "Engineer" (`Items/Engineer.java`, data `turrets.yml`): secret recipes `faultlineitems:outlaw_turret` (" B "/"IDI"/"CCC":
  bow, iron, dispenser, cobblestone) and `outlaw_wall` (8 logs round an iron ingot), never unlocked for anyone else
  (`RecipeUnlock` skips `outlaw_*`, `syncRecipes` discovers / undiscovers on join + grant), the grid shows nothing for others, the
  Crafter refuses, and the wall/turret items never go into other recipes. TURRET = a real DISPENSER block placed from the item
  (max `engineer.max-turrets` 4): every `fire-ticks` 20 it faces (6 dispenser facings) and shoots an arrow (owner as shooter,
  damage 1.4, no pickup, tag `faultline_turret_arrow`) at the nearest monster, or (owner online) player who isn't the owner /
  their faction / an ally / a guest / vanished / creative, within 16 in sight; `turret-hp` 3 = left-clicks (BlockDamageEvent,
  cancelled) by others; the owner breaks it = the item back; explosions destroy it; pistons, opening, redstone firing and hoppers
  are refused. WOODEN WALL: right-click a block = 9 x 6 (spruce planks, oak log posts at the ends / middle, log top) across your
  look, a row every 2 ticks, only into air / plants, each block through a fired BlockPlaceEvent (claims, World Block, Ledger).
  BUILD SPEED: a plain block placed (no name / lore / model / PDC, solid, not a block entity) puts down 1 more in the same line
  the next tick (Engineer x2, Shade 1 + 50% another = x2.5), using items from the hand, only into air, never into a body.
  MINING: BLOCK_BREAK_SPEED `ability_mine` Engineer +25%, Shade +100%. SPEED "Swiftwind" = 1.2x + the old Hawkeye arrows
  (`Kind.archer()`). HOPS "Warlord" = Strength II, Swiftness II, Fire Resistance forever (no jump any more). SHADE = the mining /
  building above. The Index texts no longer name who each was made for; Turret + Wooden Wall Index entries. DIVING GEAR
  (`Items/SerialCraft.java`): every ExactChoice recipe that takes our one-of-a-kind items (Diving Gear, Abyssal Gear, dive
  helmet upgrades, combination charms, the Ankh, the Ancient Core) stopped matching once DupeGuard serialed the pieces
  (`faultlineindex:uid`). When a WORKBENCH / 2x2 grid matches nothing but `Bukkit.getCraftingRecipe` on the serial-free copy
  finds a faultline* recipe, the grid items lose their serial a tick later (`setMatrix`) and the real recipe takes over (a
  result forced without a matching recipe gives the ingredients back = a dupe). Tested (scratch `at/AtTest`: owner-only menus,
  outlaws invisible + ???, fall pop vs player pop, "??? has died", Warlord effects, recipe only for the Engineer, turret placed /
  refused / 3 hits, 54-block wall, build x2; `at/DvTest`: serialed Helmet + Flipper = no recipe before, the cleaned copy
  matches). MockBukkit has no ATTACK_SPEED / BLOCK_BREAK_SPEED attributes or spawnArrow (those checks can't run there), and its
  `Block.getLocation()` is the block's own Location: Engineer builds new ones (`at`).
- **Unholy Arrows nerfed (Items, Index; same 2.0.0)**: a full-draw Unholy Arrow hit + its Strength II + a maxed netherite sword
  crit one-shot Prot IV players (the arrow itself adds no damage). Now `cooldown-seconds` 45 (was 20), `buff-seconds` 2 (was 3),
  Strength I / Swiftness I (were II), and NO Strength when the arrow hit a PLAYER (`unholy-arrows.strength-on-players` false =
  only Swiftness in PvP). `Balance.num` reads a server config still on the old defaults as the new ones; old arrows' lore is
  refreshed when held. Index text updated. NERFED AGAIN (owner): NO Strength at all (`strength-level` 0, mobs too), Swiftness I
  for 1.5 s, `cooldown-seconds` 60, drops 2% x1 (was 5% x1-2), the recipe makes 1 (was 2); `UnholyArrows.tuned(key, new, olds...)`
  reads any older default as the new one.
- **Outlaw tab line (Items, same 2.0.0)**: an ability holder's tab name is "Outlaw ???" (DARK_RED Outlaw + red ???, `Abilities.MASK`,
  like Kingdoms' own Outlaw line) instead of a bare red "???"; the death lines stay "??? has died".
  The ??? is BOLD, and outlaws can wear a black "?" MASK SKIN (`abilities.outlaws.mask-skin.value/signature`, applied by `mask()`,
  tracked in `maskedWith`): it must be a SIGNED textures property (the client shows other players' unsigned skins as Steve/Alex),
  so it can't be made here: `/ability maskskin <account>` copies a Mojang account's signed skin (`PlayerProfile.complete(true)`
  async), or `/ability maskskin <value> <signature>` pastes one from mineskin.org (upload `release/outlaw_skin.png`), `clear` = none.
- **Unholy nerf 3 + effect checks (Items, Index; same 2.0.0)**: Unholy Arrows give NOTHING when they hit a player
  (`unholy-arrows.pvp-buff` false) and crossbows never trigger them (`crossbows` false; they always counted as a full draw).
  `Index/EffectWatch.java` (`effect-watch:` enabled / long-minutes 30 / high-level 5): staff `/effects <player>` (`checkeffects`,
  perm `faultlineindex.watch`) = every effect with level, time ("forever"), ambient/hidden flags and where it came from (the
  EntityPotionEffectEvent cause + who ran an /effect-type command in the last 1.5 s). A NON-admin (not op, no
  `faultlineindex.watch`) getting an effect by command, or holding a non-ambient one forever / over 30 min / level 5+, is a Watch
  record kind `effect` (ALERT for buffs, else LOG; once per effect per session; also a 30 s scan). Ambient effects (beacons,
  conduits, our plugins incl. outlaw abilities) never count, so outlaws aren't revealed. Tested (scratch `ef/EfTest`).
- **Creative logs (Index, same 2.0.0, `Watch` kind `creative` / `gamemode`, `watch.creative.*`)**: EVERY creative inventory
  grab is logged (admins too; `min-items` 1, an old 64 reads as 1): `onCreative` snapshots what the player carried at the first
  click of a run (`Grab`), and once they stop for `summary-seconds` 4 the difference is one line per item kind with its name,
  enchants, unbreakable, our custom tag (`{custom faultlineitems:...}`) and shulker contents (`describe`), plus anything they
  DROPPED while in creative (`onCreativeDrop`), "(admin)" / "(**NOT an admin**)", and where. ⚠ = flagged (`risky`: netherite,
  spawn eggs, maces, elytra, totems, command / structure blocks, bedrock, spawners, enchanted items, our items, a stack worth
  `valuable-worth` 9 diamonds). Entering creative remembers their inventory; LEAVING creative logs "left creative after N, carrying
  NEW items:" (what they took out into survival). Game mode lines say what they were before and WHO switched them (the
  /gamemode-type command within 1.5 s that they ran themselves or that names them / @a). A non-admin entering creative or
  grabbing flagged items = ALERT (`alert-non-admins`). Effect logs also give game mode, health and position. Tested (scratch
  `cr/CrTest`).
- **Frostbite buffed (Items, Index; same 2.0.0)**: the Bedrock-combat outlaw ability (`Kind.FROST`) also has endless ambient
  Swiftness I (`abilities.frost.speed-level` 1, 0 = none; in both combat modes), and its chill is 25% a hit (`frost.chance`, was
  0.12), Slowness I 2.5 s (`seconds`, was 1.5), once every 4 s a victim (`cooldown-seconds`, was 8). `Abilities.tuned(path, new,
  olds...)` reads any older default (0.5 / 0.12, 3 / 1.5, 1.5 / 8) as the new value. Tested (scratch `fb/FbTest`: Swiftness I,
  103/400 chilled, 2.5 s).
- **Outlaws leave the tab + /shroud; Frostbite sprint hits + air crits (Items, Index, Kingdoms, LimboBlackMarket; same 2.0.0)**:
  `Items/Shroud.java`: EVERY outlaw (ability holder) is out of the tab list for everyone but admins (op / `items.outlaw.see` /
  the owner; `Player#unlistPlayer`, re-checked every second and on join; `abilities.outlaws.hide-from-tab`), out of the
  server-list player sample and count, and a non-admin naming an online outlaw in ANY command (PlayerCommandPreprocessEvent
  LOWEST: /tpa, /msg, /tp, /pay...) gets "No player was found"; their names are dropped from plugin tab completion
  (`hide-from-commands`). Only admins can teleport to them. `/shroud` (aliases hide, outlawhide) or sneak + F looking straight
  up (pitch < -60; Frostbite's combat switch is sneak + F looking anywhere else), outlaws only, saved in `shroud.yml`
  (`abilities.shroud.enabled`): metadata `faultline_shrouded`, chat name ??? (admins see "??? (name)"), no join / leave / death
  lines, name tags off (main-scoreboard team `fl_shroud`; a per-player scoreboard from a sidebar plugin won't have it), and
  Kingdoms' head tag + the kill streak crown hidden. Index `Discord`: shrouded players' joins / leaves / deaths aren't posted,
  they're not in the online count, and EVERY line sent (chat, logs, whispers, Watch...) has their name (and its markdown-escaped
  form) replaced with ??? (`unname`, names refreshed every second on the main thread). In-game staff logs (Watch files, Ledger)
  keep real names. FROSTBITE in Bedrock combat (`Abilities.onBedrockHit`, HIGH): every melee hit gets vanilla's sprint knockback
  (`frost.always-sprint-hits`, `sprint-knockback` 0.5, added the tick after vanilla's, x KB resistance) and every hit while off
  the ground (going up too; not in water / climbing / riding / flying) is a crit x`crit-multiplier` 1.5 (`air-crits`). Tested
  (scratch `sh/ShTest`; MockBukkit has no isListed / unlistPlayer).
- **Outlaws wear a question mark (Items, same 2.0.0)**: with no `abilities.outlaws.mask-skin.value` set, `Abilities.autoMaskSkin`
  (on start, then every 5 min until it has one) fetches the SIGNED skin of `mask-skin.account` (default `MHF_Question`, Mojang's own
  question-mark head account) off the main thread and saves it as the mask skin, so every outlaw's head (tab list, body) is a ?.
  An empty account = off; `/ability maskskin` still overrides it. Mojang wasn't reachable from the build container: untested live.
- **Forced shroud + the outlaw trim (Items, same 2.0.0)**: `/shroud` also works for the OWNER themself (`owner-only.users`);
  owner / console `/shroud <player> [on|off]` FORCES an outlaw into the shroud (`forced`, saved as `forced:` in shroud.yml; they
  can't come out with /shroud or the keybind, "kept in the shroud by an admin") or lets them out, `/shroud list`, tab completion.
  THE OUTLAW TRIM (`Shroud.trimTick`, every 10 ticks, `abilities.outlaws.trim` true): an outlaw with Invisibility (their armour still
  shows) is shown to every other player in the same world with each armour piece carrying a REDSTONE VEX trim
  (`sendEquipmentChange` with trimmed copies; pieces that can't take a trim unchanged; their real items never change); once they're
  visible (a player popped their totem) everyone gets the real armour back. The wearer sees their own. Tested (scratch `sh/ShTest`).
- **/farlands tp (Items, same 2.0.0)**: admin `/farlands tp <missing_chunks|missing_texture|the_smear|upside_down|debug_fields|walls> [player]`
  (short names smear / debug / upsidedown / farlands work): the main world, the wedge's middle angle (54/126/198/270/342) at
  Chebyshev 7000 (walls: 162 degrees at 4200); it goes to the FIRST NEVER-GENERATED chunk along the wedge (5400-9800 out, +-7/14
  degrees; `isChunkGenerated`) so it lands in fresh Broken Lands, not old pregenerated walls; chunk loaded / generated async, ground = the highest solid block with 2 free above
  (the Upside Down: the lowest from y 190 up = its floor under the hanging land), else the next spot 24-48 off. Old chunks there
  still show whatever was generated before (`/fworld resetfarlands` / `regen`).
- **Farlands loot chests (Items, same 2.0.0, `Items/FarChests.java`, `far-chests:`)**: on each main-world chunk's FIRST load after
  this update whose middle is 4000-10000 out (Chebyshev; chunk PDC `faultlineitems:far_chest` = done, so already-generated /
  pregenerated chunks get them too), `chance-near` 2% at 4000 rising to `chance-far` 5% at 10000 = a chest on the surface
  (highest non-leaf solid, 2 air above) with a FaultlineWorld Farlands loot table (camp near, vault / deep vault further out; a
  vanilla table without the datapack; `Farlands.onLoot` adds its extras), a soul lantern / skull / bone block / lantern beside it.
  Skipped in chunks that already hold a block entity (bases, structures).
- **Farlands by position (Items, World datapack; same 2.0.0)**: the owner's Broken Lands had a plain blue daytime sky: chunks made
  while the datapack's Broken Lands biomes weren't loaded got a vanilla fallback biome, and `Farlands.in` only went by biome
  (no night, rain, music, insanity...). `Farlands.byPosition`: in FaultlineWorld's main world, 3420+ from 0,0 or 5000+ on either
  axis counts as the Farlands whatever the biome says. The Debug Fields' sky / fog are dark now (#14182a / #262c40, was a bright
  blue); every Broken Lands biome is dark. Datapack change = the jar replaces it, then a second restart loads it.
- **Outlaw reveals + ground twins (Items, Index; same 2.0.0)**: an outlaw is only revealed by (1) a player popping their totem
  (visible a while, as before) or (2) dying with no totem, killed by a player or COMBAT LOGGING (a death while their quit is being
  handled = PvPManager's logout kill; `Abilities.quitting`, LOWEST quit + next tick): their real head drops 100% (`revealOnDeath`,
  PLAYER_HEAD with their profile, "<name>'s Head"; skipped if DropHeads already dropped it; `abilities.outlaws.head-on-death`).
  Mob / fall / lava deaths reveal nothing. A DUPE KICK is never a reveal: `DupeGuard.quietKick` (used by DupeGuard and SaveGuard's
  dupe kick) sets player metadata `faultline_dupe_kick` and untags them in PvPManager (reflection) BEFORE kicking, so PvPManager
  doesn't kill / announce a combat log and no head drops. DUPES: GROUND TWINS (`DupeGuard.onItemEntity`, Paper
  EntityAddToWorldEvent, `dupe-guard.ground-twins`): every dropped item with a serial is remembered (`grounded`); a second item
  entity with that serial while the first still lies there (checked a tick later, so a portal move whose old entity is removed
  isn't flagged) = the copy is removed, Watch ALERT against the thrower (else nearest player within 16), the thrower is
  quiet-kicked (not crash victims; exempt / kit / restore grace re-serial instead). Catches portal, chunk-border, item frame and
  lag drop dupes. Compiled; not run in MockBukkit.
- **Engineer builds in /adminmenu (Items, same 2.0.0)**: slots 25 / 26 = a Turret and a Wooden Wall (`Engineer.turret()` /
  `wall()`), logged "[Abilities] X took a Turret". The owner (`OwnerOnly`) may set them up too (`Engineer.builder` = the Engineer or
  the owner); anyone else still gets "Only an Engineer can...".
- **Outlaws hidden in mace messages, turret fixes (Items, same 2.0.0)**: every mace line (changed hands, forged chat + title, crumbled,
  taken by staff, the item's "Forged by / First held by" lore, the /maces menu for non-staff) shows an anonymous outlaw as "???"
  (`MaceLimit.nm` -> `Abilities.shown(name)`: by saved ability names or the online player); staff in the menu still see real names.
  TURRETS (`Engineer.shoot`): the line-of-sight walk and the arrow both start where the aim leaves the turret block (`exit`; the old
  0.8 start was still inside the dispenser for steep / diagonal aims, so it never "saw" anything), the arrow is refused if that
  spot is solid, aims with a little lead, invisible players count (armour stands / hitboxes never). Right-clicking your turret
  (owner or the owner-only admin) = action bar "Turret 3/3: shooting at zombie / no target within 16 / N behind walls / error";
  the first 5 errors are logged "[Turret]". Compiled; arrow flight untested (MockBukkit has no spawnArrow).
- **Healing Station, Engineer mining 1.5x, revealed outlaws in the tab (Items, Index; same 2.0.0)**: Engineer `engineer.mine-speed`
  1.5 (an old 1.25 reads as 1.5). HEALING STATION (after Forsaken's builder dispenser; `Engineer.healer()`: BEACON + PDC
  `faultlineitems:outlaw_healer`, secret recipe `outlaw_healer` " M "/"IGI"/"CCC" = glistering melon, iron, gold block, cobblestone;
  /adminmenu slot 19): placed = an entry in the turret map + `healers` set (saved as `healers:` in turrets.yml), so it shares the turret's
  3 hits / owner pick-up / explosions / pistons / no-GUI rules; `max-healers` 1. `healTick` every `heal-every-ticks` 20: the owner, their
  faction and allies (`friend`, FaultlineKingdoms by reflection) within `heal-radius` 8 get +`heal-amount` 1.0, a green dust line +
  heart. Right-click = status. Index entry `outlaw_healer`. SHROUD: an outlaw whose totem a player popped is back in everyone's tab
  list (still "Outlaw ???") until they fade again (`Abilities.revealed` = `invisBackAt` running; overrides `/shroud` too).
- **Outlaws hidden from /msg /w /tell + /list (Items, same 2.0.0, `Shroud`)**: the client fills vanilla's player argument from
  its OWN player list (unlisted outlaws are still in it). `onSendCommands` (Paper AsyncPlayerSendCommandsEvent) swaps the
  argument node of msg / tell / w (+ minecraft:) sent to non-admins for a copy with a server suggestion provider (= ask the
  server; same vanilla argument type, so signed /msg still works; the old node is removed from CommandNode's children /
  arguments maps by reflection); `onAsyncTab` (AsyncTabCompleteEvent) answers with visible online names minus outlaws
  (`hiddenNames`, rebuilt every second on the main thread) + selectors. Non-admin `/list` prints its own list without them.
- **THE INFERNAL (World, Items, Events, Index; same 2.0.0; FaultlineDeepMusic.zip; the owner's files + previews in `docs/infernal/`)**:
  a burning biome far out in the NETHER holding the OUTLAW BASE. `World/Infernal.java` (pure, LOCAL coordinates = world minus
  `CX, CZ` = 4900, -4900): a dome (middle local 0,-40, R 360, floor `FLOOR` y 120, roof to y 251: the Nether's bedrock roof is
  cut away inside it), lava lakes, purple crust veins, fire on every netherrack, burning dead trees (`tree`), flame plumes, SEVEN
  pillar kinds one per 74-block cell (`helix`, `rings` with lava pouring through, `obelisk` under a skull, a snapped `colossus`
  whose drums float, a `hanging` fang on chains, `crystals`, a `stairTower`), an arch + tunnel out through the north wall. The
  base: the owner's CASTLE (`resources/infernal/castle.litematic`, corner local -122,10, its gate faces NORTH) and the winged
  STATUE (`statue.litematic`, turned half way round = `turn()`, on a dais in a moated plaza at local 6,-120), both re-themed by
  name tables (`THEME`, `STATUE_THEME`: stone -> blackstone, deepslate -> nether brick, woods -> crimson, pink trees -> nether
  wart, water -> lava, valuables / chests / hoppers -> harmless blocks: NO LOOT anywhere), the grand road between them (lava
  under copper grates, braziers, ribbed arches, shrines, fallen columns), a causeway north, a road east to THE DESCENT (a
  gatehouse at `HEAD_X, HEAD_Z` = 280, 90) and one west to THE GHAST NAVY's harbor (`harbor`: a quay, a mooring tower with a
  ladder, a ring deck 30 up with six booms; `mooring(i)`). `Buf` = one chunk of blocks (null = leave the Nether's own);
  `Buf.sx/sy` shift a piece drawn in old coordinates.
  `World/InfernalPrison.java` = THE PRISON under the castle (x -240..154, z 4..176, y 10..104): the Descent's 130 shallow steps
  (`stairY`) -> a terrace -> a 140-block bridge lined with spires and arches (roundel at x 60; bridges left / right to two
  WATCHTOWERS, each with a skywalk into the prison) -> between two horned gate towers (`pylons`) into the jaws of a LEVIATHAN
  SKULL (`skull`, dripstone fangs) -> the Maw (airlock) -> scanner hall (guard booth, visiting + interrogation rooms) -> the
  lava curtain -> the Walk -> THE PIT (`PX0..PX1`, `PZ0..PZ1` = 145 x 133, y 12..100): 16 tiers (`T0` 20, pitch 5) of cells in
  all four walls (`kind(w, u, ty)`: 0 solid / 1 cell / 2 a sealed lava light; 1,721 cells, `CELLS`), a 3-wide walk round every
  tier, two stair cores behind the north and south walls (`cores`: flights that turn back, a way out at each tier), a round
  platform in the middle on a pillar with four bridges (the VAULT is a room inside the pillar, down a ladder from a hut on the
  platform). Off the Walk: the LIBRARY (two storeys, a lava window), the ARMORY (own gate), the MESS HALL; a floor up (`G`): the
  gallery, barracks and the COMMANDER'S ROOM (war table, the levers, a window over the Pit).
  `World/InfernalLife.java` (started a tick after the worlds; `infernal:` / `prison:` / `nether-border-size` 13000 in World's
  config): paints each chunk the first time it loads (queue, `paint-ms-per-tick` 30, chunk PDC `faultlineworld:infernal`;
  `/fworld infernal build` loads them all, `rebuild` = this chunk again, `tp|statue|castle|harbor|prison`, `navy` = respawn the
  ghasts), sets the biome `faultline:infernal` (datapack: ember fog, ash, mostly BLAZES; fallback basalt deltas) everywhere but
  the prison (nether_wastes = the plain Nether's own music there), no mob spawns in the base (+32) or the prison, no fire
  spread / burning in the dome, six harnessed HAPPY GHASTS at the booms (tag `faultline_navy`, pulled back when they drift 45+
  with no rider). PRISON RULES: blocks there only break with an IRON / DIAMOND / NETHERITE PICKAXE (anyone; the base above is
  NOT protected), explosions and pistons spare it, nobody teleports out (commands in `prison.blocked-commands`, plugin / command
  teleports, pearls, chorus fruit, portals; `faultlineworld.prison` (op) passes), `/prison jail <player> [cell|vault]`,
  `release`, `list`, `lockdown [on|off]`, `alarm`: inmates respawn in their cell, can't place / bucket / use controls, and are
  FREE the moment they get out of the prison alive (logged, staff told). MACHINES are plugin-driven with real levers / buttons
  as the controls (reliable across chunk borders, unlike generated redstone): gates = boxes of iron bars raised row by row
  (`GATES`, `CTLS` roles `open:<id>` button / `gate:<id>` lever / `air:out|mid|in` / `curtain` / `lockdown`), the Maw's two
  gates never open together, the SCANNER (anyone not staff walking through with a pickaxe, pearls, chorus fruit, TNT, crystals,
  wind charges = ALARM 30 s: gates drop and lock, lamps flash, a bell, staff told), the LAVA CURTAIN (the drain's grate slides
  away, lava sources drop from the roof slot), CELL DOORS (right-click a cell's bars or the chiseled keystone over them:
  `InfernalPrison.door`), LOCKDOWN (everything shut, curtain on, controls dead, lamps lit; saved in `prison.yml`).
  Items: `InfernalMusic` loops `faultline:infernal.music` (Calamity's "Heaven-Sent Abomination", 350.2 s, in
  FaultlineDeepMusic.zip) in the dome, never in the prison; MobThrottle leaves the Infernal's spawns alone. Events: the NETHER
  has no nights / events any more (`realms.nether-enabled` false; the End keeps its own).
  ABILITIES REWORK (`Abilities.Kind`): `frost` = "Bedrock Combat" NERFED (attack speed +4 not +100, air crits x1.25, the free
  sprint knockback every 2nd hit; the chill + Swiftness are gone, `frost.chill`), NEW `leap` "Leaping" (jump +60%, safe fall
  x2, a mace slam also hits everything within 4.5 of the target for half: `onLeapSlam`), `aim` Engineer, `speed` Swiftwind
  (x1.2 + arrows), `hops` Warlord kept, `shade` DELETED (its holders simply have nothing), NEW `all` "Sovereign" = every one of
  them (`Kind.has`, `Abilities.is`). Checked with `tools/world_preview/InfernalPreview.java` (renders + `stats`: a walk from
  the Descent reaches every room, tier, tower and all 1,721 cells; every control is in reach). NOT RUN ON A REAL SERVER
  (FaultlineWorld can't load in MockBukkit). FaultlineWorld isn't reloaded by /faultline reload: RESTART (twice for the biome).
- **Infernal audit (World, Items; same 2.0.0; FaultlineDeep.mcpack)**: `InfernalPreview audit` scans every block of the dome
  (air touching unpainted space, lava beside air, fire / soul fire / plants / lanterns / banners / ladders / dripstone without
  support, water, valuables, blocks the re-theme missed; it reads the block-state STRINGS that were asked for, since MockBukkit
  drops states it can't parse). Found and fixed: the dome's wall stopped ~30 blocks under where the roof comes down (a ring
  open to the void above the Nether: the wall is 58 tall now, each roof column's shell reaches its neighbours' roofs, ground
  that climbs into the roof is wall); no lava lake over the prison or its stair (`ground` clamp); the castle's water = LAVA
  only in pools that hold it (decided from the schematic in `paste`: a chunk can't see its neighbour), an open source sets as
  magma, flowing water goes; `settle` (last pass: fire off netherrack, soul fire off soul soil, floor things with no floor,
  hanging things with nothing above); no lava lights beside the rooms cut into the Pit's east wall; banners moved onto real
  walls. CHESTS, hoppers, barrels, furnaces, brewing stands are BACK in the castle (empty: block entities aren't read).
  `InfernalLife.VERSION` 2 repaints chunks built before. Bedrock: `FaultlineDeep.mcpack` now carries the Infernal's music (and
  the Farlands, Spider Nest and World Block tracks, which it never had). `pvp-limits.lunge-vanilla-level` 2: a spear with
  exactly Lunge II follows plain vanilla (no lunge cooldown of ours); every other level keeps the 5 s cooldown.
- **Castle lava is real (World, same 2.0.0)**: the owner wants every drop of the castle's water to be LAVA (no magma stand-ins).
  `paste` keeps all of it (flowing levels too) and `InfernalLife.onFlow` / `onLevel` cancel `BlockFromToEvent` and
  `FluidLevelChangeEvent` for lava inside `Infernal.castleBox`: it never flows, spreads or dries up, so fountains and falls
  stay as built. Lava a PLAYER pours there doesn't flow either. `InfernalLife.VERSION` 3.
- **Infernal round 2 (World, Items; same 2.0.0)**: THE INFERNAL IS ONLY THE TOP: rock is painted from `Infernal.CRUST` (FLOOR - 14)
  up; below it the plain Nether is left alone, except the columns over the prison (netherrack down to y 5). Biome from CRUST - 2
  up, `InfernalMusic` only at y >= 104 (`min-y`). Chunks painted before keep the old rock to bedrock: delete the Nether's region
  files there (server stopped) to get the plain Nether back underneath. The gate tunnel's side walls are full height, and a
  64-step stair leads north and down from it into the Nether. NO AMETHYST (crust veins = crimson hyphae + crying obsidian +
  gilded blackstone; the crystal pillars = obsidian / crying obsidian / respawn anchors, red glass tips; crimson fungus round them).
  ROADS: where two meet, each road runs to the other's middle line and a spot takes the pattern of the road whose middle is
  nearest (`road`: `best`), so patterns turn into each other and no kerb crosses a junction. PRISON: a more open cavern (far fewer
  stalactites / stacks / spires); every cell has an IRON DOOR (right-click the door or the keystone; `setCell` also swaps old
  bars for a door); THE STORAGE ROOM (x -62..-44, z 96..115 at DECK: racks of empty chests / barrels); THE STAFF FLOOR
  (`SF` 76, box `STAFF`: a corridor x -43..-39, z 16..164 with 20 rooms off it: office / bunks / lounge / stores / shrine, a
  stair up from the gallery at z 100..111; room 7's door is at z 112 past the stair's head; non-staff are stopped at the
  edge, "Staff only."); THE OUTLAWS' WAY (a crypt at `OWX, OWZ` = -30, 2 north of the castle, a ladder down, a crawl south
  to a false wall in the gallery: gates `outlaw_top` / `outlaw_wall` open 5 s only for an outlaw's or staff's click;
  `InfernalLife.outlaw` asks FaultlineItems' Abilities by reflection). `dress(...)` finishes plain rooms (pilasters, plinth,
  cornice, floor border, ceiling beams; only solid wall is touched): interrogation (also a table, cage, drain, chains, carpet),
  visiting, storage and staff rooms. `InfernalLife.VERSION` 6 (repaints). Walk test 1,735 / 1,735 cells + every new room.
- **Infernal round 3 (World; same 2.0.0)**: THE PRISON IS FAR BIGGER. The lake's cavern = the box x -10..214, z -168..280
  cut by a circle `CVR` 334 round the dome's middle (`InfernalPrison.cave/open`; was 160 x 170), its walls and roof clad 4 thick
  in dark rock (`cliff`: blackstone / basalt / netherrack seams) instead of bare netherrack; `footprint(x, z)` = the columns
  Infernal fills with rock from y 5 (the mass, the cavern + 12, the stair). THE DESCENT is 65 real stair blocks (a block a
  step, x 285..220), so the terrace sits at `TX` 192 and THE LONG BRIDGE runs x -9..191 (200 blocks): pointed ribs under the deck
  from every pier, a soul lantern on a chain at each crown, basalt teeth, DEVIL'S HORNS (`horn`: on every other pier, on every
  arch, small ones along the rails), spires scattered across the whole lake. THE PIT is 145 x 193 (`PZ0` -6, `PZ1` 186; mass
  z -24..204): 2,165 cells; its four bridges have ribs, piers down to the lava every 24 and hanging lights; 8 hanging fires.
  OUTLAWS ARE PRISON STAFF (`InfernalLife.staff` = the permission, or an outlaw who isn't an inmate, cached 5 s): staff floor,
  controls, scanner, teleporting out, `/prison` (its plugin.yml permission line is gone; the handler checks). `VERSION` 7.
  The hall gate opens from the lever in the guard booth (red glass, south side of the scanner hall).
- **Castle polish (World; same 2.0.0)**: `Infernal.castlePolish` (after the castle paste): a shroomlight sticking out under a
  ceiling (the build's glowstone / sea lanterns) moves up INTO the ceiling and a soul lantern hangs on a chain where it was; THE
  GREAT HALL (schematic x 103..154, z 93..117, floor y 20; bare in the build) gets a red lane between gilded lines, two rows of
  basalt columns with banners, two long tables with benches and candles, a high seat on a dais at the east end (only into air:
  the owner's chests and walls stay). `VERSION` 8. A step-high wall across the Descent = old and new chunks side by side
  (the layout moved in round 3): `/fworld infernal build` repaints every chunk at once.
- **Infernal audit 2 (World; same 2.0.0)**: `/fworld infernal build` never repainted chunks that were ALREADY LOADED (no load
  event fires for them: now `thenAccept(consider)`), which left old and new layouts side by side (a step across the Descent).
  Old versions gave whole columns the Infernal's biome: paint now sets it back to nether_wastes below the crust. `inside()`
  also needs `footprint(x, z)` (the box alone reached plain Nether outside the dome: prison rules applied there). The Vault is
  cell -1 (it was "the last index", which moved when the Pit grew). A JAILED outlaw could open the outlaws' way from inside:
  the gates only ask `staff(p)` (never true for an inmate). `VERSION` 9. A REPAINT PUTS BACK EVERYTHING THE GENERATOR DRAWS
  (blocks players broke come back, blocks they placed where it draws air go; a chest it still finds keeps its items): once
  players live in the base set `infernal.repaint-on-update: false` in FaultlineWorld's config (`/fworld infernal rebuild`
  still redraws one chunk by hand).
- **The dome's bedrock skin (World; same 2.0.0)**: the dome stands out over the Nether's bedrock roof, so from up there
  players saw (and could dig into) its outside. `Infernal.terrain`: the wall's outer two columns from y 118 and its top two
  blocks, and every roof-shell block that shows on the outside (`hard` = above the lowest neighbour's roof + 5, never the
  inner two blocks), are BEDROCK. The gate still cuts through (painted after). `VERSION` 10.
- **THE INFERNAL WITHOUT A DOME (World, Items; same 2.0.0)**: the owner: no dome, no entrance tunnel; the Infernal must be a biome IN
  the Nether at the height of every other one, and from it you go up to the castle and statue "at the top end", the prison below.
  The castle (105 tall) over a 90-tall prison can't fit under the Nether's roof (y 127), so there are two parts now.
  (1) THE LOWLAND (`InfernalLow.java`, run ONCE per chunk by `InfernalLife.paint`, chunk PDC `faultlineworld:infernal_low`):
  a disc `Infernal.lowOut(x, z) < 1` round local (6, -700), radius ~470 with a ragged noise edge, NORTH of the plateau. Nothing is
  generated: the Nether's own floors (netherrack, nylium, soul sand / soil, gravel, basalt with 2 air over them, y 32..122) are
  re-skinned (crimson nylium, soul soil, blackstone, veins), set alight, warped things turn crimson, teeth hang from ceilings, and
  up to 3 things stand per chunk where there's 8 of head room (burning trees, flame vents, obelisks, obsidian shards, fallen
  columns: all inside the chunk, only into air). Bastions / fortresses / player blocks are never touched. The biome
  `faultline:infernal` is set from y 0 to 127 there. (2) THE PLATEAU: the old dome's floor (y 120) with NO wall and NO roof: the
  Nether's bedrock roof is cut away over it (air to y 200), its rim banks up to y 127 (`ground`), the sky is the void over the
  Nether. `roof()` is only a nominal height; the hanging-fang pillar is a second obelisk; the bedrock skin is gone. Chunks painted
  as a dome (`before < 11`) have everything the new paint leaves alone from y 128 up cleared. (3) THE ASCENT (`Infernal.ascent`,
  `ASC_Z0`, `FOOT_Y` 52, `FOOT_Z`): 68 stair blocks from the plateau's north road down through the rock (a cutting near the top,
  a ribbed vault below) to THE FOOT, a round hall at y 52 with three tunnels (N, NW, NE, 84 long) out into the Nether; they may end
  in solid rock on some seeds (nothing checks the real caves). `/fworld infernal tp` = the Foot. `InfernalApi.inInfernal(world, x, y,
  z)` (public; Items' `InfernalMusic` asks it by reflection, old box as the fallback) = plateau from the crust up or the lowland,
  never the prison; `InfernalLife.inDome` uses it (no fire spread / burning). `/fworld infernal build` covers the lowland too.
  PRISON DETAIL: mass x -258..-10, z -42..222. SIX ROOMS behind the Pit's north, south and west walls (`SIDE`, `sideRooms`; a
  passage through the cells at the entry tier, `kind()` returns 0 there): the Chapel + Infirmary (north), the Forge + the Yard
  (south), the Court + Solitary (west; its 12 obsidian cells have iron doors: staff right-click ANY iron door in the prison to
  open / shut it). Banners on the Pit's piers, eight fangs round the middle platform. THE LONG BRIDGE is 15 wide from x 30 (chevron
  mosaic, lava under grates in a sealed trough, a parapet with lit piers), roundel r 13, three rows of piers with cross-beams,
  a bone rib cage and caged embers under the deck, arches that meet their posts, two tusks out of the lake by the gate. `horn()`
  is round, tapered, ringed, bone-tipped. 2,155 cells. `VERSION` 11. Walk test + audit clean; the lowland pass and the stale-dome
  clearing only run on a real server (never tested there).
- **Prison cells v2 + back hallways (World; same 2.0.0)**: CELLS are rooms now: `CW` 6 along the wall (5 wide inside), `CDEPTH`
  {7, 7, 7, 4} deep behind the north / south / west / east walls (rooms lie close behind the east's), 3 high: a bunk over a bunk,
  a table with a candle, a cauldron, a barrel, hanging chains, a lantern, a drain in a tiled floor, barred slits either side of
  the door, and a slit of lava sealed in the back wall (not where a side room lies behind). `kind()` works per CELL (its middle
  `cc`). 1,342 cells + the Vault (`CELLS`). Each has an IRON DOOR and a REAL BUTTON beside it on the walk (polished blackstone,
  on the solid block at m 4: it powers that block and vanilla opens the door for a second; staff still toggle a door for good by
  right-clicking it or its keystone). The side rooms start at depth 10 (the cells' back wall is at 8). BACK HALLWAYS
  (`backHalls`, `HALL_TIERS` 3 / 11 / 14 = y 35 / 75 / 90, depth `HD` 13..14 behind the north, south and west cells, joined round
  the west corners, reached from both stair cores' landings) with a staff room every 11 blocks (9 x 9 x 4: office / bunk room /
  lounge / store / shrine): 135 more staff rooms. `InfernalPrison.staffZone(x, y, z)` (the old staff floor's box + those
  tiers behind depth 13) is what `InfernalLife` keeps non-staff out of. The plateau's colossus pillar is one unbroken column
  (it was snapped with floating drums); the lowland has a floor-to-ceiling pillar (`InfernalLow.feature` 7). `VERSION` 12.
- **Infernal fixes after the owner's test (World; same 2.0.0)**: THE FOOT of the Ascent is at `FOOT_Y` 34, on the Nether's own
  floor (the owner stood at y 29 beside it and found no way up: it was a sealed hall at y 52). It is an OPEN rotunda now
  (r 29, no walls, a plinth 3 deep so it stands over lava) with FIVE causeways (N, NW, NE, W, E; 9 wide, 124 long, a bridge
  where they cross lava). The stair is 86 steps. `InfernalLow.apply(ch, bx, bz, yLo, yHi)` re-skins from y 6 (was 32: floors
  at y 29..31 were missed); chunk PDC `infernal_low` 1 = the old pass (gets only y 6..31 now), 2 = done. THE DESCENT'S 4-BLOCK
  WALL was a real bug: the terrace's loop ran to `X1 + 5` and flattened the stair's last three steps (now `X1 + 2`); the walk
  test now also has to reach the Descent's gatehouse, the castle gate and the statue's plaza. THE SKULL is `SK` 1.5 times its
  size (drawn through a scale from the gate; glowing eyes; its lower jaw's bars stand outside the bridge and the chin passes
  under it); the gate towers moved out to MZ +- 38; the grand deck, its piers, ribs, arches and the tusks start beyond the
  snout (x 48+). ROAD ARCHES on the plateau: every course reaches the one inside it and the horns sit on their piers (they
  hung by corners). `VERSION` 13.
- **THE INFERNAL, FINAL SHAPE (World, Raids, Items; same 2.0.0)**: the owner's rules: the Infernal is a real biome AT THE NETHER'S OWN
  LEVEL (y 29-50), the castle and statue stand IN it (no stair, no dome, no entrance), and the prison lies UNDER THE BEDROCK.
  `Infernal.FLOOR` 34, `LAVA` 31 (its lakes level with the Nether's sea), `R` 480. It is GENERATED terrain again (the lowland
  re-skin `InfernalLow` is deleted: on basalt deltas it looked like two biomes overlapping): a cavern cut into the Nether, its
  ceiling a vault (`roof()`: FLOOR + 12 at the rim, up to y 121 at the middle; three blocks of our rock under the Nether's own, seams,
  teeth), its rim open into whatever the Nether has there, plus EIGHT PASSES (`passes`: 11-wide ways out from the rim, 150 long, a
  causeway where they cross lava). `skyCut(x, z)` (the castle's box + 12, 54 round the statue): cut up through the bedrock roof to
  the open sky (both are taller than the Nether), the shaft lined. Pillars: cell 62, two tower slots in seven, each on the LOWEST
  ground under its foot (they floated over hollows), up to the ceiling. Plaza braziers stand on the kerb (they hung over the moat).
  THE PRISON IS UNDER THE BEDROCK: datapack `dimension_type/the_nether.json` (vendored 26.3 file) with `min_y` -160, `height` 416;
  the Nether's own terrain still fills y 0..127. `InfernalPrison` is written in PRISON SPACE (deck y 55) and drawn `PY` -140 lower
  (`Buf.sy`; `Buf` holds y -160..255, `Buf.idx`); `inside` / `staffZone` / `door` take WORLD y, the lists and constants are prison
  space, `InfernalLife.at()` adds PY. The Descent is 119 steps from the castle's ground down through the bedrock (a sealed tube
  through the void); the cavern's bed is 3 thick and its cliff runs right up to the prison's face (nothing else holds the lake in).
  A world whose Nether isn't deep yet (datapack just installed) logs a SEVERE line and leaves the chunk unversioned: restart, then
  build. NOBODY DIES UNDER IT: anyone below the prison (y < -136) is set back on its terrace (an inmate: in their cell) every second.
  BEDROCK CLIENTS CAN'T SEE BELOW y 0 IN THE NETHER (a Bedrock limit): the prison is for Java players.
  PRISON: CELL BLOCK B (`DX` -268: the Pit drawn again west, with its own side rooms, back hallways and staff rooms) joined to
  block A by THE GALLERY (`gallery`: a vaulted hallway through both walls of cells) with four big STAFF ROOMS off it (`GROOMS`:
  kitchen, records, guardroom, laundry) on their own hallways + a back hallway round each pair; 2,678 cells + the Vault; a LEVER
  beside every cell door (anyone can throw it; it stays open until thrown back). The prison's FACE runs across the whole cavern
  (lit slits between the buttresses) with four built BANNERS (a black piglin's face on red, gold tusks: `PIGLIN`, `banners`).
  NO CHECKPOINTS (`CHECKPOINTS` false: the airlock, scanner, lava curtain, their gates and controls are gone; `gate()` ignores
  unknown ids): THE GREAT HALL (`greatHall`, 13 wide, vaulted) runs from the skull's throat to the Pit. THE EYE (`pit`): four legs
  from the middle platform to a horned crown holding a great burning eye, in both cell blocks. The skull has a full row of teeth
  (lower ones only beyond the bridge); no pillar stands in front of a hall door. SPAWNS: the biome's list is piglins, blazes,
  a few brutes and magma cubes; Raids makes a natural Piglin / Brute in `faultline:infernal` an Elite at
  `elites.infernal-piglin-chance` 0.6. `VERSION` 15 (chunks painted before have everything above y 128 that the new paint leaves
  alone cleared, but the OLD plateau / prison blocks between y 5 and 127 stay where the new cavern doesn't cut: DELETE the
  Nether's region files there for a clean result).
- **Faultline_flat, the builders' world (World `FlatWorld.java`, `flat-world.enabled` / `border-size`; same 2.0.0)**: made a tick
  after the server is up (a STARTUP plugin can't create worlds earlier): flat grass at y 64 (bedrock, stone, 3 dirt, grass), plains,
  no structures / caves / decorations / mobs, border size 5000 (x and z to +-2500), spawn 0 65 0. ONLY `faultlineworld.flat` (op)
  may be there: a teleport in is cancelled, anyone found there (world change, login) goes to the main world's spawn.
  `/fworld flat [player]`. It uses the overworld's dimension type (so it is as tall as the main world).
- **Infernal audit 3 (World datapack; same 2.0.0)**: the deeper Nether (`min_y` -160) kept vanilla's `logical_height` 128, and
  portals / chorus fruit take `min_y + logical_height - 1` as their top = y -33: every NEW Nether portal would have been made in
  the void under the bedrock. `logical_height` is 288 now (top y 127, as vanilla). RULE: when a dimension's `min_y` moves, move
  `logical_height` with it. Checked and fine: `Faultline_flat` is never treated as the main world (`Life.ours` = generator is
  `WorldGen`; Rim works on the main world only), walk test 2,679 / 2,679 cells, audit = only intended lava.
- **Infernal: lids, the fringe, no portals (World; same 2.0.0)**: the sky cuts over the castle and the statue are CLOSED with a
  two-thick BEDROCK lid (`Infernal.capY`: statue FLOOR + 136, castle CASTLE_Y0 + 114; the shaft's bedrock wall runs up to it), so
  nobody drops into the base off the Nether's roof; the statue's cut is r 74 (54 sliced its 116-wide wings, which stuck out
  through the bedrock). THE FRINGE (`Infernal.fringe`, rim .. `FRINGE` 1.3 x the rim): ragged halls by noise run out from the rim
  into the Nether's own caves (floor at FLOOR, no wall), and the PASSES are 12 now, `PASS` 420 long, so the biome is found like
  any other. No Nether portal can be lit in the Infernal / its fringe / the prison (`InfernalLife.noPortal`, PortalCreateEvent)
  and none leads there (Player / EntityPortalEvent). `/fworld infernal build` covers the passes. THE PRISON NOT APPEARING = the
  Nether isn't deep yet (the datapack's `the_nether` type not loaded: restart again): `/fworld infernal`, `build`, `prison` and
  ops on join now say so in red (`SHALLOW`). `VERSION` 16.
- **The prison is IN the Nether again + Farlands mobs buffed (World, Items; same 2.0.0)**: the owner: the prison in the Infernal,
  y 10 to 120. `InfernalPrison.PY` 0 (world y = prison y: 10..104) and `PXS` = `Infernal.PRISON_DX` -700: the whole prison is
  drawn 700 WEST of where it is written, beside the cavern in the Nether's own rock (`paint` sets `f.sx = PXS`; `inside` /
  `staffZone` / `door` / `footprint` take world-local x and shift it; every `f.bx` in InfernalPrison is `(f.bx - f.sx)`;
  `InfernalLife.QX` = CX + PXS is the prison's x origin for `at()`, cells, gates, controls). THE WAY IN: the gatehouse stands in
  the cavern's west (`Infernal.HEAD_X` = 280 + PRISON_DX = -420, z 90; the road runs on west past the harbor, then south to it),
  a doorway in its west wall, 21 stair blocks UP (`STAIR_LEN` = DECK - FLOOR, `stairY`) on a masonry ramp, then a ribbed corridor
  at the deck to the terrace and the long bridge. The outlaws' way from the castle is off (`OUTLAW_WAY` false). Passes that would
  run into the prison stop at its rock. THE DEEPER NETHER IS GONE: the datapack no longer carries `the_nether` (vanilla height),
  `Infernal.YMIN` -1, `shallow()` is always false; nothing needs two restarts for the prison any more. `VERSION` 17. Walk test
  2,679 / 2,679 cells from the gatehouse. Not checked against a real Nether (its lava / caves round the prison's shell).
  FARLANDS MOBS (`FarNerf`, `n(path, old, new, older...)`): `farlands.mob-health` +50% / `mob-damage` +40% (0.25 and 0.15 read as
  the new ones), Rim Depth back to +60% / +40% at the edge, Blood Rain +60% / +35%, Wall Crawler drops 9 again. Spawn counts
  are unchanged.
- **Prison exterior, road pillars, nothing floats (World; same 2.0.0)**: `tools/world_preview/Floaters.java` (`InfernalPreview
  float x0 z0 x1 z1 y0 y1`): every solid cluster not joined (26 ways) to the ground / the box's edge. RULE: run it over the base
  and the prison after touching either. It found and these are fixed: the skull's TEETH (`fang` now moves its root until it
  touches the jaw, or isn't drawn), the Eye's horns (gaps between steps), the laundry's chain lines (hung from the ceiling), the
  old checkpoint lamps in the great hall's air, burning trees' branches (they left the trunk where the trunk wasn't: `txs/tzs`),
  flame plumes (a tendril never jumps a block), the bone ribs under the long bridge. THE FORECOURT + THE GREAT WALL
  (`InfernalPrison.forecourt`, `WALL_X` = X1 + 11, `COURT_W` 66, `COURT_L` 74): the rock between the cavern and the prison is a
  vaulted hall, and the prison's east face is built: battered plinth, buttresses every 14 crowned with horns and a fire at each
  foot, two tiers of lit red lancets, chiseled / red brick courses, a gate with two great horns, a bone skull and banners. THE
  WAY IN crosses it as an OPEN causeway on pointed arches (`openWay`: parapet, lantern posts, pier buttresses), a tunnel only
  through the wall. PILLARS TO THE CEILING both sides of the prison road every 16 (`Infernal.roadPillars`, `greatPillar`: stepped
  foot, banded shaft, soul lanterns, a head that flares into the roof). `VERSION` 18.
- **The prison can't be mined (World; same 2.0.0)**: `prison.breakable` false (default): nobody breaks or places a block in the
  prison (`InfernalPrison.inside`, which now also covers the great wall, its gate and the causeway's piers); staff in CREATIVE
  still can. `true` = the old rule (an iron pickaxe or better). Explosions and pistons already spared it.
- **The open approach + the new skull (World; same 2.0.0)**: the owner: NO buildings on the way to the prison; a path, a BIG POOL
  OF LAVA, the long bridge, one open space, one biome. GONE: the gatehouse (`descentRoad` no longer called), the stair tunnel,
  the causeway, the forecourt and the great wall (`forecourt` / `stair` / `openWay` are dead code), the terrace's vestibule.
  The prison's lake cavern runs east to `InfernalPrison.CE` 262 (= `Infernal.JOIN_X` -438 world-local), INTO the Infernal's own
  cavern: `open()` has no east wall, `cavern()` draws no cliff past CE where `Infernal.out < 0.95`, and `Infernal.roof` rises to
  103 toward the join (falling 0.55 a block east), so there is no lintel. East of `shoreX(z)` (`SHORE` = TX + 19) the cavern is
  LAND (`landY(x)`: the deck's height 55 by the terrace, one long slope down to the Infernal's floor 34 by x 250) with the PATH
  down its middle (z MZ +- 4, half-step slabs so it's walked, lantern posts, pillars to the roof every 16 at +-9, lights on
  chains), and broken columns, braziers, bones, skulls on stakes about it; west of it the lake, `LAKE` 44 (11 under the deck;
  THE PIT KEEPS ITS OWN `PIT_LAKE` 14: sharing LAKE drowned its bottom five tiers, caught by the audit). The Infernal's road ends
  at the join (`lastOn`: west along z 90 from HEAD_X). The lake cavern gets the Infernal's biome. `cliff()` has seams of magma /
  shroomlight / crying obsidian. THE SKULL (`skull`, `SKL` 58, after the owner's reference): a cranium against the prison's face
  with two horns a side and three sockets a side, a long upper jaw gaping UP (`jawUp`), a lower jaw sagging to the lava
  (`jawLow`), a full row of teeth on both, great fangs at the tips and a canine behind (`greatFang`), weeping vines from the
  palate; the way in is still down its throat. `prison.breakable` covers the shore too. The fringe never cuts into the
  prison's rock. The audit (`InfernalPreview audit`) covers the moved prison again. `VERSION` 19.
- **Wall across the prison path (World; same 2.0.0)**: at the join the lake cavern's east cliff was drawn wherever
  `Infernal.out >= 0.95`, and on the path's own line out is 0.952 (I had guessed 0.93): a wall of cliff stood across the road
  inside the open cavern. It's drawn only where the Infernal really is rock (`out >= 1`). `VERSION` 20.
- **Posts in doorways (World; same 2.0.0)**: the great hall and the gallery stood a nether-brick post on the floor at every rib
  along their walls, whatever was behind it: one stood in the middle of every door that fell on a rib. Ribs are brackets up at
  the vault now, and the hall's wall lights hang from it. RULE: nothing on the floor along a wall that has doors (a chunk can't see
  the next chunk's wall to check). `VERSION` 21.
- **Prison finish pass + the desk in the doorway (World; same 2.0.0)**: `InfernalPrison.finish(f)` (last thing in `paint`, the
  mass only: both cell blocks, every hall, room and stair): PBB floors under walkable air are cracked / patched / gilded by a
  position hash, nether-brick floors cracked; a light on a chain from ceilings 5+ high (longer from 9+), a lone lantern at 4;
  a soul wall torch at eye height on whichever plain wall a spot stands against (4.5% of spots), a black / red wall banner
  higher up in rooms 5+ high. It reads only its own chunk and adds nothing that can be walked into. The RECORDS room's desk
  (5 slabs, lectern, cartography table) was drawn at `zin - sg * 3` = three blocks OUTSIDE the room, across its entry hallway
  wall to wall: `zin + sg * 3` now. `InfernalPreview stats` lists every material (was the top 40). `VERSION` 22.
- **Smaller skull (World; same 2.0.0)**: `InfernalPrison.SKK` 0.68 scales the whole skull (every measure in `skull()` is the
  skull's own and divided by K; about 40 long, 24 tall, was 58 / 36). The doorway (3 wide, 6 high) and the bridge's head room
  (8 either side, 7 high) keep their real size whatever K is, and a jaw is never narrower than the bridge it closes round
  (`skW`), so the tip fangs stand on bone beside the deck (at 0.68 they floated: the scan caught it). `VERSION` 23.
- **The big cleanup batch (Items, World, Bosses, Index, Deep, LimboBlackMarket, FAULTLINESMPJAR; same 2.0.0)**:
  THE SKILL TREE IS GONE: `plugins/FaultlineSkills` deleted, out of `Bundle.ORDER` and `tools/build_bundle.sh` (the loader changed =
  RESTART); its 4 Index achievements removed; `OutlawMirror.noSkills` strips every `faultlineskills:*` attribute modifier on join.
  Don't bring it back unless asked. THE MAGIC MIRROR IS OUTLAW-ONLY (`Items/OutlawMirror.java`, `outlaw-mirror:`): no recipe, no
  /givemirror, not in /itemsmenu; every ability holder carries exactly ONE (handed out on join / every 5 s, never breaks, can't be
  dropped, doesn't drop on death); anyone else's is deleted (inventory, cursor, ender chest). Menu: The Outlaws' Base
  (`outlaw-mirror.base`, default the Infernal castle's gate 4906.5 35 -4896.5 in the first Nether), The Overworld (where the
  mirror last took them from: player PDC `faultlineitems:mirror_back`, else spawn), World Spawn, Home (bed). The 3 s channel,
  cooldown and combat lock stay. INSANITY IS OFF (`Insanity.on()` = `insanity.bring-back`, default false; the old `enabled` key is
  ignored; `get` = 0, `force` no-ops); the Lucid Locket / Lantern of Sanity are now pointless. SOVEREIGN nerfed slightly
  (`abilities.sovereign.*`: speed x1.12, jump +45%, Strength I, air crits x1.15; `effect()` now downgrades our own endless effect).
  OUTLAWS: an ability holder IN A FACTION is not an outlaw (`Abilities.plain(uuid)` = in a faction (`factions()` every second,
  FaultlineKingdoms `kingdomOf` by reflection, `abilities.outlaws.not-in-factions`) or unhidden with `/hide` (saved `open: true`)):
  real name / skin / tab line / armour, no forced invisibility; `outlaw(Player)` is what Shroud and the rest ask; `/hide` toggles
  (it used to be an alias of /shroud). BOSS ARMOUR (`Enchants.armorDrop`, `boss-armor:`; on the Index's `fenchant bossdrop` hook = every
  boss with an Index entry): 5% a diamond piece with Protection III / IV (40% IV); Diamond Jacob 15% NETHERITE. Plain vanilla armour
  (Mending / Unbreaking go on in an anvil). ANVIL AUDIT: hook upgrades and Spectre Boots now use ONE of the right stack
  (`setRepairItemCountCost(1)`; a whole stack was eaten). SNIPER SCOPE (RangerGear; NOT an accessory): SPYGLASS item (PDC
  `faultlineitems:sniper_scope_item`; recipe ANA/DYD/AEA = amethyst, netherite ingot, diamond blocks, spyglass, ender eye; Pillagers
  0.25% `ranger-gear.scope-drop-chance`; `/giveaccessory scope`, /itemsmenu) fitted onto a BOW or CROSSBOW in an anvil (10 levels; bow
  PDC `faultlineitems:sniper_scope` + a lore line). Sneak with that bow in hand = Slowness VII (the deepest FOV zoom; clients with
  "FOV Effects" at 0 see none), target / distance / health in the action bar, and a full-draw shot flies x1.6 (damage divided back).
  MAP BOARDS (`Items/MapBoard.java`, `map-board:`, `map_boards.yml`, `/mapboard [list|give|remove <id>|redraw]`; items ONLY in
  /adminmenu slots 0 / 1 / 9): a 4x4 wall of invisible glow item frames with maps (512 px) of the whole Overworld
  (FaultlineWorld `MapApi.overworld(seed, x, z)`), Nether (`MapApi.nether` = the Infernal + prison; the rest sampled from GENERATED
  chunks, 3 a tick, cached in `mapboard_nether4.png` + `.at`) or Depths (FaultlineDeep `MapApi.rgb`), all by reflection. Every 5 s
  each player in that world is drawn as their skin's 8x8 FACE (skin PNG fetched async from the profile's texture URL; never
  outlaws, vanished, spectators, the invisible). Right-click a wall (clicked block = bottom-left); sneak + punch (admin) takes it
  down. UNTESTED on a real server (frames + map packets). `/start` (Index `Welcome.java`, `welcome:`; aliases whattodo, todo, bored,
  newplayer): a menu (Bedrock: forms) of 15 things to do, each click runs that feature's command; opens by itself 20 s after a
  FIRST join. `/questbook [page]` (aliases quests, quest, qb) opens the Quest Book menu; 12 new quests = a second page (39 quests).
  PRISON: `/prison` (alias /jail) rewritten: `jail <player> [cell|vault] [30m|2h|1d] [reason]` (offline players too: put in the cell
  when they join), `release`, `time`, `move`, `info`, `tp [inmate|cell n|vault|gate|pit]`, `bring`, `list [page]`, `lockdown`,
  `alarm`, `help`; sentences end by themselves (`sentences()` every second; freed players go to their bed / the world spawn);
  an inmate typing /prison sees their own cell, time left and reason. Any iron door in the prison opens by hand for anyone who
  isn't an inmate (not in lockdown). THE INFERNAL: the 12 paths out are GONE (`Infernal.PASSES` false; chunks painted before have
  their path blocks cleared via `oldPasses`), and the cavern is EXPANDED: `edge()` x `GROW` 1.9 everywhere but within ~55 degrees of
  due west (the prison side), eased over 45 degrees; `REACH` 1250 is the paint / build range. `VERSION` 24. Walk test 2,679 / 2,679,
  float scans clean. THE SANDWORM KING IS BACK (`Sandworm.java` restored like the Stone Golem: kind `sandworm`, `/sandworm`,
  Sandworm Drum recipe + Sandworm Fang (`burrowDash`), `Wild.sands` = biome key contains desert / badlands, natural 0.4% a minute by day
  on the sand, boss form, Index, /itemsmenu, OldGear keeps its items, boss books `sandworm_king`). The Dune Devourer / Frostmaw is
  NOT restored yet (a 1,150-line inner class of the old FaultlineBosses.java + its helpers).
- **The Dune Devourer + Frostmaw are back (Bosses, Items, Index; same 2.0.0; FaultlineSMP.zip)**: the `Dune` inner class
  of FaultlineBosses.java restored from before 2.0.0 (with its vultures / snow owls, the Talon and the Dune Idol; `/dune`, boss
  form `dune` / `frostmaw`). Natural: a survival player on the surface of a desert / badlands rolls `dune.spawn-chance` 0.0008
  a check (x8 in a Sandstorm), snowy biomes `frost-spawn-chance` 0.0006. 1100 hp, `defense` 0.35. NEW MOVES on top of the old
  ones: SPINE VOLLEY / ICICLE SPINES (red rings, spines burst, `spine-damage` 8), SINKHOLE / WHITEOUT COIL (pulls everyone within
  `coil-radius` 9 to the middle for `coil-ticks` 80, then erupts `coil-damage` 12; walk out against it), TRIPLE BREACH (phase 3:
  three leaps under three fighters, a spit fan at each top). NEW MODELS `tools/worm_models.py` (`dune|frostmaw_{head,head_open,
  body,tail}`, armour plates, ridges, glowing eyes, fangs; preview `tools/previews/worm_models.png`), new pack hash. /itemsmenu
  (eggs, Talon, Idol), Index entries (both + Vulture, Snow Owl, Talon, Dune Idol), OldGear no longer takes their items, boss
  books (`Enchants.DROPS` the_dune_devourer / the_frostmaw). MAP BOARD fix: the wall behind a board (and its frames: invisible,
  fixed, invulnerable) can't be broken, blown up, burnt, pushed or changed by mobs (`MapBoard.walls`).
- **RANKED TIERS (LimboBlackMarket `Ranked.java`, `ranked:` config, data `ranked.yml`, Index guide; same 2.0.0)**: tiers 1-8
  are earned in PvP. To climb from Tier N: kill `kills-needed` 3 DIFFERENT Tier N players, kill THE BEST of Tier N (the other
  Tier N player with the most TIER KILLS = kills of same-tier players made at their current tier; ties all count, so with
  nobody ahead any Tier N kill counts) and kill a Tier N+1, in any order = promoted (broadcast, title; progress reset). Dying to
  someone of YOUR OWN tier `losses-to-drop` 5 times in a row drops you one (Tier 1 can't drop); the run is kept across
  restarts until you change tier, and a kill on your tier or higher breaks it (`loss-reset-on-kill`). The same victim counts
  once every `same-victim-minutes` 30 per killer (both ways); creative / spectator killers never count. Tiers are still stored
  by TierManager (tiers.yml), so heads, /stats, /tierleaderboard read them; staff `/tier set` / `remove` reset the progress.
  `/rank [player]` (aliases ranked, tierprogress, progress), `/rank best [tier]`, `/rank help`. Tested (scratch `rk/RkTest`).
- **Ranked tiers v2: anti-grind + slow points (LimboBlackMarket `Ranked.java`; same 2.0.0)**: the climb is POINTS now
  (`kills-needed` 3): a DIFFERENT Tier N player 1 (each once per tier), a Tier N+1 1, higher 1.5; + kill the best of Tier N + kill
  a Tier N+1. A kill counts for NOTHING (either way; the killer is told why: `refuse`) when: the same victim within
  `same-victim-hours` 12 for that killer (saved as `_credited` in ranked.yml, survives restarts), same connection, same faction,
  the victim wore under `min-victim-armor` 2 pieces, or has under `min-victim-playtime-minutes` 30 played. ACTIVE = online or seen
  in `active-days` 7. THIN TIER (under `thin-below` 3 other active players at your tier): lower-tier kills give SLOW points
  (`slow.per-gap` [0.12, 0.05, 0.02] by tiers below, x`repeat-factor` 0.6 per slow kill of that same victim in `repeat-days` 7,
  x`daily-factor` 0.85 per slow kill in the last 24 h, at most `daily-cap` 0.35 a day, carried over a tier change); not thin =
  lower kills give 0. Nobody else active at your tier = the "best" goal is done; nobody active above = `alone-extra-points` 2 more
  points instead of the up-kill. Simulated: a lone Tier 3 killing six Tier 2s every 2nd day (+1 Tier 4 kill) climbs in 28 days;
  a lone Tier 6 farming Tier 4s, 78 days. `/rank` shows points, goals, the slow cap used today and who's still locked for you;
  `/rank tiers` = active players per tier. 1.x's `same-victim-minutes` key is ignored. Tested (scratch `rk/RkTest`, 15 checks).
- **Audit (LimboBlackMarket, Bosses; same 2.0.0)**: Ranked: killing the best of your tier when that kill drops them a tier
  now still counts as "killed the best" (decided before the drop); "active" read each offline player's save file from disk
  (`getLastSeen`) several times per kill: cached 30 min per player, a quit updates it. Bosses: the restored worm items' tag check
  reads the item's PDC without a meta copy. Checked clean: no unguarded `setVelocity`, no `getHolder()` copies, no
  `Slime.class` spawns.
- **The Infernal v2 + the Magmaw + the mirror in /adminmenu (World, Bosses, Items, Index; same 2.0.0; FaultlineSMP.zip)**: the
  Nether isn't dimlocked any more (owner). THE INFERNAL is a Nether biome ~1000 x 1000 (`Infernal.H` 500 = half-size of a
  power-4 superellipse with noise on its edge, `out(x, z)`), blending into the Nether round it out to `BLEND` 1.8 x that: the
  floor CLIMBS from the basin (`climb(o)`, up to ~+44) and the ceiling comes down (`roof`: gap 9 + up to ~118 by fbm, pinching
  shut over the last 0.3 of `out`), so the Nether's own biomes run down into it and it rises back into them; no fringe halls, no
  passes. Inside: terraces, 3D ledges / overhangs (`vn3` noise, only in spaces 14+ tall), floor-to-ceiling pillars, stalactites,
  vines, fire. The castle, statue, prison and their sky cuts are unchanged. `VERSION` 25 (chunks repaint; old outer chunks keep
  their old carving: delete those Nether region files for a clean edge). Walk test 2,679 / 2,679. THE MAGMAW = the Dune worm's
  third variant (`Dune.magma`, `summonDune(p, 2)`, `variant(s)`): blackstone / basalt plates with molten seams
  (`tools/worm_models.py` palette `magmaw`, `magmaw_{head,head_open,body,tail}`), NETHERRACK surface, its hits set you alight
  (`dune.magma-burn-ticks` 80), red bar / glow, flame / ash / lava particles, Cinder Wraiths instead of vultures (spawned 4 up,
  not 9: caves). Natural: every check a survival player in the Nether on solid ground with 3 air above rolls
  `dune.magma-spawn-chance` 0.0006 (x3 in `faultline:infernal`). `/dune summon|egg magma`, Magmaw Spawn Egg (MAGMA_CUBE_SPAWN_EGG,
  PDC `magmaw_egg`), /itemsmenu, boss form `magmaw` (moves renamed), Index `the_magmaw` + Cinder Wraith, First Blood, boss books
  `the_magmaw`. Pack hash 6576e6fc2049adedbcf560b7dbba49ca6cdbd095. The OUTLAW MIRROR is in /adminmenu slot 13 and admins
  (op / `items.abilities.admin` / the owner) may keep one (`OutlawMirror.mayKeep`); it's still only handed out to outlaws.
- **Audit (World, Bosses, Index; same 2.0.0)**: the Infernal's 3D ledges left floating rock (clusters of 3 to 8,500 blocks in
  mid-air): they only grow off the floor or the ceiling now (`thr` 1.08 in the middle; float scan: 0-1 left, an islet in lava).
  Nether portals are refused only in the biome itself (`noPortal`: `out < 1.05`; v2's blend ring reached ~950 blocks out, all
  portal-locked). The Magmaw never rises in the prison (`InfernalApi.inPrison`, asked by reflection: `inInfernalPrison`). Index
  `Weakness.byEntity`: three entries share the tag `faultline_dune`, so dying to the Frostmaw / Magmaw learned the Dune
  Devourer's weakness: a tag match now also needs the entry's `detect-name` to match the killer's name.
- **Bosses wouldn't enable (same 2.0.0)**: the restored Dune worms' `/dune` command was never put back in Bosses' plugin.yml, so
  `getCommand("dune")` was null and FaultlineBosses failed to enable on the live server (every boss down). Added. RULE: before a
  release, check every `getCommand("x")` has a plugin.yml entry (a script over all plugins found only this one).
- **/tier reset + no lower points at 6+ (LimboBlackMarket; same 2.0.0)**: `/tier reset` (limbomarket.tier) warns, `/tier reset confirm`
  copies tiers.yml + ranked.yml to `*.before-reset-<time>`, sets EVERY player on the tier list to Tier 1 (`TierManager.setAll`;
  new players read `default-tier` "1", the command warns if a server config says otherwise), wipes all ranked progress, tier
  kills, death runs and the 12 h locks (`Ranked.resetAll`), broadcasts it. From `ranked.no-lower-points-from` 6 up (0 = off),
  kills on lower tiers never give points, thin tier or not (`noLowerFrom`). From all-Tier-1, the ladder builds itself: the
  first to Tier N+1 finds nobody above (that goal = `alone-extra-points` +2 points) and nobody beside them (best = done), so
  they need 5 points from Tier N+1 players, or SLOW points off Tier N below 6. The first Tier 6 needs 5 DIFFERENT Tier 6
  opponents (3 once someone is at 7). Tested (scratch `rk/RkTest` 20/20; the test copy drops `final` from LimboBlackMarket).
- **Keeping a tier is stricter at the top (LimboBlackMarket, Index guide; same 2.0.0)**: `ranked.keep.*` (one number per tier 1..8):
  `losses-to-drop` [5,5,5,4,4,3,3,2] deaths in a row (`lossesToDrop(t)`; the old flat `ranked.losses-to-drop` key is ignored);
  from `lower-deaths-from` 6 up a death to someone up to `lower-death-range` 2 tiers below counts too (`countsAsLoss`);
  `inactive-days` [0,0,0,0,0,14,10,7]: no counted kill on your tier or higher (`Prog.lastDefend`, saved `last-defend`) in that
  long = down a tier (`decay()` every 10 min over the tier list, offline too; a missing clock starts at that check; promotions /
  demotions restart it). `/rank` shows the run limit and the time left; a warning on join under 2 days. Tested (scratch
  `rk/RkTest` 27 checks: 2 deaths at T8, a T7 kill on a T8 counts, a T4 kill on a T7 doesn't, 7 idle days at T8 -> 7).
- **Tier guide (Index guide.yml, LimboBlackMarket; same 2.0.0)**: `/guide tiers` = chapter "Ranked Tiers: Getting Each Tier"
  (how climbing works, what never counts, each tier's climb + keep rules, short-of-players rules, commands); `/rank guide` opens
  it. Keep it in step with `ranked.keep.*` / `no-lower-points-from` if those numbers change.
- **Tier Health replaces the inactivity timer (LimboBlackMarket, Index guide; same 2.0.0)**: the owner removed "keep fighting
  every N days" (`decay`, `inactive-days`, `last-defend` gone). KEEPING = TIER HEALTH (`ranked.keep.health` [5,5,5,4,4,3,3,2],
  read by `lossesToDrop(t)`; `Prog.losses` = health lost): a counted death to your own tier -1, an UPSET (killer up to
  `lower-death-range` 2 below, from `lower-deaths-from` 6 up) -`upset-cost` 2, a counted kill on your tier or higher heals
  `kill-heals` 1 (not a full reset any more; `loss-reset-on-kill` is gone); 0 = drop, full health at the new tier. /rank shows
  hearts. `/guide tiers` = "Ranked Tiers: Get & Keep" (every tier's get + lose). `release/RANKED_GUIDE_DISCORD.md` = the same guide
  as 3 Discord messages (each under 2000 characters). Tested (scratch `rk/RkTest`). Keep all three in step with the config.
- **/hide overhaul, the black ? skin, vultures as rigs, mobs spawn again (Items, Bosses, World; same 2.0.0; FaultlineSMP.zip)**:
  /hide (`Items/Hiding.java`; aliases unhide, outlaw) was BACKWARDS: outlaws start hidden, so typing /hide SHOWED them. Now
  `/hide` = into hiding (already hidden: status; Bedrock: a form with Show myself / Shroud / How it works, since Bedrock has no F
  key for the shroud), `/hide off` or `/unhide` = show yourself, `/hide shroud`, `/hide status`, `/hide help`. `Abilities.grant`
  clears the old `open` flag (a new outlaw is ALWAYS hidden) and `Hiding.welcome` plays the intro. BEDROCK OUTLAWS: Floodgate puts
  the Bedrock skin back AFTER join, over the mask: `Abilities.mask` checks every second that the profile still wears the mask
  (`wearing`) and masks again (at most every 5 s, `maskedAt`), keeping the newest real skin to give back; every invisible hidden
  outlaw is in the no-name-tag team `fl_shroud` (Bedrock clients draw invisible players' name tags). EXTRAS while hidden: SMOKE
  VEIL (ink + smoke burst going in, a flash coming out), SHADOW SENSE (someone staring at you within 24 blocks in sight = an eye,
  where from and how far in your action bar + a faint heartbeat; `abilities.outlaws.shadow-sense`), HUSH (sneaking = no footsteps:
  the entity silent flag, cleared on quit / disable / join; `abilities.outlaws.hush`), EXPOSED (after a player pops your totem, a
  private red boss bar counts down to fading back). THE BLACK ? SKIN: `outlaw_skin.png` is in the Items jar; a skin must be
  Mojang-signed, so the server uploads it to api.mineskin.org/v2/generate itself (`Abilities.blackMask`, multipart; on start and
  every 5 min, 6 tries; `abilities.outlaws.mask-skin.black` true, `mineskin-key` = a free key from account.mineskin.org if
  MineSkin asks for one; success sets `mask-skin.value/signature` + `black-done: true`; MHF_Question stays the fallback);
  `/ability maskskin black` tries again; any other /ability maskskin marks black-done (an admin's choice is kept). Untested live
  (MineSkin is blocked from the build container). VULTURES / SNOW OWLS / CINDER WRAITHS (`Bosses/BirdRig.java`, models from
  `tools/bird_models.py` = 8 parts each `faultline:bird/<sp>_<part>`, every part round its own joint; JOINTS there = `BirdRig.Species`):
  were a 2-frame flip-book. Now the phantom is invisible and a rig rides it: heading/pitch from its real movement (eased), banking
  into turns, soaring on a slight V with flexing tips and the head scanning the ground, flapping when climbing / slow / now and then
  (fast downstroke, the hand folds back on the upstroke, the body bobs), diving tucked, flaring with talons out at the bottom of a
  swoop, the head turned to its target, a flinch when hit (`birdHit`), and death = folds and tumbles out of the sky, then bursts into
  feathers / ash. Pose LOD: every 2 ticks within 48, 5 within 96, else 20. `vultures.model-scale` 1.0 (an old 1.3 reads as 1.0).
  BedrockFx `BODY` skips `bird/.*` (Bedrock sees the phantom stand-in). Checked: scratch `bird/BirdDump` (MockBukkit, every part's
  real matrix per tick through soar / climb / dive / strike / death) + `bird/render.py`. NO MOBS IN THE OVERWORLD: `FlatWorld` called
  `setSpawnFlags(false, false)` for Faultline_flat, which on 26.x reached every world. Removed (its own CreatureSpawnEvent handler
  already blocks natural spawns there), and on start every Overworld that has monster / animal spawning or the mob-spawning game rule
  switched off gets it back on (logged "[Flat] mob spawning was OFF..."). RULE: never `setSpawnFlags` / gamerules for one world.
- **Cosmetics harder, Presents open, Mythic netherite nerf, wisps gone (Cosmetics, Items, Events, Index; same 2.0.0)**: Seasonal
  tokens (Candy / Presents) drop 2%, 1 at a time (was 8%, 1-2; `Seasons.nerf` reads an old 0.08 / 2 as the new value), and every
  Seasonal Shop price is x`shop-price-multiplier` 4 (FaultlineCosmetics config, applied on load). PRESENTS OPEN: sneak +
  right-click a token whose season is `openable` (Presents by default) = one used up, `seasons.<id>.open-rewards` rolled top to
  bottom, first hit wins (`PRESENT_DEFAULT`: 0.4% a random winter cosmetic they don't own (broadcast), 1% Mythic Bag, 3%
  diamonds, 5% Goodie Bag, emeralds, carrots, iron, cookies, snowballs, else coal). MYTHIC GOODIE BAG: the Netherite Block is
  its own roll `mythic-goodie-bag.netherite-block-chance` 0.0005 (0.05%, was 10% of the table; an old 0.10 reads as new),
  Ender Pearls took its 10%. LANTERN WISPS ARE GONE (FaultlineEvents: `lantern-night.wisps.bring-back` false; leftover
  `faultline_lantern_wisp` displays removed on enable / EntitiesLoadEvent; Index Lamplighter achievement removed). Sky lanterns stay.
- **Mirror can be put away + the Outlaw Radar (Items, Index; same 2.0.0)**: dropping the outlaw Magic Mirror PUTS IT AWAY
  (`OutlawMirror.onDrop`: the dropped item is removed = no ground copies, player PDC `faultlineitems:mirror_put_away` stops the
  hand-out) until `/mirror`. `Items/OutlawRadar.java` (`outlaw-radar:` enabled / range 1000 / sweep-cooldown-seconds 20): every
  outlaw carries one COMPASS (PDC `faultlineitems:outlaw_radar`, handed out / removed from non-outlaws like the mirror, admins may
  keep one: /adminmenu slot 14); HELD = the nearest player in the world (not you, vanished, creative / spectator; hidden outlaws show as "Outlaw ???"):
  name, distance, arrow, above/below in the action bar, `setCompassTarget` (reset to spawn when let go), a ping that speeds up;
  RIGHT-CLICK = the 5 nearest in chat; dropping puts it away until `/radar`. Index entry "Outlaw Radar" (icon umbral_sonar).
- **The Skeleton Army nerfed to the ground (Raids, same 2.0.0)**: `FaultlineRaids.nerf(key, old, new)` (a server config still on the
  old default reads as the new one): 3% a night (was 5%), 2-3 soldiers (was 3-5), Bone Riders 10% (25%); health soldiers 20
  (30, = vanilla), Shieldbearers 24 (36), Wither Brutes 40 (60), the Commander 50 (80), the raid champion 150 (300); their arrows
  x0.8 (x1.3); the Commander's bow Power I (III), a move every 12 s (6), Arrow Rain 6 x 2 (14 x 4), Piercing Shot 5 (12, pierce 1,
  Slowness I 1.5 s, knockback 0.5), Disengage arrow 3 (6), Call to Arms = ONE soldier, cap 3 (6); the War Horn every 30 s (15) =
  Speed I 4 s only (`war-horn-strength` false brings back Strength); Shieldbearers block `shield-block-chance` 0.5 of frontal
  arrows (all); Shieldbearers / Wither Brutes carry wooden swords. These units are shared, so Skeleton Raids are easier too.
- **Cosmetics: the Mirror, outfits, audit (Cosmetics, Items; same 2.0.0)**: you can't see your own HAT / BODY (fake armour is never
  sent to the wearer), so `Cosmetics/Mirror.java` (`mirror:` enabled / on-change / seconds 12 / spin-degrees-per-tick 2.2): a MANNEQUIN
  (tag `faultline_cosmetic_mirror`, `setVisibleByDefault(false)` + shown only to its owner) with your skin, real armour and every
  cosmetic (HAT / BODY as the same `Renderer.fakeItem` equipment, NECK / BACK as ItemDisplays posed with `Renderer.pose`; Bedrock
  owners get the LEGS / FEET stand-ins) appears 2.6 blocks in front of you and turns; re-dressed every 10 ticks; gone after 12 s,
  14 blocks away, another world, or a click. Shown when you CLOSE a cosmetics menu after changing your outfit (`changed()` ->
  `outfitChanged`; switching Wardrobe tabs waits for the last close; Bedrock forms / commands show it at once), `/cosmetics mirror`,
  the menu's armor stand, the Wardrobe's slot 26 (`wardrobeMirror`). OUTFITS: 3 saved (`Data.outfits`, players.yml `outfits.N.SLOT`;
  menu slots 3-5 click = wear, shift = save; `/cosmetics outfit <1-3> [save|clear]`), RANDOM outfit (slot 45, `/cosmetics random`),
  HIDE OTHERS (`hide-others`, slot 53, `/cosmetics others [on|off]`: that viewer gets everyone's real armour, no displays;
  `Renderer.viewerChanged`), Bedrock home form has all four. AUDIT FIXES (`Renderer`): a BODY cosmetic over an ELYTRA hid the wings in
  flight (`glider()` = real chestplate shown instead); cosmetics on an INVISIBLE / shrouded / spectator wearer (`masked`) floated in the
  air and gave anonymous outlaws away: nothing is shown and their real armour goes back (state change caught in `tick`, `maskedNow`).
- **Mobility accessories + movement caps (Items, Index; same 2.0.0, `Items/MobilityGear.java`, `mobility:`)**: 11 accessories
  (vanilla item models): Sprinter's Anklet (+7% speed sprinting), Leaper's Band (jump +12%, safe fall +1), Zephyr Feather
  (mid-air double jump, 8 s; Breezes 3%, no recipe), Blink Sash (double-tap sneak = dash, 10 s), Wallrunner Grips (wall run
  24 ticks, jump kicks off), Featherweight Cloak (hold sneak falling = glide down, no fall damage), Tidal Fins (water speed;
  Drowned 0.5% + recipe), Stepper's Charm (step +0.5), Pathfinder's Charm (no slowdown on soul sand / honey), Skyward Charm
  (elytra rockets +40%), Rider's Spurs (ridden mount +15%). `/giveaccessory anklet|leaper|zephyr|sash|grips|cloak|fins|stepper|
  pathfinder|skyward|spurs`, /itemsmenu, Index. BALANCE: every accessory speed bonus together is capped at `mobility.speed-cap`
  +15%, jump at `jump-cap` +15%, step at `step-cap` +0.5 (a negative modifier `mobility_*_cap` removes the excess); ability
  cooldowns x`combat-cooldown-multiplier` 2 in combat; Rocket Boots hold at most `boots.rocket-combat-charges` 4 while tagged.
- **Hang glider exploit (Bosses, Items; same 2.0.0)**: the Ember Blade's Ember Dash pushed a gliding player along every 8 s (a free
  rocket, worst with the hang glider). Ember Dash is refused while gliding (any elytra). `Climbers.tick`: a hang glider's speed may
  only rise `glider.max-gain-per-tick` 0.15 a tick over last tick's (`gliderSpeed`); a bigger jump from any outside push (abilities,
  wind charges) is undone and its upward kick removed. Mobility accessories already skip gliding players.
- **Accessory art (Items, Index; same 2.0.0; FaultlineSMP.zip)**: the owner's own 16x16 textures for the Hermes / Rocket / Spectre
  Boots (item + Index icon). The 11 mobility accessories have their own icons (`faultline:<id>`, item + Index icon, glyphs
  small 58457-58467 / large 59481-59491); `MobilityGear.model` only uses them once `packHas` sees them in the pack players
  download (else the base item's vanilla look), and old copies are switched over every 10 s / in inventories.
- **Overwhelming bosses (Bosses, same 2.0.0, `bosses.overwhelm:`)**: one layer over every boss's own numbers. OURS: hits x`damage`
  1.5 in `FaultlineBosses.hurt` (after `damage-multiplier`), damage taken / `health` 1.75 (Wild.Boss.damage, Kraken / Jacob
  `damage`, the Dune head's EntityDamageEvent), move gaps x`tempo` 0.7 (Wild `end()`, Kraken `rest()`, Jacob `recover`; the Dune
  chains moves with no gap), and below `enrage-at` 25% ENRAGED (`enraged` flag per boss, `announceEnrage` = title + growl to
  everyone within 64): hits x`enrage-damage` 1.25 and gaps x`enrage-tempo` 0.7 more. OTHER PLUGINS' bosses (`Overwhelm.java`, by
  tag: `bosses.overwhelm.other-boss-tags`, default `DEFAULT_TAGS` = Queen / nest / abyssal queen, Bulwark, Great Hog, Rotbeard,
  Bone Commander / Champion, Zombie Captain, the 3 pirate bosses, Captain Hollow, Grubnash, the Rimeback, the Drowned King,
  Krampus, the Lantern Wraith, the Crimson Champion, the Chrome Runner, the Zombie Giant): their hits x damage (projectiles by
  shooter), damage taken / health (BigHealth's `hp_scale` read for the enrage share), enrage below 25% (tag `faultline_enraged`);
  their move timing is their own plugin's. `enabled: false` = all off.
- **Mace counter (Bosses, same 2.0.0, `Overwhelm.onMace`, `bosses.mace-counter.*`)**: a player's melee hit holding a MACE on any
  boss (our bodies / hitboxes / Bedrock stand-ins `OUR_BODIES` + the other-boss tags) is zeroed AND cancelled at LOWEST (some boss
  handlers forward the damage without checking cancelled), then a tick later the COUNTER: shield-block + anvil + sonic boom, a flash
  and crit ring at the hit, a red line back to the player, a sonic boom on them, the player put on `leave-health` 1 with absorption
  cleared, the TOTEM effect (`EntityEffect.TOTEM_RESURRECT` + Regeneration II 45 s, Absorption II 5 s, Fire Resistance 40 s; no
  totem used, no EntityResurrectEvent so TotemLimit doesn't count it), thrown back `knockback` 2.0 (fall distance reset), title
  COUNTERED. One counter per player per 10 ticks (the same swing hitting several hitboxes / forwarded copies).
- **Kraken overhaul + Old Inkjaw overhaul (Bosses, Index; same 2.0.0)**: KRAKEN: `speed()` x`kraken.speed-boost` 1.2; the SHOOTING
  ANIMATION `Kraken.fire(aim)` (head snaps back = `fireKick` in `rotBase`, beak open, squash, arm recoil, jig, kick backwards,
  bubbles) on the Barnacle Barrage, Ink Cloud and the new shots; a slow idle `sway` (yaw/roll in rotBase); `rotModel` = rotBase *
  facing(0). FIVE ONE-SHOT MOVES (`oneShot`: `damage.one-shot` 10000 MAGIC damage with the hitbox as source = armour /
  Protection / Resistance don't help, a totem still pops; once per 20 ticks per player): 15 ABYSSAL MAW (beak pull 80 ticks, red
  ring, snap = dead within bodyR 4.2), 16 KRAKEN'S HARPOON (aim lines on 1/2/3 nearest by phase, frozen for the last 12 ticks,
  then a lance down each: within 1.5 of the line = dead; also at sea), 17 THE CAGE (8 arms close a sphere r 7 round where the
  target stood), 18 DEPTH CHARGES (an orb on every fighter (+2 in phase 3), 70 ticks of swelling rings, implode r 4.5), 19 TIDAL
  GUILLOTINE (a red horizontal layer +-1.6 at the target's eye height, two arms sweep 34 round: change depth). Pool: 16 + 19 from
  phase 1, 15/17/18 from phase 2, doubled in phase 3; not at sea except 16. AIR BUBBLES seep up off the sea floor
  (`spawnAir(true)`: `seabedY` + 1.2), rise `air-bubble-rise` 0.014 a tick (ease in over 40), grow from 20% with a wobble, last up to
  900 ticks; Crushing Depths' bubbles still appear at the fighters' height (`spawnAir(false)`). PINK BUBBLE 75-100 (an old config's
  150 / 200 reads as 75 / 100), multiplied by `owHealth()` so the overwhelm layer doesn't shrink it. PHASE 3 calls OLD INKJAW
  (`callInkjaw`, `kraken.inkjaw-in-phase3` true; `Inkjaw.nextWithKraken` set around `wild.summon` so his constructor knows: no music
  of his own, "answers the Kraken's call"). INKJAW: every arm segment eases toward its pose on its own (`ay/ap`, the tip lags =
  rubbery whipping arms), a wave down each arm on its own clock, arms flare up like an umbrella on wind-ups (`flare`), stream
  behind him when he swims fast (`speedNow`), a bob, the shooting kick (`fire`: body back, arms out, ink + bubbles, a push back);
  speed x`speed-boost` 1.2; NEW moves BARRAGE 7 (3 bursts of 3 ink globs at everyone, `globTick`, `moves.ink-glob` 7 + Blindness),
  WHIRL 8 (phase 2+: spins, arms flat like blades, pulls in, `moves.whirl` 6), FRENZY 9 (phase 3 or with the Kraken: four warned
  slams in a row, `moves.frenzy-slam` 9); never the same move twice in a row. Compiled on both APIs; not run in game.
- **New-player grace + Bedrock install fallback (Kingdoms, Items; same 2.0.0)**: `Kingdoms/NewbieGrace.java` (`newbie-grace:`
  enabled / min-days 3 / max-days 7 / eligible-minutes 120 / ask-after-seconds 8, data `newbie_grace.yml` uuid -> until ms, 0 =
  answered no / ended): a player on their first join (or with no answer yet and under 120 min played) is asked once (Java:
  clickable [3 days]..[7 days] [No thanks], Bedrock: a form; re-asked each join until they answer) for 3-7 REAL days of grace:
  `FaultlineKingdoms.blocked` refuses PvP both ways and `protectedNow` counts it. `/grace` (time left / ask again), `/grace <n>`,
  `/grace no`, `/grace end` (twice within 30 s; never restarted); staff (`kingdoms.admin`) `/grace give <player> [days]`,
  `remove`, `reset` (may choose again), `list`. `/bedrockcheck install` falls back to `bedrock-packs.fallback-branch`
  (default this dev branch) for any file `main` answers 404 for (main has no bedrock/ folder).
- **Phantoms only in the Farlands (Items, same 2.0.0, `MobThrottle.onPhantom`, `mob-spawning.phantoms-farlands-only` true)**:
  a NATURAL / PATROL / REINFORCEMENTS phantom spawn outside the Farlands (`Farlands.in`) is cancelled at LOWEST; plugin
  phantoms (vultures, snow owls, cinder wraiths, bosses: CUSTOM / eggs / commands) aren't touched. Storm Phantoms (WildMobs,
  natural phantoms in the sky isles) no longer appear.
- **Broken YAML took two plugins down (Kingdoms, Index; same 2.0.0)**: the `/grace` usage line in Kingdoms' plugin.yml had an
  unquoted `: ` (whole plugin.yml unreadable = FaultlineKingdoms didn't load: no factions, PvP rules, tab prefixes), and the
  Kraken entry in index.yml had an unescaped `'` (Kraken's) inside a single-quoted string (the Index's entries didn't load).
  Both fixed. RULE: before a release, parse every .yml inside the built jar (unzip `bundled/*.jar`, `yaml.safe_load` each):
  quote any value containing `: `, and write `''` for an apostrophe inside '...'.
- **Outlaw Radar nerfed hard (Items, Index; same 2.0.0)**: held = "Someone ~300m ↗" only (no name, no above/below; distance to
  the nearest 100, "close" under 40), range 500 (`outlaw-radar.range`, an old 1000 reads as 500), the compass needle is
  re-aimed every 5 s at a spot up to 15% of the distance off; right-click sweep = only how many players are in range, every
  60 s (`sweep-cooldown-seconds`, an old 20 reads as 60).
- **Lag pass (World, Raids, Items, Index; same 2.0.0)**: the Infernal's chunk painting (`InfernalLife`) was done on the main
  thread, a whole chunk at a time, with `paint-ms-per-tick` 30 (more than half a tick). `Infernal.paint` / `oldPasses` are pure,
  so they run on a 2-thread pool (`painter`, at most 4 chunks in flight); the main thread only APPLIES the result: compares each
  block with a `ChunkSnapshot` and sets just the ones that differ, resuming across ticks (`Job.i`), within `paint-ms-per-tick` 8
  (an old 30 reads as 8). Raids: Bone Commanders are found by one scan at start + `EntitiesLoadEvent` (no full entity scan every
  10 s). Items `MaceRules.unbundle` / `OldGear.stripInside` and Index `Watch.illegal` read data components / the read-only PDC first
  and only copy item meta when there's something to look at. Measured in MockBukkit (11 plugins, 20 players with full shulker
  inventories): 1.41 -> 1.27 ms/tick. For the live server's real lag, ask for a spark profile link.
- **THE FARLANDS BUFF (Items, Raids; same 2.0.0)**: the owner: "buff the farlands by a shit ton". Through `FarNerf` (Items) and a
  `BUFF` table in Raids' `Elites.cfg` (any older default in a server config reads as the new value): every Farlands monster +150%
  health / +100% damage (`farlands.mob-health` / `mob-damage`, was +50% / +40%), Rim Depth up to another +150% / +100% at the border,
  Blood Rain 10% (+125% / +75%), Wall Crawlers 45% of spiders, packs 45%, max 6 near, drop 14; ghasts 40% (max 3 each), sieges 8%,
  Faceless / Echo Storm 4% (Faceless hits 10). SPAWNS: the Farlands have their own cut `mob-spawning.farlands-reduce` 0 (an old 0.5
  reads as 0) and the general `reduce` no longer applies there = full vanilla spawning. Raids: Elites 60% of Farlands Mutants too
  (`farlands-chance`), raid units 25% of spawns, spawn band 14 blocks of your height, Elite Captains 8% with x2.5 health. Elites stack:
  a Farlands Elite zombie is ~x5 health, x3 damage before Rim Depth. Insanity / nausea / the dread events' rates were NOT raised.
- **Jacob's phase 1 hitbox (Bosses, same 2.0.0)**: players said he "has no hitbox in phase 1". The hawk flies up to 1.6 blocks a
  tick and the model's displays are smoothed over 2 ticks, so the model trailed the real hitboxes by 2-3 blocks and arrows aimed
  at it flew behind them. While he rides (ARRIVE / P1) his and the hawk's hitboxes sit where the model is DRAWN (the position 2
  ticks back, `Jacob.lagged`) and are bigger: `jacob.hitbox-scale-flying` 3.0 (else `hitbox-scale` 2.3), `bird-hitbox-scale-flying`
  2.0 (else 1.4). RULE: a fast boss drawn with display teleport smoothing puts its hitbox at the drawn (lagged) spot.
- **Whole-server audit + lag pass (Items, Index, Kingdoms, Ships, Cosmetics; same 2.0.0)**: swept all 12 plugins for every
  pattern above (missing plugin.yml commands, unguarded setVelocity, Slime class spawns, meta-copy PDC reads, getHolder() copies,
  particles without data, unsafe data-file loads, entity scans on timers): all clean. Fixed: the Queen's orphan sweep scanned every
  entity in every world every 10 s (now every 2 min; startup + EntitiesLoadEvent catch the rest); DupeGuard reads serials inside
  shulkers / bundles from the data component (`innerUids`, Hit nested -2) and only copies the box's meta to find a copy's position
  once one is caught (it copied every box holding a serial every second); the Watch's 30 s illegal-item scan reads shulker contents
  from the component (`boxContents`); MobilityGear's per-tick loop only runs for wearers of the Grips / Zephyr / Cloak (`tickers`,
  refreshed every 10 ticks); by-name player lookups that could block on a Mojang web call (`/factions set|guest`, `/ship crew`,
  `/balloon remove`, `/mimicplayer hunt`) use online players + `getOfflinePlayerIfCached`; null top-inventory guards in the
  cosmetics Mirror and /start. MOCKBUKKIT CAVEAT: it doesn't fill item data components (getData(CONTAINER) is null on full boxes),
  so it always takes the slow meta path and profiles of component code there are wrong; KEEP the `c == null -> hasItemMeta() ? slow
  : empty` fallback. Profile (scratch `prof/Prof`, 11 plugins, 20 players): 1.56 -> 1.36 ms/tick in MockBukkit; the component
  savings only show on a real server. Tested (scratch `dg2/DgT`: a copy inside a shulker deleted by the slow path, and the fast
  path's position lookup deleting exactly the copy).
- **Water speed nerfed hard (Items, Index; same 2.0.0, `MobilityGear.water`, `water-speed:` enabled / efficiency-cap 0.12 /
  diving-gear 0.06 / tidecaller 0.06 / land-speed-kept 0 / dolphins-grace false)**: Diving Gear (Flipper, Gear, Abyssal, Suit) and
  Tidecaller boots no longer give Dolphin's Grace (`water-speed.dolphins-grace` brings it back); each gives a small
  WATER_MOVEMENT_EFFICIENCY bonus (`mobility_water_swim`) instead. Tidal Fins 0.45 -> 0.1, Shield of the Ocean swim 0.3 -> 0.06
  (`Balance.num`: old defaults read as new). Every faultlineitems swim-efficiency modifier together is capped at 0.12
  (`mobility_water_cap` negative). In water (isInWater / swimming) every faultlineitems MULTIPLY_SCALAR_1 MOVEMENT_SPEED bonus
  (abilities' Swiftwind / Sovereign speed, accessory speed, net of the speed cap) is cancelled by `mobility_water_speed`
  (checked every 10 ticks). Swiftness potions (Warlord) only reach water speed through efficiency, now small. Not touched: the
  Manta Glider's wake (a Deep creature), vanilla Depth Strider, Riptide.
- **Mirror overhaul + restore twins (Items, Index; same 2.0.0)**: the outlaw Magic Mirror's ONLY trip is a random safe DRY LAND
  spot in the Overworld inside `outlaw-mirror.land` (min-x/max-x/min-z/max-z, default -500..500; `tries` 24): `OutlawMirror.toLand(p,
  quad)` picks x/z, loads/generates one chunk at a time async, `land()` = top block (MOTION_BLOCKING_NO_LEAVES) solid, not
  liquid / waterlogged / leaves / `BAD` (lava, magma, cactus, fire, powder snow...), 2 passable blocks above, biome not ocean /
  river / great_sea, inside the world border; nothing found = no trip. Menu (27 slots): Anywhere (22) or a quadrant NW 10 / NE 12 /
  SW 14 / SE 16 (`MagicMirrorGuiHolder.quadrant`, north = -z); TeleportManager `startLandTeleport` (Target.LAND, `landQuad`). The base /
  Overworld-back / spawn / bed trips are gone (`toBase`, `toOverworld`, `mirror_back` removed; `outlaw-mirror.base` ignored).
  DUPEGUARD GROUND TWINS: a staff inventory restore after a death gave the player copies whose originals still lay on the ground,
  and dropping one = "DUPED ... kicked". A twin only counts when the original item entity is under `dupe-guard.twin-window-ticks`
  60 ticks old (real portal / chunk / lag dupes make both at once); older = the copy gets its own serial, no alert, no kick.
- **Mirror: Overworld or Nether, never the bed (Items, Index; same 2.0.0)**: the outlaw Magic Mirror menu has The Overworld
  (slot 21, anywhere) + the four Overworld quadrants and THE NETHER (slot 23, `OutlawMirror.NETHER` = quad 5): a random spot in
  `outlaw-mirror.nether` (default x/z -500..500) of `nether-world` (empty = the first Nether), `netherLand` = the first safe
  floor scanning y 32..118 (solid, not BAD, 2 passable non-liquid blocks above, no lava beside the feet). No bed trip (the
  BED target is unreachable from the menu).
- **/allevents: one switch for every weather + event (Items, Events, Deep, World; same 2.0.0)**: `Items/AllEvents.java`,
  `/allevents [off|on|status]` (aliases noevents, eventsoff; `items.allevents` op). The flag is the main world's PDC
  `faultlineitems:events_off` (survives restarts); Events / Deep / World read it through their own `Quiet.off()`. While OFF: every
  Overworld's rain / thunder cleared each second (clear duration topped up), PATROL spawns, natural wandering traders and
  `RaidTriggerEvent` cancelled; nothing of ours rolls AND anything running stops within a second, admin starts included:
  FaultlineEvents (roll, the running event, Nether / End nights stay day), Items Weather, Blood Rain, Long Night, Echo Storm,
  Stillness, Farlands always-rain (player weather back to clear), the Caravan, rim sieges / static storms, Krampus, Haunted
  Villages, Deep pressure / undertow, Acid Rain + Sulphur rain, eclipse / red tide, Bloom, Migration, volcanoes, the
  Glimmertide + Den Festival (`active()` false), the Wasteland's acid rain. Whirlpools and bosses aren't events (untouched).
  `/allevents on` = everything back (vanilla weather resumes on its own timer).
- **Audit (Items, Bosses, Raids, Deep, Ships, Events, World; same 2.0.0)**: checked clean: every getCommand has a plugin.yml
  entry, every setVelocity goes through a finite check (or is a zero / finite vector), no Slime class spawns, FLASH / EFFECT
  particles carry their data, no `getHolder()` copies or meta-copy PDC reads, data files load through SafeYaml, no entity scans on
  timers (the rest are startup / boss-end / event cleanups). Fixed: health set straight from a config value right after its max
  (wild minions, Rotbeard, the skeleton champion / brute / commander, Halcyon guards, Captain Hollow, mimics, chest Mimics,
  Skeleton Knights, dire wolves) is clamped to the real max (a config over 1024 would have thrown on the live server).
  `/allevents` / `Quiet.off()` are read at most once a second (they're asked on every spawn and on per-tick checks).
- **The mirror goes home (Items, Index; same 2.0.0)**: the outlaw Magic Mirror menu has THE OUTLAWS' BASE (slot 22, crying
  obsidian, `OutlawMirror.BASE` = quad 6, `toBase`): `outlaw-mirror.outlaw-base` "world;x;y;z;yaw" (empty = the Infernal castle's
  gate 4906.5 35 -4896.5 in the first Nether), chunk loaded async, lifted to 2 free blocks if it lands in a wall. Admins set it to
  where they stand with `/mirror setbase` (written to the config). Same channel / cooldown / combat lock as the other trips.
- **Outlaw effects flagged by the Watch (Items, Index; same 2.0.0)**: "ZombieEason (not an admin) has Strength II for forever from
  potion splash": a Strength II splash on a Warlord merges into his endless ambient Strength II, and vanilla keeps the endless timer
  but DROPS the ambient flag. `Abilities.effect` now swaps a same-level endless non-ambient effect back for our ambient one (every
  second), and `EffectWatch.mergedForever`: an endless effect whose last cause was a potion / beacon / conduit / arrow / food /
  cloud (none of which can give an endless one) is never flagged unless its level is `high-level`+.
- **Mirror + radar for outlaws only (Items; same 2.0.0)**: `Abilities.outlawMember(p)` = holds an outlaw ability and isn't in a
  faction (unhidden with /hide off still counts). `OutlawMirror.may` / `OutlawRadar.may` use it, so an ability holder who joins a
  faction loses both items at the next 5 s sweep (and can't use / get them back with /mirror / /radar); admins still keep one
  (`mayKeep`). The radar tracks the nearest survival / adventure player in your world within 500 (hidden outlaws included).
- **MACES ARE GONE + Bedrock Combat buffed (Items, Index; same 2.0.0)**: the owner: nobody can have a mace, ever.
  `MaceRules.gone(plugin)` = true unless the NEW key `mace.allow-maces: true` (old `mace.mode` / `really-remove` keys are ignored):
  `mode()` = "remove" = the 1.2.15 sweep (every mace in inventories, ender chests, containers, shulkers, bundles, entities, drops,
  loot, fishing deleted; the recipe removed; crafting refused) and NOBODY is exempt (`exempt()`: the `faultline.mace.bypass`
  permission and creative only count while maces are allowed). The mace limit is OFF (`MaceLimit.on()`), Stormbreaker is a mace
  and goes too, mimics never carry one (`Gear.mace` / `breachMace` nulled on capture and load). Don't bring maces back unless asked.
  BEDROCK COMBAT (`Kind.FROST`): attack speed +8 (was +4), air crits x1.4 (was 1.25), the free sprint knockback on EVERY hit
  (`sprint-hit-every` 1, was 2); `tuned` reads the old defaults as the new ones.
- **Mimic overhaul: never frozen, a full box, smarter fights (Items, same 2.0.0)**: STALL WATCHDOG (`MimicPlayer.stallCheck`,
  `mimic-player.stall-watchdog` true): a target out of reach (not within 3.2 in sight) and it hasn't moved 1.2 blocks in 2 s while
  it isn't meant to be still (boxed, eating / drawing, mining, climbing, flying, pot run) = level 1 throw the plan away + replan +
  a hop at them, level 2 out of a wall or `escape` (pearl to them / mine toward them / pearl out) else vanilla's pathfinder 3 s,
  level 3 a movement tech (`reachTech`) else vanilla's pathfinder 4 s; levels reset after 10 s unstuck (`/mimicplayer debug` logs
  each). `move()`: nothing clear = jumps a single block right ahead (strafing / spacing never passed stepUp), and after a second
  blocked hops where it wanted to go. `navChase` walks a PARTIAL path to its end before `farShot` (it stood at the start shooting).
  Walker `path-nodes` 4000 / `path-budget-per-tick` 12000 (old 2500 / 8000 read as new). COVER UP rebuilt (`startCover`,
  `coverTick`): it CENTRES in its cell first (teleports after 6 ticks; a block placed into its own hitbox pushed it out of the box),
  plans each side (theirs first): a support under the side cell over a hole, feet, head; then a CORNER at roof height on their side
  and the ROOF (the roof had nothing to be placed against = always missing); grass / flowers / snow count as open (`openCell`;
  `place()` now builds into replaceable cells, never fluids); cells a body stands in are retried (`bodyIn`), sealed after
  12 + 3 x plan ticks; hard+ patches a breached wall when they aren't in it. FIGHT: EDGE PUSH (normal+, `hazardDir`: lava / a 5+
  drop / the void within 3 of them, cached 10 ticks): circles to the side away from it and uses sprint hits (no crit jumps) so every
  hit knocks them toward it; AIM DODGE (hard+): strafes away from where their crosshair drifts; BOW WALL (normal+, `bowWall`):
  they draw a bow / crossbow at it from 7-40 with no shield up = feet + head blocks between them (5 s), then strafes out.
- **THE PRISON MOVED + THE MODERN PORTAL (World; same 2.0.0)**: the owner: the prison is OUT of the Infernal, somewhere in the Nether, and
  the only way in is their Modern Portal build (`resources/portal/modern_portal.litematic`, "Modern_Portal" by abfielder). `Infernal.PRISON_DX`
  -9000 (was -700): the prison stands alone at Nether ~-4630..-3840, -5070..-4620, (`prison.breakable` false covers its
  whole footprint, explosions / pistons spared). Vanilla portals can't reach it (the Overworld border +-10000 = Nether +-1250). Everything that
  joined it to the Infernal (the raised roof at JOIN_X, the prison road + its pillars, the open east end) is drawn only while
  `Infernal.LEGACY` (ThreadLocal) is set; the cavern's east end at CE is a cliff now. `Infernal.oldPrison(bx, bz)` = the OLD layout
  (prison at `OLD_PRISON_DX`, road, pillars, raised-roof air) and a repaint (`InfernalLife.VERSION` 26, `Job.gone`) fills each of those
  blocks still standing where the new paint draws nothing with `Infernal.rock`; with `infernal.repaint-on-update: false` only the old
  prison's own blocks change (`Job.onlyGone`); a player found in rock there goes to the castle gate. `InfernalPrison.paint(f, pxs)`;
  `landY` slopes from the deck (55) to `ModernPortal.PAD_TOP` (40) by x 222. prison.yml `layout: 2`: every inmate is put back in
  their cell once. The prison cave's biome is nether_wastes. `Infernal.touches` = the Infernal's box OR the prison's own box;
  `/fworld infernal build` covers both. THE MODERN PORTAL (`World/ModernPortal.java`, 46 x 56 x 71: an A-frame of quartz / magma
  pattern round a 19 x 20 portal on a stepped deepslate pyramid in a moat, chorus round it; its hidden redstone corner made inert):
  `cell(sx, sy, sz)` (pure) = the build, its SOUTH half (wavy line through z 35) broken like the Missing Chunks: rows of three torn
  sideways (the A-frame's faces tear up and down its slope instead, the portal plane x 20 never changes), missing cubes, magenta /
  black checker, Broken.DEBUG_BLOCKS, a floating copy 11 higher in pieces, chorus as magenta / purple glass; sand / gravel over nothing
  = sandstone / andesite. NETHER copy: drawn with the prison (`paintNether`, prison space NX 214, NZ 55, platform y 40) at the lake
  cavern's east end, the path climbs from it to the terrace. OVERWORLD copy: (4337..4382, 217.., 5965..6035) in the Missing Chunks
  (54 degree wedge, Chebyshev 6000), put in at runtime the first time each chunk loads (chunk PDC `faultlineworld:modern_portal`,
  most of the Farlands is already generated; the whole half gets ground filled under it); `Broken.height` keeps 30 round it flat.
  ROUTING (`onPortal`, LOW): standing in either copy's portal = the event is cancelled and you're `teleportAsync`'d (cause
  NETHER_PORTAL, which InfernalLife lets visitors through but never inmates) to the OTHER copy (`arrival`: Nether west of the
  plane facing the prison, Overworld east of it); any other portal whose from / to is within `ZONE` 450 of the prison is cancelled;
  no portal can be lit there or within 24 of either copy; entities never use ours. Both copies: physics and fluid flow cancelled
  inside (the portal blocks aren't a valid vanilla frame), lost portal blocks put back every 2 s with a player near; the Overworld
  copy can't be broken / built in / blown up (creative may). `/fworld portal [over|nether]`. BROKEN LANDS DETAIL (`Broken`): Missing
  Chunks get F3+G chunk-border glass pillars, the same tree at the same spot of every chunk that has one, x-ray chunks (glass over
  their ores), ghost blocks hanging in the holes, ore and bedrock under floating chunks with grass / a tree on top; Missing Texture
  gets checker posts, magenta glass, checker trees (wool crowns). Old chunks don't change. Walk test (InfernalPreview `stats`, now
  starting at the portal's arrival): 2,679 / 2,679 cells. NEEDS A RESTART (FaultlineWorld isn't reloaded by /faultline reload).
- **Modern Portal fixes + no prison dome (World; same 2.0.0)**: from the owner's screenshots. The build is ONLY the portal now
  (`ModernPortal.keep`: its ground, water, kelp, end stone, chorus, torches, low glowstone and the hidden redstone corner are left out,
  nothing below its base y 5; it stands ON the land: NY / OY = ground top - 4). No floating or torn pieces: the Overworld copy's south
  half only changes texture (checker, debug blocks); the NETHER copy is the plain build (`cell(..., false)`). A flight of polished
  deepslate stairs (`steps`) climbs each side of the stepped base in line with the path to the portal's sill. THE OVERWORLD COPY stood
  in a pit of old snowy Farlands walls (those chunks were made before the Broken Lands): every chunk within `CLEAR` 128 of it is now
  rebuilt from the generator the first time it loads (`Redraw.chunk` + `Life.fixFarlandsBiome` + loot, 25 ms a tick, chunk PDC
  `faultlineworld:modern_portal` = 2), then the portal goes on it. NO PRISON DOME: standing alone in the Nether, the lake cavern's
  4-thick rock shell and roof showed from the Nether's caves as a huge dome. Outside the old layout (`Infernal.linked()`) the cavern
  only has a low rim up to LAKE + 2 holding the lava in, no roof, and nothing hangs from where the roof was (chains, stalactites,
  lava falls). The prison is NOT sealed any more: anyone who finds it in the Nether can walk in (it still can't be mined).
  `InfernalLife.VERSION` 27; the prison's own chunks are always redrawn (even with repaint-on-update false).
- **Old Farlands chunks are rebuilt + Farlands audit (World, Items text; same 2.0.0)**: the live Farlands was generated before the
  Broken Lands / Outer Rim / datapack biomes, so "The Smear" etc. showed the old snowy walls. `World/FarRebuild.java`: the first time
  an OLD main-world chunk 3100+ out loads (chunk PDC `faultlineworld:far_rebuilt` missing; `isNewChunk` = marked and skipped) it is
  generated again (`Redraw.chunk`, Farlands columns only, block entities kept), `Life.fixFarlandsBiome(ch, true)`, new chests get loot,
  containers left over air are moved down onto the new ground with their items (`settleContainers`), Lost Villagers spawn
  (`Rim.villagers(ch)`, split out of `Rim.onChunk`), players in the new ground are lifted. Chunks with more than
  `farlands.rebuild.skip-inhabited-minutes` 30 of inhabited time are never touched (bases). Not round the Modern Portal (it rebuilds
  its own). `farlands.rebuild.enabled` / `ms-per-tick` 20. AUDIT (`tools/world_preview/Audit.java <seed> broken|far`, new spots along
  every wedge at 5600 / 7600 / 9400 and random wall spots): Upside Down lava pools poured off slope edges (`Broken.pool`: only where
  no neighbour is lower), Missing Texture checker cubes floated (now half sunk in the ground), Debug Fields blocks floated 3 up (now on
  the ground), the "ghost blocks" in Missing Chunks holes removed. What still floats is on purpose: the Missing Chunks' floating
  chunks and FarGen's floating chunks over the walls. Seeds 12345 + 777 clean otherwise.
- **The Watcher overhaul (Items, Index text; same 2.0.0)**: `FarlandsNight.FIGURE` = ~45 block-display parts (front = +z: the
  old one had its eyes on the BACK of its head), scale `WS` 1.1 (~4 tall): a long black coat with torn strips, hunched shoulders,
  arms hanging to the knees with pale hands and long fingers, black hair round and over a raw cracked face (pink terracotta),
  huge black hollow eyes in red rims with glowing red pin-prick pupils, a mouth gaping down past the chin. It creeps a third of
  the way closer every 3 s you don't have it in view (`creep`, never inside 22). Within `watchers.trigger-distance` 16, or
  staring at it `stare-ticks` 15 (1.5 s) = THE SCARE (`startScare` / `scareTick`, `scare-ticks` 80): music stopped
  (`FarlandsNight.SCARED` makes `Farlands.hushed` true), a roar + elder guardian curse, Darkness, then it jitters 1.3-2.7 blocks in
  front of your face while the screen flickers (Blindness on / off + player time night / day) with random creepy sounds; then it's
  gone and everything goes back (effects of ours removed, player time reset, `musicReset`). Index stat / discover as before;
  15% it's back behind you 10 s later. Bedrock: a dust figure with red eyes + the same scare. Preview: scratch `wr.py`.
- **Watcher v3 (textured model), the portal plaza, rebuild limit (Items, World, FaultlineSMP.zip; same 2.0.0)**: the block-display
  Watcher "looked AI". `tools/watcher_models.py <pack> --preview tools/previews` = 4 item models `faultline:watcher/body|head|arm_l|arm_r`,
  each round its own joint at model (8, 8, 8), front = south, hand-shaded textures (`textures/item/watcher/`: a raw bruised face with
  two uneven sockets and red pin-pricks, blood runs, branching cracks, nose slits, torn lip with teeth; a hanging jaw gaping down over
  the chest; cloth with folds and a hem torn into strips (alpha); lank hair plates; long pale fingers with dark nails). FarlandsNight
  draws them as ItemDisplays at scale 2 (`RIG`, 1 px = 1/8 block, ~3.6 tall) with left rotation rotY(PI) (item displays draw turned
  round), the head on `W_NECK`, the arms on `W_SHOULDER` (keep in step with JOINTS); the head twitches (`twitch`, roll) now and then and
  jerks all through the scare. Used only once `packHas("assets/faultline/items/watcher/body.json")` (main's pack has it), else the old
  block-display FIGURE. Preview `tools/previews/watcher_model.png`. THE PLAZA round the Overworld Modern Portal (`ModernPortal.surround`,
  r `PLAZA` 56, ModernPortal.VERSION 3 redoes it; Broken.height keeps 64 round it flat): grass, paths out from both stairs (polished
  deepslate with magma every 4, quartz edges, lantern posts every 6), crying obsidian + amethyst; the broken (south) side: missing-texture
  squares, debug blocks, chunk-border glass, whole chunks gone 12 deep to bedrock (never under a path or an obelisk); four obelisks
  (3x3 quartz shafts with magma inlay, tip + end rod), the south two in checker with their tips slipped a block. FarRebuild's
  `skip-inhabited-minutes` default 240 (30 skipped the chunks round the portal the owner tested in).
- **Watcher animation + Smear / Debug Fields detail (Items, World; same 2.0.0)**: `FarlandsNight.animate` (every 2 ticks, the textured rig;
  transformations with interpolation 2): uneven breathing (body y-scale, joints ride it), arms swaying out of time, the head hanging
  forward and lolling; looked at = the head cocks hard to one side and shivers; a creep step or a random moment = the head snaps over
  (`twitch` sets `tilt`); THE SCARE = both arms up reaching for your face, trembling, the head jerking. Rotation signs (after the
  rotY(PI) flip, model front +z): rotateX(-a) swings a hanging arm forward, rotateX(+a) tips the head forward. `Broken.smear`: a crack
  22 deep to bedrock at half the seams; per row and seam (`rh`) a tree dragged into a long log with leaves along it, a village wall
  stretched into a ribbon with a window line, a motion-blur ghost (the row's block, then a trail of tinted -> clear glass fading
  lower), a fence dragged long. `Broken.debug`: 64-block fields with light-grey border lines, each a different debug screen: the
  block palette on smooth-stone plinths, HITBOXES (wireframe cubes of chain, `chain(axis)` = iron_chain on 26.x else chain), the
  axis gizmo (red x / blue z / lime y from a white origin) over a coordinate grid, the light overlay (red / lime carpet, torches)
  with a missing-model cube. Audit clean (`Audit <seed> broken`). FarRebuild.VERSION 2 = old chunks redrawn once more for this.
- **Music no longer cut "out of nowhere" (Bosses; same 2.0.0)**: `FaultlineBosses.hearingBossMusic` counted anyone who had heard a
  boss's music for as long as that boss was alive ANYWHERE in their world, so after one fight every track (Farlands, Dark Ocean,
  Infernal, vanilla) was stopped every 2 s (`quietVanilla`) and the plugins' own music waited. `heardMusic` now records where they
  heard it (MUSIC_HEARD = kind, world, x, z) and it only counts within `bosses.music-hearing-radius` 250 of that spot; walking off
  drops it and stops that boss's own track (`faultline:<kind>.music`, Jacob's music1/2, RECORDS).
- **Don Lorenzo (admin only) + the Leviathan are back (Bosses, Items, Index; same 2.0.0)**: restored from before 2.0.0. DON LORENZO:
  the `Don` class, `Cutscene`, `Box`, Lorenzo's Ball, `/don`, boss form; ONLY admins summon him (`/don summon`, the Captain's
  Armband works only for `bosses.admin`, no natural / drop source; Index "admin boss"). Animation: every joint on its own spring
  (`DON_STIFF` / `DON_DAMP`, legs snappiest), uneven breathing, the walk lowest on footfalls with hip roll + arms swinging
  against the legs, leaning into turns (`turnLean`), idle beats (glance, shoulder roll, neck crack, foot tap), a bigger flinch;
  the arrival / talk stay on the plain ease. THE LEVIATHAN: `Leviathan.java` (RigMath instead of Lich), kind `leviathan` in
  `Wild.KINDS`, `/leviathan`, Abyssal Lure (recipe NPN/PHP/NPN, ocean / great_sea, Dark Ocean near the surface), Tidebreaker
  trident, natural spawns every 2 min roll (`Leviathan.naturalSpawns`), boss form. OldGear keeps their items. /itemsmenu: Lure,
  Tidebreaker, Leviathan summon, Armband, Ball. Index: Don Lorenzo, The Leviathan, Lorenzo's Ball, Tidebreaker, Captain's
  Armband, Abyssal Lure, Drowned of the Deep.
- **The Demon Eye is back + the Juggernaut (Bosses, Items, Index, FaultlineSMP.zip; same 2.0.0)**: THE DEMON EYE restored from before
  2.0.0 (`DemonEye`, `Shot`, `Servant`, the Twin Eye Staff + Shield of the Demon Eye (`Minion`, shield dash), `BossCommand` =
  `/demoneye summon|kill|give|item <staff|shield|arrows>`; the Suspicious Eye drops 0.05% from vanilla mobs, works at night in the
  Overworld). His settings are read ONLY from `demon-eye.*` (`ecfg`; `cfg` reads `bosses.*` first and his keys like `health`
  clashed). BALANCE (owner: Protection I diamond / netherite must beat him): his and his Servants' hits skip the global multiplier
  and the overwhelm layer, scaled by `demon-eye.damage-scale` 0.85 instead (`hurt`: `eyeHit`); 1000 hp, no overwhelm on his health.
  Unholy Arrows in his loot come from Items (`giveunholy`, 4-8). DETAIL: `tools/demon_eye_models.py <pack> [--preview]` (run with
  `/usr/bin/python3`: the default python3's Pillow is broken here): a round bloodshot eyeball of crossed slabs, darker back, a raised
  iris plate with a slit pupil + highlight in a dark lid crease, six 3-segment tapering nerve tendrils; the mouth form has a gaping
  maw with gums and jutting teeth (same model names / envelope); previews `tools/previews/demon_eye_model.png`, `_textures.png`.
  In game: a two-beat heartbeat pulse, a blink every 5-9 s, a recoil when hit, blood drips and a dark haze behind him. OldGear keeps
  his items + disc; `bossAlive` / the music stop know `demoneye` (and `don`); Index: The Demon Eye, Servant of the Eye, Suspicious
  Eye, Twin Eye Staff, Shield of the Demon Eye, First Blood; /itemsmenu: Suspicious Eye, staff, shield. No boss form for him.
  THE JUGGERNAUT replaced LEAPING (`Abilities.Kind.LEAP`, id `leap` kept so holders keep it; an original name, inspired by the
  owner's anime reference): endless Strength III (`juggernaut.strength-level` 3), takes damage / `juggernaut.resistance` 1.25
  (`onJuggernautHurt`), SCALE x`juggernaut.scale` 1.5 (`ability_scale`), MOVEMENT_SPEED x`juggernaut.speed` 0.9 (`ability_slow`).
  The Sovereign keeps the old Leaping jump + mace slam (and isn't a Juggernaut).
- **Five accessory slots + ten trackers (Items, Index; same 2.0.0; FaultlineSMP.zip)**: `AccessoryManager.SLOT_COUNT` 5,
  `AccessoryGuiHolder.SLOTS` {1, 10, 19, 28, 37} (the Wardrobe's list column rows 0-4; old 3-slot data loads as is; the
  background `wardrobe_0.png` from `tools/gui_assets.py` draws 5 slots). `Items/TrackerGear.java` (`trackers:`): ten tracking
  accessories sharing one action-bar line (every 10 ticks, only when one has something), hidden outlaws shown as ???, never
  vanished staff / spectators / creative, cooldowns x2 in combat. CRAFTED: Hunter's Compass (`huntercompass`, GRG/RCR/GEG:
  sneak = nearest player within 150, rounded to 25), Bloodhound Collar (`collar`, LIL/BDB/LIL: sneak = the last player who hurt
  you, 60 s). MOBS (player kills, no spawners): Scout's Lens (Pillagers 1%: look at a player within 80 = name, health,
  distance), Spider Sense Charm (spiders 0.6%: a player within 24 looking at you = warning + direction, 10 s), Owl Feather
  (Phantoms 2%: night, markers over players within 48 only you see), Ender Tracker (Endermen 0.5%: 5 min after a player kills
  you, sneak = them rounded to 50), Echo Bell (Wardens 10%: double-tap sneak = players within 40 traced 3 s, 60 s), THE
  ALL-SEEING EYE (0.02% any hostile mob, 2% Elite Captains, 5% the Wither; found = broadcast): `/track <player|off>` follows
  anyone online in any world with no range, the target is told something is watching them (no name), 60 s to switch target.
  AQUATIC: Abyssal Sonar Pearl (Dark Ocean creatures `faultline_deep_mob` 0.4%: in water, players in water within 200),
  Leviathan's Eye (`TrackerGear.bossDrop` from the Index's `fenchant bossdrop` hook: the Kraken / Abyssal Kraken / Leviathan 15%
  per fighter: in water or the Dark Ocean, the 3 nearest players within 400 by name). Vanilla item looks. Index entries,
  /itemsmenu, `/giveaccessory` names in `Piece.command`.
- **Audit: the Magmaw's pack, accessories in creative (Items, FaultlineSMP.zip; same 2.0.0)**: the Magmaw never showed: the pack had
  its models + textures but NO item definitions (`assets/faultline/items/magmaw_{head,head_open,body,tail}.json`); the code asks for
  `faultline:magmaw_*` and the client found nothing. Added; `tools/worm_models.py` now writes the item definitions too. Swept the
  pack: every model has a definition and every definition a model (1,146 each). RULE: a new item model needs
  `assets/faultline/items/<name>.json`, not only `models/item/`. ACCESSORIES: in MockBukkit both groups work (anklet speed, the
  compass bar), so the live report is likely testing in CREATIVE: the active mobility pieces (Zephyr, Sash, Grips, Cloak) only
  worked in survival / adventure and trackers ignored creative players. `MobilityGear.active` = anything but spectator (not flying /
  riding / gliding); trackers count creative players as targets. Both loops catch any error per player (`lastError`, first 5
  logged "[Mobility]" / "[Trackers]"). `/accessories check [player]` (others: op) = each slot, which mobility / tracker pieces count
  as worn, the last errors.
- **Audit: farmed tracker drops, the cloak, relog cooldowns (Items, same 2.0.0)**: tracker and mobility mob drops never come
  from mob farms: `TrackerGear.farmed(mob, trialToo)` = a mob from a spawner (trackers: trial spawners too; the Zephyr still
  drops from trial-spawner Breezes, its only source) or one tagged `faultline_env_hurt` (`onFarmDamage`: it took fall, lava,
  fire, contact, suffocation, drowning, cramming, freeze, magma, void... damage). Each tracker drops at most
  `trackers.max-mob-drops-per-day` 1 a day per player from mobs (player PDC `faultlineitems:trk_day_<id>`), and the All-Seeing
  Eye from a RANDOM hostile mob only once per `trackers.eye-random-days` 7 on the whole server (main world PDC
  `faultlineitems:eye_random_at`; the Wither / Elite Captain rolls aren't limited by that). The Scout's Lens can't aim at an
  invisible player (Spider Sense still warns about one). Featherweight Cloak: letting go of sneak in the air ends the "no fall
  damage" (it used to cancel any fall after a moment of drifting). Double jump / dash cooldowns survive relogging. Tracker
  memory maps are pruned every minute.
- **Buff: water gear, abilities, boss enchants (Items, Index; same 2.0.0)**: every number through an old-default reader (a server
  config still on any older default reads the new one). WATER (`MobilityGear.w`, `Balance.tuned`): Tidal Fins 0.1 -> 0.22, Diving
  Gear 0.06 -> 0.12, Tidecaller 0.06 -> 0.12, Shield of the Ocean swim 0.06 -> 0.14, `water-speed.efficiency-cap` 0.12 -> 0.3,
  `land-speed-kept` 0 -> 0.35 (35% of land speed bonuses work in water). ABILITIES (`Abilities.BUFF` map, read by Abilities.cfg and
  Engineer.cfg): Bedrock Combat attack speed +10, air crits x1.5; Juggernaut takes /1.4, speed x0.95; Engineer mines x1.75, turrets
  2.2 damage every 14 ticks, range 22, 5 hits, max 6, healer 1.5 within 10; Swiftwind x1.3, aim cone 18 / range 80 / turn 0.45 / 3
  bounces; Warlord + Resistance I (`warlord.resistance-level`, not the Sovereign); Sovereign speed x1.18, jump +55%, crits x1.25,
  slam share 0.65. ENCHANTS (`Enchants.tune` first numbers): Lifesteal 3.5%/lvl, max 1.5, 750 ms, PvP every 6th; Executioner +8%
  below 30%; Thunderstrike 6% / +4.5 / 11 s; Frostbite 6% / 6 s; Venom 9%; Bleed 8%, 2 s base; Cleave 15%; Arrowguard 7%; Thornhide
  6%; Swiftstride 3%; Vitality I below 50%, II below 75%; Featherstep 30%; Vein Miner 18; Autosmelt / Clearsight 75%. Index texts updated.
- **Tidecaller is Dolphin's Grace again (Items, Index; same 2.0.0)**: `Enchants.tidecaller(p, has)` (every second): Tidecaller
  boots in water = ambient Dolphin's Grace (`enchants.tidecaller.dolphins-grace` true, not tied to `water-speed.dolphins-grace`),
  but NOT in combat (a player fight within `tidecaller.pvp-off-seconds` 10 or `riptideLock.inCombat`): then our Dolphin's Grace is
  taken off at once and only its small swim bonus is left (`water-speed.tidecaller` back to 0.06; the buff's 0.12 reads as 0.06).
- **Outlaws stay anonymous everywhere (Items, LimboBlackMarket, Raids, Bosses, Ships, Cosmetics, Index, World; same 2.0.0)**: players
  worked out who the outlaw was from messages that named them while they were missing from the tab list. `Items/OutlawNames.java`
  (public: `name(Player)`, `name(UUID, fallback)`, `hidden(UUID)`; the set is rebuilt every second by `Shroud.tick` = shrouded or
  `Abilities.anonymous`) is the one place to ask; every other plugin has an `Anon` helper (reflection, re-found after a reload,
  falls back to the real name). "???" now in: the kill feed (an anonymous killer gets no kill line at all, like an invisible one;
  an anonymous victim is ???), rank up / down, quest + Ankh / loot / record / forge / Queen / treasure / boss-summon broadcasts,
  Index firsts and achievements, the Zombie Giant line, "mb all". Their join / quit lines are hidden and their chat name is ???
  (metadata `faultline_anon_outlaw`; admins still see "??? (name)"). `Abilities.factionCheck` asks FaultlineKingdoms at join, so a
  faction member holding an ability isn't treated as an outlaw for the first second. RULE: any new public message naming a player
  uses `OutlawNames.name` (Items) or `Anon.name` (other plugins), never `getName()`.
- **Spear Lunge 20 s (Items, same 2.0.0)**: every Lunge level (I-V) waits `pvp-limits.lunge-cooldown-seconds` 20 between lunges
  (`PvpLimits.lungeSeconds`: an old 5 reads as 20); the Lunge II = vanilla exception is gone (`lunge-vanilla-level` ignored). Mimics
  use the same 20 s (`lungeTicks`). Creative / spectator still aren't limited.
- **Bedrock Combat spears (Items, Index; same 2.0.0)**: Bedrock Combat's +10 attack speed made spears spammable. With a SPEAR
  (`*_SPEAR`) in the main hand it's only `abilities.frost.bedrock-spear-attack-speed` 0.5 (`Abilities.combatSpeed`, re-set the tick
  after every hotbar change / hand swap and every second); other weapons keep +10.
- **DonutCombat is back + 5-minute combat (Items, same 2.0.0)**: the owner is on DonutCombat 1.1.0 again. `PvpLink` prefers
  DonutCombat when it's enabled (else PvPManager): inCombat = its private `combatLog` map, tag = public `tagPlayer(Player)` (+
  `combatPairs` both ways), untag = private `endCombatForPlayer(UUID)`, dropPair = removes the pair from `combatPairs`, otherEnemies
  = its paired opponent if someone else, seconds = its `combatDuration` field. `combat-link.combat-seconds` 300 is FORCED into
  DonutCombat's live `combatDuration` every 10 s (its own config / reload can't undo it; 0 = leave it alone). The built-in tag
  `mimic-player.combat-tag.seconds` 300 (old 30 / 120 read as 300). DonutCombat blocks commands at HIGHEST + ignoreCancelled, so
  `/mball` (handled and cancelled at LOWEST) always runs. Softdepend DonutCombat. Tested with the real jar (scratch `dct/DcT`: tag 300,
  /mball in combat, both "mb all" = both out of DonutCombat's combat).
- **Engineer buff (Items, Index; same 2.0.0)**: through `Abilities.BUFF` (older defaults read as the new values): builds x3
  (`engineer.build-speed` 3.0 = 2 extra blocks a place), mines x2.25, turrets 3.0 damage every 10 ticks, range 26, 7 hits, up to 8,
  Healing Stations 2.0 within 12, up to 2, the Wooden Wall 11 x 7 (`wall-width` / `wall-height`, new keys).
- **The Sovereign has the Juggernaut too (Items, Index; same 2.0.0)**: a lighter one: SCALE x`abilities.sovereign.juggernaut-scale`
  1.25, no slowdown (`juggernaut-speed` 1.0), damage taken / `juggernaut-resistance` 1.2 (`onJuggernautHurt`), Strength II
  (`juggernaut-strength` 2, the higher of it and `sovereign.strength-level`). Code defaults only (not in the shipped config).
- **Combination charm hint (Items, same 2.0.0)**: the X recipes (Nightwatch / Wayfarer's / Fortune's) need FIVE DIFFERENT charms
  (`ImmunityCharms.onPrepareOurs` clears the result on repeats, e.g. 5 Soul Wards); the grid used to just show nothing, so players
  called it a bug. Now the viewer gets an action bar "<charm> needs 5 DIFFERENT charms. Missing: ..." (`hint`, every 2 s at most);
  the Ankh Shield says it needs one of each combination charm.
- **Combination charm recipes show right (Items, Index; same 2.0.0)**: the recipe book drew each X recipe with 5 copies of ONE
  charm (one "any member" ExactChoice in every spot), so players copied that and got nothing. The three combo recipes are
  SHAPELESS now, one ExactChoice per charm (any order, the book shows all 5 different), and the Ankh Shield has a fixed spot per
  combination charm (top Nightwatch, left Wayfarer's, right Fortune's).
- **THE WORLD REWORK: TerraformGenerator + the Ocean faction (World, Items, Kingdoms, Index, Raids, Bosses, LimboBlackMarket,
  FAULTLINESMPJAR; same 2.0.0; NEEDS TerraformGenerator 28.1.2 in plugins/ AND A BRAND-NEW WORLD)**: FaultlineWorld `depend:
  [TerraformGenerator]` (the loader softdepends it; compile-time jar `tools/lib/TerraformGenerator-28.1.2.jar`, never bundled).
  `WorldGen extends TerraformGenerator`: Terraform draws the inner world (its biomes, caves, ores, structures, its desert = the
  deep desert); our generator only draws Farlands columns (`ours(c)` = `c.farlands > 0`, our old painters through `Masked` = a
  Proxy ChunkData limited to those columns; our own bedrock, skin, ores there). `getDefaultPopulators` = a `Gate` that skips
  Terraform's populators in the Farlands, on builds, at the Ocean faction and at shrines. STEERING (`TerraSteer extends
  TerraformWorld`, per-thread `Bent` noise wrappers): the islands `Layout.ISLES` (A 0,-1600 / B -1450,950 / C 1450,950, r 900,
  further apart) are land, everything else deep ocean (the Great Sea), the Ocean faction forced deep, mountain ranges
  `Layout.RANGES` pushed up, climates (B hot + a wet jungle corner `JUNGLE_X/Z`, C cold / snowy, A temperate). `TerraHook`:
  puts the steer into Terraform's private `WORLDS` map (getDefaultPopulators + WorldInit MONITOR) and repoints
  `NMSChunkGenerator`'s TerraformWorld fields by reflection; `TerraHook.height(seed, x, z)` = Terraform's ground height.
  `FaultlineWorld.terraform()` sets TConfig (sea 200, no mushroom islands, no spawn flat). UNTESTED ON A REAL SERVER (the
  reflection + Terraform under the bundle loader). REMOVED: the Wasteland, the Deep Desert, the pyramids + underworld, illager
  cities, dungeons, roads, the Fibers (caverns, paths, builds), the abyss. BUILDS are placed per seed (`Sites.placed(t)`: FLAT
  builds search +-260 for flat dry ground, no overlaps; levelled by a distance field; greenery round them). THE FIBERS ARE THE
  OCEAN (faction 4, "The Ocean", BLUE; an old "The Fibers" / DARK_PURPLE reads as Ocean): `OceanFaction.java` at
  `Layout.OCEAN_X/Z` -1500, 2200 (deep sea between the jungle island and the Farlands, sea floor `SEABED` 136): the Ocean Base
  under a glass DOME (`DX/DZ` -1800, 2100, r 176, dry inside), a glass tube to PIRATE CITY on the surface, the Diving Tower
  (ladder from the sea down into the dome), the death statue on the open sea floor, KIRBY FEET (tiny easter egg), kelp
  forests, reefs, vents, stacks, ruins. Jungle: the Manepear TREE HOUSE replaced starry_night_town. SHRINES (`Shrines.java`,
  one per faction, a command block each, placed on flat ground per seed): Forge of the Mountain King, Temple of the Serpent
  (jungle), Frost Spire (ice), Temple of the Tides (ocean, an air bubble), Celestial Observatory (sky). `SeaDetail` = 659 sea
  landmarks (stacks, lighthouses, sunken towers, arches, whale falls, wrecks, vent gardens, kelp cathedrals); `FarDetail` =
  Farlands wall faces (vines, moss, lichen, ore streaks, amethyst, springs, scaffolds, hanging roots). Spawn = island A's
  nearest dry land (`FaultlineWorld.spawnSpot`); the sky kingdom gets `faultline:sky_isles` back over Terraform's ocean biome
  (`Life.fixFarlandsBiome`, chunk PDC `sky_biome`). The Zombie Giant spawns in deep caves now (`giant.chance`). Compasses ask
  `MapApi.home(faction)`. PREVIEWS: MockBukkit harness with a remapped Terraform jar (`tools/world_preview/TfInit.java`,
  `TfItf.java`, `tf_remap.py`; `IsoShot`), images `tools/previews/world2_*.png`.
  PvP (Items): maces back, 3 max (`mace-limit.max` 3), Wind Burst I-III, Density up to III, `mace.hit-cooldown-seconds` 20
  after every mace hit (a shield block counts), a bigger forge announcement; TNT minecarts x0.55 damage and never a one-shot;
  at most 5 TNT carts, 5 shulker boxes, 5 bundles in an inventory. Crystal / anchor PvP stay banned (rule only). Guide: "PvP rules".
- **World audit after the Terraform rework (World; same 2.0.0)**: `tools/world_preview/Audit.java` now checks the new world
  (placed builds + shrines, the Ocean faction's dome / tube / tower / rim, the spawn, each isle's middle and shore, 6 sea landmarks
  via `SeaDetail.feature`, 8 spots on the Farlands seam, the Farlands / Rim / Broken Lands spots) and counts a build's own floating
  details apart from real terrain faults. Fixed: (1) TERRAFORM'S SEA IS WATER UP TO y 200 ITSELF (`Layout.SEA`), ours stopped at
  199: a step of water against air along every Farlands seam and builds' sea cells; our fills (WorldGen, OceanFaction, Sites SEA /
  SEABED shapes) now reach SEA inclusive. RULE: the sea surface block is y SEA. (2) The Farlands' inner edge (0 < farlands <= 0.5,
  drawn by us) blends from Terraform's ground (`TerraHook.height`) to the walls (it used our old terrain: 40-block cliffs and
  Terraform's caves open into our sea); Farlands caves keep 3 under any sea floor within 2 blocks. (3) Levelling round FLAT builds
  closes a Terraform cave it cuts into (floating grass round the tree house / angel statue). (4) Shrine pads remove cliff overhangs
  left hanging in a 6-block band past the ease ring. (5) SEA builds (Pirate City: 447 x 266 x 397, its lower town hangs 60 blocks
  under the water) get rock down to the sea floor under each column's lowest solid block, ruins under the water keep their blocks
  (holes left lone blocks floating), and no cactus / cane / fire / farmland under the sea. (6) The glass tube now ends 8 short of
  Pirate City in a round shaft with a ladder up to a door and a landing on the surface (`OceanFaction.shaft`; it ran open into the
  sea under the city). (7) Sea landmarks follow the floor under each column (`SeaDetail.g`; whale falls / wrecks hung on slopes),
  whale-fall ribs are face-connected, none within 80 of the Farlands. (8) Farlands vines / glow lichen only on real rock. (9) Vanilla
  structures can't spawn on Farlands columns (`Life.onStructure`). (10) The mountain forge's firebox has iron bars over the lava.
  Accepted: FarGen's floating chunks and the Missing Chunks' floating chunks float on purpose; builds' own lanterns / chains.
- **Owner's first test of the new world (World; same 2.0.0)**: TREES IN BUILDS: Terraform's populators skip chunks within 14 of a
  build (was 4), and `Sites.heal` clears wood / leaves / vines from a FLAT build's open cells. A standing build's span is
  cleared of terrain above its floor (hills / rocks through statues). MOUNTAIN FACTION: its range is forced to Terraform's COLD
  climate (`TerraSteer.mountainClimate`: COLD_JAGGED_PEAKS / BIRCH_MOUNTAINS, never FORESTED_PEAKS, which looked like jungle) and
  island A is cold-temperate (taiga / birch / cherry, no jungle). The Giant Tower is at -1180, -1820 (off the range). ICE: its
  range push is gone; the ocean arena is removed. SLOPES: levelling round FLAT builds eases over `Sites.ease(drop)` (14 up to
  LEVEL 48 blocks, by the height difference, into water too) with banded fill (`strata`), and foundations are strata, not
  plain stone. TREE HOUSE turned a quarter clockwise (`Sites.TURNS`, `Schematic.read(..., turns)` + `turnState`).
  JUNGLE SHRINE: serpent heads joined to the corners (torches on top), vines facing the wall, a moat with lily pads and a
  bridge, jaguars and torch posts on the real ground. `JungleDetail` (Life.onChunk, first load, after Terraform's trees): roads
  between the jungle shrine, Himeji, the ghost statue and the tree house (dirt path, plank bridges, lantern posts) and detail
  round the jungle bases (ferns, bushes, boulders, broken pillars, ponds). OCEAN: NO DOMES (dome, tube, tower and shaft gone; the
  shrine's bubble is a prismarine hall). Everything under the water: the Ocean Base on the floor (top ~184), Pirate City (cropped
  at layer 211, `Sites.CROP`) and the death statue on the floor (y -20) of THE DROWNED PIT (`OceanFaction.PIT_*`, centre -1450,
  2450). `Sites.DRY` builds are dry and abandoned inside: an empty cell with solid build blocks above and below within
  `Schematic.ROOM` 14 is air, nothing there is waterlogged, open water beside it gets light grey glass. No crops / farmland /
  lit portals in any build (`Sites.FOOD`), wall torches / signs / ladders without their wall aren't placed. Prismarine paths with
  sea lanterns and lamp posts join base, pit, city, statue, shrine and feet; lamp pillars, glowing pit walls, more sea pickles.
  SKY: a land island "S" (`Layout.ISLES`, climate 3: low plains, no mountains) under the sky kingdom, the statue's island is
  shallower so it clears the land, and `Structures.stairTower` (2212, -1000) is a spiral stair from the land up to it.
- **Faster world generation + the stair tower (World; same 2.0.0)**: owner: "joining world and taking a while to load". TerraformGenerator
  asks its 3D cave noise for EVERY block from the ground down to the bottom (2 cache lookups each), and with sea level 200 that's
  80-100k noise calls a chunk. `FastTerra.noise` = Terraform's generateNoise, same steps and order, but cheese caves sampled on a
  grid (4 across / 4 up) and ravines (2 across / 8 up) and blended, the yBarrier / suppression / sea filters worked out once per
  column, "still solid" read from our own array (`-Dfaultline.fastterra=false` = Terraform's; any error = Terraform's from then
  on). `Touched` wraps the chunk in generateSurface and records the heights the painters wrote, so `settle` only reads those
  (it read all 150k blocks, with a String test per block). Island chunks 22.6 -> 5.5 ms in the harness
  (`tools/world_preview/GenTime.java <x> <z> <radius chunks>`), cave volume within 6%. THE STAIR TOWER (`Structures.stairTower`,
  `stairCell`): 9 wide, chamfered, a 2-wide stair round a 3x3 core in flights of 3 with 2x2 corner landings (12 a turn), underside
  stairs, lanterns, windows, chiseled bands, a mossy plinth skirt, vines, a door with steps on the west into the first landing, a
  top room with 4 arches, corbels and a deepslate-tile roof. The floor is raised 0-2 so a landing meets the top; the top floor is
  open over the last flight + landing (head room). `tools/world_preview/StairCheck.java` walks it from the door to the top.
- **Owner's second test batch (World; same 2.0.0)**: OCEAN: no glass round the dry builds any more (their insides are air,
  the sea stands still at the openings; `Schematic.ROOM` 24), ocean builds aren't ruined (`ruin` false: no holes, no cobwebs), the
  Ocean Base moved north to z 1935 (it hung over the pit wall) and has a foundation down to the floor (Sites: SEABED ocean builds
  get the FLAT foundation), the PATHS are graded runs (`OceanFaction.runs`: one smooth height per path from `floorSmooth`, eased,
  max 0.8 a block) drawn as a prismarine causeway with half-slab steps, railings, lamp posts, a viaduct on piers down the pit
  wall; nothing grows on or hangs over them (`nearPath` keeps the dressing off, `plant` clears kelp up the column). The ANCHOR is a
  real anchor (`anchor`: half-sunk crown, curved arms with flukes, rusty shank, stock, ring, chain out over the floor, coral). SKY:
  the ladder pillar is gone; `Structures.waterfall` = a spring basin on the castle island, a 4-wide channel to its east rim (the
  rim found with skyIsland's own wobble) and a curtain of falling water (`water[level=8]`) to a plunge pool on the land below.
  Islands higher: castle 420, ballroom 448, mooring 430, core 465, random isles 390-479, airships 482/490 (the statue's island
  stays: the statue reaches 511). JUNGLE SHRINE: the serpent heads stand on corner buttresses (down into the moat for tier 0), the
  sanctum sits on the top tier (was a block over it). TREE HOUSE: its own 40-tall cliff is STRIPPED (`Sites.STRIP_GROUND`,
  `NATURAL`: those palette entries = `Sites.STRIPPED` structure_void, never placed; above its floor the real ground there is
  cleared, below it stays) plus its little jungle trees / vines under layer 45; turned so its door faces west (TURNS 2). The angel
  statue is turned half round (TURNS 2) to face the castle. FLAT builds clear their CELLARS: empty cells under the floor with build
  blocks above and below (`Schematic.room`, solidRange now made for FLAT builds) are air. `Sites.unhang` removes thin overhangs /
  floating slabs (<= 12 thick, natural blocks, air under, ground further down) round FLAT builds, and `level` fills streams
  standing over a column instead of leaving water holes under the grass. ROADS: `FactionRoads` (first chunk load, from
  JungleDetail.paint) joins every land faction's places: jungle (shrine, tree house door, Himeji, ghost statue), mountain (shrine,
  castle, angel statue, the giant tower out at sea), ice (shrine, cathedral, sightless angel), sky (stair tower to the waterfall
  pool). Each is GRADED from Terraform's ground (eased, max 0.5 a block, pinned to the builds' floors), on a bank or a viaduct where
  the ground is lower, cut through rises, a bridge >= SEA+2 on piers to the bed over water, half slabs, posts + lanterns, trees over
  it cleared; a per-faction `Look`. Mountain builds get alpine surroundings (`JungleDetail.surroundings(..., mountain)`).
  `tools/world_preview/RoadsCheck.java` prints every road. Roads and surroundings only run on a real server (World blocks).
- **Sovereign nerfed 15% (Items, Index; same 2.0.0)**: every Sovereign bonus x0.85 through `Abilities.BUFF` (older defaults read as the
  new): speed x1.153, jump +46.75%, air crits x1.2125, its Juggernaut x1.2125 size and damage taken / 1.17, its mace slam share 0.5525
  (`sovereign.slam-share`, was the Leaping key's 0.65). The Strength level stays.
- **"Joining world..." forever: the Map Board starved chunk generation (World, Items; same 2.0.0)**: a thread dump of the live
  server showed every chunk-generation thread waiting on `Sites.placed`'s lock, while the thread inside it waited on
  TerraformGenerator's shared height cache (`ConcurrentLRUCache` read lock), which FaultlineItems' Map Board kept
  rewriting: it drew the overworld at full speed, one full Terraform height per pixel (262,144 for a 4x4 board; 291 s of
  CPU) and flooded our `TerraHook.HEIGHTS` cache (wiped at 200k = the builds' cached heights gone). Harness: placement 3.5 s
  alone, 28 s beside the map. Now: `TerraHook.warm(w)` (called after the hook in `onInit`) works out sites, shrines, faction
  roads and ocean paths on a thread of its own the moment the world is hooked ("[World] builds, shrines and roads placed
  in N ms"), `TerraHook.READY` / public `MapApi.ready(seed)`; the Map Board's overworld waits for it (up to 10 min), samples
  every `map-board.overworld.sample-every-pixels` 4 pixels, sleeps 5 ms every 64 samples, runs at MIN priority, uses
  `TerraHook.rawHeight` (no cache), and is saved as `mapboard_overworld<size>_<seed hex>.png` = drawn once per seed
  (`/mapboard redraw overworld` deletes it). RULE: nothing outside chunk generation may hammer Terraform's height maths.
- **Maces: no limit, 30 s per hit, three enchants (Items, Index guide; same 2.0.0)**: the mace limit is OFF (`MaceLimit.on()` reads
  a NEW key `mace-limit.limited`, default false; the old `enabled: true` is ignored; mimic deaths drop maces again). Hit
  cooldown `mace.hit-cooldown-seconds` 30 (an old 20 reads as 30). Only Wind Burst I, Unbreaking I-III and Mending
  (`MaceEnchants.allowed`; 2.0's five-key list reads as the new one): Density and Fire Aspect are stripped, Wind Burst II/III
  capped to I. Inventory-only rules unchanged.
- **/factions set all (Kingdoms; same 2.0.0, `Kingdoms/MassSet.java`)**: `/factions set all <1-5|none>` (`kingdoms.admin`) puts every
  known player (data.yml members + anyone online; Special Guests left alone) in that faction or none, pinned (`manual`). Java: a
  confirm chest menu (slot 11 CONFIRM, 15 CANCEL, drag guard, permission re-checked on click); Bedrock: a Yes/No form; console:
  add `confirm`. Logged "[Factions] X set everyone (n) to ...".
- **Main thread froze on a fresh world (World; same 2.0.0)**: the watchdog caught `Life.onChunk` -> `Sites.heal` -> `Sites.oy` ->
  Terraform heights on the main thread, then `FactionRoads.roads` waiting on the placement thread (145 s). Chunks that load before
  `MapApi.ready(seed)` now wait in a list (`Life.deferred`) and get their heal / roads / loot a few a tick (8 ms) once placement
  is done (an unloaded one is done on its next load), and `TerraHook.warm` also works out every build's floor height (`Sites.oy`).
  The 21:36 freeze in the same log was the console: the server thread blocked on log4j's full async queue (cmd QuickEdit "Select"
  mode pauses console output; ItemTag spams a line per inventory click, Chunky a line a second).
- **Water in the ocean bases (World; same 2.0.0)**: the dry ocean builds (`Sites.DRY`) only counted a cell as inside when a build
  block was within 24 above AND below in its column (`Schematic.room`), and nothing stopped the sea flowing in through doorways,
  so rooms had standing / flowing water. `Schematic.enclose` (DRY builds) = per layer, the empty cells the outside can't reach
  sideways; `Schematic.inside` = room() OR walled in with build above and below. `Life.onDryFlow` cancels water flowing from
  outside into those cells; `Life.dryFix` (once per chunk, chunk PDC `faultlineworld:dry_fix`, also on already-made chunks)
  clears water / kelp / seagrass there and dries waterlogged blocks ("[World] dried N blocks" in the log). Rooms with a
  doorway straight onto open water AND a ceiling more than 24 up still count as outside.
- **/drain (Items, same 2.0.0, `Items/Drain.java`, perm `items.drain` op, data `drained.yml`)**: `/drain [radius]` (default 32,
  max 96; aliases dry, drainwater) removes water, kelp, seagrass and bubble columns and dries waterlogged blocks in a sphere round
  the admin (15 ms a tick, loaded chunks only), and remembers the sphere: water flowing INTO it from outside is cancelled for good
  (`onFlow`, BlockFromToEvent HIGH; water poured inside still flows inside). `/drain list | undo | clear`.
- **Outlaw nerf + the tree house's floating bits (Items, Index, World; same 2.0.0)**: owner: "nerf all of it". `Abilities.NERF`
  (path -> {new, every older default}; applied after BUFF in `Abilities.cfg` / `tuned` and `Engineer.cfg` through `Abilities.nerf`,
  so a server config on any old default reads the new one): Bedrock Combat attack speed +4 (was +10), air crits x1.25, free sprint
  knockback every 2nd hit; Juggernaut Strength II, damage taken / 1.2; Warlord Swiftness I, no Resistance; Swiftwind x1.2, arrows
  cone 12 / range 56 / turn 0.3 / 1 bounce; Engineer build x2, mine x1.5, turrets 2 damage every 16 ticks, range 20, 4 hits, max 4,
  healer 1 within 8, one each, wall 9 x 6; Sovereign speed x1.1, jump +35%, crits x1.15, damage taken / 1.1, Strength I, slam 0.4.
  INVISIBILITY: hitting a player or being hit by one shows an outlaw for `abilities.outlaws.fight-reveal-seconds` 20
  (`fightReveal`, `onFightReveal`), a player popping their totem 600 s (was 300). TREE HOUSE: with its cliff stripped, what sat on
  the cliff (the mossy stone head, ~200 little oak trees) hung in the air (owner's screenshot). `Schematic.dropFloating(kept, 2)`
  marks every 26-connected piece that isn't the biggest and doesn't come down to the bottom 2 layers (`floating`, `floatingAt`;
  8,611 cells) and `finalBlock` leaves them out. New chunks only: the head already generated must be broken by hand.
- **Explorer maps froze the server (World, Items; same 2.0.0)**: a thread dump showed `ExplorationMapFunction` (a chest's
  explorer / treasure map) -> TerraformGenerator's `StructureLocator.locateMultiMegaChunkStructure` searching the world on the
  main thread for 30+ s. The datapack (`tools/world_datapack.py no_explorer_maps`, vanilla 26.3 files vendored in
  `tools/world_datapack/vanilla_26.3/loot_table|villager_trade`) overrides the 5 loot tables (shipwreck_map, underwater_ruin_big /
  small, abandoned_camp_common / secret) and the 10 cartographer map trades: a plain empty map instead. Until the new datapack is
  loaded (restart, then restart again), `Life.noMap` swaps those 5 loot tables (SHIPWRECK_SUPPLY / _TREASURE) on chunk load, on a
  right-click and on a break. Items: `Structs.near` (loaded chunks' `World#getStructures` only) replaces every
  `locateNearestStructure` (Haunted Villages, Treasure Sense, the mimic hunt's stronghold). RULE: never call
  `locateNearestStructure` / `locateNearestBiome` on the Terraform world; cartographer villagers still hold old map trades
  made before the datapack loaded.
- **Crash audit: nothing on the server thread waits for world generation (World, Items; same 2.0.0)**: a second watchdog dump
  showed the server thread BLOCKED in `Sites.placed` (the Faction Compass -> `MapApi.home` asked for the builds' places while
  `TerraHook.warm` still held the lock). `Sites.placed` / `Shrines.placed` now return an empty list on the server thread until
  the placement is done (`Sites.mainThread`), `MapApi.home` returns null until `ready`, and `KingdomCompass.target` caches its
  answer (it reflected + asked twice a second per holder). Every vanilla whole-world structure search is stopped on the Terraform
  world (`Life`): feeding a dolphin fish (`onFeedDolphin`; loaded dolphins lose their fish), throwing an eye of ender (filling an
  end portal frame still works), `/locate structure|biome` (players, console, `execute ... run locate`), and trading with
  cartographers while `FaultlineWorld.DATAPACK_PENDING` (this start wrote a new datapack; the old one with map trades is live
  until the next restart). RULE: no main-thread code may take `Sites` / `Shrines` / `SkyCity` locks or call Terraform's locators.
- **Background chunk work lighter (World; same 2.0.0)**: a spark profile showed a healthy 16 ms median tick but one 8 s freeze
  (none of our code in the screenshot). The automatic per-tick budgets were stacking (FarRebuild 20 ms + Modern Portal 25 ms + the
  Life / Infernal queues 8 ms each could fill a whole tick): FarRebuild `farlands.rebuild.ms-per-tick` 8 (an old 20 reads as 8,
  capped at 15), the Modern Portal's surroundings 8 ms. Admin-run rebuilds (`/fworld rim build`, `regen`, `restorebase`) keep 25.
- **No lava falls in the Infernal (World; same 2.0.0)**: lava poured from the cavern's ceiling (the Nether's own springs that the
  cavern opened up) and down the rings pillar. `infernal.no-lava-falls` true: `InfernalLife.onFlow` cancels any lava flow above
  y LAVA + 1 in the Infernal (not the prison, the castle's lava is frozen as before); `dryFalls(chunk)` (once per chunk on load,
  chunk PDC `faultlineworld:infernal_dried`, again after every repaint; snapshot read async) turns flowing lava above the lakes to
  air and a source with air under or beside it to rock; the rings pillar has a shroomlight / magma core now. Admin `/fworld infernal
  nolava [radius 160]` re-cleans the loaded chunks round you.
- **Outlaw mirror finds land + /mobspawns check (Items; same 2.0.0)**: after the world rework 0,0 is open Great Sea, so the
  mirror's Overworld box (-500..500) never held dry land and the trip failed. The DEFAULT box is now moved onto the world spawn
  (island A), `tries` 48, and no dry land found = the world spawn ("sets you down at spawn"). Admin `/mobspawns check`
  (`Items/SpawnCheck.java`): difficulty, the mob-spawning game rule, allow flags, spawn limits, mobs counting toward the cap,
  natural spawn attempts since start and which listener priority cancelled them, and a conclusion; with players in the main
  world and 0 attempts in 5 min it logs a warning with the likely cause (vanilla never fires a spawn event when difficulty,
  the game rule, a 0 limit or a full mob cap stops it).
- **Bedrock Combat -> Frostbite (Items, Index; same 2.0.0)**: the owner: the `frost` ability (id kept, holders keep it) is
  FROSTBITE now: every hit its holder lands (melee, arrows, tridents; mobs too, never armor stands / hitboxes / creative) =
  Slowness `abilities.frostbite.slowness-level` I for `seconds` 2 (refreshed each hit, never cuts a stronger one) + the powder-snow
  freeze screen (`freeze-screen`; freeze ticks held one under full = no freeze damage, thaws in ~3 s), snowflakes + a sound at
  most twice a second per victim (`Abilities.frostbite`). The old Bedrock combat (attack speed, air crits, free sprint knockback,
  sneak + F / `/ability pvp` toggle) is OFF unless `abilities.frost.bedrock-combat: true`; the Sovereign gets Frostbite too.
- **Client checks: hacked clients, ESP, through walls, movement hacks, exploits (Index, Items; same 2.0.0, `Index/ClientWatch.java`,
  `watch.hack-clients / esp / through-walls / block-reach / timer / nofall / jesus / blink / fastbreak / autoclicker / exploits`)**: all
  through `Watch.violation` / `record` = watch log file, `/watch log`, the Discord staff logs, ALERTs ping staff; nothing kicks.
  Bedrock + `faultlineindex.watch.exempt` skipped. HACK CLIENTS: `getClientBrandName` + registered plugin channels (namespace) vs
  `DEFAULT_HACKS` (Wurst, Meteor, LiquidBounce, Aristois, Impact, RusherHack, Future, Vape, Raven, BleachHack, ThunderHack, Boze, ...,
  x-ray / ESP / tracers / freecam / Baritone / XaeroPlus / seedcracker; `hack-clients.pattern` overrides) = ALERT once per join
  (2 s / 10 s after join and on every new channel); "vanilla" brand with fabric / forge / quilt / c: channels = LOG (spoofed); every
  player's brand + channels = an INFO line. A client that hides itself can't be seen this way. `/watch client <player>`. ESP (every 5
  ticks): a target player within 6-48 that's had no clear line (3 block-ray traces to head / middle / feet) for `grace-seconds` 3, the
  crosshair within `max-angle` 7 deg (+ half their width) of them while they moved across the view (> 0.8 deg) and the viewer turned
  with them (> 0.6 deg): 24 such samples (6 s) in 120 s = a violation (2 = ALERT). Skips glowing / vanished / spectator targets and
  viewers whose Items trackers or Outlaw Radar show players (Items sets player metadata `faultline_tracker` = ms each tick they're on).
  THROUGH WALLS: right-clicking a container / door / lever / button none of whose 7 sample points is in a clear ray from the eyes
  (another block of the same type, e.g. a double chest's other half, counts as clear); BLOCK REACH over the interaction range + 1.6.
  TIMER: > 26 movement packets a second 4 s running (only while TPS > 19.2 and ping < 400). NOFALL: the client says on the ground
  while dropping with nothing under it (`Watch.unsupported`) 4 moves running. JESUS: on the ground on top of a water / lava block
  with air above (no lily pad, no boat near) 10 moves. BLINK: > 9.5 blocks in one move. FASTBREAK: `Block.getBreakSpeed(player)` at
  BlockDamageEvent vs ticks until BlockBreakEvent of that block, < 60% - 2 ticks (blocks needing 6+ ticks). AUTOCLICKER: > 22 arm
  swings a second for 3 s (not within 1 s of digging). EXPLOITS (cancelled + ALERT): books over 100 pages / 1024-char page / 60k
  chars / 32-char title, sign lines over 384, creative items over 64 KB serialized, over 12 commands a second or a 2048-char command;
  anvil names over 50 = LOG. `Watch.violation` / `judged` / `cfg` are package-private now. Compiled; not tested in game or MockBukkit.
- **Sea creatures stay in one piece + lag (Deep, Index; same 2.0.0)**: the owner's screenshot showed Dark Ocean sharks' model
  pieces floating apart while they swim. Every model piece must RIDE its body: `DeepMobs.keepMounted` (every second per creature)
  puts any piece whose vehicle isn't the body back on it (teleport + `addPassenger`, then a forced pose; the count is logged every
  5 min as "[Deep] put N loose model parts back"), and the kelp hide / leech latch / blink move the body through `moveBody`
  (`RETAIN_PASSENGERS`). Creatures with no player within 110 send no pose packets at all. Index `ClientWatch.espTick` does the
  cheap crosshair-angle test before its 3 ray traces (only targets within 3x the allowed angle are traced). Not seen in game.
- **Richer ores the further out (World, Index; same 2.0.0, `World/FarOres.java`, `farlands.ores.*`)**: every Farlands chunk, new
  AND already generated, gets one extra ore pass (chunk PDC `faultlineworld:far_ores`), called by FarRebuild once the chunk is final
  (its redraw would erase ores). Richness r = 0 at Chebyshev 3300 to 1 at the border 10000: veins `veins-at-edge` 4 -> `veins-at-border`
  26 a chunk, the mix moving from iron / gold / redstone / lapis to emerald + diamond (24% of veins at the border, bigger veins),
  ancient debris from r 0.25 (~2 veins a chunk at the border), lone DIAMOND BLOCKS from r 0.45 (~1 per 12 chunks at the border),
  SHULKER BOXES of `faultline:chests/farlands_vault_deep` loot standing on cave floors from r 0.55 (~1 per 20), a NETHERITE BLOCK
  from r 0.8 (~1 per 50). Half the veins go in cave walls / floors (exposed), half buried; only natural rock is replaced (deepslate
  ores in deepslate / tuff / below y 0); chunks inhabited over `skip-inhabited-minutes` 240 are skipped; `ms-per-tick` 4 (chunk
  snapshot reads). Index `Watch.judgeXray` scales with `farRichness` (max stone per vein / (1 + 4r), min buried x (1 + r); debris
  out there counts stone, not netherrack), so honest Farlands miners aren't flagged. `/fworld regen` / `rim build` redraws erase
  the extra ores in what they redraw. Compiled on both APIs; not run in game.
- **The craftable Magic Mirror + the Outlaw Mirror (Items, Index; same 2.0.0)**: the outlaws' mirror is now the OUTLAW
  MIRROR (same PDC key `faultlineitems:magic_mirror`, red name, menu title "Outlaw Mirror"; `OutlawMirror.sweep` swaps an old
  "Magic Mirror"-named copy for a fresh one). NEW `Items/BedMirror.java` (`magic-mirror.enabled`): THE MAGIC MIRROR for everyone
  (CLOCK + model `faultline:magic_mirror`, PDC `faultlineitems:bed_mirror` = the outlaw sweep never touches it, stack 1, never
  breaks), recipe `faultlineitems:bed_mirror` GPG/PEP/GPG (glass, gold ingot, eye of ender). Right-click = the shared 3 s channel
  (`TeleportManager.startBedTeleport`, same cooldown, refused in combat) to YOUR BED ONLY: `BedMirror.bed(p)` = the respawn point
  in a NORMAL world with a bed block within 2 (no Nether / End / anchors / /spawnpoint / Spawn Pads), checked again at the
  teleport. Index: "Magic Mirror" (id `magic_mirror_bed`) + "Outlaw Mirror" (keeps id `magic_mirror`); /itemsmenu.
- **Simpler first join (Index, Kingdoms; same 2.0.0)**: "the system is a bit complex for beginners". A new player used to get the
  Index message, a "/start or /guide" line, the grace question at 8 s and the 15-topic /start menu FORCED open at 20 s (on Bedrock two
  forms on top of each other). Now: ONE chat line at 5 s ("The book you got is your Faultline Index. New here? Type /start"), a title
  at 20 s ("Welcome to Faultline / Type /start"; `welcome.auto-open` false = no forced menu; the old `open-on-first-join` key is
  ignored), and the grace question at 30 s (`newbie-grace.ask-after-seconds`, an old 8 reads as 30) as ONE Yes / No ("PvP Shield",
  yes = `max-days`; `newbie-grace.simple` false = the old 3-7 day pick). `/start` (`Welcome.open`) is now FIRST STEPS: 5 steps (open the
  Index, get into a faction (ticked when FaultlineKingdoms.kingdomOf > 0, by reflection), an Easy quest, sleep in a bed + the Magic
  Mirror, /grace) + "More to do" (`openAll` = the old 15 topics, with a Back arrow at slot 40) + "Full guide". Accessories topic
  says five slots.
- **Easier whirlpools + three ways up (Deep, Items, Index; same 2.0.0)**: the Depths opens every 6-12 min (was 10-20), stays 15
  min, 100-300 blocks from a player (old defaults read as new through `Journey.num`); when it opens, survival players within
  `whirlpool.hints.radius` 800 hear a roar + "about 300 blocks to the north-east" (no coordinates, `Journey.hint` / `vague`);
  `/whirlpool` tells players the same while it's open within 1500, else minutes until the next. Radar range 3000, identifies
  at 200. THREE WAYS UP from the Dark Ocean: (1) RISING CURRENTS (`Deep/Ascent.java`, `ascent:`): fixed columns at
  `ascent.currents` ("x,z", 16 defaults): a fake cyan beacon beam on the floor (per player, chunk sent), bubbles + long-distance
  dust; swim within 2.4 = lifted, after 40 ticks `Journey.upTop` (kingdom / bed / spawn); the Whirlpool Radar points to the
  nearest one while you're in the Dark Ocean. (2) BLUE OBSIDIAN portals light in the End AND `blue-obsidian.deep-worlds`
  [faultline_deep], underwater too (water cells become waterlogged LIGHT, water again on close); landing = dry land within
  `max-xz` 500 (End) / `deep-max-xz` 300 (Dark Ocean) of the WORLD SPAWN (0,0 is sea now). (3) The MAGIC MIRROR from the Dark
  Ocean: your bed, else the world spawn (`BedMirror.destination`, `magic-mirror.dark-ocean-spawn`). Untested in game.
- **The PvP Shield guard (Kingdoms, Index text; same 2.0.0, `Kingdoms/GraceGuard.java`)**: a player on new-player grace who tries to
  attack a player, open / break a container someone else placed (the Index's `faultlineindex:placer` block mark), pour lava / light
  fire / place TNT, an end crystal or a bed / anchor (outside the Overworld) within `guard.grief-radius` 10 of another player, or
  hurt someone's pet = cancelled + "Lose your PvP Shield?" (Java: a 27-slot menu, YES slot 11 / NO 15; Bedrock: a form): YES =
  `NewbieGrace.endNow`, NO = nothing, asked again next try (1.5 s between). SHIELDED CHESTS (`protect-chests`): a container a
  shielded player placed (either half of a double chest) can be opened by anyone, but nobody else can take or add items, break
  it (creative admins may), blow it up, burn it or hopper it (only the owner's own hoppers). ANTI-ABUSE (`anti-abuse.*`): one
  shield per connection (salted SHA-256 of the IP in newbie_grace.yml `ips`, loopback / LAN skipped), shielded players can't pick
  up a PvP kill's drops (item PDC `faultlinekingdoms:pvp_drop`, marked the tick after the death) or items another non-shielded
  player threw. HIGHLIGHT (`highlight.*`): shielded players glow green (main-scoreboard team `fl_grace`, only when they're in no
  other team; the glow is cleared when the shield ends, offline included, and on disable) + "🛡 Shielded" after the head tag and
  a green 🛡 in the tab name. Untested in game.
- **Outlaw abilities OFF, outlaws stay hidden (Items, Index text; same 2.0.0)**: `abilities.powers` (default false). Off =
  `Abilities.pw(p)` returns null, so every power check (Frostbite, Juggernaut size / Strength / resistance, Engineer recipes /
  build + mine speed, Swiftwind speed + homing arrows, Warlord effects, the Sovereign's slam / crits, Bedrock combat) sees no
  ability; Engineer turrets and Healing Stations stand idle (`Engineer.tick` returns), the recipes are undiscovered on join. The
  OUTLAW part (`of(p)`: invisible, anonymous ???, mask skin, out of the tab list, /shroud, /hide, Outlaw Mirror + Radar,
  reveals) is unchanged. Ability items' lore and /ability say so. `powers: true` brings everything back.
- **Audit (Kingdoms, Deep, Items, Bosses; same 2.0.0)**: whole-server profile (scratch `prof/Prof`, 11 plugins, 20 players with
  full shulker inventories) ~0.5 ms/tick in MockBukkit, nothing new on top (MaceRules / NestGuard lead only because the mock has no
  item data components). Fixed: the PvP Shield menu's YES said "You kept your shield" (closed before ending it); a null top
  inventory crashed the attack prompt; shielded-chest checks (every container click, hopper move, explosion) now return at once
  when nobody is shielded (`GraceGuard.anyShielded`, cached 1 s); PvP-kill drop marking only marks unthrown items 6 round;
  rising currents parse their config at most every 5 s; the Depths roar never builds a NaN direction; Blue Obsidian forgets a
  quitter's "from the Dark Ocean" flag; one Bosses meta-copy PDC read. New: `/grace who` (who's shielded online). Tested
  (scratch `gg2/GT`, InventoryMock.getHolder(boolean) patched by ByteBuddy into `gg2/patched`): 10/10.
- **Staff logs are embeds + more logged (Index; same 2.0.0)**: the logs channel no longer gets plain text. Every queued line is a
  `Discord.Entry(Cat, text, sec)`; `Discord.Cat` = 18 categories (Alerts, PvP & Totems, Deaths, Explosives, Grief, Watch, Creative
  & Game Modes, Valuables, Moderation, Whispers, Chat, Signs/Books/Names, Travel, Staff Commands, Console, Joins & Leaves, Server,
  Other), each with an emoji, title and colour. A batch (every 2.1 s, at most ~4800 characters, at most 10 categories) is one
  message with one EMBED per category (`embedsBody`: title + count, lines stamped `<t:sec:T>`, footer, timestamp), webhook name
  `discord.logs.username` "Faultline Staff Logs". Callers pass a Cat (`log(Cat, text)`, `post(Cat, text)`); old `log(text)` goes
  through `Discord.classify` (first emoji), Watch maps its kind with `Discord.watchCat`, Grief = GRIEF. Alerts, reports and
  `/discord test` are single cards (`cardBody`, the role ping stays in `content`). The public channel is unchanged (plain).
  NEW (`Index/StaffLog.java`, `discord.logs.extra.<key>`, all on, `throttle-seconds` 3 per player + kind): failed logins
  (ban / whitelist / full, AsyncPlayerPreLoginEvent), kicks, first joins, game mode changes back to survival / adventure (the Watch
  logs creative / spectator), totem pops + who they fought, the valuable gear a player dropped on death (`valuable()`: netherite,
  diamond gear, elytra, totems, maces, tridents, shulkers, enchants IV+, any faultline* item...), valuables dropped / picked up
  from another player, trades for valuables, sign text, books signed (title + first page), anvil renames, spawners / trial
  spawners / beacons / dragon eggs / portal frames / budding amethyst / conduits broken, world changes, Nether portals lit, and
  `/tpa`-type commands (`discord.logs.travel-commands`) from everyone. PvP kill lines now give the weapon and the killer's health.
  Tested (scratch `dlog/DT`: a local webhook, 8 categories in one message, valid JSON).
- **Troll Jail (Items, FaultlineSMP.zip; same 2.0.0, `Items/TrollJail.java`, `troll-jail:`, data `troll_jail.yml`)**: staff
  (`items.trolljail` op) `/trolljail <player> [minutes] [reason]` (aliases tjail, burgerjail), `release <player>`, `list`. The prisoner
  goes to a sealed 7x6x7 bedrock cell (one per prisoner: `troll-jail.x` + 16 x slot, `y` 480 (Bedrock can't see above y 511),
  `z`; chunk ticket while used), adventure mode, locked in place (can look round), can't use commands but `allowed-commands`,
  drop, build, get hurt or be teleported out; logging off = back in on join; their spot and game mode come back on release
  (`back` cloned). The SCREEN: two fixed invisible glow item frames (tag `faultline_trolljail`) on the north wall holding two maps
  (ids kept in troll_jail.yml) with a contextual `MapRenderer`; every tick `Player#sendMap` for each prisoner (fps `troll-jail.fps`
  20, max 20) = the owner's "I want a burger hehe" clip (406 frames, 20.3 s, the TikTok outro cut) from resources
  `trolljail/video.bin` (5.3 MB; "FLTX" + w/h/fps/count, map-palette bytes XORed frame to frame, zlib; made by
  `tools/trolljail_video.py`), decoded off the main thread on first use. Maps reach Bedrock players too. The SOUND
  `faultline:trolljail.burger` (FaultlineSMP.zip `assets/faultline/sounds/trolljail/burger.ogg`, 155 KB, stream) loops with the
  video, played at the prisoner (`World#playSound(Entity...)`: anyone near the cell hears it), RECORDS category, stopped on release.
  Chat line "X was sent to TROLL JAIL" (`announce`). FaultlineSMP.zip 25,767,911 bytes (24.6 MiB, under GitHub's 25 MiB), hash in
  Items config. Tested (scratch `tj/TJT`: 12 checks: in the cell, adventure, 2 screen frames, 406 frames decoded, 20 frames a
  second, real map colours, locked, /spawn blocked, /msg allowed, released back + game mode). Not checked in a real client.
- **The mimic climbs ladders (Items, same 2.0.0)**: on a real server `Material.LADDER.isSolid()` is TRUE (its collision box is
  full height), so the mimic treated every ladder as a wall: `blocks()` stopped it in front of one, `feetCell` / `standBlock`
  read a player on a ladder as standing one block higher, the walker's cell cache made ladders floors, and `startDig` /
  `diggable` mined ladders out of its way. Now ladders / vines (`Tag.CLIMBABLE`) never block, never count as a floor (scaffolding
  still does), are never mined, don't stop sight; the walker can go DOWN a ladder from the cell over its top (`standable` counts a
  ladder under you). RULE: never use `isSolid()` for "can the body pass here"; use `MimicPlayer.blocks`.
- **Mimic audit: pearls, boxes, rods, combos, pro kits (Items; same 2.0.0)**: PEARLS IN land `mimic-player.pearl-land-gap`
  4.5 blocks SHORT of the target (`pearlNear`: on its side, or 25 / 45 degrees round, a standable spot the solver really lands
  near), only from 18+ off (was 14, aimed right on top of you); following your pearl lands 3.5 short; `escape` pearls in only
  from 12+. THE BOX: only hard / godlike, under `cover-below` 0.3 health, no healing pots left, hit in the last 1.5 s, once every
  `cover-cooldown-seconds` 45 (`cover-up: false` = never); it NEVER pearls out of its own box (escape refused while covering /
  covered and 5 s after, eating in the box isn't interrupted by a pearl-out). RODS: gone from `farShot` (it hooked people it
  couldn't reach); the UHC rod hit only for hard+ uhc-style, 2% a tick, 8 s apart, never mid-combo; the mace grapple every 12 s.
  COMBOS (`comboing(m)`: it landed a hit in the last 0.9 s and wasn't hit since): no buffs / debuffs / snowballs / UHC techs /
  TNT, it chases straight after the knockback (strafe x0.35, spacing 2.7, faster step in) and sword styles sprint-hit instead of
  jumping for crits, so the W-tap chain keeps going. KITS (`kitGear`): Protection IV / Unbreaking III / Mending armour (Feather
  Falling IV, Depth Strider III boots), Sharpness 5 sword + axe, shield, Power IV bow, pickaxe, 16 gaps, 6 healing pots, 16
  pearls, 2 totems, Strength / Swiftness / Fire Res splashes, 8 wind charges, webs, blocks, XP bottles, a Wind Burst I mace
  when maces are allowed (`kit-mace`), NO rod (old 2 / 4 / 3 / 8 config numbers read as the new ones). PRO KITS (`proKit`,
  `PRO_DEFAULT`): a mimic of itzrealme / clownpierce (allround: sword, axe, crossbow, pots, mace), flamefrags (pot: Fire Aspect
  sword, 14 Healing II, buffs, debuffs), judelow (trapper: 32 webs, lava, TNT + flint, rod, Flame bow, 192 blocks, debuffs; uhc
  style), sharpness (sword) ALWAYS gets that netherite kit (not their real gear) and `pro-skill` godlike when no skill is named;
  `mimic-player.pro-kits.<name>: <sword|pot|allround|mace|trapper|uhc|none>` and `mace-players: [names]` add more. Never crystals,
  anchors or carts. Tested (scratch `mm/MT`, MockBukkit with `setRemoveWhenFarAway` / `setCanPickupItems` stubbed by `mm/P2`).
- **Sea Creepers + Sky Creepers (Items, Index; same 2.0.0, `Items/OddCreepers.java`, `wild-mobs.sea-creeper / sky-creeper`)**:
  SEA CREEPER (tag `faultline_sea_creeper`): a NATURAL Drowned in an ocean / river / great_sea biome rolls `chance` 8% and is
  replaced (next tick, CUSTOM reason) by a creeper with endless Water Breathing that SWIMS after the nearest survival player
  in sight within `range` 24 (3D velocity, `speed` 0.24 a tick, bubbles) and `ignite()`s within 2.6; "in water" = isInWater or
  water / kelp / seagrass / bubble column / waterlogged at its feet or head. Out of water a plain creeper. Drops 2x XP, 1-3
  prismarine shards, 5% a nautilus shell. SKY CREEPER (tag `faultline_sky_creeper`): a natural creeper at night on the surface
  rolls `chance` 3% (sky isles / above `min-y` 350: `sky-chance` 30%); 16 hp, gravity off, two flapping PHANTOM_MEMBRANE item
  displays as wings (tag `faultline_sky_wing` + `faultline_no_bedrock_fx`, non-persistent, swept on start / chunk load, remade
  for loaded sky creepers). It circles 5 over its target (`range` 32, `speed` 0.3), dives at the head every 3.5-6.5 s (x1.5) and
  ignites within 3; any entity hit = gravity on + wings folded for 1.5 s; never fall damage. Drops 2x XP, membranes, feathers.
  Ticked every tick from tracked sets (found again on EntitiesLoadEvent); errors logged "[Creepers]" (first 5). Admin
  `/wildmob seacreeper|skycreeper`. Index entries (enemies). Bedrock sees the creeper fly but not the wings. Tested (scratch
  `oc/OT`: wings, flight, hunting + dive to Alice, hit stun + recovery, wings gone on death, swims 16.8 -> 2.8 blocks to Alice).
- **THE SUNKEN HOLD (Deep, Items, Index; same 2.0.0; FaultlineDeepMusic.zip + FaultlineDeep.mcpack)**: the outlaws' base, moved
  into the Dark Ocean (the owner: "they want it in the depths"). `Deep/Hold.java` (pure, painted LAST in `DeepGenerator`, after
  Halcyon) + `Deep/HoldLife.java` (runtime). A dry superellipse CAVERN in the Abyss round `HX, HZ` = -1900, -980 (half sizes `A` 178
  x, `B` 218 z, centre z `CZ` -10), floor top `GF` -60 (bedrock -64..-62 untouched), a vaulted roof from a grid (`roof`, made at
  load: a dome falling to the walls, raised to cover the builds' tops + 7 with a 0.55-a-block chamfer slope, max `ROOF_MAX` 142 over
  GF), dug into a solid MASSIF (s < 1.2: the Abyss's water and the crust's caves filled to `up` - 7); the Sunlit Sea's floor rises
  to `UP` 108 over it (`Hold.weight` in `upperFloor`, R 262 + 90 blend). Inside, laid out like the Infernal: the CASTLE
  (`/hold/castle.litematic`, corner rel -122, 10, its gate north) and the CORPSE BRIDE statue (`/hold/statue.litematic`, the
  Infernal's "CorpseBrideSt123", NOT turned (its front = the schematic's +z = toward the castle and the road; the first build turned it, which put its back to the road: `HoldLife.VERSION` 2 redraws those chunks), on a dais at rel 6, -120), both re-themed for the deep (`THEME` /
  `STATUE_THEME`: prismarine / dark prismarine / deepslate / tuff / mud bricks, warped and pale oak wood, sea lanterns, soul lights,
  cyan for pink and blue for red, no free valuables (gold / diamond / emerald / netherite / iron blocks, beacons, conduits, dragon
  heads, TNT replaced); nothing waterlogged; a state the new block doesn't have falls back to the plain block: `Hold.state`).
  `Schematic.java` is a copy of FaultlineWorld's. The road (rel x 6) from the statue to the castle gate, the AVENUE (rel z -45)
  from the plaza east to the tunnel's mouth (6 bone ribs over it), lamp posts, a basin of sea lanterns in the plaza, ponds with
  sea pickles / seagrass (only in chunks with no build within 2), basalt pillars, amethyst, glow lichen, stalactites, hanging soul
  lanterns. TWO BLUE PORTALS on the plaza's south side (rel x -58 = the OVERWORLD, 70 = the NETHER; plane z -21, opening 11 x 15,
  crying obsidian frame, pillars, stepped arch, crown, braziers; the Nether one blackstone + gilded). `HoldLife` lays the
  `faultline:blue_portal` sheet + `faultline:blue_obsidian_lit` frame overlays (ItemDisplays, tag `faultline_hold_portal`,
  non-persistent) and LIGHT 13 while a player is within 80, ambient glow / hum; standing in the opening 1.5 s (creative at once) =
  the trip: `hold.portals.overworld` (empty = the Overworld's spawn, on its surface) / `hold.portals.nether` (empty = the Infernal
  castle's gate 4906.5 35 -4896.5 in the first Nether); 5 s before the next. No portal back on the other side (the Outlaw Mirror
  goes home). Frames / openings can't be broken (creative admins can), blown up or pushed. THE HIDDEN WAY IN: a heap of bone and
  rubble on the TRENCH's floor 4 west of its centre line where it crosses z `TZ` = HZ - 45 (`Hold.way()`, ~ -1480, -1025), a 2x2
  water shaft down through it, at its foot a dark oak DOOR (`DOOR_X`) in a wall across a dry tunnel 3 wide x 3 tall at y -60..-58
  under the Abyss's floor, running ~240 west (a deepslate sleeve round it, a half-slab step up at `STEP_X`) into the cavern through
  a ring of bone (`WALL_X`). Water never flows into a door, so the tunnel stays dry. `Hold.inside` (cavern + tunnel air) is in
  `Market.dry` (no Abyss darkness / pressure / eaten drops); the biome there is DEEP_DARK (no mobs spawn); music
  `faultline:deep.rlyeh` (Calamity's "R'lyeh, Theme of the Deep Abyss", the owner's file, 163.5 s, `Ocean.RLYEH_SECONDS`; in
  FaultlineDeepMusic.zip `sounds/deep/rlyeh.ogg` + the Bedrock FaultlineDeep.mcpack). The castle's / statue's water never flows
  (`HoldLife.onFlow` / `onLevel` in `still()`), and nothing flows from outside into the hold. OLD CHUNKS: the area may already be
  generated (a pregenerated Dark Ocean), so the first time a chunk of it loads (`touches`) without chunk PDC `faultlinedeep:hold` >=
  `VERSION` 1 it is generated again OFF the main thread into a Proxy ChunkData, diffed against a ChunkSnapshot (only the hold's
  columns), and the changes go in `rebuild-ms-per-tick` 8 a tick (block entities kept), then DEEP_DARK biomes, players in new rock
  lifted; chunks inhabited over `skip-inhabited-minutes` 240 are skipped; new chunks are just marked. Admin `/deep hold [tp|castle|
  statue|pit|overworld|nether] [player]`, `/deep hold build` (loads every chunk of it = rebuilds the old ones). Regions.nearAny keeps
  chimneys / stacks / ruins / details out, cave caches too. Items' Outlaw Mirror "Outlaws' Base" (empty `outlaw-mirror.outlaw-base`)
  = the hold's plaza (-1893.5 -59 -1012.5 in `outlaw-mirror.hold-world` faultline_deep), else the Infernal's gate. The Infernal's
  castle and statue in the Nether are unchanged. Audit: `tools/deep_preview/HoldAudit.java` (MockBukkit + the generator, ~980
  chunks): seeds 12345 + 777: 0 sea leaks, 0 build columns cut by the roof, roof >= 28 thick, no sea water within 30 of the cavern
  wall, a walk from the shaft's top reaches the castle gate, the statue and both portal openings (only through the door).
  Renders hold_top / hold_cut_*.png. NOT RUN ON A REAL SERVER (the portals' travel and the old-chunk rebuild are untested).
- **Grace really protects (Kingdoms, same 2.0.0, `Kingdoms/GraceArmor.java`, `grace-armor:` enabled / radius 4 / threat-seconds 15)**:
  players on grace (new-player PvP Shield or faction / server grace, `protectedNow`) were still killed by players through things
  `blocked()` never saw. Now: any damage with a player behind it (LOWEST and again at HIGHEST, in case another plugin un-cancels)
  and anything a player sets off with no owner traced (TNT minecarts, end crystals, TNT, fireworks, wind charges, lightning, bed /
  anchor BLOCK_EXPLOSIONs) is cancelled; knockback from them is cancelled (no knocking off ledges / into lava) and fishing rods
  can't hook them; for `threat-seconds` 15 after a player went for them, fall / fire / lava / suffocation / drowning / void /
  falling blocks / potion damage is cancelled too (void = set back on top of the world spawn). Lava / powder snow poured, fire
  lit, TNT / fire / magma / webs / dripstone / anvils / sand / gravel / beds / anchors / crystals placed within 4 of someone on
  grace are refused (creative may). Every second each player on grace is taken out of the combat tag (Items' `PvpLink.untag` by
  reflection), so a combat-log kill can't happen. A grace player still dying to a player logs "[Grace] <name> died while under
  grace (credited to X): CAUSE by TYPE" in the console. Compiled on both APIs; not run in game.
- **No mimics round players on grace (Items, same 2.0.0)**: a Farlands wild mimic (the Hush) never starts for a player who is on
  grace (FaultlineKingdoms `protectedNow`, read by reflection: `Farlands.onGrace`) or with anyone on grace within
  `farlands.mimics.grace-radius` 96 (also for `/farlands mimic`); a Hush waiting to bring one ends if someone on grace comes near;
  a wild mimic already out vanishes in smoke when anyone on grace is within 96 of it (checked every 2 s).
- **Outlaw abilities + trackers removed, 2 held trackers, 50 cosmetics, spear 5 s (Items, Index, Cosmetics, FaultlineSMP.zip,
  FaultlineCosmetics.mcpack; same 2.0.0)**: `Abilities.powers()` is always false (the config key is ignored): no ability powers
  ever; the outlaw identity (hiding, ???, /shroud, /hide, the Outlaw Mirror) stays. The Engineer builds and the radar left
  /adminmenu. TRACKERS: `TrackerGear` (10 accessories) and `OutlawRadar` are DELETED (`/track`, `/radar` gone); OldGear deletes
  their items (`TRACKERS_GONE` faultlineitems keys) from inventories, ender chests, containers AND the accessory slots;
  `FarmCheck` keeps the mob-farm marks (`farmed`, tag `faultline_env_hurt`) for MobilityGear. NEW `Items/PlayerTrackers.java`
  (`player-trackers:`), two HELD items, not accessories: SEEKER'S COMPASS (COMPASS, PDC `seeker_compass`, recipe IRI/RCR/IPI):
  right-click = 1 redstone dust, the nearest player in your world within 1500 (rough distance to 25, direction, above/below),
  the item's lodestone needle points where they stood; 20 s cooldown, x2 in combat; never vanished / creative / spectator,
  hidden outlaws = ???. VENGEANCE COMPASS (RECOVERY_COMPASS, PDC `vengeance_compass`, recipe B/BRB/F): 10 min after a player
  kills you, held = your killer's live distance + direction (same world); the vanilla needle = your death spot. Index entries
  (weapons), /itemsmenu. COSMETICS: `tools/cosmetics_more.py` = 50 more (18 hats, 10 neck, 12 back, 10 body; icons drawn from
  the model; `build()` picks the smallest atlas), hooked into `cosmetics_assets.py` with seeds 200+ (the old ones are
  byte-for-byte the same). Cosmetics config: 14 Halloween shop, 14 Winter shop, 22 `boss-drop: true`; `cosmetic bossdrop
  <player> <entry>` (dispatched by the Index's Museum on every boss defeat per fighter) = `boss-drops.chance` 0.05 for one
  random boss-drop cosmetic they don't own (broadcast). FaultlineSMP.zip 25,969,550 bytes (~240 KB under 25 MiB). SPEAR:
  `pvp-limits.lunge-cooldown-seconds` 5 for every Lunge level (an old 20 reads as 5). TNT minecarts unchanged (owner).
- **The Vampire model, the loading-screen shield, Zombie Captain nerf, 20 achievement cosmetics (Items, Raids, Bosses, Index,
  Cosmetics, LimboBlackMarket; FaultlineSMP.zip + FaultlineCosmetics.mcpack; same 2.0.0)**: THE VAMPIRE is a jointed model now
  (`tools/vampire_models.py <pack> --preview tools/previews`: 8 item models `faultline:vampire/<torso|head|eyes|arm_l|arm_r|leg_l|
  leg_r|cape>`, each round its own joint = `JOINTS` there = `VampireRig.J_*`; an original gothic noble: pale face, widow's peak,
  red eyes, fangs, pointed ears, tailcoat with gold scrollwork over a red brocade waistcoat, cravat + pin, gold epaulettes, chain
  + medallion, red lace cuffs, rings, long black claws, boots, a high red-lined collar, a torn scalloped cape with a bat emblem).
  `Items/VampireRig.java`: 8 ItemDisplays (tag `faultline_vampire_part`) teleported to the wither skeleton's feet with yaw 0, posed
  in the world frame (translation = R(yaw) * joint chain, rotation = R(yaw) * joint * rotY(PI)); walk cycle from the distance it
  covers, lean, cape streaming with speed, breathing, head turned to its prey, hisses, a claws-first lunge on every hit
  (`onVampireHit` -> `lunge`), death = crumples and shrinks into ash (`dyingRigs`); the eyes are their own display at brightness 15
  (glow in caves). Only when `packHas("assets/faultline/items/vampire/torso.json")`; the body keeps its leather outfit + head for
  Bedrock, and Java players get it hidden by `sendEquipmentChange` (on `PlayerTrackEntityEvent` and every 10 ticks). Poses every 2
  ticks with a player within 96, else every 10. The bat form is unchanged. Killing one = Index stat `vampires`.
  THE PACK SHIELD (`EventPacks`) let players die on the Blood Moon's loading screen: grace after a pack loads 3 -> 10 s
  (`pack-shield.grace-seconds`), removals 25 -> 60 s (`Balance.tuned`); `calm(p)` (when a load starts, every second while shielded,
  when it ends): every mob within 32 targeting them forgets them, monsters within 5 are pushed back, they're taken out of the combat
  tag (DonutCombat / PvPManager / ours); damage cancelled at LOWEST and again at HIGHEST; a PlayerDeathEvent while shielded is
  cancelled (health back to full, logged "[Pack shield]"); quitting while shielded untags first (no combat-log kill). Vampires
  never pick a loading player. ZOMBIE CAPTAIN (Raids, the night one): 40 -> 28 health (`captain.health`), attack 2, speed 0.21,
  stone sword (was iron), 1-2 soldiers (was 2-3), and it's no longer in Bosses' Overwhelm list (it had x1.5 hits, /1.75 damage
  taken and the mace counter; `bosses.overwhelm.zombie-captain: true` brings that back). CAPTAIN ROTBEARD: 500 -> 380 health,
  melee / sweep / flintlock 7, slam 8, 3.4 s between moves (`boss.move-gap-ms`, was 2.5 s). 20 ACHIEVEMENT COSMETICS
  (`tools/cosmetics_ach.py`, seeds 400+, built by cosmetics_assets.py; old cosmetics byte-identical): Index achievements with
  `reward: {cosmetic: ...}`: Hot Streak (5 kills in a row, stat `streak_5`) = Crown of Embers, Unstoppable (10, `streak_10`) =
  Reaper's Scythe, Warlord (50 `pvp_kills`) = Warlord's Plate, Vampire Slayer (defeat `vampire`) = Vampire Fang Charm, Night Stalker
  (25 `vampires`) = Vampire Wings, Hold the Village (`zombie_raids`) = Raid Breaker's Horn, Raid Veteran (10) = Raider's Coat, Bone
  Breaker (`skeleton_raids`) = Skull Helm, Hog Tamer (`piglin_raids`) = Piglin King's Crown, Diamond Breaker (Jacob) = Jacob's Helm,
  Release the Kraken = Kraken Tentacles, Regicide (Queen Spider) = Spider Queen's Legs, Rock Bottom (Stone Golem) = Golem Core
  Pendant, An Eye for an Eye (Demon Eye) = Eye of the Demon, Elite Hunter (100 `elites`) = Elite Hunter's Medal, Champion Angler
  (`fishing_wins`) = Champion Angler's Hat, X Marks the Spot (5 `treasure_maps`) = Treasure Chest Pack, Giant Slayer
  (`zombie_giants`) = Giant's Club, Lord of the Blood Moon (500 `blood_moon_kills`) = Blood Moon Robe, Hold the Edge (3
  `rim_sieges`) = Rim Shard Amulet. New stats: LimboBlackMarket `pvp_kills` / `streak_5` / `streak_10`, Raids `zombie_raids` /
  `skeleton_raids` / `piglin_raids` (every defender of a won raid), Items `vampires`. 86 cosmetics, 79 achievements.
  FaultlineSMP.zip 26,089,878 bytes (124 KB under 25 MiB). Tested (scratch `vt/VT`: 8 parts, finite and following, joint
  heights, ash + cleanup, shield target clearing, hits + death cancelled, 10 s grace). FACTION HEAD TAG while riding (boats,
  horses): `display.head-tag-riding-drop` 0.6 comes off its height (it floated a line over a seated player's name); the streak
  crown drops the same.
- **Bedrock shields on every device (Items, same 2.0.0, `BedrockShield.sneakTick`, `bedrock-shield.sneak` true / `attack-pause-ticks` 8)**:
  Geyser only sends one "use" when a Bedrock player STARTS sneaking, so the shield stayed down on toggle-sneak (phones,
  consoles, Switch), when the shield was swapped in while sneaking, after an axe cooldown ran out mid-sneak, after eating, or
  when that packet was lost. Now every tick a Bedrock player who is sneaking with a shield in either hand (survival /
  adventure, no shield cooldown, not flying / gliding / swimming / riding / sleeping, not using another item) has it raised
  server-side (`startUsingItem`); letting go of sneak lowers it (only one we raised). Hitting something lowers it for 8 ticks
  (Java can't hit and block at once). No fake blocks (right-click raising stays off). Tested (scratch `bsh/BT`, MockBukkit with
  the use methods stubbed): 10/10.
- **Vampire animation overhaul (Items; same 2.0.0)**: `VampireRig` rewritten. Every joint is a spring (`S`: stiffness / damping;
  legs planted, body leads, arms and head lag and overshoot, the cape trails far behind = follow-through; hits kick the springs).
  Poses blend from what the body does: idle (uneven breathing, idle beats every 5-12 s: glance, neck crack, claw flex, sniffing,
  cape flourish), a low hunting STALK at walking pace, a RUN (lean, arms swept back, cape streaming, footstep dust, red eye
  trails), mid-air (arms out, cape billowing), READY (prey within 3.6: claws cocked, cape spread), alternating CLAW STRIKES on each
  hit (`lunge`: wind-up, slash across with a lunging step, sweep + blood at the hand), HISS (new target or now and then: thrown
  back, arms + cape wide, snap forward), FLINCH (`hurt(from)`, VampireManager `onVampireHurt`), EMERGE from bats (crouched in its
  cape, grows, throws the cape open), TRANSFORM into bats (`replaceBody` puts the old rig in `dyingRigs`: crouch, cape like wings,
  shrinks into smoke), and DEATH (52 updates: thrown back, onto its knees, a trembling claw raised, crumbles to ash, 5 real bats
  (tag `faultline_vampire_part`, invulnerable, removed 50 ticks later)). Same model parts: no pack change. Tested (scratch `vt/VT2`).
- **Enchanted golden apples (Items, Index guide; same 2.0.0)**: allowed, at most `inventory-limits.max-enchanted-golden-apples` 4
  in an inventory (`CartPvp.Kind.EGAPS`: pickups take only what fits, extras go back into the open container or drop, every
  10 ticks + on close). Eating one = `setCooldown` on GOLDEN_APPLE and ENCHANTED_GOLDEN_APPLE for `gapple-cooldown.seconds` 72
  (player PDC `faultlineitems:egap_cooldown_until`, re-applied on join; eating either while it runs is cancelled). Creative /
  spectator exempt. The skill tree (FaultlineSkills) was already deleted; only its cleanup code remains.
- **THE WINTER BOSSES (Items, Index; same 2.0.0, `Items/WinterBosses.java` + `WinterGear.java`, config `winter-bosses:` /
  `winter-gear:`)**: KRAMPUS (rebuilt), SANTA CLAUS, THE YULE CAT, GRYLA and THE ENDER TYRANT. Each is an invisible body mob
  (ZOMBIE, or RAVAGER for the cat and the Tyrant; tags `faultline_winter_boss` + `faultline_<kind>`, scaled to the model, BigHealth)
  carrying a jointed model of 36-43 BlockDisplays (tag `faultline_winter_part`, vanilla blocks, no pack change; Bedrock sees
  BedrockFx's mirrors). `Model` / `Spec` = parts with a role, parent, joint, box and base rotation; `pose()` builds each part's matrix
  root (yaw, crouch, leap) -> parent -> joint -> role rotation (walk cycle from distance moved, breathing, eased gesture slots
  AL/AR/SPREAD/TP/HP/CR/WG/JW/SP/TL that each move sets) -> box; sent every 2 ticks, interpolation 2. Six moves each (picked at
  random, never twice in a row; the 6th is rare in phase 1), phase 2 below 50% = Speed I, moves x0.65 apart, x1.15 damage. All
  move damage goes through `hit()` = `p.damage(amount, body)` (armour counts). Health 1400 / 1600 / 1500 / 1700 / 2600 (+30%, the
  Tyrant +35% per extra fighter). Krampus: Switch Flurry, Chain Lash, Into the Basket (`grab`: held on its back 3 s, 5% of its
  health in hits frees you), Coal Barrage, Naughty Hunt, Winter's Howl (+3 imps). Santa: Candy Cane Slam, Present Barrage (snowballs
  showing shulker boxes / coal, PDC `faultlineitems:winter_shot` "kind;dmg;effect", burst on landing), Sleigh Charge x3, Reindeer
  Stampede (goats rammed along by `rudolph`), the Naughty List (falling coal on the top 2 damagers), Blizzard Sack (pull + freeze +
  4 elves). Yule Cat: Pounce, Claw Rake, Yule Gaze (looking at it = blind + slow), Shadow Prowl (model shrunk to nothing, then a bite
  from behind), Hairball Hiss, Frenzied Maul; fewer than 2 armour pieces = x1.5 from it (`no-clothes-multiplier`). Gryla: Ladle
  Smash (a rolling shockwave, jump it), Sack Snatch (reach 6.5), Troll Stew (poison + hunger clouds), Hoof Stomp x3, Call the Yule
  Lads (4 named zombie villagers), Gryla's Hunger (pull, eat the closest for 18, heals 3% each). Ender Tyrant: Void Breath (sweeping
  cone, DRAGON_BREATH particles with 1.0f data), Tail Sweep, Ender Blink (x3 in phase 2), Crystal Spires, Wing Gale (+ slam), the
  Tyrant's Decree (3 Endermen + shulker bullets). Only players can hurt them (other damage cancelled); they never break blocks.
  NATURAL SPAWNS ONLY IN THE SNOW (`inSnow` = `WildMobs.snowy` + sky light 12+): every minute each survival player out there rolls
  each boss's `natural-chance` (Krampus / Santa 0.0015, cat / Gryla 0.0012, Tyrant 0.0008), `max-alive` 2, one natural spawn every
  `natural-gap-minutes` 40, never for players on grace or while /allevents is off. Krampus, Santa, the cat and Gryla only in the
  Christmas window (`krampus.start/end`; Krampus, the cat and Gryla only at night); the Tyrant all year. Krampus' Bell (Krampus.java,
  now only the bell + the window) works only out in the snow; Santa's Sleigh Bell, the Yule Candle, Gryla's Bone and the Tyrant's Eye
  (PDC `faultlineitems:winter_summon` = kind) are admin summons (/itemsmenu). Leaves after 90 s with nobody within 48. Rewards to
  everyone who did 1%+: Mythic Bag, 2 Goodie Bags, Presents (Christmas bosses), Index stats `<entry>` + `winter_bosses`; Krampus'
  Tooth / Santa's Hat / Dragon's Will to the top damager (25% / 25% / 20% the rest). BOOKS through `Enchants.DROPS` (the Index's
  bossdrop hook): krampus Hungry, gryla Hungry, the_yule_cat Disable, the_ender_tyrant Dragon. NEW ENCHANT KINDS: HEAD_CHEST,
  WEAPON (swords, axes, bows), WEAPON_PLUS (+ spears, crossbows). HUNGRY 3%/level per piece, max 12% (pearls / wind charges half;
  never egaps / totems), DISABLE 7%/level on a PLAYER (charged / crit arrow): pearl + wind charge cooldown 2 + level s, 12 s per
  victim; DRAGON 4%/level: dragon's breath under the target, 3 pulses of 3 (not the attacker), 12 s per attacker. Bow / crossbow
  shots carry them in arrow PDC `faultlineitems:winter_ench` "disable;dragon". ACCESSORIES (PAPER + vanilla models bone / red_wool /
  dragon_breath, `/giveaccessory krampustooth|santahat|dragonswill`): the Tooth = a player kill fills food + saturation + Saturation
  6 s; Santa's Hat = no fall damage, fake leather boots sent to yourself near powder snow (the client then walks on it) + no freezing,
  a cookie = Regeneration II 5 s + Absorption 2 min every 12 s (not during the golden apple cooldown); Dragon's Will = endless
  ambient Strength II (removed when taken off) + Slowness I 1.5 s on hit (3 s per target). Index: 5 bosses, 4 minions, 3
  accessories, 4 summons, 5 achievements (Ho Ho No, New Clothes, Troll Hunter, Tyrant's Fall, Winter Is Over). Tested (scratch
  `wb2/WBT`: all 5 summon with 36-43 parts, every one of the 30 moves runs and ends with finite transforms, death removes every part,
  the top damager's accessory, Strength II on / off, no fall damage).
- **COSMETICS ARE GONE (FAULTLINESMPJAR, Items, Index; same 2.0.0)**: the owner removed every cosmetic. `plugins/FaultlineCosmetics`
  is deleted and out of `Bundle.ORDER` / `tools/build_bundle.sh`; `Bundle.REMOVED` (FaultlineSkills, FaultlineCosmetics) deletes
  their old jar from `plugins/FAULTLINESMPJAR/jars/` on start and a NEW loader's `/faultline reload` switches a running copy off
  (the loader changed = RESTART once). No /cosmetics, no Seasonal Shop, no Candy / Presents (OldGear deletes any
  `faultlinecosmetics:*` item), no boss-drop cosmetics. The Wardrobe (/accessories) only shows the accessories tab while
  FaultlineCosmetics isn't loaded (`Cosmetics.present()` gates the tabs, eye, shop, take-all, mirror). Index: every achievement's
  `cosmetic:` reward and "Unlocks the ... cosmetic" text removed, the Candy / Present entries gone, guide's Cosmetics section
  gone; winter bosses / Haunted Villages no longer give tokens; /bedrockcheck no longer expects FaultlineCosmetics.mcpack or its
  mappings (the owner may delete them from Geyser's folders). The cosmetic models stay in FaultlineSMP.zip (unused). Don't
  bring cosmetics back unless asked.
- Soft dependencies: Bosses → Items, Raids; Raids → Items; Deep → Items, Bosses, Index (Halcyon's lab specimens need Bosses); Events → Items, Index; Index → all the others.
- Past bugs already fixed: resource-pack race conditions, gateway teleport cross-world
  exceptions, pom.xml API version bumps.
- Earlier chats mentioned Kingdom End teleporters, permadeath phases, and per-phase
  resource packs. Check the source before assuming those still exist.

## Standing rules when updating plugins
0. **When sending a release, also give the terminal command to download it on the VPS** (owner's request), with the COMMIT
   SHA in the URL (a branch URL is cached by GitHub's CDN for ~5 min: the owner kept getting the previous jar), e.g.
   `curl -L -o FAULTLINESMPJAR-2.0.jar https://raw.githubusercontent.com/faultlinesmp123-sys/Faultline-SMP/<commit sha>/release/FAULTLINESMPJAR-2.0.jar`
   run inside the server's `plugins/` folder, then `/faultline reload`. THE OWNER'S VPS IS WINDOWS 10 now (start.bat loop): Windows
   locks a running server's jars, so the new jar goes in `plugins\update\` under the SAME name (PowerShell: `cd <server>\plugins\update;
   curl.exe -L -o FAULTLINESMPJAR-2.0.jar <url>`), then `/faultline reload`; Paper moves it over the old jar at the next restart.
1. **Every new item, boss, or enemy must be added to the Faultline Index.**
2. **Every new boss must be added to `/itemsmenu`** (a spawn egg or summon item).
3. If textures/models change, update the resource pack zip **and** its SHA-1 hash in config.
4. **Keep `item-textures.enabled: true`** in FaultlineItems' config (and the code default true). The pack
   must always be sent. Note the server's own `plugins/FaultlineItems/config.yml` overrides the jar's default.

## Repo contents
| File | What it is |
|---|---|
| `FaultlineSMP.zip` | Main combined resource pack (items, bosses, Index, sounds, cinematic font) |
| `FaultlineItemTextures.zip` | Custom item textures pack (accessories, potions, staffs, etc.) |
| `FaultlineBossesPack.zip` | Boss models/sounds pack (Demon Eye, Dune, Frostmaw, mf_* models) |
| `FaultlineBloodMoon.zip` | Blood Moon pack: replaces moon phase textures (sent by FaultlineItems' EventPacks during a Blood Moon) |
| `FaultlineEclipse.zip`, `FaultlineAurora.zip` | Eclipse / Aurora sky packs (`tools/event_packs.py`, sent by EventPacks during those events) |
| `FaultlineBosses.zip` | Very old zip of the FaultlineBosses source (Demon Eye only). Ignore it; the live copy is `plugins/FaultlineBosses/` |
| `plugins/` | Source code for all twelve custom plugins (edit these) + `FAULTLINESMPJAR` (the one-jar loader) |
| `FaultlineEmotes.zip` | Third Java pack: the bendy emote body (26.2 core shader + body part models, `tools/emote_pack.py`; sent to 26.2 games beside FaultlineSMP.zip) |
| `FaultlineDeepMusic.zip` | Second Java pack: the Dark Ocean's three music tracks (sunken, abyss, acid; sent beside FaultlineSMP.zip) |
| `bedrock/` | Bedrock (Geyser) packs + custom item mappings: cosmetics (`tools/cosmetics_assets.py`), ships (`tools/ship_assets.py --bedrock`), wild models (`tools/wild_assets.py`) |

Resource packs are served from raw GitHub links on `main`, e.g.
`https://raw.githubusercontent.com/faultlinesmp123-sys/Faultline-SMP/main/FaultlineBossesPack.zip`
(same pattern for `FaultlineItemTextures.zip`, `FaultlineBloodMoon.zip`, `FaultlineSMP.zip`).
The server sends **FaultlineSMP.zip** (set in FaultlineItems `config.yml` → `item-textures`).
Changing a zip changes its hash: recompute with `sha1sum <file>.zip` and update the plugin config.
Players download the pack from `main`, so a new hash only works once the new zip is merged to `main`.
Keep `FaultlineSMP.zip` **under 25 MB**: the owner uploads it through GitHub's web page, which refuses bigger files.
Almost all of its size is boss music: encode new tracks as Ogg Vorbis at `ffmpeg -c:a libvorbis -q:a 1 -ar 44100` (~80 kbps).

## Bedrock (Geyser) coverage
Bedrock players are detected in every plugin by `bedrock(p)` → each plugin's `Edition.bedrock(p)` (Items, Bosses, Ships,
Cosmetics): a Floodgate UUID (top half 0), OR Floodgate's / Geyser's API (by reflection; softdepend `floodgate`, `Geyser-Spigot`).
Before 1.2.2 only the UUID was checked, so a Bedrock player who LINKED a Java account (Java UUID) got none of the Bedrock
stand-ins, models or effects. A yes is cached; a no is re-asked after 5 s. What each needs:
- **Boss bodies**: a vanilla stand-in mob per boss (`FaultlineBosses.proxy(...)`), shown only to Bedrock players; Diamond Jacob
  and the Kraken get a full animated model on an armor stand instead (`tools/bedrock_bosses.py`, `FaultlineBossModels.mcpack`).
- **Boss moves** (`BedrockFx.java`, ticked by FaultlineBosses): Geyser can't draw display entities, so every item/block
  display near a Bedrock player (any plugin: boss moves, piglin balloons, ...) is traced in particles for them only:
  block displays in that block's crack particles, vanilla items in item bits, custom models in dust (glow colour, or a
  colour from the model name). Skipped: boss bodies (model-name regex `BedrockFx.BODY`), held weapons (`faultline_held`
  tag), ships, cosmetics, lanterns. Cap `bedrock.fx-particles-per-player` (160 per 2 ticks). A new boss body model must
  be added to `BODY`; a held weapon display needs `BedrockFx.HELD_TAG`.
- **Cinematic black/white frames**: `FaultlineBosses.cinematic(...)` (Java: the cinematic font glyph; Bedrock: Blindness,
  subtitle kept). Cutscene cameras: Bedrock players are teleported along the shot (Geyser has no spectator camera).
- **Music + custom sounds, Index icons, custom item icons**: `bedrock/FaultlineBedrock.mcpack` (→ `plugins/Geyser-Spigot/packs/`)
  and `bedrock/faultline_items_mappings.json` (→ `plugins/Geyser-Spigot/custom_mappings/`), made by
  `python3 tools/bedrock_pack.py FaultlineSMP.zip bedrock --items tools/bedrock/items.tsv --preview tools/previews`.
  Geyser passes custom sound names through, so `sound_definitions.json` uses the Java names (`faultline:jacob.music1`).
  Index glyphs = `font/glyph_E0/E3/E4/E7.png`. `tools/bedrock/items.tsv` lists every /itemsmenu item (base, model, stack,
  name), dumped by building them in a MockBukkit server (the mock forgets item_model; the test copy records it in the PDC);
  the other plugins' items are found by scanning their source. Rerun after adding items, sounds or Index icons.
- **Ghost Pirates** (invisible + glowing): Bedrock has no glow outline, so Bedrock players get their shape in dust.
- **Pack versions**: Bedrock clients cache packs by UUID + version, so a changed pack with the same version is never
  downloaded again (players keep the old models). Every asset tool now calls `tools/mcpack_version.py` `stamp()`, which sets
  the manifest version to `[1, a, b]` from a hash of the pack's content. Rerun it (`python3 tools/mcpack_version.py bedrock/*.mcpack`)
  after editing an .mcpack by hand.
- **Block mirrors** (`BedrockFx`, Bosses 1.4.1): a chunky block display (largest side 0.3-10, smallest/largest >= 0.45: boulders,
  ice chunks, rock spikes, amethyst; never thin warning lines) near a Bedrock player gets a MIRROR, an armor stand only
  Bedrock players see (`MIRROR_TAG`), wearing that block on its head (`HEAD_Y` 1.72, `HEAD_BLOCK` 0.625 at scale 1), scaled
  and moved with it; invulnerable, unclickable, projectiles pass through. Max 120. Any plugin can tag a display
  `faultline_no_bedrock_fx` (`BedrockFx.SKIP_TAG`) when Bedrock already sees it another way. Tested (`MirrorTest`).
- **Bedrock-only stands must be guarded**: Bedrock players hit and click the stand, not the thing it draws. Items'
  `StandGuard` (tag `faultline_bedrock_stand`): hits are cancelled and passed on to the creature (`StandGuard.forward`:
  Mimics, locusts), a pedestal's stand acts as the pedestal (`Gear.clickPedestal`), robbing is cancelled, and an upkeep
  shows every stand to Bedrock players who arrive from another world. Before 1.2.1 punching a pedestal's stand dropped a
  copy of the exhibit, and punching a Mimic broke its stand. Captain Hollow's stand forwards hits (`GhostShip.onStandHit`);
  ship banner stands and the captain's stand are in `bedrockUpkeep`. The Mimic's lid lifts on Bedrock (a stand can't tilt).
  Tested (`BedrockStandTest`, `GhostTest`).
- **Bedrock forms (Items 1.2.22, Bosses 1.5.7, Index 1.6.12)**: Bedrock can't click chat text or links in a book.
  `BedrockForms` (a copy in Items, Bosses, Index) sends native Bedrock menus by reflection through Floodgate's
  `FloodgateApi.sendForm(UUID, Form)` or Geyser's `GeyserApi.api().sendForm(...)` (Cumulus `SimpleForm` = a list of
  buttons, `ModalForm` = Yes/No); answers come back on the main thread; false = couldn't send, the caller falls back to
  text. Used by: the INDEX (`IndexForms`: cover -> chapter -> entry, achievements; before, Bedrock players could open the
  cover but never get into a chapter, since its links ran /index open; `bedrock-forms: true` in the Index config),
  Don Lorenzo's "Are you sure?", the Lost Explorer's Skip and "Do you want to do it again..?", the race invitation
  (/race host asks every Bedrock player), and `/fweather` (the event list). A NEW click-button in chat needs a form too.
  Tested against the real Cumulus (cloned from GitHub, compiled) with a fake FloodgateApi (`FormsTest`, `FormsItemsTest`).
  Ship upgrades and the Pirate Treasure Map (PAPER with vanilla models) now have Bedrock mappings + icons
  (`ship_assets.py` `EXTRA_ICONS`; before, Bedrock players saw plain paper). Index: the Boss Enchant Book, Pirate
  Treasure Map and Trophy Fish entries had been put under `achievements:` in index.yml (missing from the Index, warnings
  at startup): moved to `entries:` (223 entries).
- **`/bedrockcheck`** (FaultlineItems, op): checks Geyser/Floodgate, `enable-custom-content` / `force-resource-packs` in
  Geyser's config, every pack in `plugins/Geyser-Spigot/packs/` against `bedrock_packs.yml` (written by `mcpack_version.py`:
  missing / outdated / two copies / unzipped folder / wrong extension / left in the wrong folder), the four
  `custom_mappings/*.json`, and who online is detected as Bedrock. Problems are also logged to the console 10 s after start.
  `/bedrockcheck install [branch]` downloads the 4 packs + 4 mappings from `raw.githubusercontent.com/.../<branch>/bedrock/`
  (default `main`, or `bedrock-packs.branch`), moving older copies of the same pack to `packs/old/`; then restart (Geyser reads
  packs and mappings only at startup). Tested (`BedrockCheckTest`, with a fake FloodgateApi for linked accounts).
- Ships, cosmetics and the wild models have their own Bedrock packs (`FaultlineShips`, `FaultlineCosmetics`, `FaultlineWild`).
  `tools/bedrock/items.tsv` also lists the wild bosses' summon items/weapons and the Ancient Core by hand (not in the MENU dump).

## Cosmetics (FaultlineCosmetics)
- `/cosmetics` opens the menu; `/cosmetic` (the admin command) also opens it for non-admins. A menu error is shown to the
  player and logged in full (1.0.1).
- Unlock from console or another plugin: `cosmetic unlock <player> <id> [silent]` (Rocco Vendetta will drop `rocco_chains`, `rocco_book`, `rocco_coat`).
- Drawing: HAT/BODY = a fake helmet/chestplate sent to other players (BODY uses an equipment asset `faultline:<id>`).
  NECK/BACK = an ItemDisplay following the torso for Java viewers; Bedrock viewers get a fake LEGS/FEET item that the
  Bedrock pack draws on the body bone instead. Fake armor is never sent to the wearer (it would land in their own slots),
  so a player can't see their own Hat/Body cosmetic in third person (the Mirror shows them).
- Art comes from `tools/cosmetics_assets.py <java-out> <bedrock-out> --preview tools/previews`. Merge the Java output into
  `FaultlineSMP.zip` (and update the hash). The Bedrock output lives in `bedrock/`: `FaultlineCosmetics.mcpack` goes in
  `plugins/Geyser-Spigot/packs/`, `faultline_cosmetics_mappings.json` in `plugins/Geyser-Spigot/custom_mappings/`
  (Geyser's `config.yml` needs `enable-custom-content: true`).
- Item model names: icon `faultline:cosmetic/<id>_icon`, worn model `faultline:cosmetic/<id>`.

## Models
Diamond Jacob's knight, blaze form, cape, hawk, and war mace (jacob_hammer) are generated by `tools/jacob_models.py` (Pillow + numpy).
The Kraken (mantle per phase + dead, tentacle, tip, beak, pupil) comes from `python3 tools/kraken_models.py <unpacked-pack> --preview tools/previews`.
Run `python3 tools/jacob_models.py <unpacked-pack-dir> --preview tools/previews`, zip the output into
`FaultlineSMP.zip`, and update the hash. The preview PNGs show the result without launching the game.

The seasonal and achievement cosmetics are in `tools/cosmetics_new.py` (used by `cosmetics_assets.py`). Index icons and the
Grimtusk items for the meteor/Caravan/Grimtusk/achievements come from `python3 tools/events_assets.py <unpacked-pack> --preview tools/previews`
(run it after `cosmetics_assets.py`; it also adds glyphs to `glyphs.yml` and providers to `font/index.json`).

Rocco Vendetta, Werner and the Vendetta Enforcers (`vendetta_goon`; skins → 6-piece rigs), the Vendetta Fist, the Vendetta Contract and their Index icons come from
`python3 tools/vendetta_models.py <unpacked-pack-dir> --preview tools/previews` (it reuses `jacob_models.py` and `cosmetics_assets.py`).
Swarm (`swarm_*` rig), the black pickaxe (`below_pickaxe`) and Swarm's Index icon come from
`python3 tools/below_models.py <unpacked-pack-dir> --preview tools/previews`. `tools/void_preview.py <out> [<pack>]` draws the void world.

New Index icons also need a glyph in `FaultlineIndex/glyphs.yml` and two bitmap providers in `assets/faultline/font/index.json`.

## Building in Claude Code cloud sessions
Maven must reach `repo.papermc.io` to download paper-api. If the build fails with
`403 Forbidden` on that host, add `repo.papermc.io` to the environment's allowed network domains.
Without it, run `tools/compile_check.sh` to compile every plugin against the real Paper 26.2 API (`PAPER=1.21.11` for the old one)
(it builds paper-api from PaperMC's GitHub source + Maven Central). Run it before pushing Java changes.
**Build release jars from the 1.21.11 output** (`PAPER=1.21.11 tools/compile_check.sh <Plugin>` → `$CACHE/1.21.11/build/<Plugin>`
plus `src/main/resources`, `jar cf`), like `mvn package` would. The 26.2 build uses Adventure 5.2, whose method signatures the
server's runtime doesn't have (`TextComponent$Builder.build()` crashed the Index). Some event getters also return different
types between the two APIs (`EntityPotionEffectEvent.getEntity()`, `SlimeSplitEvent.getEntity()`): call them through
`((EntityEvent) event).getEntity()`. To check, diff the `javap -c` method refs of the two builds; they should be identical.
