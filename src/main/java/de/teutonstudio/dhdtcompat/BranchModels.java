package de.teutonstudio.dhdtcompat;

import com.dtteam.dynamictrees.api.treedata.TreePart;
import com.dtteam.dynamictrees.block.branch.BasicBranchBlock;
import com.dtteam.dynamictrees.block.branch.BranchBlock;
import com.seibel.distanthorizons.core.dataObjects.render.textures.BlockFaceTexture;
import com.seibel.distanthorizons.core.dataObjects.render.textures.BlockRenderSet;
import com.seibel.distanthorizons.core.dataObjects.render.textures.DhBlockModelQuad;
import com.seibel.distanthorizons.core.enums.EDhDirection;
import com.seibel.distanthorizons.core.wrapperInterfaces.block.IBlockStateWrapper;
import de.teutonstudio.dhdtcompat.ProjectedBarkQuad.Projection;
import de.teutonstudio.dhdtcompat.mixin.BranchTextureAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

public final class BranchModels {
    private static final int MAX_MESH_CACHE = 8192;
    private static final EDhDirection[] POSITIVE_AXES = {EDhDirection.EAST, EDhDirection.UP, EDhDirection.SOUTH};
    private static final float[] U = {0, 1, 1, 0};
    private static final float[] V = {1, 1, 0, 0};

    private record MeshKey(BlockRenderSet base, long connections) {}
    private record TrunkKey(BlockRenderSet base, int height, int bottomRadius, int topRadius,
                            boolean bottomOpen, boolean topOpen) {}

    private static final class Cache {
        final Map<BlockState, Material> materials = new ConcurrentHashMap<>();
        final Map<MeshKey, ConnectedSet> meshes = new ConcurrentHashMap<>();
        final Map<TrunkKey, ConnectedSet> trunks = new ConcurrentHashMap<>();
    }

    public record Material(BlockFaceTexture bark, BlockFaceTexture rings, DhBlockModelQuad[] registration) {}

    public static final class ConnectedSet extends BlockRenderSet {
        ConnectedSet(BlockRenderSet base, DhBlockModelQuad[] quads, short[] tiles, int[] colors) {
            super(base.faceTileIds, base.faceColors, quads, tiles, colors, base.blockState);
        }
    }

    private static volatile Cache cache = new Cache();

    private BranchModels() {}

    public static void clear() {
        cache = new Cache();
        SpecialTreeModels.clear();
    }

    static BlockState state(IBlockStateWrapper wrapper) {
        return wrapper != null && wrapper.getWrappedMcObject() instanceof BlockState state ? state : null;
    }

    public static boolean handles(IBlockStateWrapper wrapper) {
        BlockState state = state(wrapper);
        return state != null && state.getBlock() instanceof BasicBranchBlock
                && ClientOptions.detail() != ClientOptions.Detail.STANDARD;
    }

    private static int radius(BlockState state) {
        return Math.clamp(((BasicBranchBlock) state.getBlock()).getRadius(state), 1, 24);
    }

    public static int connection(IBlockStateWrapper own, BlockRenderSet neighbor) {
        BlockState first = state(own);
        BlockState second = state(neighbor == null ? null : neighbor.blockState);
        if (second == null || !(second.getBlock() instanceof BranchBlock branch)
                || ((BasicBranchBlock) first.getBlock()).getFamily() != branch.getFamily()) return 0;
        return Math.min(radius(first), branch.getRadius(second));
    }

    public static int upwardConnection(IBlockStateWrapper own, BlockRenderSet above) {
        BlockState cap = state(above == null ? null : above.blockState);
        if (SpecialTreeModels.mushroomCapCenter(cap) && cap.getBlock() instanceof TreePart part
                && part.getFamily(cap, EmptyBlockGetter.INSTANCE, BlockPos.ZERO)
                        == ((BasicBranchBlock) state(own).getBlock()).getFamily()) {
            return radius(own);
        }
        return connection(own, above);
    }

    public static int radius(IBlockStateWrapper wrapper) {
        return radius(state(wrapper));
    }

    public static Material material(IBlockStateWrapper wrapper, Function<TextureAtlasSprite, BlockFaceTexture> bake) {
        if (!handles(wrapper)) return null;
        return cache.materials.computeIfAbsent(state(wrapper), state -> buildMaterial(state, bake));
    }

