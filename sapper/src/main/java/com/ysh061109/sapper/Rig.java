package com.ysh061109.sapper;

import java.util.ArrayList;
import java.util.List;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * 부품 묶음을 놓는 좌표계. 바깥에서는 언제나 세계 좌표로 말합니다. 타고 있는 사람이 있으면 그 사람 기준의
 * 자리로 바꿔 놓으므로, 걷고 뛰어도 장비가 뒤처지지 않습니다.
 */
public class Rig {
	private final ServerLevel level;
	private final Entity vehicle;
	private final Vec3 spawn;
	private final List<Ghost> ghosts = new ArrayList<>();

	public Rig(ServerLevel level, Vec3 spawn) {
		this.level = level;
		this.vehicle = null;
		this.spawn = spawn;
	}

	public Rig(ServerLevel level, Entity vehicle) {
		this.level = level;
		this.vehicle = vehicle;
		this.spawn = vehicle.position();
	}

	public Ghost add(String id) {
		Ghost ghost = Ghost.spawn(level, spawn, id, vehicle);
		ghosts.add(ghost);
		return ghost;
	}

	private Vec3 origin() {
		return vehicle == null ? spawn : vehicle.position().add(0, vehicle.getPassengersRidingOffset(), 0);
	}

	/** 모델의 가운데(8,8,8 픽셀)가 at에 오도록, 모델의 축이 basis가 되도록 놓습니다. */
	public void put(Ghost ghost, Vec3 at, Quaternionf basis, double scale, int ticks) {
		Vec3 o = at.subtract(origin());
		// 아이템 디스플레이는 반 바퀴 돌려 그리므로 그만큼 더해 둡니다
		ghost.move(new Vector3f((float) o.x, (float) o.y, (float) o.z), new Quaternionf(basis).rotateY((float) Math.PI),
			(float) Math.max(0.001, scale), ticks);
	}

	/** 모델의 원점(0,0,0 픽셀: 관절의 축)이 pivot에 오도록 놓습니다. */
	public void joint(Ghost ghost, Vec3 pivot, Quaternionf basis, double scale, int ticks) {
		Vector3f half = new Vector3f(0.5f, 0.5f, 0.5f).mul((float) scale).rotate(basis);
		put(ghost, pivot.add(half.x, half.y, half.z), basis, scale, ticks);
	}

	public void remove() {
		ghosts.forEach(Ghost::remove);
		ghosts.clear();
	}

	public List<Ghost> ghosts() {
		return ghosts;
	}
}
