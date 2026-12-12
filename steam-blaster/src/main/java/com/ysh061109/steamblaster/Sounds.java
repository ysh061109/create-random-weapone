package com.ysh061109.steamblaster;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** The mod's own sounds, synthesized by tools/make_sounds.py. */
public final class Sounds {
	private static final DeferredRegister<SoundEvent> REGISTRY =
		DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, SteamBlaster.ID);

	public static final RegistryObject<SoundEvent> START = sound("start"), BUILD = sound("build"),
		COMBO = sound("combo"), TICK = sound("tick"), WHISTLE = sound("whistle"), BOOM = sound("boom"),
		FIZZLE = sound("fizzle"), SHAKE = sound("shake");

	private Sounds() {}

	private static RegistryObject<SoundEvent> sound(String name) {
		return REGISTRY.register(name,
			() -> SoundEvent.createVariableRangeEvent(new ResourceLocation(SteamBlaster.ID, name)));
	}

	public static void register(IEventBus bus) {
		REGISTRY.register(bus);
	}
}
