package de.teutonstudio.dhdtcompat.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.seibel.distanthorizons.core.dataObjects.render.bufferBuilding.BufferQuad;
import com.seibel.distanthorizons.core.dataObjects.render.bufferBuilding.LodQuadBuilder;
import de.teutonstudio.dhdtcompat.ProjectedBarkQuad;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = LodQuadBuilder.class, remap = false)
abstract class BarkVertexMixin {
    @ModifyArg(method = "putModelQuad", index = 16, at = @At(value = "INVOKE", target =
            "Lcom/seibel/distanthorizons/core/dataObjects/render/bufferBuilding/LodQuadBuilder;"
                    + "putVertex(Ljava/nio/ByteBuffer;SSSIBBBBSIIIBBBBBBS)V"))
    private byte dhdtcompat$markProjectedBark(byte flags, @Local(argsOnly = true) BufferQuad quad,
            @Local(name = "i") int corner) {
        if (quad.textureTileId == 0 || !(quad.modelQuad instanceof ProjectedBarkQuad bark)
                || (quad.modelOffsetX256 | quad.modelOffsetY256 | quad.modelOffsetZ256) != 0) return flags;
        return (byte) (flags | bark.vertexFlags(corner));
    }
}
