package de.teutonstudio.dhdtcompat.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.seibel.distanthorizons.common.wrappers.block.QuadWrapper_neoforge;
import de.teutonstudio.dhdtcompat.SpecialTreeModels;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

@Mixin(value = QuadWrapper_neoforge.class, remap = false)
abstract class TreeModelDataMixin {
    @WrapOperation(method = "getQuadsForDirection(Lnet/minecraft/world/level/block/state/BlockState;"
            + "Lcom/seibel/distanthorizons/core/enums/EDhDirection;Ljava/util/Set;)Ljava/util/List;",
            at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/resources/model/BakedModel;getQuads(Lnet/minecraft/world/level/block/state/BlockState;"
                    + "Lnet/minecraft/core/Direction;Lnet/minecraft/util/RandomSource;)Ljava/util/List;"))
    private static List<BakedQuad> dhdtcompat$connectedQuads(BakedModel model, BlockState state, Direction side,
            RandomSource random, Operation<List<BakedQuad>> original) {
        var data = SpecialTreeModels.modelData(state);
        if (data == null) return original.call(model, state, side, random);

        var quads = new LinkedHashSet<BakedQuad>();
        for (var layer : model.getRenderTypes(state, random, data)) {
            quads.addAll(model.getQuads(state, side, random, data, layer));
        }
        return new ArrayList<>(quads);
    }
}
