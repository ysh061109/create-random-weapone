package com.ysh061109.wrenchpuzzle.client;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Create의 안산암 케이스(이어진 그림판) 나무 면을 원하는 크기로 이어 붙이고, 테두리만 황동 케이스의 황동 선
 * (바깥 갈색 선, 노란 선, 안쪽 어두운 선)으로 두른 바탕 그림. 게임 안에서 Create의 그림 파일을 읽어 만들기 때문에
 * 그림 파일을 이 모드에 복사해 넣지 않습니다.
 */
public final class CasingPanel {
	private static final ResourceLocation ANDESITE = new ResourceLocation("create", "textures/block/andesite_casing_connected.png");
	/** 이어진 그림판에서 선이 하나도 없는 나무 면(64×14). */
	private static final int SRC_X = 48, SRC_Y = 98, SRC_W = 64, SRC_H = 14;
	/** 황동 케이스 테두리의 세 줄, 바깥에서 안쪽으로. */
	private static final int[] BRASS_LINE = {rgb(158, 105, 71), rgb(255, 235, 140), rgb(41, 26, 16)};

	private static final Map<Long, ResourceLocation> CACHE = new HashMap<>();
	private static NativeImage source;

	private CasingPanel() {}

	private static int rgb(int r, int g, int b) {
		return 0xFF000000 | b << 16 | g << 8 | r; // NativeImage는 ABGR
	}

	/** 크기별로 한 번만 만들어 두고 다시 씁니다. */
	public static ResourceLocation get(int w, int h) {
		long key = (long) w << 32 | h;
		ResourceLocation found = CACHE.get(key);
		if (found != null)
			return found;
		NativeImage image = new NativeImage(w, h, false);
		NativeImage src = source();
		for (int y = 0; y < h; y++)
			for (int x = 0; x < w; x++) {
				int color = src == null ? rgb(122, 90, 52) : src.getPixelRGBA(SRC_X + x % SRC_W, SRC_Y + y % SRC_H);
				int edge = Math.min(Math.min(x, w - 1 - x), Math.min(y, h - 1 - y));
				if (edge < BRASS_LINE.length)
					color = BRASS_LINE[edge];
				image.setPixelRGBA(x, y, color);
			}
		ResourceLocation id = new ResourceLocation("wrenchpuzzle", "gen/casing_" + w + "x" + h);
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(image));
		CACHE.put(key, id);
		return id;
	}

	private static NativeImage source() {
		if (source != null)
			return source;
		try (var in = Minecraft.getInstance().getResourceManager().getResource(ANDESITE).orElseThrow().open()) {
			source = NativeImage.read(in);
		} catch (IOException | RuntimeException e) {
			return null; // Create의 그림이 없으면 단색으로 대신
		}
		return source;
	}
}

