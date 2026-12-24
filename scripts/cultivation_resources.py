#!/usr/bin/env python3
"""Deterministic non-pixel cultivation data/model authoring; does not author art."""
from pathlib import Path
import json,re
ROOT=Path(__file__).resolve().parents[1]
RES=ROOT/'src/main/resources'
MOD='spices_and_seasoning'
plants=['chilli','black_pepper','wasabi','horseradish','mustard','ginger','garlic','onion','sichuan_pepper']
propagules=['chilli_seeds','pepper_berries','wasabi_offset','horseradish_crown','mustard_seeds','ginger','garlic_clove','onion_seeds','sichuan_pepper_seeds']
roots=['chilli','black_pepper','wasabi','horseradish','mustard_seeds','ginger','garlic','onion','sichuan_pepper_husks','cinnamon_bark','cloves']
prepared=['chopped_chilli','ground_black_pepper','grated_wasabi','grated_horseradish','crushed_mustard','chopped_ginger','chopped_garlic','chopped_onion','ground_sichuan_pepper','ground_cinnamon','ground_cloves']
items=roots+['spice_mortar','spice_grater','spice_knife','green_chilli','chilli_seeds','pepper_berries','pepper_spikes','wasabi_offset','horseradish_crown','wasabi_leaves','mustard_leaves','garlic_clove','uncured_garlic','onion_seeds','sichuan_pepper_seeds','sichuan_pepper_fruit','wet_mustard']+prepared

def put(path,data):
    path=RES/path;path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(data,indent=2)+'\n')
def ingredient(item):return {'item':f'{MOD}:{item}'}
def craft(name,inputs,out,count=1):
    put(Path(f'data/{MOD}/recipes/cultivation/{name}.json'),{'type':'minecraft:crafting_shapeless','ingredients':[ingredient(x) if ':' not in x else {'item':x} for x in inputs],'result':{'item':f'{MOD}:{out}','count':count}})
def tag(namespace,kind,name,values):put(Path(f'data/{namespace}/tags/{kind}/{name}.json'),{'replace':False,'values':values})

for item in items:
    put(Path(f'assets/{MOD}/models/item/{item}.json'),{'parent':'minecraft:item/generated','textures':{'layer0':f'{MOD}:item/{item}'}})
