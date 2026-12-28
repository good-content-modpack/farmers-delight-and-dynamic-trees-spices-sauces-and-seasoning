#!/usr/bin/env python3
"""Read-only consistency checker. Never launches MC, writes worlds, or grants release acceptance."""
from __future__ import annotations
import argparse
import hashlib
import json
import math
from pathlib import Path
import re
import struct
import uuid
import zlib
from urllib.parse import unquote, urlsplit

# Same source-qualified runtime binary as the strict selector/LVT checker.
# Historical October receipts remain tied to their original checker revision.
SHIPPING = "71e2a8d4199a51e332f4093dfc6c6142b6ba994421de4f88bca6e60385587084"
DESIGN = "fff6fee4403f625571a5494543a7386622b850f77abd79174b01dc7c3bc50000"
MUSTARD = "spices_and_seasoning:wild_mustard"
CROP = {"name": "spices_and_seasoning:mustard_plant", "properties": {"age": "3", "leaf_taken": "false"}}
FIXED = dict(schema="bsf-natural-manifest-v1", seed=20261027, design_sha256=DESIGN,
             shipping_sha256=SHIPPING, controller="ticket-only", core_min=128, core_max=142,
             dest_max=143, max_startup_full=1024, max_measured_full=256, max_total_full=1280,
             max_startup_status=4096, max_remote_status=4096, max_status_positions=8192,
             max_pending=4, max_tickets=64, max_ticks=12000, max_wall_seconds=600,
             queue_events=4096, max_events=131072, max_event_bytes=2048, max_log_bytes=134217728)
STATUSES = {"minecraft:" + s for s in ("empty", "structure_starts", "structure_references", "biomes", "noise", "surface", "carvers", "features", "initialize_light", "light", "spawn", "full")}
COMMON = {"seq", "kind", "attempt", "manifest_sha256"}
FIELDS = {
    "arm": {"shipping_sha256", "code_source"},
    "status": {"cx", "cz", "dimension", "status", "path"},
    "measurement_begin": {"cx", "cz", "startup_full", "startup_status"},
    "wild_head": {"cx", "cz", "call", "configured", "qualifying", "origin", "identity_matches"},
    "physical_return": {"x", "y", "z", "call", "plant", "result"},
    "write_return": {"x", "y", "z", "call", "state", "flags", "depth", "result", "post_matches"},
    "wild_after": {"x", "y", "z", "call", "attempt_index", "write_seq", "state", "committed"},
    "wild_return": {"call", "result"},
    "load_existing": {"cx", "cz", "dimension", "new", "status", "game_time"},
    "full": {"cx", "cz", "dimension", "new", "status", "game_time", "phase"},
    "full_crop": {"x", "y", "z", "full_seq", "state", "soil", "call", "after_seq", "paired"},
    "request": {"cx", "cz", "pending", "held"},
    "release": {"cx", "cz", "held"},
}

class Invalid(ValueError):
    pass

def need(ok, reason):
    if not ok:
        raise Invalid(reason)

def sha(path):
    h = hashlib.sha256()
    with Path(path).open("rb") as f:
        for b in iter(lambda: f.read(65536), b""):
            h.update(b)
    return h.hexdigest()

def strict_json(text):
    def pairs(items):
        d = {}
        for k, v in items:
            need(k not in d, "duplicate JSON key")
            d[k] = v
        return d
    return json.loads(text, object_pairs_hook=pairs,
                      parse_constant=lambda _: (_ for _ in ()).throw(Invalid("nonfinite JSON")))

def load(path, maximum=1048576):
    path = Path(path)
    need(path.stat().st_size <= maximum and not path.is_symlink(), "oversize/symlink input")
    return strict_json(path.read_text())

def mapping(value, reason):
    need(type(value) is dict, reason)
    return value


def backing_jar(source):
    if source.startswith("jar:"):
        need(source.endswith("!/"), "non-root JAR code source")
        source = source[4:-2]
    parsed = urlsplit(source)
    need(not parsed.netloc and not parsed.query and not parsed.fragment, "nonlocal code-source URL")
    path = unquote(parsed.path, errors="strict")
    if parsed.scheme == "union":
        # SecureJarHandler encodes the union file-system ID as a path suffix, not a URL fragment.
        union = re.fullmatch(r"(/.+\.jar)#[0-9]+!/?", path)
        need(union is not None, "invalid Forge union code source")
        path = union.group(1)
    else:
        need(parsed.scheme == "file", "unsupported code-source URL")
    need(path.startswith("/"), "nonabsolute code-source path")
    return path


