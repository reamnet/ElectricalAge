package mods.eln.nuclear;

import java.util.Objects;
import mods.eln.Eln;
import mods.eln.cable.CableTerminals;
import mods.eln.misc.Obj3D;
import mods.eln.node.transparent.ModelHitbox;
import mods.eln.node.transparent.TransparentNodeDescriptor;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** The one-block powered rod former. */
public final class RodFormerDescriptor extends TransparentNodeDescriptor {
    public static final int ID = 8301;

    private final Obj3D.Obj3DPart main, press, ledPower, ledRun, ledFault;
    final Obj3D.Obj3DPart toggle;
    private final ModelHitbox hitbox;
    private final RodFormerAnimation itemPose = new RodFormerAnimation();

    public RodFormerDescriptor(String name) {
        super(name, RodFormerElement.class, null);
        Obj3D model = Objects.requireNonNull(Eln.obj.getObj("nuclearrodformer"));
        main = Objects.requireNonNull(model.getPart("main"));
        press = Objects.requireNonNull(model.getPart("press"));
        toggle = Objects.requireNonNull(model.getPart("toggle"));
        ledPower = Objects.requireNonNull(model.getPart("ledpower"));
        ledRun = Objects.requireNonNull(model.getPart("ledrun"));
        ledFault = Objects.requireNonNull(model.getPart("ledfault"));
        hitbox = Objects.requireNonNull(ModelHitbox.of(model));
        cableTerminals = CableTerminals.FLANKS;
    }

    @Override public ModelHitbox modelHitbox() { return hitbox; }

    @Override public BlockBehaviour.Properties blockProperties(BlockBehaviour.Properties properties) {
        return super.blockProperties(properties).dynamicShape();
    }

    void draw(RodFormerAnimation animation, RodFormerDisplay display) {
        animation.draw(display, main, press, toggle, ledPower, ledRun, ledFault);
    }

    @Override public boolean hasItemDraw() { return true; }
    @Override public void drawItem(boolean entity) { draw(itemPose, RodFormerDisplay.INITIAL); }
}
