package com.ahmad.carrom;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Intelligent carrom bot. It plans like a player: for every coin and pocket
 * it works out the ghost-ball aim, then actually simulates the shot in a
 * copy of the engine and scores the result (coins pocketed, queen, fouls,
 * opponent coins gifted, and how good the position left behind is).
 * The best simulated shot is played, with a tiny human-like error.
 */
public class Bot {
    private static final double[][] POCKETS = {{78, 78}, {922, 78}, {78, 922}, {922, 922}};

    /** Returns {strikerBaselinePos, angle, power} for the player whose turn it is. */
    public static double[] bestShot(Engine engine, Random random) {
        int me = engine.turn;
        int myTeam = engine.team(me);
        int ownType = engine.ownType(me);
        double[] base = Engine.strikerPos(me, 500);
        // direction from my baseline toward the centre
        double forwardX = 500 - base[0], forwardY = 500 - base[1];
        double fLen = Math.hypot(forwardX, forwardY);
        forwardX /= fLen; forwardY /= fLen;

        List<double[]> candidates = new ArrayList<>(); // {pos, angle, power, heuristic}
        for (Engine.Coin coin : engine.coins) {
            if (!coin.active) continue;
            boolean isQueen = coin.type == Engine.QUEEN;
            if (coin.type != ownType && !isQueen) continue;
            if (isQueen && engine.queenPending != 0) continue;
            for (double[] pocket : POCKETS) {
                double dx = coin.x - pocket[0], dy = coin.y - pocket[1];
                double distCoinPocket = Math.hypot(dx, dy);
                double ghostX = coin.x + dx / distCoinPocket * (Engine.COIN_R + Engine.STRIKER_R - 3);
                double ghostY = coin.y + dy / distCoinPocket * (Engine.COIN_R + Engine.STRIKER_R - 3);
                // striker baseline position: project ghost point onto my baseline axis
                double sPos;
                if (me % 2 == 1) sPos = ghostX; else sPos = ghostY;
                if (sPos < Engine.BASE_X_MIN + 4 || sPos > Engine.BASE_X_MAX - 4) continue;
                double[] strikerAt = Engine.strikerPos(me, sPos);
                double ax = ghostX - strikerAt[0], ay = ghostY - strikerAt[1];
                double distStrikerGhost = Math.hypot(ax, ay);
                if (distStrikerGhost < 40) continue;
                // shot must travel generally forward, not backwards off the baseline
                double dotForward = (ax * forwardX + ay * forwardY) / distStrikerGhost;
                if (dotForward < 0.25) continue;
                // cut angle: striker direction vs coin direction
                double coinDirX = -dx / distCoinPocket, coinDirY = -dy / distCoinPocket;
                double cut = (ax * coinDirX + ay * coinDirY) / distStrikerGhost;
                if (cut < 0.35) continue; // too thin a cut
                // blocked paths?
                if (pathBlocked(engine, strikerAt[0], strikerAt[1], ghostX, ghostY, coin)) continue;
                if (pathBlocked(engine, coin.x, coin.y, pocket[0], pocket[1], coin)) continue;
                double angle = Math.atan2(ay, ax);
                double power = clamp(0.34 + distStrikerGhost / 1500 + distCoinPocket / 1900, 0.38, 0.92);
                double heuristic = cut * 2.2
                        - distCoinPocket / 700.0
                        - distStrikerGhost / 1600.0
                        + (isQueen ? 0.9 : 0);
                candidates.add(new double[]{sPos, angle, power, heuristic});
            }
        }

        // fallback: hit the nearest own coin toward the centre
        if (candidates.isEmpty()) {
            Engine.Coin nearest = null;
            double best = Double.MAX_VALUE;
            for (Engine.Coin coin : engine.coins) {
                if (!coin.active || coin.type != ownType) continue;
                double d = Math.hypot(coin.x - base[0], coin.y - base[1]);
                if (d < best) { best = d; nearest = coin; }
            }
            if (nearest == null) {
                return new double[]{500, Math.atan2(forwardY, forwardX), 0.6};
            }
            double sPos = clamp(me % 2 == 1 ? nearest.x : nearest.y,
                    Engine.BASE_X_MIN + 4, Engine.BASE_X_MAX - 4);
            double[] strikerAt = Engine.strikerPos(me, sPos);
            double angle = Math.atan2(nearest.y - strikerAt[1], nearest.x - strikerAt[0]);
            candidates.add(new double[]{sPos, angle, 0.62, 0});
        }

        candidates.sort((a, b) -> Double.compare(b[3], a[3]));
        int tryCount = Math.min(candidates.size(), 14);

        double[] bestShot = null;
        double bestValue = -Double.MAX_VALUE;
        for (int i = 0; i < tryCount; i++) {
            double[] cand = candidates.get(i);
            for (double powerScale : new double[]{1.0, 0.82, 1.18}) {
                double power = clamp(cand[2] * powerScale, 0.3, 0.97);
                double value = simulate(engine, myTeam, cand[0], cand[1], power)
                        + cand[3] * 2.0;
                if (value > bestValue) {
                    bestValue = value;
                    bestShot = new double[]{cand[0], cand[1], power};
                }
            }
        }
        // tiny human-like error so it is strong, not a robot
        bestShot[1] += (random.nextDouble() - 0.5) * 0.008;
        bestShot[2] = clamp(bestShot[2] + (random.nextDouble() - 0.5) * 0.03, 0.3, 0.97);
        return bestShot;
    }

