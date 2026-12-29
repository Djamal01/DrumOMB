package mg.onemanband;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;

public class MainActivity extends Activity {
    private static final int PICK_STYLES = 1, PICK_SF2 = 2, PICK_WAVS = 3, PICK_MAP = 4, PICK_PACK = 5, SAVE_PACK = 6, ASK_BT = 7;
    private static final String[] ACTIONS = {"Start/Stop", "Suivant", "Précédent", "Fill", "Tap", "Break", "Ending", "Var A", "Var B", "Var C", "Var D", "Intro"};

    private Engine engine;
    private Library lib;
    private SharedPreferences prefs;
    private MidiPedal pedal;
    private volatile boolean running;
    private Thread audio;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private int rate = 48000;

    private static final int CHASSIS = 0xFF14505A, CREAM = 0xFFF4E7C8, LCD = 0xFF07100F,
        BG = 0xFF101113, PANEL = 0xFF1B1D21, PAD = 0xFF2B2E34, INK = 0xFFF2F2EE, DIM = 0xFF8B9099,
        AMBER = 0xFFFFA51E, GREEN = 0xFF35D07F, RED = 0xFFE5443B, BLUE = 0xFF3E8BFF;

    private TextView status, title, bpmView;
    private final List<Button[]> cells = new ArrayList<>();
    private final List<Integer> gridNotes = new ArrayList<>();
    private final Button[] pads = new Button[Style.COUNT];
    private final java.util.TreeSet<Integer> extraNotes = new java.util.TreeSet<>();
    private Knob tempoKnob;
    private TextView barView;
    private final List<View> leds = new ArrayList<>();
    private Button editButton, startButton;
    private boolean onLive, locked, mapEnabled;
    private int edited = Style.MAIN, barShown, learning = -1, tab;
    private String styleId = "", kitId = "", mapId = "", folder = Library.STYLES, query = "";
    private Song song;
    private String songId = "";
    private final List<Long> taps = new ArrayList<>();

    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            update();
            ui.postDelayed(this, 60);
        }
    };

    private void update() {
        if (status == null) return;
        int playing = engine.current(), queued = engine.queued(), beat = engine.beat(), beats = engine.beats();
        boolean blink = SystemClock.elapsedRealtime() / 220 % 2 == 0, run = engine.isPlaying();
        int fb = engine.bank().fallbacks;
        status.setText(engine.status() + (fb > 0 ? "  |  repli " + fb : ""));
        bpmView.setText("" + engine.bpm);
        if (tempoKnob != null) tempoKnob.set(engine.bpm);
        if (barView != null) barView.setText(run ? "MES " + engine.bar() : "PRÊT");
        for (int i = 0; i < pads.length; i++) {
            if (pads[i] == null) continue;
            if (i == playing) paint(pads[i], GREEN, BG);
            else if (i == queued) paint(pads[i], blink ? AMBER : PAD, blink ? BG : INK);
            else paint(pads[i], PAD, INK);
        }
        if (startButton != null) {
            startButton.setText(run ? "■\nSTOP long" : "▶\nSTART");
            if (onLive) footswitch(startButton, run ? RED : GREEN);
            else paint(startButton, run ? RED : GREEN, run ? INK : BG);
        }
        for (int i = 0; i < leds.size(); i++) {
            leds.get(i).setVisibility(i < beats ? View.VISIBLE : View.GONE);
            leds.get(i).setBackground(shape(i == beat ? (i == 0 ? AMBER : INK) : PAD, 3));
        }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        int r = AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC);
        if (r > 0) rate = r;
        engine = new Engine(rate);
        lib = new Library(getFilesDir());
        prefs = getSharedPreferences("omb", MODE_PRIVATE);
        engine.autoFill = prefs.getBoolean("autoFill", true);
        engine.click = prefs.getBoolean("click", false);
        engine.splitClick = prefs.getBoolean("split", false);
        engine.crashOnBreak = prefs.getBoolean("crash", true);
        engine.countInBars = prefs.getInt("countIn", 1);
        engine.clickVolume = prefs.getInt("clickVol", 70) / 100f;
        mapEnabled = prefs.getBoolean("mapping", true);
        engine.dynamics = prefs.getInt("dynamics", 1);
        engine.master = prefs.getInt("master", 100) / 100f;
        loadStyle(prefs.getString("style", ""));
        loadKit(prefs.getString("kit", ""));
        loadMap(prefs.getString("map", ""));
        pedal = new MidiPedal(this, this::onControl);
        showNav();
    }

    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) immersive();
    }

    private void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    @Override protected void onDestroy() { pedal.close(); super.onDestroy(); }

    // ---------- Chargement ----------

    private void loadStyle(String id) {
        styleId = "";
        if (id.isEmpty()) { engine.setStyle(Style.demo()); return; }
        try { engine.setStyle(Style.fromBytes(lib.read(Library.STYLES, id))); styleId = id; prefs.edit().putString("style", id).apply(); }
        catch (Exception e) { engine.setStyle(Style.demo()); error("Style illisible, démo chargée", e); }
    }

    private void loadKit(String id) {
        engine.resetMix();
        kitId = "";
        if (id.isEmpty()) readMix(null);
        try {
            SoundBank bank = id.isEmpty() ? new SoundBank(rate) : WavKit.load(lib.read(Library.KITS, id), rate);
            engine.setBank(bank);
            kitId = id;
            prefs.edit().putString("kit", id).apply();
            if (!id.isEmpty()) readMix(lib.meta(Library.KITS, id));
        } catch (Throwable e) {
            engine.setBank(new SoundBank(rate));
            error("Kit illisible ou trop gros, kit intégré utilisé", e);
        }
        applyMap();
    }

    private void loadMap(String id) { mapId = id; prefs.edit().putString("map", id).apply(); applyMap(); }

    private void applyMap() {
        DrumMap m = null;
        if (mapEnabled && !mapId.isEmpty()) {
            try { m = DrumMap.parse(new String(lib.read(Library.MAPS, mapId), "UTF-8")); }
            catch (Exception e) { say("Mapping illisible : ignoré"); }
        }
        engine.bank().setMap(m);
    }

    private void loadSong(String id) {
        try {
            Song s = Song.load(lib.props(lib.data(Library.SONGS, id)));
            loadStyle(s.style);
            loadKit(s.kit);
            loadMap(s.map);
            engine.setSong(s);
            engine.bpm = s.bpm;
            song = s; songId = id;
            showLive();
        } catch (Exception e) { error("Chanson illisible", e); }
    }

    private void freeMode() { song = null; songId = ""; engine.setSong(null); }

    // ---------- Mode Live : façade de pédale, uniquement ce qui sert en jouant ----------

    private boolean landscape() { return getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE; }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (onLive) showLive(); else showNav();
    }

    private void showLive() {
        onLive = true;
        LinearLayout root = screen();
        root.setBackground(shape(CHASSIS, 22));
        root.setPadding(dp(10), dp(8), dp(10), dp(8));

        LinearLayout head = row(root);
        Button nav = pad(head, "≡ NAV", 1, x -> { if (!locked) showNav(); else say("Écran verrouillé"); });
        String name = song != null ? song.name + (song.key.isEmpty() ? "" : " [" + song.key + "]") : styleName();
        title = label(head, name + (song == null || song.notes.isEmpty() ? "" : " - " + song.notes), 16, CREAM);
        title.setSingleLine(true);
        title.setGravity(Gravity.CENTER);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 3));
        Button lock = pad(head, locked ? "DÉVERR." : "VERROU", 1, null);
        lock.setOnLongClickListener(x -> { locked = !locked; lock.setText(locked ? "DÉVERR." : "VERROU"); say(locked ? "Verrouillé" : "Déverrouillé"); return true; });
        nav.setTextSize(13); lock.setTextSize(13);

        LinearLayout upper = column(), lower = column();
        if (landscape()) {
            LinearLayout sides = weighted(root, 1);
            sides.addView(upper, new LinearLayout.LayoutParams(0, -1, 1));
            sides.addView(lower, new LinearLayout.LayoutParams(0, -1, 1));
        } else {
            root.addView(upper, new LinearLayout.LayoutParams(-1, 0, 4.2f));
            root.addView(lower, new LinearLayout.LayoutParams(-1, 0, 5.8f));
        }

        // Écran LCD
        LinearLayout lcd = column();
        lcd.setBackground(shape(LCD, 14));
        lcd.setPadding(dp(14), dp(4), dp(14), dp(6));
        LinearLayout numbers = new LinearLayout(this);
        lcd.addView(numbers, new LinearLayout.LayoutParams(-1, 0, 1));
        bpmView = digits();
        bpmView.setTextSize(52);
        bpmView.setBackground(shape(LCD, 0));
        bpmView.setOnClickListener(x -> { if (!locked) askBpm(); });
        numbers.addView(bpmView, new LinearLayout.LayoutParams(0, -1, 1));
        LinearLayout info = column();
        info.setGravity(Gravity.CENTER_VERTICAL);
        status = label(info, "", 18, CREAM);
        status.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        barView = label(info, "", 14, AMBER);
        numbers.addView(info, new LinearLayout.LayoutParams(0, -1, 1.6f));
        beatRow(lcd);
        upper.addView(lcd, new LinearLayout.LayoutParams(-1, 0, 1.3f));

        // Potentiomètres et tempo
        LinearLayout knobs = weighted(upper, 1);
        tempoKnob = knob(knobs, "TEMPO", 30, 300, engine.bpm, v -> { if (!locked) setBpm(v); });
        LinearLayout middle = column();
        knobs.addView(middle, new LinearLayout.LayoutParams(0, -1, 1.2f));
        LinearLayout tapRow = weighted(middle, 1), steps = weighted(middle, 1);
        pad(tapRow, "TAP", 1, x -> act(4));
        pad(steps, "−", 1, x -> setBpm(engine.bpm - 1));
        pad(steps, "+", 1, x -> setBpm(engine.bpm + 1));
        knob(knobs, "VOLUME", 0, 150, Math.round(engine.master * 100), v -> { if (!locked) { engine.master = v / 100f; prefs.edit().putInt("master", v).apply(); } });

        // Variations et fills
        java.util.Arrays.fill(pads, null);
        LinearLayout vars = weighted(lower, 1.3f), fills = weighted(lower, 1);
        for (int i = 0; i < 4; i++) {
            int v = i;
            char letter = (char) ('A' + i);
            Button b = pad(vars, "VAR\n" + letter, 1, x -> act(7 + v));
            b.setTextSize(22);
            pads[Style.MAIN + i] = b;
            pads[Style.FILL + i] = pad(fills, "FILL " + letter, 1, x -> { if (!engine.fillTo(v)) say("Fill indisponible"); });
        }
        LinearLayout extra = weighted(lower, 1);
        pads[Style.INTRO] = pad(extra, "INTRO", 1, x -> act(11));
        pads[Style.ENDING] = pad(extra, "ENDING", 1, x -> act(6));
        Button auto = pad(extra, engine.autoFill ? "● AUTO\nFILL" : "○ AUTO\nFILL", 1.2f, null);
        auto.setOnClickListener(x -> {
            engine.autoFill = !engine.autoFill;
            prefs.edit().putBoolean("autoFill", engine.autoFill).apply();
            auto.setText(engine.autoFill ? "● AUTO\nFILL" : "○ AUTO\nFILL");
        });
        Button brk = pad(extra, "BREAK\nreprise", 1.2f, x -> act(5));
        paint(brk, AMBER, BG);

        // Footswitches
        LinearLayout feet = weighted(lower, 1.9f);
        footswitch(pad(feet, "◀\nPREV", 1, x -> act(2)), PAD);
        startPad(feet, 1.3f);
        footswitch(startButton, GREEN);
        footswitch(pad(feet, "▶▶\nNEXT", 1, x -> act(1)), PAD);

        setContentView(root);
        immersive();
        update();
    }

    private void footswitch(Button b, int color) {
        GradientDrawable g = shape(color, 60);
        g.setStroke(dp(7), 0xFFB9BEC4);
        b.setBackground(g);
        b.setTextColor(color == GREEN ? BG : INK);
    }

    private Knob knob(LinearLayout parent, String name, int min, int max, int value, Knob.Listener listener) {
        LinearLayout box = column();
        Knob k = new Knob(this, min, max, value, listener);
        box.addView(k, new LinearLayout.LayoutParams(-1, 0, 1));
        TextView t = label(box, name, 12, CREAM);
        t.setGravity(Gravity.CENTER);
        parent.addView(box, new LinearLayout.LayoutParams(0, -1, 1));
        return k;
    }

    private void startPad(LinearLayout line, float weight) {
        startButton = pad(line, "START", weight, x -> { if (engine.isPlaying()) say("Maintenez pour arrêter"); else act(0); });
        startButton.setOnLongClickListener(x -> { engine.breakNow(); return true; });
    }

    private void beatRow(LinearLayout parent) {
        leds.clear();
        LinearLayout line = new LinearLayout(this);
        for (int i = 0; i < 16; i++) {
            View led = new View(this);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(8), 1);
            p.setMargins(dp(3), dp(3), dp(3), dp(1));
            line.addView(led, p);
            leds.add(led);
        }
        parent.addView(line);
    }

    // ---------- Mode Navigation : liste des rythmes, barre de transport, onglets en bas ----------

    private static final String[] TABS = {"Rythmes", "Grille", "Mixeur", "Réglages"};

    private void showNav() {
        onLive = false;
        LinearLayout root = screen();
        LinearLayout info = row(root);
        status = label(info, "", 14, AMBER);
        status.setSingleLine(true);
        status.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        title = label(info, styleName() + "  |  " + kitName() + (song == null ? "" : "  |  " + song.name), 13, DIM);
        title.setSingleLine(true);
        beatRow(root);

        ScrollView scroll = new ScrollView(this);
        LinearLayout body = column();
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        // Barre de transport
        LinearLayout deck = column();
        deck.setBackground(shape(PANEL, 10));
        root.addView(deck);
        LinearLayout tempo = row(deck);
        pad(tempo, "−", 1, x -> setBpm(engine.bpm - 1));
        bpmView = digits();
        bpmView.setTextSize(24);
        bpmView.setOnClickListener(x -> askBpm());
        add(tempo, bpmView, 1.4f);
        pad(tempo, "+", 1, x -> setBpm(engine.bpm + 1));
        pad(tempo, "TAP", 1, x -> act(4));
        startPad(tempo, 1.6f);
        LinearLayout test = row(deck);
        java.util.Arrays.fill(pads, null);
        String[] names = {"IN", "A", "B", "C", "D", "END"};
        int[] sections = {Style.INTRO, Style.MAIN, Style.MAIN + 1, Style.MAIN + 2, Style.MAIN + 3, Style.ENDING};
        int[] actions = {11, 7, 8, 9, 10, 6};
        for (int i = 0; i < names.length; i++) {
            int a = actions[i];
            pads[sections[i]] = pad(test, names[i], 1, x -> act(a));
        }
        pad(test, "FILL", 1.2f, x -> act(3));

        LinearLayout bar = row(root);
        for (int i = 0; i < TABS.length; i++) {
            int n = i;
            Button b = pad(bar, (tab == i ? "●\n" : "○\n") + TABS[i], 1, x -> { saveMix(); tab = n; showNav(); });
            b.setTextSize(11);
            paint(b, BG, tab == i ? AMBER : DIM);
        }
        Button live = pad(bar, "LIVE ▶", 1.3f, x -> { saveMix(); showLive(); });
        paint(live, RED, INK);

        if (tab == 0) libraryTab(body);
        else if (tab == 1) gridTab(body);
        else if (tab == 2) mixerTab(body);
        else settingsTab(body);
        setContentView(root);
        immersive();
        update();
    }

    private String styleName() { return styleId.isEmpty() ? "Style démo" : lib.meta(Library.STYLES, styleId).getProperty("name", "Style"); }
    private String kitName() { return kitId.isEmpty() ? "Kit intégré" : lib.meta(Library.KITS, kitId).getProperty("name", "Kit"); }
    private void askBpm() { prompt("BPM (30 à 300)", "" + engine.bpm, false, v -> setBpm(number(v, engine.bpm))); }

    private void gridTab(LinearLayout root) {
        LinearLayout tools = row(root);
        editButton = button(tools, "", x -> new AlertDialog.Builder(this).setTitle("Section à éditer")
            .setItems(Style.NAMES, (d, w) -> { edited = w; barShown = 0; showNav(); }).show());
        button(tools, "Mesure >", x -> { barShown++; drawGrid(); });
        button(tools, "Enregistrer style + tempo", x -> saveStyle());
        button(tools, "+ Instrument", x -> {
            String[] all = new String[47];
            for (int i = 0; i < all.length; i++) all[i] = Kit.noteName(35 + i);
            new AlertDialog.Builder(this).setTitle("Ajouter une ligne").setItems(all, (d, w) -> { extraNotes.add(35 + w); showNav(); }).show();
        });
        label(root, "Appui : ajouter ou enlever. Appui long : force faible, moyenne ou forte.", 12, DIM);
        Pattern section = engine.pattern(edited);
        java.util.TreeSet<Integer> rows = section == null ? new java.util.TreeSet<>() : section.notes();
        rows.addAll(extraNotes);
        for (int n : new int[]{36, 38, 42, 46}) rows.add(n);
        gridNotes.clear();
        gridNotes.addAll(rows);
        cells.clear();
        for (int note : gridNotes) {
            LinearLayout line = row(root);
            TextView t = label(line, Kit.noteName(note), 11, INK);
            t.setWidth(dp(84));
            t.setSingleLine(true);
            Button[] buttons = new Button[16];
            for (int s = 0; s < 16; s++) {
                int step = s;
                Button cell = new Button(this);
                cell.setMinWidth(0); cell.setMinimumWidth(0);
                cell.setStateListAnimator(null);
                cell.setOnClickListener(x -> editCell(note, step, false));
                cell.setOnLongClickListener(x -> { editCell(note, step, true); return true; });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(38), 1);
                p.setMargins(dp(s % 4 == 0 ? 3 : 1), dp(1), 0, dp(1));
                line.addView(cell, p);
                buttons[s] = cell;
            }
            cells.add(buttons);
        }
        drawGrid();
    }

    private void editCell(int note, int step, boolean strength) {
        Pattern p = engine.pattern(edited);
        int bar = p == null ? Pattern.PPQ * 4 : p.barTicks, from = barShown * bar + step * Pattern.STEP;
        if (step * Pattern.STEP >= bar) return;
        int v = p == null ? 0 : p.velocity(from, from + Pattern.STEP, note);
        synchronized (engine) {
            if (strength && v > 0) p.setVelocity(from, from + Pattern.STEP, note, v < 65 ? 90 : v < 105 ? 120 : 45);
            else if (v > 0) p.clear(from, from + Pattern.STEP, note);
            else engine.addNote(edited, from, note);
        }
        drawGrid();
    }

    private void drawGrid() {
        Pattern p = engine.pattern(edited);
        int bar = p == null ? Pattern.PPQ * 4 : p.barTicks, bars = p == null ? 1 : p.length / bar;
        barShown %= bars;
        editButton.setText(Style.NAMES[edited] + "  " + (barShown + 1) + "/" + bars);
        for (int r = 0; r < cells.size(); r++) for (int s = 0; s < 16; s++) {
            int from = barShown * bar + s * Pattern.STEP;
            int v = p == null || s * Pattern.STEP >= bar ? 0 : p.velocity(from, from + Pattern.STEP, gridNotes.get(r));
            int color = v == 0 ? (s / 4 % 2 == 0 ? PAD : PANEL) : v < 65 ? 0xFF7A5418 : v < 105 ? 0xFFC47F1C : 0xFFFFC14D;
            cells.get(r)[s].setBackground(shape(color, 3));
        }
    }

    private void saveStyle() {
        prompt("Nom du style", styleId.isEmpty() ? "Mon style" : lib.meta(Library.STYLES, styleId).getProperty("name", ""), false, name -> {
            try {
                Style s = engine.style();
                s.bpm = engine.bpm;
                if (!styleId.isEmpty() && name.equals(lib.meta(Library.STYLES, styleId).getProperty("name"))) lib.write(lib.data(Library.STYLES, styleId), s.toBytes());
                else styleId = lib.add(Library.STYLES, name, s.toBytes());
                prefs.edit().putString("style", styleId).apply();
                describe(styleId, s);
                say("Style enregistré");
            } catch (Exception e) { error("Enregistrement impossible", e); }
        });
    }

    // ---------- Actions, pédalier, clavier ----------

    private void act(int action) {
        switch (action) {
            case 0: if (engine.isPlaying()) engine.stop(); else if (!engine.start(false)) say("Section vide"); break;
            case 1: if (!engine.move(1)) say("Fin de la chanson"); break;
            case 2: if (!engine.move(-1)) say("Début de la chanson"); break;
            case 3: if (!engine.fill()) say("Fill indisponible"); break;
            case 4: tap(); break;
            case 5: if (!engine.restart()) say("Rien à reprendre"); break;
            case 6: engine.end(); break;
            case 11:
                if (engine.isPlaying()) { if (!engine.force(Style.INTRO)) say("Intro indisponible"); }
                else if (!engine.start(true)) say("Section vide");
                break;
            default: if (!engine.selectMain(action - 7)) say("Section vide");
        }
    }

    private void onControl(String code) {
        if (learning >= 0) {
            SharedPreferences.Editor e = prefs.edit();
            for (Map.Entry<String, ?> old : prefs.getAll().entrySet())
                if (old.getKey().startsWith("map_") && Integer.valueOf(learning).equals(old.getValue())) e.remove(old.getKey());
            e.putInt("map_" + code, learning).apply();
            say(ACTIONS[learning] + " = " + code);
            learning = -1;
            return;
        }
        int a = prefs.getInt("map_" + code, -1);
        if (a >= 0 && a < ACTIONS.length) act(a);
    }

    @Override public boolean onKeyDown(int key, KeyEvent e) {
        if (key == KeyEvent.KEYCODE_BACK) {
            if (onLive) { if (locked) say("Écran verrouillé"); else showNav(); }
            else new AlertDialog.Builder(this).setMessage("Quitter ?").setPositiveButton("Quitter", (d, w) -> { saveMix(); finish(); }).setNegativeButton("Rester", null).show();
            return true;
        }
        if (key == KeyEvent.KEYCODE_VOLUME_UP || key == KeyEvent.KEYCODE_VOLUME_DOWN) return super.onKeyDown(key, e);
        if (e.getRepeatCount() == 0 && (learning >= 0 || prefs.getInt("map_key" + key, -1) >= 0)) { onControl("key" + key); return true; }
        return super.onKeyDown(key, e);
    }

    private void setBpm(int v) {
        if (song != null && song.lockTempo) { say("Tempo verrouillé"); return; }
        engine.bpm = Math.max(30, Math.min(300, v));
    }

    private void tap() {
        long now = SystemClock.elapsedRealtime();
        if (!taps.isEmpty() && now - taps.get(taps.size() - 1) > 2000) taps.clear();
        taps.add(now);
        if (taps.size() > 5) taps.remove(0);
        if (taps.size() < 2) return;
        List<Long> gaps = new ArrayList<>();
        for (int i = 1; i < taps.size(); i++) gaps.add(taps.get(i) - taps.get(i - 1));
        gaps.sort(null);
        long median = gaps.get(gaps.size() / 2);
        if (median >= 200) setBpm(Math.round(60000f / median));
    }

    // ---------- Mixeur ----------

    private void mixerTab(LinearLayout root) {
        for (int c = 0; c < Kit.CHANNELS; c++) {
            int ch = c;
            LinearLayout line = row(root);
            label(line, Kit.NAMES[c], 14, INK).setWidth(dp(80));
            Button m = button(line, engine.mute[c] ? "Muet" : "Actif", null);
            m.setOnClickListener(x -> { engine.mute[ch] = !engine.mute[ch]; m.setText(engine.mute[ch] ? "Muet" : "Actif"); });
            Button s = button(line, engine.solo[c] ? "SOLO" : "solo", null);
            s.setOnClickListener(x -> { engine.solo[ch] = !engine.solo[ch]; s.setText(engine.solo[ch] ? "SOLO" : "solo"); });
            label(line, " Vol", 12, DIM);
            add(line, seek(150, Math.round(engine.volume[c] * 100), v -> engine.volume[ch] = v / 100f), 6);
            label(line, "Pan", 12, DIM);
            add(line, seek(200, Math.round(engine.pan[c] * 100) + 100, v -> engine.pan[ch] = (v - 100) / 100f), 4);
        }
    }

    private void readMix(Properties p) {
        for (int c = 0; c < Kit.CHANNELS; c++) {
            engine.volume[c] = (p == null ? prefs.getInt("vol" + c, 100) : number(p.getProperty("vol" + c), 100)) / 100f;
            engine.pan[c] = (p == null ? prefs.getInt("pan" + c, 0) : number(p.getProperty("pan" + c), 0)) / 100f;
        }
    }

    private void saveMix() {
        SharedPreferences.Editor e = prefs.edit();
        Properties p = kitId.isEmpty() ? null : lib.meta(Library.KITS, kitId);
        for (int c = 0; c < Kit.CHANNELS; c++) {
            int vol = Math.round(engine.volume[c] * 100), pan = Math.round(engine.pan[c] * 100);
            if (p == null) { e.putInt("vol" + c, vol); e.putInt("pan" + c, pan); }
            else { p.setProperty("vol" + c, "" + vol); p.setProperty("pan" + c, "" + pan); }
        }
        e.apply();
        if (p != null) try { lib.saveMeta(Library.KITS, kitId, p); } catch (Exception x) { error("Mixage non enregistré", x); }
    }

    // ---------- Bibliothèque ----------

    private void libraryTab(LinearLayout root) {
        LinearLayout top = row(root);
        String[] names = {"Rythmes", "Drumkits", "Mappings", "Chansons", "Setlists"};
        String[] dirs = {Library.STYLES, Library.KITS, Library.MAPS, Library.SONGS, Library.SETS};
        for (int i = 0; i < dirs.length; i++) {
            int n = i;
            Button b = pad(top, names[i], 1, x -> { folder = dirs[n]; query = ""; showNav(); });
            paint(b, folder.equals(dirs[i]) ? PAD : PANEL, folder.equals(dirs[i]) ? AMBER : DIM);
        }
        LinearLayout tools = row(root);
        button(tools, query.isEmpty() ? "Rechercher" : "Recherche : " + query, x -> prompt("Nom ou tag", query, false, v -> { query = v; showNav(); }));
        if (folder.equals(Library.STYLES)) {
            button(tools, "Importer .sty/.mid", x -> pick(PICK_STYLES, true));
            button(tools, "Style démo", x -> { freeMode(); loadStyle(""); prefs.edit().remove("style").apply(); showNav(); });
        } else if (folder.equals(Library.KITS)) {
            button(tools, "Importer SF2", x -> pick(PICK_SF2, false));
            button(tools, "Importer WAV (un kit)", x -> pick(PICK_WAVS, true));
            button(tools, "Kit intégré", x -> { loadKit(""); showNav(); });
        } else if (folder.equals(Library.MAPS)) {
            button(tools, "Importer mapping", x -> pick(PICK_MAP, true));
            button(tools, "Sans mapping", x -> { loadMap(""); say("Mapping désactivé"); });
        } else if (folder.equals(Library.SONGS)) {
            button(tools, "Nouvelle chanson", x -> newSong());
        } else {
            button(tools, "Nouvelle setlist", x -> prompt("Nom de la setlist", "Concert", false, v -> {
                try { lib.add(Library.SETS, v, new byte[0]); showNav(); } catch (Exception e) { error("Échec", e); } }));
        }
        int columns = landscape() ? 2 : 1, index = 0;
        LinearLayout line = null;
        for (Library.Item item : lib.list(folder, query)) {
            if (index++ % columns == 0) line = row(root);
            boolean current = item.id.equals(styleId) || item.id.equals(kitId) || item.id.equals(mapId) || item.id.equals(songId);
            String details = "";
            if (folder.equals(Library.STYLES)) {
                Properties m = lib.meta(Library.STYLES, item.id);
                details = "\n♩= " + m.getProperty("bpm", "?") + "   " + m.getProperty("sig", "");
            }
            Button open = pad(line, (item.favorite ? "★ " : "") + item.name + (item.tags.isEmpty() ? "" : "   #" + item.tags) + details, 8, x -> open(item.id));
            open.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            paint(open, current ? PAD : PANEL, current ? AMBER : INK);
            pad(line, "...", 1.3f, x -> options(item));
        }
    }

    private void describe(String id, Style s) throws java.io.IOException {
        Properties m = lib.meta(Library.STYLES, id);
        m.setProperty("bpm", "" + s.bpm);
        Pattern p = s.sections[Style.MAIN];
        if (p != null) {
            boolean simple = p.barTicks % Pattern.PPQ == 0 && p.barTicks != Pattern.PPQ * 3;
            m.setProperty("sig", simple ? p.barTicks / Pattern.PPQ + "/4" : p.barTicks / (Pattern.PPQ / 2) + "/8");
        }
        lib.saveMeta(Library.STYLES, id, m);
    }

    private void open(String id) {
        if (folder.equals(Library.STYLES)) { freeMode(); loadStyle(id); showNav(); }
        else if (folder.equals(Library.KITS)) { saveMix(); loadKit(id); showNav(); }
        else if (folder.equals(Library.MAPS)) { loadMap(id); say(mapEnabled ? "Mapping actif" : "Mapping choisi (désactivé dans Réglages)"); }
        else if (folder.equals(Library.SONGS)) loadSong(id);
        else showSet(id);
    }

    private void options(Library.Item item) {
        String dir = folder;
        List<String> choices = new ArrayList<>();
        choices.add("Renommer"); choices.add("Tags"); choices.add(item.favorite ? "Retirer des favoris" : "Favori"); choices.add("Supprimer");
        if (dir.equals(Library.SONGS)) choices.add("Modifier");
        new AlertDialog.Builder(this).setTitle(item.name).setItems(choices.toArray(new String[0]), (d, w) -> {
            Properties p = lib.meta(dir, item.id);
            if (w == 0) prompt("Nom", item.name, false, v -> { p.setProperty("name", v); saveMeta(dir, item.id, p); });
            else if (w == 1) prompt("Tags (ex. salegy rapide)", item.tags, false, v -> { p.setProperty("tags", v); saveMeta(dir, item.id, p); });
            else if (w == 2) { p.setProperty("favorite", "" + !item.favorite); saveMeta(dir, item.id, p); }
            else if (w == 3) new AlertDialog.Builder(this).setMessage("Supprimer " + item.name + " ?")
                .setPositiveButton("Supprimer", (x, y) -> { lib.delete(dir, item.id); showNav(); }).setNegativeButton("Annuler", null).show();
            else editSong(item.id, Song.load(lib.props(lib.data(dir, item.id))));
        }).show();
    }

    private void saveMeta(String dir, String id, Properties p) {
        try { lib.saveMeta(dir, id, p); } catch (Exception e) { error("Échec", e); }
        showNav();
    }

    private void newSong() {
        Song s = new Song();
        s.style = styleId; s.kit = kitId; s.map = mapId; s.bpm = engine.bpm;
        s.setSteps("Intro 4\nVar A 16\nFill A 1\nVar B 16\nEnding 4");
        editSong(Library.newId(), s);
    }

    private void editSong(String id, Song s) {
        LinearLayout f = column();
        EditText name = field(f, "Nom", s.name, false);
        EditText bpm = field(f, "BPM", "" + s.bpm, false);
        EditText key = field(f, "Tonalité", s.key, false);
        EditText notes = field(f, "Notes", s.notes, false);
        EditText steps = field(f, "Étapes : section et nombre de mesures", s.stepsText(), true);
        Button lock = button(row(f), s.lockTempo ? "Tempo verrouillé" : "Tempo libre", null);
        lock.setOnClickListener(x -> { s.lockTempo = !s.lockTempo; lock.setText(s.lockTempo ? "Tempo verrouillé" : "Tempo libre"); });
        button(row(f), "Utiliser le style, le kit et le mapping actuels", x -> { s.style = styleId; s.kit = kitId; s.map = mapId; say("Associés"); });
        ScrollView scroll = new ScrollView(this);
        scroll.addView(f);
        new AlertDialog.Builder(this).setTitle("Chanson").setView(scroll).setNegativeButton("Annuler", null).setPositiveButton("Enregistrer", (d, w) -> {
            s.name = name.getText().toString();
            s.bpm = Math.max(30, Math.min(300, number(bpm.getText().toString(), s.bpm)));
            s.key = key.getText().toString();
            s.notes = notes.getText().toString();
            int bad = s.setSteps(steps.getText().toString());
            try {
                lib.write(lib.data(Library.SONGS, id), s.save());
                Properties p = lib.meta(Library.SONGS, id);
                p.setProperty("name", s.name);
                lib.saveMeta(Library.SONGS, id, p);
                if (id.equals(songId)) freeMode();
                if (bad > 0) say(bad + " ligne(s) d'étapes ignorée(s)");
                showNav();
            } catch (Exception e) { error("Chanson non enregistrée", e); }
        }).show();
    }

    private void showSet(String setId) {
        onLive = false;
        status = null;
        LinearLayout root = column();
        Properties p = lib.props(lib.data(Library.SETS, setId));
        List<String> ids = new ArrayList<>();
        for (String s : p.getProperty("songs", "").split(",")) if (!s.isEmpty() && lib.data(Library.SONGS, s).exists()) ids.add(s);
        LinearLayout top = row(root);
        button(top, "Retour", x -> showNav());
        button(top, "Ajouter une chanson", x -> {
            List<Library.Item> all = lib.list(Library.SONGS, "");
            String[] names = new String[all.size()];
            for (int i = 0; i < names.length; i++) names[i] = all.get(i).name;
            new AlertDialog.Builder(this).setTitle("Chanson").setItems(names, (d, w) -> { ids.add(all.get(w).id); saveSet(setId, ids); }).show();
        });
        for (int i = 0; i < ids.size(); i++) {
            int n = i;
            LinearLayout line = row(root);
            Button play = button(line, (i + 1) + ". " + lib.meta(Library.SONGS, ids.get(i)).getProperty("name", "?"), x -> loadSong(ids.get(n)));
            play.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 8));
            button(line, "Monter", x -> { if (n > 0) { ids.add(n - 1, ids.remove(n)); saveSet(setId, ids); } });
            button(line, "Retirer", x -> { ids.remove(n); saveSet(setId, ids); });
        }
        show(root);
    }

    private void saveSet(String setId, List<String> ids) {
        Properties p = new Properties();
        p.setProperty("songs", String.join(",", ids));
        try { lib.write(lib.data(Library.SETS, setId), p); } catch (Exception e) { error("Setlist non enregistrée", e); }
        showSet(setId);
    }

    // ---------- Réglages ----------

    private void settingsTab(LinearLayout root) {
        flag(root, "Auto-Fill", "autoFill", engine.autoFill, v -> engine.autoFill = v);
        flag(root, "Clic métronome", "click", engine.click, v -> engine.click = v);
        flag(root, "Clic à gauche, batterie à droite", "split", engine.splitClick, v -> engine.splitClick = v);
        flag(root, "Crash à l'arrêt (STOP long)", "crash", engine.crashOnBreak, v -> engine.crashOnBreak = v);
        flag(root, "Utiliser le mapping", "mapping", mapEnabled, v -> { mapEnabled = v; applyMap(); });
        choice(root, "Décompte (mesures)", "countIn", new int[]{0, 1, 2}, engine.countInBars, v -> engine.countInBars = v);
        choice(root, "Vélocité (0 égale, 1 normale, 2 accentuée)", "dynamics", new int[]{0, 1, 2}, engine.dynamics, v -> engine.dynamics = v);
        choice(root, "Buffer audio (redémarre le son)", "buffer", new int[]{1, 2, 4, 8}, prefs.getInt("buffer", 2), v -> { stopAudio(); startAudio(); });
        label(root, "Volume du clic", 14, INK);
        slider(root, 100, Math.round(engine.clickVolume * 100), v -> { engine.clickVolume = v / 100f; prefs.edit().putInt("clickVol", v).apply(); });
        label(root, "Pédalier : touchez une action puis appuyez sur la pédale", 16, INK);
        LinearLayout line = null;
        for (int i = 0; i < ACTIONS.length; i++) {
            int a = i;
            if (i % 4 == 0) line = row(root);
            button(line, ACTIONS[i], x -> { learning = a; say("Appuyez sur la pédale pour " + ACTIONS[a]); });
        }
        LinearLayout tools = row(root);
        button(tools, "Connecter Bluetooth MIDI", x -> bluetooth());
        button(tools, "Exporter tout", x -> {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/zip");
            i.putExtra(Intent.EXTRA_TITLE, "DrumOMB-sauvegarde.zip");
            launch(i, SAVE_PACK);
        });
        button(tools, "Importer une sauvegarde", x -> pick(PICK_PACK, false));
    }

    private void bluetooth() {
        if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, ASK_BT);
            return;
        }
        int n = pedal.connectBluetooth();
        say(n == 0 ? "Aucun appareil appairé (ou Bluetooth coupé)" : "Connexion à " + n + " appareil(s)...");
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        if (code == ASK_BT && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) bluetooth();
    }

    // ---------- Fichiers ----------

    private void pick(int code, boolean many) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, many);
        launch(i, code);
    }

    private void launch(Intent i, int code) {
        try { startActivityForResult(i, code); } catch (RuntimeException e) { say("Aucun sélecteur de fichiers"); }
    }

    private String fileName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst() && c.getString(0) != null) return c.getString(0);
        } catch (RuntimeException ignored) { }
        return "fichier";
    }

    private byte[] bytes(Uri uri, long max) throws Exception {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) throw new java.io.IOException("Fichier inaccessible");
            return Library.readAll(in, max);
        }
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (result != RESULT_OK || data == null) return;
        List<Uri> uris = new ArrayList<>();
        ClipData clip = data.getClipData();
        if (clip != null) for (int i = 0; i < clip.getItemCount(); i++) uris.add(clip.getItemAt(i).getUri());
        else if (data.getData() != null) uris.add(data.getData());
        if (uris.isEmpty()) return;
        try {
            if (code == SAVE_PACK) {
                try (OutputStream out = getContentResolver().openOutputStream(uris.get(0))) {
                    if (out == null) throw new java.io.IOException("Destination inaccessible");
                    lib.exportZip(out);
                }
                say("Sauvegarde terminée");
            } else if (code == PICK_PACK) {
                new AlertDialog.Builder(this).setMessage("Si un élément existe déjà :")
                    .setPositiveButton("Remplacer", (d, w) -> importPack(uris.get(0), true))
                    .setNegativeButton("Ignorer", (d, w) -> importPack(uris.get(0), false)).show();
            } else if (code == PICK_WAVS) {
                Map<Integer, byte[]> sounds = WavKit.empty();
                long total = 0;
                int skipped = 0;
                for (Uri u : uris) {
                    int note = WavKit.key(fileName(u));
                    if (note < 0) { skipped++; continue; }
                    byte[] b = bytes(u, 8_000_000);
                    total += b.length;
                    if (total > 60_000_000) throw new java.io.IOException("Kit trop gros (max 60 Mo)");
                    sounds.put(note, b);
                }
                byte[] pack = WavKit.pack(sounds);
                WavKit.load(pack, rate);
                int ignored = skipped;
                prompt("Nom du kit", "Kit WAV", false, name -> {
                    try { lib.add(Library.KITS, name, pack); showNav(); say(sounds.size() + " sons, " + ignored + " ignoré(s)"); }
                    catch (Exception e) { error("Import impossible", e); }
                });
            } else {
                int ok = 0;
                StringBuilder problems = new StringBuilder();
                for (Uri u : uris) {
                    String name = fileName(u);
                    try {
                        String title = name.replaceFirst("\\.[^.]+$", "");
                        if (code == PICK_STYLES) {
                            Style s = MidiImport.parse(bytes(u, MidiImport.MAX_BYTES));
                            describe(lib.add(Library.STYLES, title, s.toBytes()), s);
                        } else if (code == PICK_SF2) {
                            byte[] b = bytes(u, 64_000_000);
                            Sf2.load(b, new SoundBank(rate));
                            lib.add(Library.KITS, title, b);
                        } else {
                            byte[] b = bytes(u, 100_000);
                            DrumMap m = DrumMap.parse(new String(b, "UTF-8"));
                            if (m.entries == 0) throw new java.io.IOException("Aucune ligne valide (format : note=note)");
                            lib.add(Library.MAPS, title, b);
                        }
                        ok++;
                    } catch (Throwable e) { problems.append(name).append(" : ").append(e.getMessage()).append('\n'); }
                }
                showNav();
                if (problems.length() > 0) new AlertDialog.Builder(this).setTitle(ok + " importé(s), des erreurs").setMessage(problems.toString()).setPositiveButton("OK", null).show();
                else say(ok + " importé(s)");
            }
        } catch (Throwable e) { error("Opération impossible", e); }
    }

    private void importPack(Uri uri, boolean replace) {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) throw new java.io.IOException("Fichier inaccessible");
            say(lib.importZip(in, replace) + " élément(s) importé(s)");
        } catch (Exception e) { error("Import impossible", e); }
    }

    // ---------- Audio ----------

    @Override protected void onResume() { super.onResume(); startAudio(); ui.post(refresh); }

    @Override protected void onPause() {
        saveMix();
        engine.stop();
        ui.removeCallbacks(refresh);
        stopAudio();
        super.onPause();
    }

    private void startAudio() {
        running = true;
        audio = new Thread(this::playLoop, "audio");
        audio.start();
    }

    private void stopAudio() {
        running = false;
        if (audio != null) try { audio.join(500); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    private void playLoop() {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO);
        AudioTrack track = null;
        try {
            int min = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT);
            track = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                .setBufferSizeInBytes(Math.max(min, 1024) * Math.max(1, prefs.getInt("buffer", 2)) / 2 + 1024)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .build();
            short[] buf = new short[384];
            track.play();
            while (running) {
                engine.render(buf);
                if (track.write(buf, 0, buf.length) < 0) break;
            }
        } catch (RuntimeException e) {
            ui.post(() -> say("Erreur audio : " + e.getMessage()));
        } finally {
            if (track != null) track.release();
        }
    }

    // ---------- Petits composants ----------

    private interface Text { void accept(String s); }
    private interface Int { void accept(int v); }
    private interface Flag { void accept(boolean v); }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private int number(String s, int fallback) {
        try { return Integer.parseInt(String.valueOf(s).trim()); } catch (NumberFormatException e) { return fallback; }
    }
    private void say(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
    private void error(String title, Throwable e) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(String.valueOf(e.getMessage())).setPositiveButton("OK", null).show();
    }

    private void show(LinearLayout root) {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.addView(root);
        setContentView(scroll);
    }

    private LinearLayout screen() {
        status = null; startButton = null; tempoKnob = null; barView = null;
        LinearLayout l = column();
        l.setBackgroundColor(BG);
        l.setPadding(dp(4), dp(4), dp(4), dp(4));
        return l;
    }

    private LinearLayout weighted(LinearLayout parent, float weight) {
        LinearLayout l = new LinearLayout(this);
        parent.addView(l, new LinearLayout.LayoutParams(-1, 0, weight));
        return l;
    }

    private void add(LinearLayout parent, View v, float weight) {
        parent.addView(v, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight));
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    private void paint(Button b, int background, int text) {
        b.setBackground(shape(background, 6));
        b.setTextColor(text);
    }

    /** Pad plat, gros texte, qui remplit la hauteur de sa rangée. */
    private Button pad(LinearLayout parent, String text, float weight, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextSize(15);
        b.setStateListAnimator(null);
        b.setMinWidth(0); b.setMinimumWidth(0);
        b.setPadding(dp(4), 0, dp(4), 0);
        paint(b, PAD, INK);
        b.setOnClickListener(l);
        boolean tall = onLive && parent.getLayoutParams() != null && parent.getLayoutParams().height == 0;
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, tall ? -1 : dp(46), weight);
        p.setMargins(dp(3), dp(3), dp(3), dp(3));
        parent.addView(b, p);
        return b;
    }

    private TextView digits() {
        TextView t = new TextView(this);
        t.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        t.setTextSize(34);
        t.setTextColor(AMBER);
        t.setGravity(Gravity.CENTER);
        t.setBackground(shape(PANEL, 6));
        return t;
    }

    private TextView label(LinearLayout parent, String s, int size, int color) {
        TextView t = text(parent, s, size);
        t.setTextColor(color);
        return t;
    }

    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout row(LinearLayout parent) { LinearLayout l = new LinearLayout(this); parent.addView(l); return l; }

    private TextView text(LinearLayout parent, String s, int size) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(INK);
        parent.addView(t);
        return t;
    }

    private Button button(LinearLayout parent, String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(l);
        parent.addView(b, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        return b;
    }

    private Button big(LinearLayout parent, String text, int height, View.OnClickListener l) {
        Button b = button(parent, text, l);
        b.setTextSize(20);
        b.setLayoutParams(new LinearLayout.LayoutParams(0, dp(height), 1));
        return b;
    }

    private SeekBar seek(int max, int value, Int onChange) {
        SeekBar s = new SeekBar(this);
        s.setMax(max);
        s.setProgress(value);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int v, boolean user) { if (user) onChange.accept(v); }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        return s;
    }

    private void slider(LinearLayout parent, int max, int value, Int onChange) { parent.addView(seek(max, value, onChange)); }

    private void flag(LinearLayout root, String label, String key, boolean initial, Flag apply) {
        boolean[] on = {initial};
        Button b = button(row(root), label + (initial ? " : oui" : " : non"), null);
        b.setOnClickListener(x -> {
            on[0] = !on[0];
            prefs.edit().putBoolean(key, on[0]).apply();
            apply.accept(on[0]);
            b.setText(label + (on[0] ? " : oui" : " : non"));
        });
    }

    private void choice(LinearLayout root, String label, String key, int[] values, int current, Int apply) {
        int[] now = {current};
        Button b = button(row(root), label + " : " + current, null);
        b.setOnClickListener(x -> {
            int i = 0;
            for (int k = 0; k < values.length; k++) if (values[k] == now[0]) i = k;
            now[0] = values[(i + 1) % values.length];
            prefs.edit().putInt(key, now[0]).apply();
            b.setText(label + " : " + now[0]);
            apply.accept(now[0]);
        });
    }

    private EditText field(LinearLayout parent, String label, String value, boolean multiline) {
        TextView t = new TextView(this);
        t.setText(label);
        parent.addView(t);
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_TEXT | (multiline ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : 0));
        e.setText(value);
        parent.addView(e);
        return e;
    }

    private void prompt(String title, String value, boolean multiline, Text done) {
        LinearLayout f = column();
        EditText e = field(f, "", value, multiline);
        new AlertDialog.Builder(this).setTitle(title).setView(f).setNegativeButton("Annuler", null)
            .setPositiveButton("OK", (d, w) -> done.accept(e.getText().toString())).show();
    }
}
