#!/usr/bin/env python3
"""Non-launching native bottle-kettle two-process receipt validator.

A synthetic positive only verifies this protocol. Source/actual process closure and
file hashes require independent root attestation, never this producer's self-report.
"""
from __future__ import annotations
import argparse
import hashlib
import json
import re
from pathlib import Path
from uuid import UUID


class ProtocolError(ValueError):
    pass


def require(condition: bool, reason: str) -> None:
    if not condition:
        raise ProtocolError(reason)


def canonical_uuid(value: str) -> str:
    require(isinstance(value, str) and re.fullmatch(r"[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}", value) is not None
            and str(UUID(value)) == value, "noncanonical UUID")
    return value


def plan(work_root: Path, attempt: str) -> dict:
    attempt = canonical_uuid(attempt)
    root = work_root.expanduser().resolve()
    require(root.is_relative_to(Path('/home/dev')), "work root outside /home/dev")
    directory = root / attempt
    require(not directory.exists(), "attempt already exists")
    return {"proposalOnly": True, "canLaunch": False, "attempt": attempt,
            "world": str(directory/"world"), "receipts": str(directory/"receipts"),
            "phases": ["prepare","resume"],
            "pending": ["root binds reviewed source/dependency hashes", "explicit scoped EULA acceptance",
                        "real two-JVM execution and independent process/region verification"]}


def check_resume(work_root: Path, attempt: str) -> None:
    """Validate the exact prepared world and its closed evidence before a JVM may open it."""
    attempt = canonical_uuid(attempt)
    root = work_root.absolute()
    require(root.is_relative_to(Path('/home/dev')) and root.resolve(strict=True) == root,
            "unsafe lifecycle work root")
    directory = root / attempt
    world = directory / 'world'
    receipts = directory / 'receipts'
    for owned in (directory, world, receipts):
        require(owned.is_dir() and owned.resolve(strict=True) == owned,
                "redirected or missing lifecycle directory")

    def regular(path: Path) -> Path:
        require(path.is_file() and path.resolve(strict=True) == path, "unsafe or missing owned file: " + str(path))
        return path

    lock = world / 'session.lock'
    if lock.exists() or lock.is_symlink():
        regular(lock)
    regular(world / 'level.dat')
    marker = regular(world / 'bottle-kettle-fixture-owner.json')
    proof = regular(receipts / 'prepare.raw.json')
    require(marker.stat().st_size <= 4096 and proof.stat().st_size <= 1048576, "unbounded lifecycle marker or receipt")
    owner, prepared = json.loads(marker.read_text()), json.loads(proof.read_text())
    expected = {'attempt': attempt, 'worldPath': str(world)}
    require(isinstance(owner, dict) and isinstance(prepared, dict)
            and all(owner.get(key) == value == prepared.get(key) for key, value in expected.items()),
            "prepare evidence names a different world or attempt")
    require(canonical_uuid(owner.get('worldUuid')) == prepared.get('worldUuid'), "prepare world identity mismatch")
    require(prepared.get('schema') == 'native_bottle_kettle_lifecycle_v2' and prepared.get('phase') == 'prepare'
            and prepared.get('rootMustVerifyProcessExit') is True and prepared.get('nativeSaveCompleted') is True
            and prepared.get('serverStoppedEventObserved') is True and isinstance(prepared.get('shutdownCheckpoint'), dict),
            "resume requires completed native prepare evidence")
    checkpoint(prepared['shutdownCheckpoint'])
    region = regular(world / 'region/r.16.16.mca')
    with region.open('rb') as data:
        digest = hashlib.file_digest(data, 'sha256').hexdigest()
    require(digest == prepared.get('closedRegionSha256'), "prepare region changed before launch")


def integer(value: object, low: int, high: int) -> bool:
    return type(value) is int and low <= value <= high


def checkpoint(value: dict) -> None:
    require(isinstance(value,dict) and {"batch","progress","waterMb","reservedRoots","reservedBottles",
            "reservedWaterMb","inputBottles","outputCount","outputDoses","output"} == set(value),
            "checkpoint shape")
    require(integer(value["progress"],1,1199) and value["batch"] != "none", "incomplete paid batch required")
    require(isinstance(value["batch"],str) and len(value["batch"]) < 32000, "bounded full batch NBT")
    require(value["waterMb"] == value["inputBottles"] == value["outputCount"] == value["outputDoses"] == 0,
            "physical inventory already paid/output not yet produced")
    require(value["reservedRoots"] == value["reservedBottles"] == 4 and value["reservedWaterMb"] == 1000,
            "exact four roots/four bottles/1000 water escrow")
    require(isinstance(value["output"],str), "output item NBT missing")


