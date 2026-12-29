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
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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
    private static final String[] SHORT = {"KICK","SNARE","RIM","HH","HH OUV.","TOM B.","TOM H.","CRASH","RIDE","TAMB.","CLOCHE","CONGA","TIMB.","BOIS","PERC","SPEC."};
    private static final String[] TABS = {"Bibliothèque", "Grille", "Mixeur", "Réglages"};

    private Engine engine;
    private Library lib;
    private SharedPreferences prefs;
    private MidiPedal pedal;
    private volatile boolean running;
    private Thread audio;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private int rate = 48000;

    private Ui.Display display;
    private Ui.Knob tempoKnob;
    private Ui.Pad playPad, tempoPad;
    private final Ui.Pad[] pads = new Ui.Pad[Style.COUNT];
    private final Ui.Fader[] faders = new Ui.Fader[Kit.CHANNELS + 1];
    private final float[] levels = new float[Kit.CHANNELS + 1];
    private boolean onLive, locked, mapEnabled;
    private int edited = Style.MAIN, barShown, learning = -1, tab;
    private String styleId = "", kitId = "", mapId = "", folder = Library.STYLES, query = "", category = "Tous";
    private final java.util.TreeSet<Integer> extraNotes = new java.util.TreeSet<>();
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
        int playing = engine.current(), queued = engine.queued(), beat = engine.beat();
        boolean blink = SystemClock.elapsedRealtime() / 220 % 2 == 0, run = engine.isPlaying();
        engine.levels(levels);
        for (int i = 0; i < pads.length; i++) {
            if (pads[i] == null) continue;
            if (i == playing) pads[i].colors(Ui.GREEN, Ui.WHITE).led(Ui.WHITE);
            else if (i == queued) pads[i].colors(blink ? Ui.FLASH : Ui.WHITE, Ui.INK).led(Ui.FLASH);
            else pads[i].colors(Ui.WHITE, Ui.INK).led(Ui.LINE);
        }
        if (playPad != null) playPad.icon(run ? Ui.STOP : Ui.PLAY).text(run ? "MAINTENIR" : "START").colors(run ? Ui.RED : Ui.SKY, Ui.WHITE);
        if (tempoKnob != null) tempoKnob.set(engine.bpm);
        if (tempoPad != null) tempoPad.text(engine.bpm + " BPM");
        if (display != null) {
            String state = engine.status().split(" {2}\\|")[0];
            String info = kitName() + (song == null ? "" : "  -  " + song.key + " " + song.notes);
            int fb = engine.bank().fallbacks;
            display.show(engine.bpm, state, info + (fb > 0 ? "  -  repli " + fb : ""), run ? "Mesure " + engine.bar() : "Prêt", beat, engine.beats(), levels);
        }
        for (int c = 0; c < faders.length; c++) if (faders[c] != null) faders[c].level(levels[c]);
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
        engine.dynamics = prefs.getInt("dynamics", 1);
        engine.tail = prefs.getInt("tail", 1);
        engine.master = prefs.getInt("master", 100) / 100f;
        mapEnabled = prefs.getBoolean("mapping", true);
        loadStyle(prefs.getString("style", ""));
        loadKit(prefs.getString("kit", ""));
        loadMap(prefs.getString("map", ""));
        pedal = new MidiPedal(this, this::onControl);
        // "screen" sert aux captures automatiques.
        String screen = getIntent().getStringExtra("screen");
        if ("live".equals(screen)) showLive();
        else {
            if (screen != null) tab = "grid".equals(screen) ? 1 : "mixer".equals(screen) ? 2 : "settings".equals(screen) ? 3 : 0;
            showNav();
        }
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

    // ---------- Mode Live ----------

    private boolean landscape() { return getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE; }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (onLive) showLive(); else showNav();
    }

    private void showLive() {
        onLive = true;
        LinearLayout root = screen();
        LinearLayout head = fixed(root, 52);
        cell(head, pad("", x -> { if (!locked) showNav(); else say("Écran verrouillé"); }).icon(Ui.MENU), 1);
        Ui.Pad title = pad(song != null ? song.name : styleName(), x -> { if (!locked) { tab = 0; showNav(); } });
        title.colors(Ui.WHITE, Ui.DEEP);
        cell(head, title, 4.5f);
        Ui.Pad lock = pad("", null).icon(locked ? Ui.LOCK : Ui.UNLOCK);
        lock.colors(locked ? Ui.FLASH : Ui.WHITE, Ui.INK);
        lock.setOnLongClickListener(x -> {
            locked = !locked;
            lock.icon(locked ? Ui.LOCK : Ui.UNLOCK).colors(locked ? Ui.FLASH : Ui.WHITE, Ui.INK);
            say(locked ? "Verrouillé" : "Déverrouillé");
            return true;
        });
        cell(head, lock, 1);

        LinearLayout upper = column(), lower = column();
        if (landscape()) {
            LinearLayout sides = weighted(root, 1);
            sides.addView(upper, new LinearLayout.LayoutParams(0, -1, 1));
            sides.addView(lower, new LinearLayout.LayoutParams(0, -1, 1.2f));
        } else {
            root.addView(upper, new LinearLayout.LayoutParams(-1, 0, 4f));
            root.addView(lower, new LinearLayout.LayoutParams(-1, 0, 5f));
        }
        display = new Ui.Display(this);
        display.setOnClickListener(x -> { if (!locked) askBpm(); });
        upper.addView(display, new LinearLayout.LayoutParams(-1, 0, 1.6f));
        LinearLayout knobs = weighted(upper, 1);
        tempoKnob = new Ui.Knob(this, "TEMPO", 30, 300, engine.bpm, v -> { if (!locked) setBpm(v); });
        cell(knobs, tempoKnob, 1);
        LinearLayout middle = column();
        cell(knobs, middle, 1.3f);
        LinearLayout tapRow = weighted(middle, 1), steps = weighted(middle, 1);
        cell(tapRow, pad("TAP TEMPO", x -> act(4)), 1);
        cell(steps, pad("-1", x -> setBpm(engine.bpm - 1)).size(20), 1);
        cell(steps, pad("+1", x -> setBpm(engine.bpm + 1)).size(20), 1);
        cell(knobs, new Ui.Knob(this, "VOLUME", 0, 150, Math.round(engine.master * 100), v -> { if (!locked) setMaster(v); }), 1);

        java.util.Arrays.fill(pads, null);
        LinearLayout vars = weighted(lower, 1.3f), fills = weighted(lower, .9f);
        for (int i = 0; i < 4; i++) {
            int v = i;
            char letter = (char) ('A' + i);
            pads[Style.MAIN + i] = pad("" + letter, x -> act(7 + v)).size(34);
            cell(vars, pads[Style.MAIN + i], 1);
            pads[Style.FILL + i] = pad("FILL " + letter, x -> { if (!engine.fillTo(v)) say("Fill indisponible"); });
            cell(fills, pads[Style.FILL + i], 1);
        }
        LinearLayout extra = weighted(lower, .9f);
        pads[Style.INTRO] = pad("INTRO", x -> act(11));
        pads[Style.ENDING] = pad("ENDING", x -> act(6));
        cell(extra, pads[Style.INTRO], 1);
        cell(extra, pads[Style.ENDING], 1);
        Ui.Pad auto = toggle("AUTO FILL", engine.autoFill, v -> { engine.autoFill = v; prefs.edit().putBoolean("autoFill", v).apply(); });
        cell(extra, auto, 1.2f);
        Ui.Pad brk = pad("BREAK", x -> act(5)).icon(Ui.BOLT);
        brk.colors(Ui.FLASH, Ui.INK);
        cell(extra, brk, 1.1f);

        LinearLayout feet = weighted(lower, 1.5f);
        cell(feet, pad("PRÉC.", x -> act(2)).icon(Ui.PREV), 1);
        cell(feet, startPad(), 1.6f);
        cell(feet, pad("SUIV.", x -> act(1)).icon(Ui.NEXT), 1);
        finishScreen(root);
    }

    private Ui.Pad startPad() {
        playPad = pad("START", x -> { if (engine.isPlaying()) say("Maintenez pour arrêter"); else act(0); }).icon(Ui.PLAY);
        playPad.setOnLongClickListener(x -> { engine.breakNow(); return true; });
        return playPad;
    }

    private void setMaster(int v) { engine.master = v / 100f; prefs.edit().putInt("master", v).apply(); }

    // ---------- Mode Navigation ----------

    private void showNav() {
        onLive = false;
        LinearLayout root = screen();
        LinearLayout head = fixed(root, 50);
        TextView h = label(head, TABS[tab], 24, Ui.INK);
        h.setPadding(dp(10), dp(8), 0, 0);
        h.setLayoutParams(new LinearLayout.LayoutParams(0, -1, 1));
        Ui.Pad live = pad("LIVE", x -> { saveMix(); showLive(); }).icon(Ui.NONE);
        live.colors(Ui.SKY, Ui.WHITE);
        head.addView(live, new LinearLayout.LayoutParams(dp(110), -1));

        LinearLayout body = column();
        if (tab == 2) root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        else {
            ScrollView scroll = new ScrollView(this);
            scroll.addView(body);
            root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        }

        // Essai du rythme chargé
        java.util.Arrays.fill(pads, null);
        LinearLayout test = fixed(root, 44);
        int[] sections = {Style.INTRO, Style.MAIN, Style.MAIN + 1, Style.MAIN + 2, Style.MAIN + 3, Style.ENDING};
        String[] names = {"IN", "A", "B", "C", "D", "END"};
        int[] actions = {11, 7, 8, 9, 10, 6};
        for (int i = 0; i < names.length; i++) {
            int a = actions[i];
            pads[sections[i]] = pad(names[i], x -> act(a));
            cell(test, pads[sections[i]], 1);
        }
        cell(test, pad("FILL", x -> act(3)), 1.3f);
        LinearLayout transport = fixed(root, 56);
        cell(transport, pad("-", x -> setBpm(engine.bpm - 1)).size(24), 1);
        tempoPad = pad(engine.bpm + " BPM", x -> askBpm()).size(20);
        cell(transport, tempoPad, 2);
        cell(transport, pad("+", x -> setBpm(engine.bpm + 1)).size(24), 1);
        cell(transport, pad("TAP", x -> act(4)), 1.2f);
        cell(transport, startPad(), 1.8f);
        LinearLayout tabs = fixed(root, 46);
        for (int i = 0; i < TABS.length; i++) {
            int n = i;
            Ui.Pad t = pad(TABS[i], x -> { saveMix(); tab = n; showNav(); }).size(13);
            t.colors(tab == i ? Ui.DEEP : Ui.WHITE, tab == i ? Ui.WHITE : Ui.SOFT);
            cell(tabs, t, 1);
        }
        if (tab == 0) libraryTab(body);
        else if (tab == 1) gridTab(body);
        else if (tab == 2) mixerTab(body);
        else settingsTab(body);
        finishScreen(root);
    }

    private String styleName() { return styleId.isEmpty() ? "Style démo" : lib.meta(Library.STYLES, styleId).getProperty("name", "Style"); }
    private String kitName() { return kitId.isEmpty() ? "Kit intégré" : lib.meta(Library.KITS, kitId).getProperty("name", "Kit"); }
    private void askBpm() { prompt("BPM (30 à 300)", "" + engine.bpm, false, v -> setBpm(number(v, engine.bpm))); }

    // ---------- Grille ----------

    private void gridTab(LinearLayout root) {
        Pattern section = engine.pattern(edited);
        int bar = section == null ? Pattern.PPQ * 4 : section.barTicks, bars = section == null ? 1 : section.length / bar;
        barShown %= bars;
        LinearLayout tools = fixed(root, 48);
        cell(tools, pad(Style.NAMES[edited], x -> new AlertDialog.Builder(this).setTitle("Section à éditer")
            .setItems(Style.NAMES, (d, w) -> { edited = w; barShown = 0; showNav(); }).show()), 1);
        cell(tools, pad("Mesure " + (barShown + 1) + "/" + bars, x -> { barShown++; showNav(); }), 1);
        LinearLayout more = fixed(root, 48);
        cell(more, pad("Ajouter un instrument", x -> {
            String[] all = new String[47];
            for (int i = 0; i < all.length; i++) all[i] = Kit.noteName(35 + i);
            new AlertDialog.Builder(this).setTitle("Instrument").setItems(all, (d, w) -> { extraNotes.add(35 + w); showNav(); }).show();
        }).size(14), 1);
        cell(more, pad("Enregistrer", x -> saveStyle()).size(14), 1);
        label(root, "Toucher : ajouter ou enlever. Maintenir : force de frappe.", 12, Ui.SOFT);
        java.util.TreeSet<Integer> rows = section == null ? new java.util.TreeSet<>() : section.notes();
        rows.addAll(extraNotes);
        for (int n : new int[]{36, 38, 42, 46}) rows.add(n);
        List<Integer> notes = new ArrayList<>(rows);
        List<String> names = new ArrayList<>();
        for (int n : notes) names.add(Kit.noteName(n));
        int from = barShown * bar;
        root.addView(new Ui.Grid(this, names, (r, s) -> {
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

    // ---------- Mixeur : une tranche par instrument ----------

    private void mixerTab(LinearLayout root) {
        java.util.Set<Integer> used = new java.util.HashSet<>();
        for (Pattern p : engine.style().sections) if (p != null) for (int n : p.notes()) used.add(Kit.channelFor(n));
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        LinearLayout strips = new LinearLayout(this);
        scroll.addView(strips);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, -1));
        strip(strips, Kit.CHANNELS);
        // Les instruments du rythme chargé d'abord.
        for (int c = 0; c < Kit.CHANNELS; c++) if (used.contains(c)) strip(strips, c);
        for (int c = 0; c < Kit.CHANNELS; c++) if (!used.contains(c)) strip(strips, c);
    }

    private void strip(LinearLayout strips, int ch) {
        boolean master = ch == Kit.CHANNELS;
        LinearLayout box = column();
        strips.addView(box, new LinearLayout.LayoutParams(dp(68), -1));
        Ui.Pad name = pad(master ? "GÉNÉRAL" : SHORT[ch], null).size(13);
        name.colors(master ? Ui.DEEP : Ui.WHITE, master ? Ui.WHITE : Ui.INK);
        box.addView(name, new LinearLayout.LayoutParams(-1, dp(38)));
        faders[ch] = new Ui.Fader(this, 1.5f, master ? engine.master : engine.volume[ch], v -> {
            if (master) setMaster(Math.round(v * 100)); else engine.volume[ch] = v;
        });
        box.addView(faders[ch], new LinearLayout.LayoutParams(-1, 0, 1));
        if (master) {
            box.addView(new View(this), new LinearLayout.LayoutParams(-1, dp(104)));
            return;
        }
        LinearLayout buttons = new LinearLayout(this);
        box.addView(buttons, new LinearLayout.LayoutParams(-1, dp(40)));
        Ui.Pad m = pad("M", null), s = pad("S", null);
        m.colors(engine.mute[ch] ? Ui.RED : Ui.WHITE, engine.mute[ch] ? Ui.WHITE : Ui.INK);
        s.colors(engine.solo[ch] ? Ui.FLASH : Ui.WHITE, Ui.INK);
        m.setOnClickListener(x -> { engine.mute[ch] = !engine.mute[ch]; m.colors(engine.mute[ch] ? Ui.RED : Ui.WHITE, engine.mute[ch] ? Ui.WHITE : Ui.INK); });
        s.setOnClickListener(x -> { engine.solo[ch] = !engine.solo[ch]; s.colors(engine.solo[ch] ? Ui.FLASH : Ui.WHITE, Ui.INK); });
        cell(buttons, m, 1);
        cell(buttons, s, 1);
        box.addView(new Ui.Knob(this, "PAN", -100, 100, Math.round(engine.pan[ch] * 100), v -> engine.pan[ch] = v / 100f), new LinearLayout.LayoutParams(-1, dp(64)));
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

    // ---------- Bibliothèque : catégories, favoris, récents, recherche ----------

    private void libraryTab(LinearLayout root) {
        String[] names = {"Rythmes", "Kits", "Chansons", "Setlists", "Mappings"};
        String[] dirs = {Library.STYLES, Library.KITS, Library.SONGS, Library.SETS, Library.MAPS};
        LinearLayout top = fixed(root, 42);
        for (int i = 0; i < dirs.length; i++) {
            int n = i;
            Ui.Pad b = pad(names[i], x -> { folder = dirs[n]; query = ""; category = "Tous"; showNav(); }).size(13);
            b.colors(folder.equals(dirs[i]) ? Ui.SKY : Ui.WHITE, folder.equals(dirs[i]) ? Ui.WHITE : Ui.INK);
            cell(top, b, 1);
        }
        LinearLayout tools = fixed(root, 48);
        cell(tools, pad(query.isEmpty() ? "Rechercher" : query, x -> prompt("Nom ou catégorie", query, false, v -> { query = v; showNav(); })).icon(Ui.NONE), 1);
        if (folder.equals(Library.STYLES)) {
            cell(tools, primary("Importer", x -> pick(PICK_STYLES, true)), 1);
            cell(tools, pad("Style démo", x -> { freeMode(); loadStyle(""); prefs.edit().remove("style").apply(); showNav(); }), 1);
        } else if (folder.equals(Library.KITS)) {
            cell(tools, primary("Importer SF2", x -> pick(PICK_SF2, false)), 1);
            cell(tools, primary("Importer WAV", x -> pick(PICK_WAVS, true)), 1);
            cell(tools, pad("Kit intégré", x -> { saveMix(); loadKit(""); showNav(); }), 1);
        } else if (folder.equals(Library.MAPS)) {
            cell(tools, primary("Importer", x -> pick(PICK_MAP, true)), 1);
            cell(tools, pad("Sans mapping", x -> { loadMap(""); say("Mapping désactivé"); }), 1);
        } else if (folder.equals(Library.SONGS)) {
            cell(tools, primary("Nouvelle chanson", x -> newSong()), 1);
        } else {
            cell(tools, primary("Nouvelle setlist", x -> prompt("Nom de la setlist", "Concert", false, v -> {
                try { lib.add(Library.SETS, v, new byte[0]); showNav(); } catch (Exception e) { error("Échec", e); } })), 1);
        }

        List<Library.Item> items = lib.list(folder, query);
        java.util.TreeSet<String> categories = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Library.Item i : items) if (!i.tags.trim().isEmpty()) categories.add(i.tags.trim().split("\\s+")[0]);
        HorizontalScrollView chipScroll = new HorizontalScrollView(this);
        LinearLayout chips = new LinearLayout(this);
        chipScroll.addView(chips);
        root.addView(chipScroll, new LinearLayout.LayoutParams(-1, dp(40)));
        List<String> all = new ArrayList<>(java.util.Arrays.asList("Tous", "Favoris", "Récents"));
        all.addAll(categories);
        for (String name : all) {
            Ui.Pad chip = pad(name, x -> { category = name; showNav(); }).size(13);
            chip.colors(category.equals(name) ? Ui.DEEP : Ui.WHITE, category.equals(name) ? Ui.WHITE : Ui.DEEP);
            chips.addView(chip, new LinearLayout.LayoutParams(dp(Math.max(64, 26 + name.length() * 8)), -1));
        }
        if (category.equals("Favoris")) items.removeIf(i -> !i.favorite);
        else if (category.equals("Récents")) {
            items.removeIf(i -> used(i.id) == 0);
            items.sort((a, b) -> Long.compare(used(b.id), used(a.id)));
            while (items.size() > 12) items.remove(items.size() - 1);
        } else if (!category.equals("Tous")) items.removeIf(i -> !(i.tags.trim() + " ").toLowerCase(java.util.Locale.ROOT).startsWith(category.toLowerCase(java.util.Locale.ROOT) + " "));

        if (items.isEmpty()) label(root, "Aucun élément ici. Touchez Importer pour ajouter les vôtres.", 14, Ui.SOFT).setPadding(dp(8), dp(20), dp(8), 0);
        int columns = landscape() ? 2 : 1, index = 0;
        LinearLayout line = null;
        for (Library.Item item : items) {
            if (index++ % columns == 0) line = fixed(root, 60);
            boolean current = item.id.equals(styleId) || item.id.equals(kitId) || item.id.equals(mapId) || item.id.equals(songId);
            String details = item.tags.isEmpty() ? "Sans catégorie" : item.tags;
            if (folder.equals(Library.STYLES)) {
                Properties m = lib.meta(Library.STYLES, item.id);
                details = m.getProperty("bpm", "?") + " BPM   " + m.getProperty("sig", "") + "   " + item.tags;
            }
            Ui.Pad open = pad(item.name, x -> open(item.id)).sub(details).left().size(17);
            open.colors(current ? Ui.SKY : Ui.WHITE, current ? Ui.WHITE : Ui.INK);
            cell(line, open, 6);
            Ui.Pad star = pad("", x -> {
                Properties p = lib.meta(folder, item.id);
                p.setProperty("favorite", "" + !item.favorite);
                saveMeta(folder, item.id, p);
            }).icon(Ui.STAR);
            star.colors(Ui.WHITE, item.favorite ? Ui.FLASH : Ui.LINE);
            cell(line, star, 1);
            cell(line, pad("", x -> options(item)).icon(Ui.MORE), .9f);
        }
    }

    private long used(String id) { return prefs.getLong("used_" + id, 0); }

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
        prefs.edit().putLong("used_" + id, System.currentTimeMillis()).apply();
        if (folder.equals(Library.STYLES)) { freeMode(); loadStyle(id); showNav(); }
        else if (folder.equals(Library.KITS)) { saveMix(); loadKit(id); showNav(); }
        else if (folder.equals(Library.MAPS)) { loadMap(id); say(mapEnabled ? "Mapping actif" : "Mapping choisi (désactivé dans Réglages)"); }
        else if (folder.equals(Library.SONGS)) loadSong(id);
        else showSet(id);
    }

    private void options(Library.Item item) {
        String dir = folder;
        List<String> choices = new ArrayList<>();
        choices.add("Renommer"); choices.add("Catégorie"); choices.add(item.favorite ? "Retirer des favoris" : "Favori"); choices.add("Supprimer");
        if (dir.equals(Library.SONGS)) choices.add("Modifier");
        new AlertDialog.Builder(this).setTitle(item.name).setItems(choices.toArray(new String[0]), (d, w) -> {
            Properties p = lib.meta(dir, item.id);
            if (w == 0) prompt("Nom", item.name, false, v -> { p.setProperty("name", v); saveMeta(dir, item.id, p); });
            else if (w == 1) prompt("Catégorie puis mots-clés (ex. Salegy rapide)", item.tags, false, v -> { p.setProperty("tags", v); saveMeta(dir, item.id, p); });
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
        Ui.Pad lock = pad(s.lockTempo ? "Tempo verrouillé" : "Tempo libre", null);
        lock.setOnClickListener(x -> { s.lockTempo = !s.lockTempo; lock.text(s.lockTempo ? "Tempo verrouillé" : "Tempo libre"); });
        cell(fixed(f, 48), lock, 1);
        cell(fixed(f, 48), pad("Associer le rythme et le kit actuels", x -> { s.style = styleId; s.kit = kitId; s.map = mapId; say("Associés"); }), 1);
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
        LinearLayout root = screen();
        display = null; tempoPad = null; playPad = null;
        java.util.Arrays.fill(pads, null);
        java.util.Arrays.fill(faders, null);
        Properties p = lib.props(lib.data(Library.SETS, setId));
        List<String> ids = new ArrayList<>();
        for (String s : p.getProperty("songs", "").split(",")) if (!s.isEmpty() && lib.data(Library.SONGS, s).exists()) ids.add(s);
        LinearLayout top = fixed(root, 50);
        cell(top, pad("Retour", x -> showNav()), 1);
        cell(top, primary("Ajouter une chanson", x -> {
            List<Library.Item> all = lib.list(Library.SONGS, "");
            String[] names = new String[all.size()];
            for (int i = 0; i < names.length; i++) names[i] = all.get(i).name;
            new AlertDialog.Builder(this).setTitle("Chanson").setItems(names, (d, w) -> { ids.add(all.get(w).id); saveSet(setId, ids); }).show();
        }), 2);
        LinearLayout list = column();
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        for (int i = 0; i < ids.size(); i++) {
            int n = i;
            LinearLayout line = fixed(list, 56);
            cell(line, pad((i + 1) + ". " + lib.meta(Library.SONGS, ids.get(i)).getProperty("name", "?"), x -> loadSong(ids.get(n))).left(), 5);
            cell(line, pad("Monter", x -> { if (n > 0) { ids.add(n - 1, ids.remove(n)); saveSet(setId, ids); } }).size(12), 1.3f);
            cell(line, pad("Retirer", x -> { ids.remove(n); saveSet(setId, ids); }).size(12), 1.3f);
        }
        finishScreen(root);
    }

    private void saveSet(String setId, List<String> ids) {
        Properties p = new Properties();
        p.setProperty("songs", String.join(",", ids));
        try { lib.write(lib.data(Library.SETS, setId), p); } catch (Exception e) { error("Setlist non enregistrée", e); }
        showSet(setId);
    }

    // ---------- Réglages ----------

    private void settingsTab(LinearLayout root) {
        section(root, "JEU");
        flag(root, "Auto-Fill", "autoFill", engine.autoFill, v -> engine.autoFill = v);
        choice(root, "Décompte", "countIn", new String[]{"Aucun", "1 mesure", "2 mesures"}, engine.countInBars, v -> engine.countInBars = v);
        flag(root, "Crash à l'arrêt", "crash", engine.crashOnBreak, v -> engine.crashOnBreak = v);
        section(root, "SON");
        choice(root, "Résonance", "tail", new String[]{"Longue", "Normale", "Courte"}, engine.tail, v -> engine.tail = v);
        choice(root, "Vélocité", "dynamics", new String[]{"Égale", "Normale", "Accentuée"}, engine.dynamics, v -> engine.dynamics = v);
        choice(root, "Tampon audio", "buffer", new String[]{"Minimal", "Court", "Moyen", "Grand", "Très grand"}, prefs.getInt("buffer", 2), v -> { stopAudio(); startAudio(); });
        flag(root, "Utiliser le mapping", "mapping", mapEnabled, v -> { mapEnabled = v; applyMap(); });
        section(root, "MÉTRONOME");
        flag(root, "Clic", "click", engine.click, v -> engine.click = v);
        flag(root, "Clic à gauche, batterie à droite", "split", engine.splitClick, v -> engine.splitClick = v);
        LinearLayout vol = fixed(root, 90);
        cell(vol, new Ui.Knob(this, "VOLUME DU CLIC", 0, 100, Math.round(engine.clickVolume * 100),
            v -> { engine.clickVolume = v / 100f; prefs.edit().putInt("clickVol", v).apply(); }), 1);
        section(root, "PÉDALIER : toucher une action, puis la pédale");
        LinearLayout line = null;
        for (int i = 0; i < ACTIONS.length; i++) {
            int a = i;
            if (i % 3 == 0) line = fixed(root, 46);
            cell(line, pad(ACTIONS[i], x -> { learning = a; say("Appuyez sur la pédale pour " + ACTIONS[a]); }).size(14), 1);
        }
        cell(fixed(root, 48), pad("Connecter Bluetooth MIDI", x -> bluetooth()), 1);
        section(root, "SAUVEGARDE");
        LinearLayout tools = fixed(root, 48);
        cell(tools, pad("Exporter tout", x -> {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/zip");
            i.putExtra(Intent.EXTRA_TITLE, "DrumOMB-sauvegarde.zip");
            launch(i, SAVE_PACK);
        }), 1);
        cell(tools, pad("Restaurer", x -> pick(PICK_PACK, false)), 1);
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
                showNav();
                if (code == PICK_STYLES && !added.isEmpty()) prompt("Catégorie (ex. Salegy, Rock, Slow)", "", false, v -> {
                    for (String id : added) {
                        Properties p = lib.meta(Library.STYLES, id);
                        p.setProperty("tags", v.trim());
                        saveMeta(Library.STYLES, id, p);
                    }
                });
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

    private LinearLayout screen() {
        display = null; tempoKnob = null; playPad = null; tempoPad = null;
        java.util.Arrays.fill(faders, null);
        LinearLayout l = column();
        l.setBackground(new Ui.Backdrop());
        l.setPadding(dp(6), dp(6), dp(6), dp(6));
        return l;
    }

    private void finishScreen(LinearLayout root) { setContentView(root); immersive(); update(); }

    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout row(LinearLayout parent) { LinearLayout l = new LinearLayout(this); parent.addView(l); return l; }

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

    private Ui.Pad pad(String text, View.OnClickListener l) {
        Ui.Pad p = new Ui.Pad(this, text);
        p.setOnClickListener(l);
        return p;
    }

    private Ui.Pad primary(String text, View.OnClickListener l) { return pad(text, l).colors(Ui.SKY, Ui.WHITE); }

    private Ui.Pad toggle(String text, boolean initial, Flag apply) {
        boolean[] on = {initial};
        Ui.Pad b = pad(text, null).led(initial ? Ui.GREEN : Ui.LINE);
        b.setOnClickListener(x -> { on[0] = !on[0]; b.led(on[0] ? Ui.GREEN : Ui.LINE); apply.accept(on[0]); });
        return b;
    }

    private TextView text(LinearLayout parent, String s, int size) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(Ui.INK);
        parent.addView(t);
        return t;
    }

    private TextView label(LinearLayout parent, String s, int size, int color) {
        TextView t = text(parent, s, size);
        t.setTextColor(color);
        return t;
    }

    private void section(LinearLayout root, String name) { label(root, name, 13, Ui.DEEP).setPadding(dp(8), dp(12), 0, dp(2)); }

    private void flag(LinearLayout root, String label, String key, boolean initial, Flag apply) {
        boolean[] on = {initial};
        Ui.Pad b = pad(label, null).left().size(15);
        b.sub(initial ? "Activé" : "Désactivé");
        b.colors(initial ? Ui.SKY : Ui.WHITE, initial ? Ui.WHITE : Ui.INK);
        b.setOnClickListener(x -> {
            on[0] = !on[0];
            prefs.edit().putBoolean(key, on[0]).apply();
            apply.accept(on[0]);
            b.sub(on[0] ? "Activé" : "Désactivé").colors(on[0] ? Ui.SKY : Ui.WHITE, on[0] ? Ui.WHITE : Ui.INK);
        });
        cell(fixed(root, 52), b, 1);
    }

    /** Pour "Tampon audio" les valeurs sont 1, 2, 4, 6, 8 ; sinon l'index. */
    private void choice(LinearLayout root, String label, String key, String[] names, int current, Int apply) {
        int[] values = key.equals("buffer") ? new int[]{1, 2, 4, 6, 8} : new int[]{0, 1, 2};
        int[] index = {0};
        for (int i = 0; i < values.length; i++) if (values[i] == current) index[0] = i;
        Ui.Pad b = pad(label, null).left().size(15);
        b.sub(names[index[0]]);
        b.setOnClickListener(x -> {
            index[0] = (index[0] + 1) % names.length;
            prefs.edit().putInt(key, values[index[0]]).apply();
            b.sub(names[index[0]]);
            apply.accept(values[index[0]]);
        });
        cell(fixed(root, 52), b, 1);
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
