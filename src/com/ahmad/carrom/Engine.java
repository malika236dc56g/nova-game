package com.ahmad.carrom;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class Engine {
    public static final double SIZE = 1000;
    public static final double WALL_MIN = 72;
    public static final double WALL_MAX = 928;
    public static final double COIN_R = 26;
    public static final double STRIKER_R = 34;
    public static final double POCKET_R = 52;
    public static final double BASE_Y1 = 815;
    public static final double BASE_Y2 = 185;
    public static final double BASE_X_MIN = 275;
    public static final double BASE_X_MAX = 725;

    public static final int WHITE = 0;
    public static final int BLACK = 1;
    public static final int QUEEN = 2;

    public static final int PHASE_AIM = 0;
    public static final int PHASE_MOVING = 1;
    public static final int PHASE_OVER = 2;

    public static class Coin {
        public int id;
        public int type;
        public double x, y, vx, vy;
        public boolean active = true;
        public Coin(int id, int type, double x, double y) {
            this.id = id; this.type = type; this.x = x; this.y = y;
        }
        public double radius() { return COIN_R; }
    }

    public final List<Coin> coins = new ArrayList<>();
    public Coin striker = new Coin(99, 3, 500, BASE_Y1);
    public int turn = 1;
    public int score1 = 0;
    public int score2 = 0;
    public int score3 = 0; // 3-player mode: individual scores
    public int phase = PHASE_AIM;
    public int queenPending = 0; // player who must cover queen on next shot
    public int winner = 0; // winning team: 1 = white, 2 = black
    public int numPlayers = 2;
    public int connectedCount = 1; // network: phones in the room (host sets this)
    public String message = "Player 1 to play";

    private final List<Integer> pocketedThisShot = new ArrayList<>();
    private boolean strikerPocketed = false;
    private int pocketedOwnTotal1 = 0;
    private int pocketedOwnTotal2 = 0;
    private boolean queenPocketedThisShot = false;

    public Engine() { reset(); }

    public void reset(int players) {
        numPlayers = (players == 3 || players == 4) ? players : 2;
        reset();
    }

    public void reset() {
        coins.clear();
        int id = 0;
        coins.add(new Coin(id++, QUEEN, 500, 500));
        // inner ring: 6 coins alternating
        for (int i = 0; i < 6; i++) {
            double a = Math.PI / 6 + i * Math.PI / 3;
            int type = (i % 2 == 0) ? WHITE : BLACK;
            coins.add(new Coin(id++, type, 500 + 56 * Math.cos(a), 500 + 56 * Math.sin(a)));
        }
        // outer ring: 12 coins alternating
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            int type = (i % 2 == 0) ? BLACK : WHITE;
            coins.add(new Coin(id++, type, 500 + 110 * Math.cos(a), 500 + 110 * Math.sin(a)));
        }
        turn = 1; score1 = 0; score2 = 0; score3 = 0; phase = PHASE_AIM;
        queenPending = 0; winner = 0;
        pocketedOwnTotal1 = 0; pocketedOwnTotal2 = 0;
        message = "Player 1 to play";
        placeStriker(500);
    }

    /** 2P/4P: team 1 = white (P1 & P3), team 2 = black (P2 & P4).
     *  3P: everyone plays for themselves, team = player number. */
    public int team(int player) {
        if (numPlayers == 3) return player;
        return (player % 2 == 1) ? 1 : 2;
    }

    public int scoreOf(int team) {
        return team == 1 ? score1 : team == 2 ? score2 : score3;
    }

    private void addScore(int team, int delta) {
        if (team == 1) score1 = Math.max(0, score1 + delta);
        else if (team == 2) score2 = Math.max(0, score2 + delta);
        else score3 = Math.max(0, score3 + delta);
    }
    public int ownType(int player) { return team(player) == 1 ? WHITE : BLACK; }
    public int nextPlayer(int player) { return player % numPlayers + 1; }

    /**
     * Striker centre for a player at baseline position s (275..725).
     * P1 bottom, P2 right, P3 top, P4 left.
     */
    public static double[] strikerPos(int player, double s) {
        double v = clamp(s, BASE_X_MIN, BASE_X_MAX);
        switch (player) {
            case 2: return new double[]{BASE_Y1, v};
            case 3: return new double[]{v, BASE_Y2};
            case 4: return new double[]{BASE_Y2, v};
            default: return new double[]{v, BASE_Y1};
        }
    }

    public void placeStriker(double s) {
        striker.active = true;
        striker.vx = 0; striker.vy = 0;
        double[] pos = strikerPos(turn, s);
        striker.x = pos[0];
        striker.y = pos[1];
    }

    public boolean shoot(double strikerX, double angle, double power) {
        if (phase != PHASE_AIM) return false;
        placeStriker(strikerX);
        double speed = 350 + clamp(power, 0, 1) * 1900;
        striker.vx = Math.cos(angle) * speed;
        striker.vy = Math.sin(angle) * speed;
        pocketedThisShot.clear();
        strikerPocketed = false;
        queenPocketedThisShot = false;
        phase = PHASE_MOVING;
        message = "Shot in progress...";
        return true;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static final double[][] POCKETS = {
        {WALL_MIN + 6, WALL_MIN + 6}, {WALL_MAX - 6, WALL_MIN + 6},
        {WALL_MIN + 6, WALL_MAX - 6}, {WALL_MAX - 6, WALL_MAX - 6}
    };

    private boolean inPocket(double x, double y) {
        for (double[] p : POCKETS) {
            double dx = x - p[0], dy = y - p[1];
            if (dx * dx + dy * dy < POCKET_R * POCKET_R) return true;
        }
        return false;
    }

    /** Advance physics. Returns true on the tick everything stops. */
    public boolean update(double dt) {
        if (phase != PHASE_MOVING) return false;
        int steps = 4;
        double sdt = dt / steps;
        for (int s = 0; s < steps; s++) stepPhysics(sdt);
        if (allStopped()) {
            resolveShot();
            return true;
        }
        return false;
    }

    private boolean allStopped() {
        if (striker.active && (Math.abs(striker.vx) > 1 || Math.abs(striker.vy) > 1)) return false;
        for (Coin c : coins) {
            if (c.active && (Math.abs(c.vx) > 1 || Math.abs(c.vy) > 1)) return false;
        }
        return true;
    }

    private void stepPhysics(double dt) {
        List<Coin> bodies = new ArrayList<>();
        if (striker.active) bodies.add(striker);
        for (Coin c : coins) if (c.active) bodies.add(c);

        for (Coin b : bodies) {
            b.x += b.vx * dt;
            b.y += b.vy * dt;
            double sp = Math.hypot(b.vx, b.vy);
            if (sp > 0) {
                double ns = Math.max(0, sp - 460 * dt - sp * 0.45 * dt);
                if (ns < 6) ns = 0;
                b.vx *= ns / sp; b.vy *= ns / sp;
            }
            if (inPocket(b.x, b.y)) {
                b.active = false; b.vx = 0; b.vy = 0;
                if (b == striker) strikerPocketed = true;
                else {
                    pocketedThisShot.add(b.type);
                    if (b.type == QUEEN) queenPocketedThisShot = true;
                }
                continue;
            }
            double r = (b == striker) ? STRIKER_R : COIN_R;
            if (b.x < WALL_MIN + r) { b.x = WALL_MIN + r; b.vx = Math.abs(b.vx) * 0.78; }
            if (b.x > WALL_MAX - r) { b.x = WALL_MAX - r; b.vx = -Math.abs(b.vx) * 0.78; }
            if (b.y < WALL_MIN + r) { b.y = WALL_MIN + r; b.vy = Math.abs(b.vy) * 0.78; }
            if (b.y > WALL_MAX - r) { b.y = WALL_MAX - r; b.vy = -Math.abs(b.vy) * 0.78; }
        }

        for (int i = 0; i < bodies.size(); i++) {
            for (int j = i + 1; j < bodies.size(); j++) {
                Coin a = bodies.get(i), b = bodies.get(j);
                if (!a.active || !b.active) continue;
                double ra = (a == striker) ? STRIKER_R : COIN_R;
                double rb = (b == striker) ? STRIKER_R : COIN_R;
                double dx = b.x - a.x, dy = b.y - a.y;
                double dist = Math.hypot(dx, dy);
                double min = ra + rb;
                if (dist > 0 && dist < min) {
                    double nx = dx / dist, ny = dy / dist;
                    double ma = (a == striker) ? 1.7 : 1.0;
                    double mb = (b == striker) ? 1.7 : 1.0;
                    double overlap = min - dist;
                    a.x -= nx * overlap * (mb / (ma + mb));
                    a.y -= ny * overlap * (mb / (ma + mb));
                    b.x += nx * overlap * (ma / (ma + mb));
                    b.y += ny * overlap * (ma / (ma + mb));
                    double rvx = b.vx - a.vx, rvy = b.vy - a.vy;
                    double vn = rvx * nx + rvy * ny;
                    if (vn < 0) {
                        double e = 0.94;
                        double impulse = -(1 + e) * vn / (1 / ma + 1 / mb);
                        a.vx -= impulse * nx / ma; a.vy -= impulse * ny / ma;
                        b.vx += impulse * nx / mb; b.vy += impulse * ny / mb;
                    }
                }
            }
        }
    }

    private int countActive(int type) {
        int n = 0;
        for (Coin c : coins) if (c.active && c.type == type) n++;
        return n;
    }

    private void respawnCoin(int type) {
        for (Coin c : coins) {
            if (!c.active && c.type == type) {
                // find a free spot near centre
                double[][] spots = {{500,500},{500,440},{500,560},{440,500},{560,500},{440,440},{560,560},{440,560},{560,440},{500,380},{500,620}};
                for (double[] s : spots) {
                    boolean free = true;
                    for (Coin o : coins) {
                        if (o.active && Math.hypot(o.x - s[0], o.y - s[1]) < COIN_R * 2 + 2) { free = false; break; }
                    }
                    if (free) { c.x = s[0]; c.y = s[1]; c.vx = 0; c.vy = 0; c.active = true; return; }
                }
                c.x = 500; c.y = 380; c.vx = 0; c.vy = 0; c.active = true;
                return;
            }
        }
    }

    private void resolveShot() {
        int shooter = turn;
        int shooterTeam = team(shooter);
        int other = nextPlayer(shooter);
        int otherTeam = numPlayers == 3 ? 0 : 3 - shooterTeam;
        int own = ownType(shooter);
        int ownPocketed = 0, oppPocketed = 0;
        for (int t : pocketedThisShot) {
            if (numPlayers == 3) {
                if (t != QUEEN) ownPocketed++; // 3P: any coin scores for the shooter
            } else if (t == own) ownPocketed++;
            else if (t != QUEEN) oppPocketed++;
        }
        StringBuilder msg = new StringBuilder();
        boolean keepTurn = false;

        if (strikerPocketed) {
            // Foul: -10, own coins from this shot come back, turn passes.
            addScore(shooterTeam, -10);
            if (numPlayers == 3) {
                for (int t : pocketedThisShot) if (t != QUEEN) respawnCoin(t);
            } else {
                for (int i = 0; i < ownPocketed; i++) respawnCoin(own);
            }
            if (queenPocketedThisShot) { respawnCoin(QUEEN); queenPending = 0; }
            if (oppPocketed > 0) {
                addScore(otherTeam, oppPocketed * 10);
            }
            msg.append("Foul! Striker pocketed, -10. ");
            turn = other;
        } else {
            if (ownPocketed > 0) {
                addScore(shooterTeam, ownPocketed * 10);
                keepTurn = true;
                msg.append("Coin pocketed! +").append(ownPocketed * 10).append(" ");
            }
            if (oppPocketed > 0) {
                addScore(otherTeam, oppPocketed * 10);
                msg.append("Opponent coin pocketed, opponent +").append(oppPocketed * 10).append(" ");
            }
            // Queen handling
            if (queenPocketedThisShot) {
                if (ownPocketed > 0) {
                    addScore(shooterTeam, 30);
                    queenPending = 0;
                    msg.append("Queen covered! +30 ");
                } else {
                    queenPending = shooter;
                    keepTurn = true;
                    msg.append("Queen pocketed! Pocket your own coin next shot to cover her. ");
                }
            } else if (queenPending == shooter) {
                if (ownPocketed > 0) {
                    addScore(shooterTeam, 30);
                    queenPending = 0;
                    msg.append("Queen covered! +30 ");
                } else {
                    queenPending = 0;
                    respawnCoin(QUEEN);
                    msg.append("Queen not covered, she returns to the centre. ");
                }
            }
            if (!keepTurn) turn = other;
        }

        boolean finished = numPlayers == 3
                ? (countActive(WHITE) == 0 && countActive(BLACK) == 0)
                : (countActive(WHITE) == 0 || countActive(BLACK) == 0);
        if (finished && queenPending == 0) {
            phase = PHASE_OVER;
            if (numPlayers == 3) {
                int best = Math.max(score1, Math.max(score2, score3));
                int leaders = (score1 == best ? 1 : 0) + (score2 == best ? 1 : 0)
                        + (score3 == best ? 1 : 0);
                winner = leaders > 1 ? 0
                        : (score1 == best ? 1 : score2 == best ? 2 : 3);
            } else {
                winner = score1 == score2 ? 0 : (score1 > score2 ? 1 : 2);
            }
            msg.append(winner == 0 ? "Match drawn!"
                    : numPlayers == 4
                            ? ((winner == 1 ? "White team (P1+P3)" : "Black team (P2+P4)")
                                    + " wins the match!")
                            : ("Player " + winner + " wins the match!"));
            message = msg.toString();
            striker.active = false;
            return;
        }
        phase = PHASE_AIM;
        msg.append("Player ").append(turn).append(" to play");
        if (queenPending == turn) msg.append(" — cover the queen!");
        message = msg.toString();
        placeStriker(500);
    }

    // ---- Snapshot sync (host -> guest) ----
    public String encode() {
        StringBuilder sb = new StringBuilder("STATE ");
        sb.append(turn).append(' ').append(score1).append(' ').append(score2).append(' ')
          .append(score3).append(' ')
          .append(phase).append(' ').append(queenPending).append(' ').append(winner).append(' ')
          .append(numPlayers).append(' ').append(connectedCount).append(' ');
        sb.append(fmt(striker.x)).append(' ').append(fmt(striker.y)).append(' ')
          .append(striker.active ? 1 : 0).append(' ');
        for (Coin c : coins) {
            sb.append(c.id).append(',').append(c.type).append(',')
              .append(fmt(c.x)).append(',').append(fmt(c.y)).append(',')
              .append(c.active ? 1 : 0).append(';');
        }
        sb.append(' ').append(message.replace('\n', ' '));
        return sb.toString();
    }

    private static String fmt(double v) {
        return String.format(Locale.US, "%.1f", v);
    }

    public void decode(String line) {
        // STATE turn s1 s2 s3 phase queenPending winner numPlayers connected sx sy sActive coins message
        String[] parts = line.split(" ", 14);
        if (parts.length < 13) return;
        turn = Integer.parseInt(parts[1]);
        score1 = Integer.parseInt(parts[2]);
        score2 = Integer.parseInt(parts[3]);
        score3 = Integer.parseInt(parts[4]);
        phase = Integer.parseInt(parts[5]);
        queenPending = Integer.parseInt(parts[6]);
        winner = Integer.parseInt(parts[7]);
        numPlayers = Integer.parseInt(parts[8]);
        connectedCount = Integer.parseInt(parts[9]);
        striker.x = Double.parseDouble(parts[10]);
        striker.y = Double.parseDouble(parts[11]);
        String[] toks = line.split(" ");
        striker.active = "1".equals(toks[12]);
        String coinPart = toks[13];
        coins.clear();
        for (String entry : coinPart.split(";")) {
            if (entry.isEmpty()) continue;
            String[] f = entry.split(",");
            Coin c = new Coin(Integer.parseInt(f[0]), Integer.parseInt(f[1]),
                    Double.parseDouble(f[2]), Double.parseDouble(f[3]));
            c.active = "1".equals(f[4]);
            coins.add(c);
        }
        StringBuilder m = new StringBuilder();
        for (int i = 14; i < toks.length; i++) {
            if (i > 14) m.append(' ');
            m.append(toks[i]);
        }
        if (m.length() > 0) message = m.toString();
    }
}
