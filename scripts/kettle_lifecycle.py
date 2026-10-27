#!/usr/bin/env python3
"""Non-launching kettle lifecycle plan/receipt validator. No subprocess execution.

Synthetic unit tests qualify this protocol logic only. Actual native producer,
launcher contract and root-run two-JVM evidence are still required.
"""
from __future__ import annotations
import argparse
import json
import re
from pathlib import Path
from uuid import UUID


class ProtocolError(ValueError):
    pass


def require(condition: bool, message: str) -> None:
    if not condition:
        raise ProtocolError(message)


def canonical_uuid(value: str) -> str:
    require(isinstance(value, str) and str(UUID(value)) == value, "noncanonical UUID")
    return value


def plan(work_root: Path, attempt: str) -> dict:
    attempt = canonical_uuid(attempt)
    root = work_root.expanduser().resolve()
    require(root.is_relative_to(Path('/home/dev')), "work root must be under /home/dev")
    directory = root / attempt
    require(not directory.exists(), "fresh UUID directory already exists")
    return {"proposalOnly": True, "canLaunch": False, "attempt": attempt,
            "world": str(directory / "world"), "receipts": str(directory / "receipts"),
            "phases": ["prepare", "resume"],
            "pending": ["root launcher approval", "native producer implementation", "explicit fresh-world EULA scope", "actual two-JVM execution"]}


def integer(value: object, low: int, high: int) -> bool:
    return type(value) is int and low <= value <= high


def checkpoint(snapshot: dict) -> None:
    require(set(snapshot) == {"progress", "active", "ingredients", "input", "output"}, "checkpoint schema mismatch")
    require(integer(snapshot["progress"], 1, 1199), "checkpoint must be incomplete actual progress")
    require(snapshot["active"] == "chilli_sauce", "unexpected active recipe")
    require(snapshot["input"] == {"fluid": "minecraft:water", "mb": 1000}, "checkpoint water not intact")
    require(snapshot["output"] == {"fluid": "minecraft:empty", "mb": 0}, "checkpoint output not empty")
    ingredients = snapshot["ingredients"]
    require(isinstance(ingredients, list) and len(ingredients) == 1, "unexpected checkpoint inventory")
    require(ingredients[0].get("item") == "better_spicy_farmers:chilli" and ingredients[0].get("count") == 4, "checkpoint exact ingredient costs")
    require(isinstance(ingredients[0].get("nbt"), str), "full ingredient NBT missing")


def validate(prepare: dict, resume: dict) -> dict:
    require(prepare.get("schema") == resume.get("schema") == "native_kettle_lifecycle_v1", "unsupported receipt schema")
    attempt = canonical_uuid(prepare.get("attempt"))
    require(resume.get("attempt") == attempt, "attempt mismatch")
    world = canonical_uuid(prepare.get("worldUuid"))
    require(resume.get("worldUuid") == world, "world identity mismatch")
    require(prepare.get("phase") == "prepare" and resume.get("phase") == "resume", "wrong lifetimes")
    require(integer(prepare.get("pid"), 1, 2**31-1) and integer(resume.get("pid"), 1, 2**31-1) and prepare["pid"] != resume["pid"], "two distinct actual JVMs required")
    for receipt in (prepare, resume):
        require(all(integer(receipt.get(key), 0, 0) for key in ("directTickCalls", "directLoadCalls", "progressWrites")), "synthetic tick/load/progress injection")
        require(receipt.get("sourceInputsStable") is True, "source/dependency identity unstable")
    require(prepare.get("ownedTicketReleased") is True and integer(prepare.get("targetChunkUnloadEvents"), 1, 1000), "actual target chunk unload not observed")
    require(prepare.get("getChunkNowNull") is True and prepare.get("oldCapabilitiesInvalid") is True and prepare.get("newBlockEntityIdentity") is True, "chunk remained loaded or old block entity reused")
    require(prepare.get("unloadSnapshot") == prepare.get("reloadBeforeTick"), "unload/reload changed native resources")
    checkpoint(prepare.get("unloadSnapshot", {}))
    saved = prepare.get("shutdownCheckpoint", {})
    checkpoint(saved)
    require(prepare.get("nativeSaveCompleted") is True and isinstance(prepare.get("closedRegionSha256"), str) and re.fullmatch(r"[0-9a-f]{64}", prepare["closedRegionSha256"]), "actual closed-world save receipt missing")
    require(resume.get("beforeFirstProcessingTick") is True and resume.get("before") == saved, "restart not exact before-first-tick native restoration")
    remaining = 1200 - saved["progress"]
    require(resume.get("heatTicksUntilCommit") == remaining, "remaining native processing duration changed")
    require(resume.get("earlyResourceMutation") is False and resume.get("commits") == 1, "early/duplicate commit")
    require(integer(resume.get("stableTicks"), 40, 10000), "forty stable native ticks required")
    require(resume.get("final") == {"ingredients": [], "input": {"fluid": "minecraft:empty", "mb": 0}, "output": {"fluid": "better_spicy_farmers:chilli_sauce", "mb": 1000}}, "final native resource conservation failed")
    require(resume.get("remainingOwnedProcesses") == [], "owned lifecycle process remains")
    return {"protocolAccepted": True, "attempt": attempt, "nativeAcceptanceRequiresRootProducerAndEvidenceReview": True}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)
    proposal = sub.add_parser("plan"); proposal.add_argument("--work-root", type=Path, required=True); proposal.add_argument("--attempt", required=True)
    check = sub.add_parser("validate"); check.add_argument("prepare", type=Path); check.add_argument("resume", type=Path)
    args = parser.parse_args()
    result = plan(args.work_root, args.attempt) if args.command == "plan" else validate(json.loads(args.prepare.read_text()), json.loads(args.resume.read_text()))
    print(json.dumps(result, indent=2, sort_keys=True))


if __name__ == "__main__":
    main()
