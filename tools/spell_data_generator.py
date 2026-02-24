#!/usr/bin/env python3
"""
Spell Data Generator for NoitaCraft
Parses Noita's gun_actions.lua and generates spell definitions for Minecraft mod
"""

import re
import json
import os
from pathlib import Path

NOITA_DATA_PATH = Path(r"c:\Users\Lenovo\Desktop\noitacraft-1.21.1-neoforge\data")
MOD_PATH = Path(r"c:\Users\Lenovo\Desktop\noitacraft-1.21.1-neoforge")
SPELLS_JSON_PATH = MOD_PATH / "src" / "main" / "resources" / "data" / "noitacraft" / "spells"
MODELS_PATH = MOD_PATH / "src" / "main" / "resources" / "assets" / "noitacraft" / "models" / "item"
TEXTURES_PATH = MOD_PATH / "src" / "main" / "resources" / "assets" / "noitacraft" / "textures" / "item" / "spells"

ACTION_TYPE_MAP = {
    "ACTION_TYPE_PROJECTILE": "PROJECTILE",
    "ACTION_TYPE_STATIC_PROJECTILE": "STATIC_PROJECTILE",
    "ACTION_TYPE_MODIFIER": "MODIFIER",
    "ACTION_TYPE_DRAW_MANY": "MULTICAST",
    "ACTION_TYPE_MATERIAL": "MATERIAL",
    "ACTION_TYPE_OTHER": "OTHER",
    "ACTION_TYPE_UTILITY": "UTILITY",
    "ACTION_TYPE_PASSIVE": "PASSIVE",
}

def parse_spell_block(content, start_pos):
    """Parse a single spell block from Lua"""
    brace_count = 0
    in_block = False
    block_content = ""
    pos = start_pos
    
    while pos < len(content):
        char = content[pos]
        if char == '{':
            if not in_block:
                in_block = True
            brace_count += 1
        elif char == '}':
            brace_count -= 1
            if brace_count == 0 and in_block:
                block_content += char
                return block_content, pos + 1
        
        if in_block:
            block_content += char
        pos += 1
    
    return block_content, pos

def extract_field(block, field_name):
    """Extract a field value from Lua block"""
    patterns = [
        rf'{field_name}\s*=\s*"([^"]*)"',
        rf'{field_name}\s*=\s*\'([^\']*)\'',
        rf'{field_name}\s*=\s*([^\s,\n\}}]+)',
    ]
    
    for pattern in patterns:
        match = re.search(pattern, block)
        if match:
            value = match.group(1).strip()
            if value.endswith(','):
                value = value[:-1].strip()
            return value
    return None

def extract_array_field(block, field_name):
    """Extract array field values from Lua block"""
    pattern = rf'{field_name}\s*=\s*"([^"]*)"'
    match = re.search(pattern, block)
    if match:
        return match.group(1).split(',')
    return []

