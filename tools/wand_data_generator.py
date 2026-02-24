#!/usr/bin/env python3
"""
Noita Wand Data Converter - Complete Version
Converts wands.lua to JSON format for NoitaCraft mod
Generates all 471 wands from Noita data
"""

import re
import json
import os
from pathlib import Path

def parse_wands_lua(lua_content):
    wands = []
    
    wand_pattern = re.compile(
        r'\{\s*'
        r'name\s*=\s*"([^"]+)",\s*'
        r'file\s*=\s*"([^"]+)",\s*'
        r'grip_x\s*=\s*(\d+),\s*'
        r'grip_y\s*=\s*(\d+),\s*'
        r'tip_x\s*=\s*(\d+),\s*'
        r'tip_y\s*=\s*(\d+),\s*'
        r'fire_rate_wait\s*=\s*(-?\d+),\s*'
        r'actions_per_round\s*=\s*(\d+),\s*'
        r'shuffle_deck_when_empty\s*=\s*(\d+),\s*'
        r'deck_capacity\s*=\s*(\d+),\s*'
        r'spread_degrees\s*=\s*(-?\d+),\s*'
        r'reload_time\s*=\s*(-?\d+),?\s*'
        r'\}',
        re.MULTILINE
    )
    
    for match in wand_pattern.finditer(lua_content):
        name = match.group(1)
        file_path = match.group(2)
        grip_x = int(match.group(3))
        grip_y = int(match.group(4))
        tip_x = int(match.group(5))
        tip_y = int(match.group(6))
        fire_rate_wait = int(match.group(7))
        actions_per_round = int(match.group(8))
        shuffle_deck = int(match.group(9)) == 1
        deck_capacity = int(match.group(10))
        spread_degrees = int(match.group(11))
        reload_time = int(match.group(12))
        
        texture_match = re.search(r'wand_(\d+)\.png', file_path)
        texture_index = int(texture_match.group(1)) if texture_match else 0
        texture_name = f"wand_{texture_index:04d}"
        
        wand_type = determine_wand_type(name)
        wand_tier = determine_wand_tier(fire_rate_wait, deck_capacity, reload_time, spread_degrees)
        
        mana_max = calculate_mana_max(wand_tier)
        mana_charge_speed = calculate_mana_charge_speed(wand_tier)
        
        capacity = max(2, deck_capacity + 2)
        spells_per_cast = max(1, actions_per_round if actions_per_round > 0 else 1)
        cast_delay = max(0, fire_rate_wait)
        recharge_time = max(1, reload_time + 1)
        
        wand_id = f"{texture_index:04d}"
        
        wand_data = {
            "id": wand_id,
            "name": name,
            "texture": texture_name,
            "texture_index": texture_index,
            "stats": {
                "shuffle": shuffle_deck,
                "cast_delay": cast_delay,
                "recharge_time": recharge_time,
                "mana_max": mana_max,
                "mana_charge_speed": mana_charge_speed,
                "capacity": capacity,
                "spread": float(spread_degrees),
                "spells_per_cast": spells_per_cast
            },
            "sprite": {
                "grip_x": grip_x,
                "grip_y": grip_y,
                "tip_x": tip_x,
                "tip_y": tip_y
            },
            "tier": wand_tier,
            "type": wand_type
        }
        
        wands.append(wand_data)
    
    return wands

def determine_wand_type(name):
    name_lower = name.lower()
    if "staff" in name_lower:
        return "staff"
    elif "stick" in name_lower:
        return "stick"
    elif "wand" in name_lower:
        return "wand"
    else:
        return "special"

def determine_wand_tier(fire_rate, capacity, reload, spread):
    score = 0
    
    if fire_rate <= 0:
        score += 3
    elif fire_rate <= 3:
        score += 2
    elif fire_rate <= 5:
        score += 1
    
    if capacity >= 6:
        score += 2
    elif capacity >= 4:
        score += 1
    
    if reload <= 0:
        score += 2
    elif reload <= 1:
        score += 1
    
    if abs(spread) <= 1:
        score += 1
    
    if score >= 6:
        return "level_6"
    elif score >= 5:
        return "level_5"
    elif score >= 4:
        return "level_4"
    elif score >= 3:
        return "level_3"
    elif score >= 2:
        return "level_2"
    else:
        return "level_1"

def calculate_mana_max(tier):
    tier_values = {
        "level_1": 100,
        "level_2": 150,
        "level_3": 200,
        "level_4": 280,
        "level_5": 380,
        "level_6": 500,
        "level_10": 750,
        "special": 300
    }
    return tier_values.get(tier, 100)

def calculate_mana_charge_speed(tier):
    tier_values = {
        "level_1": 5,
        "level_2": 10,
        "level_3": 20,
        "level_4": 35,
        "level_5": 50,
        "level_6": 80,
        "level_10": 150,
        "special": 30
    }
    return tier_values.get(tier, 5)

def generate_wand_definitions_json(wands, output_path):
    output = {
        "version": "1.0",
        "description": "NoitaCraft Wand Definitions - Auto-generated from Noita wands.lua",
        "total_wands": len(wands),
        "wands": wands
    }
    
    os.makedirs(os.path.dirname(output_path), exist_ok=True)
    
    with open(output_path, 'w', encoding='utf-8') as f:
        json.dump(output, f, indent=2, ensure_ascii=False)
    
    print(f"Generated {len(wands)} wand definitions to {output_path}")

