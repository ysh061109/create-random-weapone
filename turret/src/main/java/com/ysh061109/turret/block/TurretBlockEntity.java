package com.ysh061109.turret.block;

import com.ysh061109.turret.Config;
import com.ysh061109.turret.Registrations;
import com.ysh061109.turret.TurretKind;
import com.ysh061109.turret.entity.GatlingBulletEntity;
import com.ysh061109.turret.entity.RocketEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.AbstractArrow;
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

/** 포탑의 탄약을 담고, 볼 수 있는 가장 가까운 적대 몹에게 발사합니다. */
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
		Item item = kind().ammo();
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
		Item item = kind().ammo();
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
		if (cooldown > 0) {
			cooldown--;
			return;
		}
		if (ammo <= 0 || level.getGameTime() % SCAN_EVERY != 0)
			return;
		// just above the block's top face: starting inside the turret itself would make every line of sight blocked
		Vec3 muzzle = Vec3.atBottomCenterOf(pos).add(0, 1.1, 0);
		LivingEntity target = findTarget(level, muzzle);
		if (target == null)
			return;
		if (kind() == TurretKind.GATLING)
			fireGatling(level, pos, muzzle, target);
		else
			fireRocket(level, pos, muzzle, target);
		ammo--;
		cooldown = kind().cooldownTicks();
		setChanged();
	}

	/** The nearest hostile mob inside range that the muzzle can see. */
	private static LivingEntity findTarget(ServerLevel level, Vec3 muzzle) {
		double range = Config.RANGE.get();
		LivingEntity best = null;
		double bestDistance = range * range;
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
		return hit.getType() == HitResult.Type.MISS;
	}

	/** 기관포: 탄환을 빠르게 한 발 쏘고, 총구에서 불꽃과 불똥이 튑니다. */
	private void fireGatling(ServerLevel level, BlockPos pos, Vec3 muzzle, LivingEntity target) {
		Vec3 aim = target.getEyePosition().subtract(muzzle);
		GatlingBulletEntity bullet = new GatlingBulletEntity(Registrations.GATLING_BULLET_ENTITY.get(), level);
		bullet.setPos(muzzle.x, muzzle.y, muzzle.z);
		bullet.setBaseDamage(Config.GATLING_DAMAGE.get());
		bullet.pickup = AbstractArrow.Pickup.DISALLOWED; // 포탑이 탄을 보관하므로 주워 갈 수 없습니다
		bullet.shoot(aim.x, aim.y, aim.z, 3.2F, 1.5F);
		level.addFreshEntity(bullet);
		level.sendParticles(Registrations.BURST.get(), muzzle.x, muzzle.y, muzzle.z, 3, 0.05, 0.05, 0.05, 0.01);
		level.sendParticles(Registrations.SPARK.get(), muzzle.x, muzzle.y, muzzle.z, 6, 0.1, 0.1, 0.1, 0.15);
		level.playSound(null, pos, SoundEvents.DISPENSER_DISPENSE, SoundSource.BLOCKS, 0.9F, 1.4F);
	}

	/** MLRS: 로켓 한 발을 발사합니다. 꼬리의 연기는 로켓이 직접 만듭니다. */
	private void fireRocket(ServerLevel level, BlockPos pos, Vec3 muzzle, LivingEntity target) {
		Vec3 aim = target.getEyePosition().subtract(muzzle);
		RocketEntity rocket = new RocketEntity(Registrations.ROCKET_ENTITY.get(), level);
		rocket.setPos(muzzle.x, muzzle.y, muzzle.z);
		rocket.shoot(aim.x, aim.y, aim.z, 1.1F, 0.0F);
		level.addFreshEntity(rocket);
		level.sendParticles(Registrations.BURST.get(), muzzle.x, muzzle.y, muzzle.z, 10, 0.15, 0.15, 0.15, 0.03);
		level.sendParticles(Registrations.SMOKE.get(), muzzle.x, muzzle.y, muzzle.z, 16, 0.2, 0.2, 0.2, 0.02);
		level.playSound(null, pos, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.BLOCKS, 1.2F, 0.9F);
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
