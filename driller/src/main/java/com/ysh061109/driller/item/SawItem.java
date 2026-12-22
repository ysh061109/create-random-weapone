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

/** 원형 톱. 우클릭하면 톱날 둘이 몸 둘레를 돕니다. */
public class SawItem extends Item {
	public SawItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(this))
			return InteractionResultHolder.fail(stack);
		if (!level.isClientSide)
			Skills.sawSpin(player);
		player.getCooldowns().addCooldown(this, DrillerConfig.SAW_COOLDOWN.get() * 20);
		player.swing(hand);
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("driller.tip.saw1").withStyle(ChatFormatting.GRAY));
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
