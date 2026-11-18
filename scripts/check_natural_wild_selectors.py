#!/usr/bin/env python3
"""Bounded binary selector/LVT inspection, no JVM/class loading/Mixin application."""
from __future__ import annotations
import argparse
import hashlib
import json
from pathlib import Path
import struct
import zipfile

# Reobfuscated source JAR from the 74/74 native-qualified source build. The
# complete binary hash remains mandatory; bytecode selectors are checked below.
SHIPPING = "5b3bf43448da0ca6e4d07384c78169b363b840a42585da77641a6be8e056701f"
SRG_MC = "df6f859a95431fa876367365d90d5ea104fb1fc2f75a99631546bffc0e20f22d"
PLACE = "(Lnet/minecraft/world/level/levelgen/feature/FeaturePlaceContext;)Z"
WRITE3 = "(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"
WRITE4 = "(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z"

class Bad(ValueError): pass

def need(ok, reason):
    if not ok: raise Bad(reason)

class Reader:
    def __init__(self, data): self.data, self.i = data, 0
    def get(self, n):
        need(0 <= n <= len(self.data)-self.i, "classfile truncated")
        out = self.data[self.i:self.i+n]; self.i += n; return out
    def num(self, size): return int.from_bytes(self.get(size), "big")

class Class:
    def __init__(self, data):
        r = Reader(data); need(r.num(4) == 0xCAFEBABE, "class magic"); r.get(4)
        self.pool = [None] * r.num(2); i = 1
        while i < len(self.pool):
            tag = r.num(1)
            if tag == 1: value = r.get(r.num(2)).decode("utf-8")
            elif tag in (7, 8, 16, 19, 20): value = r.num(2)
            elif tag in (9, 10, 11, 12, 17, 18): value = (r.num(2), r.num(2))
            elif tag in (3, 4): value = r.get(4)
            elif tag in (5, 6): value = r.get(8)
            elif tag == 15: value = (r.num(1), r.num(2))
            else: raise Bad("constant pool tag")
            self.pool[i] = (tag, value); i += 2 if tag in (5, 6) else 1
        self.access = r.num(2); self.name = self.classname(r.num(2)); r.get(2)
        r.get(2*r.num(2)); self.fields = self.members(r); self.methods = self.members(r)
        self.attrs(r); need(r.i == len(data), "class trailing bytes")
    def utf(self, i):
        tag, value = self.pool[i]; need(tag == 1, "nonutf constant"); return value
    def classname(self, i):
        tag, value = self.pool[i]; need(tag == 7, "nonclass constant"); return self.utf(value)
    def attrs(self, r):
        out = {}
        for _ in range(r.num(2)):
            name = self.utf(r.num(2)); need(name not in out, "duplicate attribute"); out[name] = r.get(r.num(4))
        return out
    def members(self, r):
        out = []
        for _ in range(r.num(2)):
            access, name, desc = r.num(2), self.utf(r.num(2)), self.utf(r.num(2))
            out.append(dict(access=access, name=name, desc=desc, attrs=self.attrs(r)))
        return out
    def method(self, name, desc):
        found = [m for m in self.methods if m["name"] == name and m["desc"] == desc]
        need(len(found) == 1, "selector zero/multiple " + name + desc); return found[0]
    def code(self, method):
        r = Reader(method["attrs"]["Code"]); stack, locals_ = r.num(2), r.num(2)
        code = r.get(r.num(4)); r.get(8*r.num(2)); attrs = self.attrs(r)
        need(r.i == len(r.data), "code attribute trailing bytes")
        table = []
        if "LocalVariableTable" in attrs:
            t = Reader(attrs["LocalVariableTable"])
            for _ in range(t.num(2)):
                start, length, name, desc, slot = [t.num(2) for _ in range(5)]
                table.append(dict(start=start, end=start+length, name=self.utf(name), desc=self.utf(desc), slot=slot))
            need(t.i == len(t.data), "LVT trailing bytes")
        return code, table, stack, locals_
    def member_ref(self, index):
        tag, (owner, nt) = self.pool[index]; need(tag in (9, 10, 11), "nonmember ref")
        nt_tag, (name, desc) = self.pool[nt]; need(nt_tag == 12, "member name/type")
        return self.classname(owner), self.utf(name), self.utf(desc)

def instructions(code):
    lengths = {0x10:1, 0x11:2, 0x12:1, 0x13:2, 0x14:2, 0x84:2,
               0xb9:4, 0xba:4, 0xbc:1, 0xc5:3, 0xc6:2, 0xc7:2, 0xc8:4, 0xc9:4}
    for op in list(range(0x15,0x1a)) + list(range(0x36,0x3b)) + [0xa9]: lengths[op] = 1
    for op in list(range(0x99,0xa9)) + list(range(0xb2,0xb9)) + [0xbb,0xbd,0xc0,0xc1]: lengths[op] = 2
    pc = 0
    while pc < len(code):
        start = pc; op = code[pc]; pc += 1; need(op <= 0xc9, "unsupported opcode")
        if op in (0xaa,0xab):
            pc += (-pc) % 4; need(pc+8 <= len(code), "switch truncation")
            if op == 0xaa:
                _, lo, hi = struct.unpack_from(">iii", code, pc); need(0 <= hi-lo <= 65535, "switch size"); pc += 12 + 4*(hi-lo+1)
            else:
                _, n = struct.unpack_from(">ii", code, pc); need(0 <= n <= 65535, "lookup size"); pc += 8 + 8*n
        elif op == 0xc4:
            need(pc < len(code), "wide truncation"); pc += 5 if code[pc] == 0x84 else 3
        else: pc += lengths.get(op,0)
        need(pc <= len(code), "instruction truncation")
        yield start, op, code[start+1:pc], pc
    need(pc == len(code), "instruction boundary")

