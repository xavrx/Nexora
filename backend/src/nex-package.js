export function validateNexPackage(data) {
  if (!Buffer.isBuffer(data) || data.length < 8) return { ok: false, reason: "header_too_short" };
  if (data.readUInt32LE(0) !== 0x3158454e) return { ok: false, reason: "invalid_magic" };
  if (data.readUInt16LE(4) !== 1) return { ok: false, reason: "unsupported_version" };
  const count = data.readUInt16LE(6);
  if (count < 1 || count > 24) return { ok: false, reason: "invalid_object_count" };
  if (data.length !== 8 + count * 12) return { ok: false, reason: "invalid_package_length" };
  for (let i = 0; i < count; i++) {
    const offset = 8 + i * 12;
    const x = data.readInt32LE(offset);
    const y = data.readInt32LE(offset + 4);
    const type = data.readUInt32LE(offset + 8);
    if (x < 1 || x > 38 || y < 1 || y > 12 || type > 3) return { ok: false, reason: "invalid_scene_object" };
  }
  return { ok: true, version: 1, object_count: count };
}
