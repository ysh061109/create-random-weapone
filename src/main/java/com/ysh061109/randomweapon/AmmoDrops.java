package com.ysh061109.randomweapon;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Remembers whose shot dropped an ammo item, and lets the magnet pull those back to the shooter. */
@Mod.EventBusSubscriber(modid = RandomWeapon.ID)
public class AmmoDrops {
	public static final String OWNER = "randomweapon_ammo_of";
	private static final double SPEED = 1.5;

	private record Watched(Entity projectile, UUID owner, List<ItemEntity> drops) {}

	private static final List<Watched> WATCHED = new ArrayList<>();

	/** Catches whatever this projectile drops, so that it can be marked before it enters the world. */
	static void watch(Entity projectile, Entity owner) {
		if (!(owner instanceof Player))
			return;
		List<ItemEntity> drops = new ArrayList<>();
		projectile.captureDrops(drops);
		WATCHED.add(new Watched(projectile, owner.getUUID(), drops));
	}

	@SubscribeEvent
	public static void onServerTick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END)
			return;
		for (Iterator<Watched> it = WATCHED.iterator(); it.hasNext(); ) {
			Watched watched = it.next();
			for (ItemEntity item : watched.drops) {
				item.getPersistentData().putUUID(OWNER, watched.owner);
				watched.projectile.level().addFreshEntity(item);
			}
			watched.drops.clear();
			if (watched.projectile.isRemoved())
				it.remove();
		}
	}

	@SubscribeEvent
	public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
		Player player = event.player;
		if (event.phase != TickEvent.Phase.END || player.level().isClientSide || !player.isAlive()
			|| player.isSpectator() || !hasMagnet(player))
			return;
		pull(player);
	}

	private static boolean hasMagnet(Player player) {
		return player.getInventory().hasAnyMatching(stack -> stack.is(Items.AMMO_MAGNET.get()));
	}

	/**
	 * Marks ammo that appears next to one of the player's flying projectiles, even if it did not come through the
	 * projectile's own drop list.
	 */
	@SubscribeEvent
	public static void onItemAppears(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
		if (event.getLevel().isClientSide || !(event.getEntity() instanceof ItemEntity item)
			|| item.getPersistentData().hasUUID(OWNER))
			return;
		Watched nearest = null;
		double best = 9; // within three blocks
		for (Watched watched : WATCHED) {
			if (watched.projectile.level() != item.level())
				continue;
			double d = watched.projectile.distanceToSqr(item);
			if (d < best) {
				best = d;
				nearest = watched;
			}
		}
		if (nearest != null)
			item.getPersistentData().putUUID(OWNER, nearest.owner);
	}

	/** Loose ammo that belongs to nobody and is still fresh can be pulled in by anyone holding the magnet. */
	private static boolean freeAmmo(ItemEntity item,
		java.util.function.Supplier<java.util.Set<net.minecraft.resources.ResourceLocation>> ammo) {
		return !item.getPersistentData().hasUUID(OWNER) && item.getAge() < 600
			&& ammo.get().contains(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(item.getItem().getItem()));
	}

	/** One step of the magnet. Items move straight to the player, so walls do not trap them. */
	public static void pull(Player player) {
		AABB area = player.getBoundingBox().inflate(Config.MAGNET_RANGE.get());
		var level = player.level();
		java.util.function.Supplier<java.util.Set<net.minecraft.resources.ResourceLocation>> ammo =
			com.google.common.base.Suppliers.memoize(() -> new java.util.HashSet<>(Roulette.allAmmo(level)));
		for (ItemEntity item : player.level().getEntitiesOfClass(ItemEntity.class, area,
			e -> e.isAlive() && (e.getPersistentData().hasUUID(OWNER)
				? e.getPersistentData().getUUID(OWNER).equals(player.getUUID()) : freeAmmo(e, ammo)))) {
			Vec3 way = player.position().add(0, 0.5, 0).subtract(item.position());
			Vec3 step = way.length() <= SPEED ? way : way.normalize().scale(SPEED);
			item.setPos(item.position().add(step));
			item.setDeltaMovement(Vec3.ZERO);
			item.setNoPickUpDelay();
			item.hasImpulse = true;
		}
	}

	@SubscribeEvent
	public static void onServerStopped(ServerStoppedEvent event) {
		WATCHED.clear();
	}
}
