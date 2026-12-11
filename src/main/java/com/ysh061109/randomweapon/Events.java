package com.ysh061109.randomweapon;

import com.simibubi.create.content.equipment.potatoCannon.PotatoCannonItem;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingGetProjectileEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = RandomWeapon.ID)
public class Events {

	@SubscribeEvent
	public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
		if (event.phase == TickEvent.Phase.END && !event.player.level().isClientSide)
		{
			Roulette.tick(event.player);
			EnchantChipItem.tick(event.player);
		}
	}

	/**
	 * Supplies the rolled ammo to the cannon without it being in the inventory. Runs on both sides, so
	 * firing, the item model, the hotbar icon and the tooltip all show the rolled ammo.
	 */
	@SubscribeEvent
	public static void onGetProjectile(LivingGetProjectileEvent event) {
		ItemStack weapon = event.getProjectileWeaponItemStack();
		if (!(event.getEntity() instanceof Player) || !(weapon.getItem() instanceof PotatoCannonItem)
			|| Magazine.shots(weapon) <= 0)
			return; // an empty cannon behaves like a normal one
		ResourceLocation id = ResourceLocation.tryParse(weapon.getTag().getString(Roulette.AMMO_KEY));
		if (id == null || id.getPath().isEmpty())
			return;
		// A fresh stack of two: firing shrinks it by one and the shot packet still gets a non-empty stack.
		BuiltInRegistries.ITEM.getOptional(id)
			.ifPresent(item -> event.setProjectileItemStack(new ItemStack(item, 2)));
	}

	@SubscribeEvent
	public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
		EnchantChipItem.finish(event.getEntity()); // before the player is saved
		Roulette.forget(event.getEntity().getUUID());
	}

	@SubscribeEvent
	public static void onServerStopped(ServerStoppedEvent event) {
		Roulette.clear();
		EnchantChipItem.clear();
	}
}
