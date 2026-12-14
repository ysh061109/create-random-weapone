package com.ysh061109.architect;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** The mod's own sounds, synthesized by tools/make_sounds.py. */
public final class Sounds {
	private static final DeferredRegister<SoundEvent> REGISTRY =
		DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Architect.ID);

	public static final RegistryObject<SoundEvent> UNFURL = sound("unfurl"), FLIP = sound("flip"),
		CONFIRM = sound("confirm"), FIRE = sound("fire"), HOLOGRAM = sound("hologram"), ASSEMBLE = sound("assemble"),
		CHOOSE = sound("choose"), MARCH = sound("march"), ORBIT = sound("orbit"), LAUNCH = sound("launch"),
		IMPACT = sound("impact");

	private Sounds() {}

	private static RegistryObject<SoundEvent> sound(String name) {
		return REGISTRY.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Architect.ID, name)));
	}

	public static void register(IEventBus bus) {
		REGISTRY.register(bus);
	}
}
