import test from "node:test";
import assert from "node:assert/strict";
import { validateNexPackage } from "../src/nex-package.js";

function sample() {
  const b = Buffer.alloc(8 + 2 * 12);
  b.writeUInt32LE(0x3158454e, 0);
  b.writeUInt16LE(1, 4);
  b.writeUInt16LE(2, 6);
  b.writeInt32LE(5, 8); b.writeInt32LE(9, 12); b.writeUInt32LE(0, 16);
  b.writeInt32LE(12, 20); b.writeInt32LE(11, 24); b.writeUInt32LE(1, 28);
  return b;
}
test("accepts a valid NEX v1 scene", () => {
  assert.deepEqual(validateNexPackage(sample()), { ok:true, version:1, object_count:2 });
});
test("rejects invalid magic", () => {
  const b=sample(); b.writeUInt32LE(0,0);
  assert.equal(validateNexPackage(b).reason,"invalid_magic");
});
test("rejects unsupported versions", () => {
  const b=sample(); b.writeUInt16LE(2,4);
  assert.equal(validateNexPackage(b).reason,"unsupported_version");
});
test("rejects incorrect byte length", () => {
  const b=sample().subarray(0,19);
  assert.equal(validateNexPackage(b).reason,"invalid_package_length");
});
test("rejects out-of-range object data", () => {
  const b=sample(); b.writeUInt32LE(9,16);
  assert.equal(validateNexPackage(b).reason,"invalid_scene_object");
});