def integer(v, reason="expected integer"):
    need(type(v) is int, reason)
    return v

def boolean(v):
    need(type(v) is bool, "expected actual boolean")
    return v

def position(e):
    return tuple(integer(e[k]) for k in ("x", "y", "z"))

def chunk(e):
    return integer(e["cx"]), integer(e["cz"])

def destination(c):
    return all(128 <= v <= 143 for v in c)

def core(c):
    return all(128 <= v <= 142 for v in c)

def remote(c):
    return all(104 <= v <= 167 for v in c)

def startup(c, spawn):
    return all(s - 32 <= v <= s + 31 for v, s in zip(c, spawn))

def state(s):
    need(type(s) is dict and set(s) == {"name", "properties"}, "state schema")
    need(type(s["name"]) is str and ":" in s["name"], "state name")
    need(type(s["properties"]) is dict and all(type(k) is str and type(v) is str for k, v in s["properties"].items()), "state properties")
    return s

# Minimal bounded read-only NBT/Anvil reader; no Minecraft/library/world execution.
class NBT:
    def __init__(self, data):
        need(len(data) <= 16 * 1024 * 1024, "NBT byte budget")
        self.data, self.i, self.nodes = data, 0, 0
    def take(self, n):
        need(0 <= n <= len(self.data) - self.i, "truncated NBT")
        p = self.data[self.i:self.i+n]; self.i += n
        return p
    def number(self, fmt):
        return struct.unpack(">" + fmt, self.take(struct.calcsize(fmt)))[0]
    def string(self):
        return self.take(self.number("H")).decode("utf-8")
    def count(self):
        n = self.number("i"); need(0 <= n <= 1048576, "NBT allocation budget"); return n
    def value(self, tag, depth=0):
        self.nodes += 1
        need(depth <= 32 and self.nodes <= 1048576, "NBT depth/node budget")
        if tag in (1, 2, 3, 4, 5, 6):
            return self.number({1:"b", 2:"h", 3:"i", 4:"q", 5:"f", 6:"d"}[tag])
        if tag == 7: return self.take(self.count())
        if tag == 8: return self.string()
        if tag == 9:
            item, n = self.number("B"), self.count()
            need(item != 0 or n == 0, "nonempty END list")
            return [self.value(item, depth+1) for _ in range(n)]
        if tag == 10:
            out = {}
            while True:
                item = self.number("B")
                if item == 0: return out
                name = self.string(); need(name not in out, "duplicate NBT key")
                out[name] = self.value(item, depth+1)
        if tag in (11, 12):
            return [self.number("i" if tag == 11 else "q") for _ in range(self.count())]
        raise Invalid("unsupported NBT tag")
    def root(self):
        need(self.number("B") == 10, "noncompound root")
        self.string(); value = self.value(10)
        need(self.i == len(self.data), "trailing NBT bytes")
        return value

def inflate(data, mode):
    d = zlib.decompressobj(mode)
    out = d.decompress(data, 16 * 1024 * 1024 + 1)
    need(len(out) <= 16 * 1024 * 1024 and d.eof and not d.unconsumed_tail and not d.unused_data,
         "compressed NBT budget/truncation/trailing data")
    return out

def region_path(world, cx, cz):
    return world / "region" / f"r.{cx >> 5}.{cz >> 5}.mca"


def anvil(world, p):
    x, y, z = p; cx, cz = x >> 4, z >> 4
    path = region_path(world, cx, cz)
    need(path.resolve() == path and path.stat().st_size <= 256 * 1024 * 1024, "MCA path/size")
    with path.open("rb") as f:
        f.seek(((cx & 31) + (cz & 31) * 32) * 4)
        loc = f.read(4); need(len(loc) == 4, "missing MCA header")
        sector, count = int.from_bytes(loc[:3], "big"), loc[3]
        need(sector >= 2 and count > 0 and (sector + count) * 4096 <= path.stat().st_size, "bad MCA sector")
        f.seek(sector * 4096); header = f.read(5)
        need(len(header) == 5, "truncated chunk header")
        size, codec = int.from_bytes(header[:4], "big"), header[4]
        need(1 <= size <= count * 4096 - 4 and codec in (1, 2, 3), "chunk length/unsupported external codec")
        encoded = f.read(size-1); need(len(encoded) == size-1, "truncated chunk body")
    data = encoded if codec == 3 else inflate(encoded, 31 if codec == 1 else 15)
    nbt = NBT(data).root()
    need(nbt.get("xPos") == cx and nbt.get("zPos") == cz and nbt.get("Status") == "minecraft:full", "saved chunk identity/status")
    return path, nbt