def generate_model_jsons(wands, output_dir):
    models_dir = os.path.join(output_dir, "models", "item")
    os.makedirs(models_dir, exist_ok=True)
    
    count = 0
    for wand in wands:
        model_data = {
            "parent": "item/handheld",
            "textures": {
                "layer0": f"noitacraft:item/{wand['texture']}"
            }
        }
        
        model_path = os.path.join(models_dir, f"wand_{wand['id']}.json")
        with open(model_path, 'w', encoding='utf-8') as f:
            json.dump(model_data, f, indent=2)
        count += 1
    
    print(f"Generated {count} model JSON files to {models_dir}")

def generate_lang_entries(wands, output_dir):
    en_us = {}
    zh_cn = {}
    
    for wand in wands:
        registry_name = f"wand_{wand['id']}"
        en_us[f"item.noitacraft.{registry_name}"] = wand['name']
        zh_cn[f"item.noitacraft.{registry_name}"] = translate_to_chinese(wand['name'])
    
    lang_dir = os.path.join(output_dir, "lang")
    os.makedirs(lang_dir, exist_ok=True)
    
    with open(os.path.join(lang_dir, "en_us_wands.json"), 'w', encoding='utf-8') as f:
        json.dump(en_us, f, indent=2, ensure_ascii=False)
    
    with open(os.path.join(lang_dir, "zh_cn_wands.json"), 'w', encoding='utf-8') as f:
        json.dump(zh_cn, f, indent=2, ensure_ascii=False)
    
    print(f"Generated language entries for {len(wands)} wands")

def translate_to_chinese(name):
    translations = {
        "staff": "法杖",
        "wand": "魔杖", 
        "stick": "短杖",
        "Spread": "散射",
        "Burst": "爆发",
        "Eradication": "歼灭",
        "Blast": "爆炸",
        "Bolt": "闪电",
        "Beam": "光束",
        "Sinister": "邪恶",
        "Explosion": "爆破",
        "Deadly": "致命",
        "Rusty": "锈蚀",
        "Old": "古老",
        "New": "崭新",
        "Shiny": "闪亮",
        "Lethal": "致命",
        "Dangerous": "危险",
        "Large": "大型",
        "Enormous": "巨型",
        "Tiny": "微型",
        "Small": "小型",
        "Big": "大型",
        "Pretty": "精美",
        "Terrifying": "恐怖",
        "Confusing": "混乱",
        "Mystery": "神秘",
        "Superior": "优越",
        "Inferior": "低劣",
        "Destructive": "毁灭",
        "Chaotic": "混沌",
        "Lawful": "秩序",
        "Good": "善良",
        "Bad": "邪恶",
        "Neutral": "中立",
        "Worn": "磨损",
        "Polished": "抛光",
        "Waxen": "蜡质",
        "Strong": "强力",
        "Weak": "虚弱",
        "Complex": "复杂",
        "Tactical": "战术",
        "Horrifying": "骇人",
        "Scary": "可怕",
        "Scratched": "划痕",
        "Untested": "未测试",
        "Prototype": "原型",
        "Secret": "秘密",
        "Special": "特殊",
        "Unique": "独特",
        "Mega": "超级",
        "Super": "超",
        "Giga": "极",
        "Turbo": "涡轮",
        "Hyper": "超能",
        "Alpha": "阿尔法",
        "Omega": "欧米伽",
        "Extreme": "极限",
        "Vanilla": "原味",
        "Sturdy": "坚固",
        "Solid": "结实",
        "Ancient": "远古",
        "Antique": "古董",
        "Rustic": "质朴",
        "Artisan": "工匠",
        "Slick": "光滑",
        "Slim": "纤细",
        "Bulky": "笨重",
        "Heavy": "沉重",
        "Efficient": "高效",
        "Fast": "快速",
        "Quick": "迅捷",
        "Rapid": "急速",
        "Slow": "缓慢",
        "Veteran": "老兵",
        "Agile": "敏捷"
    }
    
    result = name
    for eng, chn in sorted(translations.items(), key=lambda x: -len(x[0])):
        result = result.replace(eng, chn)
        result = result.replace(eng.lower(), chn)
        result = result.replace(eng.upper(), chn)
    
    return result

def count_by_type(wands):
    counts = {}
    for wand in wands:
        t = wand['type']
        counts[t] = counts.get(t, 0) + 1
    return counts

def count_by_tier(wands):
    counts = {}
    for wand in wands:
        t = wand['tier']
        counts[t] = counts.get(t, 0) + 1
    return counts

def main():
    script_dir = Path(__file__).parent
    project_root = script_dir.parent
    
    lua_path = project_root / "data" / "scripts" / "gun" / "procedural" / "wands.lua"
    json_output = project_root / "src" / "main" / "resources" / "data" / "noitacraft" / "wands" / "noitacraft_wands.json"
    models_output = project_root / "src" / "main" / "resources" / "assets" / "noitacraft"
    lang_output = project_root / "generated"
    
    print(f"Reading wands.lua from: {lua_path}")
    
    with open(lua_path, 'r', encoding='utf-8') as f:
        lua_content = f.read()
    
    wands = parse_wands_lua(lua_content)
    
    print(f"Parsed {len(wands)} wand definitions")
    
    generate_wand_definitions_json(wands, str(json_output))
    generate_model_jsons(wands, str(models_output))
    generate_lang_entries(wands, str(lang_output))
    
    print("\nWand data generation complete!")
    print(f"Total wands: {len(wands)}")
    print(f"By type: {count_by_type(wands)}")
    print(f"By tier: {count_by_tier(wands)}")

if __name__ == "__main__":
    main()
