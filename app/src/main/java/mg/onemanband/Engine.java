package mg.onemanband;

/** Séquenceur et mixage stéréo. Le temps est compté en échantillons. */
public final class Engine {
    private static final int VOICES = 96;
    private final int rate;
    private final float[][] voice = new float[VOICES][];
    private final int[] voicePos = new int[VOICES], voiceCh = new int[VOICES];
    private final float[] voiceGain = new float[VOICES], voiceEnv = new float[VOICES];
    private final int[] voiceNote = new int[VOICES];
    private final boolean[] released = new boolean[VOICES];
    private final float[] level = new float[Kit.CHANNELS];
    private float limit = 1, peak;
    /** Résonance des sons hors cymbales : 0 longue, 1 normale, 2 courte. */
    public int tail = 1;
    /** Son du métronome : -1 = bip, sinon note de batterie du kit. */
    public int clickNote = -1;
    private int nextVoice;
    private SoundBank bank;

    private Style style = Style.demo();
    private boolean playing, ending;
    private int section = Style.MAIN, main = 0, pending = -1, pos, countTick = -1;
    private double untilNext;
    private int countBars, bars;
    public int bpm = 100, countInBars = 1, dynamics = 1;
    public float master = 1;
    public boolean autoFill = true, click = false, splitClick = false, crashOnBreak = true;
    public float clickVolume = .7f;
    public final boolean[] mute = new boolean[Kit.CHANNELS], solo = new boolean[Kit.CHANNELS];
    public final float[] volume = new float[Kit.CHANNELS], pan = new float[Kit.CHANNELS];

    private Song song;
    private final java.util.HashSet<Integer> skip = new java.util.HashSet<>();
    private int step, barsDone;
    private boolean held;

    public Engine(int rate) {
        this.rate = rate;
        bank = new SoundBank(rate);
        resetMix();
    }

    /** Ajoute une note à un instant ; crée la section si besoin. */
    public synchronized void addNote(int sec, int tick, int note) {
        if (style.sections[sec] == null) style.sections[sec] = new Pattern(Pattern.PPQ * 4, 1);
        style.sections[sec].add(tick, Kit.channelFor(note), 100, note);
    }

    public synchronized void resetMix() {
        for (int c = 0; c < Kit.CHANNELS; c++) { volume[c] = 1; pan[c] = 0; mute[c] = false; solo[c] = false; }
    }

    public synchronized void setBank(SoundBank b) {
        for (int i = 0; i < VOICES; i++) voice[i] = null;
        bank = b;
    }

    public synchronized SoundBank bank() { return bank; }

    /** null = mode libre. */
    public synchronized void setSong(Song s) {
        stop();
        song = s != null && !s.steps.isEmpty() ? s : null;
        step = 0; barsDone = 0; held = false;
    }

    public synchronized Style style() { return style; }

    public synchronized void setStyle(Style s) {
        playing = false; ending = false; pending = -1; song = null;
        style = s; bpm = s.bpm; main = 0; section = Style.MAIN;
    }

    public synchronized boolean available(int i) { return usable(i); }

    /** Fait entendre le son du métronome. */
    public synchronized void testClick() { trigger(Kit.CHANNELS, 110, 0); }

    public synchronized Pattern pattern(int i) { return style.sections[i]; }

    public synchronized void setPattern(int i, Pattern p) { style.sections[i] = p; skip.clear(); }

    /** Frappe jouée tout de suite (pad du studio). */
    public synchronized void audition(int note, int velocity) { trigger(Kit.channelFor(note), velocity, note); }

    private double perTick() { return rate * 60.0 / (Math.max(30, Math.min(300, bpm)) * (double) Pattern.PPQ); }

    /**
     * Enregistre dans la section en boucle une frappe jouée maintenant.
     * latency = retard (secondes) entre le calcul du son et l'oreille. Renvoie le tick, ou -1 si ignorée.
     */
    public synchronized int record(int note, int velocity, int grid, double latency) {
        Pattern p = style.sections[section];
        int ch = Kit.channelFor(note);
        if (!playing || p == null || ch < 0) return -1;
        double late = latency * rate / perTick();
        double heard = (countTick >= 0 ? countTick - p.barTicks * countBars : pos) - untilNext / perTick() - late;
        // Pendant le décompte, seule une frappe juste avant le premier temps compte.
        if (countTick >= 0 && heard < -Math.max(Pattern.STEP, grid) / 2.0) return -1;
        if (heard < 0 && (countTick >= 0 || bars == 0)) heard = 0;
        int step = Math.max(1, grid);
        int q = Math.floorMod((int) Math.round(heard / step) * step, p.length);
        p.add(q, ch, velocity, note);
        // Recalée juste devant la tête de lecture : ne pas la rejouer aussitôt.
        int ahead = countTick >= 0 ? q : Math.floorMod(q - pos, p.length);
        if (ahead <= step + late + 1) skip.add(q * 128 + note);
        return q;
    }

