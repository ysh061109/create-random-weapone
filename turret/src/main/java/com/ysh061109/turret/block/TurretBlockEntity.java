package com.ysh061109.turret.block;

import com.ysh061109.turret.Config;
import com.ysh061109.turret.Registrations;
import com.ysh061109.turret.TurretKind;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Holds a turret's ammo and fires it at the nearest hostile mob it can see. */
public class TurretBlockEntity extends BlockEntity {
	private static final String AMMO = "Ammo", COOLDOWN = "Cooldown";
	/** Looking for a target every tick is wasteful; every few ticks is plenty for a turret. */
	private static final int SCAN_EVERY = 4;

	private int ammo;
	private int cooldown;

	public TurretBlockEntity(BlockPos pos, BlockState state) {
		super(Registrations.TURRET_BE.get(), pos, state);
	}

	public TurretKind kind() {
		return ((TurretBlock) getBlockState().getBlock()).kind();
	}

	public int ammo() {
		return ammo;
	}

	public void addAmmo(int count) {
		ammo = Math.min(Config.MAX_AMMO.get(), ammo + count);
		setChanged();
	}

	/** Takes matching ammo from the player's inventory, up to the load size and what the turret has room for. */
	public int loadFrom(Player player) {
		Item item = kind().ammo;
		int want = Math.min(Config.MAX_AMMO.get() - ammo, Config.AMMO_PER_LOAD.get());
		if (want <= 0)
			return 0;
		int taken = 0;
		Inventory inventory = player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize() && taken < want; slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (!stack.is(item))
				continue;
			taken += inventory.removeItem(slot, Math.min(stack.getCount(), want - taken)).getCount();
		}
		addAmmo(taken);
		return taken;
	}

	/** Drops the ammo that is still inside, split into stacks the item can actually hold. */
	public void dropAmmo(Level level, BlockPos pos) {
		Item item = kind().ammo;
		int left = ammo;
		while (left > 0) {
			int count = Math.min(left, item.getMaxStackSize());
			Block.popResource(level, pos, new ItemStack(item, count));
			left -= count;
		}
		ammo = 0;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, TurretBlockEntity turret) {
		if (!(level instanceof ServerLevel server))
			return;
		turret.tick(server, pos);
	}

	private void tick(ServerLevel level, BlockPos pos) {
		System.out.println("TURRETDBG tick t=" + level.getGameTime() + " ammo=" + ammo + " cd=" + cooldown + " pos=" + pos);
		if (cooldown > 0) {
			cooldown--;
			return;
		}
		if (ammo <= 0 || level.getGameTime() % SCAN_EVERY != 0)
			return;
		// just above the block's top face: starting inside the turret itself would make every line of sight blocked
		Vec3 muzzle = Vec3.atBottomCenterOf(pos).add(0, 1.1, 0);
		LivingEntity target = findTarget(level, muzzle);
		System.out.println("TURRETDBG target=" + target + " muzzle=" + muzzle);
		if (target == null)
			return;
		if (kind() == TurretKind.ARROW)
			fireArrow(level, pos, muzzle, target);
		else
			fireFrost(level, pos, muzzle, target);
		ammo--;
		cooldown = kind().cooldownTicks();
		setChanged();
	}

	/** The nearest hostile mob inside range that the muzzle can see. */
	private static LivingEntity findTarget(ServerLevel level, Vec3 muzzle) {
		double range = Config.RANGE.get();
		LivingEntity best = null;
		double bestDistance = range * range;
		var dbgList = level.getEntitiesOfClass(Monster.class, new AABB(muzzle, muzzle).inflate(range));
		System.out.println("TURRETDBG monsters=" + dbgList.size() + " range=" + range);
		for (Monster dm : dbgList) System.out.println("TURRETDBG mob " + dm.getType() + " at " + dm.position() + " clear=" + clear(level, muzzle, dm.getEyePosition()) + " alive=" + dm.isAlive());
		for (Monster monster : level.getEntitiesOfClass(Monster.class, new AABB(muzzle, muzzle).inflate(range),
			m -> m.isAlive() && !m.isSpectator())) {
			double distance = monster.distanceToSqr(muzzle);
			if (distance > bestDistance || !clear(level, muzzle, monster.getEyePosition()))
				continue;
			best = monster;
			bestDistance = distance;
		}
		return best;
	}

	private static boolean clear(ServerLevel level, Vec3 from, Vec3 to) {
		HitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null));
		if (hit.getType() != HitResult.Type.MISS) System.out.println("TURRETDBG blocked by " + (hit instanceof net.minecraft.world.phys.BlockHitResult bh ? level.getBlockState(bh.getBlockPos()) + " at " + bh.getBlockPos() + " loc " + bh.getLocation() : hit.getType()) + " from " + from + " to " + to);
		return hit.getType() == HitResult.Type.MISS;
	}

	private void fireArrow(ServerLevel level, BlockPos pos, Vec3 muzzle, LivingEntity target) {
		Vec3 aim = target.getEyePosition().subtract(muzzle);
		Arrow arrow = new Arrow(level, muzzle.x, muzzle.y, muzzle.z);
		arrow.setBaseDamage(Config.ARROW_DAMAGE.get());
		arrow.pickup = AbstractArrow.Pickup.DISALLOWED; // the turret keeps its arrows, nobody picks these up
		arrow.shoot(aim.x, aim.y, aim.z, 1.6F, 1.0F);
		level.addFreshEntity(arrow);
		level.playSound(null, pos, SoundEvents.ARROW_SHOOT, SoundSource.BLOCKS, 0.8F, 1.2F);
	}

	/** A frost shot lands at once: a trail of snowflakes, a little damage, and a slowing chill. */
	private void fireFrost(ServerLevel level, BlockPos pos, Vec3 muzzle, LivingEntity target) {
		Vec3 end = target.getEyePosition();
		Vec3 path = end.subtract(muzzle);
		int steps = 12;
		for (int step = 1; step <= steps; step++) {
			Vec3 point = muzzle.add(path.scale(step / (double) steps));
			level.sendParticles(ParticleTypes.SNOWFLAKE, point.x, point.y, point.z, 1, 0, 0, 0, 0);
		}
		target.hurt(level.damageSources().magic(), (float) (double) Config.FROST_DAMAGE.get());
		target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, Config.FROST_SLOW_TICKS.get(), 1));
		level.playSound(null, pos, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.7F, 1.6F);
	}

	@Override
	protected void saveAdditional(CompoundTag tag) {
		super.saveAdditional(tag);
		tag.putInt(AMMO, ammo);
		tag.putInt(COOLDOWN, cooldown);
	}

	@Override
	public void load(CompoundTag tag) {
		super.load(tag);
		ammo = tag.getInt(AMMO);
		cooldown = tag.getInt(COOLDOWN);
	}
}