def block_at(nbt, p):
    x, y, z = p
    raw_sections = nbt.get("sections", [])
    need(type(raw_sections) is list, "NBT sections shape")
    sections = [s for s in raw_sections if mapping(s, "NBT section shape").get("Y") == y >> 4]
    need(len(sections) <= 1, "duplicate section")
    if not sections or "block_states" not in sections[0]:
        return {"name":"minecraft:air", "properties":{}}
    bs = mapping(sections[0]["block_states"], "NBT block states shape"); palette = bs["palette"]
    need(type(palette) is list and 1 <= len(palette) <= 4096, "palette shape/size")
    index = 0
    if len(palette) > 1:
        bits = max(4, (len(palette)-1).bit_length()); per = 64 // bits
        words = bs.get("data", []); need(type(words) is list and len(words) == math.ceil(4096/per), "packed state length")
        offset = (y & 15) * 256 + (z & 15) * 16 + (x & 15)
        index = ((words[offset // per] & ((1 << 64)-1)) >> ((offset % per)*bits)) & ((1 << bits)-1)
    need(index < len(palette), "palette index")
    entry = mapping(palette[index], "palette entry shape")
    return state({"name":entry["Name"], "properties":entry.get("Properties", {})})

def check_world_metadata(world):
    p = world / "level.dat"; need(p.resolve() == p and p.stat().st_size <= 16*1024*1024, "level.dat size/path")
    data = NBT(inflate(p.read_bytes(), 31)).root()["Data"]
    gen = data["WorldGenSettings"]
    need(gen["seed"] == 20261027 and gen["generate_features"] == 1 and gen["bonus_chest"] == 0, "saved seed/features/bonus-chest")
    overworld = gen["dimensions"]["minecraft:overworld"]["generator"]
    need(overworld["type"] == "minecraft:noise" and overworld["settings"] == "minecraft:overworld", "not NORMAL Overworld")
    biome = overworld["biome_source"]
    need(biome["type"] == "minecraft:multi_noise" and biome["preset"] == "minecraft:overworld", "not vanilla multi-noise")
    return p

def check(receipt, approved_manifest_sha256):
    receipt = Path(receipt)
    need(receipt.is_absolute() and receipt.resolve() == receipt, "noncanonical receipt")
    manifest_path = receipt / "manifest.json"
    need(sha(manifest_path) == approved_manifest_sha256, "manifest not ROOT-approved hash")
    m = mapping(load(manifest_path, 65536), "manifest object")
    need(set(m) == set(FIXED) | {"attempt", "world", "shipping_jar"}, "manifest keys")
    for k, v in FIXED.items(): need(type(m[k]) is type(v) and m[k] == v, "manifest fixed field " + k)
    attempt = str(uuid.UUID(m["attempt"])); need(attempt == m["attempt"], "noncanonical UUID")
    world = Path(m["world"]); jar = Path(m["shipping_jar"])
    need(world.is_absolute() and world.resolve() == world and jar.is_absolute() and jar.resolve() == jar, "world/JAR path")
    for directory in (world, receipt):
        marker = directory / ".natural-owner"
        need(not marker.is_symlink() and marker.read_text() == attempt + "\n", "ownership marker")
    need(sha(jar) == SHIPPING, "shipping JAR drift")
    raw = mapping(load(receipt / "observer-raw.json"), "observer summary object")
    root = mapping(load(receipt / "root-final.json", 16*1024*1024), "ROOT summary object")
    need(root["schema"] == "bsf-natural-root-final-v1", "root schema")
    for o in (raw, root):
        need(o["attempt"] == attempt and o["manifest_sha256"] == approved_manifest_sha256, "summary identity")
    for k in ("source_inputs_stable", "runtime_jar_verified", "sidecar_only", "no_gametest", "no_players", "clean_shutdown", "fixture_no_world_mutation", "startup_trace_complete", "no_late_events", "ap_selectors_verified", "mixin_application_verified"):
        need(root[k] is True, "missing ROOT attestation " + k)
    need(root["exit_code"] == 0 and type(root["exit_code"]) is int and root["remaining_owned_pids"] == [] and root["timed_out"] is False, "exit/PIDs/timeout")
    need(type(root["hard_cpu_limit"]) is int and 0 < root["hard_cpu_limit"] <= 2, "hard CPU limit")
    need(type(root["hard_memory_bytes"]) is int and 0 < root["hard_memory_bytes"] <= 2147483648, "hard memory limit")
    need(type(root["wall_seconds"]) in (int, float) and math.isfinite(root["wall_seconds"]) and 0 <= root["wall_seconds"] <= 600, "wall budget")
    need(0 <= integer(root["native_ticks"]) <= 12000, "tick budget")
    before_inputs = mapping(root["input_pre"], "input_pre hash mapping")
    after_inputs = mapping(root["input_post"], "input_post hash mapping")
    need(before_inputs and before_inputs == after_inputs, "input hash drift")
    mca_hashes = mapping(root["mca_sha256"], "MCA hash mapping")
    for p, digest in before_inputs.items():
        path = Path(p); need(path.is_absolute() and path.resolve() == path and sha(path) == digest, "input bytes changed")
    need(raw["qualification"] == "RAW_OBSERVER_ONLY_NOT_NATIVE_ACCEPTANCE" and raw["invalid"] == "", "raw observer invalid")
    for k in ("dropped", "queued", "open_calls", "pending", "held"): need(type(raw[k]) is int and raw[k] == 0, "unclosed/dropped observer state")
    need(raw["sealed"] is True and raw["measurement_started"] is True, "unsealed/not measured")
    ep = receipt / "events.jsonl"; need(ep.stat().st_size <= FIXED["max_log_bytes"] and not ep.is_symlink(), "event log size/path")
    need(sha(ep) == root["event_sha256"], "event hash")
    events, byte_count = [], 0
    with ep.open("rb") as f:
        while True:
            line = f.readline(FIXED["max_event_bytes"] + 1)
            if not line: break
            need(len(line) <= FIXED["max_event_bytes"] and line.endswith(b"\n"), "event size/truncation")
            byte_count += len(line); need(len(events) < FIXED["max_events"], "event cap")
            e = mapping(strict_json(line.decode()), "event object"); events.append(e)
    need(len(events) == integer(raw["events"]) and byte_count == integer(raw["bytes"]), "event accounting")
    statuses, fulls, existing, observed, held, pending = set(), {}, set(), set(), set(), set()
    calls, writes, physical, call_commits, placements = {}, {}, {}, {}, {}
    crops, crop_positions, seen_call = [], set(), set()
    spawn = None; paired = 0; active_full = None
    for seq, e in enumerate(events, 1):
        need(integer(e["seq"]) == seq and e["attempt"] == attempt and e["manifest_sha256"] == approved_manifest_sha256, "event sequence/identity")
        kind = e["kind"]; need(type(kind) is str and kind in FIELDS and set(e) == COMMON | FIELDS[kind], "event schema " + str(kind))
        if "call" in e: integer(e["call"])
        if kind != "full_crop": active_full = None
        if kind == "arm":
            need(seq == 1 and e["shipping_sha256"] == SHIPPING and type(e["code_source"]) is str, "arm/runtime code source")
            need(backing_jar(e["code_source"]) == str(jar), "runtime JAR code-source boundary")
        else: need(events and events[0]["kind"] == "arm", "missing arm")
        if kind == "status":
            c = chunk(e); need(e["dimension"] == "minecraft:overworld" and e["path"] in ("schedule", "generate"), "status dimension/path")
            need(type(e["status"]) is str and e["status"] in STATUSES, "status ID")
            statuses.add(c); observed.add(c)
        elif kind == "measurement_begin":
            need(spawn is None and not held, "repeat/late measurement begin")
            spawn = chunk(e)
            need(not (spawn[0]+31 >= 104 and spawn[0]-32 <= 167 and spawn[1]+31 >= 104 and spawn[1]-32 <= 167), "overlapping reservations")
            need(integer(e["startup_full"]) == len(fulls) and integer(e["startup_status"]) == len(statuses), "startup counters")
            need(all(startup(c, spawn) for c in statuses | existing)
                 and all(startup(c, spawn) and not destination(c) for c in fulls), "startup outside/freshness")
        elif kind == "request":
            c = chunk(e); need(spawn is not None and destination(c) and c not in held and c not in fulls and c not in existing, "request admission")
            held.add(c); pending.add(c)
            need(len(pending) <= 4 and len(held) <= 64 and integer(e["pending"]) == len(pending) and integer(e["held"]) == len(held), "request counters")
        elif kind == "release":
            c = chunk(e); need(c in held and c in fulls, "release before actual new FULL")
            held.remove(c); pending.discard(c); need(integer(e["held"]) == len(held), "release count")
        elif kind in ("full", "load_existing"):
            c = chunk(e); need(e["dimension"] == "minecraft:overworld" and e["status"] == "minecraft:full", "load dimension/status")
            need(integer(e["game_time"]) >= 0 and boolean(e["new"]) is (kind == "full"), "load freshness")
            observed.add(c)
            if kind == "load_existing":
                need(c not in pending or c in fulls, "existing chunk cannot satisfy pending freshness")
                existing.add(c)
            else:
                need(c not in fulls and c not in existing, "first FULL already observed"); fulls[c] = e; statuses.add(c)
                measured = spawn is not None and destination(c)
                need(e["phase"] == ("remote" if measured else "startup"), "FULL phase")
                if measured:
                    need(c in pending, "unrequested remote FULL")
                    active_full = (c, seq)
                elif spawn is not None: need(startup(c, spawn), "unexpected FULL")
        elif kind == "wild_head":
            call = integer(e["call"]); need(call > 0 and call not in seen_call and integer(e["identity_matches"]) == 1, "call identity")
            seen_call.add(call); calls[call] = e; position(mapping(e["origin"], "worldgen origin object"))
            need(type(e["configured"]) is str and boolean(e["qualifying"]) == (spawn is not None and core(chunk(e)) and e["configured"] == MUSTARD), "qualification scope")
        elif kind == "physical_return":
            need(e["call"] in calls and type(e["plant"]) is str, "physical scope"); position(e); boolean(e["result"]); physical[e["call"]] = e
        elif kind == "write_return":
            need(e["call"] in calls and integer(e["flags"]) == 2 and integer(e["depth"]) == 512, "write scope/flags/depth")
            position(e); state(e["state"]); boolean(e["result"]); boolean(e["post_matches"])
            need(e["result"] or not e["post_matches"], "false write matches")
            writes[e["call"]] = e
        elif kind == "wild_after":
            call = e["call"]; w = writes.pop(call, None); p = physical.pop(call, None)
            need(call in calls and w is not None and w["seq"] == integer(e["write_seq"])
                 and p is not None and p["result"] is True and p["seq"] < w["seq"], "AFTER missing current native pair")
            pos = position(e)
            need(pos == position(w) == position(p) and state(e["state"]) == w["state"], "AFTER pair mismatch")
            need(0 <= integer(e["attempt_index"]) < 12 and boolean(e["committed"]) == (w["result"] and w["post_matches"]), "AFTER attempt/commit")
            if calls[call]["qualifying"] and e["state"]["name"] == CROP["name"]:
                need(p["plant"] == "mustard", "wrong physical plant for mustard")
                if e["committed"] and destination((pos[0] >> 4, pos[2] >> 4)):
                    commits = call_commits.setdefault(call, {})
                    need(pos not in commits, "ambiguous committed position in call")
                    commits[pos] = e
        elif kind == "wild_return":
            call = e["call"]; need(call in calls, "return without head"); calls.pop(call)
            writes.pop(call, None); physical.pop(call, None)
            commits = call_commits.pop(call, {})
            if boolean(e["result"]):
                for pos, placed in commits.items():
                    need(pos not in placements, "ambiguous committed position")
                    placements[pos] = (placed, seq)
        elif kind == "full_crop":
            pos = position(e); c = (pos[0] >> 4, pos[2] >> 4)
            need(pos not in crop_positions, "duplicate first-FULL crop"); crop_positions.add(pos)
            full_seq = integer(e["full_seq"]); after_seq = integer(e["after_seq"])
            need(active_full == (c, full_seq), "crop outside contiguous first remote FULL scan")
            state(e["state"]); state(e["soil"])
            need(e["state"]["name"] == CROP["name"], "FULL crop is not mustard")
            observation = placements.get(pos)
            if observation is None:
                need(e["call"] == after_seq == 0 and not boolean(e["paired"]), "unattributed crop identity")
            else:
                a, returned = observation
                need(a["seq"] < returned < full_seq and e["call"] == a["call"] and after_seq == a["seq"], "crop native chronology/identity")
                need(boolean(e["paired"]) == (a["state"] == e["state"]), "crop pairing differs from observed state")
            if e["paired"]:
                need(e["state"] == CROP and e["soil"]["name"] != "minecraft:air", "crop state/soil")
                crops.append(e); paired += 1
        need(len(observed) <= 8192 and len(fulls) <= 1280, "global footprint cap")
        if spawn is None: need(len(observed) <= 4096 and len(fulls) <= 1024, "startup cap")
        elif kind in ("status", "full", "load_existing"):
            c = chunk(e)
            need(startup(c, spawn) or remote(c), "status outside reservations")
            # Disjoint fixed64x64 squares imply each unique-position partition <=4096.
            if kind == "full":
                need(sum(startup(c, spawn) for c in fulls) <= 1024 and sum(destination(c) for c in fulls) <= 256, "FULL partition cap")
    need(spawn is not None and not calls and not held and not pending, "incomplete observer lifecycle")
    need(integer(raw["status_positions"]) == len(statuses) and integer(raw["full_positions"]) == len(fulls) and integer(raw["paired_crops"]) == paired, "summary counts")
    need(any(e["kind"] == "status" and e["path"] == "schedule" and e["status"] == "minecraft:empty" for e in events), "missing EMPTY coverage")
    need(any(e["kind"] == "status" and e["path"] == "generate" for e in events), "no actual native generation trace")
    metadata = check_world_metadata(world)
    need(root["level_dat_sha256"] == sha(metadata), "metadata hash")
    matched = saved_matches(world, crops, mca_hashes)
    return {"outcome":"CHAIN_CONSISTENT_REQUIRES_ROOT_REVIEW" if matched else "INCONCLUSIVE",
            "native_qualification":"NOT_GRANTED_BY_THIS_CHECKER", "attempt":attempt,
            "status_positions":len(statuses), "new_full":len(fulls), "matched":matched,
            "scope":"ONE_SHOT_MUSTARD_ONLY_NOT_ALL_NINE"}

def saved_matches(world, crops, mca_hashes):
    chunks = {}
    for crop in crops:
        p = position(crop)
        chunks.setdefault((p[0] >> 4, p[2] >> 4), []).append(crop)
    regions = set()
    matched = []
    for (cx, cz), chunk_crops in chunks.items():
        path = region_path(world, cx, cz)
        if path not in regions:
            need(path.resolve() == path and path.stat().st_size <= 256 * 1024 * 1024, "MCA path/size")
            need(mca_hashes.get(str(path)) == sha(path), "closed MCA hash")
            regions.add(path)
        _, nbt = anvil(world, position(chunk_crops[0]))
        for crop in chunk_crops:
            p = position(crop)
            if block_at(nbt, p) == crop["state"] and block_at(nbt, (p[0], p[1]-1, p[2])) == crop["soil"]:
                matched.append({"position":p, "call":crop["call"], "full_seq":crop["full_seq"], "mca":str(path)})
        del nbt
    return matched


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("receipt", type=Path); p.add_argument("--manifest-sha256", required=True)
    a = p.parse_args()
    try:
        result = check(a.receipt, a.manifest_sha256)
    except (OSError, KeyError, TypeError, ValueError, StopIteration, OverflowError, RecursionError, struct.error, zlib.error) as e:
        print(json.dumps({"outcome":"INVALID", "reason":str(e), "native_qualification":"NOT_GRANTED"})); return 1
    print(json.dumps(result, indent=2)); return 0 if result["matched"] else 2

if __name__ == "__main__":
    raise SystemExit(main())
