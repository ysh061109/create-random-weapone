package com.ysh061109.turret.client;

import net.minecraft.world.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import com.ysh061109.turret.Registrations;
import com.ysh061109.turret.Turret;

/** 클라이언트 전용 연결: 공병 복장 모델, 탄환과 로켓 렌더러, 폭발 파티클. */
@Mod.EventBusSubscriber(modid = Turret.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TurretClient {
	private TurretClient() {}

	@SubscribeEvent
	public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
		event.registerLayerDefinition(EngineerArmorGeometry.LAYER, EngineerArmorGeometry::create);
	}

	@SubscribeEvent
	public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerEntityRenderer(Registrations.GATLING_BULLET_ENTITY.get(),
			ctx -> new ProjectileRenderer<>(ctx, Registrations.GATLING_ROUND.get(), 0.35F));
		event.registerEntityRenderer(Registrations.ROCKET_ENTITY.get(),
			ctx -> new ProjectileRenderer<>(ctx, Registrations.MLRS_ROCKET.get(), 0.6F));
	}

	@SubscribeEvent
	public static void particles(RegisterParticleProvidersEvent event) {
		// 불꽃 덩어리: 짧고 크게 퍼짐
		event.registerSpriteSet(Registrations.BURST.get(), sprites -> new PuffParticle.Provider(sprites, 0.0F, 10, 0.9F));
		// 연기: 천천히 떠오르며 오래 남음
		event.registerSpriteSet(Registrations.SMOKE.get(), sprites -> new PuffParticle.Provider(sprites, -0.002F, 40, 0.8F));
		// 불똥: 작고 빠르게 떨어짐
		event.registerSpriteSet(Registrations.SPARK.get(), sprites -> new PuffParticle.Provider(sprites, 0.06F, 12, 0.16F));
	}
}