    /** Simulate a shot in a cloned engine and score how good it is for myTeam. */
    private static double simulate(Engine engine, int myTeam, double sPos,
                                   double angle, double power) {
        Engine sim = new Engine();
        sim.decode(engine.encode());
        sim.connectedCount = engine.connectedCount;
        int myBefore = sim.scoreOf(myTeam);
        int oppBefore = sim.scoreOf(3 - myTeam);
        if (!sim.shoot(sPos, angle, power)) return -1000;
        int ticks = 0;
        while (sim.phase == Engine.PHASE_MOVING && ticks < 1500) {
            sim.update(1.0 / 60.0);
            ticks++;
        }
        double value = (sim.scoreOf(myTeam) - myBefore) * 3.0
                - (sim.scoreOf(3 - myTeam) - oppBefore) * 3.0;
        if (sim.phase == Engine.PHASE_OVER) {
            value += sim.winner == myTeam ? 200 : sim.winner == 0 ? 0 : -200;
        }
        if (sim.queenPending == myTeam) value += 18; // queen waiting to be covered by me
        // position left behind: my coins near pockets good, opponent's bad
        int ownType = myTeam == 1 ? Engine.WHITE : Engine.BLACK;
        for (Engine.Coin c : sim.coins) {
            if (!c.active) continue;
            double nearestPocket = Double.MAX_VALUE;
            for (double[] p : POCKETS) {
                nearestPocket = Math.min(nearestPocket, Math.hypot(c.x - p[0], c.y - p[1]));
            }
            double closeness = Math.max(0, 1.0 - nearestPocket / 520.0);
            if (c.type == ownType) value += closeness * 2.2;
            else if (c.type != Engine.QUEEN) value -= closeness * 1.6;
            else value += closeness * 1.2;
        }
        return value;
    }

    private static boolean pathBlocked(Engine engine, double x1, double y1,
                                       double x2, double y2, Engine.Coin ignore) {
        double dx = x2 - x1, dy = y2 - y1;
        double len = Math.hypot(dx, dy);
        if (len < 1) return false;
        dx /= len; dy /= len;
        for (Engine.Coin c : engine.coins) {
            if (!c.active || c == ignore) continue;
            double rx = c.x - x1, ry = c.y - y1;
            double proj = rx * dx + ry * dy;
            if (proj < Engine.COIN_R || proj > len - Engine.COIN_R) continue;
            double perp = Math.abs(rx * dy - ry * dx);
            if (perp < Engine.COIN_R * 1.7) return true;
        }
        return false;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
