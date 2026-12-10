package de.teutonstudio.dhdtcompat.mixin;

import com.seibel.distanthorizons.core.dataObjects.render.textures.BlockFaceTexture;
import com.seibel.distanthorizons.core.dataObjects.render.textures.BlockRenderRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = BlockRenderRegistry.class, remap = false)
public interface RenderAtlasAccess {
    @Invoker("getOrCreateTileId")
    short dhdtcompat$tile(BlockFaceTexture texture, int color);
}
