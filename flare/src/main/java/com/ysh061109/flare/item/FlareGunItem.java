package com.ysh061109.flare.item;

import java.util.List;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import com.ysh061109.flare.Registrations;
import com.ysh061109.flare.entity.FlareShot;

/**
 * 플레어건. 살상력은 없고, 맞힌 적에게 표식만 남깁니다.
 * 우클릭은 빠르게 한 발, 웅크리고 우클릭은 조명 지대를 만듭니다(재장전이 길어요).
 */
public class FlareGunItem extends Item {
	private static final int SHOT_COOLDOWN = 20;
	private static final int ZONE_COOLDOWN = 200;

	public FlareGunItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack gun = player.getItemInHand(hand);
		if (player.getCooldowns().isOnCooldown(this))
			return InteractionResultHolder.fail(gun);
		boolean zone = player.isShiftKeyDown();
		if (!player.getAbilities().instabuild && !takeShell(player)) {
			if (!level.isClientSide)
				player.displayClientMessage(Component.translatable("flare.no_shell"), true);
			return InteractionResultHolder.fail(gun);
		}
		if (level instanceof ServerLevel sl) {
			FlareShot shot = new FlareShot(sl, player, zone);
			shot.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.4F, 1.0F);
			sl.addFreshEntity(shot);
			sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 0.9F, zone ? 0.6F : 1.3F);
			// 총구에서 붉은 연기가 한 덩이로 뿜어져 나온다(실물 조명탄의 발화 연기).
			Vec3 muzzle = player.getEyePosition().add(player.getLookAngle().scale(0.8)).add(0, -0.2, 0);
			sl.sendParticles(FlareShot.RED_SMOKE, muzzle.x, muzzle.y, muzzle.z, 24, 0.12, 0.12, 0.12, 0.02);
			sl.sendParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, 12, 0.1, 0.1, 0.1, 0.02);
		}
		player.getCooldowns().addCooldown(this, zone ? ZONE_COOLDOWN : SHOT_COOLDOWN);
		return InteractionResultHolder.sidedSuccess(gun, level.isClientSide);
	}

	private static boolean takeShell(Player player) {
		Inventory inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (s.is(Registrations.FLARE_SHELL.get())) {
				s.shrink(1);
				return true;
			}
		}
		return false;
	}

	@Override
	public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("flare.tip.gun1"));
		tooltip.add(Component.translatable("flare.tip.gun2"));
		tooltip.add(Component.translatable("flare.tip.gun3"));
	}

	@Override
	public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
		consumer.accept(new net.minecraftforge.client.extensions.common.IClientItemExtensions() {
			@Override
			public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(net.minecraft.world.entity.LivingEntity entity,
				net.minecraft.world.InteractionHand hand, ItemStack stack) {
				return com.ysh061109.flare.client.Poses.GUN;
			}
		});
	}
}
