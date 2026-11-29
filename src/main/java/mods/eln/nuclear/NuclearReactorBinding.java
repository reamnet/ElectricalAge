package mods.eln.nuclear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;

import java.util.Objects;
import java.util.UUID;

/** A stable controller address. Position alone never grants ownership or control. */
public record NuclearReactorBinding(Identifier dimension, BlockPos position, UUID identity) {
    public static final Codec<NuclearReactorBinding> CODEC = RecordCodecBuilder.create(i -> i.group(
        Identifier.CODEC.fieldOf("dimension").forGetter(NuclearReactorBinding::dimension),
        BlockPos.CODEC.fieldOf("position").forGetter(NuclearReactorBinding::position),
        UUIDUtil.CODEC.fieldOf("identity").forGetter(NuclearReactorBinding::identity)
    ).apply(i, NuclearReactorBinding::new));

    public NuclearReactorBinding {
        Objects.requireNonNull(dimension);
        position = Objects.requireNonNull(position).immutable();
        Objects.requireNonNull(identity);
    }
}
