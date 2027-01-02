package com.crowja.damiupos;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.Lifecycle;

import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.db.UserDao;
import com.crowja.damiupos.sync.LocationReporter;
import com.crowja.damiupos.sync.SyncApi;
import com.crowja.damiupos.sync.SyncScheduler;
import com.crowja.damiupos.sync.SyncSettings;
import com.crowja.damiupos.util.IssueDutyLogic;
import com.crowja.damiupos.util.ThemeColors;
import com.crowja.damiupos.wa.WaShare;
import com.google.android.material.button.MaterialButton;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 📋 Wizard "Bereskan Masalah": masalah yang wajib diselesaikan staf ini, satu per satu, dengan ringkasan dan chat-nya,
 * lalu dijawab "sudah selesai" atau "selesaikan besok". Daftarnya dihitung server ({@code /api/masalah/wajib}); saat Pulang
 * ikut memuat masalah yang hari ini tak ada penanggung jawabnya, supaya tak ada yang terlewat.
 *
 * <p>{@link #EXTRA_REQUIRED} = dibuka oleh tombol Pulang: RESULT_OK berarti semua sudah dijawab (atau memang tak ada),
 * selain itu Pulang batal. Tanpa itu dibuka dari menu Masalah dan boleh ditutup kapan saja.</p>
 *
 * <p>{@link #EXTRA_MASUK} = sesudah absen Masuk ({@link #askMissed}), bagi yang terakhir kerja tidak menekan Pulang:
 * jawabannya "sudah selesai" atau "kerjakan hari ini", dan layarnya tak bisa dilewati selama ada sinyal.</p>
 */
public class IssueDutyActivity extends AppCompatActivity {

    public static final String EXTRA_REQUIRED = "issue_duty_required";
    /** Dibuka sesudah absen Masuk: masalah yang terlewat karena terakhir kerja tidak menekan Pulang. */
    public static final String EXTRA_MASUK = "issue_duty_masuk";
    /** Jeda sebelum mencoba lagi bila server tak terjangkau, supaya tak diulang di tiap buka layar. */
    private static final long MISSED_RETRY_MS = 60_000L;
    /** Jeda sesudah staf memilih "kerja dulu" karena jawabannya tak bisa dimuat atau disimpan. */
    private static final long WORK_FIRST_MS = 10 * 60_000L;

    private static final int C_TEXT = 0xFF212121;
    private static final int C_MUTED = 0xFF616161;
    private static final int C_RED = 0xFFB71C1C;
    private static final int C_GREEN = 0xFF1B5E20;
    private static final int C_ORANGE = 0xFFE65100;
    /** Pesan chat yang langsung tampil; sisanya dibuka lewat ketukan. */
    private static final int CHAT_SHOWN = 8;

    private SyncSettings cfg;
    private String staffUuid;
    private static boolean missedChecking;
    private static long missedNotBefore;
    /** Jeda di atas hanya untuk staf ini; rekan yang Masuk sesudahnya di HP yang sama tetap ditanya. */
    private static long missedPausedUser;
    /** Layar utama yang terakhir tampil; layar yang memulai pemeriksaan bisa sudah diganti saat jawabannya datang. */
    private static WeakReference<AppCompatActivity> missedHost = new WeakReference<>(null);

    private boolean required;
    /** Mode Masuk; {@link #required} juga benar. */
    private boolean masuk;
    private String lastDay = "";
    /** Jawaban terakhir gagal tersimpan dan bukan karena isinya: di mode Masuk ini satu-satunya jalan untuk kerja dulu. */
    private boolean cannotSave;
    private int noteMin = IssueDutyLogic.NOTE_MIN;

    private final List<JSONObject> items = new ArrayList<>();
    private final List<String> staffNames = new ArrayList<>();
    /** Tulisan yang belum terkirim per masalah, supaya tak hilang saat gagal kirim atau dilewati. */
    private final Map<String, String> drafts = new HashMap<>();
    private int answered;
    private int total;
    private int chatSeq;
    private boolean chatReady;
    private boolean sending;
    private boolean leftScreen;

    private TextView step;
    private ProgressBar bar;
    private ScrollView scroll;
    private LinearLayout body;
    private LinearLayout chatBox;
    private LinearLayout footer;
    private MaterialButton btnDone;
    private MaterialButton btnLater;
    private MaterialButton btnSkip;

    /** Perlu ditanyakan ke server sebelum Pulang? Yang mengisi galon tak memegang pesanan. */
    public static boolean needed(Context ctx) {
        return new SyncSettings(new SettingsDao(DatabaseHelper.getInstance(ctx))).isEnrolled()
                && !UserDao.isCurrentUserPengisian(ctx) && LocationReporter.currentStaffUuid(ctx) != null;
    }

    public static Intent forPulang(Context ctx) {
        return new Intent(ctx, IssueDutyActivity.class).putExtra(EXTRA_REQUIRED, true);
    }

    /**
     * Dari onResume layar utama: sesudah absen Masuk, tanyakan masalah yang terlewat. Diperiksa di latar belakang dulu,
     * jadi yang tak punya masalah terlewat tak melihat apa-apa. Tanpa sinyal: dicoba lagi begitu tersambung.
     */
    public static void askMissed(AppCompatActivity a) {
        missedHost = new WeakReference<>(a);
        final SettingsDao dao = new SettingsDao(DatabaseHelper.getInstance(a));
        final SyncSettings cfg = new SyncSettings(dao);
        final long uid = dao.getCurrentUserId();
        if (uid <= 0 || cfg.getMissedDutyUser() != uid || missedChecking || !needed(a)) return;
        if (onTheRoad(dao, cfg) || missedPausedUser == uid && System.currentTimeMillis() < missedNotBefore) return;
        final String staff = LocationReporter.currentStaffUuid(a);
        missedChecking = true;
        new Thread(() -> {
            int found = IssueDutyLogic.UNKNOWN;
            try {
                found = missedCount(new SyncApi(cfg).issueDutyMissed(staff));
            } catch (SyncApi.SyncException e) {
                if (IssueDutyLogic.passOnError(e.code)) found = 0;
            } catch (Exception ignored) {   // tanpa sinyal
            }
            final int n = found;
            new Handler(Looper.getMainLooper()).post(() -> {
                missedChecking = false;
                if (n == IssueDutyLogic.UNKNOWN) pauseMissed(uid, MISSED_RETRY_MS);
                if (n == 0 && cfg.getMissedDutyUser() == uid) cfg.clearMissedDuty();
                AppCompatActivity now = missedHost.get();
                // Layarnya tak lagi di depan, atau rit baru saja mulai: tanyakan saat layar utama dibuka lagi.
                if (n <= 0 || now == null || !now.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)
                        || dao.getCurrentUserId() != uid || onTheRoad(dao, cfg)) return;
                now.startActivity(new Intent(now, IssueDutyActivity.class).putExtra(EXTRA_REQUIRED, true).putExtra(EXTRA_MASUK, true)
                        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP));
            });
        }, "masalah-masuk").start();
    }

    private static void pauseMissed(long uid, long ms) {
        missedPausedUser = uid;
        missedNotBefore = System.currentTimeMillis() + ms;
    }

    /** Rit dimulai sesudah Masuk: jangan menutup layar antar. Sisa rit kemarin yang belum ditutup tak dihitung. */
    private static boolean onTheRoad(SettingsDao dao, SyncSettings cfg) {
        return IssueDutyLogic.hasNewRun(dao.getDeliveryRunningTrxIds(), cfg.getMissedDutyOldRun());
    }

    private static int missedCount(JSONObject res) {
        JSONArray a = res.optJSONArray("items");
        return IssueDutyLogic.missedCount(res.optString("saat"), res.optBoolean("required", false), a == null ? 0 : a.length());
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        cfg = new SyncSettings(new SettingsDao(DatabaseHelper.getInstance(this)));
        staffUuid = LocationReporter.currentStaffUuid(this);
        required = getIntent().getBooleanExtra(EXTRA_REQUIRED, false);
        masuk = getIntent().getBooleanExtra(EXTRA_MASUK, false);
        setTitle("📋 Bereskan Masalah");
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        setContentView(buildRoot());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                askLeave();
            }
        });
        load();
    }

    @Override
    public boolean onSupportNavigateUp() {
        askLeave();
        return true;
    }

    @Override
    protected void onPause() {
        super.onPause();
        leftScreen = true;
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Kembali dari chat / WhatsApp: jawaban konsumen yang baru masuk ikut tampil.
        if (leftScreen && !items.isEmpty() && !sending) loadChat(items.get(0));
        leftScreen = false;
    }

    private void askLeave() {
        if (!required || items.isEmpty()) {
            setResult(RESULT_CANCELED);
            finish();
            return;
        }
        if (masuk) {
            AlertDialog.Builder b = new AlertDialog.Builder(this)
                    .setTitle("Jawab dulu, ya")
                    .setMessage(IssueDutyLogic.missedLeaveText(items.size()))
                    .setPositiveButton("Lanjut jawab", null);
            if (cannotSave) b.setNegativeButton("Belum bisa tersimpan, kerja dulu", (d, w) -> workFirst());
            b.show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Batal pulang?")
                .setMessage("Masih ada " + items.size() + " masalah yang belum kamu jawab. Yang sudah dijawab tetap tersimpan.")
                .setPositiveButton("Lanjut jawab", null)
                .setNegativeButton("Batal pulang", (d, w) -> {
                    setResult(RESULT_CANCELED);
                    finish();
                })
                .show();
    }

    /** Mode Masuk saat server tak bisa dihubungi: mulai kerja dulu, lalu ditanyakan lagi nanti. */
    private void workFirst() {
        pauseMissed(new SettingsDao(DatabaseHelper.getInstance(this)).getCurrentUserId(), WORK_FIRST_MS);
        setResult(RESULT_CANCELED);
        finish();
    }

    // ------------------------------------------------------------------ memuat

    private void load() {
        footer.setVisibility(View.GONE);
        step.setText(masuk ? "Memeriksa masalah yang terlewat…" : required ? "Memeriksa masalah sebelum pulang…" : "Memuat masalahmu…");
        bar.setIndeterminate(true);
        body.removeAllViews();
        new Thread(() -> {
            JSONObject res = null;
            int code = 0;
            String msg = null;
            try {
                SyncApi api = new SyncApi(cfg);
                res = masuk ? api.issueDutyMissed(staffUuid) : api.issueDuty(staffUuid, !required);
            } catch (SyncApi.SyncException e) {
                code = e.code;
                msg = e.serverMessage();
            } catch (Exception ignored) {   // tanpa sinyal
            }
            final JSONObject fRes = res;
            final int fCode = code;
            final String fMsg = msg;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (fRes != null) onLoaded(fRes);
                else if (required && IssueDutyLogic.passOnError(fCode)) pass();
                else showLoadError(fMsg);
            });
        }, "masalah-wajib").start();
    }

    private void onLoaded(JSONObject res) {
        items.clear();
        staffNames.clear();
        noteMin = Math.max(1, res.optInt("note_min", IssueDutyLogic.NOTE_MIN));
        JSONArray a = res.optJSONArray("items");
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && !str(o, "key").isEmpty()) items.add(o);
        }
        staffNames.addAll(strings(res.optJSONArray("staff")));
        lastDay = str(res, "last_day");
        if (masuk ? missedCount(res) == 0 : required && (!res.optBoolean("required", false) || items.isEmpty())) {
            pass();
            return;
        }
        answered = 0;
        total = items.size();
        show();
    }

    private void pass() {
        if (masuk) cfg.clearMissedDuty();
        setResult(RESULT_OK);
        finish();
    }

    private void showLoadError(@Nullable String serverMessage) {
        step.setText("Masalahmu belum bisa dimuat");
        bar.setIndeterminate(false);
        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle("Tidak tersambung ke server")
                .setCancelable(false)
                .setPositiveButton("Coba lagi", (d, w) -> load())
                .setNegativeButton(masuk ? "Kerja dulu" : required ? "Batal pulang" : "Tutup", (d, w) -> {
                    if (masuk) {
                        workFirst();
                        return;
                    }
                    setResult(RESULT_CANCELED);
                    finish();
                });
        String why = serverMessage != null ? serverMessage : "Periksa internet HP ini.";
        if (masuk) {
            b.setMessage(why + "\n\nKalau memang tidak ada sinyal, kamu boleh mulai kerja. Masalah yang terlewat ditanyakan lagi begitu HP ini tersambung.");
        } else if (required) {
            b.setMessage(why + "\n\nKalau memang tidak ada sinyal, kamu boleh pulang. Masalah yang belum dijawab tetap atas namamu dan ditanyakan lagi saat Pulang berikutnya.");
            b.setNeutralButton("Pulang tanpa sinyal", (d, w) -> pass());
        } else {
            b.setMessage(why);
        }
        b.show();
    }

    // ------------------------------------------------------------------ satu masalah

    private void show() {
        bar.setIndeterminate(false);
        bar.setMax(Math.max(1, total));
        bar.setProgress(answered);
        body.removeAllViews();
        if (items.isEmpty()) {
            finished();
            return;
        }
        final JSONObject o = items.get(0);
        step.setText(IssueDutyLogic.progress(answered, total));
        footer.setVisibility(View.VISIBLE);
        btnSkip.setVisibility(items.size() > 1 ? View.VISIBLE : View.GONE);
        scroll.scrollTo(0, 0);

        if (masuk && answered == 0) {
            body.addView(text(IssueDutyLogic.missedIntro(lastDay), 13f, C_MUTED));
        } else if (required && answered == 0) {
            body.addView(text("Sebelum pulang, jawab dulu masalahmu, juga masalah yang hari ini belum ada yang menangani. Baca ringkasan dan chat-nya. Kalau belum jelas, tanya konsumen atau staf lain.", 13f, C_MUTED));
        }

        LinearLayout head = card(0xFFFFF8E1, 0xFFEF6C00);
        head.addView(bold(join(strings(o.optJSONArray("labels")), "\n"), 13f, C_ORANGE));
        head.addView(bold(str(o, "customer"), 18f, C_TEXT));
        String phone = str(o, "phone");
        head.addView(text("🕒 " + str(o, "at") + (phone.isEmpty() ? "" : "   📞 " + phone), 13f, C_MUTED));
        JSONObject order = o.optJSONObject("order");
        if (order != null) {
            head.addView(text("🧾 " + str(order, "text"), 13f, C_TEXT));
            head.addView(bold(str(order, "state"), 13f, C_GREEN));
        }
        int delays = o.optInt("delays", 0);
        if (delays > 0) head.addView(bold("⏰ Sudah ditunda " + delays + " kali", 13f, C_RED));
        String shared = IssueDutyLogic.sharedText(str(o, "shared"));
        if (!shared.isEmpty()) head.addView(text("🙋 " + shared, 13f, C_TEXT));
        body.addView(head);

        String about = str(o, "about");
        if (!about.isEmpty()) {
            LinearLayout what = section("ℹ️ Ini soal apa?");
            what.addView(text(about, 15f, C_TEXT));
            String doneWhen = str(o, "done_when");
            if (!doneWhen.isEmpty()) what.addView(bold("✅ " + doneWhen, 14f, C_GREEN));
            String onlyLater = str(o, "only_later");
            if (!onlyLater.isEmpty()) what.addView(bold("🔒 " + onlyLater, 14f, C_RED));
        }

        LinearLayout sum = section("📋 Ringkasan masalah");
        List<String> points = strings(o.optJSONArray("summary"));
        sum.addView(text(points.isEmpty() ? "Belum ada ringkasan dari Agen AI. Baca chat di bawah untuk tahu masalahnya." : bullets(points), 15f, C_TEXT));
        String brief = str(o, "brief");
        if (!brief.isEmpty()) {
            String briefTitle = str(o, "brief_title");
            sum.addView(bold(briefTitle.isEmpty() ? "Keterangan tambahan" : briefTitle, 13f, C_MUTED));
            sum.addView(text(brief, 14f, C_TEXT));
        }

        LinearLayout chat = section("💬 Chat terakhir");
        chatBox = new LinearLayout(this);
        chatBox.setOrientation(LinearLayout.VERTICAL);
        chat.addView(chatBox);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        if (canOpenChat(o)) row.addView(small("💬 Chat lengkap", v -> openChat(o)), weight());
        if (!phone.isEmpty()) {
            row.addView(small("WhatsApp", v -> DeliveryQueueActivity.openWhatsApp(this, phone, "")), weight());
            row.addView(small("📞 Telepon", v -> dial(phone)), weight());
        }
        if (row.getChildCount() > 0) chat.addView(row);

        people(o, order);
        listSection("💡 Saran", o.optJSONArray("advice"));
        listSection("🕘 Riwayat penanganan", o.optJSONArray("history"));

        loadChat(o);
    }

    /** Siapa yang bisa ditanya, lengkap dengan perannya di pesanan ini. */
    private void people(final JSONObject o, @Nullable final JSONObject order) {
        JSONArray a = o.optJSONArray("people");
        if (a == null || a.length() == 0) return;
        LinearLayout box = section("👥 Yang tahu ceritanya");
        for (int i = 0; i < a.length(); i++) {
            JSONObject p = a.optJSONObject(i);
            if (p == null) continue;
            final String name = str(p, "name");
            final String phone = str(p, "phone");
            boolean me = p.optBoolean("me", false);
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.addView(text((me ? "Kamu" : name) + " · " + str(p, "why"), 14f, C_TEXT), new LinearLayout.LayoutParams(0, -2, 1f));
            if (!me && !phone.isEmpty()) {
                String receipt = order == null ? "" : str(order, "text").split(" · ")[0];
                String problem = bullets(strings(o.optJSONArray("summary")));
                r.addView(small("Tanya", v -> DeliveryQueueActivity.openWhatsApp(this, phone,
                        IssueDutyLogic.askStaff(name, str(o, "customer"), receipt, problem))));
            }
            box.addView(r);
        }
    }

    private void listSection(String title, @Nullable JSONArray a) {
        List<String> l = strings(a);
        if (!l.isEmpty()) section(title).addView(text(bullets(l), 14f, C_TEXT));
    }

    // ------------------------------------------------------------------ chat

    private void loadChat(final JSONObject o) {
        final int seq = ++chatSeq;
        setChatReady(false);
        if (chatBox.getChildCount() == 0) chatBox.addView(text("Memuat chat…", 14f, C_MUTED));
        new Thread(() -> {
            JSONObject res = null;
            try {
                res = new SyncApi(cfg).issueDutyChat(str(o, "key"), staffUuid);
            } catch (Exception ignored) {
            }
            final JSONObject fRes = res;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || seq != chatSeq) return;
                renderChat(fRes, false);
                setChatReady(true);
            });
        }, "masalah-chat").start();
    }

    private void renderChat(@Nullable final JSONObject res, boolean all) {
        chatBox.removeAllViews();
        if (res == null) {
            chatBox.addView(text("Chat belum bisa dimuat. Buka chat lengkap atau WhatsApp-nya dulu sebelum menjawab.", 14f, C_RED));
            return;
        }
        JSONArray a = res.optJSONArray("lines");
        int n = a == null ? 0 : a.length();
        int from = all ? 0 : Math.max(0, n - CHAT_SHOWN);
        if (from > 0) chatBox.addView(small("Lihat " + from + " pesan sebelumnya", v -> renderChat(res, true)));
        for (int i = from; i < n; i++) {
            JSONObject m = a.optJSONObject(i);
            if (m != null) chatBox.addView(bubble(m));
        }
        String note = str(res, "note");
        if (!note.isEmpty()) chatBox.addView(text(note, 13f, C_MUTED));
    }

    private View bubble(JSONObject m) {
        boolean out = m.optBoolean("out", false);
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(10), dp(6), dp(10), dp(6));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(out ? 0xFFDCF8C6 : 0xFFF1F3F4);
        bg.setCornerRadius(dp(10));
        b.setBackground(bg);
        b.addView(bold(str(m, "who") + " · " + str(m, "at"), 11f, C_MUTED));
        TextView t = text(str(m, "text"), 14f, C_TEXT);
        t.setPadding(0, 0, 0, 0);
        b.addView(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.gravity = out ? Gravity.END : Gravity.START;
        lp.setMargins(out ? dp(36) : 0, dp(3), out ? 0 : dp(36), dp(3));
        b.setLayoutParams(lp);
        return b;
    }

    private boolean canOpenChat(JSONObject o) {
        JSONObject c = o.optJSONObject("chat");
        return c != null && (o.optJSONObject("order") != null && !"wa".equals(str(c, "mode"))
                || !str(c, "account").isEmpty() && WaShare.waJid(str(o, "phone")) != null);
    }

    private void openChat(JSONObject o) {
        JSONObject c = o.optJSONObject("chat");
        JSONObject order = o.optJSONObject("order");
        String mode = str(c, "mode");
        if (order != null && !"wa".equals(mode)) {
            startActivity(new Intent(this, ChatLogActivity.class)
                    .putExtra(ChatLogActivity.EXTRA_MODE, "komplain".equals(mode) ? ChatLogActivity.MODE_COMPLAINT : ChatLogActivity.MODE_ORDER)
                    .putExtra(ChatLogActivity.EXTRA_TRANSACTION_UUID, str(order, "uuid"))
                    .putExtra(ChatLogActivity.EXTRA_CUSTOMER_NAME, str(o, "customer")));
            return;
        }
        startActivity(new Intent(this, WaChatActivity.class)
                .putExtra(WaChatActivity.EXTRA_ACCOUNT, str(c, "account"))
                .putExtra(WaChatActivity.EXTRA_JID, WaShare.waJid(str(o, "phone")))
                .putExtra(WaChatActivity.EXTRA_TITLE, str(o, "customer"))
                .putExtra(WaChatActivity.EXTRA_PHONE, str(o, "phone")));
    }

    private void dial(String phone) {
        try {
            startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(phone))));
        } catch (Exception e) {
            toast("Tidak bisa membuka telepon.");
        }
    }

    // ------------------------------------------------------------------ menjawab

    /** Tombol jawaban baru menyala setelah chat-nya termuat (atau gagal), supaya tak dijawab tanpa konteks. */
    private void setChatReady(boolean ready) {
        chatReady = ready;
        boolean on = chatReady && !sending;
        boolean done = on && !items.isEmpty() && str(items.get(0), "only_later").isEmpty();   // uang orang lain: hanya bisa ditunda
        btnDone.setEnabled(done);
        btnLater.setEnabled(on);
        btnSkip.setEnabled(!sending);
        btnDone.setAlpha(done ? 1f : 0.5f);
        btnLater.setAlpha(on ? 1f : 0.5f);
    }

    private void askDone() {
        if (items.isEmpty()) return;
        final JSONObject o = items.get(0);
        final boolean money = "uang".equals(str(o, "kind"));
        LinearLayout box = dialogBox();

        final RadioGroup how = new RadioGroup(this);
        final EditText amount = input("Nominal (Rp)", 1);
        if (money) {
            box.addView(bold("Uangnya diselesaikan bagaimana?", 14f, C_TEXT));
            radios(how, IssueDutyLogic.MONEY_LABELS);
            box.addView(how);
            amount.setInputType(InputType.TYPE_CLASS_NUMBER);
            long known = o.optLong("amount", 0);
            if (known > 0) amount.setText(String.valueOf(known));
            box.addView(amount);
        }

        box.addView(bold("Dari mana kamu tahu masalahnya sudah beres?", 14f, C_TEXT));
        final RadioGroup with = new RadioGroup(this);
        radios(with, IssueDutyLogic.WITH_LABELS);
        box.addView(with);
        final Spinner who = new Spinner(this);
        final List<String> names = new ArrayList<>();
        names.add("Pilih staf yang ditanya");
        names.addAll(staffNames);
        who.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names));
        who.setVisibility(View.GONE);
        with.setOnCheckedChangeListener((g, id) -> who.setVisibility(IssueDutyLogic.WITH_STAFF.equals(picked(g, IssueDutyLogic.WITH)) ? View.VISIBLE : View.GONE));
        box.addView(who);

        box.addView(bold("Apa yang sudah dilakukan?", 14f, C_TEXT));
        final EditText note = input("Misalnya: galon bocor sudah ditukar, konsumen sudah terima", 3);
        note.setText(draft(o));
        box.addView(note);

        final AlertDialog d = new AlertDialog.Builder(this).setTitle("✅ Sudah selesai").setView(wrap(box))
                .setPositiveButton("Simpan", null).setNegativeButton("Kembali", null).create();
        d.setOnDismissListener(x -> drafts.put(str(o, "key"), note.getText().toString()));
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String w = picked(with, IssueDutyLogic.WITH);
            String name = who.getSelectedItemPosition() > 0 ? names.get(who.getSelectedItemPosition()) : null;
            String res = money ? picked(how, IssueDutyLogic.MONEY) : null;
            String err = IssueDutyLogic.doneError(w, name, note.getText().toString(), noteMin, money, res, amount.getText().toString());
            if (err != null) {
                toast(err);
                return;
            }
            try {
                JSONObject b = new JSONObject().put("checked_with", w);
                if (IssueDutyLogic.WITH_STAFF.equals(w)) b.put("checked_name", name);
                if (money) {
                    b.put("resolution", res);
                    long rp = IssueDutyLogic.digits(amount.getText().toString());
                    if (rp > 0) b.put("amount", rp);
                }
                d.dismiss();
                send(o, IssueDutyLogic.DONE, note.getText().toString(), b);
            } catch (JSONException e) {
                toast("Jawabannya belum bisa dikirim.");
            }
        }));
        d.show();
    }

    private void askLater() {
        if (items.isEmpty()) return;
        final JSONObject o = items.get(0);
        LinearLayout box = dialogBox();
        box.addView(text(IssueDutyLogic.laterText(!str(o, "shared").isEmpty()), 14f, C_MUTED));
        box.addView(bold("Kenapa baru bisa besok?", 14f, C_TEXT));
        final EditText note = input("Misalnya: konsumen baru di rumah besok pagi", 3);
        note.setText(draft(o));
        box.addView(note);
        final AlertDialog d = new AlertDialog.Builder(this).setTitle("⏰ Selesaikan besok").setView(wrap(box))
                .setPositiveButton("Simpan", null).setNegativeButton("Kembali", null).create();
        d.setOnDismissListener(x -> drafts.put(str(o, "key"), note.getText().toString()));
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String err = IssueDutyLogic.laterError(note.getText().toString(), noteMin);
            if (err != null) {
                toast(err);
                return;
            }
            d.dismiss();
            send(o, IssueDutyLogic.LATER, note.getText().toString(), new JSONObject());
        }));
        d.show();
    }

    /** Mode Masuk: dikerjakan hari ini. Rencananya boleh kosong, karena masih ditanyakan lagi saat Pulang. */
    private void askToday() {
        if (items.isEmpty()) return;
        final JSONObject o = items.get(0);
        LinearLayout box = dialogBox();
        box.addView(text("Masalahnya tetap atas namamu dan ditanyakan lagi saat Pulang nanti.", 14f, C_MUTED));
        box.addView(bold("Apa rencanamu? (boleh kosong)", 14f, C_TEXT));
        final EditText note = input("Misalnya: siang ini kutelepon, lalu galonnya kutukar", 3);
        note.setText(draft(o));
        box.addView(note);
        final AlertDialog d = new AlertDialog.Builder(this).setTitle("📌 Kerjakan hari ini").setView(wrap(box))
                .setPositiveButton("Simpan", (x, w) -> send(o, IssueDutyLogic.TODAY, note.getText().toString(), new JSONObject()))
                .setNegativeButton("Kembali", null).create();
        d.setOnDismissListener(x -> {
            if (items.contains(o)) drafts.put(str(o, "key"), note.getText().toString());
        });
        d.show();
    }

    private void send(final JSONObject o, final String action, String note, final JSONObject b) {
        if (sending) return;
        sending = true;
        setChatReady(chatReady);
        step.setText("Menyimpan jawaban…");
        new Thread(() -> {
            String err = null;
            boolean gone = false;
            boolean stuck = false;
            try {
                b.put("key", str(o, "key")).put("action", action).put("note", note.trim()).put("via", masuk ? "masuk" : required ? "pulang" : "hp");
                new SyncApi(cfg).issueDutyAnswer(b, staffUuid);
            } catch (SyncApi.SyncException e) {
                gone = e.code == 404;   // masalahnya sudah dihapus dari server
                stuck = IssueDutyLogic.mayWorkFirst(e.code, action);
                err = e.serverMessage() != null ? e.serverMessage() : "Gagal menyimpan (kode " + e.code + ").";
            } catch (Exception e) {
                err = "Gagal menyimpan. Periksa internet, lalu coba lagi.";
                stuck = true;
            }
            final boolean fStuck = stuck;
            final String fErr = gone ? null : err;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                sending = false;
                cannotSave = fStuck;
                if (fErr != null) {
                    step.setText(IssueDutyLogic.progress(answered, total));
                    setChatReady(chatReady);
                    Toast.makeText(this, masuk && fStuck ? fErr + " Kalau tetap gagal, tekan Kembali untuk kerja dulu." : fErr, Toast.LENGTH_LONG).show();
                    return;
                }
                drafts.remove(str(o, "key"));
                items.remove(o);
                answered++;
                show();
            });
        }, "masalah-jawab").start();
    }

    private void skip() {
        if (sending || items.size() < 2) return;
        items.add(items.remove(0));
        show();
    }

    private void finished() {
        footer.setVisibility(View.GONE);
        if (total > 0) {
            SyncScheduler.syncNow(getApplicationContext());
            IssueReminder.refreshAsync(this, true, null);   // badge & daftar Masalah ikut berkurang
        }
        if (required) {
            toast(masuk ? "✅ Semua sudah dijawab. Selamat bekerja, nanti jangan lupa tekan Pulang." : "✅ Semua masalah sudah dijawab. Lanjut foto pulang.");
            pass();
            return;
        }
        step.setText(total > 0 ? "✅ Semua masalahmu sudah dijawab" : "👍 Tidak ada masalah yang wajib kamu selesaikan");
        bar.setProgress(bar.getMax());
        body.addView(small("Tutup", v -> finish()));
    }

    // ------------------------------------------------------------------ tampilan

    private View buildRoot() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF5F5F5);

        step = bold("", 15f, C_TEXT);
        step.setPadding(dp(16), dp(10), dp(16), dp(6));
        root.addView(step);
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setProgressTintList(ColorStateList.valueOf(ThemeColors.primary(this)));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, dp(6));
        blp.setMargins(dp(16), 0, dp(16), dp(6));
        root.addView(bar, blp);

        scroll = new ScrollView(this);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(12), dp(4), dp(12), dp(16));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setBackgroundColor(0xFFFFFFFF);
        footer.setElevation(dp(8));
        footer.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        btnLater = masuk ? solid("📌 Kerjakan hari ini", 0xFF1565C0, v -> askToday()) : solid("⏰ Selesaikan besok", 0xFFE65100, v -> askLater());
        btnDone = solid("✅ Sudah selesai", 0xFF2E7D32, v -> askDone());
        row.addView(btnLater, weight());
        row.addView(btnDone, weight());
        footer.addView(row);
        btnSkip = small("Lewati dulu, jawab yang lain", v -> skip());
        footer.addView(btnSkip, new LinearLayout.LayoutParams(-1, -2));
        footer.setVisibility(View.GONE);
        root.addView(footer);
        return root;
    }

    private LinearLayout section(String title) {
        LinearLayout c = card(0xFFFFFFFF, 0xFFE0E0E0);
        c.addView(bold(title, 14f, ThemeColors.primaryDark(this)));
        body.addView(c);
        return c;
    }

    private LinearLayout card(int color, int stroke) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(10), dp(14), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), stroke);
        c.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(4), 0, dp(4));
        c.setLayoutParams(lp);
        return c;
    }

    private TextView text(String s, float size, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setPadding(0, dp(2), 0, dp(2));
        return t;
    }

    private TextView bold(String s, float size, int color) {
        TextView t = text(s, size, color);
        t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private MaterialButton small(String s, View.OnClickListener l) {
        MaterialButton b = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(12f);
        b.setMaxLines(1);
        b.setInsetTop(0);
        b.setInsetBottom(0);
        b.setPadding(dp(8), 0, dp(8), 0);
        b.setOnClickListener(l);
        return b;
    }

    private MaterialButton solid(String s, int color, View.OnClickListener l) {
        MaterialButton b = new MaterialButton(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(14f);
        b.setTextColor(0xFFFFFFFF);
        b.setPadding(dp(4), dp(12), dp(4), dp(12));
        b.setBackgroundTintList(ColorStateList.valueOf(color));
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout dialogBox() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(22), dp(8), dp(22), dp(4));
        return b;
    }

    private ScrollView wrap(View v) {
        ScrollView s = new ScrollView(this);
        s.addView(v);
        return s;
    }

    private EditText input(String hint, int lines) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextSize(14f);
        e.setTextColor(C_TEXT);
        e.setHintTextColor(0xFF9E9E9E);
        if (lines > 1) {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            e.setMinLines(2);
            e.setMaxLines(lines + 2);
            e.setGravity(Gravity.TOP | Gravity.START);
            e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(IssueDutyLogic.NOTE_MAX)});
        }
        return e;
    }

    private void radios(RadioGroup g, String[] labels) {
        for (String l : labels) {
            RadioButton r = new RadioButton(this);
            r.setId(View.generateViewId());
            r.setText(l);
            r.setTextSize(14f);
            r.setTextColor(C_TEXT);
            g.addView(r, new ViewGroup.LayoutParams(-1, -2));
        }
    }

    @Nullable
    private static String picked(RadioGroup g, String[] values) {
        View v = g.findViewById(g.getCheckedRadioButtonId());
        return v == null ? null : values[g.indexOfChild(v)];
    }

    private LinearLayout.LayoutParams weight() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.setMargins(dp(3), 0, dp(3), 0);
        return lp;
    }

    private String draft(JSONObject o) {
        String d = drafts.get(str(o, "key"));
        return d == null ? "" : d;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private static String str(@Nullable JSONObject o, String k) {
        return o == null || o.isNull(k) ? "" : o.optString(k, "").trim();
    }

    private static List<String> strings(@Nullable JSONArray a) {
        List<String> l = new ArrayList<>();
        for (int i = 0; a != null && i < a.length(); i++) {
            String s = a.optString(i, "").trim();
            if (!s.isEmpty()) l.add(s);
        }
        return l;
    }

    private static String bullets(List<String> l) {
        return l.isEmpty() ? "" : "• " + join(l, "\n• ");
    }

    private static String join(List<String> l, String sep) {
        return android.text.TextUtils.join(sep, l);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
