package com.google.android.apps.santatracker.admin;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.apps.santatracker.BuildConfig;
import com.google.android.apps.santatracker.R;
import com.google.android.apps.santatracker.launch.StartupActivity;
import com.google.android.apps.santatracker.util.AdminClock;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Espace admin caché de SantaTrackExplor.
 * Ouverture : appui long sur le logo Santa Tracker (ou le compte à rebours), puis code PIN.
 * Simule l'heure sur ce téléphone : lancer la tournée, aller à une escale, accélérer le temps.
 */
public class AdminActivity extends Activity {

    private static final int RED = Color.rgb(0xC6, 0x28, 0x28);
    private static final int[] SPEEDS = {1, 10, 60, 300};

    private TextView mStatus;
    private int mSpeed = 1;
    private int mStops = 0;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mTick = new Runnable() {
        @Override
        public void run() {
            refreshStatus();
            mHandler.postDelayed(this, 1000);
        }
    };

    public static void open(Context context) {
        context.startActivity(new Intent(context, AdminActivity.class));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AdminClock.init(this);
        mSpeed = Math.max(1, Math.round(AdminClock.INSTANCE.getSpeed()));
        askPin();
    }

    private void askPin() {
        final EditText pin = new EditText(this);
        pin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        pin.setHint("Code PIN");
        pin.setGravity(Gravity.CENTER);
        new AlertDialog.Builder(this)
                .setTitle("Espace admin")
                .setView(pin)
                .setCancelable(false)
                .setPositiveButton("Entrer", (d, w) -> {
                    if (BuildConfig.ADMIN_PIN.equals(pin.getText().toString().trim())) {
                        buildUi();
                    } else {
                        Toast.makeText(this, "Code incorrect", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                })
                .setNegativeButton("Annuler", (d, w) -> finish())
                .show();
    }

    private void buildUi() {
        int pad = dp(16);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);
        root.setBackgroundColor(Color.WHITE);

        TextView title = new TextView(this);
        title.setText("SantaTrackExplor · admin");
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(RED);
        root.addView(title);

        mStatus = new TextView(this);
        mStatus.setTextSize(14);
        mStatus.setTextColor(Color.DKGRAY);
        mStatus.setPadding(0, dp(12), 0, dp(12));
        mStatus.setLineSpacing(0, 1.2f);
        root.addView(mStatus);

        root.addView(section("Vitesse du temps"));
        LinearLayout speeds = new LinearLayout(this);
        speeds.setOrientation(LinearLayout.HORIZONTAL);
        for (final int s : SPEEDS) {
            Button b = button("×" + s, v -> {
                mSpeed = s;
                Toast.makeText(this, "Vitesse ×" + s + " pour la prochaine action",
                        Toast.LENGTH_SHORT).show();
                refreshStatus();
            });
            speeds.addView(b, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        root.addView(speeds);

        root.addView(section("Aller à un moment de la tournée"));
        root.addView(button("Lancer la tournée maintenant",
                v -> jumpTo(AdminClock.takeoffTime() - 5000L)));
        root.addView(button("1 heure avant le départ",
                v -> jumpTo(AdminClock.takeoffTime() - 3600000L)));
        root.addView(button("Au-dessus de Paris", v -> jumpToCity("Paris")));
        root.addView(button("Au-dessus de New York", v -> jumpToCity("New York")));
        root.addView(button("Milieu de la tournée",
                v -> jumpTo(AdminClock.takeoffTime() + AdminClock.TOUR_DURATION_MS / 2)));
        root.addView(button("Retour au pôle Nord (fin)",
                v -> jumpTo(AdminClock.landingTime() - 120000L)));
        root.addView(button("Après la tournée",
                v -> jumpTo(AdminClock.landingTime() + 3600000L)));
        root.addView(button("Revenir à l'heure réelle", v -> {
            AdminClock.clear();
            restartApp("Heure réelle rétablie");
        }));

        TextView foot = new TextView(this);
        foot.setText("Itinéraire officiel Google inclus dans l'appli."
                + "\nL'heure simulée ne concerne que ce téléphone.");
        foot.setTextSize(12);
        foot.setTextColor(Color.GRAY);
        foot.setPadding(0, dp(16), 0, 0);
        root.addView(foot);

        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.setBackgroundColor(Color.WHITE);
        scroll.addView(root);
        setContentView(scroll);
        mHandler.post(mTick);
    }

    @Override
    protected void onDestroy() {
        mHandler.removeCallbacks(mTick);
        super.onDestroy();
    }

    private void jumpTo(long target) {
        AdminClock.set(target, mSpeed);
        restartApp("Heure simulée : " + format(target) + " (×" + mSpeed + ")");
    }

    private void jumpToCity(String city) {
        long t = arrivalOf(city);
        if (t <= 0) {
            Toast.makeText(this, city + " n'est pas dans l'itinéraire", Toast.LENGTH_SHORT).show();
            return;
        }
        jumpTo(t - 60000L);
    }

    private void restartApp(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        Intent i = new Intent(this, StartupActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        // Redémarre le processus pour que tout l'écran relise l'heure
        mHandler.postDelayed(() -> {
            finishAffinity();
            Runtime.getRuntime().exit(0);
        }, 600);
    }

    private void refreshStatus() {
        if (mStatus == null) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Heure réelle : ").append(format(AdminClock.realNow())).append('\n');
        if (AdminClock.INSTANCE.getActive()) {
            sb.append("Heure simulée : ").append(format(AdminClock.now()))
                    .append(" (×").append(Math.round(AdminClock.INSTANCE.getSpeed()))
                    .append(")\n");
        } else {
            sb.append("Heure simulée : non (heure réelle)\n");
        }
        sb.append("Vitesse choisie : ×").append(mSpeed).append('\n');
        sb.append("Escales : ").append(countStops()).append('\n');
        sb.append("Départ : ").append(format(AdminClock.takeoffTime())).append('\n');
        sb.append("Retour : ").append(format(AdminClock.landingTime()));
        mStatus.setText(sb.toString());
    }

    private JSONArray destinations() throws Exception {
        try (InputStream in = getResources().openRawResource(R.raw.santa_route)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            return new JSONObject(out.toString("UTF-8")).getJSONArray("destinations");
        }
    }

    private int countStops() {
        if (mStops == 0) {
            try {
                mStops = destinations().length();
            } catch (Exception e) {
                mStops = -1;
            }
        }
        return mStops;
    }

    private long arrivalOf(String city) {
        try {
            JSONArray all = destinations();
            for (int i = 0; i < all.length(); i++) {
                JSONObject d = all.getJSONObject(i);
                if (city.equalsIgnoreCase(d.optString("city"))) {
                    return d.getLong("arrival") + AdminClock.routeShift();
                }
            }
        } catch (Exception e) {
            // ignoré
        }
        return 0L;
    }

    private static String format(long t) {
        SimpleDateFormat f = new SimpleDateFormat("EEE d MMM HH:mm:ss", Locale.FRANCE);
        f.setTimeZone(TimeZone.getTimeZone("Europe/Paris"));
        return f.format(new Date(t));
    }

    private TextView section(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(15);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(Color.BLACK);
        t.setPadding(0, dp(18), 0, dp(6));
        return t;
    }

    private Button button(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        return b;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
