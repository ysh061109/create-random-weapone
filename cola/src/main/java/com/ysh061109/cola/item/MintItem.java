package com.ysh061109.cola.item;

import java.util.List;

import javax.annotation.Nullable;

import com.ysh061109.cola.Fx;
import com.ysh061109.cola.Registrations;
import com.ysh061109.cola.ThrownCola;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** 반대 손의 콜라병에 사탕을 쏟아 넣고 곧바로 던집니다. */
public class MintItem extends Item {
	public static final int DURATION = 28;

	public MintItem(Properties properties) {
		super(properties);
	}

	@Override
	public UseAnim getUseAnimation(ItemStack stack) {
		return UseAnim.NONE;
	}

	@Override
	public int getUseDuration(ItemStack stack) {
		return DURATION;
	}

	private static ItemStack bottle(Player player, InteractionHand hand) {
		ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
		return other.getItem() instanceof ColaItem && !(other.hasTag() && other.getTag().getBoolean("Open")) ? other : ItemStack.EMPTY;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (bottle(player, hand).isEmpty()) {
			if (!level.isClientSide)
				player.displayClientMessage(Component.translatable("cola.need_bottle"), true);
			return InteractionResultHolder.fail(stack);
		}
		player.startUsingItem(hand);
		return InteractionResultHolder.consume(stack);
	}

	@Override
	public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
		if (!(level instanceof ServerLevel server))
			return;
		int elapsed = DURATION - remaining;
		if (elapsed % 6 == 4) {
			Vec3 look = entity.getLookAngle();
			Vec3 mouth = entity.getEyePosition().add(look.scale(0.8)).add(0, -0.1, 0);
			// 사탕이 병 입구로 떨어집니다
			Fx.fly(server, new ItemStack(Registrations.MINT_CANDY.get()), mouth.add(0, 0.45, 0),
				new Vec3(0, -0.04, 0), 9, 0.025, 0.35f, 18f);
			com.ysh061109.cola.net.Network.near(server, mouth.x, mouth.y, mouth.z, new com.ysh061109.cola.net.Network.Column(mouth.x, mouth.y, mouth.z, 0.12f, true));
			server.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 1.2f + elapsed * 0.02f);
		}
		if (elapsed > 12 && elapsed % 3 == 0) {
			Vec3 look = entity.getLookAngle();
			Vec3 mouth = entity.getEyePosition().add(look.scale(0.8));
			com.ysh061109.cola.net.Network.near(server, mouth.x, mouth.y, mouth.z, new com.ysh061109.cola.net.Network.Column(mouth.x, mouth.y, mouth.z, 0.05f + elapsed * 0.01f, false));
		}
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
		if (level.isClientSide || !(entity instanceof Player player))
			return stack;
		InteractionHand used = player.getUsedItemHand();
		ItemStack bottle = bottle(player, used);
		if (bottle.isEmpty())
			return stack;
		throwCola(player);
		if (!player.getAbilities().instabuild) {
			bottle.shrink(1);
			stack.shrink(1);
		}
		return stack;
	}

	/** 사탕이 든 콜라병을 시선 방향으로 던집니다. 시험에서도 직접 부릅니다. */
	public static ThrownCola throwCola(Player player) {
		Level level = player.level();
		ThrownCola cola = new ThrownCola(level, player);
		cola.setItem(new ItemStack(Registrations.COLA.get()));
		cola.shootFromRotation(player, player.getXRot(), player.getYRot(), -4f, 1.35f, 1f);
		level.addFreshEntity(cola);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.6f, 0.9f);
		return cola;
	}

	@Override
	public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("cola.tip.mint").withStyle(net.minecraft.ChatFormatting.GRAY));
	}
}
