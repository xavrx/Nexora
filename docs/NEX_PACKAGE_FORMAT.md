# Nexora NEX game package format

NEX is the native beta game package interpreted by the Nintendo Nexora 2D runtime. It is not a CIA installer and it does not execute arbitrary ARM binaries.

## Version 1 binary layout

All integers are little-endian.

| Offset | Size | Field | Value |
|---:|---:|---|---|
| 0 | 4 | Magic | ASCII NEX1 (0x3158454E as a little-endian uint32) |
| 4 | 2 | Format version | 1 |
| 6 | 2 | Object count | 1–24 |
| 8 | 12 × count | Scene objects | x, y, type as three 32-bit integers |

Object type values:

- 0: Player
- 1: Platform
- 2: Coin
- 3: Enemy

The current beta editor constrains object coordinates to x=1–38 and y=1–12. The file size must be exactly 8 + object_count × 12 bytes.

## Runtime behavior in the current client

- The first scene object is the player.
- The Circle Pad moves horizontally.
- A jumps when the player is grounded.
- Platforms provide simple landing collision.
- Coins add 10 points when collected.
- Enemies end the playtest when touched.
- L saves the current editor scene to sdmc:/3ds/Nexora/MyGame.nex. The editor loads that file on startup.

## Security and compatibility

The API recalculates SHA-256 on upload and validates the NEX1 header, version, object count, exact file length, object types and coordinate bounds. This is format validation, not a full malware scanner or rights review.

Future format versions must use a new version number and preserve backwards compatibility or provide an explicit migration. NEX v1 is a small 2D scene format; it does not yet contain scripts, audio assets, 3D meshes, textures, networking logic or AI-generated scene data.
