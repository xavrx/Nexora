export function validateNexPackage(data) {
  if (!Buffer.isBuffer(data) || data.length < 8) return { ok: false, reason: "header_too_short" };
  if (data.readUInt32LE(0) !== 0x3158454e) return { ok: false, reason: "invalid_magic" };
  const version = data.readUInt16LE(4);
  if (version !== 1 && version !== 2) return { ok: false, reason: "unsupported_version" };
  const count = data.readUInt16LE(6);
  if (count < 1 || count > 24) return { ok: false, reason: "invalid_object_count" };
  const recordSize = version === 1 ? 12 : 16;
  if (data.length !== 8 + count * recordSize) return { ok: false, reason: "invalid_package_length" };
  for (let i = 0; i < count; i++) {
    const offset = 8 + i * recordSize;
    const x = data.readInt32LE(offset);
    const y = data.readInt32LE(offset + 4);
    const z = version === 2 ? data.readInt32LE(offset + 8) : 0;
    const type = data.readUInt32LE(offset + (version === 2 ? 12 : 8));
    if (x < 1 || x > 38 || y < 1 || y > 12 || z < 0 || z > 12 || type > 3)
      return { ok: false, reason: "invalid_scene_object" };
  }
  return { ok: true, version, object_count: count };
}
