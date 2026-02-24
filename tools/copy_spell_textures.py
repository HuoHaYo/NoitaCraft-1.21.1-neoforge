#!/usr/bin/env python3
"""
Copy Spell Textures from Noita data folder to Minecraft mod
"""

import os
import shutil
from pathlib import Path

NOITA_SPELLS_PATH = Path(r"c:\Users\Lenovo\Desktop\noitacraft-1.21.1-neoforge\data\ui_gfx\gun_actions")
MOD_TEXTURES_PATH = Path(r"c:\Users\Lenovo\Desktop\noitacraft-1.21.1-neoforge\src\main\resources\assets\noitacraft\textures\item\spells")

def main():
    MOD_TEXTURES_PATH.mkdir(parents=True, exist_ok=True)
    
    if not NOITA_SPELLS_PATH.exists():
        print(f"Noita spells path not found: {NOITA_SPELLS_PATH}")
        return
    
    png_files = list(NOITA_SPELLS_PATH.glob("*.png"))
    print(f"Found {len(png_files)} spell textures")
    
    copied = 0
    for png_file in png_files:
        dest_file = MOD_TEXTURES_PATH / png_file.name
        shutil.copy2(png_file, dest_file)
        copied += 1
    
    print(f"Copied {copied} spell textures to {MOD_TEXTURES_PATH}")

if __name__ == "__main__":
    main()
