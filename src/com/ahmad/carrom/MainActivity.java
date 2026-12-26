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
import android.widget.RadioButton;
import android.widget.RadioGroup;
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
    private static final int MODE_LOCAL4 = 4;
    private static final int PORT = 7777;
    private static final UUID BT_UUID_REAL = UUID.fromString("8f3a2b10-5c4d-4e6f-9a1b-c0ffee000001");

    private Engine engine = new Engine();
    private GameView gameView;
    private TextView statusView;
    private TextView menuStatus;
    private LinearLayout menuLayout;
    private LinearLayout gameLayout;
    private ScrollView homeScroll;
    private LinearLayout ticLayout;
    private TicTacToe ticGame = new TicTacToe();
    private TicTacToeView ticView;
    private TextView ticPill, ticScoreXView, ticScoreOView, ticDrawView;
    private boolean ticVsCpu = false;
    private ScrollView ticMenuScroll;
    private boolean ticNet = false;
    private int ticMyMark = TicTacToe.CROSS;
    private boolean ticConnected = false;
    private int ticScoreX = 0, ticScoreO = 0, ticDraws = 0, ticStarter = TicTacToe.CROSS;
    private FrameLayout root;

    private int mode = MODE_LOCAL;
    private int myPlayer = 1;
    private int playersWanted = 2;
    private String roomName = "Carrom Room";
    private String guestRoomName = "Carrom Room";
    private boolean connected = false;
    private boolean waitingForPeer = false;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Random random = new Random();

    // transport: host keeps one Conn per guest phone (up to 3 guests = 4 players)
    private ServerSocket serverSocket;
    private BluetoothServerSocket btServer;
    private volatile boolean transportOpen = false;

    private static class Conn {
        int player; // assigned player number (host side); 0 on the guest side
        BufferedReader in;
        BufferedWriter out;
        Socket wifi;
        BluetoothSocket bt;
        volatile boolean open = true;
        final java.util.concurrent.BlockingQueue<String> queue =
                new java.util.concurrent.LinkedBlockingQueue<>();
        Thread writer;
    }

    private final List<Conn> conns =
            java.util.Collections.synchronizedList(new ArrayList<>());
    private int loopGeneration = 0;
    private long lastAimSent = 0;
    private int tickCount = 0;
    private boolean physicsRunning = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
        showHome();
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

    private LinearLayout scoreRow;
    private final List<LinearLayout> scoreCards = new ArrayList<>();
    private final List<TextView> nameViews = new ArrayList<>();
    private final List<TextView> scoreNums = new ArrayList<>();
    private final List<CharacterView> avatarViews = new ArrayList<>();
    private int builtCardCount = 0;

    private void buildScoreCards(int count) {
        if (scoreRow == null || builtCardCount == count) return;
        builtCardCount = count;
        scoreRow.removeAllViews();
        scoreCards.clear(); nameViews.clear(); scoreNums.clear(); avatarViews.clear();
        for (int i = 1; i <= count; i++) {
            LinearLayout card = scoreCard(i, count);
            scoreCards.add(card);
            scoreRow.addView(card);
        }
    }

    private LinearLayout scoreCard(int player, int total) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setElevation(dp(7));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(player == 1 ? 0 : dp(5), 0, player == total ? 0 : dp(5), 0);
        card.setLayoutParams(lp);
        if (total == 3) card.setPadding(dp(10), dp(10), dp(8), dp(10));

        CharacterView avatar = new CharacterView(this, player == 2 ? 1 : 0);
        avatar.headOnly = true;
        int avatarSize = total == 3 ? 40 : 52;
        avatar.setLayoutParams(new LinearLayout.LayoutParams(dp(avatarSize), dp(avatarSize)));
        card.addView(avatar);
        avatarViews.add(avatar);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(10), 0, 0, 0);
        TextView name = label("", total == 3 ? 13.5f : 16, Color.WHITE, true);
        nameViews.add(name);
        texts.addView(name);
        LinearLayout scoreRow = new LinearLayout(this);
        scoreRow.setOrientation(LinearLayout.HORIZONTAL);
        scoreRow.setGravity(Gravity.BOTTOM);
        TextView num = label("0", total == 3 ? 24 : 30, Color.parseColor("#FFC24B"), true);
        scoreNums.add(num);
        scoreRow.addView(num);
        TextView pts = label(" points", 12.5f, Color.parseColor("#C4B5FD"), false);
        pts.setPadding(0, 0, 0, dp(6));
        scoreRow.addView(pts);
        texts.addView(scoreRow);
        TextView coins = label(total == 3 ? "Any coin"
                        : player == 1 ? "White coins" : "Black coins",
                11.5f, Color.parseColor("#A78BFA"), false);
        texts.addView(coins);
        card.addView(texts);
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

        Button backHome = pillButton("‹  All Games",
                new int[]{Color.parseColor("#3B2578"), Color.parseColor("#241254")},
                Color.WHITE);
        LinearLayout.LayoutParams backLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        backLp.setMargins(0, 0, 0, dp(14));
        backHome.setLayoutParams(backLp);
        backHome.setOnClickListener(v -> showHome());
        menuLayout.addView(backHome);
        TextView carromTitle = label("Carrom", 34, Color.WHITE, true);
        menuLayout.addView(carromTitle);
        TextView carromSub = label("2, 3 or 4 players — one phone, Wi-Fi or Bluetooth",
                13.5f, Color.parseColor("#C4B5FD"), false);
        carromSub.setPadding(0, dp(3), 0, dp(8));
        menuLayout.addView(carromSub);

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
        menuLayout.addView(modeCard("3 or 4 Players, One Phone",
                "Pass and play with friends",
                new int[]{Color.parseColor("#FB923C"), Color.parseColor("#C2410C")},
                false, "›", v -> chooseLocalPlayers()));
        menuLayout.addView(modeCard("Wi-Fi Match", "Custom room — 2, 3 or 4 phones",
                new int[]{Color.parseColor("#60A5FA"), Color.parseColor("#1D4ED8")},
                false, "›", v -> chooseWifi()));
        menuLayout.addView(modeCard("Bluetooth Match", "Custom room — 2, 3 or 4 paired phones",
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
        Button btTest = pillButton("Test Bluetooth",
                new int[]{Color.parseColor("#3B2578"), Color.parseColor("#241254")},
                Color.WHITE);
        LinearLayout.LayoutParams btLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        btLp.setMargins(0, dp(10), 0, dp(6));
        btTest.setLayoutParams(btLp);
        btTest.setOnClickListener(v -> testBluetooth());
        menuLayout.addView(btTest);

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

        scoreRow = new LinearLayout(this);
        scoreRow.setOrientation(LinearLayout.HORIZONTAL);
        gameLayout.addView(scoreRow);
        buildScoreCards(2);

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
                boolean reversed = gameView.viewPlayer == 2 || gameView.viewPlayer == 3;
                double range = Engine.BASE_X_MAX - Engine.BASE_X_MIN;
                double sPos = reversed
                        ? Engine.BASE_X_MAX - range * progress / 1000.0
                        : Engine.BASE_X_MIN + range * progress / 1000.0;
                gameView.setStrikerX(sPos);
                onStrikerMoved(sPos);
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

        buildHomeUi();
        buildTicMenuUi();
        buildTicUi();
        root.addView(homeScroll);
        root.addView(scroll);
        root.addView(gameLayout);
        root.addView(ticMenuScroll);
        root.addView(ticLayout);
        setContentView(root);
        this.menuScroll = scroll;
    }

    private ScrollView menuScroll;
    private TextView turnPill;
    private SeekBar strikerSlider;
    private boolean sliderGuard = false;
    private boolean winnerShown = false;

    // ---------------- Nova Game home: choose a game ----------------
    private void buildHomeUi() {
        homeScroll = new ScrollView(this);
        LinearLayout home = new LinearLayout(this);
        home.setOrientation(LinearLayout.VERTICAL);
        home.setPadding(dp(20), dp(22), dp(20), dp(26));
        HeroView hero = new HeroView(this);
        hero.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(300)));
        home.addView(hero);
        TextView ask = label("Which game do you want to play?", 21, Color.WHITE, true);
        ask.setGravity(Gravity.CENTER);
        ask.setPadding(dp(6), dp(20), dp(6), dp(10));
        home.addView(ask);
        home.addView(modeCard("Carrom", "2, 3 or 4 players — Wi-Fi, Bluetooth, one phone",
                new int[]{Color.parseColor("#FFD97A"), Color.parseColor("#FF9E2C")},
                true, "◎", v -> showMenu()));
        home.addView(modeCard("Cross & Dot", "2 players or vs computer",
                new int[]{Color.parseColor("#F472B6"), Color.parseColor("#9D174D")},
                false, "✕ ●", v -> showTicMenu()));
        TextView note = label("Two games, one app — pick one and play!",
                12.5f, Color.parseColor("#A78BFA"), false);
        note.setGravity(Gravity.CENTER);
        note.setPadding(dp(14), dp(14), dp(14), 0);
        home.addView(note);
        homeScroll.addView(home);
    }

    // ---------------- Cross & Dot ----------------
    private void showTicMenu() {
        closeTransport();
        ticNet = false;
        if (homeScroll != null) homeScroll.setVisibility(View.GONE);
        menuScroll.setVisibility(View.GONE);
        gameLayout.setVisibility(View.GONE);
        ticLayout.setVisibility(View.GONE);
        ticMenuScroll.setVisibility(View.VISIBLE);
    }

    private void buildTicMenuUi() {
        ticMenuScroll = new ScrollView(this);
        LinearLayout menu = new LinearLayout(this);
        menu.setOrientation(LinearLayout.VERTICAL);
        menu.setPadding(dp(20), dp(22), dp(20), dp(26));
        Button backHome = pillButton("‹  All Games",
                new int[]{Color.parseColor("#3B2578"), Color.parseColor("#241254")},
                Color.WHITE);
        LinearLayout.LayoutParams backLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        backLp.setMargins(0, 0, 0, dp(14));
        backHome.setLayoutParams(backLp);
        backHome.setOnClickListener(v -> showHome());
        menu.addView(backHome);
        TextView title = label("Cross & Dot", 34, Color.WHITE, true);
        menu.addView(title);
        TextView sub = label("2 players — one phone, computer, Wi-Fi or Bluetooth",
                13.5f, Color.parseColor("#C4B5FD"), false);
        sub.setPadding(0, dp(3), 0, dp(14));
        menu.addView(sub);
        menu.addView(modeCard("Play vs Computer", "You are Cross, computer is Dot",
                new int[]{Color.parseColor("#FFD97A"), Color.parseColor("#FF9E2C")},
                true, "▶", v -> startCrossDot(true)));
        menu.addView(modeCard("2 Players, One Phone", "Take turns on this device",
                new int[]{Color.parseColor("#2DD4BF"), Color.parseColor("#0F766E")},
                false, "›", v -> startCrossDot(false)));
        menu.addView(modeCard("Wi-Fi Match", "Custom room — play on different phones",
                new int[]{Color.parseColor("#60A5FA"), Color.parseColor("#1D4ED8")},
                false, "›", v -> chooseTicWifi()));
        menu.addView(modeCard("Bluetooth Match", "Custom room — paired phone nearby",
                new int[]{Color.parseColor("#C084FC"), Color.parseColor("#7E22CE")},
                false, "›", v -> chooseTicBluetooth()));
        TextView note = label("Wi-Fi: both phones on the same Wi-Fi or one phone's hotspot. "
                + "Bluetooth: pair both phones in Settings first.",
                12.5f, Color.parseColor("#A78BFA"), false);
        note.setGravity(Gravity.CENTER);
        note.setPadding(dp(14), dp(14), dp(14), 0);
        menu.addView(note);
        Button btTest = pillButton("Test Bluetooth",
                new int[]{Color.parseColor("#3B2578"), Color.parseColor("#241254")},
                Color.WHITE);
        LinearLayout.LayoutParams btLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        btLp.setMargins(0, dp(14), 0, dp(6));
        btTest.setLayoutParams(btLp);
        btTest.setOnClickListener(v -> testBluetooth());
        menu.addView(btTest);
        ticMenuScroll.addView(menu);
        ticMenuScroll.setVisibility(View.GONE);
    }

    private void chooseTicWifi() {
        ticNet = true;
        new AlertDialog.Builder(this)
                .setTitle("Cross & Dot — Wi-Fi")
                .setItems(new String[]{"Create Custom Room", "Join Room (enter IP)"},
                        (d, which) -> {
                            if (which == 0) createCustomRoom(true);
                            else askIpAndJoin();
                        })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void chooseTicBluetooth() {
        ticNet = true;
        new AlertDialog.Builder(this)
                .setTitle("Cross & Dot — Bluetooth")
                .setItems(new String[]{"Create Custom Room", "Join Room (paired phone)"},
                        (d, which) -> {
                            if (which == 0) createCustomRoom(false);
                            else askRoomNameThenBluetooth();
                        })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void buildTicUi() {
        ticLayout = new LinearLayout(this);
        ticLayout.setOrientation(LinearLayout.VERTICAL);
        ticLayout.setPadding(dp(18), dp(18), dp(18), dp(18));
        ticLayout.setVisibility(View.GONE);
        TextView title = label("Cross & Dot", 30, Color.WHITE, true);
        title.setGravity(Gravity.CENTER);
        ticLayout.addView(title);
        TextView sub = label("Make a line of three to win", 13.5f,
                Color.parseColor("#C4B5FD"), false);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(2), 0, dp(14));
        ticLayout.addView(sub);
        LinearLayout scores = new LinearLayout(this);
        scores.setOrientation(LinearLayout.HORIZONTAL);
        ticScoreXView = ticScoreCard(scores, "✕  Cross", "#FFC24B");
        ticDrawView = ticScoreCard(scores, "Draws", "#C4B5FD");
        ticScoreOView = ticScoreCard(scores, "●  Dot", "#2DD4BF");
        ticLayout.addView(scores);
        LinearLayout pillRow = new LinearLayout(this);
        pillRow.setGravity(Gravity.CENTER);
        pillRow.setPadding(0, dp(14), 0, dp(12));
        ticPill = label("Cross turn", 15, Color.parseColor("#3B0764"), true);
        ticPill.setBackground(gradient(new int[]{Color.parseColor("#FFD97A"),
                Color.parseColor("#FF9E2C")}, 999));
        ticPill.setPadding(dp(22), dp(9), dp(22), dp(9));
        pillRow.addView(ticPill);
        ticLayout.addView(pillRow);
        ticView = new TicTacToeView(this);
        ticView.game = ticGame;
        ticView.listener = this::onTicCell;
        ticLayout.addView(ticView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setPadding(0, dp(16), 0, 0);
        Button menuBtn = pillButton("All Games", new int[]{Color.parseColor("#7C3AED"),
                Color.parseColor("#4C1D95")}, Color.WHITE);
        menuBtn.setOnClickListener(v -> showHome());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        blp.setMargins(0, 0, dp(6), 0);
        buttons.addView(menuBtn, blp);
        Button newBtn = pillButton("New Round", new int[]{Color.parseColor("#F472B6"),
                Color.parseColor("#9D174D")}, Color.WHITE);
        newBtn.setOnClickListener(v -> newTicRound());
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        nlp.setMargins(dp(6), 0, 0, 0);
        buttons.addView(newBtn, nlp);
        ticLayout.addView(buttons);
    }

    private TextView ticScoreCard(LinearLayout row, String name, String color) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(dp(8), dp(12), dp(8), dp(12));
        card.setBackground(cardBg(new int[]{Color.parseColor("#4C2A9E"),
                Color.parseColor("#2A1458")}, 24, Color.argb(45, 255, 255, 255), 1));
        TextView nameView = label(name, 14, Color.WHITE, true);
        nameView.setGravity(Gravity.CENTER);
        card.addView(nameView);
        TextView num = label("0", 28, Color.parseColor(color), true);
        num.setGravity(Gravity.CENTER);
        card.addView(num);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(4), 0, dp(4), 0);
        row.addView(card, lp);
        return num;
    }

    private void showTicScreen() {
        if (homeScroll != null) homeScroll.setVisibility(View.GONE);
        if (ticMenuScroll != null) ticMenuScroll.setVisibility(View.GONE);
        menuScroll.setVisibility(View.GONE);
        gameLayout.setVisibility(View.GONE);
        ticLayout.setVisibility(View.VISIBLE);
    }

    private void setupTicNetworkScreen(String waitingText) {
        ticVsCpu = false;
        ticScoreX = 0; ticScoreO = 0; ticDraws = 0;
        ticStarter = TicTacToe.CROSS;
        ticGame.reset(TicTacToe.CROSS);
        ticConnected = false;
        showTicScreen();
        updateTicHud();
        ticPill.setText(waitingText);
        ticView.invalidate();
    }

    private void sendTicState() {
        StringBuilder board = new StringBuilder();
        for (int v : ticGame.board) board.append(v);
        sendLine("TTT STATE " + board + " " + ticGame.turn + " " + ticGame.winner
                + " " + (ticGame.draw ? 1 : 0) + " " + ticScoreX + " " + ticScoreO
                + " " + ticDraws);
    }

    private void applyTicState(String line) {
        String[] parts = line.split(" ");
        if (parts.length < 9) return;
        String board = parts[2];
        for (int i = 0; i < 9 && i < board.length(); i++) {
            ticGame.board[i] = board.charAt(i) - '0';
        }
        ticGame.turn = Integer.parseInt(parts[3]);
        ticGame.winner = Integer.parseInt(parts[4]);
        ticGame.draw = "1".equals(parts[5]);
        ticScoreX = Integer.parseInt(parts[6]);
        ticScoreO = Integer.parseInt(parts[7]);
        ticDraws = Integer.parseInt(parts[8]);
        ticGame.winLine = ticGame.winner != TicTacToe.EMPTY
                ? TicTacToe.winningLine(ticGame.board, ticGame.winner) : null;
        ticConnected = true;
        updateTicHud();
        ticView.invalidate();
    }

    private void startCrossDot(boolean vsCpu) {
        closeTransport();
        ticNet = false;
        ticVsCpu = vsCpu;
        ticScoreX = 0; ticScoreO = 0; ticDraws = 0;
        ticStarter = TicTacToe.CROSS;
        showTicScreen();
        newTicRound();
    }

    private void newTicRound() {
        if (ticNet && mode == MODE_GUEST) {
            sendLine("TTT REMATCH");
            toast("New round request sent to the host");
            return;
        }
        ticGame.reset(ticStarter);
        ticStarter = 3 - ticStarter;
        updateTicHud();
        ticView.invalidate();
        if (ticNet && mode == MODE_HOST) sendTicState();
        maybeTicCpu();
    }

    private void updateTicHud() {
        ticScoreXView.setText(String.valueOf(ticScoreX));
        ticScoreOView.setText(String.valueOf(ticScoreO));
        ticDrawView.setText(String.valueOf(ticDraws));
        if (ticNet && !ticConnected) {
            ticPill.setText("Waiting for the other phone...");
        } else if (ticGame.winner != TicTacToe.EMPTY) {
            ticPill.setText(ticNet
                    ? (ticGame.winner == ticMyMark ? "You win!" : "Opponent wins!")
                    : ticVsCpu
                    ? (ticGame.winner == TicTacToe.CROSS ? "You win!" : "Computer wins!")
                    : (ticGame.winner == TicTacToe.CROSS ? "Cross wins!" : "Dot wins!"));
        } else if (ticGame.draw) {
            ticPill.setText("Draw!");
        } else if (ticNet) {
            ticPill.setText(ticGame.turn == ticMyMark
                    ? "Your turn — " + (ticMyMark == TicTacToe.CROSS ? "Cross" : "Dot")
                    : "Opponent's turn");
        } else {
            ticPill.setText(ticVsCpu
                    ? (ticGame.turn == TicTacToe.CROSS ? "Your turn — Cross" : "Computer is thinking...")
                    : (ticGame.turn == TicTacToe.CROSS ? "Cross turn" : "Dot turn"));
        }
    }

    private void onTicCell(int cell) {
        if (ticNet) {
            if (!ticConnected || ticGame.turn != ticMyMark) return;
            if (mode == MODE_GUEST) {
                if (ticGame.board[cell] != TicTacToe.EMPTY) return;
                sendLine("TTT MOVE " + cell);
                ticGame.play(cell); // optimistic; host state confirms
                updateTicHud();
                ticView.invalidate();
                return;
            }
            if (!ticGame.play(cell)) return;
            afterTicMove();
            return;
        }
        if (ticVsCpu && ticGame.turn != TicTacToe.CROSS) return;
        if (!ticGame.play(cell)) return;
        afterTicMove();
    }

    private void afterTicMove() {
        if (ticGame.winner == TicTacToe.CROSS) ticScoreX++;
        else if (ticGame.winner == TicTacToe.DOT) ticScoreO++;
        else if (ticGame.draw) ticDraws++;
        updateTicHud();
        ticView.invalidate();
        if (ticNet && mode == MODE_HOST) sendTicState();
        maybeTicCpu();
    }

    private void maybeTicCpu() {
        if (!ticVsCpu || ticGame.turn != TicTacToe.DOT
                || ticGame.winner != TicTacToe.EMPTY || ticGame.draw) return;
        ui.postDelayed(() -> {
            if (ticLayout.getVisibility() != View.VISIBLE) return;
            int cell = ticGame.computerMove(TicTacToe.DOT, random);
            if (cell >= 0 && ticGame.play(cell)) afterTicMove();
        }, 550);
    }

    /** Bluetooth diagnostics so the user can test the setup on the phone. */
    private void testBluetooth() {
        StringBuilder report = new StringBuilder();
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) {
            report.append("✕ This phone has no Bluetooth.\n");
        } else {
            report.append("✓ Bluetooth hardware found\n");
            report.append(adapter.isEnabled()
                    ? "✓ Bluetooth is ON\n"
                    : "✕ Bluetooth is OFF — turn it on in Settings\n");
            boolean permission = Build.VERSION.SDK_INT < 31
                    || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                            == PackageManager.PERMISSION_GRANTED;
            report.append(permission
                    ? "✓ Bluetooth permission granted\n"
                    : "✕ Bluetooth permission not granted yet\n");
            try {
                Set<BluetoothDevice> bonded = adapter.getBondedDevices();
                if (bonded == null || bonded.isEmpty()) {
                    report.append("✕ No paired phones — pair the other phone in "
                            + "Settings > Bluetooth first\n");
                } else {
                    report.append("✓ Paired devices: ").append(bonded.size()).append("\n");
                    for (BluetoothDevice d : bonded) {
                        String name;
                        try { name = d.getName(); } catch (SecurityException e) { name = null; }
                        report.append("   • ").append(name == null ? "Mobile" : name)
                                .append("\n");
                    }
                }
            } catch (SecurityException e) {
                report.append("✕ Cannot read paired phones without permission\n");
            }
        }
        report.append("\nTo play: one phone creates a Bluetooth custom room, "
                + "the other joins with the same room name and picks the host phone.");
        new AlertDialog.Builder(this)
                .setTitle("Bluetooth Test")
                .setMessage(report.toString())
                .setPositiveButton("OK", null)
                .show();
    }

    private void chooseLocalPlayers() {
        new AlertDialog.Builder(this)
                .setTitle("Players on One Phone")
                .setItems(new String[]{"3 Players (everyone for themselves)",
                                "4 Players (partners P1+P3 vs P2+P4)"},
                        (d, which) -> {
                            playersWanted = which == 0 ? 3 : 4;
                            startLocal(MODE_LOCAL4);
                        })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void chooseWifi() {
        new AlertDialog.Builder(this)
                .setTitle("Wi-Fi Match")
                .setItems(new String[]{"Create Custom Room", "Join Room (enter IP)"},
                        (d, which) -> {
                            if (which == 0) createCustomRoom(true);
                            else askIpAndJoin();
                        })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void chooseBluetooth() {
        new AlertDialog.Builder(this)
                .setTitle("Bluetooth Match")
                .setItems(new String[]{"Create Custom Room", "Join Room (paired phone)"},
                        (d, which) -> {
                            if (which == 0) createCustomRoom(false);
                            else askRoomNameThenBluetooth();
                        })
                .setNegativeButton("Cancel", null)
                .show();
    }

    /** Custom room: host picks the room name and 2, 3 or 4 players. */
    private void createCustomRoom(boolean wifi) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(10), dp(22), dp(4));
        box.addView(label("Room name", 14, Color.DKGRAY, true));
        EditText nameInput = new EditText(this);
        nameInput.setHint("For example: Ahmad Room");
        nameInput.setText(getSharedPreferences("carrom", MODE_PRIVATE)
                .getString("roomName", "Carrom Room"));
        box.addView(nameInput);
        TextView playersLabel = label(ticNet ? "Players: 2 (Cross vs Dot)" : "Players",
                14, Color.DKGRAY, true);
        playersLabel.setPadding(0, dp(14), 0, dp(4));
        box.addView(playersLabel);
        RadioGroup group = new RadioGroup(this);
        group.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton[] options = new RadioButton[3];
        for (int i = 0; i < 3; i++) {
            options[i] = new RadioButton(this);
            options[i].setText((i + 2) + " Players");
            options[i].setId(i + 2);
            group.addView(options[i]);
        }
        options[2].setChecked(true);
        if (!ticNet) box.addView(group);
        TextView hint = label("Friends join with this room name"
                + (wifi ? " and your IP." : " from their paired phone."),
                12.5f, Color.GRAY, false);
        hint.setPadding(0, dp(10), 0, 0);
        box.addView(hint);
        new AlertDialog.Builder(this)
                .setTitle(wifi ? "Custom Wi-Fi Room" : "Custom Bluetooth Room")
                .setView(box)
                .setPositiveButton("Create Room", (d, w) -> {
                    String name = nameInput.getText().toString().trim();
                    if (name.isEmpty()) name = "Carrom Room";
                    getSharedPreferences("carrom", MODE_PRIVATE).edit()
                            .putString("roomName", name).apply();
                    int players = ticNet ? 2 : group.getCheckedRadioButtonId();
                    if (players < 2 || players > 4) players = 4;
                    if (wifi) startWifiHost(players, name);
                    else startBluetoothHost(players, name);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void askRoomNameThenBluetooth() {
        EditText input = new EditText(this);
        input.setHint("Room name");
        input.setText(getSharedPreferences("carrom", MODE_PRIVATE)
                .getString("roomName", "Carrom Room"));
        new AlertDialog.Builder(this)
                .setTitle("Join Bluetooth Room")
                .setMessage("Enter the room name the host created.")
                .setView(input)
                .setPositiveButton("Next", (d, w) -> {
                    guestRoomName = input.getText().toString().trim();
                    if (guestRoomName.isEmpty()) guestRoomName = "Carrom Room";
                    startBluetoothJoin();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showHome() {
        closeTransport();
        physicsRunning = false;
        loopGeneration++;
        if (homeScroll != null) homeScroll.setVisibility(View.VISIBLE);
        menuScroll.setVisibility(View.GONE);
        gameLayout.setVisibility(View.GONE);
        if (ticLayout != null) ticLayout.setVisibility(View.GONE);
        if (ticMenuScroll != null) ticMenuScroll.setVisibility(View.GONE);
    }

    private void showMenu() {
        ticNet = false;
        if (ticMenuScroll != null) ticMenuScroll.setVisibility(View.GONE);
        if (homeScroll != null) homeScroll.setVisibility(View.GONE);
        menuScroll.setVisibility(View.VISIBLE);
        gameLayout.setVisibility(View.GONE);
        if (ticLayout != null) ticLayout.setVisibility(View.GONE);
        physicsRunning = false;
    }

    private void showGame() {
        if (homeScroll != null) homeScroll.setVisibility(View.GONE);
        menuScroll.setVisibility(View.GONE);
        gameLayout.setVisibility(View.VISIBLE);
        if (ticLayout != null) ticLayout.setVisibility(View.GONE);
        winnerShown = false;
        updateHud();
        gameView.syncStrikerFromEngine();
        syncSlider();
        gameView.invalidate();
    }

    private void syncSlider() {
        if (strikerSlider == null) return;
        double sPos = gameView.getStrikerX();
        boolean reversed = gameView.viewPlayer == 2 || gameView.viewPlayer == 3;
        double range = Engine.BASE_X_MAX - Engine.BASE_X_MIN;
        int progress = (int) Math.round(reversed
                ? 1000 * (Engine.BASE_X_MAX - sPos) / range
                : 1000 * (sPos - Engine.BASE_X_MIN) / range);
        sliderGuard = true;
        strikerSlider.setProgress(Math.max(0, Math.min(1000, progress)));
        sliderGuard = false;
    }

    private String playerName(int player) {
        if (mode == MODE_CPU) return player == 1 ? "You" : "Computer";
        if (mode == MODE_LOCAL || mode == MODE_LOCAL4) return "Player " + player;
        if (player == myPlayer) return "You";
        return engine.numPlayers >= 3 ? "Player " + player : "Opponent";
    }

    private String teamName(int team) {
        if (engine.numPlayers == 4) {
            return team == 1 ? "White Team P1+P3" : "Black Team P2+P4";
        }
        return playerName(team);
    }

    private void updateHud() {
        int cardCount = engine.numPlayers == 3 ? 3 : 2;
        buildScoreCards(cardCount);
        int[] cardColors = {Color.parseColor("#4C2A9E"), Color.parseColor("#2A1458")};
        int turnTeam = engine.team(engine.turn);
        for (int i = 0; i < cardCount; i++) {
            int idx = i + 1;
            nameViews.get(i).setText(engine.numPlayers == 3
                    ? playerName(idx) : teamName(idx));
            scoreNums.get(i).setText(String.valueOf(engine.scoreOf(idx)));
            if (mode == MODE_CPU && idx == 2) avatarViews.get(i).variant = 2;
            avatarViews.get(i).invalidate();
            boolean active = turnTeam == idx && engine.phase != Engine.PHASE_OVER;
            scoreCards.get(i).setBackground(cardBg(cardColors, 24,
                    active ? Color.parseColor("#FFC24B")
                            : Color.argb(45, 255, 255, 255),
                    active ? 2 : 1));
        }

        String pill;
        if (engine.phase == Engine.PHASE_OVER) {
            if (engine.winner == 0) pill = "Match drawn!";
            else if (engine.numPlayers == 3) {
                pill = (mode == MODE_HOST || mode == MODE_GUEST) && engine.winner == myPlayer
                        ? "You win!" : "Player " + engine.winner + " wins!";
            }
            else if (engine.numPlayers == 4) pill = teamName(engine.winner) + " wins!";
            else if (mode == MODE_CPU) pill = engine.winner == 1 ? "You win!" : "Computer wins!";
            else if (mode == MODE_LOCAL) pill = "Player " + engine.winner + " wins!";
            else pill = engine.winner == engine.team(myPlayer) ? "You win!" : "Opponent wins!";
        } else if ((mode == MODE_HOST || mode == MODE_GUEST) && !connected) {
            pill = "Waiting for players " + engine.connectedCount + "/" + engine.numPlayers;
        } else if (mode == MODE_LOCAL || mode == MODE_LOCAL4) {
            pill = "Player " + engine.turn + "'s turn";
        } else if (mode == MODE_CPU) {
            pill = engine.turn == 1 ? "Your turn" : "Computer's turn";
        } else if (engine.turn == myPlayer) {
            pill = "Your turn";
        } else {
            pill = engine.numPlayers >= 3
                    ? "Player " + engine.turn + "'s turn" : "Opponent's turn";
        }
        turnPill.setText(pill);

        String extra = "";
        if (mode == MODE_HOST || mode == MODE_GUEST) {
            extra = "  •  Players connected: " + engine.connectedCount + "/" + engine.numPlayers
                    + (mode == MODE_GUEST ? "  •  You are Player " + myPlayer : "");
        }
        statusView.setText(engine.message + extra);
        gameView.viewPlayer = effectiveViewPlayer();
        syncSlider();

        if (engine.phase == Engine.PHASE_OVER && !winnerShown
                && gameLayout.getVisibility() == View.VISIBLE) {
            winnerShown = true;
            String title;
            if (engine.winner == 0) title = "Match Drawn";
            else if (engine.numPlayers == 3) {
                title = (mode == MODE_HOST || mode == MODE_GUEST) && engine.winner == myPlayer
                        ? "You Win!" : "Player " + engine.winner + " Wins!";
            }
            else if (engine.numPlayers == 4) title = teamName(engine.winner) + " Wins!";
            else if (mode == MODE_LOCAL) title = "Player " + engine.winner + " Wins!";
            else title = engine.winner == engine.team(myPlayer) ? "You Win!" : "Opponent Wins!";
            new AlertDialog.Builder(this)
                    .setTitle(title)
                    .setMessage(engine.numPlayers == 3
                            ? "Final score:  " + playerName(1) + " " + engine.score1
                                    + "  •  " + playerName(2) + " " + engine.score2
                                    + "  •  " + playerName(3) + " " + engine.score3
                            : "Final score:  " + teamName(1) + " " + engine.score1
                                    + "  —  " + engine.score2 + " " + teamName(2))
                    .setPositiveButton("Play Again", (d, w) -> requestNewMatch())
                    .setNegativeButton("Menu", (d, w) -> { closeTransport(); showMenu(); })
                    .show();
        }
        if (engine.phase != Engine.PHASE_OVER) winnerShown = false;
    }

    private int effectiveViewPlayer() {
        if (mode == MODE_LOCAL || mode == MODE_LOCAL4) return engine.turn;
        if (mode == MODE_GUEST) return myPlayer;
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
                        + "3-player matches: everyone plays for themselves, "
                        + "any coin you pocket scores 10 for you, highest score wins.\n"
                        + "4-player matches: partners sit opposite (P1+P3 white, "
                        + "P2+P4 black) and share one team score. On one phone the "
                        + "board turns to each player; on separate phones every "
                        + "player sees their own side at the bottom.\n\n"
                        + "Cross & Dot: tap a box to place your cross or dot. "
                        + "First to make a line of three wins the round.\n\n"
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
        engine.reset(m == MODE_LOCAL4 ? playersWanted : 2);
        showGame();
        startPhysicsLoop();
    }

    private void requestNewMatch() {
        if (mode == MODE_GUEST) {
            sendLine("REMATCH");
            toast("New match request sent to the host");
            return;
        }
        engine.reset(engine.numPlayers);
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
        if (mode == MODE_LOCAL || mode == MODE_LOCAL4) return true;
        if (mode == MODE_CPU) return engine.turn == 1;
        if (mode == MODE_HOST) return connected && engine.turn == 1;
        if (mode == MODE_GUEST) return connected && engine.turn == myPlayer;
        return false;
    }

    @Override
    public void onStrikerMoved(double logicalX) {
        double[] pos = Engine.strikerPos(engine.turn, logicalX);
        engine.striker.x = pos[0];
        engine.striker.y = pos[1];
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
        return Bot.bestShot(engine, random);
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

    private void startWifiHost(int players, String room) {
        roomName = room;
        closeTransport();
        mode = MODE_HOST;
        myPlayer = 1;
        playersWanted = players;
        connected = false;
        waitingForPeer = true;
        transportOpen = true;
        engine.reset(players);
        engine.connectedCount = 1;
        String ip = localIp();
        menuStatus.setText("Room \"" + roomName + "\" created for " + players
                + " players! IP: " + (ip == null ? "(turn Wi-Fi on)" : ip));
        if (ticNet) {
            ticMyMark = TicTacToe.CROSS;
            setupTicNetworkScreen("Room \"" + roomName + "\"  •  IP: " + ip
                    + " — waiting for opponent");
        } else {
            showGame();
            statusView.setText("Room \"" + roomName + "\"  •  IP: " + ip
                    + " — waiting for " + (players - 1) + " more phone(s)");
        }
        startPhysicsLoop();
        new Thread(() -> {
            try {
                serverSocket = new ServerSocket(PORT);
                while (transportOpen) {
                    Socket sock = serverSocket.accept();
                    int slot = freeSlot();
                    if (slot == 0) { sock.close(); continue; }
                    Conn conn = new Conn();
                    conn.player = slot;
                    conn.wifi = sock;
                    attachTransport(conn, sock.getInputStream(), sock.getOutputStream());
                }
            } catch (IOException e) {
                if (transportOpen && waitingForPeer) {
                    ui.post(() -> toast("Room closed: " + e.getMessage()));
                }
            }
        }).start();
    }

    private int freeSlot() {
        synchronized (conns) {
            for (int slot = 2; slot <= playersWanted; slot++) {
                boolean taken = false;
                for (Conn c : conns) if (c.open && c.player == slot) taken = true;
                if (!taken) return slot;
            }
        }
        return 0;
    }

    private void refreshConnected() {
        int open = 0;
        synchronized (conns) {
            for (Conn c : conns) if (c.open) open++;
        }
        if (mode == MODE_HOST) {
            engine.connectedCount = 1 + open;
            connected = open >= playersWanted - 1;
            waitingForPeer = !connected;
        } else if (mode == MODE_GUEST) {
            connected = open > 0;
        }
    }

    private void askIpAndJoin() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(8), dp(22), dp(4));
        box.addView(label("Host IP", 14, Color.DKGRAY, true));
        EditText input = new EditText(this);
        input.setHint("For example 192.168.1.5");
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setText(getSharedPreferences("carrom", MODE_PRIVATE)
                .getString("lastIp", ""));
        box.addView(input);
        TextView roomLabel = label("Room name", 14, Color.DKGRAY, true);
        roomLabel.setPadding(0, dp(12), 0, 0);
        box.addView(roomLabel);
        EditText roomInput = new EditText(this);
        roomInput.setHint("Room name the host created");
        roomInput.setText(getSharedPreferences("carrom", MODE_PRIVATE)
                .getString("roomName", "Carrom Room"));
        box.addView(roomInput);
        new AlertDialog.Builder(this)
                .setTitle("Join Wi-Fi Room")
                .setMessage("Both phones must be on the same Wi-Fi or hotspot.")
                .setView(box)
                .setPositiveButton("Join", (d, w) -> {
                    String ip = input.getText().toString().trim();
                    guestRoomName = roomInput.getText().toString().trim();
                    if (guestRoomName.isEmpty()) guestRoomName = "Carrom Room";
                    if (!ip.isEmpty()) {
                        getSharedPreferences("carrom", MODE_PRIVATE).edit()
                                .putString("lastIp", ip)
                                .putString("roomName", guestRoomName).apply();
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
        transportOpen = true;
        engine.reset(2);
        engine.message = "Connecting to host...";
        if (ticNet) {
            ticMyMark = TicTacToe.DOT;
            setupTicNetworkScreen("Connecting to room \"" + guestRoomName + "\"...");
        } else showGame();
        new Thread(() -> {
            try {
                Socket s = new Socket();
                s.connect(new java.net.InetSocketAddress(ip, PORT), 8000);
                Conn conn = new Conn();
                conn.wifi = s;
                attachTransport(conn, s.getInputStream(), s.getOutputStream());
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

    private void startBluetoothHost(int players, String room) {
        roomName = room;
        if (!ensureBluetoothPermission()) return;
        BluetoothAdapter adapter = btAdapter();
        if (adapter == null) return;
        closeTransport();
        mode = MODE_HOST;
        myPlayer = 1;
        playersWanted = players;
        connected = false;
        waitingForPeer = true;
        transportOpen = true;
        engine.reset(players);
        engine.connectedCount = 1;
        menuStatus.setText("Bluetooth room \"" + roomName + "\" created for "
                + players + " players.");
        if (ticNet) {
            ticMyMark = TicTacToe.CROSS;
            setupTicNetworkScreen("Bluetooth room \"" + roomName
                    + "\" — waiting for opponent");
        } else {
            showGame();
            statusView.setText("Room \"" + roomName + "\" — waiting for "
                    + (players - 1) + " more phone(s) on Bluetooth...");
        }
        try {
            Intent discoverable = new Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE);
            discoverable.putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300);
            startActivity(discoverable);
        } catch (Exception ignored) {}
        startPhysicsLoop();
        new Thread(() -> {
            try {
                btServer = adapter.listenUsingRfcommWithServiceRecord("CarromBoard", BT_UUID_REAL);
                while (transportOpen) {
                    BluetoothSocket sock = btServer.accept();
                    int slot = freeSlot();
                    if (slot == 0) { sock.close(); continue; }
                    Conn conn = new Conn();
                    conn.player = slot;
                    conn.bt = sock;
                    attachTransport(conn, sock.getInputStream(), sock.getOutputStream());
                }
            } catch (IOException e) {
                if (transportOpen && waitingForPeer) {
                    ui.post(() -> toast("Bluetooth room closed: " + e.getMessage()));
                }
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
        transportOpen = true;
        engine.reset(2);
        engine.message = "Connecting over Bluetooth...";
        if (ticNet) {
            ticMyMark = TicTacToe.DOT;
            setupTicNetworkScreen("Connecting to room \"" + guestRoomName + "\"...");
        } else showGame();
        new Thread(() -> {
            try {
                BluetoothSocket s = device.createRfcommSocketToServiceRecord(BT_UUID_REAL);
                s.connect();
                Conn conn = new Conn();
                conn.bt = s;
                attachTransport(conn, s.getInputStream(), s.getOutputStream());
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
    private void attachTransport(Conn conn, InputStream is, OutputStream os) {
        try {
            conn.in = new BufferedReader(new InputStreamReader(is, "UTF-8"));
            conn.out = new BufferedWriter(new OutputStreamWriter(os, "UTF-8"));
        } catch (Exception e) {
            return;
        }
        conns.add(conn);
        conn.writer = new Thread(() -> {
            try {
                while (conn.open && transportOpen) {
                    String line = conn.queue.take();
                    conn.out.write(line);
                    conn.out.newLine();
                    conn.out.flush();
                }
            } catch (Exception ignored) {
            }
        });
        conn.writer.start();
        ui.post(() -> {
            refreshConnected();
            if (mode == MODE_GUEST) {
                connected = true;
                sendLine("HELLO " + guestRoomName.replace(' ', '_'));
            }
            updateHud();
            gameView.syncStrikerFromEngine();
            gameView.invalidate();
            startPhysicsLoop();
        });
        new Thread(() -> {
            try {
                String line;
                while (conn.open && transportOpen && (line = conn.in.readLine()) != null) {
                    final String msg = line;
                    ui.post(() -> handleMessage(msg, conn));
                }
            } catch (IOException ignored) {
            }
            boolean wasOpen = conn.open;
            conn.open = false;
            conns.remove(conn);
            if (wasOpen && transportOpen) {
                ui.post(() -> {
                    refreshConnected();
                    if (ticNet) {
                        ticConnected = false;
                        toast("Opponent disconnected");
                        ticPill.setText("Opponent disconnected — waiting to rejoin");
                    } else if (mode == MODE_HOST) {
                        toast("Player " + conn.player + " disconnected");
                        engine.message = "Player " + conn.player
                                + " disconnected — they can rejoin the room";
                        sendState();
                    } else {
                        toast("Disconnected from host");
                        engine.message = "Disconnected from host — join the room again from the menu";
                    }
                    if (!ticNet) updateHud();
                });
            }
        }).start();
    }

    private void handleMessage(String line, Conn from) {
        try {
            if (line.startsWith("TTT STATE ")) {
                if (mode == MODE_GUEST && ticNet) applyTicState(line);
            } else if (line.startsWith("TTT MOVE ")) {
                if (mode == MODE_HOST && ticNet && ticGame.turn == TicTacToe.DOT) {
                    int cell = Integer.parseInt(line.split(" ")[2]);
                    if (ticGame.play(cell)) afterTicMove();
                    else sendTicState();
                } else if (mode == MODE_HOST && ticNet) {
                    sendTicState();
                }
            } else if (line.equals("TTT REMATCH")) {
                if (mode == MODE_HOST && ticNet) {
                    toast("Opponent asked for a new round — started");
                    newTicRound();
                }
            } else if (line.startsWith("WELCOME")) {
                if (mode == MODE_GUEST) {
                    String[] p = line.split(" ");
                    if (p.length >= 3) {
                        myPlayer = Integer.parseInt(p[1]);
                        playersWanted = Integer.parseInt(p[2]);
                        engine.reset(playersWanted);
                    }
                    connected = true;
                    if (ticNet) {
                        ticMyMark = myPlayer == 1 ? TicTacToe.CROSS : TicTacToe.DOT;
                        ticConnected = true;
                        toast("Joined room \"" + guestRoomName + "\" — you are "
                                + (ticMyMark == TicTacToe.CROSS ? "Cross" : "Dot"));
                        updateTicHud();
                        ticView.invalidate();
                    } else {
                        toast("Joined room \"" + guestRoomName + "\" — you are Player "
                                + myPlayer + " of " + playersWanted);
                        updateHud();
                        gameView.syncStrikerFromEngine();
                        gameView.invalidate();
                    }
                }
            } else if (line.startsWith("STATE ")) {
                if (mode == MODE_GUEST) {
                    engine.decode(line);
                    connected = engine.connectedCount >= engine.numPlayers;
                    gameView.syncStrikerFromEngine();
                    if (engine.phase == Engine.PHASE_AIM) gameView.remoteAimActive = false;
                    updateHud();
                    gameView.invalidate();
                }
            } else if (line.startsWith("SHOT ")) {
                if (mode == MODE_HOST && from.player == engine.turn
                        && engine.phase == Engine.PHASE_AIM && connected) {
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
                } else if (mode == MODE_HOST) {
                    sendState(); // resync the sender so it does not stay locked
                }
            } else if (line.startsWith("AIM ")) {
                String[] p = line.split(" ");
                gameView.remoteAimX = Double.parseDouble(p[1]);
                gameView.remoteAimAngle = Double.parseDouble(p[2]);
                gameView.remoteAimPower = Double.parseDouble(p[3]);
                gameView.remoteAimActive = "1".equals(p[4]);
                double[] pos = Engine.strikerPos(engine.turn, gameView.remoteAimX);
                engine.striker.x = pos[0];
                engine.striker.y = pos[1];
                gameView.syncStrikerFromEngine();
                syncSlider();
                gameView.invalidate();
                if (mode == MODE_HOST) sendLineExcept(from, line);
            } else if (line.startsWith("POS ")) {
                double sPos = Double.parseDouble(line.split(" ")[1]);
                double[] pos = Engine.strikerPos(engine.turn, sPos);
                engine.striker.x = pos[0];
                engine.striker.y = pos[1];
                gameView.syncStrikerFromEngine();
                syncSlider();
                gameView.invalidate();
                if (mode == MODE_HOST) sendLineExcept(from, line);
            } else if (line.equals("REMATCH")) {
                if (mode == MODE_HOST) {
                    engine.reset(engine.numPlayers);
                    sendState();
                    updateHud();
                    gameView.syncStrikerFromEngine();
                    gameView.invalidate();
                    toast("Player " + from.player + " asked for a new match — started");
                }
            } else if (line.startsWith("HELLO")) {
                if (mode == MODE_HOST) {
                    String theirRoom = line.length() > 6
                            ? line.substring(6).replace('_', ' ') : "";
                    if (!theirRoom.equalsIgnoreCase(roomName)) {
                        sendLineTo(from, "DENIED");
                        toast("A phone tried to join with the wrong room name");
                        new Thread(() -> {
                            try { Thread.sleep(400); } catch (Exception ignored) {}
                            from.open = false;
                            try { if (from.wifi != null) from.wifi.close(); }
                            catch (Exception ignored) {}
                            try { if (from.bt != null) from.bt.close(); }
                            catch (Exception ignored) {}
                        }).start();
                    } else {
                        sendLineTo(from, "WELCOME " + from.player + " " + playersWanted);
                        refreshConnected();
                        if (ticNet) {
                            ticConnected = true;
                            toast("Opponent joined room \"" + roomName + "\" — match started!");
                            sendTicState();
                            updateTicHud();
                            ticView.invalidate();
                        } else {
                            toast("Player " + from.player + " joined ("
                                    + engine.connectedCount + "/" + playersWanted + ")");
                            if (connected) toast("All players connected! Match started");
                            sendState();
                            updateHud();
                        }
                    }
                }
            } else if (line.equals("DENIED")) {
                if (mode == MODE_GUEST) {
                    connected = false;
                    toast("Room name does not match the host room");
                    if (ticNet) {
                        ticConnected = false;
                        ticPill.setText("Wrong room name — join again");
                    } else {
                        engine.message = "Wrong room name — check the name and join again";
                        updateHud();
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void sendLine(String line) {
        synchronized (conns) {
            for (Conn c : conns) if (c.open) c.queue.offer(line);
        }
    }

    private void sendLineTo(Conn conn, String line) {
        if (conn != null && conn.open) conn.queue.offer(line);
    }

    private void sendLineExcept(Conn except, String line) {
        synchronized (conns) {
            for (Conn c : conns) if (c.open && c != except) c.queue.offer(line);
        }
    }

    private void sendState() {
        refreshConnected();
        sendLine(engine.encode());
    }

    private void closeTransport() {
        transportOpen = false;
        waitingForPeer = false;
        connected = false;
        try { if (serverSocket != null) serverSocket.close(); } catch (Exception ignored) {}
        try { if (btServer != null) btServer.close(); } catch (Exception ignored) {}
        synchronized (conns) {
            for (Conn c : conns) {
                c.open = false;
                if (c.writer != null) c.writer.interrupt();
                try { if (c.in != null) c.in.close(); } catch (Exception ignored) {}
                try { if (c.out != null) c.out.close(); } catch (Exception ignored) {}
                try { if (c.wifi != null) c.wifi.close(); } catch (Exception ignored) {}
                try { if (c.bt != null) c.bt.close(); } catch (Exception ignored) {}
            }
            conns.clear();
        }
        serverSocket = null;
        btServer = null;
    }

    @Override
    protected void onDestroy() {
        closeTransport();
        physicsRunning = false;
        super.onDestroy();
    }
}
