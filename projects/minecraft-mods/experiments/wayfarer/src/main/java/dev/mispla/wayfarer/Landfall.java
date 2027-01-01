package dev.mispla.wayfarer;

/** Keep a completed or interrupted voyage readable when a container covers the HUD. */
final class Landfall {
    private boolean following;
    private int visible, age;
    private String reason = "", note = "";

    void reset() {
        following = false;
        visible = age = 0;
        reason = note = "";
    }

    // Only an actual arrival rings. A stop while cooking must not sound like a landfall.
    boolean update(Chart.Fix nav, boolean moving, boolean canRead) {
        if (nav.target() != null) {
            reset();
            following = true;
            return false;
        }
        if (following) {
            following = false;
            reason = nav.warning();
        }
        if (reason.isEmpty()) return false;
        if (!nav.warning().isEmpty() && !reason.equals(nav.warning())) {
            reset();
        } else if (visible == 0) {
            if (moving) {
                // A manual takeover can keep the hull moving indefinitely.
                if (++age > 120) reset();
                return false;
            }
            if (interrupted()) {
                int count = nav.unfinished().size();
                note = reason + (nav.shortApproach() ? "    清障后可在航图预览靠泊" : count > 0 ? "    航图可载入余下 " + count + " 点" : "");
            } else {
                int legs = nav.track().size() - 1;
                note = "航程完成" + (legs > 0 ? "  ·  " + legs + " 段" : "")
                    + "     驻停  " + (int)Math.floor(nav.x()) + " / " + (int)Math.floor(nav.z());
            }
            visible = 110;
            age = 0;
            return !interrupted();
        } else if (moving || ++age > 1200 || canRead && --visible == 0) {
            reset();
        }
        return false;
    }

    boolean interrupted() { return !reason.isEmpty() && !Passage.ARRIVED.equals(reason); }
    String note() { return note; }
}
