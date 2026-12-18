# Nexora NEX game package format

NEX is the native beta game package interpreted by the Nintendo Nexora runtime. Version 1 is 2D; version 2 adds depth-aware scene placement. It is not a CIA installer and it does not execute arbitrary ARM binaries.

## Binary layouts

All integers are little-endian.

| Offset | Size | Field | Value |
|---:|---:|---|---|
| 0 | 4 | Magic | ASCII NEX1 (0x3158454E as a little-endian uint32) |
| 4 | 2 | Format version | 1 or 2 |
| 6 | 2 | Object count | 1–24 |
| 8 | 12 × count (v1) | Scene objects | x, y, type as three 32-bit integers |
| 8 | 16 × count (v2) | Scene objects | x, y, z, type as four 32-bit integers |

Object type values:

- 0: Player
- 1: Platform
- 2: Coin
- 3: Enemy

The current beta editor constrains object coordinates to x=1–38 and y=1–12. For v1, the file size is exactly 8 + object_count × 12 bytes. For v2, it is exactly 8 + object_count × 16 bytes. The v2 depth coordinate z is constrained to 0–12. The current editor saves v2 and loads both v1 and v2.

## Runtime behavior in the current client

- The first scene object is the player.
- The Circle Pad moves horizontally.
- A jumps when the player is grounded.
- Platforms provide simple landing collision.
- NEX v2 adds a depth coordinate and an isometric-style scene projection. ZL/ZR changes the selected object's depth.
- Coins add 10 points when collected.
- Enemies end the playtest when touched.
- L saves the current editor scene to sdmc:/3ds/Nexora/MyGame.nex. The editor loads that file on startup.

## Security and compatibility

The API recalculates SHA-256 on upload and validates the NEX1 header, version, object count, exact file length, object types and coordinate bounds. This is format validation, not a full malware scanner or rights review.

Future format versions must use a new version number and preserve backwards compatibility or provide an explicit migration. NEX v1 is a 2D format and NEX v2 adds depth-aware object placement; the current renderer is still an isometric prototype, not a full polygonal 3D engine. Neither version contains scripts, audio assets, 3D meshes, textures, networking logic or AI-generated scene data.
