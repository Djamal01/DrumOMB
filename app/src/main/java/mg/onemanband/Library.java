package mg.onemanband;

import java.io.*;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** Fichiers locaux : un fichier de données et un fichier .meta (nom, tags, favori) par élément. */
public final class Library {
    public static final String STYLES = "styles", KITS = "kits", MAPS = "maps", SONGS = "songs", SETS = "sets";
    private static final String[] DIRS = {STYLES, KITS, MAPS, SONGS, SETS};
    private static final long MAX_FILE = 64_000_000L, MAX_IMPORT = 400_000_000L;
    private final File root;

    public static final class Item {
        public String id, name, tags;
        public boolean favorite;
        public Properties meta;
    }

    private final Map<String, List<Item>> cache = new HashMap<>();

    public Library(File root) {
        this.root = root;
        for (String d : DIRS) new File(root, d).mkdirs();
    }

    public static String newId() { return UUID.randomUUID().toString().replace("-", "").substring(0, 12); }

    public File data(String dir, String id) { return new File(new File(root, dir), id + ".dat"); }
    private File metaFile(String dir, String id) { return new File(new File(root, dir), id + ".meta"); }

    public Properties props(File f) {
        Properties p = new Properties();
        try (InputStream in = new FileInputStream(f)) { p.load(in); } catch (IOException | RuntimeException e) { p.clear(); }
        return p;
    }

    public void write(File f, byte[] bytes) throws IOException {
        File tmp = new File(f.getPath() + ".tmp");
        try (OutputStream out = new FileOutputStream(tmp)) { out.write(bytes); }
        if (!tmp.renameTo(f)) { f.delete(); if (!tmp.renameTo(f)) throw new IOException("Écriture impossible"); }
    }

    public void write(File f, Properties p) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        p.store(b, null);
        write(f, b.toByteArray());
    }

    public static byte[] readAll(InputStream in, long max) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        for (int n; (n = in.read(buf)) > 0; ) {
            if (out.size() + (long) n > max) throw new IOException("Fichier trop gros");
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    public byte[] read(String dir, String id) throws IOException {
        try (InputStream in = new FileInputStream(data(dir, id))) { return readAll(in, MAX_FILE); }
    }

    public Properties meta(String dir, String id) { return props(metaFile(dir, id)); }
    public void saveMeta(String dir, String id, Properties p) throws IOException { cache.remove(dir); write(metaFile(dir, id), p); }

    public String add(String dir, String name, byte[] bytes) throws IOException {
        String id = newId();
        write(data(dir, id), bytes);
        Properties p = new Properties();
        p.setProperty("name", name);
        saveMeta(dir, id, p);
        return id;
    }

    public void delete(String dir, String id) { cache.remove(dir); data(dir, id).delete(); metaFile(dir, id).delete(); }

    private List<Item> all(String dir) {
        List<Item> out = cache.get(dir);
        if (out != null) return out;
        out = new ArrayList<>();
        String[] files = new File(root, dir).list();
        if (files != null) for (String f : files) {
            if (!f.endsWith(".meta")) continue;
            Item i = new Item();
            i.id = f.substring(0, f.length() - 5);
            i.meta = meta(dir, i.id);
            i.name = i.meta.getProperty("name", i.id);
            i.tags = (i.meta.getProperty("genre", i.meta.getProperty("tags", "")) + " " + i.meta.getProperty("mood", "")).trim();
            i.favorite = "true".equals(i.meta.getProperty("favorite"));
            if (data(dir, i.id).exists()) out.add(i);
        }
        out.sort((a, b) -> a.favorite != b.favorite ? (a.favorite ? -1 : 1) : a.name.compareToIgnoreCase(b.name));
        cache.put(dir, out);
        return out;
    }

    /** Favoris d'abord, puis par nom. La recherche porte sur le nom et les étiquettes. */
    public List<Item> list(String dir, String query) {
        String q = query.toLowerCase(Locale.ROOT).trim();
        List<Item> out = new ArrayList<>();
        for (Item i : all(dir)) if ((i.name + " " + i.tags).toLowerCase(Locale.ROOT).contains(q)) out.add(i);
        return out;
    }

    public void clearCache() { cache.clear(); }

    public void exportZip(OutputStream target) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(target)) {
            zip.putNextEntry(new ZipEntry("ombpack-v1"));
            zip.closeEntry();
            for (String dir : DIRS) {
                File[] files = new File(root, dir).listFiles();
                if (files == null) continue;
                for (File f : files) {
                    if (f.getName().endsWith(".tmp")) continue;
                    zip.putNextEntry(new ZipEntry(dir + "/" + f.getName()));
                    try (InputStream in = new FileInputStream(f)) {
                        byte[] buf = new byte[16384];
                        for (int n; (n = in.read(buf)) > 0; ) zip.write(buf, 0, n);
                    }
                    zip.closeEntry();
                }
            }
        }
    }

    /** Tout est vérifié dans un dossier temporaire avant d'être installé. */
    public int importZip(InputStream source, boolean replace) throws IOException {
        File tmp = new File(root, "import-" + newId());
        List<String> names = new ArrayList<>();
        try (ZipInputStream zip = new ZipInputStream(source)) {
            boolean marker = false;
            long total = 0;
            for (ZipEntry e; (e = zip.getNextEntry()) != null; ) {
                String n = e.getName();
                if (n.equals("ombpack-v1")) { marker = true; continue; }
                if (!n.matches("(styles|kits|maps|songs|sets)/[A-Za-z0-9_-]{1,40}\\.(dat|meta)")) continue;
                byte[] bytes = readAll(zip, MAX_FILE);
                total += bytes.length;
                if (total > MAX_IMPORT || names.size() > 4000) throw new IOException("Archive trop grosse");
                File f = new File(tmp, n);
                f.getParentFile().mkdirs();
                write(f, bytes);
                names.add(n);
            }
            if (!marker) throw new IOException("Ce n'est pas une sauvegarde RAONA");
            int done = 0;
            Set<String> existing = new HashSet<>();
            for (String n : names) if (new File(root, n).exists()) existing.add(n);
            for (String n : names) {
                if (existing.contains(n) && !replace) continue;
                File to = new File(root, n);
                to.delete();
                if (!new File(tmp, n).renameTo(to)) throw new IOException("Installation impossible");
                if (n.endsWith(".dat")) done++;
            }
            cache.clear();
            return done;
        } finally {
            for (String n : names) new File(tmp, n).delete();
            for (String d : DIRS) new File(tmp, d).delete();
            tmp.delete();
        }
    }
}
