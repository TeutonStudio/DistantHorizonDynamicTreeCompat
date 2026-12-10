package de.teutonstudio.dhdtcompat;

import com.dtteam.dynamictrees.api.network.RootConnections.ConnectionLevel;
import com.seibel.distanthorizons.core.dataObjects.render.textures.BlockFaceTexture;
import com.seibel.distanthorizons.core.dataObjects.render.textures.BlockRenderSet;
import com.seibel.distanthorizons.core.dataObjects.render.textures.DhBlockModelQuad;
import com.seibel.distanthorizons.core.enums.EDhDirection;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BranchModelsTest {
    @Test
    void cactusArmsConnectOnlyInARecordedGrowthDirection() {
        assertTrue(SpecialTreeModels.cactusConnects(Direction.DOWN, Direction.WEST, Direction.EAST));
        assertTrue(SpecialTreeModels.cactusConnects(Direction.EAST, Direction.DOWN, Direction.EAST));
        assertFalse(SpecialTreeModels.cactusConnects(Direction.DOWN, Direction.DOWN, Direction.EAST));
    }

    @Test
    void surfaceRootsKeepTheirOwnRadiusAndHeightOnEachSide() {
        long connections = SpecialTreeModels.withRootConnection(0, EDhDirection.WEST, 3, ConnectionLevel.HIGH);
        connections = SpecialTreeModels.withRootConnection(connections, EDhDirection.NORTH, 2, ConnectionLevel.LOW);

        assertEquals(3, BranchModels.connection(connections, EDhDirection.WEST));
        assertEquals(2, BranchModels.connection(connections, EDhDirection.NORTH));
        assertEquals(0, BranchModels.connection(connections, EDhDirection.SOUTH));
        assertEquals(ConnectionLevel.HIGH, SpecialTreeModels.rootHeight(connections, EDhDirection.WEST));
        assertEquals(ConnectionLevel.LOW, SpecialTreeModels.rootHeight(connections, EDhDirection.NORTH));
    }

    @Test
    void narrowVerticalBranchesMeetOnTheBlockBoundary() {
        var up = BranchModels.loop(EDhDirection.UP, 2, true);
        var down = BranchModels.loop(EDhDirection.DOWN, 2, true);
        for (var corner : up) {
            assertEquals(1f, corner[1]);
            assertTrue(java.util.Arrays.stream(down).anyMatch(
                    matching -> matching[1] == 0f && matching[0] == corner[0] && matching[2] == corner[2]));
        }
        assertEquals(.625f, BranchModels.loop(EDhDirection.UP, 2, false)[0][1]);
    }

    @Test
    void joiningDifferentRadiiUsesOneSharedHorizontalCrossSection() {
        var east = BranchModels.loop(EDhDirection.EAST, 3, true);
        var west = BranchModels.loop(EDhDirection.WEST, 3, true);
        for (var corner : east) {
            assertEquals(1f, corner[0]);
            assertTrue(java.util.Arrays.stream(west).anyMatch(
                    matching -> matching[0] == 0f && matching[1] == corner[1] && matching[2] == corner[2]));
        }
        assertEquals(1.25f, BranchModels.loop(EDhDirection.UP, 12, true)[2][0]);
    }

    @Test
    void connectionRadiiDoNotFillUnknownDirections() {
        long connections = BranchModels.withConnection(0, EDhDirection.DOWN, 24);
        connections = BranchModels.withConnection(connections, EDhDirection.EAST, 2);
        assertEquals(24, BranchModels.connection(connections, EDhDirection.DOWN));
        assertEquals(2, BranchModels.connection(connections, EDhDirection.EAST));
        assertEquals(0, BranchModels.connection(connections, EDhDirection.UP));
        assertEquals(0, BranchModels.connection(connections, EDhDirection.WEST));
    }

    @Test
    void steppedTrunkCanUseOneFourSidedProfile() {
        var segments = List.of(new TrunkProfile.Segment(5, 6, 1),
                new TrunkProfile.Segment(4, 5, 3), new TrunkProfile.Segment(2, 4, 4),
                new TrunkProfile.Segment(0, 2, 6));
        assertTrue(TrunkProfile.fits(segments, 6, 1, false, true, 2));
        // Six block heights need at least 24 side quads before coalescing.
        // The replacement needs four side quads and one exposed top.
        assertEquals(24, (segments.getFirst().top() - segments.getLast().bottom()) * 4);
    }

    @Test
    void longTaperRepeatsAnEntireTextureAcrossTheChangingWidthOnFourQuads() {
        float[] corners = {0, 0, 1, 1};
        var placeholder = new DhBlockModelQuad(corners, new float[4], new float[] {0, 1, 1, 0}, corners, corners,
                BlockFaceTexture.createSolidColor(0xff3d2c19), null, false, EDhDirection.UP, true);
        var quads = new DhBlockModelQuad[6];
        java.util.Arrays.fill(quads, placeholder);
        var base = new BlockRenderSet(new short[6], new int[6], quads, new short[6], new int[6], null);
        var trunk = BranchModels.trunk(base, 8, 12, 4, false, false);

        assertEquals(4, trunk.modelQuads.length);
        for (var quad : trunk.modelQuads) {
            assertTrue(quad instanceof ProjectedBarkQuad);
            var bark = (ProjectedBarkQuad) quad;
            int flags = bark.vertexFlags(0);
            int axes = (flags >> 3) & 7;
            int vAxis = axes >> 1;
            int uAxis = (axes & 1) < vAxis ? axes & 1 : (axes & 1) + 1;
            assertEquals(4, flags & 7);
            assertEquals(1, vAxis);
            assertTrue(uAxis == 0 || uAxis == 2);
            assertEquals(8 * 256, quad.cornerPositions[6 + vAxis] - quad.cornerPositions[vAxis]);
            assertEquals(384, Math.abs(quad.cornerPositions[3 + uAxis] - quad.cornerPositions[uAxis]));
            assertEquals(128, Math.abs(quad.cornerPositions[6 + uAxis] - quad.cornerPositions[9 + uAxis]));
            float[] halfWidths = {.75f, .75f, .25f, .25f};
            for (int corner = 0; corner < 4; corner++) {
                int localFraction = Math.floorMod(quad.cornerPositions[3 * corner + uAxis], 256);
                int wholeBlocks = (bark.vertexFlags(corner) >> 6) - 1;
                assertEquals(halfWidths[corner], Math.abs(localFraction / 256f + wholeBlocks - .5f));
            }
            assertEquals(255, Byte.toUnsignedInt(quad.cornerUvBytes[0]) + Byte.toUnsignedInt(quad.cornerUvBytes[2]));
            assertEquals(quad.cornerUvBytes[0], quad.cornerUvBytes[6]);
            assertEquals(quad.cornerUvBytes[2], quad.cornerUvBytes[4]);
        }
    }

    @Test
    void ringsAppearOppositeTheOnlyConnectionAndElbowsKeepBark() {
        long trunk = BranchModels.withConnection(0, EDhDirection.DOWN, 4);
        long horizontal = BranchModels.withConnection(0, EDhDirection.EAST, 2);
        long elbow = BranchModels.withConnection(trunk, EDhDirection.EAST, 2);
        long junction = BranchModels.withConnection(elbow, EDhDirection.WEST, 2);
        assertEquals(EDhDirection.UP, BranchModels.terminalFace(trunk));
        assertEquals(EDhDirection.WEST, BranchModels.terminalFace(horizontal));
        assertNull(BranchModels.terminalFace(0));
        assertNull(BranchModels.terminalFace(elbow));
        assertNull(BranchModels.terminalFace(junction));
        var top = BranchModels.coreBarkProjection(elbow, BranchModels.branchAxis(elbow), EDhDirection.UP);
        assertEquals(0, top.vAxis());
        assertTrue(top.followProfile());
    }

    @Test
    void lateralBranchUsesTheSameUvAxesAcrossAJoin() {
        var eastCore = BranchModels.loop(EDhDirection.EAST, 4, false);
        var eastEdge = BranchModels.loop(EDhDirection.EAST, 2, true);
        var westCore = BranchModels.loop(EDhDirection.WEST, 2, false);
        var westEdge = BranchModels.loop(EDhDirection.WEST, 2, true);
        var eastTop = BranchModels.sleeveProjection(eastCore[1], eastCore[2], eastEdge[1], EDhDirection.EAST);
        var westTop = BranchModels.sleeveProjection(westCore[2], westCore[3], westEdge[2], EDhDirection.WEST);
        assertEquals(eastTop, westTop);
        assertEquals(2, eastTop.uAxis());
        assertEquals(0, eastTop.vAxis());
        assertEquals(.25f, eastTop.fallbackV(new float[] {.75f})[0]);
        assertEquals(0, BranchModels.branchAxis(BranchModels.withConnection(0, EDhDirection.WEST, 2)));
    }

    @Test
    void flatShouldersUseTwoAxesInTheirOwnPlane() {
        var outer = BranchModels.loop(EDhDirection.UP, 6, false);
        var inner = BranchModels.loop(EDhDirection.UP, 2, false);
        inner[0][1] = outer[0][1];
        var shoulder = BranchModels.sleeveProjection(outer[0], outer[1], inner[0], EDhDirection.UP);
        assertEquals(0, shoulder.uAxis());
        assertEquals(2, shoulder.vAxis());
        assertFalse(shoulder.followProfile());
    }

    @Test
    void simplificationDoesNotBridgeHolesOrFlattenAbruptBulges() {
        var gap = List.of(new TrunkProfile.Segment(5, 6, 2), new TrunkProfile.Segment(0, 4, 2));
        var bulge = List.of(new TrunkProfile.Segment(5, 6, 2),
                new TrunkProfile.Segment(1, 5, 8), new TrunkProfile.Segment(0, 1, 2));
        assertFalse(TrunkProfile.fits(gap, 2, 2, true, true, 2));
        assertFalse(TrunkProfile.fits(bulge, 2, 2, true, true, 3));
    }

    @Test
    void oldOptionsAreImportedOnlyOnce(@TempDir Path directory) throws Exception {
        Path legacy = directory.resolve("terra-video.properties");
        Files.writeString(legacy, "trees=true\ntreeDetail=SIMPLE\n");
        assertEquals(ClientOptions.Detail.SIMPLE, ClientOptions.load(directory));
        Files.writeString(legacy, "trees=false\n");
        assertEquals(ClientOptions.Detail.SIMPLE, ClientOptions.load(directory));
        Files.delete(directory.resolve("dhdtcompat-client.properties"));
        assertEquals(ClientOptions.Detail.STANDARD, ClientOptions.load(directory));
    }
}
