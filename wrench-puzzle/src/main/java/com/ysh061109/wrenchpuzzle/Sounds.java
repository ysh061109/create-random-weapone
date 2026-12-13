package com.ysh061109.wrenchpuzzle;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** The mod's own sounds, synthesized by tools/make_sounds.py. */
public final class Sounds {
	private static final DeferredRegister<SoundEvent> REGISTRY =
		DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, WrenchPuzzle.ID);

	public static final RegistryObject<SoundEvent> START = sound("start"), TURN = sound("turn"), LINK = sound("link"),
		GRAB = sound("grab"), HIT_OK = sound("hit_ok"), HIT_BAD = sound("hit_bad"), SMASH = sound("smash"),
		WARN = sound("warn"), SHAKE = sound("shake"), SUCCESS = sound("success"), FAIL = sound("fail"),
		LAUNCH = sound("launch"), WHOOSH = sound("whoosh"), IMPACT = sound("impact"), BANK = sound("bank"),
		CHARGE = sound("charge");

	private Sounds() {}

	private static RegistryObject<SoundEvent> sound(String name) {
		return REGISTRY.register(name,
			() -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WrenchPuzzle.ID, name)));
	}

	public static void register(IEventBus bus) {
		REGISTRY.register(bus);
	}
}