def validate(prepare: dict, resume: dict) -> dict:
    require(isinstance(prepare, dict) and isinstance(resume, dict), "receipts must be JSON objects")
    require(prepare.get("schema") == resume.get("schema") == "native_bottle_kettle_lifecycle_v2", "wrong schema")
    attempt = canonical_uuid(prepare.get("attempt"))
    require(resume.get("attempt") == attempt, "attempt changed")
    world = canonical_uuid(prepare.get("worldUuid"))
    require(resume.get("worldUuid") == world and resume.get("worldPath") == prepare.get("worldPath"), "world changed")
    require(prepare.get("phase") == "prepare" and resume.get("phase") == "resume", "wrong phases")
    require(integer(prepare.get("pid"),1,2**31-1) and integer(resume.get("pid"),1,2**31-1)
            and prepare["pid"] != resume["pid"], "two actual distinct JVMs required")
    for receipt in (prepare,resume):
        require(receipt.get("directTickCalls") == receipt.get("directLoadCalls") == 0, "manual tick/load injections")
        require(receipt.get("nativeSaveCompleted") is True and receipt.get("serverStoppedEventObserved") is True,
                "native save and normal stop required")
        require(isinstance(receipt.get("closedRegionSha256"),str)
                and re.fullmatch(r"[0-9a-f]{64}",receipt["closedRegionSha256"]), "closed native region hash missing")
        require(receipt.get("sourceInputsStable") is True, "root source provenance missing")
    require(integer(prepare.get("actualUnloadEvents"),1,1000) and prepare.get("getChunkNowNull") is True
            and prepare.get("newBlockEntityIdentity") is True, "ordinary chunk unload/reload not observed")
    require(prepare.get("unloadSnapshot") == prepare.get("reloadBeforeTick"), "unload changed paid batch")
    checkpoint(prepare.get("unloadSnapshot")); checkpoint(prepare.get("shutdownCheckpoint"))
    require(prepare["shutdownCheckpoint"]["progress"] > prepare["unloadSnapshot"]["progress"], "reheat absent")
    require(resume.get("beforeFirstProcessingTick") is True
            and resume.get("before") == prepare["shutdownCheckpoint"], "real restart changed batch")
    final = resume.get("final")
    require(isinstance(final, dict), "final checkpoint must be a JSON object")
    require(final.get("batch") == "none" and final.get("progress") == 1200
            and final.get("waterMb") == final.get("reservedRoots") == final.get("reservedBottles")
            == final.get("reservedWaterMb") == final.get("inputBottles") == 0
            and final.get("outputCount") == 4 and final.get("outputDoses") == 5,
            "four full item bottles not conserved")
    require(resume.get("remainingHeatedTicks") == 1200-prepare["shutdownCheckpoint"]["progress"],
            "work not resumed at exact elapsed checkpoint")
    require(resume.get("commits") == 1 and integer(resume.get("stableTicks"),40,10000), "duplicate/early commit")
    require(resume.get("remainingOwnedProcesses") == [], "owned JVM still alive")
    return {"protocolAccepted":True,"attempt":attempt,
            "nativeAcceptanceRequiresRootProducerAndEvidenceReview":True}


def main() -> None:
    parser=argparse.ArgumentParser(description=__doc__)
    sub=parser.add_subparsers(dest="command",required=True)
    proposal=sub.add_parser("plan"); proposal.add_argument("--work-root",type=Path,required=True)
    proposal.add_argument("--attempt",required=True)
    check=sub.add_parser("validate"); check.add_argument("prepare",type=Path); check.add_argument("resume",type=Path)
    preflight=sub.add_parser("check-resume"); preflight.add_argument("--work-root",type=Path,required=True)
    preflight.add_argument("--attempt",required=True)
    args=parser.parse_args()
    if args.command == 'check-resume':
        check_resume(args.work_root,args.attempt)
        return
    result=plan(args.work_root,args.attempt) if args.command=="plan" else validate(
            json.loads(args.prepare.read_text()),json.loads(args.resume.read_text()))
    print(json.dumps(result,indent=2,sort_keys=True))


if __name__ == "__main__":
    main()
