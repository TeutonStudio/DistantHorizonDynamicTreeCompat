package de.teutonstudio.dhdtcompat.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import com.seibel.distanthorizons.api.enums.rendering.EDhApiDebugRendering;
import com.seibel.distanthorizons.core.config.Config;
import com.seibel.distanthorizons.core.dataObjects.render.ColumnRenderSource;
import com.seibel.distanthorizons.core.dataObjects.render.bufferBuilding.AdjacentColumnSets;
import com.seibel.distanthorizons.core.dataObjects.render.bufferBuilding.ColumnRenderBufferBuilder;
import com.seibel.distanthorizons.core.dataObjects.render.bufferBuilding.LodQuadBuilder;
import com.seibel.distanthorizons.core.dataObjects.render.columnViews.ColumnRenderView;
import com.seibel.distanthorizons.core.dataObjects.render.textures.BlockRenderSet;
import com.seibel.distanthorizons.core.enums.EDhDirection;
import com.seibel.distanthorizons.core.util.RenderDataPointUtil;
import com.seibel.distanthorizons.core.util.objects.pooling.PhantomArrayList.PhantomArrayListCheckout;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.IClientLevelWrapper;
import de.teutonstudio.dhdtcompat.BranchModels;
import de.teutonstudio.dhdtcompat.ClientOptions;
import de.teutonstudio.dhdtcompat.TrunkProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;

@Mixin(value = ColumnRenderBufferBuilder.class, remap = false)
abstract class TrunkColumnMixin {
    @Shadow
    static BlockRenderSet getDataPointRenderSet(BlockRenderSet[] sets, ColumnRenderSource source, int x, int z, int index) {
        throw new AssertionError();
    }

    @WrapOperation(method = "makeLodRenderData", at = @At(value = "INVOKE", target =
            "Lcom/seibel/distanthorizons/core/dataObjects/render/bufferBuilding/ColumnRenderBufferBuilder;addRenderDataPointToBuilder("
                    + "Lcom/seibel/distanthorizons/core/wrapperInterfaces/world/IClientLevelWrapper;"
                    + "Lcom/seibel/distanthorizons/core/util/objects/pooling/PhantomArrayList/PhantomArrayListCheckout;JJJ"
                    + "[Lcom/seibel/distanthorizons/core/dataObjects/render/columnViews/ColumnRenderView;[Z[S[I[I[Z[BBIIII"
                    + "Lcom/seibel/distanthorizons/core/dataObjects/render/bufferBuilding/LodQuadBuilder;S"
                    + "Lcom/seibel/distanthorizons/core/dataObjects/render/textures/BlockRenderSet;Z"
                    + "Lcom/seibel/distanthorizons/core/dataObjects/render/textures/BlockRenderSet;"
                    + "Lcom/seibel/distanthorizons/core/dataObjects/render/textures/BlockRenderSet;"
                    + "Lcom/seibel/distanthorizons/core/dataObjects/render/bufferBuilding/AdjacentColumnSets;)V"))
    private static void dhdtcompat$combineTrunk(IClientLevelWrapper level, PhantomArrayListCheckout checkout,
            long data, long above, long below, ColumnRenderView[] adjacent, boolean[] sameDetail,
            short[] faceTiles, int[] faceColors, int[] adjustedColors, boolean[] hidden, byte[] sideLights,
            byte detail, int x, int z, int sectionX, int sectionZ, LodQuadBuilder builder, short drops,
            BlockRenderSet model, boolean textures, BlockRenderSet topModel, BlockRenderSet bottomModel,
            AdjacentColumnSets adjacentSets, Operation<Void> original,
            @Local(argsOnly = true) ColumnRenderSource source, @Local(name = "columnRenderData") ColumnRenderView column,
            @Local(name = "setsByPaletteIndex") BlockRenderSet[] sets, @Local(name = "i") int index,
            @Share("dhdtcompat$trunkEnd") LocalIntRef skipUntil) {
        if (index == 0) skipUntil.set(0);
        if (index < skipUntil.get()) return;

        if (detail == 0 && model != null && model.modelQuads.length == 6 && BranchModels.handles(model.blockState)
                && !model.blockState.isWaterlogged() && RenderDataPointUtil.getAlpha(data) == 255
                && (RenderDataPointUtil.getYMax(data) - RenderDataPointUtil.getYMin(data) >= 3
                        || dhdtcompat$valid(below) && RenderDataPointUtil.getYMax(below) == RenderDataPointUtil.getYMin(data)
                                && dhdtcompat$sameAppearance(data, below) && BranchModels.sameWood(model, bottomModel))
                && Config.Client.Advanced.Debugging.debugRenderingColors.get() == EDhApiDebugRendering.OFF) {
            int top = RenderDataPointUtil.getYMax(data);
            int topRadius = dhdtcompat$valid(above) && RenderDataPointUtil.getYMin(above) == top
                    ? BranchModels.upwardConnection(model.blockState, topModel) : 0;
            boolean topOpen = topRadius == 0;
            if (topOpen) topRadius = BranchModels.radius(model.blockState);
            int tolerance = ClientOptions.detail() == ClientOptions.Detail.SIMPLE ? 3 : 2;
            var segments = new ArrayList<TrunkProfile.Segment>(8);
            int bottom = top;

            for (int end = index; end < Math.min(column.size, index + 16); end++) {
                long point = column.get(end);
                if (!dhdtcompat$valid(point) || RenderDataPointUtil.getYMax(point) != bottom
                        || !dhdtcompat$sameAppearance(data, point)) break;
                BlockRenderSet set = getDataPointRenderSet(sets, source, x, z, end);
                if (!BranchModels.sameWood(model, set)) break;
                bottom = RenderDataPointUtil.getYMin(point);
                int radius = BranchModels.radius(set.blockState);
                segments.add(new TrunkProfile.Segment(bottom, RenderDataPointUtil.getYMax(point), radius));
                if (top - bottom >= 16) break;
            }

            for (int length = segments.size(); length > 0; length--) {
                bottom = segments.getLast().bottom();
                int duration = top - bottom;
                if (duration < 3) break;
                int next = index + length;
                long lower = next < column.size ? column.get(next) : 0L;
                BlockRenderSet lowerModel = next < column.size ? getDataPointRenderSet(sets, source, x, z, next) : null;
                int bottomRadius = 0;
                if (dhdtcompat$valid(lower) && RenderDataPointUtil.getYMax(lower) == bottom) {
                    BlockRenderSet last = getDataPointRenderSet(sets, source, x, z, next - 1);
                    bottomRadius = BranchModels.connection(last.blockState, lowerModel);
                    if (bottomRadius == 0 && dhdtcompat$supportsTrunk(lower, lowerModel)) {
                        bottomRadius = segments.getLast().radius();
                    }
                }
                boolean bottomOpen = bottomRadius == 0;
                if (bottomOpen) bottomRadius = segments.getLast().radius();
                if (TrunkProfile.fits(segments, bottomRadius, topRadius, bottomOpen, topOpen, tolerance)
                        && !dhdtcompat$hasSideBranch(model, adjacent, adjacentSets, bottom, top)) {
                    model = BranchModels.trunk(model, duration, bottomRadius, topRadius, bottomOpen, topOpen);
                    data = RenderDataPointUtil.createDataPoint(bottom + 1, bottom, RenderDataPointUtil.getColor(data),
                            RenderDataPointUtil.getLightSky(data), RenderDataPointUtil.getLightBlock(data),
                            RenderDataPointUtil.getBlockMaterialId(data));
                    below = lower;
                    bottomModel = lowerModel;
                    skipUntil.set(next);
                    break;
                }
                segments.removeLast();
            }
        }

        original.call(level, checkout, data, above, below, adjacent, sameDetail, faceTiles, faceColors,
                adjustedColors, hidden, sideLights, detail, x, z, sectionX, sectionZ, builder, drops,
                model, textures, topModel, bottomModel, adjacentSets);
    }

