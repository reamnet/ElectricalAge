package mods.eln.nuclear;

import mods.eln.Eln;
import mods.eln.cable.CableTerminals;
import mods.eln.misc.Obj3D;
import mods.eln.node.transparent.ModelHitbox;
import mods.eln.node.transparent.TransparentNodeDescriptor;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** A one-block fictional concentrate processor. */
public final class CentrifugeDescriptor extends TransparentNodeDescriptor {
    private final Obj3D.Obj3DPart main;
    private final Obj3D.Obj3DPart rotor;
    private final Obj3D.Obj3DPart ledPower, ledRun;
    public final Obj3D.Obj3DPart toggle;
    private final ModelHitbox hitbox;

    public CentrifugeDescriptor(String name) {
        super(name, CentrifugeElement.class, null);
        Obj3D model = java.util.Objects.requireNonNull(Eln.obj.getObj("nuclearcentrifuge"));
        main = java.util.Objects.requireNonNull(model.getPart("main"));
        rotor = java.util.Objects.requireNonNull(model.getPart("rotor"));
        ledPower = model.getPart("ledpower"); ledRun = model.getPart("ledrun"); toggle = model.getPart("toggle");
        hitbox = java.util.Objects.requireNonNull(ModelHitbox.of(model));
        cableTerminals = CableTerminals.FLANKS;
    }

    @Override public ModelHitbox modelHitbox() { return hitbox; }

    @Override public BlockBehaviour.Properties blockProperties(BlockBehaviour.Properties properties) {
        return super.blockProperties(properties).dynamicShape();
    }

    public void draw(float angle, boolean enabled, boolean running) {
        main.draw();
        mods.eln.anim.Led.draw(ledPower, enabled);
        mods.eln.anim.Led.draw(ledRun, running);
        mods.eln.node.transparent.MachineSwitch.drawToggle(toggle, enabled ? 1 : 0);
        rotor.draw(angle, 0f, 1f, 0f);
    }

    @Override public boolean hasItemDraw() { return true; }
    @Override public void drawItem(boolean entity) { draw(0, false, false); }
}
