#!/usr/bin/env python3
"""Synthetic protocol tests ONLY. No MC classes, game process, or generated native world."""
import copy
from contextlib import redirect_stdout
import gzip
import io
import hashlib
import json
import os
from pathlib import Path
import struct
import sys
import tempfile
import unittest
from unittest.mock import patch
from urllib.parse import quote
import uuid
import zlib
import check_natural_wild_receipt as c
import check_natural_wild_selectors as selectors

ROOT = Path(__file__).resolve().parents[1]
# Require the pinned reobfuscated runtime JAR from source verification. Optional
# paths let CI supply immutable copies; both checkers still enforce exact hashes.
JAR = Path(os.environ.get('BSF_NATURAL_SHIPPING_JAR',
                          str(ROOT / 'build/libs/farmers-delight-and-dynamic-trees-spices-sauces-and-seasoning-0.1.0.jar'))).resolve()
SRG = Path(os.environ.get('BSF_NATURAL_SRG_JAR',
                          str(Path.home() / '.gradle/caches/forge_gradle/minecraft_user_repo/net/minecraftforge/forge/1.20.1-47.4.22/forge-1.20.1-47.4.22-srg.jar'))).resolve()

def named(tag, name, payload):
    b = name.encode(); return bytes([tag]) + struct.pack('>H',len(b)) + b + payload

def nbt(value):
    def payload(v):
        if isinstance(v, dict): return 10, b''.join(named(*payload_named(k,x)) for k,x in v.items()) + b'\0'
        if isinstance(v, str):
            b=v.encode(); return 8,struct.pack('>H',len(b))+b
        if type(v) is int: return 3,struct.pack('>i',v)
        if isinstance(v,list):
            if not v:return 9,b'\0'+struct.pack('>i',0)
            ts=[payload(x) for x in v]; assert len({t for t,_ in ts}) == 1
            return 9,bytes([ts[0][0]])+struct.pack('>i',len(v))+b''.join(x for _,x in ts)
        if isinstance(v,tuple): return v
        raise TypeError(v)
    def payload_named(k,v):
        t,b=payload(v);return t,k,b
    t,b=payload(value);return named(t,'',b)

