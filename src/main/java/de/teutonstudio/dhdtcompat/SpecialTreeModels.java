package de.teutonstudio.dhdtcompat;

import com.dtteam.dynamictrees.api.network.RootConnections;
import com.dtteam.dynamictrees.api.network.RootConnections.ConnectionLevel;
import com.dtteam.dynamictrees.block.branch.BasicBranchBlock;
import com.dtteam.dynamictrees.block.branch.BasicRootsBlock;
import com.dtteam.dynamictrees.block.branch.BranchBlock;
import com.dtteam.dynamictrees.block.branch.SurfaceRootBlock;
import com.dtteam.dynamictrees.block.leaves.DynamicLeavesBlock;
import com.dtteam.dynamictrees.block.leaves.PalmLeavesProperties.DynamicPalmLeavesBlock;
import com.dtteam.dynamictrees.block.soil.SoilBlock;
import com.dtteam.dynamictrees.model.ModelHelper;
import com.dtteam.dynamictrees.model.modeldata.ModelConnections;
import com.seibel.distanthorizons.common.wrappers.block.BlockStateWrapper_neoforge;
import com.seibel.distanthorizons.core.dataObjects.render.bufferBuilding.AdjacentColumnSets;
import com.seibel.distanthorizons.core.dataObjects.render.columnViews.ColumnRenderView;
import com.seibel.distanthorizons.core.dataObjects.render.textures.BlockRenderRegistry;
import com.seibel.distanthorizons.core.dataObjects.render.textures.BlockRenderSet;
import com.seibel.distanthorizons.core.dataObjects.render.textures.DhBlockModelQuad;
import com.seibel.distanthorizons.core.enums.EDhDirection;
import com.seibel.distanthorizons.core.util.RenderDataPointUtil;
import com.seibel.distanthorizons.core.wrapperInterfaces.block.IBlockStateWrapper;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.IClientLevelWrapper;
import de.teutonstudio.dhdtcompat.mixin.ModelBakingAccess;
import de.teutonstudio.dhdtcompat.mixin.RenderAtlasAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Supplies the neighbour data required by native cactus and root models.
 * The models still come from Dynamic Trees and DH still bakes their textures.
 */
public final class SpecialTreeModels {
    private static final String MUSHROOM_CAP = "com.dtteam.dynamictreesplus.block.mushroom.DynamicCapBlock";
    private static final String MUSHROOM_CAP_CENTER = "com.dtteam.dynamictreesplus.block.mushroom.DynamicCapCenterBlock";
    private static final int MAX_MESHES = 4096;
    private static final int LEVEL_SHIFT = 30;

    private record Baking(BlockState state, ModelData data) {}
    private record Key(BlockRenderSet base, long connections) {}

    private static final class Cache {
        final Map<BlockState, DhBlockModelQuad[]> registrations = new ConcurrentHashMap<>();
        final Map<Key, BranchModels.ConnectedSet> meshes = new ConcurrentHashMap<>();
    }

    private static final ThreadLocal<Baking> BAKING = new ThreadLocal<>();
    private static volatile Cache cache = new Cache();

    private SpecialTreeModels() {}

    static void clear() {
        cache = new Cache();
    }

    public static boolean connectedModel(IBlockStateWrapper wrapper) {
        return ClientOptions.detail() != ClientOptions.Detail.STANDARD && connectedModel(BranchModels.state(wrapper));
    }

    private static boolean connectedModel(BlockState state) {
        if (state == null) return false;
        if (state.getBlock() instanceof BasicRootsBlock) {
            return state.getValue(BasicRootsBlock.LAYER) != BasicRootsBlock.Layer.COVERED;
        }
        return state.getBlock() instanceof SurfaceRootBlock || cactusOrigin(state) != null;
    }

    public static boolean requiresModel(IBlockStateWrapper wrapper) {
        if (ClientOptions.detail() == ClientOptions.Detail.STANDARD) return false;
        BlockState state = BranchModels.state(wrapper);
        if (state == null) return false;
        if (connectedModel(state)) return true;
        var block = state.getBlock();
        return block instanceof DynamicPalmLeavesBlock
                || block instanceof DynamicLeavesBlock && Boolean.TRUE.equals(property(state, "has_fruit"))
                || block.getClass().getName().equals(MUSHROOM_CAP) || mushroomCapCenter(state);
    }

