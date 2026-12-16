package com.ysh061109.conductor.rail;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

/**
 * 조종기로 고를 수 있는 기차 종류. 구조물 파일마다 레일 종류, 정거장이 붙을 자리, 조립 방향이 다릅니다.
 *
 * @param assemblyLocal 구조물 안에서 정거장 쪽 맨 앞 대차에서 뒤로 가는 방향(Create가 조립하며 훑는 방향)
 * @param stationTrack  구조물 안에서 정거장이 붙을 레일(맨 앞 대차 바로 앞)
 * @param gluedByFile   구조물 파일에 슈퍼글루가 들어 있는지. 없으면 glueRanges로 객차마다 글루를 붙입니다.
 */
public enum TrainType {
	/** 레일이 좁은 일반 Create 레일 위를 달리는 기차. 파일에 글루가 없어서 객차 4칸을 직접 묶습니다. */
	TWO_LINE("cola_train", "create:track", Direction.NORTH, new BlockPos(2, 0, 50), new BlockPos(5, 6, 53), false,
		new int[][] {{0, 11}, {12, 24}, {25, 38}, {39, 52}}),
	/** Steam 'n' Rails의 넓은 레일 위를 달리는 기차. 글루가 파일에 들어 있습니다. */
	ONE_LINE("cola_train_1line", "railways:track_create_andesite_wide", Direction.EAST, new BlockPos(2, 0, 2), new BlockPos(46, 7, 5), true, null);

	public final ResourceLocation structure;
	public final ResourceLocation track;
	public final Direction assemblyLocal;
	public final BlockPos stationTrack, size;
	public final boolean gluedByFile;
	public final int[][] glueRanges;

	TrainType(String structure, String track, Direction assemblyLocal, BlockPos stationTrack, BlockPos size, boolean gluedByFile, int[][] glueRanges) {
		this.structure = new ResourceLocation("conductor", structure);
		this.track = new ResourceLocation(track);
		this.assemblyLocal = assemblyLocal;
		this.stationTrack = stationTrack;
		this.size = size;
		this.gluedByFile = gluedByFile;
		this.glueRanges = glueRanges;
	}

	public String translationKey() {
		return "conductor.train." + name().toLowerCase(java.util.Locale.ROOT);
	}

	public TrainType next() {
		TrainType[] all = values();
		return all[(ordinal() + 1) % all.length];
	}

	public static TrainType byOrdinal(int i) {
		TrainType[] all = values();
		return i >= 0 && i < all.length ? all[i] : TWO_LINE;
	}
}
