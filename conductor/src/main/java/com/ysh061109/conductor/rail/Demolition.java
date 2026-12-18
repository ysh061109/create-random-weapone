package com.ysh061109.conductor.rail;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.simibubi.create.Create;
import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import com.simibubi.create.content.trains.entity.Train;
import com.ysh061109.conductor.Config;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;

/**
 * 탑승한 지 정해진 시간이 지나면 기차가 폭발합니다. 기차의 블록들이 사방으로 터져 날아가다 사라지고, 기차 자체는
 * Create 열차 목록에서 지워집니다.
 */
public final class Demolition {
	private static final int MAX_DEBRIS = 320, DEBRIS_LIFE = 44;
	private static final Map<UUID, Long> DEADLINES = new HashMap<>();

	private static final class Piece {
		final Display.BlockDisplay entity;
		Vec3 velocity;
		final double spinX, spinY;
		int left = DEBRIS_LIFE;

		Piece(Display.BlockDisplay entity, Vec3 velocity, double spinX, double spinY) {
			this.entity = entity;
			this.velocity = velocity;
			this.spinX = spinX;
			this.spinY = spinY;
		}
	}

	private static final List<Piece> PIECES = new ArrayList<>();

	private Demolition() {}

	public static void arm(ServerPlayer player) {
		int seconds = Config.LIFETIME_SECONDS.get();
		if (seconds > 0)
			DEADLINES.putIfAbsent(player.getUUID(), player.level().getGameTime() + seconds * 20L);
	}

	public static void disarm(UUID player) {
		DEADLINES.remove(player);
	}

	public static int debrisCount() {
		return PIECES.size();
	}