    /** Position de lecture entre 0 et 1, -1 à l'arrêt ou pendant le décompte. */
    public synchronized float progress() {
        Pattern p = style.sections[section];
        return !playing || p == null || countTick >= 0 ? -1 : Math.floorMod(pos - 1, p.length) / (float) p.length;
    }

    /** Bascule une case ; crée la section si elle manque. */
    public synchronized void toggle(int sec, int tick, int ch) {
        if (style.sections[sec] == null) style.sections[sec] = new Pattern(Pattern.PPQ * 4, 1);
        style.sections[sec].toggle(tick, ch);
    }

    /** Studio : une boucle vide peut tourner. */
    public boolean allowEmpty;

    private boolean usable(int i) { return style.sections[i] != null && (allowEmpty || !style.sections[i].isEmpty()); }

    public synchronized boolean start(boolean withIntro) {
        if (song != null) {
            if (step >= song.steps.size()) step = 0;
            int sec = song.steps.get(step)[0];
            if (!usable(sec)) return false;
            section = sec; held = false; barsDone = 0;
            if (sec >= Style.MAIN && sec < Style.FILL) main = sec - Style.MAIN;
        } else {
            if (!usable(Style.MAIN + main)) return false;
            section = withIntro && usable(Style.INTRO) ? Style.INTRO : Style.MAIN + main;
        }
        pos = 0; pending = -1; ending = false; untilNext = 0;
        countBars = countInBars;
        countTick = countBars > 0 ? 0 : -1;
        bars = 0;
        skip.clear();
        playing = true;
        return true;
    }

    /** Arrêt des frappes ; les sons en cours finissent de résonner. */
    public synchronized void stop() { playing = false; ending = false; pending = -1; }

    /**
     * Reprise en cas d'erreur : coupe, redonne le décompte (au moins 1 mesure) et relance la section
     * depuis le début. Pendant le décompte on peut encore choisir une autre variation.
     */
    public synchronized boolean restart() {
        if (!playing) return false;
        int sec = song != null ? song.steps.get(step)[0] : section == Style.INTRO ? Style.INTRO : Style.MAIN + main;
        if (!usable(sec)) return false;
        section = sec; pos = 0; pending = -1; ending = false; held = false; barsDone = 0; bars = 0;
        countBars = Math.max(1, countInBars);
        countTick = 0;
        untilNext = 0;
        return true;
    }

    /** Fill immédiat puis passage à la variation v, même si l'auto-fill est coupé. */
    public synchronized boolean fillTo(int v) {
        if (v < 0 || v > 3 || !playing || countTick >= 0 || section == Style.ENDING || !usable(Style.MAIN + v) || !usable(Style.FILL + v)) return false;
        if (song != null) held = true;
        main = v;
        startFill(v);
        return true;
    }

    public synchronized int bar() { return bars + 1; }

    public synchronized void breakNow() {
        if (!playing) return;
        stop();
        if (crashOnBreak) trigger(7, 110, Kit.noteFor(7));
    }

    public synchronized boolean selectMain(int v) {
        if (v < 0 || v > 3 || !usable(Style.MAIN + v)) return false;
        if (!playing) { main = v; section = Style.MAIN + v; return true; }
        if (countTick >= 0) { main = v; section = Style.MAIN + v; pending = -1; held = song != null; return true; }
        if (song != null) held = true;
        if (v == main && section == Style.MAIN + v) { pending = -1; return true; }
        main = v;
        if (autoFill && countTick < 0 && section >= Style.MAIN && section < Style.ENDING && usable(Style.FILL + v)) startFill(v);
        else pending = Style.MAIN + v;
        return true;
    }

    /** Force n'importe quelle section à la mesure suivante. */
    public synchronized boolean force(int sec) {
        if (sec < 0 || sec >= Style.COUNT || !usable(sec)) return false;
        if (sec >= Style.MAIN && sec < Style.FILL) return selectMain(sec - Style.MAIN);
        if (!playing) return false;
        if (song != null) held = true;
        if (sec == Style.ENDING) end(); else pending = sec;
        return true;
    }

    public synchronized boolean fill() {
        if (!playing || countTick >= 0 || section == Style.ENDING || !usable(Style.FILL + main)) return false;
        startFill(main);
        return true;
    }

    private void startFill(int v) {
        pos %= style.sections[section].barTicks;
        section = Style.FILL + v;
        pos %= style.sections[section].length;
        pending = -1;
    }

