package com.ysh061109.randomweapon;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class Sounds {
	private static final DeferredRegister<SoundEvent> REGISTRY =
		DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, RandomWeapon.ID);

	public static final RegistryObject<SoundEvent> LEVER = sound("lever"), TICK = sound("tick"),
		STOP = sound("stop"), RISER = sound("riser"), WIN_SMALL = sound("win_small"),
		WIN_BIG = sound("win_big"), JACKPOT = sound("jackpot"), COIN = sound("coin"),
		MAGNET_PULL = sound("magnet_pull"), MAGNET_SNAP = sound("magnet_snap");

	private Sounds() {}

	private static RegistryObject<SoundEvent> sound(String name) {
		return REGISTRY.register(name,
			() -> SoundEvent.createVariableRangeEvent(new ResourceLocation(RandomWeapon.ID, name)));
	}

	public static void register(IEventBus bus) {
		REGISTRY.register(bus);
	}
}
