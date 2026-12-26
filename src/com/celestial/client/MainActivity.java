package com.celestial.client;

import android.Manifest;
import android.app.Activity;
import android.app.DownloadManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int CYAN = Color.parseColor("#00D9FF");
    private static final int ICE = Color.parseColor("#70E5FF");
    private static final int NIGHT = Color.parseColor("#061629");
    private static final int PANEL = Color.parseColor("#0D2746");
    private static final String[] LOADERS = {"fabric", "forge", "neoforge", "quilt"};

    private final ExecutorService network = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    private View home, search, detail;
    private LinearLayout results, versions;
    private EditText queryField, versionField;
    private Spinner loaderField;
    private String gameVersion = "1.21.1";
    private String loader = "fabric";
    private int searchRequest, detailRequest;

    private interface Parser<T> { T parse(String json) throws Exception; }
    private interface Callback<T> { void done(T value, String error); }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        home = buildHome();
        setContentView(home);
    }

    @Override
    public void onBackPressed() {
        View current = ((ViewGroup) findViewById(android.R.id.content)).getChildAt(0);
        if (current == detail) setContentView(search);
        else if (current == search) setContentView(home);
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        network.shutdownNow();
        super.onDestroy();
    }

    private View buildHome() {
        LinearLayout page = column();
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo);
        page.addView(logo, new LinearLayout.LayoutParams(dp(132), dp(132)));
        TextView title = text("CELESTIAL CLIENT", 28, Color.WHITE);
        title.setGravity(Gravity.CENTER);
        page.addView(title);
        TextView subtitle = text("Version 0.1.0 (desarrollo)", 14, ICE);
        subtitle.setGravity(Gravity.CENTER);
        page.addView(subtitle);
        page.addView(button("Buscar mods en Modrinth", new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (search == null) search = buildSearch();
                setContentView(search);
            }
        }));
        TextView note = text("Esta version busca y descarga mods. Todavia no abre Minecraft.", 13, Color.LTGRAY);
        note.setGravity(Gravity.CENTER);
        page.addView(note);
        return scroll(page);
    }

    private View buildSearch() {
        LinearLayout page = column();
        page.addView(text("Mods", 24, Color.WHITE));
        queryField = field("Nombre del mod", "");
        page.addView(queryField);
        versionField = field("Version de Minecraft (vacio = todas)", gameVersion);
        page.addView(versionField);
        loaderField = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, LOADERS);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        loaderField.setAdapter(adapter);
        page.addView(loaderField);
        page.addView(button("Buscar", new View.OnClickListener() {
            @Override public void onClick(View v) { runSearch(); }
        }));
        results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        page.addView(results);
        return scroll(page);
    }

    private void runSearch() {
        gameVersion = versionField.getText().toString().trim();
        loader = LOADERS[loaderField.getSelectedItemPosition()];
        final int request = ++searchRequest;
        results.removeAllViews();
        results.addView(text("Buscando...", 15, ICE));
        fetch(Modrinth.searchUrl(queryField.getText().toString().trim(), gameVersion, loader),
                new Parser<List<Modrinth.Project>>() {
                    @Override public List<Modrinth.Project> parse(String json) throws Exception {
                        return Modrinth.parseSearch(json);
                    }
                },
                new Callback<List<Modrinth.Project>>() {
                    @Override public void done(List<Modrinth.Project> list, String error) {
                        if (request != searchRequest) return;
                        results.removeAllViews();
                        if (error != null) { results.addView(text(error, 15, Color.WHITE)); return; }
                        if (list.isEmpty()) results.addView(text("Sin resultados.", 15, Color.WHITE));
                        for (final Modrinth.Project p : list) {
                            TextView card = card(p.title + "\n" + p.description + "\n" + p.downloads + " descargas");
                            card.setOnClickListener(new View.OnClickListener() {
                                @Override public void onClick(View v) { openProject(p.id, p.title); }
                            });
                            results.addView(card, spaced());
                        }
                    }
                });
    }

    private void openProject(String id, String title) {
        LinearLayout page = column();
        page.addView(text(title, 22, Color.WHITE));
        page.addView(text("Minecraft " + (gameVersion.length() == 0 ? "(todas)" : gameVersion) + " / " + loader, 14, ICE));
        versions = new LinearLayout(this);
        versions.setOrientation(LinearLayout.VERTICAL);
        versions.addView(text("Cargando versiones...", 15, ICE));
        page.addView(versions);
        detail = scroll(page);
        setContentView(detail);

        final int request = ++detailRequest;
        fetch(Modrinth.versionsUrl(id, gameVersion, loader),
                new Parser<List<Modrinth.Version>>() {
                    @Override public List<Modrinth.Version> parse(String json) throws Exception {
                        return Modrinth.parseVersions(json);
                    }
                },
                new Callback<List<Modrinth.Version>>() {
                    @Override public void done(List<Modrinth.Version> list, String error) {
                        if (request != detailRequest) return;
                        versions.removeAllViews();
                        if (error != null) { versions.addView(text(error, 15, Color.WHITE)); return; }
                        if (list.isEmpty()) versions.addView(text("No hay versiones compatibles con ese filtro.", 15, Color.WHITE));
                        for (final Modrinth.Version version : list) addVersion(version);
                    }
                });
    }

    private void addVersion(final Modrinth.Version version) {
        versions.addView(card(version.name + "\n" + version.number + "\n" + version.fileName), spaced());
        int index = 0;
        for (final String dependency : version.requiredProjects) {
            final String label = "Ver dependencia obligatoria " + (++index);
            versions.addView(button(label, new View.OnClickListener() {
                @Override public void onClick(View v) { openProject(dependency, "Dependencia"); }
            }));
        }
        versions.addView(button("Descargar .jar", new View.OnClickListener() {
            @Override public void onClick(View v) { download(version); }
        }));
    }

    private void download(Modrinth.Version version) {
        if (Build.VERSION.SDK_INT < 29
                && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 1);
            toast("Acepta el permiso y vuelve a tocar Descargar.");
            return;
        }
        try {
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(version.fileUrl));
            request.setTitle(version.fileName);
            request.addRequestHeader("User-Agent", Modrinth.USER_AGENT);
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, version.fileName);
            ((DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE)).enqueue(request);
            toast("Descargando en la carpeta Descargas.");
        } catch (RuntimeException e) {
            toast("No se pudo descargar: " + e.getMessage());
        }
    }

    private <T> void fetch(final String url, final Parser<T> parser, final Callback<T> callback) {
        network.execute(new Runnable() {
            @Override public void run() {
                T value = null;
                String error = null;
                try {
                    value = parser.parse(Modrinth.get(url));
                } catch (Exception e) {
                    error = "Error de conexion: " + e.getMessage();
                }
                final T result = value;
                final String message = error;
                ui.post(new Runnable() {
                    @Override public void run() { callback.done(result, message); }
                });
            }
        });
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(18), dp(18), dp(18), dp(18));
        return layout;
    }

    private ScrollView scroll(View content) {
        ScrollView view = new ScrollView(this);
        view.setBackgroundColor(NIGHT);
        view.setFillViewport(true);
        view.addView(content);
        return view;
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setPadding(0, dp(6), 0, dp(6));
        return view;
    }

    private EditText field(String hint, String value) {
        EditText view = new EditText(this);
        view.setHint(hint);
        view.setText(value);
        view.setSingleLine(true);
        view.setTextColor(Color.WHITE);
        view.setHintTextColor(Color.GRAY);
        return view;
    }

    private GradientDrawable shape(int fill, int stroke) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(fill);
        background.setCornerRadius(dp(12));
        background.setStroke(dp(1), stroke);
        return background;
    }

    private Button button(String label, View.OnClickListener action) {
        Button view = new Button(this);
        view.setText(label);
        view.setAllCaps(false);
        view.setTextColor(NIGHT);
        view.setBackground(shape(CYAN, ICE));
        view.setOnClickListener(action);
        view.setLayoutParams(spaced());
        return view;
    }

    private TextView card(String value) {
        TextView view = text(value, 15, Color.WHITE);
        view.setPadding(dp(14), dp(12), dp(14), dp(12));
        view.setBackground(shape(PANEL, ICE));
        return view;
    }

    private LinearLayout.LayoutParams spaced() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(10);
        return params;
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
