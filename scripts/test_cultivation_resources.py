#!/usr/bin/env python3
"""Behaviorally evaluate authored recipe yields and loot decisions (no source-text checks)."""
import json
from pathlib import Path
import unittest
from types import SimpleNamespace
RES=Path(__file__).resolve().parents[1]/'src/main/resources'
MOD='better_spicy_farmers'
data=SimpleNamespace(
    plants=['chilli','black_pepper','wasabi','horseradish','mustard','ginger','garlic','onion','sichuan_pepper'],
    propagules=['chilli_seeds','pepper_berries','wasabi_offset','horseradish_crown','mustard_seeds','ginger','garlic_clove','onion_seeds','sichuan_pepper_seeds'],
    roots=['chilli','black_pepper','wasabi','horseradish','mustard_seeds','ginger','garlic','onion','sichuan_pepper_husks','cinnamon_bark','cloves'],
    prepared=['chopped_chilli','ground_black_pepper','grated_wasabi','grated_horseradish','crushed_mustard','chopped_ginger','chopped_garlic','chopped_onion','ground_sichuan_pepper','ground_cinnamon','ground_cloves'],
    ingredient=lambda item:{'item':f'{MOD}:{item}'})

def read(relative):return json.loads((RES/relative).read_text())
def recipe(name):return read(f'data/{MOD}/recipes/cultivation/{name}.json')
def condition(c,age,upper):
    kind=c['condition']
    if kind=='minecraft:survives_explosion':return True
    if kind=='minecraft:block_state_property':return str(age)==c['properties']['age']
    if kind=='minecraft:inverted':return not condition(c['term'],age,upper)
    if kind=='minecraft:all_of':return all(condition(x,age,upper) for x in c['terms'])
    if kind=='minecraft:location_check':return upper
    raise AssertionError(kind)
def drops(plant,age,upper=True):
    table=read(f'data/{MOD}/loot_tables/blocks/{plant}_plant.json')
    result={}
    for pool in table['pools']:
        if all(condition(c,age,upper) for c in pool.get('conditions',[])):
            for entry in pool['entries']:
                count=next((f['count'] for f in entry.get('functions',[]) if f['function']=='minecraft:set_count'),1)
                result[entry['name'].split(':')[1]]=count
    return result

class CultivationDataBehavior(unittest.TestCase):
    def test_preparation_output_ratios_conserved_on_all_three_paths(self):
        for root,prepared in zip(data.roots,data.prepared):
            with self.subTest(root=root):
                manual=recipe(prepared)
                fd=recipe('fd_'+prepared)
                create=recipe('create_'+prepared)
                tool='spice_grater' if prepared.startswith('grated_') else ('spice_knife' if prepared.startswith('chopped_') else 'spice_mortar')
                self.assertEqual(manual['ingredients'],[data.ingredient(root),data.ingredient(tool)])
                self.assertEqual(manual['result'],{'item':f'{MOD}:{prepared}','count':2})
                self.assertEqual(fd['ingredients'],[data.ingredient(root)])
                self.assertEqual(fd['result'],[manual['result']])
                self.assertEqual(create['ingredients'],[data.ingredient(root)])
                self.assertEqual(create['results'],[manual['result']])
                self.assertEqual(create['conditions'],[{'type':'forge:mod_loaded','modid':'create'}])
    def test_manual_shapeless_routes_have_no_ambiguous_ingredient_multiset(self):
        seen={}
        for path in (RES/f'data/{MOD}/recipes/cultivation').glob('*.json'):
            value=json.loads(path.read_text())
            if value['type']!='minecraft:crafting_shapeless':continue
            key=tuple(sorted(json.dumps(i,sort_keys=True) for i in value['ingredients']))
            self.assertNotIn(key,seen,(path.name,seen.get(key)))
            seen[key]=path.name
    def test_all_young_breaks_return_only_propagule(self):
        for plant,seed in zip(data.plants,data.propagules):
            for age in range(7):self.assertEqual(drops(plant,age),{seed:1})
    def test_mature_native_loot_decisions(self):
        expected={
            'chilli':{'chilli':3},'black_pepper':{'pepper_spikes':2},
            'wasabi':{'wasabi':1,'wasabi_offset':1},'horseradish':{'horseradish':1,'horseradish_crown':1},
            'mustard':{'mustard_seeds':4},'ginger':{'ginger':3},'garlic':{'uncured_garlic':1},
            'onion':{'onion_seeds':3},'sichuan_pepper':{'sichuan_pepper_fruit':3}}
        for plant,result in expected.items():self.assertEqual(drops(plant,7),result)
        self.assertEqual(drops('black_pepper',7,False),{'pepper_berries':1})
    def test_manual_acquisition_and_processing_has_real_inputs(self):
        self.assertEqual(recipe('divide_garlic')['result']['count'],4)
        self.assertEqual(recipe('ripe_chilli_seeds')['ingredients'],[data.ingredient('chilli')])
        self.assertEqual(recipe('pepper_spikes')['result']['count'],2)
        self.assertEqual(recipe('husk_sichuan_pepper')['result']['item'],f'{MOD}:sichuan_pepper_husks')
        self.assertEqual(recipe('wet_mustard')['ingredients'],[data.ingredient('crushed_mustard'),{'item':'minecraft:water_bucket'}])
        for item in ['black_pepper','garlic']:
            self.assertEqual(recipe('dry_'+item)['cookingtime'],1200)
            self.assertEqual(recipe('dry_'+item)['result'],f'{MOD}:{item}')
    def test_every_growth_state_resolves_and_has_same_leaf_taken_geometry(self):
        for plant in data.plants:
            variants=read(f'assets/{MOD}/blockstates/{plant}_plant.json')['variants']
            for age in range(8):
                self.assertEqual(variants[f'age={age},leaf_taken=false'],variants[f'age={age},leaf_taken=true'])
                model=variants[f'age={age},leaf_taken=false']['model'].split(':')[1]
                self.assertTrue((RES/f'assets/{MOD}/models/{model}.json').is_file())
    def test_seasons_exclude_summer_cool_crops_and_include_tree_extensions(self):
        for season in ['spring','summer','autumn']:
            tag=read(f'data/sereneseasons/tags/blocks/{season}_crops.json')['values']
            for plant in data.plants:
                self.assertEqual(f'{MOD}:{plant}_plant' in tag,season!='summer' or plant not in ['wasabi','mustard','garlic'])
            self.assertIn({'id':f'#{MOD}:tree_{season}_crops','required':False},tag)
    def test_default_generation_is_local_new_chunk_feature_with_pack_extensions(self):
        for plant in data.plants:
            placed=read(f'data/{MOD}/worldgen/placed_feature/wild_{plant}.json')
            self.assertEqual(placed['placement'][0],{'type':'minecraft:rarity_filter','chance':48})
            self.assertEqual(placed['placement'][-1],{'type':'minecraft:biome'})
            tags=read(f'data/{MOD}/tags/worldgen/biome/wild_{plant}.json')['values']
            self.assertIn({'id':f'#{MOD}:additional_wild_{plant}','required':False},tags)

if __name__=='__main__':unittest.main()
