package org.gothfeelsss.deanon;

import android.animation.ValueAnimator;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.method.LinkMovementMethod;
import android.text.util.Linkify;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.net.Authenticator;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.PasswordAuthentication;
import java.net.Proxy;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends AppCompatActivity {
    private EditText queryInput;
    private TextView logView;
    private DotsView dotsView;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService pool = Executors.newFixedThreadPool(4);
    private SharedPreferences prefs;
    private FrameLayout rootContainer;
    private String mode = "AUTO";
    private final AtomicBoolean cancelled = new AtomicBoolean(false);
    private Button cancelBtn;
    private Button startBtn;
    private boolean darkTheme = true;
    private Proxy cachedProxy = null;
    private static final Pattern LINK_PATTERN = Pattern.compile("result__a[^>]*href=\"([^\"]+)\"[^>]*>(.*?)</a>");
    private static final Pattern TAG_PATTERN = Pattern.compile("<[^>]+>");
    private static final String DOSSIER_DIR = "dossiers";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("deanon", MODE_PRIVATE);
        mode = prefs.getString("mode", "AUTO");
        darkTheme = prefs.getBoolean("darkTheme", true);
        createNotificationChannel();
        buildRoot();
        showMain();
        checkClipboard();
        handleShareIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleShareIntent(intent);
    }

    private void handleShareIntent(Intent intent) {
        if (intent != null && Intent.ACTION_SEND.equals(intent.getAction())) {
            String text = intent.getStringExtra(Intent.EXTRA_TEXT);
            if (text != null && queryInput != null) queryInput.setText(text.trim());
        }
    }

    private void checkClipboard() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && cm.hasPrimaryClip()) {
            ClipData clip = cm.getPrimaryClip();
            if (clip != null && clip.getItemCount() > 0) {
                String text = clip.getItemAt(0).coerceToText(this).toString().trim();
                if ((text.startsWith("@") || text.matches("\\+?\\d{10,15}")) && queryInput != null) queryInput.setText(text);
            }
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null && nm.getNotificationChannel("deanon") == null) {
                nm.createNotificationChannel(new NotificationChannel("deanon", "Deanon", NotificationManager.IMPORTANCE_LOW));
            }
        }
    }

    private int bgColor() { return darkTheme ? Color.parseColor("#080808") : Color.parseColor("#F5F5F0"); }
    private int textColor() { return darkTheme ? Color.WHITE : Color.parseColor("#101010"); }
    private int subTextColor() { return darkTheme ? Color.parseColor("#DDDDDD") : Color.parseColor("#333333"); }
    private int glassColor() { return darkTheme ? Color.parseColor("#33FFFFFF") : Color.parseColor("#40FFFFFF"); }
    private int glassStroke() { return darkTheme ? Color.parseColor("#55FFFFFF") : Color.parseColor("#44000000"); }
    private int btnColor() { return darkTheme ? Color.parseColor("#2EFFFFFF") : Color.parseColor("#2E000000"); }

    private void buildRoot() {
        rootContainer = new FrameLayout(this);
        rootContainer.setBackgroundColor(bgColor());
        ImageView bg = new ImageView(this);
        bg.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bg.setImageBitmap(BitmapFactory.decodeResource(getResources(), R.drawable.ic_launcher));
        bg.setAlpha(0.16f);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            bg.setRenderEffect(RenderEffect.createBlurEffect(28f, 28f, Shader.TileMode.CLAMP));
        }
        rootContainer.addView(bg);
    }

    private LinearLayout makeGlassPanel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(36, 36, 36, 36);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(glassColor());
        bg.setCornerRadius(64f);
        bg.setStroke(3, glassStroke());
        panel.setBackground(bg);
        panel.setElevation(12f);
        return panel;
    }

    private Button makeGlassButton(String text, int textColor) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextColor(textColor);
        btn.setAllCaps(false);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(btnColor());
        bg.setCornerRadius(48f);
        bg.setStroke(2, glassStroke());
        btn.setBackground(bg);
        btn.setElevation(8f);
        btn.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) animateAlpha(v, 0.65f);
            else if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) animateAlpha(v, 1f);
            return false;
        });
        return btn;
    }

    private void animateAlpha(View v, float to) {
        ValueAnimator anim = ValueAnimator.ofFloat(v.getAlpha(), to);
        anim.setDuration(120);
        anim.addUpdateListener(a -> v.setAlpha((float) a.getAnimatedValue()));
        anim.start();
    }

    private void setScreen(LinearLayout screen) {
        rootContainer.removeViews(1, rootContainer.getChildCount() - 1);
        rootContainer.addView(screen, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(rootContainer);
    }

    private LinearLayout.LayoutParams modeLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(14, 14, 14, 14);
        return lp;
    }

    private LinearLayout.LayoutParams fullLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 10, 0, 10);
        return lp;
    }

    private void showMain() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 96, 48, 48);

        TextView title = new TextView(this);
        title.setText("@gothfeelsss");
        title.setTextColor(textColor());
        title.setTextSize(26);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, 36);
        root.addView(title);

        LinearLayout panel = makeGlassPanel();

        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);

        Button autoBtn = makeGlassButton("АВТО", textColor());
        autoBtn.setOnClickListener(v -> { mode = "AUTO"; prefs.edit().putString("mode", mode).apply(); if (logView != null) logView.setText("Режим: АВТО"); });
        modeRow.addView(autoBtn, modeLp());

        Button nickBtn = makeGlassButton("ЮЗ", textColor());
        nickBtn.setOnClickListener(v -> { mode = "NICK"; prefs.edit().putString("mode", mode).apply(); if (logView != null) logView.setText("Режим: ЮЗ"); });
        modeRow.addView(nickBtn, modeLp());

        Button phoneBtn = makeGlassButton("НОМЕР", textColor());
        phoneBtn.setOnClickListener(v -> { mode = "PHONE"; prefs.edit().putString("mode", mode).apply(); if (logView != null) logView.setText("Режим: НОМЕР"); });
        modeRow.addView(phoneBtn, modeLp());

        panel.addView(modeRow);

        LinearLayout modeRow2 = new LinearLayout(this);
        modeRow2.setOrientation(LinearLayout.HORIZONTAL);

        Button fioBtn = makeGlassButton("ФИО", textColor());
        fioBtn.setOnClickListener(v -> { mode = "FIO"; prefs.edit().putString("mode", mode).apply(); if (logView != null) logView.setText("Режим: ФИО"); });
        modeRow2.addView(fioBtn, modeLp());

        Button emailBtn = makeGlassButton("EMAIL", textColor());
        emailBtn.setOnClickListener(v -> { mode = "EMAIL"; prefs.edit().putString("mode", mode).apply(); if (logView != null) logView.setText("Режим: EMAIL"); });
        modeRow2.addView(emailBtn, modeLp());

        Button domainBtn = makeGlassButton("ДОМЕН", textColor());
        domainBtn.setOnClickListener(v -> { mode = "DOMAIN"; prefs.edit().putString("mode", mode).apply(); if (logView != null) logView.setText("Режим: ДОМЕН"); });
        modeRow2.addView(domainBtn, modeLp());

        panel.addView(modeRow2);

        queryInput = new EditText(this);
        queryInput.setHint("ЮЗ / номер / ФИО / email / домен (через запятую)");
        queryInput.setHintTextColor(darkTheme ? Color.parseColor("#88FFFFFF") : Color.parseColor("#66000000"));
        queryInput.setTextColor(textColor());
        GradientDrawable inputBg = new GradientDrawable();
        inputBg.setColor(glassColor());
        inputBg.setCornerRadius(48f);
        inputBg.setStroke(2, glassStroke());
        queryInput.setBackground(inputBg);
        queryInput.setPadding(30, 24, 30, 24);
        panel.addView(queryInput);

        startBtn = makeGlassButton("дать хуй в рот", Color.parseColor("#FF3B3B"));
        startBtn.setOnClickListener(v -> startOsint());
        panel.addView(startBtn, fullLp());

        cancelBtn = makeGlassButton("СТОП", Color.parseColor("#FF3B3B"));
        cancelBtn.setVisibility(View.GONE);
        cancelBtn.setOnClickListener(v -> {
            cancelled.set(true);
            dotsView.setVisibility(View.GONE);
            cancelBtn.setVisibility(View.GONE);
            startBtn.setEnabled(true);
            startBtn.setAlpha(1f);
            if (logView != null) logView.append("\nОтменено");
        });
        panel.addView(cancelBtn, fullLp());

        dotsView = new DotsView(this);
        dotsView.setVisibility(View.GONE);
        panel.addView(dotsView);

        Button archiveBtn = makeGlassButton("АРХИВ", textColor());
        archiveBtn.setOnClickListener(v -> showArchive());
        panel.addView(archiveBtn, fullLp());

        Button eyeBtn = makeGlassButton("ГЛАЗ АЛЛАХА", textColor());
        eyeBtn.setOnClickListener(v -> showEyeOfGod());
        panel.addView(eyeBtn, fullLp());

        Button logsBtn = makeGlassButton("ЛОГИ", textColor());
        logsBtn.setOnClickListener(v -> showLogs());
        panel.addView(logsBtn, fullLp());

        Button settingsBtn = makeGlassButton("НАСТРОЙКИ", textColor());
        settingsBtn.setOnClickListener(v -> showSettings());
        panel.addView(settingsBtn, fullLp());

        Button helpBtn = makeGlassButton("ПОМОЩЬ", textColor());
        helpBtn.setOnClickListener(v -> showHelp());
        panel.addView(helpBtn, fullLp());

        Button supportBtn = makeGlassButton("ТЕХПОДДЕРЖКА", textColor());
        supportBtn.setOnClickListener(v -> showSupport());
        panel.addView(supportBtn, fullLp());

        Button aboutBtn = makeGlassButton("О ПРИЛОЖЕНИИ", textColor());
        aboutBtn.setOnClickListener(v -> showAbout());
        panel.addView(aboutBtn, fullLp());

        Button themeBtn = makeGlassButton(darkTheme ? "СВЕТЛАЯ ТЕМА" : "ТЁМНАЯ ТЕМА", textColor());
        themeBtn.setOnClickListener(v -> {
            darkTheme = !darkTheme;
            prefs.edit().putBoolean("darkTheme", darkTheme).apply();
            buildRoot();
            showMain();
        });
        panel.addView(themeBtn, fullLp());

        root.addView(panel);

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        logView = new TextView(this);
        logView.setText("Готов");
        logView.setTextColor(subTextColor());
        logView.setPadding(24, 24, 24, 24);
        logView.setMovementMethod(LinkMovementMethod.getInstance());
        scroll.addView(logView);
        root.addView(scroll);

        setScreen(root);
    }

    private void showEyeOfGod() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 96, 48, 48);

        TextView title = new TextView(this);
        title.setText("ГЛАЗ АЛЛАХА");
        title.setTextColor(textColor());
        title.setTextSize(26);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, 36);
        root.addView(title);

        LinearLayout panel = makeGlassPanel();
        List<Dossier> all = loadAllDossiers();
        if (all.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Целей пока нет. Сначала сделай поиск.");
            empty.setTextColor(subTextColor());
            empty.setTextSize(15);
            panel.addView(empty);
        } else {
            for (Dossier d : all) {
                boolean found = d.foundCount() > 0;
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);

                TextView dot = new TextView(this);
                dot.setText(found ? "● " : "○ ");
                dot.setTextColor(found ? Color.parseColor("#4CAF50") : Color.parseColor("#FF3B3B"));
                dot.setTextSize(20);
                row.addView(dot);

                TextView name = new TextView(this);
                name.setText(d.target + " (" + d.foundCount() + "/" + d.totalCount() + ")");
                name.setTextColor(textColor());
                name.setTextSize(15);
                name.setPadding(12, 0, 0, 0);
                row.addView(name);

                panel.addView(row);

                Button open = makeGlassButton("ОТКРЫТЬ", textColor());
                open.setOnClickListener(v -> showDossier(d));
                panel.addView(open, fullLp());
            }
        }

        Button refresh = makeGlassButton("ОБНОВИТЬ", textColor());
        refresh.setOnClickListener(v -> showEyeOfGod());
        panel.addView(refresh, fullLp());

        Button backBtn = makeGlassButton("НАЗАД", textColor());
        backBtn.setOnClickListener(v -> showMain());
        panel.addView(backBtn, fullLp());

        ScrollView scroll = new ScrollView(this);
        scroll.addView(panel);
        root.addView(scroll);
        setScreen(root);
    }

    private void showDossier(Dossier d) {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 96, 48, 48);

        TextView title = new TextView(this);
        title.setText(d.target);
        title.setTextColor(textColor());
        title.setTextSize(20);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, 24);
        root.addView(title);

        LinearLayout panel = makeGlassPanel();

        TextView summary = new TextView(this);
        summary.setText("Режим: " + d.mode + "\nНайдено: " + d.foundCount() + " из " + d.totalCount());
        summary.setTextColor(subTextColor());
        summary.setTextSize(14);
        panel.addView(summary);

        for (Finding f : d.findings) {
            TextView tv = new TextView(this);
            tv.setText((f.isFound() ? "● " : "○ ") + f.source + "\n" + f.url + (f.title.isEmpty() ? "" : "\n" + f.title));
            tv.setTextColor(f.isFound() ? Color.parseColor("#4CAF50") : subTextColor());
            tv.setTextSize(14);
            tv.setPadding(12, 12, 12, 12);
            tv.setMovementMethod(LinkMovementMethod.getInstance());
            Linkify.addLinks(tv, Linkify.WEB_URLS);
            panel.addView(tv);
        }

        Button backBtn = makeGlassButton("НАЗАД", textColor());
        backBtn.setOnClickListener(v -> showEyeOfGod());
        panel.addView(backBtn, fullLp());

        ScrollView scroll = new ScrollView(this);
        scroll.addView(panel);
        root.addView(scroll);
        setScreen(root);
    }

    private void showHelp() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 96, 48, 48);
        TextView title = new TextView(this);
        title.setText("ПОМОЩЬ");
        title.setTextColor(textColor());
        title.setTextSize(24);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, 36);
        root.addView(title);
        LinearLayout panel = makeGlassPanel();
        TextView info = new TextView(this);
        info.setText("Форматы:\n\n• ЮЗ — @nick\n• НОМЕР — +79991234567\n• ФИО — Иванов Иван Иванович\n• EMAIL — mail@x.com\n• ДОМЕН — site.ru\n\nАВТО определяет тип. Несколько целей через запятую.");
        info.setTextColor(subTextColor());
        info.setTextSize(15);
        panel.addView(info);
        Button backBtn = makeGlassButton("НАЗАД", textColor());
        backBtn.setOnClickListener(v -> showMain());
        panel.addView(backBtn, fullLp());
        root.addView(panel);
        setScreen(root);
    }

    private void showSettings() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 96, 48, 48);
        TextView title = new TextView(this);
        title.setText("НАСТРОЙКИ");
        title.setTextColor(textColor());
        title.setTextSize(24);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, 36);
        root.addView(title);
        LinearLayout panel = makeGlassPanel();
        EditText timeoutInput = new EditText(this);
        timeoutInput.setText(String.valueOf(prefs.getInt("timeout", 4000)));
        timeoutInput.setTextColor(textColor());
        timeoutInput.setBackgroundColor(glassColor());
        panel.addView(timeoutInput, fullLp());
        EditText proxyInput = new EditText(this);
        proxyInput.setText(prefs.getString("proxy", ""));
        proxyInput.setHint("host:port");
        proxyInput.setTextColor(textColor());
        proxyInput.setBackgroundColor(glassColor());
        panel.addView(proxyInput, fullLp());
        EditText proxyUser = new EditText(this);
        proxyUser.setText(prefs.getString("proxyUser", ""));
        proxyUser.setHint("user");
        proxyUser.setTextColor(textColor());
        proxyUser.setBackgroundColor(glassColor());
        panel.addView(proxyUser, fullLp());
        EditText proxyPass = new EditText(this);
        proxyPass.setText(prefs.getString("proxyPass", ""));
        proxyPass.setHint("pass");
        proxyPass.setTextColor(textColor());
        proxyPass.setBackgroundColor(glassColor());
        panel.addView(proxyPass, fullLp());
        CheckBox proxyCheck = new CheckBox(this);
        proxyCheck.setText("Использовать прокси");
        proxyCheck.setTextColor(textColor());
        proxyCheck.setChecked(prefs.getBoolean("useProxy", false));
        panel.addView(proxyCheck, fullLp());
        Button saveBtn = makeGlassButton("СОХРАНИТЬ", textColor());
        saveBtn.setOnClickListener(v -> {
            try {
                prefs.edit().putInt("timeout", Integer.parseInt(timeoutInput.getText().toString().trim())).apply();
            } catch (Exception ignored) {}
            prefs.edit()
                    .putString("proxy", proxyInput.getText().toString().trim())
                    .putString("proxyUser", proxyUser.getText().toString().trim())
                    .putString("proxyPass", proxyPass.getText().toString().trim())
                    .putBoolean("useProxy", proxyCheck.isChecked())
                    .apply();
            cachedProxy = null;
            Toast.makeText(this, "Сохранено", Toast.LENGTH_SHORT).show();
        });
        panel.addView(saveBtn, fullLp());
        Button backBtn = makeGlassButton("НАЗАД", textColor());
        backBtn.setOnClickListener(v -> showMain());
        panel.addView(backBtn, fullLp());
        root.addView(panel);
        setScreen(root);
    }

    private void showAbout() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 96, 48, 48);
        TextView title = new TextView(this);
        title.setText("О ПРИЛОЖЕНИИ");
        title.setTextColor(textColor());
        title.setTextSize(24);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, 36);
        root.addView(title);
        LinearLayout panel = makeGlassPanel();
        TextView info = new TextView(this);
        info.setText("Приложение: @gothfeelsss\nВерсия: 1.5\n(это сделал далбаеб)");
        info.setTextColor(subTextColor());
        info.setTextSize(15);
        panel.addView(info);
        Button backBtn = makeGlassButton("НАЗАД", textColor());
        backBtn.setOnClickListener(v -> showMain());
        panel.addView(backBtn, fullLp());
        root.addView(panel);
        setScreen(root);
    }

    private void showSupport() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 96, 48, 48);
        TextView title = new TextView(this);
        title.setText("ТЕХПОДДЕРЖКА");
        title.setTextColor(textColor());
        title.setTextSize(24);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, 36);
        root.addView(title);
        LinearLayout panel = makeGlassPanel();
        TextView info = new TextView(this);
        info.setText("Связь с разработчиком:\n\nEmail: gothfeelss@gmail.com\nTelegram: @Djdjdjdos_bot");
        info.setTextColor(subTextColor());
        info.setTextSize(15);
        panel.addView(info);
        Button mailBtn = makeGlassButton("НАПИСАТЬ НА ПОЧТУ", Color.BLACK);
        mailBtn.setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:gothfeelss@gmail.com"))));
        panel.addView(mailBtn, fullLp());
        Button tgBtn = makeGlassButton("НАПИСАТЬ В TELEGRAM", textColor());
        tgBtn.setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/Djdjdjdos_bot"))));
        panel.addView(tgBtn, fullLp());
        Button backBtn = makeGlassButton("НАЗАД", textColor());
        backBtn.setOnClickListener(v -> showMain());
        panel.addView(backBtn, fullLp());
        root.addView(panel);
        setScreen(root);
    }

    private void showArchive() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 96, 48, 48);
        TextView title = new TextView(this);
        title.setText("АРХИВ");
        title.setTextColor(textColor());
        title.setTextSize(24);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, 36);
        root.addView(title);
        LinearLayout panel = makeGlassPanel();
        List<Dossier> all = loadAllDossiers();
        if (all.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Пока пусто");
            empty.setTextColor(subTextColor());
            panel.addView(empty);
        } else {
            for (Dossier d : all) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                Button b = makeGlassButton(d.target, textColor());
                b.setOnClickListener(v -> showDossier(d));
                row.addView(b, modeLp());
                Button del = makeGlassButton("УДАЛИТЬ", Color.parseColor("#FF3B3B"));
                del.setOnClickListener(v -> {
                    deleteDossier(d.target);
                    Toast.makeText(this, "Удалено", Toast.LENGTH_SHORT).show();
                    showArchive();
                });
                row.addView(del, modeLp());
                panel.addView(row);
            }
            Button clearAll = makeGlassButton("ОЧИСТИТЬ ВСЁ", Color.parseColor("#FF3B3B"));
            clearAll.setOnClickListener(v -> {
                deleteAllDossiers();
                showArchive();
            });
            panel.addView(clearAll, fullLp());
        }
        Button backBtn = makeGlassButton("НАЗАД", textColor());
        backBtn.setOnClickListener(v -> showMain());
        panel.addView(backBtn, fullLp());
        root.addView(panel);
        setScreen(root);
    }

    private void showLogs() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 96, 48, 48);
        TextView title = new TextView(this);
        title.setText("ЛОГИ ЗАПРОСОВ");
        title.setTextColor(textColor());
        title.setTextSize(24);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, 36);
        root.addView(title);
        LinearLayout panel = makeGlassPanel();
        File logFile = new File(getFilesDir(), "requests.log");
        List<String> lines = new ArrayList<>();
        if (logFile.exists()) {
            try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(logFile), StandardCharsets.UTF_8))) {
                String l;
                while ((l = br.readLine()) != null) lines.add(l);
            } catch (Exception ignored) {}
        }
        Collections.reverse(lines);
        if (lines.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Логов пока нет");
            empty.setTextColor(subTextColor());
            panel.addView(empty);
        } else {
            for (String line : lines) {
                TextView tv = new TextView(this);
                tv.setText(line);
                tv.setTextColor(subTextColor());
                tv.setPadding(12, 12, 12, 12);
                panel.addView(tv);
            }
            Button clearBtn = makeGlassButton("ОЧИСТИТЬ ЛОГИ", Color.parseColor("#FF3B3B"));
            clearBtn.setOnClickListener(v -> {
                logFile.delete();
                showLogs();
            });
            panel.addView(clearBtn, fullLp());
        }
        Button backBtn = makeGlassButton("НАЗАД", textColor());
        backBtn.setOnClickListener(v -> showMain());
        panel.addView(backBtn, fullLp());
        root.addView(panel);
        setScreen(root);
    }

    private String autoDetect(String query) {
        String q = query.trim();
        if (q.contains("@") && q.contains(".")) return "EMAIL";
        if (q.startsWith("@")) return "NICK";
        if (q.startsWith("+") || q.matches("\\+?\\d{10,15}")) return "PHONE";
        if (q.contains(".") && !q.contains(" ")) return "DOMAIN";
        if (q.split("\\s+").length >= 2) return "FIO";
        return "NICK";
    }

    private boolean validEmail(String email) { return android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches(); }
    private boolean validDomain(String domain) { return domain.matches("^[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$"); }

    private void startOsint() {
        String query = queryInput.getText().toString().trim();
        if (query.isEmpty()) { logView.setText("Пустой запрос"); return; }
        String[] targets = query.split(",");
        for (String t : targets) {
            String q = t.trim();
            if (q.isEmpty()) continue;
            String m = "AUTO".equals(mode) ? autoDetect(q) : mode;
            if ("PHONE".equals(m) && !q.matches("\\+?\\d{10,15}")) { logView.setText("Неверный номер: " + q); return; }
            if ("FIO".equals(m) && q.split("\\s+").length < 2) { logView.setText("ФИО: минимум фамилия и имя."); return; }
            if ("EMAIL".equals(m) && !validEmail(q)) { logView.setText("Неверный email: " + q); return; }
            if ("DOMAIN".equals(m) && !validDomain(q)) { logView.setText("Неверный домен: " + q); return; }
        }
        cancelled.set(false);
        dotsView.setVisibility(View.GONE);
        cancelBtn.setVisibility(View.VISIBLE);
        startBtn.setEnabled(false);
        startBtn.setAlpha(0.5f);
        logView.setText("Сбор...\nРежим: " + mode + "\nЦели: " + targets.length);
        handler.postDelayed(() -> { if (!cancelled.get()) dotsView.setVisibility(View.VISIBLE); }, 300);
        pool.execute(() -> {
            StringBuilder all = new StringBuilder();
            int foundTotal = 0;
            for (String t : targets) {
                if (cancelled.get()) break;
                String q = t.trim();
                if (q.isEmpty()) continue;
                String effectiveMode = "AUTO".equals(mode) ? autoDetect(q) : mode;
                Dossier d = collectOne(q, effectiveMode);
                foundTotal += d.foundCount();
                all.append(formatDossier(d)).append("\n----------------\n");
            }
            String result = all.toString();
            appendLog(query, mode, "OK");
            notifyFinished(query);
            final boolean found = foundTotal > 0;
            handler.post(() -> {
                dotsView.setVisibility(View.GONE);
                cancelBtn.setVisibility(View.GONE);
                startBtn.setEnabled(true);
                startBtn.setAlpha(1f);
                logView.setText(result);
                showResultBanner(found);
            });
        });
    }

    private void showResultBanner(boolean found) {
        String text = found ? "делом блять займись еблан" : "ну а хули ты хотел бесплатно же";
        Toast toast = Toast.makeText(this, text, Toast.LENGTH_SHORT);
        toast.setGravity(Gravity.CENTER, 0, 0);
        View view = toast.getView();
        if (view != null) {
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(found ? Color.parseColor("#2E7D32") : Color.parseColor("#C62828"));
            bg.setCornerRadius(36f);
            bg.setStroke(2, Color.parseColor("#FFFFFF"));
            view.setBackground(bg);
            if (view instanceof android.view.ViewGroup) {
                android.view.ViewGroup vg = (android.view.ViewGroup) view;
                if (vg.getChildCount() > 0 && vg.getChildAt(0) instanceof TextView) {
                    TextView tv = (TextView) vg.getChildAt(0);
                    tv.setTextColor(Color.WHITE);
                    tv.setTextSize(16f);
                }
            }
        }
        toast.show();
    }

    private Dossier collectOne(String query, String effectiveMode) {
        Dossier d = new Dossier(query, effectiveMode);
        try {
            if ("NICK".equals(effectiveMode)) {
                String nick = query.startsWith("@") ? query.substring(1) : query;
                collectNick(nick, d);
                collectTelegram("@" + nick, d);
            } else if ("PHONE".equals(effectiveMode)) {
                collectPhone(query, d);
            } else if ("FIO".equals(effectiveMode)) {
                collectFio(query, d);
            } else if ("EMAIL".equals(effectiveMode)) {
                collectEmail(query, d);
            } else if ("DOMAIN".equals(effectiveMode)) {
                collectDomain(query, d);
            }
        } catch (Exception e) {
            d.findings.add(new Finding("error", "", "error", "", e.getMessage()));
        }
        saveDossier(d);
        return d;
    }

    private String formatDossier(Dossier d) {
        StringBuilder sb = new StringBuilder();
        sb.append("Цель: ").append(d.target).append("\nРежим: ").append(d.mode).append("\n");
        sb.append("Найдено: ").append(d.foundCount()).append(" из ").append(d.totalCount()).append("\n\n");
        for (Finding f : d.findings) {
            sb.append(f.isFound() ? "● " : "○ ").append(f.source).append("\n");
            if (f.url != null && !f.url.isEmpty()) sb.append("  ").append(f.url).append("\n");
            if (f.title != null && !f.title.isEmpty()) sb.append("  ").append(f.title).append("\n");
        }
        return sb.toString();
    }

    private void collectNick(String nick, Dossier d) {
        String[] sites = {
                "https://github.com/", "https://instagram.com/", "https://t.me/", "https://vk.com/",
                "https://tiktok.com/@", "https://twitter.com/", "https://www.reddit.com/user/",
                "https://www.twitch.tv/", "https://steamcommunity.com/id/", "https://www.pinterest.com/",
                "https://www.threads.net/@", "https://www.youtube.com/@", "https://www.behance.net/",
                "https://dribbble.com/", "https://medium.com/@", "https://soundcloud.com/",
                "https://pastebin.com/u/", "https://www.tumblr.com/"
        };
        for (String base : sites) {
            if (cancelled.get()) return;
            String site = base + nick;
            try {
                HttpURLConnection c = openConn(site);
                c.setRequestMethod("HEAD");
                int code = c.getResponseCode();
                d.findings.add(new Finding(base.replace("https://", "").replace("/", ""), site,
                        code == 200 ? "found" : "not_found", "", ""));
                c.disconnect();
            } catch (Exception e) {
                d.findings.add(new Finding(base.replace("https://", "").replace("/", ""), site, "error", "", ""));
            }
        }
    }

    private void collectTelegram(String username, Dossier d) {
        if (cancelled.get()) return;
        String clean = username.replace("@", "");
        String site = "https://t.me/" + clean;
        try {
            HttpURLConnection c = openConn(site);
            int code = c.getResponseCode();
            if (code == 200) {
                BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream()));
                StringBuilder html = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) html.append(line);
                br.close();
                d.findings.add(new Finding("telegram", site, "found",
                        extractMeta(html.toString(), "og:title"),
                        extractMeta(html.toString(), "og:description")));
            } else {
                d.findings.add(new Finding("telegram", site, "not_found", "", ""));
            }
            c.disconnect();
        } catch (Exception e) {
            d.findings.add(new Finding("telegram", site, "error", "", e.getMessage()));
        }
    }

    private void collectPhone(String phone, Dossier d) {
        String clean = phone.replaceAll("[^0-9]", "");
        String[] queries = {clean + " telegram", clean + " vk", clean + " instagram", clean + " имя фамилия", clean + " дтп суд штраф"};
        for (String q : queries) {
            if (cancelled.get()) return;
            collectDuck(q, "ddg", d);
        }
        d.findings.add(new Finding("telegram", "https://t.me/+" + clean, "manual", "", "проверить вручную"));
    }

    private void collectFio(String fio, Dossier d) {
        String[] parts = fio.trim().split("\\s+");
        if (parts.length < 2) return;
        String surname = parts[0], name = parts[1], patronymic = parts.length > 2 ? parts[2] : "";
        String[] queries = {
                fio, surname + " " + name + " " + patronymic + " родители",
                surname + " " + name + " " + patronymic + " мать отец",
                surname + " " + name + " телефон", surname + " " + name + " vk",
                surname + " " + name + " одноклассники", surname + " " + name + " суд",
                surname + " " + name + " приставы", surname + " " + patronymic,
                "site:fssp.gov.ru " + surname + " " + name,
                "site:bsr.sudrf.ru " + surname + " " + name,
                "site:gosuslugi.ru " + surname + " " + name
        };
        for (String q : queries) {
            if (cancelled.get()) return;
            collectDuck(q, "ddg", d);
        }
    }

    private void collectEmail(String email, Dossier d) {
        try {
            HttpURLConnection c = openConn("https://haveibeenpwned.com/api/v3/breachedaccount/" + URLEncoder.encode(email, "UTF-8"));
            c.setRequestProperty("User-Agent", "OSINT-Tool");
            int code = c.getResponseCode();
            d.findings.add(new Finding("hibp", "https://haveibeenpwned.com", code == 200 ? "found" : "not_found", "", ""));
            c.disconnect();
        } catch (Exception e) {
            d.findings.add(new Finding("hibp", "", "error", "", e.getMessage()));
        }
        if (!cancelled.get()) collectDuck(email, "ddg", d);
    }

    private void collectDomain(String domain, Dossier d) {
        try {
            HttpURLConnection c = openConn("https://dns.google/resolve?name=" + domain + "&type=A");
            int code = c.getResponseCode();
            d.findings.add(new Finding("dns", "https://dns.google/resolve?name=" + domain, code == 200 ? "found" : "error", "", ""));
            c.disconnect();
        } catch (Exception e) {
            d.findings.add(new Finding("dns", "", "error", "", e.getMessage()));
        }
        d.findings.add(new Finding("whois", "https://who.is/whois/" + domain, "manual", "", ""));
    }

    private void collectDuck(String q, String source, Dossier d) {
        if (cancelled.get()) return;
        try {
            HttpURLConnection c = openWithRetry("https://html.duckduckgo.com/html/?q=" + URLEncoder.encode(q, "UTF-8"));
            int code = c.getResponseCode();
            if (code == 200) {
                BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream()));
                StringBuilder html = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) html.append(line);
                br.close();
                Matcher m = LINK_PATTERN.matcher(html.toString());
                int count = 0;
                while (m.find() && count < 5) {
                    String link = m.group(1);
                    String title = TAG_PATTERN.matcher(m.group(2)).replaceAll("").trim();
                    d.findings.add(new Finding(source + ": " + q, link, "found", title, ""));
                    count++;
                }
                if (count == 0) d.findings.add(new Finding(source + ": " + q, "", "not_found", "", ""));
            }
            c.disconnect();
        } catch (Exception e) {
            d.findings.add(new Finding(source + ": " + q, "", "error", "", e.getMessage()));
        }
    }

    private void notifyFinished(String query) {
        try {
            NotificationManager nm = getSystemService(NotificationManager.class);
            Intent i = new Intent(this, MainActivity.class);
            i.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent pi = PendingIntent.getActivity(this, 0, i,
                    PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0));
            Notification n = new Notification.Builder(this, "deanon")
                    .setContentTitle("Поиск завершён")
                    .setContentText(query)
                    .setSmallIcon(R.drawable.ic_launcher)
                    .setContentIntent(pi)
                    .build();
            if (nm != null) nm.notify(1, n);
        } catch (Exception ignored) {}
    }

    private void appendLog(String query, String mode, String status) {
        try {
            String ts = new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(new Date());
            File logFile = new File(getFilesDir(), "requests.log");
            try (FileOutputStream fos = new FileOutputStream(logFile, true)) {
                fos.write((ts + " | " + mode + " | " + query + " | " + status + "\n").getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }

    private Proxy getProxy() {
        boolean useProxy = prefs.getBoolean("useProxy", false);
        String proxyStr = prefs.getString("proxy", "");
        if (!useProxy || proxyStr.isEmpty() || !proxyStr.contains(":")) return null;
        if (cachedProxy != null) return cachedProxy;
        String[] parts = proxyStr.split(":");
        cachedProxy = new Proxy(Proxy.Type.HTTP, new InetSocketAddress(parts[0], Integer.parseInt(parts[1])));
        return cachedProxy;
    }

    private HttpURLConnection openConn(String urlStr) throws Exception {
        URL u = new URL(urlStr);
        int timeout = prefs.getInt("timeout", 4000);
        Proxy proxy = getProxy();
        HttpURLConnection c = proxy != null ? (HttpURLConnection) u.openConnection(proxy) : (HttpURLConnection) u.openConnection();
        String user = prefs.getString("proxyUser", "");
        String pass = prefs.getString("proxyPass", "");
        if (proxy != null && !user.isEmpty()) {
            Authenticator.setDefault(new Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(user, pass.toCharArray());
                }
            });
        }
        c.setConnectTimeout(timeout);
        c.setReadTimeout(timeout);
        c.setRequestProperty("User-Agent", "Mozilla/5.0");
        return c;
    }

    private HttpURLConnection openWithRetry(String urlStr) throws Exception {
        int attempt = 0;
        while (attempt < 3) {
            HttpURLConnection c = openConn(urlStr);
            int code = c.getResponseCode();
            if (code == 429 || code == 403) {
                c.disconnect();
                Thread.sleep(1500L * (attempt + 1));
                attempt++;
                continue;
            }
            return c;
        }
        return openConn(urlStr);
    }

    private String extractMeta(String html, String property) {
        String marker = "property=\"" + property + "\" content=\"";
        int idx = html.indexOf(marker);
        if (idx == -1) return "";
        int start = idx + marker.length();
        int end = html.indexOf("\"", start);
        return end == -1 ? "" : html.substring(start, end);
    }

    private File dossierDir() {
        File dir = new File(getFilesDir(), DOSSIER_DIR);
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private String dossierKey(String target) {
        return target.replaceAll("[^a-zA-Z0-9@._+-]", "_");
    }

    private void saveDossier(Dossier d) {
        try {
            JSONObject o = new JSONObject();
            o.put("target", d.target);
            o.put("mode", d.mode);
            o.put("created", d.created);
            o.put("updated", System.currentTimeMillis());
            JSONArray arr = new JSONArray();
            for (Finding f : d.findings) {
                JSONObject fo = new JSONObject();
                fo.put("source", f.source);
                fo.put("url", f.url);
                fo.put("status", f.status);
                fo.put("title", f.title == null ? "" : f.title);
                fo.put("note", f.note == null ? "" : f.note);
                fo.put("timestamp", f.timestamp);
                arr.put(fo);
            }
            o.put("findings", arr);
            File out = new File(dossierDir(), dossierKey(d.target) + ".json");
            try (FileOutputStream fos = new FileOutputStream(out)) {
                fos.write(o.toString(2).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }

    private Dossier loadDossier(String target) {
        try {
            File in = new File(dossierDir(), dossierKey(target) + ".json");
            if (!in.exists()) return null;
            FileInputStream fis = new FileInputStream(in);
            byte[] buf = new byte[(int) in.length()];
            int r = fis.read(buf);
            fis.close();
            JSONObject o = new JSONObject(new String(buf, 0, r, StandardCharsets.UTF_8));
            Dossier d = new Dossier(o.getString("target"), o.getString("mode"));
            d.created = o.optLong("created");
            d.updated = o.optLong("updated");
            JSONArray arr = o.optJSONArray("findings");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject fo = arr.getJSONObject(i);
                    Finding f = new Finding(fo.optString("source"), fo.optString("url"),
                            fo.optString("status"), fo.optString("title"), fo.optString("note"));
                    f.timestamp = fo.optLong("timestamp");
                    d.findings.add(f);
                }
            }
            return d;
        } catch (Exception e) {
            return null;
        }
    }

    private List<Dossier> loadAllDossiers() {
        List<Dossier> out = new ArrayList<>();
        File[] files = dossierDir().listFiles();
        if (files == null) return out;
        for (File f : files) {
            if (!f.getName().endsWith(".json")) continue;
            String target = f.getName().replace(".json", "").replace("_", " ");
            Dossier d = loadDossier(target);
            if (d != null) out.add(d);
        }
        return out;
    }

    private void deleteDossier(String target) {
        new File(dossierDir(), dossierKey(target) + ".json").delete();
    }

    private void deleteAllDossiers() {
        File[] files = dossierDir().listFiles();
        if (files != null) for (File f : files) f.delete();
    }

    private static class Finding {
        String source, url, status, title, note;
        long timestamp;

        Finding(String source, String url, String status, String title, String note) {
            this.source = source;
            this.url = url;
            this.status = status;
            this.title = title;
            this.note = note;
            this.timestamp = System.currentTimeMillis();
        }

        boolean isFound() { return "found".equalsIgnoreCase(status); }
    }

    private static class Dossier {
        String target, mode;
        long created, updated;
        List<Finding> findings = new ArrayList<>();

        Dossier(String target, String mode) {
            this.target = target;
            this.mode = mode;
            this.created = System.currentTimeMillis();
            this.updated = created;
        }

        int foundCount() {
            int c = 0;
            for (Finding f : findings) if (f.isFound()) c++;
            return c;
        }

        int totalCount() { return findings.size(); }
    }

    private static class DotsView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int phase = 0;
        private final Handler h = new Handler(Looper.getMainLooper());
        private final Runnable tick = new Runnable() {
            @Override
            public void run() {
                phase = (phase + 1) % 3;
                invalidate();
                h.postDelayed(this, 250);
            }
        };

        public DotsView(Context context) {
            super(context);
            paint.setColor(Color.WHITE);
            paint.setStyle(Paint.Style.FILL);
            setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 70));
            h.post(tick);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float r = 7f;
            float gap = 24f;
            for (int i = 0; i < 3; i++) {
                float x = cx + (i - 1) * gap;
                paint.setAlpha(i == phase ? 255 : (i == (phase + 1) % 3 ? 140 : 60));
                canvas.drawCircle(x, cy, r, paint);
            }
        }
    }
}
