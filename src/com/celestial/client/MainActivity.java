package com.celestial.client;

import android.Manifest;
import android.app.Activity;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int CYAN = Color.parseColor("#00D9FF");
    private static final int ICE = Color.parseColor("#70E5FF");
    private static final int NIGHT = Color.parseColor("#061629");
    private static final int PANEL = Color.parseColor("#0D2746");
    private static final int LINE = Color.parseColor("#1F4A73");
    private static final int MUTED = Color.parseColor("#A9C4DE");
    private static final String[] LOADERS = {"fabric", "forge", "neoforge", "quilt"};
    private static final String[] LOADER_NAMES = {"Fabric (recomendado)", "Forge", "NeoForge", "Quilt"};
    private static final String[] GAME_VERSIONS = {"1.21.1", "1.21.11", "1.20.1", ""};
    private static final String[] GAME_VERSION_NAMES = {"1.21.1 \u2605", "1.21.11", "1.20.1", "Todas"};
    /** Mods de rendimiento para Fabric (nombre corto en Modrinth). */
    private static final List<String> FEATURED = Arrays.asList(
            "sodium", "lithium", "ferrite-core", "immediatelyfast", "entityculling", "fabric-api");

    private final ExecutorService network = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Images images = new Images();
    private final List<View> backStack = new ArrayList<View>();
    private final List<Button> chips = new ArrayList<Button>();

    private Typeface medium, bold;
    private View current, search;
    private VersionsScreen versionsScreen;
    private LinearLayout results;
    private EditText queryField, versionField;
    private Spinner loaderField;
    private String gameVersion = "1.21.1";
    private String loader = "fabric";
    private int searchRequest;

    private interface Parser<T> { T parse(String json) throws Exception; }
    private interface Callback<T> { void done(T value, String error); }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        medium = Typeface.createFromAsset(getAssets(), "fonts/Quicksand-Medium.ttf");
        bold = Typeface.createFromAsset(getAssets(), "fonts/Quicksand-Bold.ttf");
        current = buildHome();
        setContentView(current);
    }

    private void show(View next) {
        backStack.add(current);
        current = next;
        setContentView(next);
    }

    @Override
    public void onBackPressed() {
        if (backStack.isEmpty()) { super.onBackPressed(); return; }
        current = backStack.remove(backStack.size() - 1);
        setContentView(current);
    }

    @Override
    protected void onDestroy() {
        network.shutdownNow();
        images.shutdown();
        if (versionsScreen != null) versionsScreen.shutdown();
        super.onDestroy();
    }

    private View buildHome() {
        LinearLayout page = column();
        page.setGravity(Gravity.CENTER);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo_home);
        page.addView(logo, new LinearLayout.LayoutParams(dp(220), dp(220)));
        ImageView name = new ImageView(this);
        name.setImageResource(R.drawable.logo_title);
        name.setContentDescription("Celestial Client");
        name.setAdjustViewBounds(true);
        page.addView(name, new LinearLayout.LayoutParams(dp(300), ViewGroup.LayoutParams.WRAP_CONTENT));
        page.addView(button("Versiones de Minecraft", true, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (versionsScreen == null) versionsScreen = new VersionsScreen(MainActivity.this);
                show(versionsScreen.view());
            }
        }));
        page.addView(button("Explorar mods", false, new View.OnClickListener() {
            @Override public void onClick(View v) { openSearch(); }
        }));
        page.addView(centered(text("Versión 0.4.0 · Todavía no abre Minecraft", 13, MUTED)));
        return scroll(page);
    }

    private void openSearch() {
        boolean first = search == null;
        if (first) search = buildSearch();
        show(search);
        if (first) showFeatured();
    }

    private View buildSearch() {
        LinearLayout page = column();
        page.addView(title("Mods", 28, Color.WHITE));
        queryField = field("Buscar mods…", "");
        queryField.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        queryField.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int action, KeyEvent event) {
                runSearch();
                return true;
            }
        });
        page.addView(queryField, spaced());

        page.addView(text("Versión de Minecraft", 14, ICE));
        LinearLayout row = new LinearLayout(this);
        for (int i = 0; i < GAME_VERSIONS.length; i++) {
            final String value = GAME_VERSIONS[i];
            Button chip = button(GAME_VERSION_NAMES[i], false, new View.OnClickListener() {
                @Override public void onClick(View v) { versionField.setText(value); }
            });
            chip.setTag(value);
            chip.setTextSize(12);
            chip.setPadding(0, 0, 0, 0);
            chips.add(chip);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(44), 1);
            params.setMargins(dp(2), 0, dp(2), 0);
            row.addView(chip, params);
        }
        page.addView(row);
        versionField = field("Otra versión (vacío = todas)", gameVersion);
        versionField.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { paintChips(); }
            @Override public void afterTextChanged(android.text.Editable s) { }
        });
        page.addView(versionField, spaced());
        paintChips();

        loaderField = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, LOADER_NAMES) {
            @Override public View getView(int position, View convert, ViewGroup parent) {
                TextView view = (TextView) super.getView(position, convert, parent);
                view.setTypeface(bold);
                view.setTextColor(Color.WHITE);
                return view;
            }
        };
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        loaderField.setAdapter(adapter);
        loaderField.setBackground(shape(PANEL, LINE));
        loaderField.setPadding(dp(8), dp(6), dp(8), dp(6));
        page.addView(loaderField, spaced());

        page.addView(button("Buscar", true, new View.OnClickListener() {
            @Override public void onClick(View v) { runSearch(); }
        }));
        page.addView(button("Recomendados de rendimiento", false, new View.OnClickListener() {
            @Override public void onClick(View v) { showFeatured(); }
        }));
        results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        page.addView(results);
        return scroll(page);
    }

    private void paintChips() {
        String selected = versionField.getText().toString().trim();
        for (Button chip : chips) {
            boolean on = selected.equals(chip.getTag());
            chip.setTextColor(on ? NIGHT : Color.WHITE);
            chip.setBackground(ripple(on ? CYAN : PANEL, on ? ICE : LINE));
        }
    }

    private void readFilters() {
        gameVersion = versionField.getText().toString().trim();
        loader = LOADERS[loaderField.getSelectedItemPosition()];
        InputMethodManager keyboard = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        keyboard.hideSoftInputFromWindow(queryField.getWindowToken(), 0);
    }

    private void showFeatured() {
        loaderField.setSelection(0);
        loadList(Modrinth.projectsUrl(FEATURED), true,
                "Recomendados para Fabric. Su funcionamiento en Android todavía está por probar.");
    }

    private void runSearch() {
        readFilters();
        loadList(Modrinth.searchUrl(queryField.getText().toString().trim(), gameVersion, loader), false, null);
    }

    private void loadList(String url, final boolean featured, final String header) {
        if (featured) {
            gameVersion = versionField.getText().toString().trim();
            loader = "fabric";
        }
        final int request = ++searchRequest;
        results.removeAllViews();
        results.addView(text("Cargando…", 15, ICE));
        fetch(url,
                new Parser<List<Modrinth.Project>>() {
                    @Override public List<Modrinth.Project> parse(String json) throws Exception {
                        return featured ? Modrinth.parseProjects(json) : Modrinth.parseSearch(json);
                    }
                },
                new Callback<List<Modrinth.Project>>() {
                    @Override public void done(List<Modrinth.Project> list, String error) {
                        if (request != searchRequest) return;
                        results.removeAllViews();
                        if (error != null) { results.addView(text(error, 15, Color.WHITE)); return; }
                        if (header != null) results.addView(text(header, 13, MUTED));
                        if (list.isEmpty()) results.addView(text("Sin resultados.", 15, Color.WHITE));
                        for (Modrinth.Project p : list) results.addView(projectCard(p), spaced());
                    }
                });
    }

    private View projectCard(final Modrinth.Project p) {
        LinearLayout card = new LinearLayout(this);
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        card.setBackground(ripple(PANEL, LINE));
        card.addView(icon(p.iconUrl, 64));
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(12), 0, 0, 0);
        info.addView(title(p.title, 17, Color.WHITE));
        TextView description = text(p.description, 13, MUTED);
        description.setMaxLines(2);
        description.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(description);
        info.addView(text("↓ " + compact(p.downloads) + " descargas", 12, ICE));
        card.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        card.setClickable(true);
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openProject(p); }
        });
        return card;
    }

    private ImageView icon(String url, int size) {
        ImageView view = new ImageView(this);
        view.setImageResource(R.mipmap.ic_launcher);
        view.setScaleType(ImageView.ScaleType.CENTER_CROP);
        view.setBackground(shape(NIGHT, LINE));
        view.setClipToOutline(true);
        view.setLayoutParams(new LinearLayout.LayoutParams(dp(size), dp(size)));
        images.load(url, view, dp(size));
        return view;
    }

    private void openProject(final Modrinth.Project p) {
        LinearLayout page = column();
        page.addView(icon(p.iconUrl, 96));
        page.addView(title(p.title, 26, Color.WHITE));
        page.addView(text(p.description, 15, MUTED));
        if (p.description.length() > 0) {
            page.addView(button("Traducir descripción al español", false, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Modrinth.translateUrl(p.description))));
                    } catch (RuntimeException e) {
                        toast("No hay un navegador disponible.");
                    }
                }
            }));
        }
        final String version = gameVersion;
        final String modLoader = loader;
        page.addView(text("Minecraft " + (version.length() == 0 ? "(todas)" : version) + " · " + modLoader, 14, ICE));
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.addView(text("Cargando versiones…", 15, ICE));
        page.addView(list);
        show(scroll(page));

        fetch(Modrinth.versionsUrl(p.id, version, modLoader),
                new Parser<List<Modrinth.Version>>() {
                    @Override public List<Modrinth.Version> parse(String json) throws Exception {
                        return Modrinth.parseVersions(json);
                    }
                },
                new Callback<List<Modrinth.Version>>() {
                    @Override public void done(List<Modrinth.Version> found, String error) {
                        list.removeAllViews();
                        if (error != null) { list.addView(text(error, 15, Color.WHITE)); return; }
                        if (found.isEmpty()) {
                            list.addView(text("No hay versiones compatibles con ese filtro.", 15, Color.WHITE));
                            return;
                        }
                        int best = Modrinth.recommendedIndex(found);
                        if (best >= 0) {
                            list.addView(title("Versión recomendada", 18, CYAN));
                            addVersion(list, found.get(best), true);
                        }
                        if (found.size() > (best >= 0 ? 1 : 0)) list.addView(title("Otras versiones", 18, Color.WHITE));
                        for (int i = 0; i < found.size(); i++) {
                            if (i != best) addVersion(list, found.get(i), false);
                        }
                    }
                });
    }

    private void addVersion(LinearLayout list, final Modrinth.Version version, boolean recommended) {
        LinearLayout card = column();
        card.setPadding(dp(14), dp(10), dp(14), dp(14));
        card.setBackground(shape(PANEL, recommended ? CYAN : LINE));
        card.addView(title(version.number, 16, Color.WHITE));
        String type = "release".equals(version.type) ? "Estable" : "beta".equals(version.type) ? "Beta" : "Alfa";
        card.addView(text(type + " · " + version.fileName, 12, MUTED));
        if (!version.requiredProjects.isEmpty()) addDependencies(card, version.requiredProjects);
        card.addView(button("Descargar .jar", recommended, new View.OnClickListener() {
            @Override public void onClick(View v) { download(version); }
        }));
        list.addView(card, spaced());
    }

    private void addDependencies(LinearLayout card, List<String> ids) {
        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        final TextView status = text("Buscando dependencias obligatorias…", 13, ICE);
        box.addView(status);
        card.addView(box);
        fetch(Modrinth.projectsUrl(ids),
                new Parser<List<Modrinth.Project>>() {
                    @Override public List<Modrinth.Project> parse(String json) throws Exception {
                        return Modrinth.parseProjects(json);
                    }
                },
                new Callback<List<Modrinth.Project>>() {
                    @Override public void done(List<Modrinth.Project> found, String error) {
                        if (error != null) { status.setText("No se pudieron cargar las dependencias. " + error); return; }
                        status.setText("Necesita también:");
                        for (final Modrinth.Project dependency : found) {
                            box.addView(button(dependency.title, false, new View.OnClickListener() {
                                @Override public void onClick(View v) { openProject(dependency); }
                            }));
                        }
                    }
                });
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
                    error = "Error de conexión: " + e.getMessage();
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

    LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(18), dp(18), dp(18), dp(18));
        return layout;
    }

    ScrollView scroll(View content) {
        ScrollView view = new ScrollView(this);
        view.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#0B2A4D"), NIGHT, Color.parseColor("#060A13")}));
        view.setFillViewport(true);
        view.addView(content);
        return view;
    }

    TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(medium);
        view.setPadding(0, dp(3), 0, dp(3));
        return view;
    }

    TextView title(String value, int size, int color) {
        TextView view = text(value, size, color);
        view.setTypeface(bold);
        return view;
    }

    private TextView centered(TextView view) {
        view.setGravity(Gravity.CENTER);
        return view;
    }

    EditText field(String hint, String value) {
        EditText view = new EditText(this);
        view.setHint(hint);
        view.setText(value);
        view.setSingleLine(true);
        view.setTypeface(medium);
        view.setTextColor(Color.WHITE);
        view.setHintTextColor(MUTED);
        view.setBackground(shape(PANEL, LINE));
        view.setPadding(dp(14), dp(12), dp(14), dp(12));
        return view;
    }

    private GradientDrawable shape(int fill, int stroke) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(fill);
        background.setCornerRadius(dp(14));
        background.setStroke(dp(1), stroke);
        return background;
    }

    private RippleDrawable ripple(int fill, int stroke) {
        return new RippleDrawable(ColorStateList.valueOf(Color.parseColor("#5570E5FF")), shape(fill, stroke), null);
    }

    Button button(String label, boolean primary, View.OnClickListener action) {
        Button view = new Button(this);
        view.setText(label);
        view.setAllCaps(false);
        view.setTypeface(bold);
        view.setTextColor(primary ? NIGHT : Color.WHITE);
        view.setBackground(ripple(primary ? CYAN : PANEL, primary ? ICE : LINE));
        view.setStateListAnimator(null);
        view.setOnClickListener(action);
        view.setLayoutParams(spaced());
        return view;
    }

    private static String compact(long number) {
        if (number >= 1000000) return String.format(Locale.US, "%.1f M", number / 1000000.0);
        if (number >= 1000) return String.format(Locale.US, "%.1f mil", number / 1000.0);
        return String.valueOf(number);
    }

    LinearLayout.LayoutParams spaced() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(10);
        return params;
    }

    void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
