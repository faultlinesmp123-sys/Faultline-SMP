# THE INFERNAL: outlaw base, prison, abilities (the original spec; BUILT since: see the note in CLAUDE.md)

The owner's request (2026-12-01), written down so any session/model can build it.
The files are in this folder:
- `castle.litematic`: the owner's castle "Zamek". 245 x 105 x 161, 423k blocks, 869 block states.
  The region's z size is NEGATIVE (-161), so read it with the same sign handling as
  `FaultlineWorld/Schematic.java`.
- `statue.litematic`: "Corpse Bride Statue". 116 x 123 x 61, 34k blocks, 17 states.
- (the music is now in `FaultlineDeepMusic.zip` as `sounds/infernal/music.ogg`) The Infernal's music. The owner sent Calamity's "The Heaven-Sent Abomination", re-encoded with
  `-q:a 1`. It is 350.2 s long.
- References the owner sent (in chat, not saved):
  1. A Terraria-style hell: dark red rock with purple-tinted crust, molten orange behind it, and white-hot flame plumes rising
     out of the ground.
  2. The Dream SMP Pandora's Vault entrance: a long dark deepslate bridge with low parapets over lava, red walls behind, and a
     giant skull with a red-lit door in its mouth. Use it ONLY for the mechanics and the mood. Do NOT copy its architecture
     (owner: "DO NOT TRY TO REPLICA UNSTABLE SMP ARCHITECTURE. MAKE IT REALLY AMAZING AND UNIQUE").
  3. A Livyatan (prehistoric sperm whale) skull: a long upper jaw with big conical teeth and a massive lower jaw. The prison
     gate must be a LEVIATHAN SKULL like this one, not a demon skull.

## 1. Nether changes
- **Border**: the owner wants the nether to be 6500 for x and z. Read this as x/z running to ±6500, so the world border
  size is 13000. If unsure, ask once.
- Today the Nether is dimlocked by Items `DimensionLock`. The owner unlocks it with `/dimlock nether off`.
- **Remove the Nether's night/events system.** In FaultlineEvents `Realms.java`, turn off Nether night and its events
  (ember storm, soul tide), plus its boss bar and extra spawns. Keep the End's unless asked.
- **No announcements anywhere**: no title or chat line on entering the Infernal or the base. The Infernal's own
  music is the only cue.

## 2. The Infernal biome (Nether)
- Make it **far out**, roughly 4500-6000 from 0,0 in one direction. Nether chunks out there are probably not generated yet.
- Recommended build approach: a fixed-site painter in FaultlineWorld.
  - It is a `BlockPopulator`, or a generator wrapper on the Nether world, for fresh chunks.
  - Add an admin `/fworld infernal build` that redraws already-generated chunks the way `Rim.build` / `Redraw.chunk` do,
    plus `/fworld infernal tp`.
  - Set the biome per 4x4x4 cell to a new datapack biome `faultline:infernal`, added in `tools/world_datapack.py`.
    It should have:
    - an ember/orange fog and a dark sky
    - ash and lava particles
    - mood sounds
    - NO biome music, because the music runs as a plugin loop.
- **Terrain**: dark red and purple-crusted ground (crimson nylium, magma, blackstone, netherrack, purple-tinted
  terracotta/amethyst veins, as in reference 1). Add lava falls, and rising flame plumes made of fire, soul fire and
  campfires under particle columns.
- **Burning trees**: original shapes. Charred crimson/warped stems and basalt trunks with fire on top of netherrack
  "leaves" so they burn forever, shroomlight embers, and drooping weeping vines.
  "Everything is burning": netherrack carpets with permanent fire on the ground.
- **Pillars**: "detailed, unique, creative, astounding". Every pillar is different, built procedurally from a seed with
  several kinds:
  - twisting basalt helixes with magma veins
  - stacked hollow rings with lava cascading through them
  - skull-capped bone obelisks
  - broken colossal columns with floating chunks above them
  - chained hanging pillars from the ceiling
  - crystal (amethyst / crying obsidian) spires
  - pillars with stair-wound walkways
  - Avoid generic noise blobs: each kind needs a recognisable silhouette.
- **Spawns**: mainly blazes, wither skeletons and magma cubes, added the way `Life` adds Farlands waves.
  NO mob of any kind spawns inside the outlaw base area (base footprint + 32).
- **Music**: `faultline:infernal.music` played by a plugin loop to players in the biome. Copy `Farlands.musicTick`: stop
  the vanilla music keys, step aside for boss music.
  - The music must NOT play anywhere in the prison area. There, players hear only the regular vanilla Nether music.
  - Put the track in `FaultlineDeepMusic.zip` (`sounds/infernal/music.ogg`) and add it to `sounds.json`. Updating the
    zip means a new hash in Items config, and it only reaches players once merged to main.

