"""Synthetic protocol tests ONLY; no native evidence, server, or runner execution."""
import copy
from pathlib import Path
import tempfile
import unittest
from uuid import uuid4
from kettle_lifecycle import ProtocolError, plan, validate


def receipts():
    attempt, world = str(uuid4()), str(uuid4())
    snapshot = {"progress": 650, "active": "chilli_sauce", "ingredients": [{"item": "better_spicy_farmers:chilli", "count": 4, "nbt": '{Witness:117}'}], "input": {"fluid": "minecraft:water", "mb": 1000}, "output": {"fluid": "minecraft:empty", "mb": 0}}
    common = {"schema": "native_kettle_lifecycle_v1", "attempt": attempt, "worldUuid": world, "directTickCalls": 0, "directLoadCalls": 0, "progressWrites": 0, "sourceInputsStable": True}
    prepare = dict(common, phase="prepare", pid=101, ownedTicketReleased=True, targetChunkUnloadEvents=1, getChunkNowNull=True, oldCapabilitiesInvalid=True, newBlockEntityIdentity=True, unloadSnapshot=copy.deepcopy(snapshot), reloadBeforeTick=copy.deepcopy(snapshot), shutdownCheckpoint=copy.deepcopy(snapshot), nativeSaveCompleted=True, closedRegionSha256="a"*64)
    resume = dict(common, phase="resume", pid=102, beforeFirstProcessingTick=True, before=copy.deepcopy(snapshot), heatTicksUntilCommit=550, earlyResourceMutation=False, commits=1, stableTicks=40, final={"ingredients": [], "input": {"fluid": "minecraft:empty", "mb": 0}, "output": {"fluid": "better_spicy_farmers:chilli_sauce", "mb": 1000}}, remainingOwnedProcesses=[])
    return prepare, resume


class LifecycleProtocolTests(unittest.TestCase):
    def test_valid_synthetic_protocol_is_not_native_acceptance(self):
        result = validate(*receipts())
        self.assertTrue(result["protocolAccepted"])
        self.assertTrue(result["nativeAcceptanceRequiresRootProducerAndEvidenceReview"])

    def test_nonlaunching_plan_does_not_create_directories(self):
        with tempfile.TemporaryDirectory(dir="/home/dev/.tmp") as root:
            attempt = str(uuid4()); result = plan(Path(root), attempt)
            self.assertFalse(result["canLaunch"])
            self.assertTrue(result["proposalOnly"])
            self.assertFalse((Path(root)/attempt).exists())

    def test_existing_attempt_refused(self):
        with tempfile.TemporaryDirectory(dir="/home/dev/.tmp") as root:
            attempt = str(uuid4()); (Path(root)/attempt).mkdir()
            with self.assertRaises(ProtocolError): plan(Path(root), attempt)

    def test_wrong_root_refused(self):
        with self.assertRaises(ProtocolError): plan(Path("/usr"), str(uuid4()))

    def test_mutation_guards(self):
        mutations = [
            ("prepare", "ownedTicketReleased", False),
            ("prepare", "targetChunkUnloadEvents", 0),
            ("prepare", "targetChunkUnloadEvents", True),
            ("prepare", "getChunkNowNull", False),
            ("prepare", "oldCapabilitiesInvalid", False),
            ("prepare", "newBlockEntityIdentity", False),
            ("prepare", "directLoadCalls", 1),
            ("prepare", "directTickCalls", False),
            ("prepare", "progressWrites", 1),
            ("prepare", "nativeSaveCompleted", False),
            ("prepare", "closedRegionSha256", "not-a-real-file-hash"),
            ("resume", "beforeFirstProcessingTick", False),
            ("resume", "sourceInputsStable", False),
            ("resume", "heatTicksUntilCommit", 549),
            ("resume", "earlyResourceMutation", True),
            ("resume", "commits", 2),
            ("resume", "stableTicks", 39),
            ("resume", "remainingOwnedProcesses", [102]),
        ]
        for phase, key, value in mutations:
            with self.subTest(phase=phase, key=key):
                a, b = receipts(); target = a if phase=="prepare" else b; target[key]=value
                with self.assertRaises(ProtocolError): validate(a, b)

    def test_same_process_not_restart(self):
        a, b = receipts(); b["pid"] = a["pid"]
        with self.assertRaises(ProtocolError): validate(a, b)

    def test_wrong_world_not_restart(self):
        a, b = receipts(); b["worldUuid"] = str(uuid4())
        with self.assertRaises(ProtocolError): validate(a, b)

    def test_unload_snapshot_change_rejected(self):
        a, b = receipts(); a["reloadBeforeTick"]["progress"] += 1
        with self.assertRaises(ProtocolError): validate(a, b)

    def test_restart_inventory_nbt_must_match(self):
        a, b = receipts(); b["before"]["ingredients"][0]["nbt"] = "{}"
        with self.assertRaises(ProtocolError): validate(a, b)

    def test_raw_producer_cannot_attest_to_own_process_exit(self):
        a, b = receipts()
        del a["sourceInputsStable"]; del b["sourceInputsStable"]; del b["remainingOwnedProcesses"]
        with self.assertRaises(ProtocolError): validate(a, b)
        a["sourceInputsStable"] = b["sourceInputsStable"] = True
        with self.assertRaises(ProtocolError): validate(a, b)
        # This field must come from root's actual post-exit census, not the producer.
        b["remainingOwnedProcesses"] = []
        self.assertTrue(validate(a, b)["protocolAccepted"])

    def test_checkpoint_requires_incomplete_actual_progress(self):
        for invalid in (0, 1200, -1, True):
            a, b = receipts()
            for target in (a["unloadSnapshot"], a["reloadBeforeTick"], a["shutdownCheckpoint"], b["before"]):
                target["progress"] = invalid
            with self.assertRaises(ProtocolError): validate(a, b)

    def test_exact_intact_costs_required_before_both_lifetimes(self):
        for mutation in ("water", "ingredient"):
            a, b = receipts()
            for target in (a["unloadSnapshot"], a["reloadBeforeTick"], a["shutdownCheckpoint"], b["before"]):
                if mutation == "water": target["input"]["mb"] = 999
                else: target["ingredients"][0]["count"] = 3
            with self.assertRaises(ProtocolError): validate(a, b)

    def test_named_output_and_volume_strict(self):
        for change in ({"fluid": "better_spicy_farmers:garlic_sauce", "mb": 1000}, {"fluid": "better_spicy_farmers:chilli_sauce", "mb": 999}):
            a, b = receipts(); b["final"]["output"] = change
            with self.assertRaises(ProtocolError): validate(a, b)


if __name__ == "__main__":
    unittest.main()
