package com.tkghyperx.ircontrol;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Build;
import android.os.PowerManager;
import android.widget.EditText;
import android.text.InputType;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.ConsumerIrManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

public final class MainActivity extends Activity {
    private static final int BG = Color.rgb(7, 7, 11);
    private static final int PANEL = Color.rgb(19, 19, 23);
    private static final int SURFACE2 = Color.rgb(29, 27, 33);
    private static final int BORDER = Color.rgb(54, 49, 60);
    private static final int WHITE = Color.rgb(250, 247, 250);
    private static final int MUTED = Color.rgb(169, 162, 173);
    private static final int PINK = Color.rgb(255, 44, 119);
    private static final int DEEP_PINK = Color.rgb(153, 3, 78);
    private static final int CYAN = PINK;
    private static final int GREEN = Color.rgb(54, 222, 141);
    private static final int AMBER = Color.rgb(255, 187, 103);
    private static final int RED = Color.rgb(158, 36, 67);
    private static final int FRAME_US = 100_000;
    private static final long COOLDOWN_MS = 3000L;

    private final AtomicBoolean running = new AtomicBoolean(false);
    private ConsumerIrManager ir;
    private boolean hasEmitter;
    private volatile boolean testing;
    private volatile int duty = 10;
    private volatile int frequency = 38000;
    private volatile int durationSeconds = 15;
    private volatile int sequence = 0;
    private volatile boolean workerActive;
    private PowerManager power;
    private ConsumerIrManager.CarrierFrequencyRange[] supportedRanges;
    private TextView telemetry, thermal, frequencyInfo;
    private Spinner timer, carrier;
    private SeekBar dutySeek;
    private Button customFrequency;
    private boolean resumed;
    private long lastStop = -COOLDOWN_MS;
    private TextView status, stateDot, detail, level, countdown;
    private Button toggle, test;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        ir = (ConsumerIrManager) getSystemService(Context.CONSUMER_IR_SERVICE);
        try { hasEmitter = ir != null && ir.hasIrEmitter(); }
        catch (RuntimeException e) { hasEmitter = false; }
        power = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (hasEmitter) {
            try { supportedRanges = ir.getCarrierFrequencies(); }
            catch (RuntimeException ignored) { supportedRanges = null; }
        }
        buildUi();
        if (hasEmitter) {
            show("LISTO PARA TRANSMITIR", GREEN);
            detail.setText("Hardware detectado mediante ConsumerIrManager.");
        } else {
            show("EMISOR IR NO DISPONIBLE", AMBER);
            detail.setText("El sistema/ROM no publica la interfaz IR. En una ROM personalizada puede faltar el HAL infrarrojo.");
        }
        toggle.setEnabled(hasEmitter);
        test.setEnabled(hasEmitter);
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            scroll.setPadding(0, insets.getSystemWindowInsetTop(), 0, insets.getSystemWindowInsetBottom());
            return insets;
        });

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(20), dp(25), dp(20), dp(32));
        scroll.addView(column, new ScrollView.LayoutParams(-1, -2));
        setContentView(scroll);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setOrientation(LinearLayout.HORIZONTAL);

        android.widget.ImageView logo = new android.widget.ImageView(this);
        logo.setImageResource(R.drawable.ic_ir_wave_foreground);
        logo.setContentDescription("Icono de onda infrarroja");
        logo.setPadding(dp(4), dp(4), dp(4), dp(4));
        logo.setBackground(background(SURFACE2, BORDER, 15));
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(dp(54), dp(54));
        logoLp.rightMargin = dp(14);
        header.addView(logo, logoLp);

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        TextView heading = text("IR Control Testing", 23, WHITE, true);
        hero.addView(heading);
        add(hero, text("EMISOR INFRARROJO  •  V2.2", 10, MUTED, true), 3);
        header.addView(hero, new LinearLayout.LayoutParams(0, -2, 1));
        column.addView(header);

        LinearLayout stateCard = card();
        add(column, stateCard, 23);
        LinearLayout stateLine = new LinearLayout(this);
        stateLine.setGravity(Gravity.CENTER_VERTICAL);
        stateDot = text("●", 18, GREEN, true);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(-2, -2);
        dotLp.rightMargin = dp(11);
        stateLine.addView(stateDot, dotLp);
        status = text("VERIFICANDO EMISOR", 14, WHITE, true);
        stateLine.addView(status, new LinearLayout.LayoutParams(0, -2, 1));
        stateCard.addView(stateLine);
        detail = text("", 12, MUTED, false);
        add(stateCard, detail, 7);

        LinearLayout powerCard = card();
        add(column, powerCard, 14);
        LinearLayout powerRow = new LinearLayout(this);
        powerRow.setGravity(Gravity.CENTER_VERTICAL);
        powerRow.addView(text("ACTIVIDAD DEL EMISOR", 13, MUTED, true),
                new LinearLayout.LayoutParams(0, -2, 1));
        level = text("10 %", 28, WHITE, true);
        powerRow.addView(level);
        powerCard.addView(powerRow);
        add(powerCard, text("Ciclo de actividad infrarroja", 13, WHITE, false), 7);
        SeekBar seek = new SeekBar(this);
        dutySeek = seek;
        seek.setMax(100);
        seek.setProgress(10);
        seek.setProgressTintList(ColorStateList.valueOf(PINK));
        seek.setThumbTintList(ColorStateList.valueOf(PINK));
        seek.setProgressBackgroundTintList(ColorStateList.valueOf(BORDER));
        add(powerCard, seek, 11);
        addRangeLabels(powerCard, "0 %", "100 %");
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int p, boolean user) {
                duty = p;
                level.setText(duty + " %");
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        add(powerCard, text("Regula el tiempo activo de cada ráfaga; no modifica la corriente del LED.", 12, MUTED, false), 13);

        LinearLayout carrierCard = card();
        add(column, carrierCard, 14);
        carrierCard.addView(text("∿  FRECUENCIA", 14, WHITE, true));
        add(carrierCard, text("Portadora del emisor", 12, MUTED, false), 4);
        carrier = new Spinner(this);
        carrier.setBackground(background(SURFACE2, BORDER, 12));
        carrier.setPadding(dp(12), dp(3), dp(12), dp(3));
        add(carrierCard, carrier, 12);
        ArrayList<Integer> frequencies = new ArrayList<>();
        if (hasEmitter) {
            try {
                ConsumerIrManager.CarrierFrequencyRange[] ranges = supportedRanges;
                int[] defaults = {30000, 33000, 36000, 38000, 40000, 56000};
                if (ranges != null) for (int hz : defaults) {
                    for (ConsumerIrManager.CarrierFrequencyRange r : ranges) {
                        if (hz >= r.getMinFrequency() && hz <= r.getMaxFrequency()) {
                            frequencies.add(hz);
                            break;
                        }
                    }
                }
            } catch (RuntimeException ignored) {}
        }
        if (supportedRanges != null) for (ConsumerIrManager.CarrierFrequencyRange range : supportedRanges) {
            if (!frequencies.contains(range.getMinFrequency())) frequencies.add(range.getMinFrequency());
            if (!frequencies.contains(range.getMaxFrequency())) frequencies.add(range.getMaxFrequency());
        }
        if (frequencies.isEmpty()) frequencies.add(38000);
        java.util.Collections.sort(frequencies);
        String[] labels = new String[frequencies.size()];
        for (int i = 0; i < labels.length; i++)
            labels[i] = String.format(Locale.US, "%.1f kHz", frequencies.get(i) / 1000d);
        carrier.setAdapter(adapter(labels));
        int selected = Math.max(0, frequencies.indexOf(38000));
        carrier.setSelection(selected);
        frequency = frequencies.get(selected);
        carrier.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> a, View v, int p, long id) {
                frequency = frequencies.get(p);
                if (frequencyInfo != null) frequencyInfo.setText("Portadora seleccionada: " + frequency + " Hz");
            }
            @Override public void onNothingSelected(AdapterView<?> a) {}
        });
        frequencyInfo = text("Portadora seleccionada: " + frequency + " Hz", 12, WHITE, false);
        add(carrierCard, frequencyInfo, 10);
        StringBuilder rangesText = new StringBuilder("Rangos informados por Android:");
        if (supportedRanges == null || supportedRanges.length == 0) rangesText.append(" no disponibles; 38 kHz sin verificar.");
        else for (ConsumerIrManager.CarrierFrequencyRange r : supportedRanges)
            rangesText.append("\n").append(r.getMinFrequency()).append(" - ").append(r.getMaxFrequency()).append(" Hz");
        add(carrierCard, text(rangesText.toString(), 12, MUTED, false), 7);
        customFrequency = new Button(this);
        customFrequency.setText("FRECUENCIA PERSONALIZADA (Hz)");
        customFrequency.setAllCaps(false);
        customFrequency.setEnabled(hasEmitter);
        customFrequency.setOnClickListener(v -> customCarrier());
        add(carrierCard, customFrequency, 8);

        LinearLayout timerCard = card();
        add(column, timerCard, 14);
        timerCard.addView(text("◷  TEMPORIZADOR", 14, WHITE, true));
        add(timerCard, text("Apagado automático", 12, MUTED, false), 4);
        timer = new Spinner(this);
        timer.setBackground(background(SURFACE2, BORDER, 12));
        timer.setPadding(dp(12), dp(3), dp(12), dp(3));
        String[] durations = new String[41];
        for (int i = 0; i < 40; i++) durations[i] = formatTime((i + 1) * 15);
        durations[40] = "Siempre encendido";
        timer.setAdapter(adapter(durations));
        timer.setSelection(0);
        timer.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> a, View v, int p, long id) {
                durationSeconds = p == 40 ? 0 : (p + 1) * 15;
            }
            @Override public void onNothingSelected(AdapterView<?> a) {}
        });
        add(timerCard, timer, 12);
        add(timerCard, text("15 s a 10 min en pasos de 15 s. Siempre encendido requiere confirmación. Pausa de 3 s y apagado al salir o por protección térmica.", 12, MUTED, false), 10);

        toggle = new Button(this);
        toggle.setText("TRANSMITIR IR");
        toggle.setTextColor(WHITE);
        toggle.setTextSize(16);
        toggle.setAllCaps(false);
        toggle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        toggle.setBackground(primaryBackground());
        toggle.setElevation(dp(3));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, dp(60));
        tlp.topMargin = dp(22);
        column.addView(toggle, tlp);
        toggle.setOnClickListener(v -> {
            if (running.get()) stop("DETENIDO MANUALMENTE");
            else requestStart();
        });

        test = new Button(this);
        test.setText("PRUEBA RÁPIDA  ·  0.1 s");
        test.setAllCaps(false);
        test.setTextSize(14);
        test.setTextColor(WHITE);
        test.setBackground(background(SURFACE2, BORDER, 16));
        LinearLayout.LayoutParams testLp = new LinearLayout.LayoutParams(-1, dp(52));
        testLp.topMargin = dp(11);
        column.addView(test, testLp);
        test.setOnClickListener(v -> requestQuickTest());

        countdown = text("LISTO", 13, MUTED, true);
        countdown.setGravity(Gravity.CENTER);
        add(column, countdown, 15);
        LinearLayout diagnostic = card();
        add(column, diagnostic, 14);
        diagnostic.addView(text("DIAGNÓSTICO IR", 14, WHITE, true));
        telemetry = text("Sesión: sin transmisión", 12, MUTED, false);
        add(diagnostic, telemetry, 8);
        thermal = text("Estado térmico: " + thermalLabel(thermalStatus()), 12, MUTED, false);
        add(diagnostic, thermal, 7);
        add(diagnostic, text("Los datos son estimaciones de patrones enviados, no mediciones ópticas, eléctricas ni de temperatura del LED.", 12, MUTED, false), 7);

        LinearLayout safetyCard = card();
        add(column, safetyCard, 11);
        safetyCard.addView(text("USO SEGURO", 12, PINK, true));
        add(safetyCard, text("No apuntes el emisor a los ojos. La repetición de pulsos puede calentar el teléfono: detén la prueba si notas temperatura inusual. La protección temporal no garantiza seguridad térmica.", 12, MUTED, false), 7);
    }

    private void addRangeLabels(LinearLayout parent, String min, String max) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(text(min, 11, MUTED, false),
                new LinearLayout.LayoutParams(0, -2, 1));
        TextView right = text(max, 11, MUTED, false);
        right.setGravity(Gravity.RIGHT);
        row.addView(right, new LinearLayout.LayoutParams(0, -2, 1));
        parent.addView(row);
    }

    private GradientDrawable primaryBackground() {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{PINK, DEEP_PINK});
        d.setCornerRadius(dp(16));
        return d;
    }

    private static String formatTime(long seconds) {
        return String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60);
    }

    private boolean supported(int hz) {
        if (supportedRanges == null) return false;
        for (ConsumerIrManager.CarrierFrequencyRange r : supportedRanges)
            if (hz >= r.getMinFrequency() && hz <= r.getMaxFrequency()) return true;
        return false;
    }

    private void customCarrier() {
        if (running.get() || workerActive || testing) return;
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(Integer.toString(frequency));
        AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle("Portadora personalizada en Hz")
            .setView(input)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Aplicar", null).create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            try {
                int hz = Integer.parseInt(input.getText().toString().trim());
                if (hz <= 0) { input.setError("Introduce un entero positivo en Hz"); return; }
                frequency = hz;
                frequencyInfo.setText("Portadora personalizada: " + hz + " Hz" + (supported(hz) ? "" : " · EXPERIMENTAL (fuera de rango informado)"));
                dialog.dismiss();
            } catch (NumberFormatException e) { input.setError("Introduce una frecuencia válida"); }
        }));
        dialog.show();
    }

    private int thermalStatus() {
        if (Build.VERSION.SDK_INT < 29 || power == null) return -1;
        try { return power.getCurrentThermalStatus(); }
        catch (RuntimeException e) { return -1; }
    }

    private static String thermalLabel(int value) {
        switch (value) {
            case 0: return "Normal";
            case 1: return "Leve";
            case 2: return "Moderado";
            case 3: return "Severo";
            case 4: return "Crítico";
            case 5: return "Emergencia";
            case 6: return "Apagado";
            default: return "No disponible";
        }
    }

    private boolean canStart() {
        if (!resumed || !hasEmitter || testing || workerActive || running.get()) return false;
        int t = thermalStatus();
        thermal.setText("Estado térmico: " + thermalLabel(t));
        if (t >= 2) { show("BLOQUEADO POR ESTADO TÉRMICO", AMBER); return false; }
        long wait = COOLDOWN_MS - (SystemClock.elapsedRealtime() - lastStop);
        if (wait > 0) {
            show("ESPERA " + ((wait + 999) / 1000) + " s PARA REINICIAR", AMBER);
            return false;
        }
        return true;
    }

    private void requestStart() {
        if (!canStart()) return;
        if (durationSeconds == 0 || durationSeconds > 30 || duty > 20 || !supported(frequency)) {
            if ((durationSeconds == 0 || durationSeconds > 30 || duty > 20) && thermalStatus() < 0) {
                show("ESTA SESIÓN REQUIERE DIAGNÓSTICO TÉRMICO DISPONIBLE", AMBER);
                return;
            }
            boolean indefinite = durationSeconds == 0;
            new AlertDialog.Builder(this)
                .setTitle(indefinite ? "Siempre encendido: bajo tu responsabilidad" : "Advertencia de emisión prolongada")
                .setMessage("La emisión repetida puede sobrecalentar o dañar el emisor y el teléfono, agotar la batería y afectar otros equipos. No apuntes a ojos ni personas. La protección térmica del sistema no mide el LED ni garantiza seguridad. No dejes el equipo sin supervisión. " +
                    (indefinite ? "Sin temporizador; se detiene manualmente, al salir o ante protección térmica. " : "") +
                    "Una portadora fuera del rango informado puede ser rechazada por el controlador. El ciclo de actividad elevado aumenta el riesgo de daño. Al continuar aceptas los riesgos del uso.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Acepto y transmitir", (d, w) -> start())
                .show();
        } else start();
    }

    private void controls(boolean busy) {
        timer.setEnabled(!busy);
        carrier.setEnabled(!busy);
        dutySeek.setEnabled(!busy);
        customFrequency.setEnabled(!busy && hasEmitter);
        test.setEnabled(!busy && hasEmitter);
    }

    private void start() {
        if (!canStart()) return;
        final int duration = durationSeconds;
        final int hz = frequency;
        final int activity = duty;
        final boolean indefinite = duration == 0;
        final boolean prolonged = indefinite || duration > 30 || activity > 20;
        if (prolonged && thermalStatus() < 0) return;
        running.set(true);
        workerActive = true;
        final int id = ++sequence;
        final long started = SystemClock.elapsedRealtime();
        final long end = indefinite ? Long.MAX_VALUE : started + duration * 1000L;
        toggle.setText("DETENER EMISIÓN");
        toggle.setBackground(background(RED, RED, 16));
        controls(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        show(activity == 0 ? "SESIÓN SIN EMISIÓN (0 %)" : "TRANSMITIENDO IR", CYAN);
        countdown.setText(indefinite ? "Sin límite de tiempo" : "Restante: " + formatTime(duration));
        new Thread(() -> {
            String reason = "TEMPORIZADOR FINALIZADO";
            long frames = 0, activeUs = 0, lastSecond = -1;
            try {
                while (running.get() && id == sequence && SystemClock.elapsedRealtime() < end) {
                    int t = thermalStatus();
                    if (t >= 2 || (prolonged && t < 0)) {
                        reason = "DETENIDO POR PROTECCIÓN TÉRMICA";
                        break;
                    }
                    long frameStart = SystemClock.elapsedRealtime();
                    int frame = indefinite ? FRAME_US : (int)Math.min(FRAME_US, Math.max(0, end - frameStart) * 1000L);
                    if (frame < 1000) break;
                    int on = frame * activity / 100;
                    if (on > 0) {
                        ir.transmit(hz, on == frame ? new int[]{on} : new int[]{on, frame - on});
                        frames++;
                    }
                    activeUs += on;
                    long elapsed = SystemClock.elapsedRealtime() - frameStart;
                    if (elapsed < frame / 1000) SystemClock.sleep(frame / 1000 - elapsed);
                    long sec = (SystemClock.elapsedRealtime() - started) / 1000;
                    if (sec != lastSecond) {
                        lastSecond = sec;
                        final long count = frames, us = activeUs, seconds = sec;
                        final long remaining = indefinite ? 0 : Math.max(0, (end - SystemClock.elapsedRealtime() + 999) / 1000);
                        runOnUiThread(() -> {
                            if (running.get() && sequence == id) {
                                countdown.setText(indefinite ? "Siempre encendido · " + formatTime(seconds) : "Restante: " + formatTime(remaining));
                                telemetry.setText(String.format(Locale.US, "%d Hz | %d %% | %d patrones\nTiempo activo programado: %.3f s | Sesión: %s", hz, activity, count, us / 1000000.0, formatTime(seconds)));
                                thermal.setText("Estado térmico: " + thermalLabel(t));
                            }
                        });
                    }
                }
            } catch (Exception e) {
                reason = "ERROR DEL CONTROLADOR: " + e.getClass().getSimpleName();
            } finally {
                final String finalReason = reason;
                runOnUiThread(() -> {
                    workerActive = false;
                    lastStop = SystemClock.elapsedRealtime();
                    if (id == sequence) stop(finalReason);
                    if (!isDestroyed()) {
                        controls(false);
                        toggle.setEnabled(hasEmitter);
                        countdown.setText("Sesión detenida");
                        thermal.setText("Estado térmico: " + thermalLabel(thermalStatus()));
                    }
                });
            }
        }, "ir-transmitter").start();
    }

    private void stop(String reason) {
        boolean wasRunning = running.getAndSet(false);
        ++sequence;
        if (wasRunning) lastStop = SystemClock.elapsedRealtime();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        toggle.setText("TRANSMITIR IR");
        toggle.setBackground(primaryBackground());
        toggle.setEnabled(hasEmitter && !testing && !workerActive);
        controls(testing || workerActive);
        if (wasRunning) {
            show(reason, AMBER);
            countdown.setText(workerActive ? "Finalizando último patrón…" : "Sesión detenida");
        }
    }

    private void requestQuickTest() {
        if (!canStart()) return;
        if (duty > 20 || !supported(frequency)) {
            if (duty > 20 && thermalStatus() < 0) {
                show("PRUEBA REQUIERE DIAGNÓSTICO TÉRMICO", AMBER);
                return;
            }
            new AlertDialog.Builder(this)
                .setTitle("Prueba experimental")
                .setMessage("La frecuencia o actividad seleccionada puede superar lo declarado por el hardware. Riesgo de daño, calentamiento o rechazo del controlador. No apuntes a ojos ni personas.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Acepto", (d, w) -> quickTest())
                .show();
        } else quickTest();
    }

    private void quickTest() {
        if (!canStart()) return;
        testing = true;
        controls(true);
        toggle.setEnabled(false);
        show("TRANSMITIENDO PRUEBA...", CYAN);
        final int hz = frequency;
        final int on = FRAME_US * duty / 100;
        new Thread(() -> {
            String message = "PRUEBA ENVIADA";
            try {
                if (on == 0) message = "PRUEBA SIN EMISIÓN (0 %)";
                else ir.transmit(hz, on == FRAME_US ? new int[]{on} : new int[]{on, FRAME_US - on});
            }
            catch (Exception e) { message = "ERROR: " + e.getClass().getSimpleName(); }
            final String result = message;
            runOnUiThread(() -> {
                testing = false;
                lastStop = SystemClock.elapsedRealtime();
                if (!isFinishing() && !isDestroyed()) {
                    controls(false);
                    toggle.setEnabled(hasEmitter);
                    show(result, result.startsWith("ERROR") ? AMBER : CYAN);
                    countdown.setText("Prueba finalizada");
                    thermal.setText("Estado térmico: " + thermalLabel(thermalStatus()));
                }
            });
        }, "ir-test").start();
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        thermal.setText("Estado térmico: " + thermalLabel(thermalStatus()));
    }

    @Override protected void onPause() {
        resumed = false;
        if (running.get()) stop("DETENIDO AL SALIR");
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (running.get()) stop("APAGADO");
        super.onDestroy();
    }

    private void show(String s, int color) { status.setText(s); status.setTextColor(color); stateDot.setTextColor(color); }
    private int dp(int x) { return (int) (x * getResources().getDisplayMetrics().density + .5f); }
    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color); t.setLineSpacing(dp(2),1f);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }
    private void add(LinearLayout l, View v, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        l.addView(v, p);
    }
    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(18),dp(18),dp(18),dp(18));
        c.setBackground(background(PANEL,BORDER,20));
        return c;
    }
    private GradientDrawable background(int fill, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill); d.setStroke(dp(1),stroke); d.setCornerRadius(dp(radius));
        return d;
    }
    private ArrayAdapter<String> adapter(String[] labels) {
        ArrayAdapter<String> a = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, labels) {
            @Override public View getView(int p, View old, ViewGroup parent) {
                TextView t = (TextView) super.getView(p,old,parent);
                t.setTextColor(WHITE); t.setTextSize(16); t.setPadding(0,dp(9),0,dp(9));
                return t;
            }
            @Override public View getDropDownView(int p, View old, ViewGroup parent) {
                TextView t = (TextView) super.getDropDownView(p,old,parent);
                t.setTextColor(WHITE); t.setBackgroundColor(PANEL); t.setPadding(dp(12),dp(13),dp(12),dp(13));
                return t;
            }
        };
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return a;
    }
}
