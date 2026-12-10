package de.teutonstudio.dhdtcompat.mixin;

import com.dtteam.dynamictrees.model.baked.BasicBranchBlockBakedModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = BasicBranchBlockBakedModel.class, remap = false)
public interface BranchTextureAccess {
    @Accessor("ringsTexture")
    TextureAtlasSprite dhdtcompat$rings();
}