    public synchronized void end() {
        if (!playing) return;
        if (usable(Style.ENDING) && countTick < 0) ending = true; else stop();
    }

    /** Étape précédente (-1) ou suivante (+1) de la chanson. */
    public synchronized boolean move(int delta) {
        if (song == null) return selectMain((main + delta + 4) % 4);
        int to = step + delta;
        if (to < 0 || to >= song.steps.size() || !usable(song.steps.get(to)[0])) return false;
        step = to; held = false;
        if (playing && countTick >= 0) enter(song.steps.get(to)[0]);
        else if (playing) pending = song.steps.get(to)[0];
        barsDone = 0;
        return true;
    }

    /** Décale la phase ; positif = retarde. */
    public synchronized void nudge(int millis) { if (playing) untilNext += rate * millis / 1000.0; }

    public synchronized String status() {
        String where = "";
        if (song != null) {
            int[] now = song.steps.get(Math.min(step, song.steps.size() - 1));
            where = "  |  étape " + (step + 1) + "/" + song.steps.size() + (held ? " (retenue)" : " mesure " + (barsDone + 1) + "/" + now[1]);
            if (step + 1 < song.steps.size()) where += "  puis " + Style.NAMES[song.steps.get(step + 1)[0]];
        }
        if (!playing) return "Arrêté - " + (song != null ? song.name : Style.NAMES[Style.MAIN + main]) + where;
        if (countTick >= 0) return "Décompte..." + where;
        String next = ending ? "  >  Ending" : pending >= 0 ? "  >  " + Style.NAMES[pending]
            : section >= Style.FILL && section < Style.ENDING ? "  >  " + Style.NAMES[Style.MAIN + main] : "";
        return Style.NAMES[section] + next + where;
    }

    /** Section jouée, -1 à l'arrêt ou pendant le décompte. */
    public synchronized int current() { return playing && countTick < 0 ? section : -1; }

    /** Section attendue à la prochaine barre, -1 si aucune. */
    public synchronized int queued() {
        if (!playing) return -1;
        if (ending) return Style.ENDING;
        if (pending >= 0) return pending;
        return section >= Style.FILL && section < Style.ENDING ? Style.MAIN + main : -1;
    }

    public synchronized int beats() {
        Pattern p = style.sections[section];
        return p == null ? 4 : Math.max(1, p.barTicks / Pattern.PPQ);
    }

    /** Temps en cours dans la mesure, -1 à l'arrêt. */
    public synchronized int beat() {
        Pattern p = style.sections[section];
        if (!playing || p == null) return -1;
        int tick = Math.max(0, (countTick >= 0 ? countTick : pos) - 1);
        return tick % p.barTicks / Pattern.PPQ;
    }

    public synchronized boolean isPlaying() { return playing; }

    private void trigger(int ch, int velocity, int note) {
        if (ch == 3) for (int i = 0; i < VOICES; i++) if (voiceCh[i] == 4) released[i] = true;
        // Une nouvelle frappe coupe l'ancienne (en fondu) pour éviter l'empilement qui sature.
        if (ch < Kit.CHANNELS) {
            int keep = ch == 7 || ch == 8 ? 1 : 0, same = 0;
            for (int i = 0; i < VOICES; i++) if (voice[i] != null && voiceCh[i] == ch && voiceNote[i] == note && !released[i]) same++;
            for (int i = 0; i < VOICES && same > keep; i++)
                if (voice[i] != null && voiceCh[i] == ch && voiceNote[i] == note && !released[i]) { released[i] = true; same--; }
        }
        int slot = -1;
        for (int i = 0; i < VOICES && slot < 0; i++) if (voice[i] == null) slot = i;
        if (slot < 0) { slot = nextVoice; nextVoice = (nextVoice + 1) % VOICES; }
        voice[slot] = ch != Kit.CHANNELS ? bank.sound(ch, note, velocity)
            : clickNote < 0 ? bank.clickSound : bank.sound(Kit.channelFor(clickNote), clickNote, velocity);
        voicePos[slot] = 0; voiceCh[slot] = ch; voiceNote[slot] = note; released[slot] = false; voiceEnv[slot] = 1;
        float v = velocity / 127f;
        voiceGain[slot] = (ch == Kit.CHANNELS || dynamics == 1 ? v : dynamics == 0 ? .8f : (float) Math.pow(v, 1.8)) * .42f;
        if (ch < Kit.CHANNELS) level[ch] = Math.max(level[ch], Math.min(1, v * volume[ch]));
    }

    /** Copie puis fait retomber les niveaux d'affichage ; la dernière case est la sortie générale. */
    public synchronized void levels(float[] out) {
        for (int c = 0; c < Kit.CHANNELS; c++) { out[c] = level[c]; level[c] *= .87f; }
        out[Kit.CHANNELS] = Math.min(1, peak);
        peak *= .82f;
    }

