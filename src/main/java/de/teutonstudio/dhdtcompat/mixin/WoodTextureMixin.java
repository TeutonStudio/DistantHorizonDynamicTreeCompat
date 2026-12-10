package de.teutonstudio.dhdtcompat.mixin;

import com.seibel.distanthorizons.common.wrappers.block.BlockStateWrapper_neoforge;
import com.seibel.distanthorizons.common.wrappers.block.ClientBlockStateTextureCache_neoforge;
import com.seibel.distanthorizons.core.dataObjects.render.textures.BlockFaceTexture;
import com.seibel.distanthorizons.core.dataObjects.render.textures.DhBlockModelQuad;
import com.seibel.distanthorizons.core.enums.EDhDirection;
import de.teutonstudio.dhdtcompat.BranchModels;
import de.teutonstudio.dhdtcompat.SpecialTreeModels;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ClientBlockStateTextureCache_neoforge.class, remap = false)
abstract class WoodTextureMixin {
    @Shadow
    private static BlockFaceTexture bakeSpriteTexture(TextureAtlasSprite sprite) {
        throw new AssertionError();
    }

    @Inject(method = "getModel", at = @At("HEAD"), cancellable = true)
    private static void dhdtcompat$model(BlockStateWrapper_neoforge wrapper, CallbackInfoReturnable<DhBlockModelQuad[]> callback) {
        var model = BranchModels.material(wrapper, WoodTextureMixin::bakeSpriteTexture);
        if (model != null) {
            callback.setReturnValue(model.registration());
        } else {
            var special = SpecialTreeModels.registration(wrapper);
            if (special != null) callback.setReturnValue(special);
        }
    }

    @Inject(method = "bakeFaceTexture", at = @At("HEAD"), cancellable = true)
    private static void dhdtcompat$texture(BlockStateWrapper_neoforge wrapper, EDhDirection face,
            CallbackInfoReturnable<BlockFaceTexture> callback) {
        var model = BranchModels.material(wrapper, WoodTextureMixin::bakeSpriteTexture);
        if (model != null) callback.setReturnValue(face == EDhDirection.UP || face == EDhDirection.DOWN ? model.rings() : model.bark());
    }

    @Inject(method = "clearCache", at = @At("HEAD"))
    private static void dhdtcompat$clear(CallbackInfo callback) {
        BranchModels.clear();
    }
}
