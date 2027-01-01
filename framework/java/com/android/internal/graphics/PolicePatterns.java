/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.graphics;

/**
 * When and how bright each light of a {@link PoliceLight} shines. A light belongs to the left or
 * the right side, and its place there goes from 0, the middle of the upper edge, to 1, the end of
 * the side. A light bar is the same line, stretched out: 0 is its middle, 1 is its end.
 *
 * <p>Names such as quad pop, picket fence, build and collapse or travelling ball are the ones that
 * the manuals of real light bars use.
 */
public final class PolicePatterns {
    public static final int OFF = 0;

    /** The left side, then the right one. */
    public static final int ALTERNATE = 1;
    /** Two flashes on the left, two on the right. */
    public static final int DOUBLE_FLASH = 2;
    /** Four short flashes on each side. */
    public static final int STROBE = 3;
    /** All lights in one color: blue, blue, red, red. */
    public static final int BOTH_SIDES = 4;
    /** The opposite corners together. */
    public static final int CROSS = 5;
    /** Two beams that go round, like the old rotating lights. */
    public static final int BEACON = 6;
    /** Lights that run down on the left and up on the right. */
    public static final int RUNNING = 7;
    /** Fast flashes on both sides, with white ones between them. */
    public static final int PURSUIT = 8;

    /** Three short flashes and a long one on each side. */
    public static final int QUAD_POP = 9;
    /** Every other module, then the ones between them. */
    public static final int PICKET_FENCE = 10;
    /** Four flashes inside, then four outside with the colors exchanged. */
    public static final int INNER_OUTER = 11;
    /** A mirror turns behind each side. */
    public static final int ROTATORS = 12;
    /** Grows from the middle to the ends, flashes three times and shrinks again. */
    public static final int BUILD_COLLAPSE = 13;
    /** A light runs to one end, which flashes three times, and then to the other. */
    public static final int TRAVELLING_BALL = 14;
    /** One light is always on, as in California, and the others flash. */
    public static final int STEADY_AND_FLASH = 15;
    /** Double flashes in the color of the right side only, outside and inside in turn. */
    public static final int EUROPEAN = 16;
    /** Every module on its own. */
    public static final int CHAOS = 17;
    /** Dim and steady, for a car on patrol. */
    public static final int CRUISE = 18;

    /** A red light that runs to and fro and leaves a tail. */
    public static final int SCANNER = 19;
    /** Two of them, which meet in the middle. */
    public static final int DOUBLE_SCANNER = 20;

    /** The amber arrow of a car that secures an accident. */
    public static final int TRAFFIC_ARROW = 21;
    /** Amber hazard lights. */
    public static final int HAZARD = 22;
    /** White lights that run towards the runway. */
    public static final int RUNWAY = 23;

    /** The flashing ones, one after the other. */
    public static final int MIXED = 24;

    public static final int NONE = 0;
    public static final int LEFT_COLOR = 1;
    public static final int RIGHT_COLOR = 2;
    public static final int WHITE = 3;
    public static final int AMBER = 4;

    /** The modules that one side of a light bar has. */
    public static final int MODULES = 10;
    /** How many lights a side has in the patterns that move without steps. */
    static final int SMOOTH_LIGHTS = 40;

    private static final int MIXED_MS = 4000;
    private static final int SMOOTH_FRAME_MS = 33;
    private static final int CRUISE_FRAME_MS = 100;
    private static final int SWEEP_MS = 850;

    /** Milliseconds, then the light of the left side (inner, outer half) and of the right one. */
    private static final int[][][] STEPS = new int[MIXED][][];

