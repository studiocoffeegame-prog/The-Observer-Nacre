package net.mcreator.theobserver.registry;

import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredHolder;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.BlockItem;

import net.mcreator.theobserver.TheObserverMod;

import java.util.function.Function;

public class TheObserverModItems {
	public static final DeferredRegister.Items REGISTRY = DeferredRegister.createItems(TheObserverMod.MODID);
	public static final DeferredItem<Item> OBSERVER_SPAWN_EGG;
	public static final DeferredItem<Item> SILVER_MIRROR = block(TheObserverModBlocks.SILVER_MIRROR);
    public static final DeferredItem<Item> TERMINAL;
	static {
		OBSERVER_SPAWN_EGG = register("observer_spawn_egg", properties -> new SpawnEggItem(properties.spawnEgg(TheObserverModEntities.OBSERVER.get())));
		TERMINAL = block(TheObserverModBlocks.TERMINAL);
	}

	// Start of user code block custom items
	// End of user code block custom items
	private static <I extends Item> DeferredItem<I> register(String name, Function<Item.Properties, ? extends I> supplier) {
		return REGISTRY.registerItem(name, supplier, Item.Properties::new);
	}

	private static DeferredItem<Item> block(DeferredHolder<Block, Block> block) {
		return block(block, new Item.Properties());
	}

	private static DeferredItem<Item> block(DeferredHolder<Block, Block> block, Item.Properties properties) {
		return REGISTRY.registerItem(block.getId().getPath(), prop -> new BlockItem(block.get(), prop), () -> properties);
	}
}