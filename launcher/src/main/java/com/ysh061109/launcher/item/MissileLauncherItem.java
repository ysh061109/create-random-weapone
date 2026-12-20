package com.ysh061109.launcher.item;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import com.ysh061109.launcher.Lock;
import com.ysh061109.launcher.Registrations;
import com.ysh061109.launcher.entity.MissileShot;

/**
 * 미사일 런처. 십자선에 적을 1초 두면 락온되고, 쏘면 유도 미사일이 쫓아갑니다.
 * 락온 없이 쏘거나 웅크리고 쏘면 더 빠른 직선 미사일이 나갑니다. 재장전은 3초입니다.
 */
public class MissileLauncherItem extends Item {
	public static final int RELOAD = 60;

	public MissileLauncherItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack gun = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(this))
			return InteractionResultHolder.fail(gun);
		boolean nuke = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND)
			.is(Registrations.NUKE.get());
		if (nuke && !player.getAbilities().instabuild)
			player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND).shrink(1);
		else if (!nuke && !player.getAbilities().instabuild && !takeMissile(player)) {
			if (!level.isClientSide)
				player.displayClientMessage(Component.translatable("launcher.no_missile").withStyle(ChatFormatting.RED), true);
			return InteractionResultHolder.fail(gun);
		}
		if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
			LivingEntity target = player.isShiftKeyDown() ? null : Lock.locked(sp);
			Vec3 look = player.getLookAngle();
			MissileShot missile = new MissileShot(sl, player);
			if (nuke)
				missile.setItem(new ItemStack(Registrations.NUKE.get()));
			missile.setTarget(target);
			var hit = sl.clip(new net.minecraft.world.level.ClipContext(player.getEyePosition(), player.getEyePosition().add(look.scale(200)),
				net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, player));
			if (hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS)
				missile.setAim(hit.getLocation());
			Vec3 at = player.getEyePosition().add(look.scale(1.4)).add(0, -0.15, 0);
			missile.setPos(at.x, at.y, at.z);
			missile.shoot(look.x, look.y, look.z, 0.55F, 0.0F);
			sl.addFreshEntity(missile);
			backblast(sl, player, look);
			// 어깨에 올리고 쏘면 반동이 뒤로 민다
			player.setDeltaMovement(player.getDeltaMovement().add(look.scale(-0.22)));
			player.hurtMarked = true;
		}
		player.getCooldowns().addCooldown(this, nuke ? RELOAD * 2 : RELOAD);
		return InteractionResultHolder.sidedSuccess(gun, level.isClientSide);
	}

	/** 뒤로 뿜는 불꽃과 연기(백블라스트), 포구 섬광, 발사음. 모두 모드 고유 파티클입니다. */
	private static void backblast(ServerLevel sl, Player player, Vec3 look) {
		Vec3 b = player.getEyePosition().subtract(look.scale(0.9)).add(0, -0.3, 0);
		for (int i = 0; i < 12; i++) {
			double dx = -look.x + (sl.random.nextDouble() - 0.5) * 0.5;
			double dy = -look.y + (sl.random.nextDouble() - 0.5) * 0.5;
			double dz = -look.z + (sl.random.nextDouble() - 0.5) * 0.5;
			sl.sendParticles(Registrations.FIRE.get(), b.x, b.y, b.z, 0, dx, dy, dz, 0.4);
			sl.sendParticles(Registrations.SMOKE.get(), b.x, b.y, b.z, 0, dx, dy, dz, 0.25);
		}
		Vec3 m = player.getEyePosition().add(look.scale(1.2));
		sl.sendParticles(Registrations.CORE.get(), m.x, m.y, m.z, 0, 0, 1.4, 0, 1);
		sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.4F, 0.7F);
		sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.6F, 1.6F);
		sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.0F, 0.6F);
	}

	private static boolean takeMissile(Player player) {
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack s = player.getInventory().getItem(i);
			if (s.is(Registrations.MISSILE.get())) {
				s.shrink(1);
				return true;
			}
		}
		return false;
	}

	@Override
	public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("launcher.tip1").withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("launcher.tip2").withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("launcher.tip3").withStyle(ChatFormatting.GOLD));
		tooltip.add(Component.translatable("launcher.tip4").withStyle(ChatFormatting.RED));
	}

	@Override
	public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
		consumer.accept(new net.minecraftforge.client.extensions.common.IClientItemExtensions() {
			@Override
			public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(net.minecraft.world.entity.LivingEntity entity,
				net.minecraft.world.InteractionHand hand, ItemStack stack) {
				return com.ysh061109.launcher.client.Poses.LAUNCHER;
			}
		});
	}
}