    private static Material buildMaterial(BlockState state, Function<TextureAtlasSprite, BlockFaceTexture> bake) {
        var models = Minecraft.getInstance().getBlockRenderer();
        var model = models.getBlockModel(state);
        var family = ((BasicBranchBlock) state.getBlock()).getFamily();
        TextureAtlasSprite bark = model.getParticleIcon();
        TextureAtlasSprite rings = model instanceof BranchTextureAccess access ? access.dhdtcompat$rings() : null;

        if (missing(bark) || missing(rings)) {
            Block primitive = family.getStrippedBranch().filter(block -> block == state.getBlock())
                    .flatMap(block -> family.getPrimitiveStrippedLog()).or(family::getPrimitiveLog).orElse(null);
            if (primitive != null) {
                var logModel = models.getBlockModel(primitive.defaultBlockState());
                if (missing(bark)) bark = logModel.getParticleIcon();
                if (missing(rings)) {
                    var top = logModel.getQuads(primitive.defaultBlockState(), Direction.UP, RandomSource.create(0));
                    if (!top.isEmpty()) rings = top.getFirst().getSprite();
                }
            }
        }
        int mapColor = state.getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).col;
        if (mapColor == 0) mapColor = net.minecraft.world.level.material.MapColor.WOOD.col;
        var barkTexture = missing(bark) ? BlockFaceTexture.createSolidColor(0xff000000 | mapColor) : bake.apply(bark);
        var ringTexture = missing(rings) ? barkTexture : bake.apply(rings);

