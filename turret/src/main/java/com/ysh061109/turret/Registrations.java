package com.ysh061109.turret;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import com.ysh061109.turret.block.TurretBlock;
import com.ysh061109.turret.block.TurretBlockEntity;
import com.ysh061109.turret.item.DeployerItem;

/** Everything the mod adds to the game, in one place. */
public final class Registrations {
	private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, Turret.ID);
	private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, Turret.ID);
	private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
		DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Turret.ID);
	private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Turret.ID);

	public static final RegistryObject<Item> DEPLOYER =
		ITEMS.register("deployer", () -> new DeployerItem(new Item.Properties().stacksTo(1)));

	public static final RegistryObject<Block> ARROW_TURRET_BLOCK =
		BLOCKS.register("arrow_turret", () -> new TurretBlock(TurretKind.ARROW));
	public static final RegistryObject<Block> FROST_TURRET_BLOCK =
		BLOCKS.register("frost_turret", () -> new TurretBlock(TurretKind.FROST));

	public static final RegistryObject<Item> ARROW_TURRET =
		ITEMS.register("arrow_turret", () -> new BlockItem(ARROW_TURRET_BLOCK.get(), new Item.Properties()));
	public static final RegistryObject<Item> FROST_TURRET =
		ITEMS.register("frost_turret", () -> new BlockItem(FROST_TURRET_BLOCK.get(), new Item.Properties()));

	public static final RegistryObject<BlockEntityType<TurretBlockEntity>> TURRET_BE = BLOCK_ENTITIES.register("turret",
		() -> BlockEntityType.Builder.of(TurretBlockEntity::new, ARROW_TURRET_BLOCK.get(), FROST_TURRET_BLOCK.get()).build(null));

	public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
		.title(Component.translatable("itemGroup.turret"))
		.icon(() -> DEPLOYER.get().getDefaultInstance())
		.displayItems((params, output) -> {
			output.accept(DEPLOYER.get());
			output.accept(ARROW_TURRET.get());
			output.accept(FROST_TURRET.get());
		})
		.build());

	private Registrations() {}

	public static void register(IEventBus bus) {
		ITEMS.register(bus);
		BLOCKS.register(bus);
		BLOCK_ENTITIES.register(bus);
		TABS.register(bus);
	}
}
