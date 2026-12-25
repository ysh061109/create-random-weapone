package com.ysh061109.stoker.client;

import com.ysh061109.stoker.Skill;
import com.ysh061109.stoker.StokerConfig;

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
			if (skill != Skill.CAKE)
				damage.option(slider(Component.translatable(skill.key()), StokerConfig.DAMAGE.get(skill),
					skill.defaultDamage, 0, 40, "%s"));
		damage.option(slider(text("scorch_seconds"), StokerConfig.SCORCH_SECONDS, 3, 0, 10, "%s초"));

		var cooldown = ConfigCategory.createBuilder().name(text("category.cooldown"));
		for (Skill skill : Skill.values())
			cooldown.option(slider(Component.translatable(skill.key()), StokerConfig.COOLDOWN.get(skill),
				skill.defaultCooldown, 0, 120, "%s초"));

		var range = ConfigCategory.createBuilder().name(text("category.range"))
			.option(slider(text("breath_range"), StokerConfig.BREATH_RANGE, 7, 3, 14, "%s칸"))
			.option(slider(text("throw_range"), StokerConfig.THROW_RANGE, 14, 4, 24, "%s칸"))
			.option(slider(text("turret_range"), StokerConfig.TURRET_RANGE, 14, 5, 24, "%s칸"))
			.option(slider(text("turret_seconds"), StokerConfig.TURRET_SECONDS, 10, 3, 30, "%s초"))
			.option(slider(text("seethe_seconds"), StokerConfig.SEETHE_SECONDS, 10, 3, 30, "%s초"))
			.option(slider(text("catch_seconds"), StokerConfig.CATCH_SECONDS, 6, 0, 30, "%s초"))
			.option(slider(text("turret_health"), StokerConfig.TURRET_HEALTH, 16, 1, 100, "%s"));

		return YetAnotherConfigLib.createBuilder()
			.title(text("title"))
			.category(damage.build())
			.category(cooldown.build())
			.category(range.build())
			.save(() -> StokerConfig.SPEC.save())
			.build()
			.generateScreen(parent);
	}

	private static Component text(String key) {
		return Component.translatable("stoker.config." + key);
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