	public static void tick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END)
			return;
		for (Iterator<Piece> it = PIECES.iterator(); it.hasNext();) {
			Piece p = it.next();
			if (p.entity.isRemoved() || --p.left <= 0) {
				if (p.entity.level() instanceof ServerLevel level && !p.entity.isRemoved())
					level.sendParticles(ParticleTypes.POOF, p.entity.getX(), p.entity.getY(), p.entity.getZ(), 2, 0.1, 0.1, 0.1, 0.02);
				p.entity.discard();
				it.remove();
				continue;
			}
			p.velocity = p.velocity.scale(0.985).add(0, -0.055, 0);
			p.entity.setPos(p.entity.position().add(p.velocity));
			p.entity.setYRot((float) (p.entity.getYRot() + p.spinY));
			p.entity.setXRot((float) (p.entity.getXRot() + p.spinX));
		}
		if (DEADLINES.isEmpty())
			return;
		var server = event.getServer();
		for (Iterator<Map.Entry<UUID, Long>> it = DEADLINES.entrySet().iterator(); it.hasNext();) {
			var entry = it.next();
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			if (player == null || !player.isAlive()) {
				// 주인이 죽었거나 나갔으면 기차와 레일도 정리합니다
				it.remove();
				removeOwnedTrains(entry.getKey());
				continue;
			}
			long left = entry.getValue() - player.level().getGameTime();
			if (left <= 0) {
				it.remove();
				Train train = Boarding.ownTrain(player);
				if (train != null)
					explode(train, player);
				else
					removeOwnedTrains(entry.getKey());
			} else if (left <= 100 && left % 20 == 0) {
				player.displayClientMessage(Component.translatable("conductor.countdown", left / 20), true);
				player.level().playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 1f, 0.8f + (100 - left) * 0.01f);
			}
		}
	}

	/** 기차를 폭발시킵니다. 날아간 블록 조각의 수를 돌려줍니다. */
	public static int explode(Train train, ServerPlayer player) {
		ServerLevel level = player.serverLevel();
		List<Vec3> positions = new ArrayList<>();
		List<BlockState> states = new ArrayList<>();
		List<Vec3> centers = new ArrayList<>();
		for (Carriage c : train.carriages) {
			CarriageContraptionEntity entity = c.anyAvailableEntity();
			if (entity == null)
				continue;
			centers.add(entity.position().add(0, 1.2, 0));
			for (var e : entity.getContraption().getBlocks().entrySet()) {
				BlockState state = e.getValue().state();
				if (state.isAir())
					continue;
				positions.add(entity.toGlobalVector(Vec3.atCenterOf(e.getKey()), 1f));
				states.add(state);
			}
		}
		Vec3 middle = Vec3.ZERO;
		for (Vec3 c : centers)
			middle = middle.add(c);
		if (!centers.isEmpty())
			middle = middle.scale(1.0 / centers.size());

		// 객차 안의 플레이어는 내려놓고, 폭발에 다치지 않게 잠깐 지켜 줍니다
		Driver.remove(player.getUUID());
		RailFeeder.stop(player.getUUID());
		disarm(player.getUUID());
		Terrain.restore(player.getUUID());
		player.stopRiding();
		player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 4, false, false));
		train.targetSpeed = 0;

		int total = positions.size();
		int step = Math.max(1, (int) Math.ceil(total / (double) MAX_DEBRIS));
		int spawned = 0;
		var random = level.random;
		for (int i = 0; i < total; i += step) {
			Vec3 at = positions.get(i);
			Vec3 center = centers.isEmpty() ? middle : centers.get(0);
			for (Vec3 c : centers)
				if (c.distanceToSqr(at) < center.distanceToSqr(at))
					center = c;
			Vec3 away = at.subtract(center.add(0, -0.3, 0));
			if (away.lengthSqr() < 1.0e-4)
				away = new Vec3(random.nextDouble() - 0.5, 0.5, random.nextDouble() - 0.5);
			Vec3 velocity = away.normalize().scale(0.45 + random.nextDouble() * 0.7)
				.add((random.nextDouble() - 0.5) * 0.25, 0.35 + random.nextDouble() * 0.6, (random.nextDouble() - 0.5) * 0.25);
			Display.BlockDisplay display = new Display.BlockDisplay(EntityType.BLOCK_DISPLAY, level);
			display.setPos(at.subtract(0.5, 0.5, 0.5));
			CompoundTag tag = display.saveWithoutId(new CompoundTag());
			tag.put("block_state", NbtUtils.writeBlockState(states.get(i)));
			CompoundTag transformation = new CompoundTag();
			transformation.put("translation", floats(0, 0, 0));
			transformation.put("left_rotation", floats(0, 0, 0, 1));
			transformation.put("scale", floats(1, 1, 1));
			transformation.put("right_rotation", floats(0, 0, 0, 1));
			tag.put("transformation", transformation);
			tag.putInt("teleport_duration", 1);
			tag.putFloat("view_range", 2f);
			display.load(tag);
			level.addFreshEntity(display);
			PIECES.add(new Piece(display, velocity, (random.nextDouble() - 0.5) * 40, (random.nextDouble() - 0.5) * 40));
			spawned++;
		}
		for (Vec3 c : centers) {
			level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
			level.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 40, 1.5, 0.8, 1.5, 0.12);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y + 0.5, c.z, 30, 1.5, 0.8, 1.5, 0.06);
			level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 2.2f, 0.8f + random.nextFloat() * 0.3f);
		}
		player.displayClientMessage(Component.translatable("conductor.exploded"), true);

		// 기차를 Create에서 지우고, 남은 객차 엔티티도 정리합니다
		List<CarriageContraptionEntity> entities = new ArrayList<>();
		for (Carriage c : train.carriages) {
			CarriageContraptionEntity entity = c.anyAvailableEntity();
			if (entity != null)
				entities.add(entity);
		}
		Create.RAILWAYS.removeTrain(train.id);
		for (CarriageContraptionEntity entity : entities)
			entity.discard();
		return spawned;
	}

	/** 주인이 없을 때: 그 사람의 기차를 지우고 레일과 땅을 되돌립니다. */
	private static void removeOwnedTrains(UUID owner) {
		Driver.remove(owner);
		RailFeeder.stop(owner);
		List<Train> mine = new ArrayList<>();
		for (Train train : Create.RAILWAYS.trains.values())
			if (owner.equals(train.owner))
				mine.add(train);
		for (Train train : mine) {
			List<CarriageContraptionEntity> entities = new ArrayList<>();
			for (Carriage c : train.carriages) {
				CarriageContraptionEntity entity = c.anyAvailableEntity();
				if (entity != null)
					entities.add(entity);
			}
			Create.RAILWAYS.removeTrain(train.id);
			for (CarriageContraptionEntity entity : entities)
				entity.discard();
		}
		Terrain.restore(owner);
	}

	private static ListTag floats(float... values) {
		ListTag list = new ListTag();
		for (float v : values)
			list.add(FloatTag.valueOf(v));
		return list;
	}
}
