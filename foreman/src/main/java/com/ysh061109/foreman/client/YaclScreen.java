package com.ysh061109.foreman.client;

import com.ysh061109.foreman.ForemanConfig;
import com.ysh061109.foreman.Skill;

import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.ForgeConfigSpec;

/** 설정 화면. YetAnotherConfigLib가 있을 때만 불립니다. */
public final class YaclScreen {
	private YaclScreen() {}

	public static Screen create(Screen parent) {
		var damage = ConfigCategory.createBuilder().name(text("category.damage"));
		for (Skill skill : Skill.values())
			if (skill != Skill.BELT)
				damage.option(slider(Component.translatable(skill.key()), ForemanConfig.DAMAGE.get(skill),
					skill.defaultDamage, 0, 40, "%s"));
		damage.option(slider(text("squash_bonus"), ForemanConfig.SQUASH_BONUS, 2, 0, 20, "+%s"));
		damage.option(slider(text("squash_seconds"), ForemanConfig.PRESS_STUN, 2, 0, 10, "%s초"));

		var cooldown = ConfigCategory.createBuilder().name(text("category.cooldown"));
		for (Skill skill : Skill.values())
			cooldown.option(slider(Component.translatable(skill.key()), ForemanConfig.COOLDOWN.get(skill),
				skill.defaultCooldown, 0, 120, "%s초"));

		var range = ConfigCategory.createBuilder().name(text("category.range"))
			.option(slider(text("grip_range"), ForemanConfig.GRIP_RANGE, 13, 4, 13, "%s칸"))
			.option(slider(text("belt_length"), ForemanConfig.BELT_LENGTH, 10, 3, 20, "%s칸"))
			.option(slider(text("belt_seconds"), ForemanConfig.BELT_SECONDS, 6, 2, 20, "%s초"))
			.option(slider(text("belt_rpm"), ForemanConfig.BELT_RPM, 160, 16, 256, "%s RPM"))
			.option(slider(text("wheel_seconds"), ForemanConfig.WHEEL_SECONDS, 3, 1, 10, "%s초"))
			.option(slider(text("ejector_seconds"), ForemanConfig.EJECTOR_SECONDS, 8, 2, 30, "%s초"));

		return YetAnotherConfigLib.createBuilder()
			.title(text("title"))
			.category(damage.build())
			.category(cooldown.build())
			.category(range.build())
			.save(() -> ForemanConfig.SPEC.save())
			.build()
			.generateScreen(parent);
	}

	private static Component text(String key) {
		return Component.translatable("foreman.config." + key);
	}

	private static Option<Integer> slider(Component name, ForgeConfigSpec.IntValue value, int def, int min, int max,
		String format) {
		return Option.<Integer>createBuilder()
			.name(name)
			.description(OptionDescription.of(text("server_note")))
			.binding(def, () -> Math.max(min, Math.min(max, value.get())), value::set)
			.controller(option -> IntegerSliderControllerBuilder.create(option).range(min, max).step(1)
				.formatValue(v -> Component.literal(String.format(format, v))))
			.build();
	}
}
