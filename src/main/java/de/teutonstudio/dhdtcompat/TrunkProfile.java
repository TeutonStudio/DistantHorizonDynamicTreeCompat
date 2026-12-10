package de.teutonstudio.dhdtcompat;

import java.util.List;

public final class TrunkProfile {
    public record Segment(int bottom, int top, int radius) {}

    private TrunkProfile() {}

    public static boolean fits(List<Segment> segments, int bottomRadius, int topRadius,
            boolean bottomOpen, boolean topOpen, int tolerance) {
        if (segments.isEmpty()) return false;
        int top = segments.getFirst().top();
        int bottom = segments.getLast().bottom();
        if (top - bottom < 3) return false;

        float low = bottom + (bottomOpen ? endInset(bottomRadius) : 0f);
        float high = top - (topOpen ? endInset(topRadius) : 0f);
        int expectedTop = top;
        for (Segment segment : segments) {
            if (segment.top() != expectedTop || segment.bottom() >= segment.top()) return false;
            if (Math.abs(radiusAt(segment.bottom() + .5f, low, high, bottomRadius, topRadius) - segment.radius()) > tolerance
                    || Math.abs(radiusAt(segment.top() - .5f, low, high, bottomRadius, topRadius) - segment.radius()) > tolerance) {
                return false;
            }
            expectedTop = segment.bottom();
        }
        return true;
    }

    static float endInset(int radius) {
        return .5f - Math.min(radius, 7) / 16f;
    }

    private static float radiusAt(float y, float low, float high, int bottomRadius, int topRadius) {
        return bottomRadius + (topRadius - bottomRadius) * (y - low) / (high - low);
    }
}