        // These quads register both atlas materials and provide a conservative model
        // wherever DH has no adjacent render data. Connected geometry reuses the slots.
        var registration = new DhBlockModelQuad[6];
        for (EDhDirection face : EDhDirection.ALL) {
            boolean end = face == EDhDirection.UP || face == EDhDirection.DOWN;
            registration[face.faceIndex] = quad(loop(face, radius(state), false),
                    end ? ringTexture : barkTexture, face, end ? null : barkProjection(1, face));
        }
        return new Material(barkTexture, ringTexture, registration);
    }

    private static boolean missing(TextureAtlasSprite sprite) {
        return sprite == null || sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation());
    }

    public static long withConnection(long connections, EDhDirection side, int radius) {
        return connections | ((long) radius << (side.faceIndex * 5));
    }

    public static int connection(long connections, EDhDirection side) {
        return (int) (connections >>> (side.faceIndex * 5) & 31);
    }

    public static ConnectedSet connected(BlockRenderSet base, long connections) {
        if (base.modelQuads.length != 6) return null;
        var meshes = cache.meshes;
        var key = new MeshKey(base, connections);
        if (meshes.size() >= MAX_MESH_CACHE) {
            var existing = meshes.get(key);
            return existing != null ? existing : buildModel(key);
        }
        return meshes.computeIfAbsent(key, BranchModels::buildModel);
    }

    public static boolean sameWood(BlockRenderSet first, BlockRenderSet other) {
        if (other == null || other.modelQuads.length != 6 || other.blockState == null
                || other.blockState.isWaterlogged()) return false;
        BlockState otherState = state(other.blockState);
        int barkSlot = EDhDirection.NORTH.faceIndex;
        return otherState != null && state(first.blockState).getBlock() == otherState.getBlock()
                && first.modelQuadTileIds[barkSlot] == other.modelQuadTileIds[barkSlot]
                && first.modelQuadColors[barkSlot] == other.modelQuadColors[barkSlot];
    }

    public static ConnectedSet trunk(BlockRenderSet base, int height, int bottomRadius, int topRadius,
            boolean bottomOpen, boolean topOpen) {
        var key = new TrunkKey(base, height, bottomRadius, topRadius, bottomOpen, topOpen);
        var trunks = cache.trunks;
        if (trunks.size() >= MAX_MESH_CACHE / 4) {
            var existing = trunks.get(key);
            return existing != null ? existing : buildTrunk(key);
        }
        return trunks.computeIfAbsent(key, BranchModels::buildTrunk);
    }

    private static ConnectedSet buildTrunk(TrunkKey key) {
        BlockRenderSet base = key.base();
        var faces = new ArrayList<DhBlockModelQuad>(6);
        var slots = new ArrayList<Integer>(6);
        int bark = EDhDirection.NORTH.faceIndex;
        var bottom = loop(EDhDirection.UP, key.bottomRadius(), true);
        float bottomY = key.bottomOpen() ? TrunkProfile.endInset(key.bottomRadius()) : 0f;
        for (var corner : bottom) corner[1] = bottomY;
        var top = loop(EDhDirection.UP, key.topRadius(), true);
        float topY = key.height() - (key.topOpen() ? TrunkProfile.endInset(key.topRadius()) : 0f);
        for (var corner : top) corner[1] = topY;
        sleeve(faces, slots, base, bottom, top, bark, EDhDirection.UP);
        int end = (key.bottomOpen() || key.topOpen()) && ClientOptions.detail() == ClientOptions.Detail.DETAILED
                ? EDhDirection.UP.faceIndex : bark;
        if (key.bottomOpen()) {
            add(faces, slots, base, new float[][] { bottom[3], bottom[2], bottom[1], bottom[0] },
                    end, EDhDirection.DOWN, end == bark ? faceProjection(EDhDirection.DOWN) : null);
        }
        if (key.topOpen()) {
            add(faces, slots, base, top, end, EDhDirection.UP, end == bark ? faceProjection(EDhDirection.UP) : null);
        }
        return renderSet(base, faces, slots);
    }

    private static ConnectedSet buildModel(MeshKey key) {
        BlockRenderSet base = key.base();
        int radius = radius(base.blockState);
        boolean detailed = ClientOptions.detail() == ClientOptions.Detail.DETAILED;
        var faces = new ArrayList<DhBlockModelQuad>(24);
        var slots = new ArrayList<Integer>(24);
        int barkSlot = EDhDirection.NORTH.faceIndex;
        int ringSlot = EDhDirection.UP.faceIndex;
        int branchAxis = branchAxis(key.connections());
        EDhDirection terminal = detailed ? terminalFace(key.connections()) : null;
        for (EDhDirection face : EDhDirection.ALL) {
            int join = connection(key.connections(), face);
            float[][] core = loop(face, radius, false);
            if (join == 0) {
                boolean rings = face == terminal;
                Projection projection = rings ? null : coreBarkProjection(key.connections(), branchAxis, face);
                add(faces, slots, base, core, rings ? ringSlot : barkSlot, face, projection);
            } else {
                float[][] boundary = loop(face, join, true);
                if (!detailed && join != radius) {
                    // A shorter square shoulder keeps the matching face radius
                    // while preserving the deliberately simpler branch profile.
                    float[][] shoulder = loop(face, join, false);
                    int axis = axis(face);
                    for (int corner = 0; corner < 4; corner++) shoulder[corner][axis] = core[corner][axis];
                    sleeve(faces, slots, base, core, shoulder, barkSlot, face);
                    core = shoulder;
                }
                sleeve(faces, slots, base, core, boundary, barkSlot, face);
            }
        }
        return renderSet(base, faces, slots);
    }

    private static ConnectedSet renderSet(BlockRenderSet base, ArrayList<DhBlockModelQuad> faces, ArrayList<Integer> slots) {
        var tiles = new short[faces.size()];
        var colors = new int[faces.size()];
        for (int i = 0; i < faces.size(); i++) {
            tiles[i] = base.modelQuadTileIds[slots.get(i)];
            colors[i] = base.modelQuadColors[slots.get(i)];
        }
        return new ConnectedSet(base, faces.toArray(DhBlockModelQuad[]::new), tiles, colors);
    }

    private static void sleeve(ArrayList<DhBlockModelQuad> faces, ArrayList<Integer> slots,
            BlockRenderSet base, float[][] start, float[][] end, int barkSlot, EDhDirection along) {
        for (int i = 0; i < 4; i++) {
            int next = (i + 1) % 4;
            if (java.util.Arrays.equals(start[i], end[i]) && java.util.Arrays.equals(start[next], end[next])) continue;
            var projection = sleeveProjection(start[i], start[next], end[i], along);
            add(faces, slots, base, new float[][] {start[i], start[next], end[next], end[i]}, barkSlot, null, projection);
        }
    }

    private static void add(ArrayList<DhBlockModelQuad> faces, ArrayList<Integer> slots,
            BlockRenderSet base, float[][] points, int slot, EDhDirection shade, Projection projection) {
        faces.add(quad(points, base.modelQuads[slot].texture, shade, projection));
        slots.add(slot);
    }

    static int branchAxis(long connections) {
        int vertical = axisStrength(connections, EDhDirection.UP);
        int eastWest = axisStrength(connections, EDhDirection.EAST);
        int northSouth = axisStrength(connections, EDhDirection.SOUTH);
        if (vertical >= eastWest && vertical >= northSouth) return 1;
        return eastWest >= northSouth ? 0 : 2;
    }

    private static int axisStrength(long connections, EDhDirection side) {
        int first = connection(connections, side);
        int opposite = connection(connections, side.opposite());
        return 2 * Math.max(first, opposite) + (first > 0 && opposite > 0 ? 1 : 0);
    }

    static EDhDirection terminalFace(long connections) {
        EDhDirection attached = null;
        for (EDhDirection direction : EDhDirection.ALL) {
            if (connection(connections, direction) == 0) continue;
            if (attached != null) return null;
            attached = direction;
        }
        return attached == null ? null : attached.opposite();
    }

    static Projection coreBarkProjection(long connections, int branchAxis, EDhDirection face) {
        int normal = axis(face);
        if (normal != branchAxis) return barkProjection(branchAxis, face);
        int first = (normal + 1) % 3;
        int second = (normal + 2) % 3;
        int firstStrength = axisStrength(connections, POSITIVE_AXES[first]);
        int secondStrength = axisStrength(connections, POSITIVE_AXES[second]);
        if (firstStrength == 0 && secondStrength == 0) return faceProjection(face);
        return barkProjection(firstStrength >= secondStrength ? first : second, face);
    }

    static Projection sleeveProjection(float[] first, float[] second, float[] end, EDhDirection along) {
        int length = axis(along);
        if (first[length] == end[length]) return faceProjection(along);
        int width = (length + 1) % 3;
        if (first[width] == second[width]) width = (length + 2) % 3;
        int normal = 3 - length - width;
        return new Projection(width, length, flipBark(normal, first[normal] > .5f), true);
    }

    private static Projection barkProjection(int along, EDhDirection face) {
        int normal = axis(face);
        return new Projection(3 - normal - along, along, flipBark(normal, positive(face)), true);
    }

    private static Projection faceProjection(EDhDirection face) {
        int normal = axis(face);
        int width = normal == 0 ? 2 : 0;
        return new Projection(width, 3 - normal - width, flipBark(normal, positive(face)), false);
    }

    private static boolean flipBark(int normal, boolean positive) {
        return normal == 2 && !positive || normal == 0 && positive;
    }

    private static int axis(EDhDirection face) {
        return switch (face) {
            case EAST, WEST -> 0;
            case UP, DOWN -> 1;
            case NORTH, SOUTH -> 2;
            default -> throw new IllegalArgumentException(face.name());
        };
    }

    static float[][] loop(EDhDirection side, int radius, boolean boundary) {
        int axis = axis(side);
        boolean positive = positive(side);
        int u = (axis + (positive ? 1 : 2)) % 3;
        int v = (axis + (positive ? 2 : 1)) % 3;
        float[][] points = new float[4][3];
        for (int i = 0; i < points.length; i++) {
            points[i][axis] = boundary ? (positive ? 1 : 0)
                    : coordinate(axis == 1 && radius >= 8 ? 7 : radius, positive);
            points[i][u] = coordinate(u == 1 ? Math.min(radius, 7) : radius, i == 1 || i == 2);
            points[i][v] = coordinate(v == 1 ? Math.min(radius, 7) : radius, i >= 2);
        }
        return points;
    }

    private static boolean positive(EDhDirection side) {
        return side == EDhDirection.EAST || side == EDhDirection.UP || side == EDhDirection.SOUTH;
    }

    private static float coordinate(int radius, boolean positive) {
        return .5f + (positive ? radius : -radius) / 16f;
    }

    private static DhBlockModelQuad quad(float[][] points, BlockFaceTexture texture, EDhDirection shade,
            Projection projection) {
        float[][] position = new float[3][4];
        for (int i = 0; i < 4; i++) {
            position[0][i] = points[i][0];
            position[1][i] = points[i][1];
            position[2][i] = points[i][2];
        }
        if (projection != null) return new ProjectedBarkQuad(position, texture, shade, projection);
        return new DhBlockModelQuad(position[0], position[1], position[2], U, V, texture, null, false, shade, true);
    }
}
