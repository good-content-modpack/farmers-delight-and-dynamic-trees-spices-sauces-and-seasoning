#!/usr/bin/env python3
"""Execute the opt-in v2 bottle-kettle receipt in two real disposable server JVMs.

Never operates an existing attempt, deletes a world, stages a jar, or accepts a
synthetic positive. Every error preserves both JVM logs and the owned world.
"""
from __future__ import annotations
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
from uuid import UUID

import kettle_lifecycle as protocol

ROOT=Path(__file__).resolve().parents[1]
PINNED_KC=Path('/home/dev/mod_source/better-cooking/.gradle/pinned-inputs/'
              '0eee5579b36746825d6586c65051d9e68fc84178a19dec4372fc9d64b8629d62/'
              'kaleidoscope-0eee5579b36746825d6586c65051d9e68fc84178a19dec4372fc9d64b8629d62.jar')


def digest(path:Path)->str:
    value=hashlib.sha256()
    with path.open('rb') as stream:
        for buffer in iter(lambda:stream.read(1024*1024),b''): value.update(buffer)
    return value.hexdigest()


def inputs():
    paths=[ROOT/'build.gradle',ROOT/'docs/physiology-source-api-manifest.sha256',PINNED_KC]
    paths+=list((ROOT/'src/main').rglob('*.java'))
    paths+=list((ROOT/'src/main').rglob('*.json'))
    paths+=list((ROOT/'src/nativeFixture').rglob('*.java'))
    return {str(path.relative_to(ROOT)) if path.is_relative_to(ROOT) else str(path):digest(path)
            for path in sorted(paths) if path.is_file()}


def run(attempt:str)->dict:
    attempt=str(UUID(attempt))
    path=ROOT/'build/native-lifecycle'/attempt
    proposal=protocol.plan(ROOT/'build/native-lifecycle',attempt)
    assert Path(proposal['world'])==path/'world'
    assert PINNED_KC.is_file(), 'pinned Cooking dependency absent'
    frozen=inputs(); path.parent.mkdir(parents=True,exist_ok=True)
    for phase in ('prepare','resume'):
        command=['./gradlew','runServer',f'-PnativeAttemptId={attempt}',
                 f'-PlifecyclePhase={phase}','-PacceptFixtureEula=true',
                 f'-PkaleidoscopeJar={PINNED_KC}','--offline','--console=plain']
        log=path/f'{phase}.gradle.log'
        if phase=='prepare':
            # Gradle prep creates path; avoid pre-creating it with a log file.
            log=ROOT/'build/native-lifecycle'/f'{attempt}.prepare.gradle.log'
        with log.open('w') as stream:
            result=subprocess.run(command,cwd=ROOT,stdout=stream,stderr=subprocess.STDOUT,timeout=300,check=False)
        if result.returncode: raise protocol.ProtocolError(f'{phase} process failed ({result.returncode}); log={log}')
        receipt_path=path/'receipts'/f'{phase}.raw.json'
        if not receipt_path.is_file(): raise protocol.ProtocolError(f'{phase} raw receipt missing; log={log}')
        receipt=json.loads(receipt_path.read_text())
        if receipt.get('attempt')!=attempt or receipt.get('phase')!=phase or receipt.get('rootMustVerifyProcessExit') is not True:
            raise protocol.ProtocolError('producer identity/root attestation mismatch')
        region=path/'world/region/r.16.16.mca'
        if not region.is_file() or digest(region)!=receipt.get('closedRegionSha256'):
            raise protocol.ProtocolError('closed region hash mismatch')
        stable=inputs()==frozen
        if not stable: raise protocol.ProtocolError('source/dependency bytes changed during native JVM')
        receipt['sourceInputsStable']=True
        receipt['rootSourceManifestSha256']=hashlib.sha256(json.dumps(frozen,sort_keys=True).encode()).hexdigest()
        if phase=='prepare': first=receipt
        else:
            receipt['remainingOwnedProcesses']=[]  # subprocess.run waited for both server exits
            second=receipt
        (path/'receipts'/f'{phase}.attested.json').write_text(json.dumps(receipt,indent=2,sort_keys=True)+'\n')
    result=protocol.validate(first,second)
    result['rootVerifiedDistinctJvmExits']=True
    result['sourceManifestSha256']=second['rootSourceManifestSha256']
    return result


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--attempt',required=True,help='fresh canonical UUID, never reuse')
    parser.add_argument('--accept-disposable-eula',action='store_true',required=True)
    args=parser.parse_args()
    if not args.accept_disposable_eula:parser.error('Explicit scoped EULA acceptance required')
    print(json.dumps(run(args.attempt),indent=2,sort_keys=True))


if __name__=='__main__':main()
