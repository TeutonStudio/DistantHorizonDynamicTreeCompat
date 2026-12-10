package de.teutonstudio.dhdtcompat.mixin;

import com.seibel.distanthorizons.common.wrappers.block.BlockStateWrapper_neoforge;
import com.seibel.distanthorizons.common.wrappers.block.ClientBlockStateTextureCache_neoforge;
import com.seibel.distanthorizons.core.dataObjects.render.textures.DhBlockModelQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = ClientBlockStateTextureCache_neoforge.class, remap = false)
public interface ModelBakingAccess {
    @Invoker("bakeModel")
    static DhBlockModelQuad[] dhdtcompat$bakeModel(BlockStateWrapper_neoforge state) {
        throw new AssertionError();
    }
}
