package de.teutonstudio.dhdtcompat.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.seibel.distanthorizons.core.dataObjects.render.textures.BlockRenderRegistry;
import com.seibel.distanthorizons.core.wrapperInterfaces.block.IBlockStateWrapper;
import de.teutonstudio.dhdtcompat.BranchModels;
import de.teutonstudio.dhdtcompat.SpecialTreeModels;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

@Mixin(value = BlockRenderRegistry.class, remap = false)
abstract class RenderRegistryMixin {
    @ModifyExpressionValue(method = "usesModel", at = @At(value = "INVOKE",
            target = "Lcom/seibel/distanthorizons/core/wrapperInterfaces/block/IBlockStateWrapper;isFullBlock()Z"))
    private static boolean dhdtcompat$useTreeModels(boolean full, IBlockStateWrapper state) {
        return full && !BranchModels.handles(state) && !SpecialTreeModels.requiresModel(state);
    }

    @ModifyExpressionValue(method = "usesModel", at = @At(value = "INVOKE",
            target = "Lcom/seibel/distanthorizons/core/wrapperInterfaces/block/IBlockStateWrapper;isSolid()Z"))
    private static boolean dhdtcompat$useNonSolidTreeModels(boolean solid, IBlockStateWrapper state) {
        return solid || SpecialTreeModels.requiresModel(state);
    }

    @WrapOperation(method = "createSetContentKey", at = @At(value = "INVOKE", target = "Ljava/nio/ByteBuffer;array()[B"))
    private static byte[] dhdtcompat$preserveBranchIdentity(ByteBuffer buffer, Operation<byte[]> original,
            @Local(argsOnly = true) IBlockStateWrapper state) {
        byte[] key = original.call(buffer);
        if (!BranchModels.handles(state) && !SpecialTreeModels.connectedModel(state)) return key;

        // DH deduplicates render sets by appearance. A visually identical branch from a
        // different family must still have its own state for the connection test.
        byte[] identity = state.getSerialString().getBytes(StandardCharsets.UTF_8);
        byte[] result = Arrays.copyOf(key, key.length + identity.length);
        System.arraycopy(identity, 0, result, key.length, identity.length);
        return result;
    }
}
