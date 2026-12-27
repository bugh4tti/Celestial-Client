package com.celestial.client;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Lista las versiones oficiales y las instala en el almacenamiento propio de la app. */
final class VersionsScreen {
    private static final String RECOMMENDED = "1.21.1";
    private static final int MAX_SHOWN = 25;

    private final MainActivity app;
    private final Installer installer;
    private final File root;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<Installer.Entry> releases = new ArrayList<Installer.Entry>();

    private View view;
    private LinearLayout list;
    private EditText filter;
    private volatile boolean cancel;
    private boolean busy;

    VersionsScreen(MainActivity app) {
        this.app = app;
        File external = app.getExternalFilesDir(null);
        root = new File(external != null ? external : app.getFilesDir(), "minecraft");
        installer = new Installer(root);
    }

    View view() {
        if (view == null) {
            LinearLayout page = app.column();
            page.addView(app.title("Versiones", 28, Color.WHITE));
            page.addView(app.text("Toca una versión para instalarla con Fabric o sin mods. Forge y NeoForge necesitan el motor Java, que aún no está. El juego todavía no se abre.",
                    13, Color.LTGRAY));
            filter = app.field("Filtrar (ej. 1.20)", "");
            filter.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) { render(); }
                @Override public void afterTextChanged(Editable s) { }
            });
            page.addView(filter, app.spaced());
            list = new LinearLayout(app);
            list.setOrientation(LinearLayout.VERTICAL);
            page.addView(list);
            view = app.scroll(page);
            load();
        } else {
            render();
        }
        return view;
    }

    void shutdown() {
        cancel = true;
        worker.shutdownNow();
    }

    private void load() {
        list.removeAllViews();
        list.addView(app.text("Cargando versiones…", 15, Color.WHITE));
        worker.execute(new Runnable() {
            @Override public void run() {
                try {
                    final List<Installer.Entry> all = Installer.parseManifest(Modrinth.get(Installer.MANIFEST_URL));
                    ui.post(new Runnable() {
                        @Override public void run() {
                            releases.clear();
                            for (Installer.Entry e : all) if ("release".equals(e.type)) releases.add(e);
                            render();
                        }
                    });
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        @Override public void run() {
                            list.removeAllViews();
                            list.addView(app.text("No se pudo cargar la lista: " + e.getMessage(), 15, Color.WHITE));
                            list.addView(app.button("Reintentar", true, new View.OnClickListener() {
                                @Override public void onClick(View v) { load(); }
                            }));
                        }
                    });
                }
            }
        });
    }

    private void render() {
        // Durante una descarga no se repinta, para no perder la barra de progreso.
        if (busy || releases.isEmpty()) return;
        list.removeAllViews();
        String query = filter.getText().toString().trim();
        if (query.length() == 0) {
            for (Installer.Entry e : releases) {
                if (RECOMMENDED.equals(e.id)) addRow(e, "★ Recomendada");
            }
        }
        int shown = 0;
        for (Installer.Entry e : releases) {
            if (!e.id.startsWith(query) || (query.length() == 0 && RECOMMENDED.equals(e.id))) continue;
            addRow(e, installer.isInstalled(e.id) ? "Instalada" : "");
            if (++shown == MAX_SHOWN) {
                list.addView(app.text("Escribe en el filtro para ver versiones más antiguas.", 13, Color.LTGRAY));
                break;
            }
        }
    }

    private void addRow(final Installer.Entry entry, String note) {
        boolean installed = installer.isInstalled(entry.id);
        if (note.equals("Instalada")) note = "";
        if (installed) {
            note += (note.length() == 0 ? "" : " · ") + (installer.hasFabric(entry.id) ? "Instalada + Fabric" : "Instalada");
        }
        String label = "Minecraft " + entry.id + (note.length() == 0 ? "" : "   " + note);
        list.addView(app.button(label, false, new View.OnClickListener() {
            @Override public void onClick(View v) { choose(entry); }
        }));
    }

    private void choose(final Installer.Entry entry) {
        if (busy) { app.toast("Espera a que termine la descarga actual."); return; }
        final boolean installed = installer.isInstalled(entry.id);
        List<String> options = new ArrayList<String>();
        options.add(installer.hasFabric(entry.id) ? "Verificar o actualizar Fabric" : "Instalar con Fabric");
        options.add(installed ? "Verificar Vanilla" : "Instalar Vanilla (sin mods)");
        if (installed) options.add("Borrar");
        new AlertDialog.Builder(app)
                .setTitle("Minecraft " + entry.id)
                .setItems(options.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        if (which == 0) prepare(entry, true);
                        else if (which == 1) prepare(entry, false);
                        else delete(entry);
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void delete(Installer.Entry entry) {
        try {
            installer.delete(entry.id);
            app.toast("Versión borrada. Los recursos compartidos se conservan.");
        } catch (Exception e) {
            app.toast(e.getMessage());
        }
        render();
    }

    private void prepare(final Installer.Entry entry, final boolean fabric) {
        busy = true;
        list.removeAllViews();
        list.addView(app.text("Calculando el tamaño de " + entry.id + "…", 15, Color.WHITE));
        worker.execute(new Runnable() {
            @Override public void run() {
                try {
                    final Installer.Plan plan = installer.plan(entry);
                    if (fabric) installer.addFabric(plan);
                    final long pending = Installer.pendingBytes(plan);
                    ui.post(new Runnable() {
                        @Override public void run() { confirm(plan, pending); }
                    });
                } catch (Exception e) {
                    finish("No se pudo preparar: " + e.getMessage());
                }
            }
        });
    }

    private void confirm(final Installer.Plan plan, final long pending) {
        if (root.getUsableSpace() < pending + 100L * 1024 * 1024) {
            finish("No hay espacio suficiente. Se necesitan " + megabytes(pending) + " más un margen.");
            return;
        }
        list.removeAllViews();
        list.addView(app.title("Minecraft " + plan.id + (plan.fabricId != null ? " + Fabric" : ""), 22, Color.WHITE));
        list.addView(app.text("Java " + plan.javaVersion + " · " + plan.items.size() + " archivos · faltan "
                + megabytes(pending) + ". Mejor con wifi y la app abierta.", 14, Color.WHITE));
        list.addView(app.button("Descargar", true, new View.OnClickListener() {
            @Override public void onClick(View v) { download(plan); }
        }));
        list.addView(app.button("Cancelar", false, new View.OnClickListener() {
            @Override public void onClick(View v) { busy = false; render(); }
        }));
    }

    private void download(final Installer.Plan plan) {
        cancel = false;
        list.removeAllViews();
        list.addView(app.title("Descargando " + plan.id, 20, Color.WHITE));
        final ProgressBar bar = new ProgressBar(app, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(plan.items.size());
        list.addView(bar, app.spaced());
        final TextView status = app.text("0 / " + plan.items.size(), 14, Color.WHITE);
        list.addView(status);
        final Button stop = app.button("Detener", false, null);
        stop.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                cancel = true;
                stop.setEnabled(false);
                status.setText("Deteniendo…");
            }
        });
        list.addView(stop);
        app.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        worker.execute(new Runnable() {
            @Override public void run() {
                try {
                    installer.install(plan, new Installer.Progress() {
                        private long last;
                        @Override public void update(final int done, final int total) {
                            long now = System.currentTimeMillis();
                            if (now - last < 200 && done != total) return;
                            last = now;
                            ui.post(new Runnable() {
                                @Override public void run() {
                                    bar.setProgress(done);
                                    if (!cancel) status.setText(done + " / " + total);
                                }
                            });
                        }
                        @Override public boolean cancelled() { return cancel; }
                    });
                    finish("Minecraft " + plan.id + " instalada.");
                } catch (InterruptedException e) {
                    finish("Descarga detenida. Al repetirla continúa donde quedó.");
                } catch (Exception e) {
                    finish("Error: " + e.getMessage() + ". Puedes reintentar.");
                }
            }
        });
    }

    private void finish(final String message) {
        ui.post(new Runnable() {
            @Override public void run() {
                busy = false;
                app.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                app.toast(message);
                render();
            }
        });
    }

    private static String megabytes(long bytes) {
        return Math.round(bytes / 1048576.0) + " MB";
    }
}
