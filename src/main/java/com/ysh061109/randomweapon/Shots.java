package com.ysh061109.randomweapon;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.joml.Vector3f;

import com.simibubi.create.content.equipment.potatoCannon.AllPotatoProjectileBlockHitActions.PlaceBlockOnGround;
import com.simibubi.create.content.equipment.potatoCannon.PotatoCannonItem;
import com.simibubi.create.content.equipment.potatoCannon.PotatoProjectileEntity;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** What happens to potato cannon projectiles: multishot, and no free blocks. */
@Mod.EventBusSubscriber(modid = RandomWeapon.ID)
public class Shots {
	private static final String FREE = "randomweapon_free";
	private static final String COPY = "randomweapon_copy";
	private static final float SPREAD_DEGREES = 10f;

	private static final List<PotatoProjectileEntity> MULTISHOT = new ArrayList<>();
	/** One pull of the trigger may spawn several projectiles; it costs one shot. */
	private static final Map<UUID, Trigger> TRIGGERS = new HashMap<>();

	private record Trigger(long time, InteractionHand hand, boolean free) {}

	@SubscribeEvent
	public static void onSpawn(EntityJoinLevelEvent event) {
		if (event.getLevel().isClientSide || event.loadedFromDisk()
			|| !(event.getEntity() instanceof PotatoProjectileEntity projectile)
			|| !(projectile.getOwner() instanceof Player player)
			|| projectile.getPersistentData().getBoolean(COPY))
			return;
		for (InteractionHand hand : InteractionHand.values()) {
			ItemStack cannon = player.getItemInHand(hand);
			if (!(cannon.getItem() instanceof PotatoCannonItem))
				continue;
			if (pull(player, hand, cannon, projectile))
				projectile.getPersistentData().putBoolean(FREE, true);
			AmmoDrops.watch(projectile, player);
			if (cannon.getEnchantmentLevel(Enchantments.MULTISHOT) > 0)
				MULTISHOT.add(projectile);
			return;
		}
	}

	/** Whether this projectile came out of the rolled magazine; spends one shot per trigger pull. */
	private static boolean pull(Player player, InteractionHand hand, ItemStack cannon,
		PotatoProjectileEntity projectile) {
		long time = player.level().getGameTime();
		Trigger last = TRIGGERS.get(player.getUUID());
		if (last != null && last.time == time && last.hand == hand)
			return last.free;
		boolean free = Magazine.shots(cannon) > 0 && cannon.getTag().getString(Roulette.AMMO_KEY)
			.equals(BuiltInRegistries.ITEM.getKey(projectile.getItem().getItem()).toString());
		if (free && !player.getAbilities().instabuild)
			Magazine.spend(cannon);
		TRIGGERS.put(player.getUUID(), new Trigger(time, hand, free));
		return free;
	}

	// Spawned a moment later: adding entities while one is being added is not safe.
	@SubscribeEvent
	public static void onServerTick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || MULTISHOT.isEmpty())
			return;
		List<PotatoProjectileEntity> originals = List.copyOf(MULTISHOT);
		MULTISHOT.clear();
		for (PotatoProjectileEntity original : originals)
			for (float angle : new float[] {-SPREAD_DEGREES, SPREAD_DEGREES})
				spawnCopy(original, angle);
	}

	private static void spawnCopy(PotatoProjectileEntity original, float degrees) {
		if (!(original.level() instanceof ServerLevel level) || !(original.getType()
			.create(level) instanceof PotatoProjectileEntity copy))
			return;
		CompoundTag data = original.saveWithoutId(new CompoundTag());
		data.remove("UUID");
		data.putFloat("Recovery", 0); // one shot can only give one item back
		copy.load(data);
		copy.setOwner(original.getOwner());
		copy.getPersistentData().putBoolean(COPY, true);
		Vec3 up = original.getOwner() == null ? new Vec3(0, 1, 0) : original.getOwner().getUpVector(1f);
		Vector3f motion = original.getDeltaMovement().toVector3f()
			.rotateAxis((float) Math.toRadians(degrees), (float) up.x, (float) up.y, (float) up.z);
		copy.setDeltaMovement(new Vec3(motion));
		level.addFreshEntity(copy);
		AmmoDrops.watch(copy, original.getOwner());
	}

	/** A melon block that cost nothing must not turn into a real one. */
	@SubscribeEvent
	public static void onImpact(ProjectileImpactEvent event) {
		Entity entity = event.getProjectile();
		if (entity.level().isClientSide || Config.FREE_SHOTS_PLACE_BLOCKS.get()
			|| event.getRayTraceResult().getType() != HitResult.Type.BLOCK
			|| !(entity instanceof PotatoProjectileEntity projectile)
			|| !projectile.getPersistentData().getBoolean(FREE) || projectile.getProjectileType() == null
			|| !(projectile.getProjectileType().onBlockHit().orElse(null) instanceof PlaceBlockOnGround))
			return;
		event.setCanceled(true);
		projectile.discard();
	}
}
