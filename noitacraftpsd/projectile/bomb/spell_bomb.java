// Made with Blockbench
// Paste this code into your mod.
// Make sure to generate all required imports

public class spell_bomb extends ModelBase {
	private final ModelRenderer bone;

	public spell_bomb() {
		textureWidth = 16;
		textureHeight = 16;

		bone = new ModelRenderer(this);
		bone.setRotationPoint(0.0F, 24.0F, 0.0F);
		bone.cubeList.add(new ModelBox(bone, 0, 0, -1.0F, -4.0F, 2.0F, 2, 2, 1, 0.0F, false));
		bone.cubeList.add(new ModelBox(bone, 0, 0, -2.0F, -5.0F, -2.0F, 4, 4, 4, 0.0F, false));
		bone.cubeList.add(new ModelBox(bone, 0, 0, -1.0F, -1.0F, -1.0F, 2, 1, 2, 0.0F, false));
		bone.cubeList.add(new ModelBox(bone, 0, 0, -1.0F, -6.0F, -1.0F, 2, 1, 2, 0.0F, false));
		bone.cubeList.add(new ModelBox(bone, 0, 0, -3.0F, -4.0F, -1.0F, 1, 2, 2, 0.0F, false));
		bone.cubeList.add(new ModelBox(bone, 0, 0, 2.0F, -4.0F, -1.0F, 1, 2, 2, 0.0F, false));
		bone.cubeList.add(new ModelBox(bone, 0, 0, -1.0F, -4.0F, -3.0F, 2, 2, 1, 0.0F, false));
	}

	@Override
	public void render(Entity entity, float f, float f1, float f2, float f3, float f4, float f5) {
		bone.render(f5);
	}
	public void setRotationAngle(ModelRenderer modelRenderer, float x, float y, float z) {
		modelRenderer.rotateAngleX = x;
		modelRenderer.rotateAngleY = y;
		modelRenderer.rotateAngleZ = z;
	}
}