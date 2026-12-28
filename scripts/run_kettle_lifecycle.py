#!/usr/bin/env python3
"""Execute the opt-in v2 bottle-kettle receipt in two real disposable server JVMs.

Never operates an existing attempt, deletes a world, stages a jar, or accepts a
synthetic positive. Every error preserves both JVM logs and the owned world.
"""
from __future__ import annotations
import argparse
from datetime import datetime
import hashlib
import json
import os
from pathlib import Path
import signal
import subprocess
import time

import kettle_lifecycle as protocol

ROOT=Path(__file__).resolve().parents[1]
KC_PIN_FILE=ROOT/'docs/kaleidoscope-cookery-1.7.0.sha256'
PINNED_KC=Path('/home/dev/mod_source/better-cooking/.gradle/pinned-inputs/'
              '18748b04e951ba42b6850716c16e315d4cc8b33a6f7b76e3d9f1c27b74fdd8c9/'
              'kaleidoscope-18748b04e951ba42b6850716c16e315d4cc8b33a6f7b76e3d9f1c27b74fdd8c9.jar')


def digest(path:Path)->str:
    value=hashlib.sha256()
    with path.open('rb') as stream:
        for buffer in iter(lambda:stream.read(1024*1024),b''): value.update(buffer)
    return value.hexdigest()


def inputs(kc: Path):
    paths=[ROOT/'build.gradle',ROOT/'docs/physiology-source-api-manifest.sha256',KC_PIN_FILE,kc]
    paths+=list((ROOT/'src/main').rglob('*.java'))
    paths+=list((ROOT/'src/main').rglob('*.json'))
    paths+=list((ROOT/'src/nativeFixture').rglob('*.java'))
    return {str(path.relative_to(ROOT)) if path.is_relative_to(ROOT) else str(path):digest(path)
            for path in sorted(paths) if path.is_file()}


def preflight(work_root: Path, attempt: str, kc: Path) -> Path:
    proposal=protocol.plan(work_root,attempt)
    path=work_root/attempt
    protocol.require(Path(proposal['world'])==path/'world' and Path(proposal['receipts'])==path/'receipts',
                     'planned attempt paths do not match the exclusive work root')
    protocol.require(not path.is_symlink(), 'attempt path already occupied')
    protocol.require(kc.is_file() and kc.resolve(strict=True)==kc, 'pinned Cooking dependency absent or redirected')
    return path


def verify_inputs(frozen: dict, kc: Path) -> None:
    expected=KC_PIN_FILE.read_text(encoding='utf-8').strip()
    key=str(kc.relative_to(ROOT)) if kc.is_relative_to(ROOT) else str(kc)
    protocol.require(frozen.get(key)==expected and len(expected)==64,
                     'selected Cooking dependency is not the approved KC 1.7.0 artifact')


PROPERTY_PREFIX = b'-Dspices_and_seasoning.kettle.lifecycle.'


def read_stat(path: Path) -> tuple[str, int, int]:
    fields = path.read_bytes().rsplit(b')', 1)[1].split()
    return fields[0].decode('ascii'), int(fields[2]), int(fields[19])  # state, process group, start ticks


def group_members(proc_root: Path, group: int) -> dict:
    members = {}
    for pid in proc_root.iterdir():
        if not pid.name.isdecimal():
            continue
        try:
            stat = read_stat(pid/'stat')
            if stat[1] == group and stat[0] not in ('Z', 'X'):
                members[int(pid.name)] = stat[2]
        except (FileNotFoundError, ProcessLookupError, PermissionError):
            continue
    return members


def observe_servers(proc_root: Path, group: int, attempt: str, phase: str, observed: dict) -> dict:
    active = group_members(proc_root, group)
    expected = {PROPERTY_PREFIX+b'attempt='+attempt.encode(), PROPERTY_PREFIX+b'phase='+phase.encode()}
    for pid, ticks in active.items():
        path = proc_root/str(pid)
        try:
            args = (path/'cmdline').read_bytes().split(b'\0')
            if args and Path(os.fsdecode(args[0])).name == 'java' and expected.issubset(args):
                # Check identity again after reading args, in case the PID was reused.
                _, current_group, current_ticks = read_stat(path/'stat')
                if (current_group, current_ticks) == (group, ticks):
                    observed[(pid, ticks)] = True
        except (FileNotFoundError, ProcessLookupError, PermissionError):
            continue
    return active


def verify_exit_identity(receipt: dict, observed: dict, active: dict, boot: int, hz: int) -> tuple[int, int]:
    protocol.require(not active and len(observed)==1, 'expected one observed server and no remaining owned processes')
    pid, ticks = next(iter(observed))
    protocol.require(type(receipt.get('pid')) is int and receipt['pid']==pid, 'reported server PID was not observed')
    try:
        reported = datetime.fromisoformat(receipt['processStart'])
        protocol.require(reported.tzinfo is not None, 'server start identity lacks a time zone')
        protocol.require(abs(reported.timestamp()-(boot+ticks/hz)) <= 1/hz, 'reported server start time was not observed')
    except (KeyError, TypeError, ValueError, OverflowError) as exc:
        raise protocol.ProtocolError('invalid or mismatched process start identity') from exc
    return pid, ticks


