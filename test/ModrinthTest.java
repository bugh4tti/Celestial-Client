package com.celestial.client;

import java.util.List;

public class ModrinthTest {
    static void check(boolean condition, String what) {
        if (!condition) throw new AssertionError("Fallo: " + what);
    }

    public static void main(String[] args) throws Exception {
        String url = Modrinth.searchUrl("sodium extra", "1.21.1", "fabric");
        check(url.startsWith("https://api.modrinth.com/v2/search?"), "base");
        check(url.contains("query=sodium%20extra"), "consulta codificada");
        check(url.contains("versions%3A1.21.1"), "filtro de version");
        check(!Modrinth.searchUrl("", "", "fabric").contains("versions"), "sin version");
        check(Modrinth.versionsUrl("AAA", "1.21.1", "fabric").contains("game_versions="), "versiones");

        List<Modrinth.Project> projects = Modrinth.parseSearch(
                "{\"hits\":[{\"project_id\":\"AAA\",\"title\":\"Mod\",\"description\":\"d\",\"downloads\":5}]}");
        check(projects.size() == 1 && projects.get(0).id.equals("AAA"), "busqueda");

        List<Modrinth.Version> versions = Modrinth.parseVersions(
                "[{\"name\":\"n\",\"version_number\":\"1\",\"files\":["
                + "{\"filename\":\"src.jar\",\"url\":\"u1\",\"primary\":false},"
                + "{\"filename\":\"mod.jar\",\"url\":\"u2\",\"primary\":true}],"
                + "\"dependencies\":[{\"project_id\":\"BBB\",\"dependency_type\":\"required\"},"
                + "{\"project_id\":\"CCC\",\"dependency_type\":\"optional\"},"
                + "{\"project_id\":null,\"dependency_type\":\"required\"}]}]");
        check(versions.get(0).fileName.equals("mod.jar"), "archivo principal");
        check(versions.get(0).requiredProjects.size() == 1, "dependencias obligatorias");
        System.out.println("Pruebas OK");
    }
}
