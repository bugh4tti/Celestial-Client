package com.celestial.hud;

import java.util.ArrayDeque;

/** Clics del último segundo. */
public final class ClickCounter {
	public static final ClickCounter LEFT = new ClickCounter();
	public static final ClickCounter RIGHT = new ClickCounter();

	private final ArrayDeque<Long> times = new ArrayDeque<>();

	public void click() {
		times.addLast(System.nanoTime());
		trim();
	}

	public int perSecond() {
		trim();
		return times.size();
	}

	private void trim() {
		long limit = System.nanoTime() - 1_000_000_000L;
		while (!times.isEmpty() && times.peekFirst() < limit) {
			times.removeFirst();
		}
	}
}
