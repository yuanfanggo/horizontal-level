package com.yuanfanggo.horizontallevel;

final class LevelMath {
    private LevelMath() {}

    static double axis(double component, double other, double normal) {
        return Math.toDegrees(Math.atan2(component, Math.hypot(other, normal)));
    }

    static double tilt(double x, double y, double z) {
        return Math.toDegrees(Math.atan2(Math.hypot(x, y), Math.abs(z)));
    }

    // Rotate the saved unit normal to +Z using the shortest rotation.
    static double[] referenceFrame(double x, double y, double z, double nx, double ny, double nz) {
        double crossX = ny;
        double crossY = -nx;
        double dot = crossX * x + crossY * y;
        double crossSquared = crossX * crossX + crossY * crossY;
        double factor = 1.0 / (1.0 + nz);
        return new double[] {
            x + crossY * z + (crossX * dot - crossSquared * x) * factor,
            y - crossX * z + (crossY * dot - crossSquared * y) * factor,
            z + crossX * y - crossY * x - crossSquared * z * factor
        };
    }
}
