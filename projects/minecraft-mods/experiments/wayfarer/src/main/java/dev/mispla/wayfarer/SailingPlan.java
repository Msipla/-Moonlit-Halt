package dev.mispla.wayfarer;

import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;

/** Entries always name the centres of X/Z cells, never shipyard positions. */
final class SailingPlan {
    static final int PLOT = 11, RETURN = 12, COPY = 13, BIND = 14, REBIND = 15, NOTE = 16;
    static final int MIN_LEG = 4, MIN_RETURN = 2;
    static final int MAX_POINTS = Pilotage.MAX_LEGS + 1; // includes the origin

    static double distance(double x, double z, BlockPos pos) {
        return Math.hypot(pos.getX() + .5 - x, pos.getZ() + .5 - z);
    }

    static boolean shortApproach(double x, double z, BlockPos berth) {
        double d = distance(x, z, berth);
        return d >= MIN_RETURN && d < MIN_LEG;
    }

    static double length(double x, double z, List<BlockPos> stops) {
        double metres = 0;
        for (BlockPos point : stops) {
            metres += distance(x, z, point);
            x = point.getX() + .5;
            z = point.getZ() + .5;
        }
        return metres;
    }

    // Same limits in the chart and the authoritative server. The server alone
    // supplies a return voyage, which may lead back to an unmarked departure.
    static String check(double x, double z, List<BlockPos> stops, BlockPos[] marks, boolean returning) {
        if (stops.isEmpty()) return "请点选目的地";
        if (stops.size() > Pilotage.MAX_LEGS) return "最多六段航程";
        double total = 0;
        int i = 0;
        for (BlockPos point : stops) {
            i++;
            double d = distance(x, z, point);
            total += d;
            if (!Double.isFinite(total) || total > Pilotage.LIMIT + (returning ? 4 : 0))
                return "总航程超出范围";
            if (d < (returning ? MIN_RETURN : MIN_LEG)) return "第 " + i + " 段距离太短";
            if (point.getY() != 0) return "无效航点";
            if (!returning && d > Pilotage.LOCAL && !Arrays.asList(marks).contains(point))
                return "远程只可选泊位";
            x = point.getX() + .5;
            z = point.getZ() + .5;
        }
        return "";
    }
}
