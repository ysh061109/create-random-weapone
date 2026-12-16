package com.ysh061109.randomweapon;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

import net.minecraft.world.entity.Entity;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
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
	private static final double SPEED = 0.9;
	/** Red is the plus (north) pole, blue the minus (south) pole: field lines run from red to blue. */
	private static final org.joml.Vector3f RED = new org.joml.Vector3f(0.92f, 0.12f, 0.1f),
		BLUE = new org.joml.Vector3f(0.15f, 0.35f, 1f);
	private static final String HUM = "RouletteMagnetHum";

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

	/** 자석을 들고 있는지는 10틱마다만 인벤토리를 훑어 확인하고, 그 사이에는 기억해 둔 값을 씁니다. */
	private static final java.util.Map<java.util.UUID, Boolean> MAGNET_CACHE = new java.util.HashMap<>();

	private static boolean hasMagnet(Player player) {
		if (player.tickCount % 10 == 0 || !MAGNET_CACHE.containsKey(player.getUUID()))
			MAGNET_CACHE.put(player.getUUID(), player.getInventory().hasAnyMatching(stack -> stack.is(Items.AMMO_MAGNET.get())));
		return MAGNET_CACHE.get(player.getUUID());
	}

	@SubscribeEvent
	public static void onLogoutForget(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
		MAGNET_CACHE.remove(event.getEntity().getUUID());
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
		int pulled = 0;
		java.util.function.Supplier<java.util.Set<net.minecraft.resources.ResourceLocation>> ammo =
			com.google.common.base.Suppliers.memoize(() -> new java.util.HashSet<>(Roulette.allAmmo(level)));
		for (ItemEntity item : player.level().getEntitiesOfClass(ItemEntity.class, area,
			e -> e.isAlive() && (e.getPersistentData().hasUUID(OWNER)
				? e.getPersistentData().getUUID(OWNER).equals(player.getUUID()) : freeAmmo(e, ammo)))) {
			Vec3 way = player.position().add(0, 0.5, 0).subtract(item.position());
			double distance = way.length();
			// faster the further away, like a field that is strongest at the pole
			double speed = Math.min(SPEED, 0.18 + distance * 0.09);
			Vec3 step = distance <= speed ? way : way.normalize().scale(speed);
			if (level instanceof ServerLevel server) {
				if (distance <= speed + 0.4 && item.tickCount % 3 == 0) // it clicks onto the magnet
					server.playSound(null, item.blockPosition(), Sounds.MAGNET_SNAP.get(), SoundSource.PLAYERS, 0.45f,
						0.9f + player.getRandom().nextFloat() * 0.3f);
				// the item rides a field line: red where it starts, blue where it ends at the magnet's other pole
				if (item.tickCount % 2 == 0) {
					Vec3 at = item.position().add(0, 0.2, 0);
					server.sendParticles(new DustColorTransitionOptions(RED, BLUE, 0.9f), at.x, at.y, at.z, 2, 0.12, 0.12,
						0.12, 0);
					Vec3 mid = at.add(way.scale(0.4));
					server.sendParticles(new DustParticleOptions(BLUE, 0.8f), mid.x, mid.y, mid.z, 1, 0.1, 0.1, 0.1, 0);
				}
			}
			item.setPos(item.position().add(step));
			item.setDeltaMovement(Vec3.ZERO);
			item.setNoPickUpDelay();
			item.hasImpulse = true;
			pulled++;
		}
		if (pulled > 0 && level instanceof ServerLevel server)
			fieldLines(server, player);
	}

	/** The magnet's own field: arcs from the red pole to the blue pole, with a spark travelling along them. */
	private static void fieldLines(ServerLevel level, Player player) {
		long now = level.getGameTime();
		if (now - player.getPersistentData().getLong(HUM) >= 18) {
			player.getPersistentData().putLong(HUM, now);
			level.playSound(null, player.blockPosition(), Sounds.MAGNET_PULL.get(), SoundSource.PLAYERS, 0.5f,
				0.95f + player.getRandom().nextFloat() * 0.1f);
		}
		double yaw = Math.toRadians(player.getYRot());
		Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
		Vec3 centre = player.position().add(0, 1.0, 0);
		double progress = (now % 20) / 19.0;
		for (int arc = -1; arc <= 1; arc += 2) // one arc above and one below the poles
			for (int dot = 0; dot < 2; dot++) {
				double t = (progress + dot * 0.5) % 1.0;
				double angle = Math.PI * t; // the red pole is on the left, the blue pole on the right
				Vec3 at = centre.add(right.scale(-Math.cos(angle) * 0.85)).add(0, arc * Math.sin(angle) * 0.7, 0);
				level.sendParticles(new DustColorTransitionOptions(RED, BLUE, 1.0f), at.x, at.y, at.z, 1, 0.02, 0.02,
					0.02, 0);
			}
		// the poles themselves
		Vec3 red = centre.add(right.scale(-0.85)), blue = centre.add(right.scale(0.85));
		if (now % 4 == 0) {
			level.sendParticles(new DustParticleOptions(RED, 1.2f), red.x, red.y, red.z, 1, 0.05, 0.05, 0.05, 0);
			level.sendParticles(new DustParticleOptions(BLUE, 1.2f), blue.x, blue.y, blue.z, 1, 0.05, 0.05, 0.05, 0);
		}
	}

	@SubscribeEvent
	public static void onServerStopped(ServerStoppedEvent event) {
		WATCHED.clear();
	}
}