    static {
        STEPS[ALTERNATE] = join(flash(400, 1, 1, 0, 0), flash(400, 0, 0, 2, 2));
        STEPS[DOUBLE_FLASH] = join(
                flashes(2, 80, 60, 180, 1, 1, 0, 0), flashes(2, 80, 60, 180, 0, 0, 2, 2));
        STEPS[STROBE] = join(
                flashes(4, 45, 45, 150, 1, 1, 0, 0), flashes(4, 45, 45, 150, 0, 0, 2, 2));
        STEPS[BOTH_SIDES] = join(
                flashes(2, 130, 90, 200, 2, 2, 2, 2), flashes(2, 130, 90, 200, 1, 1, 1, 1));
        STEPS[CROSS] = join(
                flashes(2, 90, 60, 110, 1, 0, 0, 2), flashes(2, 90, 60, 110, 0, 1, 2, 0));
        STEPS[PURSUIT] = join(
                flashes(3, 60, 50, 90, 1, 1, 0, 0), flashes(3, 60, 50, 90, 0, 0, 2, 2),
                flash(100, 1, 2, 2, 1), flash(100, 2, 1, 1, 2), flash(100, 1, 2, 2, 1),
                flashes(1, 100, 0, 60, 2, 1, 1, 2),
                flashes(2, 50, 70, 250, 3, 3, 3, 3));
        STEPS[QUAD_POP] = join(
                flashes(3, 50, 50, 50, 1, 1, 0, 0), flashes(1, 160, 0, 90, 1, 1, 0, 0),
                flashes(3, 50, 50, 50, 0, 0, 2, 2), flashes(1, 160, 0, 90, 0, 0, 2, 2));
        STEPS[INNER_OUTER] = join(
                flashes(4, 45, 45, 120, 1, 0, 2, 0), flashes(4, 45, 45, 120, 0, 2, 0, 1));
        STEPS[STEADY_AND_FLASH] = join(
                flash(80, 1, 0, 2, 2), flash(70, 1, 0, 0, 0), flash(80, 1, 0, 2, 2),
                flash(170, 1, 0, 0, 0), flash(80, 1, 1, 0, 0), flash(70, 1, 0, 0, 0),
                flash(80, 1, 1, 0, 0), flash(170, 1, 0, 0, 0));
        STEPS[EUROPEAN] = join(
                flashes(2, 60, 60, 80, 0, 2, 0, 2), flashes(2, 60, 60, 80, 2, 0, 2, 0));
    }

    private PolicePatterns() {}

    private static int[][] flash(int on, int... lights) {
        return flashes(1, on, 0, 0, lights);
    }

    private static int[][] flashes(int count, int on, int off, int pause, int... lights) {
        final int[][] steps = new int[count * 2][];
        for (int i = 0; i < count; i++) {
            steps[i * 2] = new int[] {on, lights[0], lights[1], lights[2], lights[3]};
            steps[i * 2 + 1] = new int[] {i == count - 1 ? pause : off, 0, 0, 0, 0};
        }
        return steps;
    }

    private static int[][] join(int[][]... parts) {
        int count = 0;
        for (int[][] part : parts) count += part.length;
        final int[][] steps = new int[count][];
        int at = 0;
        for (int[][] part : parts) {
            System.arraycopy(part, 0, steps, at, part.length);
            at += part.length;
        }
        return steps;
    }

    public static boolean isStyle(int style) {
        return style > OFF && style <= MIXED;
    }

    /** The pattern that is there at this time, which is another one only for {@link #MIXED}. */
    static int resolve(int style, long time) {
        return style == MIXED ? ALTERNATE + (int) (time / MIXED_MS % CHAOS) : style;
    }

    /** How many lights of a side differ from each other. */
    static int lightsOf(int style) {
        switch (style) {
            case BEACON: case RUNNING: case ROTATORS: case SCANNER: case DOUBLE_SCANNER:
            case RUNWAY:
                return SMOOTH_LIGHTS;
            case PICKET_FENCE: case BUILD_COLLAPSE: case TRAVELLING_BALL: case CHAOS:
            case TRAFFIC_ARROW:
                return MODULES;
            default:
                return 2;
        }
    }

