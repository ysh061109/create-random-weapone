package com.ysh061109.randomweapon.test;

import java.util.Arrays;

import com.simibubi.create.content.equipment.potatoCannon.PotatoProjectileEntity;
import com.ysh061109.randomweapon.RandomWeapon;

import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = RandomWeapon.ID)
public class Trace {
	@SubscribeEvent
	public static void onLeave(EntityLeaveLevelEvent event) {
		if (!event.getLevel().isClientSide && event.getEntity() instanceof PotatoProjectileEntity p
			&& p.getPersistentData().contains("randomweapon_copy"))
			System.out.println("TRACE " + p.getId() + " age " + p.tickCount + " " + p.getRemovalReason() + " at "
				+ p.position() + " " + Arrays.stream(new Throwable().getStackTrace()).limit(14)
					.map(String::valueOf).toList());
	}
}
