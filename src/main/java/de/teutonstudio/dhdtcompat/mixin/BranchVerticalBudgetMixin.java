package de.teutonstudio.dhdtcompat.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.seibel.distanthorizons.api.interfaces.render.renderDef.AbstractDhApiRenderDefinition;
import com.seibel.distanthorizons.core.dataObjects.fullData.sources.FullDataSourceV2;
import com.seibel.distanthorizons.core.dataObjects.render.textures.BlockRenderRegistry;
import com.seibel.distanthorizons.core.dataObjects.transformers.FullDataToRenderDataTransformer;
import de.teutonstudio.dhdtcompat.BranchModels;
import de.teutonstudio.dhdtcompat.ClientOptions;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.IdentityHashMap;

@Mixin(value = FullDataToRenderDataTransformer.class, remap = false)
abstract class BranchVerticalBudgetMixin {
    @ModifyExpressionValue(method = "transformCompleteFullDataToColumnData", at = @At(value = "INVOKE", target =
            "Lcom/seibel/distanthorizons/api/enums/config/EDhApiVerticalQuality;calculateMaxNumberOfVerticalSlicesAtDetailLevel(B)I"))
    private static int dhdtcompat$keepTrunkBase(int nativeLimit,
            @Local(argsOnly = true) FullDataSourceV2 full,
            @Local(argsOnly = true) AbstractDhApiRenderDefinition definition) {
        if (nativeLimit >= 30 || full.isEmpty || !BlockRenderRegistry.modelsDrawnAtDetailLevel(full.getDataDetailLevel(), definition)
                || ClientOptions.detail() == ClientOptions.Detail.STANDARD) return nativeLimit;

        // DH's reducer drops model segments from the bottom. Reserve room for
        // taper steps of a branch type without increasing the quality globally.
        var radii = new IdentityHashMap<Block, Integer>();
        int deepestProfile = 0;
        for (int id = 0; id <= full.mapping.getMaxValidId(); id++) {
            var wrapper = full.mapping.getBlockStateWrapper(id);
            if (BranchModels.handles(wrapper) && wrapper.renderModel() && wrapper.getWrappedMcObject() instanceof BlockState state) {
                int mask = radii.merge(state.getBlock(), 1 << BranchModels.radius(wrapper), (first, second) -> first | second);
                deepestProfile = Math.max(deepestProfile, Integer.bitCount(mask));
            }
        }
        // Allow DH's usual terrain/foliage slices along with multiple models.
        return deepestProfile < 2 ? nativeLimit : Math.max(nativeLimit, Math.min(30, deepestProfile + 6));
    }
}
