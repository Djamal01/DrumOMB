package mg.onemanband;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/** Les sections d'un style : intro, 4 variations, 4 fills, ending. */
public final class Style {
    public static final int INTRO = 0, MAIN = 1, FILL = 5, ENDING = 9, COUNT = 10;
    public static final String[] NAMES = {"Intro","Var A","Var B","Var C","Var D","Fill A","Fill B","Fill C","Fill D","Ending"};
    public final Pattern[] sections = new Pattern[COUNT];
    public int bpm = 100;
    public String warning = "";

    public static Style demo() {
        Style s = new Style();
        int bar = Pattern.PPQ * 4;
        for (int i = 0; i < COUNT; i++) {
            Pattern p = new Pattern(bar, 1);
            for (int step = 0; step < 16; step++) {
                int t = step * Pattern.STEP;
                if (step % 2 == 0) p.add(t, i == MAIN + 2 ? 8 : 3, step % 4 == 0 ? 90 : 60);
                if (step == 0 || step == 8 || (i == MAIN + 1 && step == 10) || (i == MAIN + 3 && step % 4 == 0)) p.add(t, 0, 115);
                if (step == 4 || step == 12) p.add(t, 1, 105);
                if (i >= FILL && i < ENDING && step >= 12) p.add(t, step < 14 ? 6 : 5, 80 + step * 2);
            }
            if (i == INTRO || i == ENDING) p.add(0, 7, 110);
            s.sections[i] = p;
        }
        return s;
    }

    private static final int MAGIC = 0x44535431;

    /** Format interne : ne contient que la batterie. */
    public byte[] toBytes() throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(b);
        out.writeInt(MAGIC);
        out.writeInt(bpm);
        for (Pattern p : sections) {
            if (p == null) { out.writeInt(0); continue; }
            out.writeInt(p.barTicks);
            out.writeInt(p.length / p.barTicks);
            for (int t = 0; t < p.length; t++) if (p.at(t) != null) for (int[] h : p.at(t)) {
                out.writeInt(t); out.writeByte(h[0]); out.writeByte(h[1]); out.writeByte(h[2]);
            }
            out.writeInt(-1);
        }
        return b.toByteArray();
    }

    public static Style fromBytes(byte[] data) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
        if (in.readInt() != MAGIC) throw new IOException("Style illisible");
        Style s = new Style();
        s.bpm = Math.max(30, Math.min(300, in.readInt()));
        for (int i = 0; i < COUNT; i++) {
            int bar = in.readInt();
            if (bar == 0) continue;
            Pattern p = new Pattern(bar, in.readInt());
            for (int t; (t = in.readInt()) != -1; ) {
                in.readByte();
                int velocity = in.readByte(), note = in.readByte();
                p.add(t, Kit.channelFor(note), velocity, note);
            }
            s.sections[i] = p;
        }
        return s;
    }
}