    private boolean audible(int ch) {
        boolean anySolo = false;
        for (boolean b : solo) anySolo |= b;
        return !mute[ch] && (!anySolo || solo[ch]);
    }

    private void enter(int sec) {
        section = sec; pos = 0; pending = -1;
        if (sec >= Style.MAIN && sec < Style.FILL) main = sec - Style.MAIN;
    }

    /** Appelé à chaque barre de mesure. Renvoie faux quand le morceau est fini. */
    private boolean boundary(Pattern p) {
        if (section == Style.ENDING && !ending && song == null) return pos < p.length;
        if (ending) { enter(Style.ENDING); ending = false; return true; }
        if (pending >= 0) { enter(pending); barsDone = 0; return true; }
        if (song != null && !held) {
            barsDone++;
            int[] now = song.steps.get(step);
            if (barsDone >= now[1]) {
                if (++step >= song.steps.size()) { step = 0; barsDone = 0; return false; }
                barsDone = 0;
                int next = song.steps.get(step)[0];
                if (usable(next)) enter(next);
                return true;
            }
            // Fill manuel terminé : retour à la section de l'étape.
            if (section != now[0] && section >= Style.FILL && section < Style.ENDING) { enter(usable(now[0]) ? now[0] : Style.MAIN + main); return true; }
        } else if (section >= Style.FILL && section < Style.ENDING) {
            if (usable(Style.MAIN + main)) enter(Style.MAIN + main);
            return true;
        } else if (section == Style.INTRO && pos >= p.length && usable(Style.MAIN + main)) {
            enter(Style.MAIN + main);
            return true;
        }
        if (pos >= p.length) pos = 0;
        return true;
    }

    private void tick() {
        Pattern p = style.sections[section];
        if (p == null) { stop(); return; }
        if (countTick >= 0) {
            if (countTick < p.barTicks * countBars) {
                if (countTick % Pattern.PPQ == 0) trigger(Kit.CHANNELS, countTick % p.barTicks == 0 ? 127 : 80, 0);
                countTick++;
                return;
            }
            countTick = -1;
        }
        if (pos > 0 && (pos % p.barTicks == 0 || pos >= p.length)) {
            bars++;
            if (!boundary(p)) { stop(); return; }
            p = style.sections[section];
            if (p == null) { stop(); return; }
            if (pos >= p.length) pos = 0;
        }
        if (click && pos % Pattern.PPQ == 0) trigger(Kit.CHANNELS, pos % p.barTicks == 0 ? 110 : 70, 0);
        if (p.at(pos) != null) for (int[] h : p.at(pos)) if (audible(h[0]) && !skip.remove(pos * 128 + h[2])) trigger(h[0], h[1], h[2]);
        pos++;
    }

    /** out = stéréo entrelacée. */
    public synchronized void render(short[] out) {
        double perTick = perTick();
        for (int n = 0; n + 1 < out.length; n += 2) {
            if (playing) {
                while (playing && untilNext <= 0) { tick(); untilNext += perTick; }
                untilNext -= 1;
            }
            float left = 0, right = 0;
            int hold = tail == 0 ? Integer.MAX_VALUE : tail == 1 ? rate * 3 / 2 : rate * 2 / 5;
            for (int i = 0; i < VOICES; i++) {
                if (voice[i] == null) continue;
                int ch = voiceCh[i];
                if (released[i]) voiceEnv[i] -= 125f / rate;
                else if (voicePos[i] > hold && ch != 7 && ch != 8) voiceEnv[i] -= 8f / rate;
                if (voiceEnv[i] <= 0) { voice[i] = null; continue; }
                float x = voice[i][voicePos[i]] * voiceGain[i] * voiceEnv[i];
                if (ch == Kit.CHANNELS) {
                    x *= clickVolume;
                    left += x;
                    if (!splitClick) right += x;
                } else {
                    x *= volume[ch];
                    if (!splitClick) left += x * Math.min(1, 1 - pan[ch]);
                    right += x * (splitClick ? 1 : Math.min(1, 1 + pan[ch]));
                }
                if (++voicePos[i] >= voice[i].length) voice[i] = null;
            }
            left *= master; right *= master;
            // Limiteur : baisse le gain avant le plafond au lieu de déformer le son.
            float top = Math.max(Math.abs(left), Math.abs(right));
            if (top * limit > .95f) limit = .95f / top;
            else limit += (1 - limit) * .00015f;
            peak = Math.max(peak, top * limit);
            out[n] = (short) (left * limit * 32000);
            out[n + 1] = (short) (right * limit * 32000);
        }
    }
}
