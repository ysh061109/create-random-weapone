package com.ysh061109.smith.item;

import java.util.List;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.ysh061109.smith.Forge;
import com.ysh061109.smith.Weapon;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeMod;

/** 벼려낸 무기: 공격력은 높고 내구도는 아주 낮습니다. 부서지는 순간 재료를 돌려줍니다. */
public class ForgedWeapon extends Item {
	private final Weapon weapon;
	private Multimap<Attribute, AttributeModifier> modifiers; // 속성 등록이 끝난 뒤 처음 쓸 때 만듭니다

	public ForgedWeapon(Weapon weapon, Properties properties) {
		super(properties);
		this.weapon = weapon;
	}

	private Multimap<Attribute, AttributeModifier> build() {
		ImmutableMultimap.Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();
		builder.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Weapon modifier", weapon.damage - 1.0, AttributeModifier.Operation.ADDITION));
		builder.put(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID, "Weapon modifier", weapon.speed - 4.0, AttributeModifier.Operation.ADDITION));
		if (weapon.reach > 0)
			builder.put(ForgeMod.ENTITY_REACH.get(), new AttributeModifier(java.util.UUID.nameUUIDFromBytes(("smith_reach_" + weapon.id).getBytes()), "Weapon reach", weapon.reach, AttributeModifier.Operation.ADDITION));
		if (weapon.knockback > 0)
			builder.put(Attributes.ATTACK_KNOCKBACK, new AttributeModifier(java.util.UUID.nameUUIDFromBytes(("smith_kb_" + weapon.id).getBytes()), "Weapon knockback", weapon.knockback, AttributeModifier.Operation.ADDITION));
		return builder.build();
	}

	public Weapon weapon() {
		return weapon;
	}

	@Override
	public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
		if (slot == EquipmentSlot.MAINHAND) {
			if (modifiers == null)
				modifiers = build();
			return modifiers;
		}
		return super.getDefaultAttributeModifiers(slot);
	}

	@Override
	public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		if (!(attacker instanceof Player player) || player.getAbilities().instabuild)
			return true;
		if (stack.getDamageValue() + 1 >= stack.getMaxDamage()) {
			Forge.refund(player, weapon);
			stack.shrink(1);
		} else {
			stack.setDamageValue(stack.getDamageValue() + 1);
		}
		return true;
	}

	@Override
	public boolean mineBlock(ItemStack stack, Level level, net.minecraft.world.level.block.state.BlockState state, net.minecraft.core.BlockPos pos, LivingEntity miner) {
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("smith.tip.weapon1", String.format("%.2f", weapon.damage).replaceAll("0+$", "").replaceAll("\\.$", ""), weapon.durability).withStyle(ChatFormatting.RED));
		tooltip.add(Component.translatable("smith.tip.weapon2").withStyle(ChatFormatting.GRAY));
	}
}
