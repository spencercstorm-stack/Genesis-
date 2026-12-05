package com.genesishearts.backpack;

import java.util.ArrayList;
import java.util.List;

/**
 * Where the backpack panels sit next to a window (176 px wide for most screens). Packs up to 27 slots get one 3-wide panel on
 * the left; bigger packs split evenly across both sides. Coordinates are relative to the window's top-left corner.
 */
public final class BackpackPanel {
	public static final int WINDOW_WIDTH = 176;
	public static final int COLUMNS = 3;
	public static final int WIDTH = COLUMNS * 18 + 14;
	public static final int GAP = 4;
	/** Title bar: 3 px border, the 16 px pack icon (with 1 px either side), then the slot grid. */
	public static final int TITLE_HEIGHT = 23;
	private static final int OFF_SCREEN = -10000;

	private BackpackPanel() {
	}

	public record Rect(int x, int y, int width, int height, int firstSlot, int slotCount, boolean left) {
		public boolean contains(double px, double py) {
			return px >= x && py >= y && px < x + width && py < y + height;
		}
	}

	public static int leftCount(int capacity) {
		return capacity <= 27 ? capacity : capacity / 2;
	}

	public static List<Rect> panels(int capacity, int windowWidth, int windowHeight) {
		List<Rect> list = new ArrayList<>();
		int left = leftCount(capacity);
		int right = capacity - left;
		if (left > 0) {
			list.add(rect(-(WIDTH + GAP), left, 0, windowHeight, true));
		}
		if (right > 0) {
			list.add(rect(windowWidth + GAP, right, left, windowHeight, false));
		}
		return list;
	}

	private static Rect rect(int x, int count, int first, int windowHeight, boolean left) {
		int rows = (count + COLUMNS - 1) / COLUMNS;
		int height = TITLE_HEIGHT + rows * 18 + 7;
		return new Rect(x, (windowHeight - height) / 2, WIDTH, height, first, count, left);
	}

	/** Item position (x, y) for backpack slot {@code index}; unused slots are parked off screen. */
	public static int[] slotPosition(int index, int capacity, int windowWidth, int windowHeight) {
		for (Rect r : panels(capacity, windowWidth, windowHeight)) {
			if (index >= r.firstSlot() && index < r.firstSlot() + r.slotCount()) {
				int i = index - r.firstSlot();
				return new int[] {r.x() + 8 + (i % COLUMNS) * 18, r.y() + TITLE_HEIGHT + (i / COLUMNS) * 18};
			}
		}
		return new int[] {OFF_SCREEN, OFF_SCREEN};
	}
}