def parse_spells_lua(lua_content):
    """Parse all spells from gun_actions.lua"""
    spells = []
    
    pattern = r'\{\s*id\s*=\s*"([^"]+)"'
    matches = list(re.finditer(pattern, lua_content))
    
    for match in matches:
        start_pos = match.start()
        block_content, _ = parse_spell_block(lua_content, start_pos)
        
        if not block_content:
            continue
        
        spell_id = extract_field(block_content, 'id')
        if not spell_id:
            continue
        
        name = extract_field(block_content, 'name') or f"$action_{spell_id.lower()}"
        description = extract_field(block_content, 'description') or f"$actiondesc_{spell_id.lower()}"
        
        sprite = extract_field(block_content, 'sprite')
        if sprite:
            sprite = sprite.replace("data/ui_gfx/gun_actions/", "").replace(".png", "")
        else:
            sprite = spell_id.lower()
        
        type_str = extract_field(block_content, 'type') or "ACTION_TYPE_PROJECTILE"
        spell_type = ACTION_TYPE_MAP.get(type_str, "PROJECTILE")
        
        mana_str = extract_field(block_content, 'mana')
        mana_cost = int(mana_str) if mana_str and mana_str.isdigit() else 10
        
        price_str = extract_field(block_content, 'price')
        price = int(price_str) if price_str and price_str.isdigit() else 100
        
        max_uses_str = extract_field(block_content, 'max_uses')
        max_uses = int(max_uses_str) if max_uses_str and max_uses_str.isdigit() else -1
        
        never_unlimited = extract_field(block_content, 'never_unlimited') == "true"
        spawn_requires_flag = extract_field(block_content, 'spawn_requires_flag')
        
        spawn_levels = extract_field(block_content, 'spawn_level') or ""
        spawn_probs = extract_field(block_content, 'spawn_probability') or ""
        
        spawn_level_list = [l.strip() for l in spawn_levels.split(',') if l.strip()]
        spawn_prob_list = []
        for p in spawn_probs.split(','):
            p = p.strip()
            try:
                spawn_prob_list.append(float(p))
            except:
                pass
        
        cast_delay = 0
        recharge_time = 0
        spread = 0.0
        spell_count = 1
        
        fire_rate_match = re.search(r'c\.fire_rate_wait\s*=\s*c\.fire_rate_wait\s*\+\s*(-?\d+)', block_content)
        if fire_rate_match:
            cast_delay = int(fire_rate_match.group(1))
        
        reload_match = re.search(r'current_reload_time\s*=\s*current_reload_time\s*\+\s*(-?\d+)', block_content)
        if reload_match:
            recharge_time = int(reload_match.group(1))
        
        spread_match = re.search(r'c\.spread_degrees\s*=\s*c\.spread_degrees\s*([+\-*/])\s*([\d.]+)', block_content)
        if spread_match:
            op = spread_match.group(1)
            val = float(spread_match.group(2))
            if op == '+':
                spread = val
            elif op == '-':
                spread = -val
        
        add_projectile_calls = len(re.findall(r'add_projectile\(', block_content))
        add_projectile_trigger_calls = len(re.findall(r'add_projectile_trigger_', block_content))
        spell_count = max(1, add_projectile_calls + add_projectile_trigger_calls)
        
        spell = {
            "id": spell_id,
            "name": name,
            "description": description,
            "texture": sprite.lower(),
            "type": spell_type,
            "mana_cost": mana_cost,
            "cast_delay": cast_delay,
            "recharge_time": recharge_time,
            "max_uses": max_uses,
            "spread": spread,
            "spell_count": spell_count,
            "is_unlimited": max_uses <= 0,
            "price": price,
            "spawn_levels": spawn_level_list,
            "spawn_probabilities": spawn_prob_list,
            "never_unlimited": never_unlimited,
        }
        
        if spawn_requires_flag:
            spell["spawn_requires_flag"] = spawn_requires_flag
        
        spells.append(spell)
    
    return spells

def generate_spell_json(spells):
    """Generate JSON file with all spell definitions"""
    return {"spells": spells}

def generate_item_model(spell_id, texture_name):
    """Generate item model JSON for a spell"""
    return {
        "parent": "item/generated",
        "textures": {
            "layer0": f"noitacraft:item/spells/{texture_name}"
        }
    }

def main():
    lua_path = NOITA_DATA_PATH / "scripts" / "gun" / "gun_actions.lua"
    
    print(f"Reading {lua_path}...")
    with open(lua_path, 'r', encoding='utf-8') as f:
        lua_content = f.read()
    
    print("Parsing spells...")
    spells = parse_spells_lua(lua_content)
    print(f"Found {len(spells)} spells")
    
    SPELLS_JSON_PATH.mkdir(parents=True, exist_ok=True)
    MODELS_PATH.mkdir(parents=True, exist_ok=True)
    TEXTURES_PATH.mkdir(parents=True, exist_ok=True)
    
    spells_json = generate_spell_json(spells)
    output_path = SPELLS_JSON_PATH / "noitacraft_spells.json"
    with open(output_path, 'w', encoding='utf-8') as f:
        json.dump(spells_json, f, indent=2, ensure_ascii=False)
    print(f"Generated {output_path}")
    
    for spell in spells:
        spell_id = spell['id'].lower()
        texture_name = spell['texture']
        
        model = generate_item_model(spell_id, texture_name)
        model_path = MODELS_PATH / f"spell_{spell_id}.json"
        with open(model_path, 'w', encoding='utf-8') as f:
            json.dump(model, f, indent=2)
    
    print(f"Generated {len(spells)} item models")
    
    type_counts = {}
    for spell in spells:
        t = spell['type']
        type_counts[t] = type_counts.get(t, 0) + 1
    
    print("\nSpell type distribution:")
    for t, count in sorted(type_counts.items()):
        print(f"  {t}: {count}")

if __name__ == "__main__":
    main()
