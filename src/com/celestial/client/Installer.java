package com.celestial.client;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Descarga los archivos oficiales de una version de Minecraft y verifica cada uno con SHA-1. */
final class Installer {
    static final String MANIFEST_URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    static final String ASSETS_URL = "https://resources.download.minecraft.net/";

    static final class Entry {
        String id, type, url, sha1;
    }

    static final class Item {
        final String url, sha1;
        final long size;
        final File file;

        Item(String url, String sha1, long size, File file) {
            this.url = url;
            this.sha1 = sha1;
            this.size = size;
            this.file = file;
        }
    }

    static final class Plan {
        String id;
        int javaVersion;
        long totalBytes;
        final List<Item> items = new ArrayList<Item>();
    }

    interface Progress {
        void update(int done, int total);
        boolean cancelled();
    }

    private final File root;
    private final String assetsUrl;

    Installer(File root) {
        this(root, ASSETS_URL);
    }

    Installer(File root, String assetsUrl) {
        this.root = root;
        this.assetsUrl = assetsUrl;
    }

    static List<Entry> parseManifest(String json) throws JSONException {
        JSONArray versions = new JSONObject(json).getJSONArray("versions");
        List<Entry> out = new ArrayList<Entry>();
        for (int i = 0; i < versions.length(); i++) {
            JSONObject v = versions.getJSONObject(i);
            Entry e = new Entry();
            e.id = v.getString("id");
            e.type = v.getString("type");
            e.url = v.getString("url");
            e.sha1 = v.optString("sha1");
            out.add(e);
        }
        return out;
    }

    /** Lee el JSON de la version y el indice de recursos, y arma la lista de archivos. */
    Plan plan(Entry entry) throws IOException, JSONException {
        File folder = inside(new File(root, "versions"), entry.id);
        File versionFile = new File(folder, entry.id + ".json");
        fetch(new Item(entry.url, entry.sha1, -1, versionFile));
        JSONObject version = new JSONObject(read(versionFile));

        Map<String, Item> items = new LinkedHashMap<String, Item>();
        Plan plan = new Plan();
        plan.id = entry.id;
        JSONObject java = version.optJSONObject("javaVersion");
        plan.javaVersion = java == null ? 8 : java.getInt("majorVersion");

        add(items, version.getJSONObject("downloads").getJSONObject("client"), new File(folder, entry.id + ".jar"));

        JSONArray libraries = version.getJSONArray("libraries");
        for (int i = 0; i < libraries.length(); i++) {
            JSONObject library = libraries.getJSONObject(i);
            // Las bibliotecas nativas de PC no sirven en Android: el motor pondra las suyas.
            if (library.optString("name").contains(":natives-")) continue;
            if (!allowed(library.optJSONArray("rules"))) continue;
            JSONObject downloads = library.optJSONObject("downloads");
            JSONObject artifact = downloads == null ? null : downloads.optJSONObject("artifact");
            if (artifact == null) continue;
            add(items, artifact, inside(new File(root, "libraries"), artifact.getString("path")));
        }

        JSONObject index = version.getJSONObject("assetIndex");
        File indexFile = inside(new File(root, "assets/indexes"), index.getString("id") + ".json");
        fetch(new Item(index.getString("url"), index.getString("sha1"), index.optLong("size", -1), indexFile));
        JSONObject objects = new JSONObject(read(indexFile)).getJSONObject("objects");
        JSONArray names = objects.names();
        for (int i = 0; names != null && i < names.length(); i++) {
            JSONObject object = objects.getJSONObject(names.getString(i));
            String hash = object.getString("hash");
            if (!hash.matches("[0-9a-f]{40}")) throw new IOException("Indice de recursos no válido");
            String path = hash.substring(0, 2) + "/" + hash;
            items.put("asset:" + hash, new Item(assetsUrl + path, hash, object.optLong("size"),
                    new File(root, "assets/objects/" + path)));
        }

        plan.items.addAll(items.values());
        for (Item item : plan.items) plan.totalBytes += Math.max(0, item.size);
        return plan;
    }

    /** Bytes que faltan por descargar (lo que ya existe con el mismo tamano no cuenta). */
    static long pendingBytes(Plan plan) {
        long total = 0;
        for (Item item : plan.items) {
            if (!item.file.isFile() || item.file.length() != item.size) total += Math.max(0, item.size);
        }
        return total;
    }

