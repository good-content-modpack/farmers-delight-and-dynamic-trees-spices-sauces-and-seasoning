import copy
import hashlib
import importlib.util
import json
from pathlib import Path
import tempfile
import unittest
from uuid import uuid4

spec=importlib.util.spec_from_file_location("kettle_lifecycle",Path(__file__).with_name("kettle_lifecycle.py"))
module=importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)


def checkpoint(progress=600):
    return {"batch":"{Escrow:{Roots:[{id:\"minecraft:potato\",Count:4b}]}}",
            "progress":progress,"waterMb":0,"reservedRoots":4,"reservedBottles":4,
            "reservedWaterMb":1000,"inputBottles":0,"outputCount":0,"outputDoses":0,"output":""}


def fixtures():
    attempt=str(uuid4()); world=str(uuid4()); path=f"/home/dev/.tmp/sauce-lifecycle/{attempt}/world"
    first={"schema":"native_bottle_kettle_lifecycle_v2","attempt":attempt,"worldUuid":world,
           "worldPath":path,"phase":"prepare","pid":18301,"directTickCalls":0,"directLoadCalls":0,
           "nativeSaveCompleted":True,"serverStoppedEventObserved":True,"sourceInputsStable":True,
           "closedRegionSha256":"a"*64,"actualUnloadEvents":1,"getChunkNowNull":True,
           "newBlockEntityIdentity":True,"unloadSnapshot":checkpoint(550),
           "reloadBeforeTick":checkpoint(550),"shutdownCheckpoint":checkpoint(650)}
    second={"schema":first["schema"],"attempt":attempt,"worldUuid":world,"worldPath":path,
            "phase":"resume","pid":18302,"directTickCalls":0,"directLoadCalls":0,
            "nativeSaveCompleted":True,"serverStoppedEventObserved":True,"sourceInputsStable":True,
            "closedRegionSha256":"b"*64,"beforeFirstProcessingTick":True,
            "before":checkpoint(650),"final":{"batch":"none","progress":1200,"waterMb":0,
            "reservedRoots":0,"reservedBottles":0,"reservedWaterMb":0,"inputBottles":0,
            "outputCount":4,"outputDoses":5},"remainingHeatedTicks":550,
            "commits":1,"stableTicks":45,"remainingOwnedProcesses":[]}
    return first,second


