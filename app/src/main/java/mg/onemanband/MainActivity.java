package mg.onemanband;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.database.Cursor;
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
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.Toast;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

public class MainActivity extends Activity {
    private static final int PICK_STYLES = 1, PICK_SF2 = 2, PICK_WAVS = 3, PICK_MAP = 4, PICK_PACK = 5, SAVE_PACK = 6, ASK_BT = 7;
    private static final String[] ACTIONS = {"Start/Stop", "Suivant", "Précédent", "Fill", "Tap", "Break", "Ending", "Var A", "Var B", "Var C", "Var D", "Intro"};
    private static final String[] SHORT = {"KICK","SNARE","RIM","HH","HH OUV.","TOM B.","TOM H.","CRASH","RIDE","TAMB.","CLOCHE","CONGA","TIMB.","BOIS","PERC","SPEC."};
    // Une couleur par famille d'instruments, pour repérer les tranches.
    private static final int[] FAMILY = {0xFFA8432F, 0xFFC06A2B, 0xFFC06A2B, 0xFFB08A2E, 0xFFB08A2E, 0xFF6E8446, 0xFF6E8446, 0xFF4F7D86,
        0xFF4F7D86, 0xFF7D5F7E, 0xFF7D5F7E, 0xFF96566A, 0xFF96566A, 0xFF7C6248, 0xFF746B5A, 0xFF746B5A};
    private static final int RHYTHMS = 0, KITS = 1, SONGS = 2, MIXER = 3, GRID = 4, SETLISTS = 5, MAPPINGS = 6, SETTINGS = 7, ONE_SET = 8, ARRANGE = 9;
    private static final int[] GRIDS = {1, 48, 24, 32};
    private static final int[] DRUMS = {36, 38, 39, 42, 46, 37, 41, 45, 50, 49, 51, 56}, PERCS = {63, 64, 62, 60, 61, 54, 65, 66, 82, 75, 76, 81};
    private static final String[] DRUM_NAMES = {"Kick", "Snare", "Clap", "HH fermé", "HH ouvert", "Rim", "Tom bas", "Tom moyen", "Tom haut", "Crash", "Ride", "Cowbell"};
    private static final String[] PERC_NAMES = {"Conga", "Conga grave", "Conga étouf.", "Bongo haut", "Bongo bas", "Tambourin", "Timbale", "Timbale gr.", "Shaker", "Claves", "Bois", "Triangle"};
    private static final String[] TABS = {"Rythmes", "Kits", "Chansons", "Mixeur", "Créer"};
    private static final int[] TAB_ICONS = {Ui.LIST, Ui.DRUM, Ui.SONG, Ui.FADERS, Ui.GRID};
    private static final int[] CLICKS = {-1, 42, 37, 53, 76, 56, 75};
    private static final String[] CLICK_NAMES = {"Bip", "Charley", "Rim", "Cloche", "Bois", "Cowbell", "Claves"};
    private static final String[] TEMPOS = {"Lent", "Moyen", "Rapide"};

    private Engine engine, preview;
    private Library lib;
    private SharedPreferences prefs;
    private MidiPedal pedal;
    private volatile boolean running;
    private Thread audio;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService loader = Executors.newSingleThreadExecutor();
    private final LinkedHashMap<String, SoundBank> banks = new LinkedHashMap<>(8, .75f, true);
    private int rate = 48000, burst = 256;

