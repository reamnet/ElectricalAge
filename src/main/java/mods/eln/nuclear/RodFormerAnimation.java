package mods.eln.nuclear;

import mods.eln.anim.Led;
import mods.eln.anim.Travel;
import mods.eln.gl.GL11;
import mods.eln.misc.Obj3D;
import mods.eln.node.transparent.MachineSwitch;

/** Client-only presentation of the published former state. */
public final class RodFormerAnimation {
    private final Travel lever = Travel.smooth(.12);
    private double phase;

    /** Called from the renderer's refresh, in seconds. Waiting and blocked hold the tool pose. */
    public void refresh(float dt, RodFormerDisplay display) {
        if (!Float.isFinite(dt) || dt <= 0) return;
        double elapsed = Math.min(dt, .25);
        lever.to(display.enabled()).step(elapsed);
        switch (display.state()) {
            case WORKING -> phase = (phase + elapsed / 1.2) % 1;
            case OFF, IDLE, FAULT -> phase = 0;
            case WAITING_FOR_POWER, BLOCKED -> { }
        }
    }

    /** Draw after orienting the model to its XN front. */
    public void draw(RodFormerDisplay display, Obj3D.Obj3DPart main, Obj3D.Obj3DPart press,
                     Obj3D.Obj3DPart toggle, Obj3D.Obj3DPart power, Obj3D.Obj3DPart run,
                     Obj3D.Obj3DPart fault) {
        main.draw();
        GL11.glPushMatrix();
        // A full cycle moves from rest down two pixels and back to rest.
        GL11.glTranslatef(0, (float) (-(1 - Math.cos(phase * 2 * Math.PI)) / 16), 0);
        press.draw();
        GL11.glPopMatrix();
        MachineSwitch.drawToggle(toggle, lever.get());
        Led.draw(power, display.enabled());
        Led.draw(run, display.state() == RodFormerDisplay.State.WORKING);
        Led.draw(fault, display.state() == RodFormerDisplay.State.FAULT);
    }
}
