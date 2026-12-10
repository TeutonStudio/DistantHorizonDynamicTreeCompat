package de.teutonstudio.dhdtcompat.mixin;

import com.seibel.distanthorizons.core.dataObjects.render.bufferBuilding.AdjacentColumnSets;
import com.seibel.distanthorizons.core.dataObjects.render.bufferBuilding.ColumnModel;
import com.seibel.distanthorizons.core.dataObjects.render.bufferBuilding.LodQuadBuilder;
import com.seibel.distanthorizons.core.dataObjects.render.columnViews.ColumnRenderView;
import com.seibel.distanthorizons.core.dataObjects.render.textures.BlockRenderSet;
import com.seibel.distanthorizons.core.enums.EDhDirection;
import com.seibel.distanthorizons.core.util.RenderDataPointUtil;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.IClientLevelWrapper;
import de.teutonstudio.dhdtcompat.BranchModels;
import de.teutonstudio.dhdtcompat.SpecialTreeModels;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ColumnModel.class, remap = false)
abstract class ColumnModelMixin {
    @Inject(method = "addModelQuadsToBuilder", at = @At("HEAD"), cancellable = true)
    private static void dhdtcompat$connectBranches(LodQuadBuilder builder, IClientLevelWrapper level, BlockRenderSet model,
            boolean textures, boolean quadColors, short x, short minY, short z, short height, int worldX, int worldZ,
            int color, byte material, byte sky, byte block, long above, long below, BlockRenderSet topModel,
            BlockRenderSet bottomModel, ColumnRenderView[] adjacent, AdjacentColumnSets neighborSets, boolean[] hidden,
            byte[] sideLights, CallbackInfo callback) {
        if (model instanceof BranchModels.ConnectedSet) return;
        boolean wood = BranchModels.handles(model.blockState) && model.modelQuads.length == 6;
        if (!wood && !SpecialTreeModels.connectedModel(model.blockState)) return;

        int maxY = minY + height;
        for (int y = maxY - 1; y >= minY; y--) {
            boolean topInRun = y + 1 < maxY;
            boolean bottomInRun = y > minY;
            long upper = topInRun ? dhdtcompat$neighborPoint(y + 1, color, sky, block, material) : above;
            long lower = bottomInRun ? dhdtcompat$neighborPoint(y - 1, color, sky, block, material) : below;
            BlockRenderSet upperModel = topInRun ? model : topModel;
            BlockRenderSet lowerModel = bottomInRun ? model : bottomModel;

            boolean touchesTop = RenderDataPointUtil.doesDataPointExist(upper) && RenderDataPointUtil.getYMin(upper) == y + 1;
            boolean touchesBottom = RenderDataPointUtil.doesDataPointExist(lower) && RenderDataPointUtil.getYMax(lower) == y;
            BlockRenderSet connected = wood
                    ? dhdtcompat$woodModel(model, y, lower, touchesTop ? upperModel : null,
                            touchesBottom, lowerModel, adjacent, neighborSets)
                    : SpecialTreeModels.connected(model, level, y, touchesTop ? upperModel : null,
                            touchesBottom ? lowerModel : null, adjacent, neighborSets);
            ColumnModel.addModelQuadsToBuilder(builder, level, connected, textures, quadColors, x, (short) y, z, (short) 1,
                    worldX, worldZ, color, material, sky, block, upper, lower, upperModel, lowerModel, adjacent,
                    neighborSets, hidden, sideLights);
        }
        callback.cancel();
    }

    @Unique
    private static BlockRenderSet dhdtcompat$woodModel(BlockRenderSet model, int y, long lower, BlockRenderSet upperModel,
            boolean touchesBottom, BlockRenderSet lowerModel, ColumnRenderView[] adjacent, AdjacentColumnSets neighborSets) {
        int up = BranchModels.upwardConnection(model.blockState, upperModel);
        int down = touchesBottom ? BranchModels.connection(model.blockState, lowerModel) : 0;
        int ownRadius = BranchModels.radius(model.blockState);
        if (touchesBottom && down == 0 && RenderDataPointUtil.getAlpha(lower) == 255 && !RenderDataPointUtil.isFluid(lower)
                && (lowerModel == null || lowerModel.blockState == null || lowerModel.blockState.isFaceFull(EDhDirection.UP))) {
            down = ownRadius;
        }
        long connections = BranchModels.withConnection(0, EDhDirection.UP, up);
        connections = BranchModels.withConnection(connections, EDhDirection.DOWN, down);
        if (ownRadius <= 8) {
            for (EDhDirection side : EDhDirection.CARDINAL_COMPASS) {
                var neighbor = SpecialTreeModels.neighbor(side, y, adjacent, neighborSets);
                int radius = BranchModels.connection(model.blockState, neighbor);
                connections = BranchModels.withConnection(connections, side, radius);
            }
        }
        return BranchModels.connected(model, connections);
    }

    @Unique
    private static long dhdtcompat$neighborPoint(int y, int color, byte sky, byte block, byte material) {
        return RenderDataPointUtil.createDataPoint(y + 1, y, color, sky, block, material);
    }
}