    /** Whether it moves without steps, so that more pictures look better. */
    public static boolean isSmooth(int style, long time) {
        final int shown = resolve(style, time);
        return shown == HAZARD || lightsOf(shown) == SMOOTH_LIGHTS;
    }

    private static int tickOf(int style) {
        switch (style) {
            case PICKET_FENCE: return 70;
            case BUILD_COLLAPSE: return 50;
            case TRAVELLING_BALL: return 35;
            case CHAOS: return 65;
            case TRAFFIC_ARROW: return 75;
            case CRUISE: return CRUISE_FRAME_MS;
            default: return 0;
        }
    }

    /** How many milliseconds the picture stays as it is, so that nobody draws it in vain. */
    public static int untilNextFrame(int style, long time) {
        final int shown = resolve(style, time);
        int left = SMOOTH_FRAME_MS;
        final int tick = tickOf(shown);
        if (tick > 0) {
            left = tick - (int) (time % tick);
        } else if (isStyle(shown) && STEPS[shown] != null) {
            final int[] rest = new int[1];
            step(STEPS[shown], time, rest);
            left = rest[0];
        }
        return style == MIXED ? Math.min(left, MIXED_MS - (int) (time % MIXED_MS)) : left;
    }

    private static int[] step(int[][] steps, long time, int[] left) {
        int total = 0;
        for (int[] step : steps) total += step[0];
        int at = (int) (time % total);
        for (int[] step : steps) {
            if (at < step[0]) {
                if (left != null) left[0] = step[0] - at;
                return step;
            }
            at -= step[0];
        }
        throw new IllegalStateException();
    }