lang={f'item.{MOD}.{x}':x.replace('_',' ').title() for x in items}
for plant,seed in zip(plants,propagules):
    lang[f'block.{MOD}.{plant}_plant']=plant.replace('_',' ').title()
    variants={}
    for age in range(8):
        for leaf in ['false','true']:
            variants[f'age={age},leaf_taken={leaf}']={'model':f'{MOD}:block/{plant}_stage{age}'}
        model={'parent':'minecraft:block/cross','render_type':'minecraft:cutout','textures':{'cross':f'{MOD}:block/{plant}_stage{age}'}}
        if plant=='sichuan_pepper':
            # Woody central stem plus a thorny crossing crown, not a berry-bush recolor.
            model={'render_type':'minecraft:cutout','textures':{'plant':f'{MOD}:block/{plant}_stage{age}','particle':f'{MOD}:block/{plant}_stage{age}'},'elements':[
                {'from':[6,0,6],'to':[10,min(16,4+age*2),10],'faces':{d:{'texture':'#plant'} for d in ['up','down','north','south','east','west']}},
                {'from':[1,3,7],'to':[15,min(16,5+age*2),9],'faces':{d:{'texture':'#plant'} for d in ['up','down','north','south','east','west']}}]}
        put(Path(f'assets/{MOD}/models/block/{plant}_stage{age}.json'),model)
    put(Path(f'assets/{MOD}/blockstates/{plant}_plant.json'),{'variants':variants})
    # Break/automation returns the same mature crop family; picking first resets state before loot.
    mature={'condition':'minecraft:block_state_property','block':f'{MOD}:{plant}_plant','properties':{'age':'7'}}
    if plant=='black_pepper':
        mature={'condition':'minecraft:all_of','terms':[mature,{'condition':'minecraft:location_check','offsetY':-1,'predicate':{'block':{'blocks':[f'{MOD}:{plant}_plant']}}}]}
    harvest={'chilli':[('chilli',3)],'black_pepper':[('pepper_spikes',2)],'wasabi':[('wasabi',1),('wasabi_offset',1)],'horseradish':[('horseradish',1),('horseradish_crown',1)],'mustard':[('mustard_seeds',4)],'ginger':[('ginger',3)],'garlic':[('uncured_garlic',1)],'onion':[('onion_seeds',3)],'sichuan_pepper':[('sichuan_pepper_fruit',3)]}[plant]
    pools=[{'rolls':1,'entries':[{'type':'minecraft:item','name':f'{MOD}:{seed}'}],'conditions':[{'condition':'minecraft:inverted','term':mature},{'condition':'minecraft:survives_explosion'}]}]
    for item,count in harvest:
        pools.append({'rolls':1,'entries':[{'type':'minecraft:item','name':f'{MOD}:{item}','functions':[{'function':'minecraft:set_count','count':count}]}],'conditions':[mature,{'condition':'minecraft:survives_explosion'}]})
    put(Path(f'data/{MOD}/loot_tables/blocks/{plant}_plant.json'),{'type':'minecraft:block','pools':pools})
    put(Path(f'data/{MOD}/worldgen/configured_feature/wild_{plant}.json'),{'type':f'{MOD}:wild_spice','config':{'to_place':{'type':'minecraft:simple_state_provider','state':{'Name':f'{MOD}:{plant}_plant','Properties':{'age':'3','leaf_taken':'false'}}}}})
    put(Path(f'data/{MOD}/worldgen/placed_feature/wild_{plant}.json'),{'feature':f'{MOD}:wild_{plant}','placement':[{'type':'minecraft:rarity_filter','chance':48},{'type':'minecraft:in_square'},{'type':'minecraft:heightmap','heightmap':'WORLD_SURFACE_WG'},{'type':'minecraft:biome'}]})
    biome_tags={'chilli':['minecraft:is_savanna','minecraft:is_badlands'],'black_pepper':['minecraft:is_jungle'],'wasabi':['minecraft:is_river'],'horseradish':['minecraft:is_river','minecraft:meadow','minecraft:plains'],'mustard':['minecraft:plains','minecraft:sunflower_plains','minecraft:meadow'],'ginger':['minecraft:is_jungle'],'garlic':['minecraft:is_forest','minecraft:plains'],'onion':['minecraft:plains','minecraft:sunflower_plains','minecraft:meadow'],'sichuan_pepper':['minecraft:is_mountain','minecraft:windswept_hills','minecraft:meadow']}[plant]
    tag(MOD,'worldgen/biome',f'wild_{plant}',['#'+x if x.split(':')[1].startswith('is_') else x for x in biome_tags]+[{'id':f'#{MOD}:additional_wild_{plant}','required':False}])
    put(Path(f'data/{MOD}/forge/biome_modifier/wild_{plant}.json'),{'type':'forge:add_features','biomes':f'#{MOD}:wild_{plant}','features':[f'{MOD}:wild_{plant}'],'step':'vegetal_decoration'})
for season in ['spring','summer','autumn']:
    active=[p for p in plants if season!='summer' or p not in ['wasabi','mustard','garlic']]
    tag('sereneseasons','blocks',f'{season}_crops',[f'{MOD}:{p}_plant' for p in active]+[{'id':f'#{MOD}:tree_{season}_crops','required':False}])
    tag('sereneseasons','items',f'{season}_crops',[f'{MOD}:{propagules[plants.index(p)]}' for p in active]+[{'id':f'#{MOD}:tree_{season}_crops','required':False}])
