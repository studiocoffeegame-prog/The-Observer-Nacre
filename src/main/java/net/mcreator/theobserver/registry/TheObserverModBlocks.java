package net.mcreator.theobserver.registry;

import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredBlock;

import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.Block;

import net.mcreator.theobserver.block.ComputerBlock;
import net.mcreator.theobserver.TheObserverMod;

import java.util.function.Function;

public class TheObserverModBlocks {
	public static final DeferredRegister.Blocks REGISTRY = DeferredRegister.createBlocks(TheObserverMod.MODID);
	public static final DeferredBlock<Block> SILVER_MIRROR = register("silver_mirror", net.mcreator.theobserver.mirror.SilverMirrorBlock::new);
    public static final DeferredBlock<Block> TERMINAL;
	static {
		TERMINAL = register("terminal", ComputerBlock::new);
	}

	// Start of user code block custom blocks
	// End of user code block custom blocks
	private static <B extends Block> DeferredBlock<B> register(String name, Function<BlockBehaviour.Properties, ? extends B> supplier) {
		return REGISTRY.registerBlock(name, supplier);
	}
}