package com.ahmad.carrom;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.widget.SeekBar;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public class MainActivity extends Activity implements GameView.Listener {
    private static final int MODE_LOCAL = 0;
    private static final int MODE_CPU = 1;
    private static final int MODE_HOST = 2;
    private static final int MODE_GUEST = 3;
    private static final int PORT = 7777;
    private static final UUID BT_UUID_REAL = UUID.fromString("8f3a2b10-5c4d-4e6f-9a1b-c0ffee000001");

    private Engine engine = new Engine();
    private GameView gameView;
    private TextView statusView;
    private TextView menuStatus;
    private LinearLayout menuLayout;
    private LinearLayout gameLayout;
    private FrameLayout root;

    private int mode = MODE_LOCAL;
    private int myPlayer = 1;
    private boolean connected = false;
    private boolean waitingForPeer = false;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Random random = new Random();

    // transport
    private Socket wifiSocket;
    private ServerSocket serverSocket;
    private BluetoothSocket btSocket;
    private BluetoothServerSocket btServer;
    private BufferedReader in;
    private BufferedWriter out;
    private Thread readerThread;
    private volatile boolean transportOpen = false;
    private final java.util.concurrent.BlockingQueue<String> writeQueue =
            new java.util.concurrent.LinkedBlockingQueue<>();
    private Thread writerThread;
    private int loopGeneration = 0;
    private long lastAimSent = 0;
    private int tickCount = 0;
    private boolean physicsRunning = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
        showMenu();
    }

    // ---------------- UI ----------------
    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable gradient(int[] colors, float radiusDp) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, colors);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private GradientDrawable cardBg(int[] colors, float radiusDp,
                                    int strokeColor, float strokeDp) {
        GradientDrawable g = gradient(colors, radiusDp);
        if (strokeDp > 0) g.setStroke(dp(strokeDp), strokeColor);
        return g;
    }

    private TextView label(String text, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private View modeCard(String title, String subtitle, int[] colors,
                          boolean darkText, String icon, View.OnClickListener click) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(22), dp(18), dp(18), dp(18));
        card.setBackground(cardBg(colors, 26, Color.argb(70, 255, 255, 255), 1));
        card.setElevation(dp(8));
        card.setClickable(true);
        card.setFocusable(true);
        TypedValue ripple = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true);
        card.setForeground(getDrawable(ripple.resourceId));
        card.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(7), 0, dp(7));
        card.setLayoutParams(lp);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        int main = darkText ? Color.parseColor("#2A1458") : Color.WHITE;
        int sub = darkText ? Color.parseColor("#5B3A8E") : Color.argb(215, 255, 255, 255);
        texts.addView(label(title, 21, main, true));
        TextView s = label(subtitle, 13.5f, sub, false);
        s.setPadding(0, dp(3), 0, 0);
        texts.addView(s);
        card.addView(texts);

        TextView badge = label(icon, 19, darkText ? Color.parseColor("#FFC24B") : Color.WHITE, true);
        badge.setGravity(Gravity.CENTER);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(darkText ? Color.parseColor("#2A1458") : Color.argb(55, 255, 255, 255));
        badge.setBackground(circle);
        badge.setLayoutParams(new LinearLayout.LayoutParams(dp(46), dp(46)));
        card.addView(badge);
        return card;
    }

    private Button pillButton(String text, int[] colors, int textColor) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(16);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(textColor);
        b.setAllCaps(false);
        b.setBackground(cardBg(colors, 30, Color.argb(60, 255, 255, 255), 1));
        b.setElevation(dp(6));
        b.setPadding(dp(10), dp(13), dp(10), dp(13));
        return b;
    }

    private LinearLayout scoreCard(int player) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setElevation(dp(7));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(player == 1 ? 0 : dp(6), 0, player == 1 ? dp(6) : 0, 0);
        card.setLayoutParams(lp);

        CharacterView avatar = new CharacterView(this, player == 1 ? 0 : 1);
        avatar.headOnly = true;
        avatar.setLayoutParams(new LinearLayout.LayoutParams(dp(52), dp(52)));
        card.addView(avatar);
        if (player == 1) avatar1 = avatar; else avatar2 = avatar;

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(10), 0, 0, 0);
        TextView name = label("", 16, Color.WHITE, true);
        texts.addView(name);
        LinearLayout scoreRow = new LinearLayout(this);
        scoreRow.setOrientation(LinearLayout.HORIZONTAL);
        scoreRow.setGravity(Gravity.BOTTOM);
        TextView num = label("0", 30, Color.parseColor("#FFC24B"), true);
        scoreRow.addView(num);
        TextView pts = label(" points", 12.5f, Color.parseColor("#C4B5FD"), false);
        pts.setPadding(0, 0, 0, dp(6));
        scoreRow.addView(pts);
        texts.addView(scoreRow);
        TextView coins = label(player == 1 ? "White coins" : "Black coins",
                11.5f, Color.parseColor("#A78BFA"), false);
        texts.addView(coins);
        card.addView(texts);
        if (player == 1) { name1 = name; scoreNum1 = num; }
        else { name2 = name; scoreNum2 = num; }
        return card;
    }

    private void buildUi() {
        root = new FrameLayout(this);
        root.setBackground(gradient(new int[]{Color.parseColor("#241254"),
                Color.parseColor("#150A38"), Color.parseColor("#0B0620")}, 0));

        // ---------- Menu ----------
        ScrollView scroll = new ScrollView(this);
        menuLayout = new LinearLayout(this);
        menuLayout.setOrientation(LinearLayout.VERTICAL);
        menuLayout.setPadding(dp(20), dp(22), dp(20), dp(26));

        HeroView hero = new HeroView(this);
        hero.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(300)));
        menuLayout.addView(hero);

        menuStatus = label("", 14.5f, Color.parseColor("#A7F3D0"), true);
        menuStatus.setGravity(Gravity.CENTER);
        menuStatus.setPadding(dp(6), dp(14), dp(6), dp(4));
        menuLayout.addView(menuStatus);

        menuLayout.addView(modeCard("Play vs Computer", "Challenge the computer",
                new int[]{Color.parseColor("#FFD97A"), Color.parseColor("#FF9E2C")},
                true, "▶", v -> startLocal(MODE_CPU)));
        menuLayout.addView(modeCard("2 Players, One Phone", "Take turns on this device",
                new int[]{Color.parseColor("#2DD4BF"), Color.parseColor("#0F766E")},
                false, "›", v -> startLocal(MODE_LOCAL)));
        menuLayout.addView(modeCard("Wi-Fi Match", "Create a room or join with an IP",
                new int[]{Color.parseColor("#60A5FA"), Color.parseColor("#1D4ED8")},
                false, "›", v -> chooseWifi()));
        menuLayout.addView(modeCard("Bluetooth Match", "Play with a paired phone nearby",
                new int[]{Color.parseColor("#C084FC"), Color.parseColor("#7E22CE")},
                false, "›", v -> chooseBluetooth()));

        Button how = pillButton("How to Play",
                new int[]{Color.parseColor("#3B2578"), Color.parseColor("#241254")},
                Color.WHITE);
        LinearLayout.LayoutParams howLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        howLp.setMargins(0, dp(14), 0, dp(6));
        how.setLayoutParams(howLp);
        how.setOnClickListener(v -> showRules());
        menuLayout.addView(how);

        TextView note = label("Wi-Fi: both phones on the same Wi-Fi or one phone's hotspot. "
                + "Bluetooth: pair both phones in Settings first.",
                12.5f, Color.parseColor("#A78BFA"), false);
        note.setGravity(Gravity.CENTER);
        note.setPadding(dp(14), dp(12), dp(14), 0);
        menuLayout.addView(note);
        scroll.addView(menuLayout);

        // ---------- Game screen ----------
        gameLayout = new LinearLayout(this);
        gameLayout.setOrientation(LinearLayout.VERTICAL);
        gameLayout.setPadding(dp(16), dp(16), dp(16), dp(16));

        LinearLayout scoreRow = new LinearLayout(this);
        scoreRow.setOrientation(LinearLayout.HORIZONTAL);
        scoreCard1 = scoreCard(1);
        scoreCard2 = scoreCard(2);
        scoreRow.addView(scoreCard1);
        scoreRow.addView(scoreCard2);
        gameLayout.addView(scoreRow);

        turnPill = label("", 16, Color.parseColor("#2A1458"), true);
        turnPill.setGravity(Gravity.CENTER);
        turnPill.setBackground(cardBg(new int[]{Color.parseColor("#FFD97A"),
                Color.parseColor("#FF9E2C")}, 30, 0, 0));
        turnPill.setElevation(dp(6));
        turnPill.setPadding(dp(26), dp(9), dp(26), dp(9));
        LinearLayout pillWrap = new LinearLayout(this);
        pillWrap.setGravity(Gravity.CENTER);
        pillWrap.setPadding(0, dp(14), 0, dp(2));
        pillWrap.addView(turnPill);
        gameLayout.addView(pillWrap);

        statusView = label("", 13.5f, Color.parseColor("#DDD6FE"), false);
        statusView.setGravity(Gravity.CENTER);
        statusView.setPadding(dp(8), dp(6), dp(8), dp(10));
        gameLayout.addView(statusView);

        gameView = new GameView(this);
        gameView.engine = engine;
        gameView.listener = this;
        gameView.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        gameLayout.addView(gameView);

        // Striker position slider card
        LinearLayout sliderCard = new LinearLayout(this);
        sliderCard.setOrientation(LinearLayout.VERTICAL);
        sliderCard.setPadding(dp(20), dp(14), dp(20), dp(10));
        sliderCard.setBackground(cardBg(new int[]{Color.parseColor("#3B2578"),
                Color.parseColor("#241254")}, 24, Color.argb(50, 255, 255, 255), 1));
        sliderCard.setElevation(dp(6));
        LinearLayout.LayoutParams sliderLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sliderLp.setMargins(0, dp(14), 0, dp(12));
        sliderCard.setLayoutParams(sliderLp);
        sliderCard.addView(label("Striker position", 15, Color.WHITE, false));
        strikerSlider = new SeekBar(this);
        strikerSlider.setMax(1000);
        strikerSlider.setProgress(500);
        strikerSlider.setProgressTintList(
                android.content.res.ColorStateList.valueOf(Color.parseColor("#FFC24B")));
        strikerSlider.setProgressBackgroundTintList(
                android.content.res.ColorStateList.valueOf(Color.parseColor("#17103A")));
        strikerSlider.setThumbTintList(
                android.content.res.ColorStateList.valueOf(Color.parseColor("#38BDF8")));
        strikerSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (!fromUser || sliderGuard) return;
                if (!canShoot()) { syncSlider(); return; }
                double viewX = Engine.BASE_X_MIN
                        + (Engine.BASE_X_MAX - Engine.BASE_X_MIN) * progress / 1000.0;
                double logicalX = gameView.flip ? 1000 - viewX : viewX;
                gameView.setStrikerX(logicalX);
                engine.striker.x = logicalX;
                onStrikerMoved(logicalX);
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        sliderCard.addView(strikerSlider);
        gameLayout.addView(sliderCard);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button menuBtn = pillButton("Menu",
                new int[]{Color.parseColor("#4C2A9E"), Color.parseColor("#33196E")},
                Color.WHITE);
        LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        mLp.setMargins(0, 0, dp(6), 0);
        menuBtn.setLayoutParams(mLp);
        menuBtn.setOnClickListener(v -> { closeTransport(); showMenu(); });
        row.addView(menuBtn);
        Button newBtn = pillButton("New Match",
                new int[]{Color.parseColor("#4C2A9E"), Color.parseColor("#33196E")},
                Color.WHITE);
        LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        nLp.setMargins(dp(6), 0, 0, 0);
        newBtn.setLayoutParams(nLp);
        newBtn.setOnClickListener(v -> requestNewMatch());
        row.addView(newBtn);
        gameLayout.addView(row);

        root.addView(scroll);
        root.addView(gameLayout);
        setContentView(root);
        this.menuScroll = scroll;
    }

    private ScrollView menuScroll;
    private LinearLayout scoreCard1, scoreCard2;
    private TextView name1, name2, scoreNum1, scoreNum2, turnPill;
    private CharacterView avatar1, avatar2;
    private SeekBar strikerSlider;
    private boolean sliderGuard = false;
    private boolean winnerShown = false;

    private void chooseWifi() {
        new AlertDialog.Builder(this)
                .setTitle("Wi-Fi Match")
                .setItems(new String[]{"Create Room (Host)", "Join Room (enter IP)"},
                        (d, which) -> {
                            if (which == 0) startWifiHost(); else askIpAndJoin();
                        })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void chooseBluetooth() {
        new AlertDialog.Builder(this)
                .setTitle("Bluetooth Match")
                .setItems(new String[]{"Create Room (Host)", "Join Room (paired phone)"},
                        (d, which) -> {
                            if (which == 0) startBluetoothHost(); else startBluetoothJoin();
                        })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showMenu() {
        menuScroll.setVisibility(View.VISIBLE);
        gameLayout.setVisibility(View.GONE);
        physicsRunning = false;
    }

    private void showGame() {
        menuScroll.setVisibility(View.GONE);
        gameLayout.setVisibility(View.VISIBLE);
        winnerShown = false;
        updateHud();
        gameView.syncStrikerFromEngine();
        syncSlider();
        gameView.invalidate();
    }

    private void syncSlider() {
        if (strikerSlider == null) return;
        double logicalX = gameView.getStrikerX();
        double viewX = gameView.flip ? 1000 - logicalX : logicalX;
        int progress = (int) Math.round(1000 * (viewX - Engine.BASE_X_MIN)
                / (Engine.BASE_X_MAX - Engine.BASE_X_MIN));
        sliderGuard = true;
        strikerSlider.setProgress(Math.max(0, Math.min(1000, progress)));
        sliderGuard = false;
    }

    private String playerName(int player) {
        if (mode == MODE_CPU) return player == 1 ? "You" : "Computer";
        if (mode == MODE_LOCAL) return "Player " + player;
        return player == myPlayer ? "You" : "Opponent";
    }

    private void updateHud() {
        name1.setText(playerName(1));
        name2.setText(playerName(2));
        scoreNum1.setText(String.valueOf(engine.score1));
        scoreNum2.setText(String.valueOf(engine.score2));
        avatar2.variant = (mode == MODE_CPU) ? 2 : 1;
        avatar2.invalidate();
        int[] cardColors = {Color.parseColor("#4C2A9E"), Color.parseColor("#2A1458")};
        scoreCard1.setBackground(cardBg(cardColors, 24,
                engine.turn == 1 ? Color.parseColor("#FFC24B")
                        : Color.argb(45, 255, 255, 255),
                engine.turn == 1 ? 2 : 1));
        scoreCard2.setBackground(cardBg(cardColors, 24,
                engine.turn == 2 ? Color.parseColor("#FFC24B")
                        : Color.argb(45, 255, 255, 255),
                engine.turn == 2 ? 2 : 1));

        String pill;
        if (engine.phase == Engine.PHASE_OVER) {
            pill = engine.winner == 0 ? "Match drawn!"
                    : playerName(engine.winner) + (engine.winner == myPlayer
                            && mode != MODE_LOCAL ? " win!" : " wins!");
            if (mode == MODE_CPU && engine.winner == 1) pill = "You win!";
            if (mode == MODE_CPU && engine.winner == 2) pill = "Computer wins!";
        } else if ((mode == MODE_HOST || mode == MODE_GUEST) && !connected) {
            pill = "Waiting for opponent...";
        } else if (mode == MODE_LOCAL) {
            pill = "Player " + engine.turn + "'s turn";
        } else if (mode == MODE_CPU) {
            pill = engine.turn == 1 ? "Your turn" : "Computer's turn";
        } else {
            pill = engine.turn == myPlayer ? "Your turn" : "Opponent's turn";
        }
        turnPill.setText(pill);

        String extra = "";
        if (mode == MODE_HOST || mode == MODE_GUEST) {
            extra = connected ? "  •  Opponent connected" : "  •  Waiting for the other phone...";
        }
        statusView.setText(engine.message + extra);
        gameView.flip = effectiveViewPlayer() == 2;
        syncSlider();

        if (engine.phase == Engine.PHASE_OVER && !winnerShown
                && gameLayout.getVisibility() == View.VISIBLE) {
            winnerShown = true;
            String title = engine.winner == 0 ? "Match Drawn"
                    : (mode != MODE_LOCAL && engine.winner == myPlayer)
                            ? "You Win!" : playerName(engine.winner) + " Wins!";
            new AlertDialog.Builder(this)
                    .setTitle(title)
                    .setMessage("Final score:  " + playerName(1) + " " + engine.score1
                            + "  —  " + engine.score2 + " " + playerName(2))
                    .setPositiveButton("Play Again", (d, w) -> requestNewMatch())
                    .setNegativeButton("Menu", (d, w) -> { closeTransport(); showMenu(); })
                    .show();
        }
        if (engine.phase != Engine.PHASE_OVER) winnerShown = false;
    }

    private int effectiveViewPlayer() {
        if (mode == MODE_LOCAL) return engine.turn;
        if (mode == MODE_GUEST) return 2;
        return 1;
    }

    private void showRules() {
        new AlertDialog.Builder(this)
                .setTitle("How to Play")
                .setMessage("• Player 1 pockets the white coins, Player 2 the black coins.\n"
                        + "• Pocket your own coin: +10 points and one more turn.\n"
                        + "• The pink Queen is worth 30 points, but she must be covered: "
                        + "pocket your own coin on the same shot or the next one, "
                        + "otherwise the Queen returns to the centre.\n"
                        + "• Pocket the striker and it is a foul: -10 points and your turn ends.\n"
                        + "• Pocket an opponent coin and the points go to your opponent.\n"
                        + "• When all coins of one colour are gone, the match ends. "
                        + "The player with more points wins.\n\n"
                        + "Shooting: slide the striker left or right with your finger "
                        + "or the Striker position slider, then pull back anywhere on "
                        + "the board and release. Pull further for a harder shot.")
                .setPositiveButton("Got it", null)
                .show();
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    // ---------------- Game flow ----------------
    private void startLocal(int m) {
        closeTransport();
        mode = m;
        myPlayer = 1;
        connected = false;
        engine.reset();
        showGame();
        startPhysicsLoop();
    }

    private void requestNewMatch() {
        if (mode == MODE_GUEST) {
            sendLine("REMATCH");
            toast("New match request sent to the host");
            return;
        }
        engine.reset();
        gameView.remoteAimActive = false;
        updateHud();
        gameView.syncStrikerFromEngine();
        gameView.invalidate();
        if (mode == MODE_HOST) sendState();
        startPhysicsLoop();
    }

    @Override
    public boolean canShoot() {
        if (engine.phase != Engine.PHASE_AIM) return false;
        if (mode == MODE_LOCAL) return true;
        if (mode == MODE_CPU) return engine.turn == 1;
        if (mode == MODE_HOST) return connected && engine.turn == 1;
        if (mode == MODE_GUEST) return connected && engine.turn == 2;
        return false;
    }

    @Override
    public void onStrikerMoved(double logicalX) {
        engine.striker.x = logicalX;
        syncSlider();
        long now = System.currentTimeMillis();
        if ((mode == MODE_HOST || mode == MODE_GUEST) && now - lastAimSent > 80) {
            lastAimSent = now;
            sendLine("POS " + logicalX);
        }
    }

    @Override
    public void onAim(double logicalX, double angle, double power, boolean active) {
        long now = System.currentTimeMillis();
        if ((mode == MODE_HOST || mode == MODE_GUEST) && now - lastAimSent > 70) {
            lastAimSent = now;
            sendLine("AIM " + logicalX + " " + angle + " " + power + " " + (active ? 1 : 0));
        }
    }

    @Override
    public void onShoot(double logicalX, double angle, double power) {
        if (mode == MODE_GUEST) {
            engine.phase = Engine.PHASE_MOVING; // lock input until host state arrives
            gameView.remoteAimActive = false;
            sendLine("SHOT " + logicalX + " " + angle + " " + power);
            updateHud();
            return;
        }
        if (engine.shoot(logicalX, angle, power)) {
            gameView.remoteAimActive = false;
            updateHud();
            if (mode == MODE_HOST) sendState();
            startPhysicsLoop();
        }
    }

    private void startPhysicsLoop() {
        if (physicsRunning) return;
        physicsRunning = true;
        final int gen = ++loopGeneration;
        ui.post(new Runnable() {
            @Override public void run() {
                if (!physicsRunning || gen != loopGeneration) return;
                physicsTick.run();
                if (physicsRunning && gen == loopGeneration) ui.postDelayed(this, 16);
            }
        });
    }

    private final Runnable physicsTick = new Runnable() {
        @Override
        public void run() {
            if (mode != MODE_GUEST && engine.phase == Engine.PHASE_MOVING) {
                boolean settled = engine.update(1.0 / 60.0);
                tickCount++;
                if (mode == MODE_HOST && (tickCount % 2 == 0 || settled)) sendState();
                if (settled) {
                    gameView.remoteAimActive = false;
                    gameView.syncStrikerFromEngine();
                    updateHud();
                    maybeCpuTurn();
                }
                gameView.invalidate();
            }
        }
    };

    private void maybeCpuTurn() {
        if (mode != MODE_CPU || engine.phase != Engine.PHASE_AIM || engine.turn != 2) return;
        ui.postDelayed(() -> {
            if (mode != MODE_CPU || engine.phase != Engine.PHASE_AIM || engine.turn != 2) return;
            double[] shot = computeCpuShot();
            if (engine.shoot(shot[0], shot[1], shot[2])) {
                updateHud();
                startPhysicsLoop();
            }
        }, 900);
    }

    private double[] computeCpuShot() {
        // Pick the black coin with the best line to a pocket; aim at ghost-ball point.
        double[][] pockets = {{78, 78}, {922, 78}, {78, 922}, {922, 922}};
        Engine.Coin best = null;
        double[] bestPocket = null;
        double bestScore = Double.MAX_VALUE;
        for (Engine.Coin c : engine.coins) {
            if (!c.active) continue;
            boolean want = c.type == Engine.BLACK
                    || (c.type == Engine.QUEEN && engine.queenPending == 0 && random.nextInt(3) == 0);
            if (!want) continue;
            for (double[] p : pockets) {
                double d = Math.hypot(c.x - p[0], c.y - p[1]);
                if (d < bestScore) { bestScore = d; best = c; bestPocket = p; }
            }
        }
        if (best == null) return new double[]{500, Math.PI / 2, 0.6};
        double dx = best.x - bestPocket[0], dy = best.y - bestPocket[1];
        double len = Math.hypot(dx, dy);
        double ghostX = best.x + dx / len * (Engine.COIN_R + Engine.STRIKER_R - 4);
        double ghostY = best.y + dy / len * (Engine.COIN_R + Engine.STRIKER_R - 4);
        double strikerX = Math.max(Engine.BASE_X_MIN, Math.min(Engine.BASE_X_MAX, ghostX));
        double angle = Math.atan2(ghostY - Engine.BASE_Y2, ghostX - strikerX);
        angle += (random.nextDouble() - 0.5) * 0.035; // human-like error
        double dist = Math.hypot(ghostX - strikerX, ghostY - Engine.BASE_Y2);
        double power = Math.max(0.35, Math.min(0.95, dist / 1100 + bestScore / 1600));
        return new double[]{strikerX, angle, power};
    }

    // ---------------- WiFi transport ----------------
    private String localIp() {
        try {
            List<NetworkInterface> ifaces = Collections.list(NetworkInterface.getNetworkInterfaces());
            String fallback = null;
            for (NetworkInterface ni : ifaces) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InetAddress addr : Collections.list(ni.getInetAddresses())) {
                    if (addr instanceof Inet4Address) {
                        String ip = addr.getHostAddress();
                        if (ni.getName().startsWith("wlan") || ni.getName().startsWith("ap")) return ip;
                        if (fallback == null) fallback = ip;
                    }
                }
            }
            return fallback;
        } catch (Exception e) {
            return null;
        }
    }

    private void startWifiHost() {
        closeTransport();
        mode = MODE_HOST;
        myPlayer = 1;
        connected = false;
        waitingForPeer = true;
        engine.reset();
        String ip = localIp();
        menuStatus.setText("Room created! Enter this IP on the other phone:\n"
                + (ip == null ? "(turn Wi-Fi on, then try again)" : ip)
                + "\nWaiting for the other phone...");
        showGame();
        statusView.setText("Room IP: " + ip + " — the match starts when the other phone joins");
        startPhysicsLoop();
        new Thread(() -> {
            try {
                serverSocket = new ServerSocket(PORT);
                Socket s = serverSocket.accept();
                wifiSocket = s;
                attachTransport(s.getInputStream(), s.getOutputStream(), true);
            } catch (IOException e) {
                if (waitingForPeer) ui.post(() -> toast("Room closed: " + e.getMessage()));
            }
        }).start();
    }

    private void askIpAndJoin() {
        EditText input = new EditText(this);
        input.setHint("Host IP, for example 192.168.1.5");
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        String saved = getSharedPreferences("carrom", MODE_PRIVATE).getString("lastIp", "");
        input.setText(saved);
        new AlertDialog.Builder(this)
                .setTitle("Join Wi-Fi Room")
                .setMessage("Enter the IP shown on the host phone. "
                        + "Both phones must be on the same Wi-Fi or hotspot.")
                .setView(input)
                .setPositiveButton("Join", (d, w) -> {
                    String ip = input.getText().toString().trim();
                    if (!ip.isEmpty()) {
                        getSharedPreferences("carrom", MODE_PRIVATE).edit()
                                .putString("lastIp", ip).apply();
                        joinWifi(ip);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void joinWifi(String ip) {
        closeTransport();
        mode = MODE_GUEST;
        myPlayer = 2;
        connected = false;
        engine.reset();
        engine.message = "Connecting to host...";
        showGame();
        new Thread(() -> {
            try {
                Socket s = new Socket();
                s.connect(new java.net.InetSocketAddress(ip, PORT), 8000);
                wifiSocket = s;
                attachTransport(s.getInputStream(), s.getOutputStream(), false);
            } catch (IOException e) {
                ui.post(() -> {
                    toast("Could not connect. Check the IP and Wi-Fi.");
                    engine.message = "Could not connect — check the IP/Wi-Fi and try again";
                    updateHud();
                });
            }
        }).start();
    }

    // ---------------- Bluetooth transport ----------------
    private boolean ensureBluetoothPermission() {
        if (Build.VERSION.SDK_INT >= 31
                && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN}, 7);
            toast("Allow Bluetooth permission, then tap the button again");
            return false;
        }
        return true;
    }

    private BluetoothAdapter btAdapter() {
        BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
        if (a == null) { toast("This phone has no Bluetooth"); return null; }
        if (!a.isEnabled()) {
            toast("Turn Bluetooth on first");
            try { startActivity(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)); }
            catch (Exception ignored) {}
            return null;
        }
        return a;
    }

    private void startBluetoothHost() {
        if (!ensureBluetoothPermission()) return;
        BluetoothAdapter adapter = btAdapter();
        if (adapter == null) return;
        closeTransport();
        mode = MODE_HOST;
        myPlayer = 1;
        connected = false;
        waitingForPeer = true;
        engine.reset();
        menuStatus.setText("Bluetooth room created. The match starts when the other phone joins.");
        showGame();
        statusView.setText("Waiting for the other phone on Bluetooth...");
        try {
            Intent discoverable = new Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE);
            discoverable.putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300);
            startActivity(discoverable);
        } catch (Exception ignored) {}
        startPhysicsLoop();
        new Thread(() -> {
            try {
                btServer = adapter.listenUsingRfcommWithServiceRecord("CarromBoard", BT_UUID_REAL);
                BluetoothSocket s = btServer.accept();
                btSocket = s;
                attachTransport(s.getInputStream(), s.getOutputStream(), true);
            } catch (IOException e) {
                if (waitingForPeer) ui.post(() -> toast("Bluetooth room closed: " + e.getMessage()));
            }
        }).start();
    }

    private void startBluetoothJoin() {
        if (!ensureBluetoothPermission()) return;
        BluetoothAdapter adapter = btAdapter();
        if (adapter == null) return;
        Set<BluetoothDevice> bonded;
        try {
            bonded = adapter.getBondedDevices();
        } catch (SecurityException e) {
            toast("Bluetooth permission is required");
            return;
        }
        if (bonded == null || bonded.isEmpty()) {
            toast("No paired phone found. Pair both phones in Settings first.");
            return;
        }
        List<BluetoothDevice> devices = new ArrayList<>(bonded);
        String[] names = new String[devices.size()];
        for (int i = 0; i < devices.size(); i++) {
            String n;
            try { n = devices.get(i).getName(); } catch (SecurityException e) { n = null; }
            names[i] = (n == null ? "Mobile" : n) + "  (" + devices.get(i).getAddress() + ")";
        }
        new AlertDialog.Builder(this)
                .setTitle("Choose the host phone")
                .setItems(names, (d, which) -> connectBluetooth(devices.get(which)))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void connectBluetooth(BluetoothDevice device) {
        closeTransport();
        mode = MODE_GUEST;
        myPlayer = 2;
        connected = false;
        engine.reset();
        engine.message = "Connecting over Bluetooth...";
        showGame();
        new Thread(() -> {
            try {
                BluetoothSocket s = device.createRfcommSocketToServiceRecord(BT_UUID_REAL);
                s.connect();
                btSocket = s;
                attachTransport(s.getInputStream(), s.getOutputStream(), false);
            } catch (IOException e) {
                ui.post(() -> {
                    toast("Bluetooth connection failed. Create the room on the host phone first.");
                    engine.message = "Could not connect — create the Bluetooth room on the host, then try again";
                    updateHud();
                });
            }
        }).start();
    }

    // ---------------- Shared transport ----------------
    private void attachTransport(InputStream is, OutputStream os, boolean asHost) {
        try {
            in = new BufferedReader(new InputStreamReader(is, "UTF-8"));
            out = new BufferedWriter(new OutputStreamWriter(os, "UTF-8"));
        } catch (Exception e) {
            return;
        }
        transportOpen = true;
        waitingForPeer = false;
        writeQueue.clear();
        writerThread = new Thread(() -> {
            try {
                while (transportOpen) {
                    String line = writeQueue.take();
                    out.write(line);
                    out.newLine();
                    out.flush();
                }
            } catch (Exception ignored) {
            }
        });
        writerThread.start();
        ui.post(() -> {
            connected = true;
            toast("Opponent connected! Match started");
            if (asHost) {
                engine.reset();
                sendLine("WELCOME");
                sendState();
            } else {
                sendLine("HELLO");
            }
            updateHud();
            gameView.syncStrikerFromEngine();
            gameView.invalidate();
            startPhysicsLoop();
        });
        readerThread = new Thread(() -> {
            try {
                String line;
                while (transportOpen && (line = in.readLine()) != null) {
                    final String msg = line;
                    ui.post(() -> handleMessage(msg));
                }
            } catch (IOException ignored) {
            }
            if (transportOpen) {
                ui.post(() -> {
                    connected = false;
                    toast("Opponent disconnected");
                    engine.message = "Opponent disconnected — Menu se dobara room banao";
                    updateHud();
                });
            }
        });
        readerThread.start();
    }

    private void handleMessage(String line) {
        try {
            if (line.startsWith("STATE ")) {
                if (mode == MODE_GUEST) {
                    engine.decode(line);
                    gameView.syncStrikerFromEngine();
                    if (engine.phase == Engine.PHASE_AIM) gameView.remoteAimActive = false;
                    updateHud();
                    gameView.invalidate();
                }
            } else if (line.startsWith("SHOT ")) {
                if (mode == MODE_HOST && engine.turn == 2 && engine.phase == Engine.PHASE_AIM) {
                    String[] p = line.split(" ");
                    double x = Double.parseDouble(p[1]);
                    double angle = Double.parseDouble(p[2]);
                    double power = Double.parseDouble(p[3]);
                    gameView.remoteAimActive = false;
                    if (engine.shoot(x, angle, power)) {
                        updateHud();
                        sendState();
                        startPhysicsLoop();
                    } else {
                        sendState();
                    }
                }
            } else if (line.startsWith("AIM ")) {
                String[] p = line.split(" ");
                gameView.remoteAimX = Double.parseDouble(p[1]);
                gameView.remoteAimAngle = Double.parseDouble(p[2]);
                gameView.remoteAimPower = Double.parseDouble(p[3]);
                gameView.remoteAimActive = "1".equals(p[4]);
                engine.striker.x = gameView.remoteAimX;
                gameView.syncStrikerFromEngine();
                syncSlider();
                gameView.invalidate();
            } else if (line.startsWith("POS ")) {
                engine.striker.x = Double.parseDouble(line.split(" ")[1]);
                gameView.syncStrikerFromEngine();
                syncSlider();
                gameView.invalidate();
            } else if (line.equals("REMATCH")) {
                if (mode == MODE_HOST) {
                    engine.reset();
                    sendState();
                    updateHud();
                    gameView.syncStrikerFromEngine();
                    gameView.invalidate();
                    toast("Opponent asked for a new match — started");
                }
            } else if (line.equals("HELLO") || line.equals("WELCOME")) {
                connected = true;
                updateHud();
            }
        } catch (Exception ignored) {
        }
    }

    private void sendLine(String line) {
        if (!transportOpen) return;
        writeQueue.offer(line);
    }

    private void sendState() {
        sendLine(engine.encode());
    }

    private void closeTransport() {
        transportOpen = false;
        waitingForPeer = false;
        writeQueue.clear();
        if (writerThread != null) writerThread.interrupt();
        connected = false;
        try { if (in != null) in.close(); } catch (Exception ignored) {}
        try { if (out != null) out.close(); } catch (Exception ignored) {}
        try { if (wifiSocket != null) wifiSocket.close(); } catch (Exception ignored) {}
        try { if (serverSocket != null) serverSocket.close(); } catch (Exception ignored) {}
        try { if (btSocket != null) btSocket.close(); } catch (Exception ignored) {}
        try { if (btServer != null) btServer.close(); } catch (Exception ignored) {}
        in = null; out = null; wifiSocket = null; serverSocket = null;
        btSocket = null; btServer = null;
    }

    @Override
    protected void onDestroy() {
        closeTransport();
        physicsRunning = false;
        super.onDestroy();
    }
}
