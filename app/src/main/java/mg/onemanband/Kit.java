package mg.onemanband;

/**
 * Familles de mixage. Ce n'est PAS une limite d'instruments : chaque frappe garde sa note MIDI (0..127)
 * et joue son propre son ; la famille ne sert qu'au volume, au pan et au mute.
 */
public final class Kit {
    public static final int CHANNELS = 16;
    public static final String[] NAMES = {"Kick","Snare","Rim/Clap","HH fermé","HH ouvert","Tom bas","Tom haut","Crash","Ride",
        "Tamb./Shaker","Cloches","Congas/Bongos","Timbales","Bois/Claves","Autres perc","Spéciaux"};
    private static final int[] DEFAULT_NOTE = {36, 38, 39, 42, 46, 43, 48, 49, 51, 54, 56, 63, 65, 75, 58, 31};

    public static int noteFor(int channel) { return channel >= 0 && channel < CHANNELS ? DEFAULT_NOTE[channel] : 56; }

    /** Note GM/XG vers famille. -1 si la note est hors MIDI. */
    public static int channelFor(int note) {
        if (note < 0 || note > 127) return -1;
        switch (note) {
            case 35: case 36: return 0;
            case 38: case 40: return 1;
            case 37: case 39: return 2;
            case 42: case 44: return 3;
            case 46: return 4;
            case 41: case 43: case 45: return 5;
            case 47: case 48: case 50: return 6;
            case 49: case 52: case 55: case 57: return 7;
            case 51: case 53: case 59: return 8;
            case 54: case 69: case 70: case 82: return 9;
            case 56: case 67: case 68: case 80: case 81: case 83: return 10;
            case 60: case 61: case 62: case 63: case 64: return 11;
            case 65: case 66: return 12;
            case 73: case 74: case 75: case 76: case 77: return 13;
            default: return note >= 35 && note <= 87 ? 14 : 15;
        }
    }

    private static final String[] GM = {"Grosse caisse 2","Grosse caisse","Rimshot","Caisse claire","Clap","Caisse claire 2","Tom basse 2",
        "HH fermé","Tom basse","HH pédale","Tom grave","HH ouvert","Tom médium grave","Tom médium","Crash","Tom aigu","Ride","China","Cloche de ride",
        "Tambourin","Splash","Cowbell","Crash 2","Vibraslap","Ride 2","Bongo aigu","Bongo grave","Conga étouffée","Conga aiguë","Conga grave",
        "Timbale aiguë","Timbale grave","Agogo aigu","Agogo grave","Cabasa","Maracas","Sifflet court","Sifflet long","Guiro court","Guiro long",
        "Claves","Wood-block aigu","Wood-block grave","Cuica étouffée","Cuica","Triangle étouffé","Triangle","Shaker"};

    public static String noteName(int note) { return note >= 35 && note < 35 + GM.length ? GM[note - 35] : "Note " + note; }
}