    /**
     * @param style a resolved one, not {@link #MIXED}
     * @param side 0 for the left one, 1 for the right one
     * @param place on the side, 0 to 1
     * @param joined whether the sides are one line that meets in the middle
     * @param color gets the color, one of the constants above
     * @return the brightness, 0 to 1
     */
    static float light(int style, int side, float place, boolean joined, long time, int[] color) {
        color[0] = side == 0 ? LEFT_COLOR : RIGHT_COLOR;
        final int module = Math.min(MODULES - 1, (int) (place * MODULES));
        // Along the whole line from left to right, or down each side when they do not meet
        final float along = !joined ? place : side == 0 ? (1 - place) / 2 : (1 + place) / 2;
        final int tick = tickOf(style);
        final long n = tick > 0 ? time / tick : 0;
        switch (style) {
            case BEACON: {
                // Clockwise: outwards on the right, inwards on the left
                final float turn = part(time, 1600);
                final float at = side == 1 ? place / 2 : 1 - place / 2;
                final float first = beam(at - turn);
                final float second = beam(at - turn - 0.5f);
                color[0] = first > second ? LEFT_COLOR : RIGHT_COLOR;
                return Math.max(first, second);
            }
            case RUNNING: {
                final float at = (side == 0 ? place : 1 - place) * 3 - part(time, 900);
                // Bright at the head, which goes forward, and dark behind it
                return Math.max(0, (at - (float) Math.floor(at)) * 1.8f - 0.8f);
            }
            case PICKET_FENCE: {
                final int at = (int) (n % 8);
                return at % 2 == 0 && at / 4 == module % 2 ? 1 : 0;
            }
            case ROTATORS:
                return Math.max(mirror(place, part(time, 760)),
                        mirror(place, part(time + 380, 760)));
            case BUILD_COLLAPSE: {
                final int at = (int) (n % 29);
                if (at < 10) return module < at ? 0.7f : module == at ? 1 : 0;
                if (at < 16) return at % 2 == 1 ? 1 : 0;
                return module < 26 - at ? 0.85f : 0;
            }
            case TRAVELLING_BALL: {
                final int at = (int) (n % 29);
                final boolean back = n / 29 % 2 == 1;
                final float way = back ? 1 - along : along;
                if (at >= 20) return way > 0.5f && at % 3 != 2 ? 1 : 0;
                final float behind = (at + 0.5f) / 20 - way;
                if (Math.abs(behind) < 0.03f) return 1;
                return behind > 0 && behind < 0.08f ? 0.45f
                        : behind > 0 && behind < 0.14f ? 0.18f : 0;
            }
            case CHAOS: {
                final float chance = hash(n * 31 + module * 7 + side * 131);
                if (chance > 0.97f) {
                    color[0] = WHITE;
                    return 1;
                }
                if (hash(n * 17 + module * 13 + side * 57) < 0.25f) {
                    color[0] = side == 0 ? RIGHT_COLOR : LEFT_COLOR;
                }
                return chance < 0.42f ? 1 : 0;
            }
            case CRUISE:
                return 0.34f + 0.12f * (float) Math.sin(2 * Math.PI * part(time, 4000));
            case SCANNER:
                color[0] = LEFT_COLOR;
                return scan(along, time);
            case DOUBLE_SCANNER: {
                if (!joined) return scan(side == 0 ? place : 1 - place, time);
                final float first = scan(along, time);
                final float second = scan(1 - along, time);
                color[0] = Math.min(first, second) > 0.6f ? WHITE
                        : first > second ? LEFT_COLOR : RIGHT_COLOR;
                return Math.max(first, second);
            }
            case TRAFFIC_ARROW: {
                color[0] = AMBER;
                final int at = (int) (n % 16);
                final float way = joined ? along : 1 - place;
                if (at >= 13) return 0;
                if (at >= 10) return 1;
                return way < at / 10f ? 0.75f : way < (at + 1) / 10f ? 1 : 0;
            }
            case HAZARD: {
                color[0] = AMBER;
                final float at = time % 760;
                // A bulb needs a moment to get bright, and another one to go out
                return at < 380 ? 1 - (float) Math.exp(-at / 45)
                        : (float) Math.exp(-(at - 380) / 70);
            }
            case RUNWAY: {
                color[0] = WHITE;
                final float ahead = 1 - place - (part(time, 900) * 1.4f - 0.1f);
                final float run = (float) Math.exp(ahead < 0 ? ahead / 0.13f
                        : -(ahead / 0.03f) * (ahead / 0.03f));
                return Math.max(run, module % 2 == 0 ? 0.14f : 0);
            }
            default: {
                color[0] = step(STEPS[style], time, null)[1 + side * 2 + (place < 0.5f ? 0 : 1)];
                return color[0] == NONE ? 0 : 1;
            }
        }
    }

    private static float part(long time, int round) {
        return (time % round) / (float) round;
    }

    private static float beam(float distance) {
        final float d = (distance - (float) Math.floor(distance + 0.5f)) / 0.11f;
        return (float) Math.exp(-d * d);
    }

    /** The light of a mirror that turns outwards, brightest when it looks at you. */
    private static float mirror(float place, float turn) {
        final float d = (place - (turn * 1.6f - 0.3f)) / 0.17f;
        final float towards = (float) Math.sin(Math.PI * turn);
        return (float) Math.exp(-d * d) * (0.3f + 0.7f * towards * towards);
    }

    /** The light is there twice in a round, on the way out and back, and fades after that. */
    private static float scan(float along, long time) {
        final int round = 2 * SWEEP_MS;
        final float now = time % round;
        final float out = along * SWEEP_MS;
        final float since = Math.min((now - out + round) % round, (now + out) % round);
        final float head = now < SWEEP_MS ? now / SWEEP_MS : 2 - now / SWEEP_MS;
        final float d = (along - head) / 0.035f;
        return Math.max((float) Math.exp(-since / 150), (float) Math.exp(-d * d));
    }

    private static float hash(long seed) {
        final double value = Math.sin(seed * 12.9898 + 78.233) * 43758.5453;
        return (float) (value - Math.floor(value));
    }
}