def cls(jar, name):
    with zipfile.ZipFile(jar) as z:
        info = z.getinfo(name + ".class"); need(info.file_size <= 4*1024*1024, "class size"); return Class(z.read(info))

def check(shipping, srg_mc):
    need(hashlib.sha256(Path(shipping).read_bytes()).hexdigest() == SHIPPING, "not pinned source-qualified shipping JAR")
    need(hashlib.sha256(Path(srg_mc).read_bytes()).hexdigest() == SRG_MC, "not pinned Forge47.4.22 SRG JAR")
    w = cls(shipping, "com/bettercontent/betterspicyfarmers/cultivation/WildSpiceFeature")
    code, lvt, _, _ = w.code(w.method("m_142674_", PLACE)); ins = list(instructions(code))
    invokes = [(pc, nxt) for pc, op, args, nxt in ins if op == 0xb9 and w.member_ref(int.from_bytes(args[:2], "big")) == ("net/minecraft/world/level/WorldGenLevel", "m_7731_", WRITE3)]
    need(invokes == [(201,206)], "Wild exact invocation drift")
    need(sum(op == 0xac for _,op,_,_ in ins) == 2 and code[206:209] == bytes((0x57,0x04,0x3e)), "Wild returns/discarded boolean drift")
    expected = {2:("level","Lnet/minecraft/world/level/WorldGenLevel;"),3:("placed","Z"),4:("i","I"),5:("x","I"),6:("z","I"),7:("pos","Lnet/minecraft/core/BlockPos;"),8:("state","Lnet/minecraft/world/level/block/state/BlockState;")}
    active = {v["slot"]:(v["name"],v["desc"]) for v in lvt if v["start"] <= 206 < v["end"]}
    need(all(active.get(k) == v for k,v in expected.items()), "Wild captured prefix ambiguity")
    checks = []
    definitions = [
        (shipping,"com/bettercontent/betterspicyfarmers/cultivation/SpicePlantBlock","physicalEligible","(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z",1),
        (srg_mc,"net/minecraft/server/level/WorldGenRegion","m_6933_",WRITE4,2),
        (srg_mc,"net/minecraft/server/level/ChunkMap","m_140292_","(Lnet/minecraft/server/level/ChunkHolder;Lnet/minecraft/world/level/chunk/ChunkStatus;)Ljava/util/concurrent/CompletableFuture;",None),
        (srg_mc,"net/minecraft/world/level/chunk/ChunkStatus","m_280308_","(Ljava/util/concurrent/Executor;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ChunkGenerator;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplateManager;Lnet/minecraft/server/level/ThreadedLevelLightEngine;Ljava/util/function/Function;Ljava/util/List;)Ljava/util/concurrent/CompletableFuture;",None)]
    for jar, owner, name, desc, returns in definitions:
        c = cls(jar, owner); m = c.method(name, desc); body, _, _, _ = c.code(m)
        count = sum(op == 0xac for _,op,_,_ in instructions(body))
        if returns is not None: need(count == returns, "RETURN require/allow drift " + name)
        checks.append(dict(owner=owner,name=name,descriptor=desc,ireturns=count))
    cm = cls(srg_mc, "net/minecraft/server/level/ChunkMap")
    need(len([f for f in cm.fields if f["name"] == "f_140133_" and f["desc"] == "Lnet/minecraft/server/level/ServerLevel;" and (f["access"] & 0x10)]) == 1, "exact final shadow field")
    lw = cls(srg_mc, "net/minecraft/world/level/LevelWriter")
    forward, _, _, _ = lw.code(lw.method("m_7731_", WRITE3))
    need(any(op == 0xb9 and lw.member_ref(int.from_bytes(args[:2],"big")) == ("net/minecraft/world/level/LevelWriter","m_6933_",WRITE4) for _,op,args,_ in instructions(forward)), "native default forwarding missing")
    return dict(outcome="BINARY_SELECTORS_AND_LVT_PREFIX_MATCH", shipping_sha256=SHIPPING,
                srg_mc_sha256=hashlib.sha256(Path(srg_mc).read_bytes()).hexdigest(),
                wild_invoke_pc=201,wild_after_pc=206,capture_prefix=expected,selectors=checks,
                annotation_processor="NOT_RUN_BY_THIS_CHECKER",mixin_application="NOT_PROVEN",local_capture_application="NOT_PROVEN")

def main():
    p = argparse.ArgumentParser(description=__doc__); p.add_argument("shipping",type=Path);p.add_argument("srg_mc",type=Path);a=p.parse_args()
    try: print(json.dumps(check(a.shipping,a.srg_mc),indent=2));return 0
    except (Bad,OSError,KeyError,ValueError,struct.error) as e: print(json.dumps(dict(outcome="BLOCKED",reason=str(e))));return 1
if __name__ == "__main__": raise SystemExit(main())
