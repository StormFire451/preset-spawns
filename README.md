# Preset Spawns

Admins save a set of spawn points; every new player is sent to a free one and respawns there. Friends can partner up to share a spawn. Good for servers that want players spread out instead of piled up at world spawn.

**Minecraft 1.21.1 · NeoForge 21.1+ · server side, optional on the client** (only for the partner menu)

## How it works

- Stand somewhere and run `/spawnpoints add <name>`. Repeat for as many spawns as you like, in any dimension.
- A player joining for the first time is teleported to a free spawn, and their respawn point is set there.
- If their bed or respawn anchor is later missing or blocked, they go back to their preset spawn instead of world spawn (can be turned off).
- New players can invite each other with `/partner`. Accepting moves a player to the partner's spawn, once, during their first 30 minutes of play time by default.

## Commands

| Command | Who | What it does |
|---|---|---|
| `/spawnpoints add\|remove\|tp <name>` | ops | Save your position as a spawn, delete one, or teleport to one |
| `/spawnpoints list` | ops | Every spawn and who has it |
| `/spawnpoints free <name>` | ops | Make a spawn available again |
| `/spawnpoints assign <player> <name>` / `unassign <player>` | ops | Move a player to a spawn, or take theirs away |
| `/partner invite <player>` | everyone | Invite someone to share a spawn |
| `/partner accept\|decline [player]` | everyone | Answer an invite |
| `/partner members` | everyone | Who shares your spawn |
| `/partner menu` | everyone | Open the partner screen (GUI mode, needs the mod on your client) |

## Configuration

`presetspawns-server.toml`:

| Setting | Default | Meaning |
|---|---|---|
| `maxGroupSize` | 2 | Most players per spawn; 1 turns partnering off |
| `newPlayerWindowMinutes` | 30 | Play time during which a new player can still move; 0 = no limit |
| `inviteTimeoutSeconds` | 120 | How long an invite stays open |
| `partnerMode` | COMMAND | COMMAND explains `/partner` in chat; GUI opens a player picker for those with the mod |
| `randomSpawn` | false | Pick a random free spawn instead of the first one |
| `bedFallback` | true | Respawn at the preset spawn when the bed is gone |

## Building

Needs JDK 21. Run `./gradlew build`; the jar lands in `build/libs/`.

## License

All rights reserved. The source is public so you can read it and see what the mod does. Please ask before redistributing it or reusing the code.
