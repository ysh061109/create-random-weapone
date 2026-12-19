package com.ysh061109.smith.item;

import java.util.List;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.ysh061109.smith.Forge;
import com.ysh061109.smith.Skills;
import com.ysh061109.smith.Weapon;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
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

/** 벼려낸 무기: 공격력은 철 검과 다이아 검 사이, 내구도는 아주 낮습니다. 우클릭으로 무기마다 다른 스킬을 씁니다. */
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

	/** 한 번 쓸 때마다 내구도가 1 닳고, 마지막 내구도를 쓰면 부서지며 재료의 절반을 돌려줍니다. */
	public void wear(Player player, ItemStack stack) {
		if (player.getAbilities().instabuild)
			return;
		if (stack.getDamageValue() + 1 >= stack.getMaxDamage()) {
			Forge.refund(player, weapon);
			stack.shrink(1);
		} else {
			stack.setDamageValue(stack.getDamageValue() + 1);
		}
	}

	@Override
	public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		if (attacker instanceof Player player) {
			wear(player, stack);
			// 맞힌 순간의 소리와 불꽃: 무기마다 소리 높이와 무게를 다르게 합니다
			if (player.level() instanceof ServerLevel level) {
				boolean heavy = weapon == Weapon.HAMMER || weapon == Weapon.AXE;
				level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(), heavy ? 12 : 8, 0.25, 0.3, 0.25, 0.3);
				if (weapon == Weapon.HAMMER)
					level.sendParticles(ParticleTypes.POOF, target.getX(), target.getY(0.5), target.getZ(), 4, 0.3, 0.2, 0.3, 0.02);
				float pitch = switch (weapon) { case HAMMER -> 0.7f; case AXE -> 0.9f; case SWORD -> 1.2f; case SPEAR -> 1.4f; };
				level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, heavy ? 1.0f : 0.8f, pitch);
			}
		}
		return true;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(this))
			return InteractionResultHolder.fail(stack);
		if (level.isClientSide) {
			// 클라이언트: 스킬 동작 연출만 (판정은 서버)
			DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.ysh061109.smith.client.Feel.skillTask(weapon));
		} else if (player instanceof ServerPlayer sp) {
			Skills.cast(sp, weapon);
			wear(player, stack);
			player.swing(hand, true); // 다른 플레이어에게도 팔이 휘둘러지는 기본 동작이 보이도록
		}
		return InteractionResultHolder.consume(stack);
	}

	@Override
	public boolean mineBlock(ItemStack stack, Level level, net.minecraft.world.level.block.state.BlockState state, net.minecraft.core.BlockPos pos, LivingEntity miner) {
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("smith.tip.weapon1", String.valueOf(weapon.damage), weapon.durability).withStyle(ChatFormatting.RED));
		tooltip.add(Component.translatable("smith.tip.skill", Component.translatable("smith.skill." + weapon.skill()), Component.translatable("smith.skill." + weapon.skill() + ".desc")).withStyle(ChatFormatting.GOLD));
		tooltip.add(Component.translatable("smith.tip.weapon2").withStyle(ChatFormatting.GRAY));
	}
}
