package com.ysh061109.turret.entity;

import com.ysh061109.turret.Registrations;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A bolt fired by an arrow turret. It has its own model and texture; it is never picked up again. */
public class TurretBoltEntity extends AbstractArrow {
	public TurretBoltEntity(EntityType<? extends TurretBoltEntity> type, Level level) {
		super(type, level);
	}

	public TurretBoltEntity(Level level, double x, double y, double z) {
		super(Registrations.TURRET_BOLT_ENTITY.get(), x, y, z, level);
	}

	@Override
	protected ItemStack getPickupItem() {
		return new ItemStack(Registrations.TURRET_BOLT.get());
	}
}