def run_owned_phase(command: list[str], log: Path, attempt: str, phase: str, proc_root=Path('/proc')):
    boot = next((int(row.split()[1]) for row in (proc_root/'stat').read_text().splitlines() if row.startswith('btime ')), None)
    protocol.require(boot is not None, 'cannot independently observe Linux process starts')
    hz = os.sysconf('SC_CLK_TCK')
    observed = {}
    with log.open('x') as stream:
        # With a private session, an independently observed server must belong to this
        # invocation, not a reused PID or unrelated daemon from a previous attempt.
        with subprocess.Popen(command, cwd=ROOT, stdout=stream, stderr=subprocess.STDOUT, start_new_session=True) as process:
            try:
                deadline = time.monotonic()+300
                while process.poll() is None:
                    observe_servers(proc_root, process.pid, attempt, phase, observed)
                    protocol.require(time.monotonic()<deadline, f'{phase} process timed out; log={log}')
                    time.sleep(.1)
                protocol.require(process.returncode==0, f'{phase} process failed ({process.returncode}); log={log}')
                active = observe_servers(proc_root, process.pid, attempt, phase, observed)
                protocol.require(not active, 'owned process group did not exit with Gradle')
            except BaseException:
                # Do not let a detached Gradle client leave members of this private group
                # running against the retained attempt on a timeout or error.
                try:
                    os.killpg(process.pid, signal.SIGKILL)
                except ProcessLookupError:
                    pass
                raise
    return observed, active, boot, hz


def run(attempt:str, kc:Path=PINNED_KC)->dict:
    attempt=protocol.canonical_uuid(attempt)
    path=preflight(ROOT/'build/native-lifecycle',attempt,kc)
    frozen=inputs(kc)
    verify_inputs(frozen,kc)
    path.parent.mkdir(parents=True,exist_ok=True)
    for phase in ('prepare','resume'):
        command=['./gradlew','runServer',f'-PnativeAttemptId={attempt}',
                 f'-PlifecyclePhase={phase}','-PacceptFixtureEula=true',
                 f'-PkaleidoscopeJar={kc}','--offline','--no-daemon','--console=plain']
        log=path/f'{phase}.gradle.log'
        if phase=='prepare':
            # Gradle prep creates path; avoid pre-creating it with a log file.
            log=ROOT/'build/native-lifecycle'/f'{attempt}.prepare.gradle.log'
        if phase=='resume':
            protocol.check_resume(path.parent,attempt)
        process_evidence=run_owned_phase(command,log,attempt,phase)
        receipt_path=path/'receipts'/f'{phase}.raw.json'
        if not receipt_path.is_file(): raise protocol.ProtocolError(f'{phase} raw receipt missing; log={log}')
        receipt=json.loads(receipt_path.read_text())
        if receipt.get('attempt')!=attempt or receipt.get('phase')!=phase or receipt.get('rootMustVerifyProcessExit') is not True:
            raise protocol.ProtocolError('producer identity/root attestation mismatch')
        identity=verify_exit_identity(receipt,*process_evidence)
        if phase=='prepare':
            prepare_identity=identity
        else:
            protocol.require(identity!=prepare_identity, 'resume reused the prepare process identity')
        region=path/'world/region/r.16.16.mca'
        if not region.is_file() or digest(region)!=receipt.get('closedRegionSha256'):
            raise protocol.ProtocolError('closed region hash mismatch')
        stable=inputs(kc)==frozen
        if not stable: raise protocol.ProtocolError('source/dependency bytes changed during native JVM')
        receipt['sourceInputsStable']=True
        receipt['rootSourceManifestSha256']=hashlib.sha256(json.dumps(frozen,sort_keys=True).encode()).hexdigest()
        if phase=='prepare': first=receipt
        else:
            receipt['remainingOwnedProcesses']=list(process_evidence[1])
            second=receipt
        with (path/'receipts'/f'{phase}.attested.json').open('x',encoding='utf-8') as attested:
            attested.write(json.dumps(receipt,indent=2,sort_keys=True)+'\n')
    result=protocol.validate(first,second)
    result['rootVerifiedDistinctJvmExits']=True
    result['sourceManifestSha256']=second['rootSourceManifestSha256']
    return result


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--attempt',required=True,help='fresh canonical UUID, never reuse')
    parser.add_argument('--kaleidoscope-jar',type=Path,default=PINNED_KC,help='absolute path to the exact pinned KC 1.7.0 bytes')
    parser.add_argument('--accept-disposable-eula',action='store_true',required=True)
    args=parser.parse_args()
    if not args.accept_disposable_eula:parser.error('Explicit scoped EULA acceptance required')
    print(json.dumps(run(args.attempt,args.kaleidoscope_jar),indent=2,sort_keys=True))


if __name__=='__main__':main()