    @Unique
    private static boolean dhdtcompat$hasSideBranch(BlockRenderSet model, ColumnRenderView[] adjacent,
            AdjacentColumnSets sets, int bottom, int top) {
        for (var side : EDhDirection.CARDINAL_COMPASS) {
            var column = adjacent[side.compassIndex];
            for (int i = 0; i < column.size; i++) {
                long point = column.get(i);
                if (!dhdtcompat$valid(point) || RenderDataPointUtil.getYMax(point) <= bottom) break;
                if (RenderDataPointUtil.getYMin(point) < top
                        && BranchModels.connection(model.blockState, sets.getDataPointRenderSet(side, i)) != 0) return true;
            }
        }
        return false;
    }

    @Unique
    private static boolean dhdtcompat$valid(long point) {
        return RenderDataPointUtil.doesDataPointExist(point) && !RenderDataPointUtil.hasZeroHeight(point);
    }

    @Unique
    private static boolean dhdtcompat$sameAppearance(long first, long second) {
        return RenderDataPointUtil.getColor(first) == RenderDataPointUtil.getColor(second)
                && RenderDataPointUtil.getLightSky(first) == RenderDataPointUtil.getLightSky(second)
                && RenderDataPointUtil.getLightBlock(first) == RenderDataPointUtil.getLightBlock(second)
                && RenderDataPointUtil.getBlockMaterialId(first) == RenderDataPointUtil.getBlockMaterialId(second);
    }

    @Unique
    private static boolean dhdtcompat$supportsTrunk(long point, BlockRenderSet set) {
        return RenderDataPointUtil.getAlpha(point) == 255 && !RenderDataPointUtil.isFluid(point)
                && (set == null || set.blockState == null || set.blockState.isFaceFull(EDhDirection.UP));
    }
}