    static boolean mushroomCapCenter(BlockState state) {
        return state != null && state.getBlock().getClass().getName().equals(MUSHROOM_CAP_CENTER);
    }

    private static Comparable<?> property(BlockState state, String name) {
        var property = state.getBlock().getStateDefinition().getProperty(name);
        return property == null ? null : state.getValue(property);
    }

    static Direction cactusOrigin(BlockState state) {
        if (state == null || !(state.getBlock() instanceof BranchBlock)
                || state.getBlock() instanceof BasicBranchBlock
                || state.getBlock().getStateDefinition().getProperty("type") == null) return null;
        return property(state, "origin") instanceof Direction direction ? direction : null;
    }

    static boolean cactusConnects(Direction ownOrigin, Direction otherOrigin, Direction towardsOther) {
        return ownOrigin == towardsOther || otherOrigin == towardsOther.getOpposite();
    }

    public static ModelData modelData(BlockState state) {
        Baking current = BAKING.get();
        return current != null && current.state() == state ? current.data() : null;
    }

    public static DhBlockModelQuad[] registration(BlockStateWrapper_neoforge wrapper) {
        BlockState state = BranchModels.state(wrapper);
        if (ClientOptions.detail() == ClientOptions.Detail.STANDARD || !connectedModel(state)) return null;
        return cache.registrations.computeIfAbsent(state, ignored -> {
            long connections = 0;
            if (state.getBlock() instanceof SurfaceRootBlock root && Boolean.FALSE.equals(property(state, "grounded"))) {
                // A suspended root only has geometry once a higher neighbour is known.
                // Register one representative model so DH will ask us for its real connections.
                connections = withRootConnection(0, EDhDirection.NORTH, root.getRadius(state), ConnectionLevel.HIGH);
            }
            return bake(wrapper, state, connections);
        });
    }

    public static BlockRenderSet connected(BlockRenderSet base, IClientLevelWrapper level, int y,
            BlockRenderSet above, BlockRenderSet below, ColumnRenderView[] adjacent, AdjacentColumnSets neighborSets) {
        BlockState state = BranchModels.state(base.blockState);
        BlockState top = state(above);
        BlockState bottom = state(below);
        long connections;
        if (state.getBlock() instanceof SurfaceRootBlock root) {
            connections = surfaceConnections(root, state, top, y, adjacent, neighborSets);
        } else {
            connections = BranchModels.withConnection(0, EDhDirection.UP, branchConnection(state, top, Direction.UP));
            connections = BranchModels.withConnection(connections, EDhDirection.DOWN, branchConnection(state, bottom, Direction.DOWN));
            for (EDhDirection side : EDhDirection.CARDINAL_COMPASS) {
                int radius = branchConnection(state, state(neighbor(side, y, adjacent, neighborSets)), direction(side));
                connections = BranchModels.withConnection(connections, side, radius);
            }
        }

        var key = new Key(base, connections);
        var meshes = cache.meshes;
        var existing = meshes.get(key);
        if (existing != null) return existing;
        if (meshes.size() >= MAX_MESHES) return renderSet(key, state, level);
        return meshes.computeIfAbsent(key, k -> renderSet(k, state, level));
    }

    private static int branchConnection(BlockState state, BlockState neighbor, Direction side) {
        if (neighbor == null) return 0;
        var ownBranch = (BranchBlock) state.getBlock();
        Direction origin = cactusOrigin(state);
        if (origin != null) {
            if (neighbor.getBlock() == ownBranch && cactusConnects(origin, cactusOrigin(neighbor), side)) {
                return Math.min(ownBranch.getRadius(state), ownBranch.getRadius(neighbor));
            }
            return side == Direction.DOWN && origin == side && neighbor.getBlock() instanceof SoilBlock
                    ? ownBranch.getRadius(state) : 0;
        }
        if (neighbor.getBlock() instanceof BranchBlock branch && ownBranch.getFamily() == branch.getFamily()) {
            return Math.min(ownBranch.getRadius(state), branch.getRadius(neighbor));
        }
        return 0;
    }