    private Ui.Root root;
    private View overlay;
    private FrameLayout body;
    private ScrollView bodyScroll;
    private ListView bodyList;
    private Ui.Tabs tabs;
    private Ui.Lcd lcd;
    private Ui.Knob tempoKnob;
    private Ui.Key playKey, tempoKey;
    private Ui.Foot startFoot;
    private final Ui.Key[] pads = new Ui.Key[Style.COUNT], fillPads = new Ui.Key[4];
    private final Ui.Fader[] faders = new Ui.Fader[Kit.CHANNELS + 1];
    private final Ui.Tape[] plates = new Ui.Tape[Kit.CHANNELS];
    private Ui.Vu vu;
    private View deck;
    // Studio
    private Pattern loop;
    private final java.util.ArrayDeque<Pattern> undo = new java.util.ArrayDeque<>();
    private Ui.Roll roll;
    private Ui.Key recKey, loopKey;
    private boolean studioOn, recording, erasing, metro = true, percussions;
    private int createMode, grid = 2, studioBpm;
    private volatile int bufferFrames = 1024;
    // Arrangement et setlist
    private Song draft;
    private String draftId = "";
    private final List<String> liveSet = new ArrayList<>();
    private int liveAt;
    private final float[] levels = new float[Kit.CHANNELS + 1];
    private boolean onLive, locked, mapEnabled, kitReady, startedNow;
    private int edited = Style.MAIN, barShown, learning = -1, page, shownPage = -1, facet;
    private String styleId = "", kitId = "", mapId = "", wantedKit = "", query = "", value = "", setId = "", previewKey, lcdSeen = "";
    private final TreeSet<Integer> extraNotes = new TreeSet<>();
    private Song song;
    private String songId = "";
    private final List<Long> taps = new ArrayList<>();

    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            update();
            ui.postDelayed(this, 33);
        }
    };

    /** Rafraîchit uniquement ce qui a changé. */
    private void update() {
        int playing = engine.current(), queued = engine.queued(), beat = engine.beat();
        boolean blink = SystemClock.elapsedRealtime() / 220 % 2 == 0, run = engine.isPlaying();
        engine.levels(levels);
        for (int i = 0; i < pads.length; i++) if (pads[i] != null) paint(pads[i], engine.available(i), i == playing, i == queued, blink);
        for (int i = 0; i < 4; i++) if (fillPads[i] != null)
            paint(fillPads[i], engine.available(Style.FILL + i) && engine.available(Style.MAIN + i), playing == Style.FILL + i, false, blink);
        if (playKey != null) playKey.icon(run ? Ui.STOP : Ui.PLAY).colors(run ? Ui.RED : Ui.SKY, Ui.WHITE);
        if (startFoot != null) startFoot.show(run ? "MAINTENIR POUR STOP" : "START", run ? Ui.STOP : Ui.PLAY, run ? (beat == 0 ? Ui.FLASH : Ui.GREEN) : 0);
        if (tempoKnob != null) tempoKnob.set(engine.bpm);
        if (tempoKey != null) tempoKey.text(engine.bpm + " BPM");
        if (lcd != null) updateLcd(playing, queued, beat, run);
        for (int c = 0; c < faders.length; c++) if (faders[c] != null) faders[c].level(levels[c]);
        for (int c = 0; c < plates.length; c++) if (plates[c] != null) plates[c].lit(levels[c] > .25f);
        if (vu != null) vu.level(levels[Kit.CHANNELS]);
        if (roll != null) updateStudio();
    }

    private void paint(Ui.Key k, boolean available, boolean playing, boolean queued, boolean blink) {
        k.available(available);
        if (playing) k.colors(Ui.GREEN, Ui.WHITE).led(Ui.WHITE);
        else if (queued) k.colors(blink ? Ui.FLASH : Ui.ALU, Ui.INK).led(Ui.FLASH);
        else k.colors(Ui.ALU, Ui.INK).led(Ui.LINE);
    }

    private void updateLcd(int playing, int queued, int beat, boolean run) {
        Ui.Info i = lcd.info;
        Style s = engine.style();
        i.name = song != null ? song.name : styleName();
        i.signature = signature(s);
        i.kit = kitName();
        String status = engine.status();
        i.state = status.split(" {2}[|>]")[0];
        i.next = queued >= 0 && queued != playing ? "Ensuite : " + Style.NAMES[queued] : "";
        i.bar = run ? "Mesure " + engine.bar() : "Prêt";
        List<String> extra = new ArrayList<>();
        int cut = status.indexOf('|');
        if (cut >= 0) extra.add(status.substring(cut + 1).trim().split(" {2}")[0]);
        if (song != null && !song.key.isEmpty()) extra.add(song.key);
        if (song == null) {
            extra.add(engine.autoFill ? "Auto-fill" : "Fill manuel");
            extra.add(engine.countInBars == 0 ? "sans décompte" : "décompte " + engine.countInBars);
        } else if (!song.notes.isEmpty()) extra.add(song.notes);
        if (engine.bank().fallbacks > 0) extra.add("sons de repli");
        i.extra = String.join("  ·  ", extra);
        i.bpm = engine.bpm;
        i.origin = s.bpm;
        i.beat = beat;
        i.beats = engine.beats();
        i.current = playing;
        for (int n = 0; n < Style.COUNT; n++) i.has[n] = engine.available(n);
        StringBuilder seen = new StringBuilder(i.name + i.signature + i.kit + i.state + i.next + i.bar + i.extra)
            .append(i.bpm).append(' ').append(i.origin).append(' ').append(beat).append(' ').append(playing);
        for (int c = 0; c < Kit.CHANNELS; c++) { i.levels[c] = levels[c]; seen.append((int) (levels[c] * 6)); }
        if (!seen.toString().equals(lcdSeen)) { lcdSeen = seen.toString(); lcd.invalidate(); }
    }

    private String signature(Style s) {
        Pattern p = s.sections[Style.MAIN];
        if (p == null) return "";
        boolean simple = p.barTicks % Pattern.PPQ == 0 && p.barTicks != Pattern.PPQ * 3;
        return simple ? p.barTicks / Pattern.PPQ + "/4" : p.barTicks / (Pattern.PPQ / 2) + "/8";
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        int r = AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC);
        if (r > 0) rate = r;
        AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
        burst = Math.max(64, Math.min(2048, number(am.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER), 256)));
        engine = new Engine(rate);
        preview = new Engine(rate);
        preview.countInBars = 0;
        preview.autoFill = false;
        lib = new Library(getFilesDir());
        prefs = getSharedPreferences("omb", MODE_PRIVATE);
        engine.autoFill = prefs.getBoolean("autoFill", true);
        engine.click = prefs.getBoolean("click", false);
        engine.clickNote = prefs.getInt("clickNote", -1);
        engine.splitClick = prefs.getBoolean("split", false);
        engine.crashOnBreak = prefs.getBoolean("crash", true);
        engine.countInBars = prefs.getInt("countIn", 1);
        engine.clickVolume = prefs.getInt("clickVol", 70) / 100f;
        engine.dynamics = prefs.getInt("dynamics", 1);
        engine.tail = prefs.getInt("tail", 1);
        engine.master = prefs.getInt("master", 100) / 100f;
        mapEnabled = prefs.getBoolean("mapping", true);
        mapId = prefs.getString("map", "");
        loadStyle(prefs.getString("style", ""));
        applyMap();
        loadKit(prefs.getString("kit", ""));
        pedal = new MidiPedal(this, this::onControl);
        // "screen" sert aux captures automatiques.
        String screen = getIntent().getStringExtra("screen");
        List<String> names = Arrays.asList("library", "kits", "songs", "mixer", "grid", "setlists", "mappings", "settings");
        page = Math.max(0, names.indexOf(screen));
        if ("grid".equals(screen)) createMode = 1;
        if ("studio".equals(screen)) page = GRID;
        if ("live".equals(screen) || "quick".equals(screen) || "stage".equals(screen)) showLive(); else showNav();
        if ("drawer".equals(screen)) openDrawer();
        if ("arrange".equals(screen)) newSong();
        if ("stage".equals(screen)) { prefs.edit().putBoolean("stage", true).apply(); showLive(); }
        if ("quick".equals(screen)) openQuick();
        if ("labels".equals(screen) && !lib.list(Library.STYLES, "").isEmpty())
            labelDialog(Library.STYLES, new ArrayList<>(Arrays.asList(lib.list(Library.STYLES, "").get(0).id)));
        if (getIntent().getBooleanExtra("play", false)) engine.start(false);
    }

    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) immersive();
    }

    private void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    @Override protected void onDestroy() { pedal.close(); loader.shutdownNow(); super.onDestroy(); }

    // ---------- Chargement ----------

    private Style readStyle(String id) throws java.io.IOException {
        return id.isEmpty() ? Style.demo() : Style.fromBytes(lib.read(Library.STYLES, id));
    }

    private void loadStyle(String id) {
        styleId = "";
        if (id.isEmpty()) { engine.setStyle(Style.demo()); prefs.edit().remove("style").apply(); return; }
        try { engine.setStyle(readStyle(id)); styleId = id; prefs.edit().putString("style", id).apply(); }
        catch (Exception e) { engine.setStyle(Style.demo()); error("Style illisible, démo chargée", e); }
    }

    private interface BankReady { void ready(SoundBank b); }

    /** Les kits sont décodés en arrière-plan puis gardés en mémoire. */
    private void withBank(String id, BankReady then) {
        SoundBank cached = banks.get(id);
        if (cached != null) { then.ready(cached); return; }
        if (id.isEmpty()) { SoundBank b = new SoundBank(rate); banks.put(id, b); then.ready(b); return; }
        loader.execute(() -> {
            try {
                SoundBank b = WavKit.load(lib.read(Library.KITS, id), rate);
                ui.post(() -> { keep(id, b); then.ready(b); });
            } catch (Throwable e) {
                ui.post(() -> { banks.clear(); previewKey = null; error("Kit illisible ou trop gros", e); });
            }
        });
    }

    private void keep(String id, SoundBank bank) {
        banks.put(id, bank);
        long total = 0;
        for (SoundBank b : banks.values()) total += b.size();
        java.util.Iterator<SoundBank> old = banks.values().iterator();
        while (total > SoundBank.MAX_SAMPLES + SoundBank.MAX_SAMPLES / 4 && banks.size() > 1) { total -= old.next().size(); old.remove(); }
    }

    private void loadKit(String id) {
        wantedKit = id;
        if (!id.isEmpty() && !lib.data(Library.KITS, id).exists()) { loadKit(""); return; }
        withBank(id, bank -> {
            if (!id.equals(wantedKit)) return;
            if (kitReady) saveMix();
            engine.resetMix();
            engine.setBank(bank);
            kitId = id;
            kitReady = true;
            prefs.edit().putString("kit", id).apply();
            readMix(id.isEmpty() ? null : lib.meta(Library.KITS, id));
            applyMap();
            if (body != null && !onLive && (page == KITS || page == MIXER)) refreshPage();
        });
    }

    private void loadMap(String id) { mapId = id; prefs.edit().putString("map", id).apply(); applyMap(); }

    private void applyMap() {
        DrumMap m = null;
        if (mapEnabled && !mapId.isEmpty() && lib.data(Library.MAPS, mapId).exists()) {
            try { m = DrumMap.parse(new String(lib.read(Library.MAPS, mapId), "UTF-8")); }
            catch (Exception e) { say("Mapping illisible : ignoré"); }
        }
        engine.bank().setMap(m);
    }

    private void loadSong(String id) {
        try {
            Song s = Song.load(lib.props(lib.data(Library.SONGS, id)));
            stopPreview();
            loadStyle(s.style);
            loadKit(s.kit);
            loadMap(s.map);
            engine.setSong(s);
            engine.bpm = s.bpm;
            song = s; songId = id;
            showLive();
        } catch (Exception e) { error("Chanson illisible", e); }
    }

    private void freeMode() { song = null; songId = ""; liveSet.clear(); engine.setSong(null); }

    // ---------- Écoute d'un rythme ou d'un kit ----------

    private void stopPreview() {
        if (previewKey == null) return;
        previewKey = null;
        preview.stop();
        if (body != null && !onLive && (page == RHYTHMS || page == KITS)) refreshPage();
    }

    private void listen(String dir, String id) {
        String key = dir + ":" + id;
        if (key.equals(previewKey)) { stopPreview(); return; }
        preview.stop();
        engine.stop();
        previewKey = key;
        try {
            if (dir.equals(Library.STYLES)) play(key, readStyle(id), engine.bank());
            else {
                Style base = Style.demo();
                withBank(id, bank -> play(key, base, bank));
            }
        } catch (Exception e) { previewKey = null; error("Écoute impossible", e); }
        refreshPage();
    }

    private void play(String key, Style style, SoundBank bank) {
        if (!key.equals(previewKey)) return;
        preview.allowEmpty = false;
        preview.countInBars = 0;
        preview.click = false;
        preview.setBank(bank);
        preview.setStyle(style);
        preview.master = engine.master;
        preview.tail = engine.tail;
        preview.dynamics = engine.dynamics;
        preview.resetMix();
        for (int i = Style.MAIN; i < Style.COUNT; i++) if (preview.available(i)) {
            if (i < Style.FILL) preview.selectMain(i - Style.MAIN);
            break;
        }
        preview.start(false);
    }

    // ---------- Squelette ----------

    private boolean landscape() { return getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE; }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (onLive) showLive(); else showNav();
    }

    private void forgetViews() {
        lcd = null; tempoKnob = null; playKey = null; tempoKey = null; startFoot = null; overlay = null; vu = null; deck = null; roll = null; recKey = null; loopKey = null;
        body = null; bodyScroll = null; bodyList = null; tabs = null; lcdSeen = "";
        Arrays.fill(pads, null);
        Arrays.fill(fillPads, null);
        Arrays.fill(faders, null);
        Arrays.fill(plates, null);
    }

    // ---------- Mode Live ----------

    private void showLive() {
        stopPreview();
        stopStudio();
        onLive = true;
        forgetViews();
        root = new Ui.Root(this, () -> { if (!locked) showNav(); }, () -> { if (!locked) openQuick(); });
        LinearLayout screen = column();
        screen.setBackground(new Ui.Plate(this, true, true));
        screen.setPadding(dp(10), dp(24), dp(10), dp(24));
        root.addView(screen);

        LinearLayout head = fixed(screen, 48);
        head.addView(key("", () -> { if (locked) say("Écran verrouillé"); else showNav(); }).icon(Ui.BACK), new LinearLayout.LayoutParams(dp(52), -1));
        head.setPadding(dp(16), 0, dp(16), 0);
        Ui.Brand brand = new Ui.Brand(this, Ui.WHITE);
        brand.setOnClickListener(x -> { if (!locked) openQuick(); });
        cell(head, brand, 1);
        Ui.Key lock = key("", null).icon(locked ? Ui.LOCK : Ui.UNLOCK);
        lock.colors(locked ? Ui.FLASH : Ui.ALU, Ui.INK);
        lock.setOnLongClickListener(x -> {
            locked = !locked;
            lock.icon(locked ? Ui.LOCK : Ui.UNLOCK).colors(locked ? Ui.FLASH : Ui.ALU, Ui.INK);
            say(locked ? "Verrouillé" : "Déverrouillé");
            return true;
        });
        lock.on(() -> say("Maintenez pour " + (locked ? "déverrouiller" : "verrouiller")));
        head.addView(lock, new LinearLayout.LayoutParams(dp(52), -1));

        if (song != null && liveAt + 1 < liveSet.size()) {
            Ui.Key next = key("Suivante : " + lib.meta(Library.SONGS, liveSet.get(liveAt + 1)).getProperty("name", "?"), null).size(15);
            next.colors(Ui.FLASH, Ui.INK);
            next.on(() -> { if (engine.isPlaying()) say("Maintenez pour changer de chanson"); else if (!locked) playFromSet(liveSet, liveAt + 1); });
            next.setOnLongClickListener(x -> { if (!locked) playFromSet(liveSet, liveAt + 1); return true; });
            fixed(screen, 42).addView(next, new LinearLayout.LayoutParams(-1, -1));
        }
        boolean stage = prefs.getBoolean("stage", false);
        LinearLayout upper = column(), lower = column();
        if (landscape()) {
            LinearLayout sides = weighted(screen, 1);
            sides.addView(upper, new LinearLayout.LayoutParams(0, -1, 1));
            sides.addView(lower, new LinearLayout.LayoutParams(0, -1, 1.2f));
        } else {
            screen.addView(upper, new LinearLayout.LayoutParams(-1, 0, 4.6f));
            screen.addView(lower, new LinearLayout.LayoutParams(-1, 0, 5f));
        }
        lcd = new Ui.Lcd(this);
        lcd.setOnClickListener(x -> { if (!locked) askBpm(); });
        lcd.setOnLongClickListener(x -> { if (!locked) originalTempo(); return true; });
        LinearLayout.LayoutParams screenSize = new LinearLayout.LayoutParams(-1, 0, 2.7f);
        screenSize.setMargins(dp(2), dp(6), dp(2), dp(4));
        upper.addView(lcd, screenSize);
        if (stage) {
            LinearLayout tempo = weighted(upper, .65f);
            cell(tempo, instant("-1", () -> setBpm(engine.bpm - 1)).size(24), 1);
            cell(tempo, instant("TAP", () -> act(4)).size(22), 1.6f);
            cell(tempo, instant("+1", () -> setBpm(engine.bpm + 1)).size(24), 1);
            for (int row = 0; row < 2; row++) {
                LinearLayout line = weighted(lower, 1.15f);
                for (int i = row * 2; i < row * 2 + 2; i++) {
                    int v = i;
                    pads[Style.MAIN + i] = instant("" + (char) ('A' + i), () -> act(7 + v)).size(29);
                    cell(line, pads[Style.MAIN + i], 1);
                }
            }
            LinearLayout big = weighted(lower, .95f);
            cell(big, instant("FILL", () -> act(3)).size(24), 1);
            Ui.Key stageBreak = instant("BREAK", () -> act(5)).size(22);
            stageBreak.colors(Ui.FLASH, Ui.INK);
            cell(big, stageBreak, 1);
            LinearLayout ends = weighted(lower, .7f);
            pads[Style.INTRO] = instant("INTRO", () -> act(11)).size(16);
            pads[Style.ENDING] = instant("ENDING", () -> act(6)).size(16);
            cell(ends, pads[Style.INTRO], 1);
            cell(ends, pads[Style.ENDING], 1);
        } else {
        LinearLayout knobs = weighted(upper, 1);
        tempoKnob = new Ui.Knob(this, "TEMPO", 30, 300, engine.bpm, Ui.WHITE, v -> { if (!locked) setBpm(v); });
        cell(knobs, tempoKnob, 1);
        cell(knobs, instant("-1", () -> setBpm(engine.bpm - 1)).size(20), .65f);
        cell(knobs, instant("TAP", () -> act(4)).size(18), 1);
        cell(knobs, instant("+1", () -> setBpm(engine.bpm + 1)).size(20), .65f);
        cell(knobs, new Ui.Knob(this, "VOLUME", 0, 150, Math.round(engine.master * 100), Ui.WHITE, v -> { if (!locked) setMaster(v); }), 1);

        LinearLayout vars = weighted(lower, 1.35f), fills = weighted(lower, .9f);
        for (int i = 0; i < 4; i++) {
            int v = i;
            char letter = (char) ('A' + i);
            pads[Style.MAIN + i] = instant("" + letter, () -> act(7 + v)).size(34);
            cell(vars, pads[Style.MAIN + i], 1);
            fillPads[i] = instant("FILL " + letter, () -> { if (!engine.fillTo(v)) say("Fill indisponible"); }).size(14);
            cell(fills, fillPads[i], 1);
        }
        LinearLayout extra = weighted(lower, .95f);
        pads[Style.INTRO] = instant("INTRO", () -> act(11)).size(14);
        pads[Style.ENDING] = instant("ENDING", () -> act(6)).size(14);
        cell(extra, pads[Style.INTRO], 1);
        cell(extra, pads[Style.ENDING], 1);
        Ui.Key auto = key("AUTO", null).size(14).led(engine.autoFill ? Ui.GREEN : Ui.LINE);
        auto.on(() -> {
            engine.autoFill = !engine.autoFill;
            prefs.edit().putBoolean("autoFill", engine.autoFill).apply();
            auto.led(engine.autoFill ? Ui.GREEN : Ui.LINE);
        });
        cell(extra, auto, 1);
        Ui.Key brk = instant("BREAK", () -> act(5)).icon(Ui.BOLT).size(13);
        brk.colors(Ui.FLASH, Ui.INK);
        cell(extra, brk, 1);

        }

        LinearLayout feet = weighted(lower, stage ? 1.95f : 1.55f);
        feet.setPadding(dp(14), dp(4), dp(14), 0);
        cell(feet, new Ui.Foot(this, "PRÉC.", Ui.PREV, () -> act(2)), 1);
        startFoot = new Ui.Foot(this, "START", Ui.PLAY, () -> {
            startedNow = !engine.isPlaying();
            if (startedNow) act(0);
        }).hold(() -> { if (!startedNow) engine.breakNow(); });
        cell(feet, startFoot, 1.35f);
        cell(feet, new Ui.Foot(this, "SUIV.", Ui.NEXT, () -> act(1)), 1);
        setContentView(root);
        immersive();
        update();
    }

    private void setMaster(int v) { engine.master = v / 100f; prefs.edit().putInt("master", v).apply(); }

    private void originalTempo() {
        setBpm(engine.style().bpm);
        say("Tempo d'origine : " + engine.style().bpm);
    }

    // ---------- Volets ----------

    private void closeOverlay() {
        if (overlay != null) root.removeView(overlay);
        overlay = null;
    }

    /** Voile sombre et panneau ; toucher le voile ferme. */
    private LinearLayout sheet(boolean fromLeft) {
        closeOverlay();
        FrameLayout shade = new FrameLayout(this);
        shade.setBackgroundColor(0x992B1A05);
        shade.setOnClickListener(x -> closeOverlay());
        LinearLayout panel = column();
        panel.setClickable(true);
        panel.setBackground(new Ui.Plate(this, false, true));
        panel.setPadding(dp(24), dp(24), dp(24), dp(24));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(panel);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(fromLeft ? dp(290) : -1, fromLeft ? -1 : -2);
        lp.gravity = fromLeft ? Gravity.LEFT : Gravity.TOP;
        if (fromLeft) { scroll.setFillViewport(true); scroll.setTranslationX(-dp(290)); scroll.animate().translationX(0).setDuration(130); }
        else { scroll.setTranslationY(-dp(200)); scroll.animate().translationY(0).setDuration(130); }
        shade.addView(scroll, lp);
        root.addView(shade);
        overlay = shade;
        return panel;
    }

    private void openDrawer() {
        LinearLayout panel = sheet(true);
        Ui.Brand brand = new Ui.Brand(this, Ui.INK);
        panel.addView(brand, new LinearLayout.LayoutParams(-1, dp(56)));
        drawerRow(panel, Ui.LIST, "Setlists", "Ordre des chansons du concert", () -> go(SETLISTS));
        drawerRow(panel, Ui.MAP, "Mappings", "Correspondance des notes", () -> go(MAPPINGS));
        drawerRow(panel, Ui.GEAR, "Réglages", "Son, métronome, pédalier", () -> go(SETTINGS));
        drawerRow(panel, Ui.SAVE, "Sauvegarder", "Tout exporter en un fichier", () -> { closeOverlay(); export(); });
        drawerRow(panel, Ui.IMPORT, "Restaurer", "Reprendre une sauvegarde", () -> { closeOverlay(); pick(PICK_PACK, false); });
    }

    private void drawerRow(LinearLayout panel, int icon, String title, String detail, Runnable action) {
        panel.addView(new Ui.Row(this, icon, title, detail, action), new LinearLayout.LayoutParams(-1, dp(60)));
    }

    private void openQuick() {
        LinearLayout panel = sheet(false);
        playSettings(panel);
    }

    private void playSettings(LinearLayout panel) {
        flag(panel, "Mode scène (grosses touches)", "stage", prefs.getBoolean("stage", false), v -> { if (onLive) showLive(); });
        flag(panel, "Auto-fill au changement de variation", "autoFill", engine.autoFill, v -> engine.autoFill = v);
        flag(panel, "Métronome pendant le jeu", "click", engine.click, v -> engine.click = v);
        flag(panel, "Clic à gauche, batterie à droite", "split", engine.splitClick, v -> engine.splitClick = v);
        segment(panel, "Décompte", new String[]{"Aucun", "1 mesure", "2 mesures"}, engine.countInBars, i -> {
            engine.countInBars = i;
            prefs.edit().putInt("countIn", i).apply();
        });
        int current = 0;
        for (int i = 0; i < CLICKS.length; i++) if (CLICKS[i] == engine.clickNote) current = i;
        heading(panel, "Son du métronome et du décompte");
        int split = 4;
        Ui.Segment[] rows = new Ui.Segment[2];
        for (int r = 0; r < 2; r++) {
            int from = r * split, to = Math.min(CLICKS.length, from + split);
            rows[r] = new Ui.Segment(this, Arrays.copyOfRange(CLICK_NAMES, from, to), current >= from && current < to ? current - from : -1, i -> {
                engine.clickNote = CLICKS[from + i];
                prefs.edit().putInt("clickNote", engine.clickNote).apply();
                engine.testClick();
                if (onLive) openQuick(); else refreshPage();
            });
            panel.addView(rows[r], new LinearLayout.LayoutParams(-1, dp(46)));
        }
        LinearLayout vol = fixed(panel, 92);
        cell(vol, new Ui.Knob(this, "VOLUME DU CLIC", 0, 100, Math.round(engine.clickVolume * 100), Ui.INK,
            v -> { engine.clickVolume = v / 100f; prefs.edit().putInt("clickVol", v).apply(); }), 1);
    }

    // ---------- Mode Navigation ----------

    private void showNav() {
        onLive = false;
        stopStudio();
        forgetViews();
        shownPage = -1;
        boolean wide = landscape();
        root = new Ui.Root(this, this::openDrawer, null);
        LinearLayout screen = column();
        screen.setBackgroundColor(Ui.WHITE);
        root.addView(screen);

        LinearLayout head = fixed(screen, wide ? 46 : 56);
        head.setBackground(new Ui.Plate(this, false, true));
        head.setPadding(dp(26), dp(3), dp(26), dp(3));
        head.addView(key("", this::openDrawer).icon(Ui.MENU), new LinearLayout.LayoutParams(dp(50), -1));
        cell(head, new Ui.Brand(this, Ui.INK), 1);
        Ui.Key live = key("LIVE", () -> { saveMix(); showLive(); }).size(17);
        live.colors(Ui.SKY, Ui.WHITE);
        head.addView(live, new LinearLayout.LayoutParams(dp(68), -1));

        tabs = new Ui.Tabs(this, TABS, TAB_ICONS, page == ARRANGE ? SONGS : page, this::go);
        screen.addView(tabs, new LinearLayout.LayoutParams(-1, dp(wide ? 38 : 54)));
        body = new FrameLayout(this);
        screen.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));

        View edge = new View(this);
        edge.setBackgroundColor(0xFF9A8B68);
        screen.addView(edge, new LinearLayout.LayoutParams(-1, dp(2)));
        LinearLayout deck = column();
        this.deck = deck;
        deck.setBackground(new Ui.Plate(this, false, true));
        deck.setPadding(dp(24), dp(5), dp(24), dp(7));
        screen.addView(deck);
        LinearLayout first = fixed(deck, wide ? 46 : 48);
        LinearLayout second = wide ? first : fixed(deck, 56);
        int[] sections = {Style.INTRO, Style.MAIN, Style.MAIN + 1, Style.MAIN + 2, Style.MAIN + 3, Style.ENDING};
        String[] names = {"IN", "A", "B", "C", "D", "END"};
        int[] actions = {11, 7, 8, 9, 10, 6};
        for (int i = 0; i < names.length; i++) {
            int a = actions[i];
            pads[sections[i]] = instant(names[i], () -> act(a)).size(15);
            cell(first, pads[sections[i]], 1);
        }
        cell(first, instant("FILL", () -> act(3)).size(13), 1.1f);
        cell(second, instant("-", () -> setBpm(engine.bpm - 1)).size(24), 1);
        tempoKey = key(engine.bpm + " BPM", this::askBpm).size(20);
        tempoKey.setOnLongClickListener(x -> { originalTempo(); return true; });
        cell(second, tempoKey, 2.1f);
        cell(second, instant("+", () -> setBpm(engine.bpm + 1)).size(24), 1);
        cell(second, instant("TAP", () -> act(4)).size(14), 1.1f);
        playKey = instant("", () -> act(0)).icon(Ui.PLAY);
        cell(second, playKey, 1.6f);

        setContentView(root);
        immersive();
        refreshPage();
    }

    private void go(int p) {
        closeOverlay();
        if (p != page) { saveMix(); stopPreview(); stopStudio(); query = ""; value = ""; facet = 0; }
        page = p;
        if (onLive || body == null) showNav(); else refreshPage();
    }

    /** Reconstruit seulement le contenu : l'en-tête et le bas restent en place. */
    private void refreshPage() {
        if (onLive || body == null) return;
        int scrollY = shownPage == page && bodyScroll != null ? bodyScroll.getScrollY() : 0;
        int first = 0, offset = 0;
        if (shownPage == page && bodyList != null && bodyList.getChildCount() > 0) {
            first = bodyList.getFirstVisiblePosition();
            offset = bodyList.getChildAt(0).getTop();
        }
        shownPage = page;
        tabs.select(page < 5 ? page : page == ARRANGE ? SONGS : -1);
        // Le studio et l'arrangement prennent toute la hauteur.
        deck.setVisibility(page == ARRANGE || page == GRID && createMode == 0 ? View.GONE : View.VISIBLE);
        roll = null; recKey = null; loopKey = null; vu = null;
        body.removeAllViews();
        bodyScroll = null;
        bodyList = null;
        Arrays.fill(faders, null);
        Arrays.fill(plates, null);
        LinearLayout content = column();
        if (page == MIXER) { body.addView(content, new FrameLayout.LayoutParams(-1, -1)); mixerPage(content); }
        else if (page == GRID && createMode == 0) { body.addView(content, new FrameLayout.LayoutParams(-1, -1)); createSwitch(content); studioPage(content); }
        else if (page == RHYTHMS || page == KITS || page == SONGS || page == SETLISTS || page == MAPPINGS) {
            body.addView(content, new FrameLayout.LayoutParams(-1, -1));
            LinearLayout fixedTop = column();
            content.addView(fixedTop);
            if (page >= SETLISTS) title(fixedTop);
            List<Supplier<View>> rows = new ArrayList<>();
            libraryPage(fixedTop, rows, page == RHYTHMS ? Library.STYLES : page == KITS ? Library.KITS
                : page == SONGS ? Library.SONGS : page == SETLISTS ? Library.SETS : Library.MAPS);
            bodyList = recycling(rows);
            content.addView(bodyList, new LinearLayout.LayoutParams(-1, 0, 1));
            bodyList.setSelectionFromTop(first, offset);
        }
        else {
            LinearLayout fixedTop = column(), list = column();
            body.addView(content, new FrameLayout.LayoutParams(-1, -1));
            content.addView(fixedTop);
            bodyScroll = new ScrollView(this);
            bodyScroll.addView(list);
            content.addView(bodyScroll, new LinearLayout.LayoutParams(-1, 0, 1));
            if (page >= SETLISTS) title(fixedTop);
            if (page == GRID) { createSwitch(fixedTop); gridPage(fixedTop, list); }
            else if (page == ARRANGE) arrangePage(fixedTop, list);
            else if (page == SETTINGS) settingsPage(list);
            else setPage(fixedTop, list);
            ScrollView s = bodyScroll;
            if (scrollY > 0) s.post(() -> s.scrollTo(0, scrollY));
        }
        update();
    }

    private void title(LinearLayout top) {
        String name = page == SETLISTS ? "Setlists" : page == MAPPINGS ? "Mappings" : page == SETTINGS ? "Réglages"
            : page == ARRANGE ? draft.name : lib.meta(Library.SETS, setId).getProperty("name", "Setlist");
        LinearLayout line = fixed(top, 46);
        line.setPadding(dp(8), 0, 0, 0);
        line.addView(key("", () -> go(page == ONE_SET ? SETLISTS : page == ARRANGE ? SONGS : RHYTHMS)).icon(Ui.BACK), new LinearLayout.LayoutParams(dp(52), -1));
        TextView t = label(line, name, 20, Ui.INK);
        t.setPadding(dp(10), dp(8), 0, 0);
    }

    private String styleName() { return styleId.isEmpty() ? "Style démo" : lib.meta(Library.STYLES, styleId).getProperty("name", "Style"); }
    private String kitName() { return kitId.isEmpty() ? "Kit intégré" : lib.meta(Library.KITS, kitId).getProperty("name", "Kit"); }
    private void askBpm() { prompt("BPM (30 à 300)", "" + engine.bpm, false, v -> setBpm(number(v, engine.bpm))); }

    // ---------- Grille ----------

    private void gridPage(LinearLayout top, LinearLayout list) {
        Pattern section = engine.pattern(edited);
        int bar = section == null ? Pattern.PPQ * 4 : section.barTicks, bars = section == null ? 1 : section.length / bar;
        barShown %= bars;
        LinearLayout tools = fixed(top, 48);
        tools.setPadding(dp(6), dp(2), dp(6), 0);
        cell(tools, key(Style.NAMES[edited], () -> new AlertDialog.Builder(this).setTitle("Section à éditer")
            .setItems(Style.NAMES, (d, w) -> { edited = w; barShown = 0; refreshPage(); }).show()), 1.5f);
        cell(tools, key("Mes. " + (barShown + 1) + "/" + bars, () -> { barShown++; refreshPage(); }).size(14), 1.2f);
        cell(tools, key("", () -> {
            String[] all = new String[47];
            for (int i = 0; i < all.length; i++) all[i] = Kit.noteName(35 + i);
            new AlertDialog.Builder(this).setTitle("Instrument").setItems(all, (d, w) -> { extraNotes.add(35 + w); refreshPage(); }).show();
        }).icon(Ui.PLUS), .8f);
        cell(tools, key("Garder", this::saveStyle).size(13), 1f);
        label(list, "Toucher : ajouter ou enlever. Maintenir : force de frappe.", 12, Ui.SOFT).setPadding(dp(8), dp(4), 0, dp(4));
        TreeSet<Integer> rows = section == null ? new TreeSet<>() : section.notes();
        rows.addAll(extraNotes);
        for (int n : new int[]{36, 38, 42, 46}) rows.add(n);
        List<Integer> notes = new ArrayList<>(rows);
        List<String> names = new ArrayList<>();
        for (int n : notes) names.add(Kit.noteName(n));
        int from = barShown * bar;
        list.addView(new Ui.Grid(this, names, (r, s) -> {
            Pattern p = engine.pattern(edited);
            int t = from + s * Pattern.STEP;
            return p == null || s * Pattern.STEP >= bar ? 0 : p.velocity(t, t + Pattern.STEP, notes.get(r));
        }, (r, s, strength) -> editCell(notes.get(r), from + s * Pattern.STEP, s * Pattern.STEP < bar, strength)));
    }

    private void editCell(int note, int from, boolean valid, boolean strength) {
        if (!valid) return;
        synchronized (engine) {
            Pattern p = engine.pattern(edited);
            int v = p == null ? 0 : p.velocity(from, from + Pattern.STEP, note);
            if (strength && v > 0) p.setVelocity(from, from + Pattern.STEP, note, v < 65 ? 90 : v < 105 ? 120 : 45);
            else if (v > 0) p.clear(from, from + Pattern.STEP, note);
            else engine.addNote(edited, from, note);
        }
    }

    // ---------- Mixeur : une tranche encadrée par instrument ----------

    private void mixerPage(LinearLayout content) {
        content.setBackgroundColor(0xFFD8CCAE);
        content.setPadding(dp(4), dp(6), dp(4), dp(6));
        Set<Integer> used = new HashSet<>();
        for (Pattern p : engine.style().sections) if (p != null) for (int n : p.notes()) used.add(Kit.channelFor(n));
        LinearLayout desk = new LinearLayout(this);
        content.addView(desk, new LinearLayout.LayoutParams(-1, -1));
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        LinearLayout strips = new LinearLayout(this);
        scroll.addView(strips);
        scroll.setFillViewport(true);
        cell(desk, scroll, 1);
        // Les instruments du rythme chargé d'abord.
        for (int c = 0; c < Kit.CHANNELS; c++) if (used.contains(c)) strip(strips, c, true);
        for (int c = 0; c < Kit.CHANNELS; c++) if (!used.contains(c)) strip(strips, c, false);
        strip(desk, Kit.CHANNELS, true);
    }

    private void strip(LinearLayout parent, int ch, boolean used) {
        boolean master = ch == Kit.CHANNELS, wide = landscape();
        LinearLayout box = column();
        box.setBackground(new Ui.Strip(this, master));
        box.setPadding(dp(5), dp(4), dp(5), dp(16));
        int width = wide ? 82 : Math.max(64, Math.min(96, (getResources().getConfiguration().screenWidthDp - 8) / 4 - 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(width), -1);
        lp.setMargins(dp(3), 0, dp(3), 0);
        parent.addView(box, lp);

        Ui.Tape name = new Ui.Tape(this, master ? "GÉNÉRAL" : SHORT[ch], master ? Ui.INK : used ? FAMILY[ch] : 0xFFA89E88);
        if (!master) {
            plates[ch] = name;
            name.setAlpha(used ? 1 : .55f);
            name.setOnClickListener(x -> say(Kit.NAMES[ch] + (used ? "" : " : absent de ce rythme")));
        }
        box.addView(name, new LinearLayout.LayoutParams(-1, dp(wide ? 36 : 46)));

        TextView amount = new TextView(this);
        amount.setGravity(Gravity.CENTER);
        amount.setTextColor(Ui.INK);
        amount.setTextSize(13);
        float start = master ? engine.master : engine.volume[ch];
        amount.setText(Math.round(start * 100) + " %");

        View top;
        if (master) { vu = new Ui.Vu(this); top = vu; }
        else top = new Ui.Knob(this, "PAN", -100, 100, Math.round(engine.pan[ch] * 100), Ui.INK, v -> engine.pan[ch] = v / 100f);
        if (!wide) box.addView(top, new LinearLayout.LayoutParams(-1, dp(68)));

        LinearLayout buttons = new LinearLayout(this);
        box.addView(buttons, new LinearLayout.LayoutParams(-1, dp(wide ? 34 : 42)));
        if (master) {
            Ui.Key click = key("CLIC", null).size(13);
            click.colors(engine.click ? Ui.GREEN : Ui.ALU, engine.click ? Ui.WHITE : Ui.INK);
            click.on(() -> {
                engine.click = !engine.click;
                prefs.edit().putBoolean("click", engine.click).apply();
                click.colors(engine.click ? Ui.GREEN : Ui.ALU, engine.click ? Ui.WHITE : Ui.INK);
            });
            cell(buttons, click, 1);
        } else {
            Ui.Key m = key("M", null).size(14), s = key("S", null).size(14);
            m.colors(engine.mute[ch] ? Ui.RED : Ui.ALU, engine.mute[ch] ? Ui.WHITE : Ui.INK);
            s.colors(engine.solo[ch] ? Ui.FLASH : Ui.ALU, Ui.INK);
            m.instant(() -> { engine.mute[ch] = !engine.mute[ch]; m.colors(engine.mute[ch] ? Ui.RED : Ui.ALU, engine.mute[ch] ? Ui.WHITE : Ui.INK); });
            s.instant(() -> { engine.solo[ch] = !engine.solo[ch]; s.colors(engine.solo[ch] ? Ui.FLASH : Ui.ALU, Ui.INK); });
            cell(buttons, m, 1);
            cell(buttons, s, 1);
        }
        faders[ch] = new Ui.Fader(this, 1.5f, start, v -> {
            if (master) setMaster(Math.round(v * 100)); else engine.volume[ch] = v;
            amount.setText(Math.round(v * 100) + " %");
        });
        box.addView(faders[ch], new LinearLayout.LayoutParams(-1, 0, 1));
        box.addView(amount, new LinearLayout.LayoutParams(-1, dp(20)));
    }

    private void saveStyle() {
        LinearLayout f = column();
        f.setPadding(dp(16), 0, dp(16), 0);
        EditText name = field(f, "Nom", styleId.isEmpty() ? "Mon style" : styleName(), false);
        boolean[] replace = {false};
        if (engine.bpm != engine.style().bpm)
            f.addView(new Ui.Switch(this, "Tempo d'origine : " + engine.bpm + " au lieu de " + engine.style().bpm, false, on -> replace[0] = on),
                new LinearLayout.LayoutParams(-1, dp(48)));
        new AlertDialog.Builder(this).setTitle("Enregistrer le rythme").setView(f).setNegativeButton("Annuler", null).setPositiveButton("Enregistrer", (d, w) -> {
            try {
                Style s = engine.style();
                if (replace[0]) s.bpm = engine.bpm;
                String n = name.getText().toString().trim();
                if (n.isEmpty()) n = "Mon style";
                if (!styleId.isEmpty() && n.equals(styleName())) lib.write(lib.data(Library.STYLES, styleId), s.toBytes());
                else styleId = lib.add(Library.STYLES, n, s.toBytes());
                prefs.edit().putString("style", styleId).apply();
                describe(styleId, s);
                say("Style enregistré");
            } catch (Exception e) { error("Enregistrement impossible", e); }
        }).show();
    }

    // ---------- Actions, pédalier, clavier ----------

    private void act(int action) {
        switch (action) {
            case 0: stopPreview(); if (engine.isPlaying()) engine.stop(); else if (!engine.start(false)) say("Section vide"); break;
            case 1: if (!engine.move(1)) say("Fin de la chanson"); break;
            case 2: if (!engine.move(-1)) say("Début de la chanson"); break;
            case 3: if (!engine.fill()) say("Fill indisponible"); break;
            case 4: tap(); break;
            case 5: if (!engine.restart()) say("Rien à reprendre"); break;
            case 6: engine.end(); break;
            case 11:
                stopPreview();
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
            if (overlay != null) closeOverlay();
            else if (onLive) { if (locked) say("Écran verrouillé"); else showNav(); }
            else if (page >= SETLISTS) go(page == ONE_SET ? SETLISTS : page == ARRANGE ? SONGS : RHYTHMS);
            else new AlertDialog.Builder(this).setMessage("Quitter ?").setPositiveButton("Quitter", (d, w) -> { saveMix(); finish(); }).setNegativeButton("Rester", null).show();
            return true;
        }
        if (key == KeyEvent.KEYCODE_VOLUME_UP || key == KeyEvent.KEYCODE_VOLUME_DOWN) return super.onKeyDown(key, e);
        if (e.getRepeatCount() == 0 && (learning >= 0 || prefs.getInt("map_key" + key, -1) >= 0)) {
            onControl("key" + key);
            if (learning < 0 && page == SETTINGS) refreshPage();
            return true;
        }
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

    private void readMix(Properties p) {
        for (int c = 0; c < Kit.CHANNELS; c++) {
            engine.volume[c] = (p == null ? prefs.getInt("vol" + c, 100) : number(p.getProperty("vol" + c), 100)) / 100f;
            engine.pan[c] = (p == null ? prefs.getInt("pan" + c, 0) : number(p.getProperty("pan" + c), 0)) / 100f;
        }
    }

    private void saveMix() {
        if (!kitReady) return;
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

    // ---------- Bibliothèque : étiquettes, favoris, récents, recherche ----------

    private String genre(Properties p) {
        String g = p.getProperty("genre");
        if (g != null) return g;
        String[] old = p.getProperty("tags", "").trim().split("\\s+", 2);
        return old[0];
    }

    private String mood(Properties p) {
        String m = p.getProperty("mood");
        if (m != null) return m;
        String[] old = p.getProperty("tags", "").trim().split("\\s+", 2);
        return p.getProperty("genre") == null && old.length > 1 ? old[1] : "";
    }

    private String tempo(Properties p) {
        int bpm = number(p.getProperty("bpm"), 0);
        return bpm == 0 ? "" : bpm < 90 ? TEMPOS[0] : bpm <= 130 ? TEMPOS[1] : TEMPOS[2];
    }

    private String facetValue(String kind, Properties p) {
        return kind.equals("Genre") ? genre(p) : kind.equals("Ambiance") ? mood(p) : kind.equals("Mesure") ? p.getProperty("sig", "") : tempo(p);
    }

    private long used(String id) { return prefs.getLong("used_" + id, 0); }

    /** Seules les lignes visibles sont construites : la liste reste vive avec des milliers de rythmes. */
    private ListView recycling(List<Supplier<View>> rows) {
        ListView v = new ListView(this);
        v.setDivider(null);
        v.setSelector(new android.graphics.drawable.ColorDrawable(0));
        v.setFastScrollEnabled(rows.size() > 40);
        v.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return rows.size(); }
            @Override public Object getItem(int i) { return i; }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View old, android.view.ViewGroup parent) {
                View row = rows.get(i).get();
                row.setLayoutParams(new AbsListView.LayoutParams(-1, dp(62)));
                return row;
            }
        });
        return v;
    }

    private void libraryPage(LinearLayout top, List<Supplier<View>> list, String dir) {
        boolean styles = dir.equals(Library.STYLES), kits = dir.equals(Library.KITS), labelled = styles || kits;
        List<Library.Item> items = lib.list(dir, query);

        LinearLayout tools = fixed(top, 46);
        tools.setPadding(dp(8), dp(2), dp(8), 0);
        cell(tools, key(query.isEmpty() ? "Rechercher" : "« " + query + " »", () -> prompt("Nom ou étiquette", query, false, v -> { query = v; refreshPage(); })).size(14), 1);
        if (styles) tools.addView(tool(Ui.IMPORT, () -> pick(PICK_STYLES, true)));
        else if (kits) {
            tools.addView(key("SF2", () -> pick(PICK_SF2, false)).icon(Ui.IMPORT).size(13), new LinearLayout.LayoutParams(dp(56), -1));
            tools.addView(key("WAV", () -> pick(PICK_WAVS, true)).icon(Ui.IMPORT).size(13), new LinearLayout.LayoutParams(dp(56), -1));
        } else if (dir.equals(Library.MAPS)) tools.addView(tool(Ui.IMPORT, () -> pick(PICK_MAP, true)));
        else if (dir.equals(Library.SONGS)) tools.addView(tool(Ui.PLUS, this::newSong));
        else tools.addView(tool(Ui.PLUS, () -> prompt("Nom de la setlist", "Concert", false, v -> {
            try { lib.add(Library.SETS, v, new byte[0]); refreshPage(); } catch (Exception e) { error("Échec", e); } })));

        if (labelled) {
            String[] kinds = styles ? new String[]{"Tous", "Genre", "Ambiance", "Mesure", "Tempo"} : new String[]{"Tous", "Genre", "Ambiance"};
            if (facet >= kinds.length) facet = 0;
            top.addView(new Ui.Segment(this, kinds, facet, i -> { facet = i; value = ""; refreshPage(); }), new LinearLayout.LayoutParams(-1, dp(44)));
            List<String> values = new ArrayList<>();
            if (facet == 0) values.addAll(Arrays.asList("Favoris", "Récents"));
            else if (kinds[facet].equals("Tempo")) values.addAll(Arrays.asList(TEMPOS));
            else {
                TreeSet<String> set = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                for (Library.Item i : items) { String v = facetValue(kinds[facet], i.meta); if (!v.isEmpty()) set.add(v); }
                values.addAll(set);
            }
            if (facet > 0 && values.isEmpty()) label(top, "Aucune étiquette. Menu d'un élément, puis Étiquettes.", 12, Ui.SOFT).setPadding(dp(10), dp(4), 0, dp(4));
            else chips(top, values, value, v -> { value = v.equals(value) ? "" : v; refreshPage(); });
            if (!value.isEmpty()) {
                if (facet > 0) items.removeIf(i -> !facetValue(kinds[facet], i.meta).equalsIgnoreCase(value));
                else if (value.equals("Favoris")) items.removeIf(i -> !i.favorite);
                else {
                    items.removeIf(i -> used(i.id) == 0);
                    items.sort((a, b) -> Long.compare(used(b.id), used(a.id)));
                    while (items.size() > 12) items.remove(items.size() - 1);
                }
            }
            if (facet > 0 && !value.isEmpty() && !items.isEmpty()) {
                List<Library.Item> group = new ArrayList<>(items);
                top.addView(key("Supprimer « " + value + " » (" + group.size() + ")", () -> deleteGroup(dir, group)).size(13),
                    new LinearLayout.LayoutParams(-1, dp(40)));
            }
        }
        View edge = new View(this);
        edge.setBackgroundColor(0xFFBBAC8A);
        top.addView(edge, new LinearLayout.LayoutParams(-1, dp(1)));

        if (labelled && value.isEmpty() && query.isEmpty()) {
            boolean current = styles ? styleId.isEmpty() : kitId.isEmpty();
            item(list, styles ? "Style démo" : "Kit intégré", styles ? "4/4  ·  inclus dans l'application" : "Sons de synthèse inclus", styles ? "100" : "",
                true, false, false, current, (dir + ":").equals(previewKey), zone -> {
                    if (zone == Ui.Item.LISTEN) listen(dir, "");
                    else { stopPreview(); if (styles) { freeMode(); loadStyle(""); } else loadKit(""); refreshPage(); }
                });
        }
        if (items.isEmpty() && !labelled) list.add(() -> {
            TextView t = new TextView(this);
            t.setText("Rien ici pour le moment.");
            t.setTextColor(Ui.SOFT);
            t.setPadding(dp(16), dp(20), 0, 0);
            return t;
        });
        for (Library.Item it : items) {
            List<String> detail = new ArrayList<>();
            if (styles && !it.meta.getProperty("sig", "").isEmpty()) detail.add(it.meta.getProperty("sig"));
            if (!genre(it.meta).isEmpty()) detail.add(genre(it.meta));
            if (!mood(it.meta).isEmpty()) detail.add(mood(it.meta));
            if (dir.equals(Library.SONGS)) {
                Properties s = lib.props(lib.data(dir, it.id));
                detail.add((s.getProperty("key", "") + "  " + s.getProperty("notes", "")).trim());
            }
            String text = String.join("  ·  ", detail);
            if (text.isEmpty() && labelled) text = "Sans étiquette";
            boolean current = it.id.equals(styleId) || it.id.equals(kitId) || it.id.equals(mapId) || it.id.equals(songId);
            item(list, it.name, text, styles ? it.meta.getProperty("bpm", "") : "", labelled, true, it.favorite, current,
                (dir + ":" + it.id).equals(previewKey), zone -> {
                    if (zone == Ui.Item.LISTEN) listen(dir, it.id);
                    else if (zone == Ui.Item.STAR_ZONE) {
                        Properties p = lib.meta(dir, it.id);
                        p.setProperty("favorite", "" + !it.favorite);
                        saveMeta(dir, it.id, p);
                    } else if (zone == Ui.Item.MENU_ZONE) options(dir, it);
                    else open(dir, it.id);
                });
        }
        if (dir.equals(Library.MAPS)) item(list, "Sans mapping", "Notes jouées telles quelles", "", false, false, false, mapId.isEmpty(), false,
            zone -> { loadMap(""); refreshPage(); });
    }

    private void item(List<Supplier<View>> list, String title, String detail, String side, boolean listen, boolean star, boolean favorite,
                      boolean current, boolean playing, Ui.Item.Listener l) {
        list.add(() -> new Ui.Item(this, title, detail, side, listen, star, favorite, current, playing, l));
    }

    private View tool(int icon, Runnable action) {
        Ui.Key k = key("", action).icon(icon);
        k.colors(Ui.SKY, Ui.WHITE);
        k.setLayoutParams(new LinearLayout.LayoutParams(dp(60), -1));
        return k;
    }

    private interface Text { void accept(String s); }

    private void chips(LinearLayout parent, List<String> values, String selected, Text pick) {
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout line = new LinearLayout(this);
        line.setPadding(dp(6), 0, dp(6), 0);
        scroll.addView(line);
        parent.addView(scroll, new LinearLayout.LayoutParams(-1, dp(40)));
        for (String v : values) {
            Ui.Key chip = key(v, () -> pick.accept(v)).size(13);
            chip.colors(v.equals(selected) ? Ui.DEEP : Ui.ALU, v.equals(selected) ? Ui.WHITE : Ui.DEEP);
            line.addView(chip, new LinearLayout.LayoutParams(dp(Math.max(68, Math.min(180, 30 + v.length() * 7))), -1));
        }
    }

    /** Étiquettes déjà créées, pour les réutiliser sans les retaper. */
    private TreeSet<String> known(String kind) {
        TreeSet<String> set = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        set.addAll(prefs.getStringSet("labels_" + kind, new HashSet<>()));
        for (String dir : new String[]{Library.STYLES, Library.KITS})
            for (Library.Item i : lib.list(dir, "")) set.add(facetValue(kind, i.meta));
        set.remove("");
        return set;
    }

    private void labelDialog(String dir, List<String> ids) {
        boolean one = ids.size() == 1;
        Properties first = lib.meta(dir, ids.get(0));
        String[] kinds = {"Genre", "Ambiance"};
        String[] chosen = {one ? genre(first) : "", one ? mood(first) : ""};
        EditText[] fresh = new EditText[2];
        LinearLayout f = column();
        f.setPadding(dp(14), 0, dp(14), 0);
        for (int k = 0; k < 2; k++) {
            int n = k;
            heading(f, kinds[k]);
            LinearLayout holder = column();
            f.addView(holder);
            Runnable[] draw = new Runnable[1];
            draw[0] = () -> {
                holder.removeAllViews();
                TreeSet<String> all = known(kinds[n]);
                if (!all.isEmpty()) chips(holder, new ArrayList<>(all), chosen[n], v -> { chosen[n] = v.equals(chosen[n]) ? "" : v; draw[0].run(); });
            };
            draw[0].run();
            fresh[k] = field(f, "", "", false);
            fresh[k].setHint(k == 0 ? "Nouveau genre (ex. Salegy)" : "Nouvelle ambiance (ex. Calme)");
        }
        ScrollView scroll = new ScrollView(this);
        scroll.addView(f);
        new AlertDialog.Builder(this).setTitle(one ? "Étiquettes" : "Étiquettes pour " + ids.size() + " rythmes").setView(scroll)
            .setNegativeButton("Annuler", null).setPositiveButton("OK", (d, w) -> {
                for (int k = 0; k < 2; k++) {
                    String typed = fresh[k].getText().toString().trim();
                    if (!typed.isEmpty()) chosen[k] = typed;
                    if (!chosen[k].isEmpty()) {
                        Set<String> saved = new HashSet<>(prefs.getStringSet("labels_" + kinds[k], new HashSet<>()));
                        saved.add(chosen[k]);
                        prefs.edit().putStringSet("labels_" + kinds[k], saved).apply();
                    }
                }
                for (String id : ids) {
                    Properties p = lib.meta(dir, id);
                    String g = !one && chosen[0].isEmpty() ? genre(p) : chosen[0], m = !one && chosen[1].isEmpty() ? mood(p) : chosen[1];
                    p.setProperty("genre", g);
                    p.setProperty("mood", m);
                    p.remove("tags");
                    try { lib.saveMeta(dir, id, p); } catch (Exception e) { error("Échec", e); }
                }
                refreshPage();
            }).show();
    }

    private void describe(String id, Style s) throws java.io.IOException {
        Properties m = lib.meta(Library.STYLES, id);
        m.setProperty("bpm", "" + s.bpm);
        String sig = signature(s);
        if (!sig.isEmpty()) m.setProperty("sig", sig);
        lib.saveMeta(Library.STYLES, id, m);
    }

    private void open(String dir, String id) {
        prefs.edit().putLong("used_" + id, System.currentTimeMillis()).apply();
        if (dir.equals(Library.STYLES)) { stopPreview(); freeMode(); loadStyle(id); refreshPage(); }
        else if (dir.equals(Library.KITS)) { stopPreview(); loadKit(id); }
        else if (dir.equals(Library.MAPS)) { loadMap(id); say(mapEnabled ? "Mapping actif" : "Mapping choisi (désactivé dans Réglages)"); refreshPage(); }
        else if (dir.equals(Library.SONGS)) { liveSet.clear(); loadSong(id); }
        else { setId = id; go(ONE_SET); }
    }

    /** Supprime d'un coup tous les éléments affichés par le filtre. */
    private void deleteGroup(String dir, List<Library.Item> group) {
        new AlertDialog.Builder(this).setMessage("Supprimer définitivement les " + group.size() + " éléments « " + value + " » ?")
            .setPositiveButton("Supprimer", (x, y) -> {
                stopPreview();
                boolean current = false;
                for (Library.Item i : group) {
                    current |= i.id.equals(styleId);
                    lib.delete(dir, i.id);
                    banks.remove(i.id);
                }
                if (current) { freeMode(); loadStyle(""); }
                value = "";
                refreshPage();
            })
            .setNegativeButton("Annuler", null).show();
    }

    private void options(String dir, Library.Item item) {
        List<String> choices = new ArrayList<>();
        choices.add("Renommer");
        choices.add(item.favorite ? "Retirer des favoris" : "Favori");
        choices.add("Supprimer");
        if (dir.equals(Library.STYLES) || dir.equals(Library.KITS)) choices.add("Étiquettes");
        if (dir.equals(Library.SONGS)) choices.add("Arranger");
        new AlertDialog.Builder(this).setTitle(item.name).setItems(choices.toArray(new String[0]), (d, w) -> {
            Properties p = lib.meta(dir, item.id);
            String choice = choices.get(w);
            if (w == 0) prompt("Nom", item.name, false, v -> { p.setProperty("name", v); saveMeta(dir, item.id, p); });
            else if (w == 1) { p.setProperty("favorite", "" + !item.favorite); saveMeta(dir, item.id, p); }
            else if (w == 2) new AlertDialog.Builder(this).setMessage("Supprimer " + item.name + " ?")
                .setPositiveButton("Supprimer", (x, y) -> { stopPreview(); lib.delete(dir, item.id); banks.remove(item.id); refreshPage(); })
                .setNegativeButton("Annuler", null).show();
            else if (choice.equals("Étiquettes")) labelDialog(dir, new ArrayList<>(Arrays.asList(item.id)));
            else { draft = Song.load(lib.props(lib.data(dir, item.id))); draftId = item.id; go(ARRANGE); }
        }).show();
    }

    private void saveMeta(String dir, String id, Properties p) {
        try { lib.saveMeta(dir, id, p); } catch (Exception e) { error("Échec", e); }
        refreshPage();
    }

    private void newSong() {
        draft = new Song();
        draft.name = "Nouvelle chanson";
        draft.style = styleId; draft.kit = kitId; draft.map = mapId; draft.bpm = engine.bpm;
        draft.setSteps("Intro 4\nVar A 16\nFill A 1\nVar B 16\nEnding 4");
        draftId = Library.newId();
        saveDraft();
        go(ARRANGE);
        editInfos();
    }

    private void saveDraft() {
        try {
            lib.write(lib.data(Library.SONGS, draftId), draft.save());
            Properties p = lib.meta(Library.SONGS, draftId);
            p.setProperty("name", draft.name);
            lib.saveMeta(Library.SONGS, draftId, p);
            if (draftId.equals(songId)) freeMode();
        } catch (Exception e) { error("Chanson non enregistrée", e); }
    }

    private int sectionColor(int s) { return s == Style.INTRO || s == Style.ENDING ? 0xFF4F7D86 : s >= Style.FILL ? 0xFFD6A23E : 0xFF77914A; }

    private void changed() { saveDraft(); ui.post(this::refreshPage); }

    private void arrangePage(LinearLayout top, LinearLayout list) {
        LinearLayout tools = fixed(top, 46);
        tools.setPadding(dp(8), 0, dp(8), 0);
        cell(tools, key("Infos : " + draft.bpm + " BPM " + draft.key, this::editInfos).size(14), 1.6f);
        Ui.Key play = key("Jouer", () -> { liveSet.clear(); loadSong(draftId); }).size(16);
        play.colors(Ui.SKY, Ui.WHITE);
        cell(tools, play, 1);
        label(top, "Toucher pour ajouter. Tirer la poignée pour déplacer.", 12, Ui.SOFT).setPadding(dp(10), dp(4), 0, 0);
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        LinearLayout palette = new LinearLayout(this);
        scroll.addView(palette);
        top.addView(scroll, new LinearLayout.LayoutParams(-1, dp(44)));
        for (int s = 0; s < Style.COUNT; s++) {
            int sec = s;
            Ui.Key chip = key(Style.NAMES[s], () -> {
                if (draft.steps.size() >= 200) return;
                draft.steps.add(new int[]{sec, sec >= Style.FILL && sec < Style.ENDING ? 1 : sec >= Style.MAIN && sec < Style.FILL ? 8 : 4});
                changed();
            }).size(13);
            chip.colors(sectionColor(s), Ui.WHITE);
            palette.addView(chip, new LinearLayout.LayoutParams(dp(68), -1));
        }
        List<Ui.Block> blocks = new ArrayList<>();
        for (int[] s : draft.steps) blocks.add(new Ui.Block(Style.NAMES[s[0]], sectionColor(s[0]), s[1]));
        list.addView(new Ui.Arranger(this, blocks, new Ui.Arranger.Listener() {
            @Override public void onMove(int from, int to) { draft.steps.add(to, draft.steps.remove(from)); changed(); }
            @Override public void onBars(int i, int delta) { draft.steps.get(i)[1] = Math.max(1, Math.min(999, draft.steps.get(i)[1] + delta)); changed(); }
            @Override public void onRemove(int i) { draft.steps.remove(i); changed(); }
            @Override public void onTap(int i) {
                new AlertDialog.Builder(MainActivity.this).setTitle("Section").setItems(Style.NAMES, (d, w) -> { draft.steps.get(i)[0] = w; changed(); }).show();
            }
        }), new LinearLayout.LayoutParams(-1, -2));
    }

    private void editInfos() {
        Song s = draft;
        LinearLayout f = column();
        f.setPadding(dp(16), 0, dp(16), 0);
        EditText name = field(f, "Nom", s.name, false);
        EditText bpm = field(f, "BPM", "" + s.bpm, false);
        EditText key = field(f, "Tonalité", s.key, false);
        EditText notes = field(f, "Notes", s.notes, false);
        f.addView(new Ui.Switch(this, "Tempo verrouillé", s.lockTempo, on -> s.lockTempo = on), new LinearLayout.LayoutParams(-1, dp(48)));
        f.addView(new Ui.Row(this, Ui.DRUM, "Associer le rythme et le kit actuels", styleName() + "  ·  " + kitName(),
            () -> { s.style = styleId; s.kit = kitId; s.map = mapId; say("Associés"); }), new LinearLayout.LayoutParams(-1, dp(56)));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(f);
        new AlertDialog.Builder(this).setTitle("Chanson").setView(scroll).setNegativeButton("Annuler", null).setPositiveButton("OK", (d, w) -> {
            s.name = name.getText().toString();
            s.bpm = Math.max(30, Math.min(300, number(bpm.getText().toString(), s.bpm)));
            s.key = key.getText().toString();
            s.notes = notes.getText().toString();
            changed();
        }).show();
    }

    // ---------- Setlist ----------

    private void setPage(LinearLayout top, LinearLayout list) {
        List<String> ids = new ArrayList<>();
        for (String s : lib.props(lib.data(Library.SETS, setId)).getProperty("songs", "").split(","))
            if (!s.isEmpty() && lib.data(Library.SONGS, s).exists()) ids.add(s);
        LinearLayout tools = fixed(top, 46);
        tools.setPadding(dp(8), 0, dp(8), 0);
        cell(tools, key("Ajouter une chanson", () -> {
            List<Library.Item> all = lib.list(Library.SONGS, "");
            String[] names = new String[all.size()];
            for (int i = 0; i < names.length; i++) names[i] = all.get(i).name;
            new AlertDialog.Builder(this).setTitle("Chanson").setItems(names, (d, w) -> { ids.add(all.get(w).id); saveSet(ids); }).show();
        }).size(14), 1);
        label(top, "Toucher pour jouer. Tirer la poignée pour changer l'ordre.", 12, Ui.SOFT).setPadding(dp(10), dp(4), 0, dp(2));
        List<Ui.Block> blocks = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++)
            blocks.add(new Ui.Block((i + 1) + ". " + lib.meta(Library.SONGS, ids.get(i)).getProperty("name", "?"), ids.get(i).equals(songId) ? 0xFF77914A : 0xFF4F7D86, -1));
        list.addView(new Ui.Arranger(this, blocks, new Ui.Arranger.Listener() {
            @Override public void onMove(int from, int to) { ids.add(to, ids.remove(from)); ui.post(() -> saveSet(ids)); }
            @Override public void onBars(int i, int delta) { }
            @Override public void onRemove(int i) { ids.remove(i); ui.post(() -> saveSet(ids)); }
            @Override public void onTap(int i) { playFromSet(ids, i); }
        }), new LinearLayout.LayoutParams(-1, -2));
    }

    private void playFromSet(List<String> ids, int at) {
        List<String> copy = new ArrayList<>(ids);
        liveSet.clear();
        liveSet.addAll(copy);
        liveAt = at;
        loadSong(copy.get(at));
    }

    private void saveSet(List<String> ids) {
        Properties p = new Properties();
        p.setProperty("songs", String.join(",", ids));
        try { lib.write(lib.data(Library.SETS, setId), p); } catch (Exception e) { error("Setlist non enregistrée", e); }
        refreshPage();
    }

    // ---------- Studio : composer en jouant ----------

    private void createSwitch(LinearLayout top) {
        top.addView(new Ui.Segment(this, new String[]{"Pads", "Grille"}, createMode, i -> {
            if (i == createMode) return;
            createMode = i;
            stopStudio();
            ui.post(this::refreshPage);
        }), new LinearLayout.LayoutParams(-1, dp(42)));
    }

    private java.io.File studioFile() { return new java.io.File(getFilesDir(), "studio.dat"); }

    private void loadLoop() {
        if (loop != null) return;
        studioBpm = engine.bpm;
        try (InputStream in = new java.io.FileInputStream(studioFile())) {
            Style s = Style.fromBytes(Library.readAll(in, 2_000_000));
            loop = s.sections[Style.MAIN];
            studioBpm = s.bpm;
        } catch (Exception e) { loop = null; }
        if (loop == null) loop = new Pattern(Pattern.PPQ * 4, 2);
    }

    private Style loopStyle() {
        Style s = new Style();
        s.bpm = studioBpm;
        s.sections[Style.MAIN] = loop;
        return s;
    }

    /** Prépare le second moteur pour faire tourner la boucle. */
    private void studio() {
        if (studioOn) return;
        stopPreview();
        engine.stop();
        preview.allowEmpty = true;
        preview.countInBars = 1;
        preview.click = metro;
        preview.clickNote = engine.clickNote;
        preview.clickVolume = engine.clickVolume;
        preview.master = engine.master;
        preview.tail = engine.tail;
        preview.dynamics = engine.dynamics;
        preview.setBank(engine.bank());
        preview.setStyle(loopStyle());
        preview.resetMix();
        for (int c = 0; c < Kit.CHANNELS; c++) { preview.volume[c] = engine.volume[c]; preview.pan[c] = engine.pan[c]; }
        studioOn = true;
    }

    private void stopStudio() {
        if (!studioOn) return;
        studioOn = false;
        recording = false;
        erasing = false;
        preview.stop();
        preview.click = false;
        preview.countInBars = 0;
        preview.allowEmpty = false;
        saveLoop();
    }

    private void saveLoop() {
        if (loop == null) return;
        try { lib.write(studioFile(), loopStyle().toBytes()); } catch (Exception e) { say("Boucle non gardée"); }
    }

    private void remember() {
        undo.push(loop.resized(loop.length / loop.barTicks));
        while (undo.size() > 100) undo.removeLast();
    }

    private void useLoop(Pattern p) {
        loop = p;
        if (studioOn) preview.setPattern(Style.MAIN, p);
        if (roll != null) roll.changed();
    }

    private void hit(int note, int velocity) {
        studio();
        if (erasing) {
            if (loop.notes().contains(note)) { remember(); synchronized (preview) { loop.clear(0, loop.length, note); } roll.changed(); }
            return;
        }
        preview.audition(note, velocity);
        if (recording && preview.isPlaying()) {
            remember();
            double latency = (double) bufferFrames / rate + .02;
            if (preview.record(note, velocity, GRIDS[grid], latency) < 0) undo.poll();
            roll.changed();
        }
    }

    private void updateStudio() {
        boolean run = studioOn && preview.isPlaying();
        if (!run) recording = false;
        float at = run ? preview.progress() : -1;
        roll.show(loop, at, run && at < 0 ? "Décompte…" : !run && loop.isEmpty() ? "Touchez REC puis jouez les pads" : "");
        recKey.colors(recording ? Ui.RED : Ui.ALU, recording ? Ui.WHITE : Ui.RED);
        loopKey.icon(run ? Ui.STOP : Ui.PLAY);
    }

    private void studioPage(LinearLayout content) {
        loadLoop();
        content.setPadding(dp(5), 0, dp(5), dp(4));
        int bars = loop.length / loop.barTicks;
        LinearLayout settings = fixed(content, 44);
        cell(settings, key(bars + (bars > 1 ? " mes." : " mesure"), () -> {
            String[] names = {"1 mesure", "2 mesures", "4 mesures", "8 mesures"};
            new AlertDialog.Builder(this).setTitle("Longueur de la boucle").setItems(names, (d, w) -> { remember(); useLoop(loop.resized(1 << w)); refreshPage(); }).show();
        }).size(14), 1.2f);
        cell(settings, key(loop.barTicks == 288 ? "6/8" : loop.barTicks == 192 ? "2/4" : "4/4", () -> {
            String[] names = {"4/4", "6/8", "2/4"};
            int[] ticks = {384, 288, 192};
            new AlertDialog.Builder(this).setTitle("Mesure (la boucle repart à vide)").setItems(names, (d, w) -> {
                remember();
                useLoop(new Pattern(ticks[w], bars));
                refreshPage();
            }).show();
        }).size(14), .8f);
        cell(settings, key(studioBpm + " BPM", () -> prompt("BPM (30 à 300)", "" + studioBpm, false, v -> {
            studioBpm = Math.max(30, Math.min(300, number(v, studioBpm)));
            if (studioOn) preview.bpm = studioBpm;
            refreshPage();
        })).size(14), 1.2f);
        Ui.Key click = key("CLIC", null).size(13);
        click.colors(metro ? Ui.GREEN : Ui.ALU, metro ? Ui.WHITE : Ui.INK);
        click.on(() -> {
            metro = !metro;
            if (studioOn) preview.click = metro;
            click.colors(metro ? Ui.GREEN : Ui.ALU, metro ? Ui.WHITE : Ui.INK);
        });
        cell(settings, click, .8f);
        cell(settings, key("", this::studioMenu).icon(Ui.MORE), .6f);
        content.addView(new Ui.Segment(this, new String[]{"Libre", "1/8", "1/16", "Triolet"}, grid, i -> grid = i), new LinearLayout.LayoutParams(-1, dp(42)));

        roll = new Ui.Roll(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 0, 1);
        lp.setMargins(0, dp(2), 0, dp(2));
        content.addView(roll, lp);
        int[] notes = percussions ? PERCS : DRUMS;
        List<Ui.Pad> shown = new ArrayList<>();
        for (int r = 0; r < 4; r++) {
            LinearLayout line = weighted(content, .85f);
            for (int c = 0; c < 3; c++) {
                int i = r * 3 + c;
                Ui.Pad pad = new Ui.Pad(this, (percussions ? PERC_NAMES : DRUM_NAMES)[i], FAMILY[Kit.channelFor(notes[i])], v -> hit(notes[i], v));
                pad.erase(erasing);
                shown.add(pad);
                cell(line, pad, 1);
            }
        }
        LinearLayout transport = fixed(content, 56);
        recKey = instant("REC", () -> {
            studio();
            erasing = false;
            for (Ui.Pad p : shown) p.erase(false);
            recording = !recording;
            if (recording && !preview.isPlaying()) preview.start(false);
        }).size(16);
        loopKey = instant("", () -> {
            studio();
            if (preview.isPlaying()) { preview.stop(); recording = false; saveLoop(); }
            else preview.start(false);
        }).icon(Ui.PLAY);
        cell(transport, recKey, 1.2f);
        cell(transport, loopKey, 1.2f);
        cell(transport, key("Annuler", () -> { if (!undo.isEmpty()) { useLoop(undo.pop()); refreshPage(); } }).size(13), 1);
        Ui.Key gum = key("Gomme", null).size(13);
        gum.colors(erasing ? Ui.RED : Ui.ALU, erasing ? Ui.WHITE : Ui.INK);
        gum.on(() -> {
            erasing = !erasing;
            gum.colors(erasing ? Ui.RED : Ui.ALU, erasing ? Ui.WHITE : Ui.INK);
            for (Ui.Pad p : shown) p.erase(erasing);
            if (erasing) say("Touchez un pad pour effacer son instrument");
        });
        cell(transport, gum, 1);
        Ui.Key save = key("Garder", this::keepLoop).size(13);
        save.colors(Ui.SKY, Ui.WHITE);
        cell(transport, save, 1);
    }

    private void studioMenu() {
        String[] choices = {percussions ? "Pads : batterie" : "Pads : percussions", "Recaler sur la grille choisie", "Reprendre une section du rythme", "Vider la boucle"};
        new AlertDialog.Builder(this).setItems(choices, (d, w) -> {
            if (w == 0) percussions = !percussions;
            else if (w == 1) { remember(); useLoop(loop.quantized(GRIDS[grid])); }
            else if (w == 2) {
                new AlertDialog.Builder(this).setTitle("Section").setItems(Style.NAMES, (x, s) -> {
                    Pattern p = engine.pattern(s);
                    if (p == null) { say("Section vide"); return; }
                    remember();
                    studioBpm = engine.bpm;
                    if (studioOn) preview.bpm = studioBpm;
                    useLoop(p.resized(p.length / p.barTicks));
                    refreshPage();
                }).show();
                return;
            } else { remember(); useLoop(new Pattern(loop.barTicks, loop.length / loop.barTicks)); }
            refreshPage();
        }).show();
    }

    /** Range la boucle dans une section du rythme chargé, ou dans un nouveau rythme. */
    private void keepLoop() {
        if (loop.isEmpty()) { say("La boucle est vide"); return; }
        String[] choices = new String[Style.COUNT + 1];
        choices[0] = "Nouveau rythme";
        for (int i = 0; i < Style.COUNT; i++) choices[i + 1] = "Dans « " + styleName() + " » : " + Style.NAMES[i];
        new AlertDialog.Builder(this).setTitle("Garder la boucle").setItems(choices, (d, w) -> {
            Pattern copy = loop.resized(loop.length / loop.barTicks);
            if (w == 0) prompt("Nom du rythme", "Mon rythme", false, name -> {
                try {
                    Style s = new Style();
                    s.bpm = studioBpm;
                    s.sections[Style.MAIN] = copy;
                    String n = name.trim().isEmpty() ? "Mon rythme" : name.trim();
                    String id = lib.add(Library.STYLES, n, s.toBytes());
                    describe(id, s);
                    freeMode();
                    loadStyle(id);
                    say("Rythme enregistré");
                } catch (Exception e) { error("Enregistrement impossible", e); }
            });
            else {
                engine.setPattern(w - 1, copy);
                edited = w - 1;
                saveStyle();
            }
        }).show();
    }

    // ---------- Réglages ----------

    private void settingsPage(LinearLayout list) {
        list.setPadding(dp(14), 0, dp(14), dp(16));
        heading(list, "MÉTRONOME ET JEU");
        playSettings(list);
        heading(list, "SON");
        flag(list, "Crash à l'arrêt", "crash", engine.crashOnBreak, v -> engine.crashOnBreak = v);
        segment(list, "Résonance", new String[]{"Longue", "Normale", "Courte"}, engine.tail, i -> { engine.tail = i; prefs.edit().putInt("tail", i).apply(); });
        segment(list, "Vélocité", new String[]{"Égale", "Normale", "Accentuée"}, engine.dynamics, i -> { engine.dynamics = i; prefs.edit().putInt("dynamics", i).apply(); });
        int[] sizes = {1, 2, 4, 6, 8};
        int buffer = prefs.getInt("buffer", 2), at = 1;
        for (int i = 0; i < sizes.length; i++) if (sizes[i] == buffer) at = i;
        segment(list, "Réactivité audio (augmenter si le son craque)", new String[]{"Max", "Rapide", "Moyen", "Sûr", "Très sûr"}, at, i -> {
            prefs.edit().putInt("buffer", sizes[i]).apply();
            stopAudio();
            startAudio();
        });
        flag(list, "Utiliser le mapping", "mapping", mapEnabled, v -> { mapEnabled = v; applyMap(); });
        heading(list, "PÉDALIER : toucher une action, puis la pédale");
        for (int i = 0; i < ACTIONS.length; i++) {
            int a = i;
            String code = "";
            for (Map.Entry<String, ?> e : prefs.getAll().entrySet())
                if (e.getKey().startsWith("map_") && Integer.valueOf(a).equals(e.getValue())) code = e.getKey().substring(4);
            list.addView(new Ui.Row(this, Ui.NONE, ACTIONS[i], code.isEmpty() ? "Non attribué" : code,
                () -> { learning = a; say("Appuyez sur la pédale pour " + ACTIONS[a]); }), new LinearLayout.LayoutParams(-1, dp(50)));
        }
        list.addView(new Ui.Row(this, Ui.BOLT, "Connecter un pédalier Bluetooth", "L'appareil doit être appairé", this::bluetooth),
            new LinearLayout.LayoutParams(-1, dp(58)));
    }

    private void export() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/zip");
        i.putExtra(Intent.EXTRA_TITLE, "RAONA-sauvegarde.zip");
        launch(i, SAVE_PACK);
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
                    try { lib.add(Library.KITS, name, pack); refreshPage(); say(sounds.size() + " sons, " + ignored + " ignoré(s)"); }
                    catch (Exception e) { error("Import impossible", e); }
                });
            } else {
                int ok = 0;
                StringBuilder problems = new StringBuilder();
                List<String> added = new ArrayList<>();
                for (Uri u : uris) {
                    String name = fileName(u);
                    try {
                        String title = name.replaceFirst("\\.[^.]+$", "");
                        if (code == PICK_STYLES) {
                            Style s = MidiImport.parse(bytes(u, MidiImport.MAX_BYTES));
                            String id = lib.add(Library.STYLES, title, s.toBytes());
                            describe(id, s);
                            added.add(id);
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
                refreshPage();
                if (code == PICK_STYLES && !added.isEmpty()) labelDialog(Library.STYLES, added);
                if (problems.length() > 0) new AlertDialog.Builder(this).setTitle(ok + " importé(s), des erreurs").setMessage(problems.toString()).setPositiveButton("OK", null).show();
                else say(ok + " importé(s)");
            }
        } catch (Throwable e) { error("Opération impossible", e); }
    }

    private void importPack(Uri uri, boolean replace) {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) throw new java.io.IOException("Fichier inaccessible");
            say(lib.importZip(in, replace) + " élément(s) importé(s)");
            banks.clear();
            refreshPage();
        } catch (Exception e) { error("Import impossible", e); }
    }

    // ---------- Audio ----------

    @Override protected void onResume() { super.onResume(); startAudio(); ui.post(refresh); }

    @Override protected void onPause() {
        saveMix();
        engine.stop();
        stopStudio();
        stopPreview();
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
            int level = Math.max(1, prefs.getInt("buffer", 2));
            track = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                .setBufferSizeInBytes(Math.max(min, burst * 4 * (level + 2)))
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .build();
            // Tampon réellement utilisé : quelques paquets, agrandi tout seul si le son manque.
            int frames = burst * (level + 1);
            track.setBufferSizeInFrames(frames);
            bufferFrames = track.getBufferSizeInFrames();
            short[] buf = new short[2 * Math.max(96, Math.min(burst, 384))], other = new short[buf.length];
            track.play();
            int underruns = track.getUnderrunCount(), grown = 0;
            while (running) {
                engine.render(buf);
                preview.render(other);
                for (int i = 0; i < buf.length; i++) buf[i] = (short) Math.max(-32768, Math.min(32767, buf[i] + other[i]));
                if (track.write(buf, 0, buf.length) < 0) break;
                int u = track.getUnderrunCount();
                if (u > underruns && grown < 8) { underruns = u; grown++; frames += burst; track.setBufferSizeInFrames(frames); }
            }
        } catch (RuntimeException e) {
            ui.post(() -> say("Erreur audio : " + e.getMessage()));
        } finally {
            if (track != null) track.release();
        }
    }

    // ---------- Petits composants ----------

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

    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }

    private LinearLayout fixed(LinearLayout parent, int height) {
        LinearLayout l = new LinearLayout(this);
        parent.addView(l, new LinearLayout.LayoutParams(-1, dp(height)));
        return l;
    }

    private LinearLayout weighted(LinearLayout parent, float weight) {
        LinearLayout l = new LinearLayout(this);
        parent.addView(l, new LinearLayout.LayoutParams(-1, 0, weight));
        return l;
    }

    private void cell(LinearLayout row, View v, float weight) { row.addView(v, new LinearLayout.LayoutParams(0, -1, weight)); }

    private Ui.Key key(String text, Runnable action) {
        Ui.Key k = new Ui.Key(this, text);
        if (action != null) k.on(action);
        return k;
    }

    /** Touche qui réagit dès le contact, pour le jeu. */
    private Ui.Key instant(String text, Runnable action) { return new Ui.Key(this, text).instant(action); }

    private TextView label(LinearLayout parent, String s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        parent.addView(t);
        return t;
    }

    private void heading(LinearLayout parent, String name) { label(parent, name, 13, Ui.DEEP).setPadding(dp(4), dp(12), 0, dp(4)); }

    private void flag(LinearLayout parent, String label, String key, boolean initial, Flag apply) {
        parent.addView(new Ui.Switch(this, label, initial, on -> {
            prefs.edit().putBoolean(key, on).apply();
            apply.accept(on);
        }), new LinearLayout.LayoutParams(-1, dp(48)));
    }

    private void segment(LinearLayout parent, String label, String[] names, int current, Int apply) {
        heading(parent, label);
        parent.addView(new Ui.Segment(this, names, current, apply::accept), new LinearLayout.LayoutParams(-1, dp(46)));
    }

    private EditText field(LinearLayout parent, String label, String value, boolean multiline) {
        if (!label.isEmpty()) label(parent, label, 13, Ui.SOFT);
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_TEXT | (multiline ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : 0));
        e.setText(value);
        parent.addView(e);
        return e;
    }

    private void prompt(String title, String value, boolean multiline, Text done) {
        LinearLayout f = column();
        f.setPadding(dp(16), 0, dp(16), 0);
        EditText e = field(f, "", value, multiline);
        new AlertDialog.Builder(this).setTitle(title).setView(f).setNegativeButton("Annuler", null)
            .setPositiveButton("OK", (d, w) -> done.accept(e.getText().toString())).show();
    }
}