class Fixture:
    def __init__(self, base, jar=JAR):
        self.jar = jar
        self.receipt = base/'receipt';self.receipt.mkdir()
        self.world = base/'synthetic-not-a-game-world';self.world.mkdir()
        (self.world/'region').mkdir()
        self.attempt = str(uuid.uuid4())
        for d in (self.receipt,self.world):(d/'.natural-owner').write_text(self.attempt+'\n')
        self.manifest = dict(c.FIXED,attempt=self.attempt,world=str(self.world),shipping_jar=str(jar))
        (self.receipt/'manifest.json').write_text(json.dumps(self.manifest))
        self.mh=c.sha(self.receipt/'manifest.json');self.events=[]
        self.p=(2048,64,2048)
        self.soil={'name':'minecraft:grass_block','properties':{'snowy':'false'}}
        self.add('arm',shipping_sha256=c.SHIPPING,code_source=jar.as_uri())
        self.add('status',cx=0,cz=0,dimension='minecraft:overworld',status='minecraft:empty',path='schedule')
        self.add('status',cx=0,cz=0,dimension='minecraft:overworld',status='minecraft:features',path='generate')
        self.add('measurement_begin',cx=0,cz=0,startup_full=0,startup_status=1)
        self.add('request',cx=128,cz=128,pending=1,held=1)
        self.add('status',cx=128,cz=128,dimension='minecraft:overworld',status='minecraft:features',path='generate')
        self.add('wild_head',cx=128,cz=128,call=1,configured=c.MUSTARD,qualifying=True,origin=dict(x=2048,y=64,z=2048),identity_matches=1)
        self.add('physical_return',x=2048,y=64,z=2048,call=1,plant='mustard',result=True)
        write=self.add('write_return',x=2048,y=64,z=2048,call=1,state=c.CROP,flags=2,depth=512,result=True,post_matches=True)
        after=self.add('wild_after',x=2048,y=64,z=2048,call=1,attempt_index=0,write_seq=write,state=c.CROP,committed=True)
        self.add('wild_return',call=1,result=True)
        full=self.add('full',cx=128,cz=128,dimension='minecraft:overworld',new=True,status='minecraft:full',game_time=12,phase='remote')
        self.add('full_crop',x=2048,y=64,z=2048,full_seq=full,state=c.CROP,soil=self.soil,call=1,after_seq=after,paired=True)
        self.add('release',cx=128,cz=128,held=0)
        self.write_serialized_artifacts()
    def add(self,kind,**kwargs):
        e=dict(seq=len(self.events)+1,kind=kind,attempt=self.attempt,manifest_sha256=self.mh,**kwargs)
        self.events.append(e);return e['seq']
    def event(self,kind):return next(e for e in self.events if e['kind']==kind)
    def write_serialized_artifacts(self, second_crop=False):
        # Native-shaped bytes built independently of the reader, not produced by MC.
        air={'Name':'minecraft:air'}; crop={'Name':c.CROP['name'],'Properties':c.CROP['properties']}
        words=[0]*256;words[0]=17 if second_crop else 1 # 4-bit indexes at x0 and optionally x1.
        palette=[air,crop]
        body={'xPos':128,'zPos':128,'Status':'minecraft:full','sections':[
            {'Y':(1,struct.pack('>b',3)),'block_states':{'palette':[{'Name':self.soil['name'],'Properties':self.soil['properties']}] }},
            {'Y':(1,struct.pack('>b',4)),'block_states':{'palette':palette,'data':(12,struct.pack('>i',len(words))+b''.join(struct.pack('>q',x) for x in words))}}]}
        encoded=zlib.compress(nbt(body));header=struct.pack('>I',len(encoded)+1)+b'\2'
        count=(len(header)+len(encoded)+4095)//4096
        out=bytearray(8192+count*4096);out[:4]=(2).to_bytes(3,'big')+bytes([count]);out[8192:8192+len(header)+len(encoded)]=header+encoded
        self.mca=self.world/'region/r.4.4.mca';self.mca.write_bytes(out)
        gen={'seed':(4,struct.pack('>q',20261027)),'generate_features':(1,b'\x01'),'bonus_chest':(1,b'\x00'),'dimensions':{'minecraft:overworld':{'generator':{'type':'minecraft:noise','settings':'minecraft:overworld','biome_source':{'type':'minecraft:multi_noise','preset':'minecraft:overworld'}}}}}
        (self.world/'level.dat').write_bytes(gzip.compress(nbt({'Data':{'WorldGenSettings':gen}})))
    def flush(self):
        lines=''.join(json.dumps(e,separators=(',',':'))+'\n' for e in self.events)
        (self.receipt/'events.jsonl').write_text(lines)
        raw=dict(events=len(self.events),bytes=len(lines.encode()),dropped=0,invalid='',queued=0,sealed=True,
                 qualification='RAW_OBSERVER_ONLY_NOT_NATIVE_ACCEPTANCE',attempt=self.attempt,manifest_sha256=self.mh,
                 status_positions=len({(e['cx'],e['cz']) for e in self.events if e['kind'] in ('status','full')}),
                 full_positions=sum(e['kind']=='full' for e in self.events),open_calls=0,pending=0,held=0,
                 paired_crops=sum(e['kind']=='full_crop' and e['paired'] for e in self.events),measurement_started=True)
        (self.receipt/'observer-raw.json').write_text(json.dumps(raw))
        inputs={str(self.jar):c.sha(self.jar)}
        root=dict(schema='bsf-natural-root-final-v1',attempt=self.attempt,manifest_sha256=self.mh,
                  source_inputs_stable=True,runtime_jar_verified=True,sidecar_only=True,no_gametest=True,no_players=True,
                  clean_shutdown=True,fixture_no_world_mutation=True,startup_trace_complete=True,no_late_events=True,
                  ap_selectors_verified=True,mixin_application_verified=True,
                  exit_code=0,remaining_owned_pids=[],timed_out=False,hard_cpu_limit=2,hard_memory_bytes=2147483648,
                  wall_seconds=60,native_ticks=100,input_pre=inputs,input_post=inputs,
                  event_sha256=c.sha(self.receipt/'events.jsonl'),level_dat_sha256=c.sha(self.world/'level.dat'),
                  mca_sha256={str(self.mca):c.sha(self.mca)})
        (self.receipt/'root-final.json').write_text(json.dumps(root))

