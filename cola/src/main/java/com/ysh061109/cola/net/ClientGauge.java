package com.ysh061109.cola.net;

/** 클라이언트가 마지막으로 받은 탄산 게이지. 서버에서는 쓰이지 않습니다. */
public final class ClientGauge {
	public static volatile float value;

	private ClientGauge() {}
}