tag('sereneseasons','blocks','unbreakable_infertile_crops',[f'{MOD}:{p}_plant' for p in plants]+[{'id':f'#{MOD}:tree_unbreakable_infertile_crops','required':False}])
for root,out in zip(roots,prepared):
    tool='spice_grater' if out.startswith('grated_') else ('spice_knife' if out.startswith('chopped_') else 'spice_mortar')
    craft(out,[root,tool],out,2)
    # FD cutting is a parallel preparation path, never a mandatory dependency on Create.
    put(Path(f'data/{MOD}/recipes/cultivation/fd_{out}.json'),{'type':'farmersdelight:cutting','ingredients':[ingredient(root)],'tool':{'tag':'forge:tools/knives'},'result':[{'item':f'{MOD}:{out}','count':2}]})
    process='milling' if out.startswith(('ground_','crushed_')) else 'cutting'
    put(Path(f'data/{MOD}/recipes/cultivation/create_{out}.json'),{'type':f'create:{process}','conditions':[{'type':'forge:mod_loaded','modid':'create'}],'ingredients':[ingredient(root)],'results':[{'item':f'{MOD}:{out}','count':2}],'processingTime':100})
for tool,pattern,keys in [
    ('spice_mortar',[' S ','SBS',' S '],{'S':{'item':'minecraft:cobblestone'},'B':{'item':'minecraft:bowl'}}),
    ('spice_grater',['II','SI'],{'I':{'item':'minecraft:iron_nugget'},'S':{'item':'minecraft:stick'}}),
    ('spice_knife',[' I','S '],{'I':{'item':'minecraft:iron_ingot'},'S':{'item':'minecraft:stick'}})]:
    put(Path(f'data/{MOD}/recipes/cultivation/{tool}.json'),{'type':'minecraft:crafting_shaped','pattern':pattern,'key':keys,'result':{'item':f'{MOD}:{tool}'}})
craft('ripe_chilli_seeds',['chilli'],'chilli_seeds',3)
craft('divide_garlic',['garlic'],'garlic_clove',4)
craft('pepper_spikes',['pepper_spikes'],'pepper_berries',2)
craft('husk_sichuan_pepper',['sichuan_pepper_fruit'],'sichuan_pepper_husks')
craft('wet_mustard',['crushed_mustard','minecraft:water_bucket'],'wet_mustard')
for src,out in [('uncured_garlic','garlic'),('pepper_berries','black_pepper')]:
    put(Path(f'data/{MOD}/recipes/cultivation/dry_{out}.json'),{'type':'minecraft:campfire_cooking','ingredient':ingredient(src),'result':f'{MOD}:{out}','experience':0.0,'cookingtime':1200})
lang['cultivation.spices_and_seasoning.status']='Growth %s/7 — %s'
lang['cultivation.spices_and_seasoning.growing']='growing'
lang['cultivation.spices_and_seasoning.paused']='paused'
requirements={
'chilli':'Warm, bright site; pick green fruit early or ripe chillies for seeds. Spring–Autumn.',
'black_pepper':'Warm, moist site beside a log, leaves, fence or scaffold; upper vine bears spikes. Spring–Autumn.',
'wasabi':'Cool, shaded site next to water; pick leaves once, uproot mature rhizome for an offset. Spring/Autumn.',
'horseradish':'Cool, bright soil; uproot mature root and replant its crown. Spring–Autumn.',
'mustard':'Temperate, bright soil; young leaves or mature seed pods. Spring/Autumn.',
'ginger':'Warm, moist partial shade with adjacent free soil; sneak to uproot, otherwise harvest partially. Spring–Autumn.',
'garlic':'Temperate, bright soil; plant cloves, cure harvested bulbs on a campfire. Spring/Autumn.',
'onion':'Temperate, bright soil; sneak at growth 5–6 for bulb, wait to 7 for seeds. Spring–Autumn.',
'sichuan_pepper':'Temperate, bright soil; thorny woody shrub, husk mature fruit for spice and seeds. Spring–Autumn.'}
for plant,text in requirements.items():lang[f'cultivation.spices_and_seasoning.requirements.{plant}']=text
put(Path(f'{MOD}/cultivation-textures.json'),{'size':[16,16],'items':[f'item/{item}' for item in items],'blocks':[f'block/{plant}_stage{age}' for plant in plants for age in range(8)],'pixels_authored':False})
put(Path(f'{MOD}/lang-parts/cultivation.json'),lang)
print(f'Authored non-pixel resources for {len(plants)} plants, {len(items)} ingredient forms')
