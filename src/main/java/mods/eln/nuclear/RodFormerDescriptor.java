package mods.eln.nuclear;

import mods.eln.cable.CableTerminals;
import mods.eln.node.transparent.TransparentNodeBlock;
import mods.eln.node.transparent.TransparentNodeDescriptor;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** The one-block powered rod former. */
public final class RodFormerDescriptor extends TransparentNodeDescriptor {
    public static final int ID = 8301;

    public RodFormerDescriptor(String name) {
        super(name, RodFormerElement.class, null);
        cableTerminals = CableTerminals.FLANKS;
    }
    @Override
    public TransparentNodeBlock newBlock(BlockBehaviour.Properties properties) {
        return new TransparentNodeBlock(properties, this) {
            @Override
            protected RenderShape getRenderShape(BlockState state) {
                return RenderShape.MODEL;
            }
        };
    }
}
