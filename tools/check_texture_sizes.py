#!/usr/bin/env python3
"""
Check wand texture sizes
"""

from PIL import Image
from pathlib import Path
from collections import Counter

def check_texture_sizes():
    project_root = Path(__file__).parent.parent
    texture_dir = project_root / "src" / "main" / "resources" / "assets" / "noitacraft" / "textures" / "item"
    
    sizes = Counter()
    sample_files = {}
    
    for wand_file in sorted(texture_dir.glob("wand_*.png")):
        try:
            with Image.open(wand_file) as img:
                size = img.size
                sizes[size] += 1
                if size not in sample_files:
                    sample_files[size] = wand_file.name
        except Exception as e:
            print(f"Error reading {wand_file}: {e}")
    
    print("Texture size distribution:")
    for size, count in sorted(sizes.items(), key=lambda x: -x[1]):
        print(f"  {size[0]}x{size[1]}: {count} files (sample: {sample_files[size]})")
    
    print(f"\nTotal: {sum(sizes.values())} wand textures")

if __name__ == "__main__":
    check_texture_sizes()