class PureReceiptControls(unittest.TestCase):
    """Exercise protocol logic without substituting anything for the historical binary tests below."""
    def setUp(self):
        directory = Path(self.enterContext(tempfile.TemporaryDirectory(prefix='natural-receipt-control-')))
        jar = directory/'test provider+.jar'
        jar.write_bytes(b'inert synthetic unit input, no Java content')
        digest = c.sha(jar)
        self.enterContext(patch.object(c, 'SHIPPING', digest))
        self.enterContext(patch.object(c, 'FIXED', dict(c.FIXED, shipping_sha256=digest)))
        self.f = Fixture(directory, jar)
        self.f.flush()

    def insert(self, kind, **fields):
        return dict(kind=kind, seq=max(e['seq'] for e in self.f.events)+1, attempt=self.f.attempt,
                    manifest_sha256=self.f.mh, **fields)

    def reindex(self):
        indexes = {record['seq']: n for n, record in enumerate(self.f.events, 1)}
        for n, record in enumerate(self.f.events, 1):
            for key in ('full_seq', 'write_seq', 'after_seq'):
                if key in record and record[key]: record[key] = indexes[record[key]]
            record['seq'] = n
        self.f.flush()

    def check(self):
        return c.check(self.f.receipt, self.f.mh)

    def test_exact_encoded_file_and_forge_union_and_no_fragment_alias(self):
        arm = self.f.event('arm')
        for source in (self.f.jar.as_uri(), 'jar:' + self.f.jar.as_uri() + '!/',
                       'union:' + quote(str(self.f.jar), safe='/') + '%2312!/'):
            arm['code_source'] = source
            self.f.flush()
            self.assertEqual(len(self.check()['matched']), 1)
        arm['code_source'] = 'file:/wrong.jar#file:' + str(self.f.jar) + '!'
        self.f.flush()
        with self.assertRaises(c.Invalid): self.check()

    def test_stale_write_cannot_be_paired(self):
        write = self.f.event('write_return')
        newer = dict(write, seq=len(self.f.events)+1, result=False, post_matches=False)
        self.f.events.insert(self.f.events.index(write)+1, newer)
        self.reindex()
        with self.assertRaisesRegex(c.Invalid, 'current native pair'): self.check()

    def test_failed_attempt_still_consumes_its_physical_observation(self):
        write = self.f.event('write_return')
        after = self.f.event('wild_after')
        failed_write = dict(write, seq=len(self.f.events)+1, result=False, post_matches=False)
        failed_after = dict(after, seq=len(self.f.events)+2, write_seq=failed_write['seq'], committed=False)
        offset = self.f.events.index(write)
        self.f.events[offset:offset] = [failed_write, failed_after]
        self.reindex()
        with self.assertRaisesRegex(c.Invalid, 'current native pair'): self.check()

    def test_wrong_plant_and_false_pair_are_each_rejected(self):
        physical = self.f.event('physical_return')
        physical['plant'] = 'ginger'; self.f.flush()
        with self.assertRaisesRegex(c.Invalid, 'wrong physical plant'): self.check()
        physical['plant'] = 'mustard'
        self.f.event('full_crop')['paired'] = False; self.f.flush()
        with self.assertRaisesRegex(c.Invalid, 'pairing differs'): self.check()

    def test_unattributed_crop_cannot_hide_known_position(self):
        self.f.event('full_crop').update(call=0, after_seq=0, paired=False)
        self.f.flush()
        with self.assertRaisesRegex(c.Invalid, 'chronology/identity'): self.check()

    def test_crop_scan_cannot_observe_placement_after_full(self):
        full = self.f.event('full')
        self.f.events.remove(full)
        self.f.events.insert(self.f.events.index(self.f.event('wild_head')), full)
        self.reindex()
        with self.assertRaisesRegex(c.Invalid, 'contiguous'): self.check()

    def test_existing_load_is_only_valid_after_recorded_first_full(self):
        load = self.insert('load_existing', cx=128, cz=128, dimension='minecraft:overworld',
                           status='minecraft:full', new=False, game_time=13)
        full = self.f.event('full')
        self.f.events.insert(self.f.events.index(full), load)
        self.reindex()
        with self.assertRaisesRegex(c.Invalid, 'pending freshness'): self.check()
        self.f.events.remove(load)
        self.f.events.append(load)
        self.reindex()
        self.assertEqual(len(self.check()['matched']), 1)
        self.f.events.remove(load)
        self.f.events.insert(self.f.events.index(self.f.event('measurement_begin')), load)
        self.reindex()
        with self.assertRaisesRegex(c.Invalid, 'startup outside'): self.check()

    def test_one_region_digest_and_one_decode_for_two_matching_crops(self):
        self.f.write_serialized_artifacts(second_crop=True)
        first = self.f.event('full_crop')
        second = dict(first, x=first['x']+1)
        digest = c.sha(self.f.mca)
        with patch.object(c, 'sha', wraps=c.sha) as hash_calls, patch.object(c, 'anvil', wraps=c.anvil) as decodes:
            matches = c.saved_matches(self.f.world, [first, second], {str(self.f.mca):digest})
            self.assertEqual(len(matches), 2)
            hash_calls.assert_called_once_with(self.f.mca)
            decodes.assert_called_once()
        with self.assertRaisesRegex(c.Invalid, 'closed MCA hash'):
            c.saved_matches(self.f.world, [first, second], {str(self.f.mca):'0'*64})

    def test_cli_reports_invalid_for_bad_hash_mapping_gzip_and_deep_input(self):
        root = self.f.receipt/'root-final.json'
        baseline = root.read_text()
        cli = ['check_natural_wild_receipt.py', str(self.f.receipt), '--manifest-sha256', self.f.mh]
        wrong = json.loads(baseline)
        wrong.update(input_pre=['data'], input_post=['data'])
        root.write_text(json.dumps(wrong))
        records = [(root, json.dumps(wrong)), (root, '['*2500 + '1' + ']'*2500), (self.f.world/'level.dat', 'bad gzip')]
        for path, content in records:
            root.write_text(baseline)
            path.write_text(content)
            out = io.StringIO()
            with patch.object(sys, 'argv', cli), redirect_stdout(out):
                self.assertEqual(c.main(), 1)
            self.assertEqual(json.loads(out.getvalue())['outcome'], 'INVALID')


class ProtocolTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory(prefix='natural-synthetic-protocol-')
        self.f=Fixture(Path(self.temp.name));self.f.flush()
    def tearDown(self):self.temp.cleanup()
    def reject(self):
        with self.assertRaises((c.Invalid,ValueError,KeyError,OSError)):c.check(self.f.receipt,self.f.mh)
    def test_complete_synthetic_protocol_is_not_native_acceptance(self):
        result=c.check(self.f.receipt,self.f.mh)
        self.assertEqual(result['outcome'],'CHAIN_CONSISTENT_REQUIRES_ROOT_REVIEW')
        self.assertEqual(result['native_qualification'],'NOT_GRANTED_BY_THIS_CHECKER')
        self.assertEqual(len(result['matched']),1)
    def test_wrong_approved_manifest(self):
        with self.assertRaises(c.Invalid):c.check(self.f.receipt,'0'*64)
    def test_duplicate_json_key(self):
        with self.assertRaises(c.Invalid):c.strict_json('{"a":1,"a":2}')
    def test_nonfinite_json(self):
        with self.assertRaises(c.Invalid):c.strict_json('{"a":NaN}')
    def test_missing_native_write_pair(self):
        self.f.event('wild_after')['write_seq']=1;self.f.flush();self.reject()
    def test_false_write_cannot_be_committed(self):
        self.f.event('write_return')['result']=False;self.f.flush();self.reject()
    def test_failed_poststate_cannot_be_committed(self):
        self.f.event('write_return')['post_matches']=False;self.f.flush();self.reject()
    def test_false_physical_gate(self):
        self.f.event('physical_return')['result']=False;self.f.flush();self.reject()
    def test_wrong_configuration(self):
        self.f.event('wild_head')['configured']='spices_and_seasoning:wild_ginger';self.f.flush();self.reject()
    def test_ambiguous_identity(self):
        self.f.event('wild_head')['identity_matches']=2;self.f.flush();self.reject()
    def test_boolean_identity_count_rejected(self):
        self.f.event('wild_head')['identity_matches']=True;self.f.flush();self.reject()
    def test_wrong_attempt(self):
        self.f.event('wild_after')['attempt_index']=12;self.f.flush();self.reject()
    def test_wrong_crop_position(self):
        self.f.event('full_crop')['x']+=1;self.f.flush();self.reject()
    def test_wrong_full_freshness(self):
        self.f.event('full')['new']=False;self.f.flush();self.reject()
    def test_sequence_gap(self):
        self.f.event('wild_after')['seq']+=1;self.f.flush();self.reject()
    def test_outside_status_envelope(self):
        self.f.events[5]['cx']=500;self.f.flush();self.reject()
    def test_other_dimension(self):
        self.f.event('status')['dimension']='minecraft:the_nether';self.f.flush();self.reject()
    def test_unrequested_full(self):
        self.f.event('request')['cx']=129;self.f.flush();self.reject()
    def test_no_empty_coverage(self):
        self.f.event('status')['status']='minecraft:structure_starts';self.f.flush();self.reject()
    def test_queue_drop_rejected(self):
        p=self.f.receipt/'observer-raw.json';o=c.load(p);o['dropped']=1;p.write_text(json.dumps(o));self.reject()
    def test_root_cleanup_required(self):
        p=self.f.receipt/'root-final.json';o=c.load(p);o['remaining_owned_pids']=[123];p.write_text(json.dumps(o));self.reject()
    def test_hard_memory_not_heap_hint(self):
        p=self.f.receipt/'root-final.json';o=c.load(p);o['hard_memory_bytes']=2147483649;p.write_text(json.dumps(o));self.reject()
    def test_deadline_rejected(self):
        p=self.f.receipt/'root-final.json';o=c.load(p);o['wall_seconds']=600.01;p.write_text(json.dumps(o));self.reject()
    def test_open_call_rejected(self):
        p=self.f.receipt/'observer-raw.json';o=c.load(p);o['open_calls']=1;p.write_text(json.dumps(o));self.reject()
    def test_saved_crop_removed_is_inconclusive(self):
        data=self.f.mca.read_bytes();nb=c.NBT(c.inflate(zlib.compress(nbt({'x':1})),15)).root();self.assertEqual(nb,{'x':1})
        # Change only saved palette entry, retain event/native synthetic chain and rehash root disk witness.
        raw=bytearray(data);size=int.from_bytes(raw[8192:8196],'big');body=c.inflate(raw[8197:8197+size-1],15)
        body=body.replace(b'mustard_plant',b'mustard_gone!') # same byte length, different saved crop ID.
        enc=zlib.compress(body);raw[8192:8197]=struct.pack('>I',len(enc)+1)+b'\2';raw[8197:8197+len(enc)]=enc;self.f.mca.write_bytes(raw)
        self.f.flush();r=c.check(self.f.receipt,self.f.mh);self.assertEqual(r['outcome'],'INCONCLUSIVE')
    def test_truncated_mca_rejected(self):
        self.f.mca.write_bytes(b'bad');self.f.flush();self.reject()
    def test_no_call_no_crop_is_inconclusive(self):
        self.f.events=[e for e in self.f.events if e['kind'] not in ('wild_head','physical_return','write_return','wild_after','wild_return')]
        for i,e in enumerate(self.f.events,1):e['seq']=i
        crop=self.f.event('full_crop');crop.update(call=0,after_seq=0,paired=False,full_seq=self.f.event('full')['seq'])
        self.f.flush();self.assertEqual(c.check(self.f.receipt,self.f.mh)['outcome'],'INCONCLUSIVE')
    def test_mixin_application_gate_required(self):
        p=self.f.receipt/'root-final.json';o=c.load(p);o['mixin_application_verified']=False;p.write_text(json.dumps(o));self.reject()
    def test_ap_gate_required(self):
        p=self.f.receipt/'root-final.json';o=c.load(p);o['ap_selectors_verified']=False;p.write_text(json.dumps(o));self.reject()
    def test_wrong_runtime_code_source(self):
        self.f.event('arm')['code_source']='file:/different/mapped/classes';self.f.flush();self.reject()
    def test_wrong_shipping_bytes_rejected_with_consistent_receipt(self):
        wrong = Path(self.temp.name) / 'wrong-shipping.jar'
        wrong.write_bytes(JAR.read_bytes() + b'not the approved source binary')
        self.f.manifest['shipping_jar'] = str(wrong)
        manifest_path = self.f.receipt / 'manifest.json'
        manifest_path.write_text(json.dumps(self.f.manifest))
        self.f.mh = c.sha(manifest_path)
        for event in self.f.events: event['manifest_sha256'] = self.f.mh
        self.f.event('arm')['code_source'] = 'file:' + str(wrong)
        self.f.flush()
        with self.assertRaisesRegex(c.Invalid, 'shipping JAR drift'):
            c.check(self.f.receipt, self.f.mh)
    def test_five_pending_requests_rejected(self):
        at=5
        for i in range(1,5):
            self.f.events.insert(at,dict(self.f.event('request'),cx=128+i,pending=i+1,held=i+1));at+=1
        for i,e in enumerate(self.f.events,1):e['seq']=i
        self.f.flush();self.reject()
    def test_fixed_caps_cannot_expand_even_with_new_manifest_hash(self):
        self.f.manifest['max_status_positions']=16384
        p=self.f.receipt/'manifest.json';p.write_text(json.dumps(self.f.manifest));self.f.mh=c.sha(p)
        self.reject()
    def test_extra_event_fields_rejected(self):
        self.f.event('wild_after')['manual_place']=True;self.f.flush();self.reject()
    def test_physical_must_precede_native_write(self):
        p=self.f.event('physical_return');w=self.f.event('write_return')
        a=self.f.events.index(p);b=self.f.events.index(w);self.f.events[a],self.f.events[b]=w,p
        for i,e in enumerate(self.f.events,1):e['seq']=i
        self.f.event('wild_after')['write_seq']=w['seq'];self.f.flush();self.reject()
    def test_synthetic_nbt_decoder_budget(self):
        with self.assertRaises(c.Invalid):c.NBT(b'\x0a\0\0\x07\0\x01x'+struct.pack('>i',2000000)).root()