class LifecycleProtocolTests(unittest.TestCase):
    def test_plan_does_not_authorize_launch_and_only_proposes_unique_disposable_world(self):
        with tempfile.TemporaryDirectory(dir="/home/dev/.tmp") as directory:
            root=Path(directory)
            result=module.plan(root,str(uuid4()))
            self.assertFalse(result["canLaunch"])
            self.assertTrue(result["proposalOnly"])
            self.assertFalse(Path(result["world"]).exists())
            with self.assertRaises(module.ProtocolError):
                module.plan(Path("/srv/shared-world"),str(uuid4()))

    def test_prelaunch_resume_rejects_redirected_world_mismatched_proof_and_changed_region(self):
        with tempfile.TemporaryDirectory(dir='/home/dev/.tmp') as directory:
            root = Path(directory)
            first, _ = fixtures()
            attempt = first['attempt']
            world = root / attempt / 'world'
            receipts = root / attempt / 'receipts'
            (world / 'region').mkdir(parents=True)
            receipts.mkdir()
            (world / 'level.dat').write_bytes(b'prepared fixture')
            region = world / 'region/r.16.16.mca'
            region.write_bytes(b'closed region')
            first.update(worldPath=str(world), rootMustVerifyProcessExit=True,
                         closedRegionSha256=hashlib.sha256(region.read_bytes()).hexdigest())
            marker = world / 'bottle-kettle-fixture-owner.json'
            proof = receipts / 'prepare.raw.json'
            owner = {key: first[key] for key in ('attempt', 'worldUuid', 'worldPath')}
            marker.write_text(json.dumps(owner)); proof.write_text(json.dumps(first))
            module.check_resume(root, attempt)
            elsewhere = world.with_name('other-save')
            world.rename(elsewhere); world.symlink_to(elsewhere, target_is_directory=True)
            with self.assertRaisesRegex(module.ProtocolError, 'redirected or missing'):
                module.check_resume(root, attempt)
            world.unlink(); elsewhere.rename(world)
            proof.write_text(json.dumps(dict(first, worldUuid=str(uuid4()))))
            with self.assertRaisesRegex(module.ProtocolError, 'world identity mismatch'):
                module.check_resume(root, attempt)
            proof.write_text(json.dumps(first)); region.write_bytes(b'changed region')
            with self.assertRaisesRegex(module.ProtocolError, 'region changed'):
                module.check_resume(root, attempt)
            self.assertEqual(region.read_bytes(), b'changed region')
            self.assertEqual(json.loads(marker.read_text()), owner)

    def test_valid_synthetic_pair_is_protocol_only_not_native_acceptance(self):
        first,second=fixtures()
        result=module.validate(first,second)
        self.assertTrue(result["protocolAccepted"])
        self.assertTrue(result["nativeAcceptanceRequiresRootProducerAndEvidenceReview"])

    def test_null_and_array_receipts_fail_as_protocol_errors(self):
        first, second = fixtures()
        for value in (None, [], 1, ''):
            with self.assertRaisesRegex(module.ProtocolError, 'receipts must be JSON objects'):
                module.validate(value, second)
            with self.assertRaisesRegex(module.ProtocolError, 'receipts must be JSON objects'):
                module.validate(first, value)
            with self.assertRaisesRegex(module.ProtocolError, 'final checkpoint must be a JSON object'):
                module.validate(first, dict(second, final=value))

    def test_noncanonical_uuid_spellings_are_rejected(self):
        value = '143fc92d-c507-4a6c-9aff-33a6f9072aba'
        self.assertEqual(module.canonical_uuid(value), value)
        for spelling in (value.upper(), value.replace('-', ''), '{' + value + '}', 'urn:uuid:' + value, 'broken'):
            with self.assertRaisesRegex(module.ProtocolError, 'noncanonical UUID'):
                module.canonical_uuid(spelling)

    def test_mismatched_attempt_world_or_process_is_rejected(self):
        for key,value in (("attempt",str(uuid4())),("worldUuid",str(uuid4())),("worldPath","other"),("pid",18301)):
            with self.subTest(key=key):
                first,second=fixtures();second[key]=value
                with self.assertRaises(module.ProtocolError): module.validate(first,second)

    def test_mismatched_physical_escrow_or_paid_snapshot_is_rejected(self):
        for key,value in (("reservedBottles",3),("reservedRoots",3),("reservedWaterMb",999),
                          ("waterMb",1000),("outputCount",1),("batch","none")):
            with self.subTest(key=key):
                first,second=fixtures();first["unloadSnapshot"][key]=value
                first["reloadBeforeTick"][key]=value
                with self.assertRaises(module.ProtocolError):module.validate(first,second)
        first,second=fixtures();second["before"]["batch"]="other"
        with self.assertRaises(module.ProtocolError):module.validate(first,second)

    def test_direct_injections_or_claimed_save_without_hash_are_rejected(self):
        for key,value in (("directTickCalls",1),("directLoadCalls",1),("nativeSaveCompleted",False),
                          ("sourceInputsStable",False),("closedRegionSha256", ""),
                          ("serverStoppedEventObserved",False)):
            with self.subTest(key=key):
                first,second=fixtures();second[key]=value
                with self.assertRaises(module.ProtocolError):module.validate(first,second)

    def test_extra_output_missing_doses_or_timing_mismatch_rejected(self):
        for key,value in (("outputCount",5),("outputDoses",4),("reservedBottles",1),
                          ("waterMb",50),("batch","still reserved")):
            with self.subTest(key=key):
                first,second=fixtures();second["final"][key]=value
                with self.assertRaises(module.ProtocolError):module.validate(first,second)
        for key,value in (("remainingHeatedTicks",549),("commits",2),("stableTicks",39),
                          ("remainingOwnedProcesses",["server"]), ("beforeFirstProcessingTick",False)):
            with self.subTest(key=key):
                first,second=fixtures();second[key]=value
                with self.assertRaises(module.ProtocolError):module.validate(first,second)


if __name__=="__main__":unittest.main()
