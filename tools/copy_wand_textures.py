#!/usr/bin/env python3
"""
Noita Wand Texture Copier
Copies wand sprites from Noita data folder to Minecraft texture folder
"""

import os
import shutil
from pathlib import Path

def copy_wand_textures():
    script_dir = Path(__file__).parent
    project_root = script_dir.parent
    
    source_dir = project_root / "data" / "items_gfx" / "wands"
    target_dir = project_root / "src" / "main" / "resources" / "assets" / "noitacraft" / "textures" / "item"
    
    if not source_dir.exists():
        print(f"Source directory not found: {source_dir}")
        return
    
    target_dir.mkdir(parents=True, exist_ok=True)
    
    copied_count = 0
    for wand_file in source_dir.glob("wand_*.png"):
        target_path = target_dir / wand_file.name
        shutil.copy2(wand_file, target_path)
        copied_count += 1
    
    print(f"Copied {copied_count} wand textures to {target_dir}")

if __name__ == "__main__":
    copy_wand_textures()