class SourceContractTests(unittest.TestCase):
    def test_exactly_nine_owned_java_files_no_auto_bootstrap(self):
        root=Path(__file__).resolve().parents[1]/'src/naturalFixture/java'
        files=list(root.rglob('*.java'));self.assertEqual(len(files),9)
        for f in files:
            text=f.read_text()
            self.assertNotIn('@Mod(',text);self.assertNotIn('@SubscribeEvent',text)
            self.assertNotIn('EVENT_BUS.register',text)
    def test_no_forcing_rng_or_manual_feature_calls(self):
        import re
        root=Path(__file__).resolve().parents[1]/'src/naturalFixture/java'
        for f in root.rglob('*.java'):
            text=f.read_text()
            # ChunkEvent.Load.getChunk is the required already-supplied event payload, NOT a world load API.
            if 'event.getChunk()' in text:
                self.assertEqual(f.name,'NaturalWildObserver.java')
                self.assertEqual(text.count('event.getChunk()'),1)
                self.assertIn('event.getChunk() instanceof LevelChunk chunk',text)
                text=text.replace('event.getChunk()','ACTUAL_EVENT_PAYLOAD')
            self.assertIsNone(re.search(r'\.(?:place|setBlock|getChunk|getChunkFuture|managedBlock|join|random|getState|setDayTime|setGameTime|setWeatherParameters)\s*\(',text),str(f))
    def test_default_off_and_strict_capture(self):
        root=Path(__file__).resolve().parents[1]/'src/naturalFixture/java/com/goodcontent/spicesandseasoning/natural'
        self.assertIn('private static volatile Session session;', (root/'NaturalWildObserver.java').read_text())
        text=(root/'mixin/WildFeatureObserverMixin.java').read_text()
        self.assertIn('LocalCapture.CAPTURE_FAILHARD',text)
        self.assertIn('shift = At.Shift.AFTER',text)
        self.assertNotIn('cancellable = true',text)
    def test_separate_required_mixin_config(self):
        path=Path(__file__).resolve().parents[1]/'src/naturalFixture/resources/spices_and_seasoning.natural_fixture.mixins.json'
        config=c.load(path)
        self.assertIs(config['required'],True);self.assertEqual(len(config['mixins']),5)
        self.assertEqual(config['refmap'],'spices_and_seasoning.natural_fixture.refmap.json')

class BinaryTests(unittest.TestCase):
    def test_actual_immutable_binary_selectors(self):
        result=selectors.check(JAR,SRG)
        self.assertEqual(result['wild_after_pc'],206)
        self.assertEqual(result['mixin_application'],'NOT_PROVEN')
    def test_wrong_jar_rejected(self):
        with self.assertRaises(selectors.Bad):selectors.check(SRG,SRG)
    def test_instruction_operands_are_not_return_opcodes(self):
        ins=list(selectors.instructions(bytes([0x10,0xac,0x57,0x03,0xac])))
        self.assertEqual(sum(op==0xac for _,op,_,_ in ins),1)

if __name__=='__main__': unittest.main(verbosity=2)
