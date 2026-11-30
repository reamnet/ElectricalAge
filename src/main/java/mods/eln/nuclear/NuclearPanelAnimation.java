package mods.eln.nuclear;

import mods.eln.anim.Travel;
import mods.eln.misc.Obj3D;

/** Local visual response for the two independent console buttons. */
public final class NuclearPanelAnimation {
    private final Travel start = Travel.smooth(.06);
    private final Travel stop = Travel.smooth(.06);

    /** Called on the client with local press state and elapsed seconds. */
    public void refresh(float dt, boolean startPressed, boolean stopPressed) {
        if (!Float.isFinite(dt) || dt <= 0) return;
        double elapsed = Math.min(dt, .25);
        start.to(startPressed).step(elapsed);
        stop.to(stopPressed).step(elapsed);
    }

    /** Draw after rotating to XN; each button travels one pixel into the cabinet. */
    public void draw(Obj3D.Obj3DPart startPart, Obj3D.Obj3DPart stopPart) {
        start.slide(startPart, 1f / 16f, 0, 0);
        stop.slide(stopPart, 1f / 16f, 0, 0);
    }
}
