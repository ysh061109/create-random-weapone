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
			|| player.isSpectator() || !player.getInventory().contains(new net.minecraft.world.item.ItemStack(Items.AMMO_MAGNET.get())))
			return;
		pull(player);
	}

	/** One step of the magnet. Items move straight to the player, so walls do not trap them. */
	public static void pull(Player player) {
		AABB area = player.getBoundingBox().inflate(Config.MAGNET_RANGE.get());
		for (ItemEntity item : player.level().getEntitiesOfClass(ItemEntity.class, area,
			e -> e.getPersistentData().hasUUID(OWNER) && e.getPersistentData().getUUID(OWNER).equals(player.getUUID()))) {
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