## 3. The outlaw base (inside the Infernal)
- The CASTLE (`castle.litematic`) with the STATUE (`statue.litematic`) in front of it, and a long, very detailed path from
  the statue to the castle gate.
  - The path should include: paving bands, braziers, chains, banners, lava channels under grates, fallen pillars, and
    small shrines.
- **Re-theme both builds for the Nether** with a block-swap table applied at paste time:
  - stone and cobble → blackstone, polished blackstone, nether bricks
  - wood → crimson / warped
  - glass → red / black stained glass
  - leaves → nether wart blocks
  - water → lava or air
  - torches → soul torches / shroomlight
  - keep the stair/slab shapes
  - Check the result in a rendered preview (`tools/world_preview`-style); don't trust the table blindly.
- **Interior and exterior "really detailed"**: furnish the rooms (throne hall, war room, barracks, forge).
- **NO LOOT** anywhere in the base or the prison (no chests with loot tables, no spawners).
- **Protection**: the base is an outlaw base, not a public ruin. Ask the owner whether it's breakable. Default:
  protected like the admin cores, and only staff can build.

## 4. The prison (under the castle)
- A long staircase down from the castle into a BIG prison.
- On entering the prison level there is a detailed nether-brick BRIDGE to the prison gate (the leviathan skull, open jaw =
  the door). Two more bridges branch left and right to WATCHTOWERS that are joined to the prison.
- The owner says it is temporary: "we will use this prison for right now as temporary when we get a new building".
- **Advanced security checkpoints** with real redstone. Search the web for designs, e.g.:
  - piston-door airlocks (two doors that never open together)
  - a lava curtain that drops and retracts (Pandora's Vault style)
  - item-frame / comparator combination locks
  - an observer-based intruder alarm with note blocks
  - hidden flying-machine bridges
  - a sorting checkpoint that checks inventory for contraband (hopper filter)
  - a lockdown switch that closes every cell
  - Build these as real blocks in the generator or the paste, and test the timings in a MockBukkit-free way (or describe
    them in the doc as "untested in game").
- **Inmate mechanics** (plugin side, new `Prison.java`; Items or World):
  - Jailing: an admin command, e.g. `/prison jail <player> [cell]` and `/prison release`.
  - Jailed players CAN'T TPA or teleport out. Block /tpa, /home, /spawn, /warp, pearls, chorus fruit, portals and
    plugin teleports while they're inside.
  - They can't mine out with their fist. Breaking prison blocks is only allowed with an IRON pickaxe or better (iron,
    diamond, netherite). Anyone outside who wants to free them needs one too. Hands, stone, gold and wood do nothing.
  - Decide with the owner whether a jailbreak should alert staff (probably yes, through Watch logs).
- **Architecture**: unique and ominous, NOT Unstable SMP's look.
  - Cell blocks in tiers round a central lava pit.
  - Obsidian / crying-obsidian cells with iron-bar fronts.
  - Catwalks, guard posts, chain lifts.
- **NO LOOT. No music** (vanilla Nether music only).

## 5. Abilities rework (Items `Abilities.java`, outlaws)
The ids are saved per player in `abilities.yml`, so keep the old ids where the ability stays.
- `FROST` ("Frostbite" today) → keep the BEDROCK COMBAT part only, NERFED. REMOVE the frost chill and its Swiftness.
  Proposed nerf (confirm with the owner):
  - attack speed bonus +100 → about +4 (cooldown roughly halved, not gone)
  - air crits x1.5 → x1.25
  - sprint knockback every hit → every other hit
  - Rename it to "Bedrock Combat".
- NEW `LEAP` "Leaping":
  - higher jumps (JUMP_STRENGTH modifier)
  - no fall damage up to a few extra blocks
  - mace slams are bigger: on a mace smash hit, extra AoE radius + knockback round the target (hook the same event path
    MaceLimit/mimic `smash` uses)
- `HOPS` (Warlord / "the manipulator") → KEEP: Strength II, Swiftness II, Fire Resistance forever.
- `SPEED` (Swiftwind: speed + Hawkeye arrows) → KEEP. The owner calls it "the arrow and the 2x speed ability".
  Today the speed is x1.2 (`speed.multiplier`). Ask whether they want 2.0 back.
- `AIM` (Engineer / builder) → KEEP as is.
- `SHADE` → DELETE. Decide what its current holders get: probably the combined one below, or ask the owner.
- NEW `ALL` "the combined ability": all of the kept abilities in one item.
- Update every place that lists the kinds: `/adminmenu` items, the Index entries (`ability_*` in index.yml),
  `Abilities.Kind`, the config defaults, and the CLAUDE.md note.

## 6. Done means
- Compile on 1.21.11 + 26.3, run `tools/build_bundle.sh`, add a CLAUDE.md note, commit and push, and send the PowerShell
  download block.
- Audit "everything, like the scripts too": the datapack script, preview scripts, leak checks (lava must not flow into the
  base or prison) and the Audit tool on several seeds.
- Previews (top, side and interior renders) to show the owner before shipping.
- Rule 1: every new mob or item goes in the Faultline Index.
