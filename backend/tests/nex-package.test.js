import test from "node:test";
import assert from "node:assert/strict";
import { validateNexPackage } from "../src/nex-package.js";

function sampleV1() {
  const b=Buffer.alloc(8+2*12);
  b.writeUInt32LE(0x3158454e,0);b.writeUInt16LE(1,4);b.writeUInt16LE(2,6);
  b.writeInt32LE(5,8);b.writeInt32LE(9,12);b.writeUInt32LE(0,16);
  b.writeInt32LE(12,20);b.writeInt32LE(11,24);b.writeUInt32LE(1,28);
  return b;
}
function sampleV2() {
  const b=Buffer.alloc(8+2*16);
  b.writeUInt32LE(0x3158454e,0);b.writeUInt16LE(2,4);b.writeUInt16LE(2,6);
  b.writeInt32LE(5,8);b.writeInt32LE(9,12);b.writeInt32LE(0,16);b.writeUInt32LE(0,20);
  b.writeInt32LE(12,24);b.writeInt32LE(11,28);b.writeInt32LE(3,32);b.writeUInt32LE(1,36);
  return b;
}
test("accepts a valid NEX v1 scene",()=>assert.deepEqual(validateNexPackage(sampleV1()),{ok:true,version:1,object_count:2}));
test("accepts a valid NEX v2 scene with depth",()=>assert.deepEqual(validateNexPackage(sampleV2()),{ok:true,version:2,object_count:2}));
test("rejects invalid magic",()=>{const b=sampleV1();b.writeUInt32LE(0,0);assert.equal(validateNexPackage(b).reason,"invalid_magic");});
test("rejects unsupported versions",()=>{const b=sampleV1();b.writeUInt16LE(3,4);assert.equal(validateNexPackage(b).reason,"unsupported_version");});
test("rejects incorrect byte length",()=>assert.equal(validateNexPackage(sampleV1().subarray(0,19)).reason,"invalid_package_length"));
test("rejects out-of-range object data",()=>{const b=sampleV2();b.writeUInt32LE(99,20);assert.equal(validateNexPackage(b).reason,"invalid_scene_object");});
