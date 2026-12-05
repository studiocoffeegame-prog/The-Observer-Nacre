package net.mcreator.theobserver.mirror;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.mcreator.theobserver.TheObserverMod;
import net.mcreator.theobserver.registry.TheObserverModBlocks;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class SilverMirrorEntity extends BlockEntity {
    public static final DeferredRegister<BlockEntityType<?>> TYPES=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,TheObserverMod.MODID);
    public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<SilverMirrorEntity>> TYPE=TYPES.register("silver_mirror",
            ()->new BlockEntityType<>(SilverMirrorEntity::new,TheObserverModBlocks.SILVER_MIRROR.get()));
    public SilverMirrorEntity(BlockPos pos,BlockState state){super(TYPE.get(),pos,state);}
}
