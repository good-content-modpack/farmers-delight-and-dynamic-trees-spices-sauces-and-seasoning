#!/usr/bin/env python3
"""Assemble only root-owned common tags. Never authors texture pixels or pack overrides."""
from pathlib import Path
import json

ROOT = Path(__file__).resolve().parents[1] / 'src/main/resources/data'
MOD = 'spices_and_seasoning'


def documents():
    result = {}
    def tag(namespace, kind, name, values):
        result[f'{namespace}/tags/{kind}/{name}.json'] = {'replace': False, 'values': values}
    for name in ['logs', 'logs_that_burn', 'mineable/axe']:
        tag('minecraft', 'blocks', name, [f'#{MOD}:tree_logs'])
    for name in ['logs', 'logs_that_burn']:
        tag('minecraft', 'items', name, [f'#{MOD}:tree_logs'])
    for kind in ['blocks', 'items']:
        tag('minecraft', kind, 'leaves', [f'#{MOD}:tree_leaves'])
    tag('minecraft', 'blocks', 'mineable/hoe', [f'#{MOD}:tree_leaves'])
    tag('minecraft', 'blocks', 'saplings', [f'#{MOD}:tree_saplings'])
    tag('minecraft', 'blocks', 'crops', [f'{MOD}:{p}_plant' for p in [
        'chilli', 'black_pepper', 'wasabi', 'horseradish', 'mustard', 'ginger', 'garlic', 'onion', 'sichuan_pepper']])
    for crop in ['garlic', 'ginger', 'onion']:
        tag('forge', 'items', f'crops/{crop}', [f'{MOD}:{crop}'])
        tag('forge', 'items', f'vegetables/{crop}', [f'{MOD}:{crop}'])
    tag('forge', 'items', 'crops', [f'#forge:crops/{c}' for c in ['garlic', 'ginger', 'onion']])
    tag('forge', 'items', 'vegetables', [f'#forge:vegetables/{c}' for c in ['garlic', 'ginger', 'onion']])
    return result


if __name__ == '__main__':
    for relative, data in documents().items():
        path = ROOT / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        if path.exists() and json.loads(path.read_text()) != data:
            raise SystemExit(f'Refusing to replace divergent root-owned generated tag: {path}')
        path.write_text(json.dumps(data, indent=2) + '\n')
    print(f'Assembled {len(documents())} root-owned common tag documents; no art or pack edits')