    private static long surfaceConnections(SurfaceRootBlock root, BlockState state, BlockState above, int y,
            ColumnRenderView[] adjacent, AdjacentColumnSets sets) {
        long connections = 0;
        for (EDhDirection side : EDhDirection.CARDINAL_COMPASS) {
            BlockState beside = state(neighbor(side, y, adjacent, sets));
            if (beside != null && beside.getBlock() instanceof BranchBlock branch && branch.getRadius(beside) >= 8) {
                connections = withRootConnection(connections, side, Math.min(8, root.getRadius(state)), ConnectionLevel.MID);
                continue;
            }
            ConnectionLevel height = ConnectionLevel.MID;
            if (open(above) && beside != null && beside.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) {
                height = ConnectionLevel.HIGH;
            } else if (open(beside)) {
                height = ConnectionLevel.LOW;
            }
            if (height != ConnectionLevel.MID) beside = state(neighbor(side, y + height.getYOffset(), adjacent, sets));
            if (beside != null && beside.getBlock() instanceof SurfaceRootBlock otherRoot) {
                int radius = Math.min(root.getRadius(state), otherRoot.getRadius(beside));
                connections = withRootConnection(connections, side, radius, height);
            }
        }
        return connections;
    }

    private static boolean open(BlockState state) {
        return state == null || state.isAir() || state.is(Blocks.WATER);
    }

    public static BlockRenderSet neighbor(EDhDirection side, int y, ColumnRenderView[] adjacent, AdjacentColumnSets sets) {
        ColumnRenderView column = adjacent[side.compassIndex];
        for (int i = 0; i < column.size; i++) {
            long point = column.get(i);
            if (!RenderDataPointUtil.doesDataPointExist(point) || RenderDataPointUtil.getYMax(point) <= y) break;
            if (RenderDataPointUtil.getYMin(point) <= y) return sets.getDataPointRenderSet(side, i);
        }
        return null;
    }

    private static BlockState state(BlockRenderSet set) {
        return set == null ? null : BranchModels.state(set.blockState);
    }

    static long withRootConnection(long connections, EDhDirection side, int radius, ConnectionLevel height) {
        return BranchModels.withConnection(connections, side, radius)
                | ((long) height.ordinal() << (LEVEL_SHIFT + 2 * side.compassIndex));
    }

    static ConnectionLevel rootHeight(long connections, EDhDirection side) {
        return ConnectionLevel.values()[(int) (connections >>> (LEVEL_SHIFT + 2 * side.compassIndex) & 3)];
    }

    private static Direction direction(EDhDirection side) {
        return Direction.from3DDataValue(side.faceIndex);
    }

    private static DhBlockModelQuad[] bake(BlockStateWrapper_neoforge wrapper, BlockState state, long connections) {
        ModelData data;
        if (state.getBlock() instanceof SurfaceRootBlock) {
            var root = new RootConnections();
            for (EDhDirection face : EDhDirection.CARDINAL_COMPASS) {
                root.setRadius(direction(face), BranchModels.connection(connections, face));
                root.setConnectionLevel(direction(face), rootHeight(connections, face));
            }
            data = ModelData.builder().with(ModelHelper.ROOT_CONNECTIONS_PROPERTY, root).build();
        } else {
            var branch = (BranchBlock) state.getBlock();
            var shape = new ModelConnections().setFamily(branch);
            for (EDhDirection face : EDhDirection.ALL) {
                shape.setRadius(direction(face), BranchModels.connection(connections, face));
            }
            data = shape.toModelData();
        }
        Baking previous = BAKING.get();
        BAKING.set(new Baking(state, data));
        try {
            return ModelBakingAccess.dhdtcompat$bakeModel(wrapper);
        } finally {
            if (previous == null) BAKING.remove();
            else BAKING.set(previous);
        }
    }

    private static BranchModels.ConnectedSet renderSet(Key key, BlockState state, IClientLevelWrapper level) {
        BlockRenderSet base = key.base();
        var quads = bake((BlockStateWrapper_neoforge) base.blockState, state, key.connections());
        var tiles = new short[quads.length];
        var colors = new int[quads.length];
        var atlas = (RenderAtlasAccess) BlockRenderRegistry.INSTANCE;
        boolean usesBiomeColor = level.getBlockNeedsPostTinting(base.blockState);
        for (int i = 0; i < quads.length; i++) {
            int color = BlockRenderRegistry.calculateAverageVisibleColor(quads[i].texture);
            tiles[i] = atlas.dhdtcompat$tile(quads[i].texture, color);
            colors[i] = base.blockState.allowApiColorOverride() || usesBiomeColor && quads[i].tinted ? 0 : color;
        }
        return new BranchModels.ConnectedSet(base, quads, tiles, colors);
    }
}
