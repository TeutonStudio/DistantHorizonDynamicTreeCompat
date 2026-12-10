package de.teutonstudio.dhdtcompat;

import com.seibel.distanthorizons.core.dataObjects.render.textures.BlockFaceTexture;
import com.seibel.distanthorizons.core.dataObjects.render.textures.DhBlockModelQuad;
import com.seibel.distanthorizons.core.enums.EDhDirection;

public final class ProjectedBarkQuad extends DhBlockModelQuad {
    record Projection(int uAxis, int vAxis, boolean flipU, boolean followProfile) {
        float[] textureU(float[] position) {
            if (followProfile) {
                float[] uv = new float[position.length];
                for (int i = 0; i < uv.length; i++) {
                    uv[i] = ((position[i] > .5f) != flipU) ? 1f : 0f;
                }
                return uv;
            }
            return fitTile(position, flipU);
        }

        float[] fallbackV(float[] position) {
            return fitTile(position, true);
        }

        // Keep usable model UVs for renderers that consume DH's vertex UV bytes.
        // They have a single tile's range, whereas our projection can repeat it.
        private static float[] fitTile(float[] position, boolean flip) {
            float min = 0f, max = 1f;
            for (float value : position) {
                min = Math.min(min, value);
                max = Math.max(max, value);
            }
            float[] uv = new float[position.length];
            for (int i = 0; i < uv.length; i++) {
                float coordinate = (position[i] - min) / (max - min);
                uv[i] = flip ? 1f - coordinate : coordinate;
            }
            return uv;
        }
    }

    private final Projection projection;

    ProjectedBarkQuad(float[][] position, BlockFaceTexture texture, EDhDirection shade, Projection projection) {
        super(position[0], position[1], position[2], projection.textureU(position[projection.uAxis()]),
                projection.fallbackV(position[projection.vAxis()]), texture, null, false, shade, true);
        this.projection = projection;
    }

    public int vertexFlags(int corner) {
        if (!projection.followProfile()) return 0;

        int widthAxis = projection.uAxis();
        int lengthAxis = projection.vAxis();
        int axes = 2 * lengthAxis + (widthAxis < lengthAxis ? widthAxis : widthAxis - 1);
        int widthCoordinate = cornerPositions[3 * corner + widthAxis];
        int wholeBlocks = Math.floorDiv(widthCoordinate, CORNER_UNITS_PER_BLOCK);
        // DH's bits 0–1 stay intact. Bits 3–5 select the axis pair; bits 6–7
        // restore the integer part of this corner's local width coordinate.
        return (1 << 2) | (axes << 3) | ((wholeBlocks + 1) << 6);
    }
}
