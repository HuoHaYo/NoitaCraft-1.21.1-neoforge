#!/usr/bin/env python3
"""
Wand Texture Resizer
Resize wand textures to square by extending the shorter side to match the longer side.
The original image is centered in the new square canvas.
"""

from PIL import Image
from pathlib import Path
import os

def resize_wand_textures():
    project_root = Path(__file__).parent.parent
    texture_dir = project_root / "src" / "main" / "resources" / "assets" / "noitacraft" / "textures" / "item"
    
    processed_count = 0
    skipped_count = 0
    error_count = 0
    
    for wand_file in sorted(texture_dir.glob("wand_*.png")):
        try:
            with Image.open(wand_file) as img:
                width, height = img.size
                
                if width == height:
                    skipped_count += 1
                    continue
                
                max_size = max(width, height)
                
                new_img = Image.new("RGBA", (max_size, max_size), (0, 0, 0, 0))
                
                offset_x = (max_size - width) // 2
                offset_y = (max_size - height) // 2
                
                if img.mode != "RGBA":
                    img = img.convert("RGBA")
                
                new_img.paste(img, (offset_x, offset_y))
                
                new_img.save(wand_file, "PNG")
                processed_count += 1
                
                if processed_count % 100 == 0:
                    print(f"Processed {processed_count} textures...")
                    
        except Exception as e:
            print(f"Error processing {wand_file}: {e}")
            error_count += 1
    
    print(f"\nResize complete!")
    print(f"  Processed: {processed_count}")
    print(f"  Skipped (already square): {skipped_count}")
    print(f"  Errors: {error_count}")
    print(f"  Total: {processed_count + skipped_count + error_count}")

if __name__ == "__main__":
    resize_wand_textures()
