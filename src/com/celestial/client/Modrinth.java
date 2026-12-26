package com.celestial.client;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

/** Cliente minimo de la API oficial v2 de Modrinth. */
final class Modrinth {
    static final String BASE = "https://api.modrinth.com/v2";
    static final String USER_AGENT = "Celestial-Client/0.1.0 (Android)";

    static final class Project {
        String id, title, description;
        long downloads;
    }

    static final class Version {
        String name, number, fileName, fileUrl;
        final List<String> requiredProjects = new ArrayList<String>();
    }

    static String searchUrl(String query, String gameVersion, String loader) {
        JSONArray facets = new JSONArray();
        facets.put(new JSONArray().put("project_type:mod"));
        if (gameVersion.length() > 0) facets.put(new JSONArray().put("versions:" + gameVersion));
        facets.put(new JSONArray().put("categories:" + loader));
        return BASE + "/search?limit=30&query=" + encode(query) + "&facets=" + encode(facets.toString());
    }

    static String versionsUrl(String projectId, String gameVersion, String loader) {
        String url = BASE + "/project/" + encode(projectId) + "/version?loaders="
                + encode(new JSONArray().put(loader).toString());
        if (gameVersion.length() > 0) {
            url += "&game_versions=" + encode(new JSONArray().put(gameVersion).toString());
        }
        return url;
    }

    static List<Project> parseSearch(String json) throws JSONException {
        JSONArray hits = new JSONObject(json).getJSONArray("hits");
        List<Project> out = new ArrayList<Project>();
        for (int i = 0; i < hits.length(); i++) {
            JSONObject hit = hits.getJSONObject(i);
            Project p = new Project();
            p.id = hit.getString("project_id");
            p.title = hit.getString("title");
            p.description = hit.optString("description");
            p.downloads = hit.optLong("downloads");
            out.add(p);
        }
        return out;
    }

    static List<Version> parseVersions(String json) throws JSONException {
        JSONArray array = new JSONArray(json);
        List<Version> out = new ArrayList<Version>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.getJSONObject(i);
            JSONArray files = item.getJSONArray("files");
            if (files.length() == 0) continue;
            JSONObject file = files.getJSONObject(0);
            for (int f = 0; f < files.length(); f++) {
                if (files.getJSONObject(f).optBoolean("primary")) file = files.getJSONObject(f);
            }
            Version v = new Version();
            v.name = item.optString("name");
            v.number = item.optString("version_number");
            v.fileName = file.getString("filename");
            v.fileUrl = file.getString("url");
            JSONArray deps = item.optJSONArray("dependencies");
            for (int d = 0; deps != null && d < deps.length(); d++) {
                JSONObject dep = deps.getJSONObject(d);
                if ("required".equals(dep.optString("dependency_type")) && !dep.isNull("project_id")) {
                    v.requiredProjects.add(dep.getString("project_id"));
                }
            }
            out.add(v);
        }
        return out;
    }

    static String get(String address) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setRequestProperty("User-Agent", USER_AGENT);
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        try {
            int code = c.getResponseCode();
            if (code != 200) throw new IOException("Modrinth respondio HTTP " + code);
            InputStream in = c.getInputStream();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) != -1; ) bytes.write(buffer, 0, n);
            in.close();
            return bytes.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }

    private static String encode(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            throw new AssertionError(e);
        }
    }
}
