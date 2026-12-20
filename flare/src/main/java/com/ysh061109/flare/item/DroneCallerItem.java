package com.ysh061109.flare.item;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import com.ysh061109.flare.entity.Drone;

/**
 * 관제 호출기. 자폭 드론을 주인 앞에 띄웁니다. 부담이 큰 기술이라 재사용까지 시간이 길고,
 * 부르는 순간 잠깐 느려집니다.
 */
public class DroneCallerItem extends Item {
	private static final int COOLDOWN = 60 * 20;
	private static final int SLOW_TICKS = 60;

	public DroneCallerItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(this))
			return InteractionResultHolder.fail(stack);
		if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
			if (!Drone.summon(sp)) {
				sp.displayClientMessage(Component.translatable("flare.drone_busy"), true);
				return InteractionResultHolder.fail(stack);
			}
			sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.6F);
			player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SLOW_TICKS, 0, false, false));
			player.getCooldowns().addCooldown(this, COOLDOWN);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("flare.tip.caller1"));
		tooltip.add(Component.translatable("flare.tip.caller2"));
	}

	@Override
	public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
		consumer.accept(new net.minecraftforge.client.extensions.common.IClientItemExtensions() {
			@Override
			public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(net.minecraft.world.entity.LivingEntity entity,
				net.minecraft.world.InteractionHand hand, ItemStack stack) {
				return com.ysh061109.flare.client.Poses.CALLER;
			}
		});
	}
}
