package com.ysh061109.cola;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/** 민트 사탕을 넣어 던진 콜라병. 어디든 닿으면 터져서 콜라 간헐천이 솟습니다. */
public class ThrownCola extends ThrowableItemProjectile {
	public ThrownCola(EntityType<? extends ThrownCola> type, Level level) {
		super(type, level);
	}

	public ThrownCola(Level level, LivingEntity owner) {
		super(Registrations.THROWN_COLA.get(), owner, level);
	}

	@Override
	protected Item getDefaultItem() {
		return Registrations.COLA.get();
	}

	@Override
	public void tick() {
		super.tick();
		if (level() instanceof ServerLevel server)
			server.sendParticles(Registrations.FOAM.get(), getX(), getY() + 0.2, getZ(), 2, 0.08, 0.08, 0.08, 0.02);
	}

	@Override
	protected void onHit(HitResult result) {
		super.onHit(result);
		if (level() instanceof ServerLevel server) {
			Geyser.start(server, position(), getOwner() instanceof LivingEntity owner ? owner : null);
			discard();
		}
	}
}
