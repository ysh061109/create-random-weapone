package com.ysh061109.driller.item;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import com.ysh061109.driller.DrillerConfig;
import com.ysh061109.driller.Skills;

/** 전동 드릴. 우클릭은 드릴 찌르기, 웅크리고 우클릭은 드릴 불도저입니다. */
public class DrillItem extends Item {
	public DrillItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(this))
			return InteractionResultHolder.fail(stack);
		boolean bulldoze = player.isShiftKeyDown();
		if (!level.isClientSide) {
			if (bulldoze)
				Skills.bulldoze(player);
			else
				Skills.stab(player);
		}
		int seconds = bulldoze ? DrillerConfig.BULLDOZE_COOLDOWN.get() : DrillerConfig.STAB_COOLDOWN.get();
		player.getCooldowns().addCooldown(this, seconds * 20);
		player.swing(hand);
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("driller.tip.drill1").withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("driller.tip.drill2").withStyle(ChatFormatting.GOLD));
	}

	@Override
	public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
		consumer.accept(new net.minecraftforge.client.extensions.common.IClientItemExtensions() {
			@Override
			public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(net.minecraft.world.entity.LivingEntity entity,
				InteractionHand hand, ItemStack stack) {
				return com.ysh061109.driller.client.Poses.TOOL;
			}
		});
	}
}
