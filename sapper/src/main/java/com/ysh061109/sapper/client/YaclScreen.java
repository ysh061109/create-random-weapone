package com.ysh061109.sapper.client;

import com.ysh061109.sapper.SapperConfig;
import com.ysh061109.sapper.Skill;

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
		var charges = ConfigCategory.createBuilder().name(text("category.charges"));
		var recharge = ConfigCategory.createBuilder().name(text("category.recharge"));
		for (Skill skill : Skill.values()) {
			Component name = Component.translatable(skill.key());
			if (skill.isMine()) {
				damage.option(slider(name, SapperConfig.DAMAGE.get(skill), skill.defaultDamage, 0, 60, "%s"));
				charges.option(slider(name, SapperConfig.CHARGES.get(skill), skill.defaultCharges, 1, 16, "%s개"));
			}
			recharge.option(slider(name, SapperConfig.RECHARGE.get(skill), skill.defaultRecharge, 0, 120, "%s초"));
		}
		var field = ConfigCategory.createBuilder().name(text("category.field"))
			.option(slider(text("max_mines"), SapperConfig.MAX_MINES, 8, 1, 32, "%s개"))
			.option(slider(text("life_seconds"), SapperConfig.LIFE_SECONDS, 120, 10, 600, "%s초"))
			.option(slider(text("throw_range"), SapperConfig.THROW_RANGE, 20, 4, 40, "%s칸"))
			.option(slider(text("bind_seconds"), SapperConfig.BIND_SECONDS, 3, 1, 10, "%s초"));

		return YetAnotherConfigLib.createBuilder()
			.title(text("title"))
			.category(damage.build())
			.category(charges.build())
			.category(recharge.build())
			.category(field.build())
			.save(() -> SapperConfig.SPEC.save())
			.build()
			.generateScreen(parent);
	}

	private static Component text(String key) {
		return Component.translatable("sapper.config." + key);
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
