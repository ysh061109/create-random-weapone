package com.ysh061109.turret.entity;

import com.ysh061109.turret.Registrations;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 기관포가 쏘는 탄환. 포탑이 보관하므로 다시 주워 갈 수 없습니다. */
public class GatlingBulletEntity extends AbstractArrow {
	public GatlingBulletEntity(EntityType<? extends GatlingBulletEntity> type, Level level) {
		super(type, level);
	}

	@Override
	protected ItemStack getPickupItem() {
		return new ItemStack(Registrations.GATLING_ROUND.get());
	}
}
