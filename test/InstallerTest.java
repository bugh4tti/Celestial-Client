package com.celestial.client;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.File;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;

/** Prueba la instalacion completa contra un servidor local que imita el formato de Mojang. */
public class InstallerTest {
    static final Map<String, byte[]> FILES = new HashMap<String, byte[]>();

    static void check(boolean condition, String what) {
        if (!condition) throw new AssertionError("Fallo: " + what);
    }

    static String sha(byte[] data) throws Exception {
        File f = File.createTempFile("sha", null);
        Files.write(f.toPath(), data);
        return Installer.sha1(f);
    }

    static String ref(String base, String path, byte[] data) throws Exception {
        FILES.put("/" + path, data);
        return "\"url\":\"" + base + path + "\",\"sha1\":\"" + sha(data) + "\",\"size\":" + data.length;
    }

    public static void main(String[] args) throws Exception {
        // Si una prueba falla, terminar el proceso en lugar de dejar vivo el servidor local.
        Thread.currentThread().setUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override public void uncaughtException(Thread t, Throwable e) { e.printStackTrace(); System.exit(1); }
        });
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", new HttpHandler() {
            @Override public void handle(HttpExchange x) throws IOException {
                byte[] data = FILES.get(x.getRequestURI().getPath());
                x.sendResponseHeaders(data == null ? 404 : 200, data == null ? -1 : data.length);
                if (data != null) x.getResponseBody().write(data);
                x.close();
            }
        });
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort() + "/";

        byte[] asset = "sonido".getBytes("UTF-8");
        String hash = sha(asset);
        FILES.put("/assets/" + hash.substring(0, 2) + "/" + hash, asset);
        byte[] index = ("{\"objects\":{\"a.ogg\":{\"hash\":\"" + hash + "\",\"size\":6}}}").getBytes("UTF-8");
        String client = ref(base, "client.jar", "juego".getBytes("UTF-8"));
        String lib = ref(base, "lib.jar", "biblioteca".getBytes("UTF-8"));
        String version = "{\"javaVersion\":{\"majorVersion\":21},\"downloads\":{\"client\":{" + client + "}},"
                + "\"libraries\":["
                + "{\"name\":\"a:b:1\",\"downloads\":{\"artifact\":{\"path\":\"a/b.jar\"," + lib + "}}},"
                + "{\"name\":\"a:w:1\",\"rules\":[{\"action\":\"allow\",\"os\":{\"name\":\"windows\"}}],"
                + "\"downloads\":{\"artifact\":{\"path\":\"a/w.jar\"," + lib + "}}},"
                + "{\"name\":\"a:n:1:natives-linux\",\"downloads\":{\"artifact\":{\"path\":\"a/n.jar\"," + lib + "}}}],"
                + "\"assetIndex\":{\"id\":\"17\"," + ref(base, "17.json", index) + "}}";
        byte[] versionBytes = version.getBytes("UTF-8");
        FILES.put("/v.json", versionBytes);
        Installer.Entry entry = Installer.parseManifest("{\"versions\":[{\"id\":\"1.0\",\"type\":\"release\","
                + "\"url\":\"" + base + "v.json\",\"sha1\":\"" + sha(versionBytes) + "\"}]}").get(0);

        File root = Files.createTempDirectory("mc").toFile();
        Installer installer = new Installer(root, base + "assets/", base + "fabric/");
        Installer.Plan plan = installer.plan(entry);
        check(plan.javaVersion == 21, "version de Java");
        check(plan.items.size() == 3, "archivos: cliente, biblioteca y recurso");
        check(Installer.pendingBytes(plan) == 5 + 10 + 6, "bytes pendientes");

        Installer.Progress progress = new Installer.Progress() {
            public void update(int done, int total) { }
            public boolean cancelled() { return false; }
        };
        installer.install(plan, progress);
        check(installer.isInstalled("1.0"), "instalada");
        check(new File(root, "libraries/a/b.jar").length() == 10, "biblioteca guardada");
        check(Installer.pendingBytes(plan) == 0, "nada pendiente");

        // Un archivo danado se repara; un servidor que entrega otra cosa se rechaza.
        File jar = new File(root, "versions/1.0/1.0.jar");
        Files.write(jar.toPath(), "xxxxx".getBytes("UTF-8"));
        installer.install(plan, progress);
        check(new String(Files.readAllBytes(jar.toPath()), "UTF-8").equals("juego"), "reparado");
        jar.delete();
        FILES.put("/client.jar", "falso".getBytes("UTF-8"));
        boolean rejected = false;
        try { installer.install(plan, progress); } catch (IOException e) { rejected = true; }
        check(rejected && !jar.exists(), "rechaza SHA-1 incorrecto");

        // Fabric: elige el loader estable y obtiene el SHA-1 del repositorio si el perfil no lo trae.
        FILES.put("/client.jar", "juego".getBytes("UTF-8"));
        byte[] loaderJar = "loader".getBytes("UTF-8");
        String mavenPath = "net/fabricmc/fabric-loader/0.2/fabric-loader-0.2.jar";
        FILES.put("/maven/" + mavenPath, loaderJar);
        FILES.put("/maven/" + mavenPath + ".sha1", sha(loaderJar).getBytes("UTF-8"));
        FILES.put("/fabric/1.0", ("[{\"loader\":{\"version\":\"0.3-beta\",\"stable\":false}},"
                + "{\"loader\":{\"version\":\"0.2\",\"stable\":true}}]").getBytes("UTF-8"));
        FILES.put("/fabric/1.0/0.2/profile/json", ("{\"libraries\":[{\"name\":\"net.fabricmc:fabric-loader:0.2\","
                + "\"url\":\"" + base + "maven/\"}]}").getBytes("UTF-8"));
        Installer.Plan fabric = installer.plan(entry);
        installer.addFabric(fabric);
        check(fabric.fabricId.equals("fabric-loader-0.2-1.0"), "loader estable");
        installer.install(fabric, progress);
        check(installer.hasFabric("1.0") && !installer.hasFabric("0"), "Fabric instalado");
        check(new File(root, "libraries/" + mavenPath).length() == 6, "biblioteca de Fabric");
        check(Installer.pendingBytes(fabric) == 0, "Fabric sin pendientes");

        installer.delete("1.0");
        check(!installer.hasFabric("1.0"), "borra tambien Fabric");
        check(!installer.isInstalled("1.0"), "borrada");
        boolean blocked = false;
        try { installer.delete("../fuera"); } catch (IOException e) { blocked = true; }
        check(blocked, "bloquea rutas fuera de la carpeta");

        server.stop(0);
        System.out.println("Pruebas de instalacion OK");
    }
}