    void install(final Plan plan, final Progress progress) throws IOException, InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Future<Void>> futures = new ArrayList<Future<Void>>();
            final int[] done = {0};
            for (final Item item : plan.items) {
                futures.add(pool.submit(new java.util.concurrent.Callable<Void>() {
                    @Override public Void call() throws IOException {
                        if (progress.cancelled()) return null;
                        fetch(item);
                        synchronized (done) { progress.update(++done[0], plan.items.size()); }
                        return null;
                    }
                }));
            }
            for (Future<Void> future : futures) {
                try {
                    future.get();
                } catch (ExecutionException e) {
                    throw new IOException(e.getCause().getMessage(), e.getCause());
                }
            }
            if (progress.cancelled()) throw new InterruptedException("Descarga cancelada");
            write(marker(plan.id), "ok");
        } finally {
            pool.shutdownNow();
        }
    }

    boolean isInstalled(String id) {
        return marker(id).isFile();
    }

    /** Borra la carpeta de la version; bibliotecas y recursos se comparten y se conservan. */
    void delete(String id) throws IOException {
        File folder = inside(new File(root, "versions"), id);
        File[] files = folder.listFiles();
        for (int i = 0; files != null && i < files.length; i++) {
            if (!files[i].delete()) throw new IOException("No se pudo borrar " + files[i].getName());
        }
        if (folder.exists() && !folder.delete()) throw new IOException("No se pudo borrar la carpeta");
    }

    private File marker(String id) {
        return new File(root, "versions/" + id + "/completo");
    }

    static boolean allowed(JSONArray rules) throws JSONException {
        if (rules == null) return true;
        boolean result = false;
        for (int i = 0; i < rules.length(); i++) {
            JSONObject rule = rules.getJSONObject(i);
            JSONObject os = rule.optJSONObject("os");
            // Android se trata como Linux. Las reglas por "features" no aplican a las bibliotecas.
            if (os != null && os.has("name") && !"linux".equals(os.getString("name"))) continue;
            result = "allow".equals(rule.getString("action"));
        }
        return result;
    }

    private static void add(Map<String, Item> items, JSONObject download, File file) throws JSONException {
        items.put(file.getPath(), new Item(download.getString("url"), download.getString("sha1"),
                download.optLong("size", -1), file));
    }

    /** Impide que un nombre con ".." escriba fuera de la carpeta del juego. */
    private static File inside(File base, String relative) throws IOException {
        File file = new File(base, relative);
        if (!file.getCanonicalPath().startsWith(base.getCanonicalPath() + File.separator)) {
            throw new IOException("Ruta no permitida: " + relative);
        }
        return file;
    }

    /** Descarga a un archivo temporal y solo lo acepta si el SHA-1 coincide. */
    static void fetch(Item item) throws IOException {
        boolean verify = item.sha1.length() > 0;
        if (verify && item.file.isFile() && item.sha1.equals(sha1(item.file))) return;
        File parent = item.file.getParentFile();
        if (!parent.isDirectory() && !parent.mkdirs() && !parent.isDirectory()) {
            throw new IOException("No se pudo crear la carpeta " + parent.getName());
        }
        File temp = new File(item.file.getPath() + ".parte");
        IOException last = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            HttpURLConnection c = (HttpURLConnection) new URL(item.url).openConnection();
            c.setRequestProperty("User-Agent", Modrinth.USER_AGENT);
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            try {
                if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
                InputStream in = c.getInputStream();
                OutputStream out = new FileOutputStream(temp);
                try {
                    byte[] buffer = new byte[16384];
                    for (int n; (n = in.read(buffer)) != -1; ) out.write(buffer, 0, n);
                } finally {
                    out.close();
                    in.close();
                }
                if (verify && !item.sha1.equals(sha1(temp))) throw new IOException("archivo dañado (SHA-1)");
                if (item.file.exists() && !item.file.delete()) throw new IOException("no se pudo reemplazar");
                if (!temp.renameTo(item.file)) throw new IOException("no se pudo guardar");
                return;
            } catch (IOException e) {
                last = e;
                temp.delete();
            } finally {
                c.disconnect();
            }
        }
        throw new IOException("Falló " + item.file.getName() + ": " + last.getMessage());
    }

    static String sha1(File file) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            InputStream in = new FileInputStream(file);
            try {
                byte[] buffer = new byte[16384];
                for (int n; (n = in.read(buffer)) != -1; ) digest.update(buffer, 0, n);
            } finally {
                in.close();
            }
            StringBuilder hex = new StringBuilder();
            for (byte b : digest.digest()) {
                hex.append(Character.forDigit((b >> 4) & 15, 16)).append(Character.forDigit(b & 15, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }

    private static String read(File file) throws IOException {
        InputStream in = new FileInputStream(file);
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[16384];
            for (int n; (n = in.read(buffer)) != -1; ) bytes.write(buffer, 0, n);
            return bytes.toString("UTF-8");
        } finally {
            in.close();
        }
    }

    private static void write(File file, String content) throws IOException {
        OutputStream out = new FileOutputStream(file);
        try {
            out.write(content.getBytes("UTF-8"));
        } finally {
            out.close();
        }
    }
}
