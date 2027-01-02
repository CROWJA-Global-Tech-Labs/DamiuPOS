package com.crowja.damiupos;

import com.crowja.damiupos.util.GalonText;
import com.crowja.damiupos.util.ThemeColors;
import com.crowja.damiupos.util.KeepSelection;
import android.Manifest;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.ProgressDialog;
import android.app.TimePickerDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.Build.VERSION;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.TextUtils.TruncateAt;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.Surface;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.AlphaAnimation;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ImageView.ScaleType;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.crowja.damiupos.R.color;
import com.crowja.damiupos.R.drawable;
import com.crowja.damiupos.R.id;
import com.crowja.damiupos.R.layout;
import com.crowja.damiupos.R.menu;
import com.crowja.damiupos.adapter.TransactionAdapter;
import com.crowja.damiupos.checkout.CheckoutStrukText;
import com.crowja.damiupos.db.CustomerDao;
import com.crowja.damiupos.db.CustomerDebtDao;
import com.crowja.damiupos.db.CustomerCashbackDao;
import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.ProductDao;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.db.TransactionDao;
import com.crowja.damiupos.db.UserDao;
import com.crowja.damiupos.map.LiveDeviceOverlay;
import com.crowja.damiupos.model.Customer;
import com.crowja.damiupos.util.CompletionNote;
import com.crowja.damiupos.util.CompletionSheetLogic;
import com.crowja.damiupos.model.Product;
import com.crowja.damiupos.model.Transaction;
import com.crowja.damiupos.model.TransactionItem;
import com.crowja.damiupos.model.User;
import com.crowja.damiupos.sync.ClaimRequests;
import com.crowja.damiupos.sync.LocationReporter;
import com.crowja.damiupos.sync.SyncApi;
import com.crowja.damiupos.sync.SyncScheduler;
import com.crowja.damiupos.sync.SyncSettings;
import com.crowja.damiupos.sync.VersionUpdater;
import com.crowja.damiupos.util.BitmapUtils;
import com.crowja.damiupos.util.CompassArrowView;
import com.crowja.damiupos.util.DeadlineText;
import com.crowja.damiupos.util.DeliveryNavLogic;
import com.crowja.damiupos.util.DepotNotices;
import com.crowja.damiupos.util.DoorSettlement;
import com.crowja.damiupos.util.DeliveryProofPolicy;
import com.crowja.damiupos.util.OrderChatEntry;
import com.crowja.damiupos.util.RemoteCompleteLogic;
import com.crowja.damiupos.util.PickupLocationLogic;
import com.crowja.damiupos.util.QueueCardText;
import com.crowja.damiupos.util.PickupDutyLogic;
import com.crowja.damiupos.util.PickupDutyStore;
import com.crowja.damiupos.util.PickupNearbyLogic;
import com.crowja.damiupos.util.FailingStops;
import com.crowja.damiupos.util.RunLoadLogic;
import com.crowja.damiupos.util.RunOrderLogic;
import com.crowja.damiupos.util.SejalurPlanLogic;
import com.crowja.damiupos.util.TakeKmRange;
import com.crowja.damiupos.util.TertundaRows;
import com.crowja.damiupos.util.TripLoadHint;
import com.crowja.damiupos.util.Ts;
import com.crowja.damiupos.wa.WaContactEnsure;
import com.crowja.damiupos.wa.WaShare;
import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.textfield.TextInputEditText;
import java.io.File;
import java.io.IOException;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;
import com.crowja.damiupos.util.CameraIntents;

public class DeliveryQueueActivity extends AppCompatActivity {
   /** _id lokal order yang dibuka begitu antrean tampil — dikirim DeepLinkActivity untuk link
    *  pesanan damiupos://pesanan?trx=<uuid> (grup eskalasi) maupun link lacak publik
    *  https://order.airfrez.com/tracking/{token} (dipakai ulang staff dari komplain/chat WA).
    *  Berlaku untuk order berjalan & tertunda. */
   public static final String EXTRA_FOCUS_TRX_ID = "focus_trx_id";
   /** Dari panel navigasi "✅ Selesai": jalankan alur penyelesaian order ini, lalu lanjut ke titik berikutnya. */
   public static final String EXTRA_COMPLETE_TRX_ID = "complete_trx_id";
   /** Panel navigasi "❌ Gagal": buka dialog Gagal & Jadwalkan Ulang untuk order ini. */
   public static final String EXTRA_FAIL_TRX_ID = "fail_trx_id";
   /** 📥 "Ambil" dari peringatan Galon Kembali di sekitar rute (notifikasi PickupNearbyMonitor / pita panel
    *  navigasi): order KEMBALI ini langsung masuk alur Selesai pickup (klaim/ambil alih dulu bila bukan milik HP ini). */
   public static final String EXTRA_NEARBY_PICKUP_UUID = "nearby_pickup_uuid";
   /** {@code mine} | {@code open} | {@code other} (PickupNearbyLogic.SRC_*) — sumber saat diperingatkan. */
   public static final String EXTRA_NEARBY_PICKUP_SOURCE = "nearby_pickup_source";
   public static final String EXTRA_NEARBY_PICKUP_LOCAL_ID = "nearby_pickup_local_id";
   /** Pemegang order menurut server (routed_uuid) — penjaga basi Ambil Alih order perangkat lain. */
   public static final String EXTRA_NEARBY_PICKUP_EXPECTED = "nearby_pickup_expected_device";
   public static final String EXTRA_NEARBY_PICKUP_NAME = "nearby_pickup_name";
   /** Dari pita panel navigasi: setelah Selesai, navigasi rit lanjut ke titik berikutnya (alur per titik). */
   public static final String EXTRA_NEARBY_PICKUP_FROM_NAV = "nearby_pickup_from_nav";
   /** Dari pop-up Galon Kembali Wajib di beranda: server SUDAH memindahkannya ke HP ini, tinggal menunggu sinkron. */
   public static final String EXTRA_NEARBY_PICKUP_CLAIMED = "nearby_pickup_claimed";
   /** 🛣️ "Kirim Sejalur ke sini" dari pin Peta Delivery: uuid order TITIK TERJAUH (+ data tampilan di bawah)
    *  — dialog galon dibuka di onResume setelah loadData (pola EXTRA_FOCUS_TRX_ID). */
   public static final String EXTRA_SEJALUR_TARGET = "sejalur_target_uuid";
   public static final String EXTRA_SEJALUR_NAME = "sejalur_target_name";
   public static final String EXTRA_SEJALUR_GALON = "sejalur_target_galon";
   public static final String EXTRA_SEJALUR_PICKUP = "sejalur_target_pickup";
   public static final String EXTRA_SEJALUR_LAT = "sejalur_target_lat";
   public static final String EXTRA_SEJALUR_LNG = "sejalur_target_lng";
   /** Umur antrean (menit; negatif = terjadwal; SejalurPlanLogic.AGE_UNKNOWN = tak diketahui). */
   public static final String EXTRA_SEJALUR_AGE_MIN = "sejalur_target_age_min";
   /** mine | open | other (SejalurPlanLogic.SRC_*). */
   public static final String EXTRA_SEJALUR_SOURCE = "sejalur_target_source";
   public static final String EXTRA_SEJALUR_DEVICE = "sejalur_target_device";
   /** Ekstra "Kirim Sejalur ke sini" yang menunggu dibuka di onResume. */
   private Bundle pendingSejalur;
   /** Urutan rit Kirim Sejalur yang berjalan (null = bukan rit sejalur) — lihat runStops / absorbSejalurPlan. */
   private SejalurPlanLogic.Order sejalurOrder;
   private SejalurFlow sejalurFlow;
   /** Navigasi PER TITIK (wizard) sedang dipakai: tiap Selesai → susun ulang sisa rute → navigasi titik berikutnya. */
   private boolean wizardActive = false;
   private boolean wizardAdvancePending = false;
   private long pendingCompleteTrxId = -1L;
   private long pendingFailTrxId = -1L;
   /** Order yang gagal dari panel navigasi: sesudah terkirim, navigasi lanjut ke titik berikutnya. */
   private long wizardFailId = -1L;
   /** Ekstra "📥 Ambil" galon kembali yang menunggu diproses di onResume (setelah loadData). */
   private Bundle pendingNearbyPickup;
   /** Order KEMBALI yang Selesai-nya dari "📥 Ambil": konfirmasi umum dilewati → langsung askPickupOutcome. */
   private long directPickupTrxId = -1L;
   /** Penahan ketukan ganda "📥 Ambil" (kunci + waktu). */
   private String lastNearbyKey;
   private long lastNearbyAt;
   /** Order yang Selesai-nya dipicu panel navigasi — penyelesaiannya melanjutkan ke titik berikutnya. */
   private long wizardCompleteId = -1L;
   private static final String KEY_WIZARD_SKIPS = "wizard_skip_ids";
   /** "▶ Jalankan & Navigasi": begitu rit mulai, langsung navigasi per titik. Jam ditekan, 0 = tidak diminta (lihat {@link #navWanted}). */
   private long navAfterStartAt = 0L;
   /** Pesanan yang sudah ada saat lembar ▶ dibuka, selama mulainya masih diproses; null = tidak dari lembar itu. */
   @Nullable
   private HashSet<Long> startSeen;
   private boolean awaitingNextRit = false;
   private android.app.ProgressDialog wizardWait;
   private static final SimpleDateFormat SDF_PARSE;
   private long pendingFocusTrxId = -1L;
   private TransactionDao dao;
   private CustomerDao customerDao;
   private ProductDao productDao;
   private Map<String, Product> productByName = new HashMap<>();
   private RecyclerView rv;
   private TextView tvEmpty;
   private TextView tvSummary;
   private QueueAdapter adapter;
   private boolean selectionMode = false;
   private final LinkedHashSet<Long> selectedIds = new LinkedHashSet<>();
   // Mode pilih-banyak "Ambil Alih" untuk Tab 2 (Perangkat Lain) & Tab 3 (Pesanan Terbuka).
   // Dipisah per tab, bukan satu himpunan bersama: keduanya memakai kunci yang berbeda (uuid
   // transaksi dari server vs id lokal) DAN aturan klaim yang berbeda (order perangkat lain harus
   // menyebut pemilik saat ini sebagai syarat, Pesanan Terbuka tidak bertuan).
   private boolean claimSelectOther, claimSelectOpen;
   private final LinkedHashSet<String> claimSelectedOther = new LinkedHashSet<>();
   private final LinkedHashSet<Long> claimSelectedOpen = new LinkedHashSet<>();
   private View barClaimOther, barClaimOpen;
   private TextView tvClaimOtherCount, tvClaimOpenCount, tvOtherSummary, tvOpenSummary;
   private View barRute;
   private TextView tvSelCount;
   private MaterialButton btnJalankanBanyak;
   private MaterialButton btnSelAksi;
   private CheckBox cbSelectAll;
   private boolean syncingSelectAll = false;
   private static final int MAX_ROUTE_STOPS = 10;
   private TabLayout tabs;
   private View tab1Container;
   private View tab2Container;
   private View tab3Container;
   private static final int TAB_MINE = 0;
   private static final int TAB_OTHER = 1;
   private static final int TAB_OPEN = 2;
   private int activeTab = 0;
   private RecyclerView rvOtherDevices;
   private TextView tvOtherDevicesEmpty;
   private OtherDevicesAdapter otherDevicesAdapter;
   private TextInputEditText etSearchOther;
   private String searchOtherQuery = "";
   private static final int SORT_OTHER_DISTANCE = 0;
   private static final int SORT_OTHER_GALON = 1;
   private int sortOtherMode = 0;
   private double otherLat = Double.NaN;
   private double otherLng = Double.NaN;
   private RecyclerView rvOpenDispatch;
   private TextView tvOpenDispatchEmpty;
   private OpenDispatchAdapter openDispatchAdapter;
   private TextInputEditText etSearchOpen;
   private String searchOpenQuery = "";
   private TextInputEditText etSearchMine;
   private String searchMineQuery = "";
   // Filter "pernah dikomplain" (badge 😠) -- independen per tab, cermin searchMineQuery/searchOpenQuery.
   private boolean complaintOnlyMine = false;
   private boolean complaintOnlyOpen = false;
   private boolean complaintOnlyOther = false;
   // Filter jenis order per tab: 0 = semua, 1 = Penjualan saja (JUAL), 2 = Ambil Galon saja (KEMBALI/ambil).
   private static final int KIND_ALL = 0, KIND_JUAL = 1, KIND_AMBIL = 2;
   /** Tampilan antrean baru (kartu item_queue_stop + saringan dilipat), setelan HP ini, bawaan MATI. Menu titik tiga. */
   public static final String K_NEW_QUEUE_UI = "delivery_queue_new_ui";
   private boolean newQueueUi = false;
   private boolean queueToolsOpen = false;
   private final List<View> queueToolViews = new ArrayList<>();
   private int kindMine = KIND_ALL, kindOther = KIND_ALL, kindOpen = KIND_ALL;
   // Filter PRODUK per tab (badge slug, boleh banyak; kosong = semua produk).
   private final java.util.Set<String> slugMine = new java.util.HashSet<>(), slugOther = new java.util.HashSet<>(),
         slugOpen = new java.util.HashSet<>();
   private static final int SORT_OPEN_DISTANCE = 0;
   private static final int SORT_OPEN_GALON = 1;
   private static final int SORT_OPEN_AGE = 2;
   private int sortOpenMode = 0;
   private List<DeliveryPlanner.Trip> strategyTrips;
   private ValueAnimator strategyBlink;
   private boolean strategyCollapsed = false;
   /** Kartu Strategi Pengiriman disembunyikan SELURUHNYA lewat menu overflow — beda dari
    *  strategyCollapsed (hanya melipat isinya). Lihat SettingsDao#isDeliveryStrategyHidden. */
   private boolean strategyHidden = false;
   /** 🧭 Kartu strategi bisa digeser: halaman 0 = Strategi Pengiriman, 1..N = Wilayah Khusus dari server. */
   private int strategyPage = 0;
   private final List<JSONObject> tripPages = new ArrayList<>();
   private boolean tripsLoading = false;
   private final LinkedHashSet<Long> runningIds = new LinkedHashSet<>();
   /** ✋ Urutan rit yang digeser kurir; null = rute otomatis. Salinan setelan, dibaca ulang tiap daftar dimuat ({@link #syncRunManual}). */
   @Nullable
   private RunOrderLogic.Manual runManual;
   /** Kartu rit selama digeser (juga saat animasi lepasnya); null = tidak sedang digeser. Hanya ini yang ditampilkan saat itu. */
   @Nullable
   private List<Transaction> dragRows;
   private List<Long> dragFrom = new ArrayList<>();
   private boolean dragTouching;
   /** Ada muat ulang yang ditahan selama menggeser. */
   private boolean dragReload;
   /** Peringatan urutan yang tiba saat kartu lain sedang digeser; dialognya menunggu kartu dilepas. */
   @Nullable private JSONArray dragWarnings;
   /** Pelanggan yang peringatan telatnya sudah ditampilkan: kirim ulang otomatis tak mengulang dialognya. */
   private final HashSet<String> runManualWarned = new HashSet<>();
   /** Pesanan yang peringatan batas waktunya sudah tampil di rit ini: navigasi per titik tidak mengulangnya tiap Selesai. */
   private final HashSet<String> navWarned = new HashSet<>();
   private double myLat = (double)0.0F;
   private double myLng = (double)0.0F;

   // ---------------------------------------------------------------- Guided Delivery (perangkat kurir "terpandu")
   // Perangkat yang ditandai admin (SyncSettings#isGuidedDeliveryDevice) memakai layar ini sebagai
   // satu-satunya layar kerja penuh: tab & toolbar disembunyikan, tiap order berikutnya langsung
   // ditampilkan sebagai panel Preview INLINE (bukan dialog) di guidedPanel, dan kurir tak pernah
   // perlu menavigasi menu sendiri. Lihat enterGuidedChrome/renderGuidedInline/updateGuidedPanel.
   private boolean guidedMode = false;
   private boolean guidedDoneScreenShown = false;
   private android.widget.FrameLayout guidedMapBox;
   private ValueAnimator guidedMapBorderAnim;
   private TextView guidedElapsedBadge;
   private LinearLayout guidedPanel;
   private LinearLayout guidedProductBadges;
   private View guidedProductBadgesScroll;
   /** Badge rincian produk order TERPILIH di bar mode-pilih (di atas "N dipilih"). */
   private LinearLayout selBadges;
   private View selBadgesScroll;
   private WebView guidedInlineWebView;
   private LiveDeviceOverlay guidedInlineOverlay;
   private AlertDialog guidedRitOffer;
   // Auto Zoom peta guided: ON secara default; tombol di pojok peta membiarkan kurir mematikannya
   // sementara (mis. sedang menelusuri peta manual) tanpa kehilangan setelan tiap kali preview ganti.
   private boolean guidedAutoZoom = true;
   // Id order terakhir yang preview-nya sudah ditampilkan otomatis — updateGuidedPanel() memakainya
   // supaya tidak menampilkan ulang preview yang SAMA berulang kali tiap tick.
   private long guidedPreviewShownForId = -1L;
   // Order yang kurir pilih "Ikutkan Rit Selanjutnya" saat ditawari refill rit berjalan (lihat
   // showGuidedRitRefillOffer) — jangan ditawarkan LAGI selama sesi rit ini masih jalan.
   private final LinkedHashSet<Long> guidedRitRefillDeclinedIds = new LinkedHashSet<>();
   private final Runnable guidedRitRefillTicker = new Runnable() {
      public void run() {
         DeliveryQueueActivity.this.checkGuidedRitRefill();
         if (!DeliveryQueueActivity.this.isFinishing() && !DeliveryQueueActivity.this.isDestroyed()) {
            VersionUpdater.maybePrompt(DeliveryQueueActivity.this);
            VersionUpdater.maybePromptBlocked(DeliveryQueueActivity.this);
         }
         DeliveryQueueActivity.this.tick.postDelayed(this, 30000L);
      }
   };
   // Menata ulang "Antrian Saya" berdasar rute (buildStrategyOrderedList) tiap menit — posisi kurir
   // berubah sambil jalan, jadi urutan rute optimal ikut berubah walau tak ada order baru/selesai.
   private final Runnable strategyResortTicker = new Runnable() {
      public void run() {
         DeliveryQueueActivity.this.reapplyStrategyOrder();
         DeliveryQueueActivity.this.tick.postDelayed(this, 60000L);
      }
   };

   // ---------------------------------------------------------------- Preview: kompas live "arah ke tujuan"
   // Kode permintaan izin lokasi khusus panel kompas (7404) - TERPISAH dari myLat/myLng di atas,
   // yang cuma sekali-ambil saat antrean dimuat (loadData/LocationService.lastLocation) untuk
   // mengurutkan kartu; kompas butuh posisi yang benar-benar BERJALAN selama dialog Preview terbuka.
   private static final int REQ_COMPASS_LOCATION = 7404;
   private SensorManager compassSensorManager;
   private Sensor compassRotationSensor;
   private Sensor compassAccelSensor, compassMagnetSensor;
   private LocationManager compassLocationManager;
   private LocationListener compassLocationListener;
   private SensorEventListener compassSensorListener;
   private float compassAzimuthDeg = Float.NaN;      // heading perangkat, 0=Utara
   private double compassMyLat = Double.NaN, compassMyLng = Double.NaN;
   private double compassDestLat, compassDestLng;    // tujuan aktif selama panel Preview terbuka
   private CompassArrowView compassArrow;
   private TextView tvCompassLabel, tvCompassDist;
   // Peta Preview yang sedang terbuka (null bila tak ada) - dituju oleh pushMyPosToMap() setiap
   // fix GPS baru datang, supaya pin "Posisi Anda" & zoom peta ikut hidup bersama kompas.
   private WebView previewMapWebView;

   private final Handler tick = new Handler(Looper.getMainLooper());
   private final Runnable ticker = new Runnable() {
      public void run() {
         DeliveryQueueActivity.this.adapter.refreshTimers();
         if (DeliveryQueueActivity.this.openDispatchAdapter != null) {
            DeliveryQueueActivity.this.openDispatchAdapter.refreshTimers();
         }

         if (DeliveryQueueActivity.this.otherDevicesAdapter != null) {
            DeliveryQueueActivity.this.otherDevicesAdapter.refreshTimers();
         }

         DeliveryQueueActivity.this.maybeRaiseLateAlarm();
         DeliveryQueueActivity.this.maybeSuggestSejalur();
         DeliveryQueueActivity.this.updateGuidedElapsedBadge();
         DeliveryQueueActivity.this.tick.postDelayed(this, 1000L);
      }
   };
   /** Daftar "Antrean Saya" / "Antrean Lain" di dialog antrean penuh mode terpandu — adapter
    *  TERPISAH dari adapter utama; dipegang lemah hanya supaya {@link #destAreaRefresh} ikut
    *  mem-bind ulang kartunya selama dialog itu terbuka. */
   private java.lang.ref.WeakReference<QueueAdapter> guidedMyQueueAdapterRef;
   private java.lang.ref.WeakReference<OtherQueueRowAdapter> guidedOtherRowsAdapterRef;
   /** Wilayah lokasi non-utama baru tiba (DestAreaCache) → bind ulang baris 📍 semua kartu antrean
    *  yang sedang tampil supaya "Kedai" menjadi "Kedai · Desa, Kec. X" tanpa menunggu refresh. */
   /** Status permintaan "Ambil Alih butuh persetujuan" berubah (dicatat / disegarkan poll) →
    *  bind ulang kartu order perangkat lain supaya tombol ⏳ & baris statusnya mengikuti. */
   private final Runnable claimRequestRefresh = () -> {
      if (this.isFinishing() || this.isDestroyed()) return;
      if (this.otherDevicesAdapter != null) this.otherDevicesAdapter.notifyDataSetChanged();
      OtherQueueRowAdapter go = this.guidedOtherRowsAdapterRef != null ? this.guidedOtherRowsAdapterRef.get() : null;
      if (go != null && go.hostDialog != null && go.hostDialog.isShowing()) go.notifyDataSetChanged();
   };

   private final Runnable destAreaRefresh = () -> {
      if (this.isFinishing() || this.isDestroyed()) return;
      if (this.dragRows != null) this.dragReload = true;
      else if (this.adapter != null) this.adapter.notifyDataSetChanged();
      if (this.openDispatchAdapter != null) this.openDispatchAdapter.notifyDataSetChanged();
      if (this.otherDevicesAdapter != null) this.otherDevicesAdapter.notifyDataSetChanged();
      QueueAdapter gm = this.guidedMyQueueAdapterRef != null ? this.guidedMyQueueAdapterRef.get() : null;
      if (gm != null) gm.notifyDataSetChanged();
      OtherQueueRowAdapter go = this.guidedOtherRowsAdapterRef != null ? this.guidedOtherRowsAdapterRef.get() : null;
      if (go != null && go.hostDialog != null && go.hostDialog.isShowing()) {
         // Baris "Antrean Lain" menyimpan teks 📍 jadi → susun ulang (urutan Umur/Jarak dipertahankan).
         go.setData(this.buildOtherQueueRows(), go.byDistance);
      }
   };
   private final BroadcastReceiver syncedReceiver = new BroadcastReceiver() {
      public void onReceive(Context context, Intent intent) {
         if (DeliveryQueueActivity.this.applyGuidedToggle()) return;
         if (!DeliveryQueueActivity.this.selectionMode) {
            DeliveryQueueActivity.this.loadData();
         }
         DeliveryQueueActivity.this.offerStoppedGalonZero();
         DeliveryQueueActivity.this.loadTrips();
         if (DeliveryQueueActivity.this.awaitingNextRit) DeliveryQueueActivity.this.offerNextRit();
         // Tersambung lagi → yang tadi baru dicek ke daftar HP sendiri dicek ulang ke server.
         PickupDutyGate.maybeShow(DeliveryQueueActivity.this, DeliveryQueueActivity.this::afterPickupDuty);

      }
   };
   /** Pesan depot baru tiba saat antrean terbuka. */
   private final BroadcastReceiver adminMsgReceiver = new BroadcastReceiver() {
      public void onReceive(Context context, Intent intent) {
         DeliveryQueueActivity.this.bindDepotNotice();
      }
   };
   /** Pesan lengkap yang dibuka dari kartunya. */
   @Nullable
   private AlertDialog depotNoticeDialog;
   /** Pesan yang sedang tampil di kartu dan sejak kapan (elapsedRealtime). */
   private String depotNoticeKey = "";
   private long depotNoticeSince;
   /** 📥 Galon kembali wajib: kandidat di HP ini (belum ditanyakan hari ini) dan janji hari ini (id order → potongan poin). */
   private List<PickupNearbyLogic.Candidate> dutyCandidates = new ArrayList<>();
   private int dutyRadiusM;
   private final java.util.Map<Long, Double> dutyPromised = new java.util.HashMap<>();
   private boolean contactPermAsked = false;
   private static final int REQ_PERM_CONTACTS = 7401;
   private long pendingProofTrxId = -1L;
   private boolean pendingProofRevoke = false;
   private String pendingProofPath;
   /** Foto bukti jadwal ulang (sudah dikompres) untuk dialog Jadwalkan Ulang yang sedang terbuka. */
   private String postponePhotoPath;
   /** File tujuan kamera yang sedang berjalan untuk foto jadwal ulang. */
   private String pendingPostponeCameraPath;
   private android.widget.ImageView postponePhotoThumb;
   private TextView postponePhotoStatus;
   /** Isian dialog Gagal & Jadwalkan Ulang — dibuka kembali bila activity dibunuh sistem saat kamera berjalan. */
   private long failDraftTrxId = -1L;
   private long failDraftResumeMs;
   private EditText failDraftReasonField;
   private String failDraftReason;
   private boolean failDraftRestore;
   /** Isian yang dibatalkan: dipakai lagi kalau order yang sama dilaporkan lagi (mis. sinyal hilang di lokasi). */
   private long failKeepTrxId = -1L;
   private String failKeepReason;
   private String failKeepPhoto;
   private long lastFailTapAt;
   /** Jawaban server yang tiba saat activity pengirimnya sudah tertutup; diambil activity berikutnya. */
   private static volatile FailResult sFailResult;

   private static final class FailResult {
      final long id;
      final String name, uuid, message, photoPath;
      final JSONObject wa;

      FailResult(long id, String name, String uuid, String message, JSONObject wa, String photoPath) {
         this.id = id;
         this.name = name;
         this.uuid = uuid;
         this.message = message;
         this.wa = wa;
         this.photoPath = photoPath;
      }
   }
   private static final int REQ_PROOF_CAMERA = 7402;
   private static final int REQ_PERM_PROOF_CAMERA = 7403;
   private static final Pattern ITEM_LABEL_PATTERN;
   private static final int MAX_CHIPS = 4;
   private static final long QUEUE_WARN_MS = 3600000L;
   private static final long QUEUE_LATE_MS = 7200000L;
   /**
    * Batas umur "TERLAMBAT" dalam ms (setelan cabang delivery_max_age_minutes); 0 = fitur mati.
    * Dibaca SEKALI di onResume -- jangan menyentuh SettingsDao dari dalam ticker 1 detik. Static
    * karena pembacanya (sortByDistance, isLate, bindElapsedBadge) memang statik dan layar antrean
    * hanya pernah ada satu di layar.
    */
   private static long lateMs = 0L;
   /** Cermin lokal setelan revoke_credit_late_delivery -- HANYA untuk kalimat peringatan di HP. */
   private boolean revokeLateCredit = false;
   /** Id order yang sudah pernah membunyikan alarm; alarm hanya SEKALI untuk tiap order. Urutan
    *  penyisipan dipertahankan supaya pemangkasan di {@link #rememberAlarmedLate} membuang yang
    *  paling lama, bukan sembarang id. */
   private final Set<Long> alarmedLateIds = new LinkedHashSet();
   /** Kunci LOKAL (bukan SHAREABLE_KEYS) tempat {@link #alarmedLateIds} bertahan antar sesi —
    *  tanpa ini, menutup lalu membuka layar antrean membunyikan alarm yang sama lagi. */
   private static final String KEY_ALARMED_LATE_IDS = "late_alarm_shown_ids";
   /** Batas id tersimpan. Order lama tak pernah kembali terlambat, jadi yang tertua boleh dibuang;
    *  batasnya cuma menjaga baris setelan ini tak tumbuh selamanya. */
   private static final int ALARMED_LATE_IDS_MAX = 300;
   private long lateAlarmSnoozeUntilMs = 0L;
   private AlertDialog lateDialog;
   private static final long LATE_ALARM_COOLDOWN_MS = 600000L;
   private static final long LATE_ALARM_SNOOZE_MS = 900000L;

   public DeliveryQueueActivity() {
      super();
   }

   protected void onCreate(Bundle savedInstanceState) {
      super.onCreate(savedInstanceState);
      this.setContentView(layout.activity_delivery_queue);
      DestAreaCache.init(this);
      // Hanya pada peluncuran pertama: rotasi/rekreasi tak boleh membuka ulang popup pesanan.
      if (savedInstanceState == null && this.getIntent() != null) {
         this.pendingFocusTrxId = this.getIntent().getLongExtra(EXTRA_FOCUS_TRX_ID, -1L);
         this.pendingCompleteTrxId = this.getIntent().getLongExtra(EXTRA_COMPLETE_TRX_ID, -1L);
         if ((this.getIntent().getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) {
            this.pendingFailTrxId = this.getIntent().getLongExtra(EXTRA_FAIL_TRX_ID, -1L);
         }
         this.pendingNearbyPickup = nearbyPickupExtras(this.getIntent());
         this.pendingSejalur = sejalurExtras(this.getIntent());
      }
      if (savedInstanceState != null) {
         this.pendingProofTrxId = savedInstanceState.getLong("proof_trx_id", -1L);
         this.pendingProofRevoke = savedInstanceState.getBoolean("proof_revoke", false);
         this.pendingProofPath = savedInstanceState.getString("proof_path");
         this.sheetPhotoTrxId = savedInstanceState.getLong("sheet_photo_trx_id", -1L);
         this.sheetState = savedInstanceState.getBundle("completion_sheet");
         this.wizardActive = savedInstanceState.getBoolean("wizard_active", false);
         this.wizardCompleteId = savedInstanceState.getLong("wizard_complete_id", -1L);
         this.wizardFailId = savedInstanceState.getLong("wizard_fail_id", -1L);
         this.pendingPostponeCameraPath = savedInstanceState.getString("postpone_camera_path");
         this.failDraftTrxId = savedInstanceState.getLong("fail_draft_trx_id", -1L);
         if (this.failDraftTrxId > 0L) {
            this.failDraftResumeMs = savedInstanceState.getLong("fail_draft_resume_ms");
            this.failDraftReason = savedInstanceState.getString("fail_draft_reason");
            this.postponePhotoPath = savedInstanceState.getString("fail_draft_photo");
            this.failDraftRestore = true;
         }
      }

      Toolbar toolbar = (Toolbar)this.findViewById(id.toolbar);
      this.setSupportActionBar(toolbar);
      toolbar.setNavigationOnClickListener((v) -> this.finish());
      if (this.getIntent() != null && this.getIntent().getBooleanExtra(AdminHomeActivity.EXTRA_AS_TAB, false)) {
         toolbar.setNavigationIcon(null);
         AdminHomeActivity.bindTabNav(this, AdminHomeActivity.TAB_PESANAN);
      }
      this.dao = new TransactionDao(DatabaseHelper.getInstance(this));
      this.customerDao = new CustomerDao(DatabaseHelper.getInstance(this));
      // Guided Delivery diputuskan SEBELUM view lain dibaca: enterGuidedChrome menyembunyikan
      // toolbar & mengunci layar tetap menyala, jadi harus terjadi sedini mungkin di onCreate.
      this.guidedMode = this.syncCfg().isGuidedDeliveryDevice();
      this.newQueueUi = !this.guidedMode
            && "1".equals((new SettingsDao(DatabaseHelper.getInstance(this))).get(K_NEW_QUEUE_UI, "0"));
      if (this.guidedMode) {
         this.enterGuidedChrome();
         VersionUpdater.checkAndPrompt(this);
      }
      this.restoreAlarmedLate();
      this.productDao = new ProductDao(DatabaseHelper.getInstance(this));
      this.rv = (RecyclerView)this.findViewById(id.rv);
      this.tvEmpty = (TextView)this.findViewById(id.tvEmpty);
      this.tvSummary = (TextView)this.findViewById(id.tvSummary);
      this.guidedPanel = (LinearLayout)this.findViewById(id.guidedPanel);
      this.guidedProductBadgesScroll = this.findViewById(id.guidedProductBadgesScroll);
      this.guidedProductBadges = (LinearLayout)this.findViewById(id.guidedProductBadges);
      this.adapter = new QueueAdapter();
      this.rv.setLayoutManager(new LinearLayoutManager(this));
      this.rv.setHasFixedSize(true);
      this.rv.setAdapter(this.adapter);
      this.rv.addItemDecoration(new PickupGroupHeader(() -> this.adapter.shown(),
            this.getResources().getDisplayMetrics().density));
      this.etSearchMine = (TextInputEditText)this.findViewById(id.etSearchMine);
      if (this.guidedMode) {
         // Kotak cari & keterangan tab tak berguna di layar terpandu (kurir tak pernah melihat
         // daftar mentah) — disembunyikan, digantikan fabGuidedQueue untuk yang sesekali perlu
         // menengok seluruh antrean.
         View searchParent = (View)this.etSearchMine.getParent();
         if (searchParent != null) searchParent.setVisibility(View.GONE);
         View caption = this.findViewById(id.tvSummaryCaption);
         if (caption != null) caption.setVisibility(View.GONE);
         View fab = this.findViewById(id.fabGuidedQueue);
         if (fab != null) {
            fab.setVisibility(View.VISIBLE);
            fab.setOnClickListener((v) -> this.showGuidedFullQueueDialog());
         }
      }
      this.etSearchMine.addTextChangedListener(new TextWatcher() {
         public void beforeTextChanged(CharSequence s, int a, int b, int c) {
         }

         public void onTextChanged(CharSequence s, int a, int b, int c) {
            DeliveryQueueActivity.this.searchMineQuery = s == null ? "" : s.toString().trim();
            DeliveryQueueActivity.this.adapter.applyFilter();
            // Pilihan tetap; jumlah "tak tampil" & kotak Semua ikut hasil cari yang baru.
            if (DeliveryQueueActivity.this.selectionMode) DeliveryQueueActivity.this.updateSelectionUi();
         }

         public void afterTextChanged(Editable s) {
         }
      });
      android.widget.CheckBox cbKomplainMine = this.findViewById(id.cbKomplainMine);
      this.addKindFilter(cbKomplainMine, (k) -> {
         this.kindMine = k;
         this.adapter.applyFilter();
      }, this.slugMine, () -> this.adapter.applyFilter());
      if (cbKomplainMine != null) {
         cbKomplainMine.setOnCheckedChangeListener((b, checked) -> {
            this.complaintOnlyMine = checked;
            this.adapter.applyFilter();
         });
      }
      (new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(0, 0) {
         public boolean isLongPressDragEnabled() {
            return DeliveryQueueActivity.this.canDragRun();
         }

         public int getMovementFlags(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh) {
            return !DeliveryQueueActivity.this.canDragRun() ? 0 : makeMovementFlags(3, 0);
         }

         public void onSelectedChanged(@Nullable RecyclerView.ViewHolder vh, int actionState) {
            super.onSelectedChanged(vh, actionState);
            if (actionState == ItemTouchHelper.ACTION_STATE_DRAG) DeliveryQueueActivity.this.beginRunDrag();
            else DeliveryQueueActivity.this.dragTouching = false;
         }

         public void clearView(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh) {
            super.clearView(rv, vh);
            // Bisa dipanggil di tengah penataan daftar; kartu lain bisa sudah mulai digeser lagi saat ini.
            rv.post(() -> {
               if (!DeliveryQueueActivity.this.dragTouching) DeliveryQueueActivity.this.endRunDrag();
            });
         }

         public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh, @NonNull RecyclerView.ViewHolder target) {
            int from = vh.getBindingAdapterPosition();
            int to = target.getBindingAdapterPosition();
            if (DeliveryQueueActivity.this.dragRows == null || !RunOrderLogic.move(DeliveryQueueActivity.this.dragRows, from, to)) {
               return false;
            }
            DeliveryQueueActivity.this.adapter.notifyItemMoved(from, to);
            return true;
         }

         public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int direction) {
         }
      })).attachToRecyclerView(this.rv);
      View fabNavigasiRit = this.findViewById(id.fabNavigasiRit);
      if (fabNavigasiRit != null) {
         fabNavigasiRit.setOnClickListener((v) -> this.startWizardNav());
      }

      this.barRute = this.findViewById(id.barRute);
      this.tvSelCount = (TextView)this.findViewById(id.tvSelCount);
      this.selBadgesScroll = this.findViewById(id.selBadgesScroll);
      this.selBadges = (LinearLayout)this.findViewById(id.selBadges);
      this.btnJalankanBanyak = (MaterialButton)this.findViewById(id.btnJalankanBanyak);
      this.btnJalankanBanyak.setOnClickListener((v) -> this.runSelectedTogether());
      this.btnSelAksi = (MaterialButton)this.findViewById(id.btnSelAksi);
      if (this.btnSelAksi != null) {
         this.btnSelAksi.setOnClickListener((v) -> this.showSelectionActions(v));
      }
      View clearSel = this.findViewById(id.btnSelClear);
      if (clearSel != null) {
         clearSel.setOnClickListener((v) -> {
            this.selectedIds.clear();
            this.updateSelectionUi();
            this.adapter.notifyDataSetChanged();
         });
      }
      this.cbSelectAll = (CheckBox)this.findViewById(id.cbSelectAll);
      this.cbSelectAll.setOnCheckedChangeListener((b, checked) -> {
         if (!this.syncingSelectAll) {
            // Hanya order yang TAMPIL (hasil cari/filter) yang ikut dicentang/dilepas; pilihan
            // yang sedang tersembunyi tetap (KeepSelection).
            KeepSelection.setVisible(this.selectedIds, this.visibleMineIds(), checked);

            this.updateSelectionUi();
            this.adapter.notifyDataSetChanged();
         }
      });
      this.tabs = (TabLayout)this.findViewById(id.tabs);
      this.tab1Container = this.findViewById(id.tab1Container);
      this.tab2Container = this.findViewById(id.tab2Container);
      this.tab3Container = this.findViewById(id.tab3Container);
      this.tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
         public void onTabSelected(TabLayout.Tab tab) {
            DeliveryQueueActivity.this.switchTab(tab.getPosition());
         }

         public void onTabUnselected(TabLayout.Tab tab) {
         }

         public void onTabReselected(TabLayout.Tab tab) {
         }
      });
      this.rvOtherDevices = (RecyclerView)this.findViewById(id.rvOtherDevices);
      this.tvOtherDevicesEmpty = (TextView)this.findViewById(id.tvOtherDevicesEmpty);
      this.rvOtherDevices.setLayoutManager(new LinearLayoutManager(this));
      this.otherDevicesAdapter = new OtherDevicesAdapter();
      this.rvOtherDevices.setAdapter(this.otherDevicesAdapter);
      this.etSearchOther = (TextInputEditText)this.findViewById(id.etSearchOther);
      this.etSearchOther.addTextChangedListener(new TextWatcher() {
         public void beforeTextChanged(CharSequence s, int a, int b, int c) {
         }

         public void onTextChanged(CharSequence s, int a, int b, int c) {
            DeliveryQueueActivity.this.searchOtherQuery = s == null ? "" : s.toString().trim();
            DeliveryQueueActivity.this.otherDevicesAdapter.applyFilterSort();
         }

         public void afterTextChanged(Editable s) {
         }
      });
      MaterialButtonToggleGroup sortGroupOther = (MaterialButtonToggleGroup)this.findViewById(id.sortGroupOther);
      sortGroupOther.check(this.sortOtherMode == 1 ? id.sortOtherGalon : (this.sortOtherMode == 2 ? id.sortOtherAge : id.sortOtherJarak));
      sortGroupOther.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
         if (isChecked) {
            int newMode = checkedId == id.sortOtherGalon ? 1 : (checkedId == id.sortOtherAge ? 2 : 0);
            if (newMode != this.sortOtherMode) {
               this.sortOtherMode = newMode;
               this.otherDevicesAdapter.applyFilterSort();
            }
         }
      });
      this.tvOtherSummary = (TextView)this.findViewById(id.tvOtherSummary);
      this.barClaimOther = this.findViewById(id.barClaimOther);
      this.tvClaimOtherCount = (TextView)this.findViewById(id.tvClaimOtherCount);
      this.findViewById(id.btnClaimOtherCancel).setOnClickListener((v) -> this.exitClaimSelect(false));
      this.findViewById(id.btnClaimOtherAksi).setOnClickListener((v) -> this.showOtherSelectionActions(v));
      this.findViewById(id.btnClaimOtherGo).setOnClickListener((v) -> this.confirmBulkClaimOther());

      this.rvOpenDispatch = (RecyclerView)this.findViewById(id.rvOpenDispatch);
      this.tvOpenDispatchEmpty = (TextView)this.findViewById(id.tvOpenDispatchEmpty);
      this.rvOpenDispatch.setLayoutManager(new LinearLayoutManager(this));
      this.openDispatchAdapter = new OpenDispatchAdapter();
      this.rvOpenDispatch.setAdapter(this.openDispatchAdapter);
      this.rvOpenDispatch.addItemDecoration(new PickupGroupHeader(() -> this.openDispatchAdapter.data,
            this.getResources().getDisplayMetrics().density));
      this.tvOpenSummary = (TextView)this.findViewById(id.tvOpenSummary);
      this.barClaimOpen = this.findViewById(id.barClaimOpen);
      this.tvClaimOpenCount = (TextView)this.findViewById(id.tvClaimOpenCount);
      this.findViewById(id.btnClaimOpenCancel).setOnClickListener((v) -> this.exitClaimSelect(true));
      this.cbClaimAllOther = this.addSelectAllBox(this.tvClaimOtherCount, false);
      this.cbClaimAllOpen = this.addSelectAllBox(this.tvClaimOpenCount, true);
      this.claimClearOther = this.addClearSelLink(this.tvClaimOtherCount, false);
      this.claimClearOpen = this.addClearSelLink(this.tvClaimOpenCount, true);
      this.findViewById(id.btnClaimOpenGo).setOnClickListener((v) -> this.confirmBulkClaimOpen());
      this.findViewById(id.btnClaimOpenAksi).setOnClickListener((v) -> this.showOpenSelectionActions(v));

      this.etSearchOpen = (TextInputEditText)this.findViewById(id.etSearchOpen);
      this.etSearchOpen.addTextChangedListener(new TextWatcher() {
         public void beforeTextChanged(CharSequence s, int a, int b, int c) {
         }

         public void onTextChanged(CharSequence s, int a, int b, int c) {
            DeliveryQueueActivity.this.searchOpenQuery = s == null ? "" : s.toString().trim();
            DeliveryQueueActivity.this.openDispatchAdapter.applyFilterSort();
         }

         public void afterTextChanged(Editable s) {
         }
      });
      android.widget.CheckBox cbKomplainOpen = this.findViewById(id.cbKomplainOpen);
      this.addKindFilter(cbKomplainOpen, (k) -> {
         this.kindOpen = k;
         this.openDispatchAdapter.applyFilterSort();
      }, this.slugOpen, () -> this.openDispatchAdapter.applyFilterSort());
      View searchOtherBox = this.findViewById(id.etSearchOther);
      while (searchOtherBox != null && !(searchOtherBox instanceof com.google.android.material.textfield.TextInputLayout)
            && searchOtherBox.getParent() instanceof View) {
         searchOtherBox = (View) searchOtherBox.getParent();
      }
      // Tab Perangkat Lain: baris filter yang SAMA dengan tab lain — "😠 Komplain saja" dibuat di sini
      // (tab ini tak punya checkbox di layout) lalu ikut dipindah ke baris filter oleh addKindFilter.
      android.widget.CheckBox cbKomplainOther = null;
      if (searchOtherBox != null && searchOtherBox.getParent() instanceof android.view.ViewGroup) {
         android.view.ViewGroup op = (android.view.ViewGroup) searchOtherBox.getParent();
         cbKomplainOther = new com.google.android.material.checkbox.MaterialCheckBox(this);
         cbKomplainOther.setText("😠 Komplain saja");
         cbKomplainOther.setTextSize(11f);
         cbKomplainOther.setMinWidth(0);
         cbKomplainOther.setMinimumWidth(0);
         cbKomplainOther.setOnCheckedChangeListener((b, checked) -> {
            this.complaintOnlyOther = checked;
            this.otherDevicesAdapter.applyFilterSort();
         });
         op.addView(cbKomplainOther, op.indexOfChild(searchOtherBox) + 1);
      }
      this.addKindFilter(cbKomplainOther != null ? cbKomplainOther : searchOtherBox, (k) -> {
         this.kindOther = k;
         this.otherDevicesAdapter.applyFilterSort();
      }, this.slugOther, () -> this.otherDevicesAdapter.applyFilterSort());
      if (cbKomplainOpen != null) {
         cbKomplainOpen.setOnCheckedChangeListener((b, checked) -> {
            this.complaintOnlyOpen = checked;
            this.openDispatchAdapter.applyFilterSort();
         });
      }
      MaterialButtonToggleGroup sortGroupOpen = (MaterialButtonToggleGroup)this.findViewById(id.sortGroupOpen);
      sortGroupOpen.check(this.sortOpenMode == 1 ? id.sortOpenGalon : (this.sortOpenMode == 2 ? id.sortOpenAge : id.sortOpenJarak));
      sortGroupOpen.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
         if (isChecked) {
            int newMode = checkedId == id.sortOpenGalon ? 1 : (checkedId == id.sortOpenAge ? 2 : 0);
            if (newMode != this.sortOpenMode) {
               this.sortOpenMode = newMode;
               this.openDispatchAdapter.applyFilterSort();
            }
         }
      });
      SettingsDao sdao = new SettingsDao(DatabaseHelper.getInstance(this));
      this.strategyCollapsed = sdao.isDeliveryStrategyCollapsed();
      this.strategyHidden = sdao.isDeliveryStrategyHidden();
      this.runningIds.clear();
      this.runningIds.addAll(sdao.getDeliveryRunningTrxIds());
      this.sejalurOrder = SejalurPlanLogic.decodeOrder(sdao.getSejalurOrder());
      this.runManual = sdao.getRunManual();
      View strategyHeader = this.findViewById(id.strategyHeader);
      if (strategyHeader != null) {
         strategyHeader.setOnClickListener((v) -> this.toggleStrategyCollapsed());
      }

      View strategyAll = this.findViewById(id.tvStrategyAll);
      if (strategyAll != null) {
         strategyAll.setOnClickListener((v) -> {
            if (this.strategyPage > 0) this.showFullTripKhusus();
            else this.showFullStrategy();
         });
      }

      View btnJalankanRit = this.findViewById(id.btnJalankanRit);
      if (btnJalankanRit != null) {
         btnJalankanRit.setOnClickListener((v) -> {
            if (this.strategyPage > 0) this.confirmStartTripKhusus();
            else this.runStrategyTrip(null);
         });
      }

      View btnBroadcast = this.findViewById(id.btnBroadcastMasalah);
      if (btnBroadcast != null) btnBroadcast.setOnClickListener((v) -> this.showBroadcastMasalah());
      View btnRefreshRit = this.findViewById(id.btnRefreshRit);
      if (btnRefreshRit != null) {
         btnRefreshRit.setOnClickListener((v) -> this.refreshRit(v, null, false, null));
      }
      this.setupStrategySwipe();
      if (this.newQueueUi) this.setupNewQueueTools();

   }

   /** Tampilan baru: kotak cari dan dua baris saringan dilipat di balik satu tombol; tombol Komplain selalu terlihat. */
   private void setupNewQueueTools() {
      TabLayout.Tab mine = this.tabs.getTabAt(0);
      if (mine != null) mine.setText("Antrean Saya");
      View search = this.findViewById(id.tilSearchMine);
      if (search != null) this.queueToolViews.add(search);
      android.widget.CheckBox cb = this.findViewById(id.cbKomplainMine);
      // addKindFilter memindah kotak centang ke baris geser; baris produk/wilayah disisipkan tepat di bawahnya.
      View row = cb;
      while (row != null && row.getParent() instanceof View && row.getParent() != this.tab1Container) row = (View) row.getParent();
      android.view.ViewGroup box = (android.view.ViewGroup) this.tab1Container;
      int at = row != null ? box.indexOfChild(row) : -1;
      if (at >= 0) {
         this.queueToolViews.add(row);
         View next = box.getChildAt(at + 1);
         if (next instanceof LinearLayout) this.queueToolViews.add(next);
      }
      View bar = this.findViewById(id.rowQueueTools);
      if (bar != null) bar.setVisibility(View.VISIBLE);
      // Ruang supaya kartu terakhir bisa digulir lepas dari tombol navigasi mengambang.
      this.rv.setClipToPadding(false);
      this.rv.setPadding(this.rv.getPaddingLeft(), this.rv.getPaddingTop(), this.rv.getPaddingRight(),
            Math.max(this.rv.getPaddingBottom(), this.dp(96.0F)));
      View open = this.findViewById(id.btnQueueTools);
      if (open != null) open.setOnClickListener((v) -> {
         this.queueToolsOpen = !this.queueToolsOpen;
         this.updateNewQueueTools();
      });
      View komplain = this.findViewById(id.btnQueueKomplain);
      if (komplain != null && cb != null) komplain.setOnClickListener((v) -> cb.toggle());
      this.updateNewQueueTools();
   }

   private boolean mineFilterActive() {
      return !this.searchMineQuery.isEmpty() || this.complaintOnlyMine || this.kindMine != KIND_ALL
            || !this.slugMine.isEmpty() || !this.tagFiltersEmpty(this.slugMine);
   }

   private void updateNewQueueTools() {
      if (!this.newQueueUi) return;
      for (View v : this.queueToolViews) v.setVisibility(this.queueToolsOpen ? View.VISIBLE : View.GONE);
      MaterialButton open = this.findViewById(id.btnQueueTools);
      if (open != null) {
         open.setText(this.queueToolsOpen ? "Tutup saringan" : (this.mineFilterActive() ? "Saringan aktif" : "Cari dan saring"));
      }
      MaterialButton komplain = this.findViewById(id.btnQueueKomplain);
      if (komplain != null) {
         int n = 0;
         // Saat rit berjalan daftar hanya berisi perhentian rit, jadi hitungannya pun dari situ.
         List<Transaction> shown = this.isRunning() && !this.selectionMode ? this.runStops() : this.adapter.data;
         for (Transaction t : shown) if (t.isComplained()) n++;
         String label = QueueCardText.complaintButton(n, this.complaintOnlyMine);
         komplain.setText(label);
         komplain.setVisibility(label.isEmpty() ? View.GONE : View.VISIBLE);
      }
   }

   private void switchNewQueueUi() {
      SettingsDao sd = new SettingsDao(DatabaseHelper.getInstance(this));
      sd.set(K_NEW_QUEUE_UI, this.newQueueUi ? "0" : "1");
      this.recreate();
   }

   // ------------------------------------------------------------------ Refresh RIT (rute terpendek)

   /** Fix GPS sesegar ini dianggap "posisi sekarang" tanpa menunggu fix baru. */
   private static final long RIT_FIX_FRESH_MS = 2 * 60 * 1000L;
   /** Batas tunggu fix GPS baru sebelum tetap mengirim (server lalu memakai ping terakhir / cabang). */
   private static final long RIT_FIX_TIMEOUT_MS = 8000L;

   /**
    * 🔄 Refresh RIT: ambil posisi HP sekarang → server menyusun ulang SELURUH antrean jadi urutan antar
    * terpendek menurut jarak TEMPUH (OSRM), termasuk balik ke cabang tiap rit, lalu menulisnya sebagai
    * urutan (delivery_seq). Urutan baru tiba lewat sinkron → kartu Strategi & daftar ikut berubah.
    */
   /**
    * 🔄 di header saat rit berjalan: susun ulang HANYA pemberhentian rit ini dari posisi sekarang.
    *
    * @param quiet     dipanggil sendiri oleh HP, bukan ditekan kurir ({@link #sendRefreshRit})
    * @param onSuccess dijalankan (UI thread) hanya bila server BENAR-BENAR menulis urutan baru — gagal /
    *                  tak terkirim → keadaan HP dibiarkan apa adanya
    */
   private void refreshRunRoute(View btn, boolean quiet, @Nullable Runnable onSuccess) {
      List<String> uuids = new ArrayList<>();
      for (Transaction t : this.runStops()) {
         String u = this.dao.getSyncUuidById(t.getId());
         if (u != null && !u.isEmpty()) uuids.add(u);
      }
      if (uuids.size() < 2) {
         if (!quiet) Toast.makeText(this, uuids.isEmpty() ? "Order rit ini belum tersinkron ke server." : "Rit ini hanya satu pemberhentian.", 0).show();
         return;
      }
      this.refreshRit(btn, uuids, quiet, onSuccess);
   }

   /** @param onlyUuids null = seluruh antrean (Refresh RIT); isi = hanya pemberhentian rit berjalan. */
   private void refreshRit(View btn, @Nullable List<String> onlyUuids, boolean quiet, @Nullable Runnable onSuccess) {
      SyncSettings cfg = this.syncCfg();
      if (!cfg.isEnrolled()) {
         Toast.makeText(this, "Perangkat belum terhubung ke server.", 1).show();
         return;
      }
      btn.setEnabled(false);
      if (!quiet) Toast.makeText(this, "Menghitung rute terpendek dari posisi Anda…", 0).show();
      final long manualAt = this.runManualAt();
      this.currentFixForRit((loc) -> {
         if (this.runManualAt() != manualAt) {
            btn.setEnabled(true);   // digeser lagi selama menunggu GPS: geseran itu yang terakhir
            return;
         }
         this.sendRefreshRit(btn, cfg, loc, onlyUuids, manualAt, quiet, onSuccess);
      });
   }

   /** Posisi sekarang: fix terakhir yang masih segar, else tunggu satu fix baru (maks 8 dtk), else null. */
   @SuppressLint("MissingPermission")
   private void currentFixForRit(java.util.function.Consumer<Location> done) {
      boolean granted = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == 0
              || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == 0;
      LocationManager lm = (LocationManager) this.getSystemService(LOCATION_SERVICE);
      if (!granted || lm == null) {
         done.accept(null);
         return;
      }
      Location best = null;
      for (String p : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER}) {
         try {
            Location l = lm.getLastKnownLocation(p);
            if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
         } catch (Exception ignored) {}
      }
      if (best != null && System.currentTimeMillis() - best.getTime() <= RIT_FIX_FRESH_MS) {
         done.accept(best);
         return;
      }
      final Location stale = best;
      final boolean[] finished = {false};
      final Handler h = new Handler(Looper.getMainLooper());
      final LocationListener[] holder = new LocationListener[1];
      holder[0] = new LocationListener() {
         @Override public void onLocationChanged(@NonNull Location location) {
            if (finished[0]) return;
            finished[0] = true;
            try { lm.removeUpdates(this); } catch (Exception ignored) {}
            done.accept(location);
         }
         @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
         @Override public void onProviderEnabled(@NonNull String provider) {}
         @Override public void onProviderDisabled(@NonNull String provider) {}
      };
      try {
         if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0L, 0f, holder[0], Looper.getMainLooper());
         }
         if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 0L, 0f, holder[0], Looper.getMainLooper());
         }
      } catch (Exception ignored) {}
      h.postDelayed(() -> {
         if (finished[0]) return;
         finished[0] = true;
         try { lm.removeUpdates(holder[0]); } catch (Exception ignored) {}
         // Fix lama (≤ 30 mnt) masih lebih baik daripada titik cabang.
         done.accept(stale != null && System.currentTimeMillis() - stale.getTime() <= 30 * 60 * 1000L ? stale : null);
      }, RIT_FIX_TIMEOUT_MS);
   }

   /**
    * @param manualAt versi urutan kurir ({@link #runManual}) yang dilepas bila berhasil; 0 = tak ada
    * @param quiet    bukan kurir yang menekan: hasilnya toast, dialog hanya bila ada batas antar yang terlewat, dan
    *                 "terlalu sering" (429) didiamkan
    */
   private void sendRefreshRit(View btn, SyncSettings cfg, @Nullable Location loc, @Nullable List<String> onlyUuids,
                               long manualAt, boolean quiet, @Nullable Runnable onSuccess) {
      (new Thread(() -> {
         String okMsg = null;
         String errMsg = null;
         boolean late = false;
         final List<String[]> warned = new ArrayList<>();
         try {
            JSONObject body = new JSONObject();
            if (loc != null) {
               body.put("lat", loc.getLatitude());
               body.put("lng", loc.getLongitude());
            }
            if (onlyUuids != null) body.put("uuids", new JSONArray(onlyUuids));
            synchronized (RUN_ORDER_NET) {
               JSONObject r = (new SyncApi(cfg)).optimizeRoute(body);
               okMsg = r.optString("message", "Rute disusun ulang.");
               JSONArray warnings = r.optJSONArray("deadline_warnings");
               for (int i = 0; warnings != null && i < warnings.length(); i++) {
                  JSONObject w = warnings.optJSONObject(i);
                  String text = w != null ? w.optString("text", "").trim() : "";
                  if (!text.isEmpty() && !okMsg.contains(text)) okMsg += "\n\n" + text;
                  late = true;
               }
               warned.addAll(warningRows(warnings));
               if (manualAt > 0L) {
                  // Di sini, bukan di utas UI: layar bisa sudah tertutup, dan kiriman geseran yang mengantre harus batal.
                  List<String> order = new ArrayList<>();
                  JSONArray o = r.optJSONArray("order");
                  for (int i = 0; o != null && i < o.length(); i++) order.add(o.optString(i));
                  this.dao.releaseRunManual(manualAt, order);
               }
            }
         } catch (SyncApi.SyncException se) {
            try { errMsg = (new JSONObject(se.body)).optString("message", null); } catch (Exception ignored) {}
            if (errMsg == null) errMsg = "Gagal menyusun rute (kode " + se.code + ").";
            if (quiet && se.code == 429) errMsg = "";
         } catch (Exception e) {
            errMsg = "Gagal menyusun rute — periksa koneksi internet.";
         }
         final String fOk = okMsg;
         final String fErr = errMsg;
         final boolean asToast = quiet && !late;
         this.runOnUiThread(() -> {
            if (this.isFinishing() || this.isDestroyed()) return;
            btn.setEnabled(true);
            if (fOk != null) {
               if (onSuccess != null) onSuccess.run();
               if (manualAt > 0L) this.loadData();   // ✋ dilepas → rute otomatis langsung tampil
               // Kurir menggeser kartu selagi rutenya dihitung: urutannya yang dipakai, jadi kabar ini tak berlaku.
               boolean ownOrder = (new SettingsDao(DatabaseHelper.getInstance(this))).getRunManual() != null;
               if (!ownOrder && (asToast || this.dragRows != null)) Toast.makeText(this, fOk, 1).show();   // dialog akan melepas kartunya
               // Pesan (jumlah rit, km, hemat berapa) cukup panjang untuk toast → dialog singkat. Peringatannya dianggap terbaca
               // baru saat ditutup: navigasi bisa selesai menghitung lebih dulu dan Maps menutupi dialog ini.
               else if (!ownOrder) (new AlertDialog.Builder(this)).setTitle("🔄 Rit Diperbarui").setMessage(fOk)
                       .setPositiveButton("OK", (DialogInterface.OnClickListener) null)
                       .setOnDismissListener((d) -> { for (String[] w : warned) this.navWarned.add(w[0]); }).show();
               // Urutan baru (delivery_seq) tiba lewat pull → syncedReceiver memuat ulang daftar.
               SyncScheduler.syncNow(this.getApplicationContext());
            } else if (!fErr.isEmpty()) {
               Toast.makeText(this, fErr, 1).show();
            }
         });
      })).start();
   }

   private void switchTab(int idx) {
      if (this.selectionMode) {
         this.exitSelectionMode();
      }

      this.activeTab = idx;
      this.tab1Container.setVisibility(idx == 0 ? 0 : 8);
      this.tab2Container.setVisibility(idx == 1 ? 0 : 8);
      this.tab3Container.setVisibility(idx == 2 ? 0 : 8);
      if (idx == 1) {
         this.loadOtherDevices();
      }

      this.invalidateOptionsMenu();
   }

   private void toggleStrategyCollapsed() {
      this.strategyCollapsed = !this.strategyCollapsed;
      (new SettingsDao(DatabaseHelper.getInstance(this))).setDeliveryStrategyCollapsed(this.strategyCollapsed);
      this.applyStrategyCollapsed();
   }

   /** Menu overflow "Sembunyikan/Tampilkan Strategi Pengiriman" — kartu HILANG SELURUHNYA (judul
    *  ikut), beda dari toggleStrategyCollapsed yang cuma melipat isinya. Re-render langsung dari
    *  daftar antrean yang sudah dimuat, bukan query DB baru — kartu ini murni derivasi tampilan. */
   private void toggleStrategyHidden() {
      this.strategyHidden = !this.strategyHidden;
      (new SettingsDao(DatabaseHelper.getInstance(this))).setDeliveryStrategyHidden(this.strategyHidden);
      Toast.makeText(this, this.strategyHidden ? "Strategi Pengiriman disembunyikan" : "Strategi Pengiriman ditampilkan", 0).show();
      if (this.adapter != null) {
         this.renderStrategy(this.adapter.data);
      }
   }

   private void applyStrategyCollapsed() {
      View body = this.findViewById(id.strategyBody);
      if (body != null) {
         body.setVisibility(this.strategyCollapsed ? 8 : 0);
      }

      TextView chev = (TextView)this.findViewById(id.tvStrategyChevron);
      if (chev != null) {
         chev.setText(this.strategyCollapsed ? "▸" : "▾");
      }

   }

   public boolean onCreateOptionsMenu(Menu menu) {
      // Tak ada menu overflow di layar terpandu — semua aksi kurir sudah ada di panel/tombol.
      if (this.guidedMode) return false;
      this.getMenuInflater().inflate(R.menu.menu_delivery_queue, menu);
      return super.onCreateOptionsMenu(menu);
   }

   public boolean onPrepareOptionsMenu(Menu menu) {
      MenuItem it = menu.findItem(id.action_report_obstacle);
      if (it != null) {
         it.setVisible(this.activeTab == 0);
      }

      // 📢 Broadcast WA Masalah: ketiga tab (dialog memilih sumber sesuai tab yang dibuka).
      MenuItem bc = menu.findItem(id.action_broadcast_masalah);
      if (bc != null) {
         bc.setVisible(true);
      }

      MenuItem outside = menu.findItem(id.action_release_outside_wilayah);
      if (outside != null) {
         outside.setVisible(this.activeTab == 0);
      }

      MenuItem takeWil = menu.findItem(id.action_take_wilayah);
      if (takeWil != null) {
         takeWil.setVisible(this.activeTab == 0);
      }

      // 🛣️ Kirim Sejalur: hanya HP delivery yang terhubung (server menolak perangkat non-delivery).
      MenuItem sejalur = menu.findItem(id.action_kirim_sejalur);
      if (sejalur != null) {
         SyncSettings cfg = this.syncCfg();
         sejalur.setVisible(this.activeTab == 0 && cfg.isEnrolled() && cfg.isDeliveryDevice());
      }

      MenuItem toggleStrategy = menu.findItem(id.action_toggle_strategy);
      if (toggleStrategy != null) {
         toggleStrategy.setVisible(false);
      }

      MenuItem newUi = menu.findItem(id.action_new_queue_ui);
      if (newUi != null) {
         newUi.setVisible(!this.guidedMode);
         newUi.setTitle(this.newQueueUi ? "Kembali ke tampilan lama" : "Coba tampilan antrean baru");
         if (this.newQueueUi) {
            menu.findItem(id.action_view_other_device).setTitle("Lihat Antrean Perangkat Lain");
            menu.findItem(id.action_delivery_map).setTitle("🗺 Peta Antrean Delivery");
         }
      }

      return super.onPrepareOptionsMenu(menu);
   }

   public boolean onOptionsItemSelected(MenuItem item) {
      if (item.getItemId() == id.action_view_other_device) {
         this.pickOtherDeviceThenView();
         return true;
      } else if (item.getItemId() == id.action_delivery_map) {
         this.startActivity(new Intent(this, DeliveryMapActivity.class));
         return true;
      } else if (item.getItemId() == id.action_report_obstacle) {
         this.openObstacleReport();
         return true;
      } else if (item.getItemId() == id.action_broadcast_masalah) {
         this.showBroadcastMasalah();
         return true;
      } else if (item.getItemId() == id.action_delivery_history) {
         this.startActivity(new Intent(this, DeliveryHistoryActivity.class));
         return true;
      } else if (item.getItemId() == id.action_release_outside_wilayah) {
         this.releaseOutsideWilayah();
         return true;
      } else if (item.getItemId() == id.action_take_wilayah) {
         this.showTakeWilayahDialog(false);
         return true;
      } else if (item.getItemId() == id.action_kirim_sejalur) {
         this.startKirimSejalur();
         return true;
      } else if (item.getItemId() == id.action_pending_queue) {
         this.showTertundaQueueDialog();
         return true;
      } else if (item.getItemId() == id.action_toggle_strategy) {
         this.toggleStrategyHidden();
         return true;
      } else if (item.getItemId() == id.action_new_queue_ui) {
         this.switchNewQueueUi();
         return true;
      } else {
         return super.onOptionsItemSelected(item);
      }
   }

   /**
    * 📥 Ambil Alih Sesuai Wilayah: daftar wilayah cabang (NAMA + perangkat penugasan + jumlah order di
    * perangkat lain / Pesanan Terbuka); kurir mencentang satu atau BANYAK wilayah lalu semua ordernya
    * diambil alih ke Antrean Saya (server: DeliveryWilayahTake). Penjualan default dicentang, Ambil
    * Galon Saja tidak — sama dengan dialog ▶.
    */
   /** @param wantRun dibuka dari "➕ Tambah ke Rit": hasilnya (termasuk Antrian Saya yang belum ikut rit) langsung
    *                 dimasukkan ke rit berjalan. Parameter, bukan field: penanda yang tertinggal sesudah gagal memuat
    *                 dulu membuat Ambil Antrean biasa ikut terbaca sebagai tambah ke rit. */
   private void showTakeWilayahDialog(boolean wantRun) {
      SyncSettings cfg = this.syncCfg();
      if (!cfg.isEnrolled()) {
         Toast.makeText(this, "Perangkat belum terhubung ke server.", Toast.LENGTH_LONG).show();
         return;
      }
      if (!cfg.isDeliveryDevice()) {
         Toast.makeText(this, "Hanya perangkat delivery yang bisa mengambil alih order.", Toast.LENGTH_LONG).show();
         return;
      }
      android.app.ProgressDialog wait = new android.app.ProgressDialog(this);
      wait.setMessage("Memuat wilayah…");
      wait.setCancelable(false);
      wait.show();
      (new Thread(() -> {
         JSONArray zones = null;
         JSONObject deadline = null;
         String err = null;
         try {
            JSONObject r = (new SyncApi(cfg)).deliveryWilayah();
            zones = r.optJSONArray("wilayah");
            deadline = r.optJSONObject("deadline");
         } catch (SyncApi.SyncException se) {
            err = se.serverMessage();
         } catch (Exception e) {
            err = "Gagal memuat wilayah — periksa koneksi internet.";
         }
         final JSONArray fz = zones;
         final JSONObject fd = deadline;
         final String fe = err;
         this.runOnUiThread(() -> {
            try { wait.dismiss(); } catch (Exception ignored) {}
            if (this.isFinishing() || this.isDestroyed()) return;
            if (fz == null) {
               Toast.makeText(this, fe != null && !fe.isEmpty() ? fe : "Gagal memuat wilayah.", Toast.LENGTH_LONG).show();
               return;
            }
            this.askAddOrReplaceThenTake(fz, fd, wantRun);
         });
      })).start();
   }

   /** Antrean Saya yang dilepas jadi Pesanan Terbuka SETELAH Ambil Antrean berhasil (pilihan "Ubah"); null = Tambahkan. */
   @Nullable
   private List<Transaction> releaseAfterTake = null;

   /**
    * Antrean Saya masih berisi order → tanya dulu: ➕ Tambahkan (antrean lama tetap) atau 🔄 Ubah (antrean lama
    * dilepas jadi Pesanan Terbuka). Pelepasan baru dijalankan setelah pengambilan BERHASIL, jadi membatalkan dialog
    * Ambil Antrean / gagal mengambil tak pernah mengosongkan antrean. Order yang sedang dijalankan di rit tak ikut dilepas.
    */
   private void askAddOrReplaceThenTake(JSONArray zones, @Nullable JSONObject deadline, boolean wantRun) {
      this.releaseAfterTake = null;
      if (wantRun && this.isRunning()) {
         this.renderTakeQueueDialog(zones, deadline, true);
         return;
      }
      List<Transaction> scope = this.adapter != null && this.adapter.data != null ? this.adapter.data : new ArrayList<>();
      java.util.Set<Long> running = new java.util.HashSet<>();
      if (this.isRunning()) for (Transaction t : this.runStops()) running.add(t.getId());
      List<Transaction> mine = new ArrayList<>();
      for (Transaction t : scope) {
         if (t != null && !running.contains(t.getId()) && "PENDING".equals(t.getDeliveryStatus())) mine.add(t);
      }
      if (mine.isEmpty()) {
         this.renderTakeQueueDialog(zones, deadline, false);
         return;
      }
      (new AlertDialog.Builder(this)).setTitle("Antrean Saya masih berisi " + mine.size() + " order")
            .setMessage("Ambil antrean baru dengan cara apa?\n\n"
                  + "➕ TAMBAHKAN — order baru ditambahkan, antrean saya tetap.\n"
                  + "🔄 UBAH — setelah order baru berhasil diambil, antrean saya di bawah ini dilepas jadi PESANAN TERBUKA (perangkat mana pun bisa mengklaimnya).\n\n"
                  + this.numberedNames(mine))
            .setPositiveButton("➕ Tambahkan", (d, w) -> this.renderTakeQueueDialog(zones, deadline, false))
            .setNeutralButton("🔄 Ubah", (d, w) -> {
               this.releaseAfterTake = mine;
               this.renderTakeQueueDialog(zones, deadline, false);
            })
            .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).show();
   }

   /**
    * 📥 Ambil Antrean — dua opsi: (1) SESUAI WILAYAH SAYA (area primer + sekunder) + "ambil berapa galon";
    * (2) CUSTOM: rentang jarak perjalanan darat dari posisi HP atau kios (default 0–5 km), arah mata angin dan/atau wilayah perangkat terpilih
    * (dipaksa walau bukan wilayah saya, boleh banyak) + "ambil berapa galon". Server: DeliveryTakeQueue.
    */
   /** Dialog Ambil Antrean terakhir: dibuka lagi dengan isian utuh untuk mengatur ulang. */
   private AlertDialog takeDialog;

   /** Isi dialog Ambil Antrean dengan sisa target: total galon dan jumlah per produk. */
   private java.util.function.BiConsumer<Integer, Map<String, Integer>> takeFillRemaining;
   /** Jumlah di pilihan ⏰ dihitung saat dialog dimuat; sesudah ada yang terambil angkanya basi → dibuang dari label. */
   private Runnable takeForgetCount;
   /** Baris Cek Order yang dicentang, dasar hitung galon per produk yang terambil. */
   private List<JSONObject> takePickedRows = new ArrayList<>();

   /** Target belum terpenuhi sesudah Ambil: tawarkan menambah dengan sisa target terisi di dialog. */
   private void offerTakeMore(JSONObject body, List<String> uuids, int takenGalon) {
      if (this.takeFillRemaining == null || this.takeDialog == null) return;
      JSONObject caps = body.optJSONObject("slug_caps");
      int left;
      Map<String, Integer> capsLeft = new LinkedHashMap<>();
      String msg;
      if (caps != null) {
         Map<String, Integer> targets = new LinkedHashMap<>();
         for (java.util.Iterator<String> it = caps.keys(); it.hasNext(); ) {
            String k = it.next();
            targets.put(k, caps.optInt(k));
         }
         Map<String, Integer> taken = new java.util.HashMap<>();
         for (JSONObject row : this.takePickedRows) {
            JSONArray slugs = row.optBoolean("pickup_only") || !uuids.contains(row.optString("uuid")) ? null : row.optJSONArray("item_slugs");
            for (int i = 0; slugs != null && i < slugs.length(); i++) {
               JSONObject it = slugs.optJSONObject(i);
               if (it == null) continue;
               String k = it.optString("slug").trim().toUpperCase(Locale.US);
               taken.merge(k, (int) Math.ceil(it.optDouble("qty", 0)), Integer::sum);
            }
         }
         capsLeft = com.crowja.damiupos.util.TakeRemainder.perSlug(targets, taken);
         left = 0;
         if (com.crowja.damiupos.util.TakeRemainder.sum(capsLeft) <= 0) return;
         StringBuilder sb = new StringBuilder("Komposisi belum terpenuhi. Sisa:");
         for (Map.Entry<String, Integer> e : capsLeft.entrySet()) {
            if (e.getValue() > 0) sb.append("\n• ").append(e.getKey()).append(": ").append(e.getValue()).append(" galon");
         }
         msg = sb.append("\n\nTambah order lagi?").toString();
      } else {
         int target = body.optInt("max_galon", 0);
         left = com.crowja.damiupos.util.TakeRemainder.total(target, takenGalon);
         if (left <= 0) return;
         msg = "Terambil " + takenGalon + " dari " + target + " galon. Sisa " + left + " galon.\n\nTambah order lagi?";
      }
      final int leftF = left;
      final Map<String, Integer> capsF = capsLeft;
      (new AlertDialog.Builder(this)).setTitle("Target belum terpenuhi").setMessage(msg)
            .setPositiveButton("Tambah", (d, w) -> {
               this.takeFillRemaining.accept(leftF, capsF);
               this.reopenTakeDialog();
            })
            .setNegativeButton("Selesai", (DialogInterface.OnClickListener) null).show();
   }

   private void reopenTakeDialog() {
      if (this.takeDialog != null && !this.isFinishing() && !this.isDestroyed()) this.takeDialog.show();
   }

   /**
    * Label pilihan ⏰ di Ambil Antrean. {@code deadline} = {@code {other:{promise,target,galon}, mine:{…}}} dari server:
    * other = perangkat lain + Pesanan Terbuka, mine = antrean sendiri yang belum jalan (hanya ikut di Tambah ke Rit).
    * Server lama tak mengirimnya → label tanpa jumlah.
    */
   private static String takeDeadlineLabel(@Nullable JSONObject deadline, boolean forRun) {
      JSONObject other = deadline != null ? deadline.optJSONObject("other") : null;
      if (other == null) return DeadlineText.TAKE_LABEL;
      JSONObject mine = forRun ? deadline.optJSONObject("mine") : null;
      return DeadlineText.takeLabel(other.optInt("promise", 0) + (mine != null ? mine.optInt("promise", 0) : 0),
            other.optInt("target", 0) + (mine != null ? mine.optInt("target", 0) : 0));
   }

   private void renderTakeQueueDialog(JSONArray zones, @Nullable JSONObject deadline, boolean wantRun) {
      final boolean forRun = wantRun && this.isRunning();
      int pad = this.dp(20f);
      LinearLayout box = new LinearLayout(this);
      box.setOrientation(LinearLayout.VERTICAL);
      box.setPadding(pad, this.dp(8f), pad, 0);
      final android.widget.RadioButton rbMine = new android.widget.RadioButton(this);
      rbMine.setText("🧭 Sesuai wilayah saya (area utama + tambahan)");
      rbMine.setId(View.generateViewId());
      final android.widget.RadioButton rbCustom = new android.widget.RadioButton(this);
      rbCustom.setText("⚙️ Custom (jarak / wilayah perangkat)");
      rbCustom.setId(View.generateViewId());
      android.widget.RadioGroup rg = new android.widget.RadioGroup(this);
      final android.widget.RadioButton rbOpen = new android.widget.RadioButton(this);
      rbOpen.setText("📢 Pesanan Terbuka");
      rbOpen.setId(View.generateViewId());
      // ⏰ dan 🚰 hari ini (semua wilayah + Pesanan Terbuka), jam berangkat terdekat dulu. Pertama supaya terlihat, tapi tidak
      // tercentang sendiri: pilihan ini juga mengambil dari antrean kurir lain.
      final android.widget.RadioButton rbDeadline = new android.widget.RadioButton(this);
      rbDeadline.setText(takeDeadlineLabel(deadline, forRun));
      rbDeadline.setId(View.generateViewId());
      this.takeForgetCount = () -> rbDeadline.setText(DeadlineText.TAKE_LABEL);
      rg.addView(rbDeadline);
      rg.addView(rbMine);
      rg.addView(rbCustom);
      // Setelan Custom ada di popup sendiri; di sini cukup ringkasannya.
      final LinearLayout customSum = new LinearLayout(this);
      customSum.setOrientation(LinearLayout.HORIZONTAL);
      customSum.setGravity(android.view.Gravity.CENTER_VERTICAL);
      customSum.setPadding(this.dp(32f), 0, 0, this.dp(4f));
      customSum.setVisibility(View.GONE);
      final TextView tvCustomSum = new TextView(this);
      tvCustomSum.setTextSize(13f);
      tvCustomSum.setTextColor(ThemeColors.primary(this));
      customSum.addView(tvCustomSum, new LinearLayout.LayoutParams(0, -2, 1f));
      TextView btCustomEdit = new TextView(this);
      btCustomEdit.setText("Ubah");
      btCustomEdit.setTextSize(14f);
      btCustomEdit.setTypeface(null, android.graphics.Typeface.BOLD);
      btCustomEdit.setTextColor(ThemeColors.primary(this));
      btCustomEdit.setPadding(this.dp(12f), this.dp(8f), this.dp(4f), this.dp(8f));
      customSum.addView(btCustomEdit);
      rg.addView(customSum);
      rg.addView(rbOpen);
      final android.widget.RadioButton rbOldest = new android.widget.RadioButton(this);
      rbOldest.setText("⏳ Umur Tertua (semua wilayah + Pesanan Terbuka)");
      rbOldest.setId(View.generateViewId());
      rg.addView(rbOldest);
      box.addView(rg);
      // Umur Tertua: zona yang disapu — bawaan SEMUA tercentang (Pesanan Terbuka selalu ikut).
      final LinearLayout oldest = new LinearLayout(this);
      oldest.setOrientation(LinearLayout.VERTICAL);
      oldest.setPadding(this.dp(16f), 0, 0, 0);
      oldest.setVisibility(View.GONE);
      final List<android.widget.CheckBox> oldBoxes = new ArrayList<>();
      final List<Integer> oldIdx = new ArrayList<>();
      for (int i = 0; i < zones.length(); i++) {
         JSONObject z = zones.optJSONObject(i);
         if (z == null) continue;
         String dev = strJson(z, "device_name");
         android.widget.CheckBox cb = new android.widget.CheckBox(this);
         cb.setText("🧭 " + safe(z.optString("label")) + " · 📱 " + (dev != null && !dev.isEmpty() ? dev : "tanpa perangkat"));
         cb.setChecked(true);
         oldest.addView(cb);
         oldBoxes.add(cb);
         oldIdx.add(z.optInt("index", i));
      }
      box.addView(oldest);

      final LinearLayout custom = new LinearLayout(this);
      custom.setOrientation(LinearLayout.VERTICAL);
      custom.setPadding(pad, this.dp(8f), pad, 0);
      TextView lblKm = new TextView(this);
      lblKm.setText("Jarak perjalanan darat dari (geser ke paling kanan = tanpa batas):");
      custom.addView(lblKm);
      final android.widget.RadioButton rbFromMe = new android.widget.RadioButton(this);
      rbFromMe.setText("📍 Posisi saya");
      rbFromMe.setId(View.generateViewId());
      final android.widget.RadioButton rbFromKios = new android.widget.RadioButton(this);
      rbFromKios.setText("🏪 Kios");
      rbFromKios.setId(View.generateViewId());
      android.widget.RadioGroup rgKmFrom = new android.widget.RadioGroup(this);
      rgKmFrom.setOrientation(LinearLayout.HORIZONTAL);
      rgKmFrom.addView(rbFromMe);
      rgKmFrom.addView(rbFromKios);
      rbFromMe.setChecked(true);
      custom.addView(rgKmFrom);
      final TextView tvKmRange = new TextView(this);
      tvKmRange.setTextSize(15f);
      tvKmRange.setTypeface(null, android.graphics.Typeface.BOLD);
      tvKmRange.setTextColor(ThemeColors.primary(this));
      tvKmRange.setPadding(0, this.dp(6f), 0, 0);
      custom.addView(tvKmRange);
      final com.google.android.material.slider.RangeSlider kmSlider = new com.google.android.material.slider.RangeSlider(this);
      kmSlider.setValueFrom(TakeKmRange.SCALE_MIN);
      kmSlider.setValueTo(TakeKmRange.SCALE_MAX);
      kmSlider.setStepSize(TakeKmRange.STEP);
      kmSlider.setMinSeparationValue(TakeKmRange.STEP);
      kmSlider.setLabelBehavior(com.google.android.material.slider.LabelFormatter.LABEL_GONE);
      kmSlider.setTickVisible(false);
      kmSlider.setValues(TakeKmRange.DEFAULT_MIN, TakeKmRange.DEFAULT_MAX);
      tvKmRange.setText(TakeKmRange.label(TakeKmRange.DEFAULT_MIN, TakeKmRange.DEFAULT_MAX));
      kmSlider.addOnChangeListener((sl, value, fromUser) ->
            tvKmRange.setText(TakeKmRange.label(sl.getValues().get(0), sl.getValues().get(1))));
      custom.addView(kmSlider);
      // 🧭 Kirim ke Arah: ketuk kuadran Utara/Timur/Selatan/Barat (boleh beberapa) — dihitung dari acuan di atas.
      TextView lblDir = new TextView(this);
      lblDir.setText("Kirim ke arah (ketuk satu atau beberapa kuadran, dihitung dari acuan di atas):");
      lblDir.setPadding(0, this.dp(10f), 0, 0);
      custom.addView(lblDir);
      final com.crowja.damiupos.util.DirectionPieView dirPie = new com.crowja.damiupos.util.DirectionPieView(this);
      final TextView tvDir = new TextView(this);
      tvDir.setTextSize(14f);
      tvDir.setTypeface(null, android.graphics.Typeface.BOLD);
      tvDir.setTextColor(ThemeColors.primary(this));
      tvDir.setText("Arah: " + dirPie.describe());
      dirPie.setOnChange(() -> tvDir.setText("Arah: " + dirPie.describe()));
      LinearLayout.LayoutParams pieLp = new LinearLayout.LayoutParams(-2, -2);
      pieLp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
      pieLp.topMargin = this.dp(6f);
      custom.addView(dirPie, pieLp);
      LinearLayout.LayoutParams dirTxtLp = new LinearLayout.LayoutParams(-2, -2);
      dirTxtLp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
      custom.addView(tvDir, dirTxtLp);
      final List<android.widget.CheckBox> zoneBoxes = new ArrayList<>();
      final List<Integer> zoneIdx = new ArrayList<>();
      if (zones.length() > 0) {
         TextView lblZ = new TextView(this);
         lblZ.setText("Wilayah perangkat (dipaksa ambil walau bukan wilayah saya):");
         lblZ.setPadding(0, this.dp(8f), 0, 0);
         custom.addView(lblZ);
      }
      for (int i = 0; i < zones.length(); i++) {
         JSONObject z = zones.optJSONObject(i);
         if (z == null) continue;
         String dev = strJson(z, "device_name");
         android.widget.CheckBox cb = new android.widget.CheckBox(this);
         cb.setText("🧭 " + safe(z.optString("label")) + " · 📱 " + (dev != null && !dev.isEmpty() ? dev : "tanpa perangkat")
               + " · " + (z.optInt("other") + z.optInt("open")) + " order (" + z.optInt("galon") + " gal)");
         custom.addView(cb);
         zoneBoxes.add(cb);
         zoneIdx.add(z.optInt("index", i));
      }
      ScrollView customScroll = new ScrollView(this);
      customScroll.addView(custom);
      final Runnable paintCustomSum = () -> {
         StringBuilder sb = new StringBuilder(TakeKmRange.label(kmSlider.getValues().get(0), kmSlider.getValues().get(1)));
         sb.append(rbFromKios.isChecked() ? " dari Kios" : " dari posisi saya");
         sb.append("\nArah: ").append(dirPie.describe());
         int zoneCount = 0;
         for (android.widget.CheckBox cb : zoneBoxes) if (cb.isChecked()) zoneCount++;
         if (zoneCount > 0) sb.append("\nWilayah perangkat: ").append(zoneCount);
         tvCustomSum.setText(sb);
      };
      paintCustomSum.run();
      final AlertDialog customDlg = (new AlertDialog.Builder(this)).setTitle("⚙️ Custom").setView(customScroll)
            .setPositiveButton("Selesai", (DialogInterface.OnClickListener) null).create();
      customDlg.setOnDismissListener((d) -> paintCustomSum.run());
      btCustomEdit.setOnClickListener((v) -> customDlg.show());

      TextView lblGal = new TextView(this);
      lblGal.setText("Ambil berapa galon? (kosongkan = semua)");
      lblGal.setPadding(0, this.dp(4f), 0, 0);
      final EditText etGal = new EditText(this);
      etGal.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
      int maxLoad = this.syncCfg().getMaxLoad();
      if (maxLoad > 0) etGal.setText(String.valueOf(maxLoad));
      final android.widget.CheckBox cbSales = new android.widget.CheckBox(this);
      cbSales.setText("🛒 Penjualan");
      cbSales.setChecked(true);
      final android.widget.CheckBox cbPickup = new android.widget.CheckBox(this);
      cbPickup.setText("↩ Ambil Galon Saja");
      box.addView(cbSales);
      // Produk (slug) yang mau diambil — bawaan SEMUA terpilih; hanya berlaku untuk penjualan.
      final java.util.Set<String> takeSlugs = new java.util.HashSet<>();
      final java.util.Set<String> allSlugs = new java.util.HashSet<>();
      // Jumlah galon, pilih salah satu: bebas (total + saring produk) atau komposisi (jumlah tiap produk).
      final android.widget.RadioButton rbQtyFree = new android.widget.RadioButton(this);
      rbQtyFree.setText("Jumlah bebas");
      rbQtyFree.setId(View.generateViewId());
      final android.widget.RadioButton rbQtyMix = new android.widget.RadioButton(this);
      rbQtyMix.setText("Dengan komposisi");
      rbQtyMix.setId(View.generateViewId());
      android.widget.RadioGroup rgQty = new android.widget.RadioGroup(this);
      rgQty.setOrientation(LinearLayout.HORIZONTAL);
      rgQty.addView(rbQtyFree);
      rgQty.addView(rbQtyMix);
      final LinearLayout qtyFree = new LinearLayout(this);
      qtyFree.setOrientation(LinearLayout.VERTICAL);
      qtyFree.addView(lblGal);
      qtyFree.addView(etGal);
      final LinearLayout qtyMix = new LinearLayout(this);
      qtyMix.setOrientation(LinearLayout.VERTICAL);
      qtyMix.setVisibility(View.GONE);
      final LinkedHashMap<String, EditText> capInputs = new LinkedHashMap<>();
      android.widget.HorizontalScrollView slugRow = this.buildSlugChipRow(takeSlugs, () -> { }, true);
      if (slugRow != null) {
         allSlugs.addAll(takeSlugs);
         qtyFree.addView(slugRow);
         TextView lblCap = new TextView(this);
         lblCap.setText("Isi jumlah tiap produk (kosong = produk itu tidak diambil):");
         lblCap.setPadding(0, this.dp(4f), 0, 0);
         qtyMix.addView(lblCap);
         LinearLayout capRow = new LinearLayout(this);
         capRow.setOrientation(LinearLayout.HORIZONTAL);
         final TextView tvCapSum = new TextView(this);
         tvCapSum.setTextSize(13f);
         tvCapSum.setTextColor(ThemeColors.primary(this));
         tvCapSum.setVisibility(View.GONE);
         android.text.TextWatcher capWatch = new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            public void onTextChanged(CharSequence c, int a, int b, int d) {}
            public void afterTextChanged(android.text.Editable e) {
               int sum = 0;
               for (EditText et : capInputs.values()) {
                  String capVal = et.getText().toString().trim();
                  if (!capVal.isEmpty()) sum += Integer.parseInt(capVal);
               }
               tvCapSum.setVisibility(sum > 0 ? View.VISIBLE : View.GONE);
               tvCapSum.setText("Total: " + sum + " galon" + (maxLoad > 0 && sum > maxLoad ? " · melebihi muatan " + maxLoad + " galon" : ""));
            }
         };
         for (Product pr : new ProductDao(DatabaseHelper.getInstance(this)).getAll()) {
            String slug = pr.getSlug() != null ? pr.getSlug().trim() : "";
            String key = slug.toUpperCase(Locale.US);
            if (slug.isEmpty() || capInputs.containsKey(key)) continue;
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.HORIZONTAL);
            cell.setGravity(android.view.Gravity.CENTER_VERTICAL);
            cell.setPadding(0, 0, this.dp(10f), 0);
            cell.addView(this.makeDetailBadge(slug, this.slugColor(slug, pr.getColor())));
            EditText et = new EditText(this);
            et.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            et.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(4)});
            et.setHint("–");
            et.setMinWidth(this.dp(56f));
            et.setGravity(android.view.Gravity.CENTER);
            et.addTextChangedListener(capWatch);
            cell.addView(et);
            capRow.addView(cell);
            capInputs.put(key, et);
         }
         android.widget.HorizontalScrollView capScroll = new android.widget.HorizontalScrollView(this);
         capScroll.setHorizontalScrollBarEnabled(false);
         capScroll.addView(capRow);
         qtyMix.addView(capScroll);
         qtyMix.addView(tvCapSum);
      }
      final LinearLayout qtyBox = new LinearLayout(this);
      qtyBox.setOrientation(LinearLayout.VERTICAL);
      if (!capInputs.isEmpty()) qtyBox.addView(rgQty);
      qtyBox.addView(qtyFree);
      qtyBox.addView(qtyMix);
      box.addView(qtyBox);
      rgQty.setOnCheckedChangeListener((g, id) -> {
         qtyFree.setVisibility(id == rbQtyMix.getId() ? View.GONE : View.VISIBLE);
         qtyMix.setVisibility(id == rbQtyMix.getId() ? View.VISIBLE : View.GONE);
      });
      rbQtyFree.setChecked(true);
      cbSales.setOnCheckedChangeListener((b, on) -> qtyBox.setVisibility(on ? View.VISIBLE : View.GONE));
      box.addView(cbPickup);
      final android.widget.CheckBox cbComplained = new android.widget.CheckBox(this);
      cbComplained.setText("😠 Hanya pesanan komplain");
      box.addView(cbComplained);

      rg.setOnCheckedChangeListener((g, id) -> {
         customSum.setVisibility(id == rbCustom.getId() ? View.VISIBLE : View.GONE);
         oldest.setVisibility(id == rbOldest.getId() ? View.VISIBLE : View.GONE);
         if (id == rbCustom.getId()) customDlg.show();
      });
      rbMine.setChecked(true);

      ScrollView sv = new ScrollView(this);
      sv.addView(box);
      if (forRun) {
         // Sisa muatan rit berjalan sebagai batas galon bawaan.
         int left = maxLoad > 0 ? Math.max(0, maxLoad - this.runLoadGalon()) : 0;
         etGal.setText(left > 0 ? String.valueOf(left) : "");
         rbMine.setText("🧭 Sesuai wilayah saya + Antrian Saya yang belum ikut rit");
      }
      final AlertDialog[] dlgRef = new AlertDialog[1];
      if (forRun) {
         // 🔎 Pelanggan tertentu: cari nama → pemilih order (Antrian Saya / perangkat lain / Pesanan Terbuka).
         LinearLayout sr = new LinearLayout(this);
         sr.setOrientation(LinearLayout.HORIZONTAL);
         sr.setGravity(android.view.Gravity.CENTER_VERTICAL);
         final EditText etFind = new EditText(this);
         etFind.setHint("🔎 Cari nama pelanggan…");
         etFind.setSingleLine(true);
         etFind.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
         etFind.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
         Button btFind = new Button(this);
         btFind.setText("Cari");
         btFind.setAllCaps(false);
         Runnable go = () -> {
            String q = etFind.getText().toString().trim();
            if (q.isEmpty()) {
               etFind.setError("Ketik nama pelanggan");
               return;
            }
            if (dlgRef[0] != null) dlgRef[0].dismiss();
            this.showAddToRunPicker(q);
         };
         btFind.setOnClickListener((v) -> go.run());
         etFind.setOnEditorActionListener((v, a, e) -> {
            go.run();
            return true;
         });
         sr.addView(etFind);
         sr.addView(btFind);
         box.addView(sr, 0);
      }
      AlertDialog dlg = (new AlertDialog.Builder(this)).setTitle(forRun ? "➕ Tambah ke Rit Berjalan" : "📥 Ambil Antrean").setView(sv)
            .setPositiveButton("Ambil", (DialogInterface.OnClickListener) null)
            .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).create();
      dlgRef[0] = dlg;
      this.takeDialog = dlg;
      this.takeFillRemaining = (left, caps) -> {
         etGal.setText(left > 0 ? String.valueOf(left) : "");
         for (Map.Entry<String, EditText> e : capInputs.entrySet()) {
            Integer v = caps.get(e.getKey());
            e.getValue().setText(v != null && v > 0 ? String.valueOf(v) : "");
         }
      };
      dlg.setOnShowListener(di -> dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
         if (!cbSales.isChecked() && !cbPickup.isChecked()) {
            Toast.makeText(this, "Pilih minimal satu jenis.", Toast.LENGTH_SHORT).show();
            return;
         }
         try {
            JSONObject body = new JSONObject();
            boolean isCustom = rbCustom.isChecked();
            body.put("mode", isCustom ? "custom" : (rbOpen.isChecked() ? "open" : (rbOldest.isChecked() ? "oldest"
                  : (rbDeadline.isChecked() ? "deadline" : "mine"))));
            if (rbOldest.isChecked()) {
               JSONArray oz = new JSONArray();
               for (int i = 0; i < oldBoxes.size(); i++) if (oldBoxes.get(i).isChecked()) oz.put(oldIdx.get(i));
               if (!oldBoxes.isEmpty() && oz.length() == 0) {
                  Toast.makeText(this, "Centang minimal satu wilayah.", Toast.LENGTH_SHORT).show();
                  return;
               }
               if (oz.length() < oldBoxes.size()) body.put("zones", oz);
            }
            if (cbSales.isChecked() && rbQtyMix.isChecked()) {
               // Hanya produk berisi yang diambil; sisanya batas 0 supaya order campuran dengan produk itu tak ikut.
               JSONObject caps = new JSONObject();
               JSONArray wanted = new JSONArray();
               for (Map.Entry<String, EditText> e : capInputs.entrySet()) {
                  String capVal = e.getValue().getText().toString().trim();
                  int qty = capVal.isEmpty() ? 0 : Integer.parseInt(capVal);
                  caps.put(e.getKey(), qty);
                  if (qty > 0) wanted.put(e.getKey());
               }
               if (wanted.length() == 0) {
                  Toast.makeText(this, "Isi jumlah minimal satu produk.", Toast.LENGTH_SHORT).show();
                  return;
               }
               body.put("slugs", wanted);
               body.put("slug_caps", caps);
            } else {
               if (cbSales.isChecked() && takeSlugs.isEmpty() && !allSlugs.isEmpty()) {
                  Toast.makeText(this, "Pilih minimal satu produk.", Toast.LENGTH_SHORT).show();
                  return;
               }
               if (takeSlugs.size() < allSlugs.size()) body.put("slugs", new JSONArray(takeSlugs));
               String g = etGal.getText().toString().trim();
               if (!g.isEmpty()) body.put("max_galon", Integer.parseInt(g));
            }
            String g = etGal.getText().toString().trim();
            if (!g.isEmpty()) body.put("max_galon", Integer.parseInt(g));
            body.put("include_sales", cbSales.isChecked());
            body.put("include_pickup", cbPickup.isChecked());
            if (cbComplained.isChecked()) body.put("complained_only", true);
            if (forRun) body.put("include_mine", true);
            body.put("_for_run", forRun);
            boolean kmLimited = false;
            boolean fromKios = false;
            boolean needDir = false;
            if (isCustom) {
               JSONArray zs = new JSONArray();
               for (int i = 0; i < zoneBoxes.size(); i++) if (zoneBoxes.get(i).isChecked()) zs.put(zoneIdx.get(i));
               body.put("zones", zs);
               float minKm = kmSlider.getValues().get(0);
               float maxKm = kmSlider.getValues().get(1);
               fromKios = rbFromKios.isChecked();
               if (fromKios) body.put("km_from", "kios");
               kmLimited = TakeKmRange.hasLimit(minKm, maxKm);
               if (minKm > TakeKmRange.SCALE_MIN) body.put("min_km", (double) minKm);
               if (!TakeKmRange.isUnlimited(maxKm)) body.put("max_km", (double) maxKm);
               java.util.List<String> dirSel = dirPie.selected();
               if (!dirSel.isEmpty()) body.put("dirs", new JSONArray(dirSel));
               if (!kmLimited && zs.length() == 0 && dirSel.isEmpty()) {
                  Toast.makeText(this, "Batasi jarak, pilih arah, atau pilih minimal satu wilayah.", Toast.LENGTH_SHORT).show();
                  return;
               }
               needDir = !dirSel.isEmpty();
            }
            dlg.dismiss();
            // Posisi HP selalu dicoba (jarak km di ceklis preview); wajib hanya bila Custom memakai batas jarak.
            final boolean needLoc = (kmLimited || needDir) && !fromKios;
            LocationService.lastLocation(this, (loc) -> {
               if (loc == null && needLoc) {
                  Toast.makeText(this, "Lokasi HP belum didapat — nyalakan GPS lalu coba lagi.", Toast.LENGTH_LONG).show();
                  return;
               }
               try {
                  if (loc != null) {
                     body.put("lat", loc.getLatitude());
                     body.put("lng", loc.getLongitude());
                  }
               } catch (Exception ignored) {
               }
               this.previewTakeQueue(body);
            });
         } catch (Exception e) {
            Toast.makeText(this, "Isian tidak valid.", Toast.LENGTH_SHORT).show();
         }
      }));
      dlg.show();
   }

   /** Total galon (non ambil-saja) di rit yang sedang berjalan. */
   private int runLoadGalon() {
      return RunLoadLogic.load(this.runStops());
   }

   /**
    * Langkah PREVIEW "Ambil": server mengembalikan kandidat tanpa klaim → ceklis (nama, item, galon, jarak km).
    * Yang dicentang dikirim sebagai only_uuids ke {@link #runTakeQueue}.
    */
   private void previewTakeQueue(JSONObject body) {
      SyncSettings cfg = this.syncCfg();
      android.app.ProgressDialog wait = new android.app.ProgressDialog(this);
      wait.setMessage("Menyiapkan daftar order…");
      wait.setCancelable(false);
      wait.show();
      (new Thread(() -> {
         JSONArray cands = null;
         String err = null;
         boolean legacy = false;
         int notFit = 0;
         try {
            JSONObject pb = new JSONObject(body.toString());
            pb.remove("_for_run");
            pb.put("preview", true);
            JSONObject r = (new SyncApi(cfg)).takeQueue(pb);
            cands = r.optJSONArray("candidates");
            legacy = cands == null;
            notFit = r.optInt("not_fit", 0);   // server lama tak mengirimnya
         } catch (SyncApi.SyncException se) {
            String m = se.serverMessage();
            err = m != null && !m.isEmpty() ? m : "Gagal memuat daftar (kode " + se.code + ").";
         } catch (Exception e) {
            err = "Gagal memuat daftar — periksa koneksi internet.";
         }
         final JSONArray fc = cands;
         final String fe = err;
         final boolean fl = legacy;
         final int fn = notFit;
         this.runOnUiThread(() -> {
            try { wait.dismiss(); } catch (Exception ignored) {}
            if (this.isFinishing() || this.isDestroyed()) return;
            if (fe != null) {
               Toast.makeText(this, fe, Toast.LENGTH_LONG).show();
               this.reopenTakeDialog();
               return;
            }
            if (fl) {
               // Server lama: "preview" diabaikan dan order SUDAH diklaim — cukup segarkan tampilan.
               Toast.makeText(this, "Antrean diambil.", Toast.LENGTH_LONG).show();
               com.crowja.damiupos.sync.SyncScheduler.syncNow(this.getApplicationContext());
               this.loadData();
               this.loadOtherDevices();
               return;
            }
            this.showTakePreview(body, fc, fn);
         });
      })).start();
   }

   /** @param notFit pesanan yang cocok tapi dilewati server karena batas galonnya */
   private void showTakePreview(JSONObject body, JSONArray cands, int notFit) {
      int pad = this.dp(16f);
      LinearLayout box = new LinearLayout(this);
      box.setOrientation(LinearLayout.VERTICAL);
      box.setPadding(pad, this.dp(4f), pad, 0);
      final TextView sum = new TextView(this);
      sum.setTextSize(13f);
      sum.setPadding(0, 0, 0, this.dp(6f));
      // Ringkasan + 🏷 total per produk tetap terlihat saat daftarnya digulir.
      LinearLayout pinned = new LinearLayout(this);
      pinned.setOrientation(LinearLayout.VERTICAL);
      pinned.setPadding(pad, this.dp(4f), pad, this.dp(6f));
      pinned.addView(sum);
      String left = com.crowja.damiupos.util.TakeRemainder.notFitLine(notFit, body.optInt("max_galon", 0));
      if (!left.isEmpty()) pinned.addView(this.sheetText(left, 13f, SejalurFlow.C_DANGER));
      final LinearLayout totals = new LinearLayout(this);
      totals.setOrientation(LinearLayout.HORIZONTAL);
      android.widget.HorizontalScrollView totalsScroll = new android.widget.HorizontalScrollView(this);
      totalsScroll.setHorizontalScrollBarEnabled(false);
      totalsScroll.addView(totals);
      pinned.addView(totalsScroll);
      final List<android.widget.CheckBox> boxes = new ArrayList<>();
      final List<JSONObject> rows = new ArrayList<>();
      final Runnable[] upd = new Runnable[1];
      final String kmSuffix = "kios".equals(body.optString("km_from")) ? " dari kios" : "";
      final List<Runnable> areaRows = new ArrayList<>();
      for (int i = 0; i < cands.length(); i++) {
         JSONObject c = cands.optJSONObject(i);
         if (c == null || c.optString("uuid").isEmpty()) continue;
         String dest = strJson(c, "dest_name");
         String items = strJson(c, "items");
         boolean pickup = c.optBoolean("pickup_only");
         int gal = c.optInt("galon");
         String src = c.optString("source");
         StringBuilder sb = new StringBuilder();
         sb.append(safe(c.optString("name")));
         if (dest != null && !dest.isEmpty()) sb.append(" · ").append(dest);
         sb.append('\n');
         final int headEnd = sb.length();
         // Produk = kapsul slug berwarna di bawah baris ini (teks hanya bila server tak mengirim slug).
         List<SejalurPlanLogic.Badge> badges = pickup ? new ArrayList<>() : this.sejalurBadges(c);
         String queuedAt = strJson(c, "queued_at");
         if (queuedAt != null && !queuedAt.isEmpty()) {
            sb.append("⏱ ").append(SejalurPlanLogic.ageText(elapsedMillis(queuedAt) / 60000L)).append(" · ");
         }
         if (pickup) sb.append("↩ ambil galon saja");
         else if (badges.isEmpty()) sb.append(items != null && !items.isEmpty() ? items : "-").append(" · ").append(gal).append(" galon");
         else sb.append(gal).append(" galon");
         sb.append(" · 📍 ");
         if (c.isNull("km")) sb.append("? km");
         else sb.append(String.format(java.util.Locale.US, "%.1f km", c.optDouble("km"))).append(kmSuffix);
         JSONObject dl = c.optJSONObject("deadline");
         if (dl != null && !dl.optString("label").isEmpty()) {
            sb.append(" · ⏰ ").append(dl.optString("label"));
            if (!dl.isNull("remaining")) {
               long rem = dl.optLong("remaining");
               if (rem < 0) sb.append(" (lewat)");
               else sb.append(" · sisa ").append(rem / 3600 > 0 ? (rem / 3600) + "j " : "").append((rem % 3600) / 60).append("m");
            }
         } else {
            JSONObject target = c.optJSONObject("air_habis");   // 🚰 target depot: tanpa hitung mundur, bukan janji
            if (target != null) sb.append(DeadlineText.previewTarget(target.optString("label"), !"later".equals(target.optString("day"))));
         }
         if ("mine".equals(src)) sb.append(" · Antrian Saya");
         else if ("open".equals(src)) sb.append(" · 📢 Terbuka");
         android.widget.CheckBox cb = new android.widget.CheckBox(this);
         // 🗺 Nama wilayah menurut KOORDINAT titik tujuan; baris diperbarui begitu hasil pencariannya tiba.
         final String head = sb.substring(0, headEnd);
         final String tail = sb.substring(headEnd);
         final double destLat = c.optDouble("lat", 0.0);
         final double destLng = c.optDouble("lng", 0.0);
         Runnable applyArea = () -> {
            String area = DestAreaCache.lookup(destLat, destLng);
            String clean = area == null ? "" : cleanLabel(area);
            cb.setText(head + (area == null ? "🗺 memuat wilayah…\n" : clean.isEmpty() ? "" : "🗺 " + clean + "\n") + tail);
         };
         applyArea.run();
         areaRows.add(applyArea);
         cb.setChecked(true);
         cb.setPadding(0, this.dp(4f), 0, this.dp(4f));
         cb.setOnCheckedChangeListener((b, on) -> upd[0].run());
         // 🖼 Foto rumah/lokasi tujuan (server: photo_url) — lihat dulu sebelum mengambil order.
         String photo = strJson(c, "photo_url");
         if (photo != null && !photo.isEmpty() && !"null".equals(photo)) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(android.view.Gravity.CENTER_VERTICAL);
            cb.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            line.addView(cb);
            TextView btn = new TextView(this);
            btn.setText("🖼 Foto");
            btn.setTextSize(12f);
            btn.setTextColor(0xFF0D47A1);
            btn.setPadding(this.dp(10f), this.dp(8f), this.dp(10f), this.dp(8f));
            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setColor(0xFFE3F2FD);
            bg.setCornerRadius(this.dp(8f));
            btn.setBackground(bg);
            btn.setContentDescription("Lihat foto " + safe(c.optString("name")));
            btn.setOnClickListener((v) -> this.previewRemotePhoto(photo, c.optString("uuid")));
            line.addView(btn);
            box.addView(line);
         } else {
            box.addView(cb);
         }
         if (!badges.isEmpty()) {
            LinearLayout chips = new LinearLayout(this);
            chips.setOrientation(LinearLayout.HORIZONTAL);
            for (SejalurPlanLogic.Badge bd : badges) chips.addView(this.makeDetailBadge(bd.text, bd.bg));
            android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            hs.setPadding(this.dp(32f), 0, 0, this.dp(6f));
            hs.addView(chips);
            box.addView(hs);
         }
         boxes.add(cb);
         rows.add(c);
      }
      ScrollView sv = new ScrollView(this);
      sv.addView(box);
      LinearLayout dlgRoot = new LinearLayout(this);
      dlgRoot.setOrientation(LinearLayout.VERTICAL);
      dlgRoot.addView(pinned);
      dlgRoot.addView(sv, new LinearLayout.LayoutParams(-1, -2, 1f));
      final AlertDialog dlg = (new AlertDialog.Builder(this)).setTitle("📋 Cek Order yang Diambil").setView(dlgRoot)
            .setPositiveButton("Ambil", (DialogInterface.OnClickListener) null)
            .setNeutralButton("Kosongkan", (DialogInterface.OnClickListener) null)
            .setNegativeButton("Batal", (d, w) -> this.reopenTakeDialog())
            .setOnCancelListener((d) -> this.reopenTakeDialog()).create();
      final Runnable areaListener = () -> {
         for (Runnable r : areaRows) r.run();
      };
      DestAreaCache.addListener(areaListener);
      dlg.setOnDismissListener(di -> DestAreaCache.removeListener(areaListener));
      upd[0] = () -> {
         int n = 0, g = 0;
         List<JSONObject> checked = new ArrayList<>();
         for (int i = 0; i < boxes.size(); i++) {
            if (!boxes.get(i).isChecked()) continue;
            n++;
            g += rows.get(i).optInt("galon");
            checked.add(rows.get(i));
         }
         sum.setText(n + " dari " + boxes.size() + " order dicentang · " + g + " galon");
         totals.removeAllViews();
         for (SejalurPlanLogic.Badge bd : this.takeSlugTotals(checked)) totals.addView(this.makeDetailBadge(bd.text, bd.bg));
         totals.setVisibility(totals.getChildCount() > 0 ? View.VISIBLE : View.GONE);
         Button pos = dlg.getButton(AlertDialog.BUTTON_POSITIVE);
         if (pos != null) {
            pos.setText("Ambil (" + n + ")");
            pos.setEnabled(n > 0);
         }
         Button neu = dlg.getButton(AlertDialog.BUTTON_NEUTRAL);
         if (neu != null) neu.setText(n == boxes.size() ? "Kosongkan" : "Pilih semua");
      };
      dlg.setOnShowListener(di -> {
         upd[0].run();
         dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            boolean all = true;
            for (android.widget.CheckBox cb : boxes) all &= cb.isChecked();
            for (android.widget.CheckBox cb : boxes) cb.setChecked(!all);
            upd[0].run();
         });
         dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            JSONArray pick = new JSONArray();
            for (int i = 0; i < boxes.size(); i++) if (boxes.get(i).isChecked()) pick.put(rows.get(i).optString("uuid"));
            if (pick.length() == 0) return;
            try {
               body.put("only_uuids", pick);
            } catch (Exception ignored) {
            }
            this.takePickedRows = new ArrayList<>(rows);
            dlg.dismiss();
            this.runTakeQueue(body);
         });
      });
      dlg.show();
   }

   /** Total item per produk (slug) dari order yang dicentang; ambil galon saja tak dihitung. */
   private List<SejalurPlanLogic.Badge> takeSlugTotals(List<JSONObject> checked) {
      LinkedHashMap<String, Object[]> bySlug = new LinkedHashMap<>();
      for (JSONObject c : checked) {
         JSONArray slugs = c.optBoolean("pickup_only") ? null : c.optJSONArray("item_slugs");
         for (int k = 0; slugs != null && k < slugs.length(); k++) {
            JSONObject it = slugs.optJSONObject(k);
            String slug = it != null ? strJson(it, "slug") : null;
            int qty = it != null ? (int) Math.round(it.optDouble("qty", 0)) : 0;
            if (slug == null || slug.trim().isEmpty() || qty <= 0) continue;
            String key = slug.trim().toUpperCase(Locale.US);
            Object[] r = bySlug.get(key);
            if (r == null) bySlug.put(key, new Object[]{slug.trim(), qty, this.slugColor(slug.trim(), strJson(it, "color"))});
            else r[1] = (Integer) r[1] + qty;
         }
      }
      List<SejalurPlanLogic.Badge> out = new ArrayList<>();
      for (Object[] r : bySlug.values()) out.add(new SejalurPlanLogic.Badge(r[0] + " ×" + r[1], (Integer) r[2]));
      return out;
   }

   private void runTakeQueue(JSONObject body) {
      final boolean forRun = body.optBoolean("_for_run", false);
      body.remove("_for_run");
      // Pilihan "🔄 Ubah" — dipakai sekali untuk pengambilan ini saja.
      final List<Transaction> toRelease = forRun ? null : this.releaseAfterTake;
      this.releaseAfterTake = null;
      SyncSettings cfg = this.syncCfg();
      android.app.ProgressDialog wait = new android.app.ProgressDialog(this);
      wait.setMessage("Mengambil antrean…");
      wait.setCancelable(false);
      wait.show();
      (new Thread(() -> {
         String msg;
         boolean ok = false;
         List<String> uuids = new ArrayList<>();
         int galonTaken = 0;
         try {
            JSONObject r = (new SyncApi(cfg)).takeQueue(body);
            ok = true;
            galonTaken = r.optInt("galon", 0);
            msg = r.optString("message", "Antrean diambil.");
            JSONArray us = r.optJSONArray("uuids");
            for (int i = 0; us != null && i < us.length(); i++) if (!us.optString(i).isEmpty()) uuids.add(us.optString(i));
         } catch (SyncApi.SyncException se) {
            String m = se.serverMessage();
            msg = m != null && !m.isEmpty() ? m : "Gagal mengambil antrean (kode " + se.code + ").";
         } catch (Exception e) {
            msg = "Gagal mengambil antrean — periksa koneksi internet.";
         }
         final String fm = msg;
         final boolean fok = ok;
         final int galonF = galonTaken;
         this.runOnUiThread(() -> {
            try { wait.dismiss(); } catch (Exception ignored) {}
            if (this.isFinishing() || this.isDestroyed()) return;
            Toast.makeText(this, fm, Toast.LENGTH_LONG).show();
            if (fok) {
               if (this.takeForgetCount != null) this.takeForgetCount.run();
               this.offerTakeMore(body, uuids, galonF);
            }
            // Tambah ke Rit: order diserap ke rit berjalan begitu barisnya ada di HP (pola pending-uuid).
            if (fok && forRun && !uuids.isEmpty()) {
               (new SettingsDao(DatabaseHelper.getInstance(this))).addDeliveryRunPendingUuids(uuids);
            }
            if (fok) com.crowja.damiupos.sync.SyncScheduler.syncNow(this.getApplicationContext());
            this.loadData();
            this.loadOtherDevices();
            this.loadTrips();
            if (toRelease != null && !toRelease.isEmpty()) {
               if (fok && !uuids.isEmpty()) {
                  // 🔄 Ubah: antrean lama → Pesanan Terbuka (jalur Lepas massal yang sama, laporan per order).
                  this.runBulkQueueAction(toRelease, null, null);
               } else if (fok) {
                  Toast.makeText(this, "Tidak ada order baru yang terambil — antrean lama tetap.", Toast.LENGTH_LONG).show();
               }
            }
         });
      })).start();
   }

   private void renderTakeWilayahDialog(JSONArray zones) {
      int pad = this.dp(20f);
      LinearLayout box = new LinearLayout(this);
      box.setOrientation(LinearLayout.VERTICAL);
      box.setPadding(pad, this.dp(8f), pad, 0);
      TextView hint = new TextView(this);
      hint.setText("Centang satu atau beberapa wilayah. Order wilayah itu di perangkat lain & Pesanan Terbuka diambil alih ke Antrean Saya.");
      hint.setTextSize(12f);
      box.addView(hint);
      final List<android.widget.CheckBox> boxes = new ArrayList<>();
      final List<Integer> indexes = new ArrayList<>();
      for (int i = 0; i < zones.length(); i++) {
         JSONObject z = zones.optJSONObject(i);
         if (z == null) continue;
         int other = z.optInt("other"), open = z.optInt("open"), mine = z.optInt("mine");
         String dev = strJson(z, "device_name");
         StringBuilder sb = new StringBuilder();
         sb.append("🧭 ").append(safe(z.optString("label"))).append(NL_BREAK);
         sb.append("📱 ").append(dev != null && !dev.isEmpty() ? dev : "tanpa penugasan perangkat").append(" · ");
         sb.append(other + open).append(" bisa diambil (").append(other).append(" HP lain, ").append(open).append(" terbuka");
         sb.append(", ").append(z.optInt("galon")).append(" gal) · ").append(mine).append(" sudah milik saya");
         android.widget.CheckBox cb = new android.widget.CheckBox(this);
         cb.setText(sb.toString());
         cb.setEnabled(other + open > 0);
         box.addView(cb);
         boxes.add(cb);
         indexes.add(z.optInt("index", i));
      }
      TextView kindLbl = new TextView(this);
      kindLbl.setText("Jenis order:");
      kindLbl.setPadding(0, this.dp(10f), 0, 0);
      box.addView(kindLbl);
      final android.widget.CheckBox cbSales = new android.widget.CheckBox(this);
      cbSales.setText("🛒 Penjualan");
      cbSales.setChecked(true);
      final android.widget.CheckBox cbPickup = new android.widget.CheckBox(this);
      cbPickup.setText("↩ Ambil Galon Saja");
      box.addView(cbSales);
      box.addView(cbPickup);
      ScrollView sv = new ScrollView(this);
      sv.addView(box);
      AlertDialog dlg = (new AlertDialog.Builder(this)).setTitle("📥 Ambil Alih Sesuai Wilayah").setView(sv)
            .setPositiveButton("Ambil Alih", (DialogInterface.OnClickListener) null)
            .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).create();
      dlg.setOnShowListener(di -> dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
         JSONArray picked = new JSONArray();
         for (int i = 0; i < boxes.size(); i++) if (boxes.get(i).isChecked()) picked.put(indexes.get(i));
         if (picked.length() == 0) {
            Toast.makeText(this, "Pilih minimal satu wilayah.", Toast.LENGTH_SHORT).show();
            return;
         }
         if (!cbSales.isChecked() && !cbPickup.isChecked()) {
            Toast.makeText(this, "Pilih minimal satu jenis.", Toast.LENGTH_SHORT).show();
            return;
         }
         dlg.dismiss();
         this.runTakeWilayah(picked, cbSales.isChecked(), cbPickup.isChecked());
      }));
      dlg.show();
   }

   private static final String NL_BREAK = "\n";

   private void runTakeWilayah(JSONArray picked, boolean sales, boolean pickup) {
      SyncSettings cfg = this.syncCfg();
      android.app.ProgressDialog wait = new android.app.ProgressDialog(this);
      wait.setMessage("Mengambil alih order wilayah…");
      wait.setCancelable(false);
      wait.show();
      (new Thread(() -> {
         String msg;
         boolean ok = false;
         try {
            JSONObject r = (new SyncApi(cfg)).takeWilayah(picked, sales, pickup);
            ok = true;
            msg = r.optString("message", "Order diambil alih.");
         } catch (SyncApi.SyncException se) {
            String m = se.serverMessage();
            msg = m != null && !m.isEmpty() ? m : "Gagal mengambil alih (kode " + se.code + ").";
         } catch (Exception e) {
            msg = "Gagal mengambil alih — periksa koneksi internet.";
         }
         final String fm = msg;
         final boolean fok = ok;
         this.runOnUiThread(() -> {
            try { wait.dismiss(); } catch (Exception ignored) {}
            if (this.isFinishing() || this.isDestroyed()) return;
            Toast.makeText(this, fm, Toast.LENGTH_LONG).show();
            if (fok) com.crowja.damiupos.sync.SyncScheduler.syncNow(this.getApplicationContext());
            this.loadData();
            this.loadOtherDevices();
            this.loadTrips();
         });
      })).start();
   }

   // ============================ 📢 Broadcast WA Masalah ============================
   // Dialognya di DeliveryBroadcastDialog (ketiga tab + "Aksi ⋮" mode pilih); di sini hanya jembatan ke data
   // tab & helper kartu (kapsul produk ber-jenis galon, filter ▾) supaya tampilannya sama dengan kartu antrean.

   private void showBroadcastMasalah() {
      DeliveryBroadcastDialog.show(this, this.broadcastHost(), this.activeTab, null, null);
   }

   /**
    * uuid order mode-pilih untuk broadcast: SEMUA yang dipilih dan masih ada di tab (termasuk yang sedang
    * tersembunyi kata cari/filter — pilihan bertahan, lihat KeepSelection) — aturan yang sama dengan
    * Void/Lepas/Ambil Alih di menu yang sama; pilihan yang sudah keluar dari daftar sesudah disegarkan
    * tak ikut dikirimi. Perangkat Lain: order 🚚 sedang diantar
    * ikut (broadcast "Terlambat" justru untuk mereka), walau tak ikut aksi pindah antrean.
    */
   private List<String> selectedBroadcastUuids(boolean open) {
      List<String> visible = new ArrayList<>();
      Set<String> selected = new HashSet<>();
      if (open) {
         if (this.openDispatchAdapter == null) return visible;
         for (Transaction t : this.openDispatchAdapter.rawData) {
            if (t == null || !this.claimSelectedOpen.contains(t.getId())) continue;
            String u = this.trxUuid(t);
            if (u != null && !u.isEmpty()) {
               visible.add(u);
               selected.add(u);
            }
         }
      } else {
         if (this.otherDevicesAdapter == null) return visible;
         for (JSONObject o : this.otherDevicesAdapter.rawData) visible.add(o.optString("uuid", ""));
         selected.addAll(this.claimSelectedOther);
      }
      return com.crowja.damiupos.util.BroadcastScope.visibleSelected(visible, selected);
   }

   /** "Aksi ⋮" mode pilih Perangkat Lain / Pesanan Terbuka → dialog berisi PERSIS {@code uuids} (tercentang). */
   private void showBroadcastMasalahSelected(boolean open, List<String> uuids) {
      if (uuids == null || uuids.isEmpty()) {
         Toast.makeText(this, "Belum ada order yang dipilih.", Toast.LENGTH_SHORT).show();
         return;
      }
      DeliveryBroadcastDialog.show(this, this.broadcastHost(), open ? 2 : 1, uuids, () -> this.exitClaimSelect(open));
   }

   /** Menu "Aksi ⋮" mode pilih: item 📢 dengan listener sendiri (didahulukan Android atas listener menu).
    *  Angka di label = isi dialog (himpunan yang sama, {@link #selectedBroadcastUuids}). */
   private void addBroadcastSelectionItem(PopupMenu menu, boolean open, List<String> uuids) {
      if (uuids == null || uuids.isEmpty()) return;
      menu.getMenu().add(0, 951, 50, "📢 Broadcast WA Masalah ke " + uuids.size() + " order").setOnMenuItemClickListener((mi) -> {
         this.showBroadcastMasalahSelected(open, uuids);
         return true;
      });
   }

   private List<com.crowja.damiupos.util.BroadcastScope.Item> broadcastItems(int source) {
      List<com.crowja.damiupos.util.BroadcastScope.Item> out = new ArrayList<>();
      if (source == com.crowja.damiupos.util.BroadcastScope.OTHER) {
         if (this.otherDevicesAdapter == null) return out;
         for (JSONObject o : this.otherDevicesAdapter.rawData) {
            String uuid = strJson(o, "uuid");
            String cust = strJson(o, "customer_uuid");
            // Tanpa pelanggan → server melewatinya (whereNotNull customer_uuid); jangan ikut dihitung.
            if (uuid.isEmpty() || cust.isEmpty()) continue;
            // Diparse SEKALI: dipakai filter (rows) sekaligus kapsul (chips) — bukan dua kali per baris.
            List<Object[]> typed = this.typedRows(o);
            List<String[]> rows = new ArrayList<>();
            for (Object[] r : typed) rows.add(new String[]{(String) r[0], (String) r[1]});
            List<String> slugs = new ArrayList<>();
            JSONArray arr = o.optJSONArray("item_slugs");
            for (int i = 0; arr != null && i < arr.length(); i++) {
               JSONObject x = arr.optJSONObject(i);
               if (x != null) slugs.add(x.optString("slug", ""));
            }
            String dev = strJson(o, "device_group_label");
            String label = (o.optBoolean("order_priority", false) ? "⚡ " : "") + strJson(o, "name")
                  + (o.optBoolean("pickup_only", false) ? "  ↩ ambil galon" : "") + (isBeingDelivered(o) ? "  🚚 diantar" : "");
            out.add(new com.crowja.damiupos.util.BroadcastScope.Item(uuid, source, cust, label,
                  "📱 " + (dev.isEmpty() ? "Perangkat lain" : dev), rows, slugs, o, typed, o.optBoolean("pickup_only", false)));
         }
         return out;
      }
      boolean mine = source == com.crowja.damiupos.util.BroadcastScope.MINE;
      List<Transaction> src = mine ? (this.adapter != null ? this.adapter.data : null)
            : (this.openDispatchAdapter != null ? this.openDispatchAdapter.rawData : null);
      if (src == null) return out;
      // sync_uuid pelanggan dalam SATU kueri (bukan satu per baris di UI thread).
      Set<Long> custIds = new HashSet<>();
      for (Transaction t : src) if (t != null && t.getCustomerId() > 0) custIds.add(t.getCustomerId());
      Map<Long, String> custUuid = this.customerDao.getSyncUuidsByIds(custIds);
      for (Transaction t : src) {
         if (t == null || (mine && t.isOpenDispatch())) continue;
         String cust = t.getCustomerId() > 0 ? custUuid.get(t.getCustomerId()) : null;
         // Order "Umum"/tanpa pelanggan → server melewatinya (whereNotNull customer_uuid): jangan ikut
         // tampil, tercentang, atau terhitung "N pelanggan" — sama dengan sumber Perangkat Lain.
         if (cust == null || cust.trim().isEmpty()) continue;
         String uuid = this.trxUuid(t);
         if (uuid == null || uuid.isEmpty()) continue;
         List<Object[]> typed = this.typedRows(t);
         List<String[]> rows = new ArrayList<>();
         for (Object[] r : typed) rows.add(new String[]{(String) r[0], (String) r[1]});
         String label = (DeliveryPlanner.isPriority(t) ? "⚡ " : "") + safe(t.getCustomerName())
               + (t.isVisitTask() ? "  📞 kunjungan" : DeliveryPlanner.isPickupOnly(t) ? "  ↩ ambil galon" : "");
         out.add(new com.crowja.damiupos.util.BroadcastScope.Item(uuid, source, cust, label, mine ? "" : "🎲 Terbuka", rows, null, t, typed, DeliveryPlanner.isPickupOnly(t)));
      }
      return out;
   }

   private DeliveryBroadcastDialog.Host broadcastHost() {
      return new DeliveryBroadcastDialog.Host() {
         public List<com.crowja.damiupos.util.BroadcastScope.Item> broadcastItems(int source) {
            return DeliveryQueueActivity.this.broadcastItems(source);
         }

         public boolean otherQueueLoaded() {
            return DeliveryQueueActivity.this.otherDevicesAdapter != null && DeliveryQueueActivity.this.otherQueueLoaded;
         }

         public void reloadOtherQueue(java.util.function.Consumer<Boolean> done) {
            DeliveryQueueActivity.this.loadOtherDevices(done);
         }

         public android.widget.HorizontalScrollView productFilterRow(java.util.Set<String> sel, Runnable onChange) {
            return DeliveryQueueActivity.this.buildSlugChipRow(sel, onChange, false, true);
         }

         public java.util.Map<String, java.util.Set<String>> productTypeFilter(java.util.Set<String> sel) {
            return DeliveryQueueActivity.this.slugTypeSel.get(sel);
         }

         public void releaseProductFilter(java.util.Set<String> sel) {
            DeliveryQueueActivity.this.slugTypeSel.remove(sel);
         }

         @SuppressWarnings("unchecked")
         public void addProductChips(LinearLayout into, com.crowja.damiupos.util.BroadcastScope.Item it) {
            // Baris kapsul sudah diparse di broadcastItems (Item.chips); parse ulang hanya bila tak ada.
            List<Object[]> rows = it.chips instanceof List ? (List<Object[]>) it.chips : null;
            boolean assumed;
            if (it.ref instanceof Transaction) {
               Transaction t = (Transaction) it.ref;
               if (rows == null) rows = DeliveryQueueActivity.this.typedRows(t);
               assumed = galonAssumed(t.getGalonTypeSource());
            } else if (it.ref instanceof JSONObject) {
               JSONObject o = (JSONObject) it.ref;
               if (rows == null) rows = DeliveryQueueActivity.this.typedRows(o);
               assumed = galonAssumed(strJson(o, "galon_type_source"));
            } else {
               return;
            }
            for (Object[] r : rows) into.addView(DeliveryQueueActivity.this.makeDetailBadge(typedChipText(r, assumed), (Integer) r[3]));
         }

         public TextView badge(CharSequence label, int bg) {
            return DeliveryQueueActivity.this.makeDetailBadge(label, bg);
         }
      };
   }

   private void openObstacleReport() {
      List<Transaction> scope = this.isRunning() ? this.runStops() : this.adapter.data;
      if (scope != null && !scope.isEmpty()) {
         long[] ids = new long[scope.size()];

         for(int i = 0; i < scope.size(); ++i) {
            ids[i] = ((Transaction)scope.get(i)).getId();
         }

         this.startActivity((new Intent(this, DeliveryObstacleActivity.class)).putExtra("trx_ids", ids));
      } else {
         Toast.makeText(this, "Antrean kosong — tak ada pengiriman yang terkendala.", 0).show();
      }
   }

   private void pickOtherDeviceThenView() {
      SyncSettings cfg = this.syncCfg();
      String myUuid = cfg.getDeviceUuid();
      List<String> uuids = new ArrayList();
      List<String> labels = new ArrayList();

      try {
         JSONArray arr = new JSONArray(cfg.getDeviceRoster());

         for(int i = 0; i < arr.length(); ++i) {
            JSONObject d = arr.optJSONObject(i);
            if (d != null) {
               String uuid = d.optString("uuid", "");
               String name = d.optString("name", "Perangkat");
               if (!uuid.isEmpty() && !uuid.equals(myUuid)) {
                  uuids.add(uuid);
                  labels.add(name);
               }
            }
         }
      } catch (Exception var10) {
      }

      if (uuids.isEmpty()) {
         Toast.makeText(this, "Tidak ada perangkat lain di cabang ini", 0).show();
      } else {
         // Layar antrean punya tab perangkat, jadi langsung buka perangkat pertama.
         this.startActivity((new Intent(this, OtherDeviceQueueActivity.class)).putExtra("device_uuid", uuids.get(0)).putExtra("device_name", labels.get(0)));
      }
   }

   public void onBackPressed() {
      // Kurir terpandu tak boleh keluar dari layar ini lewat tombol Kembali — satu-satunya jalan
      // keluar yang sah adalah Selesai—Pulang (confirmGuidedLogout), yang absen pulang sekalian.
      if (this.guidedMode) {
         Toast.makeText(this, "Guided Delivery aktif — matikan dari dashboard untuk keluar.", 0).show();
         return;
      }
      // Mode pilih-banyak Tab 2/3 keluar lebih dulu, sama seperti mode-pilih Tab 1 — kalau tidak,
      // bar aksinya tertinggal di layar sementara pilihannya sudah tak terlihat lagi.
      if (this.claimSelectOther) {
         this.exitClaimSelect(false);
      } else if (this.claimSelectOpen) {
         this.exitClaimSelect(true);
      } else if (this.selectionMode) {
         this.exitSelectionMode();
      } else if (this.isRunning()) {
         this.confirmStopRun();
      } else {
         super.onBackPressed();
      }
   }

   private void enterSelectionMode() {
      if (this.isRunning()) {
         Toast.makeText(this, "Order sedang berjalan — tandai Selesai atau Kembali dulu", 0).show();
      } else {
         if (this.activeTab != 0) {
            this.tabs.selectTab(this.tabs.getTabAt(0));
         }

         if (this.adapter.getItemCount() == 0) {
            Toast.makeText(this, "Antrian kosong", 0).show();
         } else {
            this.selectionMode = true;
            this.selectedIds.clear();
            this.barRute.setVisibility(0);
            this.updateSelectionUi();
            this.adapter.notifyDataSetChanged();
            Toast.makeText(this, "Pilih order → Rute (peta) atau Jalankan (satu rit)", 0).show();
         }
      }
   }

   // ------------------------------------------------------------------ Aksi massal order terpilih

   /** Order Antrian Saya yang sedang dicentang (urutan tampilan). */
   private List<Transaction> selectedTrxs() {
      List<Transaction> out = new ArrayList<>();
      if (this.adapter == null || this.adapter.data == null) return out;
      for (Transaction t : this.adapter.data) {
         if (this.selectedIds.contains(t.getId())) out.add(t);
      }
      return out;
   }

   /**
    * 🔓 Lepas semua order Antrean Saya yang tujuannya masuk wilayah perangkat LAIN (Wilayah.deviceForCoord
    * pada koordinat tujuan, fallback koordinat pelanggan) → Pesanan Terbuka, lewat jalur Lepas massal yang
    * sama ({@link #runBulkQueueAction}). Order tanpa koordinat, di wilayah tanpa penugasan, atau yang
    * sedang dijalankan di rit TIDAK ikut — hanya yang pasti milik wilayah perangkat lain.
    */
   private void releaseOutsideWilayah() {
      SyncSettings cfg = this.syncCfg();
      String myUuid = cfg.getDeviceUuid();
      String center = cfg.getBranchCenter();
      String zones = cfg.getWilayahZones();
      org.json.JSONArray zArr = Wilayah.parseZones(zones);
      if (zArr == null || (Wilayah.parseCenter(center) == null && Wilayah.needsCenter(zArr))) {
         Toast.makeText(this, "Wilayah cabang belum diatur / belum tersinkron.", Toast.LENGTH_LONG).show();
         return;
      }
      List<Transaction> scope = this.adapter != null && this.adapter.data != null ? this.adapter.data : new ArrayList<>();
      java.util.Set<Long> running = new java.util.HashSet<>();
      if (this.isRunning()) for (Transaction t : this.runStops()) running.add(t.getId());
      java.util.Map<String, String> names = new java.util.HashMap<>();
      try {
         JSONArray arr = new JSONArray(cfg.getDeviceRoster());
         for (int i = 0; i < arr.length(); ++i) {
            JSONObject d = arr.optJSONObject(i);
            if (d != null) names.put(d.optString("uuid", ""), d.optString("name", "Perangkat"));
         }
      } catch (Exception ignored) {
      }
      List<Transaction> picked = new ArrayList<>();
      StringBuilder list = new StringBuilder();
      for (Transaction t : scope) {
         if (running.contains(t.getId()) || !"PENDING".equals(t.getDeliveryStatus())) continue;
         double lat = t.getDeliveryDestLat(), lng = t.getDeliveryDestLng();
         if (lat == 0 && lng == 0) { lat = t.getCustomerLat(); lng = t.getCustomerLng(); }
         if (lat == 0 && lng == 0) continue;
         String owner = Wilayah.deviceForCoord(center, zones, lat, lng);
         if (owner == null || owner.equals(myUuid)) continue;
         picked.add(t);
         String on = names.get(owner);
         list.append(picked.size()).append(". ").append(safe(t.getCustomerName()))
               .append(" → wilayah ").append(on != null ? on : "perangkat lain").append("\n");
      }
      if (picked.isEmpty()) {
         Toast.makeText(this, "Semua order di Antrean Saya sudah di wilayah perangkat ini.", Toast.LENGTH_LONG).show();
         return;
      }
      (new AlertDialog.Builder(this)).setTitle("Lepas " + picked.size() + " order luar wilayah?")
            .setMessage("Order berikut tujuannya di wilayah perangkat lain. Semua akan keluar dari antrian ini dan menjadi PESANAN TERBUKA — perangkat mana pun bisa mengklaimnya.\n\n" + list)
            .setPositiveButton("Lepas Semua", (d, w) -> this.runBulkQueueAction(picked, null, null))
            .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).show();
   }

   private void showSelectionActions(View anchor) {
      List<Transaction> picked = this.selectedTrxs();
      if (picked.isEmpty()) return;
      PopupMenu menu = new PopupMenu(this, anchor);
      menu.getMenu().add(0, 1, 0, "\ud83d\udd13 Lepas " + picked.size() + " order (jadi Pesanan Terbuka)");
      menu.getMenu().add(0, 2, 1, "\ud83d\udcf2 Alihkan " + picked.size() + " order ke perangkat lain");
      menu.getMenu().add(0, 3, 2, "\ud83e\udded Alihkan " + picked.size() + " order sesuai wilayahnya");
      menu.getMenu().add(0, 5, 3, "🕒 Jadwalkan Ulang " + picked.size() + " order");
      menu.getMenu().add(0, 4, 4, "🗑️ Void " + picked.size() + " order (persetujuan)");
      menu.setOnMenuItemClickListener((item) -> {
         if (item.getItemId() == 5) {
            List<String[]> items = new ArrayList<>();
            for (Transaction t : picked) items.add(new String[]{this.trxUuid(t), safe(t.getCustomerName())});
            this.startBulkPostpone(items, this.numberedNames(picked), () -> {
               this.exitSelectionMode();
               this.loadData();
            });
            return true;
         }
         if (item.getItemId() == 4) {
            List<String[]> items = new ArrayList<>();
            for (Transaction t : picked) items.add(new String[]{this.trxUuid(t), safe(t.getCustomerName())});
            DeliveryVoidDialog.showBulk(this, items, () -> {
               this.exitSelectionMode();
               this.loadData();
            });
            return true;
         }
         if (item.getItemId() == 1) {
            (new AlertDialog.Builder(this)).setTitle("Lepas " + picked.size() + " order?")
                  .setMessage("Order terpilih keluar dari antrian perangkat ini dan menjadi PESANAN TERBUKA — perangkat mana pun bisa mengklaimnya.\n\n" + this.numberedNames(picked))
                  .setPositiveButton("Lepas Semua", (d, w) -> this.runBulkQueueAction(picked, null, null))
                  .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).show();
            return true;
         }
         if (item.getItemId() == 2) {
            this.pickBulkRouteTarget(picked);
            return true;
         }
         if (item.getItemId() == 3) {
            // Server memilih tujuan per order = perangkat pemilik wilayahnya ("__wilayah__"); order di
            // wilayah sendiri / tanpa koordinat ditolak per order & dilaporkan.
            (new AlertDialog.Builder(this)).setTitle("Alihkan " + picked.size() + " order sesuai wilayah?")
                  .setMessage("Tiap order dikirim ke perangkat pemilik wilayahnya. Order yang memang di wilayah perangkat ini atau belum punya koordinat tetap di sini.\n\n" + this.numberedNames(picked))
                  .setPositiveButton("Alihkan", (d, w) -> this.runBulkQueueAction(picked, "__wilayah__", "wilayah masing-masing"))
                  .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).show();
            return true;
         }
         return false;
      });
      menu.show();
   }

   /** Pilih perangkat tujuan dari roster (sama dengan "Kirim ke Perangkat Lain" satu order). */
   private void pickBulkRouteTarget(List<Transaction> picked) {
      SyncSettings cfg = this.syncCfg();
      String myUuid = cfg.getDeviceUuid();
      List<String[]> others = new ArrayList<>();
      try {
         JSONArray arr = new JSONArray(cfg.getDeviceRoster());
         for (int i = 0; i < arr.length(); ++i) {
            JSONObject d = arr.optJSONObject(i);
            if (d == null) continue;
            String uuid = d.optString("uuid", "");
            if (!uuid.isEmpty() && !uuid.equals(myUuid)) others.add(new String[]{uuid, d.optString("name", "Perangkat")});
         }
      } catch (Exception ignored) {
      }
      if (others.isEmpty()) {
         Toast.makeText(this, "Belum ada perangkat delivery lain di roster. Coba sinkron dulu.", 1).show();
         return;
      }
      String[] names = new String[others.size()];
      for (int i = 0; i < others.size(); ++i) names[i] = others.get(i)[1];
      (new AlertDialog.Builder(this)).setTitle("Alihkan " + picked.size() + " order ke perangkat mana?")
            .setItems(names, (dx, which) -> {
               String[] target = others.get(which);
               (new AlertDialog.Builder(this)).setTitle("Alihkan ke \"" + target[1] + "\"?")
                     .setMessage(picked.size() + " order dipindahkan ke antrian \"" + target[1] + "\". Kredit galon staf mengikuti perangkat tujuan.\n\n" + this.numberedNames(picked))
                     .setPositiveButton("Alihkan Semua", (d, w) -> this.runBulkQueueAction(picked, target[0], target[1]))
                     .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).show();
            })
            .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).show();
   }

   /**
    * Jalankan Lepas (targetUuid null) atau Alihkan (targetUuid terisi) untuk tiap order terpilih,
    * satu per satu lewat endpoint yang SAMA dengan aksi satu order (/api/delivery/open & /route) —
    * aturan & penolakan server tetap berlaku per order. Server membatasi 20 aksi/menit per perangkat:
    * begitu kena batas (429), sisanya dilaporkan belum diproses (tak dipaksa).
    */
   private void runBulkQueueAction(List<Transaction> picked, @Nullable String targetUuid, @Nullable String targetName) {
      SyncSettings cfg = this.syncCfg();
      if (!cfg.isEnrolled()) {
         Toast.makeText(this, "Perangkat belum terhubung ke server.", 1).show();
         return;
      }
      boolean route = targetUuid != null;
      android.app.ProgressDialog wait = new android.app.ProgressDialog(this);
      wait.setMessage((route ? "Mengalihkan " : "Melepas ") + picked.size() + " order…");
      wait.setCancelable(false);
      wait.show();
      (new Thread(() -> {
         int ok = 0;
         List<String> fails = new ArrayList<>();
         boolean limited = false;
         for (Transaction t : picked) {
            String name = safe(t.getCustomerName());
            if (limited) {
               fails.add(name + ": belum diproses (batas 20 aksi/menit)");
               continue;
            }
            String uuid = this.dao.getSyncUuidById(t.getId());
            if (uuid == null || uuid.isEmpty()) {
               fails.add(name + ": belum tersinkron ke server");
               continue;
            }
            try {
               JSONObject body = new JSONObject();
               body.put("transaction_uuid", uuid);
               if (route) {
                  body.put("target_device_uuid", targetUuid);
                  (new SyncApi(cfg)).routeDelivery(body);
               } else {
                  (new SyncApi(cfg)).openDispatch(body);
               }
               ok++;
            } catch (SyncApi.SyncException se) {
               if (se.code == 429) {
                  limited = true;
                  fails.add(name + ": belum diproses (batas 20 aksi/menit)");
               } else {
                  String m = extractRouteErrorMessage(se.body);
                  fails.add(name + ": " + (m != null ? m : "ditolak (kode " + se.code + ")"));
               }
            } catch (Exception e) {
               fails.add(name + ": gagal — periksa koneksi");
            }
         }
         final int okF = ok;
         this.runOnUiThread(() -> {
            if (this.isFinishing() || this.isDestroyed()) return;
            try { wait.dismiss(); } catch (Exception ignored) {}
            StringBuilder sb = new StringBuilder(okF + " order " + (route ? "dialihkan ke \"" + targetName + "\"" : "dilepas jadi Pesanan Terbuka") + ".");
            if (!fails.isEmpty()) {
               sb.append("\n\nTidak diproses (").append(fails.size()).append("):");
               for (String f : fails) sb.append("\n• ").append(f);
            }
            (new AlertDialog.Builder(this)).setTitle(route ? "Alihkan Massal" : "Lepas Massal").setMessage(sb.toString())
                  .setPositiveButton("OK", (DialogInterface.OnClickListener) null).show();
            this.exitSelectionMode();
            SyncScheduler.syncNow(this.getApplicationContext());
            this.loadData();
         });
      })).start();
   }

   private void exitSelectionMode() {
      this.selectionMode = false;
      this.selectedIds.clear();
      this.barRute.setVisibility(8);
      this.adapter.notifyDataSetChanged();
   }

   private void toggleSelected(Transaction t) {
      if (this.selectedIds.contains(t.getId())) {
         this.selectedIds.remove(t.getId());
      } else {
         this.selectedIds.add(t.getId());
      }

      this.updateSelectionUi();
   }

   private void runSelectedTogether() {
      List<Transaction> picked = new ArrayList();
      int skippedOpen = 0;

      for(Transaction t : this.adapter.data) {
         if (this.selectedIds.contains(t.getId())) {
            if (t.isOpenDispatch()) {
               ++skippedOpen;
            } else {
               picked.add(t);
            }
         }
      }

      if (picked.isEmpty()) {
         Toast.makeText(this, skippedOpen > 0 ? "Pesanan Terbuka harus diklaim satu per satu dulu." : "Belum ada order yang dipilih.", 0).show();
      } else if (!this.maybeSuggestFillRit(picked, skippedOpen)) {
         this.confirmRunSelected(picked, skippedOpen);
      }
   }

   private boolean maybeSuggestFillRit(List<Transaction> picked, int skippedOpen) {
      int maxLoad = this.syncCfg().getMaxLoad();
      if (maxLoad <= 0) {
         return false;
      } else {
         int load = 0;

         for(Transaction s : picked) {
            load += isPickupOnly(s) ? 0 : Math.max(0, s.getJumlahGalon());
         }

         if (load >= maxLoad) {
            return false;
         } else {
            List<Transaction> extra = this.extraToFillRit(picked, maxLoad, load);
            if (extra.isEmpty()) {
               return false;
            } else {
               int extraGalon = 0;

               for(Transaction s : extra) {
                  extraGalon += isPickupOnly(s) ? 0 : Math.max(0, s.getJumlahGalon());
               }

               List<Transaction> combined = new ArrayList(picked);
               combined.addAll(extra);
               AlertDialog dialog = (new AlertDialog.Builder(this)).setIcon(17301659).setTitle("Muatan rit masih longgar").setMessage(picked.size() + " order terpilih (" + load + " dari " + maxLoad + " galon). Masih ada antrean lain yang muat ditambahkan agar rit lebih efisien:\n\n" + this.numberedNames(extra) + "\n\n(+" + extraGalon + " galon)").setPositiveButton("Tambahkan " + extra.size() + " & Jalankan", (d, w) -> {
                  this.exitSelectionMode();
                  this.doStartRuns(combined);
               }).setNegativeButton("Tetap Jalankan (" + picked.size() + ")", (DialogInterface.OnClickListener)null).create();
               dialog.setOnShowListener((d) -> {
                  Button neg = dialog.getButton(-2);
                  int[] clicks = new int[]{0};
                  neg.setOnClickListener((v) -> {
                     if (++clicks[0] < 2) {
                        neg.setText("Ketuk sekali lagi");
                     } else {
                        dialog.dismiss();
                        this.confirmRunSelected(picked, skippedOpen);
                     }
                  });
               });
               dialog.show();
               return true;
            }
         }
      }
   }

   private List<Transaction> extraToFillRit(List<Transaction> picked, int maxLoad, int startLoad) {
      Set<Long> pickedIds = new HashSet();

      for(Transaction s : picked) {
         pickedIds.add(s.getId());
      }

      List<Transaction> ordered = new ArrayList();
      if (this.strategyTrips != null) {
         for(DeliveryPlanner.Trip trip : this.strategyTrips) {
            ordered.addAll(trip.stops);
         }
      }

      if (ordered.isEmpty()) {
         ordered = this.adapter.data;
      }

      List<Transaction> out = new ArrayList();
      int load = startLoad;

      for(Transaction o : ordered) {
         if (o != null && !pickedIds.contains(o.getId()) && !o.isOpenDispatch()) {
            int l = isPickupOnly(o) ? 0 : Math.max(0, o.getJumlahGalon());
            if (load + l <= maxLoad) {
               out.add(o);
               load += l;
            }
         }
      }

      return out;
   }

   private void confirmRunSelected(List<Transaction> picked, int skippedOpen) {
      List<Transaction> stops = picked;
      StringBuilder names = new StringBuilder();

      for(int i = 0; i < stops.size(); ++i) {
         Transaction s = (Transaction)stops.get(i);
         names.append('\n').append(i + 1).append(". ").append(safe(s.getCustomerName())).append(" (").append(s.getJumlahGalon()).append(" galon)");
      }

      (new AlertDialog.Builder(this)).setTitle("Jalankan " + stops.size() + " order sekaligus?").setView(this.stopsDialogView("Semua order ini ditandai SEDANG DIANTAR sebagai satu rit. Antar satu per satu, tandai ✓ Selesai pada tiap kartu." + (skippedOpen > 0 ? "\n\n" + skippedOpen + " Pesanan Terbuka dilewati (klaim dulu satu per satu)." : ""), stops, null)).setPositiveButton("Jalankan", (d, w) -> {
         this.exitSelectionMode();
         this.doStartRuns(stops);
      }).setNegativeButton("Batal", (DialogInterface.OnClickListener)null).show();
   }

   /** Id order Tab 1 yang sedang tampil (setelah cari/filter). */
   private List<Long> visibleMineIds() {
      List<Long> out = new ArrayList<>();
      for (Transaction t : this.adapter.shown()) out.add(t.getId());
      return out;
   }

   private void updateSelectionUi() {
      int n = this.selectedIds.size();
      List<Long> visible = this.visibleMineIds();
      this.tvSelCount.setText(KeepSelection.label(n, KeepSelection.hiddenCount(this.selectedIds, visible)));
      View clearSel = this.findViewById(id.btnSelClear);
      if (clearSel != null) clearSel.setVisibility(n > 0 ? View.VISIBLE : View.GONE);
      this.fillProductBadges(this.selBadgesScroll, this.selBadges, this.selectedTrxs());
      if (this.btnSelAksi != null) {
         this.btnSelAksi.setEnabled(n > 0);
      }
      if (this.btnJalankanBanyak != null) {
         this.btnJalankanBanyak.setEnabled(n > 0);
         this.btnJalankanBanyak.setText(n > 0 ? "(" + n + ")" : "");
      }

      if (this.cbSelectAll != null) {
         boolean all = KeepSelection.allVisibleSelected(this.selectedIds, visible);
         if (this.cbSelectAll.isChecked() != all) {
            this.syncingSelectAll = true;
            this.cbSelectAll.setChecked(all);
            this.syncingSelectAll = false;
         }
      }

   }

   /** Dipanggil SEDINI mungkin di onCreate saat guidedMode — layar tetap menyala (kurir sering
    *  menaruh HP di dudukan motor tanpa disentuh lama) & status bar/navigation bar disembunyikan
    *  supaya panel Preview benar-benar penuh layar, tanpa toolbar. */
   private void enterGuidedChrome() {
      this.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
      this.getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                  | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                  | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN);
      View toolbar = this.findViewById(id.toolbar);
      if (toolbar != null) toolbar.setVisibility(View.GONE);
   }

   /** Lawan renderGuidedInline/showGuidedDoneScreen — melepas semua yang dipasang panel guided
    *  SEBELUMNYA (overlay peta, WebView, animasi border) sebelum panel diisi ulang, supaya tak ada
    *  WebView atau LiveDeviceOverlay yang bocor tiap kali order berjalan berikutnya berganti. */
   private void teardownGuidedInlinePreview() {
      if (this.guidedInlineOverlay != null) {
         this.guidedInlineOverlay.stop();
         this.guidedInlineOverlay = null;
      }
      if (this.guidedInlineWebView != null) {
         this.guidedInlineWebView.stopLoading();
         this.guidedInlineWebView.destroy();
         this.guidedInlineWebView = null;
      }
      this.previewMapWebView = null;
      this.guidedElapsedBadge = null;
      if (this.guidedMapBorderAnim != null) {
         this.guidedMapBorderAnim.cancel();
         this.guidedMapBorderAnim = null;
      }
      if (this.guidedMapBox != null) {
         this.guidedMapBox.setForeground(null);
         this.guidedMapBox = null;
      }
      this.stopCompass();
   }

   /** Dipanggil tiap detik dari {@link #ticker} saat guided — refresh badge nama+durasi di pojok
    *  peta, dan nyalakan border peta berkedip begitu order sudah TERLAMBAT (lihat bindElapsedBadge,
    *  yang menyimpan tingkat keterlambatan di tag view — 0=normal, 1=warn, 2=late). */
   private void updateGuidedElapsedBadge() {
      if (!this.guidedMode || this.guidedElapsedBadge == null) return;
      Transaction running = this.runningTransaction();
      if (running == null) return;
      bindElapsedBadge(this.guidedElapsedBadge, elapsedMillis(running.getDeliveryQueuedAt()));
      Object tag = this.guidedElapsedBadge.getTag(id.tvElapsed);
      this.applyGuidedMapBorderState(tag instanceof Integer ? (Integer) tag : 0);
   }

   private void applyGuidedMapBorderState(int level) {
      if (this.guidedMapBox == null) return;
      if (level < 2) {
         if (this.guidedMapBorderAnim != null) {
            this.guidedMapBorderAnim.cancel();
            this.guidedMapBorderAnim = null;
         }
         this.guidedMapBox.setForeground(null);
         return;
      }
      GradientDrawable border = (GradientDrawable) this.guidedMapBox.getForeground();
      if (border == null) {
         border = new GradientDrawable();
         border.setShape(GradientDrawable.RECTANGLE);
         border.setStroke(this.dp(5f), -2937041);
         this.guidedMapBox.setForeground(border);
      }
      if (this.guidedMapBorderAnim == null || !this.guidedMapBorderAnim.isStarted()) {
         final GradientDrawable borderFinal = border;
         ValueAnimator anim = ValueAnimator.ofInt(255, 60);
         anim.setDuration(250L);
         anim.setRepeatMode(ValueAnimator.REVERSE);
         anim.setRepeatCount(ValueAnimator.INFINITE);
         anim.addUpdateListener(com.crowja.damiupos.util.LowPowerBlink.stepped(3, (a) -> borderFinal.setAlpha((Integer) a.getAnimatedValue())));
         com.crowja.damiupos.util.LowPowerBlink.track(anim).start();
         this.guidedMapBorderAnim = anim;
      }
   }

   /**
    * Toggle 🧭 Guided Delivery berubah dari dashboard SAAT layar ini terbuka (guidedMode cuma dibaca
    * di onCreate). Aktif → recreate() supaya masuk mode terpandu; dimatikan → kembali ke beranda
    * (MainActivity sudah di-finish saat mengalihkan ke sini). true = layar ini sedang ditutup.
    */
   private boolean applyGuidedToggle() {
      if (this.isFinishing() || this.syncCfg().isGuidedDeliveryDevice() == this.guidedMode) return false;
      if (this.guidedMode) {
         this.startActivity(new Intent(this, MainActivity.class));
         this.finish();
      } else {
         this.recreate();
      }
      return true;
   }

   protected void onResume() {
      super.onResume();
      if (this.applyGuidedToggle()) return;
      this.bindDepotNotice();
      IssueDutyActivity.askMissed(this);
      ArmadaPicker.askIfNeeded(this);   // HP Pengiriman Terpandu tak pernah singgah di beranda
      if (this.dataGateTrxId > 0L) this.findViewById(android.R.id.content).post(this::resumeDataGate);
      SettingsDao lateCfg = new SettingsDao(DatabaseHelper.getInstance(this));
      lateMs = (long)lateCfg.getDeliveryMaxAgeMinutes() * 60000L;
      com.crowja.damiupos.util.OpenHours.configure(lateCfg.getOpsOpenTime(), lateCfg.getOpsCloseTime());
      this.revokeLateCredit = lateCfg.isRevokeCreditLateEnabled();
      DestAreaCache.addListener(this.destAreaRefresh);
      ClaimRequests.addListener(this.claimRequestRefresh);
      com.crowja.damiupos.util.LowPowerBlink.resumeAll();
      this.loadData();
      this.restoreCompletionSheet();
      this.offerStoppedGalonZero();
      this.openPendingFocus();
      this.openPendingComplete();
      this.openPendingFail();
      this.refreshForceStaff();
      this.readOtherAction(this.getIntent());
      this.openPendingOtherAction();
      this.consumeFailResult();
      this.restoreFailDraft();
      this.openPendingNearbyPickup();
      PickupDutyGate.maybeShow(this, this::afterPickupDuty);
      this.openPendingSejalur();
      this.loadOtherDevices();
      this.loadTrips();
      this.tick.postDelayed(this.ticker, 1000L);
      this.tick.postDelayed(this.strategyResortTicker, 60000L);
      this.tick.postDelayed(this.runWatchdog, 20000L);
      if (this.guidedMode) {
         this.tick.postDelayed(this.guidedRitRefillTicker, 30000L);
         VersionUpdater.maybePrompt(this);
         // Layar ini MENGGANTIKAN beranda di mode terpandu: jalankan juga kewajiban beranda (gerbang
         // versi, sinkron, service polling ±60 dtk) — tanpanya perintah dashboard, termasuk
         // mematikan Guided Delivery lagi, tak pernah sampai.
         com.crowja.damiupos.util.ForegroundDuties.onResume(this);
      }
      IntentFilter f = new IntentFilter("com.crowja.damiupos.action.SYNCED");
      if (VERSION.SDK_INT >= 33) {
         this.registerReceiver(this.syncedReceiver, f, 4);
      } else {
         this.registerReceiver(this.syncedReceiver, f);
      }
      com.crowja.damiupos.util.ForegroundDuties.registerAdminMessageReceiver(this, this.adminMsgReceiver);

   }

   protected void onDestroy() {
      if (this.completionSheet != null) this.completionSheet.dismiss();
      super.onDestroy();
   }

   protected void onPause() {
      super.onPause();
      this.endRunDrag();   // layar tertutup di tengah geseran: lepasnya tak pernah sampai
      DestAreaCache.removeListener(this.destAreaRefresh);
      ClaimRequests.removeListener(this.claimRequestRefresh);
      // Layar tak tampil → hentikan semua kedip (dulu terus berjalan di latar = HP panas).
      com.crowja.damiupos.util.LowPowerBlink.pauseAll();
      this.tick.removeCallbacks(this.ticker);
      this.tick.removeCallbacks(this.strategyResortTicker);
      this.tick.removeCallbacks(this.guidedRitRefillTicker);
      this.tick.removeCallbacks(this.runWatchdog);

      try {
         this.unregisterReceiver(this.syncedReceiver);
      } catch (Exception var2) {
      }

      try {
         this.unregisterReceiver(this.adminMsgReceiver);
      } catch (Exception ignored) {
      }

   }

   /**
    * Kartu pesan depot di atas tab: yang terbaru, sampai ditekan OK (di sini atau di Beranda). Kartu, bukan popup: beberapa alur
    * antar menunggu sampai tak ada dialog di layar. Ketuk kartunya → semua pesan lengkap.
    */
   private void bindDepotNotice() {
      View card = this.findViewById(id.depotNotice);
      if (card == null || this.isFinishing() || this.isDestroyed()) return;
      SettingsDao settings = new SettingsDao(DatabaseHelper.getInstance(this));
      if (this.isRunning()) settings.dropPendingAdminMessages(DepotNotices::isFirstLoad);   // ritnya sudah jalan
      List<DepotNotices.Notice> list = settings.getPendingAdminMessages();
      if (list.isEmpty()) {
         this.depotNoticeKey = "";
         card.setVisibility(View.GONE);
         return;
      }
      final DepotNotices.Notice n = list.get(0);
      String key = n.title + "\n" + n.body;
      if (!key.equals(this.depotNoticeKey)) {
         this.depotNoticeKey = key;
         this.depotNoticeSince = android.os.SystemClock.elapsedRealtime();
      }
      ((TextView)this.findViewById(id.tvDepotNoticeTitle)).setText(n.title.isEmpty() ? "Pesan dari Admin" : n.title);
      TextView body = this.findViewById(id.tvDepotNoticeBody);
      body.setText(n.body);
      body.setVisibility(n.body.isEmpty() ? View.GONE : View.VISIBLE);
      TextView footer = this.findViewById(id.tvDepotNoticeFooter);
      footer.setText(DepotNotices.footer(n, list.size(), false, System.currentTimeMillis()));
      card.setVisibility(View.VISIBLE);
      // Terpotong atau tidak baru diketahui sesudah tertata; kartunya bisa sudah berganti pesan saat itu.
      body.post(() -> {
         android.text.Layout l = body.getLayout();
         if (!key.equals(this.depotNoticeKey) || l == null || l.getLineCount() == 0) return;
         if (l.getEllipsisCount(l.getLineCount() - 1) > 0) {
            footer.setText(DepotNotices.footer(n, list.size(), true, System.currentTimeMillis()));
         }
      });
      card.setOnClickListener((v) -> this.depotNoticeDialog = com.crowja.damiupos.util.ForegroundDuties.showPendingAdminMessage(
            this, settings, this.depotNoticeDialog, this::bindDepotNotice));
      this.findViewById(id.btnDepotNoticeOk).setOnClickListener((v) -> {
         // Pesan berganti tepat di bawah jari (OK diketuk dua kali, atau pesan baru baru saja tiba): belum sempat dibaca.
         if (android.os.SystemClock.elapsedRealtime() - this.depotNoticeSince < 700L) return;
         settings.removePendingAdminMessages(java.util.Collections.singletonList(n));
         this.bindDepotNotice();
      });
   }

   private void ensureContactsForMine(List<Transaction> mine) {
      if (mine != null && !mine.isEmpty()) {
         if (!WaContactEnsure.canWrite(this)) {
            if (!this.contactPermAsked) {
               this.contactPermAsked = true;
               ActivityCompat.requestPermissions(this, new String[]{"android.permission.READ_CONTACTS", "android.permission.WRITE_CONTACTS"}, 7401);
            }

         } else {
            List<String[]> people = new ArrayList();

            for(Transaction t : mine) {
               String name = t.getCustomerName();
               if (name == null || !name.trim().equalsIgnoreCase("Umum")) {
                  people.add(new String[]{name, t.getCustomerPhone()});
               }
            }

            WaContactEnsure.ensureAllAsync(this, people);
         }
      }
   }

   public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
      super.onRequestPermissionsResult(requestCode, permissions, grantResults);
      if (requestCode == 7401 && WaContactEnsure.canWrite(this)) {
         this.loadData();
      }

      if (requestCode == REQ_POSTPONE_CAMERA_PERM) {
         if (grantResults.length > 0 && grantResults[0] == 0) {
            this.launchPostponeCamera();
         } else {
            if (ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.CAMERA)) {
               Toast.makeText(this, "Izin kamera ditolak — foto tidak bisa diambil.", 1).show();
            } else {
               (new AlertDialog.Builder(this)).setTitle("Izin kamera mati")
                     .setMessage("Foto wajib diambil dengan kamera. Izinkan kamera untuk aplikasi ini di Pengaturan, lalu coba lagi.")
                     .setPositiveButton("Buka Pengaturan", (d, w) -> this.startActivity(new Intent(
                           android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + this.getPackageName()))))
                     .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).show();
            }
         }
      }

      if (requestCode == 7403) {
         long trxId = this.pendingProofTrxId;
         boolean revoke = this.pendingProofRevoke;
         if (trxId <= 0L) {
            return;
         }

         if (grantResults.length > 0 && grantResults[0] == 0) {
            this.launchProofCamera(trxId, revoke);
         } else {
            this.pendingProofTrxId = -1L;
            this.sheetPhotoTrxId = -1L;
            Toast.makeText(this, "Izin kamera diperlukan untuk foto bukti — order belum ditandai Selesai.", 1).show();
         }
      }

   }

   protected void onSaveInstanceState(@NonNull Bundle out) {
      super.onSaveInstanceState(out);
      out.putLong("proof_trx_id", this.pendingProofTrxId);
      out.putBoolean("proof_revoke", this.pendingProofRevoke);
      out.putString("proof_path", this.pendingProofPath);
      out.putLong("sheet_photo_trx_id", this.sheetPhotoTrxId);
      out.putBundle("completion_sheet", this.completionSheet != null ? this.completionSheet.save() : this.sheetState);
      out.putBoolean("wizard_active", this.wizardActive);
      out.putLong("wizard_complete_id", this.wizardCompleteId);
      out.putLong("wizard_fail_id", this.wizardFailId);
      out.putString("postpone_camera_path", this.pendingPostponeCameraPath);
      out.putLong("fail_draft_trx_id", this.failDraftTrxId);
      if (this.failDraftTrxId > 0L) {
         out.putLong("fail_draft_resume_ms", this.failDraftResumeMs);
         out.putString("fail_draft_reason", this.failDraftReasonField != null
               ? this.failDraftReasonField.getText().toString() : this.failDraftReason);
         out.putString("fail_draft_photo", this.postponePhotoPath);
      }
   }

   /** Baris kuota galon selesai hari ini (Antrean Saya); tersembunyi bila staf tanpa kuota. */
   private void updateKuotaGalon() {
      TextView tv = (TextView)this.findViewById(id.tvKuotaGalon);
      if (tv == null) return;
      SyncSettings cfg = this.syncCfg();
      int quota = cfg.getKuotaGalonQuota();
      int done = cfg.getKuotaGalonDone();
      String text = com.crowja.damiupos.util.KuotaGalon.line(quota, done);
      if (text.isEmpty()) {
         tv.setVisibility(View.GONE);
         return;
      }
      boolean full = com.crowja.damiupos.util.KuotaGalon.full(quota, done);
      tv.setText(text);
      tv.setTextColor(full ? 0xFF92400E : 0xFF1E3A8A);
      tv.setBackgroundColor(full ? 0xFFFEF3C7 : 0xFFDBEAFE);
      tv.setVisibility(View.VISIBLE);
   }

   /** Sisa menuju bonus + tepat waktu tim di atas daftar. HP terpandu melihatnya di layar antrean kosong saja. */
   private void updateMoraleLine() {
      TextView tv = (TextView)this.findViewById(id.tvMorale);
      if (tv == null || this.guidedMode) return;
      MoraleFeed.load(this, (s) -> {
         org.json.JSONObject target = s != null ? s.optJSONObject("target") : null;
         org.json.JSONObject team = s != null ? s.optJSONObject("team") : null;
         String text = (target != null ? "🎯 " + target.optString("line") : "")
               + (target != null && team != null ? "\n" : "") + (team != null ? "⏱ " + team.optString("line") : "");
         tv.setText(text);
         tv.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
         tv.setOnClickListener((v) -> this.startActivity(new Intent(this, MoraleActivity.class)));
      });
   }

   private void loadData() {
      this.updateKuotaGalon();
      this.updateMoraleLine();
      this.refreshProductIndex();
      List<Transaction> base = this.dao.getDeliveryQueue();
      this.applyFilteredLists(base);
      if (!base.isEmpty()) {
         LocationService.lastLocation(this, (loc) -> {
            if (loc != null) {
               this.myLat = loc.getLatitude();
               this.myLng = loc.getLongitude();
               // Urutan TETAP urutan web (DAO); GPS hanya mengisi label jarak di kartu.
               this.applyFilteredLists(base);
            }
         });
      }

   }

   private void applyFilteredLists(List<Transaction> base) {
      List<Transaction> mine = new ArrayList();
      List<Transaction> open = new ArrayList();

      for(Transaction t : base) {
         (t.isOpenDispatch() ? open : mine).add(t);
      }

      // Ambil galon saja = satu kelompok di dasar antrean (urutan lain tetap: sort stabil).
      mine.sort((a, b) -> Boolean.compare(DeliveryPlanner.isPickupOnly(a), DeliveryPlanner.isPickupOnly(b)));
      this.loadPickupDutyChips(base);

      this.applyList(mine);
      this.applyOpenDispatchList(open);
      this.ensureContactsForMine(mine);
   }

   /** 📥 Bahan chip "Wajib ambil" (kartu pesanan) dan "Wajib diambil" (kartu pickup yang dipilih "Ambil sekarang"). */
   private void loadPickupDutyChips(List<Transaction> base) {
      this.dutyCandidates = new ArrayList<>();
      this.dutyPromised.clear();
      SettingsDao sdao = new SettingsDao(DatabaseHelper.getInstance(this));
      SyncSettings cfg = new SyncSettings(sdao);
      if (!cfg.isPickupDutyEnabled()) return;
      this.dutyRadiusM = cfg.getPickupDutyRadiusM();
      PickupDutyStore store = new PickupDutyStore(sdao);
      this.dutyCandidates = PickupDutyGate.candidates(this.dao, store, base);
      for (PickupDutyStore.Promise p : store.promisedToday(PickupDutyGate.today())) {
         this.dutyPromised.put(this.dao.getIdBySyncUuid(p.pickupUuid), p.cut);
      }
   }

   /** Teks chip galon kembali wajib untuk satu kartu; "" = tanpa chip. */
   private String pickupDutyChip(Transaction t) {
      if (Transaction.TYPE_KEMBALI.equals(t.getType())) {
         Double cut = this.dutyPromised.get(t.getId());
         return cut != null ? PickupDutyLogic.promisedChip(cut) : "";
      }
      if (this.dutyCandidates.isEmpty()) return "";
      return PickupDutyLogic.saleChip(PickupDutyLogic.within(this.dutyCandidates, DeliveryPlanner.lat(t), DeliveryPlanner.lng(t),
            this.dutyRadiusM, PickupDutyLogic.MAX_PER_SALE));
   }

   /** Baris "Sesudah ini wajib ambil…" di konfirmasi Selesai pesanan antar; "" bila tak ada. */
   private String pickupDutyConfirmLine(Transaction t) {
      SettingsDao sdao = new SettingsDao(DatabaseHelper.getInstance(this));
      SyncSettings cfg = new SyncSettings(sdao);
      if (!"JUAL".equals(t.getType()) || !cfg.isPickupDutyEnabled()) return "";
      double[] at = this.dao.destPoint(t.getId());
      if (at == null) return "";
      return PickupDutyLogic.confirmLine(PickupDutyLogic.within(
            PickupDutyGate.candidates(this.dao, new PickupDutyStore(sdao), this.dao.getDeliveryQueue()), at[0], at[1],
            cfg.getPickupDutyRadiusM(), PickupDutyLogic.MAX_PER_SALE), t.getJumlahGalon(), cfg.getPickupDutyCutPercent());
   }

   /** Pop-up Galon Kembali Wajib selesai: buka alur pickup yang dipilih, atau lanjutkan yang tadi ditahan. */
   private void afterPickupDuty(boolean answered, @Nullable PickupDutyStore.Pickup takeNow) {
      if (answered) this.loadData();
      if (takeNow != null) {
         Transaction mine = findQueuedMine(this.dao, takeNow.uuid);
         if (mine != null) {
            Transaction row = this.findQueueTrx(mine.getId());
            this.startNearbyPickupMine(row != null ? row : mine, this.wizardActive);
         } else {
            this.awaitClaimedPickup(takeNow.uuid, this.wizardActive);
         }
      }
      // Bila tak ada pop-up yang tampil, fokus layar tak pernah berubah → dorong sendiri.
      this.tryWizardAdvance();
      this.tryRemoteCompleteNext();
   }

   private void applyOpenDispatchList(List<Transaction> list) {
      if (this.openDispatchAdapter != null) {
         this.openDispatchAdapter.setData(list);
         this.setTabCount(2, this.openDispatchAdapter.rawCount());
      }
   }

   /** Cermin updateOpenEmptyState, untuk kolom cari di Antrean Saya (tab 0). */
   private void updateMineEmptyState() {
      if (this.tvEmpty != null && this.rv != null && this.adapter != null) {
         boolean empty = this.adapter.getItemCount() == 0;
         if (this.newQueueUi) {
            this.tvEmpty.setText(this.adapter.data.isEmpty() ? "Antrean kosong" : "Tidak ada order yang cocok dengan saringan");
            this.updateNewQueueTools();
         } else {
            this.tvEmpty.setText(this.searchMineQuery.isEmpty() ? "Antrian delivery kosong 🎉" : "Tidak ditemukan");
         }
         this.tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
         this.rv.setVisibility(empty ? View.GONE : View.VISIBLE);
      }
   }

   private void updateOpenEmptyState() {
      if (this.tvOpenDispatchEmpty != null && this.rvOpenDispatch != null && this.openDispatchAdapter != null) {
         boolean empty = this.openDispatchAdapter.getItemCount() == 0;
         this.tvOpenDispatchEmpty.setText(this.searchOpenQuery.isEmpty() ? "\ud83c\udfb2 Tidak ada Pesanan Terbuka saat ini" : "Tidak ditemukan");
         this.tvOpenDispatchEmpty.setVisibility(empty ? 0 : 8);
         this.rvOpenDispatch.setVisibility(empty ? 8 : 0);
      }
   }

   /** Total galon sebuah daftar order lokal (Antrian Saya / Pesanan Terbuka). */
   private static int totalGalonOf(List<Transaction> list) {
      int n = 0;
      if (list != null) {
         for (Transaction t : list) {
            n += Math.max(0, t.getJumlahGalon());
         }
      }
      return n;
   }

   /** " · 34 galon" — dikosongkan bila nol supaya tak menambah derau pada antrian kosong. */
   private static String galonSuffix(int galon) {
      return galon > 0 ? "  ·  " + galon + " galon" : "";
   }

   /**
    * Baris ringkasan Tab 2 & 3.
    *
    * <p>Angkanya sengaja mengikuti yang SEDANG TAMPIL, bukan seluruh data mentah — supaya kurir
    * bisa memverifikasinya dengan menghitung kartu di layar. Saat pencarian menyaring daftar,
    * pembaginya ikut ditulis ("8 dari 12 order") sehingga selisih dengan angka lencana tab, yang
    * memang menghitung data mentah, tidak terbaca sebagai ketidakcocokan.
    */
   private void setTabSummary(TextView tv, int shown, int raw, int galon) {
      if (tv == null) {
         return;
      }
      if (raw <= 0) {
         tv.setVisibility(8);
         return;
      }
      tv.setVisibility(0);
      String head = shown < raw ? (shown + " dari " + raw + " order") : (raw + " order");
      tv.setText(head + galonSuffix(galon));
   }

   /** Total produk tab (kapsul slug + jenis galon) di sebelah kanan ringkasan; rows = hasil typedRows order tampil. */
   private void setTabSummaryBadges(TextView tv, List<List<Object[]>> perOrder) {
      if (tv == null || !(tv.getParent() instanceof ViewGroup)) return;
      ViewGroup parent = (ViewGroup) tv.getParent();
      LinearLayout chips;
      if (parent.getTag() instanceof LinearLayout) {
         chips = (LinearLayout) parent.getTag();
      } else {
         // Sekali saja: bungkus ringkasan + kapsul dalam satu baris.
         int at = parent.indexOfChild(tv);
         parent.removeView(tv);
         LinearLayout row = new LinearLayout(this);
         row.setOrientation(LinearLayout.HORIZONTAL);
         row.setGravity(android.view.Gravity.CENTER_VERTICAL);
         row.addView(tv, new LinearLayout.LayoutParams(-2, -2));
         chips = new LinearLayout(this);
         chips.setOrientation(LinearLayout.HORIZONTAL);
         android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
         hs.setHorizontalScrollBarEnabled(false);
         hs.addView(chips);
         row.addView(hs, new LinearLayout.LayoutParams(0, -2, 1f));
         row.setTag(chips);
         parent.addView(row, at, new ViewGroup.LayoutParams(-1, -2));
      }
      chips.removeAllViews();
      LinkedHashMap<String, Object[]> total = new LinkedHashMap<>();
      for (List<Object[]> rows : perOrder) {
         for (Object[] r : rows) addSejalurBadgeRow(total, (String) r[0], (String) r[1], Math.max(0, (Integer) r[2]), (Integer) r[3]);
      }
      if (tv.getVisibility() != View.VISIBLE) return;
      for (Object[] r : total.values()) chips.addView(this.makeDetailBadge(typedChipText(r, false), (Integer) r[3]));
   }

   private void setTabCount(int index, int count) {
      if (this.tabs != null) {
         TabLayout.Tab tab = this.tabs.getTabAt(index);
         if (tab != null) {
            if (count <= 0) {
               tab.removeBadge();
            } else {
               BadgeDrawable b = tab.getOrCreateBadge();
               b.setVisible(true);
               b.setNumber(count);
            }
         }
      }
   }

   private void loadOtherDevices() {
      this.loadOtherDevices(null);
   }

   /** Isi antrean Perangkat Lain sekarang = hasil muat server yang BERHASIL (kosong pun sah) — dialog
    *  broadcast tak perlu memuatnya ulang. Muat gagal mengosongkan daftar → false lagi. */
   private boolean otherQueueLoaded;

   /** @param after dipanggil di UI thread sesudah data tiba ({@code true} = berhasil); tak dipanggil bila belum terhubung. */
   private void loadOtherDevices(java.util.function.Consumer<Boolean> after) {
      SyncSettings cfg = this.syncCfg();
      if (!cfg.isEnrolled()) {
         this.tvOtherDevicesEmpty.setText("Perangkat belum terhubung ke server.");
         this.tvOtherDevicesEmpty.setVisibility(0);
         this.rvOtherDevices.setVisibility(8);
         this.setTabCount(1, 0);
      } else {
         (new Thread(() -> {
            JSONArray queue = null;
            boolean failed = false;

            try {
               JSONObject res = (new SyncApi(cfg)).devicesQueueAll();
               queue = res.optJSONArray("queue");
               JSONObject ts = res.optJSONObject("trip_slugs");
               if (ts != null) {
                  this.tripSlugs.clear();
                  for (java.util.Iterator<String> it = ts.keys(); it.hasNext(); ) {
                     String k = it.next();
                     String v = ts.optString(k, "");
                     if (!v.isEmpty()) this.tripSlugs.put(k, v);
                  }
               }
               JSONObject wm = res.optJSONObject("wilayah");
               if (wm != null) {
                  this.orderWilayah.clear();
                  for (java.util.Iterator<String> it = wm.keys(); it.hasNext(); ) {
                     String k = it.next();
                     this.orderWilayah.put(k, wm.optString(k, ""));
                  }
               }
               JSONArray wo = res.optJSONArray("wilayah_options");
               if (wo != null) {
                  List<String[]> opts = new ArrayList<>();
                  for (int i = 0; i < wo.length(); i++) {
                     JSONObject o = wo.optJSONObject(i);
                     if (o != null) opts.add(new String[]{o.optString("uuid"), o.optString("label")});
                  }
                  this.wilayahOptions = opts;
               }
               JSONArray to = res.optJSONArray("trip_options");
               if (to != null) {
                  List<String> opts = new ArrayList<>();
                  for (int i = 0; i < to.length(); i++) opts.add(to.optString(i));
                  this.tripOptions = opts;
               }
            } catch (Exception var6) {
               failed = true;
            }

            final JSONArray queueF = queue;
            final boolean failedF = failed;
            this.runOnUiThread(() -> {
               if (!this.isFinishing() && !this.isDestroyed()) {
                  this.otherDevicesAdapter.setData(queueF);
                  this.otherQueueLoaded = !failedF;
                  // Slug wilayah baru tiba → kartu Antrian Saya & Pesanan Terbuka ikut memasang badgenya.
                  if (this.adapter != null) this.adapter.notifyDataSetChanged();
                  if (this.openDispatchAdapter != null) this.openDispatchAdapter.notifyDataSetChanged();
                  this.setTabCount(1, this.otherDevicesAdapter.rawCount());
                  if (failedF && this.activeTab == 1) {
                     this.tvOtherDevicesEmpty.setText("Gagal memuat — periksa koneksi lalu coba lagi.");
                     this.tvOtherDevicesEmpty.setVisibility(0);
                     this.rvOtherDevices.setVisibility(8);
                  }
                  if (after != null) after.accept(!failedF);

               }
            });
         })).start();
         LocationService.lastLocation(this, (loc) -> {
            if (loc != null && !this.isFinishing() && !this.isDestroyed()) {
               this.otherLat = loc.getLatitude();
               this.otherLng = loc.getLongitude();
               this.otherDevicesAdapter.applyFilterSort();
            }
         });
      }
   }

   /**
    * Sematkan CATATAN ORDER di kaki kartu antrian \u2014 dipakai KETIGA tab (Antrian Saya, Perangkat
    * Lain, Pesanan Terbuka) supaya catatan tampil sama persis di mana pun kartu itu muncul.
    *
    * <p>Kolom {@code catatan} dipakai ganda di aplikasi ini: catatan manusia SEKALIGUS penanda
    * pembukuan internal ("[PENCAIRAN KOMISI]", "[PROMOSI]", \u2026), dan order buatan WEB menyimpan
    * blob audit panjang (nomor HP, pembuat, salinan rincian struk) dengan catatan asli menempel di
    * ekornya. Menampilkannya mentah akan memenuhi kartu dengan teks yang bukan untuk dibaca kurir,
    * jadi disaring lewat {@link ReceiptActivity#customerNote} \u2014 SATU penyaring yang sama dengan
    * struk WA, supaya catatan yang dilihat kurir dan yang diterima pelanggan tak pernah beda.</p>
    *
    * <p>Tab 2 menerima catatan dari server ({@code note} pada {@code Reports::shapeQueueRow}) yang
    * SUDAH menyaring blob web di sisi sana; menyaringnya lagi di sini tidak merusak apa pun
    * (penyaring tak menemukan apa-apa lagi untuk dibuang) dan menjaga Tab 2 tetap aman kalau suatu
    * saat server mengirim catatan mentah.</p>
    *
    * <p>Kosong \u2192 View GONE, bukan teks kosong: kartu tanpa catatan harus setinggi sebelum fitur ini
    * ada, kalau tidak seluruh daftar jadi lebih renggang tanpa alasan.</p>
    */
   /**
    * Kartu order PERANGKAT LAIN: bila perangkat ini sudah minta persetujuan ambil alih (antrean
    * pemilik wajib menyetujui, lihat {@link ClaimRequests}), tombol Ambil dikunci (⏳, redup) ±1 jam
    * dan baris status kecil tampil di bawah kartu. Dipakai ulang Tab 2 (OtherDevicesAdapter),
    * "Antrean Lain" terpandu (OtherQueueRowAdapter) dan OtherDeviceQueueActivity.
    *
    * @param iconOnly true untuk tombol ikon 📥 kartu ringkas (teks jadi ⏳); false untuk tombol berteks
    * @return true bila tombol Ambil sedang dikunci
    */
   static boolean bindClaimRequest(TextView line, android.widget.Button btn, String trxUuid, boolean delivering, boolean iconOnly) {
      String text = trxUuid == null || trxUuid.isEmpty() ? null : ClaimRequests.cardLine(trxUuid);
      boolean blocked = trxUuid != null && !trxUuid.isEmpty() && ClaimRequests.blocks(trxUuid);
      if (line != null) {
         line.setText(text != null ? text : "");
         line.setVisibility(text != null ? View.VISIBLE : View.GONE);
      }
      if (btn != null) {
         // ViewHolder didaur ulang → selalu setel ulang keduanya, bukan hanya saat terkunci.
         btn.setEnabled(!blocked);
         if (blocked) {
            btn.setText(iconOnly ? "⏳" : "⏳ Menunggu Persetujuan");
            btn.setAlpha(0.45F);
         } else if (!iconOnly) {
            btn.setAlpha(1.0F);
         } else {
            btn.setAlpha(delivering ? 0.5F : 1.0F);
         }
      }
      return blocked;
   }

   static boolean bindClaimRequest(TextView line, android.widget.Button btn, String trxUuid, boolean delivering) {
      return bindClaimRequest(line, btn, trxUuid, delivering, true);
   }

   /** Badge "❗ Gagal Kirim Nx" di kartu antrean (null-safe: layout lama / holder adapter lain tanpa view-nya). */
   static void bindFailedBadge(TextView tv, Transaction t) {
      if (tv == null) return;
      String label = t == null ? null : t.failedBadge();
      tv.setText(label != null ? label : "");
      tv.setVisibility(label != null ? View.VISIBLE : View.GONE);
   }

   static void bindOrderNote(TextView tv, String rawCatatan) {
      if (tv != null) {
         String note = ReceiptActivity.customerNote(rawCatatan);
         if (note.isEmpty()) {
            tv.setVisibility(View.GONE);
            tv.setOnClickListener(null);
            tv.setClickable(false);
         } else {
            tv.setText("\ud83d\udcdd " + note);
            tv.setVisibility(View.VISIBLE);
            // Kartu memotong catatan panjang ("\u2026") \u2014 ketuk untuk membaca seluruhnya, per poin.
            tv.setOnClickListener((v) -> showOrderNoteDialog(v.getContext(), rawCatatan));
         }
      }
   }

   /**
    * Label lokasi kartu antrean. Desa/kecamatan pelanggan hanya milik KOORDINAT UTAMA-nya (hasil
    * geocode server); lokasi lain (Kantor, Warung, …) tak punya data wilayah. Order yang dikirim ke
    * lokasi LAIN (tujuan berjarak > 100 m dari lokasi utama) karena itu menampilkan nama lokasi
    * tujuannya, bukan wilayah lokasi utama yang keliru. Jarak di kartu sudah dihitung dari tujuan.
    *
    * <p>Pelanggan dengan LEBIH DARI SATU lokasi: nama lokasi tujuan (delivery_dest_name, atau lokasi
    * utama bila kosong) selalu diawalkan sebelum wilayahnya — "Kediaman · Pandeyan, Kec. Ngemplak"
    * (tujuan = lokasi utama, wilayah dari server) atau "Kedai · Kartasura, Kec. Kartasura" (lokasi
    * lain, wilayah dari {@link DestAreaCache}; "Kedai" saja selama wilayahnya belum tiba / tak ada
    * datanya). Pelanggan satu lokasi: wilayah saja.</p>
    *
    * <p>Tujuan milik RESELLER ("Reseller: Kediaman", dipilih reseller dari link pemesanannya) SELALU
    * diberi label "Dikirim ke lokasi reseller: …" walau dekat lokasi utama afiliasi — nama di kartu
    * tetap si afiliasi, jadi tanpa label ini kurir mengetuk pintu rumah yang salah.</p>
    */
   static String areaLabel(Customer c, double destLat, double destLng, String destName, boolean pickup) {
      String dn = cleanLabel(destName);
      if (Transaction.isResellerDestName(dn)) {
         return Transaction.resellerDestLabel(dn);
      }
      boolean destGeo = destLat != 0.0 || destLng != 0.0;
      String area = pointArea(c, destLat, destLng);
      boolean primaryGeo = c != null && (c.getLatitude() != 0.0 || c.getLongitude() != 0.0);
      boolean elsewhere = destGeo && (!primaryGeo
            || haversineKm(c.getLatitude(), c.getLongitude(), destLat, destLng) > 0.1);
      // Pelanggan MULTI-LOKASI: nama lokasi tujuan (Kediaman/Kedai/…) diawalkan supaya kurir tahu
      // pintu MANA yang dituju, lalu wilayah lokasi ITU: milik server untuk lokasi UTAMA, dari
      // DestAreaCache untuk lokasi lain — tak pernah wilayah utama yang keliru untuk "Kedai".
      List<Customer.Location> locs = c != null ? c.getLocations() : null;
      if (locationCount(locs) > 1) {
         Customer.Location primary = c.getPrimaryLocation();
         String primaryName = primary != null ? cleanLabel(primary.name) : "";
         String locName = dn;
         if (locName.isEmpty()) {
            if (destGeo) {
               // Order lama tanpa nama tujuan: cocokkan koordinatnya ke salah satu lokasi (<= 100 m).
               for (Customer.Location l : locs) {
                  if (l != null && (l.lat != 0.0 || l.lng != 0.0)
                        && haversineKm(l.lat, l.lng, destLat, destLng) <= 0.1) {
                     locName = cleanLabel(l.name);
                     break;
                  }
               }
            } else {
               locName = primaryName;   // tanpa tujuan = diantar ke lokasi utama
            }
         }
         if (!locName.isEmpty()) {
            boolean atPrimary = destGeo ? !elsewhere : locName.equalsIgnoreCase(primaryName);
            String where = atPrimary ? area : "";
            if (where.isEmpty()) {
               // Lokasi LAIN (atau utama yang belum di-geocode server): wilayahnya dari
               // DestAreaCache — titik tujuan order, atau titik lokasi bernama itu bila order tak
               // membawa koordinat. Belum diketahui → nama lokasi saja dulu; kartu di-bind ulang
               // begitu wilayahnya tiba.
               double aLat = destGeo ? destLat : 0.0;
               double aLng = destGeo ? destLng : 0.0;
               if (!destGeo) {
                  Customer.Location byName = atPrimary ? primary : null;
                  if (byName == null) {
                     for (Customer.Location l : locs) {
                        if (l != null && locName.equalsIgnoreCase(cleanLabel(l.name))) {
                           byName = l;
                           break;
                        }
                     }
                  }
                  if (byName != null) {
                     aLat = byName.lat;
                     aLng = byName.lng;
                  }
               }
               String cached = DestAreaCache.lookup(aLat, aLng);
               if (cached != null) where = cached;
            }
            return where.isEmpty() ? locName : locName + " · " + where;
         }
      }
      if (elsewhere) {
         return PickupLocationLogic.destPrefix(pickup) + (dn.isEmpty() ? "lokasi lain" : dn);
      }
      return area;
   }

   /**
    * Wilayah TITIK TUJUAN untuk label "Kirim Ke: … (wilayah)". admin_area pelanggan hanya milik
    * lokasi UTAMA — dulu dipakai untuk semua tujuan, sehingga order ke "Cabang Gagaksipat" tertulis
    * "(Klodran)". Tujuan di lokasi utama (≤ 100 m) → admin_area; lokasi lain → DestAreaCache; belum
    * diketahui → "" (tanpa wilayah lebih baik daripada wilayah yang salah).
    */
   static String destAreaFor(Customer c, double lat, double lng) {
      if (c == null) return "";
      String area = pointArea(c, lat, lng);
      boolean primaryGeo = c.getLatitude() != 0.0 || c.getLongitude() != 0.0;
      if (lat == 0.0 && lng == 0.0) return area;
      if (primaryGeo && haversineKm(c.getLatitude(), c.getLongitude(), lat, lng) <= 0.1) return area;
      String cached = DestAreaCache.lookup(lat, lng);
      return cached != null ? cleanLabel(cached) : "";
   }

   static String areaLabel(Customer c, Transaction t) {
      return areaLabel(c, t.getDeliveryDestLat(), t.getDeliveryDestLng(), t.getDeliveryDestName(),
            DeliveryPlanner.isPickupOnly(t));
   }

   /**
    * Wilayah menurut KOORDINAT titik itu (0,0 = titik utama pelanggan). Desa/kecamatan tersimpan hanya
    * diisi sekali dan tak ikut berubah saat koordinat digeser, jadi hanya dipakai selama wilayah titik
    * belum diketahui.
    */
   static String pointArea(Customer c, double lat, double lng) {
      String stored = c != null ? cleanLabel(c.getAdminArea()) : "";
      double pLat = lat;
      double pLng = lng;
      if (pLat == 0.0 && pLng == 0.0 && c != null) {
         pLat = c.getLatitude();
         pLng = c.getLongitude();
      }
      String cached = cleanLabel(DestAreaCache.lookup(pLat, pLng));
      return cached.isEmpty() ? stored : cached;
   }

   /** Jumlah lokasi bernama pelanggan (entri null diabaikan). */
   private static int locationCount(List<Customer.Location> locs) {
      if (locs == null) return 0;
      int n = 0;
      for (Customer.Location l : locs) {
         if (l != null) n++;
      }
      return n;
   }

   /** Trim + literal "null" (jebakan org.json optString) → "". */
   private static String cleanLabel(String s) {
      if (s == null) return "";
      String v = s.trim();
      return "null".equalsIgnoreCase(v) ? "" : v;
   }

   /**
    * Wilayah ("Desa, Kec. X") titik lokasi NON-utama pelanggan multi-lokasi. Server hanya menyimpan
    * desa/kecamatan untuk KOORDINAT UTAMA (GeocodeCustomers) dan Customer.Location tak punya field
    * wilayah, jadi tanpa ini order ke "Kedai" hanya bisa berlabel "Kedai". HP bertanya ke
    * GET /api/geocode/reverse (App\Support\ReverseGeocode di server — sumber & format yang sama
    * dengan desa/kecamatan pelanggan) SEKALI per titik lalu menyimpannya permanen di
    * SharedPreferences. Kunci = koordinat dibulatkan 4 desimal (~11 m): lokasi yang digeser memicu
    * tanya ulang dengan sendirinya.
    *
    * <p>{@link #lookup} tak pernah memblok UI: belum diketahui → null + diantre di SATU thread latar
    * (jeda >= 1,1 dtk antar panggilan — hormat batas 1 req/dtk Nominatim di server). Begitu wilayah
    * baru tiba, listener terdaftar (layar antrean yang sedang tampil) dipanggil di main thread untuk
    * bind ulang kartunya. Gagal jaringan / belum terdaftar → coba lagi paling cepat 5 menit kemudian;
    * "tak ada data wilayah" (404) diingat 7 hari.</p>
    */
   static final class DestAreaCache {
      private static final String PREFS = "dest_area_cache";
      private static final long NEG_TTL_MS = 7L * 24L * 3600_000L;
      private static final long RETRY_MS = 5L * 60_000L;
      private static final long GAP_MS = 1100L;
      private static final java.util.concurrent.ConcurrentHashMap<String, String> MEM =
            new java.util.concurrent.ConcurrentHashMap<>();
      private static final java.util.concurrent.ConcurrentHashMap<String, Long> FAILED_AT =
            new java.util.concurrent.ConcurrentHashMap<>();
      private static final java.util.Set<String> INFLIGHT =
            java.util.concurrent.ConcurrentHashMap.newKeySet();
      private static final java.util.concurrent.CopyOnWriteArraySet<Runnable> LISTENERS =
            new java.util.concurrent.CopyOnWriteArraySet<>();
      private static final java.util.concurrent.ExecutorService EXEC =
            java.util.concurrent.Executors.newSingleThreadExecutor();
      private static final Handler MAIN = new Handler(Looper.getMainLooper());
      private static final Runnable FIRE = () -> {
         for (Runnable r : LISTENERS) r.run();
      };
      private static volatile Context appCtx;
      /** Waktu panggilan server terakhir — hanya disentuh thread EXEC. */
      private static long lastCallAt;

      private DestAreaCache() { }

      /** Dipanggil onCreate layar antrean; memuat cache tersimpan ke memori di latar. */
      static void init(Context ctx) {
         if (appCtx != null || ctx == null) return;
         final Context app = ctx.getApplicationContext();
         appCtx = app;
         EXEC.execute(() -> {
            try {
               boolean any = false;
               for (java.util.Map.Entry<String, ?> e : prefs(app).getAll().entrySet()) {
                  Object v = e.getValue();
                  if (v instanceof String && ((String) v).startsWith("+")) {
                     String area = ((String) v).substring(1);
                     MEM.putIfAbsent(e.getKey(), area);
                     any |= !area.isEmpty();
                  }
               }
               if (any) fire();
            } catch (Exception ignored) {
            }
         });
      }

      static void addListener(Runnable r) {
         if (r != null) LISTENERS.add(r);
      }

      static void removeListener(Runnable r) {
         if (r != null) LISTENERS.remove(r);
      }

      /** Wilayah titik ini; "" = server tak punya data wilayahnya; null = belum diketahui (sedang
       *  / akan diambil di latar, listener dipanggil setibanya). */
      static String lookup(double lat, double lng) {
         if (lat == 0.0 && lng == 0.0) return "";
         final String k = String.format(Locale.US, "%.4f,%.4f", lat, lng);
         String v = MEM.get(k);
         if (v != null) return v;
         final Context ctx = appCtx;
         if (ctx == null) return null;
         Long failed = FAILED_AT.get(k);
         if (failed != null && System.currentTimeMillis() - failed < RETRY_MS) return null;
         if (INFLIGHT.add(k)) {
            try {
               EXEC.execute(() -> fetch(ctx, k, lat, lng));
            } catch (Exception e) {
               INFLIGHT.remove(k);
            }
         }
         return null;
      }

      private static android.content.SharedPreferences prefs(Context ctx) {
         return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
      }

      private static void fire() {
         MAIN.removeCallbacks(FIRE);
         MAIN.postDelayed(FIRE, 400L);
      }

      private static void fetch(Context ctx, String k, double lat, double lng) {
         boolean resolved = false;
         try {
            String known = MEM.get(k);   // init() bisa saja baru memuatnya
            if (known != null) {
               resolved = !known.isEmpty();
               return;
            }
            android.content.SharedPreferences sp = prefs(ctx);
            String stored = sp.getString(k, null);
            if (stored != null && stored.startsWith("+")) {
               String area = stored.substring(1);
               MEM.put(k, area);
               resolved = !area.isEmpty();
               return;
            }
            if (stored != null && stored.startsWith("-")) {
               long at = 0L;
               try {
                  at = Long.parseLong(stored.substring(1));
               } catch (NumberFormatException ignored) {
               }
               if (System.currentTimeMillis() - at < NEG_TTL_MS) {
                  MEM.put(k, "");
                  return;
               }
            }
            SyncSettings cfg = new SyncSettings(new SettingsDao(DatabaseHelper.getInstance(ctx)));
            okhttp3.HttpUrl base = cfg.isEnrolled()
                  ? okhttp3.HttpUrl.parse(cfg.getBaseUrl() + "/api/geocode/reverse") : null;
            if (base == null) {
               FAILED_AT.put(k, System.currentTimeMillis());
               return;
            }
            long wait = lastCallAt + GAP_MS - System.currentTimeMillis();
            if (wait > 0L) Thread.sleep(wait);
            lastCallAt = System.currentTimeMillis();
            okhttp3.Request req = new okhttp3.Request.Builder()
                  .url(base.newBuilder()
                        .addQueryParameter("lat", String.valueOf(lat))
                        .addQueryParameter("lng", String.valueOf(lng))
                        .build())
                  .header("Accept", "application/json")
                  .header("Authorization", "Bearer " + cfg.getToken())
                  .get()
                  .build();
            try (okhttp3.Response r = com.crowja.damiupos.sync.Http.SHARED.newCall(req).execute()) {
               if (r.code() == 404) {
                  // Titik tanpa data administratif (atau server lama tanpa rute ini): ingat 7 hari.
                  MEM.put(k, "");
                  sp.edit().putString(k, "-" + System.currentTimeMillis()).apply();
                  return;
               }
               if (!r.isSuccessful()) {
                  FAILED_AT.put(k, System.currentTimeMillis());
                  return;
               }
               String body = r.body() != null ? r.body().string() : "";
               JSONObject o = new JSONObject(body.isEmpty() ? "{}" : body);
               // Format = Customer.getAdminArea(): "Desa, Kec. X" (kecamatan sudah berprefiks dari server).
               String desa = cleanLabel(o.optString("desa", ""));
               String kec = cleanLabel(o.optString("kecamatan", ""));
               String area = desa.isEmpty() ? kec : (kec.isEmpty() ? desa : desa + ", " + kec);
               if (area.isEmpty()) area = cleanLabel(o.optString("formatted", ""));
               MEM.put(k, area);
               sp.edit().putString(k, "+" + area).apply();
               resolved = !area.isEmpty();
            }
         } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            FAILED_AT.put(k, System.currentTimeMillis());
         } catch (Exception e) {
            FAILED_AT.put(k, System.currentTimeMillis());
         } finally {
            INFLIGHT.remove(k);
            if (resolved) fire();
         }
      }
   }

   /**
    * Baris "📍" kartu antrean — diletakkan TEPAT DI BAWAH nama pelanggan, teks hitam pekat
    * (@color/text_strong): "📍 Kedai · Kartasura (1,2 km)", "📍 Kartasura (850 m)", atau
    * "📍 1,2 km" bila wilayah belum di-geocode. "" bila tak ada apa pun untuk ditampilkan.
    * Dipakai SEMUA kartu antrean (Antrian Saya, Perangkat Lain, Pesanan Terbuka, Antrean Lain
    * mode terpandu, OtherDeviceQueueActivity) supaya formatnya satu.
    */
   static String queueLocationLine(String place, String jarak) {
      String p = cleanLabel(place);
      String j = cleanLabel(jarak);
      if (p.isEmpty() && j.isEmpty()) return "";
      if (p.isEmpty()) return "📍 " + j;
      return "📍 " + p + (j.isEmpty() ? "" : " (" + j + ")");
   }

   /** Baris "📍" untuk order JSON server (tab Perangkat Lain dsb.): tujuan hanya dianggap bila
    *  dest_name terisi — tanpa itu koordinat baris = koordinat utama pelanggan versi server. */
   static String queueLocationLine(Customer c, JSONObject o, String jarak) {
      String dn = cleanLabel(o.optString("dest_name", ""));
      String place = dn.isEmpty()
            ? areaLabel(c, 0.0, 0.0, "", false)
            : areaLabel(c, o.optDouble("latitude", 0.0), o.optDouble("longitude", 0.0), dn, o.optBoolean("pickup_only", false));
      return queueLocationLine(place, jarak);
   }

   static void bindLocationLine(TextView tv, String text) {
      if (tv == null) return;
      if (text == null || text.isEmpty()) {
         tv.setVisibility(View.GONE);
      } else {
         tv.setText(text);
         tv.setVisibility(View.VISIBLE);
      }
   }

   /** " · 🧾 KODE-DDMMYYHHMM-XXXXX" untuk baris meta kartu antrean — ID transaksi yang sama dengan di
    *  struk pelanggan & dashboard. Kosong bila order tak punya nomor (bukan JUAL / baris lama). */
   /**
    * " · 🕐 Sen 20/09 08:15" — kapan pesanan ini ASLINYA dibuat (ordered_at: nilai server
    * created_at, atau waktu insert lokal sebelum tersinkron). Sengaja BUKAN tanggal, yang ikut
    * digeser ke jadwal lanjut saat pesanan ditunda. Cermin "🕐 Dipesan …" di kartu antrean web.
    */
   /** " · 💬 ZAKY" — akun WA tempat agen menerima pesanan (source_wa); kosong bila bukan order agen.
    *  Cermin "💬 Diterima via …" di kartu antrean web. */
   static String sourceWaSuffix(String sourceWa) {
      if (sourceWa == null) return "";
      String v = sourceWa.trim();
      return v.isEmpty() || "null".equals(v) ? "" : " · 💬 " + v;
   }

   static String orderedSuffix(Transaction t) {
      String v = t.getOrderedAt();
      if ((v == null || v.isEmpty()) && !Transaction.DELIVERY_TERTUNDA.equals(t.getDeliveryStatus())) {
         v = t.getTanggal();   // baris lama belum membawa ordered_at; tanggal belum pernah digeser
      }
      return orderedSuffix(v);
   }

   /** Versi mentah: menerima waktu lokal "yyyy-MM-dd HH:mm:ss…" ATAU ISO UTC "…T…Z" (JSON server). */
   static String orderedSuffix(String orderedAt) {
      if (orderedAt == null || orderedAt.length() < 19 || "null".equals(orderedAt)) return "";
      try {
         Date d;
         if (orderedAt.charAt(10) == 'T') {
            SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
            if (orderedAt.endsWith("Z")) iso.setTimeZone(TimeZone.getTimeZone("UTC"));
            d = iso.parse(orderedAt.substring(0, 19));
         } else {
            d = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(orderedAt.substring(0, 19));
         }
         return d == null ? "" : " · 🕐 " + new SimpleDateFormat("EEE dd/MM HH:mm", new Locale("id", "ID")).format(d);
      } catch (Exception e) {
         return "";
      }
   }

   static String receiptSuffix(String receiptNo) {
      if (receiptNo == null) return "";
      String r = receiptNo.trim();
      return r.isEmpty() || "null".equals(r) ? "" : " · 🧾 " + r;
   }

   /**
    * " · 🧺 Lokasi 1/2" untuk baris meta kartu antrean — order ini satu leg dari checkout
    * multi-lokasi (satu pesanan, beberapa lokasi tujuan, tiap lokasi dibayar di pintunya sendiri).
    * Cukup dari kolom baris INI: HP kurir sering hanya memegang leg ini. Nama lokasinya sudah ada di
    * baris 📍. Order biasa → "" (kartu persis seperti dulu).
    */
   static String checkoutLegSuffix(Transaction t) {
      if (t == null || !t.isCheckoutLeg()) return "";
      String b = CheckoutStrukText.legBadge(t.getCheckoutSeq(), t.getCheckoutSize());
      return b.isEmpty() ? "" : " · " + b;
   }

   /** Versi baris JSON server (tab Perangkat Lain / Antrean Lain): blok "checkout" {seq, size} dari
    *  Reports::shapeQueueRow, atau kolom datar checkout_seq/checkout_size. Server lama → "". */
   static String checkoutLegSuffix(JSONObject o) {
      if (o == null) return "";
      JSONObject co = o.optJSONObject("checkout");
      int seq = co != null ? co.optInt("seq", 0) : o.optInt("checkout_seq", 0);
      int size = co != null ? co.optInt("size", 0) : o.optInt("checkout_size", 0);
      String b = CheckoutStrukText.legBadge(seq, size);
      return b.isEmpty() ? "" : " · " + b;
   }

   /** Versi nilai mentah — baris server Antrean Tertunda yang sudah diurai util.TertundaRows. */
   static String checkoutLegSuffix(int seq, int size) {
      String b = CheckoutStrukText.legBadge(seq, size);
      return b.isEmpty() ? "" : " · " + b;
   }

   /** Pengingat penagihan leg checkout untuk popup Selesai / Detail Order ("" untuk order biasa).
    *  Leg HUTANG / sudah LUNAS diberi kalimat sendiri — tak ada yang ditagih untuk pesanan itu. */
   static String checkoutCollectHint(Transaction t) {
      if (t == null || !t.isCheckoutLeg()) return "";
      return CheckoutStrukText.collectHint(t.getCheckoutSeq(), t.getCheckoutSize(), t.getDeliveryDestName(),
            t.getPaymentMethod(), t.isMarkedLunas());
   }

   /** checkout_uuid leg ini untuk pengecualian hutang segar leg saudara; null untuk order biasa. */
   private static String legCheckoutUuid(Transaction t) {
      return t != null && t.isCheckoutLeg() ? t.getCheckoutUuid() : null;
   }

   /** Popup catatan pengiriman lengkap, satu poin per baris. */
   static void showOrderNoteDialog(android.content.Context ctx, String rawCatatan) {
      List<String> lines = orderNoteLines(rawCatatan);
      if (lines.isEmpty()) return;
      StringBuilder sb = new StringBuilder();
      for (String l : lines) {
         if (sb.length() > 0) sb.append("\n\n");
         sb.append("\u2022 ").append(l);
      }
      final String text = sb.toString();
      AlertDialog dlg = (new AlertDialog.Builder(ctx)).setTitle("\ud83d\udcdd Catatan Pengiriman").setMessage(text)
            .setPositiveButton("Tutup", (DialogInterface.OnClickListener) null)
            .setNeutralButton("Salin", (d, w) -> {
               android.content.ClipboardManager cm = (android.content.ClipboardManager) ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
               if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("Catatan", text));
               Toast.makeText(ctx, "Catatan disalin", Toast.LENGTH_SHORT).show();
            }).show();
      // Link di catatan (mis. lokasi Google Maps kiriman pelanggan) bisa langsung diketuk.
      com.crowja.damiupos.util.NoteLinks.apply((TextView) dlg.findViewById(android.R.id.message));
   }

   /**
    * Pecah catatan jadi poin. Sumber pemisah, berurutan:
    *  1. baris baru ASLI (dipertahankan {@link ReceiptActivity#customerNoteKeepLines}), " \u00b7 ", "; ", " | ";
    *  2. catatan FREZ AI Agent ditulis sambung tanpa pemisah ("\u2026oleh FREZ AI Agent KIRIM HARI INI, KAMIS
    *     \u2026 08:00 WIB HARUS KIRIM SEBELUM JAM 11 \u2026") \u2014 poin baru dimulai (a) sebelum deret \u22653 kata
    *     HURUF BESAR yang mengikuti kata berhuruf kecil (deret 2 kata seperti "FREZ AI" = nama, tak
    *     dipecah), dan (b) setelah "WIB/WITA/WIT" bila disusul kata HURUF BESAR.
    */
   static List<String> orderNoteLines(String rawCatatan) {
      List<String> out = new ArrayList<>();
      String s = ReceiptActivity.customerNoteKeepLines(rawCatatan);
      for (String chunk : s.split("\\r?\\n|\\s+\u00b7\\s+|\\s*;\\s+|\\s+\\|\\s+")) {
         String[] tok = chunk.trim().split("[ \\t]+");
         StringBuilder cur = new StringBuilder();
         for (int i = 0; i < tok.length; i++) {
            if (tok[i].isEmpty()) continue;
            boolean breakHere = false;
            if (i > 0 && cur.length() > 0) {
               boolean prevLower = !tok[i - 1].equals(tok[i - 1].toUpperCase(Locale.ROOT));
               boolean prevTz = tok[i - 1].replaceAll("[.,]+$", "").matches("(?i)WIB|WITA|WIT");
               if (prevTz && isCapsWord(tok[i])) {
                  breakHere = true;
               } else if (prevLower && isCapsWord(tok[i])) {
                  int run = 0;
                  for (int j = i; j < tok.length && run < 3; j++) {
                     if (isCapsWord(tok[j])) run++;
                     else if (!tok[j].matches("[\\d.,:/]+")) break;
                  }
                  breakHere = run >= 3;
               }
            }
            if (breakHere) {
               addNoteLine(out, cur.toString());
               cur.setLength(0);
            }
            if (cur.length() > 0) cur.append(' ');
            cur.append(tok[i]);
         }
         addNoteLine(out, cur.toString());
      }
      return out;
   }

   /** Kata HURUF BESAR "sungguhan" (\u22652 huruf, tanpa huruf kecil), tanda baca di ekor diabaikan. */
   private static boolean isCapsWord(String w) {
      String core = w.replaceAll("[^\\p{L}]", "");
      return core.length() >= 2 && core.equals(core.toUpperCase(Locale.ROOT));
   }

   private static void addNoteLine(List<String> out, String line) {
      String l = line.replaceAll("^[\\s\u00b7\\-\u2013\u2014,;:]+", "").replaceAll("[\\s\u00b7\\-\u2013\u2014,;:]+$", "").trim();
      if (!l.isEmpty()) out.add(l);
   }

   /** Badge "\u21a9 AMBIL SAJA" \u2014 order KEMBALI (galon kosong dijemput kurir, tak ada barang diantar),
    *  dipasang di kaki kartu antrian yang sama dengan {@link #bindOrderNote}, di KEEMPAT
    *  adapter yang memakai item_other_device_compact.xml. */
   static void bindPickupOnlyBadge(TextView tv, boolean pickupOnly) {
      bindPickupOnlyBadge(tv, pickupOnly, 0);
   }

   /** Sama, plus komisi per galon tugas ini (💰, dibayar ke yang menyelesaikan) bila > 0. */
   static void bindPickupOnlyBadge(TextView tv, boolean pickupOnly, double commissionPerGalon) {
      if (tv != null) {
         tv.setVisibility(pickupOnly ? View.VISIBLE : View.GONE);
         tv.setText(commissionPerGalon > 0
               ? "↩ AMBIL SAJA · 💰 " + com.crowja.damiupos.util.GalonCommission.rupiah(commissionPerGalon) + "/galon"
               : "↩ AMBIL SAJA");
      }
   }

   /**
    * Item order DIGABUNG per kapsul (label = slug produk): order promo menyimpan produk yang SAMA
    * sebagai dua baris (1 berbayar + 1 gratis), jadi tanpa ini kartu menampilkan "BIO ×1  BIO ×1"
    * alih-alih "BIO ×2". Urutan kemunculan pertama dipertahankan. Nilai = {qty, warna}.
    */
   private LinkedHashMap<String, int[]> mergedChipItems(List<TransactionItem> items) {
      LinkedHashMap<String, int[]> out = new LinkedHashMap<>();
      if (items == null) return out;
      for (TransactionItem it : items) {
         if (it == null || it.jumlah <= 0) continue;
         String label = this.chipLabel(it);
         int[] v = out.get(label);
         if (v == null) out.put(label, new int[]{it.jumlah, this.chipColor(it)});
         else v[0] += it.jumlah;
      }
      return out;
   }

   /**
    * Versi {@link #mergedChipItems} untuk label teks server ("Nama 1×, Nama 1×" — antrean perangkat
    * lain / Preview). Nilai = {qty (-1 = tanpa angka), warna}; label tanpa angka tak digabung.
    */
   private LinkedHashMap<String, int[]> mergedCsvChips(String itemsCsv) {
      LinkedHashMap<String, int[]> out = new LinkedHashMap<>();
      String[] parts = itemsCsv != null && !itemsCsv.trim().isEmpty() && !"null".equals(itemsCsv) ? itemsCsv.split(",\\s*") : new String[0];
      for (String part : parts) {
         String raw = part.trim();
         if (raw.isEmpty()) continue;
         Matcher m = ITEM_LABEL_PATTERN.matcher(raw);
         boolean hasQty = m.matches();
         String name = hasQty ? m.group(1).trim() : raw;
         int qty = hasQty ? Integer.parseInt(m.group(2)) : -1;
         Product p = (Product)this.productByName.get(normProductName(name));
         String slug = p != null ? p.getSlug() : null;
         String label = slug != null && !slug.trim().isEmpty() ? slug.trim() : (name.length() <= 10 ? name : name.substring(0, 10).trim() + "…");
         int bg = -6511697;
         if (p != null && p.getColor() != null && !p.getColor().trim().isEmpty()) {
            try {
               bg = Color.parseColor(p.getColor().trim());
            } catch (IllegalArgumentException ignored) {
               bg = TransactionAdapter.paletteColor(name);
            }
         } else if (p == null) {
            bg = TransactionAdapter.paletteColor(name);
         }
         int[] v = hasQty ? out.get(label) : null;
         if (v != null && v[0] >= 0) v[0] += qty;
         else out.put(hasQty ? label : label + "\u0000" + out.size(), new int[]{qty, bg});
      }
      return out;
   }

   /** Label tampilan kapsul dari entri {@link #mergedCsvChips} (buang penanda unik label tanpa angka). */
   private static String csvChipText(Map.Entry<String, int[]> e) {
      String k = e.getKey();
      int z = k.indexOf('\u0000');
      String label = z >= 0 ? k.substring(0, z) : k;
      return e.getValue()[0] >= 0 ? label + " ×" + e.getValue()[0] : label;
   }

   // ------------------------------------------------------------------ 🚰 jenis galon di kapsul slug

   /** Jenis galon order DIASUMSIKAN (sumber "default": pelanggan tak menjawab) → tag bergaris tepi + "?". */
   private static boolean galonAssumed(String source) {
      return GalonTypeUi.SOURCE_DEFAULT.equals(source);
   }

   /**
    * Kapsul produk dipecah/ditandai per JENIS GALON ({@link GalonTypeUi}): baris {label, jenis ("" = tak
    * diketahui / ambil-saja), qty (-1 = tanpa angka), warna}. CAMPUR ber-rincian → satu baris per (produk,
    * jenis); tanpa rincian → jenis CAMPUR. Satu sumber untuk kartu 3 tab, baris rit/trip, total muatan, Preview.
    */
   private List<Object[]> typedRows(LinkedHashMap<String, int[]> merged, boolean csv, String type, Object spec, boolean pickup) {
      List<Object[]> out = new ArrayList<>();
      boolean typed = !pickup && GalonTypeUi.known(type);
      Map<String, LinkedHashMap<String, Integer>> bySlug = typed && GalonTypeUi.CAMPUR.equals(type)
            ? GalonTypeUi.specBySlug(spec) : new java.util.HashMap<>();
      for (Map.Entry<String, int[]> e : merged.entrySet()) {
         String key = e.getKey();
         int z = csv ? key.indexOf('\u0000') : -1;
         String label = z >= 0 ? key.substring(0, z) : key;
         int qty = e.getValue()[0];
         int bg = e.getValue()[1];
         if (isBottleChip(label)) {
            out.add(new Object[]{label, "", qty, bg});   // 🍶 botol: bukan air, tanpa jenis galon
            continue;
         }
         LinkedHashMap<String, Integer> rows = bySlug.get(label.trim().toUpperCase(Locale.US));
         if (rows != null && !rows.isEmpty()) {
            for (Map.Entry<String, Integer> r : rows.entrySet()) out.add(new Object[]{label, r.getKey(), r.getValue(), bg});
         } else {
            out.add(new Object[]{label, typed ? type : "", qty, bg});
         }
      }
      return out;
   }

   private List<Object[]> typedRows(Transaction t) {
      return this.typedRows(this.mergedChipItems(t.getItems()), false, t.getGalonType(), t.getGalonSpec(),
            DeliveryPlanner.isPickupOnly(t));
   }

   private List<Object[]> typedRows(JSONObject o) {
      return this.typedRows(this.mergedCsvChips(o.optString("items", "")), true, strJson(o, "galon_type"),
            o.opt("galon_spec"), o.optBoolean("pickup_only", false));
   }

   /** Teks kapsul satu baris {@link #typedRows}: "MIN ×2" + tag jenis. */
   private static CharSequence typedChipText(Object[] r, boolean assumed) {
      String label = (String) r[0];
      String type = (String) r[1];
      int qty = (Integer) r[2];
      String base = qty >= 0 ? label + " ×" + qty : label;
      return type.isEmpty() ? base : GalonTypeUi.tagged(base, type, assumed, chipTextColor((Integer) r[3]));
   }

   /** Kunci total muatan per (slug, jenis) — {@link #typedTotalText} memecahnya lagi. */
   private static String typedKey(String label, String type) {
      return type == null || type.isEmpty() ? label : label + '\u0001' + type;
   }

   private static CharSequence typedTotalText(String key, int qty, int bg) {
      int z = key.indexOf('\u0001');
      String base = (z >= 0 ? key.substring(0, z) : key) + " ×" + qty;
      return z >= 0 ? GalonTypeUi.tagged(base, key.substring(z + 1), false, chipTextColor(bg)) : base;
   }

   private static String typedTotalPlain(String key, int qty) {
      int z = key.indexOf('\u0001');
      String base = (z >= 0 ? key.substring(0, z) : key) + " ×" + qty;
      return z >= 0 ? base + " " + GalonTypeUi.label(key.substring(z + 1)) : base;
   }

   private void bindOtherDeviceChips(LinearLayout box, String itemsCsv, JSONObject json) {
      this.bindOtherDeviceChips(box, itemsCsv, json, true);
      this.appendTripChip(box, json != null ? json.optString("uuid", "") : null);
   }

   private void bindOtherDeviceChips(LinearLayout box, String itemsCsv) {
      this.bindOtherDeviceChips(box, itemsCsv, null, false);
   }

   /** Kapsul produk kartu perangkat lain — ber-tag jenis galon bila {@code json} (baris server) ada. */
   private void bindOtherDeviceChips(LinearLayout box, String itemsCsv, JSONObject json, boolean typed) {
      int shown = 0;
      List<Object[]> rows = typed && json != null
            ? this.typedRows(this.mergedCsvChips(itemsCsv), true, strJson(json, "galon_type"), json.opt("galon_spec"),
                  json.optBoolean("pickup_only", false))
            : this.typedRows(this.mergedCsvChips(itemsCsv), true, null, null, true);
      boolean assumed = json != null && galonAssumed(strJson(json, "galon_type_source"));

      for (Object[] r : rows) {
         int bg = (Integer) r[3];
         TextView chip = this.chipAt(box, shown);
         chip.setText(typedChipText(r, assumed));
         // Kapsul ber-tag jenis tak boleh di-ellipsis: ellipsis + span pil membuat tag menimpa angka qty.
         chip.setEllipsize(chip.getText() instanceof android.text.Spanned ? null : TruncateAt.END);
         chip.setTextColor(chipTextColor(bg));
         ((GradientDrawable)chip.getBackground()).setColor(bg);
         chip.setVisibility(0);
         ++shown;
      }

      for(int i = shown; i < box.getChildCount(); ++i) {
         box.getChildAt(i).setVisibility(8);
      }

      box.setVisibility(shown > 0 ? 0 : 8);
   }

   /** Isi menu kartu perangkat lain; dipakai tab Perangkat Lain dan layar antrean perangkat. */
   static void fillOtherDeviceMenu(android.view.Menu m, JSONObject q, @Nullable String rcLabel) {
      m.add(0, 1, 0, "👤 Detail Pelanggan");
      m.add(0, 2, 1, "🕒 Jadwalkan Ulang");
      if (OrderChatEntry.available(q.optBoolean("chat_session", false), null,
            q.optBoolean("pickup_only", false), strJson(q, "customer_uuid"))) {
         m.add(0, 3, 2, "💬 Chat Pesanan");
      }
      if (q.optBoolean("complained", false)) m.add(0, 7, 2, "😠 Lihat Chat Komplain");
      if (rcLabel != null) m.add(0, 8, 0, rcLabel);
      m.add(0, 4, 3, "📤 Kirim ke Perangkat Lain");
      if (!q.optBoolean("pickup_only", false)) {
         m.add(0, 5, 4, "🚰 Jenis Galon");
         m.add(0, 6, 5, "✏️ Ubah Item");
      }
   }

   static String otherDeviceCompleteLabel(android.content.Context ctx, JSONObject q) {
      DatabaseHelper db = DatabaseHelper.getInstance(ctx);
      SettingsDao settings = new SettingsDao(db);
      SyncSettings cfg = new SyncSettings(settings);
      long uid = settings.getCurrentUserId();
      User u = uid > 0L ? new UserDao(db).getById(uid) : null;
      String uuid = q.optString("uuid", "");
      boolean hasUuid = !uuid.isEmpty() && !"null".equals(uuid);
      return RemoteCompleteLogic.menuLabel(RemoteCompleteLogic.offer(cfg.isEnrolled(), cfg.isDeliveryDevice(), u != null && u.isViewer(), hasUuid,
            q.optBoolean("in_progress", false), hasUuid && ClaimRequests.blocks(uuid)));
   }

   private boolean runOtherMenuAction(int action, JSONObject q) {
      switch (action) {
         case 7:
            this.openComplaintChatUuid(q.optString("uuid", ""), q.optString("name", ""));
            return true;
         case 1:
            this.openOtherDeviceCustomerDetail(q);
            return true;
         case 2:
            this.showPostponeSchedulePickerOther(q);
            return true;
         case 3:
            this.openOrderChatUuid(q.optString("uuid", ""), q.optString("name", ""));
            return true;
         case 4:
            this.showForwardOtherPicker(q);
            return true;
         case 5:
            this.showGalonTypeDialog(q);
            return true;
         case 6:
            this.showEditItemsDialog(q.optString("uuid", ""), safe(q.optString("name", "")), this.slugQtyOf(q),
                  hasFreeLines(q.optJSONArray("items_detail")));
            return true;
         case 8:
            this.onRemoteCompleteOther(q);
            return true;
         default:
            return false;
      }
   }

   private void showOtherDeviceMoreMenu(View anchor, JSONObject q) {
      PopupMenu menu = new PopupMenu(this, anchor);
      fillOtherDeviceMenu(menu.getMenu(), q, otherDeviceCompleteLabel(this, q));
      menu.setOnMenuItemClickListener((item) -> this.runOtherMenuAction(item.getItemId(), q));
      menu.show();
   }

   /** Aksi menu dari layar antrean perangkat: dijalankan di sini, pada tab Perangkat Lain. */
   static final String EXTRA_OTHER_ACTION = "other_action";
   static final String EXTRA_OTHER_ROW = "other_row";
   private int pendingOtherAction;
   private String pendingOtherRow;

   /** Pilihan massal dari layar "Antrian: <perangkat>" → dibuka di tab Perangkat Lain dengan mode-pilih terisi. */
   static final String EXTRA_OTHER_BULK = "other_bulk_uuids";
   private java.util.ArrayList<String> pendingOtherBulk;

   private void readOtherAction(@Nullable Intent intent) {
      if (intent != null && intent.hasExtra(EXTRA_OTHER_BULK)) {
         java.util.ArrayList<String> u = intent.getStringArrayListExtra(EXTRA_OTHER_BULK);
         if (u != null && !u.isEmpty()) this.pendingOtherBulk = u;
         intent.removeExtra(EXTRA_OTHER_BULK);
      }
      if (intent == null || intent.getIntExtra(EXTRA_OTHER_ACTION, 0) == 0) return;
      this.pendingOtherAction = intent.getIntExtra(EXTRA_OTHER_ACTION, 0);
      this.pendingOtherRow = intent.getStringExtra(EXTRA_OTHER_ROW);
      intent.removeExtra(EXTRA_OTHER_ACTION);
   }

   private void openPendingOtherAction() {
      if (this.pendingOtherBulk != null) {
         final java.util.ArrayList<String> uuids = this.pendingOtherBulk;
         this.pendingOtherBulk = null;
         if (this.tabs != null && this.tabs.getTabAt(1) != null) this.tabs.getTabAt(1).select();
         this.loadOtherDevices((ok) -> {
            if (this.isFinishing() || this.isDestroyed()) return;
            this.enterClaimSelect(false);
            this.claimSelectedOther.addAll(uuids);
            if (this.otherDevicesAdapter != null) this.otherDevicesAdapter.notifyDataSetChanged();
            this.updateClaimSelectUi(false);
            Toast.makeText(this, uuids.size() + " order terpilih — pakai ⋮ Aksi / Ambil Alih di bar atas daftar.", Toast.LENGTH_LONG).show();
         });
         return;
      }
      int action = this.pendingOtherAction;
      if (action == 0) return;
      this.pendingOtherAction = 0;
      try {
         if (this.tabs != null && this.tabs.getTabAt(1) != null) this.tabs.getTabAt(1).select();
         this.runOtherMenuAction(action, new JSONObject(this.pendingOtherRow));
      } catch (Exception ignored) {
      }
   }

   // ============ ✓ Selesai dari Perangkat Lain / Pesanan Terbuka (RemoteCompleteLogic) ============

   /** Cegah ketuk ganda selama klaim "✓ Selesai" berjalan. */
   private boolean remoteCompleteBusy = false;

   /** Gerbang aksi ✓ Selesai — sama dengan Ambil Alih, plus peran Viewer disembunyikan. */
   private RemoteCompleteLogic.Offer remoteCompleteOffer(String uuid, boolean inProgress, boolean checkApproval) {
      SyncSettings cfg = this.syncCfg();
      boolean hasUuid = uuid != null && !uuid.isEmpty() && !"null".equals(uuid);
      return RemoteCompleteLogic.offer(cfg.isEnrolled(), cfg.isDeliveryDevice(), this.currentUserIsViewer(), hasUuid,
            inProgress, checkApproval && hasUuid && ClaimRequests.blocks(uuid));
   }

   /** ✓ Selesai pada kartu Perangkat Lain: klaim (pemilik yang diharapkan = routed_uuid) → alur selesai biasa. */
   private void onRemoteCompleteOther(JSONObject q) {
      String uuid = q.optString("uuid", "");
      RemoteCompleteLogic.Offer o = this.remoteCompleteOffer(uuid, isBeingDelivered(q), true);
      if (o == RemoteCompleteLogic.Offer.DISABLED_IN_PROGRESS) {
         String dev = strJson(q, "device_group_label");
         Toast.makeText(this, "🚚 Sedang diantar" + (dev.isEmpty() ? "" : " oleh " + dev) + " — tidak bisa diselesaikan dari HP ini.", 1).show();
         return;
      }
      if (o == RemoteCompleteLogic.Offer.DISABLED_AWAITING_APPROVAL) {
         Toast.makeText(this, ClaimRequests.blockedToast(uuid), 1).show();
         return;
      }
      if (o != RemoteCompleteLogic.Offer.ENABLED) return;
      String msg = RemoteCompleteLogic.confirmMessage(q.optString("name", ""), strJson(q, "device_group_label"));
      String routed = strJson(q, "routed_uuid");
      this.showRemoteCompleteConfirm(msg, (dialog) -> this.runRemoteCompleteOther(dialog, uuid, routed));
   }

   /** ✓ Selesai pada kartu Pesanan Terbuka: klaim lewat claimOpenDispatch → alur ✓ Selesai yang sama. */
   private void onRemoteCompleteOpen(Transaction t) {
      if (this.remoteCompleteOffer(this.trxUuid(t), false, false) != RemoteCompleteLogic.Offer.ENABLED) return;
      String msg = RemoteCompleteLogic.confirmMessage(t.getCustomerName(), "Pesanan Terbuka");
      this.showRemoteCompleteConfirm(msg, (dialog) -> {
         this.remoteCompleteBusy = true;
         this.claimOpenDispatch(t, false, () -> {
            this.remoteCompleteBusy = false;
            try { dialog.dismiss(); } catch (Throwable ignored) {}
            // Sudah milik HP ini secara lokal (markClaimedLocally) → pintu masuk yang sama dengan panel ✅ Selesai.
            this.pendingCompleteTrxId = t.getId();
            this.openPendingComplete();
         }, () -> {
            this.remoteCompleteBusy = false;
            try { dialog.dismiss(); } catch (Throwable ignored) {}
         });
      });
   }

   private void showRemoteCompleteConfirm(String msg, java.util.function.Consumer<AlertDialog> onConfirm) {
      if (this.remoteCompleteBusy) {
         Toast.makeText(this, "Masih memproses order sebelumnya…", 0).show();
         return;
      }
      AlertDialog dialog = (new AlertDialog.Builder(this)).setTitle("✓ Tandai selesai?").setMessage(msg)
            .setPositiveButton("Ambil Alih & Selesai", (DialogInterface.OnClickListener)null)
            .setNegativeButton("Batal", (DialogInterface.OnClickListener)null).create();
      dialog.setOnShowListener((d) -> {
         Button pos = dialog.getButton(-1);
         pos.setOnClickListener((v) -> {
            if (this.remoteCompleteBusy) return;
            pos.setEnabled(false);
            pos.setText("Memproses…");
            dialog.setCancelable(false);
            Button neg = dialog.getButton(-2);
            if (neg != null) neg.setEnabled(false);
            onConfirm.accept(dialog);
         });
      });
      dialog.show();
   }

   private void runRemoteCompleteOther(AlertDialog dialog, String trxUuid, String routedUuid) {
      SyncSettings cfg = this.syncCfg();
      this.remoteCompleteBusy = true;
      (new Thread(() -> {
         boolean ok = false;
         boolean needsApproval = false;
         String errMsg = null;
         try {
            JSONObject body = new JSONObject();
            body.put("transaction_uuid", trxUuid);
            body.put("expected_device_uuid", routedUuid != null ? routedUuid : "");
            (new SyncApi(cfg)).claimDelivery(body);
            ok = true;
         } catch (SyncApi.SyncException se) {
            needsApproval = ClaimRequests.isNeedsApproval(se);
            try {
               errMsg = (new JSONObject(se.body)).optString("message", (String)null);
            } catch (Exception ignored) {
            }
            if (errMsg == null || errMsg.isEmpty()) {
               errMsg = TertundaRows.isStaleCode(se.code)
                     ? "Order ini sudah berubah (diambil/diselesaikan pihak lain) — daftar dimuat ulang."
                     : "Gagal mengambil alih (kode " + se.code + ").";
            }
         } catch (Exception e) {
            errMsg = "Gagal mengambil alih — periksa koneksi internet.";
         }
         final boolean okF = ok;
         final boolean approvalF = needsApproval;
         final String errF = errMsg;
         this.runOnUiThread(() -> {
            this.remoteCompleteBusy = false;
            if (this.isFinishing() || this.isDestroyed()) return;
            try { dialog.dismiss(); } catch (Throwable ignored) {}
            if (okF) {
               // Barisnya baru ada di HP ini setelah sinkron → titip uuid; absorbPendingRemoteComplete
               // (dari applyList) membuka alur ✓ Selesai biasa begitu barisnya masuk Antrian Saya.
               SettingsDao sdao = new SettingsDao(DatabaseHelper.getInstance(this));
               sdao.set(RemoteCompleteLogic.SETTINGS_KEY,
                     RemoteCompleteLogic.add(sdao.get(RemoteCompleteLogic.SETTINGS_KEY, ""), trxUuid, System.currentTimeMillis()));
               Toast.makeText(this, "Order diambil alih — dialog Selesai terbuka setelah tersinkron.", 1).show();
               if (this.tabs != null) this.tabs.selectTab(this.tabs.getTabAt(0));
               SyncScheduler.syncNow(this.getApplicationContext());
               this.loadData();
               this.loadOtherDevices();
            } else if (approvalF) {
               // Pemilik antrean wajib menyetujui — permintaan sudah terkirim (ClaimRequests); TIDAK diselesaikan.
               (new AlertDialog.Builder(this)).setTitle("⏳ Menunggu persetujuan")
                     .setMessage(errF + "\n\nHP pemilik antrean harus menyetujui pemindahan dulu. Permintaan sudah dikirim — order ini BELUM dicatat selesai.")
                     .setPositiveButton("OK", (DialogInterface.OnClickListener)null).show();
               if (this.otherDevicesAdapter != null) this.otherDevicesAdapter.notifyDataSetChanged();
            } else {
               Toast.makeText(this, errF, 1).show();
               this.loadOtherDevices();
               this.loadData();
            }
         });
      })).start();
   }

   /** Dipanggil applyList: order titipan ✓ Selesai yang kini ada di Antrian Saya → alur ✓ Selesai biasa. */
   private void absorbPendingRemoteComplete(List<Transaction> list) {
      SettingsDao sdao = new SettingsDao(DatabaseHelper.getInstance(this));
      String raw = sdao.get(RemoteCompleteLogic.SETTINGS_KEY, "");
      if (raw == null || raw.isEmpty()) return;
      long now = System.currentTimeMillis();
      RemoteCompleteLogic.Pending p = RemoteCompleteLogic.parse(raw, now);
      if (!p.expired.isEmpty()) {
         Toast.makeText(this, "Order yang diambil alih belum masuk Antrian Saya — selesaikan dari sana setelah tersinkron.", 1).show();
      }
      Map<String, Long> idByUuid = new HashMap<>();
      if (!p.alive.isEmpty()) {
         for (Transaction t : list) {
            if (t == null) continue;
            String u = this.trxUuid(t);
            if (u != null && p.alive.containsKey(u)) idByUuid.put(u, t.getId());
         }
      }
      List<String> arrived = RemoteCompleteLogic.arrived(p, idByUuid.keySet());
      java.util.Set<String> drop = new java.util.HashSet<>();
      // Satu per satu: dibuka hanya saat layar bebas (tak ada dialog lain). Sisanya menunggu sampai
      // dialog penyelesaian ini tertutup → onWindowFocusChanged → tryRemoteCompleteNext.
      if (!arrived.isEmpty() && this.remoteCompleteScreenFree()) {
         String u = arrived.get(0);
         drop.add(u);
         this.pendingCompleteTrxId = idByUuid.get(u);
         this.findViewById(android.R.id.content).post(this::openPendingComplete);
      }
      String next = RemoteCompleteLogic.remove(raw, drop, now);
      java.util.Set<String> waiting = new java.util.LinkedHashSet<>(arrived);
      waiting.removeAll(drop);
      if (!waiting.isEmpty()) next = RemoteCompleteLogic.touch(next, waiting, now);
      if (!next.equals(raw)) sdao.set(RemoteCompleteLogic.SETTINGS_KEY, next);
   }

   private boolean remoteCompleteScreenFree() {
      return RemoteCompleteLogic.canOpenNext(
            this.getLifecycle().getCurrentState().isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED),
            this.hasWindowFocus(), this.pendingCompleteTrxId > 0L, this.remoteCompleteBusy,
            this.wizardAdvancePending, this.dataGateTrxId > 0L || this.directPickupTrxId > 0L || PickupDutyGate.busy());
   }

   /** Layar kembali bebas (dialog tertutup) → buka dialog Selesai titipan berikutnya, dari Antrean Saya
    *  UTUH (adapter.data — kotak cari/saring hanya memengaruhi yang dirender). Pola tryWizardAdvance. */
   private void tryRemoteCompleteNext() {
      this.tick.postDelayed(() -> {
         if (this.isFinishing() || this.isDestroyed() || this.adapter == null || !this.remoteCompleteScreenFree()) return;
         this.absorbPendingRemoteComplete(new ArrayList<>(this.adapter.data));
      }, 1200L);
   }

   /** Cadangan findQueueTrx: baris Antrean Saya langsung dari DB (bukan daftar yang sedang tampil). */
   @Nullable
   private Transaction findOwnQueueTrxFromDb(long trxId) {
      for (Transaction t : this.dao.getDeliveryQueue()) {
         if (t != null && t.getId() == trxId && !t.isOpenDispatch()) return t;
      }
      return null;
   }

   /** Jumlah per slug produk (KAPITAL) dari baris server (item_slugs). */
   private Map<String, Integer> slugQtyOf(JSONObject q) {
      Map<String, Integer> m = new HashMap<>();
      JSONArray arr = q.optJSONArray("item_slugs");
      for (int i = 0; arr != null && i < arr.length(); i++) {
         JSONObject it = arr.optJSONObject(i);
         if (it == null) continue;
         m.merge(it.optString("slug", "").trim().toUpperCase(Locale.US), (int) Math.round(it.optDouble("qty", 0)), Integer::sum);
      }
      return m;
   }

   /** Jumlah per slug produk (KAPITAL) dari baris lokal. */
   private Map<String, Integer> slugQtyOf(Transaction t) {
      Map<String, Integer> m = new HashMap<>();
      if (t.getItems() != null) {
         for (TransactionItem it : t.getItems()) {
            // 🍶 Botol galon bukan slug produk air.
            if (it != null && it.jumlah > 0 && !it.isBottle()) m.merge(this.chipLabel(it).trim().toUpperCase(Locale.US), it.jumlah, Integer::sum);
         }
      }
      return m;
   }

   /**
    * "✏️ Ubah Item" pesanan antrean perangkat lain / Pesanan Terbuka: jumlah per produk (prefill pesanan sekarang),
    * dikirim ke server (POST /api/transactions/{uuid}/items) yang menghitung harga & total lalu menyinkronkannya.
    */
   private void showEditItemsDialog(String uuid, String custName, Map<String, Integer> current, boolean freeLines) {
      if (freeLines) {
         editItemsBlocked(this, "baris gratis / hadiah");
         return;
      }
      showEditItemsDialog(this, uuid, custName, current, () -> {
         this.loadOtherDevices();
         this.loadData();
      });
   }

   /** Pesanan yang tak bisa diwakili dialog "Ubah Item" (server mengganti SEMUA baris dengan isian dialog ini). */
   static void editItemsBlocked(android.app.Activity act, String what) {
      (new AlertDialog.Builder(act)).setTitle("✏️ Ubah Item")
            .setMessage("Pesanan ini berisi " + what + ". Mengubahnya dari sini akan menghapus atau menagihkan baris itu. "
                  + "Ubah lewat ✏️ Ubah Pesanan di HP pemegangnya, atau lewat Dashboard.")
            .setPositiveButton("Mengerti", (DialogInterface.OnClickListener) null).show();
   }

   /** Ada baris Rp0 (bonus/hadiah, bukan botol) di rincian server {name, qty, price}? */
   static boolean hasFreeLines(JSONArray lines) {
      for (int i = 0; lines != null && i < lines.length(); i++) {
         JSONObject l = lines.optJSONObject(i);
         if (l != null && l.optDouble("qty", 0) > 0 && l.optDouble("price", 0) <= 0
               && !TransactionItem.isBottleName(l.optString("name", ""))) return true;
      }
      return false;
   }

   private static boolean hasFreeLines(Transaction t) {
      if (t.getItems() != null) {
         for (TransactionItem it : t.getItems()) {
            if (it != null && it.jumlah > 0 && it.hargaPerGalon <= 0 && !it.isBottle()) return true;
         }
      }
      return false;
   }

   /** Versi statis — dipakai juga Detail Transaksi di Detail Pelanggan (pesanan yang tak ada di HP ini). */
   static void showEditItemsDialog(android.app.Activity act, String uuid, String custName, Map<String, Integer> current,
         Runnable onSaved) {
      if (uuid == null || uuid.isEmpty()) {
         Toast.makeText(act, "Pesanan belum tersinkron — coba lagi sebentar.", Toast.LENGTH_SHORT).show();
         return;
      }
      List<Product> products = new ProductDao(DatabaseHelper.getInstance(act)).getAll();
      int pad = dp(act, 20f);
      LinearLayout box = new LinearLayout(act);
      box.setOrientation(LinearLayout.VERTICAL);
      box.setPadding(pad, dp(act, 8f), pad, 0);
      TextView hint = new TextView(act);
      hint.setText("Jumlah galon per produk (0 = hapus). Harga & total dihitung server sesuai harga pelanggan/lokasi.");
      hint.setTextSize(12f);
      box.addView(hint);
      LinkedHashMap<String, EditText> inputs = new LinkedHashMap<>();
      java.util.Set<String> seen = new java.util.HashSet<>();
      for (Product pr : products) {
         String pu = pr.getUuid();
         if (pu == null || pu.isEmpty() || !seen.add(pu)) continue;
         String slug = pr.getSlug() != null && !pr.getSlug().trim().isEmpty() ? pr.getSlug().trim() : safe(pr.getName());
         LinearLayout row = new LinearLayout(act);
         row.setOrientation(LinearLayout.HORIZONTAL);
         row.setGravity(android.view.Gravity.CENTER_VERTICAL);
         TextView lbl = new TextView(act);
         lbl.setText(slug + " · " + safe(pr.getName()));
         lbl.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
         row.addView(lbl);
         EditText et = new EditText(act);
         et.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
         et.setMinEms(3);
         et.setSelectAllOnFocus(true);
         Integer cur = current.remove(slug.toUpperCase(Locale.US));
         et.setText(String.valueOf(cur != null ? cur : 0));
         row.addView(et);
         box.addView(row);
         inputs.put(pu, et);
      }
      StringBuilder unknown = new StringBuilder();
      for (Map.Entry<String, Integer> e : current.entrySet()) {
         if (e.getValue() != null && e.getValue() > 0) {
            unknown.append(unknown.length() > 0 ? ", " : "").append(e.getKey()).append(" ×").append(e.getValue());
         }
      }
      if (unknown.length() > 0) {
         editItemsBlocked(act, "produk yang tidak ada di katalog HP ini (" + unknown + ")");
         return;
      }
      ScrollView sv = new ScrollView(act);
      sv.addView(box);
      AlertDialog dlg = (new AlertDialog.Builder(act)).setTitle("✏️ Ubah Item — " + custName).setView(sv)
            .setPositiveButton("Simpan", (DialogInterface.OnClickListener) null)
            .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).create();
      dlg.setOnShowListener(di -> dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
         JSONArray items = new JSONArray();
         try {
            for (Map.Entry<String, EditText> e : inputs.entrySet()) {
               String s2 = e.getValue().getText().toString().trim();
               int n = s2.isEmpty() ? 0 : Integer.parseInt(s2);
               if (n > 0) items.put(new JSONObject().put("product_uuid", e.getKey()).put("qty", n));
            }
         } catch (Exception ex) {
            Toast.makeText(act, "Isian tidak valid.", Toast.LENGTH_SHORT).show();
            return;
         }
         if (items.length() == 0) {
            Toast.makeText(act, "Minimal satu produk.", Toast.LENGTH_SHORT).show();
            return;
         }
         dlg.dismiss();
         SyncSettings cfg = new SyncSettings(new SettingsDao(DatabaseHelper.getInstance(act)));
         new Thread(() -> {
            String m;
            boolean ok = false;
            try {
               m = new SyncApi(cfg).updateOrderItems(uuid, new JSONObject().put("items", items)).optString("message", "Tersimpan.");
               ok = true;
            } catch (SyncApi.SyncException se) {
               String sm = se.serverMessage();
               m = sm != null && !sm.isEmpty() ? sm : "Gagal menyimpan (kode " + se.code + ").";
            } catch (Exception ex) {
               m = "Gagal menyimpan — periksa koneksi internet.";
            }
            final String fm = m;
            final boolean fok = ok;
            act.runOnUiThread(() -> {
               if (act.isFinishing() || act.isDestroyed()) return;
               Toast.makeText(act, fm, Toast.LENGTH_LONG).show();
               if (fok) {
                  SyncScheduler.syncNow(act.getApplicationContext());
                  if (onSaved != null) onSaved.run();
               }
            });
         }).start();
      }));
      dlg.show();
   }

   private static int dp(android.content.Context c, float v) {
      return Math.round(v * c.getResources().getDisplayMetrics().density);
   }

   /** Pemegang order di baris tab Perangkat Lain (routed_uuid, jatuh ke device_group_uuid). */
   private static String otherHolderUuid(JSONObject q) {
      String h = q.optString("routed_uuid", "");
      if (h.isEmpty() || "null".equals(h)) h = q.optString("device_group_uuid", "");
      return "null".equals(h) ? "" : h;
   }

   /** "📤 Kirim ke Perangkat Lain" dari tab Perangkat Lain: teruskan order yang DIPEGANG HP lain ke HP
    *  ketiga. Server (/api/delivery/route + from_device_uuid) menolak bila pemegangnya sudah berubah
    *  atau order sedang diantar dalam rit. */
   private void showForwardOtherPicker(JSONObject q) {
      SyncSettings cfg = this.syncCfg();
      String myUuid = cfg.getDeviceUuid();
      String holder = otherHolderUuid(q);
      List<String[]> others = new ArrayList<>();
      try {
         JSONArray arr = new JSONArray(cfg.getDeviceRoster());
         for (int i = 0; i < arr.length(); ++i) {
            JSONObject d = arr.optJSONObject(i);
            if (d == null) continue;
            String uuid = d.optString("uuid", "");
            if (!uuid.isEmpty() && !uuid.equals(myUuid) && !uuid.equals(holder)) others.add(new String[]{uuid, d.optString("name", "Perangkat")});
         }
      } catch (Exception ignored) {
      }
      if (others.isEmpty()) {
         Toast.makeText(this, "Belum ada perangkat delivery lain di roster. Coba sinkron dulu.", 1).show();
         return;
      }
      String[] names = new String[others.size()];
      for (int i = 0; i < others.size(); ++i) names[i] = others.get(i)[1];
      String cust = q.optString("name", "");
      (new AlertDialog.Builder(this)).setTitle("Kirim \"" + cust + "\" ke perangkat mana?")
            .setItems(names, (dx, which) -> {
               String[] tg = others.get(which);
               (new AlertDialog.Builder(this)).setTitle("Kirim ke \"" + tg[1] + "\"?")
                     .setMessage("Order \"" + cust + "\" dipindahkan ke antrian \"" + tg[1] + "\". Perangkat pemegang sekarang akan kehilangan order ini.")
                     .setPositiveButton("Kirim", (d2, w2) -> this.forwardOtherOrder(q, holder, tg[0], tg[1]))
                     .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).show();
            })
            .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).show();
   }

   private void forwardOtherOrder(JSONObject q, String holder, String targetUuid, String targetName) {
      SyncSettings cfg = this.syncCfg();
      String trxUuid = q.optString("uuid", "");
      if (trxUuid.isEmpty()) {
         Toast.makeText(this, "Order ini belum punya identitas server. Coba muat ulang.", 1).show();
         return;
      }
      (new Thread(() -> {
         String msg;
         try {
            JSONObject body = new JSONObject();
            body.put("transaction_uuid", trxUuid);
            body.put("target_device_uuid", targetUuid);
            body.put("from_device_uuid", holder);
            JSONObject r = (new SyncApi(cfg)).routeDelivery(body);
            msg = r.optString("message", "Order dikirim ke perangkat " + targetName + ".");
         } catch (SyncApi.SyncException se) {
            msg = extractRouteErrorMessage(se.body);
            if (msg == null) msg = "Gagal mengirim (kode " + se.code + ").";
         } catch (Exception e) {
            msg = "Gagal mengirim — periksa koneksi internet.";
         }
         final String m = msg;
         this.runOnUiThread(() -> {
            if (this.isFinishing() || this.isDestroyed()) return;
            Toast.makeText(this, m, 1).show();
            SyncScheduler.syncNow(this.getApplicationContext());
            this.loadData();
         });
      })).start();
   }

   /** "\ud83d\udc64 Detail Pelanggan" di menu \u22ee kartu Antrean Perangkat Lain \u2014 pelanggan tersinkron
    *  branch-wide (lihat CustomerDao), jadi customer_uuid order itu SELALU punya salinan lokal
    *  di perangkat ini untuk dibuka lewat CustomerDetailActivity yang sudah ada. */
   private void openOtherDeviceCustomerDetail(JSONObject q) {
      String custUuid = q.optString("customer_uuid", "");
      Customer c = !custUuid.isEmpty() && !custUuid.equals("null") ? this.customerDao.getBySyncUuid(custUuid) : null;
      if (c == null) {
         Toast.makeText(this, "Data pelanggan tidak ditemukan di perangkat ini.", Toast.LENGTH_SHORT).show();
         return;
      }
      this.startActivity((new Intent(this, CustomerDetailActivity.class)).putExtra("customer_id", c.getId()));
   }

   private void updateOtherEmptyState() {
      if (this.tvOtherDevicesEmpty != null && this.rvOtherDevices != null && this.otherDevicesAdapter != null) {
         boolean empty = this.otherDevicesAdapter.getItemCount() == 0;
         this.tvOtherDevicesEmpty.setText(this.searchOtherQuery.isEmpty() ? "Tidak ada antrian di perangkat lain" : "Tidak ditemukan");
         this.tvOtherDevicesEmpty.setVisibility(empty ? 0 : 8);
         this.rvOtherDevices.setVisibility(empty ? 8 : 0);
      }
   }

   private static String queuedAgoOtherDevices(String queuedAt) {
      if (queuedAt != null && queuedAt.length() >= 19) {
         try {
            long ms = com.crowja.damiupos.util.Ts.millis(queuedAt);   // tahan ISO-UTC & waktu lokal
            if (ms == Long.MAX_VALUE) {
               return "";
            } else {
               long m = Math.max(0L, System.currentTimeMillis() - ms) / 60000L;
               long h = m / 60L;
               return h > 0L ? "⏱ " + h + " jam " + m % 60L + " mnt lalu" : "⏱ " + m + " mnt lalu";
            }
         } catch (Exception var6) {
            return "";
         }
      } else {
         return "";
      }
   }

   private static double haversineKmOtherDevices(double lat1, double lng1, double lat2, double lng2) {
      double dLat = Math.toRadians(lat2 - lat1);
      double dLng = Math.toRadians(lng2 - lng1);
      double a = Math.sin(dLat / (double)2.0F) * Math.sin(dLat / (double)2.0F) + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLng / (double)2.0F) * Math.sin(dLng / (double)2.0F);
      return (double)12742.0F * Math.atan2(Math.sqrt(a), Math.sqrt((double)1.0F - a));
   }

   /** Order perangkat lain yang SEDANG diantar kurirnya (▶ Jalankan, kunci server {@code in_progress})
    *  — tak boleh diambil alih. Server menolaknya juga (DeliveryClaimController), ini supaya HP tak
    *  menawarkan tombolnya sama sekali. */
   /** Tujuan kurir saat ini untuk kartu order yang sedang diantar; "" bila HP-nya belum melaporkan. */
   static String headingSuffix(JSONObject q) {
      if (q == null) return "";
      if (q.optBoolean("heading_here", false)) return " · 🧭 sedang menuju ke sini";
      String name = strJson(q, "device_heading_name");
      return name.isEmpty() ? "" : " · 🧭 sekarang menuju " + name;
   }

   private static boolean isBeingDelivered(JSONObject q) {
      return q != null && q.optBoolean("in_progress", false);
   }

   private void toastBeingDelivered(JSONObject q) {
      String dev = q.optString("device_group_label", "");
      String by = !dev.isEmpty() && !"null".equals(dev) ? " oleh " + dev : "";
      Toast.makeText(this, "🚚 Sedang diantar" + by + " — tidak bisa diambil alih.", Toast.LENGTH_LONG).show();
   }

   /** Kartu 🚚 sedang diantar masuk pilihan Perangkat Lain: hanya untuk 📢 Broadcast WA Masalah. */
   private void toastDeliveringBroadcastOnly(JSONObject q) {
      String dev = q.optString("device_group_label", "");
      String by = !dev.isEmpty() && !"null".equals(dev) ? " oleh " + dev : "";
      Toast.makeText(this, "🚚 Sedang diantar" + by + " — hanya ikut 📢 Broadcast WA, tidak ikut Ambil Alih/Lepas/Alihkan.",
            Toast.LENGTH_SHORT).show();
   }

   /** Admin (multi-user) \u2014 boleh merebut order yang sedang diantar kurir lain. */
   private void refreshForceStaff() {
      SyncApi.forceStaffUuid = this.isAdminUser() ? com.crowja.damiupos.sync.LocationReporter.currentStaffUuid(this) : null;
   }

   private boolean isAdminUser() {
      try {
         SettingsDao sd = new SettingsDao(DatabaseHelper.getInstance(this));
         long uid = sd.getCurrentUserId();
         if (!sd.isMultiUserEnabled() || uid <= 0) return false;
         com.crowja.damiupos.model.User u = new com.crowja.damiupos.db.UserDao(DatabaseHelper.getInstance(this)).getById(uid);
         return u != null && u.isAdmin();
      } catch (Throwable t) {
         return false;
      }
   }

   private void confirmTakeOverOtherDevices(JSONObject q) {
      final boolean force = isBeingDelivered(q);
      if (force && !this.isAdminUser()) {
         this.toastBeingDelivered(q);
         return;
      }
      String uuid = q.optString("uuid", "");
      if (ClaimRequests.blocks(uuid)) {
         // Sudah minta persetujuan pemilik antrean (≤1 jam lalu) — jangan kirim ulang.
         Toast.makeText(this, ClaimRequests.blockedToast(uuid), Toast.LENGTH_LONG).show();
         return;
      }
      String name = q.optString("name", "Pelanggan");
      String fromDevice = q.optString("device_group_label", "");
      StringBuilder msg = new StringBuilder();
      msg.append("Order \"").append(name).append("\" akan DIPINDAHKAN dari perangkat ").append(!fromDevice.isEmpty() && !fromDevice.equals("null") ? "\"" + fromDevice + "\"" : "lain").append(" ke perangkat Anda.\n\n");
      if (force) {
         msg.append("⛔ Order ini SEDANG DIANTAR. Sebagai Admin Anda tetap bisa mengambilnya \u2014 perangkat asal akan diberi notifikasi \"JANGAN DIANTAR\" dan order keluar dari rit-nya.\n\nKetuk \"Ambil Alih\" dua kali untuk memastikan.");
      } else {
         msg.append("Perangkat asal akan diberi tahu bahwa order ini dipindahkan.\n\nKetuk \"Ambil Alih\" dua kali untuk memastikan.");
      }
      AlertDialog dialog = (new AlertDialog.Builder(this)).setIcon(17301543).setTitle("⚠️ Ambil Alih Pengiriman?").setCancelable(false).setMessage(msg.toString()).setPositiveButton("Ambil Alih", (DialogInterface.OnClickListener)null).setNegativeButton("Batal", (DialogInterface.OnClickListener)null).create();
      dialog.setOnShowListener((d) -> {
         Button pos = dialog.getButton(-1);
         int[] clicks = new int[]{0};
         pos.setOnClickListener((v) -> {
            if (++clicks[0] < 2) {
               pos.setText("Ketuk sekali lagi");
            } else {
               pos.setEnabled(false);
               pos.setText("Memindahkan…");
               dialog.setCancelable(false);
               Button neg = dialog.getButton(-2);
               if (neg != null) {
                  neg.setEnabled(false);
               }

               this.takeOverOtherDevices(dialog, pos, neg, uuid, name, strJson(q, "routed_uuid"), force);
            }
         });
      });
      dialog.show();
   }

   private void takeOverOtherDevices(AlertDialog dialog, Button pos, Button neg, String trxUuid, String custName, String routedUuid, boolean force) {
      SyncSettings cfg = this.syncCfg();
      if (!cfg.isEnrolled()) {
         Toast.makeText(this, "Perangkat belum terhubung ke server.", 1).show();
         dialog.dismiss();
      } else if (trxUuid != null && !trxUuid.isEmpty()) {
         (new Thread(() -> {
            String okMsg = null;
            String errMsg = null;
            boolean needsApproval = false;

            try {
               JSONObject body = new JSONObject();
               body.put("transaction_uuid", trxUuid);
               body.put("expected_device_uuid", routedUuid != null ? routedUuid : "");
               JSONObject r = force
                     ? (new SyncApi(cfg)).claimDeliveryForce(body, com.crowja.damiupos.sync.LocationReporter.currentStaffUuid(this))
                     : (new SyncApi(cfg)).claimDelivery(body);
               okMsg = r.optString("message", "Order diambil alih ke perangkat ini.");
            } catch (SyncApi.SyncException var12) {
               SyncApi.SyncException se = var12;
               needsApproval = ClaimRequests.isNeedsApproval(se);

               try {
                  errMsg = (new JSONObject(se.body)).optString("message", (String)null);
               } catch (Exception var11) {
               }

               if (errMsg == null) {
                  errMsg = "Gagal mengambil alih (kode " + var12.code + ").";
               }
            } catch (Exception var13) {
               errMsg = "Gagal mengambil alih — periksa koneksi internet.";
            }

            final String okMsgF = okMsg;
            final String errMsgF = errMsg;
            final boolean needsApprovalF = needsApproval;
            this.runOnUiThread(() -> {
               if (!this.isFinishing() && !this.isDestroyed()) {
                  if (okMsgF != null) {
                     Toast.makeText(this, okMsgF, 1).show();
                     dialog.dismiss();
                     SyncScheduler.syncNow(this.getApplicationContext());
                     if (this.activeTab == 1) {
                        this.loadOtherDevices();
                     }
                  } else if (needsApprovalF) {
                     // Pemilik antrean wajib menyetujui — permintaan sudah terkirim (ClaimRequests
                     // mencatatnya), kartu order ini kini ⏳ terkunci. Pesan server apa adanya.
                     Toast.makeText(this, errMsgF, 1).show();
                     dialog.dismiss();
                     if (this.otherDevicesAdapter != null) this.otherDevicesAdapter.notifyDataSetChanged();
                  } else {
                     Toast.makeText(this, errMsgF, 1).show();
                     pos.setEnabled(true);
                     pos.setText("Ambil Alih");
                     dialog.setCancelable(true);
                     if (neg != null) {
                        neg.setEnabled(true);
                     }

                     if (this.activeTab == 1) {
                        this.loadOtherDevices();
                     }
                  }

               }
            });
         })).start();
      } else {
         Toast.makeText(this, "Order ini belum punya identitas server. Coba muat ulang.", 1).show();
         dialog.dismiss();
      }
   }

   /**
    * Ringkasan order antrean PERANGKAT LAIN dari JSONObject ringkas server (bukan Transaction lokal
    * - beda dari {@link #orderDetailText}) - dipakai dialog "Detail Order" berdiri sendiri DAN
    * kartu "Detail Transaksi" di panel Preview gabungan ({@link #showOtherDevicePreview}), supaya
    * keduanya tak bisa saling menyimpang.
    */
   private String otherDeviceOrderDetailText(JSONObject q) {
      StringBuilder sb = new StringBuilder();
      String phone = q.optString("phone", "");
      if (!phone.isEmpty() && !phone.equals("null")) {
         sb.append("\ud83d\udcde ").append(phone).append('\n');
      }

      String dev = q.optString("device_group_label", "");
      if (!dev.isEmpty() && !dev.equals("null")) {
         sb.append("\ud83d\udcf1 Perangkat asal: ").append(dev).append('\n');
      }

      boolean pickupOnly = q.optBoolean("pickup_only", false);
      String destName = q.optString("dest_name", "");
      String address = q.optString("address", "");
      if (!destName.isEmpty() && !destName.equals("null")) {
         sb.append(pickupOnly ? "\ud83e\udea3 Ambil di: " : "\ud83d\udccd Kirim ke: ").append(destName).append('\n');
      } else if (!address.isEmpty() && !address.equals("null")) {
         sb.append("\ud83d\udccd ").append(address).append('\n');
      }

      if (sb.length() > 0) {
         sb.append('\n');
      }

      sb.append(q.optInt("galon", 0)).append(" galon \u00b7 Rp ").append(String.format(Locale.US, "%,.0f", q.optDouble("total", (double)0.0F)).replace(',', '.')).append('\n');
      String items = q.optString("items", "");
      if (!items.isEmpty() && !items.equals("null")) {
         sb.append(items).append('\n');
      }

      if (q.optBoolean("order_priority", false)) {
         String why = q.optString("order_priority_reason", "");
         sb.append("\n\u26a1 PRIORITAS").append(!why.isEmpty() && !why.equals("null") ? ": " + why : "").append('\n');
      }

      String ago = queuedAgoOtherDevices(q.optString("queued_at", (String)null));
      if (!ago.isEmpty()) {
         sb.append('\n').append(ago);
      }
      return sb.toString();
   }

   private void showOtherDeviceOrderDetail(JSONObject q) {
      String name = q.optString("name", "Pelanggan");
      boolean delivering = isBeingDelivered(q);
      String text = this.otherDeviceOrderDetailText(q);
      // Permintaan persetujuan ambil alih yang masih berjalan → statusnya di atas detail, tanpa tombol Ambil.
      String claimLine = ClaimRequests.cardLine(q.optString("uuid", ""));
      boolean awaiting = ClaimRequests.blocks(q.optString("uuid", ""));
      if (claimLine != null) text = claimLine + "\n\n" + text;
      AlertDialog.Builder b = (new AlertDialog.Builder(this)).setTitle("Detail Order \u2014 " + name)
            .setMessage(delivering ? (this.isAdminUser() ? "\ud83d\ude9a SEDANG DIANTAR \u2014 Admin tetap bisa mengambil alih.\n\n" : "\ud83d\ude9a SEDANG DIANTAR \u2014 tidak bisa diambil alih.\n\n") + text : text)
            .setNeutralButton("\ud83d\udd0d Preview", (d, w) -> this.showOtherDevicePreview(q))
            .setNegativeButton("Kembali", (DialogInterface.OnClickListener)null);
      TextView jurnal = com.crowja.damiupos.util.OrderJournal.link(this, q.optString("uuid", ""));
      if (jurnal != null) {
         LinearLayout jbox = new LinearLayout(this);
         jbox.setPadding(this.dp(24f), 0, this.dp(24f), 0);
         jbox.addView(jurnal);
         b.setView(jbox);
      }
      if ((!delivering || this.isAdminUser()) && !awaiting) {
         b.setPositiveButton("\ud83d\udce5 Ambil Alih", (d, w) -> this.confirmTakeOverOtherDevices(q));
      }
      b.show();
   }

   private void showOtherDevicePreview(JSONObject q) {
      SyncSettings cfg = this.syncCfg();
      if (!cfg.isEnrolled()) {
         Toast.makeText(this, "Perangkat belum terhubung ke server.", 0).show();
      } else {
         ProgressDialog progress = ProgressDialog.show(this, (CharSequence)null, "Memuat peta\u2026", true, false);
         (new Thread(() -> {
            JSONObject data = null;

            try {
               data = (new SyncApi(cfg)).deliveryMap();
            } catch (Exception var6) {
            }

            final JSONObject dataF = data;
            this.runOnUiThread(() -> {
               if (!this.isFinishing() && !this.isDestroyed()) {
                  progress.dismiss();
                  if (dataF == null) {
                     Toast.makeText(this, "Gagal memuat peta \u2014 periksa koneksi internet.", 1).show();
                  } else {
                     this.buildOtherDevicePreview(dataF, q);
                  }
               }
            });
         })).start();
      }
   }

   /**
    * Menyusun {@link PreviewData} dari data "peta antrean perangkat lain" (posisi tujuan +
    * posisi kurir pemegang order) DAN dari JSONObject ringkas order (foto lokasi + detail
    * transaksi) - dua sumber sekaligus karena satu-satunya endpoint peta tak membawa foto/detail,
    * dan JSON antrean ringkas tak membawa koordinat perangkat pemegangnya.
    */
   private void buildOtherDevicePreview(JSONObject mapData, JSONObject q) {
      String uuid = q.optString("uuid", "");
      String devUuid = q.optString("device_group_uuid", "");
      JSONArray queue = mapData.optJSONArray("queue");
      JSONArray positions = mapData.optJSONArray("positions");
      double destLat = (double)0.0F;
      double destLng = (double)0.0F;
      String destName = q.optString("name", "Tujuan Order");
      boolean hasDest = false;
      if (queue != null) {
         for(int i = 0; i < queue.length(); ++i) {
            JSONObject p = queue.optJSONObject(i);
            if (p != null && uuid.equals(p.optString("uuid", ""))) {
               destLat = p.optDouble("lat", (double)0.0F);
               destLng = p.optDouble("lng", (double)0.0F);
               hasDest = destLat != (double)0.0F || destLng != (double)0.0F;
               break;
            }
         }
      }

      if (!hasDest) {
         destLat = q.optDouble("latitude", (double)0.0F);
         destLng = q.optDouble("longitude", (double)0.0F);
         hasDest = destLat != (double)0.0F || destLng != (double)0.0F;
      }

      double devLat = (double)0.0F;
      double devLng = (double)0.0F;
      String devName = q.optString("device_group_label", "Perangkat");
      String devVehicle = null, devColor = null;
      String devPinUuid = "";
      boolean hasDevPos = false;
      if (positions != null && !devUuid.isEmpty()) {
         for(int i = 0; i < positions.length(); ++i) {
            JSONObject p = positions.optJSONObject(i);
            if (p != null && devUuid.equals(p.optString("device_uuid", ""))) {
               devLat = p.optDouble("lat", (double)0.0F);
               devLng = p.optDouble("lng", (double)0.0F);
               hasDevPos = devLat != (double)0.0F || devLng != (double)0.0F;
               // Identitas kendaraan kurir itu — sama persis dengan pin posisi live-nya di peta lain
               // manapun (App\Support\DeviceIcon::vehicleFor, {@see LiveDeviceOverlay}).
               devVehicle = p.optString("vehicle", "");
               devColor = p.optString("color", "");
               devPinUuid = p.optString("device_uuid", "");
               break;
            }
         }
      }

      if (!hasDest && !hasDevPos) {
         Toast.makeText(this, "Belum ada data koordinat untuk order/perangkat ini.", 1).show();
         return;
      }

      String custUuid = q.optString("customer_uuid", "");
      Customer c = !custUuid.isEmpty() && !custUuid.equals("null") ? this.customerDao.getBySyncUuid(custUuid) : null;
      String destLocName = strJson(q, "dest_name");
      String adminArea = hasDest ? destAreaFor(c, destLat, destLng) : pointArea(c, 0.0, 0.0);
      String areaSuffix = !adminArea.isEmpty() ? " (" + adminArea + ")" : "";
      String custAddress = c != null && c.getAddress() != null ? c.getAddress().trim() : "";
      // Tujuan RESELLER: label khusus & TANPA foto rumah afiliasi sebagai cadangan — cermin
      // showQueuePreview di antrean sendiri.
      boolean resellerDest = Transaction.isResellerDestName(destLocName);
      String address = resellerDest ? "🤝 " + Transaction.resellerDestLabel(destLocName)
            : !destLocName.trim().isEmpty() ? (q.optBoolean("pickup_only", false) ? PickupLocationLogic.destPrefix(true) : "Kirim Ke: ") + destLocName.trim() + areaSuffix : (!custAddress.isEmpty() ? custAddress + areaSuffix : "");
      Customer photoFallback = resellerDest ? null : c;

      // Foto lokasi: nama lokasi cocok persis (kalau ada) menang atas foto default pelanggan -
      // cermin showQueuePreview di antrean sendiri.
      String destPhotoUrl = null;
      Customer.Location destMatch = null;
      if (c != null && !resellerDest && !destLocName.trim().isEmpty() && c.getLocations() != null) {
         for (Customer.Location l : c.getLocations()) {
            if (destLocName.trim().equalsIgnoreCase(safe(l.name))) {
               destMatch = l;
               if (l.photo != null && !l.photo.trim().isEmpty()) destPhotoUrl = l.photo.trim();
               break;
            }
         }
      }
      // Tujuan = lokasi LAIN (bukan lokasi utama) → foto rumah pelanggan itu foto lokasi utama, BUKAN
      // tujuan ini. Jangan dipakai sebagai cadangan (dulu "Stand minum ZzZ" menampilkan foto kedai utama).
      if (destPhotoUrl == null && c != null && !destLocName.trim().isEmpty() && !isPrimaryLocation(c, destMatch, destLocName)) {
         photoFallback = null;
      }

      PreviewData d = new PreviewData();
      d.title = safe(q.optString("name", "Pelanggan"));
      d.hasDev = hasDevPos;
      d.devLat = devLat;
      d.devLng = devLng;
      d.devName = devName;
      d.devVehicle = devVehicle;
      d.devColor = devColor;
      d.devUuid = devPinUuid;
      // Pesanan Terbuka (belum ditugaskan) -> tak ada gunanya menyorot devUuid (kalau toh ada
      // posisi tersisa di peta, itu cuma perangkat terakhir yang PERNAH memegangnya) -> kedipkan
      // posisi saya sendiri, bukan pin konteks.
      d.blinkAssigned = !q.optBoolean("open_dispatch", false);
      d.hasDest = hasDest;
      d.destLat = destLat;
      d.destLng = destLng;
      d.destName = destName;
      d.address = address;
      d.detailChips = this.buildOtherDeviceDetailChips(q);
      d.detailExtra = this.otherDevicePreviewExtra(q);
      d.photoLocalPath = destPhotoUrl == null && photoFallback != null ? photoFallback.getPhotoPath() : null;
      d.photoUrl = destPhotoUrl != null ? destPhotoUrl : (photoFallback != null ? photoFallback.getPhotoUrl() : null);
      this.showPreviewDialog(d);
   }

   /**
    * Badge "Detail Transaksi" untuk antrean PERANGKAT LAIN — dari {@code items} yang server sudah
    * rakit jadi teks ringkas ("Nama Qty×", App\Support\Reports::orderItemsLabel), bukan
    * TransactionItem penuh (transaksi device-isolated di lapisan sync, HP ini tak memegang
    * barisnya). Slug+warna tetap dicoba lewat {@code productByName} lokal (cocok by NAMA — cukup
    * untuk mayoritas produk, meski nama panjang bisa terpotong oleh Str::limit di server).
    *
    * <p>Tanpa "Kembali"/metode bayar: {@code q} memang tak membawa keduanya (lihat
    * {@link #otherDeviceOrderDetailText} — tak pernah ada baris itu di sana juga).</p>
    */
   private List<Chip> buildOtherDeviceDetailChips(JSONObject q) {
      List<Chip> chips = new ArrayList<>();
      boolean assumed = galonAssumed(strJson(q, "galon_type_source"));
      for (Object[] r : this.typedRows(q)) {
         chips.add(new Chip(typedChipText(r, assumed), (Integer) r[3]));
      }
      chips.add(new Chip("TOTAL " + this.rp(q.optDouble("total", (double) 0.0F)), 0xFF0369A1));
      return chips;
   }

   /** Sisa "Detail Order" antrean perangkat lain yang tak cocok jadi badge — prioritas + lama antre. */
   private String otherDevicePreviewExtra(JSONObject q) {
      StringBuilder sb = new StringBuilder();
      if (q.optBoolean("order_priority", false)) {
         String why = q.optString("order_priority_reason", "");
         sb.append("⚡ PRIORITAS").append(!why.isEmpty() && !why.equals("null") ? ": " + why : "");
      }
      String ago = queuedAgoOtherDevices(q.optString("queued_at", (String) null));
      if (!ago.isEmpty()) {
         if (sb.length() > 0) sb.append('\n');
         sb.append(ago);
      }
      return sb.length() > 0 ? sb.toString() : null;
   }

   /**
    * @param hasDev/devLat/devLng/devName/devVehicle/devColor pin KONTEKS opsional - kurir lain yang
    *        memegang order ini (antrean perangkat lain); kosong untuk antrean sendiri.
    * @param myVehicle/myColor identitas kendaraan PERANGKAT INI (App\Support\DeviceIcon, dicache dari
    *        /api/me) - dipakai pin "Posisi Anda" yang HANYA muncul lewat {@code updateMyPos(lat,lng)},
    *        dipanggil dari kompas setiap fix GPS baru datang (lihat pushMyPosToMap). Tanpa fix belum
    *        ada pin sama sekali - peta tak berbohong soal posisi yang belum benar-benar diketahui.
    */
   /**
    * @param blinkAssigned Pin yang KEDIP: perangkat yang DITUGASKAN (context/devVehicle) bila order
    *        ini punya penanggung jawab, atau posisi SAYA bila order ini Pesanan Terbuka (belum
    *        ada yang ditugaskan — tak masuk akal menyoroti perangkat yang tak ditugaskan). Hanya
    *        benar-benar berlaku bila hasDev juga true; tanpa pin konteks, posisi saya yang kedip
    *        apa pun nilai parameter ini (tak ada yang lain untuk disorot).
    */
   private static String buildMiniMapHtml(boolean hasDev, double devLat, double devLng, String devName, String devVehicle, String devColor, boolean hasDest, double destLat, double destLng, String destName, String myVehicle, String myColor, boolean blinkAssigned, JSONArray otherPending, boolean autoZoom) {
      double centerLat = hasDest ? destLat : devLat;
      double centerLng = hasDest ? destLng : devLng;
      boolean devBlinks = hasDev && blinkAssigned;
      String devVehicleSafe = devVehicle != null && !devVehicle.isEmpty() ? devVehicle : "\ud83c\udfcd\ufe0f";
      String devColorSafe = devColor != null && !devColor.isEmpty() ? devColor : "#F9A825";
      String myVehicleSafe = myVehicle != null && !myVehicle.isEmpty() ? myVehicle : "\ud83d\udef5";
      String myColorSafe = myColor != null && !myColor.isEmpty() ? myColor : "#0369A1";
      StringBuilder js = new StringBuilder();
      js.append("<!DOCTYPE html>\n<html><head>\n");
      js.append("<meta name='viewport' content='width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no'>\n");
      js.append("<link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css'/>\n");
      js.append("<script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script>\n");
      js.append("<style>html,body{margin:0;padding:0;height:100%;}#map{width:100%;height:100%;}\n");
      js.append(".pin{position:relative;width:26px;height:33px;}.pin svg{position:absolute;top:0;left:0;}\n");
      js.append(".pin .em{position:absolute;top:2px;left:0;width:26px;text-align:center;font-size:13px;line-height:18px;}\n");
      js.append(".pin.blink{animation:pinblink 1s infinite;}\n");
      js.append("@keyframes pinblink{0%,100%{opacity:1;transform:scale(1);}50%{opacity:.55;transform:scale(1.18);}}\n");
      // .vpin: pin KENDARAAN (lingkaran + emoji) - cermin gaya .ldevpin milik LiveDeviceOverlay,
      // supaya identitas perangkat terlihat SAMA di peta manapun di app ini.
      js.append(".vpin{width:28px;height:28px;border-radius:50%;display:flex;align-items:center;justify-content:center;font-size:15px;line-height:1;border:2px solid #fff;box-shadow:0 1px 4px rgba(0,0,0,.45);}\n");
      js.append(".vpin.blink{animation:pinblink 1s infinite;}\n");
      js.append("</style>\n</head><body>\n<div id='map'></div>\n<script>\n");
      js.append("function escHtml(s){return String(s==null?'':s).replace(/[&<>\"']/g,function(c){return {'&':'&amp;','<':'&lt;','>':'&gt;','\"':'&quot;',\"'\":'&#39;'}[c];});}\n");
      js.append("function pinIcon(color,emoji,blink){\n");
      js.append("  var svg='<svg width=\"26\" height=\"33\" viewBox=\"0 0 26 33\" xmlns=\"http://www.w3.org/2000/svg\">'+\n");
      js.append("    '<path d=\"M13 0C5.8 0 0 5.8 0 13c0 8.7 13 20 13 20s13-11.3 13-20C26 5.8 20.2 0 13 0z\" fill=\"'+color+'\"/>'+\n");
      js.append("    '<circle cx=\"13\" cy=\"12\" r=\"9\" fill=\"#fff\"/></svg>';\n");
      js.append("  return L.divIcon({className:'',html:'<div class=\"pin'+(blink?' blink':'')+'\">'+svg+'<div class=\"em\">'+emoji+'</div></div>',iconSize:[26,33],iconAnchor:[13,33],popupAnchor:[0,-30]});\n");
      js.append("}\n");
      js.append("function vehicleIcon(color,vehicle,blink){\n");
      js.append("  var html='<div class=\"vpin'+(blink?' blink':'')+'\" style=\"background:'+color+'\">'+vehicle+'</div>';\n");
      js.append("  return L.divIcon({className:'',html:html,iconSize:[28,28],iconAnchor:[14,14],popupAnchor:[0,-16]});\n");
      js.append("}\n");
      js.append("var map = L.map('map',{zoomControl:true}).setView([").append(centerLat).append(",").append(centerLng).append("], 14);\n");
      js.append("L.tileLayer('https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/{z}/{y}/{x}',{maxZoom:19,attribution:'Tiles &copy; Esri &mdash; Source: Esri, HERE, Garmin, USGS, NGA, NOAA'}).addTo(map);\n");
      // fixedPts: titik-titik TETAP (konteks + tujuan) - TIDAK termasuk posisi saya, yang
      // ditambahkan live oleh updateMyPos() supaya zoom ikut menyesuaikan tiap kali jaraknya berubah.
      js.append("var fixedPts=[];\n");
      if (hasDev) {
         js.append("L.marker([").append(devLat).append(",").append(devLng)
               .append("],{icon:vehicleIcon('").append(devColorSafe).append("','").append(devVehicleSafe).append("',").append(devBlinks).append(")})")
               .append(".addTo(map).bindPopup(escHtml('").append(escJs(devName)).append("'));\n");
         js.append("fixedPts.push([").append(devLat).append(",").append(devLng).append("]);\n");
      }
      if (hasDest) {
         js.append("L.marker([").append(destLat).append(",").append(destLng)
               .append("],{icon:pinIcon('#C62828','\ud83d\udccd',true)})")
               .append(".addTo(map).bindPopup(escHtml('").append(escJs(destName)).append("'));\n");
         js.append("fixedPts.push([").append(destLat).append(",").append(destLng).append("]);\n");
      }
      if (hasDev && hasDest) {
         js.append("L.polyline(fixedPts,{color:'").append(devColorSafe).append("',weight:3,opacity:.85,dashArray:'6,6'}).addTo(map);\n");
      }
      // Order LAIN yang masih menunggu (perangkat lain, belum dikerjakan) - pin 📦 kuning, TANPA
      // kedip, hanya untuk konteks sekeliling; ketuk memanggil GuidedMapBridge.showOtherDetail lewat
      // jembatan JS "Android" (lihat renderGuidedInline) supaya kurir bisa intip detailnya di tempat.
      js.append("var otherPending=").append(otherPending == null ? "[]" : otherPending.toString()).append(";\n");
      js.append("otherPending.forEach(function(p){\n");
      js.append("  if(!p.latitude&&!p.longitude) return;\n");
      js.append("  var m=L.marker([p.latitude,p.longitude],{icon:pinIcon('#F59E0B','📦',false)});\n");
      js.append("  m.on('click',function(){ if(window.Android&&Android.showOtherDetail){ Android.showOtherDetail(String(p.uuid||'')); } });\n");
      js.append("  m.addTo(map);\n");
      js.append("});\n");
      js.append("var myMarker=null;\n");
      js.append("function currentPts(){ var pts=fixedPts.slice(); if(myMarker) pts.push(myMarker.getLatLng()); return pts; }\n");
      js.append("function fit(){ map.invalidateSize();\n");
      js.append("  var pts=currentPts();\n");
      // fitBounds memilih zoom sendiri agar semua titik pas dalam bingkai - makin dekat jaraknya,
      // makin dekat zoom-nya, TANPA perlu logika zoom manual. Inilah "zoom otomatis berdasarkan
      // jarak" yang diminta: setiap kali posisi saya berubah, pts berubah, dan fit() dipanggil lagi.
      js.append("  if(pts.length>1){ map.fitBounds(pts,{padding:[36,36],maxZoom:16}); }\n");
      js.append("  else if(pts.length===1){ map.setView(pts[0],16); } }\n");
      // autoZoomEnabled: guided menawarkan tombol "Auto Zoom" (window.setAutoZoom) untuk mematikannya
      // sementara — begitu kurir sendiri men-drag/zoom peta, fit() otomatis DIAM 10 detik supaya
      // tak "merebut kembali" peta dari tangan kurir yang sedang menelusurinya sendiri.
      js.append("var autoZoomEnabled=").append(autoZoom).append(";\n");
      js.append("var lastUserInteract=0;\n");
      js.append("map.on('dragstart zoomstart',function(){ lastUserInteract=Date.now(); });\n");
      js.append("map.on('dragend zoomend',function(){ lastUserInteract=Date.now(); });\n");
      js.append("function maybeFit(){ if(autoZoomEnabled && Date.now()-lastUserInteract>=10000){ fit(); } }\n");
      js.append("window.setAutoZoom=function(on){ autoZoomEnabled=!!on; if(autoZoomEnabled){ lastUserInteract=0; } };\n");
      js.append("window.updateMyPos=function(lat,lng){\n");
      js.append("  var ll=[lat,lng];\n");
      js.append("  if(myMarker){ myMarker.setLatLng(ll); }\n");
      // Pin "Posisi Anda" kedip HANYA bila pin konteks (perangkat yang ditugaskan) TIDAK kedip —
      // satu pin kedip pada satu waktu, supaya mata langsung tertuju ke yang paling relevan:
      // perangkat yang ditugaskan bila ada, atau posisi saya sendiri bila order ini belum bertuan.
      js.append("  else { myMarker=L.marker(ll,{icon:vehicleIcon('").append(myColorSafe).append("','").append(myVehicleSafe).append("',").append(!devBlinks).append(")}).addTo(map).bindPopup('Posisi Anda'); }\n");
      js.append("  maybeFit();\n");
      js.append("};\n");
      js.append("window.addEventListener('load',function(){ fit(); setTimeout(fit,250); setTimeout(fit,800); });\n");
      js.append("setTimeout(fit,120);\n");
      js.append("setInterval(maybeFit,2000);\n");
      js.append("</script></body></html>");
      return js.toString();
   }

   private static String escJs(String s) {
      return s == null ? "" : s.replace("\\", "\\\\").replace("'", "\\'").replace("\n", " ");
   }

   private static boolean kindMatches(int kind, boolean pickupOnly) {
      return kind == KIND_ALL || (kind == KIND_JUAL ? !pickupOnly : pickupOnly);
   }

   /**
    * Baris checkbox "🛒 Penjualan saja" / "↩ Ambil galon saja" (saling eksklusif) — disisipkan tepat
    * setelah {@code anchor} (checkbox Komplain / kotak cari) di induknya. Antrean selama ini campur
    * antara order jual dan order ambil galon (KEMBALI).
    */
   private void addKindFilter(View anchor, java.util.function.IntConsumer onChange, java.util.Set<String> slugSel, Runnable onSlug) {
      this.addKindFilter(anchor, onChange);
      if (anchor == null || !(anchor.getParent() instanceof View)) return;
      // Baris filter kind sudah disisipkan sebagai HorizontalScrollView; baris badge produk tepat di bawahnya.
      View kindScroll = anchor.getParent() instanceof LinearLayout && anchor.getParent().getParent() instanceof android.widget.HorizontalScrollView
            ? (View) anchor.getParent().getParent() : null;
      android.view.ViewGroup parent;
      int at;
      if (kindScroll != null && kindScroll.getParent() instanceof android.view.ViewGroup) {
         parent = (android.view.ViewGroup) kindScroll.getParent();
         at = parent.indexOfChild(kindScroll) + 1;
      } else {
         parent = (android.view.ViewGroup) anchor.getParent();
         at = parent.indexOfChild(anchor) + 2;
      }
      android.widget.HorizontalScrollView sc = this.buildSlugChipRow(slugSel, onSlug, false, true);
      LinearLayout row = new LinearLayout(this);
      row.setOrientation(LinearLayout.HORIZONTAL);
      row.setGravity(android.view.Gravity.CENTER_VERTICAL);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
      lp.setMarginStart(this.dp(12f));
      row.setLayoutParams(lp);
      if (sc != null) row.addView(sc, new LinearLayout.LayoutParams(0, -2, 1f));
      // Dropdown centang "🧭 Wilayah" & "🗓 Wilayah" — kosong = semua (data dari /api/devices/queue-all).
      final java.util.Set<String> wil = new java.util.HashSet<>();
      final java.util.Set<String> trip = new java.util.HashSet<>();
      this.wilayahSel.put(slugSel, wil);
      this.tripSel.put(slugSel, trip);
      row.addView(this.tagDropdown("🧭 Wilayah", wil, true, onSlug));
      row.addView(this.tagDropdown("🗓 Wilayah", trip, false, onSlug));
      parent.addView(row, Math.min(at, parent.getChildCount()));
   }

   /** Pilihan filter wilayah/trip per tab (kunci = set slug tab itu). */
   private final java.util.Map<java.util.Set<String>, java.util.Set<String>> wilayahSel = new java.util.IdentityHashMap<>();
   private final java.util.Map<java.util.Set<String>, java.util.Set<String>> tripSel = new java.util.IdentityHashMap<>();
   /** uuid order → uuid perangkat pemilik wilayah ("" = tanpa wilayah); pilihan dropdown. */
   private final java.util.Map<String, String> orderWilayah = new java.util.concurrent.ConcurrentHashMap<>();
   private volatile List<String[]> wilayahOptions = new ArrayList<>();
   private volatile List<String> tripOptions = new ArrayList<>();
   private static final String TAG_NONE = "__none__";

   private TextView tagDropdown(String label, java.util.Set<String> sel, boolean wilayah, Runnable onChange) {
      TextView b = this.makeDetailBadge(label + " ▾", 0xFF475569);
      b.setTextSize(13f);
      b.setPadding(this.dp(10f), this.dp(5f), this.dp(10f), this.dp(5f));
      final Runnable paint = () -> {
         int col = sel.isEmpty() ? 0xFF475569 : 0xFF6D28D9;
         GradientDrawable g = new GradientDrawable();
         g.setCornerRadius(this.dp(12f));
         g.setColor(sel.isEmpty() ? 0x00000000 : col);
         g.setStroke(this.dp(1.5f), col);
         b.setBackground(g);
         b.setTextColor(sel.isEmpty() ? col : chipTextColor(col));
         b.setText(label + (sel.isEmpty() ? "" : " (" + sel.size() + ")") + " ▾");
      };
      paint.run();
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
      lp.setMarginStart(this.dp(6f));
      b.setLayoutParams(lp);
      b.setOnClickListener(v -> {
         List<String> keys = new ArrayList<>();
         List<String> names = new ArrayList<>();
         if (wilayah) {
            for (String[] o : this.wilayahOptions) { keys.add(o[0]); names.add(o[1]); }
            keys.add(TAG_NONE); names.add("(tanpa wilayah)");
         } else {
            for (String t : this.tripOptions) { keys.add(t); names.add(t); }
            keys.add(TAG_NONE); names.add("(bukan wilayah khusus)");
         }
         if (keys.size() <= 1) {
            Toast.makeText(this, wilayah ? "Data wilayah belum dimuat — buka tab Perangkat Lain / tunggu sebentar." : "Belum ada order di wilayah Wilayah Khusus.", 0).show();
            return;
         }
         boolean[] on = new boolean[keys.size()];
         for (int i = 0; i < keys.size(); i++) on[i] = sel.contains(keys.get(i));
         (new AlertDialog.Builder(this)).setTitle(label + " (kosong = semua)")
               .setMultiChoiceItems(names.toArray(new String[0]), on, (d, i, checked) -> on[i] = checked)
               .setPositiveButton("Terapkan", (d, w) -> {
                  sel.clear();
                  for (int i = 0; i < keys.size(); i++) if (on[i]) sel.add(keys.get(i));
                  paint.run();
                  onChange.run();
               })
               .setNeutralButton("Semua", (d, w) -> { sel.clear(); paint.run(); onChange.run(); })
               .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).show();
      });
      return b;
   }

   /** Lolos filter wilayah & trip tab ini? (set kosong = semua). */
   private boolean tagMatches(java.util.Set<String> slugSel, String uuid) {
      java.util.Set<String> w = this.wilayahSel.get(slugSel);
      java.util.Set<String> t = this.tripSel.get(slugSel);
      String u = uuid != null ? uuid : "";
      if (w != null && !w.isEmpty()) {
         String o = this.orderWilayah.get(u);
         if (!w.contains(o == null || o.isEmpty() ? TAG_NONE : o)) return false;
      }
      if (t != null && !t.isEmpty()) {
         String s = this.tripSlugs.get(u);
         if (!t.contains(s == null || s.isEmpty() ? TAG_NONE : s)) return false;
      }
      return true;
   }

   private boolean tagFiltersEmpty(java.util.Set<String> slugSel) {
      java.util.Set<String> w = this.wilayahSel.get(slugSel);
      java.util.Set<String> t = this.tripSel.get(slugSel);
      return (w == null || w.isEmpty()) && (t == null || t.isEmpty());
   }

   private String trxUuid(Transaction t) {
      String u = t.getSyncUuid();
      if ((u == null || u.isEmpty()) && t.getId() > 0) u = this.dao.getSyncUuidById(t.getId());
      return u;
   }

   /** Deretan chip produk per slug (warna produk; terisi = terpilih). {@code preselectAll} = semua
    *  langsung terpilih (dialog Ambil Antrean). */
   private android.widget.HorizontalScrollView buildSlugChipRow(java.util.Set<String> slugSel, Runnable onSlug, boolean preselectAll) {
      return this.buildSlugChipRow(slugSel, onSlug, preselectAll, false);
   }

   /** Pilihan jenis galon per produk di filter tiap tab (kunci = set slug tab itu): slug → jenis (kosong = semua). */
   private final java.util.Map<java.util.Set<String>, java.util.Map<String, java.util.Set<String>>> slugTypeSel = new java.util.IdentityHashMap<>();
   /** Kunci "Belum diketahui" (order tanpa jenis galon) di filter jenis. */
   private static final String TYPE_UNKNOWN = "?";

   private java.util.Set<String> slugTypes(java.util.Set<String> slugSel, String key) {
      java.util.Map<String, java.util.Set<String>> m = this.slugTypeSel.get(slugSel);
      if (m == null) this.slugTypeSel.put(slugSel, m = new java.util.HashMap<>());
      java.util.Set<String> s = m.get(key);
      if (s == null) m.put(key, s = new java.util.LinkedHashSet<>());
      return s;
   }

   /** Ketuk kapsul produk di filter → pilih jenis galon untuk produk itu (KRN/NON-KRN/AQUA/BEBAS/CAMPUR/?). */
   private void showSlugTypeMenu(String slug, String key, java.util.Set<String> slugSel, Runnable paint, Runnable onSlug) {
      String[] keys = {GalonTypeUi.KERAN, GalonTypeUi.NON_KERAN, GalonTypeUi.AQUA, GalonTypeUi.BEBAS, GalonTypeUi.CAMPUR, TYPE_UNKNOWN};
      String[] labels = {"🚰 KRN — Keran", "⭕ NON-KRN — Non-keran", "💧 AQUA", "✳️ BEBAS", "🔀 CAMPUR", "❔ Belum diketahui"};
      java.util.Set<String> types = this.slugTypes(slugSel, key);
      boolean picked = slugSel.contains(key);
      boolean[] on = new boolean[keys.length];
      for (int i = 0; i < keys.length; i++) on[i] = picked && types.contains(keys[i]);
      (new AlertDialog.Builder(this)).setTitle(slug + " — jenis galon (kosong = semua)")
            .setMultiChoiceItems(labels, on, (d, i, checked) -> on[i] = checked)
            .setPositiveButton("Terapkan", (d, w) -> {
               types.clear();
               for (int i = 0; i < keys.length; i++) if (on[i]) types.add(keys[i]);
               slugSel.add(key);
               paint.run();
               onSlug.run();
            })
            .setNeutralButton("Semua jenis", (d, w) -> {
               types.clear();
               slugSel.add(key);
               paint.run();
               onSlug.run();
            })
            .setNegativeButton(picked ? "Hapus filter" : "Batal", (d, w) -> {
               if (slugSel.remove(key)) {
                  types.clear();
                  paint.run();
                  onSlug.run();
               }
            })
            .show();
   }

   /** @param typeMenu true = kapsul membuka pilihan jenis galon (filter tab); false = toggle biasa (Ambil Antrean). */
   private android.widget.HorizontalScrollView buildSlugChipRow(java.util.Set<String> slugSel, Runnable onSlug, boolean preselectAll,
                                                                boolean typeMenu) {
      List<Product> products = new ProductDao(DatabaseHelper.getInstance(this)).getAll();
      LinearLayout row = new LinearLayout(this);
      row.setOrientation(LinearLayout.HORIZONTAL);
      row.setPadding(0, this.dp(2f), 0, this.dp(4f));
      java.util.Set<String> seen = new java.util.HashSet<>();
      for (Product pr : products) {
         String slug = pr.getSlug() != null ? pr.getSlug().trim() : "";
         if (slug.isEmpty() || !seen.add(slug.toUpperCase(Locale.US))) continue;
         int color = 0xFF1565C0;
         try {
            if (pr.getColor() != null && !pr.getColor().trim().isEmpty()) color = Color.parseColor(pr.getColor().trim());
         } catch (IllegalArgumentException ignored) {
         }
         final int col = color;
         final String key = slug.toUpperCase(Locale.US);
         if (preselectAll) slugSel.add(key);
         TextView chip = this.makeDetailBadge(slug, col);
         chip.setTextSize(13f);
         chip.setPadding(this.dp(12f), this.dp(5f), this.dp(12f), this.dp(5f));
         final Runnable paint = () -> {
            boolean on = slugSel.contains(key);
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(this.dp(12f));
            g.setColor(on ? col : 0x00000000);
            g.setStroke(this.dp(1.5f), col);
            chip.setBackground(g);
            chip.setTextColor(on ? chipTextColor(col) : col);
            String suffix = "";
            if (typeMenu && on) {
               StringBuilder tg = new StringBuilder();
               for (String ty : this.slugTypes(slugSel, key)) {
                  if (tg.length() > 0) tg.append('+');
                  tg.append(TYPE_UNKNOWN.equals(ty) ? "?" : GalonTypeUi.tag(ty));
               }
               if (tg.length() > 0) suffix = " · " + tg;
            }
            chip.setText((on ? "✓ " : "") + slug + suffix + (typeMenu ? " ▾" : ""));
         };
         paint.run();
         chip.setOnClickListener(v -> {
            if (typeMenu) {
               this.showSlugTypeMenu(slug, key, slugSel, paint, onSlug);
               return;
            }
            if (!slugSel.remove(key)) slugSel.add(key);
            paint.run();
            onSlug.run();
         });
         row.addView(chip);
      }
      if (row.getChildCount() == 0) return null;
      android.widget.HorizontalScrollView sc = new android.widget.HorizontalScrollView(this);
      sc.setHorizontalScrollBarEnabled(false);
      sc.addView(row);
      return sc;
   }

   /** Order punya salah satu produk terpilih? (kosong = lolos semua). */
   private boolean slugMatches(java.util.Set<String> sel, Transaction t) {
      if (sel.isEmpty()) return true;
      return this.typedRowsMatch(sel, this.typedRows(t));
   }

   /** Ada baris (produk, jenis galon) yang lolos filter? Produk terpilih tanpa pilihan jenis = semua jenis. */
   private boolean typedRowsMatch(java.util.Set<String> sel, List<Object[]> rows) {
      java.util.Map<String, java.util.Set<String>> tsel = this.slugTypeSel.get(sel);
      for (Object[] r : rows) {
         String k = ((String) r[0]).trim().toUpperCase(Locale.US);
         if (!sel.contains(k)) continue;
         java.util.Set<String> want = tsel != null ? tsel.get(k) : null;
         if (want == null || want.isEmpty()) return true;
         String ty = (String) r[1];
         if (want.contains(ty.isEmpty() ? TYPE_UNKNOWN : ty)) return true;
      }
      return false;
   }

   /** Ada produk terpilih yang dibatasi jenis galonnya? */
   private boolean slugTypeFiltered(java.util.Set<String> sel) {
      java.util.Map<String, java.util.Set<String>> tsel = this.slugTypeSel.get(sel);
      if (tsel == null) return false;
      for (String k : sel) {
         java.util.Set<String> w = tsel.get(k);
         if (w != null && !w.isEmpty()) return true;
      }
      return false;
   }

   private boolean slugMatches(java.util.Set<String> sel, JSONObject o) {
      if (sel.isEmpty()) return true;
      // Dibatasi jenis galon → cocokkan per (produk, jenis) dari kapsul ber-tag baris server.
      if (this.slugTypeFiltered(sel)) return this.typedRowsMatch(sel, this.typedRows(o));
      JSONArray arr = o.optJSONArray("item_slugs");
      for (int i = 0; arr != null && i < arr.length(); i++) {
         JSONObject it = arr.optJSONObject(i);
         String sl = it != null ? it.optString("slug", "") : "";
         if (!sl.isEmpty() && sel.contains(sl.trim().toUpperCase(Locale.US))) return true;
      }
      for (String k : this.mergedCsvChips(o.optString("items", "")).keySet()) {
         int z = k.indexOf('\u0000');
         String label = (z >= 0 ? k.substring(0, z) : k).trim().toUpperCase(Locale.US);
         if (sel.contains(label)) return true;
      }
      return false;
   }

   private void addKindFilter(View anchor, java.util.function.IntConsumer onChange) {
      if (anchor == null || !(anchor.getParent() instanceof android.view.ViewGroup)) return;
      android.view.ViewGroup parent = (android.view.ViewGroup) anchor.getParent();
      int at = parent.indexOfChild(anchor) + 1;
      LinearLayout row = new LinearLayout(this);
      row.setOrientation(LinearLayout.HORIZONTAL);
      row.setGravity(android.view.Gravity.CENTER_VERTICAL);
      // Checkbox "😠 Komplain saja" ikut dipindah ke baris yang SAMA — satu baris filter, digeser
      // ke samping bila layar sempit.
      if (anchor instanceof android.widget.CheckBox) {
         at = parent.indexOfChild(anchor);
         parent.removeView(anchor);
         anchor.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
         anchor.setPadding(this.dp(2f), 0, this.dp(10f), 0);
         row.addView(anchor);
      }
      com.google.android.material.checkbox.MaterialCheckBox jual = new com.google.android.material.checkbox.MaterialCheckBox(this);
      com.google.android.material.checkbox.MaterialCheckBox ambil = new com.google.android.material.checkbox.MaterialCheckBox(this);
      jual.setText("🛒 Penjualan saja");
      ambil.setText("↩ Ambil galon saja");
      for (com.google.android.material.checkbox.MaterialCheckBox cb : new com.google.android.material.checkbox.MaterialCheckBox[]{jual, ambil}) {
         cb.setTextSize(11f);
         cb.setMinWidth(0);
         cb.setMinimumWidth(0);
         cb.setPadding(this.dp(2f), 0, this.dp(10f), 0);
         row.addView(cb);
      }
      final boolean[] busy = {false};
      jual.setOnCheckedChangeListener((b, checked) -> {
         if (busy[0]) return;
         busy[0] = true;
         if (checked) ambil.setChecked(false);
         busy[0] = false;
         onChange.accept(checked ? KIND_JUAL : (ambil.isChecked() ? KIND_AMBIL : KIND_ALL));
      });
      ambil.setOnCheckedChangeListener((b, checked) -> {
         if (busy[0]) return;
         busy[0] = true;
         if (checked) jual.setChecked(false);
         busy[0] = false;
         onChange.accept(checked ? KIND_AMBIL : (jual.isChecked() ? KIND_JUAL : KIND_ALL));
      });
      android.widget.HorizontalScrollView scroll = new android.widget.HorizontalScrollView(this);
      scroll.setHorizontalScrollBarEnabled(false);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
      lp.setMarginStart(this.dp(12f));
      scroll.setLayoutParams(lp);
      scroll.addView(row);
      parent.addView(scroll, at);
   }

   private void renderStrategy(List<Transaction> list) {
      MaterialCardView card = (MaterialCardView)this.findViewById(id.cardStrategy);
      if (card != null) {
         List<Transaction> planned = new ArrayList();
         if (list != null) {
            for(Transaction t : list) {
               if (!t.hasPendingVoidRequest()) {
                  planned.add(t);
               }
            }
         }

         // 🧭 Halaman Wilayah Khusus (geser kiri/kanan). Antrean Saya kosong tapi ada trip → langsung trip.
         boolean tripsAvailable = !this.guidedMode && !this.tripPages.isEmpty();
         if (this.strategyPage > this.tripPages.size()) this.strategyPage = this.tripPages.size();
         if (planned.isEmpty() && tripsAvailable && this.strategyPage == 0) this.strategyPage = 1;
         if (!tripsAvailable) this.strategyPage = 0;
         if (this.strategyPage > 0) {
            this.renderTripKhususPage(card);
            return;
         }
         this.restoreStrategyChrome();

         if (planned.isEmpty()) {
            card.setVisibility(8);
            this.stopStrategyBlink();
         } else {
            SyncSettings cfg = this.syncCfg();
            int maxLoad = cfg.getMaxLoad();
            double[] depot = branchCenter(cfg);
            long now = System.currentTimeMillis();
            List<DeliveryPlanner.Trip> trips = DeliveryPlanner.plan(planned, maxLoad, depot[0], depot[1], 0, now);
            if (trips.isEmpty()) {
               card.setVisibility(8);
               this.stopStrategyBlink();
            } else {
               this.strategyTrips = trips;
               // Kurir terpandu tak pernah menekan "Jalankan" sendiri — begitu ada rit dan belum
               // ada yang berjalan, rit pertama langsung dimulai otomatis.
               if (this.guidedMode && !this.isRunning()) {
                  this.autoStartGuidedTrip(trips.get(0));
               }
               DeliveryPlanner.Trip first = (DeliveryPlanner.Trip)trips.get(0);
               ((TextView)this.findViewById(id.tvStrategyTitle)).setText("\ud83d\ude9a Strategi Pengiriman — Rit 1 dari " + trips.size()
                     + (tripsAvailable ? "  · 1/" + (this.tripPages.size() + 1) + " ⇆" : ""));
               String muat = "Muat " + first.galon + " galon" + (maxLoad > 0 ? " dari " + maxLoad : "") + " · " + first.stops.size() + " pemberhentian";
               if (maxLoad <= 0) {
                  muat = muat + "\n⚠️ Muatan Max belum diatur admin — seluruh antrean dianggap satu rit.";
               } else if (first.overflow) {
                  muat = muat + "\n⚠️ Order ini sendiri melebihi muatan max.";
               }
               TripLoadHint hint = TripLoadHint.of(first.stops, maxLoad, depot[0], depot[1], now);
               if (!hint.line.isEmpty()) muat = muat + "\n" + hint.line;
               if (!hint.warning.isEmpty()) muat = muat + "\n" + hint.warning;
               muat = muat + deadlineRiskLines(trips, depot, now);

               ((TextView)this.findViewById(id.tvStrategySummary)).setText(muat);
               this.bindStrategyItemBadges(first);
               this.bindStrategyStops(first, 4);
               // Rit sedang berjalan → kartu strategi tak relevan (applyRunMode menyembunyikannya;
               // jangan dimunculkan lagi oleh render ulang dari sinkron / Wilayah Khusus).
               boolean hideCard = this.strategyHidden || this.isRunning();
               card.setVisibility(hideCard ? 8 : 0);
               this.applyStrategyCollapsed();
               if (hideCard) {
                  this.stopStrategyBlink();
               } else {
                  this.startStrategyBlink(card);
               }
            }
         }
      }
   }

   // ------------------------------------------------------------------ 🧭 Wilayah Khusus (kartu geser)

   /** Geser kiri/kanan pada kartu strategi = pindah halaman Strategi ⇄ Wilayah Khusus. Klik biasa tetap jalan. */
   private void setupStrategySwipe() {
      final int minDx = this.dp(60f);
      final int slop = android.view.ViewConfiguration.get(this).getScaledTouchSlop();
      // Kartu IKUT jari saat digeser (seperti kartu sungguhan) + efek NYALA: tepi searah geseran
      // berpendar & kartu terangkat. Lepas melewati ambang → pindah halaman; kurang → kembali memantul.
      final float[] down = new float[2];
      final boolean[] dragging = {false};
      View.OnTouchListener l = (v, ev) -> {
         if (this.guidedMode || this.tripPages.isEmpty()) return false;
         View content = this.strategyContent();
         if (content == null) return false;
         switch (ev.getActionMasked()) {
            case android.view.MotionEvent.ACTION_DOWN:
               down[0] = ev.getRawX();
               down[1] = ev.getRawY();
               dragging[0] = false;
               return false;
            case android.view.MotionEvent.ACTION_MOVE: {
               float dx = ev.getRawX() - down[0];
               float dy = ev.getRawY() - down[1];
               if (!dragging[0]) {
                  if (Math.abs(dx) < slop || Math.abs(dx) < Math.abs(dy) * 1.5f) return false;
                  dragging[0] = true;
                  content.animate().cancel();
                  v.cancelLongPress();
                  v.setPressed(false);
                  if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(true);
               }
               int dir = dx < 0 ? 1 : -1;
               int next = this.strategyPage + dir;
               boolean edge = next < 0 || next > this.tripPages.size();
               // Ujung halaman: tarikan "karet" (lebih berat), tanda tak ada halaman lagi.
               content.setTranslationX(dx * (edge ? 0.25f : 0.85f));
               float w = Math.max(1f, content.getWidth());
               float p = Math.min(1f, Math.abs(dx) / (w * 0.5f));
               this.applySwipeGlow(content, p, dx < 0, edge);
               return true;
            }
            case android.view.MotionEvent.ACTION_UP:
            case android.view.MotionEvent.ACTION_CANCEL: {
               if (!dragging[0]) return false;
               dragging[0] = false;
               float dx = ev.getRawX() - down[0];
               this.applySwipeGlow(content, 0f, dx < 0, false);
               boolean flipped = ev.getActionMasked() == android.view.MotionEvent.ACTION_UP
                     && Math.abs(dx) >= minDx && this.canFlipStrategy(dx < 0 ? 1 : -1)
                     && this.flipStrategyPage(dx < 0 ? 1 : -1);
               if (!flipped) {
                  content.animate().translationX(0f).alpha(1f).setDuration(260)
                        .setInterpolator(new android.view.animation.OvershootInterpolator(1.6f)).start();
               }
               return true;
            }
            default:
               return dragging[0];
         }
      };
      for (int vid : new int[]{id.cardStrategy, id.strategyHeader, id.strategyBody, id.strategyStopsList, id.tvStrategySummary}) {
         View v = this.findViewById(vid);
         if (v != null) v.setOnTouchListener(l);
      }
      // Baris badge (HorizontalScrollView) menelan ACTION_DOWN, jadi geseran di atasnya tak pernah sampai
      // ke kartu. Geser halaman dari baris ini juga — KECUALI barisnya sendiri masih bisa digulir ke arah
      // jari (badge terlalu banyak): gulir badge dulu, baru di ujungnya kartu ikut berpindah halaman.
      View badgeScroll = this.findViewById(id.strategyItemBadgesScroll);
      if (badgeScroll != null) badgeScroll.setOnTouchListener((v, ev) -> {
         if (ev.getActionMasked() == android.view.MotionEvent.ACTION_MOVE && !dragging[0]) {
            float dx = ev.getRawX() - down[0];
            if (dx != 0f && v.canScrollHorizontally(dx < 0 ? 1 : -1)) return false;
         }
         return l.onTouch(v, ev);
      });
   }

   private boolean canFlipStrategy(int delta) {
      int next = this.strategyPage + delta;
      return !this.guidedMode && !this.tripPages.isEmpty() && next >= 0 && next <= this.tripPages.size();
   }

   /**
    * Efek nyala saat kartu digeser: pendar biru dari tepi searah geseran (kuat = jauh), kartu
    * sedikit terangkat. {@code p} 0..1; 0 = padam (pendar memudar sendiri). Di ujung halaman pendar
    * berwarna jingga — tanda tak bisa digeser lagi.
    */
   private void applySwipeGlow(View content, float p, boolean towardLeft, boolean edge) {
      MaterialCardView card = (MaterialCardView) this.findViewById(id.cardStrategy);
      if (card == null) return;
      if (p <= 0f) {
         android.graphics.drawable.Drawable fg = content.getForeground();
         if (fg != null) {
            ValueAnimator fade = ValueAnimator.ofInt(fg.getAlpha(), 0);
            fade.setDuration(220);
            fade.addUpdateListener((a) -> fg.setAlpha((Integer) a.getAnimatedValue()));
            fade.addListener(new android.animation.AnimatorListenerAdapter() {
               @Override
               public void onAnimationEnd(android.animation.Animator animation) {
                  content.setForeground(null);
               }
            });
            fade.start();
         }
         card.animate().translationZ(0f).scaleX(1f).scaleY(1f).setDuration(220).start();
         return;
      }
      int glow = edge ? 0xFFF59E0B : 0xFF38BDF8;
      android.graphics.drawable.GradientDrawable g = content.getForeground() instanceof android.graphics.drawable.GradientDrawable
            ? (android.graphics.drawable.GradientDrawable) content.getForeground() : null;
      if (g == null) {
         g = new android.graphics.drawable.GradientDrawable();
         g.setCornerRadius(this.dp(12f));
         content.setForeground(g);
      }
      // Pendar dari tepi DEPAN (searah geseran) memudar ke tengah kartu.
      g.setOrientation(towardLeft ? android.graphics.drawable.GradientDrawable.Orientation.RIGHT_LEFT
            : android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT);
      g.setColors(new int[]{(glow & 0x00FFFFFF) | 0x66000000, (glow & 0x00FFFFFF) | 0x14000000, 0x00000000});
      g.setAlpha(Math.round(255 * Math.min(1f, 0.35f + p)));
      card.setTranslationZ(this.dp(6f) * p);
      float sc = 1f + 0.015f * p;
      card.setScaleX(sc);
      card.setScaleY(sc);
   }

   private boolean flipStrategyPage(int delta) {
      if (this.guidedMode || this.tripPages.isEmpty()) return false;
      int pages = this.tripPages.size() + 1;
      int next = this.strategyPage + delta;
      View content = this.strategyContent();
      if (next < 0 || next >= pages) {
         // Ujung halaman: pantulan kecil — tanda tak ada halaman lagi ke arah itu.
         if (content != null) {
            content.animate().cancel();
            content.animate().translationX(-delta * this.dp(24f)).setDuration(90)
                  .withEndAction(() -> content.animate().translationX(0f).setDuration(160)
                        .setInterpolator(new android.view.animation.OvershootInterpolator(2f)).start())
                  .start();
         }
         return true;
      }
      this.strategyPage = next;
      // Baris badge dipakai bersama semua halaman: halaman baru selalu mulai dari badge pertama.
      View badgeScroll = this.findViewById(id.strategyItemBadgesScroll);
      if (badgeScroll != null) badgeScroll.scrollTo(0, 0);
      if (content == null || content.getWidth() == 0) {
         this.renderStrategy(this.adapter != null ? this.adapter.data : null);
         return true;
      }
      // Geser keluar searah jari + memudar, ganti isi, lalu masuk dari sisi seberang.
      float w = content.getWidth();
      content.animate().cancel();
      content.animate().translationX(-delta * w * 0.6f).alpha(0f).setDuration(140)
            .setInterpolator(new android.view.animation.AccelerateInterpolator())
            .withEndAction(() -> {
               if (this.isFinishing() || this.isDestroyed()) return;
               this.renderStrategy(this.adapter != null ? this.adapter.data : null);
               content.setTranslationX(delta * w * 0.6f);
               content.animate().translationX(0f).alpha(1f).setDuration(220)
                     .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
            }).start();
      return true;
   }

   /** Isi kartu strategi (anak pertama MaterialCardView) — yang dianimasikan, bingkai kartu diam. */
   private View strategyContent() {
      View card = this.findViewById(id.cardStrategy);
      return card instanceof android.view.ViewGroup && ((android.view.ViewGroup) card).getChildCount() > 0
            ? ((android.view.ViewGroup) card).getChildAt(0) : null;
   }

   /** Ambil daftar Wilayah Khusus berjalan dari server (latar). Gagal/offline → halaman trip tak tampil. */
   private void loadTrips() {
      SyncSettings cfg = this.syncCfg();
      if (this.guidedMode || !cfg.isEnrolled() || this.tripsLoading) return;
      this.tripsLoading = true;
      new Thread(() -> {
         List<JSONObject> out = null;
         try {
            JSONArray arr = new SyncApi(cfg).deliveryTrips().optJSONArray("trips");
            out = new ArrayList<>();
            if (arr != null) {
               for (int i = 0; i < arr.length(); i++) {
                  JSONObject t = arr.optJSONObject(i);
                  JSONArray orders = t != null ? t.optJSONArray("orders") : null;
                  if (orders != null && orders.length() > 0) out.add(t);
               }
            }
         } catch (Exception ignored) {
            // server lama (404) / offline — kartu tetap Strategi Pengiriman saja
         }
         final List<JSONObject> res = out;
         this.runOnUiThread(() -> {
            this.tripsLoading = false;
            if (this.isFinishing() || this.isDestroyed() || res == null) return;
            long cur = this.strategyPage > 0 && this.strategyPage <= this.tripPages.size()
                  ? this.tripPages.get(this.strategyPage - 1).optLong("id") : -1L;
            this.tripPages.clear();
            this.tripPages.addAll(res);
            // Tetap di trip yang sama bila masih ada; trip hilang → kembali ke Strategi.
            if (cur > 0) {
               int idx = 0;
               for (int i = 0; i < res.size(); i++) if (res.get(i).optLong("id") == cur) idx = i + 1;
               this.strategyPage = idx;
            }
            this.renderStrategy(this.adapter != null ? this.adapter.data : null);
         });
      }).start();
   }

   /** Kembalikan elemen kartu yang diubah halaman trip (dipanggil saat halaman 0 dirender). */
   private void restoreStrategyChrome() {
      View refresh = this.findViewById(id.btnRefreshRit);
      if (refresh != null) refresh.setVisibility(View.VISIBLE);
      View sumView = this.findViewById(id.tvStrategySummary);
      if (sumView != null) sumView.setVisibility(View.VISIBLE);   // halaman trip bisa menyembunyikannya
      TextView all = (TextView) this.findViewById(id.tvStrategyAll);
      if (all != null) all.setText("Ketuk untuk lihat seluruh rit →");
   }

   private JSONObject currentTripPage() {
      int i = this.strategyPage - 1;
      return i >= 0 && i < this.tripPages.size() ? this.tripPages.get(i) : null;
   }

   private static String tripSourceLabel(JSONObject o) {
      String src = o.optString("source", "");
      if ("mine".equals(src)) return "Saya";
      if ("open".equals(src)) return "Terbuka";
      String dev = strJson(o, "device_label");
      return dev != null && !dev.isEmpty() ? dev : "HP lain";
   }

   private static int tripSourceColor(JSONObject o) {
      String src = o.optString("source", "");
      if ("mine".equals(src)) return 0xFF15803D;
      if ("open".equals(src)) return 0xFFB45309;
      return 0xFF475569;
   }

   private void renderTripKhususPage(MaterialCardView card) {
      JSONObject t = this.currentTripPage();
      if (t == null) {
         this.strategyPage = 0;
         this.renderStrategy(this.adapter != null ? this.adapter.data : null);
         return;
      }
      int pages = this.tripPages.size() + 1;
      ((TextView) this.findViewById(id.tvStrategyTitle)).setText("🧭 Wilayah Khusus — " + safe(t.optString("name", "Wilayah"))
            + "  · " + (this.strategyPage + 1) + "/" + pages + " ⇆");
      String when = t.optBoolean("runs_today") ? "✅ Jadwal hari ini"
            : (strJson(t, "next_date") != null && !strJson(t, "next_date").isEmpty() ? "📅 Jadwal berikutnya " + strJson(t, "next_date") : "");
      String days = strJson(t, "days_label");
      StringBuilder sum = new StringBuilder();
      if (days != null && !days.isEmpty()) sum.append("Hari antar: ").append(days);
      if (!when.isEmpty()) sum.append(sum.length() > 0 ? " · " : "").append(when);
      TextView tvSum = (TextView) this.findViewById(id.tvStrategySummary);
      tvSum.setText(sum.toString());
      tvSum.setVisibility(sum.length() > 0 ? View.VISIBLE : View.GONE);
      // Ganti baris hitungan "N galon · Saya · HP lain · Terbuka" + keterangan ▶ dengan TOTAL produk
      // yang harus dimuat untuk wilayah ini ("MIN ×13  BIO ×2") — baris badge yang sama dgn halaman Strategi.
      JSONArray tripOrders = this.tripOrdersOfKind(t.optJSONArray("orders"));
      this.bindTripTotalBadges(tripOrders);
      this.appendTripKindBadge();
      View refresh = this.findViewById(id.btnRefreshRit);
      if (refresh != null) refresh.setVisibility(View.GONE);
      TextView all = (TextView) this.findViewById(id.tvStrategyAll);
      if (all != null) all.setText("Ketuk untuk lihat seluruh order wilayah →");
      this.bindTripOrders(tripOrders, 4);
      boolean hideCard = this.strategyHidden || this.isRunning();
      card.setVisibility(hideCard ? View.GONE : View.VISIBLE);
      this.applyStrategyCollapsed();
      if (hideCard) this.stopStrategyBlink();
      else this.startStrategyBlink(card);
   }

   /**
    * Total produk satu Wilayah Khusus, digabung per slug ("MIN ×13  BIO ×2"). Sumber utama
    * {@code item_slugs} server (kanonik ProductCanon, sudah menggabung baris promo); APK baru di server
    * lama jatuh ke teks {@code items}. Order tanpa rincian produk (hanya "N galon") dijumlah ke satu
    * badge abu "Galon ×N" supaya total tetap utuh; AMBIL GALON SAJA dilewati (tak dimuat berangkat).
    */
   private LinkedHashMap<String, int[]> tripTotalItems(JSONArray orders) {
      LinkedHashMap<String, int[]> total = new LinkedHashMap<>();
      int unknownGalon = 0;
      for (int i = 0; orders != null && i < orders.length(); i++) {
         JSONObject o = orders.optJSONObject(i);
         if (o == null || o.optBoolean("pickup_only")) continue;
         boolean counted = false;
         // Dipecah per jenis galon ("MIN ×15 [KERAN]" + "MIN ×3 [NON-KERAN]") — yang harus dimuat berangkat.
         String gt = strJson(o, "galon_type");
         boolean typed = GalonTypeUi.known(gt);
         Map<String, LinkedHashMap<String, Integer>> spec = typed && GalonTypeUi.CAMPUR.equals(gt)
               ? GalonTypeUi.specBySlug(o.opt("galon_spec")) : new java.util.HashMap<>();
         JSONArray slugs = o.optJSONArray("item_slugs");
         for (int k = 0; slugs != null && k < slugs.length(); k++) {
            JSONObject it = slugs.optJSONObject(k);
            String slug = it != null ? strJson(it, "slug") : null;
            int qty = it != null ? (int) Math.round(it.optDouble("qty", 0)) : 0;
            if (slug == null || slug.trim().isEmpty() || qty <= 0) continue;
            int color = this.slugColor(slug.trim(), strJson(it, "color"));
            LinkedHashMap<String, Integer> rows = spec.get(slug.trim().toUpperCase(Locale.US));
            if (rows != null && !rows.isEmpty()) {
               for (Map.Entry<String, Integer> r : rows.entrySet()) addTripChip(total, typedKey(slug.trim(), r.getKey()), r.getValue(), color);
            } else {
               addTripChip(total, typedKey(slug.trim(), typed ? gt : ""), qty, color);
            }
            counted = true;
         }
         if (!counted) {
            for (Object[] r : this.typedRows(o)) {
               if ((Integer) r[2] <= 0) continue;   // label tanpa angka ("1 galon") = produk tak diketahui
               addTripChip(total, typedKey((String) r[0], (String) r[1]), (Integer) r[2], (Integer) r[3]);
               counted = true;
            }
         }
         if (!counted) unknownGalon += Math.max(0, o.optInt("galon"));
      }
      if (unknownGalon > 0) addTripChip(total, "Galon", unknownGalon, 0xFF64748B);
      return total;
   }

   private static void addTripChip(LinkedHashMap<String, int[]> total, String label, int qty, int color) {
      int[] v = total.get(label);
      if (v == null) total.put(label, new int[]{qty, color});
      else v[0] += qty;
   }

   /** Warna kapsul slug: warna server bila sah, else warna produk lokal ber-slug sama, else palet. */
   private int slugColor(String slug, @Nullable String hex) {
      if (hex != null && !hex.trim().isEmpty()) {
         try {
            return Color.parseColor(hex.trim());
         } catch (IllegalArgumentException ignored) {
         }
      }
      for (Product p : this.productByName.values()) {
         if (p != null && slug.equalsIgnoreCase(p.getSlug() != null ? p.getSlug().trim() : "")
               && p.getColor() != null && !p.getColor().trim().isEmpty()) {
            try {
               return Color.parseColor(p.getColor().trim());
            } catch (IllegalArgumentException ignored) {
            }
         }
      }
      return TransactionAdapter.paletteColor(slug);
   }

   /** Jenis order wilayah yang ditampilkan & dijalankan ▶ — badge dropdown di kartu trip (bawaan Penjualan saja). */
   private boolean tripKindSales = true;
   private boolean tripKindPickup = false;

   private JSONArray tripOrdersOfKind(JSONArray orders) {
      JSONArray out = new JSONArray();
      for (int i = 0; orders != null && i < orders.length(); i++) {
         JSONObject o = orders.optJSONObject(i);
         if (o == null) continue;
         if (o.optBoolean("pickup_only") ? this.tripKindPickup : this.tripKindSales) out.put(o);
      }
      return out;
   }

   private void appendTripKindBadge() {
      LinearLayout row = (LinearLayout) this.findViewById(id.strategyItemBadges);
      View scroll = this.findViewById(id.strategyItemBadgesScroll);
      if (row == null || scroll == null) return;
      String label = this.tripKindSales && this.tripKindPickup ? "🛒 Penjualan + ↩ Ambil Galon"
            : (this.tripKindPickup ? "↩ Ambil Galon" : "🛒 Penjualan");
      TextView b = this.makeDetailBadge(label + " ▾", 0xFF6D28D9);
      b.setOnClickListener(v -> {
         boolean[] on = new boolean[]{this.tripKindSales, this.tripKindPickup};
         (new AlertDialog.Builder(this)).setTitle("Jenis order wilayah")
               .setMultiChoiceItems(new String[]{"🛒 Penjualan", "↩ Ambil Galon Saja"}, on, (d, i, chk) -> on[i] = chk)
               .setPositiveButton("Terapkan", (d, w) -> {
                  if (!on[0] && !on[1]) {
                     Toast.makeText(this, "Pilih minimal satu jenis.", Toast.LENGTH_SHORT).show();
                     return;
                  }
                  this.tripKindSales = on[0];
                  this.tripKindPickup = on[1];
                  MaterialCardView card = (MaterialCardView) this.findViewById(id.cardStrategy);
                  if (card != null) this.renderTripKhususPage(card);
               })
               .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).show();
      });
      row.addView(b);
      scroll.setVisibility(View.VISIBLE);
   }

   private void bindTripTotalBadges(JSONArray orders) {
      View scroll = this.findViewById(id.strategyItemBadgesScroll);
      LinearLayout row = (LinearLayout) this.findViewById(id.strategyItemBadges);
      if (scroll == null || row == null) return;
      LinkedHashMap<String, int[]> items = this.tripTotalItems(orders);
      row.removeAllViews();
      for (Map.Entry<String, int[]> e : items.entrySet()) {
         row.addView(this.makeDetailBadge(typedTotalText(e.getKey(), e.getValue()[0], e.getValue()[1]), e.getValue()[1]));
      }
      scroll.setVisibility(items.isEmpty() ? View.GONE : View.VISIBLE);
   }

   private void bindTripOrders(JSONArray orders, int max) {
      LinearLayout list = (LinearLayout) this.findViewById(id.strategyStopsList);
      TextView more = (TextView) this.findViewById(id.tvStrategyStops);
      if (list == null) return;
      list.removeAllViews();
      int total = orders != null ? orders.length() : 0;
      int n = 0;
      int textColor = ContextCompat.getColor(this, R.color.text_primary);
      for (int i = 0; i < total; i++) {
         if (max > 0 && n >= max) break;
         JSONObject o = orders.optJSONObject(i);
         if (o == null) continue;
         list.addView(this.tripOrderRow(o, n + 1, textColor));
         n++;
      }
      if (more != null) {
         int rest = total - n;
         more.setText(rest > 0 ? "+" + rest + " order lagi…" : "");
         more.setVisibility(rest > 0 ? View.VISIBLE : View.GONE);
      }
   }

   private View tripOrderRow(JSONObject o, int no, int textColor) {
      LinearLayout row = new LinearLayout(this);
      row.setOrientation(LinearLayout.HORIZONTAL);
      row.setGravity(android.view.Gravity.CENTER_VERTICAL);
      row.setPadding(0, this.dp(2f), 0, this.dp(2f));
      TextView name = new TextView(this);
      name.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
      name.setText(no + ". " + (o.optBoolean("is_priority") ? "⚡ " : "") + safe(strJson(o, "name")));
      name.setTextColor(textColor);
      name.setTextSize(13f);
      name.setMaxLines(1);
      name.setEllipsize(TruncateAt.END);
      row.addView(name);
      row.addView(this.makeDetailBadge(tripSourceLabel(o), tripSourceColor(o)));
      // Badge produk ×jumlah (seperti kartu Strategi); tanpa rincian item → total galon.
      List<Object[]> chips = this.typedRows(o);
      if (chips.isEmpty()) {
         row.addView(this.makeDetailBadge(o.optInt("galon") + " gal", 0xFF0369A1));
      }
      boolean assumed = galonAssumed(strJson(o, "galon_type_source"));
      for (Object[] r : chips) {
         row.addView(this.makeDetailBadge(typedChipText(r, assumed), (Integer) r[3]));
      }
      return row;
   }

   /** Daftar lengkap order satu wilayah (dialog). */
   private void showFullTripKhusus() {
      JSONObject t = this.currentTripPage();
      if (t == null) return;
      JSONArray orders = t.optJSONArray("orders");
      LinearLayout box = new LinearLayout(this);
      box.setOrientation(LinearLayout.VERTICAL);
      int pad = this.dp(20f);
      box.setPadding(pad, this.dp(8f), pad, 0);
      int textColor = ContextCompat.getColor(this, R.color.text_primary);
      for (int i = 0; orders != null && i < orders.length(); i++) {
         JSONObject o = orders.optJSONObject(i);
         if (o != null) box.addView(this.tripOrderRow(o, i + 1, textColor));
      }
      ScrollView sv = new ScrollView(this);
      sv.addView(box);
      (new AlertDialog.Builder(this)).setTitle("🧭 " + safe(t.optString("name", "Wilayah")) + " (" + (orders != null ? orders.length() : 0) + " order)")
            .setView(sv).setPositiveButton("Tutup", (DialogInterface.OnClickListener) null)
            .setNeutralButton("▶ Mulai Wilayah", (d, w) -> this.confirmStartTripKhusus()).show();
   }

   /** ▶ pada halaman trip: konfirmasi dua ketuk → server melepas & mengambil alih sekaligus. */
   /** Trip yang sedang dijalankan lewat ▶ (hasil "Pilih wilayah"); null = hanya wilayah halaman ini. */
   private List<JSONObject> tripRunSel = null;

   /** Trip untuk alur ▶ yang sedang berjalan — pilihan "Pilih wilayah" bila masih memuat wilayah halaman ini. */
   private List<JSONObject> selTrips() {
      JSONObject cur = this.currentTripPage();
      List<JSONObject> out = new ArrayList<>();
      if (this.tripRunSel != null && cur != null) {
         for (JSONObject t : this.tripRunSel) {
            if (t.optLong("id") == cur.optLong("id")) return new ArrayList<>(this.tripRunSel);
         }
      }
      if (cur != null) out.add(cur);
      return out;
   }

   private static String tripNames(List<JSONObject> sel) {
      StringBuilder sb = new StringBuilder();
      for (JSONObject t : sel) {
         if (sb.length() > 0) sb.append(" + ");
         sb.append(safe(t.optString("name", "Wilayah")));
      }
      return sb.toString();
   }

   /** ▶ di halaman Wilayah Khusus: lebih dari satu wilayah → pilih dulu trip mana saja yang dijalankan bersamaan. */
   private void confirmStartTripKhusus() {
      JSONObject cur = this.currentTripPage();
      if (cur == null) return;
      if (this.tripPages.size() < 2) {
         this.startTripLoad(java.util.Collections.singletonList(cur));
         return;
      }
      final List<JSONObject> all = new ArrayList<>(this.tripPages);
      final CharSequence[] labels = new CharSequence[all.size()];
      final boolean[] checked = new boolean[all.size()];
      for (int i = 0; i < all.size(); i++) {
         JSONObject t = all.get(i);
         JSONArray os = this.tripOrdersOfKind(t.optJSONArray("orders"));
         labels[i] = safe(t.optString("name", "Wilayah")) + " · " + (os != null ? os.length() : 0) + " order"
               + (t.optBoolean("runs_today") ? " · ✅ hari ini" : "");
         checked[i] = t.optLong("id") == cur.optLong("id");
      }
      (new AlertDialog.Builder(this)).setTitle("▶ Pilih wilayah yang dijalankan")
            .setMultiChoiceItems(labels, checked, (d, which, on) -> checked[which] = on)
            .setPositiveButton("Lanjut", (d, w) -> {
               List<JSONObject> sel = new ArrayList<>();
               for (int i = 0; i < all.size(); i++) if (checked[i]) sel.add(all.get(i));
               if (sel.isEmpty()) {
                  Toast.makeText(this, "Pilih minimal satu wilayah.", Toast.LENGTH_SHORT).show();
                  return;
               }
               // Trip halaman ini di depan (id utama di server); sisanya ikut bersamaan.
               for (int i = 0; i < sel.size(); i++) {
                  if (sel.get(i).optLong("id") == cur.optLong("id") && i > 0) {
                     sel.add(0, sel.remove(i));
                     break;
                  }
               }
               if (sel.get(0).optLong("id") != cur.optLong("id")) {
                  // Trip halaman ini tak dicentang → pindah ke halaman wilayah pertama yang dipilih.
                  int idx = this.tripPages.indexOf(sel.get(0));
                  if (idx >= 0) {
                     this.strategyPage = idx + 1;
                     this.renderStrategy(this.adapter != null ? this.adapter.data : null);
                  }
               }
               this.startTripLoad(sel);
            })
            .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).show();
   }

   /** Dialog MUATAN untuk wilayah terpilih (order beberapa trip digabung, tanpa dobel). */
   private void startTripLoad(List<JSONObject> sel) {
      this.tripRunSel = new ArrayList<>(sel);
      // Dialog MUATAN: jumlah galon per produk & jenis (bawaan semua), Ambil Galon Saja mengikuti badge jenis kartu trip.
      List<Object[]> cands = new ArrayList<>();
      java.util.Set<String> seen = new java.util.HashSet<>();
      for (JSONObject t0 : sel) {
         JSONArray orders = t0.optJSONArray("orders");
         for (int i = 0; orders != null && i < orders.length(); i++) {
            JSONObject o = orders.optJSONObject(i);
            if (o != null && seen.add(o.optString("uuid"))) {
               cands.add(new Object[]{o, this.typedRows(o), o.optBoolean("pickup_only", false)});
            }
         }
      }
      this.askRunLoad("▶ Mulai Wilayah " + tripNames(sel), cands, this.tripKindPickup,
            picked -> {
               boolean[] kinds = this.setTripPicked(picked);
               this.confirmStartTripKhusus(kinds[0], kinds[1]);
            },
            "➕ Ke Antrean", picked -> {
               boolean[] kinds = this.setTripPicked(picked);
               this.askTripAddOrReplace(kinds[0], kinds[1]);
            });
   }

   /** Simpan uuid order hasil dialog muatan → {adaPenjualan, adaAmbilSaja}. */
   private boolean[] setTripPicked(List<Object> picked) {
      java.util.Set<String> uuids = new java.util.LinkedHashSet<>();
      boolean[] kinds = {false, false};
      for (Object o : picked) {
         JSONObject j = (JSONObject) o;
         uuids.add(j.optString("uuid"));
         if (j.optBoolean("pickup_only", false)) kinds[1] = true;
         else kinds[0] = true;
      }
      this.tripPickedUuids = uuids;
      return kinds;
   }

   /**
    * "➕ Ke Antrean": TAMBAHKAN = order wilayah terpilih diambil alih ke Antrean Saya, antrean yang ada tetap
    * (server keep_queue); GANTIKAN = alur Mulai Trip biasa (order di luar wilayah khusus dilepas ke Pesanan Terbuka).
    */
   private void askTripAddOrReplace(boolean includeSales, boolean includePickup) {
      List<JSONObject> sel = this.selTrips();
      if (sel.isEmpty()) return;
      JSONObject t = sel.get(0);
      SyncSettings cfg = this.syncCfg();
      if (!cfg.isEnrolled() || !cfg.isDeliveryDevice()) {
         this.confirmStartTripKhusus(includeSales, includePickup);   // pesan gerbangnya ada di sana
         return;
      }
      int n = this.tripPickedUuids != null ? this.tripPickedUuids.size() : 0;
      (new AlertDialog.Builder(this)).setTitle("➕ " + n + " order ke Antrean Saya")
            .setMessage("• TAMBAHKAN — order terpilih masuk ke Antrean Saya, antrean yang sudah ada tetap."
                  + "\n• GANTIKAN — order terpilih masuk, order Antrean Saya di luar wilayah khusus dilepas menjadi Pesanan Terbuka (yang sedang diantar tidak dilepas).")
            .setPositiveButton("➕ Tambahkan", (d, w) -> {
               android.app.ProgressDialog wait = new android.app.ProgressDialog(this);
               wait.setMessage("Menambahkan ke antrean…");
               wait.setCancelable(false);
               wait.show();
               this.runStartTripKhusus(wait, t.optLong("id"), includeSales, includePickup, true);
            })
            .setNeutralButton("🔁 Gantikan", (d, w) -> this.confirmStartTripKhusus(includeSales, includePickup))
            .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).show();
   }

   /** uuid order wilayah hasil dialog muatan (null = semua order wilayah berjenis terpilih). */
   private java.util.Set<String> tripPickedUuids = null;

   private void confirmStartTripKhusus(boolean includeSales, boolean includePickup) {
      List<JSONObject> sel = this.selTrips();
      if (sel.isEmpty()) return;
      JSONObject t = sel.get(0);
      SyncSettings cfg = this.syncCfg();
      if (!cfg.isEnrolled()) {
         Toast.makeText(this, "Perangkat belum terhubung ke server.", Toast.LENGTH_LONG).show();
         return;
      }
      if (!cfg.isDeliveryDevice()) {
         Toast.makeText(this, "Hanya perangkat delivery yang bisa menjalankan wilayah.", Toast.LENGTH_LONG).show();
         return;
      }
      java.util.Set<String> inTrip = new java.util.HashSet<>();
      int take = 0;
      for (JSONObject st : sel) {
         JSONArray orders = st.optJSONArray("orders");
         for (int i = 0; orders != null && i < orders.length(); i++) {
            JSONObject o = orders.optJSONObject(i);
            if (o == null || !inTrip.add(o.optString("uuid"))) continue;
            boolean kindOk = o.optBoolean("pickup_only") ? includePickup : includeSales;
            boolean pickedOk = this.tripPickedUuids == null || this.tripPickedUuids.contains(o.optString("uuid"));
            if (kindOk && pickedOk && !"mine".equals(o.optString("source"))) take++;
         }
      }
      int release = 0;
      if (this.adapter != null && this.adapter.data != null) {
         for (Transaction q : this.adapter.data) {
            if (q == null || q.isOpenDispatch() || this.runningIds.contains(q.getId())) continue;
            String u = this.dao.getSyncUuidById(q.getId());
            if (u == null || !inTrip.contains(u)) release++;
         }
      }
      String name = tripNames(sel);
      String msg = "• Ambil alih " + take + " order (perangkat lain & Pesanan Terbuka) ke Antrean Saya."
            + "\n• Lepas sekitar " + release + " order Antrean Saya di luar wilayah khusus menjadi Pesanan Terbuka (yang sedang diantar tidak dilepas)."
            + "\n\nKetuk \"Mulai\" dua kali untuk memastikan.";
      AlertDialog dialog = (new AlertDialog.Builder(this)).setTitle("Mulai Wilayah " + name + "?").setMessage(msg)
            .setPositiveButton("Mulai", (DialogInterface.OnClickListener) null)
            .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).create();
      dialog.setOnShowListener((di) -> {
         Button pos = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
         Button neg = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
         final boolean[] armed = {false};
         pos.setOnClickListener((v) -> {
            if (!armed[0]) {
               armed[0] = true;
               pos.setText("Ketuk sekali lagi");
               return;
            }
            pos.setEnabled(false);
            neg.setEnabled(false);
            pos.setText("Memproses…");
            this.runStartTripKhusus(dialog, t.optLong("id"), includeSales, includePickup);
         });
      });
      dialog.show();
   }

   private void runStartTripKhusus(android.app.Dialog dialog, long ruleId, boolean includeSales, boolean includePickup) {
      this.runStartTripKhusus(dialog, ruleId, includeSales, includePickup, false);
   }

   private void runStartTripKhusus(android.app.Dialog dialog, long ruleId, boolean includeSales, boolean includePickup, boolean keepQueue) {
      SyncSettings cfg = this.syncCfg();
      // Trip lain yang dijalankan bersamaan ("Pilih wilayah") — dibaca di UI thread sebelum ke latar.
      final List<Long> also = new ArrayList<>();
      for (JSONObject st : this.selTrips()) if (st.optLong("id") != ruleId) also.add(st.optLong("id"));
      new Thread(() -> {
         String msg;
         boolean ok = false;
         try {
            JSONObject r = new SyncApi(cfg).startDeliveryTrip(ruleId, includeSales, includePickup, this.tripPickedUuids, keepQueue, also);
            ok = true;
            msg = r.optString("message", "Wilayah dimulai.");
         } catch (SyncApi.SyncException se) {
            String m = se.serverMessage();
            msg = m != null && !m.isEmpty() ? m : "Gagal memulai wilayah (kode " + se.code + ").";
         } catch (Exception e) {
            msg = "Gagal memulai wilayah — periksa koneksi internet.";
         }
         final String fMsg = msg;
         final boolean fOk = ok;
         this.runOnUiThread(() -> {
            if (this.isFinishing() || this.isDestroyed()) return;
            try { dialog.dismiss(); } catch (Exception ignored) {}
            Toast.makeText(this, fMsg, Toast.LENGTH_LONG).show();
            if (fOk) {
               // Order trip masuk lewat tarikan sinkron; kartu kembali ke Strategi (rit dari antrean baru).
               this.strategyPage = 0;
               com.crowja.damiupos.sync.SyncScheduler.syncNow(this.getApplicationContext());
            }
            this.loadData();
            this.loadOtherDevices();
            this.loadTrips();
         });
      }).start();
   }

   /**
    * Total produk yang DIMUAT untuk satu rit, digabung per kapsul (label slug) — order "ambil galon
    * saja" (KEMBALI) tak ikut: tak ada barang yang dibawa berangkat untuk mereka.
    */
   private LinkedHashMap<String, int[]> tripLoadItems(DeliveryPlanner.Trip trip) {
      LinkedHashMap<String, int[]> total = new LinkedHashMap<>();
      for (Transaction s : trip.stops) {
         if (DeliveryPlanner.isPickupOnly(s)) continue;
         for (Object[] r : this.typedRows(s)) {
            String key = typedKey((String) r[0], (String) r[1]);
            int[] v = total.get(key);
            if (v == null) total.put(key, new int[]{(Integer) r[2], (Integer) r[3]});
            else v[0] += (Integer) r[2];
         }
      }
      return total;
   }

   /**
    * Baris peringatan ⏰ di ringkasan Strategi Pengiriman: rit 1 = rit terakhir yang aman untuk order
    * ber-batas antar, atau order diperkirakan terlambat di ritnya — {@link DeliveryPlanner#deadlineRisks}
    * dengan rit 1 berangkat setelah muat (sekarang + DL_LOAD_MIN). Kosong bila semua aman.
    */
   private static String deadlineRiskLines(List<DeliveryPlanner.Trip> trips, double[] depot, long now) {
      StringBuilder sb = new StringBuilder();
      long firstDepart = now + DeliveryPlanner.DL_LOAD_MIN * 60000L;
      for (DeliveryPlanner.DeadlineRisk r : DeliveryPlanner.deadlineRisks(trips, depot[0], depot[1], firstDepart, now)) {
         String name = safe(r.order.getCustomerName());
         boolean target = r.order.isDeliveryDueTarget();
         if (DeliveryPlanner.RISK_LATE.equals(r.status)) {
            sb.append('\n').append(DeadlineText.lateLine(target, name, r.dueMs, r.trip));
         } else if (DeliveryPlanner.RISK_LAST_SAFE.equals(r.status) && r.trip == 1) {
            sb.append('\n').append(DeadlineText.lastSafeLine(target, name, r.dueMs));
         }
      }
      return sb.toString();
   }

   /** Baris badge rincian item rit berikutnya di kartu Strategi Pengiriman ("MIN ×10  BIO ×2"). */
   private void bindStrategyItemBadges(DeliveryPlanner.Trip trip) {
      View scroll = this.findViewById(id.strategyItemBadgesScroll);
      LinearLayout row = (LinearLayout) this.findViewById(id.strategyItemBadges);
      if (scroll == null || row == null) return;
      LinkedHashMap<String, int[]> items = this.tripLoadItems(trip);
      row.removeAllViews();
      for (Map.Entry<String, int[]> e : items.entrySet()) {
         row.addView(this.makeDetailBadge(typedTotalText(e.getKey(), e.getValue()[0], e.getValue()[1]), e.getValue()[1]));
      }
      scroll.setVisibility(items.isEmpty() ? View.GONE : View.VISIBLE);
   }

   /**
    * Pemberhentian rit di kartu Strategi: "1. ⚡ Nama" + badge produk per pelanggan (slug, kapsul
    * yang sama dengan kartu antrean) menggantikan teks "· 1 gal". Order tanpa rincian item jatuh ke
    * badge "N gal"; order ambil-saja ke badge "↩ ambil N gal". Sisanya diringkas "+N lagi…".
    */
   private void bindStrategyStops(DeliveryPlanner.Trip trip, int max) {
      LinearLayout list = (LinearLayout) this.findViewById(id.strategyStopsList);
      TextView more = (TextView) this.findViewById(id.tvStrategyStops);
      if (list == null) {
         if (more != null) more.setText(this.tripLines(trip, max));
         return;
      }
      list.removeAllViews();
      if (this.newQueueUi) {
         // Kartu bernomor di bawahnya sudah menampilkan perhentian; rincian rit tetap lewat "lihat seluruh rit".
         if (more != null) more.setVisibility(View.GONE);
         return;
      }
      int textColor = ContextCompat.getColor(this, R.color.text_primary);
      int n = 0;
      for (Transaction s : trip.stops) {
         if (max > 0 && n >= max) break;
         LinearLayout row = new LinearLayout(this);
         row.setOrientation(LinearLayout.HORIZONTAL);
         row.setGravity(android.view.Gravity.CENTER_VERTICAL);
         row.setPadding(0, this.dp(2f), 0, this.dp(2f));

         TextView name = new TextView(this);
         name.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
         name.setText((n + 1) + ". " + stopPrefix(s) + safe(s.getCustomerName())
               + (DeliveryPlanner.hasGeo(s) ? "" : " 📍❌"));
         name.setTextColor(textColor);
         name.setTextSize(13f);
         name.setMaxLines(1);
         name.setEllipsize(TruncateAt.END);
         row.addView(name);

         LinearLayout badges = new LinearLayout(this);
         badges.setOrientation(LinearLayout.HORIZONTAL);
         if (DeliveryPlanner.isPickupOnly(s)) {
            badges.addView(this.makeDetailBadge(s.isVisitTask() ? "📞 kunjungan" : "↩ ambil " + s.getJumlahGalon() + " gal", 0xFF64748B));
         } else {
            List<Object[]> items = this.typedRows(s);
            if (items.isEmpty()) {
               badges.addView(this.makeDetailBadge(s.getJumlahGalon() + " gal", 0xFF64748B));
            }
            boolean assumed = galonAssumed(s.getGalonTypeSource());
            for (Object[] r : items) {
               badges.addView(this.makeDetailBadge(typedChipText(r, assumed), (Integer) r[3]));
            }
         }
         row.addView(badges);
         list.addView(row);
         n++;
      }
      if (more != null) {
         int rest = trip.stops.size() - n;
         more.setText(rest > 0 ? "+" + rest + " pemberhentian lagi…" : "");
         more.setVisibility(rest > 0 ? View.VISIBLE : View.GONE);
      }
   }

   /** Teks "Muat: MIN ×10 · BIO ×2" untuk daftar seluruh rit. */
   private String tripLoadText(DeliveryPlanner.Trip trip) {
      StringBuilder sb = new StringBuilder();
      for (Map.Entry<String, int[]> e : this.tripLoadItems(trip).entrySet()) {
         if (sb.length() > 0) sb.append(" · ");
         sb.append(typedTotalPlain(e.getKey(), e.getValue()[0]));
      }
      return sb.toString();
   }

   /** Awalan nama di daftar pemberhentian rit: "⏰10:00 " / "🚰10:10 " untuk order ber-Batas Antar aktif (menggantikan
    *  "⚡ " — order itu memang selalu ⚡ juga), "⚡ " untuk prioritas lain, kosong untuk order biasa. */
   private static String stopPrefix(Transaction s) {
      return DeadlineText.prefix(s, System.currentTimeMillis());
   }

   private String tripLines(DeliveryPlanner.Trip t, int max) {
      StringBuilder sb = new StringBuilder();
      int n = 0;

      for(Transaction s : t.stops) {
         if (max > 0 && n >= max) {
            sb.append("\n+").append(t.stops.size() - n).append(" pemberhentian lagi…");
            break;
         }

         if (n > 0) {
            sb.append('\n');
         }

         sb.append(n + 1).append(". ").append(stopPrefix(s)).append(safe(s.getCustomerName())).append(DeliveryPlanner.hasGeo(s) ? "" : " \ud83d\udccd❌").append(" · ").append(DeliveryPlanner.isPickupOnly(s) ? "↩ ambil " : "").append(s.getJumlahGalon()).append(" gal");
         ++n;
      }

      return sb.toString();
   }

   private void showFullStrategy() {
      if (this.strategyTrips != null && !this.strategyTrips.isEmpty()) {
         StringBuilder sb = new StringBuilder();
         SyncSettings cfg = this.syncCfg();
         int maxLoad = cfg.getMaxLoad();
         double[] depot = branchCenter(cfg);
         long now = System.currentTimeMillis();

         for(DeliveryPlanner.Trip t : this.strategyTrips) {
            if (sb.length() > 0) {
               sb.append("\n\n↩ Balik ke cabang, muat galon lagi…\n\n");
            }

            String load = this.tripLoadText(t);
            sb.append("▶ RIT ").append(t.n).append(" — ").append(t.galon).append(" galon").append(maxLoad > 0 ? " / " + maxLoad : "").append(t.overflow ? "  ⚠️ melebihi muatan" : "").append('\n');
            if (!load.isEmpty()) sb.append("📦 Muat: ").append(load).append('\n');
            TripLoadHint hint = TripLoadHint.of(t.stops, maxLoad, depot[0], depot[1], now);
            if (!hint.line.isEmpty()) sb.append(hint.line).append('\n');
            sb.append(this.tripLines(t, 0));
         }

         (new AlertDialog.Builder(this)).setTitle("Strategi Pengiriman (" + this.strategyTrips.size() + " rit)").setMessage(sb.toString()).setPositiveButton("Tutup", (DialogInterface.OnClickListener)null).show();
      }
   }

   private SyncSettings syncCfg() {
      return new SyncSettings(new SettingsDao(DatabaseHelper.getInstance(this)));
   }

   private static double[] branchCenter(SyncSettings cfg) {
      try {
         JSONObject o = new JSONObject(cfg.getBranchCenter());
         return new double[]{o.optDouble("lat", (double)0.0F), o.optDouble("lng", (double)0.0F)};
      } catch (Exception var2) {
         return new double[]{(double)0.0F, (double)0.0F};
      }
   }

   private void startStrategyBlink(MaterialCardView card) {
      if (this.strategyBlink == null || !this.strategyBlink.isStarted()) {
         ValueAnimator anim = ValueAnimator.ofArgb(new int[]{-19712, 587182848});
         anim.setDuration(700L);
         anim.setRepeatMode(2);
         anim.setRepeatCount(-1);
         anim.addUpdateListener(com.crowja.damiupos.util.LowPowerBlink.stepped(4, (a) -> card.setStrokeColor((Integer)a.getAnimatedValue())));
         com.crowja.damiupos.util.LowPowerBlink.track(anim).start();
         this.strategyBlink = anim;
      }
   }

   private void stopStrategyBlink() {
      if (this.strategyBlink != null) {
         this.strategyBlink.cancel();
         this.strategyBlink = null;
      }

   }

   private void applyList(List<Transaction> list) {
      if (this.dragRows != null) {
         this.dragReload = true;   // dimuat ulang begitu kartunya dilepas (endRunDrag)
         return;
      }
      this.consumeFailResult();
      if (this.isRunning()) {
         HashSet<Long> alive = new HashSet();

         for(Transaction t : list) {
            alive.add(t.getId());
         }

         List<Long> gone = new ArrayList();

         for(Long id : this.runningIds) {
            if (!alive.contains(id) && !FailingStops.contains(id)) {
               gone.add(id);
            }
         }

         if (!gone.isEmpty()) {
            // Dulu dibuang DIAM-DIAM: kurir tetap mengantar order yang di tengah jalan dijadwalkan
            // ulang / dibatalkan / dipindah pihak lain (kasus Heni 2026-10-17). Sekarang alarm + alasan.
            StringBuilder why = new StringBuilder();
            for(Long id : gone) {
               String[] r = this.dao.runGoneReason(id);
               if (r[1] != null) {
                  why.append("• ").append(r[0]).append(" — ").append(r[1]).append('\n');
                  this.dao.dropFromRun(id);   // berubah di pihak lain → jangan dorong balik versi HP ini
               } else {
                  this.dao.stopDelivery(id);
               }
            }

            this.runningIds.removeAll(gone);
            this.persistRunning();
            SyncScheduler.syncNow(this.getApplicationContext());
            if (why.length() > 0) this.showRunCancelledAlarm(why.toString());
         }
      }

      // 🛣️ Kirim Sejalur DULUAN: rencananya bisa MEMULAI rit (absorbPendingRunAdds membuang titipan bila
      // tak ada rit berjalan) dan menyerap sendiri order sejalur yang baru tersinkron — tanpa reroute otomatis.
      if (!this.isRunning()) this.clearRunManual();   // rit habis selagi layar tertutup
      boolean sejalurAdded = this.absorbSejalurPlan(list);
      boolean absorbed = this.absorbPendingRunAdds(list);
      if (this.autoAddNewOrders(list)) absorbed = true;
      this.syncRunManual(list);
      List<Transaction> ordered = this.buildStrategyOrderedList(list);
      this.adapter.setData(ordered);
      this.renderStrategy(ordered);
      this.applyRunModeChrome(list);
      if (sejalurAdded && this.rv != null) {
         this.rv.scrollToPosition(0);
      }
      if (absorbed) {
         this.autoRerouteAfterAdd();
      }
      this.setTabCount(0, list.size());
      this.absorbPendingRemoteComplete(list);
      if (this.selectionMode) {
         if (list.isEmpty()) {
            this.exitSelectionMode();
         } else {
            HashSet<Long> alive = new HashSet();

            for(Transaction t : list) {
               alive.add(t.getId());
            }

            this.selectedIds.retainAll(alive);
            this.updateSelectionUi();
         }
      }

   }

   /**
    * Urutan "Antrian Saya" untuk kartu — BUKAN cuma void-pending di akhir seperti dulu, tapi
    * mengikuti urutan rute optimal ({@link DeliveryPlanner#plan}) yang sama dengan kartu Strategi
    * Pengiriman, supaya urutan yang kurir LIHAT selalu cocok dengan urutan yang disarankan sistem.
    * Order dengan permintaan void tertunda selalu diletakkan di akhir (tak ikut dihitung rute).
    */
   private List<Transaction> buildStrategyOrderedList(List<Transaction> list) {
      if (list == null || list.isEmpty()) return new ArrayList<>();
      List<Transaction> planned = new ArrayList<>();
      List<Transaction> voidPending = new ArrayList<>();
      for (Transaction t : list) {
         (t.hasPendingVoidRequest() ? voidPending : planned).add(t);
      }
      List<Transaction> ordered = new ArrayList<>(list.size());
      if (!planned.isEmpty()) {
         SyncSettings cfg = this.syncCfg();
         int maxLoad = cfg.getMaxLoad();
         double[] depot = branchCenter(cfg);
         for (DeliveryPlanner.Trip trip : DeliveryPlanner.plan(planned, maxLoad, depot[0], depot[1], 0)) {
            ordered.addAll(trip.stops);
         }
      }
      // Rit berjalan: pemberhentiannya di atas menurut rute server, baru antrean yang menunggu.
      if (this.isRunning()) {
         List<Transaction> running = new ArrayList<>();
         List<Transaction> waiting = new ArrayList<>();
         for (Transaction t : ordered) (this.runningIds.contains(t.getId()) ? running : waiting).add(t);
         ordered = new ArrayList<>(this.runOrdered(DeliveryPlanner.runRouteOrder(running)));
         ordered.addAll(waiting);
      }
      ordered.addAll(voidPending);
      return ordered;
   }

   /** Dipanggil dari {@link #strategyResortTicker} tiap menit — susun ulang urutan rute TANPA
    *  memuat ulang data dari DB, karena hanya posisi kurir yang berubah, bukan isi antreannya. */
   private void reapplyStrategyOrder() {
      if (this.isFinishing() || this.isDestroyed() || this.adapter == null || this.adapter.data == null
            || this.adapter.data.isEmpty()) {
         return;
      }
      this.applyList(new ArrayList<>(this.adapter.data));
   }

   private void refreshProductIndex() {
      Map<String, Product> map = new HashMap();

      try {
         for(Product p : this.productDao.getAll()) {
            String k = normProductName(p.getName());
            if (!k.isEmpty()) {
               map.put(k, p);
            }
         }
      } catch (Exception var5) {
      }

      this.productByName = map;
   }

   private static String normProductName(String s) {
      return s == null ? "" : s.trim().replaceAll("\\s+", " ").toLowerCase(Locale.getDefault());
   }

   /** Label kapsul baris 🍶 botol galon yang dibeli — bukan jenis air, tak pernah diberi tag jenis galon. */
   static final String BOTTLE_CHIP = "🍶 Botol";

   /** Kapsul ini baris botol galon (lokal "🍶 Botol" atau teks server "Botol Galon …")? */
   static boolean isBottleChip(String label) {
      if (label == null) return false;
      String l = label.trim();
      return l.startsWith(BOTTLE_CHIP) || l.toLowerCase(Locale.ROOT).startsWith("botol gal");
   }

   private String chipLabel(TransactionItem it) {
      if (it.isBottle()) return BOTTLE_CHIP;
      Product p = (Product)this.productByName.get(normProductName(it.productName));
      String slug = p != null ? p.getSlug() : null;
      if (slug != null && !slug.trim().isEmpty()) {
         return slug.trim();
      } else {
         String nm = it.productName != null ? it.productName.trim() : "";
         if (nm.isEmpty()) {
            return "Galon";
         } else {
            return nm.length() <= 10 ? nm : nm.substring(0, 10).trim() + "…";
         }
      }
   }

   private int chipColor(TransactionItem it) {
      Product p = (Product)this.productByName.get(normProductName(it.productName));
      if (p != null && p.getColor() != null && !p.getColor().trim().isEmpty()) {
         try {
            return Color.parseColor(p.getColor().trim());
         } catch (IllegalArgumentException var4) {
         }
      }

      return TransactionAdapter.paletteColor(it.productName);
   }

   static int chipTextColor(int bg) {
      double lum = (0.299 * (double)Color.red(bg) + 0.587 * (double)Color.green(bg) + 0.114 * (double)Color.blue(bg)) / (double)255.0F;
      return lum > 0.65 ? -14735049 : -1;
   }

   /** uuid order → slug trip ("WIL-KAM") se-cabang, dari /api/devices/queue-all (trip_slugs). */
   private final java.util.Map<String, String> tripSlugs = new java.util.concurrent.ConcurrentHashMap<>();
   private static final int TRIP_CHIP_BG = 0xFF6D28D9;

   /** Tambahkan badge slug trip di belakang chip produk (bila order di wilayah khusus). */
   private void appendTripChip(LinearLayout box, String uuid) {
      // Kartu didaur ulang: chip trip dari bind sebelumnya masih terlihat → badge dobel. Sembunyikan dulu.
      for (int i = 0; i < box.getChildCount(); i++) {
         View ch = box.getChildAt(i);
         if ("trip".equals(ch.getTag())) { ch.setVisibility(View.GONE); ch.setTag(null); }
      }
      String slug = uuid != null ? this.tripSlugs.get(uuid) : null;
      if (slug == null || slug.isEmpty()) return;
      int shown = 0;
      for (int i = 0; i < box.getChildCount(); i++) if (box.getChildAt(i).getVisibility() == View.VISIBLE) shown = i + 1;
      for (int i = shown; i < box.getChildCount(); i++) box.getChildAt(i).setVisibility(View.GONE);
      TextView chip = this.chipAt(box, shown);
      chip.setTag("trip");
      chip.setText("🗓 " + slug);
      chip.setTextColor(chipTextColor(TRIP_CHIP_BG));
      ((GradientDrawable) chip.getBackground()).setColor(TRIP_CHIP_BG);
      chip.setVisibility(View.VISIBLE);
      box.setVisibility(View.VISIBLE);
   }

   /** ⏰ Badge batas antar: merah bila ≤10 menit lagi (atau sudah lewat) jam berangkat paling lambat,
    *  else kuning tua. Teks putih lewat chipTextColor — kontras ≥4,5:1 untuk keduanya. */
   private static final int DEADLINE_CHIP_BG = 0xFF92400E;
   private static final int DEADLINE_CHIP_URGENT_BG = 0xFFB71C1C;
   /** 🚰 Target air habis: biru tetap, tidak pernah merah (bukan janji ke pelanggan). */
   private static final int TARGET_CHIP_BG = 0xFF075985;

   /**
    * Kapsul "⏰ 10:00 · brkt ≤09:31" atau "🚰 Air habis · target 10:10 · brkt ≤09:31" ({@link DeadlineText#badge}) di kartu
    * Antrian Saya, Perangkat Lain, Pesanan Terbuka, Antrean Lain (terpandu), dan Lihat Antrian Perangkat Lain bila order
    * ber-Batas Antar aktif, else GONE (tiap bind menyetel visibilitas, teks, dan warna → aman untuk kartu daur ulang). Barisnya
    * SENDIRI (tvDeadline), bukan chip di belakang kapsul produk: baris chip satu baris tanpa gulir, jadi
    * chip paling belakang dipotong "…" — justru jam berangkatnya yang hilang.
    */
   static void bindDeadlineBadge(TextView tv, Transaction t) {
      if (tv == null) return;
      long now = System.currentTimeMillis();
      if (t.isBeforeNotBefore(now)) {
         // ⏳ Kirim mulai (permintaan pelanggan) belum tiba — merah: JANGAN diantar dulu.
         tv.setText("⏳ JANGAN DIANTAR — kirim mulai " + notBeforeLabel(t.getDeliveryNotBefore()));
         tv.setTextColor(0xFFFFFFFF);
         tv.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFB71C1C));
         tv.setVisibility(View.VISIBLE);
         return;
      }
      if (!DeliveryPlanner.deadlineActive(t, now)) {
         tv.setVisibility(View.GONE);
         return;
      }
      long by = DeliveryPlanner.deadlineRankMillis(t);
      boolean target = t.isDeliveryDueTarget();
      int bg = target ? TARGET_CHIP_BG : DeadlineText.urgent(false, by, now) ? DEADLINE_CHIP_URGENT_BG : DEADLINE_CHIP_BG;
      tv.setText(DeadlineText.badge(target, DeliveryPlanner.dueMillis(t), by));
      tv.setTextColor(chipTextColor(bg));
      tv.setBackgroundTintList(android.content.res.ColorStateList.valueOf(bg));
      tv.setVisibility(View.VISIBLE);
   }

   /**
    * Baris JSON antrean perangkat lain (Reports::shapeQueueRow) → Transaction sementara berisi kolom yang dibaca
    * {@link #bindDeadlineBadge} saja, supaya aturan "batas aktif"-nya sama persis dengan Antrian Saya. Kunci yang tak ada
    * (server lama) = tanpa lencana.
    */
   static Transaction deadlineView(JSONObject q) {
      Transaction t = new Transaction();
      t.setType(q.optBoolean("pickup_only", false) ? Transaction.TYPE_KEMBALI : Transaction.TYPE_JUAL);
      t.setPriorityLevel(q.optInt("order_priority_level", 0));
      t.setDeliveryDueAt(strJson(q, "delivery_due_at"));
      t.setDeliveryDepartBy(strJson(q, "delivery_depart_by"));
      t.setDeliveryDueTarget(!q.isNull("air_habis"));
      JSONObject nb = q.optJSONObject("not_before");
      long ts = nb != null ? nb.optLong("ts", 0L) : 0L;
      if (ts > 0L) t.setDeliveryNotBefore(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date(ts * 1000L)));
      return t;
   }

   private void bindProductChips(LinearLayout box, Transaction t) {
      this.bindProductChipsBase(box, t);
      if (this.tripSlugs.isEmpty()) return;
      String u = t.getSyncUuid();
      if ((u == null || u.isEmpty()) && t.getId() > 0) u = this.dao.getSyncUuidById(t.getId());
      this.appendTripChip(box, u);
   }

   private void bindProductChipsBase(LinearLayout box, Transaction t) {
      List<TransactionItem> items = t.getItems();
      if (items != null && !items.isEmpty()) {
         int shown = 0;
         int hidden = 0;

         boolean assumed = galonAssumed(t.getGalonTypeSource());
         for (Object[] r : this.typedRows(t)) {
            if (shown >= 4) {
               ++hidden;
            } else {
               TextView chip = this.chipAt(box, shown);
               chip.setTag(null);   // bekas chip trip kartu daur ulang → jangan ikut disembunyikan appendTripChip
               int bg = (Integer) r[3];
               chip.setText(typedChipText(r, assumed));
               chip.setEllipsize(chip.getText() instanceof android.text.Spanned ? null : TruncateAt.END);
               chip.setTextColor(chipTextColor(bg));
               ((GradientDrawable)chip.getBackground()).setColor(bg);
               chip.setVisibility(0);
               ++shown;
            }
         }

         if (hidden > 0) {
            TextView more = this.chipAt(box, shown);
            more.setTag(null);
            int bg = -6511697;
            more.setText("+" + hidden);
            more.setTextColor(chipTextColor(bg));
            ((GradientDrawable)more.getBackground()).setColor(bg);
            more.setVisibility(0);
            ++shown;
         }

         for(int i = shown; i < box.getChildCount(); ++i) {
            box.getChildAt(i).setVisibility(8);
         }

         box.setVisibility(shown > 0 ? 0 : 8);
      } else {
         // Tanpa item (mis. Ambil Galon): chip sisa kartu daur ulang ikut disembunyikan.
         for (int i = 0; i < box.getChildCount(); i++) box.getChildAt(i).setVisibility(8);
         box.setVisibility(8);
      }
   }

   /** Badge "Detail Transaksi" Preview — cermin PERSIS chipAt() (kapsul produk kartu Antrean
    *  Delivery), bukan Material Chip: satu-satunya cara dua badge yang mestinya kembar ("MIN ×1" di
    *  kartu, "MIN ×1" di Preview) benar-benar terlihat identik ukurannya. */
   private TextView makeDetailBadge(CharSequence label, int bg) {
      TextView chip = new TextView(this);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
      lp.setMarginEnd(this.dp(6f));
      chip.setLayoutParams(lp);
      chip.setTextSize(11f);
      chip.setTypeface(chip.getTypeface(), 1);
      chip.setPadding(this.dp(8f), this.dp(3f), this.dp(8f), this.dp(3f));
      chip.setMaxLines(1);
      chip.setEllipsize(TruncateAt.END);
      GradientDrawable bgDrawable = new GradientDrawable();
      bgDrawable.setShape(0);
      bgDrawable.setCornerRadius(this.dp(10f));
      bgDrawable.setColor(bg);
      chip.setBackground(bgDrawable);
      chip.setText(label);
      chip.setTextColor(chipTextColor(bg));
      if (label instanceof android.text.Spanned) chip.setEllipsize(null);   // tag jenis galon — lihat typedRows
      return chip;
   }

   private TextView chipAt(LinearLayout box, int i) {
      if (i < box.getChildCount()) {
         return (TextView)box.getChildAt(i);
      } else {
         TextView chip = new TextView(this);
         LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
         lp.setMarginEnd(this.dp(6.0F));
         chip.setLayoutParams(lp);
         chip.setTextSize(11.0F);
         chip.setTypeface(chip.getTypeface(), 1);
         chip.setPadding(this.dp(8.0F), this.dp(3.0F), this.dp(8.0F), this.dp(3.0F));
         chip.setMaxLines(1);
         chip.setEllipsize(TruncateAt.END);
         GradientDrawable bg = new GradientDrawable();
         bg.setShape(0);
         bg.setCornerRadius((float)this.dp(10.0F));
         chip.setBackground(bg);
         box.addView(chip);
         return chip;
      }
   }

   private boolean isRunning() {
      return !this.runningIds.isEmpty();
   }

   private void persistRunning() {
      if (this.runningIds.isEmpty()) this.clearRunManual();   // rit selesai / dibatalkan → rit berikutnya otomatis lagi
      (new SettingsDao(DatabaseHelper.getInstance(this))).setDeliveryRunningTrxIds(this.runningIds);
      PickupNearbyMonitor.recheck();   // rit mulai/berubah/selesai → peringatan galon kembali aktif/berhenti
   }

   private void clearRunning() {
      this.runningIds.clear();
      this.persistRunning();
      // Kurir membatalkan rit ("Ganti pengiriman") → rencana Kirim Sejalur yang menunggu sinkron juga
      // batal; jangan sampai rit dimulai ulang sendiri begitu order perangkat lain tiba.
      (new SettingsDao(DatabaseHelper.getInstance(this))).setSejalurPending("");
      this.setSejalurOrder(null);
   }

   private void startRun(Transaction t) {
      if (t != null) {
         if (t.isOpenDispatch()) {
            this.claimOpenDispatchThenRun(t);
         } else if (!this.maybeBlockUnderfilledRit(t)) {
            this.doStartRun(t);
         }
      }
   }

   private boolean maybeBlockUnderfilledRit(Transaction t) {
      int maxLoad = this.syncCfg().getMaxLoad();
      if (maxLoad <= 0) {
         return false;
      } else if (this.isRunning()) {
         return false;
      } else {
         int load = isPickupOnly(t) ? 0 : Math.max(0, t.getJumlahGalon());
         if (load >= maxLoad) {
            return false;
         } else {
            List<Transaction> rec = this.recommendRit(t, maxLoad);
            if (rec.size() <= 1) {
               return false;
            } else {
               int recGalon = 0;

               for(Transaction s : rec) {
                  recGalon += isPickupOnly(s) ? 0 : Math.max(0, s.getJumlahGalon());
               }

               (new AlertDialog.Builder(this)).setIcon(17301659).setTitle("Muatan masih longgar").setView(this.stopsDialogView("Order ini hanya " + load + " galon dari muatan " + maxLoad + " galon. Berangkat sekarang berarti bolak-balik ke cabang lagi untuk sisa antrean.\n\nStrategi Pengiriman menyarankan " + rec.size() + " order sekaligus (" + recGalon + " dari " + maxLoad + " galon):", rec, null)).setPositiveButton("▶ Jalankan " + rec.size() + " order", (d, w) -> this.doStartRuns(rec)).setNeutralButton("Pilih sendiri", (d, w) -> {
                  this.enterSelectionMode();
                  if (this.selectionMode) {
                     this.toggleSelected(t);
                     this.adapter.notifyDataSetChanged();
                  }

               }).setNegativeButton("Tetap 1 order", (d, w) -> this.doStartRun(t)).show();
               return true;
            }
         }
      }
   }

   private List<Transaction> recommendRit(Transaction seed, int maxLoad) {
      List<Transaction> out = new ArrayList();
      out.add(seed);
      int load = isPickupOnly(seed) ? 0 : Math.max(0, seed.getJumlahGalon());
      List<Transaction> ordered = new ArrayList();
      if (this.strategyTrips != null) {
         for(DeliveryPlanner.Trip trip : this.strategyTrips) {
            ordered.addAll(trip.stops);
         }
      }

      if (ordered.isEmpty()) {
         ordered = this.adapter.data;
      }

      for(Transaction o : ordered) {
         if (o != null && o.getId() != seed.getId() && !o.isOpenDispatch()) {
            int l = isPickupOnly(o) ? 0 : Math.max(0, o.getJumlahGalon());
            if (load + l <= maxLoad) {
               out.add(o);
               load += l;
            }
         }
      }

      return out;
   }

   /**
    * Isi dialog konfirmasi jalan rit: teks pembuka, lalu satu baris per order — "1. ⚡ Nama (2 galon)"
    * diikuti badge produk (slug, digabung per produk) — lalu teks penutup. Menggantikan daftar teks
    * polos supaya kurir langsung melihat APA yang dibawa ke tiap pelanggan.
    */
   private View stopsDialogView(String before, List<Transaction> stops, String after) {
      int textColor = ContextCompat.getColor(this, R.color.text_primary);
      LinearLayout root = new LinearLayout(this);
      root.setOrientation(LinearLayout.VERTICAL);
      int pad = this.dp(20.0F);
      root.setPadding(pad, this.dp(8.0F), pad, 0);
      if (before != null && !before.isEmpty()) {
         TextView tv = new TextView(this);
         tv.setText(before);
         tv.setTextSize(14.0F);
         tv.setTextColor(textColor);
         tv.setPadding(0, 0, 0, this.dp(8.0F));
         root.addView(tv);
      }
      for (int i = 0; i < stops.size(); ++i) root.addView(this.stopRow(i + 1, stops.get(i)));
      if (after != null && !after.isEmpty()) {
         TextView tv = new TextView(this);
         tv.setText(after);
         tv.setTextSize(14.0F);
         tv.setTextColor(textColor);
         tv.setPadding(0, this.dp(8.0F), 0, 0);
         root.addView(tv);
      }
      ScrollView scroll = new ScrollView(this);
      scroll.addView(root);
      return scroll;
   }

   /** "1. ⚡ Nama (2 galon)" + badge produknya. */
   private View stopRow(int no, Transaction t) {
      LinearLayout row = new LinearLayout(this);
      row.setOrientation(LinearLayout.HORIZONTAL);
      row.setGravity(android.view.Gravity.CENTER_VERTICAL);
      row.setPadding(0, this.dp(3.0F), 0, this.dp(3.0F));
      TextView name = new TextView(this);
      name.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1.0F));
      name.setText(no + ". " + stopPrefix(t) + safe(t.getCustomerName())
            + " (" + (isPickupOnly(t) ? "↩ ambil " : "") + t.getJumlahGalon() + " galon)");
      name.setTextSize(14.0F);
      name.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
      row.addView(name);
      LinearLayout badges = new LinearLayout(this);
      badges.setOrientation(LinearLayout.HORIZONTAL);
      badges.setPadding(this.dp(6.0F), 0, 0, 0);
      if (!isPickupOnly(t)) {
         boolean assumed = galonAssumed(t.getGalonTypeSource());
         for (Object[] r : this.typedRows(t)) {
            badges.addView(this.makeDetailBadge(typedChipText(r, assumed), (Integer) r[3]));
         }
      }
      row.addView(badges);
      return row;
   }

   private String numberedNames(List<Transaction> stops) {
      StringBuilder sb = new StringBuilder();

      for(int i = 0; i < stops.size(); ++i) {
         Transaction s = (Transaction)stops.get(i);
         if (i > 0) {
            sb.append('\n');
         }

         sb.append(i + 1).append(". ").append(stopPrefix(s)).append(safe(s.getCustomerName())).append(" · ").append(isPickupOnly(s) ? "↩ ambil " : "").append(s.getJumlahGalon()).append(" gal");
      }

      return sb.toString();
   }

   // ============================ ▶ Lembar mulai rit dari kartu Strategi ============================

   /** Lembar ▶ Jalankan Rit 1 yang sedang terbuka (ketukan ganda tak boleh membuka dua). */
   @Nullable
   private AlertDialog startSheet;

   /** Isian kurir di lembar ▶, dibawa saat lembarnya digambar ulang karena antrean berubah. */
   private static final class StartDraft {
      /** Hanya jumlah yang diubah kurir, per produk & jenis. */
      final Map<String, Integer> budget = new HashMap<>();
      boolean pickup;
      boolean autoAdd;
      /** Pesanan yang sudah ada sejak lembarnya pertama dibuka, atau pernah tampil di dalamnya. */
      final HashSet<Long> seen = new HashSet<>();
   }

   /**
    * ▶ di kartu Strategi: SATU lembar (isi rit, muatan, jarak) lalu Jalankan. Membuka lembar tidak menulis apa pun; semua
    * pemeriksaan sebelum jalan ada di {@link #doStartRuns}.
    */
   private void runStrategyTrip(@Nullable StartDraft draft) {
      if (this.startSheet != null && this.startSheet.isShowing()) return;
      this.startSeen = null;
      if (this.strategyTrips == null || this.strategyTrips.isEmpty()) {
         Toast.makeText(this, "Strategi belum tersedia.", 0).show();
         return;
      }
      // strategyTrips bisa basi (renderStrategy tak mengosongkannya saat antrean habis).
      final List<Transaction> trip = this.liveStops(((DeliveryPlanner.Trip) this.strategyTrips.get(0)).stops);
      if (trip.isEmpty()) {
         Toast.makeText(this, "Pesanan rit ini sudah tidak ada di antrean.", 1).show();
         this.loadData();
         return;
      }
      final SettingsDao sdao = new SettingsDao(DatabaseHelper.getInstance(this));
      final SyncSettings cfg = this.syncCfg();
      final int maxLoad = cfg.getMaxLoad();
      final double[] depot = branchCenter(cfg);
      long now = System.currentTimeMillis();
      List<Transaction> early = new ArrayList<>();
      for (Transaction t : trip) if (this.notYetDue(t, now)) early.add(t);
      List<Transaction> stops = trip;
      if (!early.isEmpty()) {
         // Tempat yang belum waktunya diisi pesanan rit berikutnya yang sudah waktunya.
         List<Transaction> later = new ArrayList<>();
         for (int i = 1; i < this.strategyTrips.size(); i++) later.addAll(((DeliveryPlanner.Trip) this.strategyTrips.get(i)).stops);
         List<Transaction> all = new ArrayList<>(trip), notYet = new ArrayList<>(early);
         for (Transaction t : this.liveStops(later)) {
            all.add(t);
            if (this.notYetDue(t, now)) notYet.add(t);
         }
         stops = RunLoadLogic.startStops(trip, all, notYet, maxLoad, depot[0], depot[1], now);
      }
      // Lembar ini bisa terbuka lama selama galon dimuat: pesanan yang masuk sesudahnya ikut rit otomatis kalau dicentang.
      final HashSet<Long> seen = new HashSet<>();
      if (draft != null) seen.addAll(draft.seen);
      else for (Transaction t : this.adapter.data) if (t != null) seen.add(t.getId());
      for (Transaction t : trip) seen.add(t.getId());
      for (Transaction t : stops) seen.add(t.getId());
      final Map<String, Integer> colors = new HashMap<>();
      final List<RunLoadLogic.Row<Transaction>> rows = new ArrayList<>();
      for (Transaction t : stops) rows.add(this.loadRow(t, colors));
      final LinkedHashMap<String, Integer> totals = RunLoadLogic.totals(rows);
      final int pickups = RunLoadLogic.pickups(rows);
      final int grey = ContextCompat.getColor(this, R.color.text_secondary);

      int pad = this.dp(20f);
      LinearLayout root = new LinearLayout(this);
      root.setOrientation(LinearLayout.VERTICAL);
      // Muatan di luar bagian yang digulir: tetap terlihat saat jumlahnya diubah di bawah.
      final TextView head = this.sheetText("", 16f, grey);
      head.setTypeface(null, android.graphics.Typeface.BOLD);
      head.setPadding(pad, this.dp(8f), pad, this.dp(6f));
      root.addView(head);
      LinearLayout box = new LinearLayout(this);
      box.setOrientation(LinearLayout.VERTICAL);
      box.setPadding(pad, 0, pad, this.dp(4f));
      ScrollView sv = new ScrollView(this);
      sv.addView(box);
      root.addView(sv);

      if (maxLoad <= 0) {
         box.addView(this.sheetText("⚠️ Muatan Max belum diatur admin. Seluruh antrean dianggap satu rit.", 13f, SejalurFlow.C_DANGER));
      }
      final LinearLayout list = new LinearLayout(this);
      list.setOrientation(LinearLayout.VERTICAL);
      box.addView(list);
      final TextView empty = this.sheetText("", 13f, SejalurFlow.C_DANGER);
      box.addView(empty);
      if (!early.isEmpty() && !stops.containsAll(early)) {
         StringBuilder sb = new StringBuilder();
         for (Transaction t : early) {
            sb.append(sb.length() == 0 ? "⏳ Belum waktunya, tidak ikut: " : ", ").append(safe(t.getCustomerName()))
                  .append(" (mulai ").append(startsLabel(t, now)).append(')');
         }
         box.addView(this.sheetText(sb.toString(), 13f, grey));
      }

      // Muatan per produk + isian jumlahnya.
      LinearLayout loadRow = new LinearLayout(this);
      loadRow.setOrientation(LinearLayout.HORIZONTAL);
      loadRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
      final LinearLayout badges = new LinearLayout(this);
      badges.setOrientation(LinearLayout.HORIZONTAL);
      android.widget.HorizontalScrollView badgeScroll = new android.widget.HorizontalScrollView(this);
      badgeScroll.setHorizontalScrollBarEnabled(false);
      badgeScroll.addView(badges);
      loadRow.addView(badgeScroll, new LinearLayout.LayoutParams(0, -2, 1f));
      final TextView edit = this.sheetText("Ubah jumlah ▾", 13f, SejalurFlow.C_TEXT);
      edit.setTypeface(null, android.graphics.Typeface.BOLD);
      edit.setPadding(this.dp(8f), this.dp(12f), 0, this.dp(12f));
      loadRow.addView(edit);
      loadRow.setVisibility(totals.isEmpty() ? View.GONE : View.VISIBLE);
      box.addView(loadRow);
      final LinearLayout amounts = new LinearLayout(this);
      amounts.setOrientation(LinearLayout.VERTICAL);
      amounts.addView(this.sheetText("Kurangi kalau muatan tak cukup. Pesanan yang tak muat dilewati.", 13f, grey));
      final LinkedHashMap<String, EditText> inputs = this.addLoadInputs(amounts, totals, colors);
      boolean edited = false;
      if (draft != null) {
         for (Map.Entry<String, Integer> e : draft.budget.entrySet()) {
            EditText et = inputs.get(e.getKey());
            if (et == null) continue;
            et.setText(String.valueOf(e.getValue()));
            edited = true;
         }
      }
      final java.util.function.Consumer<Boolean> showAmounts = on -> {
         amounts.setVisibility(on ? View.VISIBLE : View.GONE);
         edit.setText(on ? "Ubah jumlah ▴" : "Ubah jumlah ▾");
      };
      showAmounts.accept(edited);
      edit.setOnClickListener(v -> showAmounts.accept(amounts.getVisibility() != View.VISIBLE));
      box.addView(amounts);

      final CheckBox cbPickup = new CheckBox(this);
      cbPickup.setText("↩ Ambil Galon Saja (" + pickups + ")");
      cbPickup.setChecked(pickups > 0 && draft != null && draft.pickup);
      cbPickup.setVisibility(pickups > 0 ? View.VISIBLE : View.GONE);
      box.addView(cbPickup);
      final CheckBox cbAuto = new CheckBox(this);
      cbAuto.setText("Pesanan baru ikut rit ini otomatis");
      cbAuto.setChecked(draft != null ? draft.autoAdd : sdao.isDeliveryRunAutoAdd());
      box.addView(cbAuto);
      final TextView km = this.sheetText("", 14f, SejalurFlow.C_TEXT);
      box.addView(km);
      final TextView far = this.sheetText("", 13f, SejalurFlow.C_DANGER);
      box.addView(far);
      final TextView note = this.sheetText("", 13f, grey);
      box.addView(note);

      final AlertDialog dlg = (new AlertDialog.Builder(this)).setTitle("▶ Jalankan Rit 1").setView(root)
            .setPositiveButton("▶ Jalankan", (DialogInterface.OnClickListener) null)
            .setNeutralButton("Jalankan & Navigasi", (DialogInterface.OnClickListener) null)
            .setNegativeButton("Batal", (d, w) -> this.cancelStart())
            .create();
      dlg.setOnCancelListener(d -> this.cancelStart());
      final List<RunLoadLogic.Row<Transaction>> picked = new ArrayList<>();
      final Runnable refresh = () -> {
         Map<String, Integer> budget = readLoadInputs(inputs);
         picked.clear();
         if (budget != null) picked.addAll(RunLoadLogic.pick(rows, budget, cbPickup.isChecked()));
         int galon = RunLoadLogic.galon(picked);
         boolean over = RunLoadLogic.over(galon, maxLoad);
         head.setText(RunLoadLogic.headline(picked.size(), galon, maxLoad) + (over ? "\n" + RunLoadLogic.overLine(galon, maxLoad) : ""));
         head.setTextColor(over ? SejalurFlow.C_DANGER : SejalurFlow.C_TEXT);
         list.removeAllViews();
         List<Transaction> orders = ordersOf(picked);
         for (int i = 0; i < orders.size(); i++) list.addView(this.stopRow(i + 1, orders.get(i)));
         badges.removeAllViews();
         for (Map.Entry<String, Integer> e : RunLoadLogic.totals(picked).entrySet()) {
            int bg = colors.get(e.getKey());
            badges.addView(this.makeDetailBadge(typedTotalText(e.getKey(), e.getValue(), bg), bg));
         }
         empty.setVisibility(picked.isEmpty() ? View.VISIBLE : View.GONE);
         empty.setText(budget == null ? "Jumlah galon tidak valid."
               : pickups > 0 && !cbPickup.isChecked() && pickups == rows.size()
                     ? "Rit ini hanya ambil galon. Centang Ambil Galon Saja untuk menjalankan."
                     : "Tak ada pesanan yang muat dengan jumlah ini.");
         TripLoadHint hint = TripLoadHint.of(orders, maxLoad, depot[0], depot[1], System.currentTimeMillis());
         km.setText(hint.line);
         km.setVisibility(hint.line.isEmpty() ? View.GONE : View.VISIBLE);
         far.setText(hint.warning);
         far.setVisibility(hint.warning.isEmpty() ? View.GONE : View.VISIBLE);
         note.setText(RunLoadLogic.startNote(picked.size() - RunLoadLogic.pickups(picked)));
         Button pos = dlg.getButton(AlertDialog.BUTTON_POSITIVE), nav = dlg.getButton(AlertDialog.BUTTON_NEUTRAL);
         if (pos != null) {
            pos.setText("▶ Jalankan (" + picked.size() + ")");
            pos.setEnabled(!picked.isEmpty());
         }
         if (nav != null) nav.setEnabled(!picked.isEmpty());
      };
      cbPickup.setOnCheckedChangeListener((b, on) -> refresh.run());
      for (final EditText et : inputs.values()) {
         et.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int n) {}
            public void onTextChanged(CharSequence c, int a, int b, int n) {}
            public void afterTextChanged(Editable e) {
               refresh.run();
               // Daftar di atasnya memendek → isiannya jangan sampai tergulir keluar layar.
               et.post(() -> et.requestRectangleOnScreen(new android.graphics.Rect(0, 0, et.getWidth(), et.getHeight())));
            }
         });
      }
      final boolean[] fired = {false};
      final java.util.function.Consumer<Boolean> go = nav -> {
         if (fired[0] || picked.isEmpty()) return;
         fired[0] = true;
         List<Transaction> orders = ordersOf(picked);
         dlg.dismiss();
         if (this.isRunning()) {
            Toast.makeText(this, "Rit lain sudah berjalan. Pakai ➕ Tambah ke Rit.", 1).show();
            return;
         }
         // Lembar bisa terbuka lama selama galon dimuat: baca ulang isinya sebelum jalan.
         List<Transaction> live = this.liveStops(orders);
         boolean same = live.size() == picked.size();
         for (int i = 0; same && i < live.size(); i++) same = this.loadRow(live.get(i), new HashMap<>()).sameLoad(picked.get(i));
         if (!same) {
            StartDraft d = new StartDraft();
            Map<String, Integer> budget = readLoadInputs(inputs);
            if (budget != null) {
               for (Map.Entry<String, Integer> e : budget.entrySet()) {
                  if (!e.getValue().equals(totals.get(e.getKey()))) d.budget.put(e.getKey(), e.getValue());
               }
            }
            d.pickup = cbPickup.isChecked();
            d.autoAdd = cbAuto.isChecked();
            d.seen.addAll(seen);
            Toast.makeText(this, "Antrean berubah. Cek lagi isi ritnya sebelum jalan.", 1).show();
            this.loadData();
            if (!this.isRunning()) this.runStrategyTrip(d);
            return;
         }
         sdao.setDeliveryRunAutoAdd(cbAuto.isChecked());
         this.navAfterStartAt = nav ? System.currentTimeMillis() : 0L;
         this.startSeen = seen;
         this.doStartRuns(live);
      };
      dlg.setOnShowListener(di -> {
         dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> go.accept(false));
         dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> go.accept(true));
         refresh.run();
      });
      refresh.run();
      dlg.setCanceledOnTouchOutside(false);   // tersenggol saat memuat galon → isiannya jangan hilang
      this.startSheet = dlg;
      dlg.show();
   }

   private TextView sheetText(String text, float sp, int color) {
      TextView tv = new TextView(this);
      tv.setText(text);
      tv.setTextSize(sp);
      tv.setTextColor(color);
      tv.setPadding(0, this.dp(4f), 0, this.dp(4f));
      return tv;
   }

   /**
    * Baris terbaru pesanan ini dari database, urutannya tetap. Yang sudah keluar dari antrean, menunggu persetujuan batal,
    * jadi Pesanan Terbuka, atau sudah diantar dibuang.
    */
   private List<Transaction> liveStops(List<Transaction> stops) {
      Map<Long, Transaction> queue = new HashMap<>();
      for (Transaction t : this.dao.getDeliveryQueue()) queue.put(t.getId(), t);
      List<Transaction> out = new ArrayList<>();
      for (Transaction t : stops) {
         Transaction l = t != null ? queue.get(t.getId()) : null;
         if (l != null && !l.isOpenDispatch() && !l.hasPendingVoidRequest() && !this.runningIds.contains(l.getId())) out.add(l);
      }
      return out;
   }

   /** "Kirim mulai"-nya belum tiba dan kurir belum melewati gerbang kirim lebih awal untuk pesanan ini. */
   private boolean notYetDue(Transaction t, long nowMs) {
      if (!t.isBeforeNotBefore(nowMs)) return false;
      String u = this.dao.getSyncUuidById(t.getId());
      return u == null || !EARLY_OK.contains(u);
   }

   /** Jam "kirim mulai": "13:00" bila hari ini, selain itu "Senin, 30/11 08:00". */
   private static String startsLabel(Transaction t, long nowMs) {
      SimpleDateFormat day = new SimpleDateFormat("yyyyMMdd", Locale.US);
      String raw = t.getDeliveryNotBefore();
      return day.format(new Date(Ts.millis(raw))).equals(day.format(new Date(nowMs))) ? Ts.hm(raw) : notBeforeLabel(raw);
   }

   private static List<Transaction> ordersOf(List<RunLoadLogic.Row<Transaction>> rows) {
      List<Transaction> out = new ArrayList<>(rows.size());
      for (RunLoadLogic.Row<Transaction> r : rows) out.add(r.order);
      return out;
   }

   private RunLoadLogic.Row<Transaction> loadRow(Transaction t, Map<String, Integer> colors) {
      return new RunLoadLogic.Row<>(t, loadNeed(this.typedRows(t), colors), t.getJumlahGalon(), isPickupOnly(t));
   }

   /** Galon per (produk, jenis) dari {@link #typedRows}; warna badge-nya dicatat di {@code colors}. */
   private static Map<String, Integer> loadNeed(List<Object[]> rows, Map<String, Integer> colors) {
      Map<String, Integer> need = new LinkedHashMap<>();
      for (Object[] r : rows) {
         int q = (Integer) r[2];
         if (q <= 0) continue;
         String key = typedKey((String) r[0], (String) r[1]);
         need.merge(key, q, Integer::sum);
         if (!colors.containsKey(key)) colors.put(key, (Integer) r[3]);
      }
      return need;
   }

   /** Satu baris isian per produk & jenis, terisi jumlah semuanya. */
   private LinkedHashMap<String, EditText> addLoadInputs(LinearLayout box, Map<String, Integer> totals, Map<String, Integer> colors) {
      LinkedHashMap<String, EditText> inputs = new LinkedHashMap<>();
      for (Map.Entry<String, Integer> e : totals.entrySet()) {
         LinearLayout row = new LinearLayout(this);
         row.setOrientation(LinearLayout.HORIZONTAL);
         row.setGravity(android.view.Gravity.CENTER_VERTICAL);
         row.setPadding(0, this.dp(6f), 0, 0);
         int bg = colors.get(e.getKey());
         TextView chip = this.makeDetailBadge(typedTotalText(e.getKey(), e.getValue(), bg), bg);
         row.addView(chip);
         row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
         EditText et = new EditText(this);
         et.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
         et.setText(String.valueOf(e.getValue()));
         et.setSelectAllOnFocus(true);
         et.setMinEms(3);
         row.addView(et);
         box.addView(row);
         inputs.put(e.getKey(), et);
      }
      return inputs;
   }

   /** Isian jumlah (kosong = 0); null bila ada yang bukan angka, kotaknya diberi tanda. */
   @Nullable
   private static Map<String, Integer> readLoadInputs(Map<String, EditText> inputs) {
      Map<String, Integer> budget = new HashMap<>();
      for (Map.Entry<String, EditText> e : inputs.entrySet()) {
         String s = e.getValue().getText().toString().trim();
         try {
            budget.put(e.getKey(), s.isEmpty() ? 0 : Integer.parseInt(s));
         } catch (NumberFormatException ex) {
            e.getValue().setError("Angka tidak valid");
            return null;
         }
      }
      return budget;
   }

   /**
    * Dialog ▶ MUATAN Wilayah Khusus: jumlah galon yang dibawa per produk & jenis galon ("MIN ×23 KRN"), bawaan = semua di
    * antrean, bisa diubah; plus centang "Ambil Galon Saja". Cara memilihnya: {@link RunLoadLogic#pick}.
    *
    * @param cands        {order, typedRows, pickupOnly}
    * @param neutralLabel tombol kiri bawah ("➕ Ke Antrean"), menerima order terpilih yang sama
    */
   private void askRunLoad(String title, List<Object[]> cands, boolean pickupDefault, java.util.function.Consumer<List<Object>> then,
                           String neutralLabel, java.util.function.Consumer<List<Object>> onNeutral) {
      Map<String, Integer> colors = new HashMap<>();
      List<RunLoadLogic.Row<Object>> rows = new ArrayList<>();
      for (Object[] c : cands) {
         @SuppressWarnings("unchecked") List<Object[]> typed = (List<Object[]>) c[1];
         rows.add(new RunLoadLogic.Row<>(c[0], loadNeed(typed, colors), 0, (Boolean) c[2]));
      }
      int pickups = RunLoadLogic.pickups(rows);
      int pad = this.dp(20f);
      LinearLayout box = new LinearLayout(this);
      box.setOrientation(LinearLayout.VERTICAL);
      box.setPadding(pad, this.dp(8f), pad, 0);
      TextView hint = new TextView(this);
      hint.setText("Jumlah galon yang dibawa (bawaan: semua di antrean). Kurangi bila muatan tak cukup — order yang tak muat dilewati.");
      hint.setTextSize(13f);
      box.addView(hint);
      LinkedHashMap<String, EditText> inputs = this.addLoadInputs(box, RunLoadLogic.totals(rows), colors);
      android.widget.CheckBox cbPickup = new android.widget.CheckBox(this);
      cbPickup.setText("↩ Ambil Galon Saja (" + pickups + " order)");
      cbPickup.setChecked(pickupDefault && pickups > 0);
      cbPickup.setEnabled(pickups > 0);
      box.addView(cbPickup);
      ScrollView sv = new ScrollView(this);
      sv.addView(box);
      AlertDialog dlg = (new AlertDialog.Builder(this)).setTitle(title).setView(sv)
            .setPositiveButton("Lanjut", (DialogInterface.OnClickListener) null)
            .setNegativeButton("Batal", (DialogInterface.OnClickListener) null)
            .setNeutralButton(neutralLabel, (DialogInterface.OnClickListener) null).create();
      java.util.function.Consumer<java.util.function.Consumer<List<Object>>> pick = dest -> {
         Map<String, Integer> budget = readLoadInputs(inputs);
         if (budget == null) return;
         List<Object> picked = new ArrayList<>();
         for (RunLoadLogic.Row<Object> r : RunLoadLogic.pick(rows, budget, cbPickup.isChecked())) picked.add(r.order);
         if (picked.isEmpty()) {
            Toast.makeText(this, "Tak ada order yang muat dengan jumlah ini.", Toast.LENGTH_SHORT).show();
            return;
         }
         dlg.dismiss();
         dest.accept(picked);
      };
      dlg.setOnShowListener(di -> {
         dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> pick.accept(then));
         dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> pick.accept(onNeutral));
      });
      dlg.show();
   }

   private void doStartRun(Transaction t) {
      this.doStartRuns(Collections.singletonList(t));
   }

   /**
    * Penjaga rit berjalan: tiap 60 dtk (layar tampil) tanya server status order rit. Yang tak boleh
    * diantar lagi (dijadwalkan ulang / batal / dipindah / selesai pihak lain) dikeluarkan dari rit +
    * alarm — tanpa menunggu pull sinkron berikutnya.
    */
   private final Runnable runWatchdog = new Runnable() {
      public void run() {
         DeliveryQueueActivity.this.checkRunningOrders();
         DeliveryQueueActivity.this.tick.postDelayed(this, 60000L);
      }
   };

   private void checkRunningOrders() {
      if (!this.isRunning()) return;
      SyncSettings cfg = this.syncCfg();
      if (!cfg.isEnrolled()) return;
      final Map<String, Long> byUuid = new LinkedHashMap<>();
      for (Long id : new ArrayList<>(this.runningIds)) {
         String u = this.dao.getSyncUuidById(id);
         if (u != null && !u.isEmpty()) byUuid.put(u, id);
      }
      if (byUuid.isEmpty()) return;
      (new Thread(() -> {
         JSONObject orders;
         try {
            orders = (new SyncApi(cfg)).checkDelivery(new JSONArray(byUuid.keySet())).optJSONObject("orders");
         } catch (Throwable e) {
            return;   // tanpa sinyal: coba lagi putaran berikutnya
         }
         if (orders == null) return;
         final JSONObject fo = orders;
         this.runOnUiThread(() -> {
            if (this.isFinishing() || this.isDestroyed()) return;
            StringBuilder why = new StringBuilder();
            boolean changed = false;
            for (Map.Entry<String, Long> e : byUuid.entrySet()) {
               JSONObject v = fo.optJSONObject(e.getKey());
               if (v == null || v.optBoolean("deliverable", true) || !this.runningIds.contains(e.getValue())
                     || FailingStops.contains(e.getValue())) continue;
               Transaction t = this.findInList(e.getValue());
               why.append("• ").append(t != null ? safe(t.getCustomerName()) : "Order").append(" — ").append(v.optString("message")).append('\n');
               this.dao.dropFromRun(e.getValue());
               this.runningIds.remove(e.getValue());
               changed = true;
            }
            if (!changed) return;
            this.persistRunning();
            SyncScheduler.syncNow(this.getApplicationContext());
            this.loadData();
            this.showRunCancelledAlarm(why.toString());
         });
      })).start();
   }

   private Transaction findInList(long id) {
      if (this.adapter != null && this.adapter.data != null) {
         for (Transaction t : this.adapter.data) if (t != null && t.getId() == id) return t;
      }
      return null;
   }

   /** Alarm + popup: order dikeluarkan dari rit berjalan karena berubah di pihak lain. */
   private void showRunCancelledAlarm(String lines) {
      if (this.isFinishing() || this.isDestroyed()) return;
      IncompleteCustomerDialog.playAlarm(this);
      (new AlertDialog.Builder(this)).setCancelable(false).setIcon(17301543)
            .setTitle("⛔ JANGAN DIANTAR — Order Dikeluarkan dari Rit")
            .setMessage(lines + "\nOrder di atas sudah dikeluarkan dari rit Anda. Jangan diantar; lanjutkan pemberhentian lain.")
            .setPositiveButton("Mengerti", (DialogInterface.OnClickListener) null).show();
   }

   /**
    * ▶ Jalankan: tanyakan dulu ke server apakah tiap order MASIH boleh diantar (pull bisa telat —
    * order bisa saja baru dijadwalkan ulang / dibatalkan / dipindah). Yang tak boleh dikeluarkan +
    * alarm; sisanya jalan. Tanpa sinyal / server gagal → jalan seperti biasa (tak menghalangi kerja).
    */
   private void doStartRuns(List<Transaction> list) {
      if (list == null || list.isEmpty()) return;
      this.passEarlyGate(list, () -> {
         // ⏰ Batas Antar: order lain yang HARUS ikut rit ini (kalau menunggu rit berikutnya terlambat) →
         // tanya dulu. Kurir terpandu tak pernah ditahan dialog (rit 1 dimulai otomatis tiap render).
         if (!this.guidedMode && this.warnDeadlinesBeforeRun(list)) return;
         this.doStartRunsChecked(list);
      });
   }

   /**
    * ⏳ Kirim mulai (permintaan pelanggan) belum tiba → peringatan keras + alasan + konfirmasi 3× (berlaku juga
    * tanpa sinyal), baru {@code next}. Tak ada yang begitu → langsung {@code next}. Contoh: pelanggan minta Senin,
    * pesanannya diantar Minggu.
    */
   private void passEarlyGate(List<Transaction> list, Runnable next) {
      List<Object[]> early = new ArrayList<>();
      long nowMs = System.currentTimeMillis();
      for (Transaction t : list) {
         if (t == null || !this.notYetDue(t, nowMs)) continue;
         early.add(new Object[]{t, this.dao.getSyncUuidById(t.getId()), notBeforeLabel(t.getDeliveryNotBefore()), t.getDeliveryNotBeforeReason()});
      }
      if (early.isEmpty()) next.run();
      else this.showEarlyDeliveryGate(early, "start", next);
   }

   /** "& Navigasi" diminta untuk rit yang sedang disiapkan? Umurnya dibatasi supaya permintaan basi tak membuka Maps tiba-tiba. */
   private boolean navWanted() {
      return this.navAfterStartAt != 0L && System.currentTimeMillis() - this.navAfterStartAt < 60000L;
   }

   /** Mulai rit dibatalkan di salah satu dialognya: permintaan navigasi dan catatan lembar ▶ tidak terbawa ke mulai berikutnya. */
   private void cancelStart() {
      this.navAfterStartAt = 0L;
      this.startSeen = null;
   }

   /** Dialog bisa menunggu kurir lama (mengetik alasan, memuat galon): permintaan navigasinya dihitung dari sekarang lagi. */
   private void keepNav(boolean nav) {
      if (nav) this.navAfterStartAt = System.currentTimeMillis();
   }

   /**
    * Peringatan sebelum ▶ Jalankan (kasus "Ayam Geprek Sawahan" 2026-10-29: rit berangkat masih sisa slot,
    * order ber-batas 10:00 tertinggal). Kandidat = order ber-Batas Antar aktif di Antrian Saya yang TIDAK
    * ikut rit ini (bukan yang sedang diantar, bukan Pesanan Terbuka) dan jam berangkat paling lambatnya
    * sebelum rit berikutnya bisa berangkat (sekarang + lama rit ini + muat). Yang muat sudah dicentang (paling
    * mendesak dulu); kalau ada yang tak muat, pesanan biasa di rit ini boleh dilepas untuk memberi tempat. Lebih dari
    * muatan hanya diperingatkan, tidak ditahan. "Jalankan tanpa" = rit semula apa adanya; "Batal" membatalkan navigasi
    * otomatis seperti jalur batal lain.
    *
    * @return true bila dialog ditampilkan (pemanggil berhenti; tombol dialog yang melanjutkan)
    */
   private boolean warnDeadlinesBeforeRun(List<Transaction> list) {
      if (this.adapter == null || this.adapter.data == null) return false;
      long now = System.currentTimeMillis();
      double[] depot = branchCenter(this.syncCfg());
      // Menit pecahan & rit berikutnya dibulatkan ke detik — rumus yang sama dengan deadlineRisks/web.
      long back = now + Math.round(DeliveryPlanner.tripMinutes(list, depot[0], depot[1]) * 60.0) * 1000L;
      long nextDepart = DeliveryPlanner.nextDepartMillis(now, list, depot[0], depot[1]);
      final boolean nav = this.navWanted();
      HashSet<Long> inRun = new HashSet<>();
      for (Transaction t : list) if (t != null) inRun.add(t.getId());
      List<Transaction> found = new ArrayList<>();
      for (Transaction t : this.adapter.data) {
         if (t == null || inRun.contains(t.getId()) || this.runningIds.contains(t.getId())
               || t.isOpenDispatch() || t.hasPendingVoidRequest()) continue;
         if (!DeliveryPlanner.deadlineActive(t, now)) continue;
         if (DeliveryPlanner.deadlineRankMillis(t) < nextDepart) found.add(t);
      }
      if (found.isEmpty()) return false;
      final List<Transaction> cands = RunLoadLogic.byUrgency(found);
      // Ditawarkan di sini: yang tidak dicentang jangan masuk sendiri sesudah rit jalan.
      if (this.startSeen != null) for (Transaction t : cands) this.startSeen.add(t.getId());
      int targets = 0, running = 0;
      for (Transaction t : cands) if (t.isDeliveryDueTarget()) targets++;
      for (Transaction t : this.runStops()) if (!inRun.contains(t.getId())) running += RunLoadLogic.load(t);
      final int base = RunLoadLogic.load(list) + running;
      final int maxLoad = this.syncCfg().getMaxLoad();
      // "Kirim mulai"-nya belum tiba: boleh dicentang (lewat gerbangnya), tapi tidak dicentangkan.
      List<Transaction> ready = new ArrayList<>();
      for (Transaction t : cands) if (!this.notYetDue(t, now)) ready.add(t);
      final LinkedHashSet<Long> ticked = RunLoadLogic.preselect(ready, base, maxLoad);
      final HashSet<Long> released = new HashSet<>();
      final boolean full = ticked.size() < ready.size();
      final List<Transaction> room = full ? RunLoadLogic.releasable(list, now) : new ArrayList<>();

      int pad = this.dp(20f);
      LinearLayout root = new LinearLayout(this);
      root.setOrientation(LinearLayout.VERTICAL);
      final TextView total = this.sheetText("", 16f, SejalurFlow.C_TEXT);   // di luar bagian yang digulir
      total.setTypeface(null, android.graphics.Typeface.BOLD);
      total.setPadding(pad, this.dp(8f), pad, this.dp(4f));
      root.addView(total);
      LinearLayout box = new LinearLayout(this);
      box.setOrientation(LinearLayout.VERTICAL);
      box.setPadding(pad, 0, pad, this.dp(4f));
      ScrollView sv = new ScrollView(this);
      sv.addView(box);
      root.addView(sv);
      final AlertDialog dlg = (new AlertDialog.Builder(this)).setCancelable(false).setIcon(17301543)
            .setTitle(DeadlineText.runTitle(cands.size() - targets, targets)).setView(root)
            .setPositiveButton("BAWA SEKALIAN", (d, w) -> {
               this.keepNav(nav);
               List<Transaction> added = RunLoadLogic.compose(new ArrayList<>(), cands, ticked, released);
               List<Transaction> run = RunLoadLogic.compose(list, cands, ticked, released);
               this.passEarlyGate(added, () -> this.doStartRunsChecked(run));
            })
            .setNeutralButton("Jalankan tanpa", (d, w) -> {
               this.keepNav(nav);
               this.doStartRunsChecked(list);
            })
            .setNegativeButton("Batal", (d, w) -> this.cancelStart())
            .create();

      final Map<Transaction, CheckBox> boxes = new LinkedHashMap<>();
      final Runnable refresh = () -> {
         int g = base;
         for (Transaction t : cands) if (ticked.contains(t.getId())) g += RunLoadLogic.load(t);
         for (Transaction t : room) if (released.contains(t.getId())) g -= RunLoadLogic.load(t);
         boolean over = RunLoadLogic.over(g, maxLoad);
         total.setText(RunLoadLogic.meter(g, maxLoad) + (over ? "\n" + RunLoadLogic.overLine(g, maxLoad) : ""));
         total.setTextColor(over ? SejalurFlow.C_DANGER : maxLoad > 0 ? SejalurFlow.C_OK : SejalurFlow.C_TEXT);
         for (Map.Entry<Transaction, CheckBox> e : boxes.entrySet()) {
            Transaction t = e.getKey();
            String line = DeadlineText.runLine(t.isDeliveryDueTarget(), safe(t.getCustomerName()) + " · " + RunLoadLogic.load(t) + " galon",
                  DeliveryPlanner.dueMillis(t), DeliveryPlanner.deadlineRankMillis(t));
            if (this.notYetDue(t, now)) line += " · ⏳ kirim mulai " + startsLabel(t, now);
            else if (!ticked.contains(t.getId()) && RunLoadLogic.over(g + RunLoadLogic.load(t), maxLoad)) line += " · tidak muat";
            e.getValue().setText(line);
         }
         Button pos = dlg.getButton(AlertDialog.BUTTON_POSITIVE);
         if (pos != null) {
            pos.setText("BAWA SEKALIAN (" + ticked.size() + ")");
            pos.setEnabled(!ticked.isEmpty());
         }
      };
      for (final Transaction t : cands) {
         CheckBox cb = new CheckBox(this);
         cb.setChecked(ticked.contains(t.getId()));
         cb.setOnCheckedChangeListener((b, on) -> {
            if (on) ticked.add(t.getId()); else ticked.remove(t.getId());
            refresh.run();
         });
         boxes.put(t, cb);
         box.addView(cb);
      }
      box.addView(this.sheetText(DeadlineText.runClosing(cands.size() - targets, targets, back), 14f, SejalurFlow.C_TEXT));
      if (!room.isEmpty()) {
         box.addView(this.pickerHeader("Lepas untuk memberi tempat"));
         box.addView(this.pickerNote("Hapus centangnya: pesanan itu tetap di Antrian Saya untuk rit berikutnya."));
         for (final Transaction t : room) {
            CheckBox cb = new CheckBox(this);
            cb.setText(safe(t.getCustomerName()) + " · " + RunLoadLogic.load(t) + " galon");
            cb.setChecked(true);
            cb.setOnCheckedChangeListener((b, on) -> {
               if (on) released.remove(t.getId()); else released.add(t.getId());
               refresh.run();
            });
            box.addView(cb);
         }
      } else if (full) {
         box.addView(this.pickerNote("Tidak semuanya muat. Pilih yang paling penting, atau hubungi depot untuk dibawa kurir lain."));
      }
      dlg.setOnShowListener(d -> refresh.run());
      refresh.run();
      dlg.show();
      return true;
   }

   /** Batas tunggu cek server saat ▶ (detik); lewat itu rit jalan tanpa cek dan {@link #runWatchdog} yang menyusul. */
   private static final int START_CHECK_TIMEOUT_SEC = 6;

   /** Lanjutan {@link #doStartRuns} setelah peringatan batas antar: cek status order di server, lalu jalan. */
   private void doStartRunsChecked(List<Transaction> list) {
      if (list == null || list.isEmpty()) return;
      SyncSettings cfg = this.syncCfg();
      final Map<String, Transaction> byUuid = new LinkedHashMap<>();
      for (Transaction t : list) {
         String u = t != null ? this.dao.getSyncUuidById(t.getId()) : null;
         if (u != null && !u.isEmpty()) byUuid.put(u, t);
      }
      if (!cfg.isEnrolled() || byUuid.isEmpty()) {
         this.doStartRunsNow(list);
         return;
      }
      final boolean nav = this.navWanted();
      android.app.ProgressDialog wait = new android.app.ProgressDialog(this);
      wait.setMessage("Memeriksa status order…");
      wait.setCancelable(false);
      wait.show();
      (new Thread(() -> {
         JSONObject orders = null;
         try {
            orders = (new SyncApi(cfg)).checkDelivery(new JSONArray(byUuid.keySet()), START_CHECK_TIMEOUT_SEC).optJSONObject("orders");
         } catch (Throwable ignored) {
         }
         final JSONObject fo = orders;
         this.runOnUiThread(() -> {
            try { wait.dismiss(); } catch (Exception ignored) {}
            if (this.isFinishing() || this.isDestroyed()) return;
            if (fo == null) {
               this.doStartRunsNow(list);
               return;
            }
            // ⏳ Kirim mulai yang baru diketahui SERVER (salinan lokal belum tertarik): gerbang yang sama. Yang
            // diketahui lokal sudah ditangani doStartRuns (berlaku tanpa sinyal juga).
            List<Object[]> early = new ArrayList<>();
            for (Transaction t : list) {
               if (t == null) continue;
               String u = this.dao.getSyncUuidById(t.getId());
               if (u == null || EARLY_OK.contains(u)) continue;
               JSONObject v = fo.optJSONObject(u);
               if (v == null || !v.optBoolean("deliverable", true)) continue;
               String nbLabel = v.optString("not_before_label", "");
               if (nbLabel.isEmpty() || "null".equals(nbLabel)) continue;
               String r = v.optString("not_before_reason", "");
               early.add(new Object[]{t, u, nbLabel, "null".equals(r) ? "" : r});
            }
            if (!early.isEmpty()) {
               this.showEarlyDeliveryGate(early, "start", () -> this.doStartRunsChecked(list));
               return;
            }
            List<Transaction> ok = new ArrayList<>();
            StringBuilder bad = new StringBuilder();
            for (Transaction t : list) {
               String u = t != null ? this.dao.getSyncUuidById(t.getId()) : null;
               JSONObject v = u != null ? fo.optJSONObject(u) : null;
               if (v == null || v.optBoolean("deliverable", true)) {
                  if (t != null) ok.add(t);
               } else {
                  bad.append("• ").append(safe(t.getCustomerName())).append(" — ").append(v.optString("message")).append('\n');
               }
            }
            if (bad.length() == 0) {
               this.doStartRunsNow(list);
               return;
            }
            SyncScheduler.syncNow(this.getApplicationContext());   // tarik status terbarunya ke HP
            IncompleteCustomerDialog.playAlarm(this);
            AlertDialog.Builder b = (new AlertDialog.Builder(this)).setCancelable(false).setIcon(17301543)
                  .setTitle("⛔ Order Ini TIDAK Boleh Diantar")
                  .setMessage(bad + (ok.isEmpty() ? "" : "\nSisanya " + ok.size() + " order masih boleh dijalankan."));
            if (ok.isEmpty()) {
               b.setPositiveButton("Mengerti", (d, w) -> this.cancelStart());
            } else {
               b.setPositiveButton("Jalankan " + ok.size() + " order", (d, w) -> {
                  this.keepNav(nav);
                  this.doStartRunsNow(ok);
               })
                     .setNegativeButton("Batal", (d, w) -> this.cancelStart());
            }
            b.show();
         });
      })).start();
   }

   private void doStartRunsNow(List<Transaction> list) {
      if (list != null && !list.isEmpty()) {
         // Rit BARU lewat ▶ biasa → urutan khusus rit Kirim Sejalur sebelumnya tak berlaku lagi, begitu juga
         // rencananya yang masih menunggu sinkron (jangan diserap ke rit yang tak berhubungan ini).
         if (!this.isRunning() && this.releaseSejalur()) {
            Toast.makeText(this, "🛣️ Rencana Kirim Sejalur yang menunggu sinkron dibatalkan — order-nya tetap di Antrian Saya.", 1).show();
         }
         final boolean wasRunning = this.isRunning();
         if (!wasRunning) this.clearRunManual();
         for(Transaction t : list) {
            if (t != null) {
               this.dao.startDelivery(t.getId());
               this.runningIds.add(t.getId());
            }
         }
         if (!wasRunning) {
            this.navWarned.clear();
            if (this.startSeen == null) this.markAutoAddBaseline(this.adapter.data);
            else {
               List<Transaction> notYet = new ArrayList<>();
               long nowMs = System.currentTimeMillis();
               for (Transaction t : this.adapter.data) if (t != null && this.notYetDue(t, nowMs)) notYet.add(t);
               this.autoAddSeen = RunLoadLogic.autoAddBaseline(this.startSeen, notYet, this.runningIds);
            }
         }
         this.startSeen = null;

         this.persistRunning();
         this.bindDepotNotice();   // pesan "rit 1 belum jalan" tak berlaku lagi
         if (this.hasUnplacedStop()) this.reapplyStrategyOrder();   // ✋ beri tempat di urutan kurir
         this.adapter.notifyDataSetChanged();
         this.renderStrategy(this.adapter.data);
         this.applyRunModeChrome(this.adapter.data);
         this.rv.scrollToPosition(0);
         SyncScheduler.syncNow(this.getApplicationContext());
         Toast.makeText(this, list.size() == 1 ? "Mengantar: " + safe(((Transaction)list.get(0)).getCustomerName()) : "Mengantar " + list.size() + " order sekaligus", 0).show();
         // Order mandiri: struk WA dikirim server lewat Bridge (WaAutoSend) — tak ada lagi langkah wajib kirim struk di HP.
         // ▶ Jalankan rit = langsung susun rute terpendek (terdekat dulu) dari posisi HP — sama dengan
         // menekan "Urutkan Rute Terpendek". Jeda singkat supaya stempel jalan ikut tersinkron dulu.
         if (this.navWanted()) {
            // "▶ Jalankan & Navigasi" (rit berikutnya di navigasi per titik): susun rute terpendek lalu
            // navigasi titik pertama — DITUNGGU sampai layar bebas, supaya dialog wajib (mis. "Kirim
            // Struk WA" pesanan mandiri) tak tertimbun Maps.
            this.navAfterStartAt = 0L;
            this.wizardActive = true;
            this.wizardAdvancePending = true;
            this.tryWizardAdvance();
         } else if (list.size() > 1) {
            this.rv.postDelayed(() -> {
               if (!this.isFinishing() && !this.isDestroyed()) this.autoRerouteAfterAdd();
            }, 2000L);
         }
      }
   }

   /** Mulai rit pertama Strategi Pengiriman otomatis untuk kurir terpandu (lihat renderStrategy) —
    *  Pesanan Terbuka dilewati karena itu perlu diklaim satu per satu, bukan langsung dijalankan. */
   private void autoStartGuidedTrip(DeliveryPlanner.Trip trip) {
      List<Transaction> stops = new ArrayList<>();
      for (Transaction t : trip.stops) {
         if (t != null && !t.isOpenDispatch()) stops.add(t);
      }
      if (stops.isEmpty()) return;
      this.guidedRitRefillDeclinedIds.clear();
      this.doStartRuns(stops);
   }

   private void confirmStopRun() {
      List<Transaction> stops = this.runStops();
      String what = stops.size() > 1 ? stops.size() + " pengiriman rit ini BELUM ditandai Selesai." : "Pengiriman untuk \"" + (stops.isEmpty() ? "Order ini" : safe(((Transaction)stops.get(0)).getCustomerName())) + "\" BELUM ditandai Selesai.";
      (new AlertDialog.Builder(this)).setIcon(17301543).setTitle("Ganti pengiriman?").setMessage(what + "\n\nKembali ke daftar antrean dan memilih pengiriman lain?").setPositiveButton("Ya, ganti", (d, w) -> this.stopRun()).setNegativeButton("Tidak", (DialogInterface.OnClickListener)null).show();
   }

   /** Judul item menu dengan ikon WhatsApp resmi di depannya — PopupMenu bawaan tak menggambar
    *  ikon item (setForceShowIcon baru ada di API 29), jadi ikonnya disisipkan sebagai ImageSpan. */
   private CharSequence waMenuTitle(String label) {
      android.graphics.drawable.Drawable icon = ContextCompat.getDrawable(this, drawable.ic_whatsapp);
      if (icon == null) {
         return "💬 " + label;
      }
      int size = this.dp(20.0F);
      icon.setBounds(0, 0, size, size);
      android.text.SpannableString s = new android.text.SpannableString("  " + label);
      s.setSpan(new android.text.style.ImageSpan(icon, android.text.style.DynamicDrawableSpan.ALIGN_BOTTOM),
            0, 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
      return s;
   }

   private void showRunningMoreMenu(View anchor, Transaction t, String jarakLabel) {
      PopupMenu menu = new PopupMenu(this, anchor);
      menu.getMenu().add(0, 1, 0, this.newQueueUi ? "Hentikan rit" : "\u2190 Kembali");
      menu.getMenu().add(0, 2, 1, jarakLabel != null ? "\ud83d\udd0d " + jarakLabel + " \u00b7 Preview" : "\ud83d\udd0d Preview");
      if (WaShare.hasUsablePhone(t.getCustomerPhone())) {
         menu.getMenu().add(0, 3, 2, this.waMenuTitle("Chat WA"));
      }
      if ("JUAL".equals(t.getType())) {
         menu.getMenu().add(0, 4, 3, "\ud83d\udcac Chat Pesanan");
      }
      menu.getMenu().add(0, 5, 4, "\ud83d\udccd Kirim Link Lacak");
      if ("JUAL".equals(t.getType())) {
         menu.getMenu().add(0, 6, 5, "🚰 Jenis Galon");
      }
      // Gerbang sama dengan tombol Ubah di popup detail kartu.
      if (this.currentUserCanRequestTrxChange() && !t.hasPendingVoidRequest()) {
         menu.getMenu().add(0, 7, 6, "✏️ Ubah");
      }
      if (t.getCustomerId() > 0L) {
         menu.getMenu().add(0, 8, 7, "📷 Update Foto & Lokasi");
      }
      if (canReportFailed(t)) {
         menu.getMenu().add(0, 10, 9, FAILED_RESCHEDULE_LABEL);
      }
      menu.setOnMenuItemClickListener((item) -> {
         switch (item.getItemId()) {
            case 10:
               this.startFailedReschedule(t);
               return true;
            case 8:
               CustomerFormActivity.askQuickCapture(this, (mode) -> this.openQuickCapture(t, mode));
               return true;
            case 7:
               this.showUbahMenu(t);
               return true;
            case 6:
               this.showGalonTypeDialog(t);
               return true;
            case 1:
               this.confirmStopRun();
               return true;
            case 2:
               this.showQueuePreview(t);
               return true;
            case 3:
               openWhatsApp(this, t.getCustomerPhone(), "");
               return true;
            case 4:
               this.openOrderChat(t);
               return true;
            case 5:
               this.sendTrackLink(t);
               return true;
            default:
               return false;
         }
      });
      menu.show();
   }

   private void showCompactMoreMenu(View anchor, Transaction t, String jarakLabel) {
      PopupMenu menu = new PopupMenu(this, anchor);
      menu.getMenu().add(0, 1, 0, t.isOrderPriority() ? "\u26a1 Sudah Prioritas \u2014 ubah alasan" : "\u26a1 Jadikan Prioritas");
      menu.getMenu().add(0, 2, 1, jarakLabel != null ? "\ud83d\udd0d " + jarakLabel + " \u00b7 Preview" : "\ud83d\udd0d Preview");
      if (WaShare.hasUsablePhone(t.getCustomerPhone())) {
         menu.getMenu().add(0, 3, 2, this.waMenuTitle("Chat WA Konsumen"));
      }
      if ("JUAL".equals(t.getType())) {
         menu.getMenu().add(0, 4, 3, "\ud83d\udcac Chat Pesanan");
      }
      if ("JUAL".equals(t.getType())) {
         menu.getMenu().add(0, 5, 4, "🚰 Jenis Galon");
      }
      if (t.getCustomerId() > 0L) {
         menu.getMenu().add(0, 8, 5, "📷 Update Foto & Lokasi");
      }
      menu.setOnMenuItemClickListener((item) -> {
         switch (item.getItemId()) {
            case 8:
               CustomerFormActivity.askQuickCapture(this, (mode) -> this.openQuickCapture(t, mode));
               return true;
            case 5:
               this.showGalonTypeDialog(t);
               return true;
            case 1:
               this.promptMarkPriority(t);
               return true;
            case 2:
               this.showQueuePreview(t);
               return true;
            case 3:
               openWhatsApp(this, t.getCustomerPhone(), "");
               return true;
            case 4:
               this.openOrderChat(t);
               return true;
            default:
               return false;
         }
      });
      menu.show();
   }

   /** Update foto rumah + koordinat, atau lokasi GPS, pelanggan order ini lewat form pelanggan (staf tinggal SIMPAN). */
   private void openQuickCapture(Transaction t, String quick) {
      Customer c = t.getCustomerId() > 0L ? this.customerDao.getById(t.getCustomerId()) : null;
      if (c == null) {
         Toast.makeText(this, "Order ini tanpa pelanggan.", Toast.LENGTH_SHORT).show();
         return;
      }
      this.startActivity(CustomerFormActivity.withQuickDest(new Intent(this, CustomerFormActivity.class), t).putExtra("customer_id", c.getId())
            .putExtra(CustomerFormActivity.EXTRA_QUICK_CAPTURE, quick));
   }

   private void promptMarkPriority(Transaction t) {
      SyncSettings cfg = this.syncCfg();
      if (!cfg.isEnrolled()) {
         Toast.makeText(this, "Perangkat belum terhubung ke server.", 1).show();
      } else {
         String trxUuid = this.dao.getSyncUuidById(t.getId());
         if (trxUuid != null && !trxUuid.isEmpty()) {
            EditText input = new EditText(this);
            input.setHint("Alasan (opsional)");
            int pad = this.dp(20.0F);
            input.setPadding(pad, pad / 2, pad, 0);
            (new AlertDialog.Builder(this)).setTitle("⚡ Jadikan Prioritas").setMessage("Tandai pengiriman \"" + safe(t.getCustomerName()) + "\" sebagai prioritas — naik di antrean web & semua HP.").setView(input).setPositiveButton("Tandai", (d, w) -> this.doMarkPriority(t, trxUuid, input.getText().toString().trim())).setNegativeButton("Batal", (DialogInterface.OnClickListener)null).show();
         } else {
            Toast.makeText(this, "Order ini belum tersinkron ke server. Coba lagi sebentar.", 1).show();
         }
      }
   }

   private void doMarkPriority(Transaction t, String trxUuid, String reason) {
      SyncSettings cfg = this.syncCfg();
      SettingsDao sdao = new SettingsDao(DatabaseHelper.getInstance(this));
      String requesterName = sdao.getCurrentUserName();
      (new Thread(() -> {
         String okMsg = null;
         String errMsg = null;

         try {
            JSONObject body = new JSONObject();
            body.put("transaction_uuid", trxUuid);
            if (!reason.isEmpty()) {
               body.put("reason", reason);
            }

            if (requesterName != null && !requesterName.isEmpty()) {
               body.put("requester_name", requesterName);
            }

            JSONObject r = (new SyncApi(cfg)).markPriority(body);
            okMsg = r.optString("message", "Order ditandai ⚡ PRIORITAS.");
         } catch (SyncApi.SyncException var10) {
            SyncApi.SyncException se = var10;

            try {
               errMsg = (new JSONObject(se.body)).optString("message", (String)null);
            } catch (Exception var9) {
            }

            if (errMsg == null) {
               errMsg = "Gagal menandai prioritas (kode " + var10.code + ").";
            }
         } catch (Exception var11) {
            errMsg = "Gagal menandai prioritas — periksa koneksi internet.";
         }

         final String okMsgF = okMsg;
         final String errMsgF = errMsg;
         this.runOnUiThread(() -> {
            if (!this.isFinishing() && !this.isDestroyed()) {
               if (okMsgF != null) {
                  Toast.makeText(this, okMsgF, 1).show();
                  SyncScheduler.syncNow(this.getApplicationContext());
                  this.loadData();
               } else {
                  Toast.makeText(this, errMsgF, 1).show();
               }

            }
         });
      })).start();
   }

   private void stopRun() {
      this.wizardActive = false;
      this.wizardCompleteId = -1L;
      for(Long id : this.runningIds) {
         this.dao.stopDelivery(id);
      }

      this.clearRunning();
      this.autoAddSeen = null;
      this.adapter.notifyDataSetChanged();
      this.renderStrategy(this.adapter.data);
      this.applyRunModeChrome(this.adapter.data);
      SyncScheduler.syncNow(this.getApplicationContext());
   }

   // ============================ ➕ Tambah ke rit berjalan ============================

   /**
    * Order titipan "masukkan ke rit" (diambil alih dari perangkat lain / Pesanan Terbuka / Peta
    * Delivery) yang barisnya SUDAH ada di Antrian Saya → ikut rit berjalan. Id lokal order hasil
    * klaim baru ada setelah sinkron, jadi titipan disimpan per uuid dan diserap di sini tiap daftar
    * dimuat ulang. Rit sudah selesai → titipan dibuang (tak ada rit untuk diikuti).
    */
   private boolean absorbPendingRunAdds(List<Transaction> list) {
      SettingsDao sdao = new SettingsDao(DatabaseHelper.getInstance(this));
      LinkedHashSet<String> pending = sdao.getDeliveryRunPendingUuids();
      if (pending.isEmpty()) return false;
      if (!this.isRunning()) {
         sdao.removeDeliveryRunPendingUuids(pending);
         return false;
      }
      List<String> done = new ArrayList<>();
      int added = 0;
      for (Transaction t : list) {
         if (t == null) continue;
         String u = this.dao.getSyncUuidById(t.getId());
         if (u == null || !pending.contains(u)) continue;
         if (!this.runningIds.contains(t.getId()) && !t.hasPendingVoidRequest()) {
            this.dao.startDelivery(t.getId());
            this.runningIds.add(t.getId());
            added++;
         }
         done.add(u);
      }
      if (done.isEmpty()) return false;
      sdao.removeDeliveryRunPendingUuids(done);
      if (added == 0) return false;
      this.persistRunning();
      SyncScheduler.syncNow(this.getApplicationContext());
      Toast.makeText(this, added + " order masuk rit berjalan.", 0).show();
      return true;
   }

   /** Order menunggu yang SUDAH ada sebelum rit dimulai (lewat lembar ▶: sebelum lembarnya dibuka) / fitur dinyalakan — tak
    *  dianggap baru. null = belum dicatat. */
   private HashSet<Long> autoAddSeen;

   private void markAutoAddBaseline(List<Transaction> list) {
      HashSet<Long> seen = new HashSet<>();
      if (list != null) {
         for (Transaction t : list) {
            if (t != null && !this.runningIds.contains(t.getId())) seen.add(t.getId());
         }
      }
      this.autoAddSeen = seen;
   }

   /** Checkbox aktif: order baru (belum pernah terlihat menunggu sejak rit dimulai) masuk rit berjalan. */
   private boolean autoAddNewOrders(List<Transaction> list) {
      if (!this.isRunning() || list == null) {
         this.autoAddSeen = null;
         return false;
      }
      SettingsDao sdao = new SettingsDao(DatabaseHelper.getInstance(this));
      if (this.autoAddSeen == null || !sdao.isDeliveryRunAutoAdd()) {
         this.markAutoAddBaseline(list);
         return false;
      }
      int added = 0;
      for (Transaction t : list) {
         if (t == null || this.runningIds.contains(t.getId()) || this.autoAddSeen.contains(t.getId())) continue;
         this.autoAddSeen.add(t.getId());
         if (t.isOpenDispatch() || t.hasPendingVoidRequest() || DeliveryPlanner.isPickupOnly(t)) continue;
         this.dao.startDelivery(t.getId());
         this.runningIds.add(t.getId());
         added++;
      }
      if (added == 0) return false;
      this.persistRunning();
      SyncScheduler.syncNow(this.getApplicationContext());
      Toast.makeText(this, added + " order baru otomatis masuk rit.", 0).show();
      return true;
   }

   /** Setelah order ditambahkan ke rit berjalan: susun ulang rute rit (jalur darat) dari posisi HP. */
   private void autoRerouteAfterAdd() {
      // ✋ Kurir menyusun urutannya sendiri: order tambahan hanya disisipkan (syncRunManual), tak dihitung ulang.
      if (this.hasUnplacedStop()) this.reapplyStrategyOrder();
      if (this.runManual != null) return;
      // 🛣️ Rit Kirim Sejalur: urutan koridor server (titik terjauh TERAKHIR) dipertahankan — optimize
      // dari posisi HP tak mengenal titik akhir. Order tambahan disisipkan sebelum titik terjauh
      // (runStops); kurir tetap bisa menekan 🔄 sendiri.
      if (this.sejalurOrder != null) return;
      View b = this.findViewById(id.btnRunReroute);
      if (b != null && b.isEnabled() && this.runStops().size() > 1) {
         this.refreshRunRoute(b, true, null);
      }
   }

   // ============================ 🛣️ Kirim Sejalur ============================

   /** Alur layar Kirim Sejalur (SejalurFlow); datanya selalu dibaca segar dari layar ini lewat Host. */
   private SejalurFlow sejalur() {
      if (this.sejalurFlow == null) {
         this.sejalurFlow = new SejalurFlow(this, new SejalurFlow.Host() {
            public List<SejalurPlanLogic.Target> sejalurTargets(@Nullable JSONArray others) {
               return DeliveryQueueActivity.this.sejalurTargets(others);
            }

            @Nullable
            public double[] sejalurMyFix() {
               DeliveryQueueActivity a = DeliveryQueueActivity.this;
               if (SejalurPlanLogic.isGeo(a.myLat, a.myLng)) return new double[]{a.myLat, a.myLng};
               return SejalurPlanLogic.isGeo(a.otherLat, a.otherLng) ? new double[]{a.otherLat, a.otherLng} : null;
            }

            public Map<String, Long> sejalurOpenDispatchIds() {
               return DeliveryQueueActivity.this.sejalurOpenDispatchIds();
            }

            @Nullable
            public String sejalurBlock() {
               return DeliveryQueueActivity.this.sejalurBlock();
            }

            public int[] sejalurApplyStart(List<String> ritUuids) {
               return DeliveryQueueActivity.this.sejalurApplyStart(ritUuids);
            }

            public void sejalurOpenMap() {
               DeliveryQueueActivity.this.openSejalurMap();
            }

            public List<SejalurPlanLogic.Badge> sejalurBadges(JSONObject row) {
               return DeliveryQueueActivity.this.sejalurBadges(row);
            }

            public TextView sejalurBadgeView(CharSequence label, int bg) {
               return DeliveryQueueActivity.this.makeDetailBadge(label, bg);
            }
         });
      }
      return this.sejalurFlow;
   }

   /** Rencana Kirim Sejalur sebelumnya yang masih menunggu order-nya tersinkron (belum 15 mnt); null = tak ada. */
   @Nullable
   private SejalurPlanLogic.Pending sejalurWaiting() {
      return SejalurPlanLogic.waiting((new SettingsDao(DatabaseHelper.getInstance(this))).getSejalurPending(),
            System.currentTimeMillis());
   }

   /** Alasan Kirim Sejalur tak boleh dimulai sekarang; null = boleh. Dicek lagi tepat sebelum /sejalur/start. */
   @Nullable
   private String sejalurBlock() {
      SyncSettings cfg = this.syncCfg();
      if (this.guidedMode) return "🛣️ Kirim Sejalur tidak tersedia di mode Pengiriman Terpandu.";
      if (!cfg.isEnrolled()) return "Perangkat belum terhubung ke server.";
      if (!cfg.isDeliveryDevice()) return "Perangkat ini tidak ditandai sebagai perangkat delivery — minta admin mengaktifkannya.";
      if (this.isRunning()) return "Selesaikan rit yang berjalan dulu.";
      // Rencana sebelumnya (order-nya sudah diambil server) masih menunggu sinkron — rencana baru akan
      // menimpanya dan order itu tak pernah masuk rit.
      if (this.sejalurWaiting() != null) return "🛣️ Kirim Sejalur sebelumnya masih menunggu order-nya tersinkron ke HP ini.";
      return null;
   }

   private static final String K_SEJALUR_OFFERED = "dlv_sejalur_suggest_offered";
   private static final long SEJALUR_SUGGEST_CHECK_MS = 30_000L;
   private long sejalurSuggestCheckAt = 0L;

   /**
    * Popup "Pesanan Menunggu Lama": pesanan tertua yang sudah TERLAMBAT (umur &ge; delivery_max_age_minutes,
    * setelan yang sama dengan Pesanan Terlambat) ditawarkan sebagai titik terjauh Kirim Sejalur.
    * Dicek tiap 30 dtk dari ticker; diam bila Kirim Sejalur tak bisa dimulai (bukan HP delivery,
    * rit berjalan, ...), layar sedang mode pilih, atau ada dialog lain terbuka (jendela tak fokus).
    * Satu pesanan ditawarkan paling sering sekali per jam (dicatat lintas sesi).
    */
   private void maybeSuggestSejalur() {
      long now = System.currentTimeMillis();
      if (now < this.sejalurSuggestCheckAt) return;
      this.sejalurSuggestCheckAt = now + SEJALUR_SUGGEST_CHECK_MS;
      if (this.isFinishing() || this.isDestroyed() || !this.hasWindowFocus()) return;
      if (this.selectionMode || this.claimSelectOpen || this.claimSelectOther) return;
      if (this.lateDialog != null && this.lateDialog.isShowing()) return;
      // Ambang = batas "Pesanan Terlambat" (delivery_max_age_minutes; per-perangkat menang) — lateMs.
      if (this.sejalurBlock() != null) return;
      SettingsDao sd = new SettingsDao(DatabaseHelper.getInstance(this));
      java.util.Map<String, Long> offered = SejalurPlanLogic.parseOffered(sd.get(K_SEJALUR_OFFERED, ""), now);
      SejalurPlanLogic.Target t;
      boolean complaint;
      try {
         // Komplain didahulukan: tanpa ambang umur, hanya Antrian Saya + Pesanan Terbuka (semua HP delivery).
         List<SejalurPlanLogic.Target> rows = this.sejalurTargets(null);
         t = SejalurPlanLogic.pickComplaint(rows, offered, now);
         complaint = t != null;
         if (t == null) t = SejalurPlanLogic.pickSuggestion(rows, lateMs, offered, now);
      } catch (Exception e) {
         return;
      }
      if (t == null) return;
      offered.put(t.uuid, now);
      sd.set(K_SEJALUR_OFFERED, SejalurPlanLogic.formatOffered(offered));
      this.sejalur().suggest(t, complaint ? null : formatDuration(lateMs));
   }

   /** Gerbang Kirim Sejalur — false (dengan Toast / dialog alasannya) bila tak boleh dimulai sekarang. */
   private boolean sejalurGate() {
      String why = this.sejalurBlock();
      if (why == null) return true;
      SejalurPlanLogic.Pending waiting = this.isRunning() ? null : this.sejalurWaiting();
      if (waiting != null && !this.guidedMode) {
         this.showSejalurWaitingDialog(waiting);
      } else {
         Toast.makeText(this, why, 1).show();
      }
      return false;
   }

   /** Rencana sebelumnya masih menunggu: tunggu (sinkron sekarang) atau batalkan rencana itu. */
   private void showSejalurWaitingDialog(SejalurPlanLogic.Pending p) {
      long left = Math.max(1L, (p.at + SejalurPlanLogic.PENDING_TTL_MS - System.currentTimeMillis() + 59999L) / 60000L);
      (new AlertDialog.Builder(this)).setTitle("🛣️ Kirim Sejalur Masih Menunggu")
            .setMessage("Kirim Sejalur sebelumnya (" + p.uuids.size() + " order) masih menunggu order-nya tersinkron ke HP ini "
                  + "— rit dimulai otomatis begitu tiba (paling lama " + left + " mnt lagi).\n\n"
                  + "Batalkan rencana itu bila ingin memilih ulang. Order yang sudah diambil tetap ada di Antrian Saya.")
            .setPositiveButton("Tunggu", (d, w) -> SyncScheduler.syncNow(this.getApplicationContext()))
            .setNegativeButton("Batalkan Rencana Itu", (d, w) -> {
               (new SettingsDao(DatabaseHelper.getInstance(this))).setSejalurPending("");
               if (!this.isRunning()) this.setSejalurOrder(null);
               Toast.makeText(this, "Rencana Kirim Sejalur dibatalkan — order-nya tetap di Antrian Saya.", 1).show();
            })
            .show();
   }

   /**
    * 🛣️ Urutan rit Kirim Sejalur DILEPAS dengan sengaja (🔄 sukses, ▶ rit baru): rencana yang menunggu
    * sinkron ikut dibuang (kalau tidak, applyList memasang urutan koridor lagi), order rencana yang belum
    * ikut rit diteruskan ke titipan "masukkan ke rit" selama rit masih berjalan.
    *
    * @return true bila rencana yang masih menunggu (belum 15 mnt) ikut dibuang
    */
   private boolean releaseSejalur() {
      SettingsDao sdao = new SettingsDao(DatabaseHelper.getInstance(this));
      SejalurPlanLogic.Pending p = SejalurPlanLogic.decodePending(sdao.getSejalurPending());
      if (p != null) {
         List<String> carry = SejalurPlanLogic.releaseCarry(p, this.sejalurOrder, this.isRunning());
         if (!carry.isEmpty()) sdao.addDeliveryRunPendingUuids(carry);
         sdao.setSejalurPending("");
      }
      this.setSejalurOrder(null);
      return p != null && !p.expired(System.currentTimeMillis());
   }

   /** 🛣️ Menu overflow "Kirim Sejalur": pilih titik terjauh dari daftar (atau dari peta). */
   private void startKirimSejalur() {
      if (this.sejalurGate()) {
         this.sejalur().showPicker();
      }
   }

   /** "🗺 Pilih dari Peta": Peta Delivery mode pilih — semua perangkat tampil, ketuk pin → kembali ke sini. */
   private void openSejalurMap() {
      Intent i = new Intent(this, DeliveryMapActivity.class);
      i.putExtra(DeliveryMapActivity.EXTRA_SEJALUR_PICK, true);
      this.startActivity(i);
   }

   /** Ekstra "Kirim Sejalur ke sini" dari peta; null bila tak ada / dibuka ulang dari Terbaru. */
   @Nullable
   private static Bundle sejalurExtras(@Nullable Intent intent) {
      if (intent == null || (intent.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return null;
      String uuid = intent.getStringExtra(EXTRA_SEJALUR_TARGET);
      Bundle b = intent.getExtras();
      return uuid == null || uuid.trim().isEmpty() || b == null ? null : new Bundle(b);
   }

   /** onResume (setelah loadData): titik terjauh dari pin peta → dialog galon. */
   private void openPendingSejalur() {
      Bundle b = this.pendingSejalur;
      if (b == null) return;
      this.pendingSejalur = null;
      if (!this.sejalurGate()) return;
      String uuid = b.getString(EXTRA_SEJALUR_TARGET, "");
      SejalurPlanLogic.Target t = null;
      for (SejalurPlanLogic.Target x : this.sejalurTargets(null)) {
         if (uuid.equals(x.uuid)) {
            t = x;
            break;
         }
      }
      if (t == null) {
         // Tak ada di daftar pemilih: antrean perangkat lain yang terkunci permintaan Ambil Alih memang
         // sengaja dikeluarkan dari daftar — jangan lolos lewat ekstra pin peta.
         String src = b.getString(EXTRA_SEJALUR_SOURCE, SejalurPlanLogic.SRC_OTHER);
         if (SejalurPlanLogic.SRC_OTHER.equals(src) && ClaimRequests.blocks(uuid)) {
            Toast.makeText(this, ClaimRequests.blockedToast(uuid), 1).show();
            return;
         }
         t = this.sejalurTargetFromExtras(b);
      }
      this.sejalur().askGalon(t);
   }

   /** Order dari pin peta yang belum ada di data layar ini (mis. tab Perangkat Lain belum dimuat). */
   private SejalurPlanLogic.Target sejalurTargetFromExtras(Bundle b) {
      SejalurPlanLogic.Target t = new SejalurPlanLogic.Target();
      t.uuid = b.getString(EXTRA_SEJALUR_TARGET, "");
      t.name = safe(cleanLabel(b.getString(EXTRA_SEJALUR_NAME, "")));
      t.galon = b.getInt(EXTRA_SEJALUR_GALON, 0);
      t.pickupOnly = b.getBoolean(EXTRA_SEJALUR_PICKUP, false);
      t.lat = b.getDouble(EXTRA_SEJALUR_LAT, 0.0);
      t.lng = b.getDouble(EXTRA_SEJALUR_LNG, 0.0);
      long age = b.getLong(EXTRA_SEJALUR_AGE_MIN, SejalurPlanLogic.AGE_UNKNOWN);
      t.elapsedMs = age == SejalurPlanLogic.AGE_UNKNOWN ? 0L : age * 60000L;
      String src = b.getString(EXTRA_SEJALUR_SOURCE, SejalurPlanLogic.SRC_OTHER);
      t.source = src != null ? src : SejalurPlanLogic.SRC_OTHER;
      t.deviceLabel = cleanLabel(b.getString(EXTRA_SEJALUR_DEVICE, ""));
      List<SejalurPlanLogic.Target> one = new ArrayList<>();
      one.add(t);
      SejalurPlanLogic.fillDistances(one, this.sejalurOrigin());
      return t;
   }

   /** Asal jarak "dari depot": titik cabang; tanpa itu posisi HP; keduanya tak ada → null. */
   @Nullable
   private double[] sejalurOrigin() {
      double[] depot = branchCenter(this.syncCfg());
      return SejalurPlanLogic.origin(depot[0], depot[1], this.myLat, this.myLng);
   }

   /**
    * Calon titik terjauh: Antrian Saya (bukan rit berjalan, tanpa void tertunda), Pesanan Terbuka, lalu
    * antrean perangkat lain (bukan yang sedang diantar kurirnya / menunggu persetujuan Ambil Alih) —
    * unik per uuid, jarak garis lurus dari depot.
    *
    * @param others antrean perangkat lain segar dari server; null = data tab Perangkat Lain
    */
   private List<SejalurPlanLogic.Target> sejalurTargets(@Nullable JSONArray others) {
      List<SejalurPlanLogic.Target> mine = new ArrayList<>();
      if (this.adapter != null && this.adapter.data != null) {
         for (Transaction t : this.adapter.data) {
            if (t == null || t.isOpenDispatch() || t.hasPendingVoidRequest() || this.runningIds.contains(t.getId())) continue;
            mine.add(this.sejalurTarget(t, SejalurPlanLogic.SRC_MINE));
         }
      }
      List<SejalurPlanLogic.Target> open = new ArrayList<>();
      if (this.openDispatchAdapter != null) {
         for (Transaction t : this.openDispatchAdapter.rawData) {
            if (t == null || t.hasPendingVoidRequest()) continue;
            open.add(this.sejalurTarget(t, SejalurPlanLogic.SRC_OPEN));
         }
      }
      List<JSONObject> rows = new ArrayList<>();
      if (others != null) {
         for (int i = 0; i < others.length(); i++) {
            JSONObject o = others.optJSONObject(i);
            if (o != null) rows.add(o);
         }
      } else if (this.otherDevicesAdapter != null) {
         rows.addAll(this.otherDevicesAdapter.rawData);
      }
      List<SejalurPlanLogic.Target> other = new ArrayList<>();
      for (JSONObject o : rows) {
         String u = o.optString("uuid", "");
         // Pesanan Terbuka sudah dari DB lokal; yang sedang diantar kurir lain / menunggu persetujuan dilewati.
         if (u.isEmpty() || o.optBoolean("open_dispatch", false) || isBeingDelivered(o) || ClaimRequests.blocks(u)) continue;
         other.add(this.sejalurTarget(o));
      }
      List<SejalurPlanLogic.Target> all = SejalurPlanLogic.merge(mine, open, other);
      SejalurPlanLogic.fillDistances(all, this.sejalurOrigin());
      return all;
   }

   private SejalurPlanLogic.Target sejalurTarget(Transaction t, String source) {
      SejalurPlanLogic.Target x = new SejalurPlanLogic.Target();
      String u = this.dao.getSyncUuidById(t.getId());
      x.uuid = u != null ? u : "";
      x.localId = t.getId();
      x.name = (t.isOrderPriority() || t.getPriorityLevel() > 0 ? "⚡ " : "") + (t.isCustomerPriority() ? "⭐ " : "") + safe(t.getCustomerName());
      Customer c = t.getCustomerId() > 0L ? this.customerDao.getById(t.getCustomerId()) : null;
      x.area = cleanLabel(areaLabel(c, t));
      StringBuilder items = new StringBuilder();
      List<TransactionItem> its = t.getItems();
      if (its != null) {
         LinkedHashMap<String, Integer> q = new LinkedHashMap<>();
         for (TransactionItem it : its) {
            if (it != null && it.jumlah > 0) q.merge(this.chipLabel(it), it.jumlah, Integer::sum);
         }
         for (Map.Entry<String, Integer> e : q.entrySet()) {
            items.append(items.length() > 0 ? " · " : "").append(e.getKey()).append("×").append(e.getValue());
         }
      }
      x.items = items.toString();
      // Kapsul produk berwarna + tag jenis galon — sama persis dengan kartu Antrian Saya.
      boolean assumed = galonAssumed(t.getGalonTypeSource());
      for (Object[] r : this.typedRows(t)) x.badges.add(new SejalurPlanLogic.Badge(typedChipText(r, assumed), (Integer) r[3]));
      x.galon = Math.max(0, t.getJumlahGalon());
      x.pickupOnly = isPickupOnly(t);
      x.priority = DeliveryPlanner.isPriority(t);
      x.complained = t.isComplained();
      x.source = source;
      x.lat = effectiveLat(t);
      x.lng = effectiveLng(t);
      x.elapsedMs = elapsedMillis(t.getDeliveryQueuedAt());
      return x;
   }

   private SejalurPlanLogic.Target sejalurTarget(JSONObject o) {
      SejalurPlanLogic.Target x = new SejalurPlanLogic.Target();
      x.uuid = o.optString("uuid", "");
      x.name = (o.optBoolean("order_priority", false) || o.optInt("order_priority_level", 0) > 0 ? "⚡ " : "")
            + (o.optBoolean(DatabaseHelper.COL_CAMP_PRIORITY, false) ? "⭐ " : "") + safe(cleanLabel(o.optString("name", "")));
      String customerUuid = cleanLabel(o.optString("customer_uuid", ""));
      Customer c = customerUuid.isEmpty() ? null : this.customerDao.getBySyncUuid(customerUuid);
      String dn = cleanLabel(o.optString("dest_name", ""));
      x.area = cleanLabel(dn.isEmpty() ? areaLabel(c, 0.0, 0.0, "", false)
            : areaLabel(c, o.optDouble("latitude", 0.0), o.optDouble("longitude", 0.0), dn, o.optBoolean("pickup_only", false)));
      if (x.area.isEmpty()) x.area = cleanLabel(o.optString("address", ""));
      StringBuilder items = new StringBuilder();
      for (Map.Entry<String, int[]> e : this.mergedCsvChips(o.optString("items", "")).entrySet()) {
         String label = e.getKey();
         int cut = label.indexOf('\u0000');
         if (cut >= 0) label = label.substring(0, cut);
         items.append(items.length() > 0 ? " · " : "").append(label);
         if (e.getValue()[0] > 0) items.append("×").append(e.getValue()[0]);
      }
      x.items = items.toString();
      x.badges = this.sejalurBadges(o);
      x.galon = Math.max(0, o.optInt("galon", 0));
      x.pickupOnly = o.optBoolean("pickup_only", false);
      x.priority = o.optBoolean("is_priority", false) || o.optInt("order_priority_level", 0) > 0;
      x.source = SejalurPlanLogic.SRC_OTHER;
      x.deviceLabel = cleanLabel(o.optString("device_group_label", ""));
      x.lat = o.optDouble("latitude", 0.0);
      x.lng = o.optDouble("longitude", 0.0);
      x.elapsedMs = elapsedMillis(o.optString("queued_at", null));
      return x;
   }

   /**
    * Kapsul produk berwarna satu baris server (rencana Kirim Sejalur / antrean perangkat lain): dari
    * {@code item_slugs} (slug kanonik + warna server, cara {@link #tripTotalItems}), dipecah/ditandai per jenis
    * galon seperti kartu antrean ({@link #typedChipText}). Kosong bila server tak mengirim item_slugs →
    * pemanggil menampilkan teks items.
    */
   private List<SejalurPlanLogic.Badge> sejalurBadges(JSONObject o) {
      List<SejalurPlanLogic.Badge> out = new ArrayList<>();
      JSONArray slugs = o != null ? o.optJSONArray("item_slugs") : null;
      if (slugs == null || slugs.length() == 0) return out;
      String gt = strJson(o, "galon_type");
      boolean typed = !o.optBoolean("pickup_only", false) && GalonTypeUi.known(gt);
      Map<String, LinkedHashMap<String, Integer>> spec = typed && GalonTypeUi.CAMPUR.equals(gt)
            ? GalonTypeUi.specBySlug(o.opt("galon_spec")) : new HashMap<>();
      boolean assumed = galonAssumed(strJson(o, "galon_type_source"));
      // (slug, jenis) → {label, jenis, qty, warna} — slug yang sama dijumlah (baris promo).
      LinkedHashMap<String, Object[]> rows = new LinkedHashMap<>();
      for (int k = 0; k < slugs.length(); k++) {
         JSONObject it = slugs.optJSONObject(k);
         String slug = it != null ? strJson(it, "slug") : null;
         int qty = it != null ? (int) Math.round(it.optDouble("qty", 0)) : 0;
         if (slug == null || slug.trim().isEmpty() || qty <= 0) continue;
         slug = slug.trim();
         int color = this.slugColor(slug, strJson(it, "color"));
         LinkedHashMap<String, Integer> split = spec.get(slug.toUpperCase(Locale.US));
         if (split != null && !split.isEmpty()) {
            for (Map.Entry<String, Integer> r : split.entrySet()) addSejalurBadgeRow(rows, slug, r.getKey(), r.getValue(), color);
         } else {
            addSejalurBadgeRow(rows, slug, typed ? gt : "", qty, color);
         }
      }
      for (Object[] r : rows.values()) out.add(new SejalurPlanLogic.Badge(typedChipText(r, assumed), (Integer) r[3]));
      return out;
   }

   private static void addSejalurBadgeRow(LinkedHashMap<String, Object[]> rows, String slug, String type, int qty, int color) {
      String key = typedKey(slug, type);
      Object[] r = rows.get(key);
      if (r == null) rows.put(key, new Object[]{slug, type, qty, color});
      else r[2] = (Integer) r[2] + qty;
   }

   /** Pesanan Terbuka di layar ini: uuid → id lokal (dibaca sebelum /sejalur/start; dipakai SejalurFlow.persistStart). */
   private Map<String, Long> sejalurOpenDispatchIds() {
      HashMap<String, Long> out = new HashMap<>();
      if (this.openDispatchAdapter != null) {
         for (Transaction t : new ArrayList<>(this.openDispatchAdapter.rawData)) {
            String u = t != null ? this.dao.getSyncUuidById(t.getId()) : null;
            if (u != null && !u.isEmpty()) out.put(u, t.getId());
         }
      }
      return out;
   }

   /**
    * Start sukses di server — rencana & klaim lokal Pesanan Terbuka SUDAH disimpan di thread kerja
    * (SejalurFlow.persistStart, tahan rotasi layar): muat ulang → applyList → absorbSejalurPlan
    * menjalankan rit. @return {mulai sekarang, menunggu sinkron}
    */
   private int[] sejalurApplyStart(List<String> ritUuids) {
      // Urutan sisa rit sejalur lama (tak berjalan) jangan sampai ikut terbawa ke rencana baru.
      if (!this.isRunning()) this.setSejalurOrder(null);
      this.loadData();
      this.loadOtherDevices();
      int started = this.sejalurOrder != null ? this.sejalurOrder.ids.size() : 0;
      return new int[]{started, Math.max(0, ritUuids.size() - started)};
   }

   /**
    * 🛣️ Rencana Kirim Sejalur yang menunggu (dipanggil applyList SEBELUM absorbPendingRunAdds): order rit
    * yang barisnya SUDAH ada di Antrian Saya langsung diantar — rit dimulai bila belum ada, TANPA dialog
    * ⏰ Batas Antar "bawa sekalian" (muatan sudah dipilih kurir) dan TANPA reroute otomatis 2 detik
    * (urutan koridor server sudah final; lihat runStops). Order perangkat lain diserap begitu tersinkron;
    * rencana dibuang setelah semuanya masuk atau 15 menit. Tanpa rit berjalan, rencana basi (lewat 15 mnt)
    * atau yang rit-nya sudah habis TIDAK memulai rit — order-nya tinggal di Antrian Saya.
    *
    * @return true bila ada order yang mulai diantar
    */
   private boolean absorbSejalurPlan(List<Transaction> list) {
      SettingsDao sdao = new SettingsDao(DatabaseHelper.getInstance(this));
      SejalurPlanLogic.Pending p = SejalurPlanLogic.decodePending(sdao.getSejalurPending());
      if (p == null) {
         // Rit sejalur sudah habis → urutan khususnya tak berlaku untuk rit berikutnya.
         if (this.sejalurOrder != null && !this.isRunning()) this.setSejalurOrder(null);
         return false;
      }
      HashSet<String> want = new HashSet<>(p.uuids);
      HashMap<String, Long> local = new HashMap<>();
      for (Transaction t : list) {
         if (t == null || t.isOpenDispatch() || t.hasPendingVoidRequest()) continue;
         String u = this.dao.getSyncUuidById(t.getId());
         if (u != null && want.contains(u)) local.put(u, t.getId());
      }
      boolean wasRunning = this.isRunning();
      SejalurPlanLogic.Absorb a = SejalurPlanLogic.absorb(p, this.sejalurOrder, local, this.runningIds, System.currentTimeMillis());
      if (a.dropped != 0) {
         // Tak ada rit berjalan: rencana basi / rit-nya sudah habis → dibuang, rit TIDAK dimulai sendiri.
         sdao.setSejalurPending("");
         this.setSejalurOrder(null);
         if (!a.left.isEmpty()) {
            Toast.makeText(this, a.dropped == SejalurPlanLogic.DROP_RIT_ENDED
                  ? "🛣️ Rit Kirim Sejalur sudah selesai — " + a.left.size() + " order yang telat tersinkron tidak ikut; ada di Antrian Saya."
                  : "🛣️ Rencana Kirim Sejalur lewat 15 menit — rit tidak dimulai otomatis. " + a.left.size()
                        + " order-nya ada di Antrian Saya (jalankan sendiri bila masih mau diantar).", 1).show();
         }
         return false;
      }
      for (Long id : a.add) {
         this.dao.startDelivery(id);
         this.runningIds.add(id);
      }
      if (!a.order.ids.isEmpty()) this.setSejalurOrder(a.order);
      if (!a.addUuids.isEmpty()) sdao.removeDeliveryRunPendingUuids(a.addUuids);
      if (a.finished) {
         sdao.setSejalurPending("");
         // Rencana habis masa tunggunya saat rit berjalan: order yang belum tiba diteruskan ke titipan
         // "masukkan ke rit" (2 jam) supaya tetap ikut rit ini begitu tersinkron.
         if (!a.missing.isEmpty() && this.isRunning()) sdao.addDeliveryRunPendingUuids(a.missing);
      }
      if (a.expiredMissing && this.isRunning()) {
         Toast.makeText(this, "🛣️ " + a.missing.size() + " order Kirim Sejalur belum tersinkron ke HP setelah 15 menit — ikut rit begitu tiba.", 1).show();
      }
      if (a.add.isEmpty()) return false;
      // runningIds (urutan sisip, dibaca juga panel navigasi untuk ekor rit) ikut disusun menurut rencana —
      // order telat tersinkron tak jadi "paling akhir" melewati titik terjauh.
      List<Long> inPlanOrder = SejalurPlanLogic.orderStops(new ArrayList<>(this.runningIds), this.sejalurOrder);
      if (inPlanOrder.size() == this.runningIds.size()) {
         this.runningIds.clear();
         this.runningIds.addAll(inPlanOrder);
      }
      this.persistRunning();
      SyncScheduler.syncNow(this.getApplicationContext());
      if (wasRunning) {
         Toast.makeText(this, "🛣️ " + a.add.size() + " order Kirim Sejalur masuk rit berjalan.", 0).show();
      }
      return true;
   }

   /** Simpan/lepas urutan rit Kirim Sejalur (ditulis hanya bila berubah). */
   private void setSejalurOrder(@Nullable SejalurPlanLogic.Order o) {
      SejalurPlanLogic.Order next = o != null && !o.ids.isEmpty() ? o : null;
      String before = SejalurPlanLogic.encodeOrder(this.sejalurOrder);
      String after = SejalurPlanLogic.encodeOrder(next);
      this.sejalurOrder = next;
      if (!before.equals(after)) {
         (new SettingsDao(DatabaseHelper.getInstance(this))).setSejalurOrder(after);
      }
   }

   /** runStops dalam urutan rit Kirim Sejalur (titik terjauh terakhir); bukan rit sejalur → apa adanya. */
   private List<Transaction> sejalurOrdered(List<Transaction> stops) {
      SejalurPlanLogic.Order o = this.sejalurOrder;
      if (o == null || stops.size() < 2) return stops;
      List<Long> ids = new ArrayList<>(stops.size());
      HashMap<Long, Transaction> byId = new HashMap<>();
      for (Transaction t : stops) {
         ids.add(t.getId());
         byId.put(t.getId(), t);
      }
      List<Long> sorted = SejalurPlanLogic.orderStops(ids, o);
      if (sorted.equals(ids) || sorted.size() != stops.size()) return stops;
      List<Transaction> out = new ArrayList<>(stops.size());
      for (Long id : sorted) out.add(byId.get(id));
      return out;
   }

   /** "Nama · 2 galon · MIN×2 OXY×1" — label baris pemilih Tambah ke Rit. */
   private String runPickLabel(Transaction t) {
      StringBuilder sb = new StringBuilder(safe(t.getCustomerName()));
      sb.append(" · ").append(t.getJumlahGalon()).append(" galon");
      List<TransactionItem> items = t.getItems();
      if (items != null) {
         LinkedHashMap<String, Integer> q = new LinkedHashMap<>();
         for (TransactionItem it : items) {
            if (it != null && it.jumlah > 0) q.merge(this.chipLabel(it), it.jumlah, Integer::sum);
         }
         for (Map.Entry<String, Integer> e : q.entrySet()) {
            sb.append(" · ").append(e.getKey()).append("×").append(e.getValue());
         }
      }
      return sb.toString();
   }

   private String runPickLabel(JSONObject o) {
      StringBuilder sb = new StringBuilder(o.optString("name", "Pelanggan"));
      sb.append(" · ").append(o.optInt("galon", 0)).append(" galon");
      for (Map.Entry<String, int[]> e : this.mergedCsvChips(o.optString("items", "")).entrySet()) {
         String label = e.getKey();
         int cut = label.indexOf('\u0000');
         if (cut >= 0) label = label.substring(0, cut);
         sb.append(" · ").append(label);
         if (e.getValue()[0] > 0) sb.append("×").append(e.getValue()[0]);
      }
      String dev = o.optString("device_group_label", "");
      if (!dev.isEmpty() && !"null".equals(dev)) sb.append("  📱 ").append(dev);
      return sb.toString();
   }

   /**
    * ➕ Tambah ke Rit: pilih order untuk ikut rit yang SEDANG berjalan — dari Antrian Saya yang
    * belum ikut rit (mis. pesanan baru yang masuk selama rit), antrean perangkat lain, atau
    * Pesanan Terbuka. Order milik sendiri langsung masuk; milik lain diambil alih dulu lewat
    * endpoint klaim yang sama, lalu ikut rit begitu barisnya tersinkron (absorbPendingRunAdds).
    */
   private void showAddToRunPicker() {
      this.showAddToRunPicker(null);
   }

   /** @param query saring nama pelanggan (null/kosong = semua); bisa diubah langsung di kotak cari pemilih. */
   private void showAddToRunPicker(@Nullable String query) {
      if (!this.isRunning()) {
         Toast.makeText(this, "Tidak ada rit yang sedang berjalan.", 0).show();
         return;
      }
      int pad = this.dp(16.0F);
      LinearLayout box = new LinearLayout(this);
      box.setOrientation(LinearLayout.VERTICAL);
      box.setPadding(pad, this.dp(8.0F), pad, 0);
      android.widget.ScrollView sv = new android.widget.ScrollView(this);
      sv.addView(box);
      final EditText etFind = new EditText(this);
      etFind.setHint("🔎 Cari nama pelanggan…");
      etFind.setSingleLine(true);
      if (query != null) etFind.setText(query);
      box.addView(etFind);
      // Centang yang tak cocok disembunyikan (yang sudah dicentang tetap tampil).
      final List<CheckBox> allBoxes = new ArrayList<>();
      final Runnable applyFind = () -> {
         String q = etFind.getText().toString().trim().toLowerCase(Locale.ROOT);
         for (CheckBox b : allBoxes) {
            boolean hit = q.isEmpty() || b.isChecked() || b.getText().toString().toLowerCase(Locale.ROOT).contains(q);
            b.setVisibility(hit ? View.VISIBLE : View.GONE);
         }
      };
      etFind.addTextChangedListener(new android.text.TextWatcher() {
         public void beforeTextChanged(CharSequence a, int b, int c2, int d) { }
         public void onTextChanged(CharSequence a, int b, int c2, int d) { }
         public void afterTextChanged(android.text.Editable e) { applyFind.run(); }
      });

      final LinkedHashMap<CheckBox, Transaction> mineBoxes = new LinkedHashMap<>();
      final LinkedHashMap<CheckBox, String[]> otherBoxes = new LinkedHashMap<>();
      final HashMap<String, Long> openLocalIds = new HashMap<>();
      final HashSet<String> seen = new HashSet<>();

      box.addView(this.pickerHeader("📋 Antrian Saya (belum ikut rit)"));
      for (Transaction t : this.adapter.data) {
         if (t == null || this.runningIds.contains(t.getId())) continue;
         String u = this.dao.getSyncUuidById(t.getId());
         if (u != null) seen.add(u);
         if (t.hasPendingVoidRequest()) continue;   // sedang diajukan batal → tak boleh ikut diantar
         CheckBox cb = new CheckBox(this);
         cb.setText(runPickLabel(t));
         box.addView(cb);
         mineBoxes.put(cb, t);
         allBoxes.add(cb);
      }
      if (mineBoxes.isEmpty()) box.addView(this.pickerNote("Semua order Antrian Saya sudah ikut rit."));

      box.addView(this.pickerHeader("📱 Perangkat Lain & 🎲 Pesanan Terbuka"));
      if (this.openDispatchAdapter != null) {
         for (Transaction t : this.openDispatchAdapter.rawData) {
            String u = this.dao.getSyncUuidById(t.getId());
            if (u == null || u.isEmpty() || !seen.add(u)) continue;
            CheckBox cb = new CheckBox(this);
            cb.setText("🎲 " + runPickLabel(t));
            box.addView(cb);
            otherBoxes.put(cb, new String[]{u, ""});
            openLocalIds.put(u, t.getId());
            allBoxes.add(cb);
         }
      }
      applyFind.run();
      final TextView loading = this.pickerNote("Memuat antrean perangkat lain…");
      box.addView(loading);

      final AlertDialog dlg = (new AlertDialog.Builder(this))
            .setTitle("➕ Tambah ke Rit Berjalan")
            .setView(sv)
            .setPositiveButton("Tambahkan", (DialogInterface.OnClickListener) null)
            .setNegativeButton("Batal", (DialogInterface.OnClickListener) null)
            .create();
      dlg.setOnShowListener((x) -> dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener((v) -> {
         List<Transaction> mine = new ArrayList<>();
         for (Map.Entry<CheckBox, Transaction> e : mineBoxes.entrySet()) {
            if (e.getKey().isChecked()) mine.add(e.getValue());
         }
         LinkedHashMap<String, String> others = new LinkedHashMap<>();
         for (Map.Entry<CheckBox, String[]> e : otherBoxes.entrySet()) {
            if (e.getKey().isChecked()) others.put(e.getValue()[0], e.getValue()[1]);
         }
         if (mine.isEmpty() && others.isEmpty()) {
            Toast.makeText(this, "Belum ada order yang dipilih.", 0).show();
            return;
         }
         dlg.dismiss();
         this.addToRunningRit(mine, others, openLocalIds);
      }));
      dlg.show();

      SyncSettings cfg = this.syncCfg();
      if (!cfg.isEnrolled()) {
         loading.setText("Perangkat belum terhubung ke server.");
         return;
      }
      (new Thread(() -> {
         JSONArray queue = null;
         try {
            queue = (new SyncApi(cfg)).devicesQueueAll().optJSONArray("queue");
         } catch (Exception ignored) {}
         final JSONArray fq = queue;
         this.runOnUiThread(() -> {
            if (this.isFinishing() || this.isDestroyed() || !dlg.isShowing()) return;
            if (fq == null) {
               loading.setText("Gagal memuat antrean perangkat lain — periksa koneksi.");
               return;
            }
            box.removeView(loading);
            int n = 0;
            for (int i = 0; i < fq.length(); i++) {
               JSONObject o = fq.optJSONObject(i);
               if (o == null) continue;
               String u = o.optString("uuid", "");
               // Sedang diantar kurir lain → jangan ditawarkan (dua kurir di jalan yang sama).
               if (u.isEmpty() || o.optBoolean("in_progress", false) || !seen.add(u)) continue;
               CheckBox cb = new CheckBox(this);
               cb.setText(runPickLabel(o));
               box.addView(cb);
               otherBoxes.put(cb, new String[]{u, o.optString("routed_uuid", "")});
               allBoxes.add(cb);
               n++;
            }
            applyFind.run();
            if (n == 0 && otherBoxes.isEmpty()) {
               box.addView(this.pickerNote("Tidak ada order di perangkat lain / Pesanan Terbuka."));
            }
         });
      })).start();
   }

   private TextView pickerHeader(String text) {
      TextView tv = new TextView(this);
      tv.setText(text);
      tv.setTypeface(null, android.graphics.Typeface.BOLD);
      tv.setTextSize(13.0F);
      tv.setPadding(0, this.dp(10.0F), 0, this.dp(2.0F));
      return tv;
   }

   private TextView pickerNote(String text) {
      TextView tv = new TextView(this);
      tv.setText(text);
      tv.setTextSize(12.0F);
      tv.setAlpha(0.7F);
      tv.setPadding(0, this.dp(2.0F), 0, this.dp(4.0F));
      return tv;
   }

   /**
    * Masukkan order terpilih ke rit berjalan. Milik sendiri: langsung (startDelivery + runningIds).
    * Milik lain / Pesanan Terbuka: klaim satu per satu (penjaga basi sama dengan Ambil Alih), yang
    * berhasil dititipkan per uuid lalu diserap absorbPendingRunAdds begitu tersinkron.
    */
   private void addToRunningRit(List<Transaction> mine, LinkedHashMap<String, String> others,
                                HashMap<String, Long> openLocalIds) {
      if (!mine.isEmpty()) {
         for (Transaction t : mine) {
            this.dao.startDelivery(t.getId());
            this.runningIds.add(t.getId());
         }
         this.persistRunning();
         this.adapter.notifyDataSetChanged();
         this.renderStrategy(this.adapter.data);
         this.applyRunModeChrome(this.adapter.data);
         SyncScheduler.syncNow(this.getApplicationContext());
      }
      if (others.isEmpty()) {
         Toast.makeText(this, mine.size() + " order masuk rit berjalan.", 0).show();
         this.autoRerouteAfterAdd();
         return;
      }
      SyncSettings cfg = this.syncCfg();
      android.app.ProgressDialog wait = new android.app.ProgressDialog(this);
      wait.setMessage("Mengambil alih " + others.size() + " order…");
      wait.setCancelable(false);
      wait.show();
      (new Thread(() -> {
         List<String> ok = new ArrayList<>();
         int fail = 0;
         int awaiting = 0;
         for (Map.Entry<String, String> e : others.entrySet()) {
            try {
               JSONObject body = new JSONObject();
               body.put("transaction_uuid", e.getKey());
               body.put("expected_device_uuid", e.getValue() != null ? e.getValue() : "");
               (new SyncApi(cfg)).claimDelivery(body);
               ok.add(e.getKey());
            } catch (Exception ex) {
               if (ClaimRequests.isNeedsApproval(ex)) awaiting++; else fail++;
            }
         }
         final int failF = fail;
         final int awaitingF = awaiting;
         this.runOnUiThread(() -> {
            try { wait.dismiss(); } catch (Throwable ignored) {}
            if (this.isFinishing() || this.isDestroyed()) return;
            if (!ok.isEmpty()) {
               (new SettingsDao(DatabaseHelper.getInstance(this))).addDeliveryRunPendingUuids(ok);
               // Pesanan Terbuka sudah ada di HP → tandai milik sendiri sekarang supaya langsung
               // terserap ke rit tanpa menunggu tarikan sinkron.
               for (String u : ok) {
                  Long localId = openLocalIds.get(u);
                  if (localId != null) this.dao.markClaimedLocally(localId, cfg.getDeviceUuid());
               }
            }
            Toast.makeText(this, (mine.size() + ok.size()) + " order ditambahkan ke rit"
                  + (awaitingF > 0 ? " · ⏳ " + awaitingF + " menunggu persetujuan pemilik antrean" : "")
                  + (failF > 0 ? " · " + failF + " gagal diambil (mungkin sudah diambil rekan)" : "."), 1).show();
            SyncScheduler.syncNow(this.getApplicationContext());
            this.loadData();
            if (ok.isEmpty() && !mine.isEmpty()) this.autoRerouteAfterAdd();
         });
      })).start();
   }

   private List<Transaction> runStops() {
      List<Transaction> out = new ArrayList();
      if (!this.isRunning()) {
         return out;
      } else {
         // Urutan pemberhentian = urutan RENCANA terkini (adapter.data sudah diurutkan
         // DeliveryPlanner.runRouteOrder menurut delivery_seq), BUKAN urutan saat order mulai dijalankan — supaya
         // "Urutkan Rute Terpendek" / Refresh RIT (jalur jalan darat dari server) langsung mengubah
         // urutan antar rit yang sedang berjalan, termasuk "Selanjutnya" di mode terpandu.
         for(Transaction t : this.adapter.data) {
            if (this.runningIds.contains(t.getId())) {
               out.add(t);
            }
         }

         // 🛣️ Rit Kirim Sejalur: urutan koridor server menang atas kelompok planner (⚡/⭐ dulu,
         // KEMBALI terakhir) — titik terjauh SELALU pemberhentian terakhir.
         // ✋ Urutan yang digeser kurir menang atas semuanya.
         return this.runOrdered(out);
      }
   }

   // ============================ ✋ Urutan rit yang digeser kurir (RunOrderLogic) ============================

   /** Panggilan jaringan yang mengatur urutan rit berjalan bergantian: geseran lama tak boleh mendarat sesudah 🔄. */
   private static final Object RUN_ORDER_NET = new Object();
   // Hanya dibaca/ditulis di utas UI; statis karena layar bisa dibuat ulang selagi permintaan berjalan.
   private static boolean runManualSending;
   private static long runManualRetryAt;
   /** Server meminta pelan-pelan (429): geseran baru pun menunggu jedanya. */
   private static boolean runManualBusy;
   /** Versi urutan yang dijawab server "sebagian" dan sudah berapa kali. */
   private static long runManualPartialAt;
   private static int runManualPartial;

   private long runManualAt() {
      return this.runManual != null ? this.runManual.at : 0L;
   }

   private List<Transaction> runOrdered(List<Transaction> stops) {
      if (this.runManual == null) return this.sejalurOrdered(stops);
      List<Long> ids = new ArrayList<>(stops.size());
      HashMap<Long, Transaction> byId = new HashMap<>();
      for (Transaction t : stops) {
         ids.add(t.getId());
         byId.put(t.getId(), t);
      }
      List<Transaction> out = new ArrayList<>(stops.size());
      for (Long id : RunOrderLogic.order(ids, this.runManual)) out.add(byId.get(id));
      return out;
   }

   private boolean canDragRun() {
      return this.isRunning() && !this.selectionMode && !this.guidedMode && !this.mineFilterActive()
            && (this.dragRows != null || this.runStops().size() > 1);
   }

   private void beginRunDrag() {
      this.dragTouching = true;
      if (this.dragRows != null) return;   // kartu kedua diambil sebelum animasi lepas yang pertama selesai
      this.dragRows = new ArrayList<>(this.adapter.shown());
      this.dragFrom = idsOf(this.dragRows);
   }

   /** Kartu dilepas: simpan urutannya (bila memang berubah), lalu jalankan muat ulang yang tadi ditahan. */
   private void endRunDrag() {
      List<Transaction> rows = this.dragRows;
      if (rows == null) return;
      this.dragRows = null;
      this.dragTouching = false;
      boolean reload = this.dragReload;
      this.dragReload = false;
      JSONArray warnings = this.dragWarnings;
      this.dragWarnings = null;
      List<Long> ids = idsOf(rows);
      boolean changed = !ids.equals(this.dragFrom);
      if (changed) this.commitRunOrder(RunOrderLogic.retain(ids, this.runningIds));
      if (this.isFinishing() || this.isDestroyed()) return;
      if (!changed) this.showRunManualWarnings(warnings);   // berubah → urutan baru membawa peringatannya sendiri
      if (reload) this.loadData();
      else this.reapplyStrategyOrder();
   }

   private static List<Long> idsOf(List<Transaction> rows) {
      List<Long> ids = new ArrayList<>(rows.size());
      for (Transaction t : rows) ids.add(t.getId());
      return ids;
   }

   private void commitRunOrder(List<Long> ids) {
      if (ids.size() < 2) return;
      // runningIds ikut: panel navigasi & LocationReporter memakainya bila nomor rute belum ada.
      LinkedHashSet<Long> running = new LinkedHashSet<>(ids);
      running.addAll(this.runningIds);
      this.runningIds.clear();
      this.runningIds.addAll(running);
      this.persistRunning();
      RunOrderLogic.Manual prev = (new SettingsDao(DatabaseHelper.getInstance(this))).getRunManual();
      this.runManual = new RunOrderLogic.Manual(RunOrderLogic.nextVersion(prev, System.currentTimeMillis()),
            RunOrderLogic.PENDING, 0L, ids);
      this.dao.saveRunManual(-1L, this.runManual, true);
      this.runManualWarned.clear();   // geseran tangan: peringatannya selalu ditampilkan
      if (!runManualBusy) runManualRetryAt = 0L;
   }

   private void clearRunManual() {
      if (this.runManual == null) return;
      this.runManual = null;
      this.runManualWarned.clear();
      this.dao.saveRunManual(-1L, null, false);
   }

   /** Ada order rit yang belum punya tempat di urutan kurir. */
   private boolean hasUnplacedStop() {
      if (this.runManual == null) return false;
      for (Transaction t : this.runStops()) if (!this.runManual.ids.contains(t.getId())) return true;
      return false;
   }

   /**
    * Samakan urutan kurir dengan isi rit sekarang: yang selesai/keluar dibuang, yang baru disisipkan di tambahan jarak
    * terkecil, nomor rutenya dijaga selama server belum menerimanya, dan yang belum terkirim dikirim.
    */
   private void syncRunManual(List<Transaction> list) {
      RunOrderLogic.Manual m = (new SettingsDao(DatabaseHelper.getInstance(this))).getRunManual();
      this.runManual = m;
      if (m == null) return;
      List<Long> ids = RunOrderLogic.retain(m.ids, this.runningIds);
      if (!RunOrderLogic.stillOrdered(ids)) {
         this.clearRunManual();
         return;
      }
      HashMap<Long, Transaction> rows = new HashMap<>();
      HashMap<Long, Integer> seq = new HashMap<>();
      for (Transaction t : list) {
         if (t == null || !this.runningIds.contains(t.getId())) continue;
         rows.put(t.getId(), t);
         seq.put(t.getId(), t.getDeliverySeq());
      }
      if (m.state == RunOrderLogic.SENT && RunOrderLogic.replaced(ids, seq)) {
         // Baris di layar bisa lebih tua dari geserannya → pastikan dari database.
         Map<Long, Integer> stored = this.dao.getDeliverySeqs(ids);
         for (Map.Entry<Long, Integer> e : stored.entrySet()) {
            if (rows.containsKey(e.getKey())) rows.get(e.getKey()).setDeliverySeq(e.getValue());
         }
         if (RunOrderLogic.replaced(ids, stored)) {
            this.clearRunManual();
            this.releaseSejalur();
            Toast.makeText(this, "Urutan rit diperbarui dari depot.", 1).show();
            return;
         }
      }

      int added = 0, at = 0;
      for (Transaction t : list) {
         if (t == null || !rows.containsKey(t.getId()) || ids.contains(t.getId())) continue;
         List<RunOrderLogic.Stop> route = new ArrayList<>(ids.size());
         for (Long id : ids) route.add(runStop(rows.get(id)));
         at = RunOrderLogic.insertAt(route, runStop(t), this.myLat, this.myLng);
         ids.add(at, t.getId());
         added++;
      }
      RunOrderLogic.Manual next = m;
      if (added > 0) {
         next = new RunOrderLogic.Manual(RunOrderLogic.nextVersion(m, System.currentTimeMillis()), RunOrderLogic.PENDING, 0L, ids);
      } else if (ids.size() != m.ids.size()) {
         next = m.withIds(ids);
      }
      boolean number = next.state != RunOrderLogic.SENT && !RunOrderLogic.numbered(ids, seq);
      if (next != m || number) {
         if (!this.dao.saveRunManual(m.at, next, number)) {
            // Dilepas 🔄 tepat di sela ini; order barunya ikut rute otomatis.
            this.runManual = (new SettingsDao(DatabaseHelper.getInstance(this))).getRunManual();
            return;
         }
         this.runManual = next;
         if (number) for (int i = 0; i < ids.size(); i++) if (rows.containsKey(ids.get(i))) rows.get(ids.get(i)).setDeliverySeq(i + 1);
      }
      if (added > 0) {
         Toast.makeText(this, added == 1 ? "Pesanan baru disisipkan di nomor " + (at + 1) + "."
               : added + " pesanan baru disisipkan di urutan Anda.", 1).show();
      }
      this.sendRunManual();
   }

   private static RunOrderLogic.Stop runStop(@Nullable Transaction t) {
      return t == null ? new RunOrderLogic.Stop(0.0, 0.0, false)
            : new RunOrderLogic.Stop(effectiveLat(t), effectiveLng(t), DeliveryPlanner.isPickupOnly(t));
   }

   /** Kirim urutan yang belum diterima server. Gagal = diam; diulang saat daftar dimuat lagi (sinkron / tiap menit). */
   private void sendRunManual() {
      final RunOrderLogic.Manual m = this.runManual;
      if (m == null || m.state != RunOrderLogic.PENDING || runManualSending
            || android.os.SystemClock.elapsedRealtime() < runManualRetryAt) return;
      final SyncSettings cfg = this.syncCfg();
      if (!cfg.isEnrolled()) return;
      final List<String> uuids = new ArrayList<>();
      for (Long id : m.ids) {
         String u = this.dao.getSyncUuidById(id);
         if (u != null && !u.isEmpty()) uuids.add(u);
      }
      if (uuids.isEmpty()) return;
      runManualSending = true;
      final TransactionDao tdao = this.dao;
      final SettingsDao settings = new SettingsDao(DatabaseHelper.getInstance(this));
      final int tries = runManualPartialAt == m.at ? runManualPartial : 0;
      (new Thread(() -> {
         int code = 0;
         JSONObject r = null;
         boolean complete = false, mine = false;
         try {
            synchronized (RUN_ORDER_NET) {
               RunOrderLogic.Manual now = settings.getRunManual();
               if (now != null && now.at == m.at) {
                  try {
                     r = (new SyncApi(cfg)).runOrder(new JSONArray(uuids));
                     code = 200;
                     JSONArray known = r.optJSONArray("order");
                     complete = uuids.size() == m.ids.size() && (known == null || known.length() >= uuids.size());
                  } catch (SyncApi.SyncException e) {
                     code = e.code;
                  }
                  int state = RunOrderLogic.stateAfter(code, complete, tries);
                  // Isi rit bisa berkurang selama menunggu: pakai yang tersimpan sekarang, versinya tetap sama.
                  now = settings.getRunManual();
                  mine = now != null && now.at == m.at;
                  if (mine && state != RunOrderLogic.PENDING) {
                     mine = tdao.saveRunManual(m.at, new RunOrderLogic.Manual(m.at, state,
                           state == RunOrderLogic.SENT ? System.currentTimeMillis() : 0L, now.ids), true);
                  }
               }
            }
         } catch (Throwable ignored) {
            // tanpa sinyal: diulang nanti
         }
         final int fCode = code;
         final boolean fComplete = complete, fMine = mine;
         final JSONObject fr = r;
         (new Handler(Looper.getMainLooper())).post(() -> this.onRunManualSent(m, fCode, fComplete, fMine, fr));
      })).start();
   }

   private void onRunManualSent(RunOrderLogic.Manual m, int code, boolean complete, boolean mine, @Nullable JSONObject r) {
      runManualSending = false;
      runManualBusy = code == 429;
      runManualRetryAt = code == 200 && complete ? 0L : android.os.SystemClock.elapsedRealtime()
            + (runManualBusy ? RunOrderLogic.RETRY_BUSY_MS : RunOrderLogic.RETRY_MS);
      if (code == 200 && !complete) {
         runManualPartial = runManualPartialAt == m.at ? runManualPartial + 1 : 1;
         runManualPartialAt = m.at;
      }
      if (this.isFinishing() || this.isDestroyed()) return;
      if (code == 200) SyncScheduler.syncNow(this.getApplicationContext());
      if (this.dragRows != null) this.dragReload = true;
      else {
         this.runManual = (new SettingsDao(DatabaseHelper.getInstance(this))).getRunManual();
         if (this.runManual != null && this.runManual.at != m.at) {
            if (!runManualBusy) runManualRetryAt = 0L;
            this.sendRunManual();   // digeser lagi selama menunggu → kirim yang terbaru
         }
      }
      if (mine && code == 200 && r != null) this.showRunManualWarnings(r.optJSONArray("deadline_warnings"));
   }

   /** Janji ⏰ / target 🚰 yang terlewat karena urutan kurir. Urutannya tetap dipakai. */
   private void showRunManualWarnings(@Nullable JSONArray warnings) {
      if (this.dragRows != null) {
         this.dragWarnings = warnings;   // dialog di tengah geseran akan melepas kartunya
         return;
      }
      StringBuilder sb = new StringBuilder();
      boolean fresh = false;
      for (int i = 0; warnings != null && i < warnings.length(); i++) {
         JSONObject w = warnings.optJSONObject(i);
         String text = w != null ? w.optString("text", "").trim() : "";
         if (text.isEmpty()) continue;
         sb.append(text).append("\n\n");
         if (this.runManualWarned.add(w.optString("uuid", text))) fresh = true;
      }
      if (!fresh) return;
      (new AlertDialog.Builder(this)).setTitle("✋ Dengan urutan Anda")
            .setMessage(sb + "Urutan Anda tetap dipakai. Tekan 🔄 untuk rute otomatis.")
            .setPositiveButton("OK", (DialogInterface.OnClickListener) null).show();
   }

   private Transaction runningTransaction() {
      List<Transaction> stops = this.runStops();
      return stops.isEmpty() ? null : (Transaction)stops.get(0);
   }

   private void applyRunModeChrome(List<Transaction> list) {
      int n = list != null ? list.size() : 0;
      List<Transaction> stops = this.runStops();
      this.updateNewQueueTools();
      if (stops.size() == 1) {
         this.tvSummary.setText("\ud83d\ude9a Mengantar: " + safe(((Transaction)stops.get(0)).getCustomerName()) + "  ·  " + Math.max(0, n - 1) + " order menunggu");
      } else if (stops.size() > 1) {
         this.tvSummary.setText("\ud83d\ude9a Mengantar " + stops.size() + " order (1 rit)  ·  " + Math.max(0, n - stops.size()) + " order menunggu"
               + (this.runManual != null ? "\n✋ Urutan Anda sendiri. 🔄 untuk rute otomatis." : ""));
      } else {
         this.tvSummary.setText(n + " order menunggu diproses" + galonSuffix(totalGalonOf(list)));
      }
      // Ringkasan "N order menunggu" redundan dengan badge tab — header biru hanya tampil saat rit berjalan
      // (Mengantar…, badge muatan, Tambah ke Rit) atau di mode terpandu.
      View hdr = (View) this.tvSummary.getParent();
      if (hdr != null) hdr.setVisibility(!stops.isEmpty() || this.guidedMode ? View.VISIBLE : View.GONE);

      this.updateGuidedProductBadges(stops);
      Transaction run = stops.isEmpty() ? null : (Transaction)stops.get(0);
      // Selama rit berjalan layar TIDAK boleh mati/terkunci sendiri — kurir melirik HP di motor
      // (pemberhentian berikutnya, badge muatan) tanpa sempat membuka kunci. Flag jendela, bukan
      // wake lock: otomatis lepas begitu layar ini tak di depan, dan dilepas lagi saat rit selesai.
      if (run != null) {
         this.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
      } else {
         this.getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
      }
      View cardStrategy = this.findViewById(id.cardStrategy);
      if (cardStrategy != null && run != null) {
         cardStrategy.setVisibility(8);
      }

      if (this.tabs != null) {
         this.tabs.setVisibility(run != null || this.guidedMode ? 8 : 0);
      }

      View btnRunReroute = this.findViewById(id.btnRunReroute);
      if (btnRunReroute != null) {
         btnRunReroute.setVisibility(stops.size() > 1 ? 0 : 8);
         // Kurir sendiri minta rute terpendek → urutan khusus Kirim Sejalur dilepas (pilihan sadar) — tapi
         // HANYA setelah server menulis urutan baru; gagal / offline → urutan koridor (titik terjauh
         // terakhir) tetap dipakai, tak jatuh ke kelompok planner.
         btnRunReroute.setOnClickListener((v) -> this.refreshRunRoute(v, false, () -> this.releaseSejalur()));
      }

      android.widget.CheckBox cbAuto = this.findViewById(id.cbRunAutoAdd);
      if (cbAuto != null) {
         cbAuto.setVisibility(run != null ? 0 : 8);
         cbAuto.setOnCheckedChangeListener(null);
         cbAuto.setChecked(new SettingsDao(DatabaseHelper.getInstance(this)).isDeliveryRunAutoAdd());
         cbAuto.setOnCheckedChangeListener((b, on) -> {
            new SettingsDao(DatabaseHelper.getInstance(this)).setDeliveryRunAutoAdd(on);
            if (on) this.markAutoAddBaseline(this.adapter.data);   // yang sudah menunggu tetap menunggu
         });
      }

      View btnRunAdd = this.findViewById(id.btnRunAdd);
      if (btnRunAdd != null) {
         btnRunAdd.setVisibility(run != null ? 0 : 8);
         btnRunAdd.setOnClickListener((v) -> {
            this.showTakeWilayahDialog(true);
         });
      }

      View fabNavigasiRit = this.findViewById(id.fabNavigasiRit);
      if (fabNavigasiRit != null) {
         fabNavigasiRit.setVisibility(run == null || this.guidedMode ? 8 : 0);
      }

      if (this.guidedMode) {
         // Layar terpandu tak pernah menampilkan daftar kartu mentah — rv/tvEmpty digantikan
         // sepenuhnya oleh guidedPanel (lihat updateGuidedPanel).
         if (this.rv != null) this.rv.setVisibility(View.GONE);
         if (this.tvEmpty != null) this.tvEmpty.setVisibility(View.GONE);
         this.updateGuidedPanel(n, stops);
      }
   }

   /** Panel utama guided: order berjalan berikutnya jadi Preview inline, atau layar "Selesai" bila
    *  antrean kosong. Dipanggil dari applyRunModeChrome tiap kali daftar berjalan berubah. */
   private void updateGuidedPanel(int total, List<Transaction> stops) {
      if (this.isFinishing() || this.isDestroyed()) return;
      if (total == 0) {
         this.guidedPreviewShownForId = -1L;
         if (this.guidedDoneScreenShown) return;
         this.guidedDoneScreenShown = true;
         this.showGuidedDoneScreen();
         return;
      }
      this.guidedDoneScreenShown = false;
      if (stops.isEmpty()) return;
      Transaction next = stops.get(0);
      // Preview hanya dirender ULANG saat order BERIKUTNYA benar-benar berganti — bukan tiap
      // applyRunModeChrome (dipanggil sangat sering), kalau tidak peta & kompas dimuat ulang terus.
      if (next.getId() != this.guidedPreviewShownForId) {
         this.guidedPreviewShownForId = next.getId();
         this.showQueuePreview(next);
      }
   }

   /** Layar "🎉 antrean kosong" guided: ringkasan hari ini + kartu Status Pencapaian + jalan
    *  keluar (Trx Baru jual air minum eceran, atau Selesai—Pulang lewat confirmGuidedLogout). */
   private void showGuidedDoneScreen() {
      if (this.guidedPanel == null || this.isFinishing() || this.isDestroyed()) return;
      this.teardownGuidedInlinePreview();
      this.guidedPanel.removeAllViews();
      this.guidedPanel.setVisibility(View.VISIBLE);
      ScrollView scroll = new ScrollView(this);
      LinearLayout content = new LinearLayout(this);
      content.setOrientation(LinearLayout.VERTICAL);
      content.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
      content.setPadding(this.dp(24f), this.dp(32f), this.dp(24f), this.dp(32f));
      scroll.addView(content);
      this.guidedPanel.addView(scroll);

      TextView title = new TextView(this);
      title.setText("🎉 Antrean kosong — semua order sudah diantar.");
      title.setTextSize(17f);
      title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
      title.setTextColor(0xFF0F5132);
      title.setGravity(android.view.Gravity.CENTER);
      content.addView(title);

      final TextView tvStats = new TextView(this);
      tvStats.setText("Memuat statistik hari ini…");
      tvStats.setTextSize(14f);
      tvStats.setTextColor(0xFFB80A97);
      tvStats.setGravity(android.view.Gravity.CENTER);
      LinearLayout.LayoutParams statsLp = new LinearLayout.LayoutParams(-2, -2);
      statsLp.topMargin = this.dp(16f);
      tvStats.setLayoutParams(statsLp);
      content.addView(tvStats);

      final TextView tvNames = new TextView(this);
      tvNames.setTextSize(13f);
      tvNames.setTextColor(-10193781);
      tvNames.setGravity(android.view.Gravity.CENTER);
      LinearLayout.LayoutParams namesLp = new LinearLayout.LayoutParams(-2, -2);
      namesLp.topMargin = this.dp(4f);
      tvNames.setLayoutParams(namesLp);
      content.addView(tvNames);

      final android.widget.HorizontalScrollView chipsScroll = new android.widget.HorizontalScrollView(this);
      chipsScroll.setHorizontalScrollBarEnabled(false);
      final LinearLayout chipsRow = new LinearLayout(this);
      chipsRow.setOrientation(LinearLayout.HORIZONTAL);
      chipsScroll.addView(chipsRow);
      LinearLayout.LayoutParams chipsLp = new LinearLayout.LayoutParams(-2, -2);
      chipsLp.topMargin = this.dp(10f);
      chipsLp.bottomMargin = this.dp(24f);
      chipsScroll.setLayoutParams(chipsLp);
      chipsScroll.setVisibility(View.GONE);
      content.addView(chipsScroll);

      LinearLayout achievementCard = new LinearLayout(this);
      achievementCard.setOrientation(LinearLayout.VERTICAL);
      achievementCard.setPadding(this.dp(14f), this.dp(12f), this.dp(14f), this.dp(12f));
      GradientDrawable achBg = new GradientDrawable();
      achBg.setShape(GradientDrawable.RECTANGLE);
      achBg.setCornerRadius(this.dp(10f));
      achBg.setColor(-920071);
      achievementCard.setBackground(achBg);
      LinearLayout.LayoutParams achLp = new LinearLayout.LayoutParams(-1, -2);
      achLp.topMargin = this.dp(4f);
      achLp.bottomMargin = this.dp(20f);
      achievementCard.setLayoutParams(achLp);
      achievementCard.setVisibility(View.GONE);
      content.addView(achievementCard);
      this.loadGuidedAchievementCard(achievementCard);

      final MoraleCard morale = new MoraleCard(this);
      LinearLayout.LayoutParams moraleLp = new LinearLayout.LayoutParams(-1, -2);
      moraleLp.bottomMargin = this.dp(20f);
      content.addView(morale, moraleLp);
      MoraleFeed.load(this, (s) -> morale.bind(s, true));

      MaterialButton btnTrxBaru = new MaterialButton(this);
      btnTrxBaru.setText("➕ Trx Baru");
      btnTrxBaru.setAllCaps(false);
      btnTrxBaru.setBackgroundTintList(android.content.res.ColorStateList.valueOf(-16553567));
      LinearLayout.LayoutParams trxLp = new LinearLayout.LayoutParams(-2, -2);
      trxLp.bottomMargin = this.dp(10f);
      btnTrxBaru.setLayoutParams(trxLp);
      btnTrxBaru.setOnClickListener((v) -> this.launchGuidedJualAirMinum());
      content.addView(btnTrxBaru);

      MaterialButton btnLogout = new MaterialButton(this);
      btnLogout.setText("🚪 Selesai — Pulang");
      btnLogout.setAllCaps(false);
      btnLogout.setOnClickListener((v) -> this.confirmGuidedLogout());
      content.addView(btnLogout);

      final TransactionDao dao = this.dao;
      new Thread(() -> {
         List<Transaction> history = dao.getDeliveryHistory(500);
         String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
         LinkedHashSet<String> names = new LinkedHashSet<>();
         java.util.LinkedHashMap<String, Integer> qtyByLabel = new java.util.LinkedHashMap<>();
         java.util.LinkedHashMap<String, Integer> colorByLabel = new java.util.LinkedHashMap<>();
         int orders = 0, galon = 0, timedCount = 0;
         long timedSeconds = 0;
         for (Transaction t : history) {
            String local = Ts.local(t.getDeliveryDoneAt());
            if (local.length() < 10 || !local.substring(0, 10).equals(today)) continue;
            orders++;
            galon += Math.max(0, t.getJumlahGalon());
            names.add(safe(t.getCustomerName()));
            long secs = TransactionAdapter.deliverySeconds(t);
            if (secs >= 0) {
               timedSeconds += secs;
               timedCount++;
            }
            List<TransactionItem> items = t.getItems();
            if (items != null) {
               for (TransactionItem it : items) {
                  if (it == null || it.jumlah <= 0) continue;
                  String label = this.chipLabel(it);
                  qtyByLabel.merge(label, it.jumlah, Integer::sum);
                  colorByLabel.putIfAbsent(label, this.chipColor(it));
               }
            }
         }
         String stats = orders == 0 ? "Belum ada pengiriman yang diselesaikan hari ini."
               : orders + " order · " + galon + " galon sudah diantar hari ini"
                     + (timedCount > 0 ? " · rata-rata " + TransactionAdapter.formatDeliverySeconds(timedSeconds / timedCount) : "");
         String namesLine = names.isEmpty() ? "" : "Kepada: " + android.text.TextUtils.join(", ", names);
         this.runOnUiThread(() -> {
            if (this.isFinishing() || this.isDestroyed()) return;
            tvStats.setText(stats);
            tvNames.setText(namesLine);
            if (qtyByLabel.isEmpty()) return;
            chipsRow.removeAllViews();
            for (Map.Entry<String, Integer> e : qtyByLabel.entrySet()) {
               chipsRow.addView(this.makeDetailBadge(e.getKey() + " ×" + e.getValue(),
                     colorByLabel.getOrDefault(e.getKey(), -10193781)));
            }
            chipsScroll.setVisibility(View.VISIBLE);
         });
      }).start();
   }

   /** Kartu "📊 Status Pencapaian" (target penjualan periode berjalan/lalu + galon pekan
    *  ini/lalu) — dihitung server-side (SyncApi#salesTarget) supaya HP tak perlu tahu aturan target
    *  sama sekali. Dimuat async karena butuh panggilan jaringan. */
   private void loadGuidedAchievementCard(LinearLayout card) {
      SyncSettings cfg = this.syncCfg();
      String staffUuid = LocationReporter.currentStaffUuid(this);
      if (!cfg.isEnrolled() || staffUuid == null || staffUuid.isEmpty()) return;
      new Thread(() -> {
         try {
            JSONObject data = new SyncApi(cfg).salesTarget(staffUuid);
            this.runOnUiThread(() -> {
               if (this.isFinishing() || this.isDestroyed()) return;
               this.renderGuidedAchievementCard(card, data);
            });
         } catch (Exception ignored) {
         }
      }).start();
   }

   private void renderGuidedAchievementCard(LinearLayout card, JSONObject data) {
      card.removeAllViews();
      TextView title = new TextView(this);
      title.setText("📊 Status Pencapaian");
      title.setTextSize(13f);
      title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
      title.setTextColor(-13418155);
      card.addView(title);
      boolean any = false;
      if (data.optBoolean("target_enabled", false)) {
         JSONObject current = data.optJSONObject("current");
         JSONObject previous = data.optJSONObject("previous");
         if (current != null) {
            card.addView(this.achievementLine("🎯 Target bulan cut-off ini", current));
            any = true;
         }
         if (previous != null) {
            card.addView(this.achievementLine("🎯 Target bulan cut-off lalu", previous));
            any = true;
         }
      }
      JSONObject week = data.optJSONObject("week");
      JSONObject weekPrev = data.optJSONObject("week_prev");
      if (week != null) {
         card.addView(this.achievementGalonLine("pekan ini", week));
         any = true;
      }
      if (weekPrev != null) {
         card.addView(this.achievementGalonLine("pekan lalu", weekPrev));
         any = true;
      }
      card.setVisibility(any ? View.VISIBLE : View.GONE);
   }

   private TextView achievementLine(String label, JSONObject o) {
      int target = o.optInt("target", 0);
      // Dinilai dari galon terjual; server lama belum mengirim "sold", yang ada hanya poin.
      boolean hasSold = o.has("sold");
      double actual = o.optDouble(hasSold ? "sold" : "actual", 0);
      double pct = o.optDouble(hasSold ? "sold_pct" : "pct", 0.0);
      boolean achieved = target > 0 && actual >= target;
      String suffix = target <= 0 ? "" : (achieved ? " ✅ Tercapai" : " ⏳ Kurang " + GalonText.num(target - actual));
      if (hasSold) suffix += "\nPoin untuk bonus: " + GalonText.num(o.optDouble("actual", 0));
      TextView tv = new TextView(this);
      tv.setText(label + ": " + GalonText.num(actual) + "/" + GalonText.num(target) + (hasSold ? " galon (" : " poin (") + String.format(Locale.US, "%.0f", pct) + "%)" + suffix);
      tv.setTextSize(13f);
      tv.setTextColor(target > 0 && achieved ? -15368131 : -12102295);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
      lp.topMargin = this.dp(4f);
      tv.setLayoutParams(lp);
      return tv;
   }

   /** Galon terjual + keterangan telat. Server lama belum mengirim "sold": yang ada hanya poin, jadi disebut poin. */
   private TextView achievementGalonLine(String period, JSONObject o) {
      TextView tv = new TextView(this);
      if (o.has("sold")) {
         String late = GalonText.late(o.optDouble("late", 0), o.optBoolean("late_no_points", false));
         tv.setText("📦 Galon terjual " + period + ": " + GalonText.num(o.optDouble("sold", 0)) + (late.isEmpty() ? "" : "\n" + late));
      } else {
         tv.setText("📦 Poin " + period + ": " + GalonText.num(o.optDouble("galon", 0)));
      }
      tv.setTextSize(13f);
      tv.setTextColor(-12102295);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
      lp.topMargin = this.dp(4f);
      tv.setLayoutParams(lp);
      return tv;
   }

   private void confirmGuidedLogout() {
      (new AlertDialog.Builder(this)).setTitle("Selesai — Pulang?")
            .setMessage("Antrean sudah kosong. Kamu akan absen pulang dan keluar dari perangkat ini.")
            .setPositiveButton("Ya, Pulang", (d, w) -> this.launchGuidedClockOut())
            .setNegativeButton("Batal", (DialogInterface.OnClickListener)null).show();
   }

   private void launchGuidedClockOut() {
      Intent i = new Intent(this, MainActivity.class);
      i.putExtra(MainActivity.EXTRA_AUTO_CLOCKOUT, true);
      i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
      this.startActivity(i);
      this.finish();
   }

   private void launchGuidedJualAirMinum() {
      Intent i = new Intent(this, TransactionActivity.class);
      i.putExtra("type", "JUAL");
      this.startActivity(i);
   }

   /** Dialog layar-penuh "lihat semua antrean" untuk kurir terpandu (fabGuidedQueue) — dua tab
    *  dipilih lewat popup menu di judul: Antrean Saya (daftar biasa, bisa dicari) atau Antrean Lain
    *  (gabungan order perangkat lain + Pesanan Terbuka, bisa diambil alih langsung dari sini). */
   private void showGuidedFullQueueDialog() {
      if (this.isFinishing() || this.isDestroyed()) return;
      final Dialog dialog = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
      LinearLayout root = new LinearLayout(this);
      root.setOrientation(LinearLayout.VERTICAL);
      root.setBackgroundColor(this.getResources().getColor(color.grey_light));

      LinearLayout header = new LinearLayout(this);
      header.setOrientation(LinearLayout.HORIZONTAL);
      header.setGravity(android.view.Gravity.CENTER_VERTICAL);
      header.setBackgroundColor(ThemeColors.primary(this));
      header.setPadding(this.dp(16f), this.dp(14f), this.dp(4f), this.dp(14f));
      final TextView title = new TextView(this);
      title.setTextColor(-1);
      title.setTextSize(16f);
      title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
      title.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
      header.addView(title);
      android.widget.ImageButton btnClose = new android.widget.ImageButton(this);
      btnClose.setImageResource(drawable.ic_arrow_back);
      btnClose.setBackgroundColor(0);
      btnClose.setColorFilter(-1);
      btnClose.setOnClickListener((v) -> dialog.dismiss());
      header.addView(btnClose);
      root.addView(header);

      final android.widget.FrameLayout body = new android.widget.FrameLayout(this);
      body.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1f));
      root.addView(body);

      final boolean[] showingOther = {false};
      final Runnable[] renderBody = new Runnable[1];
      renderBody[0] = () -> {
         body.removeAllViews();
         if (!showingOther[0]) {
            title.setText("Antrean Saya ▾");
            body.addView(this.buildGuidedMyQueueBody());
         } else {
            title.setText("Antrean Lain ▾");
            body.addView(this.buildGuidedOtherQueueBody(dialog));
         }
      };
      title.setOnClickListener((v) -> {
         PopupMenu menu = new PopupMenu(this, title);
         menu.getMenu().add(0, 0, 0, "Antrean Saya");
         menu.getMenu().add(0, 1, 1, "Antrean Lain");
         menu.setOnMenuItemClickListener((item) -> {
            showingOther[0] = item.getItemId() == 1;
            renderBody[0].run();
            return true;
         });
         menu.show();
      });
      renderBody[0].run();
      dialog.setContentView(root);
      dialog.show();
   }

   /** Tab "Antrean Saya" dalam showGuidedFullQueueDialog — daftar QueueAdapter BIASA tapi TERPISAH
    *  dari adapter utama (this.adapter tetap menampilkan hanya rit berjalan), dipaksa menampilkan
    *  SELURUH antrean via setForceShowAll + kotak cari sendiri via setOverrideQuery. */
   private View buildGuidedMyQueueBody() {
      LinearLayout root = new LinearLayout(this);
      root.setOrientation(LinearLayout.VERTICAL);
      EditText search = new EditText(this);
      search.setHint("Cari nama / no. WA…");
      search.setSingleLine(true);
      search.setBackgroundColor(-1);
      search.setPadding(this.dp(14f), this.dp(10f), this.dp(14f), this.dp(10f));
      LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(-1, -2);
      searchLp.setMargins(this.dp(12f), this.dp(10f), this.dp(12f), this.dp(4f));
      search.setLayoutParams(searchLp);
      root.addView(search);

      RecyclerView rv = new RecyclerView(this);
      rv.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1f));
      rv.setLayoutManager(new LinearLayoutManager(this));
      rv.setPadding(this.dp(12f), this.dp(4f), this.dp(12f), this.dp(12f));
      rv.setClipToPadding(false);
      QueueAdapter listAdapter = new QueueAdapter();
      listAdapter.setForceShowAll(true);
      listAdapter.setData(this.adapter.data);
      rv.setAdapter(listAdapter);
      root.addView(rv);
      this.guidedMyQueueAdapterRef = new java.lang.ref.WeakReference<>(listAdapter);

      search.addTextChangedListener(new TextWatcher() {
         public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
         public void afterTextChanged(Editable s) { }
         public void onTextChanged(CharSequence s, int a, int b, int c) {
            listAdapter.setOverrideQuery(s == null ? "" : s.toString());
         }
      });
      return root;
   }

   /** Tab "Antrean Lain" dalam showGuidedFullQueueDialog — gabungan order perangkat lain (Tab 2) +
    *  Pesanan Terbuka (Tab 3) jadi SATU daftar (buildOtherQueueRows), diurutkan Umur/Jarak, dan bisa
    *  diambil alih langsung dari sini tanpa berpindah tab lagi. */
   private View buildGuidedOtherQueueBody(Dialog hostDialog) {
      LinearLayout root = new LinearLayout(this);
      root.setOrientation(LinearLayout.VERTICAL);

      LinearLayout sortRow = new LinearLayout(this);
      sortRow.setOrientation(LinearLayout.HORIZONTAL);
      sortRow.setPadding(this.dp(12f), this.dp(10f), this.dp(12f), this.dp(6f));
      sortRow.setBackgroundColor(-1);
      final MaterialButton btnAge = new MaterialButton(this);
      btnAge.setText("⏱ Umur");
      btnAge.setAllCaps(false);
      LinearLayout.LayoutParams ageLp = new LinearLayout.LayoutParams(0, -2, 1f);
      ageLp.setMarginEnd(this.dp(6f));
      btnAge.setLayoutParams(ageLp);
      sortRow.addView(btnAge);
      final MaterialButton btnDist = new MaterialButton(this);
      btnDist.setText("📍 Jarak");
      btnDist.setAllCaps(false);
      btnDist.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
      sortRow.addView(btnDist);
      root.addView(sortRow);

      RecyclerView rv = new RecyclerView(this);
      rv.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1f));
      rv.setLayoutManager(new LinearLayoutManager(this));
      rv.setPadding(this.dp(12f), this.dp(8f), this.dp(12f), this.dp(12f));
      rv.setClipToPadding(false);
      root.addView(rv);

      TextView empty = new TextView(this);
      empty.setText("Tidak ada antrean lain saat ini");
      empty.setTextColor(-7035976);
      empty.setTextSize(14f);
      empty.setGravity(android.view.Gravity.CENTER);
      empty.setPadding(this.dp(24f), this.dp(32f), this.dp(24f), this.dp(24f));
      empty.setVisibility(View.GONE);
      root.addView(empty);

      final OtherQueueRowAdapter listAdapter = new OtherQueueRowAdapter(hostDialog);
      rv.setAdapter(listAdapter);
      this.guidedOtherRowsAdapterRef = new java.lang.ref.WeakReference<>(listAdapter);
      List<OtherQueueRow> rows = this.buildOtherQueueRows();
      listAdapter.setData(rows, false);
      empty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
      rv.setVisibility(rows.isEmpty() ? View.GONE : View.VISIBLE);

      Runnable markAge = () -> {
         btnAge.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ThemeColors.primary(this)));
         btnDist.setBackgroundTintList(android.content.res.ColorStateList.valueOf(-5194043));
      };
      Runnable markDist = () -> {
         btnDist.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ThemeColors.primary(this)));
         btnAge.setBackgroundTintList(android.content.res.ColorStateList.valueOf(-5194043));
      };
      markAge.run();
      btnAge.setOnClickListener((v) -> {
         markAge.run();
         listAdapter.sort(false);
      });
      btnDist.setOnClickListener((v) -> {
         markDist.run();
         listAdapter.sort(true);
      });
      return root;
   }

   /** Satu baris "Antrean Lain" gabungan — sumbernya bisa order perangkat lain (json != null, dari
    *  OtherDevicesAdapter.rawData) ATAU Pesanan Terbuka lokal (trx != null, dari
    *  OpenDispatchAdapter.rawData); persis satu dari keduanya yang terisi. */
   private static class OtherQueueRow {
      final JSONObject json;
      final Transaction trx;
      final String badgeName;
      final String note;
      final String meta;
      final boolean hasOngkir;
      final String adminAreaText;
      final String itemsCsv;
      final long elapsedMs;
      final double distKm;
      final boolean pickupOnly;

      OtherQueueRow(JSONObject json, Transaction trx, String badgeName, String note, String meta,
            boolean hasOngkir, String adminAreaText, String itemsCsv, long elapsedMs, double distKm,
            boolean pickupOnly) {
         this.json = json;
         this.trx = trx;
         this.badgeName = badgeName;
         this.note = note;
         this.meta = meta;
         this.hasOngkir = hasOngkir;
         this.adminAreaText = adminAreaText;
         this.itemsCsv = itemsCsv;
         this.elapsedMs = elapsedMs;
         this.distKm = distKm;
         this.pickupOnly = pickupOnly;
      }
   }

   /** Order perangkat lain yang MASIH menunggu (belum in_progress & punya koordinat) — dipakai
    *  sebagai pin 📦 tambahan di peta guided (lihat buildMiniMapHtml) supaya kurir tahu ada order
    *  lain di sekitarnya sebelum memutuskan mengambil rute mana. */
   private JSONArray buildOtherPendingForMap() {
      JSONArray out = new JSONArray();
      if (this.otherDevicesAdapter != null) {
         for (JSONObject o : this.otherDevicesAdapter.rawData) {
            if (o.optBoolean("in_progress", false)) continue;
            double lat = o.optDouble("latitude", 0.0);
            double lng = o.optDouble("longitude", 0.0);
            if (lat != 0.0 || lng != 0.0) out.put(o);
         }
      }
      return out;
   }

   /** Dicari lewat GuidedMapBridge ketika kurir mengetuk pin 📦 order lain di peta. */
   private JSONObject findOtherDeviceOrderByUuid(String uuid) {
      if (this.otherDevicesAdapter != null && uuid != null && !uuid.isEmpty()) {
         for (JSONObject o : this.otherDevicesAdapter.rawData) {
            if (uuid.equals(o.optString("uuid", ""))) return o;
         }
      }
      return null;
   }

   /** Jembatan JS "Android" di WebView peta guided (renderGuidedInline) — satu-satunya cara peta
    *  (JavaScript, tak bisa memanggil method Activity langsung) meminta detail order lain diketuk. */
   private class GuidedMapBridge {
      @JavascriptInterface
      public void showOtherDetail(String uuid) {
         DeliveryQueueActivity.this.runOnUiThread(() -> {
            if (DeliveryQueueActivity.this.isFinishing() || DeliveryQueueActivity.this.isDestroyed()) return;
            JSONObject o = DeliveryQueueActivity.this.findOtherDeviceOrderByUuid(uuid);
            if (o != null) DeliveryQueueActivity.this.showOtherDeviceOrderDetail(o);
         });
      }
   }

   private List<OtherQueueRow> buildOtherQueueRows() {
      List<OtherQueueRow> out = new ArrayList<>();
      HashSet<String> seen = new HashSet<>();
      if (this.otherDevicesAdapter != null) {
         for (JSONObject o : this.otherDevicesAdapter.rawData) {
            String uuid = o.optString("uuid", "");
            if (uuid.isEmpty() || seen.add(uuid)) out.add(this.rowFromJson(o));
         }
      }
      if (this.openDispatchAdapter != null) {
         for (Transaction t : this.openDispatchAdapter.rawData) {
            String trxUuid = this.dao.getSyncUuidById(t.getId());
            if (trxUuid == null || trxUuid.isEmpty() || seen.add(trxUuid)) out.add(this.rowFromTransaction(t));
         }
      }
      return out;
   }

   private OtherQueueRow rowFromJson(JSONObject o) {
      boolean campaignPriority = o.optBoolean(DatabaseHelper.COL_CAMP_PRIORITY, false);
      boolean orderPriority = o.optBoolean("order_priority", false);
      String customerUuid = o.optString("customer_uuid", "");
      Customer c = customerUuid.isEmpty() ? null : this.customerDao.getBySyncUuid(customerUuid);
      String badgeName = (orderPriority ? "⚡ " : "") + (campaignPriority ? "⭐ " : "")
            + (c != null && c.isIncomplete() ? "❗ " : "") + o.optString("name", "");
      long elapsedMs = elapsedMillis(o.optString("queued_at", null));
      double lat = o.optDouble("latitude", 0.0);
      double lng = o.optDouble("longitude", 0.0);
      double distKm = (lat == 0.0 && lng == 0.0) ? Double.MAX_VALUE : this.distKmFromMe(lat, lng);
      StringBuilder meta = new StringBuilder();
      if (isBeingDelivered(o)) meta.append("🚚 Sedang diantar").append(headingSuffix(o));
      String deviceLabel = o.optString("device_group_label", "");
      if (!deviceLabel.isEmpty()) meta.append(meta.length() > 0 ? " · " : "").append("📱 ").append(deviceLabel);
      meta.append(meta.length() > 0 ? " · " : "").append(o.optInt("galon", 0)).append(" galon");
      meta.append(checkoutLegSuffix(o));
      meta.append(receiptSuffix(o.optString("receipt_no", "")));
      meta.append(orderedSuffix(o.optString("ordered_at", "")));
      meta.append(sourceWaSuffix(o.optString("source_wa", "")));
      double ongkir = o.optDouble("ongkir", 0.0);
      String locationLine = queueLocationLine(c, o, formatJarak(distKm));
      return new OtherQueueRow(o, null, badgeName, o.optString("note", ""), meta.toString(),
            ongkir > 0.0, locationLine, o.optString("items", ""),
            elapsedMs, distKm, o.optBoolean("pickup_only", false));
   }

   private OtherQueueRow rowFromTransaction(Transaction t) {
      String badgeName = (t.isOpenDispatch() ? "🎲 " : "") + (t.isCustomerPriority() ? "⭐ " : "")
            + (t.isCustomerDataIncomplete() ? "❗ " : "") + (t.isComplained() ? "😠 " : "")
            + (t.getFailedCount() > 0 ? "[Gagal " + t.getFailedCount() + "x] " : "") + safe(t.getCustomerName());
      long elapsedMs = elapsedMillis(t.getDeliveryQueuedAt());
      // distKmFromMe (bukan distOrInf): tanpa fix GPS (myLat/myLng masih 0,0 — izin ditolak, belum
      // ada lastLocation) jarak = MAX_VALUE → formatJarak null → baris 📍 tanpa jarak, bukan
      // "12.000 km" yang diukur dari titik 0,0. Cermin rowFromJson & QueueAdapter/OpenDispatchAdapter.
      double tLat = effectiveLat(t);
      double tLng = effectiveLng(t);
      double distKm = (tLat == 0.0 && tLng == 0.0) ? Double.MAX_VALUE : this.distKmFromMe(tLat, tLng);
      String meta = t.getJumlahGalon() + " galon · Rp " + formatRupiah(t.getTotalHarga()) + checkoutLegSuffix(t) + receiptSuffix(t.getReceiptNo()) + orderedSuffix(t) + sourceWaSuffix(t.getSourceWa());
      Customer c = t.getCustomerId() > 0 ? this.customerDao.getById(t.getCustomerId()) : null;
      String locationLine = queueLocationLine(areaLabel(c, t), formatJarak(distKm));
      return new OtherQueueRow(null, t, badgeName, t.getCatatan(), meta, t.getOngkir() > 0.0,
            locationLine, null, elapsedMs, distKm, isPickupOnly(t));
   }

   private double distKmFromMe(double lat, double lng) {
      if (this.myLat == 0.0 && this.myLng == 0.0) return Double.MAX_VALUE;
      return haversineKm(this.myLat, this.myLng, lat, lng);
   }

   private void claimOtherQueueRow(OtherQueueRow row) {
      if (row.json != null) {
         this.confirmTakeOverOtherDevices(row.json);
      } else if (row.trx != null) {
         this.confirmAmbilAlih(row.trx);
      }
   }

   private void openOtherQueueRowDetail(OtherQueueRow row) {
      if (row.json != null) {
         this.showOtherDeviceOrderDetail(row.json);
      } else if (row.trx != null) {
         this.showOrderDetail(row.trx);
      }
   }

   /** Adapter "Antrean Lain" gabungan dalam showGuidedFullQueueDialog — daur ulang layout
    *  item_other_device_compact.xml persis seperti OtherDevicesAdapter, tapi sumber datanya sudah
    *  digabung (OtherQueueRow) sehingga satu daftar mencakup dua sumber sekaligus. */
   private class OtherQueueRowAdapter extends RecyclerView.Adapter<OtherQueueRowAdapter.VH> {
      private final Dialog hostDialog;
      private List<OtherQueueRow> data = new ArrayList<>();
      /** Urutan aktif (tombol Umur/Jarak) — dipertahankan saat baris disusun ulang. */
      private boolean byDistance = false;

      OtherQueueRowAdapter(Dialog hostDialog) {
         this.hostDialog = hostDialog;
      }

      void setData(List<OtherQueueRow> rows, boolean byDistance) {
         this.data = rows != null ? new ArrayList<>(rows) : new ArrayList<>();
         this.sort(byDistance);
      }

      void sort(boolean byDistance) {
         this.byDistance = byDistance;
         if (byDistance) {
            this.data.sort((a, b) -> Double.compare(a.distKm, b.distKm));
         } else {
            this.data.sort((a, b) -> Long.compare(b.elapsedMs, a.elapsedMs));
         }
         this.notifyDataSetChanged();
      }

      @NonNull
      public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
         View v = LayoutInflater.from(parent.getContext()).inflate(layout.item_other_device_compact, parent, false);
         return new VH(v);
      }

      public void onBindViewHolder(@NonNull VH h, int position) {
         OtherQueueRow row = this.data.get(position);
         DeliveryQueueActivity.bindOrderNote(h.tvOrderNote, row.note);
         h.tvCustomer.setText(row.badgeName);
         DeliveryQueueActivity.bindDeadlineBadge(h.tvDeadline, row.json != null ? deadlineView(row.json) : row.trx);
         DeliveryQueueActivity.bindElapsedBadge(h.tvElapsed, row.elapsedMs);
         h.tvMeta.setText(row.meta);
         h.tvOngkir.setVisibility(row.hasOngkir ? View.VISIBLE : View.GONE);
         DeliveryQueueActivity.bindPickupOnlyBadge(h.tvPickupOnly, row.pickupOnly);
         if (row.itemsCsv != null) {
            DeliveryQueueActivity.this.bindOtherDeviceChips(h.productChips, row.itemsCsv, row.json);
         } else {
            DeliveryQueueActivity.this.bindProductChips(h.productChips, row.trx);
         }
         DeliveryQueueActivity.bindLocationLine(h.tvAdminArea, row.adminAreaText);
         h.btnMore.setVisibility(View.GONE);
         boolean deliveringRaw = row.json != null && DeliveryQueueActivity.isBeingDelivered(row.json);
         boolean delivering = deliveringRaw && !DeliveryQueueActivity.this.isAdminUser();   // Admin tetap boleh mengambil
         h.btnTakeOver.setText(delivering ? "🚚" : (deliveringRaw ? "⛔📥" : "📥"));
         h.btnTakeOver.setAlpha(delivering ? 0.5F : 1.0F);
         final String rowUuid = row.json != null ? row.json.optString("uuid", "") : null;
         final boolean awaiting = DeliveryQueueActivity.bindClaimRequest(h.tvClaimRequest, h.btnTakeOver, rowUuid, delivering);
         h.btnTakeOver.setOnClickListener((v) -> {
            if (delivering) {
               DeliveryQueueActivity.this.toastBeingDelivered(row.json);
               return;
            }
            if (awaiting) {
               Toast.makeText(DeliveryQueueActivity.this, ClaimRequests.blockedToast(rowUuid), Toast.LENGTH_LONG).show();
               return;
            }
            this.hostDialog.dismiss();
            DeliveryQueueActivity.this.claimOtherQueueRow(row);
         });
         h.itemView.setOnClickListener((v) -> DeliveryQueueActivity.this.openOtherQueueRowDetail(row));
      }

      public int getItemCount() {
         return this.data.size();
      }

      class VH extends RecyclerView.ViewHolder {
         TextView tvCustomer, tvElapsed, tvMeta, tvOngkir, tvPickupOnly, tvAdminArea, tvOrderNote, tvClaimRequest, tvDeadline;
         LinearLayout productChips;
         MaterialButton btnMore, btnTakeOver;

         VH(View v) {
            super(v);
            this.tvDeadline = v.findViewById(id.tvDeadline);
            this.tvClaimRequest = v.findViewById(id.tvClaimRequest);
            this.tvCustomer = v.findViewById(id.tvCustomer);
            this.tvElapsed = v.findViewById(id.tvElapsed);
            this.tvMeta = v.findViewById(id.tvMeta);
            this.tvOngkir = v.findViewById(id.tvOngkir);
            this.tvPickupOnly = v.findViewById(id.tvPickupOnly);
            this.tvAdminArea = v.findViewById(id.tvAdminArea);
            this.tvOrderNote = v.findViewById(id.tvOrderNote);
            this.productChips = v.findViewById(id.productChips);
            this.btnMore = v.findViewById(id.btnMore);
            this.btnTakeOver = v.findViewById(id.btnTakeOver);
         }
      }
   }

   /** Tiap 30 detik (guidedRitRefillTicker) selama rit berjalan: cek apakah order BARU sudah masuk
    *  antrean dan rit yang sedang jalan masih cukup muatannya untuk menampungnya sekalian — kalau
    *  ya, tawarkan lewat showGuidedRitRefillOffer alih-alih kurir harus kembali lagi nanti. */
   private void checkGuidedRitRefill() {
      if (!this.guidedMode || this.isFinishing() || this.isDestroyed() || !this.isRunning()) return;
      int maxLoad = this.syncCfg().getMaxLoad();
      if (maxLoad <= 0) return;
      int loaded = 0;
      for (Transaction t : this.runStops()) {
         loaded += isPickupOnly(t) ? 0 : Math.max(0, t.getJumlahGalon());
      }
      if (loaded >= maxLoad) return;
      final int loadedFinal = loaded;
      final int maxLoadFinal = maxLoad;
      final TransactionDao dao = this.dao;
      new Thread(() -> {
         List<Transaction> queue = dao.getDeliveryQueue();
         List<Transaction> fits = new ArrayList<>();
         int running = loadedFinal;
         for (Transaction t : queue) {
            if (t == null || t.isOpenDispatch() || this.runningIds.contains(t.getId())
                  || this.guidedRitRefillDeclinedIds.contains(t.getId())) {
               continue;
            }
            int next = running + (isPickupOnly(t) ? 0 : Math.max(0, t.getJumlahGalon()));
            if (next <= maxLoadFinal) {
               fits.add(t);
               running = next;
            }
         }
         this.runOnUiThread(() -> {
            if (this.isFinishing() || this.isDestroyed() || fits.isEmpty()) return;
            if (this.guidedRitOffer == null || !this.guidedRitOffer.isShowing()) {
               this.showGuidedRitRefillOffer(fits);
            }
         });
      }).start();
   }

   private void showGuidedRitRefillOffer(List<Transaction> fits) {
      if (this.isFinishing() || this.isDestroyed()) return;
      this.guidedRitOffer = (new AlertDialog.Builder(this)).setIcon(android.R.drawable.ic_dialog_alert)
            .setCancelable(false).setTitle("❗ Antrean Baru Masuk")
            .setMessage(fits.size() + " order baru masuk antrean dan rit ini masih muat:\n\n"
                  + this.numberedNames(fits) + "\n\nTambahkan ke rit yang sedang berjalan sekarang?")
            .setPositiveButton("YA", (d, w) -> this.acceptGuidedRitRefill(fits))
            .setNegativeButton("Ikutkan Rit Selanjutnya", (d, w) -> {
               for (Transaction t : fits) this.guidedRitRefillDeclinedIds.add(t.getId());
            }).show();
   }

   private void acceptGuidedRitRefill(List<Transaction> fits) {
      for (Transaction t : fits) {
         this.dao.startDelivery(t.getId());
         this.runningIds.add(t.getId());
      }
      this.persistRunning();
      this.adapter.notifyDataSetChanged();
      this.renderStrategy(this.adapter.data);
      this.applyRunModeChrome(this.adapter.data);
      SyncScheduler.syncNow(this.getApplicationContext());
   }

   private static boolean isPickupOnly(Transaction t) {
      return "KEMBALI".equals(t.getType());
   }

   private static double distOrInf(Transaction t, double olat, double olng) {
      double lat = effectiveLat(t);
      double lng = effectiveLng(t);
      return lat == (double)0.0F && lng == (double)0.0F ? Double.MAX_VALUE : haversineKm(olat, olng, lat, lng);
   }

   private static String formatJarak(double km) {
      if (km == Double.MAX_VALUE) {
         return null;
      } else {
         // Koma desimal Indonesia ("1,2 km") — sama dengan tab Perangkat Lain & OtherDeviceQueueActivity,
         // supaya baris 📍 di semua kartu antrean berformat satu. Hanya untuk tampilan (tak diparse).
         return km < (double)1.0F ? Math.round(km * (double)1000.0F) + " m" : String.format(Locale.US, "%.1f km", km).replace('.', ',');
      }
   }

   private void openMapsNavigation(double lat, double lng) {
      NavigationPipActivity.startMaps(this, NavigationPipActivity.singleNavIntent(this, lat, lng, false));
   }

   private String trackLinkOrToast(Transaction t) {
      SyncSettings cfg = new SyncSettings(new SettingsDao(DatabaseHelper.getInstance(this)));
      if (!cfg.isEnrolled()) {
         Toast.makeText(this, "Perangkat belum terhubung ke server (provisioning)", 1).show();
         return null;
      } else {
         String token = t.getDeliveryToken();
         if (token != null && !token.isEmpty()) {
            return cfg.getTrackBaseUrl() + "/tracking/" + token;
         } else {
            Toast.makeText(this, "Order ini belum memiliki link lacak (dibuat sebelum fitur aktif)", 1).show();
            return null;
         }
      }
   }

   private String composeTrackMessage(Transaction t, String link) {
      return "Assalamualaikum, Pelanggan Yth. Saat ini kami sedang mengirimkan pesananmu. Terima kasih!\n\nPantau live lokasi kurir di sini:\n" + link;
   }

   private void sendTrackLink(Transaction t) {
      String link = this.trackLinkOrToast(t);
      if (link != null) {
         String phone = t.getCustomerPhone();
         if (phone != null && !phone.trim().isEmpty()) {
            // WA Bridge server dulu (akun dipilih server sesuai prioritas); gagal → buka wa.me.
            String msg = this.composeTrackMessage(t, link);
            com.crowja.damiupos.wa.WaBridgeSend.sendOrFallback(this,
                  com.crowja.damiupos.wa.WaBridgeSend.Msg.to(phone, msg).type("diantar")
                        .customerId(t.getCustomerId()).transactionId(t.getId()),
                  null,
                  () -> this.openWhatsApp(phone, msg));
         } else {
            Toast.makeText(this, "Pelanggan belum memiliki nomor WhatsApp", 0).show();
         }
      }
   }

   /** uuid pesanan yang kurirnya SUDAH melewati gerbang kirim-lebih-awal (sekali per proses — tak ditanya ulang saat Selesai). */
   private static final java.util.Set<String> EARLY_OK = java.util.Collections.synchronizedSet(new HashSet<>());

   /** "Senin, 30/11 08:00" dari stempel kirim-mulai lokal. */
   private static String notBeforeLabel(String raw) {
      long ms = Ts.millis(raw);
      if (ms == Long.MAX_VALUE) return raw != null ? raw : "-";
      return new SimpleDateFormat("EEEE, dd/MM HH:mm", new Locale("id", "ID")).format(new Date(ms));
   }

   /**
    * GERBANG KIRIM LEBIH AWAL: pesanan yang pelanggannya minta dikirim mulai tanggal tertentu tetap akan diantar
    * sebelum waktunya. Tiga lapis: (1) peringatan keras + ALASAN wajib (min. 10 huruf), (2) "pelanggan sudah setuju?",
    * (3) "alasan dicatat di Jurnal & dilaporkan ke admin". Lolos → alasan dikirim ke server (jurnal + bel), lalu lanjut.
    *
    * @param items {Transaction, uuid, label jadwal, alasan pelanggan}
    */
   private void showEarlyDeliveryGate(List<Object[]> items, String stage, Runnable proceed) {
      final boolean nav = this.navWanted();   // alasannya bisa lama diketik
      StringBuilder who = new StringBuilder();
      for (Object[] it : items) {
         Transaction t = (Transaction) it[0];
         String cr = it[3] != null ? String.valueOf(it[3]).trim() : "";
         String why = !cr.isEmpty() && !"null".equals(cr) ? " (" + cr + ")" : "";
         who.append("• ").append(safe(t.getCustomerName())).append(" — minta dikirim mulai ").append(it[2]).append(why).append('\n');
      }
      IncompleteCustomerDialog.playAlarm(this);
      int pad = this.dp(20f);
      LinearLayout box = new LinearLayout(this);
      box.setOrientation(LinearLayout.VERTICAL);
      box.setPadding(pad, this.dp(8f), pad, 0);
      TextView msg = new TextView(this);
      msg.setText(who + "\nPELANGGAN BELUM MAU DIKIRIM SEKARANG. Mengantar sebelum jadwal melanggar permintaan pelanggan.\n\n"
            + "Kalau tetap harus dikirim sekarang, tulis ALASANNYA (mis. pelanggan menelepon minta dimajukan):");
      msg.setTextColor(0xFFB71C1C);
      msg.setTextSize(14f);
      box.addView(msg);
      android.widget.EditText reason = new android.widget.EditText(this);
      reason.setHint("Alasan dikirim lebih awal…");
      reason.setMinLines(2);
      box.addView(reason);
      ScrollView sv = new ScrollView(this);
      sv.addView(box);
      AlertDialog d1 = (new AlertDialog.Builder(this)).setCancelable(false).setIcon(17301543)
            .setTitle("⛔ BELUM WAKTUNYA DIKIRIM!")
            .setView(sv)
            .setPositiveButton("Tetap kirim (1/3)", null)
            .setNegativeButton("Batal — jangan kirim", (d, w) -> this.cancelStart())
            .create();
      d1.setOnShowListener(x -> d1.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
         String r = reason.getText().toString().trim();
         if (r.length() < 10) {
            reason.setError("Tulis alasan yang jelas (minimal 10 huruf)");
            return;
         }
         d1.dismiss();
         (new AlertDialog.Builder(this)).setCancelable(false).setIcon(17301543)
               .setTitle("⚠️ Konfirmasi 2/3")
               .setMessage("Apakah pelanggan SUDAH DIHUBUNGI dan SETUJU dikirim sekarang?\n\n" + who)
               .setPositiveButton("Ya, pelanggan setuju (2/3)", (d2, w2) -> (new AlertDialog.Builder(this)).setCancelable(false)
                     .setIcon(17301543)
                     .setTitle("⚠️ Konfirmasi 3/3 — terakhir")
                     .setMessage("Alasan Anda:\n\"" + r + "\"\n\nAkan DICATAT di Jurnal Pesanan dan DILAPORKAN ke owner/admin. "
                           + "Tetap kirim sekarang?")
                     .setPositiveButton("YA, KIRIM SEKARANG (3/3)", (d3, w3) -> {
                        this.sendEarlyReasons(items, r, stage);
                        this.keepNav(nav);
                        proceed.run();
                     })
                     .setNegativeButton("Batal", (d3, w3) -> this.cancelStart())
                     .show())
               .setNegativeButton("Batal", (d2, w2) -> this.cancelStart())
               .show();
      }));
      d1.show();
   }

   /** Tandai lolos gerbang + kirim alasan ke server (jurnal + bel admin). Gagal kirim tak menahan kurir. */
   private void sendEarlyReasons(List<Object[]> items, String reason, String stage) {
      SyncSettings cfg = this.syncCfg();
      List<String> uuids = new ArrayList<>();
      for (Object[] it : items) {
         String u = (String) it[1];
         if (u == null || u.isEmpty()) continue;
         EARLY_OK.add(u);
         uuids.add(u);
      }
      if (!cfg.isEnrolled() || uuids.isEmpty()) return;
      final android.content.Context app = this.getApplicationContext();
      (new Thread(() -> {
         int fail = 0;
         for (String u : uuids) {
            try {
               (new SyncApi(cfg)).confirmEarlyDelivery(u, reason, stage);
            } catch (Throwable e) {
               fail++;
            }
         }
         if (fail > 0) {
            final int f = fail;
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> Toast.makeText(app,
                  "Alasan kirim lebih awal belum terkirim ke server (" + f + ") — periksa koneksi.", Toast.LENGTH_LONG).show());
         }
      })).start();
   }

   private void maybeWarnIncompleteThenComplete(Transaction t) {
      String nbUuid = this.dao.getSyncUuidById(t.getId());
      if (t.isBeforeNotBefore(System.currentTimeMillis()) && !EARLY_OK.contains(nbUuid)) {
         List<Object[]> one = new ArrayList<>();
         one.add(new Object[]{t, nbUuid, notBeforeLabel(t.getDeliveryNotBefore()), t.getDeliveryNotBeforeReason()});
         this.showEarlyDeliveryGate(one, "complete", () -> this.maybeWarnIncompleteThenComplete(t));
         return;
      }
      Customer c = t.getCustomerId() > 0L ? this.customerDao.getById(t.getCustomerId()) : null;
      String note = this.completionNoteFor(t, c);
      if (note.isEmpty()) {
         this.completeGates(t, c);
      } else {
         this.showCompletionNote(t, note, () -> this.completeGates(t, c));
      }
   }

   private String completionNoteFor(Transaction t, Customer c) {
      return c == null ? "" : this.completionNoteFor(t, c, this.customerDao.getCompletionNoteCopies(c.getPhone()));
   }

   private String completionNoteFor(Transaction t, Customer c, List<List<Customer.Location>> copies) {
      if (c == null || "Umum".equals(c.getName())) return "";
      return CompletionNote.resolve(c, copies, t.getDeliveryDestName(), t.getDeliveryDestLat(), t.getDeliveryDestLng());
   }

   /** Catatan lokasi tujuan di kartu antrean ("🏠 Titip di teras"); ketuk = baca utuh. */
   private void bindPlaceNote(TextView tv, Transaction t, String note) {
      String card = CompletionNote.forCard(note);
      tv.setText(card);
      tv.setVisibility(card.isEmpty() ? View.GONE : View.VISIBLE);
      if (card.isEmpty()) {
         tv.setOnClickListener(null);
         tv.setClickable(false);
      } else {
         tv.setOnClickListener((v) -> (new AlertDialog.Builder(this)).setTitle("📌 " + safe(t.getCustomerName()))
               .setMessage(note).setPositiveButton("Tutup", (DialogInterface.OnClickListener) null).show());
      }
   }

   /**
    * Catatan penyelesaian lokasi tujuan (diisi di form pelanggan web/HP). Konfirmasi DUA KALI: ketukan pertama
    * mengokang tombol (jeda singkat supaya ketuk ganda tak meloloskannya), ketukan kedua melanjutkan alur Selesai.
    */
   private void showCompletionNote(Transaction t, String note, Runnable proceed) {
      AlertDialog dlg = (new AlertDialog.Builder(this))
            .setTitle("📌 Catatan Penyelesaian — " + safe(t.getCustomerName()))
            .setMessage(note)
            .setPositiveButton("SELESAI", (DialogInterface.OnClickListener) null)
            .setNegativeButton("Batal", (DialogInterface.OnClickListener) null)
            .create();
      dlg.setOnShowListener((shown) -> {
         android.widget.Button ok = dlg.getButton(-1);
         boolean[] armed = new boolean[1];
         ok.setOnClickListener((v) -> {
            if (!armed[0]) {
               armed[0] = true;
               ok.setEnabled(false);
               ok.setText("KETUK SEKALI LAGI UNTUK KONFIRMASI");
               ok.postDelayed(() -> ok.setEnabled(true), 600L);
               return;
            }
            dlg.dismiss();
            proceed.run();
         });
      });
      dlg.show();
   }

   /** Gerbang data pelanggan (masalah, foto, koordinat) lalu konfirmasi Selesai. */
   private void completeGates(Transaction t, Customer c) {
      if (c != null && !"Umum".equals(c.getName())) {
         if (c.hasOpenIssue() && (new SettingsDao(DatabaseHelper.getInstance(this))).isBlockDeliveryOnIssueEnabled()) {
            this.showIssueBlockThenComplete(t, c);
         } else {
            boolean noPhoto = !hasDestPhoto(t, c);
            boolean noCoord = !c.hasCoordinates();
            if (!noPhoto && !noCoord) {
               this.complete(t, false);
            } else {
               // WAJIB (sejak 1.4.257, tanpa melihat setelan): lengkapi foto/lokasi sekarang, atau selesai TANPA POIN.
               boolean mandatory = true;
               if (mandatory) {
                  this.showMandatoryDataGate(t, c, noPhoto, noCoord);
               } else {
                  StringBuilder missing = new StringBuilder();
                  if (noPhoto) {
                     missing.append("• Belum ada FOTO rumah\n");
                  }

                  if (noCoord) {
                     missing.append("• KOORDINAT lokasi belum ditandai\n");
                  }

                  this.playIncompleteAlertSound();
                  (new AlertDialog.Builder(this)).setIcon(17301543).setTitle("⚠️ Lengkapi Data Pelanggan!").setMessage("Pelanggan \"" + c.getName() + "\" belum lengkap:\n\n" + missing + "\nSegera FOTO rumah dan/atau TANDAI koordinat pelanggan ini sebelum meninggalkan lokasi.").setPositiveButton("LENGKAPI SEKARANG", (d, w) -> this.startActivity((new Intent(this, CustomerFormActivity.class)).putExtra("customer_id", c.getId()))).setNegativeButton("NANTI", (d, w) -> this.complete(t, false)).show();
               }
            }
         }
      } else {
         this.complete(t, false);
      }
   }

   /** Order yang menunggu staf melengkapi foto/lokasi pelanggan (form dibuka dari gerbang) — dicek lagi di onResume. */
   private long dataGateTrxId = 0L;

   /**
    * Gerbang WAJIB saat Selesai: pelanggan tanpa FOTO dan/atau LOKASI. Tombol langsung membuka kamera
    * foto+koordinat / GPS di form pelanggan; kembali ke sini → dicek ulang dan, bila lengkap, Selesai berlanjut
    * dengan poin normal. "Tetap selesai" (dua ketukan) = order selesai TANPA POIN GALON (markDelivered revoke).
    */
   /**
    * Foto yang dihitung gerbang Selesai = foto LOKASI TUJUAN order (Customer.hasPhotoForDest), bukan
    * sembarang foto pelanggan; tujuan reseller tetap aturan lama. Foto yang baru diambil di panel
    * navigasi (belum tertarik sinkron) ikut dihitung lewat DestPhotoMemo.
    */
   private static boolean hasDestPhoto(Transaction t, Customer c) {
      if (t.isResellerDestination()) return c.hasPhoto();
      return c.hasPhotoForDest(t.getDeliveryDestName())
            || com.crowja.damiupos.db.DestPhotoMemo.recentlyTaken(t.getCustomerId(), t.getDeliveryDestName());
   }

   private void showMandatoryDataGate(Transaction t, Customer c, boolean noPhoto, boolean noCoord) {
      StringBuilder missing = new StringBuilder();
      String dest = t.getDeliveryDestName() != null ? t.getDeliveryDestName().trim() : "";
      if (noPhoto) missing.append(dest.isEmpty() || t.isResellerDestination()
            ? "• Belum ada FOTO rumah\n" : "• Lokasi tujuan \"" + dest + "\" belum punya FOTO\n");
      if (noCoord) missing.append("• LOKASI (koordinat) belum ditandai\n");
      this.playIncompleteAlertSound();
      int pad = this.dp(20f);
      LinearLayout box = new LinearLayout(this);
      box.setOrientation(LinearLayout.VERTICAL);
      box.setPadding(pad, this.dp(8f), pad, 0);
      TextView msg = new TextView(this);
      msg.setText("Pelanggan \"" + safe(c.getName()) + "\" belum lengkap:\n\n" + missing
            + "\nWAJIB dilengkapi sekarang. Kalau tetap diselesaikan tanpa melengkapi, POIN GALON order ini TIDAK dikreditkan.");
      msg.setTextColor(0xFF212121);
      msg.setTextSize(14f);
      box.addView(msg);
      final AlertDialog[] holder = new AlertDialog[1];
      java.util.function.BiFunction<String, Integer, android.widget.Button> mk = (label, color) -> {
         android.widget.Button b = new android.widget.Button(this);
         b.setText(label);
         b.setAllCaps(false);
         b.setTextColor(0xFFFFFFFF);
         b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color));
         LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
         lp.topMargin = this.dp(8f);
         b.setLayoutParams(lp);
         box.addView(b);
         return b;
      };
      String quick = noPhoto ? CustomerFormActivity.QUICK_PHOTO_COORD : CustomerFormActivity.QUICK_LOCATION;
      mk.apply(noPhoto ? "📷 Foto rumah + lokasi sekarang" : "📍 Tandai lokasi sekarang", ThemeColors.primary(this)).setOnClickListener((v) -> {
         if (holder[0] != null) holder[0].dismiss();
         this.dataGateTrxId = t.getId();
         this.startActivity(CustomerFormActivity.withQuickDest(new Intent(this, CustomerFormActivity.class), t).putExtra("customer_id", c.getId())
               .putExtra(CustomerFormActivity.EXTRA_QUICK_CAPTURE, quick));
      });
      if ((new SettingsDao(DatabaseHelper.getInstance(this))).isRevokeCreditIncompleteEnabled()) {
         mk.apply("✅ Sudah diperbaiki (ajukan ke owner)…", 0xFF2E7D32).setOnClickListener((v) -> {
            if (holder[0] != null) holder[0].dismiss();
            IssueResolveDialog.show(this, c, "delivery_incomplete", () -> this.completeAfterResolve(t, true));
         });
      }
      android.widget.Button noPoin = mk.apply("Tetap selesai TANPA POIN", 0xFFB71C1C);
      final boolean[] armed = {false};
      noPoin.setOnClickListener((v) -> {
         if (!armed[0]) {
            armed[0] = true;
            noPoin.setText("Yakin? Poin galon TIDAK dikreditkan — ketuk lagi");
            return;
         }
         if (holder[0] != null) holder[0].dismiss();
         this.complete(t, true);
      });
      ScrollView sv = new ScrollView(this);
      sv.addView(box);
      holder[0] = (new AlertDialog.Builder(this)).setIcon(17301543).setTitle("⚠️ Wajib Lengkapi Data Pelanggan")
            .setView(sv).setNegativeButton("Batal", (DialogInterface.OnClickListener) null).show();
   }

   /** Kembali dari form pelanggan yang dibuka gerbang wajib → cek ulang; lengkap = lanjut Selesai normal. */
   private void resumeDataGate() {
      long id = this.dataGateTrxId;
      if (id <= 0L) return;
      this.dataGateTrxId = 0L;
      Transaction t = this.dao.getById(id);
      if (t == null || (t.getDeliveryStatus() != null && !Transaction.DELIVERY_PENDING.equals(t.getDeliveryStatus()))) return;
      if (this.adapter != null && this.adapter.data != null) {
         for (Transaction q : this.adapter.data) if (q != null && q.getId() == id) t = q;
      }
      Customer c = t.getCustomerId() > 0L ? this.customerDao.getById(t.getCustomerId()) : null;
      if (c == null) return;
      if (hasDestPhoto(t, c) && c.hasCoordinates()) {
         Toast.makeText(this, "✓ Data pelanggan lengkap — lanjut Selesai.", Toast.LENGTH_SHORT).show();
         this.complete(t, false);
      } else {
         this.showMandatoryDataGate(t, c, !hasDestPhoto(t, c), !c.hasCoordinates());
      }
   }

   private void showIncompleteCreditGateThenComplete(Transaction t, Customer c, boolean noPhoto, boolean noCoord) {
      StringBuilder missing = new StringBuilder();
      if (noPhoto) {
         missing.append("• Belum ada FOTO rumah\n");
      }

      if (noCoord) {
         missing.append("• KOORDINAT lokasi belum ditandai\n");
      }

      this.playIncompleteAlertSound();
      (new AlertDialog.Builder(this)).setIcon(17301543).setTitle("⚠️ Data Belum Lengkap — Amankan Kredit").setMessage("Pelanggan \"" + c.getName() + "\" belum lengkap:\n\n" + missing + "\nAgar KREDIT GALON kamu atas order ini TIDAK dicabut: lengkapi datanya sekarang, ATAU ajukan \"sudah diperbaiki + catatan\" untuk disetujui owner.").setPositiveButton("Sudah Diperbaiki…", (d, w) -> IssueResolveDialog.show(this, c, "delivery_incomplete", () -> this.doComplete(t, true))).setNeutralButton("Lengkapi Data", (d, w) -> this.startActivity((new Intent(this, CustomerFormActivity.class)).putExtra("customer_id", c.getId()))).setNegativeButton("Batal", (DialogInterface.OnClickListener)null).show();
   }

   private void playIncompleteAlertSound() {
      if (com.crowja.damiupos.util.QuietHours.muteAndBuzz(this)) return;   // 🔕 jam senyap cabang
      try {
         Uri uri = RingtoneManager.getDefaultUri(4);
         if (uri == null) {
            uri = RingtoneManager.getDefaultUri(2);
         }

         if (uri == null) {
            return;
         }

         MediaPlayer mp = new MediaPlayer();
         mp.setAudioAttributes((new AudioAttributes.Builder()).setUsage(4).setContentType(4).build());
         mp.setDataSource(this, uri);
         mp.prepare();
         mp.start();
         (new Handler(this.getMainLooper())).postDelayed(() -> {
            try {
               mp.stop();
            } catch (Exception var3) {
            }

            try {
               mp.release();
            } catch (Exception var2) {
            }

         }, 4000L);
      } catch (Exception var3) {
      }

   }

   /**
    * Pindai antrean untuk pesanan yang sudah melewati batas umur cabang, lalu bunyikan alarm +
    * popup keras SEKALI SAJA untuk tiap order. Dipanggil dari ticker 1 detik, jadi semua pembacaan
    * setelan sudah dipindahkan ke onResume.
    *
    * <p>Anti-spam tiga lapis: (a) hanya id yang BELUM pernah membunyikan yang memicu — dan daftar
    * id itu BERTAHAN antar sesi ({@link #KEY_ALARMED_LATE_IDS}), jadi order yang sama tak
    * membunyikan alarm lagi tiap kali layar antrean dibuka ulang, (b) jeda 10 menit antar bunyi dan
    * 15 menit bila kurir menekan "TUNDA", (c) satu dialog per layar. Yang dibungkam HANYA bunyi +
    * popup -- kedip merah, badge sirene, dan posisi puncak antrean tetap jalan, jadi pesanan gawat
    * tetap terlihat sepanjang ia masih di antrean.
    */
   private void maybeRaiseLateAlarm() {
      if (lateMs <= 0L || this.selectionMode || this.claimSelectOpen || this.claimSelectOther) {
         return;
      }

      List<Transaction> late = new ArrayList();
      this.collectLate(this.adapter != null ? this.adapter.shown() : null, late);
      this.collectLate(this.openDispatchAdapter != null ? this.openDispatchAdapter.data : null, late);
      if (late.isEmpty()) {
         return;
      }

      boolean fresh = false;

      for(Transaction t : late) {
         if (!this.alarmedLateIds.contains(t.getId())) {
            fresh = true;
            break;
         }
      }

      long now = System.currentTimeMillis();
      if (!fresh || now < this.lateAlarmSnoozeUntilMs) {
         return;
      }

      for(Transaction t : late) {
         this.alarmedLateIds.add(t.getId());
      }

      this.rememberAlarmedLate();
      this.lateAlarmSnoozeUntilMs = now + LATE_ALARM_COOLDOWN_MS;
      // Popup kini opsional (Pengaturan → "Popup Pesanan Terlambat", bawaan MATI); tanda merah di kartu tetap.
      if ("1".equals((new SettingsDao(DatabaseHelper.getInstance(this))).get(K_LATE_ALARM_POPUP, "0"))) {
         this.showLateAlarmDialog(late);
      }
   }

   /** Baca kembali id yang sudah pernah membunyikan alarm. Id yang tak terbaca dilewati diam-diam:
    *  gagal memuat daftar ini paling buruk cuma membunyikan alarm sekali lagi, tak pantas
    *  menggagalkan pembukaan layar antrean. */
   private void restoreAlarmedLate() {
      String raw = (new SettingsDao(DatabaseHelper.getInstance(this))).get(KEY_ALARMED_LATE_IDS, "");
      if (raw != null && !raw.isEmpty()) {
         for(String part : raw.split(",")) {
            try {
               this.alarmedLateIds.add(Long.valueOf(part.trim()));
            } catch (Exception var6) {
            }
         }

      }
   }

   private void rememberAlarmedLate() {
      // Buang yang tertua dulu supaya daftarnya tak tumbuh selamanya (LinkedHashSet = urut sisip).
      while(this.alarmedLateIds.size() > ALARMED_LATE_IDS_MAX) {
         java.util.Iterator<Long> it = this.alarmedLateIds.iterator();
         it.next();
         it.remove();
      }

      StringBuilder sb = new StringBuilder();

      for(Long id : this.alarmedLateIds) {
         if (sb.length() > 0) {
            sb.append(',');
         }

         sb.append(id);
      }

      (new SettingsDao(DatabaseHelper.getInstance(this))).set(KEY_ALARMED_LATE_IDS, sb.toString());
   }

   private void collectLate(List<Transaction> src, List<Transaction> out) {
      if (src != null) {
         for(Transaction t : src) {
            // Order yang VOID-nya sedang diajukan tak bisa dikirim lagi -- membunyikan alarm untuknya
            // hanya melatih kurir mengabaikan alarm.
            if (t != null && t.getVoidRequestPendingAt() == null && isLate(t)) {
               out.add(t);
            }
         }

      }
   }

   /** SettingsDao: "1" = tampilkan popup Pesanan Terlambat (lokal per HP, bawaan "0"). */
   public static final String K_LATE_ALARM_POPUP = "late_alarm_popup_enabled";

   private void showLateAlarmDialog(List<Transaction> late) {
      if (!this.isFinishing() && !this.isDestroyed() && (this.lateDialog == null || !this.lateDialog.isShowing())) {
         List<Transaction> sorted = new ArrayList(late);
         Collections.sort(sorted, (a, b) -> Long.compare(elapsedMillis(b.getDeliveryQueuedAt()), elapsedMillis(a.getDeliveryQueuedAt())));
         StringBuilder sb = new StringBuilder();
         sb.append(sorted.size()).append(" pesanan sudah melewati batas ").append(formatDuration(lateMs)).append(" jam buka di antrean:\n\n");

         for(int i = 0; i < sorted.size() && i < 5; ++i) {
            Transaction t = (Transaction)sorted.get(i);
            sb.append("• ").append(safe(t.getCustomerName())).append(" — ⏱ ").append(formatDuration(elapsedMillis(t.getDeliveryQueuedAt()))).append("\n");
         }

         if (sorted.size() > 5) {
            sb.append("…dan ").append(sorted.size() - 5).append(" lainnya\n");
         }

         sb.append("\nSegera kirim, atau tandai TERTUNDA bila memang belum bisa diantar hari ini.");
         if (this.revokeLateCredit) {
            sb.append("\n\nPOIN GALON TIDAK akan dikreditkan untuk pesanan yang diselesaikan setelah lewat batas.");
         }

         Transaction oldest = (Transaction)sorted.get(0);
         this.playIncompleteAlertSound();
         // Sengaja TIDAK setCancelable(false): layar ini dibuka kurir yang mungkin sedang di jalan,
         // gerbang keras yang tak bisa ditutup di situ berbahaya. Gerbang keras hanya untuk keputusan
         // (pelanggan Umum, order ganda), bukan untuk pengingat.
         this.lateDialog = (new AlertDialog.Builder(this)).setIcon(17301543).setTitle("🚨 PESANAN TERLAMBAT — SEGERA KIRIM!").setMessage(sb.toString()).setPositiveButton("KIRIM SEKARANG", (d, w) -> this.scrollToOrder(oldest)).setNegativeButton("TUNDA & BERITAHU PELANGGAN", (d, w) -> this.snoozeLateAlarmAndNotify(oldest)).create();
         this.lateDialog.setOnDismissListener((d) -> this.lateDialog = null);
         this.lateDialog.show();
      }
   }

   /** "TUNDA & BERITAHU PELANGGAN" pada alarm terlambat: snooze alarmnya (sama seperti dulu) DAN
    *  buka WA ke pelanggan supaya kurir tinggal kirim, bukan menunda diam-diam tanpa pelanggan tahu. */
   private void snoozeLateAlarmAndNotify(Transaction t) {
      this.lateAlarmSnoozeUntilMs = System.currentTimeMillis() + LATE_ALARM_SNOOZE_MS;
      String phone = t != null ? t.getCustomerPhone() : null;
      if (phone == null || phone.trim().isEmpty()) {
         Toast.makeText(this, "Pesanan ditunda 15 menit — pelanggan tak punya nomor WA tersimpan", Toast.LENGTH_LONG).show();
         return;
      }
      String msg = "Assalamualaikum, Pelanggan Yth.\n\nMohon maaf, pesanan air minum Anda "
            + "sedikit tertunda dari perkiraan. Kami akan segera mengantarnya. Terima kasih atas kesabarannya 🙏";

      // WA Bridge server DULU (akun dipilih server sesuai prioritas; jenis "apology" = WA
      // permintaan maaf order terlambat); gagal → jalur HP lama di bawah.
      com.crowja.damiupos.wa.WaBridgeSend.sendOrFallback(this,
            com.crowja.damiupos.wa.WaBridgeSend.Msg.to(phone, msg).type("apology").proactive()
                  .customerId(t.getCustomerId()).transactionId(t.getId()),
            null,
            () -> this.sendLateNoticeViaPhone(phone, msg));
   }

   /** Jalur HP lama "TUNDA & BERITAHU PELANGGAN" — dipakai saat kirim lewat WA Bridge gagal. */
   private void sendLateNoticeViaPhone(String phone, String msg) {
      // Staf yang menekan tombolnya → HP dengan dua WhatsApp ditanya dulu ("Buka dengan"). Paket
      // yang sama dipakai auto-kirim MAUPUN jatuhan manualnya, jadi staf tak ditanya dua kali.
      com.crowja.damiupos.wa.WaAppPicker.pick(this, pkg -> {
         // Dashboard bisa meminta auto-kirim langsung (tanpa membuka intent WhatsApp ke staf lebih
         // dulu). Gagal/tak terkonfirmasi → jatuh ke intent manual lama seperti sebelum flag ini ada.
         SettingsDao autoSettings = new SettingsDao(DatabaseHelper.getInstance(this));
         if (autoSettings.isAutoSendOrderHoldWa()) {
            new Thread(() -> {
               String outcome = com.crowja.damiupos.wa.WaGateway.send(getApplicationContext(), phone, msg, pkg);
               if (!com.crowja.damiupos.wa.WaGateway.SENT.equals(outcome)) {
                  runOnUiThread(() -> openWhatsAppVia(this, phone, msg, pkg));
               }
            }).start();
            return;
         }
         openWhatsAppVia(this, phone, msg, pkg);
      });
   }

   private void scrollToOrder(Transaction t) {
      if (this.adapter != null && t != null) {
         List<Transaction> shown = this.adapter.shown();

         for(int i = 0; i < shown.size(); ++i) {
            if (((Transaction)shown.get(i)).getId() == t.getId()) {
               this.rv.smoothScrollToPosition(i);
               return;
            }
         }

      }
   }

   private void showIssueBlockThenComplete(Transaction t, Customer c) {
      StringBuilder cats = new StringBuilder();

      for(String label : c.issueLabelList()) {
         cats.append("• ").append(label).append("\n");
      }

      String note = c.getIssueNote() != null && !c.getIssueNote().isEmpty() ? "\nCatatan pelapor: " + c.getIssueNote() + "\n" : "";
      this.playIncompleteAlertSound();
      (new AlertDialog.Builder(this)).setIcon(17301543).setTitle("⚠️ Pelanggan Bermasalah — Perbaiki Dulu").setMessage("Detail pelanggan \"" + c.getName() + "\" ditandai BERMASALAH dan belum diperbaiki:\n\n" + cats + note + "\nPerbaiki dulu, lalu tandai \"sudah diperbaiki\" (butuh persetujuan owner) sebelum menyelesaikan delivery ini.").setPositiveButton("Sudah Diperbaiki…", (d, w) -> IssueResolveDialog.show(this, c, "delivery", () -> this.completeAfterResolve(t, false))).setNeutralButton("Perbaiki Data", (d, w) -> this.startActivity((new Intent(this, CustomerFormActivity.class)).putExtra("customer_id", c.getId()))).setNegativeButton("Batal", (DialogInterface.OnClickListener)null).show();
   }

   /**
    * Gerbang informatif sebelum konfirmasi Selesai: bila cabang mengaktifkan pencabutan poin untuk
    * pesanan terlambat DAN pesanan ini memang sudah lewat batas, beri tahu kurir dulu. HP TIDAK
    * menulis kolom apa pun di sini -- server yang memutuskan saat laporan dibaca
    * (App\Support\LateDeliveryGuard), supaya ambangnya tak pernah terduplikasi di dua repo.
    */
   private void complete(Transaction t, boolean revokeCredit) {
      if (this.revokeLateCredit && isLate(t)) {
         long lateBy = elapsedMillis(t.getDeliveryQueuedAt());
         this.playIncompleteAlertSound();
         (new AlertDialog.Builder(this)).setIcon(17301543).setTitle("⚠️ Order Terlambat — Poin Tidak Dikreditkan").setMessage("Order \"" + safe(t.getCustomerName()) + "\" sudah menunggu " + formatDuration(lateBy) + " di antrean, melewati batas " + formatDuration(lateMs) + " jam buka yang ditetapkan depot.\n\nBila diselesaikan sekarang, POIN GALON order ini tidak akan dikreditkan ke siapa pun.").setPositiveButton("SELESAIKAN TANPA POIN", (d, w) -> this.completeConfirm(t, revokeCredit)).setNegativeButton("Batal", (DialogInterface.OnClickListener)null).show();
      } else {
         this.completeConfirm(t, revokeCredit);
      }
   }

   private void completeConfirm(Transaction t, boolean revokeCredit) {
      if (this.usesCompletionSheet(t)) {
         this.openCompletionSheet(t, revokeCredit, null);
         return;
      }
      // 📥 "Ambil" dari peringatan Galon Kembali di sekitar rute: konfirmasi umum "Tandai Selesai (Pickup)"
      // dilewati — langsung dialog hasil pickup (lanjut / berhenti berlangganan + galon aktual).
      if (t != null && t.getId() == this.directPickupTrxId) {
         this.directPickupTrxId = -1L;
         if ("KEMBALI".equals(t.getType()) && !t.isVisitTask()) {
            this.askPickupOutcome(t, revokeCredit);
            return;
         }
      }
      boolean isPickup = "KEMBALI".equals(t.getType());
      boolean allocatable = "JUAL".equals(t.getType()) && t.getJumlahGalon() >= 1;
      String msg = (isPickup ? "Galon kembali dari \"" + safe(t.getCustomerName()) + "\" sudah diambil (pickup)?" : "Order \"" + safe(t.getCustomerName()) + "\" sudah selesai diantar?") + "\n\n" + this.completeDetail(t);

      // Galon Kembali (bukan kunjungan): Selesai → pelanggan lanjut / berhenti berlangganan (askPickupOutcome).
      boolean pickupOutcome = isPickup && !t.isVisitTask();
      AlertDialog.Builder b = (new AlertDialog.Builder(this)).setTitle(isPickup ? "Tandai Selesai (Pickup)" : "Tandai Selesai").setMessage(msg)
            .setPositiveButton("Selesai", (d, w) -> {
               if (pickupOutcome) this.askPickupOutcome(t, revokeCredit);
               else this.confirmReturnedGalonThenComplete(t, revokeCredit);
            }).setNegativeButton("Batal", (DialogInterface.OnClickListener)null);
      if (!isPickup) {
         // "Ubah…" = dialog ✏️ Ubah Pesanan yang sama dengan menu kartu (produk, harga, ongkir, galon kembali,
         // alasan). Setelah tersimpan, data dimuat ulang lalu konfirmasi Selesai dibuka lagi dengan isi terbaru.
         b.setNeutralButton("Ubah…", (d, w) -> this.editThenConfirm(t, revokeCredit));
      } else if (allocatable) {
         b.setNeutralButton("Ubah Alokasi", (d, w) -> AllocationDialog.show(this, t, "delivery"));
      }

      b.show();
   }

   /** Rincian order untuk konfirmasi Selesai: lama proses, tagihan, isi pesanan, galon wajib ambil, alokasi poin. */
   private String completeDetail(Transaction t) {
      String msg = "Lama proses: " + formatDuration(elapsedMillis(t.getDeliveryQueuedAt()));
      if (!"KEMBALI".equals(t.getType())) {
         String banner = this.collectBanner(t);
         msg = msg + "\n\n" + (banner.isEmpty() ? "" : banner + "\n\n") + this.orderDetailText(t);
         String duty = this.pickupDutyConfirmLine(t);
         if (!duty.isEmpty()) msg = msg + "\n\n" + duty;
      }

      if ("JUAL".equals(t.getType()) && t.getJumlahGalon() >= 1) {
         String staffName = (new SettingsDao(DatabaseHelper.getInstance(this))).getCurrentUserName();
         msg = msg + "\n\nAlokasi Poin: " + (staffName != null && !staffName.isEmpty() ? staffName : "kamu") + " (" + t.getJumlahGalon() + " galon)";
      }
      return msg;
   }

   /** ✏️ Ubah Pesanan dari konfirmasi Selesai; tersimpan → konfirmasinya dibuka lagi dengan isi terbaru. */
   private void editThenConfirm(Transaction t, boolean revokeCredit) {
      DeliveryEditDialog.show(this, t, () -> {
         Bundle saved = null;
         if (this.completionSheet != null && this.completionSheet.trxId == t.getId()) {
            saved = this.completionSheet.save();   // foto & jawaban ikut ke lembar yang dibuka ulang
            this.closeCompletionSheet(false);
         }
         this.loadData();
         Transaction fresh = this.dao.getById(t.getId());
         Transaction row = null;
         if (this.adapter != null && this.adapter.data != null) {
            for (Transaction q : this.adapter.data) if (q != null && q.getId() == t.getId()) row = q;
         }
         Transaction use = row != null ? row : fresh;
         if (use != null && Transaction.DELIVERY_PENDING.equals(use.getDeliveryStatus() != null ? use.getDeliveryStatus() : Transaction.DELIVERY_PENDING)) {
            if (saved != null) this.openCompletionSheet(use, revokeCredit, saved);
            else this.completeConfirm(use, revokeCredit);
         }
      });
   }

   // ============================ Lembar "Selesaikan pesanan" (tampilan antrean baru) ============================

   private CompletionSheet completionSheet;
   /** Isi lembar yang menunggu dibuka lagi: layar dibuat ulang saat kamera terbuka. */
   private Bundle sheetState;
   /** Order yang fotonya sedang diambil DARI lembar: hasil kamera kembali ke lembar, bukan langsung Selesai. */
   private long sheetPhotoTrxId = -1L;

   private boolean usesCompletionSheet(Transaction t) {
      return this.newQueueUi && t != null
            && CompletionSheetLogic.kindOf(t.getType(), t.isVisitTask()) != CompletionSheetLogic.Kind.NONE;
   }

   /** @param saved jawaban dari sebelum layar dibuat ulang; null = lembar baru. */
   private void openCompletionSheet(Transaction t, boolean revokeCredit, @Nullable Bundle saved) {
      if (t.getId() == this.directPickupTrxId) this.directPickupTrxId = -1L;
      if (this.completionSheet != null) {
         if (this.completionSheet.trxId == t.getId()) return;
         this.closeCompletionSheet(true);
      }
      CompletionSheetLogic.Facts f = this.completionFacts(t);
      CompletionSheetLogic.Draft draft;
      if (saved != null) {
         draft = CompletionSheet.restore(saved, f);
      } else {
         draft = new CompletionSheetLogic.Draft();
         draft.qty = f.seededGalon;
      }
      String duty = this.pickupDutyConfirmLine(t);
      String leg = checkoutCollectHint(t);
      CompletionSheet[] self = new CompletionSheet[1];
      self[0] = new CompletionSheet(this, t.getId(), revokeCredit, f, draft, safe(t.getCustomerName()),
            duty + (duty.isEmpty() || leg.isEmpty() ? "" : "\n\n") + leg, this.completeDetail(t), new CompletionSheet.Listener() {
         @Override
         public void onPhoto() {
            if (DeliveryQueueActivity.this.pendingProofTrxId > 0L) return;   // ketukan ganda: kamera sedang dibuka
            DeliveryQueueActivity.this.sheetPhotoTrxId = t.getId();
            DeliveryQueueActivity.this.requestProofPhoto(t, revokeCredit);
         }

         @Override
         public void onEdit() {
            DeliveryQueueActivity.this.editThenConfirm(t, revokeCredit);
         }

         @Override
         public void onCancel() {
            DeliveryQueueActivity.this.closeCompletionSheet(true);
         }

         @Override
         public void onFinish() {
            if (DeliveryQueueActivity.this.completionSheet == self[0] && DeliveryQueueActivity.this.pendingProofTrxId <= 0L) {
               DeliveryQueueActivity.this.finishCompletionSheet(t, self[0]);
            }
         }
      });
      this.completionSheet = self[0];
      this.completionSheet.show();
   }

   private void closeCompletionSheet(boolean dropPhoto) {
      CompletionSheet sheet = this.completionSheet;
      this.completionSheet = null;
      if (sheet == null) return;
      if (dropPhoto && sheet.draft.photoPath != null) (new File(sheet.draft.photoPath)).delete();
      sheet.dismiss();
   }

   private void restoreCompletionSheet() {
      Bundle saved = this.sheetState;
      this.sheetState = null;
      if (saved == null || !this.newQueueUi) return;
      long id = saved.getLong("trx");
      Transaction t = this.findQueueTrx(id);
      if (t == null) t = this.findOwnQueueTrxFromDb(id);
      if (t != null) this.openCompletionSheet(t, saved.getBoolean("revoke"), saved);
      else this.sheetOrderGone(id);
   }

   /** Order lembar sudah tak ada di antrean HP ini: beri tahu, dan navigasi per titik tetap lanjut. */
   private void sheetOrderGone(long trxId) {
      Toast.makeText(this, "Order ini sudah diselesaikan / dibatalkan sebelumnya — tidak dicatat ulang.", Toast.LENGTH_LONG).show();
      if (trxId != this.wizardCompleteId) return;
      this.wizardCompleteId = -1L;
      if (this.wizardActive) {
         this.wizardAdvancePending = true;
         this.tryWizardAdvance();
      }
   }

   private static String completionItems(Transaction t) {
      if ("KEMBALI".equals(t.getType())) return "Ambil " + t.getJumlahGalon() + " galon kosong";
      StringBuilder sb = new StringBuilder();
      if (t.getItems() != null) {
         for (TransactionItem it : t.getItems()) {
            if (it == null || it.jumlah <= 0) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(it.jumlah).append(" ").append(it.productName);
         }
      }
      return sb.length() > 0 ? sb.toString() : t.getJumlahGalon() + " galon";
   }

   /** Keadaan order untuk lembar, dibaca dari DB dengan hitungan yang sama dengan askPaymentThenComplete & proofReason. */
   private CompletionSheetLogic.Facts completionFacts(Transaction t) {
      DatabaseHelper dbh = DatabaseHelper.getInstance(this);
      Transaction row = this.dao.getById(t.getId());
      if (row == null) row = t;
      CompletionSheetLogic.Facts f = new CompletionSheetLogic.Facts();
      f.kind = CompletionSheetLogic.kindOf(t.getType(), t.isVisitTask());
      f.items = completionItems(row);
      f.branchProof = (new SettingsDao(dbh)).isDeliveryProofRequired();
      f.deviceProof = this.syncCfg().isDeviceProofRequired();
      f.orderProof = t.requiresDeliveryProof() || row.requiresDeliveryProof() || this.isAffiliatedCustomer(t);
      f.cashBonMark = this.isCashBon(t) || this.isCashBon(row);
      if (f.kind == CompletionSheetLogic.Kind.PICKUP) {
         f.seededGalon = Math.max(0, row.getJumlahGalon());
         return f;
      }
      f.seededGalon = this.dao.getReturnedGalonForSale(row.getCustomerId(), row.getTanggal());
      double cashback = cashbackUsedFor(dbh, row);
      double saldoKomisi = DoorSettlement.saldoKomisiUsed(row.getCatatan());
      PriorDebt pd = priorDebtFor(dbh, row);
      f.total = row.getTotalHarga();
      f.saleDue = DoorSettlement.saleDue(f.total, cashback, saldoKomisi);
      f.oldDebt = pd.amount;
      f.prior = pd.here() ? pd.amount : 0.0;
      f.bill = CompletionSheetLogic.billOf(row.isMarkedLunas(), f.saleDue, f.prior, this.isCashBon(row),
            row.getPaymentMethod() != null ? row.getPaymentMethod().trim() : "");
      f.prepaidLabel = DoorSettlement.prepaidLabel(cashback, saldoKomisi);
      f.debtDay = debtDayLabel(dbh, row);
      f.payLabel = row.getPaymentMethodLabel().replace(" · LUNAS", "");
      String paidAt = Ts.local(row.getPaymentConfirmedAt());
      f.paidDay = paidAt.isEmpty() ? "" : formatQueued(paidAt);
      return f;
   }

   /** Tombol hijau lembar: catat galon & uang lewat jalur yang sama dengan dialog lama, lalu Selesai. */
   private void finishCompletionSheet(Transaction t, CompletionSheet sheet) {
      Transaction now = this.findOwnQueueTrxFromDb(t.getId());
      if (now == null) {
         this.closeCompletionSheet(true);
         this.loadData();
         this.sheetOrderGone(t.getId());
         return;
      }
      CompletionSheetLogic.Facts f = this.completionFacts(now);
      if (!f.fingerprint().equals(sheet.facts.fingerprint())) {
         Bundle saved = sheet.save();
         this.closeCompletionSheet(false);
         this.openCompletionSheet(now, sheet.revokeCredit, saved);
         Toast.makeText(this, "Pesanan ini baru saja berubah. Periksa lagi sebelum menyelesaikan.", Toast.LENGTH_LONG).show();
         return;
      }
      CompletionSheetLogic.Draft d = sheet.draft;
      if (f.kind == CompletionSheetLogic.Kind.PICKUP && d.outcome == CompletionSheetLogic.Outcome.ORDER_NOW) {
         this.closeCompletionSheet(true);
         this.orderInsteadOfPickup(t);
         return;
      }
      if (f.kind == CompletionSheetLogic.Kind.PICKUP) {
         if (d.qty != f.seededGalon) this.dao.setPickupQty(t.getId(), d.qty);
         if (d.outcome == CompletionSheetLogic.Outcome.STOP) this.stopSubscriptionAsync(t);
      } else {
         if (d.qty != f.seededGalon) this.dao.applyReturnedGalon(t.getId(), d.qty);
         if (f.bill == CompletionSheetLogic.Bill.COLLECT) {
            Transaction row = this.dao.getById(t.getId());
            boolean kasbon = d.pay == CompletionSheetLogic.Pay.KASBON;
            this.recordDoorPayment(row != null ? row : t, d.qty, f.saleDue, f.prior, kasbon, CompletionSheetLogic.paid(f, d),
                  kasbon ? CompletionSheetLogic.reasonNote(d, TransactionDao.CASH_BON_REASON_AWAY,
                        TransactionDao.CASH_BON_REASON_UNPAID, TransactionDao.CASH_BON_REASON_OTHER) : null);
         }
      }
      if (d.photoPath != null) this.dao.setDeliveryProofPath(t.getId(), d.photoPath);
      this.closeCompletionSheet(false);
      // Tanda berhenti langganan baru ada di HP sesudah server menjawab dan data tertarik lagi.
      if (d.outcome == CompletionSheetLogic.Outcome.STOP && this.customerDao.stoppedGalonHeld(t.getCustomerId()) <= 0) {
         this.stoppedPickup = t;
      }
      this.finishComplete(t, sheet.revokeCredit, d.photoPath);
   }

   /** Ambil galon yang selesai dengan "Berhenti berlangganan": koreksi galon ke 0 ditawarkan begitu tandanya tiba. */
   private Transaction stoppedPickup;

   private void offerStoppedGalonZero() {
      Transaction t = this.stoppedPickup;
      if (t == null || this.customerDao.stoppedGalonHeld(t.getCustomerId()) <= 0) return;
      this.stoppedPickup = null;
      this.promptStoppedGalonZero(t);
   }

   /** Hasil kamera untuk lembar: foto baru menggantikan yang lama; batal memotret membiarkan lembar apa adanya. */
   private void onSheetPhoto(String path, boolean ok) {
      if (!ok) {
         if (path != null) (new File(path)).delete();
         return;
      }
      String old = null;
      if (this.completionSheet != null) {
         old = this.completionSheet.draft.photoPath;
         this.completionSheet.setPhoto(path);
      } else if (this.sheetState != null) {
         old = this.sheetState.getString("photo");
         this.sheetState.putString("photo", path);
      }
      if (old != null) (new File(old)).delete();
   }

   /**
    * Gerbang terakhir sebelum order ditandai Selesai: KONFIRMASI GALON KEMBALI. Nilai awalnya =
    * yang sudah tercatat saat transaksi dibuat (baris KEMBALI berpasangan), jadi kurir yang tak
    * menemukan perubahan cukup mengetuk dua kali tanpa mengetik apa pun.
    *
    * <p>Sengaja DUA KETUKAN: angka ini menggerakkan dua buku sekaligus — "Galon Dipinjam" milik
    * pelanggan dan stok fisik depot. Salahnya tidak kelihatan hari itu juga, baru ketahuan
    * berhari-hari kemudian ketika saldo pelanggan dipersoalkan, saat sudah tak ada yang ingat
    * berapa galon yang sebenarnya diterima. Ketukan kedua juga menahan kebiasaan "Selesai" beruntun
    * yang membuat isian default lolos tanpa pernah benar-benar dibaca.
    *
    * <p>Pickup (transaksi KEMBALI) dilewati: galon yang dibawa pulang ADALAH transaksi itu sendiri,
    * jadi menanyakannya lagi di sini justru menyiratkan ada angka kedua yang tidak pernah ada.
    */
   private void confirmReturnedGalonThenComplete(Transaction t, boolean revokeCredit) {
      if (!"JUAL".equals(t.getType())) {
         this.doComplete(t, revokeCredit);
         return;
      }

      int seeded = this.dao.getReturnedGalonForSale(t.getCustomerId(), t.getTanggal());
      float density = this.getResources().getDisplayMetrics().density;
      int pad = (int)(20.0F * density);
      int gap = (int)(8.0F * density);

      EditText qtyIn = new EditText(this);
      qtyIn.setInputType(2);
      qtyIn.setText(String.valueOf(seeded));
      qtyIn.setSelection(qtyIn.getText().length());
      qtyIn.setHint("Jumlah galon kosong diterima");

      TextView hint = new TextView(this);
      hint.setText("Terisi otomatis dari transaksi saat dibuat. Ubah bila galon yang benar-benar "
            + "diterima berbeda.");
      hint.setTextSize(12.0F);
      hint.setTextColor(-8355712);
      hint.setPadding(0, gap, 0, 0);

      LinearLayout box = new LinearLayout(this);
      box.setOrientation(1);
      box.setPadding(pad, gap, pad, 0);
      box.addView(qtyIn);
      box.addView(hint);

      AlertDialog dlg = (new AlertDialog.Builder(this))
            .setIcon(17301543)
            .setTitle("❗ Konfirmasi Galon Kembali")
            .setMessage("Berapa galon KOSONG yang diterima dari \"" + safe(t.getCustomerName()) + "\"?")
            .setView(box)
            .setPositiveButton("KONFIRMASI", (DialogInterface.OnClickListener)null)
            .setNegativeButton("Batal", (DialogInterface.OnClickListener)null)
            .create();

      // Ketukan PERTAMA cuma mengokang tombolnya, ketukan KEDUA yang menyelesaikan. Listener
      // dipasang lewat setOnShowListener karena listener bawaan setPositiveButton selalu menutup
      // dialog, sehingga ketukan pertama akan langsung meloloskan order.
      dlg.setOnShowListener((shown) -> {
         android.widget.Button ok = dlg.getButton(-1);
         boolean[] armed = new boolean[1];
         // Mengubah angkanya membatalkan kokangan: yang dikonfirmasi harus angka yang benar-benar
         // dilihat kurir pada ketukan terakhir, bukan angka sebelum ia mengetik ulang.
         qtyIn.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable e) {
               if (armed[0]) {
                  armed[0] = false;
                  ok.setText("KONFIRMASI");
               }

            }
         });
         ok.setOnClickListener((btn) -> {
            int qty;
            try {
               qty = Integer.parseInt(qtyIn.getText().toString().trim());
            } catch (Exception var6) {
               qtyIn.setError("Angka tidak valid");
               return;
            }

            if (qty < 0) {
               qtyIn.setError("Tidak boleh minus");
            } else if (!armed[0]) {
               armed[0] = true;
               ok.setText("YAKIN? KETUK LAGI");
            } else {
               // Hanya ditulis bila memang berubah — menulis ulang angka yang sama tetap membuat
               // baris KEMBALI ikut terkirim lagi sebagai "diedit" ke dashboard tanpa sebab.
               if (qty != seeded) {
                  this.dao.applyReturnedGalon(t.getId(), qty);
               }

               dlg.dismiss();
               Transaction fresh = this.dao.getById(t.getId());
               this.askPaymentThenComplete(fresh != null ? fresh : t, qty, revokeCredit);
            }
         });
      });
      dlg.show();
   }

   /**
    * Selesai tugas Galon Kembali — dua opsi:
    * <ul>
    *   <li>🔁 Lanjut berlangganan → 🛒 Buatkan pesanan sekarang (Transaksi Baru; tugas ini dibatalkan begitu
    *       penjualannya tersimpan) ATAU ⏳ Pesan nanti (isi galon aktual yang kembali, lalu Selesai);</li>
    *   <li>🛑 Berhenti berlangganan → isi galon aktual, Selesai, lalu pelanggan ditandai berhenti
    *       langganan di server (keluar dari Follow Up & Kunjungan Urgent).</li>
    * </ul>
    */
   private void askPickupOutcome(Transaction t, boolean revokeCredit) {
      if (this.usesCompletionSheet(t)) {
         this.openCompletionSheet(t, revokeCredit, null);
         return;
      }
      String[] items = {"🔁 Pelanggan lanjut berlangganan", "🛑 Pelanggan berhenti berlangganan"};
      (new AlertDialog.Builder(this)).setTitle("✅ Selesai — " + safe(t.getCustomerName()))
            .setItems(items, (d, which) -> {
               if (which == 0) this.askContinueOrder(t, revokeCredit);
               else this.askActualPickup(t, revokeCredit, true);
            })
            .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).show();
   }

   private void askContinueOrder(Transaction t, boolean revokeCredit) {
      String[] items = {"🛒 Buatkan pesanan sekarang", "⏳ Pelanggan akan memesan nanti"};
      (new AlertDialog.Builder(this)).setTitle("🔁 Lanjut berlangganan")
            .setItems(items, (d, which) -> {
               if (which == 0) {
                  this.orderInsteadOfPickup(t);
               } else {
                  this.askActualPickup(t, revokeCredit, false);
               }
            })
            .setNegativeButton("Kembali", (d, w) -> this.askPickupOutcome(t, revokeCredit)).show();
   }

   /** Transaksi Baru untuk pelanggan ini; tugas Galon Kembali dibatalkan saat penjualannya tersimpan. */
   private void orderInsteadOfPickup(Transaction t) {
      Intent i = new Intent(this, TransactionActivity.class);
      i.putExtra("type", "JUAL");
      i.putExtra("customer_id", t.getCustomerId());
      i.putExtra(TransactionActivity.EXTRA_ASSIGN_SELF, true);
      i.putExtra(TransactionActivity.EXTRA_CANCEL_PICKUP_ID, t.getId());
      this.startActivity(i);
      Toast.makeText(this, "Tugas galon kembali dibatalkan otomatis begitu pesanan baru disimpan.",
            Toast.LENGTH_LONG).show();
   }

   /** Isi galon AKTUAL yang kembali (bawaan = jumlah tugas), dua ketukan, lalu Selesai (+ berhenti langganan). */
   private void askActualPickup(Transaction t, boolean revokeCredit, boolean stop) {
      float density = this.getResources().getDisplayMetrics().density;
      int pad = (int) (20.0F * density);
      int gap = (int) (8.0F * density);
      final int seeded = Math.max(0, t.getJumlahGalon());
      EditText qtyIn = new EditText(this);
      qtyIn.setInputType(2);
      qtyIn.setText(String.valueOf(seeded));
      qtyIn.setSelection(qtyIn.getText().length());
      qtyIn.setHint("Jumlah galon kosong yang kembali");
      TextView hint = new TextView(this);
      hint.setText(stop
            ? "Pelanggan akan ditandai BERHENTI BERLANGGANAN: keluar dari Follow Up & Kunjungan Urgent. Aktif lagi otomatis bila ia pesan lagi."
            : "Terisi dari tugas. Ubah bila galon yang benar-benar kembali berbeda.");
      hint.setTextSize(12.0F);
      hint.setTextColor(0xFF455A64);
      hint.setPadding(0, gap, 0, 0);
      LinearLayout box = new LinearLayout(this);
      box.setOrientation(LinearLayout.VERTICAL);
      box.setPadding(pad, gap, pad, 0);
      box.addView(qtyIn);
      box.addView(hint);
      AlertDialog dlg = (new AlertDialog.Builder(this))
            .setTitle(stop ? "🛑 Berhenti berlangganan" : "↩ Galon kembali aktual")
            .setMessage("Berapa galon KOSONG yang kembali dari \"" + safe(t.getCustomerName()) + "\"?")
            .setView(box)
            .setPositiveButton("KONFIRMASI", (DialogInterface.OnClickListener) null)
            .setNegativeButton("Batal", (DialogInterface.OnClickListener) null)
            .create();
      dlg.setOnShowListener((shown) -> {
         android.widget.Button ok = dlg.getButton(-1);
         boolean[] armed = new boolean[1];
         qtyIn.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable e) {
               if (armed[0]) {
                  armed[0] = false;
                  ok.setText("KONFIRMASI");
               }
            }
         });
         ok.setOnClickListener((btn) -> {
            int qty;
            try {
               qty = Integer.parseInt(qtyIn.getText().toString().trim());
            } catch (Exception ex) {
               qtyIn.setError("Angka tidak valid");
               return;
            }
            if (qty < 0) {
               qtyIn.setError("Tidak boleh minus");
               return;
            }
            if (!armed[0]) {
               armed[0] = true;
               ok.setText("YAKIN? KETUK LAGI");
               return;
            }
            if (qty != seeded) this.dao.setPickupQty(t.getId(), qty);
            dlg.dismiss();
            if (stop) this.stopSubscriptionAsync(t);
            Transaction fresh = this.dao.getById(t.getId());
            this.doComplete(fresh != null ? fresh : t, revokeCredit);
         });
      });
      dlg.show();
   }

   /** Tandai pelanggan berhenti berlangganan di server (latar). Kunjungan urgent lokal ikut diselesaikan. */
   private void stopSubscriptionAsync(Transaction t) {
      final long custId = t.getCustomerId();
      final String name = safe(t.getCustomerName());
      com.crowja.damiupos.db.CustomerDao cdao = new com.crowja.damiupos.db.CustomerDao(DatabaseHelper.getInstance(this));
      final String uuid = custId > 0 ? cdao.getSyncUuidById(custId) : null;
      if (custId > 0) cdao.markVisitUrgentDone(custId, "Berhenti berlangganan");
      SyncSettings cfg = this.syncCfg();
      if (uuid == null || uuid.isEmpty() || !cfg.isEnrolled()) {
         Toast.makeText(this, "Pelanggan belum tersinkron — tandai berhenti berlangganan dari dashboard web.", Toast.LENGTH_LONG).show();
         return;
      }
      final String staff = com.crowja.damiupos.sync.LocationReporter.currentStaffUuid(this);
      new Thread(() -> {
         String msg;
         try {
            JSONObject r = new SyncApi(cfg).stopSubscription(uuid, "Berhenti berlangganan (galon diambil kurir)", staff);
            msg = r.optString("message", "\"" + name + "\" ditandai berhenti berlangganan.");
         } catch (SyncApi.SyncException se) {
            String m = se.serverMessage();
            msg = "Gagal menandai berhenti berlangganan" + (m != null && !m.isEmpty() ? ": " + m : " (kode " + se.code + ")") + ".";
         } catch (Exception e) {
            msg = "Gagal menandai berhenti berlangganan — periksa koneksi, lalu tandai dari dashboard web.";
         }
         final String fMsg = msg;
         this.runOnUiThread(() -> {
            if (this.isFinishing() || this.isDestroyed()) return;
            Toast.makeText(this, fMsg, Toast.LENGTH_LONG).show();
            com.crowja.damiupos.sync.SyncScheduler.syncNow(this.getApplicationContext());
         });
      }).start();
   }

   private static final String[] KASBON_REASON_PRESETS = {
         TransactionDao.CASH_BON_REASON_AWAY, TransactionDao.CASH_BON_REASON_UNPAID};

   /**
    * Langkah sesudah galon kembali: NOMINAL DITERIMA (bawaan = tagihan pesanan) atau KASBON
    * (bayar di pesanan berikutnya). Dilewati bila order sudah LUNAS (bukti bayar dikonfirmasi agen),
    * sudah Cash Bon / HUTANG, atau tagihannya Rp0. Kasbon ditulis lewat applyDeliveryAdjustment
    * (penanda [CASH BON] + alasan) → doComplete mewajibkan foto → finishComplete mengirim WA
    * pemberitahuan sopan beserta fotonya ke pelanggan.
    */
   private void askPaymentThenComplete(Transaction t, int returnQty, boolean revokeCredit) {
      // Baca ULANG dari DB: tanda LUNAS (agen / web) bisa tiba lewat pull SESUDAH kartu ini dirender.
      Transaction latest = this.dao.getById(t.getId());
      if (latest != null && latest.isMarkedLunas()) {
         // Sudah LUNAS → tak ada yang ditagih di pintu: cukup info (metode, tanggal bila ada) lalu selesaikan.
         String when = Ts.local(latest.getPaymentConfirmedAt());
         String method = latest.getPaymentMethodLabel().replace(" · LUNAS", "");
         (new AlertDialog.Builder(this))
               .setTitle("✅ Pesanan Sudah Lunas")
               .setMessage("Pembayaran \"" + safe(t.getCustomerName()) + "\" sudah ditandai LUNAS — tidak perlu menagih.\n\n"
                     + "Metode: " + (method.isEmpty() ? "-" : method) + "\n"
                     + (when.isEmpty() ? "" : "Tanggal: " + formatQueued(when) + "\n")
                     + "Total: " + this.rp(t.getTotalHarga()))
               .setCancelable(false)
               .setPositiveButton("OK", (d, w) -> this.doComplete(latest, revokeCredit))
               .show();
         return;
      }
      double total = t.getTotalHarga();
      String pm = t.getPaymentMethod() != null ? t.getPaymentMethod().trim() : "";
      // Saldo cashback / komisi yang sudah membayar order ini TIDAK ditagih lagi: tagihan pesanan =
      // saleDue, bukan total_harga (kasus Pak Agus: total 10.000, cashback 6.000 → tagih 4.000).
      DatabaseHelper dbh = DatabaseHelper.getInstance(this);
      final double cashback = cashbackUsedFor(dbh, t);
      final double saldoKomisi = DoorSettlement.saldoKomisiUsed(t.getCatatan());
      final double prepaid = cashback + saldoKomisi;
      final double saleDue = DoorSettlement.saleDue(total, cashback, saldoKomisi);
      // Hutang LAMA yang ditagih di pintu ini: satu langkah "Terima Rp X" melunasi pesanan + hutangnya.
      final PriorDebt pdoor = priorDebtFor(dbh, t);
      final double prior = pdoor.here() ? pdoor.amount : 0.0;
      // Habis dibayar saldo tapi masih ada hutang lama di pintu ini → popup TETAP dibuka, supaya uang
      // hutang lama yang diterima kurir tercatat (kartu & PIP menyuruh menagihnya).
      if (!DoorSettlement.quickPayOpens(saleDue, prior) || t.isMarkedLunas() || this.isCashBon(t)
            || "HUTANG".equalsIgnoreCase(pm)) {
         this.doComplete(t, revokeCredit);
         return;
      }
      final double collect = saleDue + prior;
      final String debtDay = debtDayLabel(dbh, t);
      float dn = this.getResources().getDisplayMetrics().density;
      int pad = (int)(20.0F * dn);
      int gap = (int)(8.0F * dn);
      LinearLayout box = new LinearLayout(this);
      box.setOrientation(1);
      box.setPadding(pad, gap, pad, 0);

      TextView lbl = new TextView(this);
      lbl.setText("Nominal diterima (Rp)");
      lbl.setTextSize(13.0F);
      box.addView(lbl);
      EditText amt = new EditText(this);
      amt.setInputType(2);
      amt.setText(String.valueOf(Math.round(collect)));
      amt.setSelectAllOnFocus(true);
      box.addView(amt);

      android.widget.CheckBox kasbon = new android.widget.CheckBox(this);
      kasbon.setText("Kasbon — dibayar di pesanan berikutnya");
      kasbon.setPadding(0, gap, 0, gap);
      box.addView(kasbon);

      LinearLayout kb = new LinearLayout(this);
      kb.setOrientation(1);
      kb.setVisibility(View.GONE);
      EditText reason = new EditText(this);
      reason.setHint("Alasan kasbon (pilih atau ketik)");
      reason.setText(TransactionDao.CASH_BON_REASON_AWAY);
      kb.addView(DeliveryVoidDialog.buildQuickReasonRow(this, reason, KASBON_REASON_PRESETS));
      kb.addView(reason);
      TextView kh = new TextView(this);
      kh.setText("📷 Kasbon WAJIB foto bukti. Pelanggan akan dikabari lewat WA beserta fotonya.");
      kh.setTextSize(12.0F);
      kh.setTextColor(-8355712);
      kb.addView(kh);
      box.addView(kb);
      kasbon.setOnCheckedChangeListener((b, on) -> {
         kb.setVisibility(on ? View.VISIBLE : View.GONE);
         amt.setEnabled(!on);
      });

      ScrollView sv = new ScrollView(this);
      sv.addView(box);
      AlertDialog dlg = (new AlertDialog.Builder(this))
            .setTitle("💰 Pembayaran — " + safe(t.getCustomerName()))
            .setMessage((prior > 0.0
                  ? DeliveryNavLogic.collectSummary(new DeliveryNavLogic.DoorMoney(total, prepaid, prior, true,
                              DoorSettlement.prepaidLabel(cashback, saldoKomisi)), debtDay)
                        + (pm.isEmpty() ? "" : " · " + pm)
                  : "Tagihan pesanan: " + this.rp(saleDue) + (pm.isEmpty() ? "" : " · " + pm))
                  + (prepaid > 0.0
                        ? "\nTotal " + this.rp(total) + DoorSettlement.prepaidLines(total, cashback, saldoKomisi)
                        : ""))
            .setView(sv)
            .setPositiveButton(prior > 0.0 ? "TERIMA " + this.rp(collect) : "SELESAI", (DialogInterface.OnClickListener)null)
            .setNegativeButton("Batal", (DialogInterface.OnClickListener)null)
            .create();
      dlg.setOnShowListener((shown) -> dlg.getButton(-1).setOnClickListener((btn) -> {
         boolean isBon = kasbon.isChecked();
         Double paid = null;
         String why = null;
         if (isBon) {
            why = reason.getText().toString().trim();
            if (why.isEmpty()) {
               reason.setError("Isi alasannya");
               return;
            }
            boolean preset = java.util.Arrays.asList(KASBON_REASON_PRESETS).contains(why);
            if (!preset) why = TransactionDao.CASH_BON_REASON_OTHER + " — " + why;
         } else {
            try {
               paid = Double.parseDouble(amt.getText().toString().trim());
            } catch (Exception e) {
               amt.setError("Isi nominal (0 = centang Kasbon)");
               return;
            }
            if (paid < 0) {
               amt.setError("Tidak boleh minus");
               return;
            }
            if (paid <= 0) {
               kasbon.setChecked(true);
               return;
            }
         }
         this.recordDoorPayment(latest != null ? latest : t, returnQty, saleDue, prior, isBon, paid, why);
         dlg.dismiss();
         Transaction fresh = this.dao.getById(t.getId());
         this.doComplete(fresh != null ? fresh : t, revokeCredit);
      }));
      dlg.show();
      if (prior > 0.0) {
         // Label tombol mengikuti nominal yang diketik: "TERIMA Rp 24.000".
         final android.widget.Button ok = dlg.getButton(-1);
         amt.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable e) {
               try {
                  double v = Double.parseDouble(e.toString().trim());
                  ok.setText(v > 0 ? "TERIMA " + rp(v) : "SELESAI");
               } catch (Exception ex) {
                  ok.setText("SELESAI");
               }
            }
         });
      }
   }

   /** Catat uang yang diterima di pintu (dialog Pembayaran & lembar Selesai); {@code t} = baris segar dari DB. */
   private void recordDoorPayment(Transaction t, int returnQty, double saleDue, double prior, boolean isBon,
                                  @Nullable Double paid, @Nullable String why) {
      String pm = t.getPaymentMethod() != null ? t.getPaymentMethod().trim() : "";
      // Nominal pas sisa penjualan, tanpa hutang lama di pintu & bukan kasbon → tak ada yang dicatat ulang.
      // Ada hutang lama → selalu dicatat (pelunasan / penanda), sama dengan DeliveryFinalize di web.
      // Jejak kasbon/bayar sebagian dari percobaan sebelumnya → ditulis juga, supaya piutang basinya terhapus.
      if (DoorSettlement.quickPayNeedsAdjustment(saleDue, prior, isBon ? 0.0 : paid, isBon)
            || DoorSettlement.hasUnpaidTrace(t.getCatatan(), pm)) {
         String by = (new SettingsDao(DatabaseHelper.getInstance(this))).getCurrentUserName();
         this.dao.applyDeliveryAdjustment(t.getId(), null, returnQty, pm, isBon, paid, why, by);
      }
      // Pesanan + SEMUA hutang lama lunas sekaligus → pelanggan otomatis dikabari "Lunas, terima kasih".
      double toOld = !isBon && prior > 0.0 ? Math.min(Math.max(0.0, paid - saleDue), prior) : 0.0;
      if (toOld > 0.0 && t.getCustomerId() > 0L
            && Math.round(new CustomerDebtDao(DatabaseHelper.getInstance(this)).balanceFor(t.getCustomerId())) <= 0L) {
         this.lunasNotice.put(t.getId(), new double[]{saleDue, toOld, paid});
      }
   }

   /** uang diterima kurir yang melunasi pesanan + seluruh hutang lama: {pesanan, pelunasan hutang, total diterima}. */
   private final java.util.Map<Long, double[]> lunasNotice = new java.util.HashMap<>();

   /** Baris "💰 Tagih Rp 24.000 (pesanan … + hutang 8 Nov …)" untuk popup Tandai Selesai; "" bila tak ada hutang lama. */
   private String collectBanner(Transaction t) {
      if (t == null || t.getCustomerId() <= 0L || !"JUAL".equals(t.getType())) return "";
      DeliveryNavLogic.PayKind kind = DeliveryNavLogic.payKind(t.getTotalHarga(), t.getPaymentMethod(), t.isMarkedLunas(), this.isCashBon(t));
      if (kind != DeliveryNavLogic.PayKind.COLLECT) return "";
      DatabaseHelper db = DatabaseHelper.getInstance(this);
      PriorDebt pd = priorDebtFor(db, t);
      return DeliveryNavLogic.collectSummary(doorMoneyFor(db, t, pd), debtDayLabel(db, t));
   }

   /** "8 Nov" — tanggal hutang terbaru pelanggan di luar order ini; "" untuk leg checkout / tak ada. */
   static String debtDayLabel(DatabaseHelper db, Transaction t) {
      if (t == null || t.getCustomerId() <= 0L || legCheckoutUuid(t) != null) return "";
      String uuid = (new TransactionDao(db)).getSyncUuidById(t.getId());
      return DeliveryNavLogic.dayMonth(Ts.local((new CustomerDebtDao(db)).latestDebtDate(t.getCustomerId(), uuid)));
   }

   private String rp(double v) {
      return "Rp " + NumberFormat.getNumberInstance(new Locale("in", "ID")).format(Math.round(v));
   }

   /** Hasil "🚰 Ubah Jenis Galon" dari server: jenis, sumber, rincian (JSON / null). */
   private interface GalonTypeSaved {
      void saved(String type, String source, String specJson);
   }

   /** 🚰 Jenis Galon — order antrean SENDIRI / Pesanan Terbuka (baris lokal). */
   private void showGalonTypeDialog(Transaction t) {
      String uuid = this.dao.getSyncUuidById(t.getId());
      if (uuid == null || uuid.isEmpty()) {
         Toast.makeText(this, "Order ini belum tersinkron ke server — coba lagi sebentar.", Toast.LENGTH_SHORT).show();
         return;
      }
      LinkedHashMap<String, Integer> slugQty = new LinkedHashMap<>();
      for (Map.Entry<String, int[]> e : this.mergedChipItems(t.getItems()).entrySet()) slugQty.put(e.getKey(), e.getValue()[0]);
      this.galonTypeDialog(safe(t.getCustomerName()), uuid, t.getGalonType(), t.getGalonSpec(), slugQty, (type, source, spec) -> {
         this.dao.applyGalonTypeLocal(t.getId(), type, source, spec);
         this.loadData();
      });
   }

   /** 🚰 Jenis Galon — kartu tab Perangkat Lain (baris server). */
   private void showGalonTypeDialog(JSONObject q) {
      String uuid = q.optString("uuid", "");
      if (uuid.isEmpty()) return;
      LinkedHashMap<String, Integer> slugQty = new LinkedHashMap<>();
      for (Map.Entry<String, int[]> e : this.mergedCsvChips(q.optString("items", "")).entrySet()) {
         if (e.getValue()[0] > 0) slugQty.put(e.getKey(), e.getValue()[0]);
      }
      Object spec = q.opt("galon_spec");
      this.galonTypeDialog(safe(strJson(q, "name")), uuid, strJson(q, "galon_type"), spec != null ? spec.toString() : null, slugQty,
            (type, source, s) -> this.loadOtherDevices());
   }

   /**
    * Pilih Keran / Non-keran / Aqua / Bebas, atau "Campur" → jumlah per produk per jenis. Disimpan di server
    * (POST /api/transactions/{uuid}/galon-type — sumber "staff": catatan yang diedit belakangan tak menimpanya)
    * dan tercatat di Jurnal Pesanan; {@code done} mencerminkan hasilnya ke tampilan.
    */
   private void galonTypeDialog(String name, String uuid, String current, String currentSpec,
                                LinkedHashMap<String, Integer> slugQty, GalonTypeSaved done) {
      String[] keys = {GalonTypeUi.KERAN, GalonTypeUi.NON_KERAN, GalonTypeUi.AQUA, GalonTypeUi.BEBAS, GalonTypeUi.CAMPUR};
      String[] labels = {"🚰 Keran", "⭕ Non-keran", "💧 Aqua", "✳️ Bebas (yang mana saja)", "🔀 Campur — atur per produk…"};
      int checked = -1;
      for (int i = 0; i < keys.length; i++) if (keys[i].equals(current)) checked = i;
      (new AlertDialog.Builder(this)).setTitle("🚰 Jenis Galon — " + name)
            .setSingleChoiceItems(labels, checked, (d, which) -> {
               d.dismiss();
               if (GalonTypeUi.CAMPUR.equals(keys[which])) {
                  this.galonMixDialog(name, uuid, currentSpec, slugQty, done);
               } else {
                  this.saveGalonType(uuid, keys[which], null, done);
               }
            })
            .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).show();
   }

   /** Campur: per produk, jumlah Keran / Non-keran / Aqua — total per produk wajib = qty pesanan. */
   private void galonMixDialog(String name, String uuid, String currentSpec, LinkedHashMap<String, Integer> slugQty, GalonTypeSaved done) {
      if (slugQty.isEmpty()) {
         this.saveGalonType(uuid, GalonTypeUi.CAMPUR, null, done);
         return;
      }
      String[] types = {GalonTypeUi.KERAN, GalonTypeUi.NON_KERAN, GalonTypeUi.AQUA};
      Map<String, LinkedHashMap<String, Integer>> cur = GalonTypeUi.specBySlug(currentSpec);
      LinearLayout box = new LinearLayout(this);
      box.setOrientation(LinearLayout.VERTICAL);
      int pad = this.dp(20f);
      box.setPadding(pad, this.dp(8f), pad, 0);
      List<Object[]> inputs = new ArrayList<>();   // {slug, qty, EditText[3]}
      for (Map.Entry<String, Integer> e : slugQty.entrySet()) {
         TextView head = new TextView(this);
         head.setText(e.getKey() + " ×" + e.getValue());
         head.setTypeface(head.getTypeface(), android.graphics.Typeface.BOLD);
         head.setPadding(0, this.dp(8f), 0, 0);
         box.addView(head);
         LinearLayout row = new LinearLayout(this);
         row.setOrientation(LinearLayout.HORIZONTAL);
         EditText[] ets = new EditText[types.length];
         LinkedHashMap<String, Integer> have = cur.get(e.getKey().trim().toUpperCase(Locale.US));
         for (int i = 0; i < types.length; i++) {
            EditText et = new EditText(this);
            et.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            et.setHint(GalonTypeUi.label(types[i]));
            Integer v = have != null ? have.get(types[i]) : null;
            if (v != null) et.setText(String.valueOf(v));
            else if (have == null && i == 0) et.setText(String.valueOf(e.getValue()));
            row.addView(et, new LinearLayout.LayoutParams(0, -2, 1f));
            ets[i] = et;
         }
         box.addView(row);
         TextView legend = new TextView(this);
         legend.setText("Keran · Non-keran · Aqua");
         legend.setTextSize(11f);
         box.addView(legend);
         inputs.add(new Object[]{e.getKey(), e.getValue(), ets});
      }
      ScrollView sv = new ScrollView(this);
      sv.addView(box);
      AlertDialog dlg = (new AlertDialog.Builder(this)).setTitle("🔀 Campur — " + name).setView(sv)
            .setPositiveButton("Simpan", (DialogInterface.OnClickListener) null)
            .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).create();
      dlg.setOnShowListener(x -> dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
         JSONArray spec = new JSONArray();
         java.util.Set<String> used = new java.util.HashSet<>();
         for (Object[] in : inputs) {
            String slug = (String) in[0];
            int want = (Integer) in[1];
            EditText[] ets = (EditText[]) in[2];
            int sum = 0;
            for (int i = 0; i < types.length; i++) {
               int n;
               try {
                  n = ets[i].getText().toString().trim().isEmpty() ? 0 : Integer.parseInt(ets[i].getText().toString().trim());
               } catch (NumberFormatException ex) {
                  n = -1;
               }
               if (n < 0) {
                  ets[i].setError("Angka tidak valid");
                  return;
               }
               if (n > 0) {
                  try {
                     spec.put(new JSONObject().put("slug", slug).put("qty", n).put("type", types[i]));
                  } catch (Exception ignored) {
                  }
                  used.add(types[i]);
               }
               sum += n;
            }
            if (sum != want) {
               ets[0].setError(slug + ": jumlah " + sum + " ≠ " + want + " galon");
               return;
            }
         }
         dlg.dismiss();
         // Ternyata hanya satu jenis → simpan sebagai jenis tunggal itu, bukan "Campur".
         if (used.size() == 1) this.saveGalonType(uuid, used.iterator().next(), null, done);
         else this.saveGalonType(uuid, GalonTypeUi.CAMPUR, spec, done);
      }));
      dlg.show();
   }

   private void saveGalonType(String uuid, String type, JSONArray spec, GalonTypeSaved done) {
      SyncSettings cfg = this.syncCfg();
      (new Thread(() -> {
         String msg;
         JSONObject res = null;
         try {
            JSONObject body = new JSONObject().put("galon_type", type);
            if (spec != null) body.put("galon_spec", spec);
            res = (new SyncApi(cfg)).setGalonType(uuid, body);
            String warn = strJson(res, "warning");
            msg = warn != null && !warn.isEmpty() ? warn : "🚰 Jenis galon: " + GalonTypeUi.label(strJson(res, "galon_type"));
         } catch (SyncApi.SyncException se) {
            msg = extractRouteErrorMessage(se.body);
            if (msg == null) msg = "Gagal menyimpan (kode " + se.code + ").";
         } catch (Exception e) {
            msg = "Gagal menyimpan — periksa koneksi internet.";
         }
         final String m = msg;
         final JSONObject r = res;
         this.runOnUiThread(() -> {
            if (this.isFinishing() || this.isDestroyed()) return;
            Toast.makeText(this, m, Toast.LENGTH_LONG).show();
            if (r != null && r.optBoolean("ok", false)) {
               Object sp = r.opt("galon_spec");
               done.saved(strJson(r, "galon_type"), strJson(r, "galon_type_source"),
                     sp instanceof JSONArray ? sp.toString() : null);
            }
         });
      })).start();
   }

   private String orderDetailText(Transaction t) {
      StringBuilder sb = new StringBuilder();
      List<TransactionItem> items = t.getItems();
      if (items != null && !items.isEmpty()) {
         for(TransactionItem it : items) {
            if (it != null && it.jumlah > 0) {
               sb.append("• ").append(it.productName).append(" × ").append(it.jumlah).append("  ").append(this.rp(it.getSubtotal())).append("\n");
            }
         }
      } else if (t.getJumlahGalon() > 0) {
         sb.append("• ").append(t.getJumlahGalon()).append(" galon\n");
      }

      String jenis = DeliveryPlanner.isPickupOnly(t) ? "" : GalonTypeUi.summary(t.getGalonType(), t.getGalonTypeSource(), t.getGalonSpec());
      if (!jenis.isEmpty()) sb.append(GalonTypeUi.emoji(t.getGalonType())).append(" Jenis galon: ").append(jenis).append("\n");
      int kembali = this.dao.getReturnedGalonForSale(t.getCustomerId(), t.getTanggal());
      sb.append("Galon kembali: ").append(kembali).append("\n");
      String pay = t.getPaymentMethodLabel();
      boolean bon = t.getCatatan() != null && t.getCatatan().contains("[CASH BON]");
      sb.append("Pembayaran: ").append(bon ? "Cash Bon (hutang)" : (pay.isEmpty() ? "—" : pay)).append("\n");
      sb.append("Total: ").append(this.rp(t.getTotalHarga()));
      sb.append(this.cashbackSummaryText(t));
      sb.append(this.debtSummaryText(t));
      // 🧺 Leg checkout multi-lokasi: yang ditagih di pintu ini HANYA pesanan lokasi ini.
      String legHint = checkoutCollectHint(t);
      if (!legHint.isEmpty()) sb.append("\n\n").append(legHint);
      return sb.toString();
   }

   /**
    * Baris HUTANG untuk popup "Tandai Selesai" & "Detail Order": piutang lama pelanggan ini plus
    * TAGIHAN DI PINTU (penjualan ini + piutang lama) — angka yang sebenarnya harus diterima kurir.
    *
    * <p>Tanpa ini kurir hanya melihat "Total: Rp 9.000" lalu menerima uang segitu, padahal
    * pelanggannya masih menunggak: piutangnya tak pernah tertagih justru pada satu-satunya momen
    * kurir berhadapan langsung dengan orangnya. Angkanya memakai perhitungan yang SAMA dengan
    * popup Ubah & penyelesaian order ({@code balanceExcludingTransaction}), jadi ketiganya tak
    * mungkin menyebut jumlah berbeda.</p>
    *
    * <p>Piutang milik transaksi INI SENDIRI dikecualikan — order yang memang dibuat berstatus
    * HUTANG akan terhitung dua kali kalau ikut dijumlahkan. Tak ada tunggakan → '' (dialognya tetap
    * ringkas untuk mayoritas order yang lunas).</p>
    *
    * <p>🧺 Leg checkout multi-lokasi: HUTANG SEGAR leg saudaranya (checkout_uuid sama di
    * customer_debts, tabel branch-wide) juga BUKAN hutang lama — tiap lokasi ditagih di pintunya
    * sendiri. Tak bergantung pada transaksi saudara ada di HP ini. Hutang LAMA-nya pun hanya ditagih
    * di satu pintu ({@code TransactionDao.oldDebtDoor}); di pintu lain baris ini menyebut di mana
    * ditagihnya dan "Total harus diterima" = penjualan lokasi ini saja.</p>
    */
   private String debtSummaryText(Transaction t) {
      DatabaseHelper db = DatabaseHelper.getInstance(this);
      PriorDebt pd = priorDebtFor(db, t);
      double prior = pd.amount;
      if (prior <= (double)0.0F) {
         return "";
      }
      // Penjualan yang ditagih = setelah saldo cashback/komisi (sama dengan popup Pembayaran).
      double sale = saleDueFor(db, t);
      // 🧺 Hutang lama ditagih di SATU pintu (DebtBalance::priorForDoor). Pintu lain: tagihannya
      // hanya penjualan lokasi ini — kurir diberi tahu di mana hutang lamanya ditagih.
      if (!pd.here()) {
         // Leg pintu tagih tak ada di HP ini (dirutekan ke HP lain / di-void) → kalimat bersyarat.
         return "\n" + CheckoutStrukText.oldDebtElsewhereLine(pd.door, this.rp(prior))
               + "\nTotal harus diterima: " + this.rp(sale);
      }
      return "\nHutang sebelumnya: " + this.rp(prior)
            + "\nTotal harus diterima: " + this.rp(sale + prior);
   }

   /**
    * 🧾 Baris "Hutang sebelumnya: Rp …" di Detail Order jadi bisa diketuk → {@link DebtDetailDialog}
    * (buku besar hutang + transaksi asal & fotonya, dari server). Teks lain tak berubah.
    */
   private CharSequence debtDetailLink(String text, Transaction t) {
      String label = "Hutang sebelumnya: ";
      int start = text.indexOf(label);
      if (start < 0) return text;
      int end = text.indexOf('\n', start);
      if (end < 0) end = text.length();
      String hint = "  🔍 Rincian";
      android.text.SpannableStringBuilder ssb = new android.text.SpannableStringBuilder(text);
      ssb.insert(end, hint);
      end += hint.length();
      ssb.setSpan(new android.text.style.ClickableSpan() {
         @Override
         public void onClick(View w) {
            DatabaseHelper db = DatabaseHelper.getInstance(DeliveryQueueActivity.this);
            String custUuid = (new CustomerDao(db)).getSyncUuidById(t.getCustomerId());
            String trxUuid = (new TransactionDao(db)).getSyncUuidById(t.getId());
            DebtDetailDialog.show(DeliveryQueueActivity.this, custUuid, trxUuid, safe(t.getCustomerName()));
         }
      }, start, end, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
      return ssb;
   }

   /**
    * Hutang LAMA pelanggan untuk pintu sebuah order + pintu tagihnya — SATU sumber untuk popup
    * antrean ({@link #debtSummaryText}) dan jendela melayang navigasi (NavigationPipActivity), jadi
    * keduanya tak mungkin menyebut angka berbeda.
    */
   static final class PriorDebt {
      static final PriorDebt NONE = new PriorDebt(0.0, null);

      /** Hutang lama (> 0), atau 0 bila tak ada. */
      final double amount;
      /** Pintu tagih leg checkout; null = order tunggal (selalu ditagih di sini). */
      final CheckoutStrukText.DebtDoor door;

      PriorDebt(double amount, CheckoutStrukText.DebtDoor door) {
         this.amount = amount;
         this.door = door;
      }

      /** Hutang lama ditagih di pintu INI. */
      boolean here() {
         return this.door == null || this.door.here;
      }
   }

   /** Lihat {@link PriorDebt}. Aman dipanggil dari thread latar (hanya baca DB). */
   static PriorDebt priorDebtFor(DatabaseHelper db, Transaction t) {
      if (t == null || t.getCustomerId() <= 0L) return PriorDebt.NONE;
      TransactionDao trxDao = new TransactionDao(db);
      String trxUuid = trxDao.getSyncUuidById(t.getId());
      CustomerDebtDao debtDao = new CustomerDebtDao(db);
      String co = legCheckoutUuid(t);
      double prior = co != null
            ? debtDao.balanceExcludingTransaction(t.getCustomerId(), trxUuid, co)
            : debtDao.balanceExcludingTransaction(t.getCustomerId(), trxUuid);
      if (prior <= 0.0) return PriorDebt.NONE;
      return new PriorDebt(prior, co != null ? trxDao.oldDebtDoor(t) : null);
   }

   /**
    * Saldo cashback yang memotong order ini (Σ baris 'usage' buku besar customer_refunds) — SATU
    * sumber untuk {@link #cashbackSummaryText} dan jendela melayang navigasi. Aman dari thread latar.
    */
   static double cashbackUsedFor(DatabaseHelper db, Transaction t) {
      if (t == null || t.getId() <= 0L) return 0.0;
      String trxUuid = (new TransactionDao(db)).getSyncUuidById(t.getId());
      return (new CustomerCashbackDao(db)).usedForTransaction(trxUuid);
   }

   /**
    * Bagian order yang SUDAH dibayar sebelum kurir datang: saldo cashback (buku besar) + saldo komisi
    * (penanda catatan). Bukan diskon — total_harga tetap — tapi tak boleh ditagih lagi di pintu.
    */
   static double prepaidFor(DatabaseHelper db, Transaction t) {
      if (t == null) return 0.0;
      return cashbackUsedFor(db, t) + DoorSettlement.saldoKomisiUsed(t.getCatatan());
   }

   /** Penjualan yang masih ditagih di pintu (total − saldo terpakai) — lihat {@link DoorSettlement}. */
   static double saleDueFor(DatabaseHelper db, Transaction t) {
      if (t == null) return 0.0;
      return DoorSettlement.saleDue(t.getTotalHarga(), prepaidFor(db, t), 0);
   }

   /** Uang di pintu (saldo terpakai + nama saldonya + hutang lama) — satu sumber untuk kartu, popup & PIP. */
   static DeliveryNavLogic.DoorMoney doorMoneyFor(DatabaseHelper db, Transaction t, PriorDebt pd) {
      double cashback = cashbackUsedFor(db, t);
      double saldoKomisi = t != null ? DoorSettlement.saldoKomisiUsed(t.getCatatan()) : 0.0;
      return new DeliveryNavLogic.DoorMoney(t != null ? t.getTotalHarga() : 0.0, cashback + saldoKomisi,
            pd.amount, pd.here(), DoorSettlement.prepaidLabel(cashback, saldoKomisi));
   }

   /**
    * Baris "Dipotong saldo cashback/komisi" + "Sisa dibayar" untuk popup "Tandai Selesai" & "Detail
    * Order": order ini dibayar SEBAGIAN dari saldo cashback pelanggan, jadi Total harga jual sendirian
    * membesar-besarkan apa yang sebenarnya masih harus diterima kurir.
    *
    * <p>Dibaca dari buku besar {@code customer_refunds} lewat uuid transaksi — sama dengan yang
    * dipakai struk (ReceiptActivity) — BUKAN dari penanda pada catatan, karena penanda bisa hilang
    * bila catatan diedit sedangkan baris buku besar adalah uangnya sendiri.</p>
    *
    * <p>Tak ada pemakaian cashback → '' (dialognya tetap ringkas untuk mayoritas order tunai biasa).</p>
    */
   private String cashbackSummaryText(Transaction t) {
      if (t == null || t.getId() <= 0L) {
         return "";
      }
      // Saldo komisi reseller ikut: tanpanya "Total harus diterima" (debtSummaryText) tak bisa dicocokkan.
      // Kata-katanya sama dengan struk WA ("Dipotong saldo cashback" / "Sisa dibayar").
      return DoorSettlement.prepaidLines(t.getTotalHarga(), cashbackUsedFor(DatabaseHelper.getInstance(this), t),
            DoorSettlement.saldoKomisiUsed(t.getCatatan()));
   }

   private void showAdjustDialog(Transaction t, boolean revokeCredit) {
      List<Product> products = (new ProductDao(DatabaseHelper.getInstance(this))).getAll();
      List<TransactionItem> seed = t.getItems() != null ? new ArrayList(t.getItems()) : new ArrayList();
      if (seed.isEmpty() && t.getJumlahGalon() > 0 && t.getCatatan() != null && t.getCatatan().contains("[JUAL BOTOL KOSONG]")) {
         // Pesanan botol saja gaya lama (items kosong) → satu baris 🍶 Botol Galon seharga harga_botol.
         seed.add(TransactionItem.bottle(t.getJumlahGalon(), t.getHargaBotolGalon()));
      } else if (seed.isEmpty() && t.getJumlahGalon() > 0) {
         seed.add(new TransactionItem(0L, products.isEmpty() ? "Galon" : ((Product)products.get(0)).getName(), t.getJumlahGalon(), t.getHargaPerGalon()));
      }

      int pad = (int)(16.0F * this.getResources().getDisplayMetrics().density);
      int gap = (int)(8.0F * this.getResources().getDisplayMetrics().density);
      LinearLayout box = new LinearLayout(this);
      box.setOrientation(1);
      box.setPadding(pad, gap, pad, 0);
      List<Spinner> nameIn = new ArrayList();
      List<EditText> qtyIn = new ArrayList();
      List<EditText> priceIn = new ArrayList();
      List<String> productNames = new ArrayList();

      for(Product p : products) {
         productNames.add(p.getName());
      }

      for(TransactionItem it : seed) {
         LinearLayout row = new LinearLayout(this);
         row.setOrientation(0);
         List<String> opts = new ArrayList(productNames);
         if (it.productName != null && !opts.contains(it.productName)) {
            opts.add(0, it.productName);
         }

         Spinner sp = new Spinner(this);
         sp.setAdapter(new ArrayAdapter(this, 17367049, opts));
         int idx = opts.indexOf(it.productName);
         if (idx >= 0) {
            sp.setSelection(idx);
         }

         EditText q = new EditText(this);
         q.setInputType(2);
         q.setText(String.valueOf(it.jumlah));
         q.setWidth((int)(56.0F * this.getResources().getDisplayMetrics().density));
         EditText pr = new EditText(this);
         pr.setInputType(2);
         pr.setText(String.valueOf(Math.round(it.hargaPerGalon)));
         pr.setWidth((int)(88.0F * this.getResources().getDisplayMetrics().density));
         LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1.0F);
         row.addView(sp, lp);
         row.addView(q);
         row.addView(pr);
         box.addView(row);
         nameIn.add(sp);
         qtyIn.add(q);
         priceIn.add(pr);
      }

      TextView lblRet = new TextView(this);
      lblRet.setText("Galon kembali");
      lblRet.setPadding(0, gap, 0, 0);
      EditText retIn = new EditText(this);
      retIn.setInputType(2);
      retIn.setText(String.valueOf(this.dao.getReturnedGalonForSale(t.getCustomerId(), t.getTanggal())));
      TextView lblPay = new TextView(this);
      lblPay.setText("Pembayaran");
      lblPay.setPadding(0, gap, 0, 0);
      String[] payValues = new String[]{"TUNAI", "QRIS", "TRANSFER", "HUTANG"};
      Spinner paySp = new Spinner(this);
      paySp.setAdapter(new ArrayAdapter(this, 17367049, new String[]{"Tunai", "QRIS", "Transfer", "Hutang (bayar nanti)"}));

      for(int i = 0; i < payValues.length; ++i) {
         if (payValues[i].equals(t.getPaymentMethod())) {
            paySp.setSelection(i);
         }
      }

      CustomerDebtDao debtDaoAdj = new CustomerDebtDao(DatabaseHelper.getInstance(this));
      double existingDebt = t.getCustomerId() > 0L ? debtDaoAdj.balanceFor(t.getCustomerId()) : (double)0.0F;
      String adjTrxUuid = (new TransactionDao(DatabaseHelper.getInstance(this))).getSyncUuidById(t.getId());
      // 🧺 Leg checkout: hutang segar leg saudara (checkout_uuid sama) BUKAN hutang lama di pintu ini —
      // dikecualikan dari tagihan, lewat customer_debts.checkout_uuid (tak butuh transaksi saudaranya).
      String adjCheckout = legCheckoutUuid(t);
      // oldDebt = hutang LAMA sebenarnya (batas pelunasan yang boleh diterima di pintu ini);
      // priorDebt = yang DITAGIH di pintu ini. Leg checkout yang bukan pintu tagih hutang lama
      // (DebtBalance::priorForDoor) → 0: hanya penjualan lokasi ini. Order tunggal: keduanya sama.
      double oldDebt = t.getCustomerId() <= 0L ? (double)0.0F
            : (adjCheckout != null
               ? debtDaoAdj.balanceExcludingTransaction(t.getCustomerId(), adjTrxUuid, adjCheckout)
               : debtDaoAdj.balanceExcludingTransaction(t.getCustomerId(), adjTrxUuid));
      CheckoutStrukText.DebtDoor debtDoor = adjCheckout != null ? this.dao.oldDebtDoor(t) : null;
      boolean debtElsewhere = debtDoor != null && !debtDoor.here;
      double priorDebt = debtElsewhere ? (double)0.0F : oldDebt;
      String legHint = checkoutCollectHint(t);
      if (!legHint.isEmpty()) {
         TextView tvLeg = new TextView(this);
         tvLeg.setText(legHint);
         tvLeg.setTextColor(-10395295);
         tvLeg.setPadding(0, 0, 0, gap);
         box.addView(tvLeg);
      }
      if (existingDebt > (double)0.0F) {
         TextView debtNow = new TextView(this);
         // Angka hutang pelanggan sesungguhnya (termasuk tagihan lokasi lain pesanan ini) — tapi yang
         // DITAGIH di pintu ini hanya penjualan lokasi ini + hutang lama (lihat "Jumlah Dibayar").
         double siblingFresh = adjCheckout != null && t.getCustomerId() > 0L
               ? Math.max(0.0, debtDaoAdj.balanceExcludingTransaction(t.getCustomerId(), adjTrxUuid, null) - oldDebt)
               : 0.0;
         debtNow.setText("\ud83e\uddfe Hutang pelanggan saat ini: " + this.rp(existingDebt)
               + (siblingFresh > 0.0 ? "\n(termasuk " + this.rp(siblingFresh)
                     + " tagihan lokasi lain pesanan ini — ditagih di lokasinya sendiri)" : ""));
         debtNow.setTextColor(-4645860);
         debtNow.setPadding(0, 0, 0, gap);
         box.addView(debtNow);
      }
      if (debtElsewhere && oldDebt > (double)0.0F) {
         // 🧺 Bukan pintu tagih hutang lama: JANGAN ditagih di sini (kurir pintu tagih yang menagihnya),
         // tapi uang lebih yang tetap diserahkan pelanggan dicatat sebagai pelunasan s/d hutang lama.
         // Leg pintu tagih tak ada di HP ini (debtDoor.known false: dirutekan ke HP lain, di-void, atau
         // sudah Selesai di sana) → instruksi bersyarat, bukan perintah pasti ke lokasi yang mungkin tutup.
         TextView tvDoor = new TextView(this);
         tvDoor.setText(CheckoutStrukText.oldDebtElsewhereInstruction(debtDoor, this.rp(oldDebt)));
         tvDoor.setTextColor(-10395295);
         tvDoor.setPadding(0, 0, 0, gap);
         box.addView(tvDoor);
      }
      // Saldo cashback / komisi yang sudah membayar order ini tak ditagih lagi: "Jumlah Dibayar"
      // dibandingkan dengan penjualan − saldo ini (cermin TransactionDao.applyDeliveryAdjustment).
      final double adjCashback = cashbackUsedFor(DatabaseHelper.getInstance(this), t);
      final double adjSaldoKomisi = DoorSettlement.saldoKomisiUsed(t.getCatatan());
      final double adjPrepaid = adjCashback + adjSaldoKomisi;
      if (adjPrepaid > 0.0) {
         TextView tvPrepaid = new TextView(this);
         tvPrepaid.setText(("💳 Total " + this.rp(t.getTotalHarga())
               + DoorSettlement.prepaidLines(t.getTotalHarga(), adjCashback, adjSaldoKomisi)).trim()
               + "\nBagian saldo sudah dibayar — tidak ditagih lagi.");
         tvPrepaid.setTextColor(-15368131);
         tvPrepaid.setPadding(0, 0, 0, gap);
         box.addView(tvPrepaid);
      }
      final double initialDue = DoorSettlement.saleDue(t.getTotalHarga(), adjPrepaid, 0) + priorDebt;
      // Tagihan pintu TERKINI (ikut koreksi item) — "0 = Cash Bon" hanya berlaku bila memang ada tagihan.
      final double[] liveDue = {initialDue};

      TextView lblPaid = new TextView(this);
      lblPaid.setText("Jumlah Dibayar (Rp)");
      lblPaid.setPadding(0, gap, 0, 0);
      EditText paidIn = new EditText(this);
      paidIn.setInputType(8194);
      TextView owedHint = new TextView(this);
      owedHint.setTextColor(-4645860);
      owedHint.setVisibility(8);
      owedHint.setPadding(0, (int)(4.0F * this.getResources().getDisplayMetrics().density), 0, 0);
      final Runnable[] updateHintHolder = new Runnable[1];
      Runnable updateHint = () -> {
         double itemTotal = (double)0.0F;

         for(int i = 0; i < qtyIn.size(); ++i) {
            double qv;
            try {
               qv = Double.parseDouble(((EditText)qtyIn.get(i)).getText().toString().trim());
            } catch (Exception var24) {
               qv = (double)0.0F;
            }

            double pv;
            try {
               pv = Double.parseDouble(((EditText)priceIn.get(i)).getText().toString().trim());
            } catch (Exception var23) {
               pv = (double)0.0F;
            }

            itemTotal += qv * pv;
         }

         int galonNow = 0;   // galon AIR — baris 🍶 botol tak kena ongkir per galon
         int bottlesNow = 0;

         for(int i = 0; i < qtyIn.size(); ++i) {
            int qn;
            try {
               qn = (int)Double.parseDouble(((EditText)qtyIn.get(i)).getText().toString().trim());
            } catch (Exception var22) {
               qn = 0;
            }
            if (TransactionItem.isBottleName(String.valueOf(((Spinner)nameIn.get(i)).getSelectedItem()))) bottlesNow += qn;
            else galonNow += qn;
         }

         double ongkirNow = "per_galon".equals(t.getOngkirType()) ? t.getOngkir() * (double)galonNow : t.getOngkir();
         // Baris lama BELI tanpa baris botol: uang botol (harga_botol × galon) di luar items — sama dgn applyDeliveryAdjustment.
         double legacyBotol = bottlesNow <= 0 && t.legacyBottleValue() > 0 ? Math.max(0, t.getHargaBotolGalon()) * galonNow : 0;
         double liveTotal = itemTotal + ongkirNow + legacyBotol;
         // Penjualan yang DITAGIH = total terkini − saldo yang sudah membayarnya (≥ 0).
         double liveSale = DoorSettlement.saleDue(liveTotal, adjPrepaid, 0);
         double due = liveSale + priorDebt;
         liveDue[0] = due;

         // KOSONG = tak ada uang diterima → tampilkan peringatan hutangnya, JANGAN diam-diam
         // dianggap lunas. Teks yang tak terbaca TAPI tidak kosong (mis. baru mengetik ".")
         // tetap jatuh ke `due` supaya peringatannya tak berkedip di tengah pengetikan.
         String paidRaw = paidIn.getText().toString().trim();
         double paid;
         if (paidRaw.isEmpty()) {
            paid = (double)0.0F;
         } else {
            try {
               paid = Double.parseDouble(paidRaw);
            } catch (Exception var21) {
               paid = due;
            }
         }

         double owed = Math.max((double)0.0F, due - paid);
         if (owed > (double)0.0F) {
            owedHint.setText(priorDebt > (double)0.0F ? "⚠ Tagihan " + this.rp(due) + " (penjualan " + this.rp(liveSale) + " + hutang lama " + this.rp(priorDebt) + ") — sisa " + this.rp(owed) + " akan tercatat sebagai hutang pelanggan." : "⚠ Sisa " + this.rp(owed) + " akan tercatat sebagai hutang pelanggan.");
            owedHint.setTextColor(-4645860);
            owedHint.setVisibility(0);
         } else if (priorDebt > (double)0.0F) {
            owedHint.setText("✅ Hutang lama " + this.rp(priorDebt) + " ikut LUNAS dengan pembayaran ini.");
            owedHint.setTextColor(-15368131);
            owedHint.setVisibility(0);
         } else if (debtElsewhere && oldDebt > (double)0.0F && paid > liveSale) {
            // 🧺 Pelunasan SUKARELA di pintu yang bukan pintu tagih — dibatasi hutang lama sebenarnya,
            // sama dengan TransactionDao.applyDeliveryAdjustment ($oldDebtCap di web).
            double toOld = Math.min(paid - liveSale, oldDebt);
            owedHint.setText("✅ " + this.rp(toOld) + " dicatat sebagai pelunasan hutang lama"
                  + (toOld >= oldDebt ? " (LUNAS)." : " (sisa " + this.rp(oldDebt - toOld) + " "
                        + debtDoor.where() + ")."));
            owedHint.setTextColor(-15368131);
            owedHint.setVisibility(0);
         } else {
            owedHint.setVisibility(8);
         }

      };
      updateHintHolder[0] = updateHint;
      paidIn.setText(String.valueOf(Math.round(initialDue)));
      TextWatcher watcher = new TextWatcher() {
         public void beforeTextChanged(CharSequence s, int a, int b, int c) {
         }

         public void onTextChanged(CharSequence s, int a, int b, int c) {
         }

         public void afterTextChanged(Editable s) {
            updateHintHolder[0].run();
         }
      };
      paidIn.addTextChangedListener(watcher);

      for(EditText q : qtyIn) {
         q.addTextChangedListener(watcher);
      }

      for(EditText p : priceIn) {
         p.addTextChangedListener(watcher);
      }

      CheckBox bon = new CheckBox(this);
      bon.setText("Cash Bon — uang belum diterima sama sekali");
      bon.setPadding(0, gap, 0, 0);
      Spinner bonReason = new Spinner(this);
      // Alasan memakai konstanta bersama: string-nya disimpan apa adanya di catatan lalu dibaca
      // ulang (web & HP), jadi tak boleh menyimpang walau satu huruf.
      String[] bonReasons = new String[]{
            TransactionDao.CASH_BON_REASON_AWAY,
            TransactionDao.CASH_BON_REASON_UNPAID,
            TransactionDao.CASH_BON_REASON_OTHER};
      bonReason.setAdapter(new ArrayAdapter(this, 17367049, bonReasons));
      // Default "Konsumen tidak ada di tempat": kasus Cash Bon yang paling sering terjadi di
      // lapangan, jadi kurir tak perlu mengubah apa pun untuk kasus yang biasa.
      bonReason.setSelection(0);
      bonReason.setVisibility(View.GONE);
      // "Lainnya" WAJIB dijelaskan — tanpa penjelasan, alasannya tak berarti apa-apa saat ditinjau
      // di dashboard nanti.
      EditText bonOther = new EditText(this);
      bonOther.setHint("Jelaskan alasannya");
      bonOther.setInputType(1 | 16384);
      bonOther.setMaxLines(2);
      bonOther.setVisibility(View.GONE);
      bonReason.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
         public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
            bonOther.setVisibility(TransactionDao.CASH_BON_REASON_OTHER.equals(bonReasons[pos])
                  ? View.VISIBLE : View.GONE);
         }

         public void onNothingSelected(AdapterView<?> parent) {
         }
      });
      bon.setOnCheckedChangeListener((v, checked) -> {
         bonReason.setVisibility(checked ? View.VISIBLE : View.GONE);
         bonOther.setVisibility(checked
               && TransactionDao.CASH_BON_REASON_OTHER.equals(String.valueOf(bonReason.getSelectedItem()))
               ? View.VISIBLE : View.GONE);
         if (checked) {
            // Simpan nominal sebelumnya untuk dipulihkan bila Cash Bon dilepas lagi — KECUALI "0"
            // dan KOSONG: memulihkan salah satunya hanya akan memicu Cash Bon menyala lagi.
            String before = paidIn.getText().toString().trim();
            if (!"0".equals(before) && !before.isEmpty()) {
               paidIn.setTag(paidIn.getText().toString());
            }

            paidIn.setText("0");
            paidIn.setEnabled(false);
         } else {
            paidIn.setEnabled(true);
            Object prev = paidIn.getTag();
            paidIn.setText(prev != null ? String.valueOf(prev) : String.valueOf(Math.round(liveDue[0])));
         }

      });
      // "Jumlah Dibayar" = 0 berarti tak ada uang diterima sama sekali — itu PERSIS definisi Cash
      // Bon, jadi centangnya ikut menyala sendiri (kebalikan dari tautan di atas). Tanpa ini kurir
      // bisa mengetik 0 lalu menyelesaikan order tanpa alasan & tanpa foto bukti.
      paidIn.addTextChangedListener(new TextWatcher() {
         public void beforeTextChanged(CharSequence s, int a, int b, int c) {
         }

         public void onTextChanged(CharSequence s, int a, int b, int c) {
         }

         public void afterTextChanged(Editable e) {
            if (paidIn.isEnabled()) {
               double val;
               try {
                  val = Double.parseDouble(e.toString().trim());
               } catch (Exception var4) {
                  return;   // kosong/tak terbaca ditangani saat fokus lepas, lihat di bawah
               }

               if (val <= (double)0.0F && !bon.isChecked() && liveDue[0] > 0.0) {
                  bon.setChecked(true);
               }
            }
         }
      });
      // KOSONG juga berarti tak ada uang diterima → Cash Bon. Sengaja dinilai saat FOKUS LEPAS,
      // bukan di setiap ketikan: menghapus isian untuk mengetik ulang nominal (pilih-semua lalu
      // hapus) melewati keadaan kosong sesaat, dan mencentang Cash Bon di detik itu akan MENGUNCI
      // kolomnya (Cash Bon menyetel 0 + disable) sehingga kurir tak bisa melanjutkan mengetik.
      paidIn.setOnFocusChangeListener((v, hasFocus) -> {
         if (!hasFocus && paidIn.isEnabled() && paidIn.getText().toString().trim().isEmpty()
               && !bon.isChecked() && liveDue[0] > 0.0) {
            bon.setChecked(true);
         }

      });
      box.addView(lblRet);
      box.addView(retIn);
      box.addView(lblPay);
      box.addView(paySp);
      box.addView(lblPaid);
      box.addView(paidIn);
      box.addView(owedHint);
      box.addView(bon);
      box.addView(bonReason);
      box.addView(bonOther);
      updateHint.run();
      ScrollView scroll = new ScrollView(this);
      scroll.addView(box);
      // Tombol Simpan dipasang lewat setOnShowListener: listener bawaan setPositiveButton SELALU
      // menutup dialog, sehingga `return` pada validasi di bawah ("produk kosong", "Lainnya belum
      // dijelaskan") tetap membuang seluruh isian kurir alih-alih mempertahankannya.
      AlertDialog adjustDlg = (new AlertDialog.Builder(this)).setTitle("Ubah Detail Order").setView(scroll).setNegativeButton("Batal", (DialogInterface.OnClickListener)null).setPositiveButton("Simpan & Selesai", (DialogInterface.OnClickListener)null).create();
      adjustDlg.setOnShowListener((shown) -> adjustDlg.getButton(-1).setOnClickListener((btn) -> {
         List<TransactionItem> out = new ArrayList();

         for(int i = 0; i < nameIn.size(); ++i) {
            int qty;
            try {
               qty = Integer.parseInt(((EditText)qtyIn.get(i)).getText().toString().trim());
            } catch (NumberFormatException var29) {
               qty = 0;
            }

            double price;
            try {
               price = Double.parseDouble(((EditText)priceIn.get(i)).getText().toString().trim());
            } catch (NumberFormatException var28) {
               price = (double)0.0F;
            }

            if (qty > 0) {
               String nm = String.valueOf(((Spinner)nameIn.get(i)).getSelectedItem());
               long pid = 0L;

               for(Product p : products) {
                  if (p.getName().equals(nm)) {
                     pid = p.getId();
                     break;
                  }
               }

               // 🍶 Baris botol tetap kind=BOTOL (bukan produk air).
               out.add(TransactionItem.isBottleName(nm) ? TransactionItem.bottle(qty, price) : new TransactionItem(pid, nm, qty, price));
            }
         }

         if (out.isEmpty()) {
            Toast.makeText(this, "Isi minimal satu produk dengan jumlah > 0", 1).show();
         } else {
            int ret;
            try {
               ret = Integer.parseInt(retIn.getText().toString().trim());
            } catch (NumberFormatException var27) {
               ret = 0;
            }

            // Jaring terakhir: menekan Simpan tanpa melepas fokus dari kolom kosong tak pernah
            // memicu listener fokus di atas, jadi keadaan "kosong = tak ada uang diterima"
            // ditegakkan sekali lagi di sini. setChecked berjalan sinkron, jadi isBon & isi kolom
            // di bawah sudah mencerminkan Cash Bon.
            if (paidIn.isEnabled() && paidIn.getText().toString().trim().isEmpty() && !bon.isChecked()
                  && liveDue[0] > 0.0) {
               bon.setChecked(true);
            }

            boolean isBon = bon.isChecked();

            Double paidAmount;
            try {
               paidAmount = isBon ? (double)0.0F : Double.parseDouble(paidIn.getText().toString().trim());
            } catch (NumberFormatException var26) {
               paidAmount = null;
            }

            String by = (new SettingsDao(DatabaseHelper.getInstance(this))).getCurrentUserName();
            // Alasan Cash Bon: "Lainnya" diganti penjelasan bebasnya (wajib diisi) supaya catatan yang
         // tersimpan menerangkan sesuatu, bukan cuma kata "Lainnya".
         String bonReasonText = null;
         if (isBon) {
            bonReasonText = bonReasons[bonReason.getSelectedItemPosition()];
            if (TransactionDao.CASH_BON_REASON_OTHER.equals(bonReasonText)) {
               String penjelasan = bonOther.getText().toString().trim();
               if (penjelasan.isEmpty()) {
                  bonOther.setError("Jelaskan alasannya");
                  bonOther.requestFocus();
                  return;
               }

               bonReasonText = TransactionDao.CASH_BON_REASON_OTHER + " — " + penjelasan;
            }
         }

            this.dao.applyDeliveryAdjustment(t.getId(), out, ret, payValues[paySp.getSelectedItemPosition()], isBon, paidAmount, bonReasonText, by);
            adjustDlg.dismiss();
            Transaction fresh = this.dao.getById(t.getId());
            this.doComplete(fresh != null ? fresh : t, revokeCredit);
         }
      }));
      adjustDlg.show();
   }

   private void doComplete(Transaction t, boolean revokeCredit) {
      // CASH BON apa pun alasannya: galon diserahkan tapi uangnya TIDAK masuk. Fotonya WAJIB apa pun
      // setelan cabang — inilah SATU-SATUNYA bukti bahwa galonnya benar-benar sampai, dan tanpa itu
      // klaim "sudah diantar tapi belum dibayar" tak bisa dipertanggungjawabkan.
      // PESANAN RESELLER (flag server delivery_proof_required ATAU penanda [ORDER RESELLER]) juga
      // WAJIB apa pun setelan cabang: reseller memantau pesanan afiliasinya dari halaman link-nya,
      // dan foto inilah satu-satunya bukti yang ia lihat bahwa galonnya sampai.
      DeliveryProofPolicy.Reason reason = this.proofReason(t);
      if (!DeliveryProofPolicy.isRequired(reason)) {
         this.askOptionalProof(t, revokeCredit);
      } else if (reason == DeliveryProofPolicy.Reason.RESELLER) {
         // Pengantar dulu, baru kamera — alasannya sama dengan Cash Bon di bawah. Tak bisa ditutup
         // (back/ketuk luar): satu-satunya jalan keluar selain memotret adalah "Batal", yang
         // membiarkan order tetap di antrean.
         (new AlertDialog.Builder(this))
               .setCancelable(false)
               .setTitle("📷 WAJIB: Foto Bukti — Pesanan Reseller")
               .setMessage("Order ini milik pelanggan RESELLER (dipesan reseller atau pelanggan "
                     + "terafiliasi reseller), jadi fotonya WAJIB.\n\n"
                     + "Foto galon yang sudah diserahkan (atau rumah/lokasi tujuan) sebagai bukti "
                     + "barangnya benar-benar sampai. Foto ini tampil di web & halaman reseller, "
                     + "lalu dikirim lewat WA ke reseller dan pelanggan.")
               .setPositiveButton("AMBIL FOTO", (d, w) -> this.requestProofPhoto(t, revokeCredit))
               .setNegativeButton("Batal", (d, w) ->
                     Toast.makeText(this, "Order belum ditandai Selesai — foto bukti wajib untuk pesanan reseller.", 1).show())
               .show();
      } else if (reason == DeliveryProofPolicy.Reason.CASH_BON) {
         // CASH BON: jelaskan DULU kenapa fotonya wajib, baru buka kamera. Tanpa pengantar ini
         // kamera muncul tiba-tiba tepat setelah menekan Simpan — kurir tak tahu apa yang harus
         // difoto, lalu memotret asal atau menekan batal (yang membatalkan penyelesaian order).
         (new AlertDialog.Builder(this))
               .setCancelable(false)
               .setTitle("📷 WAJIB: Foto Bukti Pengiriman")
               .setMessage("Uang tidak diterima pada order ini, jadi fotonya WAJIB.\n\n"
                     + "Foto galon yang sudah diserahkan (atau rumah pelanggan) sebagai bukti "
                     + "barangnya benar-benar sampai. Foto ini tersimpan di server dan menjadi "
                     + "bukti bila tagihannya dipertanyakan nanti.")
               .setPositiveButton("AMBIL FOTO", (d, w) -> this.requestProofPhoto(t, revokeCredit))
               .setNegativeButton("Batal", (d, w) ->
                     Toast.makeText(this, "Order belum ditandai Selesai — foto bukti wajib untuk Cash Bon.", 1).show())
               .show();
      } else {
         this.requestProofPhoto(t, revokeCredit);
      }
   }

   /**
    * Kenapa (dan apakah) foto bukti wajib untuk order ini — {@link DeliveryProofPolicy}. Dinilai dari
    * baris SEGAR di DB, bukan hanya objek {@code t} dalam memori: {@code t} kerap hasil loadData()
    * yang dirender SEBELUM pull terakhir membawa flag delivery_proof_required / penanda
    * [ORDER RESELLER] (atau sebelum applyDeliveryAdjustment menulis [CASH BON]) — jebakan yang sama
    * dengan yang dijelaskan di {@link #finishComplete}. Keduanya digabung OR: wajib di salah satu =
    * wajib. {@code t} sendiri tetap dipakai untuk langkah berikutnya (ia membawa delivery_queued_at
    * untuk durasi; baris getById tidak).
    */
   /** Pelanggan terafiliasi reseller (linked_reseller_uuid) → foto bukti WAJIB: reseller melihatnya di halaman
    *  link-nya & server mengirim WA selesai + foto ke reseller (ResellerSelesaiWa) dan pelanggan. */
   private boolean isAffiliatedCustomer(Transaction t) {
      if (t == null || t.getCustomerId() <= 0) return false;
      try {
         Customer c = this.customerDao.getById(t.getCustomerId());
         String r = c != null ? c.getLinkedResellerUuid() : null;
         return r != null && !r.trim().isEmpty() && !"null".equals(r.trim());
      } catch (Exception e) {
         return false;
      }
   }

   private DeliveryProofPolicy.Reason proofReason(Transaction t) {
      Transaction fresh = t != null ? this.dao.getById(t.getId()) : null;
      boolean cashBon = this.isCashBon(t) || this.isCashBon(fresh);
      boolean orderRequired = (t != null && t.requiresDeliveryProof())
            || (fresh != null && fresh.requiresDeliveryProof())
            || this.isAffiliatedCustomer(t);
      SettingsDao sd = new SettingsDao(DatabaseHelper.getInstance(this));
      // Perangkat INI ditandai "📷 Wajib Foto Bukti Selesai" di dashboard (/api/me) — di atas
      // setelan cabang yang berlaku untuk semua HP.
      return DeliveryProofPolicy.reason(sd.isDeliveryProofRequired(), this.syncCfg().isDeviceProofRequired(),
            cashBon, orderRequired);
   }

   /**
    * Order BIASA (bukan Cash Bon, bukan pesanan reseller, cabang tak mewajibkan): TAWARKAN foto
    * bukti, jangan memaksa.
    *
    * <p>Tombol default "TIDAK" berhitung mundur 10 detik lalu menekan dirinya sendiri. Alasannya
    * praktis: pertanyaannya muncul tepat di tengah alur menyelesaikan order, dan kurir yang sedang
    * mengemudi/mengangkat galon tak boleh terhalang dialog yang menunggu selamanya. Diam = tidak
    * memotret, yaitu pilihan yang AMAN — order tetap selesai, tak ada data yang hilang.</p>
    *
    * <p>Hitungannya ditampilkan pada label tombol ("TIDAK (7)") supaya kurir tahu ada tenggat dan
    * bisa menekan "Ambil Foto" sebelum waktunya habis. Timer dibatalkan pada dismiss apa pun —
    * ditekan tombolnya, di-back, atau ditutup dari luar — jadi tak ada callback yang menembak
    * setelah dialognya hilang.</p>
    */
   private void askOptionalProof(Transaction t, boolean revokeCredit) {
      AlertDialog dlg = (new AlertDialog.Builder(this))
            .setTitle("Foto Bukti Pengiriman?")
            .setMessage("Ambil foto galon yang sudah diantar sebagai bukti?\n\n"
                  + "Boleh dilewati — bila didiamkan, otomatis TIDAK setelah 10 detik.")
            .setPositiveButton("📷 Ambil Foto", (d, w) -> this.requestProofPhoto(t, revokeCredit))
            .setNegativeButton("TIDAK", (d, w) -> this.finishComplete(t, revokeCredit))
            .setOnCancelListener((d) -> this.finishComplete(t, revokeCredit))
            .create();
      dlg.show();

      android.widget.Button no = dlg.getButton(-2);
      android.os.CountDownTimer timer = new android.os.CountDownTimer(10000L, 250L) {
         public void onTick(long msLeft) {
            if (no != null) {
               no.setText("TIDAK (" + (msLeft / 1000L + 1L) + ")");
            }
         }

         public void onFinish() {
            // dismiss() TIDAK memicu OnCancelListener, jadi penyelesaiannya dipanggil di sini —
            // tepat sekali, tak ada jalur yang menghitungnya dua kali.
            if (dlg.isShowing()) {
               dlg.dismiss();
               DeliveryQueueActivity.this.finishComplete(t, revokeCredit);
            }
         }
      };
      dlg.setOnDismissListener((d) -> timer.cancel());
      timer.start();
   }

   private void requestProofPhoto(Transaction t, boolean revokeCredit) {
      if (ContextCompat.checkSelfPermission(this, "android.permission.CAMERA") != 0) {
         this.pendingProofTrxId = t.getId();
         this.pendingProofRevoke = revokeCredit;
         ActivityCompat.requestPermissions(this, new String[]{"android.permission.CAMERA"}, 7403);
      } else {
         this.launchProofCamera(t.getId(), revokeCredit);
      }
   }

   private void launchProofCamera(long trxId, boolean revokeCredit) {
      Intent intent = CameraIntents.preferBackCamera(new Intent("android.media.action.IMAGE_CAPTURE"));
      if (intent.resolveActivity(this.getPackageManager()) == null) {
         if (this.sheetPhotoTrxId == trxId) {
            this.sheetPhotoTrxId = -1L;
            this.pendingProofTrxId = -1L;
            Toast.makeText(this, "Tidak ada aplikasi kamera di HP ini.", Toast.LENGTH_LONG).show();
            return;
         }
         Transaction t = this.findQueueTrx(trxId);
         if (t == null) t = this.findOwnQueueTrxFromDb(trxId);
         // Foto WAJIB (Cash Bon / pesanan reseller / setelan cabang) → TAK ada jalan pintas. Dulu
         // order tetap diselesaikan tanpa foto di sini, jadi "wajib" bisa dilewati cukup dengan HP
         // tanpa aplikasi kamera. Hanya foto opsional yang masih boleh dilewati seperti sebelumnya.
         if (DeliveryProofPolicy.isRequired(this.proofReason(t != null ? t : this.dao.getById(trxId)))) {
            this.pendingProofTrxId = -1L;
            Toast.makeText(this, "Tidak ada aplikasi kamera — foto bukti WAJIB untuk order ini, jadi "
                  + "order belum ditandai Selesai. Aktifkan aplikasi kamera lalu coba lagi.", 1).show();
            return;
         }

         Toast.makeText(this, "Tidak ada aplikasi kamera — order diselesaikan tanpa foto bukti.", 1).show();
         if (t != null) {
            this.finishComplete(t, revokeCredit);
         }

      } else {
         File photoFile;
         try {
            String ts = (new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)).format(new Date());
            File dir = this.getExternalFilesDir(Environment.DIRECTORY_PICTURES);
            photoFile = File.createTempFile("BUKTI_" + ts, ".jpg", dir);
         } catch (IOException e) {
            if (this.sheetPhotoTrxId == trxId) {
               this.sheetPhotoTrxId = -1L;
               this.pendingProofTrxId = -1L;
            }
            Toast.makeText(this, "Gagal membuat file foto: " + e.getMessage(), 0).show();
            return;
         }

         this.pendingProofTrxId = trxId;
         this.pendingProofRevoke = revokeCredit;
         this.pendingProofPath = photoFile.getAbsolutePath();
         Uri photoURI = FileProvider.getUriForFile(this, this.getApplicationContext().getPackageName() + ".fileprovider", photoFile);
         intent.putExtra("output", photoURI);
         this.startActivityForResult(intent, 7402);
      }
   }

   protected void onNewIntent(Intent intent) {
      super.onNewIntent(intent);
      this.setIntent(intent);
      long id = intent != null ? intent.getLongExtra(EXTRA_FOCUS_TRX_ID, -1L) : -1L;
      if (id > 0L) {
         this.pendingFocusTrxId = id;   // dibuka di onResume berikutnya, setelah loadData
      }
      long done = intent != null ? intent.getLongExtra(EXTRA_COMPLETE_TRX_ID, -1L) : -1L;
      if (done > 0L) this.pendingCompleteTrxId = done;
      long failed = intent != null ? intent.getLongExtra(EXTRA_FAIL_TRX_ID, -1L) : -1L;
      if (failed > 0L) this.pendingFailTrxId = failed;
      this.readOtherAction(intent);
      Bundle nearby = nearbyPickupExtras(intent);
      if (nearby != null) this.pendingNearbyPickup = nearby;   // diproses di onResume berikutnya
      Bundle sejalur = sejalurExtras(intent);
      if (sejalur != null) this.pendingSejalur = sejalur;      // dibuka di onResume, setelah loadData
   }

   /**
    * Buka order dari deep link pesanan: dicari di Antrean Saya, Pesanan Terbuka, lalu Antrean
    * Tertunda — lalu tampilkan popup detailnya (showOrderDetail, sama dgn klik kartu). Order yang
    * tak ada di antrean mana pun (sudah selesai/dibatalkan, atau milik perangkat lain yang belum
    * tertarik ke HP ini) cukup diberi tahu lewat Toast.
    */
   private void openPendingFocus() {
      long id = this.pendingFocusTrxId;
      if (id <= 0L) return;
      this.pendingFocusTrxId = -1L;

      Transaction t = this.findQueueTrx(id);
      if (t == null && this.openDispatchAdapter != null) {
         t = findById(this.openDispatchAdapter.rawData, id);
      }
      if (t == null) {
         t = findById(this.dao.getTertundaQueue(), id);
      }

      if (t != null) {
         this.scrollToOrder(t);
         this.showOrderDetail(t);
      } else if ((t = findById(this.dao.getComplaintOrders(600), id)) != null) {
         // Dibuka dari daftar Komplain: pesanan yang sudah selesai tak ada di antrean, tapi Detail Order tetap bisa dilihat.
         this.showOrderDetail(t);
      } else {
         Toast.makeText(this, "Pesanan ini tidak ada di antrean perangkat ini — mungkin sudah selesai, "
               + "dibatalkan, atau dipegang perangkat lain.", Toast.LENGTH_LONG).show();
      }
   }

   private static Transaction findById(List<Transaction> list, long id) {
      if (list != null) {
         for (Transaction t : list) {
            if (t.getId() == id) return t;
         }
      }
      return null;
   }

   private Transaction findQueueTrx(long trxId) {
      for(Transaction t : this.adapter.data) {
         if (t.getId() == trxId) {
            return t;
         }
      }

      return null;
   }

   protected void onActivityResult(int requestCode, int resultCode, Intent data) {
      super.onActivityResult(requestCode, resultCode, data);
      if (requestCode == REQ_POSTPONE_PHOTO) {
         this.onPostponePhotoResult(resultCode);
         return;
      }
      if (requestCode == 7402) {
         long trxId = this.pendingProofTrxId;
         boolean revoke = this.pendingProofRevoke;
         String path = this.pendingProofPath;
         this.pendingProofTrxId = -1L;
         this.pendingProofPath = null;
         if (trxId > 0L && this.sheetPhotoTrxId == trxId) {
            this.sheetPhotoTrxId = -1L;
            this.onSheetPhoto(path, resultCode == -1 && path != null && (new File(path)).length() > 0L);
            return;
         }
         if (resultCode == -1 && path != null && (new File(path)).exists() && (new File(path)).length() != 0L) {
            Transaction t = this.findQueueTrx(trxId);
            // Layar dibuat ulang selama kamera terbuka → daftar masih kosong; ambil dari DB.
            if (t == null) t = this.findOwnQueueTrxFromDb(trxId);
            if (t == null) {
               Toast.makeText(this, "Order sudah tidak di antrian.", 0).show();
            } else {
               this.dao.setDeliveryProofPath(trxId, path);
               this.finishComplete(t, revoke, path);
            }
         } else {
            if (path != null) {
               try {
                  (new File(path)).delete();
               } catch (Exception var9) {
               }
            }

            Transaction t = this.findQueueTrx(trxId);
            if (t == null) t = this.findOwnQueueTrxFromDb(trxId);
            if (t != null && !DeliveryProofPolicy.isRequired(this.proofReason(t))) {
               // Foto opsional yang batal diambil: tanya lagi (diam = selesai tanpa foto), jangan tinggalkan
               // order di antrean padahal uang & galonnya sudah dicatat.
               this.askOptionalProof(t, revoke);
            } else {
               Toast.makeText(this, "Foto bukti wajib — order belum ditandai Selesai.", 1).show();
            }
         }
      }
   }

   /**
    * Order ini diselesaikan sebagai CASH BON (uang tidak diterima sama sekali)? Dibaca dari CATATAN
    * — penanda ditulis {@code TransactionDao.applyDeliveryAdjustment} — bukan dari state dialog,
    * jadi berlaku seragam untuk SEMUA jalur yang bermuara ke {@link #doComplete}, termasuk order
    * yang penandanya sudah tercatat pada percobaan sebelumnya.
    */
   private boolean isCashBon(Transaction t) {
      String note = t != null && t.getCatatan() != null ? t.getCatatan() : "";
      return note.contains(TransactionDao.CASH_BON_MARKER);
   }

   private void finishComplete(Transaction t, boolean revokeCredit) {
      this.finishComplete(t, revokeCredit, (String)null);
   }

   /** @param proofPath foto bukti yang barusan diambil (null bila jalur ini tak memotret) —
    *                   dilampirkan ke WA konfirmasi pengiriman saat Cash Bon. */
   private void finishComplete(Transaction t, boolean revokeCredit, String proofPath) {
      long ms = elapsedMillis(t.getDeliveryQueuedAt());
      // Baca ULANG dari DB sebelum menilai Cash Bon. `t` sering datang dari findQueueTrx(), yaitu
      // objek DALAM MEMORI hasil loadData() — catatannya berumur SEBELUM applyDeliveryAdjustment
      // menuliskan penanda [CASH BON] beberapa detik lalu. Memakainya apa adanya membuat
      // isCashBon() selalu false pada jalur kamera, sehingga foto sudah terambil & terunggah tapi
      // WA konfirmasinya tak pernah muncul — persis bug yang dilaporkan.
      Transaction fresh = this.dao.getById(t.getId());
      if (fresh != null) {
         t = fresh;
      }

      // false = sudah diselesaikan/dihapus lebih dulu (ketukan ganda, pull dari pihak lain) → tak dicatat dua kali.
      boolean completed = this.dao.markDelivered(t.getId(), revokeCredit);
      boolean notifyUnpaid = completed && this.isCashBon(t);
      if (this.runningIds.remove(t.getId())) {
         this.persistRunning();
      }

      SyncScheduler.syncNow(this.getApplicationContext());
      this.loadData();
      Toast.makeText(this, completed ? "Order selesai • " + formatDuration(ms)
            : "Order ini sudah diselesaikan / dibatalkan sebelumnya — tidak dicatat ulang.", completed ? 0 : 1).show();
      if (completed) this.promptStoppedGalonZero(t);
      if (notifyUnpaid) {
         this.sendCashBonNoticeWa(t, proofPath);
      }
      PickupDutyGate.maybeShow(this, this::afterPickupDuty);   // menahan "lanjut ke titik berikutnya" di bawah
      this.lunasNotice.remove(t.getId());
      boolean fromPanel = t.getId() == this.wizardCompleteId;
      if (fromPanel) this.wizardCompleteId = -1L;
      forgetWizardSkip(this, t.getId());
      PickupNearbyMonitor.recheck();   // order selesai → peringatan galon kembalinya (bila ada) ditutup segera
      if (!this.guidedMode && this.wizardActive && (fromPanel || NavigationPipActivity.isLive())) {
         // Navigasi per titik: lanjut ke titik berikutnya begitu layar ini kembali bebas (dialog/WA
         // penyelesaian yang mungkin masih menyusul ditunggu lewat fokus jendela).
         this.wizardAdvancePending = true;
         this.tryWizardAdvance();
      }

   }

   /**
    * Galon Kembali selesai tapi pelanggan yang SUDAH berhenti langganan masih tercatat memegang galon:
    * popup tegas yang harus diklik DUA kali, lalu galon dipinjamnya dikoreksi ke 0 (tersinkron).
    * Cermin web {@code StopGalonZero}.
    */
   private void promptStoppedGalonZero(Transaction t) {
      if (t == null || !"KEMBALI".equals(t.getType()) || t.getCustomerId() <= 0 || this.customerDao == null) return;
      final long cid = t.getCustomerId();
      final int held = this.customerDao.stoppedGalonHeld(cid);
      if (held <= 0) return;
      final String name = safe(t.getCustomerName());
      final AlertDialog d = new AlertDialog.Builder(this)
            .setTitle("⚠️ Pelanggan ini sudah tidak punya galon")
            .setMessage(name + " sudah ditandai BERHENTI LANGGANAN dan Galon Kembali sudah selesai, tetapi buku masih mencatat "
                  + held + " galon dipinjam.\n\nKetuk \"Koreksi ke 0\" DUA kali untuk menegaskan: galon dipinjam dikoreksi "
                  + "menjadi 0 dan pelanggan ditandai berhenti langganan.")
            .setCancelable(false)
            .setNegativeButton("Nanti saja", null)
            .setPositiveButton("Koreksi ke 0 (1/2)", null)
            .create();
      d.show();
      final int[] taps = {0};
      d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
         taps[0]++;
         if (taps[0] < 2) {
            d.getButton(AlertDialog.BUTTON_POSITIVE).setText("Yakin? Ketuk lagi (2/2)");
            return;
         }
         int n = this.customerDao.zeroGalonForStopped(cid);
         SyncScheduler.syncNow(this.getApplicationContext());
         this.loadData();
         Toast.makeText(this, name + ": galon dipinjam " + n + " dikoreksi menjadi 0.", 1).show();
         d.dismiss();
      });
   }

   /**
    * CASH BON → konfirmasi ke pelanggan lewat WA BESERTA FOTO buktinya: pesanan sudah diantar tapi
    * belum dibayar. Pelanggan yang tak menyaksikan pengiriman tidak tahu galonnya sudah datang;
    * tanpa pemberitahuan, tagihan yang muncul di pengiriman berikutnya terasa datang entah dari mana.
    *
    * <p>Dipanggil dari {@link #finishComplete} TEPAT setelah foto bukti tersimpan, dan langsung
    * membuka WhatsApp tanpa dialog perantara — alur "foto lalu kirim" jadi satu tarikan napas.
    * Foto yang barusan diambil ikut sebagai lampiran; bila jalur penyelesaian ini tak membawa foto
    * (proofPath null), {@link WaShare} otomatis jatuh ke pesan teks saja. Perangkat tanpa aplikasi
    * kamera tak lagi bisa menyelesaikan Cash Bon tanpa foto (lihat {@link #launchProofCamera}).</p>
    */
   private void sendCashBonNoticeWa(Transaction t, String proofPath) {
      if (t != null) {
         String phone = t.getCustomerPhone();
         if (WaShare.hasUsablePhone(phone)) {
            // LANGSUNG buka WhatsApp dengan foto + caption sudah terisi — tanpa dialog antara.
            // Kurir baru saja memotret bukti untuk order yang uangnya tak diterima; menyisipkan
            // layar "mau kirim?" di situ hanya menambah satu ketukan pada langkah yang memang
            // wajib, dan setiap ketukan tambahan di pintu pelanggan adalah langkah yang mudah
            // terlewat. Pengirimannya sendiri tetap ditekan kurir di dalam WhatsApp: klik-otomatis
            // pada layar pratinjau media tidak bisa diverifikasi tujuannya ({@see WaShare}), jadi
            // memaksakannya berisiko mengirim foto ke chat orang lain.
            // WA Bridge server DULU: foto bukti + konfirmasi terkirim langsung dari akun yang
            // dipilih server sesuai prioritas — kurir tak perlu membuka WhatsApp sama sekali.
            // Gagal → jalur lama (WhatsApp HP dengan foto + caption terisi).
            String notice = this.composeUnpaidNotice(t);
            String custName = safe(t.getCustomerName());
            com.crowja.damiupos.wa.WaBridgeSend.sendOrFallback(this,
                  com.crowja.damiupos.wa.WaBridgeSend.Msg.to(phone, notice).type("struk")
                        .customerId(t.getCustomerId()).transactionId(t.getId())
                        .media(proofPath, "image/jpeg", "bukti-antar.jpg"),
                  null,
                  () -> {
                     Toast.makeText(this, "Membuka WhatsApp — kirim konfirmasi + foto ke pelanggan.", 1).show();
                     WaShare.sendPhotoWithCaption(this, custName, phone, proofPath, notice);
                  });
         } else {
            Toast.makeText(this, "Pelanggan belum punya nomor WA — konfirmasi pengiriman tak bisa dikirim.", 1).show();
         }
      }
   }

   /**
    * Isi konfirmasi pengiriman untuk order Cash Bon: apa yang diantar, galon kosong yang diambil,
    * dan tagihan yang masih terbuka. Memakai ID transaksi struk & sisa hutang hidup dari buku besar,
    * jadi angkanya sama dengan yang dilihat pelanggan di struk maupun di dashboard.
    */
   private String composeUnpaidNotice(Transaction t) {
      NumberFormat nf = NumberFormat.getNumberInstance(new Locale("in", "ID"));
      StringBuilder sb = new StringBuilder();
      sb.append("Assalamualaikum, Pelanggan Yth.\n\n")
            .append("Pesanan air minum Anda sudah kami antarkan hari ini. Terlampir foto galon yang ")
            .append("kami letakkan sebagai konfirmasi.");
      String rno = t.getReceiptNo();
      if (rno != null && !rno.isEmpty()) {
         sb.append("\n\n🧾 ").append(rno);
      }

      sb.append("\nGalon diantar: ").append(t.getJumlahGalon()).append(" galon");
      // Galon KOSONG yang kami terima kembali. Nol pun DISEBUTKAN eksplisit: pelanggan yang tak
      // menyaksikan pengiriman tak tahu apakah galon kosongnya terambil, dan angka "galon dipinjam"
      // miliknya justru BERTAMBAH ketika tak ada yang dikembalikan — itu yang paling perlu jelas.
      int kembali = this.dao.getReturnedGalonForSale(t.getCustomerId(), t.getTanggal());
      sb.append("\nGalon kosong kami terima: ").append(kembali).append(" galon");

      // Bagian yang sudah dibayar dari saldo cashback/komisi bukan hutang: yang belum dibayar = saleDue.
      DatabaseHelper dbu = DatabaseHelper.getInstance(this);
      double prepaid = prepaidFor(dbu, t);
      long pesanan = Math.round(saleDueFor(dbu, t));
      if (Math.round(prepaid) > 0L) {
         // Kata-kata sama dengan struk WA: "Dipotong saldo cashback/komisi" + "Sisa dibayar".
         double cb = cashbackUsedFor(dbu, t);
         double sk = DoorSettlement.saldoKomisiUsed(t.getCatatan());
         sb.append("\nNominal pesanan ini: Rp").append(nf.format(Math.round(t.getTotalHarga())));
         if (Math.round(cb) > 0L) sb.append("\nDipotong saldo cashback: -Rp").append(nf.format(Math.round(cb)));
         if (Math.round(sk) > 0L) sb.append("\nDipotong saldo komisi: -Rp").append(nf.format(Math.round(sk)));
         sb.append("\nSisa dibayar: Rp").append(nf.format(pesanan));
      } else {
         sb.append("\nNominal pesanan ini: Rp").append(nf.format(pesanan));
      }
      // Total HANYA dicantumkan bila ada sisa SEBELUM pesanan ini, dan selalu dengan rinciannya supaya
      // pelanggan bisa mencocokkan sendiri. Angka buku besar HP bisa tertinggal dari server (pembayaran
      // lama belum tersinkron, atau hutang pesanan ini belum tercatat lokal) sehingga "total" bisa
      // LEBIH KECIL dari nominal pesanan ini — kasus Mbak Mega 29 Okt 2026: nominal Rp12.000 tetapi
      // "total tagihan Rp6.000". Total ≤ nominal pesanan berarti angkanya tak bisa dipercaya → tak dicetak.
      CustomerDebtDao debts = new CustomerDebtDao(DatabaseHelper.getInstance(this));
      long sisa = t.getCustomerId() > 0L ? Math.round(debts.balanceFor(t.getCustomerId())) : 0L;
      if (sisa > pesanan) {
         sb.append("\nSisa pembayaran sebelumnya: Rp").append(nf.format(sisa - pesanan));
         java.util.List<String> asal = debts.originReceiptsFor(t.getCustomerId(), 1);
         if (!asal.isEmpty() && !asal.get(0).equals(rno)) {
            sb.append(" (dari transaksi ").append(asal.get(0)).append(")");
         }
         sb.append("\nTotal yang bisa dibayarkan nanti: Rp").append(nf.format(sisa));
      }

      sb.append("\n\nPembayarannya bisa sekalian di pesanan berikutnya, tidak perlu repot. ")
            .append("Terima kasih atas kepercayaannya 🙏");
      return sb.toString();
   }

   private void openWhatsApp(String phone, String msg) {
      openWhatsApp(this, phone, msg);
   }

   /** Buka chat WA (WhatsApp → WA Business → apa pun yang menangani wa.me). Dipakai juga oleh
    *  kartu antrean perangkat lain (tab Perangkat Lain & OtherDeviceQueueActivity). */
   static void openWhatsApp(android.content.Context ctx, String phone, String msg) {
      if (phone == null || phone.replaceAll("[^0-9]", "").isEmpty()) {
         Toast.makeText(ctx, "Pelanggan ini tidak punya nomor WA.", Toast.LENGTH_SHORT).show();
         return;
      }
      // HP dengan LEBIH DARI SATU WhatsApp (WhatsApp + WhatsApp Business) → tanya mau lewat yang
      // mana ("Buka dengan"); nomor pengirim ke pelanggan bisa beda, jadi jangan dipilihkan diam-diam.
      com.crowja.damiupos.wa.WaAppPicker.pick(ctx, pkg -> openWhatsAppVia(ctx, phone, msg, pkg));
   }

   /** Buka chat WA lewat WhatsApp yang SUDAH dipilih ({@code pkg} dari WaAppPicker; null = tak ada
    *  WhatsApp → biarkan sistem yang menangani wa.me). */
   static void openWhatsAppVia(android.content.Context ctx, String phone, String msg, String pkg) {
      String normalized = phone == null ? "" : phone.replaceAll("[^0-9]", "");
      if (normalized.startsWith("0")) {
         normalized = "62" + normalized.substring(1);
      } else if (!normalized.startsWith("62")) {
         normalized = "62" + normalized;
      }
      launchWa(ctx, Uri.parse("https://wa.me/" + normalized + "?text=" + Uri.encode(msg == null ? "" : msg)), pkg);
   }

   private static void launchWa(android.content.Context ctx, Uri uri, String pkg) {
      try {
         Intent i = new Intent("android.intent.action.VIEW", uri);
         if (com.crowja.damiupos.wa.WaAppPicker.activityOf(ctx) == null) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
         com.crowja.damiupos.wa.WaAppPicker.startTargeted(ctx, i, pkg);
      } catch (Exception e) {
         Toast.makeText(ctx, "Tidak dapat membuka WhatsApp", 0).show();
      }
   }

   private List<Transaction> selectedGeoStops() {
      List<Transaction> geo = new ArrayList();

      for(Transaction t : this.adapter.data) {
         if (this.selectedIds.contains(t.getId()) && hasGeo(t)) {
            geo.add(t);
         }
      }

      return geo;
   }

   private List<Transaction> runningGeoStops() {
      List<Transaction> geo = new ArrayList();

      for(Transaction t : this.runStops()) {
         if (hasGeo(t)) {
            geo.add(t);
         }
      }

      return geo;
   }

   private static double effectiveLat(Transaction t) {
      return t.getDeliveryDestLat() == (double)0.0F && t.getDeliveryDestLng() == (double)0.0F ? t.getCustomerLat() : t.getDeliveryDestLat();
   }

   private static double effectiveLng(Transaction t) {
      return t.getDeliveryDestLat() == (double)0.0F && t.getDeliveryDestLng() == (double)0.0F ? t.getCustomerLng() : t.getDeliveryDestLng();
   }

   private static boolean hasGeo(Transaction t) {
      return effectiveLat(t) != (double)0.0F || effectiveLng(t) != (double)0.0F;
   }

   // ------------------------------------------------------------------ 🧭 Navigasi PER TITIK (wizard)

   /**
    * 🧭 Navigasi rit = PER TITIK (owner 2026-10-18). Sisa perhentian rit disusun ulang dulu di server
    * (rute jalan terpendek dari GPS HP, tingkat prioritas web ⭐ › level ×N tetap mutlak — data prioritas
    * TERBARU server, jadi kenaikan prioritas dari web langsung berlaku), lalu Maps diarahkan ke SATU
    * titik: yang pertama. Panel navigasi punya ✅ Selesai / ⏭ Lewati; tiap Selesai mengulang langkah ini.
    * Tanpa sinyal → navigasi titik pertama urutan yang ada sekarang.
    */
   private void startWizardNav() {
      if (!this.isRunning()) {
         Toast.makeText(this, "Belum ada rit yang berjalan", Toast.LENGTH_SHORT).show();
         return;
      }
      this.wizardActive = true;
      List<Transaction> geo = this.runningGeoStops();
      if (geo.isEmpty()) {
         Toast.makeText(this, "Order yang sedang diantar belum punya titik koordinat", Toast.LENGTH_LONG).show();
         return;
      }
      SyncSettings cfg = this.syncCfg();
      List<String> uuids = new ArrayList<>();
      for (Transaction t : geo) {
         String u = this.dao.getSyncUuidById(t.getId());
         if (u != null && !u.isEmpty()) uuids.add(u);
      }
      // 🛣️ Rit Kirim Sejalur: JANGAN optimize ulang dari GPS (titik terjauh bisa pindah ke tengah) —
      // navigasi mengikuti urutan koridor server yang sudah ada di runStops.
      // ✋ Begitu juga urutan yang digeser kurir sendiri.
      if (geo.size() < 2 || !cfg.isEnrolled() || uuids.size() < 2 || this.sejalurOrder != null || this.runManual != null) {
         this.navigateWizard(null);
         return;
      }
      this.showWizardWait("Menghitung rute terpendek dari posisi Anda…");
      this.currentFixForRit((loc) -> (new Thread(() -> {
         JSONArray order = null;
         final List<String[]> warnings = new ArrayList<>();
         try {
            JSONObject body = new JSONObject();
            if (loc != null) {
               body.put("lat", loc.getLatitude());
               body.put("lng", loc.getLongitude());
            }
            body.put("uuids", new JSONArray(uuids));
            JSONObject r = (new SyncApi(cfg)).optimizeRoute(body);
            order = r.optJSONArray("order");
            warnings.addAll(warningRows(r.optJSONArray("deadline_warnings")));
         } catch (Throwable ignored) {
         }
         final JSONArray fo = order;
         this.runOnUiThread(() -> {
            this.dismissWizardWait();
            if (this.isFinishing() || this.isDestroyed()) return;
            List<String> serverOrder = null;
            String late = "";
            if (fo != null && this.runManual == null) {
               serverOrder = new ArrayList<>();
               for (int i = 0; i < fo.length(); i++) {
                  this.dao.cacheDeliverySeq(fo.optString(i), i + 1);
                  serverOrder.add(fo.optString(i));
               }
               this.loadData();   // kartu & Strategi ikut urutan rute baru
               late = DeadlineText.freshWarnings(warnings, this.navWarned);
            }
            if (late.isEmpty()) {
               this.navigateWizard(serverOrder);
               return;
            }
            // Maps menutupi layar ini, jadi peringatannya dibaca dulu. Sekali per pesanan, tidak di tiap titik.
            final List<String> go = serverOrder;
            (new AlertDialog.Builder(this)).setCancelable(false).setTitle("⏰ Cek batas waktu")
                  .setMessage(late).setPositiveButton("OK, navigasi", (d, w) -> this.navigateWizard(go)).show();
         });
      })).start());
   }

   /** {@code deadline_warnings} dari server jadi {uuid, teks}; tak ada = kosong. */
   private static List<String[]> warningRows(@Nullable JSONArray warnings) {
      List<String[]> out = new ArrayList<>();
      for (int i = 0; warnings != null && i < warnings.length(); i++) {
         JSONObject w = warnings.optJSONObject(i);
         String text = w != null ? w.optString("text", "").trim() : "";
         if (!text.isEmpty()) out.add(new String[]{w.optString("uuid", text), text});
      }
      return out;
   }

   /**
    * Maps ke titik PERTAMA sisa rit; panel navigasi memantau semua titik rit. Urutan = urutan SERVER
    * (data prioritas server terkini) bila ada, else urutan rit lokal; titik yang di-"⏭ Lewati" di
    * belakang.
    */
   private void navigateWizard(@Nullable List<String> serverOrder) {
      List<Transaction> geo = this.runningGeoStops();
      if (geo.isEmpty()) {
         this.wizardAdvance();
         return;
      }
      if (serverOrder != null && !serverOrder.isEmpty()) {
         final Map<Long, Integer> rank = new HashMap<>();
         for (Transaction t : geo) {
            int r = serverOrder.indexOf(this.dao.getSyncUuidById(t.getId()));
            rank.put(t.getId(), r < 0 ? Integer.MAX_VALUE : r);
         }
         Collections.sort(geo, (a, b) -> Integer.compare(rank.get(a.getId()), rank.get(b.getId())));
      }
      final java.util.Set<Long> skipped = wizardSkips(this);
      if (!skipped.isEmpty()) {
         List<Transaction> head = new ArrayList<>(), tail = new ArrayList<>();
         for (Transaction t : geo) (skipped.contains(t.getId()) ? tail : head).add(t);
         geo = head;
         geo.addAll(tail);
      }
      long[] ritIds = new long[geo.size()];
      for (int i = 0; i < geo.size(); ++i) ritIds[i] = geo.get(i).getId();
      List<Transaction> first = new ArrayList<>();
      first.add(geo.get(0));
      this.openMapsRoute(first, ritIds);
      Toast.makeText(this, "🧭 Titik 1/" + geo.size() + ": " + safe(geo.get(0).getCustomerName()), Toast.LENGTH_LONG).show();
   }

   /** Order dari panel navigasi "✅ Selesai": jalankan alur penyelesaian yang SAMA dengan tombol ✓ kartu. */
   private void openPendingComplete() {
      long id = this.pendingCompleteTrxId;
      if (id <= 0L) return;
      this.pendingCompleteTrxId = -1L;
      boolean inRit = this.runningIds.contains(id);
      if (inRit && !this.guidedMode) {
         this.wizardActive = true;
         this.wizardCompleteId = id;
      }
      Transaction t = this.findQueueTrx(id);
      if (t == null) t = this.findOwnQueueTrxFromDb(id);
      if (t != null) {
         this.maybeWarnIncompleteThenComplete(t);
      } else if (inRit && !this.guidedMode) {
         Toast.makeText(this, "Order itu sudah tidak ada di antrean — lanjut ke titik berikutnya.", Toast.LENGTH_LONG).show();
         this.wizardAdvancePending = true;
         this.tryWizardAdvance();
      } else {
         Toast.makeText(this, "Order itu sudah tidak ada di antrean.", Toast.LENGTH_LONG).show();
      }
   }

   // ============================ 📥 Galon Kembali di sekitar rute (PickupNearbyMonitor) ============================

   /** Ekstra "📥 Ambil" dari Intent; null bila bukan dari peringatan galon kembali (atau dibuka ulang dari Recents). */
   @Nullable
   private static Bundle nearbyPickupExtras(@Nullable Intent intent) {
      if (intent == null || (intent.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return null;
      String uuid = intent.getStringExtra(EXTRA_NEARBY_PICKUP_UUID);
      uuid = uuid != null ? uuid.trim() : "";
      long localId = intent.getLongExtra(EXTRA_NEARBY_PICKUP_LOCAL_ID, 0L);
      if (uuid.isEmpty() && localId <= 0L) return null;
      Bundle b = new Bundle();
      b.putString(EXTRA_NEARBY_PICKUP_UUID, uuid);
      b.putLong(EXTRA_NEARBY_PICKUP_LOCAL_ID, localId);
      b.putString(EXTRA_NEARBY_PICKUP_SOURCE, intent.getStringExtra(EXTRA_NEARBY_PICKUP_SOURCE));
      b.putString(EXTRA_NEARBY_PICKUP_EXPECTED, intent.getStringExtra(EXTRA_NEARBY_PICKUP_EXPECTED));
      b.putString(EXTRA_NEARBY_PICKUP_NAME, intent.getStringExtra(EXTRA_NEARBY_PICKUP_NAME));
      b.putBoolean(EXTRA_NEARBY_PICKUP_FROM_NAV, intent.getBooleanExtra(EXTRA_NEARBY_PICKUP_FROM_NAV, false));
      b.putBoolean(EXTRA_NEARBY_PICKUP_CLAIMED, intent.getBooleanExtra(EXTRA_NEARBY_PICKUP_CLAIMED, false));
      return b;
   }

   /**
    * "📥 Ambil" galon kembali (owner 2026-10-31: "sediakan dialog jumlah aktual galon kembali dan selesai, pakai
    * flow selesai pesan lagi / berhenti berlangganan"). Semua jalur berakhir di askPickupOutcome:
    * <ul>
    *   <li>Antrean Saya → gerbang data wajib yang SAMA dengan Selesai biasa (maybeWarnIncompleteThenComplete),
    *       lalu langsung dialog hasil pickup (konfirmasi umum "Tandai Selesai (Pickup)" dilewati);</li>
    *   <li>Pesanan Terbuka → klaim (claimOpenDispatch, tanpa menjalankan rit) → alur Antrean Saya;</li>
    *   <li>perangkat lain → Ambil Alih lewat endpoint klaim yang sama (butuh persetujuan = berhenti di situ) →
    *       tunggu order tersinkron ke Antrean Saya → alur Antrean Saya.</li>
    * </ul>
    */
   private void openPendingNearbyPickup() {
      Bundle b = this.pendingNearbyPickup;
      if (b == null) return;
      this.pendingNearbyPickup = null;
      String uuid = b.getString(EXTRA_NEARBY_PICKUP_UUID, "");
      long localId = b.getLong(EXTRA_NEARBY_PICKUP_LOCAL_ID, 0L);
      String source = b.getString(EXTRA_NEARBY_PICKUP_SOURCE);
      String name = b.getString(EXTRA_NEARBY_PICKUP_NAME);
      boolean fromNav = b.getBoolean(EXTRA_NEARBY_PICKUP_FROM_NAV, false);
      String key = PickupNearbyLogic.keyFor(uuid, localId);
      long now = System.currentTimeMillis();
      if (key.equals(this.lastNearbyKey) && now - this.lastNearbyAt < 5000L) return;   // ketukan ganda
      this.lastNearbyKey = key;
      this.lastNearbyAt = now;
      // Alurnya dimulai = ditindaklanjuti: tak dilaporkan "terlewat", peringatannya ditutup (+ jeda 20 menit).
      PickupNearbyMonitor.markActed(this, key);

      long id = !uuid.isEmpty() ? this.dao.getIdBySyncUuid(uuid) : -1L;
      if (id <= 0L) id = localId;
      Transaction mine = id > 0L ? this.findQueueTrx(id) : null;
      if (mine == null && !uuid.isEmpty()) mine = findQueuedMine(this.dao, uuid);
      if (mine != null) {
         this.startNearbyPickupMine(mine, fromNav);
         return;
      }
      if (b.getBoolean(EXTRA_NEARBY_PICKUP_CLAIMED, false)) {
         this.awaitClaimedPickup(uuid, fromNav);
         return;
      }
      final Transaction open = id > 0L && this.openDispatchAdapter != null ? findById(this.openDispatchAdapter.rawData, id) : null;
      if (open != null) {
         final long openId = open.getId();
         this.claimOpenDispatch(open, false, () -> {
            Transaction row = this.findQueueTrx(openId);
            this.startNearbyPickupMine(row != null ? row : open, fromNav);
         });
         return;
      }
      if (!uuid.isEmpty() && !PickupNearbyLogic.SRC_MINE.equals(source)) {
         // Perangkat lain, atau Pesanan Terbuka yang belum tertarik ke HP ini (tanpa pemilik → expected kosong).
         String expected = PickupNearbyLogic.SRC_OPEN.equals(source) ? "" : b.getString(EXTRA_NEARBY_PICKUP_EXPECTED, "");
         this.claimForNearbyPickup(uuid, expected, fromNav);
         return;
      }
      Toast.makeText(this, "Tugas galon kembali \"" + (name != null && !name.trim().isEmpty() ? name.trim() : "Pelanggan")
            + "\" sudah tidak ada di antrean — mungkin sudah diambil atau selesai.", 1).show();
   }

   /** Order KEMBALI milik HP ini: gerbang data wajib yang sama, lalu langsung dialog hasil pickup (askPickupOutcome). */
   private void startNearbyPickupMine(Transaction t, boolean fromNav) {
      if (t == null) return;
      if (!"KEMBALI".equals(t.getType()) || t.isVisitTask()) {
         this.maybeWarnIncompleteThenComplete(t);   // jaga-jaga: yang diperingatkan hanya galon kembali
         return;
      }
      if (fromNav && this.isRunning() && !this.guidedMode) {
         // Dari pita panel navigasi saat rit berjalan: setelah Selesai, navigasi lanjut ke titik rit
         // berikutnya — alur per titik yang sama dengan tombol "✅ Selesai" panel.
         this.wizardActive = true;
         this.wizardCompleteId = t.getId();
      }
      if (this.tabs != null && this.activeTab != TAB_MINE) {
         TabLayout.Tab mineTab = this.tabs.getTabAt(TAB_MINE);
         if (mineTab != null) this.tabs.selectTab(mineTab);
      }
      this.scrollToOrder(t);
      this.directPickupTrxId = t.getId();
      this.maybeWarnIncompleteThenComplete(t);
   }

   /** Selesai sesudah "Sudah diperbaiki…" (IssueResolveDialog): "📥 Ambil" galon kembali tetap lewat dialog hasil pickup. */
   private void completeAfterResolve(Transaction t, boolean revokeCredit) {
      if (t != null && t.getId() == this.directPickupTrxId && "KEMBALI".equals(t.getType()) && !t.isVisitTask()) {
         this.directPickupTrxId = -1L;
         this.askPickupOutcome(t, revokeCredit);
      } else {
         // Lewat konfirmasi lengkap (terlambat, galon kembali, uang diterima) — bukan langsung selesai.
         this.complete(t, revokeCredit);
      }
   }

   /**
    * "📥 Ambil" untuk order PERANGKAT LAIN (atau Pesanan Terbuka yang belum ada di HP ini): Ambil Alih lewat
    * endpoint klaim yang SAMA dengan kartu Perangkat Lain (penjaga basi expected_device_uuid, popup di luar
    * wilayah, "butuh persetujuan" pemilik antrean = pesan server lalu berhenti), lalu sinkron dan tunggu
    * (cek DB lokal tiap ±1 dtk, maks ±15 dtk) sampai order tampil di Antrean Saya → alur Selesai pickup.
    */
   private void claimForNearbyPickup(String uuid, String expected, boolean fromNav) {
      SyncSettings cfg = this.syncCfg();
      if (!cfg.isEnrolled()) {
         Toast.makeText(this, "Perangkat belum terhubung ke server.", 1).show();
         return;
      }
      if (ClaimRequests.blocks(uuid)) {
         // Sudah minta persetujuan pemilik antrean (≤1 jam lalu) — jangan kirim ulang.
         Toast.makeText(this, ClaimRequests.blockedToast(uuid), 1).show();
         return;
      }
      final ProgressDialog wait = new ProgressDialog(this);
      wait.setMessage("Mengambil alih…");
      wait.setCancelable(false);
      wait.show();
      final Context app = this.getApplicationContext();
      final TransactionDao tdao = this.dao;
      (new Thread(() -> {
         String err = null;
         boolean approval = false;
         try {
            JSONObject body = new JSONObject();
            body.put("transaction_uuid", uuid);
            body.put("expected_device_uuid", expected != null ? expected : "");
            (new SyncApi(cfg)).claimDelivery(body);
         } catch (SyncApi.SyncException se) {
            approval = ClaimRequests.isNeedsApproval(se);
            err = se.serverMessage();
            if (err == null) err = "Gagal mengambil alih (kode " + se.code + ").";
         } catch (Exception e) {
            err = "Gagal mengambil alih — periksa koneksi internet.";
         }
         Transaction got = null;
         if (err == null) {
            // Baris yang sudah ada di HP (order asal HP ini yang dirute ke perangkat lain) → tandai milik sendiri
            // sekarang (cache optimistik, sama dengan klaim Pesanan Terbuka); sisanya menunggu tarikan sinkron.
            long lid = tdao.getIdBySyncUuid(uuid);
            if (lid > 0L) tdao.markClaimedLocally(lid, cfg.getDeviceUuid());
            got = waitQueuedMine(app, tdao, uuid);
         }
         final String errF = err;
         final boolean approvalF = approval;
         final Transaction gotF = got;
         this.runOnUiThread(() -> {
            try {
               wait.dismiss();
            } catch (Throwable ignored) {
            }
            if (this.isFinishing() || this.isDestroyed()) return;
            if (errF != null) {
               if (approvalF) {
                  // Pemilik antrean wajib menyetujui — permintaan sudah terkirim (ClaimRequests mencatatnya).
                  (new AlertDialog.Builder(this)).setTitle("⏳ Menunggu Persetujuan").setMessage(errF)
                        .setPositiveButton("OK", (DialogInterface.OnClickListener) null).show();
                  if (this.otherDevicesAdapter != null) this.otherDevicesAdapter.notifyDataSetChanged();
               } else {
                  Toast.makeText(this, errF, 1).show();
               }
               if (this.activeTab == TAB_OTHER) this.loadOtherDevices();
               return;
            }
            this.openClaimedPickup(gotF, fromNav);
         });
      })).start();
   }

   /** Thread latar: tarik data sampai order {@code uuid} yang sudah diklaim masuk Antrean Saya (maks ±15 dtk); null = belum. */
   @Nullable
   private static Transaction waitQueuedMine(Context app, TransactionDao tdao, String uuid) {
      Transaction got = findQueuedMine(tdao, uuid);
      Thread pull = startPullNow(app);
      long pullAt = System.currentTimeMillis();
      long deadline = pullAt + 15000L;
      while (got == null && System.currentTimeMillis() < deadline) {
         try {
            Thread.sleep(1000L);
         } catch (InterruptedException ie) {
            break;
         }
         got = findQueuedMine(tdao, uuid);
         if (got == null && !pull.isAlive() && System.currentTimeMillis() - pullAt >= 4000L) {
            pull = startPullNow(app);   // tarikan berikutnya — server bisa telat sesaat
            pullAt = System.currentTimeMillis();
         }
      }
      return got;
   }

   private void openClaimedPickup(@Nullable Transaction got, boolean fromNav) {
      this.loadData();
      if (this.activeTab == TAB_OTHER) this.loadOtherDevices();
      if (got == null) {
         Toast.makeText(this, "Diambil alih — selesaikan dari Antrian Saya setelah sinkron.", 1).show();
         return;
      }
      Transaction row = this.findQueueTrx(got.getId());
      this.startNearbyPickupMine(row != null ? row : got, fromNav);
   }

   /** Separuh kedua {@link #claimForNearbyPickup}: server sudah memindahkannya (pop-up Galon Kembali Wajib). */
   private void awaitClaimedPickup(String uuid, boolean fromNav) {
      final ProgressDialog wait = new ProgressDialog(this);
      wait.setMessage("Memuat galon kembali…");
      wait.setCancelable(false);
      wait.show();
      final Context app = this.getApplicationContext();
      final TransactionDao tdao = this.dao;
      (new Thread(() -> {
         final Transaction got = waitQueuedMine(app, tdao, uuid);
         this.runOnUiThread(() -> {
            try {
               wait.dismiss();
            } catch (Throwable ignored) {
            }
            if (!this.isFinishing() && !this.isDestroyed()) this.openClaimedPickup(got, fromNav);
         });
      })).start();
   }

   /** Sinkron SEKARANG di thread sendiri (SyncEngine berkunci global — aman berbarengan dengan poll latar). */
   private static Thread startPullNow(Context app) {
      Thread th = new Thread(() -> {
         try {
            new com.crowja.damiupos.sync.SyncEngine(app).sync();
         } catch (Throwable ignored) {
         }
      });
      th.start();
      return th;
   }

   /** Order KEMBALI {@code uuid} sudah ada di Antrean Saya (bukan Pesanan Terbuka)? Aman di thread latar. */
   @Nullable
   static Transaction findQueuedMine(TransactionDao dao, String uuid) {
      if (uuid == null || uuid.isEmpty()) return null;
      long id = dao.getIdBySyncUuid(uuid);
      if (id <= 0L) return null;
      for (Transaction q : dao.getDeliveryQueue()) {
         if (q.isOpenDispatch() || !"KEMBALI".equals(q.getType())) continue;
         if (q.getId() == id || uuid.equals(dao.getSyncUuidById(q.getId()))) return q;
      }
      return null;
   }

   @Override
   public void onWindowFocusChanged(boolean hasFocus) {
      super.onWindowFocusChanged(hasFocus);
      if (hasFocus) {
         this.tryWizardAdvance();
         this.tryRemoteCompleteNext();
      }
   }

   /** Lanjut hanya saat layar ini benar-benar bebas (tak ada dialog penyelesaian / WA yang menyusul). */
   private void tryWizardAdvance() {
      if (!this.wizardAdvancePending) return;
      this.tick.postDelayed(() -> {
         if (!this.wizardAdvancePending || this.isFinishing() || this.isDestroyed() || !this.hasWindowFocus()) return;
         if (PickupDutyGate.busy()) return;   // dilanjutkan afterPickupDuty
         this.wizardAdvancePending = false;
         this.wizardAdvance();
      }, 900L);
   }

   private void wizardAdvance() {
      if (!this.isRunning() || this.runStops().isEmpty()) {
         this.ritFinishedWizard();
         return;
      }
      if (this.runningGeoStops().isEmpty()) {
         Toast.makeText(this, "Sisa perhentian rit belum punya titik peta — antar manual dari daftar.", Toast.LENGTH_LONG).show();
         return;
      }
      this.startWizardNav();
   }

   /**
    * Rit habis: tarik data TERBARU dulu (prioritas yang dinaikkan di web selama rit berjalan — mis.
    * pelanggan D komplain lalu jadi teratas), baru tawarkan rit berikutnya yang disusun ulang.
    */
   private void ritFinishedWizard() {
      clearWizardSkips(this);
      if (this.guidedMode) return;   // mode terpandu punya alur rit otomatis sendiri
      this.awaitingNextRit = true;
      this.showWizardWait("✅ Rit selesai — memuat prioritas terbaru…");
      SyncScheduler.syncNow(this.getApplicationContext());
      this.tick.postDelayed(() -> {
         if (this.awaitingNextRit) this.offerNextRit();
      }, 15000L);
   }

   private void offerNextRit() {
      if (!this.awaitingNextRit || this.isFinishing() || this.isDestroyed()) return;
      this.awaitingNextRit = false;
      this.dismissWizardWait();
      this.loadData();
      if (this.isRunning()) return;
      // strategyTrips bisa basi (renderStrategy tak mengosongkannya saat antrean habis) → hanya order
      // yang SUNGGUH masih di Antrian Saya; tanpa ini rit terakhir menawarkan order yang baru diantar.
      java.util.Set<Long> alive = new java.util.HashSet<>();
      if (this.adapter != null && this.adapter.data != null) {
         for (Transaction t : this.adapter.data) if (t != null) alive.add(t.getId());
      }
      List<Transaction> stops = new ArrayList<>();
      if (this.strategyTrips != null && !this.strategyTrips.isEmpty()) {
         for (Transaction t : ((DeliveryPlanner.Trip) this.strategyTrips.get(0)).stops) {
            if (t != null && !t.isOpenDispatch() && alive.contains(t.getId())) stops.add(t);
         }
      }
      if (stops.isEmpty()) {
         this.wizardActive = false;
         (new AlertDialog.Builder(this)).setTitle("🎉 Rit Selesai")
               .setMessage("Semua perhentian rit sudah diantar dan tak ada antrean lain untuk rit berikutnya.")
               .setPositiveButton("OK", (DialogInterface.OnClickListener) null).show();
         return;
      }
      (new AlertDialog.Builder(this)).setCancelable(false).setTitle("✅ Rit Selesai — Rit Berikutnya (" + stops.size() + " order)")
            .setView(this.stopsDialogView(null, stops, "Disusun ulang dengan prioritas TERBARU dari web. Muat galonnya, lalu jalankan — navigasi langsung ke titik pertama."))
            .setPositiveButton("▶ Jalankan & Navigasi", (d, w) -> {
               this.navAfterStartAt = System.currentTimeMillis();
               this.doStartRuns(stops);
            })
            .setNegativeButton("Nanti", (d, w) -> {
               this.wizardActive = false;
               this.cancelStart();
            })
            .show();
   }

   /** "⏭ Lewati" di panel navigasi: diingat supaya penyusunan ulang berikutnya menaruhnya di belakang. */
   static void rememberWizardSkip(Context ctx, long id) {
      java.util.Set<Long> s = wizardSkips(ctx);
      s.add(id);
      saveWizardSkips(ctx, s);
   }

   static void forgetWizardSkip(Context ctx, long id) {
      java.util.Set<Long> s = wizardSkips(ctx);
      if (s.remove(id)) saveWizardSkips(ctx, s);
   }

   static void clearWizardSkips(Context ctx) {
      saveWizardSkips(ctx, new java.util.LinkedHashSet<>());
   }

   static java.util.Set<Long> wizardSkips(Context ctx) {
      java.util.Set<Long> out = new java.util.LinkedHashSet<>();
      try {
         String raw = new SettingsDao(DatabaseHelper.getInstance(ctx)).get(KEY_WIZARD_SKIPS, "");
         for (String p : raw.split(",")) if (!p.trim().isEmpty()) out.add(Long.parseLong(p.trim()));
      } catch (Exception ignored) {
      }
      return out;
   }

   private static void saveWizardSkips(Context ctx, java.util.Set<Long> ids) {
      StringBuilder sb = new StringBuilder();
      for (Long id : ids) sb.append(sb.length() > 0 ? "," : "").append(id);
      try {
         new SettingsDao(DatabaseHelper.getInstance(ctx)).set(KEY_WIZARD_SKIPS, sb.toString());
      } catch (Exception ignored) {
      }
   }

   private void showWizardWait(String msg) {
      this.dismissWizardWait();
      try {
         this.wizardWait = new android.app.ProgressDialog(this);
         this.wizardWait.setMessage(msg);
         this.wizardWait.setCancelable(true);
         this.wizardWait.show();
      } catch (Exception ignored) {
      }
   }

   private void dismissWizardWait() {
      try {
         if (this.wizardWait != null && this.wizardWait.isShowing()) this.wizardWait.dismiss();
      } catch (Exception ignored) {
      }
      this.wizardWait = null;
   }

   /**
    * 🧭 Navigasi rit: LANGSUNG membuka Google Maps dengan rute rit berjalan (tanpa dialog konfirmasi
    * lagi) — titik = perhentian rit bertitik peta menurut urutan rit (rencana terkini, termasuk hasil
    * "Urutkan Rute Terpendek"), maks 10 (batas Google Maps), tujuan = titik terakhir. DAMIU POS lalu
    * mengecil jadi jendela melayang (NavigationPipActivity) berisi perhentian aktif. PiP tak bisa
    * dipakai → Maps dibuka langsung seperti dulu + petunjuk sekali.
    */
   private void navigasiRitAktif() {
      List<Transaction> stops = this.runningGeoStops();
      if (stops.isEmpty()) {
         Toast.makeText(this, "Order yang sedang diantar belum punya titik koordinat", Toast.LENGTH_LONG).show();
         return;
      }

      // SEMUA perhentian bertitik dipantau jendela melayang; Maps hanya menerima 10 pertama.
      long[] ritIds = new long[stops.size()];
      for (int i = 0; i < stops.size(); ++i) {
         ritIds[i] = stops.get(i).getId();
      }
      List<Transaction> route = stops;
      if (stops.size() > DeliveryNavLogic.MAX_MAPS_STOPS) {
         route = DeliveryNavLogic.capRoute(stops);
         Toast.makeText(this, "Dibatasi 10 tujuan (batas Google Maps)", Toast.LENGTH_SHORT).show();
      }
      this.openMapsRoute(route, ritIds);
   }

   private void openMapsRoute(List<Transaction> stops, long[] ritIds) {
      String url = buildMapsDirUrl(stops);
      if (url == null) return;
      boolean floating = NavigationPipActivity.launchRit(this, ritIds, url);
      if (!floating && !NavigationPipActivity.startMaps(this, NavigationPipActivity.routeIntent(this, url, false))) {
         return;   // "Tidak ada aplikasi peta" sudah ditampilkan
      }

      Toast.makeText(this, "Rute " + stops.size() + " tujuan dibuka", Toast.LENGTH_SHORT).show();
      if (!floating) NavigationPipActivity.showPipHintOnce(this);
      this.exitSelectionMode();
   }

   /** URL rute Maps (urutan = urutan {@code stops}, maks 10) + dir_action=navigate — lihat DeliveryNavLogic. */
   private static String buildMapsDirUrl(List<Transaction> stops) {
      List<double[]> pts = new ArrayList<>(stops.size());
      for (Transaction t : stops) {
         pts.add(new double[]{effectiveLat(t), effectiveLng(t)});
      }
      return DeliveryNavLogic.buildDirUrl(pts, true);
   }

   /**
    * "🧭 Navigasi" satu order (Preview / FAB panel mode terpandu). Order antrean SENDIRI → jendela
    * melayang berisi ringkasan order itu di atas Maps; selain itu (antrean perangkat lain, atau PiP
    * tak bisa dipakai) → Maps langsung seperti dulu.
    */
   private void navigateToOrder(long trxId, double lat, double lng) {
      if (trxId > 0L && NavigationPipActivity.launchSingle(this, trxId, lat, lng)) return;
      this.openMapsNavigation(lat, lng);
      if (trxId > 0L) NavigationPipActivity.showPipHintOnce(this);
   }

   private static double haversineKm(double lat1, double lng1, double lat2, double lng2) {
      double r = (double)6371.0F;
      double dLat = Math.toRadians(lat2 - lat1);
      double dLng = Math.toRadians(lng2 - lng1);
      double a = Math.sin(dLat / (double)2.0F) * Math.sin(dLat / (double)2.0F) + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLng / (double)2.0F) * Math.sin(dLng / (double)2.0F);
      return r * (double)2.0F * Math.atan2(Math.sqrt(a), Math.sqrt((double)1.0F - a));
   }

   private void showOrderDetail(Transaction t) {
      StringBuilder sb = new StringBuilder();
      if (t.getSourceWa() != null && !t.getSourceWa().trim().isEmpty() && !"null".equals(t.getSourceWa().trim())) {
         sb.append("\ud83d\udcac Diterima via ").append(t.getSourceWa().trim()).append('\n');
      }
      if (t.getCustomerPhone() != null && !t.getCustomerPhone().trim().isEmpty()) {
         sb.append("\ud83d\udcde ").append(t.getCustomerPhone().trim()).append('\n');
      }

      if (t.getCustomerAddress() != null && !t.getCustomerAddress().trim().isEmpty()) {
         sb.append("\ud83d\udccd ").append(t.getCustomerAddress().trim()).append('\n');
      }

      if (t.isResellerDestination()) {
         // Diantar ke rumah RESELLER, bukan afiliasi — alamat 📍 di atas milik afiliasi (pelanggan
         // order ini), jadi tujuan sebenarnya harus terbaca jelas.
         sb.append("🤝 ").append(Transaction.resellerDestLabel(t.getDeliveryDestName())).append('\n');
      } else if (t.getDeliveryDestName() != null && !t.getDeliveryDestName().trim().isEmpty()) {
         sb.append("\ud83d\udccd ").append(PickupLocationLogic.destPrefix(DeliveryPlanner.isPickupOnly(t))).append(t.getDeliveryDestName().trim()).append('\n');
      }

      if (sb.length() > 0) {
         sb.append('\n');
      }

      sb.append("Pesanan:\n");
      List<TransactionItem> items = t.getItems();
      if (items != null && !items.isEmpty()) {
         for(TransactionItem it : items) {
            String nm = it.productName != null && !it.productName.isEmpty() ? it.productName : "Galon";
            sb.append("• ").append(nm).append("  ").append(it.jumlah).append(it.isBottle() ? " botol" : " galon");
            if (it.hargaPerGalon > (double)0.0F) {
               sb.append(" × Rp ").append(formatRupiah(it.hargaPerGalon)).append(" = Rp ").append(formatRupiah(it.getSubtotal()));
            }

            sb.append('\n');
         }
      } else {
         sb.append("• ").append(t.getJumlahGalon()).append(" galon\n");
      }

      sb.append('\n');
      if (t.getOngkir() > (double)0.0F) {
         sb.append("Ongkir: Rp ").append(formatRupiah(t.getOngkir())).append('\n');
      }

      sb.append("Total: Rp ").append(formatRupiah(t.getTotalHarga())).append('\n');
      String pay = t.getPaymentMethodLabel();
      if (pay != null && !pay.isEmpty()) {
         sb.append("Pembayaran: ").append(pay).append('\n');
      }

      // Dipotong saldo cashback/komisi + Sisa dibayar — sama persis dengan yang tampil di popup Tandai Selesai.
      String cashbackLines = this.cashbackSummaryText(t);
      if (!cashbackLines.isEmpty()) {
         sb.append(cashbackLines.startsWith("\n") ? cashbackLines.substring(1) : cashbackLines).append('\n');
      }

      // Hutang lama + tagihan di pintu — sama persis dengan yang tampil di popup Tandai Selesai.
      String debtLines = this.debtSummaryText(t);
      if (!debtLines.isEmpty()) {
         sb.append(debtLines.startsWith("\n") ? debtLines.substring(1) : debtLines).append('\n');
      }

      // 🧺 Leg checkout multi-lokasi: tagih HANYA pesanan lokasi ini (sama dengan popup Tandai Selesai).
      String legHint = checkoutCollectHint(t);
      if (!legHint.isEmpty()) {
         sb.append(legHint).append('\n');
      }

      String placeNote = CompletionNote.forCard(this.completionNoteFor(t, t.getCustomerId() > 0L ? this.customerDao.getById(t.getCustomerId()) : null));
      if (!placeNote.isEmpty()) {
         sb.append('\n').append(placeNote).append('\n');
      }

      String detailNote = displayNote(t.getCatatan());
      if (detailNote != null) {
         sb.append("\nCatatan: ").append(detailNote).append('\n');
      }

      sb.append("\nMasuk antrian: ").append(formatQueued(t.getDeliveryQueuedAt()));
      sb.append("\nMenunggu: ").append(formatDuration(elapsedMillis(t.getDeliveryQueuedAt())));
      int padH = Math.round(20.0F * this.getResources().getDisplayMetrics().density);
      LinearLayout body = new LinearLayout(this);
      body.setOrientation(1);
      body.setPadding(padH, Math.round(8.0F * this.getResources().getDisplayMetrics().density), padH, 0);
      TextView msg = new TextView(this);
      msg.setText(this.debtDetailLink(sb.toString(), t));
      msg.setTextSize(14.0F);
      com.crowja.damiupos.util.NoteLinks.apply(msg);   // link di Catatan bisa diketuk
      if (msg.getText() instanceof android.text.Spanned
            && ((android.text.Spanned) msg.getText()).getSpans(0, msg.length(), android.text.style.ClickableSpan.class).length > 0) {
         msg.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
      }
      body.addView(msg);
      if (t.wasManuallyEdited()) {
         TextView tvEdited = new TextView(this);
         tvEdited.setText("✏️ SUDAH DIUBAH — " + formatQueued(t.getLastManualEditAt()));
         tvEdited.setTextSize(13.0F);
         tvEdited.setTextColor(-1086464);
         tvEdited.setPadding(0, Math.round(8.0F * this.getResources().getDisplayMetrics().density), 0, 0);
         body.addView(tvEdited);
      }

      if (t.hasPendingVoidRequest()) {
         TextView tvVoided = new TextView(this);
         tvVoided.setText("\ud83d\uddd1️ VOID DIAJUKAN — menunggu persetujuan (" + formatQueued(t.getVoidRequestPendingAt()) + ")");
         tvVoided.setTextSize(13.0F);
         tvVoided.setTextColor(-3790808);
         tvVoided.setPadding(0, Math.round(8.0F * this.getResources().getDisplayMetrics().density), 0, 0);
         body.addView(tvVoided);
      }

      if (t.getFailedCount() > 0) {
         TextView tvFailed = new TextView(this);
         tvFailed.setText(t.failedBadge() + " — sudah " + t.getFailedCount() + " hari \"sedang diantar\" tanpa selesai (lihat Jurnal)");
         tvFailed.setTextSize(13.0F);
         tvFailed.setTextColor(Color.parseColor("#B71C1C"));
         tvFailed.setTypeface(null, android.graphics.Typeface.BOLD);
         tvFailed.setPadding(0, Math.round(8.0F * this.getResources().getDisplayMetrics().density), 0, 0);
         body.addView(tvFailed);
      }

      if (t.isComplained()) {
         TextView tvComplained = new TextView(this);
         tvComplained.setText("KOMPLAIN: pelanggan pernah komplain soal order ini via WhatsApp -- ketuk \"Lihat Chat Komplain\" di bawah");
         tvComplained.setTextSize(13.0F);
         tvComplained.setTextColor(-1086464);
         tvComplained.setPadding(0, Math.round(8.0F * this.getResources().getDisplayMetrics().density), 0, 0);
         body.addView(tvComplained);
      }

      TextView jurnal = com.crowja.damiupos.util.OrderJournal.link(this, this.dao.getSyncUuidById(t.getId()));
      if (jurnal != null) body.addView(jurnal);
      ScrollView scroll = new ScrollView(this);
      scroll.addView(body);
      boolean voidPending = t.hasPendingVoidRequest();
      AlertDialog.Builder dialogBuilder = (new AlertDialog.Builder(this)).setTitle("Detail Order — " + safe(t.getCustomerName())).setView(scroll).setPositiveButton("Tutup", (DialogInterface.OnClickListener)null).setNeutralButton("Buka Struk", (d, w) -> {
         Intent r = new Intent(this, ReceiptActivity.class);
         r.putExtra("transaction_id", t.getId());
         this.startActivity(r);
      });
      if (!voidPending) {
         dialogBuilder.setNegativeButton("Alokasi Poin", (d, w) -> AllocationDialog.show(this, t, "delivery"));
      }

      AlertDialog dialog = dialogBuilder.create();
      GridLayout actionsGrid = new GridLayout(this);
      actionsGrid.setColumnCount(2);
      actionsGrid.setPadding(0, Math.round(8.0F * this.getResources().getDisplayMetrics().density), 0, 0);
      Button btnPreview = new Button(this);
      btnPreview.setText("🔍 Preview");
      btnPreview.setAllCaps(false);
      btnPreview.setOnClickListener((v) -> {
         dialog.dismiss();
         this.showQueuePreview(t);
      });
      this.addGridAction(actionsGrid, btnPreview);
      if (voidPending && this.currentUserCanRequestTrxChange()) {
         // Pengajuan yang tak kunjung diputuskan (email terlewat, link kedaluwarsa, auto-accept baru
         // dinyalakan) tak boleh mengunci order: server menggantikan pengajuan lama dengan yang baru.
         Button btnVoidAgain = new Button(this);
         btnVoidAgain.setText("\ud83d\uddd1\ufe0f Ajukan Ulang Void");
         btnVoidAgain.setAllCaps(false);
         btnVoidAgain.setOnClickListener((v) -> {
            dialog.dismiss();
            DeliveryVoidDialog.show(this, t);
         });
         this.addGridAction(actionsGrid, btnVoidAgain);
      }
      if (this.currentUserCanRequestTrxChange() && !voidPending) {
         Button btnUbah = new Button(this);
         btnUbah.setText("✏️ Ubah");
         btnUbah.setAllCaps(false);
         btnUbah.setOnClickListener((v) -> {
            dialog.dismiss();
            this.showUbahMenu(t);
         });
         this.addGridAction(actionsGrid, btnUbah);
      }

      if (!voidPending && "PENDING".equals(t.getDeliveryStatus())) {
         Button btnAlihkan = new Button(this);
         btnAlihkan.setText("\ud83d\udd00 Alihkan");
         btnAlihkan.setAllCaps(false);
         btnAlihkan.setOnClickListener((v) -> {
            dialog.dismiss();
            this.showAlihkanMenu(t);
         });
         this.addGridAction(actionsGrid, btnAlihkan);
      }

      if ("JUAL".equals(t.getType())) {
         Button btnChatPesanan = new Button(this);
         btnChatPesanan.setText("💬 Chat Pesanan");
         btnChatPesanan.setAllCaps(false);
         btnChatPesanan.setOnClickListener((v) -> {
            dialog.dismiss();
            this.openOrderChat(t);
         });
         this.addGridAction(actionsGrid, btnChatPesanan);
      }

      if (t.isComplained()) {
         Button btnChatKomplain = new Button(this);
         btnChatKomplain.setText("Lihat Chat Komplain");
         btnChatKomplain.setAllCaps(false);
         btnChatKomplain.setOnClickListener((v) -> {
            dialog.dismiss();
            this.openChatLog(t);
         });
         this.addGridAction(actionsGrid, btnChatKomplain);
      }

      if (actionsGrid.getChildCount() > 0) {
         body.addView(actionsGrid);
      }

      dialog.show();
   }

   /** Buka viewer log percakapan WA komplain (badge KOMPLAIN) untuk order ini. */
   private void openChatLog(Transaction t) {
      this.openComplaintChatUuid(this.dao.getSyncUuidById(t.getId()), safe(t.getCustomerName()));
   }

   /** Sama dengan openChatLog, untuk kartu dari server (Perangkat Lain, Tertunda) — hanya punya uuid. */
   private void openComplaintChatUuid(String uuid, String customerName) {
      if (uuid == null || uuid.isEmpty()) {
         Toast.makeText(this, "Transaksi ini belum tersinkron ke server", Toast.LENGTH_SHORT).show();
         return;
      }
      Intent i = new Intent(this, ChatLogActivity.class);
      i.putExtra(ChatLogActivity.EXTRA_TRANSACTION_UUID, uuid);
      i.putExtra(ChatLogActivity.EXTRA_CUSTOMER_NAME, customerName);
      this.startActivity(i);
   }

   /** "💬 Chat Pesanan" — chat WA order agen AI (+ balas lewat Bridge) untuk order ini. */
   private void openOrderChat(Transaction t) {
      String uuid = this.dao.getSyncUuidById(t.getId());
      if (uuid == null || uuid.isEmpty()) {
         Toast.makeText(this, "Transaksi ini belum tersinkron ke server", Toast.LENGTH_SHORT).show();
         return;
      }
      this.openOrderChatUuid(uuid, safe(t.getCustomerName()));
   }

   /** Sama dengan openOrderChat, untuk kartu perangkat lain (hanya punya uuid dari JSON server). */
   private void openOrderChatUuid(String uuid, String customerName) {
      if (uuid == null || uuid.isEmpty()) {
         Toast.makeText(this, "Transaksi ini belum tersinkron ke server", Toast.LENGTH_SHORT).show();
         return;
      }
      Intent i = new Intent(this, ChatLogActivity.class);
      i.putExtra(ChatLogActivity.EXTRA_MODE, ChatLogActivity.MODE_ORDER);
      i.putExtra(ChatLogActivity.EXTRA_TRANSACTION_UUID, uuid);
      i.putExtra(ChatLogActivity.EXTRA_CUSTOMER_NAME, customerName);
      this.startActivity(i);
   }

   /** "⏸ Antrean Tertunda" — SEMUA order TERTUNDA se-cabang. Pull transaksi per-perangkat, jadi DB
    *  lokal hanya memegang sebagian (tunda milik HP lain tak pernah tertarik ke sini — dulu layar ini
    *  menampilkan 1 order sementara web 13): saat terhubung, daftar diambil dari server
    *  ({@code GET /api/delivery/tertunda}, himpunan sama dengan web) lalu digabung dengan baris lokal
    *  (aturan di util.TertundaRows); gagal → baris lokal saja + banner luring, tak pernah dikosongkan.
    *  Tiap kartu bisa dibuka detailnya, dijadwalkan ulang, dilanjutkan sekarang, atau (perangkat
    *  delivery) dilanjutkan &amp; diambil ke HP ini. */
   private void showTertundaQueueDialog() {
      if (this.isFinishing() || this.isDestroyed()) return;
      final Dialog dialog = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
      LinearLayout root = new LinearLayout(this);
      root.setOrientation(LinearLayout.VERTICAL);
      root.setBackgroundColor(this.getResources().getColor(color.grey_light));

      LinearLayout header = new LinearLayout(this);
      header.setOrientation(LinearLayout.HORIZONTAL);
      header.setGravity(android.view.Gravity.CENTER_VERTICAL);
      header.setBackgroundColor(ThemeColors.primary(this));
      header.setPadding(this.dp(16f), this.dp(14f), this.dp(4f), this.dp(14f));
      TextView title = new TextView(this);
      title.setText("⏸ Antrean Tertunda");
      title.setTextColor(-1);
      title.setTextSize(16f);
      title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
      title.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
      header.addView(title);
      android.widget.ImageButton btnClose = new android.widget.ImageButton(this);
      btnClose.setImageResource(drawable.ic_arrow_back);
      btnClose.setBackgroundColor(0);
      btnClose.setColorFilter(-1);
      btnClose.setOnClickListener((v) -> dialog.dismiss());
      header.addView(btnClose);
      root.addView(header);

      ScrollView scroll = new ScrollView(this);
      scroll.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1f));
      LinearLayout list = new LinearLayout(this);
      list.setOrientation(LinearLayout.VERTICAL);
      int pad = this.dp(12f);
      list.setPadding(pad, pad, pad, pad);
      scroll.addView(list);
      root.addView(scroll);

      dialog.setContentView(root);
      dialog.show();
      this.reloadTertundaQueue(list, title, dialog);
   }

   /** Sumber daftar Antrean Tertunda yang sedang tampil (menentukan banner). */
   private static final int TERTUNDA_SRC_LOCAL = 0;     // perangkat tak terhubung server: lokal = semuanya
   private static final int TERTUNDA_SRC_LOADING = 1;   // baris lokal dulu, daftar server sedang dimuat
   private static final int TERTUNDA_SRC_SERVER = 2;    // gabungan server (otoritatif) + lokal belum terdorong
   private static final int TERTUNDA_SRC_OFFLINE = 3;   // server gagal → lokal saja

   /** Naik tiap muat ulang Antrean Tertunda — jawaban dari muat ulang yang sudah tersusul (mis. fetch
    *  lambat sebelum aksi) dibuang, supaya daftar lama tak menimpa yang baru. */
   private int tertundaReloadGen = 0;

   /** uuid order Antrean Tertunda yang SUDAH diubah lewat server di sesi Activity ini (aksi 2xx atau
    *  galat basi 404/409/422). Salinan lokalnya basi sampai pull menyusul (async), jadi aksinya tak
    *  boleh lagi lewat DAO lokal — dorongan seluruh baris ber-edited_at=sekarang menang
    *  last-write-wins dan bisa membalikkan order yang baru dilanjutkan jadi TERTUNDA lagi
    *  (TertundaRows.writePath). Hanya diubah di main thread. */
   private final Set<String> tertundaServerTouched = new HashSet<>();
   /** Bagian dari {@link #tertundaServerTouched} yang dinyatakan server SUDAH lepas dari TERTUNDA
    *  (dilanjutkan / tak ada lagi) — disembunyikan dari daftar luring/memuat sampai daftar server
    *  mencantumkannya lagi. Hanya diubah di main thread. */
   private final Set<String> tertundaReleased = new HashSet<>();

   private void reloadTertundaQueue(LinearLayout list, TextView title, Dialog dialog) {
      if (this.isFinishing() || this.isDestroyed() || !dialog.isShowing()) return;   // aksi selesai setelah dialog ditutup
      final int gen = ++this.tertundaReloadGen;
      final SyncSettings cfg = this.syncCfg();
      final boolean enrolled = cfg.isEnrolled();
      // Muat ulang setelah aksi saat daftar server sudah tampil: biarkan daftar itu sampai jawaban
      // server baru tiba (tanpa kedip 13 → 1 → 12 lewat daftar lokal yang hanya sebagian).
      final boolean keepShown = enrolled && Integer.valueOf(TERTUNDA_SRC_SERVER).equals(list.getTag());
      final Set<String> released = new HashSet<>(this.tertundaReleased);   // salinan untuk thread latar
      new Thread(() -> {
         TransactionDao tdao = new TransactionDao(DatabaseHelper.getInstance(this));
         List<TertundaRows.Local<Transaction>> locals = new ArrayList<>();
         for (Transaction t : tdao.getTertundaQueue()) {
            locals.add(new TertundaRows.Local<>(t, t.getSyncUuid(), !t.isSyncPending()));
         }
         // Baris lokal LANGSUNG tampil — tak menunggu jaringan.
         if (!keepShown) {
            List<TertundaRows.Merged<Transaction>> localRows = TertundaRows.merge(null, locals, null, released);
            this.runOnUiThread(() -> this.renderTertundaQueue(list, title, dialog, gen, localRows,
                  enrolled ? TERTUNDA_SRC_LOADING : TERTUNDA_SRC_LOCAL));
         }
         if (!enrolled) return;

         TertundaRows.Result res;
         try {
            res = TertundaRows.parse((new SyncApi(cfg)).deliveryTertunda());
         } catch (Exception e) {
            res = TertundaRows.unavailable();
         }
         final TertundaRows.Result resF = res;
         // Salinan lokal yang belum ikut berstatus TERTUNDA (pull belum tiba) tetap dipasang lewat
         // uuid supaya ketuk kartu membuka detail lokal lengkap. Baris server sendiri TAK PERNAH
         // diberi _id (id di JSON = id server → jalur ber-_id akan mengenai baris lokal lain).
         List<TertundaRows.Merged<Transaction>> merged = TertundaRows.merge(res, locals, (uuid) -> {
            try {
               long id = tdao.getIdBySyncUuid(uuid);
               return id > 0L ? tdao.getById(id) : null;
            } catch (Exception e) {
               return null;
            }
         }, released);
         this.runOnUiThread(() -> {
            // Hanya jawaban TERBARU yang boleh mengoreksi daftar "sudah dilepas" (yang lama bisa
            // diambil sebelum aksi selesai). Order yang dicantumkan lagi = ditunda ulang di tempat lain.
            if (gen == this.tertundaReloadGen) TertundaRows.forgetReleasedListedBy(this.tertundaReleased, resF);
            this.renderTertundaQueue(list, title, dialog, gen, merged,
                  resF.ok ? TERTUNDA_SRC_SERVER : TERTUNDA_SRC_OFFLINE);
         });
      }).start();
   }

   private void renderTertundaQueue(LinearLayout list, TextView title, Dialog dialog, int gen,
         List<TertundaRows.Merged<Transaction>> rows, int source) {
      if (this.isFinishing() || this.isDestroyed() || !dialog.isShowing() || gen != this.tertundaReloadGen) return;
      list.removeAllViews();
      list.setTag(source);
      title.setText("⏸ Antrean Tertunda (" + rows.size() + ")");
      Runnable reload = () -> this.reloadTertundaQueue(list, title, dialog);
      if (source == TERTUNDA_SRC_LOADING) {
         list.addView(this.tertundaBanner("⏳ Memuat pesanan tertunda se-cabang dari server…", false, null));
      } else if (source == TERTUNDA_SRC_OFFLINE) {
         // Daftar lokal hanya SEBAGIAN — katakan terang-terangan supaya tak dikira cuma ini yang tertunda.
         list.addView(this.tertundaBanner("Offline — hanya pesanan di HP ini\nKetuk untuk memuat ulang.", true, reload));
      }

      if (rows.isEmpty()) {
         TextView empty = new TextView(this);
         empty.setText("Tidak ada pesanan tertunda saat ini");
         empty.setTextColor(-7035976);
         empty.setTextSize(14f);
         empty.setGravity(android.view.Gravity.CENTER);
         empty.setPadding(0, this.dp(32f), 0, this.dp(32f));
         list.addView(empty);
         return;
      }

      boolean viewer = this.currentUserIsViewer();
      boolean offline = source == TERTUNDA_SRC_OFFLINE;
      list.addView(this.tertundaTotalsRow(rows));

      // Pilih-banyak: centang per kartu + "Pilih semua" → ▶ Lanjutkan (jatuh tempo hari ini / semua).
      java.util.Set<String> listed = new java.util.HashSet<>();
      for (TertundaRows.Merged<Transaction> m : rows) listed.add(m.uuid());
      this.tertundaSelected.retainAll(listed);
      List<android.widget.CheckBox> boxes = new ArrayList<>();
      Button bulk = new Button(this);
      Runnable paintBulk = () -> {
         int n = this.tertundaSelected.size();
         bulk.setText(n > 0 ? "▶ Lanjutkan (" + n + ")" : "▶ Lanjutkan…");
      };
      if (!viewer) {
         LinearLayout bar = new LinearLayout(this);
         bar.setOrientation(LinearLayout.HORIZONTAL);
         bar.setGravity(android.view.Gravity.CENTER_VERTICAL);
         bar.setPadding(0, 0, 0, this.dp(8f));
         android.widget.CheckBox all = new android.widget.CheckBox(this);
         all.setText("Pilih semua");
         all.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
         all.setChecked(!this.tertundaSelected.isEmpty() && this.tertundaSelected.size() == rows.size());
         all.setOnClickListener((v) -> {
            boolean on = all.isChecked();
            for (android.widget.CheckBox b : boxes) b.setChecked(on);
         });
         bar.addView(all);
         bulk.setAllCaps(false);
         bulk.setOnClickListener((v) -> this.askBulkResumeTertunda(rows, offline, reload));
         bar.addView(bulk);
         list.addView(bar);
         paintBulk.run();
      }
      for (TertundaRows.Merged<Transaction> m : rows) {
         View card = this.buildTertundaRow(m, viewer, offline, reload);
         if (!viewer && card instanceof LinearLayout) {
            android.widget.CheckBox cb = new android.widget.CheckBox(this);
            cb.setText("Pilih");
            cb.setChecked(this.tertundaSelected.contains(m.uuid()));
            cb.setOnCheckedChangeListener((b, on) -> {
               if (on) this.tertundaSelected.add(m.uuid());
               else this.tertundaSelected.remove(m.uuid());
               paintBulk.run();
            });
            boxes.add(cb);
            ((LinearLayout) card).addView(cb, 0);
         }
         list.addView(card);
      }
   }

   /** uuid order Antrean Tertunda yang dicentang (bertahan selama dialog dimuat ulang). */
   private final java.util.Set<String> tertundaSelected = new java.util.LinkedHashSet<>();

   /** Jadwal lanjut order ini jatuh pada HARI INI atau sudah lewat? */
   private static boolean tertundaDueToday(TertundaRows.Merged<Transaction> m) {
      String at = Ts.local(m.server != null ? m.server.resumeAtLocal : (m.local != null ? m.local.getDeliveryTertundaResumeAt() : null));
      if (at.length() < 10) return true;   // tanpa jadwal = siap dilanjutkan
      String today = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new java.util.Date());
      return at.substring(0, 10).compareTo(today) <= 0;
   }

   /** "Rabu, 28 Okt 08:00" — jadwal lanjut order tertunda (kosong bila tak berjadwal). */
   private static String tertundaResumeLabel(TertundaRows.Merged<Transaction> m) {
      String at = Ts.local(m.server != null ? m.server.resumeAtLocal : (m.local != null ? m.local.getDeliveryTertundaResumeAt() : null));
      if (at.length() < 16) return "";
      try {
         java.util.Date d = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).parse(at.substring(0, 16).replace('T', ' '));
         return d == null ? "" : new java.text.SimpleDateFormat("EEEE, d MMM HH:mm", new Locale("id", "ID")).format(d);
      } catch (java.text.ParseException e) {
         return at.substring(0, 16);
      }
   }

   /**
    * ⚠️ Peringatan untuk order yang jadwal lanjutnya BELUM hari ini (mis. pelanggan minta dikirim Rabu)
    * — '' bila semua sudah jatuh tempo. Kasus 26/10/2026: pesanan "kirim Rabu 28/10" ikut dilanjutkan
    * Senin pagi tanpa peringatan apa pun, lalu muncul di antrean (dan berbunyi terlambat) dua hari lebih awal.
    */
   private static String tertundaNotDueWarning(List<TertundaRows.Merged<Transaction>> todo) {
      List<String> names = new ArrayList<>();
      for (TertundaRows.Merged<Transaction> m : todo) {
         if (tertundaDueToday(m)) continue;
         String n = m.server != null ? m.server.name : (m.local != null ? m.local.getCustomerName() : null);
         names.add("• " + (n == null || n.trim().isEmpty() ? "Pelanggan" : n.trim()) + " — " + tertundaResumeLabel(m));
      }
      if (names.isEmpty()) return "";
      StringBuilder sb = new StringBuilder("⚠️ BELUM WAKTUNYA — " + names.size() + " pesanan dijadwalkan hari lain:\n");
      for (int i = 0; i < names.size() && i < 5; i++) sb.append(names.get(i)).append('\n');
      if (names.size() > 5) sb.append("• … dan ").append(names.size() - 5).append(" lainnya\n");
      sb.append("Pelanggan minta dikirim pada tanggal itu. Lanjutkan sekarang HANYA bila pelanggan minta dimajukan.\n\n");
      return sb.toString();
   }

   /** ▶ Lanjutkan massal: yang dicentang (kosong = semua di daftar) → "jatuh tempo hari ini" atau "semua". */
   private void askBulkResumeTertunda(List<TertundaRows.Merged<Transaction>> rows, boolean offline, Runnable reload) {
      List<TertundaRows.Merged<Transaction>> scope = new ArrayList<>();
      for (TertundaRows.Merged<Transaction> m : rows) {
         if (this.tertundaSelected.isEmpty() || this.tertundaSelected.contains(m.uuid())) scope.add(m);
      }
      List<TertundaRows.Merged<Transaction>> due = new ArrayList<>();
      for (TertundaRows.Merged<Transaction> m : scope) if (tertundaDueToday(m)) due.add(m);
      String what = this.tertundaSelected.isEmpty() ? "semua " + scope.size() + " pesanan di daftar" : scope.size() + " pesanan terpilih";
      int notDue = scope.size() - due.size();
      AlertDialog.Builder b = (new AlertDialog.Builder(this)).setTitle("▶ Lanjutkan pesanan tertunda")
            .setMessage("Dari " + what + ":" + "\n\n" + "Pesanan kembali ke antrian aktif sekarang."
                  + (notDue > 0 ? "\n\n⚠️ " + notDue + " pesanan dijadwalkan HARI LAIN — pilih \"Jatuh tempo hari ini\" supaya tidak ikut terkirim lebih awal." : ""))
            .setNegativeButton("Batal", (DialogInterface.OnClickListener) null)
            .setPositiveButton("Semua (" + scope.size() + ")", (d, w) -> {
               if (notDue > 0) this.confirmResumeNotDue(scope, due, offline, reload);
               else this.askBulkResumeMode(scope, offline, reload);
            });
      if (!due.isEmpty()) {
         b.setNeutralButton("Jatuh tempo hari ini (" + due.size() + ")", (d, w) -> this.askBulkResumeMode(due, offline, reload));
      }
      b.show();
   }

   /**
    * "Semua" padahal ada pesanan yang BELUM jatuh tempo hari ini → tampilkan SELURUH daftarnya (nama +
    * jadwal) dan minta dua ketuk sebelum ikut dilanjutkan. Tombol netral = hanya yang jatuh tempo.
    */
   private void confirmResumeNotDue(List<TertundaRows.Merged<Transaction>> scope, List<TertundaRows.Merged<Transaction>> due,
                                    boolean offline, Runnable reload) {
      StringBuilder sb = new StringBuilder();
      int n = 0;
      for (TertundaRows.Merged<Transaction> m : scope) {
         if (tertundaDueToday(m)) continue;
         n++;
         String name = m.server != null ? m.server.name : (m.local != null ? m.local.getCustomerName() : null);
         String label = tertundaResumeLabel(m);
         sb.append(n).append(". ").append(name == null || name.trim().isEmpty() ? "Pelanggan" : name.trim())
               .append(label.isEmpty() ? "" : "\n    🗓️ " + label).append('\n');
      }
      String msg = n + " pesanan ini dijadwalkan HARI LAIN tapi akan IKUT dilanjutkan sekarang:\n\n" + sb
            + "\nLanjutkan HANYA bila pelanggan minta dimajukan.\nKetuk \"Tetap lanjutkan\" dua kali untuk memastikan.";
      AlertDialog.Builder b = (new AlertDialog.Builder(this)).setIcon(17301543)
            .setTitle("⚠️ " + n + " pesanan belum jatuh tempo hari ini").setCancelable(false).setMessage(msg)
            .setPositiveButton("Tetap lanjutkan", (DialogInterface.OnClickListener) null)
            .setNegativeButton("Batal", (DialogInterface.OnClickListener) null);
      if (!due.isEmpty()) {
         b.setNeutralButton("Hanya hari ini (" + due.size() + ")", (d, w) -> this.askBulkResumeMode(due, offline, reload));
      }
      AlertDialog dialog = b.create();
      dialog.setOnShowListener((d) -> {
         Button pos = dialog.getButton(-1);
         int[] clicks = new int[]{0};
         pos.setOnClickListener((v) -> {
            if (++clicks[0] < 2) {
               pos.setText("Ketuk sekali lagi");
            } else {
               dialog.dismiss();
               this.askBulkResumeMode(scope, offline, reload);
            }
         });
      });
      dialog.show();
   }

   /** Cara melanjutkan: sesuai perangkat pemegang (server merutekan) atau 📥 Lanjutkan & Ambil ke HP ini. */
   private void askBulkResumeMode(List<TertundaRows.Merged<Transaction>> todo, boolean offline, Runnable reload) {
      if (todo.isEmpty()) return;
      int claimable = 0;
      for (TertundaRows.Merged<Transaction> m : todo) if (!offline && this.canClaimTertunda(m.server)) claimable++;
      if (claimable == 0) {
         this.confirmBulkResumeTertunda(todo, offline, false, reload);
         return;
      }
      int openable = 0;
      for (TertundaRows.Merged<Transaction> m : todo) {
         if (!offline && m.server != null && !m.server.uuid.isEmpty() && !m.server.openDispatch) openable++;
      }
      final int openableF = openable;
      String[] opts = openable > 0
            ? new String[]{"▶ Lanjutkan sesuai perangkat (" + todo.size() + ")", "📥 Lanjutkan & Ambil ke HP ini (" + claimable + ")",
                  "🎲 Lanjutkan & Jadikan Pesanan Terbuka (" + openable + ")"}
            : new String[]{"▶ Lanjutkan sesuai perangkat (" + todo.size() + ")", "📥 Lanjutkan & Ambil ke HP ini (" + claimable + ")"};
      (new AlertDialog.Builder(this)).setTitle("Lanjutkan " + todo.size() + " pesanan")
            .setItems(opts, (d, which) -> {
               if (which == 2) {
                  this.confirmTertundaTwoTap("🎲 Lanjutkan & Jadikan Terbuka " + openableF + " pesanan?",
                        tertundaNotDueWarning(todo) + openableF + " pesanan dilanjutkan sekarang lalu dilepas jadi PESANAN TERBUKA (perangkat mana pun bisa mengambilnya)." + "\n\nKetuk \"Lanjutkan & Jadikan Terbuka\" dua kali untuk memastikan.",
                        "Lanjutkan & Jadikan Terbuka", "Memproses…", (dialog, pos, neg) -> this.runBulkResumeTertunda(dialog, todo, offline, false, true, reload));
               } else {
                  this.confirmBulkResumeTertunda(todo, offline, which == 1, reload);
               }
            })
            .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).show();
   }

   private void confirmBulkResumeTertunda(List<TertundaRows.Merged<Transaction>> todo, boolean offline, boolean claim, Runnable reload) {
      if (todo.isEmpty()) return;
      if (claim) {
         this.confirmTertundaTwoTap("📥 Lanjutkan & Ambil " + todo.size() + " pesanan?",
               tertundaNotDueWarning(todo) + todo.size() + " pesanan dilanjutkan sekarang lalu dipindahkan ke antrian perangkat ini (yang tak bisa diambil tetap dilanjutkan sesuai perangkatnya).\n\nKetuk \"Lanjutkan & Ambil\" dua kali untuk memastikan.",
               "Lanjutkan & Ambil", "Memindahkan…", (dialog, pos, neg) -> this.runBulkResumeTertunda(dialog, todo, offline, true, reload));
         return;
      }
      this.confirmTertundaTwoTap("▶ Lanjutkan " + todo.size() + " pesanan?",
            tertundaNotDueWarning(todo) + todo.size() + " pesanan tertunda akan langsung kembali ke antrian aktif sekarang." + "\n\n" + "Ketuk \"Lanjutkan\" dua kali untuk memastikan.",
            "Lanjutkan", "Melanjutkan…", (dialog, pos, neg) -> this.runBulkResumeTertunda(dialog, todo, offline, false, reload));
   }

   private void runBulkResumeTertunda(AlertDialog dialog, List<TertundaRows.Merged<Transaction>> todo, boolean offline, boolean claim, Runnable reload) {
      this.runBulkResumeTertunda(dialog, todo, offline, claim, false, reload);
   }

   /** Setelah dilanjutkan: lepas order jadi Pesanan Terbuka. null = berhasil / sudah terbuka, selain itu pesan galat. */
   private String openAfterResume(SyncApi api, String trxUuid, TertundaRows.ResumeOutcome r, String myUuid) {
      if (r == null || r.openDispatch) return null;
      try {
         JSONObject body = new JSONObject();
         body.put("transaction_uuid", trxUuid);
         if (!r.routedUuid.isEmpty() && !r.routedUuid.equals(myUuid)) body.put("from_device_uuid", r.routedUuid);
         api.openDispatch(body);
         return null;
      } catch (SyncApi.SyncException se) {
         String m = se.serverMessage();
         return m != null ? m : "kode " + se.code;
      } catch (Exception e) {
         return "periksa koneksi internet";
      }
   }

   private void runBulkResumeTertunda(AlertDialog dialog, List<TertundaRows.Merged<Transaction>> todo, boolean offline, boolean claim, boolean makeOpen, Runnable reload) {
      SyncSettings cfg = this.syncCfg();
      new Thread(() -> {
         int opened = 0;
         int ok = 0;
         int fail = 0;
         int taken = 0;
         boolean anyLocal = false;
         List<String> touched = new ArrayList<>();
         for (TertundaRows.Merged<Transaction> m : todo) {
            TertundaRows.WritePath path = this.tertundaWritePath(m, offline);
            try {
               if (path == TertundaRows.WritePath.SERVER) {
                  JSONObject body = new JSONObject();
                  body.put("transaction_uuid", m.uuid());
                  SyncApi api = new SyncApi(cfg);
                  TertundaRows.ResumeOutcome res = TertundaRows.parseResume(api.resumeTertunda(body).toString());
                  touched.add(m.uuid());
                  ok++;
                  if (makeOpen && this.openAfterResume(api, m.uuid(), res, cfg.getDeviceUuid()) == null) opened++;
                  if (claim && this.canClaimTertunda(m.server)) {
                     String expected = TertundaRows.claimExpectedAfterResume(res, cfg.getDeviceUuid());
                     try {
                        if (expected != null) {
                           JSONObject cb = new JSONObject();
                           cb.put("transaction_uuid", m.uuid());
                           cb.put("expected_device_uuid", expected);
                           api.claimDelivery(cb);
                        }
                        taken++;
                     } catch (Exception ignored) {
                        // tetap dilanjutkan sesuai perangkatnya
                     }
                  }
               } else if (path != TertundaRows.WritePath.NONE && m.local != null) {
                  (new TransactionDao(DatabaseHelper.getInstance(this))).resumeTertunda(m.local.getId());
                  anyLocal = true;
                  ok++;
               } else {
                  fail++;
               }
            } catch (SyncApi.SyncException se) {
               if (TertundaRows.isStaleCode(se.code)) {   // sudah dilanjutkan di tempat lain
                  touched.add(m.uuid());
                  ok++;
               } else {
                  fail++;
               }
            } catch (Exception e) {
               fail++;
            }
         }
         final int fOk = ok;
         final int fFail = fail;
         final int fTaken = taken;
         final int fOpened = opened;
         final boolean fLocal = anyLocal;
         this.runOnUiThread(() -> {
            if (this.isFinishing() || this.isDestroyed()) return;
            try { dialog.dismiss(); } catch (Exception ignored) {}
            for (String u : touched) this.markTertundaServerTouched(u, true);
            this.tertundaSelected.clear();
            if (fLocal) SyncScheduler.syncNow(this.getApplicationContext());
            this.afterTertundaServerChange();
            this.loadData();
            Toast.makeText(this, "▶ " + fOk + " pesanan dilanjutkan" + (claim ? ", " + fTaken + " diambil ke HP ini" : "") + (makeOpen ? ", " + fOpened + " dijadikan Pesanan Terbuka" : "") + (fFail > 0 ? " · " + fFail + " gagal (coba lagi)" : "") + ".", Toast.LENGTH_LONG).show();
            if (reload != null) reload.run();
         });
      }).start();
   }

   private static JSONObject tertundaJson(TertundaRows.Row s) {
      try {
         return s.json != null && !s.json.isEmpty() ? new JSONObject(s.json) : new JSONObject();
      } catch (Exception e) {
         return new JSONObject();
      }
   }

   /** Baris kapsul produk [label, jenis, qty, warna] satu kartu tertunda — data server bila ada, else lokal. */
   private List<Object[]> tertundaTypedRows(TertundaRows.Merged<Transaction> m) {
      try {
         if (m.server != null) return this.typedRows(tertundaJson(m.server));
         if (m.local != null) return this.typedRows(m.local);
      } catch (Exception ignored) {
      }
      return new ArrayList<>();
   }

   /** Ringkasan di atas daftar: "Total N galon" + total per produk (slug ×qty, warna produk). */
   private View tertundaTotalsRow(List<TertundaRows.Merged<Transaction>> rows) {
      LinkedHashMap<String, int[]> total = new LinkedHashMap<>();
      int galon = 0;
      for (TertundaRows.Merged<Transaction> m : rows) {
         galon += m.server != null ? m.server.galon : (m.local != null ? m.local.getJumlahGalon() : 0);
         for (Object[] r : this.tertundaTypedRows(m)) {
            if ((Integer) r[2] <= 0) continue;
            addTripChip(total, typedKey((String) r[0], (String) r[1]), (Integer) r[2], (Integer) r[3]);
         }
      }
      LinearLayout box = new LinearLayout(this);
      box.setOrientation(LinearLayout.VERTICAL);
      box.setBackgroundColor(-1);
      box.setPadding(this.dp(12f), this.dp(8f), this.dp(12f), this.dp(8f));
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
      lp.bottomMargin = this.dp(10f);
      box.setLayoutParams(lp);
      TextView tv = new TextView(this);
      tv.setText("🧮 Total " + galon + " galon · " + rows.size() + " pesanan");
      tv.setTextSize(15f);
      tv.setTypeface(tv.getTypeface(), android.graphics.Typeface.BOLD);
      box.addView(tv);
      if (!total.isEmpty()) {
         LinearLayout chips = new LinearLayout(this);
         chips.setOrientation(LinearLayout.HORIZONTAL);
         chips.setPadding(0, this.dp(4f), 0, 0);
         for (Map.Entry<String, int[]> e : total.entrySet()) chips.addView(this.makeDetailBadge(e.getKey() + " ×" + e.getValue()[0], e.getValue()[1]));
         android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
         hs.setHorizontalScrollBarEnabled(false);
         hs.addView(chips);
         box.addView(hs);
      }
      return box;
   }

   private TextView tertundaBanner(String text, boolean warn, Runnable onTap) {
      TextView tv = new TextView(this);
      tv.setText(text);
      tv.setTextSize(13f);
      tv.setTextColor(warn ? Color.parseColor("#E65100") : -7035976);
      if (warn) tv.setBackgroundColor(Color.parseColor("#FFF3E0"));
      int p = this.dp(10f);
      tv.setPadding(p, p, p, p);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
      lp.bottomMargin = this.dp(10f);
      tv.setLayoutParams(lp);
      if (onTap != null) tv.setOnClickListener((v) -> onTap.run());
      return tv;
   }

   /** Satu kartu Antrean Tertunda. Data tampil dari server bila ada (otoritatif), else dari baris
    *  lokal. Jalur ber-_id (detail lokal, DAO luring) HANYA lewat {@code m.local} — baris server-saja
    *  memakai uuid. */
   private View buildTertundaRow(TertundaRows.Merged<Transaction> m, boolean viewer, boolean offline, Runnable reload) {
      final TertundaRows.Row s = m.server;
      final Transaction t = m.local;
      LinearLayout card = new LinearLayout(this);
      card.setOrientation(LinearLayout.VERTICAL);
      card.setBackgroundColor(-1);
      int padH = this.dp(14f);
      card.setPadding(padH, this.dp(10f), padH, this.dp(10f));
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
      lp.bottomMargin = this.dp(10f);
      card.setLayoutParams(lp);

      final String custName = s != null ? s.name : safe(t.getCustomerName());
      TextView tvName = new TextView(this);
      tvName.setText(custName);
      tvName.setTextSize(15f);
      tvName.setTypeface(tvName.getTypeface(), android.graphics.Typeface.BOLD);
      card.addView(tvName);

      TextView tvMeta = new TextView(this);
      tvMeta.setText(s != null
            ? s.galon + " galon · Rp " + formatRupiah(s.total) + checkoutLegSuffix(s.checkoutSeq, s.checkoutSize) + receiptSuffix(s.receiptNo) + orderedSuffix(s.orderedAt) + sourceWaSuffix(s.sourceWa)
            : t.getJumlahGalon() + " galon · Rp " + formatRupiah(t.getTotalHarga()) + checkoutLegSuffix(t) + receiptSuffix(t.getReceiptNo()) + orderedSuffix(t) + sourceWaSuffix(t.getSourceWa()));
      tvMeta.setTextSize(13f);
      tvMeta.setTextColor(-10395295);
      card.addView(tvMeta);

      // Kapsul produk per slug (warna produk), sama dengan kartu Antrian Saya.
      List<Object[]> chipRows = this.tertundaTypedRows(m);
      if (!chipRows.isEmpty()) {
         LinearLayout chips = new LinearLayout(this);
         chips.setOrientation(LinearLayout.HORIZONTAL);
         chips.setPadding(0, this.dp(4f), 0, this.dp(2f));
         boolean assumed = s != null ? galonAssumed(strJson(tertundaJson(s), "galon_type_source")) : galonAssumed(t.getGalonTypeSource());
         for (Object[] r : chipRows) chips.addView(this.makeDetailBadge(typedChipText(r, assumed), (Integer) r[3]));
         android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
         hs.setHorizontalScrollBarEnabled(false);
         hs.addView(chips);
         card.addView(hs);
      }

      // 📱 Pemegang order — kartu harus bisa bilang order ini milik HP lain (dulu tak ada sama sekali).
      // Pesanan Terbuka yang dijeda / order web tanpa rute diberi label sendiri, bukan nama HP asal.
      StringBuilder owner = new StringBuilder();
      if (s != null) {
         owner.append(s.ownerLabel());
         if (s.inProgress) owner.append(owner.length() > 0 ? " · " : "").append("🚚 Sedang diantar");
         if (s.voidPending) owner.append(owner.length() > 0 ? " · " : "").append("🗑️ Void diajukan");
      } else if (this.tertundaServerTouched.contains(m.uuid())) {
         // Server sudah mengubahnya di sesi ini (daftar ini fallback luring) — salinan lokal basi.
         owner.append("⏳ Sudah diubah lewat server — menunggu sinkron");
      } else if (t.isSyncPending()) {
         owner.append("⏳ Belum tersinkron ke server");
      }
      if (owner.length() > 0) {
         TextView tvOwner = new TextView(this);
         tvOwner.setText(owner.toString());
         tvOwner.setTextSize(13f);
         tvOwner.setTextColor(-10395295);
         card.addView(tvOwner);
      }

      TextView tvResume = new TextView(this);
      // Ts.local: jadwal tarikan server berbentuk ISO-UTC — formatQueued saja menampilkannya mentah
      // (huruf 'T', selisih 7 jam).
      tvResume.setText("🕒 Lanjut: " + formatTertundaTime(s != null ? s.resumeAtLocal : t.getDeliveryTertundaResumeAt()));
      tvResume.setTextSize(13f);
      tvResume.setTextColor(-3790808);
      LinearLayout.LayoutParams resumeLp = new LinearLayout.LayoutParams(-2, -2);
      resumeLp.topMargin = this.dp(4f);
      tvResume.setLayoutParams(resumeLp);
      card.addView(tvResume);

      String reason = s != null ? s.tertundaReason : t.getDeliveryTertundaReason();
      if (reason != null && !reason.trim().isEmpty() && !"null".equals(reason.trim())) {
         TextView tvReason = new TextView(this);
         tvReason.setText("📝 " + reason.trim());
         tvReason.setTextSize(13f);
         tvReason.setTextColor(-10395295);
         card.addView(tvReason);
      }

      GridLayout actions = new GridLayout(this);
      actions.setColumnCount(2);
      actions.setPadding(0, this.dp(8f), 0, 0);
      if (!viewer) {
         Button btnReschedule = new Button(this);
         btnReschedule.setText("🕒 Jadwalkan Ulang");
         btnReschedule.setAllCaps(false);
         btnReschedule.setOnClickListener((v) -> this.showTertundaReschedulePicker(m, custName, offline, reload));
         this.addGridAction(actions, btnReschedule);
         Button btnResume = new Button(this);
         btnResume.setText("▶ Lanjutkan");
         btnResume.setAllCaps(false);
         btnResume.setOnClickListener((v) -> this.confirmResumeTertunda(m, custName, offline, reload));
         this.addGridAction(actions, btnResume);
         if (this.canClaimTertunda(s)) {
            Button btnClaim = new Button(this);
            btnClaim.setText("📥 Lanjutkan & Ambil");
            btnClaim.setAllCaps(false);
            btnClaim.setOnClickListener((v) -> this.confirmResumeClaimTertunda(s, reload));
            this.addGridAction(actions, btnClaim);
         }
         if (s != null && !s.uuid.isEmpty() && !s.openDispatch && !offline) {
            Button btnOpen = new Button(this);
            btnOpen.setText("🎲 Lanjutkan & Jadikan Terbuka");
            btnOpen.setAllCaps(false);
            btnOpen.setOnClickListener((v) -> this.confirmTertundaTwoTap("🎲 Lanjutkan & Jadikan Terbuka?",
                  "Order \"" + s.name + "\" dilanjutkan sekarang lalu dilepas jadi PESANAN TERBUKA (perangkat mana pun bisa mengambilnya)." + "\n\nKetuk \"Lanjutkan & Jadikan Terbuka\" dua kali untuk memastikan.",
                  "Lanjutkan & Jadikan Terbuka", "Memproses…", (dialog, pos, neg) -> this.runTertundaResumeOpen(dialog, pos, neg, s.uuid, reload)));
            this.addGridAction(actions, btnOpen);
         }
      }
      // 💬 Chat Pesanan & 😠 Chat Komplain — baca chat boleh untuk Viewer juga (server yang menolak kirim).
      boolean chatOk = s != null ? !s.uuid.isEmpty() && s.orderChatAvailable()
            : t.hasChatSession() || ("JUAL".equals(t.getType()) && t.getCustomerId() > 0L);
      if (chatOk) {
         Button btnChat = new Button(this);
         btnChat.setText("💬 Chat Pesanan");
         btnChat.setAllCaps(false);
         btnChat.setOnClickListener((v) -> {
            if (s != null) this.openOrderChatUuid(s.uuid, custName);
            else this.openOrderChat(t);
         });
         this.addGridAction(actions, btnChat);
      }
      if (s != null ? s.complained && !s.uuid.isEmpty() : t.isComplained()) {
         Button btnKomplain = new Button(this);
         btnKomplain.setText("😠 Chat Komplain");
         btnKomplain.setAllCaps(false);
         btnKomplain.setOnClickListener((v) -> {
            if (s != null) this.openComplaintChatUuid(s.uuid, custName);
            else this.openChatLog(t);
         });
         this.addGridAction(actions, btnKomplain);
      }
      if (actions.getChildCount() > 0) card.addView(actions);

      card.setOnClickListener((v) -> {
         if (t != null) {
            this.showOrderDetail(t);
         } else if (s != null) {
            this.showTertundaRemoteDetail(s);
         }
      });
      return card;
   }

   /** Jadwal tertunda bentuk apa pun (lokal tulisan HP / ISO-UTC tarikan server) → teks lokal. */
   private static String formatTertundaTime(String any) {
      String local = Ts.local(any);
      return local.isEmpty() ? "-" : formatQueued(local);
   }

   /** Peran Viewer hanya melihat — aksi Antrean Tertunda disembunyikan. Tanpa login (uid&lt;=0) =
    *  mode satu pengguna (owner) → bukan viewer. */
   private boolean currentUserIsViewer() {
      long uid = (new SettingsDao(DatabaseHelper.getInstance(this))).getCurrentUserId();
      if (uid <= 0L) return false;
      User u = (new UserDao(DatabaseHelper.getInstance(this))).getById(uid);
      return u != null && u.isViewer();
   }

   /** Jalur tulis aksi satu kartu (TertundaRows.writePath): endpoint server ber-prasyarat status
    *  bila terhubung &amp; baris dikenal server — dari daftar server, salinan lokal yang sudah terdorong
    *  (selagi daftar server masih dimuat), atau order yang SUDAH diubah lewat server di sesi ini
    *  (walau daftar yang tampil luring). Luring / baris lokal belum terdorong → DAO lokal lama. */
   private TertundaRows.WritePath tertundaWritePath(TertundaRows.Merged<Transaction> m, boolean offline) {
      String uuid = m.uuid();
      return TertundaRows.writePath(this.syncCfg().isEnrolled(), offline, uuid, m.server != null, m.local != null,
            m.local != null && m.local.isSyncPending(), this.tertundaServerTouched.contains(uuid));
   }

   /** "📥 Lanjutkan &amp; Ambil" — syaratnya di TertundaRows.canClaim. */
   private boolean canClaimTertunda(TertundaRows.Row s) {
      SyncSettings cfg = this.syncCfg();
      return TertundaRows.canClaim(s, cfg.isEnrolled(), cfg.isDeliveryDevice(), cfg.getDeviceUuid());
   }

   /** Catat jawaban server atas satu order (main thread): server sudah mengubahnya → salinan lokal
    *  basi; {@code released} = server menyatakannya sudah lepas dari TERTUNDA. */
   private void markTertundaServerTouched(String uuid, boolean released) {
      if (uuid == null || uuid.isEmpty()) return;
      this.tertundaServerTouched.add(uuid);
      if (released) this.tertundaReleased.add(uuid);
   }

   /** Setelah order keluar dari TERTUNDA lewat server: tarik keadaan baru, segarkan Antrian Saya DAN
    *  Perangkat Lain — order yang dilanjutkan pindah ke salah satunya, dan menutup Dialog tak memicu
    *  onResume (pola takeOverOtherDevices / doPostponeOther / runBulkClaim). */
   private void afterTertundaServerChange() {
      SyncScheduler.syncNow(this.getApplicationContext());
      this.loadData();
      this.loadOtherDevices();
   }

   /** Detail order tertunda yang TIDAK ada di HP ini — dari baris server saja (gaya Detail Order
    *  Perangkat Lain + baris tertunda). Tombolnya hanya yang cukup dengan uuid/JSON: 🔍 Preview,
    *  👤 Detail Pelanggan (pelanggan tersinkron se-cabang), 💬 Chat Pesanan — sengaja tanpa tombol
    *  ber-_id (struk, alokasi, ubah/void). */
   private void showTertundaRemoteDetail(TertundaRows.Row s) {
      JSONObject q;
      String text;
      try {
         q = new JSONObject(s.json);
         q.remove("queued_at");   // umur antrean lama tak bermakna untuk order yang sedang ditunda
         text = this.otherDeviceOrderDetailText(q).trim();
      } catch (Exception e) {
         q = null;
         text = s.galon + " galon · Rp " + formatRupiah(s.total);
      }
      StringBuilder sb = new StringBuilder(text);
      sb.append("\n\n⏸ TERTUNDA");
      if (s.mine || s.openDispatch) sb.append(" · ").append(s.ownerLabel());
      sb.append("\n🕒 Lanjut: ").append(formatTertundaTime(s.resumeAtLocal));
      if (!s.dueAtLocal.isEmpty() && !s.dueAtLocal.equals(s.resumeAtLocal)) {
         sb.append("\n⏰ Kembali ke antrean otomatis: ").append(formatTertundaTime(s.dueAtLocal));
      }
      if (!s.tertundaAtLocal.isEmpty()) sb.append("\n⏸ Ditunda sejak: ").append(formatTertundaTime(s.tertundaAtLocal));
      if (!s.tertundaReason.isEmpty()) sb.append("\n📝 Alasan: ").append(s.tertundaReason);
      if (!s.tertundaPhotoUrl.isEmpty()) sb.append("\n📷 Ada foto alasan (lihat di dashboard)");
      if (!s.note.isEmpty()) sb.append("\n🗒️ Catatan: ").append(s.note);
      if (!s.receiptNo.isEmpty()) sb.append("\n🧾 ").append(s.receiptNo);
      if (!s.paymentMethod.isEmpty()) sb.append("\n💳 ").append(s.paymentMethod);
      if (s.voidPending) sb.append("\n🗑️ Permintaan void sedang diajukan");

      int padH = this.dp(20f);
      LinearLayout body = new LinearLayout(this);
      body.setOrientation(LinearLayout.VERTICAL);
      body.setPadding(padH, this.dp(8f), padH, 0);
      TextView msg = new TextView(this);
      msg.setText(sb.toString());
      msg.setTextSize(14f);
      com.crowja.damiupos.util.NoteLinks.apply(msg);   // link di Catatan bisa diketuk
      body.addView(msg);
      TextView jurnal = com.crowja.damiupos.util.OrderJournal.link(this, s.uuid);
      if (jurnal != null) body.addView(jurnal);
      ScrollView scroll = new ScrollView(this);
      scroll.addView(body);
      AlertDialog dialog = (new AlertDialog.Builder(this)).setTitle("Detail Order — " + s.name)
            .setView(scroll)
            .setPositiveButton("Tutup", (DialogInterface.OnClickListener) null)
            .create();

      GridLayout actionsGrid = new GridLayout(this);
      actionsGrid.setColumnCount(2);
      actionsGrid.setPadding(0, this.dp(8f), 0, 0);
      final JSONObject qF = q;
      if (qF != null) {
         // Preview Perangkat Lain: koordinat dari baris ini bila peta tak memuatnya (kebanyakan
         // order tertunda memang tak ada di peta — hanya Pesanan Terbuka yang dijeda).
         Button btnPreview = new Button(this);
         btnPreview.setText("🔍 Preview");
         btnPreview.setAllCaps(false);
         btnPreview.setOnClickListener((v) -> {
            dialog.dismiss();
            this.showOtherDevicePreview(qF);
         });
         this.addGridAction(actionsGrid, btnPreview);
         if (!s.customerUuid.isEmpty()) {
            Button btnCustomer = new Button(this);
            btnCustomer.setText("👤 Detail Pelanggan");
            btnCustomer.setAllCaps(false);
            btnCustomer.setOnClickListener((v) -> {
               dialog.dismiss();
               this.openOtherDeviceCustomerDetail(qF);
            });
            this.addGridAction(actionsGrid, btnCustomer);
         }
      }
      if (!s.uuid.isEmpty() && s.orderChatAvailable()) {
         Button btnChat = new Button(this);
         btnChat.setText("💬 Chat Pesanan");
         btnChat.setAllCaps(false);
         btnChat.setOnClickListener((v) -> {
            dialog.dismiss();
            this.openOrderChatUuid(s.uuid, s.name);
         });
         this.addGridAction(actionsGrid, btnChat);
      }
      if (s.complained && !s.uuid.isEmpty()) {
         Button btnKomplain = new Button(this);
         btnKomplain.setText("😠 Chat Komplain");
         btnKomplain.setAllCaps(false);
         btnKomplain.setOnClickListener((v) -> {
            dialog.dismiss();
            this.openComplaintChatUuid(s.uuid, s.name);
         });
         this.addGridAction(actionsGrid, btnKomplain);
      }
      if (actionsGrid.getChildCount() > 0) {
         body.addView(actionsGrid);
      }
      dialog.show();
   }

   /** Jadwal ulang order yang SUDAH tertunda. Jalur server → {@code POST
    *  /api/delivery/tertunda/reschedule} (sama dengan web: tanggal transaksi ikut pindah, pelanggan
    *  diberi tahu WA, alasan &amp; foto lama dipertahankan karena kunci reason sengaja tak dikirim).
    *  Jalur lokal (luring / baris lokal belum terdorong) → hanya delivery_tertunda_resume_at,
    *  terdorong lewat sinkron biasa (syncUpdate). Pilihannya di {@link #tertundaWritePath}. */
   private void showTertundaReschedulePicker(TertundaRows.Merged<Transaction> m, String custName, boolean offline, Runnable onDone) {
      Calendar cal = Calendar.getInstance();
      cal.add(5, 1);
      cal.set(11, 8);
      cal.set(12, 0);
      DatePickerDialog datePicker = new DatePickerDialog(this, (dp, year, month, day) -> {
         cal.set(year, month, day);
         (new TimePickerDialog(this, (tp, hour, minute) -> {
            cal.set(11, hour);
            cal.set(12, minute);
            cal.set(13, 0);
            if (cal.getTimeInMillis() <= System.currentTimeMillis()) {
               Toast.makeText(this, "Jadwal lanjut harus di masa depan", Toast.LENGTH_SHORT).show();
               return;
            }

            SimpleDateFormat trxDbFmtLocal = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
            String resumeAt = trxDbFmtLocal.format(cal.getTime());
            TertundaRows.WritePath path = this.tertundaWritePath(m, offline);
            if (path == TertundaRows.WritePath.SERVER) {
               this.doRescheduleTertundaRemote(m.uuid(), custName, resumeAt, onDone);
            } else if (path == TertundaRows.WritePath.LOCAL) {
               (new TransactionDao(DatabaseHelper.getInstance(this))).rescheduleTertunda(m.local.getId(), resumeAt);
               SyncScheduler.syncNow(this.getApplicationContext());
               Toast.makeText(this, "Jadwal lanjut diubah.", Toast.LENGTH_SHORT).show();
               if (onDone != null) onDone.run();
            } else {
               Toast.makeText(this, "Perangkat belum terhubung ke server.", Toast.LENGTH_SHORT).show();
            }
         }, cal.get(11), cal.get(12), true)).show();
      }, cal.get(1), cal.get(2), cal.get(5));
      datePicker.getDatePicker().setMinDate(System.currentTimeMillis() - 1000L);
      datePicker.show();
   }

   private void doRescheduleTertundaRemote(String trxUuid, String custName, String resumeAt, Runnable onDone) {
      SyncSettings cfg = this.syncCfg();
      Toast.makeText(this, "Menjadwalkan ulang…", Toast.LENGTH_SHORT).show();
      (new Thread(() -> {
         String okMsg = null;
         String errMsg = null;
         JSONObject wa = null;
         int errCode = 0;

         try {
            JSONObject body = new JSONObject();
            body.put("transaction_uuid", trxUuid);
            body.put("resume_at", resumeAt);   // tanpa "reason" → server mempertahankan alasan lama
            JSONObject r = (new SyncApi(cfg)).rescheduleTertunda(body);
            okMsg = r.optString("message", "Jadwal lanjut diubah.");
            wa = r.optJSONObject("wa");
         } catch (SyncApi.SyncException se) {
            errCode = se.code;
            errMsg = se.serverMessage();
            if (errMsg == null) {
               errMsg = "Gagal menjadwalkan ulang (kode " + se.code + ").";
            }
         } catch (Exception e) {
            errMsg = "Gagal menjadwalkan ulang — periksa koneksi internet.";
         }

         final String okMsgF = okMsg;
         final String errMsgF = errMsg;
         final JSONObject waF = wa;
         final boolean staleF = TertundaRows.isStaleCode(errCode);
         this.runOnUiThread(() -> {
            if (this.isFinishing() || this.isDestroyed()) return;
            if (okMsgF != null) {
               // Masih TERTUNDA (jadwal baru) — tapi salinan lokal kini basi: jangan lagi lewat DAO.
               this.markTertundaServerTouched(trxUuid, false);
               Toast.makeText(this, okMsgF, 1).show();
               SyncScheduler.syncNow(this.getApplicationContext());
               this.afterPostponeWa(custName, trxUuid, waF, null);
               if (onDone != null) onDone.run();
            } else {
               Toast.makeText(this, errMsgF, 1).show();
               if (staleF) {
                  // Sudah tak tertunda / tak ada lagi di server (dilanjutkan di tempat lain).
                  this.markTertundaServerTouched(trxUuid, true);
                  this.afterTertundaServerChange();
                  if (onDone != null) onDone.run();
               }
            }
         });
      })).start();
   }

   /** "▶ Lanjutkan" — kembalikan order TERTUNDA ke antrian aktif SEKARANG, di luar jadwal lanjut
    *  otomatisnya. Jalur server → {@code POST /api/delivery/tertunda/resume} (efek samping sama dengan
    *  web; tujuan dipilih server — bila perangkat pemegangnya, termasuk HP ini sendiri, belum ada staf
    *  absen, order dibuka sebagai Pesanan Terbuka supaya tak terdampar). Jalur lokal (luring / baris
    *  lokal belum terdorong) → delivery_status → PENDING, terdorong via sinkron biasa. */
   private void confirmResumeTertunda(TertundaRows.Merged<Transaction> m, String custName, boolean offline, Runnable onDone) {
      final TertundaRows.WritePath path = this.tertundaWritePath(m, offline);
      if (path == TertundaRows.WritePath.NONE) {
         Toast.makeText(this, "Perangkat belum terhubung ke server.", Toast.LENGTH_SHORT).show();
         return;
      }
      final boolean viaServer = path == TertundaRows.WritePath.SERVER;
      StringBuilder msg = new StringBuilder();
      if (!tertundaDueToday(m)) {
         msg.append("⚠️ BELUM WAKTUNYA — dijadwalkan ").append(tertundaResumeLabel(m))
               .append(". Lanjutkan sekarang HANYA bila pelanggan minta dimajukan.\n\n");
      }
      msg.append("Order \"").append(custName).append("\" akan langsung kembali ke antrian aktif sekarang.");
      if (viaServer) {
         // Server merutekan SEMUA baris, termasuk milik HP ini — jangan menjanjikan tujuan yang belum pasti.
         msg.append("\n\n").append(TertundaRows.resumeDestinationHint(m.server));
         if (this.canClaimTertunda(m.server)) {
            msg.append("\n\nUntuk mengantarnya sendiri pakai \"📥 Lanjutkan & Ambil\".");
         }
      } else {
         msg.append("\n\nLuring — perubahan dikirim ke server saat sinkron berikutnya.");
      }
      msg.append("\n\nKetuk \"Lanjutkan\" dua kali untuk memastikan.");
      this.confirmTertundaTwoTap("▶ Lanjutkan Pesanan Ini?", msg.toString(), "Lanjutkan", "Melanjutkan…", (dialog, pos, neg) -> {
         if (viaServer) {
            final String trxUuid = m.uuid();
            this.runTertundaResume(dialog, pos, neg, trxUuid, onDone);
         } else {
            (new TransactionDao(DatabaseHelper.getInstance(this))).resumeTertunda(m.local.getId());
            SyncScheduler.syncNow(this.getApplicationContext());
            this.loadData();
            Toast.makeText(this, "Order dikembalikan ke antrian aktif.", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
            if (onDone != null) onDone.run();
         }
      });
   }

   /** "📥 Lanjutkan &amp; Ambil" — lanjutkan SEKARANG lalu pindahkan ke antrean perangkat INI, dalam DUA
    *  langkah: {@code POST /api/delivery/tertunda/resume} (semantik &amp; efek samping web: struk email
    *  yang ditahan, agregat pelanggan, notifikasi, perutean bila pemegang kosong) LALU klaim biasa
    *  {@code POST /api/delivery/claim} atas order yang kini PENDING. BUKAN claim resume=true sekali jalan
    *  (DeliveryMapActivity.doClaim): jalur server itu melewatkan semua efek samping tadi — struk email
    *  order itu (atau gabungan checkout bila ini leg terakhir) tak pernah terkirim — dan bila klaimnya
    *  gagal, order tertinggal dilanjutkan TANPA perutean. */
   private void confirmResumeClaimTertunda(TertundaRows.Row s, Runnable onDone) {
      String owner = s.openDispatch ? "🎲 Pesanan Terbuka" : s.mine ? "HP ini"
            : (s.deviceGroupLabel.isEmpty() ? "perangkat lain" : "\"" + s.deviceGroupLabel + "\"");
      StringBuilder msg = new StringBuilder();
      msg.append("Order \"").append(s.name).append("\" sedang DITUNDA (pemegang: ").append(owner)
            .append("). Lanjutkan sekarang lalu pindahkan ke antrian perangkat ini.\n\n");
      if (!s.items.isEmpty()) {
         msg.append("Penjualan: ").append(s.items).append('\n');
      }
      msg.append("Total: Rp ").append(formatRupiah(s.total)).append("\n\n");
      msg.append("Ketuk \"Lanjutkan & Ambil\" dua kali untuk memastikan.");
      this.confirmTertundaTwoTap("📥 Lanjutkan & Ambil?", msg.toString(), "Lanjutkan & Ambil", "Memindahkan…",
            (dialog, pos, neg) -> this.runTertundaResumeClaim(dialog, pos, neg, s.uuid, onDone));
   }

   /** Aksi yang dijalankan setelah konfirmasi dua ketuk; wajib menutup dialog ATAU mengaktifkan
    *  ulang tombolnya. */
   private interface TertundaConfirmed {
      void run(AlertDialog dialog, Button pos, Button neg);
   }

   /** Konfirmasi dua ketuk (pola Ambil Alih / DeliveryMapActivity.confirmClaim). */
   private void confirmTertundaTwoTap(String title, String msg, String posLabel, String busyLabel, TertundaConfirmed action) {
      AlertDialog dialog = (new AlertDialog.Builder(this)).setIcon(17301543).setTitle(title).setCancelable(false).setMessage(msg).setPositiveButton(posLabel, (DialogInterface.OnClickListener)null).setNegativeButton("Batal", (DialogInterface.OnClickListener)null).create();
      dialog.setOnShowListener((d) -> {
         Button pos = dialog.getButton(-1);
         int[] clicks = new int[]{0};
         pos.setOnClickListener((v) -> {
            if (++clicks[0] < 2) {
               pos.setText("Ketuk sekali lagi");
            } else {
               pos.setEnabled(false);
               pos.setText(busyLabel);
               dialog.setCancelable(false);
               Button neg = dialog.getButton(-2);
               if (neg != null) {
                  neg.setEnabled(false);
               }

               action.run(dialog, pos, neg);
            }
         });
      });
      dialog.show();
   }

   /** Kembalikan tombol dialog konfirmasi supaya bisa dicoba lagi (galat yang layak diulang). */
   private static void rearmTertundaConfirm(AlertDialog dialog, Button pos, Button neg, String posLabel) {
      pos.setEnabled(true);
      pos.setText(posLabel);
      dialog.setCancelable(true);
      if (neg != null) {
         neg.setEnabled(true);
      }
   }

   /** "▶ Lanjutkan" lewat server. 2xx / 404 / 422 → order sudah tak tertunda (dilanjutkan di sini atau
    *  di tempat lain): tutup, catat, segarkan. Galat lain → bisa dicoba lagi. */
   private void runTertundaResume(AlertDialog dialog, Button pos, Button neg, String trxUuid, Runnable onDone) {
      SyncSettings cfg = this.syncCfg();
      (new Thread(() -> {
         String okMsg = null;
         String errMsg = null;
         int errCode = 0;

         try {
            JSONObject body = new JSONObject();
            body.put("transaction_uuid", trxUuid);
            String m = TertundaRows.parseResume((new SyncApi(cfg)).resumeTertunda(body).toString()).message;
            okMsg = m.isEmpty() ? "Order dikembalikan ke antrian aktif." : m;
         } catch (SyncApi.SyncException se) {
            errCode = se.code;
            errMsg = se.serverMessage();
            if (errMsg == null) {
               errMsg = "Gagal melanjutkan (kode " + se.code + ").";
            }
         } catch (Exception e) {
            errMsg = "Gagal melanjutkan — periksa koneksi internet.";
         }

         final String okMsgF = okMsg;
         final String errMsgF = errMsg;
         final boolean staleF = TertundaRows.isStaleCode(errCode);
         this.runOnUiThread(() -> {
            if (this.isFinishing() || this.isDestroyed()) return;
            if (okMsgF != null || staleF) {
               Toast.makeText(this, okMsgF != null ? okMsgF : errMsgF, 1).show();
               dialog.dismiss();
               this.markTertundaServerTouched(trxUuid, true);
               this.afterTertundaServerChange();
               if (onDone != null) onDone.run();
            } else {
               Toast.makeText(this, errMsgF, 1).show();
               rearmTertundaConfirm(dialog, pos, neg, "Lanjutkan");
            }
         });
      })).start();
   }

   /** "📥 Lanjutkan &amp; Ambil" dua langkah (lihat {@link #confirmResumeClaimTertunda}). Langkah 2 hanya
    *  setelah langkah 1 berhasil; expected_device_uuid = tujuan yang DILAPORKAN resume
    *  (TertundaRows.claimExpectedAfterResume — dilewati bila order sudah kembali ke antrean HP ini).
    *  Klaim gagal → order TETAP sudah dilanjutkan (dengan perutean server); dilaporkan apa adanya,
    *  tanpa coba-ulang (resume kedua pasti 422). */
   private void runTertundaResumeClaim(AlertDialog dialog, Button pos, Button neg, String trxUuid, Runnable onDone) {
      SyncSettings cfg = this.syncCfg();
      (new Thread(() -> {
         SyncApi api = new SyncApi(cfg);
         TertundaRows.ResumeOutcome resumed = null;
         String resumeErr = null;
         int resumeCode = 0;
         try {
            JSONObject body = new JSONObject();
            body.put("transaction_uuid", trxUuid);
            resumed = TertundaRows.parseResume(api.resumeTertunda(body).toString());
         } catch (SyncApi.SyncException se) {
            resumeCode = se.code;
            resumeErr = se.serverMessage();
            if (resumeErr == null) {
               resumeErr = "Gagal melanjutkan (kode " + se.code + ").";
            }
         } catch (Exception e) {
            resumeErr = "Gagal melanjutkan — periksa koneksi internet.";
         }

         boolean claimed = false;
         boolean alreadyHere = false;
         boolean claimAwaiting = false;
         String claimErr = null;
         if (resumed != null) {
            String expected = TertundaRows.claimExpectedAfterResume(resumed, cfg.getDeviceUuid());
            if (expected == null) {
               alreadyHere = true;
            } else {
               try {
                  JSONObject body = new JSONObject();
                  body.put("transaction_uuid", trxUuid);
                  body.put("expected_device_uuid", expected);
                  api.claimDelivery(body);
                  claimed = true;
               } catch (SyncApi.SyncException se) {
                  claimAwaiting = ClaimRequests.isNeedsApproval(se);
                  claimErr = se.serverMessage();
                  if (claimErr == null) {
                     claimErr = "kode " + se.code;
                  }
               } catch (Exception e) {
                  claimErr = "periksa koneksi internet";
               }
            }
         }

         final TertundaRows.ResumeOutcome resumedF = resumed;
         final String resumeErrF = resumeErr;
         final boolean resumeStaleF = TertundaRows.isStaleCode(resumeCode);
         final boolean claimedF = claimed;
         final boolean alreadyHereF = alreadyHere;
         final String claimErrF = claimErr;
         final boolean claimAwaitingF = claimAwaiting;
         this.runOnUiThread(() -> {
            if (this.isFinishing() || this.isDestroyed()) return;
            if (resumedF == null) {
               Toast.makeText(this, resumeErrF, 1).show();
               if (resumeStaleF) {
                  // Sudah tak tertunda / tak ada (dilanjutkan di tempat lain) — tutup & segarkan.
                  dialog.dismiss();
                  this.markTertundaServerTouched(trxUuid, true);
                  this.afterTertundaServerChange();
                  if (onDone != null) onDone.run();
               } else {
                  rearmTertundaConfirm(dialog, pos, neg, "Lanjutkan & Ambil");
               }
               return;
            }
            String msg;
            if (claimedF) {
               msg = "Order dilanjutkan & diambil ke perangkat ini.";
            } else if (alreadyHereF) {
               msg = "Order dilanjutkan — sudah di antrian perangkat ini.";
            } else if (claimAwaitingF) {
               // Pemilik antrean wajib menyetujui pengambilalihan — bukan gagal.
               msg = (resumedF.message.isEmpty() ? "Order sudah dilanjutkan." : resumedF.message)
                     + "\n" + claimErrF;
            } else {
               msg = (resumedF.message.isEmpty() ? "Order sudah dilanjutkan." : resumedF.message)
                     + "\nTetapi gagal diambil ke perangkat ini: " + claimErrF;
            }
            Toast.makeText(this, msg, 1).show();
            dialog.dismiss();
            this.markTertundaServerTouched(trxUuid, true);
            this.afterTertundaServerChange();
            if (onDone != null) onDone.run();
         });
      })).start();
   }

   private void runTertundaResumeOpen(AlertDialog dialog, Button pos, Button neg, String trxUuid, Runnable onDone) {
      SyncSettings cfg = this.syncCfg();
      (new Thread(() -> {
         SyncApi api = new SyncApi(cfg);
         TertundaRows.ResumeOutcome resumed = null;
         String err = null;
         boolean stale = false;
         try {
            JSONObject body = new JSONObject();
            body.put("transaction_uuid", trxUuid);
            resumed = TertundaRows.parseResume(api.resumeTertunda(body).toString());
         } catch (SyncApi.SyncException se) {
            stale = TertundaRows.isStaleCode(se.code);
            err = se.serverMessage() != null ? se.serverMessage() : "Gagal melanjutkan (kode " + se.code + ").";
         } catch (Exception e) {
            err = "Gagal melanjutkan — periksa koneksi internet.";
         }
         String openErr = resumed != null ? this.openAfterResume(api, trxUuid, resumed, cfg.getDeviceUuid()) : null;
         final TertundaRows.ResumeOutcome resumedF = resumed;
         final String errF = err;
         final boolean staleF = stale;
         final String openErrF = openErr;
         this.runOnUiThread(() -> {
            if (this.isFinishing() || this.isDestroyed()) return;
            if (resumedF == null) {
               Toast.makeText(this, errF, 1).show();
               if (staleF) {
                  dialog.dismiss();
                  this.markTertundaServerTouched(trxUuid, true);
                  this.afterTertundaServerChange();
                  if (onDone != null) onDone.run();
               } else {
                  rearmTertundaConfirm(dialog, pos, neg, "Lanjutkan & Jadikan Terbuka");
               }
               return;
            }
            Toast.makeText(this, openErrF == null ? "Order dilanjutkan & dijadikan Pesanan Terbuka."
                  : "Order dilanjutkan, tetapi gagal dijadikan terbuka: " + openErrF, 1).show();
            dialog.dismiss();
            this.markTertundaServerTouched(trxUuid, true);
            this.afterTertundaServerChange();
            if (onDone != null) onDone.run();
         });
      })).start();
   }

   private void showUbahMenu(Transaction t) {
      List<String> labels = new ArrayList();
      List<Runnable> actions = new ArrayList();
      if ("JUAL".equals(t.getType())) {
         labels.add("✏️ Ubah Pesanan (persetujuan)");
         actions.add((Runnable)() -> DeliveryEditDialog.show(this, t));
         labels.add("\ud83d\udcb3 Ubah Metode Pembayaran");
         actions.add((Runnable)() -> this.showEditPaymentMethod(t));
         // Hanya tampil bila pelanggan punya >1 lokasi tersimpan — pelanggan satu-lokasi tak ada
         // yang bisa dipilih (cermin gerbang kartu "Kirim ke" di Transaksi Baru).
         Customer custForDest = t.getCustomerId() > 0L ? this.customerDao.getById(t.getCustomerId()) : null;
         if (custForDest != null && custForDest.getLocations() != null && custForDest.getLocations().size() > 1) {
            labels.add("\ud83d\udccd Ubah Lokasi Pengiriman (persetujuan)");
            actions.add((Runnable)() -> DeliveryDestDialog.show(this, t, custForDest));
         }
      }

      labels.add("\ud83d\uddd1️ Void Pesanan Ini (persetujuan)");
      actions.add((Runnable)() -> DeliveryVoidDialog.show(this, t));
      (new AlertDialog.Builder(this)).setTitle("Ubah — " + safe(t.getCustomerName())).setItems((CharSequence[])labels.toArray(new String[0]), (d, which) -> ((Runnable)actions.get(which)).run()).setNegativeButton("Batal", (DialogInterface.OnClickListener)null).show();
   }

   private void showAlihkanMenu(Transaction t) {
      String[] labels = new String[]{"\ud83d\udce4 Kirim ke Perangkat Lain", "\ud83d\udd13 Lepas (Pesanan Terbuka)", "\ud83d\udd52 Jadwalkan Ulang"};
      (new AlertDialog.Builder(this)).setTitle("Alihkan — " + safe(t.getCustomerName())).setItems(labels, (d, which) -> {
         if (which == 0) {
            this.showRouteDevicePicker(t);
         } else if (which == 1) {
            this.confirmOpenDispatch(t);
         } else {
            this.showPostponeSchedulePicker(t);
         }

      }).setNegativeButton("Batal", (DialogInterface.OnClickListener)null).show();
   }

   private static final String[] RESCHEDULE_REASON_PRESETS = new String[]{"Permintaan konsumen", "Pesanan overload", "Cuaca buruk", "Kecelakaan", "Kendaraan bermasalah", "Lainnya (jelaskan)"};
   private static final int REQ_POSTPONE_PHOTO = 7406;
   private static final int REQ_POSTPONE_CAMERA_PERM = 7407;

   /** Alasan "Kendaraan bermasalah" WAJIB berfoto — bukti untuk pelanggan (ikut WA) & dashboard. */
   static boolean needsVehiclePhoto(String reason) {
      return reason != null && reason.toLowerCase(Locale.ROOT).contains("kendaraan bermasalah");
   }

   /**
    * Baris "📷 Ambil Foto Kendaraan" di dialog Jadwalkan Ulang — muncul hanya saat alasannya
    * "Kendaraan bermasalah" (diketik atau lewat tombol preset). Foto dikompres ~1280px lalu dikirim
    * bersama permintaan tunda; server melampirkannya ke WA pemberitahuan pelanggan.
    */
   private View buildPostponePhotoRow(EditText reason) {
      this.postponePhotoPath = null;
      View row = this.buildCameraPhotoRow("📷 Ambil Foto Kendaraan (wajib)",
            "Foto akan dikirim ke pelanggan bersama pemberitahuan jadwal ulang.");
      row.setVisibility(View.GONE);
      reason.addTextChangedListener(new TextWatcher() {
         public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
         public void onTextChanged(CharSequence s, int a, int b, int c) {}
         public void afterTextChanged(Editable s) {
            row.setVisibility(needsVehiclePhoto(s.toString()) ? View.VISIBLE : View.GONE);
         }
      });
      return row;
   }

   private View buildCameraPhotoRow(String buttonText, String statusText) {
      LinearLayout row = new LinearLayout(this);
      row.setOrientation(LinearLayout.VERTICAL);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
      lp.topMargin = this.dp(8.0F);
      row.setLayoutParams(lp);

      com.google.android.material.button.MaterialButton btn = new com.google.android.material.button.MaterialButton(this);
      btn.setText(buttonText);
      btn.setAllCaps(false);
      btn.setOnClickListener((v) -> this.launchPostponeCamera());
      row.addView(btn);

      android.widget.ImageView thumb = new android.widget.ImageView(this);
      LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, this.dp(140.0F));
      tlp.topMargin = this.dp(6.0F);
      thumb.setLayoutParams(tlp);
      thumb.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
      thumb.setVisibility(View.GONE);
      row.addView(thumb);

      TextView status = new TextView(this);
      status.setTextSize(12.0F);
      status.setText(statusText);
      row.addView(status);

      this.postponePhotoThumb = thumb;
      this.postponePhotoStatus = status;
      return row;
   }

   private void launchPostponeCamera() {
      if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
         ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, REQ_POSTPONE_CAMERA_PERM);
         return;
      }
      Intent intent = CameraIntents.preferBackCamera(new Intent("android.media.action.IMAGE_CAPTURE"));
      if (intent.resolveActivity(this.getPackageManager()) == null) {
         Toast.makeText(this, "Tidak ada aplikasi kamera.", 0).show();
         return;
      }
      File photoFile;
      try {
         String ts = (new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)).format(new Date());
         photoFile = File.createTempFile("TUNDA_" + ts, ".jpg", this.getExternalFilesDir(Environment.DIRECTORY_PICTURES));
      } catch (IOException e) {
         Toast.makeText(this, "Gagal membuat file foto: " + e.getMessage(), 0).show();
         return;
      }
      this.pendingPostponeCameraPath = photoFile.getAbsolutePath();
      Uri uri = FileProvider.getUriForFile(this, this.getApplicationContext().getPackageName() + ".fileprovider", photoFile);
      intent.putExtra("output", uri);
      this.startActivityForResult(intent, REQ_POSTPONE_PHOTO);
   }

   /** Hasil kamera foto jadwal ulang → kompres, simpan path, tampilkan pratinjau di dialog. */
   private void onPostponePhotoResult(int resultCode) {
      String raw = this.pendingPostponeCameraPath;
      this.pendingPostponeCameraPath = null;
      if (resultCode != -1 || raw == null || !(new File(raw)).exists() || (new File(raw)).length() == 0L) {
         if (raw != null) (new File(raw)).delete();
         return;
      }
      File out = new File(raw.replace(".jpg", "_c.jpg"));
      String path = com.crowja.damiupos.util.BitmapUtils.compressForUpload(raw, out, 1280, 80) ? out.getAbsolutePath() : raw;
      if (!path.equals(raw)) (new File(raw)).delete();
      this.postponePhotoPath = path;
      if (this.postponePhotoThumb != null) {
         this.postponePhotoThumb.setImageBitmap(com.crowja.damiupos.util.BitmapUtils.decodeSampled(path, 600, 600));
         this.postponePhotoThumb.setVisibility(View.VISIBLE);
      }
      if (this.postponePhotoStatus != null) {
         this.postponePhotoStatus.setText("✓ Foto terlampir — ketuk tombol di atas untuk mengulang.");
      }
   }

   /** Lampirkan foto (JPEG) ke body tunda sebagai base64. Gagal baca → tunda tetap jalan tanpa foto. */
   private static void putPostponePhoto(JSONObject body, String photoPath) {
      if (photoPath == null) return;
      try {
         byte[] bytes = java.nio.file.Files.readAllBytes(new File(photoPath).toPath());
         body.put("photo_base64", android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP));
      } catch (Exception ignored) {
      }
   }

   /**
    * Tindak lanjut WA setelah tunda berhasil. Server mencoba mengirim lewat FREZ WA Bridge dan
    * melaporkan hasilnya ({@code wa.status}). Bila pelanggan TIDAK sampai diberi tahu (Bridge menolak,
    * belum tersambung, jeda antar-pesan, atau auto-kirim nonaktif) → HP mencoba sekali lagi lewat
    * WA Bridge ({@link com.crowja.damiupos.wa.WaBridgeSend}, urutan prioritas akun umum), dan baru
    * bila itu pun gagal HP mengirim sendiri: WhatsApp
    * dibuka langsung ke chat pelanggan dengan teks yang SAMA (+ foto bila ada). Pola sama dengan WA
    * Cash Bon — pengiriman foto tetap ditekan kurir (klik-otomatis di pratinjau media tak aman).
    * {@code wa == null} = server lama, tak ada tindak lanjut (perilaku sebelumnya).
    */
   private void afterPostponeWa(String custName, String trxUuid, JSONObject wa, String photoPath) {
      if (wa == null) return;
      String status = wa.optString("status", "");
      if ("sent".equals(status) || "queued".equals(status)) {
         Toast.makeText(this, "📨 Pelanggan diberi tahu lewat WA.", 0).show();
         return;
      }
      String text = strJson(wa, "text");
      String phone = strJson(wa, "phone");
      if (text.isEmpty() || !WaShare.hasUsablePhone(phone)) {
         Toast.makeText(this, "⚠️ Nomor pelanggan tidak ada atau tidak valid — pemberitahuan WA tidak terkirim.", Toast.LENGTH_LONG).show();
         return;
      }
      String why = "rejected".equals(status) ? "Bridge WA menolak pesan ini"
            : ("deferred".equals(status) ? "Bridge WA sedang jeda antar pesan"
            : ("disabled".equals(status) ? "Kirim otomatis WA jadwal ulang nonaktif"
            : "Bridge WA belum tersambung"));
      // Coba lagi lewat WA Bridge dengan urutan prioritas akun umum (2 arah → akun perangkat →
      // akun pengirim cabang → cadangan) sebelum jatuh ke WhatsApp HP ini.
      com.crowja.damiupos.wa.WaBridgeSend.sendOrFallback(this,
            com.crowja.damiupos.wa.WaBridgeSend.Msg.to(phone, text).type("reschedule").proactive()
                  .transactionUuid(trxUuid).media(photoPath, "image/jpeg", "jadwal-ulang.jpg"),
            null,
            () -> {
               Toast.makeText(this, why + " — kirim pemberitahuan dari WhatsApp HP ini.", 1).show();
               WaShare.sendPhotoWithCaption(this, custName, phone, photoPath, text);
            });
   }

   private void showPostponeSchedulePicker(Transaction t) {
      this.pickResumeSchedule((cal) -> this.confirmPostpone(t, cal));
   }

   private void pickResumeSchedule(java.util.function.Consumer<Calendar> onPicked) {
      Calendar cal = Calendar.getInstance();
      cal.add(5, 1);
      cal.set(11, 8);
      cal.set(12, 0);
      DatePickerDialog datePicker = new DatePickerDialog(this, (dp, year, month, day) -> {
         cal.set(year, month, day);
         (new TimePickerDialog(this, (tp, hour, minute) -> {
            cal.set(11, hour);
            cal.set(12, minute);
            cal.set(13, 0);
            onPicked.accept(cal);
         }, cal.get(11), cal.get(12), true)).show();
      }, cal.get(1), cal.get(2), cal.get(5));
      datePicker.getDatePicker().setMinDate(System.currentTimeMillis() - 1000L);
      datePicker.show();
   }

   // ============================ ❌ Gagal & Jadwalkan Ulang ============================

   static final String FAILED_RESCHEDULE_LABEL = "❌ Gagal & Jadwalkan Ulang";
   private static final int FAILED_TEXT_COLOR = 0xFFB91C1C;   // 6,5:1 di atas putih
   private static final String[] FAILED_REASON_PRESETS = new String[]{"Pelanggan tidak ada di tempat", "Pelanggan tidak bisa dihubungi",
         "Alamat tidak ditemukan", "Permintaan konsumen", "Cuaca buruk", "Kendaraan bermasalah", "Lainnya (jelaskan)"};

   /** Kunjungan bukan pesanan pelanggan; order yang sedang diajukan void sudah punya alurnya sendiri. */
   static boolean canReportFailed(Transaction t) {
      return t != null && !t.isVisitTask() && !t.hasPendingVoidRequest();
   }

   /** Tombol kartu, menu ⋮, panel terpandu: pilih jadwal baru dulu, lalu isi alasan + foto. */
   private void startFailedReschedule(Transaction t) {
      long now = System.currentTimeMillis();
      if (now - this.lastFailTapAt < 1000L) return;   // ketuk ganda tak boleh menumpuk dua pemilih tanggal
      this.lastFailTapAt = now;
      this.pickResumeSchedule((cal) -> {
         if (cal.getTimeInMillis() <= System.currentTimeMillis()) {
            Toast.makeText(this, "Jadwal baru harus setelah waktu sekarang.", Toast.LENGTH_LONG).show();
            this.lastFailTapAt = 0L;
            this.startFailedReschedule(t);
            return;
         }
         boolean kept = this.failKeepTrxId == t.getId();
         this.postponePhotoPath = kept && this.failKeepPhoto != null && (new File(this.failKeepPhoto)).exists() ? this.failKeepPhoto : null;
         this.showFailedRescheduleDialog(t, cal, kept && this.failKeepReason != null ? this.failKeepReason : "");
      });
   }

   /** Panel navigasi "❌ Gagal": sama dengan tombol kartu, lalu navigasi lanjut ke titik berikutnya. */
   private void openPendingFail() {
      long id = this.pendingFailTrxId;
      if (id <= 0L) return;
      this.pendingFailTrxId = -1L;
      Transaction t = this.findQueueTrx(id);
      if (t == null) t = this.findOwnQueueTrxFromDb(id);
      if (t == null || !this.runningIds.contains(id)) {
         Toast.makeText(this, "Order itu sudah tidak ada di rit ini.", Toast.LENGTH_LONG).show();
         return;
      }
      if (!canReportFailed(t)) {
         Toast.makeText(this, "Order ini tidak bisa dilaporkan gagal.", Toast.LENGTH_LONG).show();
         return;
      }
      if (!this.guidedMode) {
         this.wizardActive = true;
         this.wizardFailId = id;
      }
      this.startFailedReschedule(t);
   }

   /** Activity dibunuh saat kamera berjalan: buka lagi dialognya dengan isian & foto yang sudah ada. */
   private void restoreFailDraft() {
      if (!this.failDraftRestore) return;
      this.failDraftRestore = false;
      long id = this.failDraftTrxId;
      Transaction t = this.findOwnQueueTrxFromDb(id);
      // Sedang terkirim oleh activity sebelumnya: hasilnya menyusul lewat consumeFailResult, jangan dibuka dua kali.
      if (t == null || !this.runningIds.contains(id) || FailingStops.contains(id)) {
         this.failDraftTrxId = -1L;
         return;
      }
      Calendar resume = Calendar.getInstance();
      resume.setTimeInMillis(this.failDraftResumeMs);
      this.showFailedRescheduleDialog(t, resume, this.failDraftReason != null ? this.failDraftReason : "");
   }

   private void showFailedRescheduleDialog(Transaction t, Calendar resume, String reasonText) {
      SimpleDateFormat fmt = new SimpleDateFormat("EEEE, d MMM yyyy HH:mm", new Locale("id", "ID"));

      LinearLayout root = new LinearLayout(this);
      root.setOrientation(LinearLayout.VERTICAL);
      int pad = this.dp(16.0F);
      root.setPadding(pad, this.dp(8.0F), pad, this.dp(4.0F));

      TextView hint = new TextView(this);
      hint.setText("Order \"" + safe(t.getCustomerName()) + "\" keluar dari rit ini dan kembali ke antrean pada:\n\n"
            + fmt.format(resume.getTime()) + "\n\nPelanggan otomatis menerima WA berisi jadwal baru, alasan, dan foto ini.");
      hint.setTextSize(13.0F);
      root.addView(hint);

      EditText reason = new EditText(this);
      reason.setHint("Alasan gagal (wajib)…");
      reason.setInputType(147457);
      reason.setMinLines(2);
      reason.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(255)});
      reason.setText(reasonText);
      LinearLayout.LayoutParams reasonLp = new LinearLayout.LayoutParams(-1, -2);
      reasonLp.topMargin = this.dp(10.0F);
      reason.setLayoutParams(reasonLp);
      root.addView(reason);
      root.addView(DeliveryVoidDialog.buildQuickReasonRow(this, reason, FAILED_REASON_PRESETS));
      root.addView(this.buildCameraPhotoRow("📷 Ambil Foto Bukti (wajib)", "Foto ikut dikirim ke pelanggan."));
      if (this.postponePhotoPath != null && this.postponePhotoThumb != null) {
         this.postponePhotoThumb.setImageBitmap(com.crowja.damiupos.util.BitmapUtils.decodeSampled(this.postponePhotoPath, 600, 600));
         this.postponePhotoThumb.setVisibility(View.VISIBLE);
         this.postponePhotoStatus.setText("✓ Foto terlampir — ketuk tombol di atas untuk mengulang.");
      }

      ScrollView scroll = new ScrollView(this);
      scroll.addView(root);
      this.failDraftTrxId = t.getId();
      this.failDraftResumeMs = resume.getTimeInMillis();
      this.failDraftReasonField = reason;

      AlertDialog dialog = (new AlertDialog.Builder(this)).setTitle(FAILED_RESCHEDULE_LABEL).setCancelable(false).setView(scroll)
            .setPositiveButton("Gagal & Jadwalkan", (DialogInterface.OnClickListener) null)
            .setNegativeButton("Batal", (d, w) -> {
               FailingStops.remove(t.getId());
               this.failKeepTrxId = t.getId();
               this.failKeepReason = reason.getText().toString();
               this.failKeepPhoto = this.postponePhotoPath;
               this.clearFailDraft();
            }).create();
      dialog.setOnShowListener((d) -> {
         Button pos = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
         int[] clicks = new int[]{0};
         pos.setOnClickListener((v) -> {
            String why = reason.getText().toString().trim();
            if (why.isEmpty()) {
               Toast.makeText(this, "Alasan gagal wajib diisi.", Toast.LENGTH_LONG).show();
            } else if (this.postponePhotoPath == null) {
               Toast.makeText(this, "Foto bukti wajib — ketuk 📷 Ambil Foto.", Toast.LENGTH_LONG).show();
            } else if (++clicks[0] < 2) {
               pos.setText("Ketuk sekali lagi");
            } else {
               this.doFailedReschedule(dialog, pos, dialog.getButton(AlertDialog.BUTTON_NEGATIVE), t, resume, why, this.postponePhotoPath, clicks);
            }
         });
      });
      dialog.show();
   }

   private void clearFailDraft() {
      this.failDraftTrxId = -1L;
      this.failDraftReasonField = null;
      this.failDraftReason = null;
      this.wizardFailId = -1L;
   }

   private void doFailedReschedule(AlertDialog dialog, Button pos, Button neg, Transaction t, Calendar resume, String reason,
                                   String photoPath, int[] clicks) {
      final long id = t.getId();
      String uuid = this.dao.getSyncUuidById(id);
      if (uuid == null || uuid.isEmpty()) {
         Toast.makeText(this, "Order ini belum tersinkron ke server. Coba lagi sebentar.", Toast.LENGTH_LONG).show();
         return;
      }
      pos.setEnabled(false);
      pos.setText("Mengirim…");
      if (neg != null) neg.setEnabled(false);
      SyncSettings cfg = this.syncCfg();
      String resumeAt = (new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)).format(resume.getTime());
      // Sinkron yang mendarat selagi permintaan berjalan tak boleh membunyikan alarm "order hilang".
      FailingStops.add(id);
      (new Thread(() -> {
         String okMsg = null;
         String errMsg = null;
         JSONObject wa = null;
         boolean refused = false;   // server menjawab tegas; selain itu hasilnya belum tentu (sudah tersimpan?)
         try {
            byte[] bytes = java.nio.file.Files.readAllBytes(new File(photoPath).toPath());
            JSONObject body = new JSONObject();
            body.put("transaction_uuid", uuid);
            body.put("resume_at", resumeAt);
            body.put("reason", reason);
            body.put("photo_base64", android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP));
            JSONObject r = (new SyncApi(cfg)).failDelivery(body);
            okMsg = r.optString("message", "Order dijadwalkan ulang.");
            wa = r.optJSONObject("wa");
            // Ditulis di sini, bukan di utas UI: activity bisa sudah tertutup saat jawaban tiba.
            this.dao.mirrorFailedReschedule(id, resumeAt, reason);
            SettingsDao settings = new SettingsDao(DatabaseHelper.getInstance(this));
            java.util.LinkedHashSet<Long> running = settings.getDeliveryRunningTrxIds();
            if (running.remove(id)) settings.setDeliveryRunningTrxIds(running);
         } catch (java.io.IOException e) {
            errMsg = "Foto tidak terbaca atau koneksi terputus — coba lagi.";
         } catch (SyncApi.SyncException se) {
            refused = se.code >= 400 && se.code < 500;
            errMsg = extractRouteErrorMessage(se.body);
            if (errMsg == null) errMsg = "Gagal menjadwalkan ulang (kode " + se.code + ").";
         } catch (Exception e) {
            errMsg = "Gagal menjadwalkan ulang — periksa koneksi internet.";
         }
         final String fOk = okMsg;
         final String fErr = errMsg;
         final JSONObject fWa = wa;
         final boolean fRefused = refused;
         final android.content.Context app = this.getApplicationContext();
         this.runOnUiThread(() -> {
            if (this.isFinishing() || this.isDestroyed()) {
               if (fOk != null) {
                  sFailResult = new FailResult(id, safe(t.getCustomerName()), uuid, fOk, fWa, photoPath);
               } else {
                  FailingStops.remove(id);
                  Toast.makeText(app, fErr, Toast.LENGTH_LONG).show();
               }
               return;
            }
            if (fOk != null) {
               this.afterFailedReschedule(dialog, id, safe(t.getCustomerName()), uuid, fOk, fWa, photoPath);
            } else {
               if (fRefused) FailingStops.remove(id);
               Toast.makeText(this, fErr, Toast.LENGTH_LONG).show();
               clicks[0] = 0;
               pos.setEnabled(true);
               pos.setText("Gagal & Jadwalkan");
               if (neg != null) neg.setEnabled(true);
            }
         });
      })).start();
   }

   private void consumeFailResult() {
      FailResult r = sFailResult;
      if (r == null) return;
      sFailResult = null;
      this.afterFailedReschedule(null, r.id, r.name, r.uuid, r.message, r.wa, r.photoPath);
   }

   /** Sama dengan akhir alur Selesai: stop keluar dari rit, navigasi per titik lanjut, stop terakhir menutup rit. */
   private void afterFailedReschedule(@Nullable AlertDialog dialog, long id, String name, String uuid, String message, JSONObject wa, String photoPath) {
      boolean fromPanel = id == this.wizardFailId;
      if (dialog != null) dialog.dismiss();
      if (this.failDraftTrxId == id) this.clearFailDraft();
      if (this.failKeepTrxId == id) this.failKeepTrxId = -1L;
      this.runningIds.remove(id);
      this.persistRunning();
      FailingStops.remove(id);
      forgetWizardSkip(this, id);
      Toast.makeText(this, message, Toast.LENGTH_LONG).show();
      SyncScheduler.syncNow(this.getApplicationContext());
      this.loadData();
      this.afterPostponeWa(name, uuid, wa, photoPath);
      if (!this.guidedMode && this.wizardActive && (fromPanel || NavigationPipActivity.isLive())) {
         this.wizardAdvancePending = true;
         this.tryWizardAdvance();
      }
   }

   private void confirmPostpone(Transaction t, Calendar resume) {
      SimpleDateFormat fmt = new SimpleDateFormat("EEEE, d MMM yyyy HH:mm", new Locale("id", "ID"));
      String resumeLabel = fmt.format(resume.getTime());

      LinearLayout root = new LinearLayout(this);
      root.setOrientation(1);
      int pad = this.dp(16.0F);
      root.setPadding(pad, this.dp(8.0F), pad, this.dp(4.0F));

      TextView hint = new TextView(this);
      hint.setText("Order \"" + safe(t.getCustomerName()) + "\" akan keluar dari antrian aktif dan kembali otomatis pada:\n\n" + resumeLabel + "\n\nTanggal transaksinya ikut pindah ke jadwal ini.");
      hint.setTextSize(13.0F);
      root.addView(hint);

      EditText reason = new EditText(this);
      reason.setHint("Alasan menjadwalkan ulang (opsional)…");
      reason.setInputType(147457);
      reason.setMinLines(2);
      LinearLayout.LayoutParams reasonLp = new LinearLayout.LayoutParams(-1, -2);
      reasonLp.topMargin = this.dp(10.0F);
      reason.setLayoutParams(reasonLp);
      root.addView(reason);
      root.addView(DeliveryVoidDialog.buildQuickReasonRow(this, reason, RESCHEDULE_REASON_PRESETS));
      root.addView(this.buildPostponePhotoRow(reason));

      TextView confirmHint = new TextView(this);
      confirmHint.setText("Ketuk \"Jadwalkan\" dua kali untuk memastikan.");
      confirmHint.setTextSize(12.0F);
      LinearLayout.LayoutParams confirmLp = new LinearLayout.LayoutParams(-1, -2);
      confirmLp.topMargin = this.dp(10.0F);
      confirmHint.setLayoutParams(confirmLp);
      root.addView(confirmHint);

      ScrollView scroll = new ScrollView(this);
      scroll.addView(root);

      AlertDialog dialog = (new AlertDialog.Builder(this)).setIcon(17301543).setTitle("Jadwalkan Ulang Order Ini?").setCancelable(false).setView(scroll).setPositiveButton("Jadwalkan", (DialogInterface.OnClickListener)null).setNegativeButton("Batal", (DialogInterface.OnClickListener)null).create();
      dialog.setOnShowListener((d) -> {
         Button pos = dialog.getButton(-1);
         int[] clicks = new int[]{0};
         pos.setOnClickListener((v) -> {
            if (++clicks[0] < 2) {
               pos.setText("Ketuk sekali lagi");
            } else if (needsVehiclePhoto(reason.getText().toString()) && this.postponePhotoPath == null) {
               clicks[0] = 1;
               Toast.makeText(this, "Foto kendaraan wajib untuk alasan \"Kendaraan bermasalah\" — ketuk 📷 Ambil Foto.", 1).show();
            } else {
               pos.setEnabled(false);
               pos.setText("Menjadwalkan…");
               dialog.setCancelable(false);
               Button neg = dialog.getButton(-2);
               if (neg != null) {
                  neg.setEnabled(false);
               }

               this.doPostpone(dialog, pos, neg, t, resume, reason.getText().toString().trim(), this.postponePhotoPath);
            }
         });
      });
      dialog.show();
   }

   /** Jadwalkan Ulang massal dari tab mana pun; items = {uuid server, nama pelanggan}. */
   private void startBulkPostpone(List<String[]> items, String namesText, Runnable onDone) {
      this.pickResumeSchedule((cal) -> this.confirmBulkPostpone(items, namesText, cal, onDone));
   }

   private static String numberedItemNames(List<String[]> items) {
      StringBuilder sb = new StringBuilder();
      for (int i = 0; i < items.size(); i++) sb.append(i > 0 ? "\n" : "").append(i + 1).append(". ").append(items.get(i)[1]);
      return sb.toString();
   }

   /** Dialog Jadwalkan Ulang massal: satu jadwal, alasan (preset), foto kendaraan bila perlu; ketuk dua kali. */
   private void confirmBulkPostpone(List<String[]> picked, String namesText, Calendar resume, Runnable onDone) {
      String resumeLabel = new SimpleDateFormat("EEEE, d MMM yyyy HH:mm", new Locale("id", "ID")).format(resume.getTime());

      LinearLayout root = new LinearLayout(this);
      root.setOrientation(1);
      int pad = this.dp(16.0F);
      root.setPadding(pad, this.dp(8.0F), pad, this.dp(4.0F));

      TextView hint = new TextView(this);
      hint.setText(picked.size() + " order akan keluar dari antrian aktif dan kembali otomatis pada:\n\n" + resumeLabel
            + "\n\nPelanggan diberi tahu lewat WA, bertahap bila akun WA sedang jeda. Order yang sedang diantar dilewati.\n\n"
            + namesText);
      hint.setTextSize(13.0F);
      root.addView(hint);

      EditText reason = new EditText(this);
      reason.setHint("Alasan menjadwalkan ulang (opsional)…");
      reason.setInputType(147457);
      reason.setMinLines(2);
      LinearLayout.LayoutParams reasonLp = new LinearLayout.LayoutParams(-1, -2);
      reasonLp.topMargin = this.dp(10.0F);
      reason.setLayoutParams(reasonLp);
      root.addView(reason);
      root.addView(DeliveryVoidDialog.buildQuickReasonRow(this, reason, RESCHEDULE_REASON_PRESETS));
      root.addView(this.buildPostponePhotoRow(reason));

      ScrollView scroll = new ScrollView(this);
      scroll.addView(root);

      AlertDialog dialog = (new AlertDialog.Builder(this)).setIcon(17301543).setTitle("Jadwalkan Ulang " + picked.size() + " Order?")
            .setCancelable(false).setView(scroll).setPositiveButton("Jadwalkan", (DialogInterface.OnClickListener) null)
            .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).create();
      dialog.setOnShowListener((d) -> {
         Button pos = dialog.getButton(-1);
         int[] clicks = new int[]{0};
         pos.setOnClickListener((v) -> {
            if (++clicks[0] < 2) {
               pos.setText("Ketuk sekali lagi");
            } else if (needsVehiclePhoto(reason.getText().toString()) && this.postponePhotoPath == null) {
               clicks[0] = 1;
               Toast.makeText(this, "Foto kendaraan wajib untuk alasan \"Kendaraan bermasalah\" — ketuk 📷 Ambil Foto.", 1).show();
            } else {
               dialog.dismiss();
               this.runBulkPostpone(picked, resume, reason.getText().toString().trim(), this.postponePhotoPath, onDone);
            }
         });
      });
      dialog.show();
   }

   /** Maks 50 order per panggilan server, jadi pilihan besar dikirim bertahap. */
   private void runBulkPostpone(List<String[]> picked, Calendar resume, String reason, String photoPath, Runnable onDone) {
      SyncSettings cfg = this.syncCfg();
      if (!cfg.isEnrolled()) {
         Toast.makeText(this, "Perangkat belum terhubung ke server.", 1).show();
         return;
      }
      String resumeIso = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(resume.getTime());
      android.app.ProgressDialog wait = new android.app.ProgressDialog(this);
      wait.setMessage("Menjadwalkan ulang " + picked.size() + " order…");
      wait.setCancelable(false);
      wait.show();
      (new Thread(() -> {
         List<String> fails = new ArrayList<>();
         LinkedHashMap<String, String> names = new LinkedHashMap<>();
         for (String[] it : picked) {
            if (it[0] == null || it[0].isEmpty()) fails.add(it[1] + ": belum tersinkron ke server");
            else names.put(it[0], it[1]);
         }
         List<String> uuids = new ArrayList<>(names.keySet());
         int ok = 0, waSent = 0, waQueued = 0, waNoPhone = 0;
         for (int at = 0; at < uuids.size(); at += 50) {
            List<String> part = uuids.subList(at, Math.min(at + 50, uuids.size()));
            try {
               JSONObject body = new JSONObject();
               body.put("transaction_uuids", new JSONArray(part));
               body.put("resume_at", resumeIso);
               if (!reason.isEmpty()) body.put("reason", reason);
               putPostponePhoto(body, photoPath);
               JSONObject r = (new SyncApi(cfg)).postponeDeliveryBulk(body);
               JSONArray done = r.optJSONArray("postponed");
               ok += done != null ? done.length() : 0;
               waSent += r.optInt("wa_sent", 0);
               waQueued += r.optInt("wa_queued", 0);
               JSONArray noPhone = r.optJSONArray("wa_no_phone");
               waNoPhone += noPhone != null ? noPhone.length() : 0;
               JSONArray skipped = r.optJSONArray("skipped");
               for (int i = 0; skipped != null && i < skipped.length(); i++) {
                  JSONObject s = skipped.optJSONObject(i);
                  if (s == null) continue;
                  String why = s.optString("reason", "");
                  fails.add(names.get(s.optString("transaction_uuid", "")) + ": "
                        + ("running".equals(why) ? "sedang diantar" : "sudah tidak di antrean"));
               }
            } catch (Exception e) {
               String m = null;
               if (e instanceof SyncApi.SyncException) m = extractRouteErrorMessage(((SyncApi.SyncException) e).body);
               String why = m != null ? m : "gagal — periksa koneksi";
               for (String u : part) fails.add(names.get(u) + ": " + why);
            }
         }
         final int okF = ok, sentF = waSent, queuedF = waQueued, noPhoneF = waNoPhone;
         this.runOnUiThread(() -> {
            if (this.isFinishing() || this.isDestroyed()) return;
            try { wait.dismiss(); } catch (Exception ignored) {}
            StringBuilder sb = new StringBuilder(okF + " order dijadwalkan ulang.");
            if (okF > 0) {
               sb.append("\n\nWA pelanggan: ").append(sentF).append(" terkirim");
               if (queuedF > 0) sb.append(", ").append(queuedF).append(" diantrekan dan dikirim bertahap");
               if (noPhoneF > 0) sb.append(", ").append(noPhoneF).append(" tanpa nomor");
               sb.append(".");
            }
            if (!fails.isEmpty()) {
               sb.append("\n\nTidak diproses (").append(fails.size()).append("):");
               for (String f : fails) sb.append("\n• ").append(f);
            }
            (new AlertDialog.Builder(this)).setTitle("Jadwalkan Ulang Massal").setMessage(sb.toString())
                  .setPositiveButton("OK", (DialogInterface.OnClickListener) null).show();
            SyncScheduler.syncNow(this.getApplicationContext());
            onDone.run();
         });
      })).start();
   }

   private void doPostpone(AlertDialog dialog, Button pos, Button neg, Transaction t, Calendar resume, String reason, String photoPath) {
      SyncSettings cfg = this.syncCfg();
      String trxUuid = (new TransactionDao(DatabaseHelper.getInstance(this))).getSyncUuidById(t.getId());
      if (trxUuid != null && !trxUuid.isEmpty()) {
         SimpleDateFormat isoFmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
         String resumeIso = isoFmt.format(resume.getTime());
         (new Thread(() -> {
            String okMsg = null;
            String errMsg = null;
            JSONObject wa = null;

            try {
               JSONObject body = new JSONObject();
               body.put("transaction_uuid", trxUuid);
               body.put("resume_at", resumeIso);
               if (reason != null && !reason.isEmpty()) {
                  body.put("reason", reason);
               }
               putPostponePhoto(body, photoPath);
               JSONObject r = (new SyncApi(cfg)).postponeDelivery(body);
               okMsg = r.optString("message", "Order ditunda.");
               wa = r.optJSONObject("wa");
            } catch (SyncApi.SyncException se) {
               errMsg = extractRouteErrorMessage(se.body);
               if (errMsg == null) {
                  errMsg = "Gagal menjadwalkan ulang (kode " + se.code + ").";
               }
            } catch (Exception var12) {
               errMsg = "Gagal menjadwalkan ulang — periksa koneksi internet.";
            }

            final String okMsgF = okMsg;
            final String errMsgF = errMsg;
            final JSONObject waF = wa;
            this.runOnUiThread(() -> {
               if (!this.isFinishing() && !this.isDestroyed()) {
                  if (okMsgF != null) {
                     Toast.makeText(this, okMsgF, 1).show();
                     dialog.dismiss();
                     SyncScheduler.syncNow(this.getApplicationContext());
                     this.afterPostponeWa(safe(t.getCustomerName()), trxUuid, waF, photoPath);
                     this.loadData();
                  } else {
                     Toast.makeText(this, errMsgF, 1).show();
                     pos.setEnabled(true);
                     pos.setText("Jadwalkan");
                     if (neg != null) {
                        neg.setEnabled(true);
                     }

                     dialog.setCancelable(true);
                  }

               }
            });
         })).start();
      } else {
         Toast.makeText(this, "Order ini belum punya identitas server. Coba muat ulang.", 1).show();
         dialog.dismiss();
      }
   }

   private void showPostponeSchedulePickerOther(JSONObject q) {
      Calendar cal = Calendar.getInstance();
      cal.add(5, 1);
      cal.set(11, 8);
      cal.set(12, 0);
      DatePickerDialog datePicker = new DatePickerDialog(this, (dp, year, month, day) -> {
         cal.set(year, month, day);
         (new TimePickerDialog(this, (tp, hour, minute) -> {
            cal.set(11, hour);
            cal.set(12, minute);
            cal.set(13, 0);
            this.confirmPostponeOther(q, cal);
         }, cal.get(11), cal.get(12), true)).show();
      }, cal.get(1), cal.get(2), cal.get(5));
      datePicker.getDatePicker().setMinDate(System.currentTimeMillis() - 1000L);
      datePicker.show();
   }

   private void confirmPostponeOther(JSONObject q, Calendar resume) {
      SimpleDateFormat fmt = new SimpleDateFormat("EEEE, d MMM yyyy HH:mm", new Locale("id", "ID"));
      String resumeLabel = fmt.format(resume.getTime());
      String custName = safe(strJson(q, "name"));

      LinearLayout root = new LinearLayout(this);
      root.setOrientation(1);
      int pad = this.dp(16.0F);
      root.setPadding(pad, this.dp(8.0F), pad, this.dp(4.0F));

      TextView hint = new TextView(this);
      hint.setText("Order \"" + custName + "\" (antrian perangkat lain) akan keluar dari antrian aktif dan kembali otomatis pada:\n\n" + resumeLabel + "\n\nTanggal transaksinya ikut pindah ke jadwal ini.");
      hint.setTextSize(13.0F);
      root.addView(hint);

      EditText reason = new EditText(this);
      reason.setHint("Alasan menjadwalkan ulang (opsional)…");
      reason.setInputType(147457);
      reason.setMinLines(2);
      LinearLayout.LayoutParams reasonLp = new LinearLayout.LayoutParams(-1, -2);
      reasonLp.topMargin = this.dp(10.0F);
      reason.setLayoutParams(reasonLp);
      root.addView(reason);
      root.addView(DeliveryVoidDialog.buildQuickReasonRow(this, reason, RESCHEDULE_REASON_PRESETS));
      root.addView(this.buildPostponePhotoRow(reason));

      TextView confirmHint = new TextView(this);
      confirmHint.setText("Ketuk \"Jadwalkan\" dua kali untuk memastikan.");
      confirmHint.setTextSize(12.0F);
      LinearLayout.LayoutParams confirmLp = new LinearLayout.LayoutParams(-1, -2);
      confirmLp.topMargin = this.dp(10.0F);
      confirmHint.setLayoutParams(confirmLp);
      root.addView(confirmHint);

      ScrollView scroll = new ScrollView(this);
      scroll.addView(root);

      AlertDialog dialog = (new AlertDialog.Builder(this)).setIcon(17301543).setTitle("Jadwalkan Ulang Order Ini?").setCancelable(false).setView(scroll).setPositiveButton("Jadwalkan", (DialogInterface.OnClickListener)null).setNegativeButton("Batal", (DialogInterface.OnClickListener)null).create();
      dialog.setOnShowListener((d) -> {
         Button pos = dialog.getButton(-1);
         int[] clicks = new int[]{0};
         pos.setOnClickListener((v) -> {
            if (++clicks[0] < 2) {
               pos.setText("Ketuk sekali lagi");
            } else if (needsVehiclePhoto(reason.getText().toString()) && this.postponePhotoPath == null) {
               clicks[0] = 1;
               Toast.makeText(this, "Foto kendaraan wajib untuk alasan \"Kendaraan bermasalah\" — ketuk 📷 Ambil Foto.", 1).show();
            } else {
               pos.setEnabled(false);
               pos.setText("Menjadwalkan…");
               dialog.setCancelable(false);
               Button neg = dialog.getButton(-2);
               if (neg != null) {
                  neg.setEnabled(false);
               }

               this.doPostponeOther(dialog, pos, neg, q, resume, reason.getText().toString().trim(), this.postponePhotoPath);
            }
         });
      });
      dialog.show();
   }

   private void doPostponeOther(AlertDialog dialog, Button pos, Button neg, JSONObject q, Calendar resume, String reason, String photoPath) {
      String trxUuid = strJson(q, "uuid");
      if (trxUuid.isEmpty()) {
         Toast.makeText(this, "Order ini belum punya identitas server. Coba muat ulang.", 1).show();
         dialog.dismiss();
      } else {
         SyncSettings cfg = this.syncCfg();
         SimpleDateFormat isoFmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
         String resumeIso = isoFmt.format(resume.getTime());
         (new Thread(() -> {
            String okMsg = null;
            String errMsg = null;
            JSONObject wa = null;

            try {
               JSONObject body = new JSONObject();
               body.put("transaction_uuid", trxUuid);
               body.put("resume_at", resumeIso);
               if (reason != null && !reason.isEmpty()) {
                  body.put("reason", reason);
               }
               putPostponePhoto(body, photoPath);
               JSONObject r = (new SyncApi(cfg)).postponeDelivery(body);
               okMsg = r.optString("message", "Order ditunda.");
               wa = r.optJSONObject("wa");
            } catch (SyncApi.SyncException se) {
               errMsg = extractRouteErrorMessage(se.body);
               if (errMsg == null) {
                  errMsg = "Gagal menjadwalkan ulang (kode " + se.code + ").";
               }
            } catch (Exception var12) {
               errMsg = "Gagal menjadwalkan ulang — periksa koneksi internet.";
            }

            final String okMsgF = okMsg;
            final String errMsgF = errMsg;
            final JSONObject waF = wa;
            this.runOnUiThread(() -> {
               if (!this.isFinishing() && !this.isDestroyed()) {
                  if (okMsgF != null) {
                     Toast.makeText(this, okMsgF, 1).show();
                     dialog.dismiss();
                     SyncScheduler.syncNow(this.getApplicationContext());
                     this.afterPostponeWa(safe(strJson(q, "name")), trxUuid, waF, photoPath);
                     this.loadOtherDevices();
                  } else {
                     Toast.makeText(this, errMsgF, 1).show();
                     pos.setEnabled(true);
                     pos.setText("Jadwalkan");
                     if (neg != null) {
                        neg.setEnabled(true);
                     }

                     dialog.setCancelable(true);
                  }

               }
            });
         })).start();
      }
   }

   private void addGridAction(GridLayout grid, Button btn) {
      int col = grid.getChildCount() % 2;
      int row = grid.getChildCount() / 2;
      GridLayout.LayoutParams lp = new GridLayout.LayoutParams(GridLayout.spec(row, 1), GridLayout.spec(col, 1, 1.0F));
      lp.width = 0;
      lp.height = -2;
      int m = Math.round(2.0F * this.getResources().getDisplayMetrics().density);
      lp.setMargins(m, m, m, m);
      btn.setLayoutParams(lp);
      grid.addView(btn);
   }

   private void showEditPaymentMethod(Transaction t) {
      String[] methods = new String[]{"TUNAI", "QRIS", "TRANSFER"};
      String[] labels = new String[]{"Tunai", "QRIS", "Transfer"};
      int sel = -1;   // HUTANG / belum diisi: jangan pilihkan Tunai — menyimpannya menghapus piutang

      for(int i = 0; i < methods.length; ++i) {
         if (methods[i].equals(t.getPaymentMethod())) {
            sel = i;
            break;
         }
      }

      int[] choice = new int[]{sel};
      (new AlertDialog.Builder(this)).setTitle("Ubah Metode Pembayaran").setSingleChoiceItems(labels, sel, (d, w) -> choice[0] = w).setPositiveButton("Simpan", (d, w) -> {
         if (choice[0] < 0) {
            Toast.makeText(this, "Belum ada metode yang dipilih — tidak ada yang diubah.", 0).show();
            return;
         }
         this.dao.updatePaymentMethod(t.getId(), methods[choice[0]]);
         SyncScheduler.syncNow(this.getApplicationContext());
         Toast.makeText(this, "Metode pembayaran diperbarui", 0).show();
         this.loadData();
      }).setNegativeButton("Batal", (DialogInterface.OnClickListener)null).show();
   }

   private void showRouteDevicePicker(Transaction t) {
      SyncSettings cfg = this.syncCfg();
      if (!cfg.isEnrolled()) {
         Toast.makeText(this, "Perangkat belum terhubung ke server.", 1).show();
      } else {
         String myUuid = cfg.getDeviceUuid();
         List<String[]> others = new ArrayList();

         try {
            JSONArray arr = new JSONArray(cfg.getDeviceRoster());

            for(int i = 0; i < arr.length(); ++i) {
               JSONObject d = arr.optJSONObject(i);
               if (d != null) {
                  String uuid = d.optString("uuid", "");
                  if (!uuid.isEmpty() && !uuid.equals(myUuid)) {
                     others.add(new String[]{uuid, d.optString("name", "Perangkat")});
                  }
               }
            }
         } catch (Exception var9) {
         }

         if (others.isEmpty()) {
            Toast.makeText(this, "Belum ada perangkat delivery lain di roster. Coba sinkron dulu.", 1).show();
         } else {
            String[] names = new String[others.size()];

            for(int i = 0; i < others.size(); ++i) {
               names[i] = ((String[])others.get(i))[1];
            }

            (new AlertDialog.Builder(this)).setTitle("Kirim ke Perangkat Mana?").setItems(names, (dx, which) -> this.confirmRouteDelivery(t, ((String[])others.get(which))[0], ((String[])others.get(which))[1])).setNegativeButton("Batal", (DialogInterface.OnClickListener)null).show();
         }
      }
   }

   private void confirmRouteDelivery(Transaction t, String targetUuid, String targetName) {
      AlertDialog dialog = (new AlertDialog.Builder(this)).setIcon(17301543).setTitle("Kirim Order ke \"" + targetName + "\"?").setCancelable(false).setMessage("Order \"" + safe(t.getCustomerName()) + "\" akan dipindahkan dari antrian perangkat ini ke perangkat \"" + targetName + "\". Kredit galon staf akan mengikuti perangkat tujuan.\n\nKetuk \"Kirim\" dua kali untuk memastikan.").setPositiveButton("Kirim", (DialogInterface.OnClickListener)null).setNegativeButton("Batal", (DialogInterface.OnClickListener)null).create();
      dialog.setOnShowListener((d) -> {
         Button pos = dialog.getButton(-1);
         int[] clicks = new int[]{0};
         pos.setOnClickListener((v) -> {
            if (++clicks[0] < 2) {
               pos.setText("Ketuk sekali lagi");
            } else {
               pos.setEnabled(false);
               pos.setText("Mengirim…");
               dialog.setCancelable(false);
               Button neg = dialog.getButton(-2);
               if (neg != null) {
                  neg.setEnabled(false);
               }

               this.doRouteDelivery(dialog, pos, neg, t, targetUuid, targetName);
            }
         });
      });
      dialog.show();
   }

   private void doRouteDelivery(AlertDialog dialog, Button pos, Button neg, Transaction t, String targetUuid, String targetName) {
      SyncSettings cfg = this.syncCfg();
      String trxUuid = (new TransactionDao(DatabaseHelper.getInstance(this))).getSyncUuidById(t.getId());
      if (trxUuid != null && !trxUuid.isEmpty()) {
         (new Thread(() -> {
            String okMsg = null;
            String errMsg = null;

            try {
               JSONObject body = new JSONObject();
               body.put("transaction_uuid", trxUuid);
               body.put("target_device_uuid", targetUuid);
               JSONObject r = (new SyncApi(cfg)).routeDelivery(body);
               okMsg = r.optString("message", "Order dikirim ke perangkat " + targetName + ".");
            } catch (SyncApi.SyncException se) {
               errMsg = extractRouteErrorMessage(se.body);
               if (errMsg == null) {
                  errMsg = "Gagal mengirim (kode " + se.code + ").";
               }
            } catch (Exception var13) {
               errMsg = "Gagal mengirim — periksa koneksi internet.";
            }

            final String okMsgF = okMsg;
            final String errMsgF = errMsg;
            this.runOnUiThread(() -> {
               if (!this.isFinishing() && !this.isDestroyed()) {
                  if (okMsgF != null) {
                     Toast.makeText(this, okMsgF, 1).show();
                     dialog.dismiss();
                     SyncScheduler.syncNow(this.getApplicationContext());
                     this.loadData();
                  } else {
                     Toast.makeText(this, errMsgF, 1).show();
                     pos.setEnabled(true);
                     pos.setText("Kirim");
                     if (neg != null) {
                        neg.setEnabled(true);
                     }

                     dialog.setCancelable(true);
                  }

               }
            });
         })).start();
      } else {
         Toast.makeText(this, "Order ini belum punya identitas server. Coba muat ulang.", 1).show();
         dialog.dismiss();
      }
   }

   private void confirmOpenDispatch(Transaction t) {
      AlertDialog dialog = (new AlertDialog.Builder(this)).setIcon(17301543).setTitle("Lepas Order Ini?").setCancelable(false).setMessage("Order \"" + safe(t.getCustomerName()) + "\" akan dilepas dari antrian perangkat ini dan menjadi PESANAN TERBUKA — perangkat delivery mana pun di cabang bisa mengklaimnya. Kredit galon staf ikut dilepas, mengikuti perangkat yang nanti mengklaim.\n\nKetuk \"Lepas\" dua kali untuk memastikan.").setPositiveButton("Lepas", (DialogInterface.OnClickListener)null).setNegativeButton("Batal", (DialogInterface.OnClickListener)null).create();
      dialog.setOnShowListener((d) -> {
         Button pos = dialog.getButton(-1);
         int[] clicks = new int[]{0};
         pos.setOnClickListener((v) -> {
            if (++clicks[0] < 2) {
               pos.setText("Ketuk sekali lagi");
            } else {
               pos.setEnabled(false);
               pos.setText("Melepas…");
               dialog.setCancelable(false);
               Button neg = dialog.getButton(-2);
               if (neg != null) {
                  neg.setEnabled(false);
               }

               this.doOpenDispatch(dialog, pos, neg, t);
            }
         });
      });
      dialog.show();
   }

   private void doOpenDispatch(AlertDialog dialog, Button pos, Button neg, Transaction t) {
      SyncSettings cfg = this.syncCfg();
      String trxUuid = (new TransactionDao(DatabaseHelper.getInstance(this))).getSyncUuidById(t.getId());
      if (trxUuid != null && !trxUuid.isEmpty()) {
         (new Thread(() -> {
            String okMsg = null;
            String errMsg = null;

            try {
               JSONObject body = new JSONObject();
               body.put("transaction_uuid", trxUuid);
               JSONObject r = (new SyncApi(cfg)).openDispatch(body);
               okMsg = r.optString("message", "Order dijadikan Pesanan Terbuka.");
            } catch (SyncApi.SyncException se) {
               errMsg = extractRouteErrorMessage(se.body);
               if (errMsg == null) {
                  errMsg = "Gagal melepas (kode " + se.code + ").";
               }
            } catch (Exception var11) {
               errMsg = "Gagal melepas — periksa koneksi internet.";
            }

            final String okMsgF = okMsg;
            final String errMsgF = errMsg;
            this.runOnUiThread(() -> {
               if (!this.isFinishing() && !this.isDestroyed()) {
                  if (okMsgF != null) {
                     Toast.makeText(this, okMsgF, 1).show();
                     dialog.dismiss();
                     SyncScheduler.syncNow(this.getApplicationContext());
                     this.loadData();
                  } else {
                     Toast.makeText(this, errMsgF, 1).show();
                     pos.setEnabled(true);
                     pos.setText("Lepas");
                     if (neg != null) {
                        neg.setEnabled(true);
                     }

                     dialog.setCancelable(true);
                  }

               }
            });
         })).start();
      } else {
         Toast.makeText(this, "Order ini belum punya identitas server. Coba muat ulang.", 1).show();
         dialog.dismiss();
      }
   }

   private boolean currentUserCanRequestTrxChange() {
      long uid = (new SettingsDao(DatabaseHelper.getInstance(this))).getCurrentUserId();
      if (uid <= 0L) {
         return true;
      } else {
         User u = (new UserDao(DatabaseHelper.getInstance(this))).getById(uid);
         return u == null || u.canEditTransactionLimited();
      }
   }

   private static String safe(String s) {
      return s != null && !s.isEmpty() ? s : "Umum";
   }

   private static String strJson(JSONObject o, String key) {
      String v = o.optString(key, "");
      return v != null && !v.equals("null") ? v : "";
   }

   private static String extractRouteErrorMessage(String body) {
      if (body != null && !body.isEmpty()) {
         try {
            return (new JSONObject(body)).optString("message", (String)null);
         } catch (Exception var2) {
            return null;
         }
      } else {
         return null;
      }
   }

   private static String displayNote(String catatan) {
      if (catatan == null) {
         return null;
      } else {
         String c = catatan.trim();
         if (c.isEmpty()) {
            return null;
         } else if (!c.contains("dibuat di Web")) {
            return c;
         } else {
            Matcher m = Pattern.compile("(?:^|\\n)Catatan:\\s*(.+?)\\s*$", 32).matcher(c);
            if (m.find()) {
               String free = m.group(1).replaceAll("\\[[^\\]]*\\]", "").trim();
               return free.isEmpty() ? null : free;
            } else {
               return null;
            }
         }
      }
   }

   private static String formatQueued(String queuedAt) {
      if (queuedAt != null && queuedAt.length() >= 19) {
         // Ts.millis, bukan SDF_PARSE: stempel asal-server berbentuk ISO-UTC ("2026-10-17T07:05:37Z",
         // mis. last_manual_edit_at) — dulu gagal diurai lalu tampil mentah dengan jam UTC.
         long ms = com.crowja.damiupos.util.Ts.millis(queuedAt);
         return ms == Long.MAX_VALUE ? queuedAt.substring(0, 19)
               : (new SimpleDateFormat("dd/MM/yyyy HH:mm:ss", new Locale("id", "ID"))).format(new Date(ms));
      } else {
         return "-";
      }
   }

   private static int dayBucket(String tanggal) {
      if (tanggal != null && !tanggal.trim().isEmpty()) {
         try {
            String s = tanggal.trim();
            boolean utc = s.endsWith("Z");
            String core = utc ? s.substring(0, s.length() - 1) : s;
            int dot = core.indexOf(46);
            if (dot > 0) {
               core = core.substring(0, dot);
            }

            core = core.replace('T', ' ').trim();
            if (core.length() < 10) {
               return 0;
            } else {
               SimpleDateFormat parser = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
               parser.setTimeZone(utc ? TimeZone.getTimeZone("UTC") : TimeZone.getDefault());
               Date d = parser.parse(core.length() >= 19 ? core.substring(0, 19) : core + " 00:00:00");
               if (d == null) {
                  return 0;
               } else {
                  SimpleDateFormat dayFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
                  String orderDay = dayFmt.format(d);
                  String today = dayFmt.format(new Date());
                  return orderDay.compareTo(today) < 0 ? -1 : (orderDay.compareTo(today) > 0 ? 1 : 0);
               }
            }
         } catch (Exception var10) {
            return 0;
         }
      } else {
         return 0;
      }
   }

   private static long elapsedMillis(String queuedAt) {
      // Ts.millis = satu-satunya pengurai yang tahan CAMPURAN bentuk. Kolom delivery_queued_at
      // berisi waktu LOKAL bila HP yang menulisnya, tapi ISO-UTC ("...Z") bila barisnya datang dari
      // server (tab "Perangkat Lain"). SDF_PARSE lama tak menyetel zona waktu, jadi baris asal-server
      // meleset 7 jam dan seluruh kartunya langsung terbaca "sudah tua".
      long t = Ts.millis(queuedAt);
      if (t == Long.MAX_VALUE) {
         return 0L;   // tak terurai -> anggap baru masuk, jangan memicu alarm palsu
      }

      // TIDAK di-clamp ke 0: Pesanan Terjadwal menulis delivery_queued_at di MASA DEPAN (jam buka
      // cabang / jadwal yang diminta pelanggan), jadi selisihnya sengaja NEGATIF — itulah hitung
      // mundurnya. bindElapsedBadge/applyQueueTimerState membaca tanda negatif ini untuk menampilkan
      // badge "terjadwal" (🗓️, biru) alih-alih badge umur antrean biasa.
      return System.currentTimeMillis() - t;
   }

   static String formatDuration(long ms) {
      long s = ms / 1000L;
      long h = s / 3600L;
      long m = s % 3600L / 60L;
      long sec = s % 60L;
      if (h > 0L) {
         return h + " jam " + m + " mnt";
      } else {
         return m > 0L ? m + " mnt " + sec + " dtk" : sec + " dtk";
      }
   }

   private static String formatElapsedBadge(long ms) {
      // Negatif = hitung mundur Pesanan Terjadwal (lihat elapsedMillis) -- nilainya diabsolutkan untuk
      // diformat lalu diberi awalan "-" supaya badge terbaca "-01:30" (masih 1,5 jam lagi), bukan
      // durasi negatif yang membingungkan.
      boolean future = ms < 0L;
      long s = Math.abs(ms) / 1000L;
      long days = s / 86400L;
      String formatted;
      if (days > 0L) {
         long h = s % 86400L / 3600L;
         long m = s % 3600L / 60L;
         formatted = days + " hari " + String.format(Locale.US, "%02d:%02d", h, m);
      } else {
         long h = s / 3600L;
         long m = s % 3600L / 60L;
         long sec = s % 60L;
         formatted = h > 0L ? String.format(Locale.US, "%02d:%02d:%02d", h, m, sec) : String.format(Locale.US, "%02d:%02d", m, sec);
      }
      return future ? "-" + formatted : formatted;
   }

   /**
    * Warnai + kedipkan badge umur. Tiga tingkat: >= 1 jam KUNING, >= 2 jam MERAH, dan >= batas umur
    * cabang (setelan delivery_max_age_minutes, diteruskan lewat {@code lateMs}) MERAH TUA berkedip
    * paling cepat = TERLAMBAT. {@code lateMs <= 0} mematikan tingkat ketiga. Ambang 1 & 2 jam TIDAK
    * ikut jadi setelan -- staf sudah hafal keduanya; ini murni tingkat tambahan di atasnya.
    */
   private static void applyQueueTimerState(TextView tv, long elapsedMs, long lateMs) {
      // level -1 = Pesanan Terjadwal (elapsedMs negatif, lihat elapsedMillis) -- masih hitung mundur
      // ke jam yang diminta, jadi BUKAN "sudah menunggu" dan tak boleh ikut ambang kuning/merah/telat.
      // Warna menilai umur tanpa jam tutup; teks badge tetap lama menunggu sebenarnya.
      long openMs = com.crowja.damiupos.util.OpenHours.age(elapsedMs, System.currentTimeMillis());
      int level = elapsedMs < 0L ? -1
            : (lateMs > 0L && openMs >= lateMs ? 3 : (openMs >= QUEUE_LATE_MS ? 2 : (openMs >= QUEUE_WARN_MS ? 1 : 0)));
      Object prev = tv.getTag(id.tvElapsed);
      boolean changed = !(prev instanceof Integer) || (Integer)prev != level;
      if (changed) {
         tv.setTag(id.tvElapsed, level);
         tv.setBackgroundResource(level == 3 ? drawable.bg_queue_timer_danger : (level == 2 ? drawable.bg_pending_badge : (level == 1 ? drawable.bg_queue_timer_warn : (level == -1 ? drawable.bg_queue_timer_scheduled : drawable.bg_queue_timer_ok))));
      }

      if (level <= 0) {
         tv.clearAnimation();
         tv.setAlpha(1.0F);
      } else if (changed || tv.getAnimation() == null) {
         AlphaAnimation blink = new AlphaAnimation(1.0F, level >= 3 ? 0.15F : (level == 2 ? 0.2F : 0.35F));
         blink.setDuration(level >= 3 ? 250L : (level == 2 ? 350L : 650L));
         blink.setRepeatMode(2);
         blink.setRepeatCount(-1);
         tv.startAnimation(blink);
      }
   }

   /**
    * Satu titik untuk teks + warna badge umur, dipakai KEENAM tempat yang menulis badge (3 adapter x
    * bind + refreshTimers). Prefiks jam-pasir ditempel di sini, bukan di formatter -- pesanan yang
    * sudah melewati batas umur memakai sirene supaya beda di ekor mata.
    */
   static void bindElapsedBadge(TextView tv, long elapsedMs) {
      boolean late = lateMs > 0L && com.crowja.damiupos.util.OpenHours.age(elapsedMs, System.currentTimeMillis()) >= lateMs;
      // \ud83d\uddd3\ufe0f Pesanan Terjadwal (masih hitung mundur, elapsedMs negatif) menang atas \ud83d\udea8/\u23f1 biasa --
      // lihat elapsedMillis & applyQueueTimerState.
      String prefix = elapsedMs < 0L ? "\ud83d\uddd3\ufe0f " : (late ? "\ud83d\udea8 " : "\u23f1 ");
      tv.setText(prefix + formatElapsedBadge(elapsedMs));
      applyQueueTimerState(tv, elapsedMs, lateMs);
   }

   /**
    * Pesanan ini sudah melewati batas umur antrean cabang?
    *
    * <p>Turunan MURNI dari delivery_queued_at + setelan, TIDAK pernah ditulis ke kolom prioritas:
    * SyncController membuang push kolom delivery_priority_* untuk baris yang sudah ada (anti-resurrect),
    * jadi stempel lokal akan tampak jalan lalu lenyap pada pull berikutnya. Umur juga sudah bisa
    * dihitung dari kolom yang ADA -- menyimpannya berarti menduplikasi kebenaran.
    */
   private static boolean isLate(Transaction t) {
      if (t == null || lateMs <= 0L) {
         return false;
      }

      return com.crowja.damiupos.util.OpenHours.age(elapsedMillis(t.getDeliveryQueuedAt()), System.currentTimeMillis()) >= lateMs;
   }

   private Customer.Location resolveOrderLocation(Transaction t) {
      String destName = t.getDeliveryDestName();
      if (t.isResellerDestination()) {
         return this.resolveResellerDestLocation(t);
      }
      if (destName != null && !destName.trim().isEmpty()) {
         Customer c = t.getCustomerId() > 0L ? this.customerDao.getByIdMerged(t.getCustomerId()) : null;
         if (c != null && c.getLocations() != null) {
            for(Customer.Location l : c.getLocations()) {
               if (destName.trim().equalsIgnoreCase(safe(l.name))) {
                  return l;
               }
            }

            return null;
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   /**
    * Lokasi RESELLER yang dipilih sebagai tujuan ("Reseller: Kediaman" → lokasi "Kediaman" milik
    * reseller order ini). null bila salinan reseller belum ada di HP ini atau namanya tak cocok —
    * preview lalu tampil TANPA foto, bukan jatuh ke foto rumah afiliasi (itu rumah yang salah).
    */
   private Customer.Location resolveResellerDestLocation(Transaction t) {
      String name = Transaction.resellerDestLocationName(t.getDeliveryDestName());
      Customer r = t.getResellerId() > 0L ? this.customerDao.getByIdMerged(t.getResellerId()) : null;
      if (name.isEmpty() || r == null || r.getLocations() == null) {
         return null;
      }
      for (Customer.Location l : r.getLocations()) {
         if (l.name != null && name.equalsIgnoreCase(l.name.trim())) {
            return l;
         }
      }
      return null;
   }

   /**
    * Data satu panel "Preview" gabungan (Peta atas, Kompas, Foto bawah, Detail Transaksi) -
    * dipakai BAIK dari antrean sendiri ({@link #showQueuePreview}) MAUPUN antrean perangkat lain
    * ({@link #showOtherDevicePreview}); dua entry point itu mengambil datanya dari sumber yang
    * beda (Transaction lokal vs JSONObject ringkas dari server) tapi merendernya lewat satu
    * builder yang sama ({@link #showPreviewDialog}) supaya keduanya tak bisa saling menyimpang.
    */
   private static class PreviewData {
      String title;
      // Pin "konteks" di peta — kurir LAIN yang sedang memegang order ini (antrean perangkat lain);
      // KOSONG untuk antrean sendiri, karena posisi kita sendiri sudah ditangani pin LIVE ("Posisi
      // Anda") yang digambar terpisah lewat kompas — dua pin di titik yang sama cuma membingungkan.
      boolean hasDev;
      double devLat, devLng;
      String devName;
      // Uuid perangkat konteks -- diteruskan ke LiveDeviceOverlay.excluding() supaya lapisan pin
      // live TIDAK menggambar ulang kurir yang pin-nya sudah kita gambar sendiri di sini.
      String devUuid;
      String devVehicle, devColor;   // identitas kendaraan kurir itu (App\Support\DeviceIcon)
      // Pin mana yang KEDIP: true = pin konteks (perangkat yang DITUGASKAN); false = posisi saya
      // sendiri (order ini belum bertuan/Pesanan Terbuka). Tak berlaku sama sekali bila !hasDev —
      // lihat buildMiniMapHtml.
      boolean blinkAssigned;
      boolean hasDest;
      double destLat, destLng;
      String destName;
      String address;
      // "Detail Transaksi" ringkas: badge slug+warna (produk, Kembali, metode bayar, TOTAL) - baris
      // panjang "• FREZMIN Air Mineral 19L × 1" lama diringkas jadi "[MIN ×1]" yang sekali lirik
      // sudah kebaca, cermin kapsul produk yang sudah dipakai di kartu antrean (bindProductChips).
      List<Chip> detailChips;
      // Sisanya yang TIDAK cocok jadi badge (hutang/cashback/prioritas/lama antre) - teks kecil di
      // bawah baris badge; null/"" -> tak ada baris tambahan.
      String detailExtra;
      String photoLocalPath; // dicoba lebih dulu (sudah ada di disk, tanpa unduh)
      String photoUrl;       // fallback bila photoLocalPath kosong/tak ada filenya
      String note;  // catatan transaksi (tombol Telepon & baris ini HANYA dirender saat guided)
      String placeNote;  // catatan lokasi tujuan, sudah diringkas CompletionNote.forCard
      String phone;
      // guided: true -> buildPreviewContent dirender INLINE penuh layar (renderGuidedInline),
      // bukan sebagai AlertDialog (showPreviewDialog) — lihat showQueuePreview.
      boolean guided;
      long guidedTrxId;
   }

   /** Satu badge "Detail Transaksi" — label siap-tampil + warna latar (teks dihitung kontras). */
   private static class Chip {
      final CharSequence label;
      final int bg;
      Chip(CharSequence label, int bg) { this.label = label; this.bg = bg; }
   }

   /** Lokasi tujuan = lokasi UTAMA pelanggan (entri pertama; foto rumah pelanggan = foto lokasi ini)? */
   private static boolean isPrimaryLocation(Customer c, Customer.Location loc, String name) {
      java.util.List<Customer.Location> ls = c != null ? c.getLocations() : null;
      if (ls == null || ls.isEmpty()) return true;   // tanpa multi-lokasi → hanya ada satu lokasi
      Customer.Location first = ls.get(0);
      if (loc != null) return loc == first || (Math.abs(loc.lat - first.lat) < 1e-6 && Math.abs(loc.lng - first.lng) < 1e-6);
      return name != null && name.trim().equalsIgnoreCase(first.name != null ? first.name.trim() : "");
   }

   private void showQueuePreview(Transaction t) {
      double lat = effectiveLat(t);
      double lng = effectiveLng(t);
      if (lat == (double)0.0F && lng == (double)0.0F) {
         Toast.makeText(this, "Belum ada koordinat untuk order ini.", 0).show();
         return;
      }
      Customer c = this.customerDao.getByIdMerged(t.getCustomerId());
      Customer.Location destLoc = this.resolveOrderLocation(t);
      String adminArea = destAreaFor(c, lat, lng);
      String areaSuffix = !adminArea.isEmpty() ? " (" + adminArea + ")" : "";

      PreviewData d = new PreviewData();
      d.title = safe(t.getCustomerName());
      // Antrean SENDIRI: tak ada kurir "konteks" lain untuk digambar — posisi kita sendiri
      // ditangani pin LIVE (lihat komentar PreviewData.hasDev).
      d.hasDev = false;
      d.hasDest = true;
      d.destLat = lat;
      d.destLng = lng;
      d.destName = d.title;
      // Tujuan RESELLER ("Reseller: Kediaman"): alamat & foto rumah AFILIASI bukan tujuannya — jangan
      // dipakai sebagai cadangan, nanti kurir mencocokkan rumah yang salah dengan pin di peta.
      boolean resellerDest = t.isResellerDestination();
      Customer photoFallback = resellerDest ? null : c;
      // Tujuan lokasi LAIN (bukan utama) tanpa foto sendiri → jangan pakai foto rumah (= foto lokasi utama).
      if (destLoc != null && c != null && !isPrimaryLocation(c, destLoc, destLoc.name)) photoFallback = null;
      d.address = resellerDest ? "🤝 " + Transaction.resellerDestLabel(t.getDeliveryDestName())
            : destLoc != null ? (DeliveryPlanner.isPickupOnly(t) ? PickupLocationLogic.destPrefix(true) : "Kirim Ke: ") + safe(destLoc.name) + areaSuffix
            : (t.getCustomerAddress() != null && !t.getCustomerAddress().trim().isEmpty()
                  ? t.getCustomerAddress().trim() + areaSuffix : "");
      d.detailChips = this.buildQueueDetailChips(t);
      String legHint = checkoutCollectHint(t);   // 🧺 leg checkout: tagih hanya lokasi ini
      String extra = (this.cashbackSummaryText(t) + this.debtSummaryText(t)
            + (legHint.isEmpty() ? "" : "\n" + legHint)).trim();
      d.detailExtra = extra.isEmpty() ? null : extra;
      d.photoLocalPath = destLoc != null && destLoc.photo != null && !destLoc.photo.trim().isEmpty()
            ? null   // foto lokasi tersimpan sbg URL server (lihat photoUrl), bukan path lokal
            : (photoFallback != null ? photoFallback.getPhotoPath() : null);
      d.photoUrl = destLoc != null && destLoc.photo != null && !destLoc.photo.trim().isEmpty()
            ? destLoc.photo.trim() : (photoFallback != null ? photoFallback.getPhotoUrl() : null);
      d.guided = this.guidedMode;
      d.guidedTrxId = t.getId();
      d.note = ReceiptActivity.customerNote(t.getCatatan());
      d.placeNote = CompletionNote.forCard(this.completionNoteFor(t, c));   // mode terpandu tak menampilkan kartu antrean
      d.phone = t.getCustomerPhone();
      if (d.guided) {
         this.renderGuidedInline(d);
      } else {
         this.showPreviewDialog(d);
      }
   }

   /**
    * Badge "Detail Transaksi" untuk antrean SENDIRI — produk (slug+warna, {@link #chipLabel}/
    * {@link #chipColor}, sama persis dengan kapsul kartu antrean {@link #bindProductChips}) lalu
    * Kembali, metode bayar, dan Total (+ SISA bila sebagian dibayar saldo). Rincian hutang/saldo
    * SENGAJA tidak jadi badge (butuh konteks kalimat) — tetap teks di {@code PreviewData.detailExtra}.
    */
   private List<Chip> buildQueueDetailChips(Transaction t) {
      List<Chip> chips = new ArrayList<>();
      boolean assumed = galonAssumed(t.getGalonTypeSource());
      for (Object[] r : this.typedRows(t)) {
         chips.add(new Chip(typedChipText(r, assumed), (Integer) r[3]));
      }
      int kembali = this.dao.getReturnedGalonForSale(t.getCustomerId(), t.getTanggal());
      chips.add(new Chip("↩ " + kembali + " gln", 0xFF64748B));
      // Metode bayar DIGABUNG ke dalam badge TOTAL, bukan badge sendiri — "berapa" dan "lewat apa"
      // adalah satu pertanyaan yang sama bagi kurir ("apa yang harus kuterima"), jadi satu badge.
      boolean bon = t.getCatatan() != null && t.getCatatan().contains("[CASH BON]");
      String pay = t.getPaymentMethodLabel();
      String payLabel = bon ? "CASH BON" : (pay != null && !pay.isEmpty() ? pay.toUpperCase(Locale.US) : null);
      int totalBg = bon ? 0xFFDC2626 : 0xFF0369A1;
      // Sebagian sudah dibayar saldo cashback/komisi → SISA (yang diterima kurir) ikut di badge yang sama,
      // supaya kurir tak menagih/mengetik total kotor (kasus Pak Agus: TOTAL 10.000, SISA 4.000).
      DatabaseHelper db = DatabaseHelper.getInstance(this);
      String sisa = Math.round(prepaidFor(db, t)) > 0L ? " · SISA " + this.rp(saleDueFor(db, t)) : "";
      chips.add(new Chip("TOTAL " + this.rp(t.getTotalHarga()) + sisa + (payLabel != null ? " · " + payLabel : ""), totalBg));
      return chips;
   }

   /** Badge produk gabungan (SEMUA order berjalan, bukan cuma order berikutnya) di header selama
    *  rit berjalan — mode terpandu MAUPUN daftar biasa — plus badge TOTAL rupiah seluruh rit, supaya
    *  kurir langsung tahu apa yang dibawa & berapa yang harus terkumpul. Dipanggil dari
    *  applyRunModeChrome tiap kali daftar berjalan berubah; hilang begitu tak ada rit berjalan. */
   private void updateGuidedProductBadges(List<Transaction> stops) {
      this.fillProductBadges(this.guidedProductBadgesScroll, this.guidedProductBadges, stops);
   }

   /** Isi {@code row} dengan badge slug produk gabungan {@code stops} + badge TOTAL rupiah;
    *  {@code scroll} disembunyikan bila tak ada yang ditampilkan. Dipakai header rit berjalan dan
    *  bar mode-pilih (rincian order terpilih). */
   private void fillProductBadges(View scroll, LinearLayout row, List<Transaction> stops) {
      if (scroll == null || row == null) return;
      if (stops == null || stops.isEmpty()) {
         scroll.setVisibility(View.GONE);
         return;
      }
      java.util.LinkedHashMap<String, Integer> qtyByLabel = new java.util.LinkedHashMap<>();
      java.util.LinkedHashMap<String, Integer> colorByLabel = new java.util.LinkedHashMap<>();
      for (Transaction t : stops) {
         if (t == null) continue;
         // Dipecah per jenis galon ("MIN ×10 [KERAN]" + "MIN ×3 [NON-KERAN]") — yang dimuat berangkat.
         for (Object[] r : this.typedRows(t)) {
            if ((Integer) r[2] <= 0) continue;
            String key = typedKey((String) r[0], (String) r[1]);
            qtyByLabel.merge(key, (Integer) r[2], Integer::sum);
            colorByLabel.putIfAbsent(key, (Integer) r[3]);
         }
      }
      // "Berapa yang harus terkumpul": bagian yang sudah dibayar saldo cashback/komisi tak ditagih lagi.
      DatabaseHelper sdb = DatabaseHelper.getInstance(this);
      double total = 0;
      for (Transaction t : stops) {
         if (t != null) total += saleDueFor(sdb, t);
      }
      if (qtyByLabel.isEmpty() && total <= 0) {
         scroll.setVisibility(View.GONE);
         return;
      }
      row.removeAllViews();
      for (Map.Entry<String, Integer> e : qtyByLabel.entrySet()) {
         int bg = colorByLabel.getOrDefault(e.getKey(), -10193781);
         row.addView(this.makeDetailBadge(typedTotalText(e.getKey(), e.getValue(), bg), bg));
      }
      // Warna sama dengan badge TOTAL di Preview/detail order (buildQueueDetailChips).
      row.addView(this.makeDetailBadge("TOTAL " + this.rp(total), 0xFF0369A1));
      scroll.setVisibility(View.VISIBLE);
   }

   /** Kartu "Selanjutnya" di bar aksi guided — intip order SETELAH yang sedang di-preview, supaya
    *  kurir tahu ke mana berikutnya tanpa harus menandai Selesai dulu. {@code stop == null} berarti
    *  order ini yang terakhir di rit berjalan. */
   private View buildGuidedNextStopCell(Transaction stop, LinearLayout.LayoutParams lp) {
      LinearLayout cell = new LinearLayout(this);
      cell.setOrientation(LinearLayout.VERTICAL);
      cell.setLayoutParams(lp);
      cell.setPadding(this.dp(8f), this.dp(6f), this.dp(8f), this.dp(6f));
      GradientDrawable bg = new GradientDrawable();
      bg.setShape(GradientDrawable.RECTANGLE);
      bg.setCornerRadius(this.dp(8f));
      bg.setColor(-920071);
      cell.setBackground(bg);
      TextView label = new TextView(this);
      label.setText("Selanjutnya");
      label.setTextSize(10f);
      label.setTypeface(label.getTypeface(), android.graphics.Typeface.BOLD);
      label.setTextColor(-10193781);
      cell.addView(label);
      if (stop == null) {
         TextView tvLast = new TextView(this);
         tvLast.setText("🏁 Order terakhir di rit ini");
         tvLast.setTextSize(11f);
         tvLast.setTextColor(-7035976);
         tvLast.setMaxLines(2);
         tvLast.setPadding(0, this.dp(4f), 0, 0);
         cell.addView(tvLast);
         return cell;
      }
      android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
      hs.setHorizontalScrollBarEnabled(false);
      LinearLayout row = new LinearLayout(this);
      row.setOrientation(LinearLayout.HORIZONTAL);
      row.setPadding(0, this.dp(4f), 0, 0);
      boolean any = false;
      boolean assumed = galonAssumed(stop.getGalonTypeSource());
      for (Object[] r : this.typedRows(stop)) {
         row.addView(this.makeDetailBadge(typedChipText(r, assumed), (Integer) r[3]));
         any = true;
      }
      if (!any) {
         TextView tvName = new TextView(this);
         tvName.setText(safe(stop.getCustomerName()));
         tvName.setTextSize(11f);
         tvName.setMaxLines(1);
         tvName.setEllipsize(TruncateAt.END);
         row.addView(tvName);
      }
      hs.addView(row);
      cell.addView(hs);
      return cell;
   }

   // ---------------------------------------------------------------- Preview: kompas "arah ke tujuan"

   /** 8 arah mata angin dalam Bahasa Indonesia dari bearing absolut (0=Utara, searah jarum jam). */
   private static String cardinalLabel(double bearingDeg) {
      String[] labels = {"Utara", "Timur Laut", "Timur", "Tenggara", "Selatan", "Barat Daya", "Barat", "Barat Laut"};
      int idx = (int) Math.round(((bearingDeg % 360) + 360) % 360 / 45.0) % 8;
      return labels[idx];
   }

   /**
    * Nyalakan panel kompas: GPS live (LocationManager, cermin pola CustomerMapActivity - GPS lalu
    * NETWORK, 2 detik/3 meter) + heading perangkat (SensorManager, ROTATION_VECTOR - sensor fusion
    * yang MEMANFAATKAN giroskop untuk meredam derau, fallback ACCELEROMETER+MAGNETIC_FIELD di
    * perangkat tanpa rotation-vector). Jarum panel dihitung ULANG setiap fix/tick datang lewat
    * {@link #updateCompassUi()} - arah relatif terhadap KE MANA PERANGKAT MENGHADAP SEKARANG, bukan
    * bearing absolut, supaya benar-benar terasa "aktif" seperti diminta (mirip Google Lens/Live
    * View) tanpa perlu kamera menyala (sudah dikonfirmasi ke pengguna - kompas panel, bukan AR kamera).
    *
    * <p>Selalu dipanggil dari {@code dialog.setOnShowListener}, selalu dimatikan lewat
    * {@link #stopCompass()} di {@code setOnDismissListener} - sensor+GPS yang lupa dimatikan adalah
    * kebocoran baterai diam-diam begitu dialog ditutup.</p>
    */
   @SuppressLint("MissingPermission")
   private void startCompass(double destLat, double destLng) {
      this.compassDestLat = destLat;
      this.compassDestLng = destLng;
      this.compassMyLat = Double.NaN;
      this.compassMyLng = Double.NaN;
      this.compassAzimuthDeg = Float.NaN;
      this.updateCompassUi();

      if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) {
         if (this.tvCompassLabel != null) {
            this.tvCompassLabel.setText("Aktifkan izin lokasi untuk arah & jarak");
         }
         ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, REQ_COMPASS_LOCATION);
         return;
      }

      if (this.compassLocationManager == null) {
         this.compassLocationManager = (LocationManager) this.getSystemService(Context.LOCATION_SERVICE);
      }
      if (this.compassLocationManager != null && this.compassLocationListener == null) {
         this.compassLocationListener = new LocationListener() {
            public void onLocationChanged(@NonNull Location loc) {
               DeliveryQueueActivity.this.compassMyLat = loc.getLatitude();
               DeliveryQueueActivity.this.compassMyLng = loc.getLongitude();
               DeliveryQueueActivity.this.updateCompassUi();
               DeliveryQueueActivity.this.pushMyPosToMap();
            }
            public void onStatusChanged(String provider, int status, Bundle extras) {}
            public void onProviderEnabled(@NonNull String provider) {}
            public void onProviderDisabled(@NonNull String provider) {}
         };
         try {
            if (this.compassLocationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
               this.compassLocationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000L, 3f, this.compassLocationListener);
            }
            if (this.compassLocationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
               this.compassLocationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 2000L, 3f, this.compassLocationListener);
            }
            Location last = this.compassLocationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            if (last == null) {
               last = this.compassLocationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            }
            if (last != null) {
               this.compassMyLat = last.getLatitude();
               this.compassMyLng = last.getLongitude();
               this.pushMyPosToMap();
            }
         } catch (Exception ignored) {
         }
      }

      if (this.compassSensorManager == null) {
         this.compassSensorManager = (SensorManager) this.getSystemService(Context.SENSOR_SERVICE);
      }
      if (this.compassSensorManager != null) {
         this.compassRotationSensor = this.compassSensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
         if (this.compassRotationSensor == null) {
            this.compassAccelSensor = this.compassSensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            this.compassMagnetSensor = this.compassSensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
         }
      }
      boolean hasCompass = this.compassRotationSensor != null || (this.compassAccelSensor != null && this.compassMagnetSensor != null);
      if (hasCompass && this.compassSensorListener == null) {
         final float[] rotVec = new float[5];
         final float[] gravity = new float[3];
         final float[] geomagnetic = new float[3];
         final boolean[] haveGravity = {false};
         final boolean[] haveGeomag = {false};
         this.compassSensorListener = new SensorEventListener() {
            public void onSensorChanged(SensorEvent e) {
               float[] rotMatrix = new float[9];
               boolean ok;
               if (e.sensor.getType() == Sensor.TYPE_ROTATION_VECTOR) {
                  System.arraycopy(e.values, 0, rotVec, 0, Math.min(e.values.length, rotVec.length));
                  SensorManager.getRotationMatrixFromVector(rotMatrix, rotVec);
                  ok = true;
               } else {
                  if (e.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
                     System.arraycopy(e.values, 0, gravity, 0, 3);
                     haveGravity[0] = true;
                  } else if (e.sensor.getType() == Sensor.TYPE_MAGNETIC_FIELD) {
                     System.arraycopy(e.values, 0, geomagnetic, 0, 3);
                     haveGeomag[0] = true;
                  }
                  ok = haveGravity[0] && haveGeomag[0] && SensorManager.getRotationMatrix(rotMatrix, new float[9], gravity, geomagnetic);
               }
               if (!ok) return;

               // Kompensasi rotasi layar: getOrientation() mengasumsikan orientasi ALAMI perangkat;
               // tanpa remap, heading meleset 90/180 derajat tepat saat kurir memutar HP ke landscape.
               int rotation = DeliveryQueueActivity.this.getWindowManager().getDefaultDisplay().getRotation();
               int axisX = SensorManager.AXIS_X, axisY = SensorManager.AXIS_Y;
               if (rotation == Surface.ROTATION_90) { axisX = SensorManager.AXIS_Y; axisY = SensorManager.AXIS_MINUS_X; }
               else if (rotation == Surface.ROTATION_180) { axisX = SensorManager.AXIS_MINUS_X; axisY = SensorManager.AXIS_MINUS_Y; }
               else if (rotation == Surface.ROTATION_270) { axisX = SensorManager.AXIS_MINUS_Y; axisY = SensorManager.AXIS_X; }
               float[] remapped = new float[9];
               SensorManager.remapCoordinateSystem(rotMatrix, axisX, axisY, remapped);
               float[] orientation = new float[3];
               SensorManager.getOrientation(remapped, orientation);
               DeliveryQueueActivity.this.compassAzimuthDeg = (float) ((Math.toDegrees(orientation[0]) + 360) % 360);
               DeliveryQueueActivity.this.updateCompassUi();
            }
            public void onAccuracyChanged(Sensor sensor, int accuracy) {}
         };
         if (this.compassRotationSensor != null) {
            this.compassSensorManager.registerListener(this.compassSensorListener, this.compassRotationSensor, SensorManager.SENSOR_DELAY_GAME);
         } else {
            this.compassSensorManager.registerListener(this.compassSensorListener, this.compassAccelSensor, SensorManager.SENSOR_DELAY_GAME);
            this.compassSensorManager.registerListener(this.compassSensorListener, this.compassMagnetSensor, SensorManager.SENSOR_DELAY_GAME);
         }
      } else if (!hasCompass && this.tvCompassLabel != null) {
         this.tvCompassLabel.setText("Kompas tidak tersedia di perangkat ini");
      }
   }

   private void stopCompass() {
      if (this.compassSensorManager != null && this.compassSensorListener != null) {
         try { this.compassSensorManager.unregisterListener(this.compassSensorListener); } catch (Exception ignored) {}
      }
      if (this.compassLocationManager != null && this.compassLocationListener != null) {
         try { this.compassLocationManager.removeUpdates(this.compassLocationListener); } catch (Exception ignored) {}
      }
      this.compassSensorListener = null;
      this.compassLocationListener = null;
      this.compassRotationSensor = null;
      this.compassAccelSensor = null;
      this.compassMagnetSensor = null;
      this.compassArrow = null;
      this.tvCompassLabel = null;
      this.tvCompassDist = null;
   }

   /** Dipanggil dari tiap fix GPS baru & tiap tick sensor - jarum + label kompas selalu terkini. */
   private void updateCompassUi() {
      if (this.compassArrow == null || this.tvCompassDist == null || this.tvCompassLabel == null) {
         return;   // dialog sudah ditutup (race: callback sensor/GPS terakhir tiba setelah stopCompass)
      }
      if (Double.isNaN(this.compassMyLat) || Double.isNaN(this.compassMyLng)) {
         this.tvCompassDist.setText("--");
         CharSequence cur = this.tvCompassLabel.getText();
         if (!"Kompas tidak tersedia di perangkat ini".contentEquals(cur)
               && !"Aktifkan izin lokasi untuk arah & jarak".contentEquals(cur)) {
            this.tvCompassLabel.setText("Mencari posisi GPS...");
         }
         this.compassArrow.clearHeading();
         return;
      }

      double bearing = Wilayah.bearing(this.compassMyLat, this.compassMyLng, this.compassDestLat, this.compassDestLng);
      double km = haversineKm(this.compassMyLat, this.compassMyLng, this.compassDestLat, this.compassDestLng);
      String jarak = formatJarak(km);
      this.tvCompassDist.setText(jarak != null ? jarak : "--");

      if (!Float.isNaN(this.compassAzimuthDeg)) {
         float relative = (float) (((bearing - this.compassAzimuthDeg) % 360 + 360) % 360);
         this.tvCompassLabel.setText("\u2197 " + cardinalLabel(bearing));
         this.compassArrow.pointTo(relative);
      } else {
         this.tvCompassLabel.setText("\u2197 " + cardinalLabel(bearing) + " (kompas tak tersedia)");
         this.compassArrow.clearHeading();
      }
   }

   /** Ikon &amp; warna kendaraan PERANGKAT INI (App\Support\DeviceIcon, dicache dari /api/me) \u2014
    *  identitas yang sama dipakai pin posisi live perangkat ini di peta manapun di app ini. */
   private String myVehicleEmoji() {
      String v = this.syncCfg().getDeviceVehicle();
      return v != null && !v.isEmpty() ? v : "\ud83d\udef5";
   }

   private String myVehicleColor() {
      String c = this.syncCfg().getDeviceColor();
      return c != null && !c.isEmpty() ? c : "#0369A1";
   }

   /**
    * Dorong posisi TERKINI (compassMyLat/Lng, sudah diperbarui pemanggil) ke peta Preview yang
    * sedang terbuka lewat {@code window.updateMyPos(lat,lng)} yang didefinisikan
    * {@link #buildMiniMapHtml} \u2014 pin "Posisi Anda" bergerak & peta zoom in/out mengikuti jarak
    * TERKINI ke tujuan, persis diminta ("tampilan active"), tanpa memuat ulang peta dari nol.
    *
    * <p>Aman dipanggil kapan pun \u2014 no-op bila dialog Preview sedang tak terbuka (previewMapWebView
    * null) atau belum ada fix GPS sama sekali (compassMyLat/Lng masih NaN).</p>
    */
   private void pushMyPosToMap() {
      if (this.previewMapWebView == null || Double.isNaN(this.compassMyLat) || Double.isNaN(this.compassMyLng)) {
         return;
      }
      this.previewMapWebView.evaluateJavascript(
            "window.updateMyPos && window.updateMyPos(" + this.compassMyLat + "," + this.compassMyLng + ");", null);
   }

   /**
    * Chip "panduan arah" yang MELAYANG di pojok kanan bawah foto lokasi.
    *
    * <p>Dulu kompas ini menempati barisnya sendiri di atas peta, dan itu memakan ~90dp tinggi dialog
    * hanya untuk dua baris teks — peta jadi sempit padahal petalah yang paling dibaca. Sebagai
    * overlay, informasinya tetap ada tanpa memakan ruang vertikal sama sekali.
    *
    * <p>Latarnya kepingan PUTIH membulat, bukan scrim gelap: {@link CompassArrowView} menggambar
    * jarumnya dengan biru tua (#0369A1), yang di atas scrim gelap nyaris tak terbaca. Putih pekat
    * 95% menjaga kontrasnya sama persis seperti saat kompas masih berdiri di latar dialog, di atas
    * foto seterang atau segelap apa pun.
    */
   private View buildCompassOverlay() {
      LinearLayout chip = new LinearLayout(this);
      chip.setOrientation(LinearLayout.HORIZONTAL);
      chip.setGravity(android.view.Gravity.CENTER_VERTICAL);
      chip.setPadding(this.dp(8f), this.dp(6f), this.dp(10f), this.dp(6f));

      android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
      bg.setColor(0xF2FFFFFF);
      bg.setCornerRadius(this.dp(12f));
      bg.setStroke(this.dp(1f), 0x33000000);
      chip.setBackground(bg);
      chip.setElevation(this.dp(4f));

      CompassArrowView arrow = new CompassArrowView(this);
      chip.addView(arrow, new LinearLayout.LayoutParams(this.dp(40f), this.dp(40f)));

      LinearLayout texts = new LinearLayout(this);
      texts.setOrientation(LinearLayout.VERTICAL);
      LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
      tp.leftMargin = this.dp(8f);

      TextView tvLabel = new TextView(this);
      tvLabel.setText("Mencari posisi GPS...");
      tvLabel.setTextSize(11f);
      tvLabel.setTextColor(0xFF334155);
      tvLabel.setMaxLines(1);
      tvLabel.setEllipsize(android.text.TextUtils.TruncateAt.END);

      TextView tvDist = new TextView(this);
      tvDist.setText("--");
      tvDist.setTextSize(18f);
      tvDist.setTypeface(tvDist.getTypeface(), android.graphics.Typeface.BOLD);
      tvDist.setTextColor(0xFF0369A1);

      texts.addView(tvLabel);
      texts.addView(tvDist);
      chip.addView(texts, tp);

      android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            android.view.Gravity.BOTTOM | android.view.Gravity.END);
      lp.rightMargin = this.dp(8f);
      lp.bottomMargin = this.dp(8f);
      chip.setLayoutParams(lp);

      // Referensi yang dipakai pembaruan kompas berkala (updateCompass) — sama seperti sebelumnya,
      // hanya tempat tampilnya yang berpindah.
      this.compassArrow = arrow;
      this.tvCompassLabel = tvLabel;
      this.tvCompassDist = tvDist;

      return chip;
   }

   /**
    * Panel "Preview" gabungan: Kompas (arah+jarak live) di atas, lalu Peta, lalu Foto lokasi, lalu
    * Detail Transaksi - menggantikan dua dialog terpisah "Preview Peta" & "Foto" yang dulu berdiri
    * sendiri-sendiri (lihat {@link #showQueuePreview} & {@code showOtherDevicePreview}).
    */
   /**
    * Badan visual panel Preview (Peta, alamat, Foto+Kompas, Detail Transaksi) - dipakai BAIK oleh
    * showPreviewDialog (dialog kompak, guided=false) MAUPUN renderGuidedInline (penuh layar,
    * guided=true), lewat SATU builder yang sama supaya keduanya tak bisa saling menyimpang. Saat
    * guided, panel dapat elemen ekstra yang tak muat/tak perlu di dialog kompak: FAB Navigasi &amp;
    * tombol WA mengambang di peta, badge nama+durasi di pojok kiri-atas peta, tombol Auto Zoom, dan
    * baris catatan transaksi di atas foto.
    * @param webViewOut  keluaran: WebView peta yang baru dibuat (dipakai pemanggil utk memuat html)
    */
   private LinearLayout buildPreviewContent(final PreviewData d, final WebView[] webViewOut, boolean guided) {
      this.guidedElapsedBadge = null;
      this.guidedMapBox = null;
      LinearLayout content = new LinearLayout(this);
      content.setOrientation(LinearLayout.VERTICAL);

      // ---- Peta ----
      WebView webView = new WebView(this);
      WebSettings ws = webView.getSettings();
      ws.setJavaScriptEnabled(true);
      ws.setDomStorageEnabled(true);
      ws.setUserAgentString(MapTiles.userAgent());
      int mapSizeDp = this.dp(340f);
      webView.setLayoutParams(new android.widget.FrameLayout.LayoutParams(-1, -1));
      webView.setBackgroundColor(-1);
      // Sentuhan di dalam peta menggeser peta, BUKAN men-scroll dialog - tanpa ini ScrollView luar
      // "mencuri" gestur pan/zoom Leaflet begitu jarinya bergerak sedikit vertikal.
      webView.setOnTouchListener((v, ev) -> {
         switch (ev.getAction()) {
            case android.view.MotionEvent.ACTION_DOWN:
               v.getParent().requestDisallowInterceptTouchEvent(true);
               break;
            case android.view.MotionEvent.ACTION_UP:
            case android.view.MotionEvent.ACTION_CANCEL:
               v.getParent().requestDisallowInterceptTouchEvent(false);
               break;
         }
         return false;
      });
      webViewOut[0] = webView;

      android.widget.FrameLayout mapBox = new android.widget.FrameLayout(this);
      mapBox.setLayoutParams(new LinearLayout.LayoutParams(-1, mapSizeDp));
      mapBox.addView(webView);
      if (guided) this.guidedMapBox = mapBox;

      if (guided && d.hasDest) {
         com.google.android.material.floatingactionbutton.FloatingActionButton fabNav =
               new com.google.android.material.floatingactionbutton.FloatingActionButton(this);
         fabNav.setImageResource(android.R.drawable.ic_menu_directions);
         fabNav.setSize(com.google.android.material.floatingactionbutton.FloatingActionButton.SIZE_MINI);
         android.widget.FrameLayout.LayoutParams fabLp = new android.widget.FrameLayout.LayoutParams(-2, -2);
         fabLp.gravity = android.view.Gravity.BOTTOM | android.view.Gravity.END;
         fabLp.setMargins(0, 0, this.dp(12f), this.dp(12f));
         fabNav.setLayoutParams(fabLp);
         fabNav.setOnClickListener((v) -> this.navigateToOrder(d.guidedTrxId, d.destLat, d.destLng));
         mapBox.addView(fabNav);
      }
      if (guided && d.phone != null && !d.phone.trim().isEmpty()) {
         // Tombol WA mengambang: kurir terpandu tak punya layar Detail Order selalu terbuka untuk
         // menghubungi pelanggan, jadi diletakkan di peta yang SELALU terlihat.
         TextView btnWa = new TextView(this);
         btnWa.setText("💬");
         btnWa.setTextSize(18f);
         btnWa.setGravity(android.view.Gravity.CENTER);
         GradientDrawable waBg = new GradientDrawable();
         waBg.setShape(GradientDrawable.OVAL);
         waBg.setColor(-14298266);
         btnWa.setBackground(waBg);
         btnWa.setElevation(this.dp(4f));
         android.widget.FrameLayout.LayoutParams waLp = new android.widget.FrameLayout.LayoutParams(this.dp(40f), this.dp(40f));
         waLp.gravity = android.view.Gravity.BOTTOM | android.view.Gravity.END;
         waLp.setMargins(0, 0, this.dp(12f), this.dp(64f));
         btnWa.setLayoutParams(waLp);
         String phone = d.phone;
         btnWa.setOnClickListener((v) -> this.openWhatsApp(phone, ""));
         mapBox.addView(btnWa);
      }
      if (guided) {
         // Badge nama + durasi antre pojok kiri-atas peta - pengganti judul dialog, yang tak ada
         // di panel inline. this.guidedElapsedBadge diperbarui tiap detik oleh updateGuidedElapsedBadge.
         LinearLayout badgeRow = new LinearLayout(this);
         badgeRow.setOrientation(LinearLayout.HORIZONTAL);
         badgeRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
         android.widget.FrameLayout.LayoutParams badgeRowLp = new android.widget.FrameLayout.LayoutParams(-2, -2);
         badgeRowLp.gravity = android.view.Gravity.TOP | android.view.Gravity.START;
         badgeRowLp.setMargins(0, this.dp(8f), this.dp(8f), 0);
         badgeRow.setLayoutParams(badgeRowLp);
         TextView tvElapsed = new TextView(this);
         tvElapsed.setTextSize(12f);
         tvElapsed.setTextColor(-1);
         tvElapsed.setTypeface(tvElapsed.getTypeface(), android.graphics.Typeface.BOLD);
         tvElapsed.setPadding(this.dp(8f), this.dp(3f), this.dp(8f), this.dp(3f));
         badgeRow.addView(tvElapsed);
         this.guidedElapsedBadge = tvElapsed;
         TextView tvTitle = new TextView(this);
         tvTitle.setText(safe(d.title));
         tvTitle.setTextSize(12f);
         tvTitle.setTextColor(-1);
         tvTitle.setMaxLines(1);
         tvTitle.setEllipsize(TruncateAt.END);
         tvTitle.setTypeface(tvTitle.getTypeface(), android.graphics.Typeface.BOLD);
         tvTitle.setPadding(this.dp(8f), this.dp(3f), this.dp(8f), this.dp(3f));
         GradientDrawable titleBg = new GradientDrawable();
         titleBg.setShape(GradientDrawable.RECTANGLE);
         titleBg.setCornerRadius(this.dp(10f));
         titleBg.setColor(-15374912);
         tvTitle.setBackground(titleBg);
         LinearLayout.LayoutParams tvTitleLp = new LinearLayout.LayoutParams(-2, -2);
         tvTitleLp.setMarginStart(this.dp(6f));
         tvTitle.setLayoutParams(tvTitleLp);
         badgeRow.addView(tvTitle);
         mapBox.addView(badgeRow);

         // Tombol Auto Zoom pojok kanan-atas peta.
         final TextView tvZoom = new TextView(this);
         tvZoom.setTextSize(11f);
         tvZoom.setTextColor(-1);
         tvZoom.setTypeface(tvZoom.getTypeface(), android.graphics.Typeface.BOLD);
         tvZoom.setPadding(this.dp(8f), this.dp(3f), this.dp(8f), this.dp(3f));
         final GradientDrawable zoomBg = new GradientDrawable();
         zoomBg.setShape(GradientDrawable.RECTANGLE);
         zoomBg.setCornerRadius(this.dp(10f));
         android.widget.FrameLayout.LayoutParams tvZoomLp = new android.widget.FrameLayout.LayoutParams(-2, -2);
         tvZoomLp.gravity = android.view.Gravity.TOP | android.view.Gravity.END;
         tvZoomLp.setMargins(0, this.dp(40f), this.dp(8f), 0);
         tvZoom.setLayoutParams(tvZoomLp);
         final Runnable refreshZoomLabel = () -> {
            tvZoom.setText(this.guidedAutoZoom ? "🎯 Auto Zoom" : "🚫 Auto Zoom");
            zoomBg.setColor(this.guidedAutoZoom ? -15374912 : -10193781);
            tvZoom.setBackground(zoomBg);
         };
         refreshZoomLabel.run();
         tvZoom.setOnClickListener((v) -> {
            this.guidedAutoZoom = !this.guidedAutoZoom;
            refreshZoomLabel.run();
            WebView wv = webViewOut[0];
            if (wv != null) wv.evaluateJavascript("window.setAutoZoom&&window.setAutoZoom(" + this.guidedAutoZoom + ");", null);
         });
         mapBox.addView(tvZoom);
      }
      content.addView(mapBox);
      if (d.address != null && !d.address.isEmpty()) {
         TextView tvAddress = new TextView(this);
         tvAddress.setText("📍 " + d.address);
         tvAddress.setTextSize(13.0F);
         tvAddress.setPadding(this.dp(16f), this.dp(8f), this.dp(16f), 0);
         content.addView(tvAddress);
      }
      if (d.placeNote != null && !d.placeNote.isEmpty()) {
         TextView tvPlace = new TextView(this);
         tvPlace.setText(d.placeNote);
         tvPlace.setTextSize(14.0F);
         tvPlace.setTextColor(0xFF00695C);
         tvPlace.setTypeface(tvPlace.getTypeface(), android.graphics.Typeface.BOLD);
         tvPlace.setPadding(this.dp(16f), this.dp(4f), this.dp(16f), 0);
         content.addView(tvPlace);
      }

      // ---- Foto lokasi ----
      content.addView(this.sectionHeader("Foto Lokasi"));
      // Foto + panduan arah dalam SATU wadah: kompasnya melayang di pojok kanan bawah foto, bukan
      // memakan barisnya sendiri di atas peta. Itulah yang membuat petanya bisa jauh lebih lega.
      android.widget.FrameLayout photoBox = new android.widget.FrameLayout(this);
      int photoSizeDp = this.dp(180f);
      photoBox.setLayoutParams(new LinearLayout.LayoutParams(-1, photoSizeDp));
      ImageView photoView = new ImageView(this);
      photoView.setLayoutParams(new android.widget.FrameLayout.LayoutParams(-1, -1));
      photoView.setScaleType(ScaleType.CENTER_CROP);
      photoView.setBackgroundColor(0xFFF1F5F9);
      photoBox.addView(photoView);
      if (d.hasDest) {
         photoBox.addView(this.buildCompassOverlay());
      }
      if (guided && d.note != null && !d.note.trim().isEmpty()) {
         // Catatan transaksi TERTEMPEL di atas foto — panel inline tak punya baris tersendiri
         // untuk ini, dan kurir perlu melihatnya SEBELUM mengetuk apa pun (pesan "titip di pos
         // satpam", dsb).
         TextView tvNote = new TextView(this);
         tvNote.setText(d.note.trim());
         tvNote.setTextSize(12f);
         tvNote.setTextColor(-1);
         tvNote.setTypeface(tvNote.getTypeface(), android.graphics.Typeface.BOLD);
         tvNote.setMaxLines(2);
         tvNote.setEllipsize(TruncateAt.END);
         tvNote.setGravity(android.view.Gravity.CENTER);
         tvNote.setPadding(this.dp(10f), this.dp(4f), this.dp(10f), this.dp(4f));
         GradientDrawable noteBg = new GradientDrawable();
         noteBg.setShape(GradientDrawable.RECTANGLE);
         noteBg.setCornerRadius(this.dp(10f));
         noteBg.setColor(0xCC000000);
         tvNote.setBackground(noteBg);
         android.widget.FrameLayout.LayoutParams noteLp = new android.widget.FrameLayout.LayoutParams(-2, -2);
         noteLp.gravity = android.view.Gravity.TOP | android.view.Gravity.CENTER_HORIZONTAL;
         noteLp.setMargins(this.dp(24f), this.dp(8f), this.dp(24f), 0);
         tvNote.setLayoutParams(noteLp);
         photoBox.addView(tvNote);
      }
      content.addView(photoBox);
      TextView tvNoPhoto = new TextView(this);
      tvNoPhoto.setText("Foto rumah belum ada.");
      tvNoPhoto.setTextSize(13f);
      tvNoPhoto.setTextColor(0xFF94A3B8);
      tvNoPhoto.setPadding(this.dp(16f), this.dp(8f), this.dp(16f), 0);
      tvNoPhoto.setVisibility(View.GONE);
      content.addView(tvNoPhoto);
      this.resolvePreviewPhoto(d, photoView, tvNoPhoto, photoBox, d.hasDest);

      // ---- Detail Transaksi: badge slug+warna, bukan lagi baris teks panjang ----
      boolean hasChips = d.detailChips != null && !d.detailChips.isEmpty();
      boolean hasExtra = d.detailExtra != null && !d.detailExtra.trim().isEmpty();
      if ((hasChips || hasExtra) && !guided) {
         content.addView(this.sectionHeader("Detail Transaksi"));
      }
      if (hasChips) {
         // Badge PERSIS gaya kapsul produk kartu Antrean Delivery (lihat chipAt) — bukan Material
         // Chip lagi: target-sentuh minimumnya tak pernah benar-benar bisa dikecilkan sampai
         // seukuran "MIN ×1" di kartu, jadi dua badge yang mestinya kembar terlihat beda ukuran.
         // Barisnya TIDAK melipat (cermin productChips di kartu, yang juga satu baris) — kalau
         // melebihi lebar dialog, digulir ke samping lewat HorizontalScrollView, bukan dipotong.
         android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
         hs.setHorizontalScrollBarEnabled(false);
         LinearLayout row = new LinearLayout(this);
         row.setOrientation(LinearLayout.HORIZONTAL);
         row.setPadding(this.dp(16f), this.dp(4f), this.dp(16f), hasExtra ? this.dp(4f) : this.dp(10f));
         for (Chip c : d.detailChips) {
            row.addView(this.makeDetailBadge(c.label, c.bg));
         }
         hs.addView(row);
         content.addView(hs);
      }
      if (hasExtra) {
         TextView tvExtra = new TextView(this);
         tvExtra.setText(d.detailExtra.trim());
         tvExtra.setTextSize(13f);
         tvExtra.setTextColor(0xFF64748B);
         tvExtra.setPadding(this.dp(16f), this.dp(6f), this.dp(16f), this.dp(14f));
         content.addView(tvExtra);
      }
      return content;
   }

   private void showPreviewDialog(final PreviewData d) {
      ScrollView scroll = new ScrollView(this);
      WebView[] webViewOut = new WebView[1];
      scroll.addView(this.buildPreviewContent(d, webViewOut, false));
      final WebView webView = webViewOut[0];
      final LiveDeviceOverlay[] overlayRef = new LiveDeviceOverlay[1];
      final String html = buildMiniMapHtml(d.hasDev, d.devLat, d.devLng, safe(d.devName), d.devVehicle, d.devColor,
            d.hasDest, d.destLat, d.destLng, safe(d.destName), this.myVehicleEmoji(), this.myVehicleColor(),
            d.blinkAssigned, null, true);

      AlertDialog.Builder builder = (new AlertDialog.Builder(this)).setTitle("🔍 Preview — " + safe(d.title))
            .setView(scroll).setPositiveButton("Tutup", (DialogInterface.OnClickListener) null);
      if (d.hasDest) {
         builder.setNeutralButton("🧭 Navigasi", (dlg, w) -> this.navigateToOrder(d.guidedTrxId, d.destLat, d.destLng));
         builder.setNegativeButton("Peta Pelanggan", (dlg, w) -> this.startActivity(new Intent(this, CustomerMapActivity.class)
               .putExtra(CustomerMapActivity.EXTRA_FOCUS_LAT, d.destLat)
               .putExtra(CustomerMapActivity.EXTRA_FOCUS_LNG, d.destLng)
               .putExtra(CustomerMapActivity.EXTRA_FOCUS_NAME, safe(d.title))));
      }

      AlertDialog dialog = builder.create();
      dialog.setOnShowListener((dlg) -> {
         dialog.getWindow().setLayout(-1, -2);
         webView.post(() -> {
            webView.onResume();
            webView.setWebViewClient(new WebViewClient() {
               public void onPageFinished(WebView view, String url) {
                  overlayRef[0] = new LiveDeviceOverlay(DeliveryQueueActivity.this, webView)
                        .excluding(d.hasDev ? d.devUuid : null);
                  overlayRef[0].start();
                  // Peta baru selesai memuat -> updateMyPos() baru sekarang benar-benar ada di
                  // halamannya. Dorong posisi TERAKHIR yang sudah diketahui kompas (kalau ada fix
                  // yang datang lebih cepat dari load peta ini) supaya pin "Posisi Anda" langsung
                  // muncul, bukan menunggu fix GPS BERIKUTNYA.
                  DeliveryQueueActivity.this.previewMapWebView = webView;
                  DeliveryQueueActivity.this.pushMyPosToMap();
               }
            });
            webView.loadDataWithBaseURL("https://unpkg.com", html, "text/html", "UTF-8", (String) null);
         });
         if (d.hasDest) {
            this.startCompass(d.destLat, d.destLng);
         }
      });
      dialog.setOnDismissListener((dlg) -> {
         if (overlayRef[0] != null) {
            overlayRef[0].stop();
         }
         webView.stopLoading();
         webView.destroy();
         this.previewMapWebView = null;
         this.stopCompass();
      });
      dialog.show();
   }

   /**
    * Versi PENUH LAYAR showPreviewDialog untuk kurir terpandu — dirender langsung ke dalam
    * guidedPanel (bukan AlertDialog), dilengkapi bar aksi (Detail Order/Selesai, "Selanjutnya"/Trx
    * Baru) di bawah panel Preview. Dipanggil dari updateGuidedPanel setiap kali order berjalan
    * berikutnya berganti.
    */
   private void renderGuidedInline(final PreviewData d) {
      if (this.guidedPanel == null || this.isFinishing() || this.isDestroyed()) return;
      this.teardownGuidedInlinePreview();
      this.guidedPanel.removeAllViews();
      this.guidedPanel.setOrientation(LinearLayout.VERTICAL);
      this.guidedPanel.setVisibility(View.VISIBLE);

      WebView[] webViewOut = new WebView[1];
      final LinearLayout content = this.buildPreviewContent(d, webViewOut, true);
      ScrollView scroll = new ScrollView(this);
      scroll.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1f));
      scroll.addView(content);
      this.guidedPanel.addView(scroll);
      this.updateGuidedElapsedBadge();

      final LinearLayout actionBar = new LinearLayout(this);
      actionBar.setOrientation(LinearLayout.VERTICAL);
      actionBar.setPadding(this.dp(12f), this.dp(8f), this.dp(12f), this.dp(12f));
      actionBar.setBackgroundColor(-1);
      actionBar.setElevation(this.dp(8f));

      LinearLayout row1 = new LinearLayout(this);
      row1.setOrientation(LinearLayout.HORIZONTAL);
      actionBar.addView(row1);
      final long trxId = d.guidedTrxId;
      MaterialButton btnDetail = new MaterialButton(this);
      btnDetail.setText("📋 Detail Order");
      btnDetail.setAllCaps(false);
      btnDetail.setBackgroundTintList(android.content.res.ColorStateList.valueOf(-10193781));
      LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, -2, 1f);
      lp1.setMarginEnd(this.dp(4f));
      lp1.bottomMargin = this.dp(8f);
      btnDetail.setLayoutParams(lp1);
      btnDetail.setOnClickListener((v) -> {
         Transaction t = this.findQueueTrx(trxId);
         if (t != null) this.showOrderDetail(t);
      });
      row1.addView(btnDetail);
      MaterialButton btnDone = new MaterialButton(this);
      btnDone.setText("✅ Selesai");
      btnDone.setAllCaps(false);
      LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, -2, 1f);
      lp2.setMarginStart(this.dp(4f));
      lp2.bottomMargin = this.dp(8f);
      btnDone.setLayoutParams(lp2);
      btnDone.setOnClickListener((v) -> {
         Transaction t = this.findQueueTrx(trxId);
         if (t != null) this.maybeWarnIncompleteThenComplete(t);
      });
      row1.addView(btnDone);

      LinearLayout row2 = new LinearLayout(this);
      row2.setOrientation(LinearLayout.HORIZONTAL);
      actionBar.addView(row2);
      List<Transaction> stops = this.runStops();
      Transaction nextStop = stops.size() > 1 ? stops.get(1) : null;
      LinearLayout.LayoutParams lp3 = new LinearLayout.LayoutParams(0, -2, 1f);
      lp3.setMarginEnd(this.dp(4f));
      row2.addView(this.buildGuidedNextStopCell(nextStop, lp3));
      MaterialButton btnNewTrx = new MaterialButton(this);
      btnNewTrx.setText("➕ Trx Baru");
      btnNewTrx.setAllCaps(false);
      btnNewTrx.setBackgroundTintList(android.content.res.ColorStateList.valueOf(-16553567));
      LinearLayout.LayoutParams lp4 = new LinearLayout.LayoutParams(0, -2, 1f);
      lp4.setMarginStart(this.dp(4f));
      btnNewTrx.setLayoutParams(lp4);
      btnNewTrx.setOnClickListener((v) -> this.launchGuidedJualAirMinum());
      row2.addView(btnNewTrx);
      Transaction guidedStop = this.findQueueTrx(trxId);
      if (guidedStop != null && this.runningIds.contains(trxId) && canReportFailed(guidedStop)) {
         MaterialButton btnFailed = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
         btnFailed.setText(FAILED_RESCHEDULE_LABEL);
         btnFailed.setAllCaps(false);
         btnFailed.setTextColor(FAILED_TEXT_COLOR);
         btnFailed.setStrokeColor(android.content.res.ColorStateList.valueOf(FAILED_TEXT_COLOR));
         btnFailed.setOnClickListener((v) -> {
            Transaction t = this.findQueueTrx(trxId);
            if (canReportFailed(t)) this.startFailedReschedule(t);
         });
         actionBar.addView(btnFailed, new LinearLayout.LayoutParams(-1, -2));
      }
      this.guidedPanel.addView(actionBar);

      final WebView webView = webViewOut[0];
      final String html = buildMiniMapHtml(d.hasDev, d.devLat, d.devLng, safe(d.devName), d.devVehicle, d.devColor,
            d.hasDest, d.destLat, d.destLng, safe(d.destName), this.myVehicleEmoji(), this.myVehicleColor(),
            d.blinkAssigned, this.buildOtherPendingForMap(), this.guidedAutoZoom);
      this.guidedInlineWebView = webView;
      webView.addJavascriptInterface(new GuidedMapBridge(), "Android");
      webView.post(() -> {
         webView.onResume();
         webView.setWebViewClient(new WebViewClient() {
            public void onPageFinished(WebView view, String url) {
               DeliveryQueueActivity.this.guidedInlineOverlay = new LiveDeviceOverlay(DeliveryQueueActivity.this, webView)
                     .excluding(d.hasDev ? d.devUuid : null);
               DeliveryQueueActivity.this.guidedInlineOverlay.start();
               DeliveryQueueActivity.this.previewMapWebView = webView;
               DeliveryQueueActivity.this.pushMyPosToMap();
            }
         });
         webView.loadDataWithBaseURL("https://unpkg.com", html, "text/html", "UTF-8", null);
      });
      if (d.hasDest) this.startCompass(d.destLat, d.destLng);

      // Peta dilebarkan mengisi sisa tinggi layar SETELAH tata letak final diketahui (bar aksi &
      // baris alamat/badge produk punya tinggi variabel) — bukan angka tetap, supaya di layar kecil
      // tetap proporsional dan di layar besar peta tak menyisakan area kosong percuma.
      final android.widget.FrameLayout mapBoxRef = (android.widget.FrameLayout) content.getChildAt(0);
      this.guidedPanel.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
         public void onGlobalLayout() {
            DeliveryQueueActivity.this.guidedPanel.getViewTreeObserver().removeOnGlobalLayoutListener(this);
            int height = DeliveryQueueActivity.this.guidedPanel.getHeight() - actionBar.getHeight()
                  - (content.getHeight() - mapBoxRef.getHeight());
            if (height > mapBoxRef.getHeight()) {
               ViewGroup.LayoutParams lp = mapBoxRef.getLayoutParams();
               lp.height = height;
               mapBoxRef.setLayoutParams(lp);
            }
         }
      });
   }
   private TextView sectionHeader(String text) {
      TextView tv = new TextView(this);
      tv.setText(text);
      tv.setTextSize(12f);
      tv.setTypeface(tv.getTypeface(), android.graphics.Typeface.BOLD);
      tv.setTextColor(0xFF64748B);
      tv.setPadding(this.dp(16f), this.dp(14f), this.dp(16f), this.dp(4f));
      return tv;
   }

   /**
    * Isi ImageView foto lokasi TANPA memblokir dialog: lokal -> decode langsung (cepat); URL server
    * -> unduh di thread lain lalu tempel begitu selesai. Beda dengan dulu (Toast + dialog terpisah
    * yang menunggu unduhan sebelum tampil), sekarang Preview-nya sudah terbuka duluan dan fotonya
    * menyusul - konsisten dengan Peta+Kompas yang juga tampil seketika.
    */
   /**
    * @param photoBox    wadah foto + overlay kompas
    * @param keepForCompass true bila chip arah menempel di wadah itu — wadahnya TIDAK boleh
    *                       disembunyikan walau fotonya tak ada, kalau tidak panduan arahnya ikut
    *                       hilang. Tingginya dikecilkan supaya tak menyisakan kotak abu-abu besar.
    */
   private void resolvePreviewPhoto(PreviewData d, ImageView photoView, TextView tvNoPhoto,
         android.widget.FrameLayout photoBox, boolean keepForCompass) {
      Runnable hidePhoto = () -> {
         photoView.setVisibility(View.GONE);
         tvNoPhoto.setVisibility(View.VISIBLE);
         if (keepForCompass) {
            ViewGroup.LayoutParams lp = photoBox.getLayoutParams();
            lp.height = this.dp(64f);
            photoBox.setLayoutParams(lp);
         } else {
            photoBox.setVisibility(View.GONE);
         }
      };
      String local = d.photoLocalPath;
      if (local != null && !local.isEmpty() && (new File(local)).exists()) {
         Bitmap bmp = BitmapUtils.decodeForScreen(this, local);
         if (bmp != null) {
            photoView.setImageBitmap(bmp);
            photoView.setOnClickListener((v) -> this.showFullScreenPhotoQueue(local));
            return;
         }
      }
      String url = d.photoUrl;
      if (url == null || url.isEmpty()) {
         hidePhoto.run();
         return;
      }
      String name = "preview_" + Integer.toHexString(String.valueOf(d.destName).hashCode()) + "_" + Integer.toHexString(url.hashCode()) + ".jpg";
      (new Thread(() -> {
         File f = BitmapUtils.downloadToCache(this.getApplicationContext(), url, name);
         this.runOnUiThread(() -> {
            if (this.isFinishing() || this.isDestroyed()) return;
            if (f == null) {
               hidePhoto.run();
            } else {
               Bitmap bmp = BitmapUtils.decodeForScreen(this, f.getAbsolutePath());
               if (bmp != null) {
                  photoView.setImageBitmap(bmp);
                  String path = f.getAbsolutePath();
                  photoView.setOnClickListener((v) -> this.showFullScreenPhotoQueue(path));
               } else {
                  hidePhoto.run();   // gambar rusak/tak bisa di-decode: jalur ketiga, mudah terlewat
               }
            }
         });
      })).start();
   }

   /** Unduh (cache) lalu tampilkan layar penuh foto dari server — tombol 🖼 di "Cek Order yang Diambil". */
   private void previewRemotePhoto(String url, String key) {
      Toast.makeText(this, "Memuat foto…", Toast.LENGTH_SHORT).show();
      String name = "take_" + Integer.toHexString(String.valueOf(key).hashCode()) + "_" + Integer.toHexString(url.hashCode()) + ".jpg";
      (new Thread(() -> {
         File f = BitmapUtils.downloadToCache(this.getApplicationContext(), url, name);
         this.runOnUiThread(() -> {
            if (this.isFinishing() || this.isDestroyed()) return;
            if (f == null) Toast.makeText(this, "Foto tidak dapat dimuat — periksa koneksi.", Toast.LENGTH_SHORT).show();
            else this.showFullScreenPhotoQueue(f.getAbsolutePath());
         });
      })).start();
   }

   private void showFullScreenPhotoQueue(String path) {
      Bitmap bmp = BitmapUtils.decodeForScreen(this, path);
      if (bmp == null) {
         Toast.makeText(this, "Foto tidak dapat dimuat", 0).show();
      } else {
         ImageView iv = new ImageView(this);
         iv.setImageBitmap(bmp);
         iv.setScaleType(ScaleType.FIT_CENTER);
         iv.setBackgroundColor(-16777216);
         iv.setAdjustViewBounds(true);
         Dialog dialog = new Dialog(this, 16973834);
         dialog.setContentView(iv, new ViewGroup.LayoutParams(-1, -1));
         iv.setOnClickListener((v) -> dialog.dismiss());
         dialog.show();
      }
   }

   private void claimOpenDispatchThenRun(Transaction t) {
      this.claimOpenDispatch(t, true);
   }

   private void claimOpenDispatchOnly(Transaction t) {
      this.claimOpenDispatch(t, false);
   }

   // ============================ Ambil Alih massal (Tab 2 & Tab 3) ============================

   /**
    * Masuk mode pilih-banyak. Dipicu tekan-tahan sebuah kartu, konvensi yang sama dengan
    * mode-pilih rute di Tab 1 supaya kurir tak perlu mempelajari dua gestur berbeda.
    *
    * @param open true = Tab 3 (Pesanan Terbuka), false = Tab 2 (Perangkat Lain)
    */
   private void enterClaimSelect(boolean open) {
      if (!this.syncCfg().isEnrolled()) {
         Toast.makeText(this, "Perangkat belum terhubung ke server.", 1).show();
         return;
      }
      if (open) {
         this.claimSelectOpen = true;
         this.claimSelectedOpen.clear();
      } else {
         this.claimSelectOther = true;
         this.claimSelectedOther.clear();
      }
      this.updateClaimSelectUi(open);
      Toast.makeText(this, "Pilih order → Ambil Alih sekaligus", 0).show();
   }

   private void exitClaimSelect(boolean open) {
      if (open) {
         this.claimSelectOpen = false;
         this.claimSelectedOpen.clear();
         if (this.openDispatchAdapter != null) {
            this.openDispatchAdapter.notifyDataSetChanged();
         }
      } else {
         this.claimSelectOther = false;
         this.claimSelectedOther.clear();
         if (this.otherDevicesAdapter != null) {
            this.otherDevicesAdapter.notifyDataSetChanged();
         }
      }
      this.updateClaimSelectUi(open);
   }

   private android.widget.CheckBox cbClaimAllOther, cbClaimAllOpen;
   private boolean syncingClaimAll;

   /** Kotak "Semua" di bar mode-pilih Perangkat Lain / Pesanan Terbuka (cermin bar Antrian Saya):
    *  centang = pilih semua kartu yang TAMPIL (hasil filter), lepas = lepas yang tampil saja. */
   private android.widget.CheckBox addSelectAllBox(TextView countLabel, boolean open) {
      if (countLabel == null || !(countLabel.getParent() instanceof LinearLayout)) return null;
      LinearLayout bar = (LinearLayout) countLabel.getParent();
      android.widget.CheckBox cb = new android.widget.CheckBox(this);
      cb.setText("Semua");
      bar.addView(cb, bar.indexOfChild(countLabel));
      cb.setOnCheckedChangeListener((b, on) -> {
         if (this.syncingClaimAll) return;
         // Hanya kartu yang TAMPIL yang ikut dicentang/dilepas; pilihan yang tersaring tetap (KeepSelection).
         if (open) {
            KeepSelection.setVisible(this.claimSelectedOpen, this.visibleOpenIds(), on);
            if (this.openDispatchAdapter != null) this.openDispatchAdapter.notifyDataSetChanged();
         } else {
            // 🚚 Sedang diantar ikut terpilih (untuk 📢 Broadcast); Ambil Alih/Lepas/Alihkan/Void melewatinya.
            KeepSelection.setVisible(this.claimSelectedOther, this.visibleOtherUuids(), on);
            if (this.otherDevicesAdapter != null) this.otherDevicesAdapter.notifyDataSetChanged();
         }
         this.updateClaimSelectUi(open);
      });
      return cb;
   }

   private List<Long> visibleOpenIds() {
      List<Long> out = new ArrayList<>();
      if (this.openDispatchAdapter != null) for (Transaction t : this.openDispatchAdapter.data) out.add(t.getId());
      return out;
   }

   private List<String> visibleOtherUuids() {
      List<String> out = new ArrayList<>();
      if (this.otherDevicesAdapter != null) for (JSONObject o : this.otherDevicesAdapter.data) {
         String u = o.optString("uuid", "");
         if (!u.isEmpty()) out.add(u);
      }
      return out;
   }

   private TextView claimClearOther, claimClearOpen;

   /** "✕ Hapus pilihan" di bar mode-pilih Tab 2/3: kosongkan pilihan tapi tetap di mode pilih
    *  ("Batal" = keluar mode). Pilihan bertahan walau kata cari berubah, jadi perlu jalan jelas. */
   private TextView addClearSelLink(TextView countLabel, boolean open) {
      if (countLabel == null || !(countLabel.getParent() instanceof LinearLayout)) return null;
      LinearLayout bar = (LinearLayout) countLabel.getParent();
      TextView tv = new TextView(this);
      tv.setText(KeepSelection.CLEAR_LABEL);
      tv.setTextSize(12f);
      tv.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
      int pad = Math.round(6 * this.getResources().getDisplayMetrics().density);
      tv.setPadding(pad, pad, pad, pad);
      tv.setVisibility(View.GONE);
      tv.setOnClickListener((v) -> {
         if (open) {
            this.claimSelectedOpen.clear();
            if (this.openDispatchAdapter != null) this.openDispatchAdapter.notifyDataSetChanged();
         } else {
            this.claimSelectedOther.clear();
            if (this.otherDevicesAdapter != null) this.otherDevicesAdapter.notifyDataSetChanged();
         }
         this.updateClaimSelectUi(open);
      });
      bar.addView(tv, bar.indexOfChild(countLabel) + 1);
      return tv;
   }

   private void updateClaimSelectUi(boolean open) {
      android.widget.CheckBox all = open ? this.cbClaimAllOpen : this.cbClaimAllOther;
      if (all != null) {
         boolean every = open ? KeepSelection.allVisibleSelected(this.claimSelectedOpen, this.visibleOpenIds())
               : KeepSelection.allVisibleSelected(this.claimSelectedOther, this.visibleOtherUuids());
         this.syncingClaimAll = true;
         all.setChecked(every);
         this.syncingClaimAll = false;
      }
      View bar = open ? this.barClaimOpen : this.barClaimOther;
      TextView label = open ? this.tvClaimOpenCount : this.tvClaimOtherCount;
      boolean on = open ? this.claimSelectOpen : this.claimSelectOther;
      int n = open ? this.claimSelectedOpen.size() : this.claimSelectedOther.size();
      if (bar != null) {
         bar.setVisibility(on ? 0 : 8);
      }
      if (label != null) {
         int hidden = open ? KeepSelection.hiddenCount(this.claimSelectedOpen, this.visibleOpenIds())
               : KeepSelection.hiddenCount(this.claimSelectedOther, this.visibleOtherUuids());
         label.setText(KeepSelection.label(n, hidden));
      }
      TextView clear = open ? this.claimClearOpen : this.claimClearOther;
      if (clear != null) clear.setVisibility(on && n > 0 ? View.VISIBLE : View.GONE);
      this.refreshClaimSummary(open);
   }

   /** Ringkasan Tab 2/3: mode-pilih = total galon & produk order terpilih yang tampil (sasaran aksi), selain itu semua yang tampil. */
   private void refreshClaimSummary(boolean open) {
      TextView tv = open ? this.tvOpenSummary : this.tvOtherSummary;
      boolean selecting = open ? this.claimSelectOpen : this.claimSelectOther;
      int picked = 0, shown, raw, galon = 0;
      List<List<Object[]>> rows = new ArrayList<>();
      if (open) {
         if (this.openDispatchAdapter == null) return;
         shown = this.openDispatchAdapter.data.size();
         raw = this.openDispatchAdapter.rawData.size();
         // Mode pilih: sasaran aksi = SEMUA yang terpilih (juga yang tersaring), selain itu yang tampil.
         for (Transaction t : selecting ? this.openDispatchAdapter.rawData : this.openDispatchAdapter.data) {
            if (selecting && !this.claimSelectedOpen.contains(t.getId())) continue;
            picked++;
            galon += Math.max(0, t.getJumlahGalon());
            if (!DeliveryPlanner.isPickupOnly(t)) rows.add(this.typedRows(t));
         }
      } else {
         if (this.otherDevicesAdapter == null) return;
         shown = this.otherDevicesAdapter.data.size();
         raw = this.otherDevicesAdapter.rawData.size();
         for (JSONObject o : selecting ? this.otherDevicesAdapter.rawData : this.otherDevicesAdapter.data) {
            if (selecting && !this.claimSelectedOther.contains(o.optString("uuid", ""))) continue;
            picked++;
            galon += Math.max(0, o.optInt("galon", 0));
            if (!o.optBoolean("pickup_only", false)) rows.add(this.typedRows(o));
         }
      }
      this.setTabSummary(tv, shown, raw, galon);
      if (selecting && tv != null && raw > 0) tv.setText(picked + " order dipilih" + galonSuffix(galon));
      this.setTabSummaryBadges(tv, rows);
   }

   /** Ketuk kartu saat mode-pilih aktif → masuk/keluar pilihan. */
   private void toggleClaimOther(String trxUuid) {
      if (trxUuid == null || trxUuid.isEmpty()) {
         return;
      }
      if (!this.claimSelectedOther.remove(trxUuid)) {
         this.claimSelectedOther.add(trxUuid);
      }
      this.updateClaimSelectUi(false);
   }

   private void toggleClaimOpen(long id) {
      if (!this.claimSelectedOpen.remove(id)) {
         this.claimSelectedOpen.add(id);
      }
      this.updateClaimSelectUi(true);
   }

   private void confirmBulkClaimOther() {
      // Snapshot pemilik SAAT INI per order: klaim memakainya sebagai syarat optimistic-locking,
      // jadi order yang keburu berpindah ditolak server alih-alih direbut diam-diam.
      java.util.LinkedHashMap<String, String> picked = new java.util.LinkedHashMap<>();
      int delivering = 0;
      for (JSONObject o : this.otherDevicesAdapter.rawData) {   // semua terpilih, juga yang tersaring
         String uuid = o.optString("uuid", "");
         if (uuid.isEmpty() || !this.claimSelectedOther.contains(uuid)) continue;
         // 🚚 Sedang diantar (dipilih untuk broadcast, atau keburu dijalankan kurirnya) tak ikut diklaim — kecuali Admin.
         if (isBeingDelivered(o) && !this.isAdminUser()) {
            delivering++;
            continue;
         }
         picked.put(uuid, o.optString("routed_uuid", ""));
      }
      if (picked.isEmpty()) {
         Toast.makeText(this, delivering > 0 ? "🚚 Order terpilih sedang diantar — tidak bisa diambil alih."
               : "Belum ada order yang dipilih.", 0).show();
         return;
      }
      (new AlertDialog.Builder(this))
            .setTitle("Ambil alih " + picked.size() + " order?")
            .setMessage("Semua order ini pindah ke Antrian Saya. Kurir yang memegangnya sekarang "
                  + "akan kehilangan order tersebut dari antriannya."
                  + (delivering > 0 ? "\n\n🚚 " + delivering + " order terpilih sedang diantar — tidak ikut diambil alih." : "")
                  + (this.isAdminUser() ? "\n\n⛔ Order yang sedang diantar tetap diambil (Admin); kurir lamanya diberi notifikasi JANGAN DIANTAR." : ""))
            .setPositiveButton("Ambil Alih", (d, w) -> this.runBulkClaim(picked, false))
            .setNegativeButton("Batal", (DialogInterface.OnClickListener)null)
            .show();
   }

   /** "Aksi ⋮" mode-pilih tab Pesanan Terbuka: 🗑️ Void order terpilih (persetujuan). */
   private void showOpenSelectionActions(View anchor) {
      List<String[]> items = new ArrayList<>();
      for (Transaction t : this.openDispatchAdapter.rawData) {   // semua terpilih, juga yang tersaring
         if (t != null && this.claimSelectedOpen.contains(t.getId())) items.add(new String[]{this.trxUuid(t), safe(t.getCustomerName())});
      }
      if (items.isEmpty()) {
         Toast.makeText(this, "Belum ada order yang dipilih.", 0).show();
         return;
      }
      PopupMenu menu = new PopupMenu(this, anchor);
      if (this.currentUserIsAdmin()) {
         menu.getMenu().add(0, 2, 0, "📲 Alihkan " + items.size() + " order ke perangkat lain");
      }
      menu.getMenu().add(0, 3, 1, "🕒 Jadwalkan Ulang " + items.size() + " order");
      menu.getMenu().add(0, 1, 2, "🗑️ Void " + items.size() + " order (persetujuan)");
      menu.setOnMenuItemClickListener((item) -> {
         if (item.getItemId() == 3) {
            this.startBulkPostpone(items, numberedItemNames(items), () -> {
               this.exitClaimSelect(true);
               this.loadData();
            });
            return true;
         }
         if (item.getItemId() == 2) {
            java.util.LinkedHashMap<String, String[]> picked = new java.util.LinkedHashMap<>();
            for (String[] it : items) {
               if (it[0] != null && !it[0].isEmpty()) picked.put(it[0], new String[]{"", it[1]});
            }
            this.pickOpenForwardTarget(picked);
            return true;
         }
         DeliveryVoidDialog.showBulk(this, items, () -> {
            this.exitClaimSelect(true);
            this.loadData();
         });
         return true;
      });
      this.addBroadcastSelectionItem(menu, true, this.selectedBroadcastUuids(true));
      menu.show();
   }

   private boolean currentUserIsAdmin() {
      long uid = (new SettingsDao(DatabaseHelper.getInstance(this))).getCurrentUserId();
      if (uid <= 0L) return false;
      User u = (new UserDao(DatabaseHelper.getInstance(this))).getById(uid);
      return u != null && u.isAdmin();
   }

   /** Admin: pindahkan Pesanan Terbuka ke antrian perangkat lain. Tanpa from_device_uuid, server menolak
    *  order yang keburu diklaim perangkat lain. */
   private void pickOpenForwardTarget(java.util.LinkedHashMap<String, String[]> picked) {
      if (picked.isEmpty()) {
         Toast.makeText(this, "Order belum tersinkron ke server. Coba lagi sebentar.", 1).show();
         return;
      }
      SyncSettings cfg = this.syncCfg();
      String myUuid = cfg.getDeviceUuid();
      List<String[]> devs = new ArrayList<>();
      try {
         JSONArray arr = new JSONArray(cfg.getDeviceRoster());
         for (int i = 0; i < arr.length(); ++i) {
            JSONObject d = arr.optJSONObject(i);
            if (d == null) continue;
            String u = d.optString("uuid", "");
            if (!u.isEmpty() && !u.equals(myUuid)) devs.add(new String[]{u, d.optString("name", "Perangkat")});
         }
      } catch (Exception ignored) {
      }
      if (devs.isEmpty()) {
         Toast.makeText(this, "Belum ada perangkat delivery lain di roster. Coba sinkron dulu.", 1).show();
         return;
      }
      String[] names = new String[devs.size()];
      for (int i = 0; i < devs.size(); ++i) names[i] = devs.get(i)[1];
      (new AlertDialog.Builder(this)).setTitle("Alihkan " + picked.size() + " order ke perangkat mana?")
            .setItems(names, (dx, which) -> {
               String[] tg = devs.get(which);
               StringBuilder list = new StringBuilder();
               int n = 0;
               for (String[] v : picked.values()) list.append(++n).append(". ").append(v[1]).append('\n');
               (new AlertDialog.Builder(this)).setTitle("Alihkan ke \"" + tg[1] + "\"?")
                     .setMessage(picked.size() + " order keluar dari Pesanan Terbuka dan masuk antrian \"" + tg[1] + "\".\n\n" + list.toString().trim())
                     .setPositiveButton("Alihkan", (d, w) -> this.runBulkForwardOther(picked, tg[0], tg[1], true))
                     .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).show();
            })
            .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).show();
   }

   /** "Aksi ⋮" mode-pilih tab Perangkat Lain — cermin Aksi massal Antrian Saya: Alihkan ke perangkat
    *  lain / sesuai wilayah. Tiap order lewat /api/delivery/route + from_device_uuid (pemegang yang
    *  dilihat), jadi order yang keburu pindah / sedang diantar ditolak server. */
   private void showOtherSelectionActions(View anchor) {
      java.util.LinkedHashMap<String, String[]> picked = new java.util.LinkedHashMap<>();
      int delivering = 0;
      for (JSONObject o : this.otherDevicesAdapter.rawData) {   // semua terpilih, juga yang tersaring
         String uuid = o.optString("uuid", "");
         if (uuid.isEmpty() || !this.claimSelectedOther.contains(uuid)) continue;
         // 🚚 Sedang diantar: hanya ikut 📢 Broadcast, tidak ikut Lepas/Alihkan/Void (server menolaknya juga) — kecuali Admin (Alihkan paksa).
         if (isBeingDelivered(o) && !this.isAdminUser()) {
            delivering++;
            continue;
         }
         picked.put(uuid, new String[]{otherHolderUuid(o), o.optString("name", "")});
      }
      List<String> broadcast = this.selectedBroadcastUuids(false);
      if (picked.isEmpty() && broadcast.isEmpty()) {
         Toast.makeText(this, "Belum ada order yang dipilih.", 0).show();
         return;
      }
      PopupMenu menu = new PopupMenu(this, anchor);
      if (delivering > 0) {
         menu.getMenu().add(0, 5, 0, "🚚 " + delivering + " order sedang diantar — hanya ikut Broadcast").setEnabled(false);
      }
      if (!picked.isEmpty()) {
         menu.getMenu().add(0, 4, 0, "🔓 Lepas " + picked.size() + " order (jadi Pesanan Terbuka)");
         menu.getMenu().add(0, 1, 1, "📲 Alihkan " + picked.size() + " order ke perangkat lain");
         menu.getMenu().add(0, 2, 2, "🧭 Alihkan " + picked.size() + " order sesuai wilayahnya");
         menu.getMenu().add(0, 6, 3, "🕒 Jadwalkan Ulang " + picked.size() + " order");
         menu.getMenu().add(0, 3, 4, "🗑️ Void " + picked.size() + " order (persetujuan)");
      }
      menu.setOnMenuItemClickListener((item) -> {
         if (item.getItemId() == 5) return true;
         if (item.getItemId() == 6) {
            List<String[]> items = new ArrayList<>();
            for (Map.Entry<String, String[]> e : picked.entrySet()) items.add(new String[]{e.getKey(), safe(e.getValue()[1])});
            this.startBulkPostpone(items, numberedItemNames(items), () -> {
               this.exitClaimSelect(false);
               this.loadOtherDevices();
            });
            return true;
         }
         if (item.getItemId() == 4) {
            StringBuilder names = new StringBuilder();
            int i = 0;
            for (String[] v : picked.values()) names.append(++i).append(". ").append(v[1]).append('\n');
            (new AlertDialog.Builder(this)).setTitle("Lepas " + picked.size() + " order?")
                  .setMessage("Order terpilih keluar dari antrian perangkat pemegangnya dan menjadi PESANAN TERBUKA — perangkat mana pun bisa mengklaimnya.\n\n" + names.toString().trim())
                  .setPositiveButton("Lepas Semua", (d, w) -> this.runBulkOpenOther(picked))
                  .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).show();
            return true;
         }
         if (item.getItemId() == 3) {
            List<String[]> items = new ArrayList<>();
            for (Map.Entry<String, String[]> e : picked.entrySet()) items.add(new String[]{e.getKey(), e.getValue()[1]});
            DeliveryVoidDialog.showBulk(this, items, () -> {
               this.exitClaimSelect(false);
               this.loadOtherDevices();
            });
            return true;
         }
         if (item.getItemId() == 2) {
            (new AlertDialog.Builder(this)).setTitle("Alihkan " + picked.size() + " order sesuai wilayah?")
                  .setMessage("Tiap order dikirim ke perangkat pemilik wilayahnya.")
                  .setPositiveButton("Alihkan", (d, w) -> this.runBulkForwardOther(picked, "__wilayah__", "wilayah masing-masing"))
                  .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).show();
            return true;
         }
         SyncSettings cfg = this.syncCfg();
         String myUuid = cfg.getDeviceUuid();
         List<String[]> devs = new ArrayList<>();
         try {
            JSONArray arr = new JSONArray(cfg.getDeviceRoster());
            for (int i = 0; i < arr.length(); ++i) {
               JSONObject d = arr.optJSONObject(i);
               if (d == null) continue;
               String u = d.optString("uuid", "");
               if (!u.isEmpty() && !u.equals(myUuid)) devs.add(new String[]{u, d.optString("name", "Perangkat")});
            }
         } catch (Exception ignored) {
         }
         if (devs.isEmpty()) {
            Toast.makeText(this, "Belum ada perangkat delivery lain di roster. Coba sinkron dulu.", 1).show();
            return true;
         }
         String[] names = new String[devs.size()];
         for (int i = 0; i < devs.size(); ++i) names[i] = devs.get(i)[1];
         (new AlertDialog.Builder(this)).setTitle("Alihkan " + picked.size() + " order ke perangkat mana?")
               .setItems(names, (dx, which) -> {
                  String[] tg = devs.get(which);
                  (new AlertDialog.Builder(this)).setTitle("Alihkan ke \"" + tg[1] + "\"?")
                        .setMessage(picked.size() + " order dipindahkan ke antrian \"" + tg[1] + "\".")
                        .setPositiveButton("Alihkan Semua", (d, w) -> this.runBulkForwardOther(picked, tg[0], tg[1]))
                        .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).show();
               })
               .setNegativeButton("Batal", (DialogInterface.OnClickListener) null).show();
         return true;
      });
      this.addBroadcastSelectionItem(menu, false, broadcast);
      menu.show();
   }

   /** 🔓 Lepas massal dari tab Perangkat Lain: /api/delivery/open + from_device_uuid (pemegang yang
    *  dilihat) per order — order yang keburu pindah (409) / sedang diantar ditolak server & dilaporkan.
    *  Batas server 20 aksi/menit: begitu 429, sisanya dilaporkan belum diproses. */
   private void runBulkOpenOther(java.util.LinkedHashMap<String, String[]> picked) {
      SyncSettings cfg = this.syncCfg();
      if (!cfg.isEnrolled()) {
         Toast.makeText(this, "Perangkat belum terhubung ke server.", 1).show();
         return;
      }
      android.app.ProgressDialog wait = new android.app.ProgressDialog(this);
      wait.setMessage("Melepas " + picked.size() + " order…");
      wait.setCancelable(false);
      wait.show();
      (new Thread(() -> {
         int ok = 0;
         List<String> fails = new ArrayList<>();
         boolean limited = false;
         for (Map.Entry<String, String[]> e : picked.entrySet()) {
            String name = e.getValue()[1];
            if (limited) {
               fails.add(name + ": belum diproses (batas 20 aksi/menit)");
               continue;
            }
            try {
               JSONObject body = new JSONObject();
               body.put("transaction_uuid", e.getKey());
               body.put("from_device_uuid", e.getValue()[0]);
               (new SyncApi(cfg)).openDispatch(body);
               ok++;
            } catch (SyncApi.SyncException se) {
               if (se.code == 429) {
                  limited = true;
                  fails.add(name + ": belum diproses (batas 20 aksi/menit)");
               } else {
                  String m = extractRouteErrorMessage(se.body);
                  fails.add(name + ": " + (m != null ? m : "ditolak (kode " + se.code + ")"));
               }
            } catch (Exception ex) {
               fails.add(name + ": gagal — periksa koneksi");
            }
         }
         final int okF = ok;
         this.runOnUiThread(() -> {
            if (this.isFinishing() || this.isDestroyed()) return;
            try { wait.dismiss(); } catch (Exception ignored) {}
            StringBuilder sb = new StringBuilder(okF + " order dilepas jadi Pesanan Terbuka.");
            if (!fails.isEmpty()) {
               sb.append("\n\nTidak diproses (").append(fails.size()).append("):");
               for (String f : fails) sb.append("\n• ").append(f);
            }
            (new AlertDialog.Builder(this)).setTitle("Lepas Massal").setMessage(sb.toString())
                  .setPositiveButton("OK", (DialogInterface.OnClickListener) null).show();
            this.exitClaimSelect(false);
            SyncScheduler.syncNow(this.getApplicationContext());
            this.loadData();
            this.loadOtherDevices();
         });
      })).start();
   }

   private void runBulkForwardOther(java.util.LinkedHashMap<String, String[]> picked, String targetUuid, String targetName) {
      this.runBulkForwardOther(picked, targetUuid, targetName, false);
   }

   private void runBulkForwardOther(java.util.LinkedHashMap<String, String[]> picked, String targetUuid, String targetName, boolean open) {
      SyncSettings cfg = this.syncCfg();
      android.app.ProgressDialog wait = new android.app.ProgressDialog(this);
      wait.setMessage("Mengalihkan " + picked.size() + " order…");
      wait.setCancelable(false);
      wait.show();
      (new Thread(() -> {
         int ok = 0;
         StringBuilder fail = new StringBuilder();
         for (Map.Entry<String, String[]> e : picked.entrySet()) {
            String holder = e.getValue()[0];
            if (holder.equals(targetUuid)) continue;
            try {
               JSONObject body = new JSONObject();
               body.put("transaction_uuid", e.getKey());
               body.put("target_device_uuid", targetUuid);
               if (!holder.isEmpty()) body.put("from_device_uuid", holder);
               (new SyncApi(cfg)).routeDelivery(body);
               ok++;
            } catch (SyncApi.SyncException se) {
               String m = extractRouteErrorMessage(se.body);
               fail.append("\n• ").append(e.getValue()[1]).append(": ").append(m != null ? m : "kode " + se.code);
            } catch (Exception ex) {
               fail.append("\n• ").append(e.getValue()[1]).append(": gagal koneksi");
            }
         }
         final int okF = ok;
         final String failF = fail.toString();
         this.runOnUiThread(() -> {
            if (this.isFinishing() || this.isDestroyed()) return;
            wait.dismiss();
            this.exitClaimSelect(open);
            SyncScheduler.syncNow(this.getApplicationContext());
            this.loadData();
            String msg = okF + " order dialihkan ke " + targetName + "." + (failF.isEmpty() ? "" : "\n\nGagal:" + failF);
            (new AlertDialog.Builder(this)).setTitle("Alihkan Massal").setMessage(msg)
                  .setPositiveButton("OK", (DialogInterface.OnClickListener) null).show();
         });
      })).start();
   }

   private void confirmBulkClaimOpen() {
      java.util.LinkedHashMap<String, String> picked = new java.util.LinkedHashMap<>();
      for (Transaction t : this.openDispatchAdapter.rawData) {   // semua terpilih, juga yang tersaring
         if (this.claimSelectedOpen.contains(t.getId())) {
            String uuid = this.dao.getSyncUuidById(t.getId());
            if (uuid != null && !uuid.isEmpty()) {
               // Pesanan Terbuka tak bertuan → syarat pemilik dikirim KOSONG, sama dengan klaim
               // satuan; server menolak bila ternyata sudah ada yang mengambil duluan.
               picked.put(uuid, "");
            }
         }
      }
      if (picked.isEmpty()) {
         Toast.makeText(this, "Belum ada order yang dipilih.", 0).show();
         return;
      }
      (new AlertDialog.Builder(this))
            .setTitle("Ambil alih " + picked.size() + " Pesanan Terbuka?")
            .setMessage("Semua order ini masuk Antrian Saya. Perangkat lain tidak bisa mengambilnya "
                  + "lagi setelah ini.")
            .setPositiveButton("Ambil Alih", (d, w) -> this.runBulkClaim(picked, true))
            .setNegativeButton("Batal", (DialogInterface.OnClickListener)null)
            .show();
   }

   /**
    * Klaim beberapa order berurutan lewat endpoint klaim yang SAMA dengan klaim satuan.
    *
    * <p>Sengaja satu per satu, bukan satu panggilan borongan: servernya memakai UPDATE bersyarat
    * per order supaya order yang keburu diambil rekan ditolak. Menggabungkannya jadi satu
    * transaksi borongan akan memaksa pilihan "semua atau tidak sama sekali" — padahal yang benar
    * di lapangan adalah mengambil yang masih bisa diambil, lalu melaporkan sisanya.
    *
    * @param picked uuid transaksi → uuid pemilik yang diharapkan ("" = tak bertuan)
    */
   private void runBulkClaim(java.util.LinkedHashMap<String, String> picked, boolean open) {
      SyncSettings cfg = this.syncCfg();
      android.app.ProgressDialog wait = new android.app.ProgressDialog(this);
      wait.setMessage("Mengambil alih " + picked.size() + " order...");
      wait.setCancelable(false);
      wait.show();

      (new Thread(() -> {
         int ok = 0;
         int fail = 0;
         int awaiting = 0;
         for (java.util.Map.Entry<String, String> e : picked.entrySet()) {
            try {
               JSONObject body = new JSONObject();
               body.put("transaction_uuid", e.getKey());
               body.put("expected_device_uuid", e.getValue() != null ? e.getValue() : "");
               (new SyncApi(cfg)).claimDelivery(body);
               ok++;
            } catch (Exception ex) {
               if (ClaimRequests.isNeedsApproval(ex)) awaiting++; else fail++;
            }
         }
         final int okF = ok;
         final int failF = fail;
         final int awaitingF = awaiting;
         this.runOnUiThread(() -> {
            try { wait.dismiss(); } catch (Throwable ignored) {}
            if (this.isFinishing() || this.isDestroyed()) {
               return;
            }
            this.exitClaimSelect(open);
            String msg = okF + " order masuk Antrian Saya"
                  + (awaitingF > 0 ? " \u00b7 \u23f3 " + awaitingF + " menunggu persetujuan pemilik antrean" : "")
                  + (failF > 0 ? " \u00b7 " + failF + " gagal (mungkin sudah diambil rekan)" : ".");
            Toast.makeText(this, msg, 1).show();
            com.crowja.damiupos.sync.SyncScheduler.syncNow(this.getApplicationContext());
            this.loadOtherDevices();
            this.loadData();
         });
      })).start();
   }

   private void confirmAmbilAlih(Transaction t) {
      (new AlertDialog.Builder(this)).setTitle("Ambil alih pesanan ini?").setMessage("\"" + safe(t.getCustomerName()) + "\" akan masuk Antrian Saya. Perangkat lain tidak bisa mengambilnya lagi setelah ini.").setPositiveButton("Ambil Alih", (d, w) -> this.claimOpenDispatchOnly(t)).setNegativeButton("Batal", (DialogInterface.OnClickListener)null).show();
   }

   private void claimOpenDispatch(Transaction t, boolean thenRun) {
      this.claimOpenDispatch(t, thenRun, null);
   }

   /** @param onClaimed (opsional) dijalankan di thread UI setelah klaim sukses dan order sudah milik HP ini secara lokal. */
   private void claimOpenDispatch(Transaction t, boolean thenRun, @Nullable Runnable onClaimed) {
      this.claimOpenDispatch(t, thenRun, onClaimed, null);
   }

   /** @param onFailed (opsional) dijalankan di thread UI bila klaim tidak jadi (gagal / belum terhubung / tanpa uuid). */
   private void claimOpenDispatch(Transaction t, boolean thenRun, @Nullable Runnable onClaimed, @Nullable Runnable onFailed) {
      SyncSettings cfg = this.syncCfg();
      if (!cfg.isEnrolled()) {
         Toast.makeText(this, "Perangkat belum terhubung ke server.", 1).show();
         if (onFailed != null) onFailed.run();
      } else {
         String trxUuid = this.dao.getSyncUuidById(t.getId());
         if (trxUuid != null && !trxUuid.isEmpty()) {
            (new Thread(() -> {
               String okMsg = null;
               String errMsg = null;

               try {
                  JSONObject body = new JSONObject();
                  body.put("transaction_uuid", trxUuid);
                  body.put("expected_device_uuid", "");
                  JSONObject r = (new SyncApi(cfg)).claimDelivery(body);
                  okMsg = r.optString("message", thenRun ? "Order diklaim ke perangkat ini." : "Order diambil alih — masuk Antrian Saya.");
               } catch (SyncApi.SyncException var10) {
                  SyncApi.SyncException se = var10;

                  try {
                     errMsg = (new JSONObject(se.body)).optString("message", (String)null);
                  } catch (Exception var9) {
                  }

                  if (errMsg == null) {
                     errMsg = "Gagal mengklaim (kode " + var10.code + ").";
                  }
               } catch (Exception var11) {
                  errMsg = "Gagal mengklaim — periksa koneksi internet.";
               }

               final String okMsgF = okMsg;
               final String errMsgF = errMsg;
               this.runOnUiThread(() -> {
                  if (!this.isFinishing() && !this.isDestroyed()) {
                     if (okMsgF != null) {
                        Toast.makeText(this, okMsgF, 0).show();
                        this.dao.markClaimedLocally(t.getId(), cfg.getDeviceUuid());
                        SyncScheduler.syncNow(this.getApplicationContext());
                        if (this.tabs != null) {
                           this.tabs.selectTab(this.tabs.getTabAt(0));
                        }

                        this.loadData();
                        if (thenRun) {
                           this.doStartRun(t);
                        }
                        if (onClaimed != null) {
                           onClaimed.run();
                        }
                     } else {
                        Toast.makeText(this, errMsgF, 1).show();
                        this.loadData();
                        if (onFailed != null) onFailed.run();
                     }

                  }
               });
            })).start();
         } else {
            Toast.makeText(this, "Order ini belum punya identitas server. Coba muat ulang.", 1).show();
            if (onFailed != null) onFailed.run();
         }
      }
   }

   private static String orderSummary(Transaction t) {
      return orderSummary(t, true);
   }

   private static String orderSummary(Transaction t, boolean includeOngkir) {
      if ("KEMBALI".equals(t.getType())) {
         return "↩ Pickup • " + t.getJumlahGalon() + " galon kembali";
      } else if (!includeOngkir) {
         return t.getJumlahGalon() + " galon: Rp " + formatRupiah(t.getTotalHarga());
      } else {
         StringBuilder sb = new StringBuilder();
         sb.append(t.getJumlahGalon()).append(" galon");
         sb.append(" • Rp ").append(formatRupiah(t.getTotalHarga()));
         if (t.getOngkir() > (double)0.0F) {
            sb.append(" (ongkir Rp ").append(formatRupiah(t.getOngkir())).append(")");
         }

         return sb.toString();
      }
   }

   private static String formatRupiah(double v) {
      return String.format(Locale.US, "%,d", (long)v).replace(',', '.');
   }

   private int dp(float v) {
      return Math.round(v * this.getResources().getDisplayMetrics().density);
   }

   private void blinkViewForever(View v) {
      if (v != null) {
         AlphaAnimation a = new AlphaAnimation(1.0F, 0.3F);
         a.setDuration(500L);
         a.setRepeatCount(-1);
         a.setRepeatMode(2);
         v.startAnimation(a);
      }
   }

   /** Baris "⚡ PRIORITAS: <alasan>" berkedip di bawah nama — SAMA dengan kartu Antrian Saya, dipakai
    *  juga kartu Perangkat Lain & Pesanan Terbuka supaya kurir tahu KENAPA order itu didahulukan. */
   private void bindPriorityLine(TextView tv, boolean priority, String why) {
      if (tv == null) return;
      String w = why == null ? "" : why.trim();
      if (priority) {
         tv.setText("⚡ PRIORITAS" + (w.isEmpty() || "null".equals(w) ? "" : ": " + w));
         tv.setVisibility(View.VISIBLE);
         this.blinkViewForever(tv);
      } else {
         tv.setVisibility(View.GONE);
         tv.clearAnimation();
         tv.setAlpha(1.0F);
      }
   }

   static {
      SDF_PARSE = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
      ITEM_LABEL_PATTERN = Pattern.compile("^(.*?)\\s+(\\d+)×$");
   }

   private class OtherDevicesAdapter extends RecyclerView.Adapter<OtherDevicesAdapter.VH> {
      private final List<JSONObject> rawData;
      private final List<JSONObject> data;

      private OtherDevicesAdapter() {
         super();
         this.rawData = new ArrayList<>();
         this.data = new ArrayList<>();
      }

      void setData(JSONArray arr) {
         this.rawData.clear();
         if (arr != null) {
            for(int i = 0; i < arr.length(); ++i) {
               JSONObject o = arr.optJSONObject(i);
               if (o != null && !o.optBoolean("open_dispatch", false)) {
                  this.rawData.add(o);
               }
            }
         }

         this.applyFilterSort();
      }

      int rawCount() {
         return this.rawData.size();
      }

      void applyFilterSort() {
         this.data.clear();
         String q = DeliveryQueueActivity.this.searchOtherQuery.toLowerCase(Locale.US);
         int kind = DeliveryQueueActivity.this.kindOther;

         boolean complaintOnly = DeliveryQueueActivity.this.complaintOnlyOther;
         for(JSONObject o : this.rawData) {
            if (!kindMatches(kind, o.optBoolean("pickup_only", false))) continue;
            if (!DeliveryQueueActivity.this.slugMatches(DeliveryQueueActivity.this.slugOther, o)) continue;
            if (!DeliveryQueueActivity.this.tagMatches(DeliveryQueueActivity.this.slugOther, o.optString("uuid", ""))) continue;
            if (complaintOnly && !o.optBoolean("complained", false)) continue;
            if (q.isEmpty()) {
               this.data.add(o);
            } else {
               String name = this.str(o, "name").toLowerCase(Locale.US);
               String phone = this.str(o, "phone").toLowerCase(Locale.US);
               if (name.contains(q) || phone.contains(q) || CustomerDao.phoneMatches(phone, q)
                     || this.str(o, "note").toLowerCase(Locale.US).contains(q)) {
                  this.data.add(o);
               }
            }
         }

         if (DeliveryQueueActivity.this.sortOtherMode == 1) {
            this.data.sort((a, b) -> Integer.compare(b.optInt("galon", 0), a.optInt("galon", 0)));
         } else if (DeliveryQueueActivity.this.sortOtherMode == 2) {
            // Menunggu PALING LAMA duluan — sama seperti badge umur ⏱ tiap kartu.
            this.data.sort((a, b) -> Long.compare(Ts.millisOrMin(this.str(a, "queued_at")), Ts.millisOrMin(this.str(b, "queued_at"))));
         } else if (!Double.isNaN(DeliveryQueueActivity.this.otherLat) && !Double.isNaN(DeliveryQueueActivity.this.otherLng)) {
            this.data.sort((a, b) -> Double.compare(this.distanceKmOf(a), this.distanceKmOf(b)));
         }

         this.notifyDataSetChanged();
         DeliveryQueueActivity.this.updateOtherEmptyState();
         DeliveryQueueActivity.this.updateClaimSelectUi(false);   // jumlah "tak tampil" ikut kata cari
      }

      private double distanceKmOf(JSONObject o) {
         double lat = o.optDouble("latitude", (double)0.0F);
         double lng = o.optDouble("longitude", (double)0.0F);
         return lat == (double)0.0F && lng == (double)0.0F ? Double.MAX_VALUE : DeliveryQueueActivity.haversineKmOtherDevices(DeliveryQueueActivity.this.otherLat, DeliveryQueueActivity.this.otherLng, lat, lng);
      }

      private String str(JSONObject o, String key) {
         String v = o.optString(key, "");
         return v != null && !v.equals("null") ? v : "";
      }

      @NonNull
      public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
         View v = LayoutInflater.from(parent.getContext()).inflate(layout.item_other_device_compact, parent, false);
         return new VH(v);
      }

      public void onBindViewHolder(@NonNull VH h, int position) {
         JSONObject q = (JSONObject)this.data.get(position);
         DeliveryQueueActivity.bindOrderNote(h.tvOrderNote, this.str(q, "note"));
         boolean custPriority = q.optBoolean("is_priority", false);
         boolean orderPriority = q.optBoolean("order_priority", false);
         String custUuid = this.str(q, "customer_uuid");
         Customer c = custUuid.isEmpty() ? null : DeliveryQueueActivity.this.customerDao.getBySyncUuid(custUuid);
         boolean incomplete = c != null && c.isIncomplete();
         String badge = (orderPriority ? "⚡ " : "") + (custPriority ? "⭐ " : "") + (incomplete ? "❗ " : "");
         h.tvCustomer.setText(badge + this.str(q, "name"));
         DeliveryQueueActivity.this.bindPriorityLine(h.tvPriorityBig, orderPriority, this.str(q, "order_priority_reason"));
         DeliveryQueueActivity.bindDeadlineBadge(h.tvDeadline, deadlineView(q));
         long elapsedMs = DeliveryQueueActivity.elapsedMillis(q.optString("queued_at", (String)null));
         DeliveryQueueActivity.bindElapsedBadge(h.tvElapsed, elapsedMs);
         boolean delivering = DeliveryQueueActivity.isBeingDelivered(q);
         StringBuilder meta = new StringBuilder();
         if (delivering) {
            meta.append("\ud83d\ude9a Sedang diantar").append(DeliveryQueueActivity.headingSuffix(q));
         }
         String dev = this.str(q, "device_group_label");
         if (!dev.isEmpty()) {
            meta.append(meta.length() > 0 ? " \u00b7 " : "").append("\ud83d\udcf1 ").append(dev);
         }

         String phone = this.str(q, "phone");
         if (!phone.isEmpty()) {
            meta.append(meta.length() > 0 ? " · " : "").append("\ud83d\udcde ").append(phone);
         }

         double lat = q.optDouble("latitude", (double)0.0F);
         double lng = q.optDouble("longitude", (double)0.0F);
         String jarakOther = null;
         if (!Double.isNaN(DeliveryQueueActivity.this.otherLat) && !Double.isNaN(DeliveryQueueActivity.this.otherLng) && (lat != (double)0.0F || lng != (double)0.0F)) {
            double km = DeliveryQueueActivity.haversineKmOtherDevices(DeliveryQueueActivity.this.otherLat, DeliveryQueueActivity.this.otherLng, lat, lng);
            jarakOther = km < (double)1.0F ? Math.round(km * (double)1000.0F) + " m" : String.format(Locale.US, "%.1f km", km).replace('.', ',');
         }

         int galon = q.optInt("galon", 0);
         meta.append(meta.length() > 0 ? " · " : "").append(galon).append(" galon");
         meta.append(DeliveryQueueActivity.checkoutLegSuffix(q));
         meta.append(DeliveryQueueActivity.receiptSuffix(this.str(q, "receipt_no")));
         h.tvMeta.setText(meta.toString());
         double ongkir = q.optDouble("ongkir", (double)0.0F);
         h.tvOngkir.setVisibility(ongkir > (double)0.0F ? 0 : 8);
         DeliveryQueueActivity.bindPickupOnlyBadge(h.tvPickupOnly, q.optBoolean("pickup_only", false),
               q.optDouble("galon_commission", 0));
         DeliveryQueueActivity.this.bindOtherDeviceChips(h.productChips, this.str(q, "items"), q);
         DeliveryQueueActivity.bindLocationLine(h.tvAdminArea, DeliveryQueueActivity.queueLocationLine(c, q, jarakOther));

         h.btnMore.setOnClickListener((v) -> DeliveryQueueActivity.this.showOtherDeviceMoreMenu(v, q));
         // Sedang diantar → 📥 diganti 🚚 redup; detail yang terbuka tak punya tombol Ambil Alih.
         h.btnTakeOver.setText(delivering ? "🚚" : "📥");
         h.btnTakeOver.setAlpha(delivering ? 0.5F : 1.0F);
         h.btnTakeOver.setOnClickListener((v) -> DeliveryQueueActivity.this.showOtherDeviceOrderDetail(q));
         // Sudah minta persetujuan pemilik antrean → 📥 jadi ⏳ terkunci ±1 jam + baris status.
         DeliveryQueueActivity.bindClaimRequest(h.tvClaimRequest, h.btnTakeOver, this.str(q, "uuid"), delivering);
         if (h.btnWaChat != null) {
            String waPhone = q.optString("phone", "");
            boolean hasPhone = !waPhone.isEmpty() && !"null".equals(waPhone);
            h.btnWaChat.setVisibility(hasPhone ? View.VISIBLE : View.GONE);
            h.btnWaChat.setOnClickListener((v) -> DeliveryQueueActivity.openWhatsApp(v.getContext(), waPhone, ""));
         }

         // Mode pilih-banyak: tekan-tahan untuk masuk, lalu ketuk untuk menandai. Tombol per-kartu
         // disembunyikan selama memilih supaya tak ada dua cara bertindak pada kartu yang sama.
         final String trxUuid = this.str(q, "uuid");
         boolean picking = DeliveryQueueActivity.this.claimSelectOther;
         boolean picked = picking && DeliveryQueueActivity.this.claimSelectedOther.contains(trxUuid);
         h.btnMore.setVisibility(picking ? 8 : 0);
         h.btnTakeOver.setVisibility(picking ? 8 : 0);
         // VH tab ini tak menyimpan rujukan kartu (beda dari adapter Tab 3); akarnya memang
         // MaterialCardView, jadi diambil dari itemView saat dibutuhkan saja.
         if (h.itemView instanceof com.google.android.material.card.MaterialCardView) {
            com.google.android.material.card.MaterialCardView cardView =
                  (com.google.android.material.card.MaterialCardView) h.itemView;
            cardView.setStrokeWidth(DeliveryQueueActivity.this.dp(picked ? 3.0F : 1.0F));
            if (picked) {
               cardView.setStrokeColor(ThemeColors.primary(DeliveryQueueActivity.this));
            }
         }
         // 🚚 Sedang diantar BOLEH dipilih — pelanggannya justru sasaran 📢 Broadcast "Terlambat"; aksi
         // pindah antrean (Ambil Alih/Lepas/Alihkan/Void) tetap melewatinya.
         h.itemView.setOnClickListener((v) -> {
            if (DeliveryQueueActivity.this.claimSelectOther) {
               if (trxUuid.isEmpty()) return;
               boolean adding = !DeliveryQueueActivity.this.claimSelectedOther.contains(trxUuid);
               DeliveryQueueActivity.this.toggleClaimOther(trxUuid);
               if (adding && delivering) DeliveryQueueActivity.this.toastDeliveringBroadcastOnly(q);
               this.notifyItemChanged(h.getBindingAdapterPosition());
            } else {
               DeliveryQueueActivity.this.showOtherDeviceOrderDetail(q);
            }
         });
         h.itemView.setOnLongClickListener((v) -> {
            if (DeliveryQueueActivity.this.claimSelectOther || trxUuid.isEmpty()) {
               return false;
            }
            DeliveryQueueActivity.this.enterClaimSelect(false);
            if (!DeliveryQueueActivity.this.claimSelectOther) {
               return false;   // belum terhubung server → jangan kunci kartunya
            }
            DeliveryQueueActivity.this.toggleClaimOther(trxUuid);
            if (delivering) DeliveryQueueActivity.this.toastDeliveringBroadcastOnly(q);
            this.notifyDataSetChanged();
            return true;
         });
      }

      public int getItemCount() {
         return this.data.size();
      }

      void refreshTimers() {
         for(int i = 0; i < DeliveryQueueActivity.this.rvOtherDevices.getChildCount(); ++i) {
            View child = DeliveryQueueActivity.this.rvOtherDevices.getChildAt(i);
            RecyclerView.ViewHolder vh = DeliveryQueueActivity.this.rvOtherDevices.getChildViewHolder(child);
            int pos = vh.getAdapterPosition();
            if (pos >= 0 && pos < this.data.size() && vh instanceof VH) {
               long ms = DeliveryQueueActivity.elapsedMillis(((JSONObject)this.data.get(pos)).optString("queued_at", (String)null));
               DeliveryQueueActivity.bindElapsedBadge(((VH)vh).tvElapsed, ms);
            }
         }

      }

      class VH extends RecyclerView.ViewHolder {
         TextView tvCustomer;
         TextView tvElapsed;
         TextView tvMeta;
         TextView tvOngkir;
         TextView tvPickupOnly;
         TextView tvAdminArea;
         TextView tvOrderNote;
         LinearLayout productChips;
         MaterialButton btnMore;
         MaterialButton btnTakeOver;
         MaterialButton btnWaChat;
         TextView tvPriorityBig;
         TextView tvClaimRequest;
         TextView tvDeadline;

         VH(View v) {
            super(v);
            this.tvDeadline = (TextView)v.findViewById(id.tvDeadline);
            this.tvClaimRequest = (TextView)v.findViewById(id.tvClaimRequest);
            this.tvPriorityBig = (TextView)v.findViewById(id.tvPriorityBig);
            this.tvCustomer = (TextView)v.findViewById(id.tvCustomer);
            this.tvElapsed = (TextView)v.findViewById(id.tvElapsed);
            this.tvMeta = (TextView)v.findViewById(id.tvMeta);
            this.tvOngkir = (TextView)v.findViewById(id.tvOngkir);
            this.tvPickupOnly = (TextView)v.findViewById(id.tvPickupOnly);
            this.tvAdminArea = (TextView)v.findViewById(id.tvAdminArea);
            this.tvOrderNote = (TextView)v.findViewById(id.tvOrderNote);
            this.productChips = (LinearLayout)v.findViewById(id.productChips);
            this.btnMore = (MaterialButton)v.findViewById(id.btnMore);
            this.btnTakeOver = (MaterialButton)v.findViewById(id.btnTakeOver);
            this.btnWaChat = (MaterialButton)v.findViewById(id.btnWaChat);
         }
      }
   }

   private class QueueAdapter extends RecyclerView.Adapter<QueueAdapter.VH> {
      // SENGAJA tetap daftar UTUH (bukan hasil saring pencarian) — dipakai luas di luar kelas ini
      // (aksi massal, jalankan-rit, kartu Strategi, dsb; lihat mis. runStops/applyRunModeChrome)
      // yang semuanya berasumsi "this.adapter.data" = seluruh Antrean Saya. Menyaringnya di sini
      // akan diam-diam menyusutkan cakupan aksi-aksi itu tiap kali kotak cari sedang terisi.
      // Pencarian HANYA menyaring apa yang dirender, lewat shown() di bawah.
      private List<Transaction> data;
      // Dipakai HANYA oleh instance TERPISAH di buildGuidedMyQueueBody (dialog "lihat semua
      // antrean" kurir terpandu) — forceShowAll melewati filter "sedang berjalan" di bawah supaya
      // dialog itu tetap menampilkan SELURUH antrean walau satu rit sedang jalan di layar utama,
      // dan overrideQuery memakai kotak cari MILIK dialog itu sendiri, bukan searchMineQuery global.
      private boolean forceShowAll = false;
      private String overrideQuery = "";
      // Salinan pelanggan yang bercatatan lokasi, dibaca sekali per muatan data (bukan per kartu).
      private java.util.Map<String, List<List<Customer.Location>>> noteCopies;

      private QueueAdapter() {
         super();
         this.data = new ArrayList<>();
      }

      void setData(List<Transaction> list) {
         this.data = list != null ? list : new ArrayList<>();
         this.noteCopies = null;
         this.notifyDataSetChanged();
         DeliveryQueueActivity.this.updateMineEmptyState();
      }

      private String placeNote(Transaction t, Customer c) {
         if (c == null) return "";
         if (this.noteCopies == null) this.noteCopies = DeliveryQueueActivity.this.customerDao.getCompletionNoteCopies();
         return DeliveryQueueActivity.this.completionNoteFor(t, c, this.noteCopies.get(CustomerDao.canonicalPhone(c.getPhone())));
      }

      /** Dipanggil dari kotak cari — data mentahnya tak berubah, cuma render ulang apa yang lolos
       *  saring (via shown()). */
      void applyFilter() {
         this.notifyDataSetChanged();
         DeliveryQueueActivity.this.updateMineEmptyState();
      }

      void setForceShowAll(boolean forceShowAll) {
         this.forceShowAll = forceShowAll;
      }

      void setOverrideQuery(String query) {
         this.overrideQuery = query == null ? "" : query.trim();
         this.applyFilter();
      }

      private List<Transaction> shown() {
         if (!this.forceShowAll && DeliveryQueueActivity.this.dragRows != null) return DeliveryQueueActivity.this.dragRows;
         List<Transaction> base;
         String q;
         if (this.forceShowAll) {
            base = this.data;
            q = this.overrideQuery.toLowerCase(Locale.US);
         } else {
            if (!DeliveryQueueActivity.this.selectionMode && DeliveryQueueActivity.this.isRunning()) {
               List<Transaction> run = DeliveryQueueActivity.this.runStops();
               base = run.isEmpty() ? this.data : run;
            } else {
               base = this.data;
            }
            q = DeliveryQueueActivity.this.searchMineQuery.toLowerCase(Locale.US);
         }
         boolean complaintOnly = DeliveryQueueActivity.this.complaintOnlyMine;
         int kind = DeliveryQueueActivity.this.kindMine;
         if (q.isEmpty() && !complaintOnly && kind == KIND_ALL && DeliveryQueueActivity.this.slugMine.isEmpty()
               && DeliveryQueueActivity.this.tagFiltersEmpty(DeliveryQueueActivity.this.slugMine)) {
            return base;
         }
         List<Transaction> filtered = new ArrayList<>();
         for (Transaction t : base) {
            if (complaintOnly && !t.isComplained()) continue;
            if (!kindMatches(kind, DeliveryPlanner.isPickupOnly(t))) continue;
            if (!DeliveryQueueActivity.this.slugMatches(DeliveryQueueActivity.this.slugMine, t)) continue;
            if (!DeliveryQueueActivity.this.tagFiltersEmpty(DeliveryQueueActivity.this.slugMine)
                  && !DeliveryQueueActivity.this.tagMatches(DeliveryQueueActivity.this.slugMine, DeliveryQueueActivity.this.trxUuid(t))) continue;
            String name = safe(t.getCustomerName()).toLowerCase(Locale.US);
            String phone = t.getCustomerPhone() != null ? t.getCustomerPhone().toLowerCase(Locale.US) : "";
            if (q.isEmpty() || name.contains(q) || phone.contains(q) || CustomerDao.phoneMatches(phone, q)
                  || safe(t.getCatatan()).toLowerCase(Locale.US).contains(q)) filtered.add(t);
         }
         return filtered;
      }

      void refreshTimers() {
         List<Transaction> vis = this.shown();

         for(int i = 0; i < DeliveryQueueActivity.this.rv.getChildCount(); ++i) {
            View child = DeliveryQueueActivity.this.rv.getChildAt(i);
            RecyclerView.ViewHolder vh = DeliveryQueueActivity.this.rv.getChildViewHolder(child);
            int pos = vh.getAdapterPosition();
            if (pos >= 0 && pos < vis.size() && vh instanceof VH) {
               long ms = DeliveryQueueActivity.elapsedMillis(((Transaction)vis.get(pos)).getDeliveryQueuedAt());
               if (((VH)vh).tvLabel != null) this.bindWaiting((VH)vh, (Transaction)vis.get(pos));
               else DeliveryQueueActivity.bindElapsedBadge(((VH)vh).tvElapsed, ms);
            }
         }

      }

      @NonNull
      public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
         View v = LayoutInflater.from(parent.getContext()).inflate(DeliveryQueueActivity.this.newQueueUi
               ? layout.item_queue_stop : layout.item_other_device_compact, parent, false);
         return new VH(v);
      }

      public void onBindViewHolder(@NonNull VH h, int position) {
         Transaction t = (Transaction)this.shown().get(position);
         if (h.tvLabel != null) {
            this.bindNew(h, t);
            return;
         }
         boolean full = DeliveryQueueActivity.this.runningIds.contains(t.getId()) && !DeliveryQueueActivity.this.selectionMode;
         h.tvCustomer.setTextSize(17.0F);
         h.tvCustomer.setMaxLines(2);
         h.tvCustomer.setEllipsize(TruncateAt.END);
         boolean voidPending = t.hasPendingVoidRequest();
         DeliveryQueueActivity.bindOrderNote(h.tvOrderNote, voidPending ? null : t.getCatatan());
         h.tvPlaceNote.setVisibility(View.GONE);
         // "🤝 📷" = dipesan reseller untuk afiliasinya + foto bukti Selesai WAJIB — kurir tahu sejak
         // di kartu bahwa order ini tak bisa diselesaikan tanpa memotret (📷 saja = flag server tanpa penanda).
         h.tvCustomer.setText(voidPending ? DeliveryQueueActivity.safe(t.getCustomerName()) : (t.isVisitTask() ? "📞 " : "") + (t.isOpenDispatch() ? "\ud83c\udfb2 " : "") + (t.isSelfOrder() ? "\ud83d\udecd️ " : "") + (t.isResellerOrder() ? "🤝 " : "") + (t.requiresDeliveryProof() ? "📷 " : "") + (t.isCustomerPriority() ? "⭐ " : "") + (t.isCustomerDataIncomplete() ? "❗ " : "") + (t.isComplained() ? "\ud83d\ude20 " : "") + DeliveryQueueActivity.safe(t.getCustomerName()));
         int flags = h.tvCustomer.getPaintFlags();
         h.tvCustomer.setPaintFlags(voidPending ? flags | 16 : flags & -17);
         if (voidPending) {
            h.tvPriorityBig.setVisibility(8);
            h.tvPriorityBig.clearAnimation();
            h.tvPriorityBig.setAlpha(1.0F);
            h.tvDeadline.setVisibility(8);
            h.tvNoFoto.setVisibility(8);
            h.tvNoLokasi.setVisibility(8);
            if (h.tvGagalKirim != null) h.tvGagalKirim.setVisibility(8);
            h.tvPickupDuty.setVisibility(8);
            // Kartu VOID DIAJUKAN sengaja minimal (meta/umur juga disembunyikan) — dan holder daur
            // ulang tak boleh membawa baris 📍 milik kartu sebelumnya.
            h.tvAdminArea.setVisibility(8);
            h.tvMeta.setText("");
            h.tvMeta.setVisibility(8);
            h.tvVoidTotal.setText(t.getJumlahGalon() + " galon · Rp " + DeliveryQueueActivity.formatRupiah(t.getTotalHarga()));
            h.tvVoidTotal.setVisibility(0);
            DeliveryQueueActivity.this.bindProductChips(h.productChips, t);
            h.tvOngkir.setVisibility(t.getOngkir() > (double)0.0F ? 0 : 8);
            h.tvPickupOnly.setVisibility(8);
            h.tvIssue.setVisibility(8);
            h.tvElapsed.setVisibility(8);
            this.stopBlink(h);
            h.card.setCardBackgroundColor(Color.parseColor("#EEEEEE"));
            h.card.setStrokeColor(Color.parseColor("#BDBDBD"));
            h.card.setStrokeWidth(DeliveryQueueActivity.this.dp(1.0F));
            h.btnMore.setVisibility(8);
            h.btnTakeOver.setVisibility(8);
            h.itemView.setOnClickListener((v) -> DeliveryQueueActivity.this.showOrderDetail(t));
            h.itemView.setOnLongClickListener((v) -> false);
         } else {
            h.tvElapsed.setVisibility(0);
            h.tvMeta.setVisibility(0);
            h.tvVoidTotal.setVisibility(8);
            if (t.isOrderPriority()) {
               String why = DeadlineText.cleanReason(t.isDeliveryDueTarget(), t.getOrderPriorityReason());
               h.tvPriorityBig.setText("⚡ PRIORITAS" + (why.isEmpty() ? "" : ": " + why));
               h.tvPriorityBig.setVisibility(0);
               DeliveryQueueActivity.this.blinkViewForever(h.tvPriorityBig);
            } else {
               h.tvPriorityBig.setVisibility(8);
               h.tvPriorityBig.clearAnimation();
               h.tvPriorityBig.setAlpha(1.0F);
            }

            h.tvNoFoto.setVisibility(t.isCustomerNoPhoto() ? 0 : 8);
            if (h.tvWajibFoto != null) {
               if (t.isDestPhotoMissing()) {
                  h.tvWajibFoto.setVisibility(0);
                  DeliveryQueueActivity.this.blinkViewForever(h.tvWajibFoto);
               } else {
                  h.tvWajibFoto.setVisibility(8);
                  h.tvWajibFoto.clearAnimation();
                  h.tvWajibFoto.setAlpha(1.0F);
               }
            }
            h.tvNoLokasi.setVisibility(t.isCustomerNoCoord() ? 0 : 8);
            DeliveryQueueActivity.bindFailedBadge(h.tvGagalKirim, t);   // ❗ Gagal Kirim Nx
            String duty = DeliveryQueueActivity.this.pickupDutyChip(t);
            h.tvPickupDuty.setText(duty);
            h.tvPickupDuty.setVisibility(duty.isEmpty() ? 8 : 0);
            StringBuilder meta = new StringBuilder();
            String jarak = DeliveryQueueActivity.this.myLat == (double)0.0F && DeliveryQueueActivity.this.myLng == (double)0.0F ? null : DeliveryQueueActivity.formatJarak(DeliveryQueueActivity.distOrInf(t, DeliveryQueueActivity.this.myLat, DeliveryQueueActivity.this.myLng));
            h.jarakLabel = jarak;
            if (t.isVisitTask()) meta.append("📞 Kunjungan Follow Up");
            else meta.append(t.getJumlahGalon()).append(" galon").append(t.wasManuallyEdited() ? " ✏️" : "").append(" · Rp ").append(DeliveryQueueActivity.formatRupiah(t.getTotalHarga()));
            meta.append(DeliveryQueueActivity.checkoutLegSuffix(t));
            meta.append(DeliveryQueueActivity.receiptSuffix(t.getReceiptNo()));
            meta.append(DeliveryQueueActivity.orderedSuffix(t) + sourceWaSuffix(t.getSourceWa()));
            h.tvMeta.setText(meta.toString());
            DeliveryQueueActivity.this.bindProductChips(h.productChips, t);
            DeliveryQueueActivity.bindDeadlineBadge(h.tvDeadline, t);   // ⏰ / 🚰 batas antar, baris sendiri
            h.tvOngkir.setVisibility(t.getOngkir() > (double)0.0F ? 0 : 8);
            DeliveryQueueActivity.bindPickupOnlyBadge(h.tvPickupOnly, DeliveryQueueActivity.isPickupOnly(t), t.commissionPerGalon());
            Customer cust = t.getCustomerId() > 0L ? DeliveryQueueActivity.this.customerDao.getById(t.getCustomerId()) : null;
            if (cust != null && cust.hasOpenIssue()) {
               String note = cust.getIssueNote();
               h.tvIssue.setText("\ud83d\udea9 Bermasalah" + (note != null && !note.trim().isEmpty() ? ": " + note.trim() : ""));
               h.tvIssue.setVisibility(0);
            } else {
               h.tvIssue.setVisibility(8);
            }
            DeliveryQueueActivity.this.bindPlaceNote(h.tvPlaceNote, t, this.placeNote(t, cust));

            DeliveryQueueActivity.bindLocationLine(h.tvAdminArea,
                  DeliveryQueueActivity.queueLocationLine(DeliveryQueueActivity.areaLabel(cust, t), jarak));

            long elapsedMs = DeliveryQueueActivity.elapsedMillis(t.getDeliveryQueuedAt());
            DeliveryQueueActivity.bindElapsedBadge(h.tvElapsed, elapsedMs);
            int bucket = DeliveryQueueActivity.dayBucket(t.getTanggal());
            if (bucket < 0) {
               h.card.setCardBackgroundColor(Color.parseColor("#FFEBEE"));
               h.card.setStrokeColor(Color.parseColor("#E57373"));
            } else if (bucket > 0) {
               h.card.setCardBackgroundColor(Color.parseColor("#E3F2FD"));
               h.card.setStrokeColor(Color.parseColor("#64B5F6"));
            } else {
               h.card.setCardBackgroundColor(-1);
               h.card.setStrokeColor(0);
            }

            // TERLAMBAT menang atas semua sebab kedip lain (data tak lengkap / pesanan terbuka /
            // prioritas) dan memakai stroke lebih tebal, supaya satu kartu gawat tetap terbaca walau
            // kartu di sekitarnya juga berkedip.
            boolean lateNow = DeliveryQueueActivity.isLate(t);
            int blinkHi = lateNow ? 0xFFD32F2F : (t.isCustomerDataIncomplete() ? -1096636 : (t.isOpenDispatch() ? -10262799 : (!t.isCustomerPriority() && !t.isOrderPriority() ? 0 : -19712)));
            boolean isSelectedNow = DeliveryQueueActivity.this.selectionMode && DeliveryQueueActivity.this.selectedIds.contains(t.getId());
            if (isSelectedNow) {
               this.stopBlink(h);
               h.card.setStrokeWidth(DeliveryQueueActivity.this.dp(3.0F));
               h.card.setStrokeColor(ThemeColors.primary(DeliveryQueueActivity.this));
            } else if (blinkHi != 0) {
               h.card.setStrokeWidth(DeliveryQueueActivity.this.dp(lateNow ? 3.0F : 2.0F));
               this.applyBlink(h, blinkHi);
            } else {
               this.stopBlink(h);
               h.card.setStrokeWidth(DeliveryQueueActivity.this.dp(1.0F));
            }

            if (DeliveryQueueActivity.this.selectionMode) {
               h.btnMore.setVisibility(8);
               h.btnTakeOver.setVisibility(8);
            } else {
               h.btnMore.setVisibility(0);
               h.btnTakeOver.setVisibility(0);
               if (full) {
                  h.btnMore.setOnClickListener((v) -> DeliveryQueueActivity.this.showRunningMoreMenu(v, t, h.jarakLabel));
                  h.btnTakeOver.setText("✓");
                  h.btnTakeOver.setContentDescription("Selesai");
                  h.btnTakeOver.setOnClickListener((v) -> DeliveryQueueActivity.this.maybeWarnIncompleteThenComplete(t));
               } else {
                  h.btnMore.setOnClickListener((v) -> DeliveryQueueActivity.this.showCompactMoreMenu(v, t, h.jarakLabel));
                  h.btnTakeOver.setText("▶");
                  h.btnTakeOver.setContentDescription("Jalankan");
                  h.btnTakeOver.setOnClickListener((v) -> DeliveryQueueActivity.this.startRun(t));
               }
            }

            this.bindTaps(h, t);
         }
      }

      /** Ketuk = detail (atau pilih), tekan lama = mode pilih. Sama untuk kartu lama dan baru. */
      private void bindTaps(VH h, Transaction t) {
         if (DeliveryQueueActivity.this.selectionMode) {
            h.itemView.setOnClickListener((v) -> {
               DeliveryQueueActivity.this.toggleSelected(t);
               this.notifyItemChanged(h.getBindingAdapterPosition());
            });
         } else {
            h.itemView.setOnClickListener((v) -> DeliveryQueueActivity.this.showOrderDetail(t));
         }

         h.itemView.setOnLongClickListener((v) -> {
            if (!DeliveryQueueActivity.this.selectionMode && !DeliveryQueueActivity.this.isRunning()) {
               DeliveryQueueActivity.this.enterSelectionMode();
               if (!DeliveryQueueActivity.this.selectionMode) {
                  return false;
               } else {
                  DeliveryQueueActivity.this.toggleSelected(t);
                  this.notifyDataSetChanged();
                  return true;
               }
            } else {
               if (!DeliveryQueueActivity.this.selectionMode && DeliveryQueueActivity.this.mineFilterActive()) {
                  Toast.makeText(DeliveryQueueActivity.this, "Kosongkan pencarian dan saringan dulu untuk menggeser urutan.", 0).show();
                  return true;
               }
               return false;
            }
         });
      }

      /** Nomor urut antar; 0 bila order tak ada di daftar utuh. */
      private int stopNumber(Transaction t) {
         boolean run = DeliveryQueueActivity.this.isRunning() && !DeliveryQueueActivity.this.selectionMode;
         List<Transaction> all = run ? DeliveryQueueActivity.this.runStops() : this.data;
         for (int i = 0; i < all.size(); i++) if (all.get(i).getId() == t.getId()) return i + 1;
         return 0;
      }

      private void bindWaiting(VH h, Transaction t) {
         long ms = DeliveryQueueActivity.elapsedMillis(t.getDeliveryQueuedAt());
         // Ambang warna sama dengan badge kartu lama (applyQueueTimerState): umur tanpa jam tutup.
         long open = ms < 0L ? 0L : com.crowja.damiupos.util.OpenHours.age(ms, System.currentTimeMillis());
         boolean red = open >= QUEUE_LATE_MS || isLate(t);
         h.tvElapsed.setText(QueueCardText.waiting(ms));
         h.tvElapsed.setTextColor(ContextCompat.getColor(DeliveryQueueActivity.this, red ? R.color.gj_danger_text
               : (open >= QUEUE_WARN_MS ? R.color.gj_warning_text : R.color.gj_text_secondary)));
         h.tvElapsed.setTypeface(null, open >= QUEUE_WARN_MS || red ? 1 : 0);
      }

      private QueueCardText.Facts facts(Transaction t, Customer cust) {
         long now = System.currentTimeMillis();
         QueueCardText.Facts f = new QueueCardText.Facts();
         if (t.isBeforeNotBefore(now)) {
            f.notBefore = notBeforeLabel(t.getDeliveryNotBefore());
         } else if (DeliveryPlanner.deadlineActive(t, now)) {
            long by = DeliveryPlanner.deadlineRankMillis(t);
            f.due = DeadlineText.sentence(t.isDeliveryDueTarget(), DeliveryPlanner.dueMillis(t), by);
            f.dueUrgent = DeadlineText.urgent(t.isDeliveryDueTarget(), by, now);
         }
         f.late = isLate(t);
         if (cust != null && cust.hasOpenIssue()) f.issue = safe(cust.getIssueNote());
         if (t.isOrderPriority()) f.priority = DeadlineText.cleanReason(t.isDeliveryDueTarget(), t.getOrderPriorityReason());
         f.destPhotoMissing = t.isDestPhotoMissing();
         f.proofRequired = t.requiresDeliveryProof();
         f.failedCount = t.getFailedCount();
         f.noPhoto = t.isCustomerNoPhoto();
         f.noCoord = t.isCustomerNoCoord();
         int bucket = dayBucket(t.getTanggal());
         f.pastDay = bucket < 0;
         f.futureDay = bucket > 0;
         f.vipCustomer = t.isCustomerPriority();
         f.resellerOrder = t.isResellerOrder();
         f.selfOrder = t.isSelfOrder();
         f.ongkir = t.getOngkir() > 0.0;
         f.edited = t.wasManuallyEdited();
         return f;
      }

      /** Kartu tampilan baru: aturan dan aksinya sama dengan kartu lama, hanya susunannya yang berbeda. */
      private void bindNew(VH h, Transaction t) {
         DeliveryQueueActivity a = DeliveryQueueActivity.this;
         boolean voidPending = t.hasPendingVoidRequest();
         boolean picking = a.selectionMode;
         boolean picked = picking && a.selectedIds.contains(t.getId());
         boolean running = a.runningIds.contains(t.getId()) && !picking;
         Customer cust = t.getCustomerId() > 0L ? a.customerDao.getById(t.getCustomerId()) : null;

         int no = this.stopNumber(t);
         h.tvStopNo.setText(picked ? "✓" : (no > 0 ? String.valueOf(no) : ""));
         h.tvCustomer.setText(safe(t.getCustomerName()));
         int flags = h.tvCustomer.getPaintFlags();
         h.tvCustomer.setPaintFlags(voidPending ? flags | 16 : flags & -17);

         String jarak = a.myLat == 0.0 && a.myLng == 0.0 ? null : formatJarak(distOrInf(t, a.myLat, a.myLng));
         h.jarakLabel = jarak;
         bindLocationLine(h.tvAdminArea, queueLocationLine(areaLabel(cust, t), jarak).replace("📍 ", ""));
         this.bindWaiting(h, t);

         String meta;
         if (t.isVisitTask()) meta = "Kunjungan follow up";
         else if (isPickupOnly(t)) meta = "Ambil " + t.getJumlahGalon() + " galon kosong";
         else meta = t.getJumlahGalon() + " galon · Rp " + formatRupiah(t.getTotalHarga());
         h.tvMeta.setText(meta + checkoutLegSuffix(t));
         a.bindProductChips(h.productChips, t);
         for (int i = 0; i < h.productChips.getChildCount(); i++) {
            if (h.productChips.getChildAt(i) instanceof TextView) ((TextView) h.productChips.getChildAt(i)).setTextSize(14.0F);
         }

         List<QueueCardText.Label> labels = voidPending ? new ArrayList<>() : QueueCardText.labels(this.facts(t, cust));
         h.rowLabel.setVisibility(labels.isEmpty() && !voidPending ? View.GONE : View.VISIBLE);
         h.rowLabel.setOnClickListener(null);
         h.rowLabel.setClickable(false);
         h.tvLabelMore.setVisibility(View.GONE);
         if (voidPending) {
            this.paintLabel(h.tvLabel, "Void diajukan, menunggu persetujuan", QueueCardText.Tone.INFO);
         } else if (!labels.isEmpty()) {
            this.paintLabel(h.tvLabel, labels.get(0).text, labels.get(0).tone);
            if (labels.size() > 1) {
               h.tvLabelMore.setText("+" + (labels.size() - 1));
               h.tvLabelMore.setContentDescription((labels.size() - 1) + " keterangan lain");
               h.tvLabelMore.setVisibility(View.VISIBLE);
               StringBuilder all = new StringBuilder();
               for (QueueCardText.Label l : labels) all.append(all.length() > 0 ? "\n" : "").append("• ").append(l.text);
               h.rowLabel.setOnClickListener((v) -> (new AlertDialog.Builder(a)).setTitle(safe(t.getCustomerName()))
                     .setMessage(all).setPositiveButton("Tutup", (DialogInterface.OnClickListener) null).show());
            }
         }

         String duty = voidPending ? "" : a.pickupDutyChip(t);
         h.tvPickupDuty.setText(duty);
         h.tvPickupDuty.setVisibility(duty.isEmpty() ? View.GONE : View.VISIBLE);
         a.bindPlaceNote(h.tvPlaceNote, t, voidPending ? "" : this.placeNote(t, cust));
         bindOrderNote(h.tvOrderNote, voidPending ? null : t.getCatatan());

         h.btnKomplain.setVisibility(t.isComplained() && !picking ? View.VISIBLE : View.GONE);
         h.btnKomplain.setOnClickListener((v) -> a.openChatLog(t));

         h.card.setCardBackgroundColor(voidPending ? 0xFFEEEEEE : 0xFFFFFFFF);
         boolean late = !voidPending && isLate(t);
         h.card.setStrokeWidth(a.dp(picked ? 3.0F : (late ? 2.0F : 1.0F)));
         h.card.setStrokeColor(picked ? ThemeColors.primary(a)
               : ContextCompat.getColor(a, late ? R.color.gj_danger : R.color.gj_divider));

         h.rowActions.setVisibility(voidPending || picking ? View.GONE : View.VISIBLE);
         if (running) {
            h.btnTakeOver.setText("Selesaikan");
            h.btnTakeOver.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF15803D));
            h.btnTakeOver.setOnClickListener((v) -> a.maybeWarnIncompleteThenComplete(t));
            h.btnMore.setOnClickListener((v) -> a.showRunningMoreMenu(v, t, h.jarakLabel));
         } else {
            h.btnTakeOver.setText(t.isVisitTask() ? "Kunjungi sekarang" : (isPickupOnly(t) ? "Ambil sekarang" : "Antar sekarang"));
            h.btnTakeOver.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ThemeColors.primary(a)));
            h.btnTakeOver.setOnClickListener((v) -> a.startRun(t));
            h.btnMore.setOnClickListener((v) -> a.showCompactMoreMenu(v, t, h.jarakLabel));
         }

         if (voidPending) {
            h.itemView.setOnClickListener((v) -> a.showOrderDetail(t));
            h.itemView.setOnLongClickListener((v) -> false);
         } else {
            this.bindTaps(h, t);
         }
      }

      private void paintLabel(TextView tv, String text, QueueCardText.Tone tone) {
         int bg = tone == QueueCardText.Tone.DANGER ? R.color.gj_danger_bg
               : (tone == QueueCardText.Tone.WARN ? R.color.gj_warning_bg : R.color.gj_info_bg);
         int fg = tone == QueueCardText.Tone.DANGER ? R.color.gj_danger_text
               : (tone == QueueCardText.Tone.WARN ? R.color.gj_warning_text : R.color.gj_info_text);
         tv.setText(text);
         tv.setTextColor(ContextCompat.getColor(DeliveryQueueActivity.this, fg));
         tv.setBackgroundTintList(ContextCompat.getColorStateList(DeliveryQueueActivity.this, bg));
      }

      public int getItemCount() {
         return this.shown().size();
      }

      public void onViewRecycled(@NonNull VH h) {
         super.onViewRecycled(h);
         this.stopBlink(h);
         if (h.tvPriorityBig == null) return;   // kartu tampilan baru tak berkedip
         h.tvPriorityBig.clearAnimation();
         h.tvPriorityBig.setAlpha(1.0F);
      }

      private void applyBlink(VH h, int colorHi) {
         if (h.blinkColor != colorHi || h.blinkAnim == null || !h.blinkAnim.isStarted()) {
            this.stopBlink(h);
            int colorLo = colorHi & 16777215 | 570425344;
            ValueAnimator anim = ValueAnimator.ofArgb(new int[]{colorHi, colorLo});
            anim.setDuration(600L);
            anim.setRepeatMode(2);
            anim.setRepeatCount(-1);
            anim.addUpdateListener(com.crowja.damiupos.util.LowPowerBlink.stepped(4, (a) -> h.card.setStrokeColor((Integer)a.getAnimatedValue())));
            com.crowja.damiupos.util.LowPowerBlink.track(anim).start();
            h.blinkAnim = anim;
            h.blinkColor = colorHi;
         }
      }

      private void stopBlink(VH h) {
         if (h.blinkAnim != null) {
            h.blinkAnim.cancel();
            h.blinkAnim = null;
         }

         h.blinkColor = 0;
      }

      class VH extends RecyclerView.ViewHolder {
         MaterialCardView card;
         ValueAnimator blinkAnim;
         int blinkColor;
         TextView tvCustomer;
         TextView tvPriorityBig;
         TextView tvDeadline;
         TextView tvMeta;
         TextView tvNoFoto;
         TextView tvWajibFoto;
         TextView tvNoLokasi;
         TextView tvGagalKirim;
         TextView tvPickupDuty;
         TextView tvOngkir;
         TextView tvPickupOnly;
         TextView tvVoidTotal;
         TextView tvIssue;
         TextView tvPlaceNote;
         TextView tvAdminArea;
         TextView tvElapsed;
         TextView tvOrderNote;
         MaterialButton btnMore;
         MaterialButton btnTakeOver;
         LinearLayout productChips;
         String jarakLabel;
         // Hanya ada di item_queue_stop (tampilan baru); null di kartu lama.
         TextView tvStopNo;
         TextView tvLabel;
         TextView tvLabelMore;
         View rowLabel;
         View rowActions;
         MaterialButton btnKomplain;

         VH(View v) {
            super(v);
            this.card = (MaterialCardView)v.findViewById(id.card);
            this.tvCustomer = (TextView)v.findViewById(id.tvCustomer);
            this.tvPriorityBig = (TextView)v.findViewById(id.tvPriorityBig);
            this.tvDeadline = (TextView)v.findViewById(id.tvDeadline);
            this.tvMeta = (TextView)v.findViewById(id.tvMeta);
            this.tvNoFoto = (TextView)v.findViewById(id.tvNoFoto);
            this.tvWajibFoto = (TextView)v.findViewById(id.tvWajibFoto);
            this.tvNoLokasi = (TextView)v.findViewById(id.tvNoLokasi);
            this.tvGagalKirim = (TextView)v.findViewById(id.tvGagalKirim);
            this.tvPickupDuty = (TextView)v.findViewById(id.tvPickupDuty);
            this.tvOngkir = (TextView)v.findViewById(id.tvOngkir);
            this.tvPickupOnly = (TextView)v.findViewById(id.tvPickupOnly);
            this.tvVoidTotal = (TextView)v.findViewById(id.tvVoidTotal);
            this.tvIssue = (TextView)v.findViewById(id.tvIssue);
            this.tvPlaceNote = (TextView)v.findViewById(id.tvPlaceNote);
            this.tvAdminArea = (TextView)v.findViewById(id.tvAdminArea);
            this.tvOrderNote = (TextView)v.findViewById(id.tvOrderNote);
            this.tvElapsed = (TextView)v.findViewById(id.tvElapsed);
            this.btnMore = (MaterialButton)v.findViewById(id.btnMore);
            this.btnTakeOver = (MaterialButton)v.findViewById(id.btnTakeOver);
            this.productChips = (LinearLayout)v.findViewById(id.productChips);
            this.tvStopNo = (TextView)v.findViewById(id.tvStopNo);
            this.tvLabel = (TextView)v.findViewById(id.tvLabel);
            this.tvLabelMore = (TextView)v.findViewById(id.tvLabelMore);
            this.rowLabel = v.findViewById(id.rowLabel);
            this.rowActions = v.findViewById(id.rowActions);
            this.btnKomplain = (MaterialButton)v.findViewById(id.btnKomplain);
         }
      }
   }

   private class OpenDispatchAdapter extends RecyclerView.Adapter<OpenDispatchAdapter.VH> {
      private List<Transaction> rawData;
      private final List<Transaction> data;

      private OpenDispatchAdapter() {
         super();
         this.rawData = new ArrayList<>();
         this.data = new ArrayList<>();
      }

      void setData(List<Transaction> list) {
         this.rawData = list != null ? list : new ArrayList<>();
         this.applyFilterSort();
      }

      int rawCount() {
         return this.rawData.size();
      }

      void applyFilterSort() {
         this.data.clear();
         String q = DeliveryQueueActivity.this.searchOpenQuery.toLowerCase(Locale.US);
         boolean complaintOnly = DeliveryQueueActivity.this.complaintOnlyOpen;
         int kind = DeliveryQueueActivity.this.kindOpen;

         for(Transaction t : this.rawData) {
            if (complaintOnly && !t.isComplained()) continue;
            if (!kindMatches(kind, DeliveryPlanner.isPickupOnly(t))) continue;
            if (!DeliveryQueueActivity.this.slugMatches(DeliveryQueueActivity.this.slugOpen, t)) continue;
            if (!DeliveryQueueActivity.this.tagFiltersEmpty(DeliveryQueueActivity.this.slugOpen)
                  && !DeliveryQueueActivity.this.tagMatches(DeliveryQueueActivity.this.slugOpen, DeliveryQueueActivity.this.trxUuid(t))) continue;
            if (q.isEmpty()) {
               this.data.add(t);
            } else {
               String name = DeliveryQueueActivity.safe(t.getCustomerName()).toLowerCase(Locale.US);
               String phone = t.getCustomerPhone() != null ? t.getCustomerPhone().toLowerCase(Locale.US) : "";
               if (name.contains(q) || phone.contains(q) || CustomerDao.phoneMatches(phone, q)
                     || DeliveryQueueActivity.safe(t.getCatatan()).toLowerCase(Locale.US).contains(q)) {
                  this.data.add(t);
               }
            }
         }

         if (DeliveryQueueActivity.this.sortOpenMode == 1) {
            this.data.sort((a, b) -> Integer.compare(b.getJumlahGalon(), a.getJumlahGalon()));
         } else if (DeliveryQueueActivity.this.sortOpenMode == 2) {
            // Menunggu PALING LAMA duluan — sama seperti badge umur ⏱ tiap kartu.
            this.data.sort((a, b) -> Long.compare(elapsedMillis(b.getDeliveryQueuedAt()), elapsedMillis(a.getDeliveryQueuedAt())));
         } else if (DeliveryQueueActivity.this.myLat != (double)0.0F || DeliveryQueueActivity.this.myLng != (double)0.0F) {
            this.data.sort((a, b) -> Double.compare(DeliveryQueueActivity.distOrInf(a, DeliveryQueueActivity.this.myLat, DeliveryQueueActivity.this.myLng), DeliveryQueueActivity.distOrInf(b, DeliveryQueueActivity.this.myLat, DeliveryQueueActivity.this.myLng)));
         }

         // Apa pun urutannya (jarak/galon/lama), ambil galon saja tetap satu kelompok di bawah.
         this.data.sort((a, b) -> Boolean.compare(DeliveryPlanner.isPickupOnly(a), DeliveryPlanner.isPickupOnly(b)));

         this.notifyDataSetChanged();
         DeliveryQueueActivity.this.updateOpenEmptyState();
         DeliveryQueueActivity.this.updateClaimSelectUi(true);   // jumlah "tak tampil" ikut kata cari
      }

      void refreshTimers() {
         for(int i = 0; i < DeliveryQueueActivity.this.rvOpenDispatch.getChildCount(); ++i) {
            View child = DeliveryQueueActivity.this.rvOpenDispatch.getChildAt(i);
            RecyclerView.ViewHolder vh = DeliveryQueueActivity.this.rvOpenDispatch.getChildViewHolder(child);
            int pos = vh.getAdapterPosition();
            if (pos >= 0 && pos < this.data.size() && vh instanceof VH) {
               long ms = DeliveryQueueActivity.elapsedMillis(((Transaction)this.data.get(pos)).getDeliveryQueuedAt());
               DeliveryQueueActivity.bindElapsedBadge(((VH)vh).tvElapsed, ms);
            }
         }

      }

      @NonNull
      public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
         View v = LayoutInflater.from(parent.getContext()).inflate(layout.item_other_device_compact, parent, false);
         return new VH(v);
      }

      public void onBindViewHolder(@NonNull VH h, int position) {
         Transaction t = (Transaction)this.data.get(position);
         DeliveryQueueActivity.bindOrderNote(h.tvOrderNote, t.getCatatan());
         h.tvCustomer.setText((t.isOrderPriority() ? "⚡ " : "") + (t.isCustomerPriority() ? "⭐ " : "") + (t.isCustomerDataIncomplete() ? "❗ " : "") + (t.isComplained() ? "😠 " : "") + DeliveryQueueActivity.safe(t.getCustomerName()));
         DeliveryQueueActivity.this.bindPriorityLine(h.tvPriorityBig, t.isOrderPriority(),
               DeadlineText.cleanReason(t.isDeliveryDueTarget(), t.getOrderPriorityReason()));
         DeliveryQueueActivity.bindDeadlineBadge(h.tvDeadline, t);
         StringBuilder meta = new StringBuilder();
         String phone = t.getCustomerPhone();
         if (phone != null && !phone.trim().isEmpty()) {
            meta.append("\ud83d\udcde ").append(phone.trim());
         }

         String jarak = DeliveryQueueActivity.this.myLat == (double)0.0F && DeliveryQueueActivity.this.myLng == (double)0.0F ? null : DeliveryQueueActivity.formatJarak(DeliveryQueueActivity.distOrInf(t, DeliveryQueueActivity.this.myLat, DeliveryQueueActivity.this.myLng));
         meta.append(meta.length() > 0 ? " · " : "").append(t.getJumlahGalon()).append(" galon");
         meta.append(DeliveryQueueActivity.checkoutLegSuffix(t));
         meta.append(DeliveryQueueActivity.receiptSuffix(t.getReceiptNo()));
         meta.append(DeliveryQueueActivity.orderedSuffix(t) + sourceWaSuffix(t.getSourceWa()));
         h.tvMeta.setText(meta.toString());
         h.tvOngkir.setVisibility(t.getOngkir() > (double)0.0F ? 0 : 8);
         DeliveryQueueActivity.bindPickupOnlyBadge(h.tvPickupOnly, DeliveryQueueActivity.isPickupOnly(t), t.commissionPerGalon());
         DeliveryQueueActivity.this.bindProductChips(h.productChips, t);
         Customer custAA = t.getCustomerId() > 0L ? DeliveryQueueActivity.this.customerDao.getById(t.getCustomerId()) : null;
         DeliveryQueueActivity.bindLocationLine(h.tvAdminArea,
               DeliveryQueueActivity.queueLocationLine(DeliveryQueueActivity.areaLabel(custAA, t), jarak));

         boolean lateOpen = DeliveryQueueActivity.isLate(t);
         if (lateOpen) {
            this.startCardBlink(h, 0xFFD32F2F);
         } else if (t.isOrderPriority()) {
            this.startCardBlink(h, -19712);
         } else {
            this.stopCardBlink(h);
         }

         long ms = DeliveryQueueActivity.elapsedMillis(t.getDeliveryQueuedAt());
         DeliveryQueueActivity.bindElapsedBadge(h.tvElapsed, ms);
         String jarakSuffix = jarak != null ? " (" + jarak + ")" : "";
         h.btnMore.setOnClickListener((v) -> {
            PopupMenu menu = new PopupMenu(DeliveryQueueActivity.this, v);
            menu.getMenu().add(0, 1, 0, "\ud83d\udd0d Preview" + jarakSuffix);
            if ("JUAL".equals(t.getType())) {
               menu.getMenu().add(0, 2, 1, "\ud83d\udcac Chat Pesanan");
               menu.getMenu().add(0, 3, 2, "🚰 Jenis Galon");
               menu.getMenu().add(0, 4, 3, "✏️ Ubah Item");
            }
            String rcLabel = RemoteCompleteLogic.menuLabel(DeliveryQueueActivity.this.remoteCompleteOffer(DeliveryQueueActivity.this.trxUuid(t), false, false));
            if (rcLabel != null) menu.getMenu().add(0, 5, 0, rcLabel);
            if (DeliveryQueueActivity.this.currentUserIsAdmin()) menu.getMenu().add(0, 6, 4, "📲 Alihkan ke Perangkat Lain");
            menu.setOnMenuItemClickListener((item) -> {
               switch (item.getItemId()) {
                  case 6:
                     java.util.LinkedHashMap<String, String[]> one = new java.util.LinkedHashMap<>();
                     String oneUuid = DeliveryQueueActivity.this.trxUuid(t);
                     if (oneUuid != null && !oneUuid.isEmpty()) one.put(oneUuid, new String[]{"", safe(t.getCustomerName())});
                     DeliveryQueueActivity.this.pickOpenForwardTarget(one);
                     return true;
                  case 5:
                     DeliveryQueueActivity.this.onRemoteCompleteOpen(t);
                     return true;
                  case 3:
                     DeliveryQueueActivity.this.showGalonTypeDialog(t);
                     return true;
                  case 4:
                     DeliveryQueueActivity.this.showEditItemsDialog(DeliveryQueueActivity.this.trxUuid(t),
                           safe(t.getCustomerName()), DeliveryQueueActivity.this.slugQtyOf(t), hasFreeLines(t));
                     return true;
                  case 1:
                     DeliveryQueueActivity.this.showQueuePreview(t);
                     return true;
                  case 2:
                     DeliveryQueueActivity.this.openOrderChat(t);
                     return true;
                  default:
                     return false;
               }
            });
            menu.show();
         });
         h.btnClaim.setText("\ud83d\ude4b");
         h.btnClaim.setContentDescription("Ambil Alih");
         h.btnClaim.setOnClickListener((v) -> DeliveryQueueActivity.this.confirmAmbilAlih(t));

         // Mode pilih-banyak — perilaku & tampilannya sama persis dengan Tab 2.
         boolean pickingOpen = DeliveryQueueActivity.this.claimSelectOpen;
         boolean pickedOpen = pickingOpen && DeliveryQueueActivity.this.claimSelectedOpen.contains(t.getId());
         h.btnMore.setVisibility(pickingOpen ? 8 : 0);
         h.btnClaim.setVisibility(pickingOpen ? 8 : 0);
         h.card.setStrokeWidth(DeliveryQueueActivity.this.dp(pickedOpen || lateOpen ? 3.0F : 1.0F));
         if (pickedOpen) {
            this.stopCardBlink(h);   // kedip menimpa warna tanda terpilih
            h.card.setStrokeColor(ThemeColors.primary(DeliveryQueueActivity.this));
         }
         h.itemView.setOnClickListener((v) -> {
            if (DeliveryQueueActivity.this.claimSelectOpen) {
               DeliveryQueueActivity.this.toggleClaimOpen(t.getId());
               this.notifyItemChanged(h.getBindingAdapterPosition());
            } else {
               DeliveryQueueActivity.this.showOrderDetail(t);
            }
         });
         h.itemView.setOnLongClickListener((v) -> {
            if (DeliveryQueueActivity.this.claimSelectOpen) {
               return false;
            }
            DeliveryQueueActivity.this.enterClaimSelect(true);
            if (!DeliveryQueueActivity.this.claimSelectOpen) {
               return false;
            }
            DeliveryQueueActivity.this.toggleClaimOpen(t.getId());
            this.notifyDataSetChanged();
            return true;
         });
      }

      public int getItemCount() {
         return this.data.size();
      }

      /** Kedip border kartu; warnanya jadi parameter agar "terlambat" (merah) dan "prioritas"
       *  (oranye) berbagi satu mekanisme, bukan menambah mekanisme kedip kelima di layar ini. */
      private void startCardBlink(VH h, int colorHi) {
         if (h.priorityBlink == null || !h.priorityBlink.isStarted() || h.blinkColor != colorHi) {
            this.stopCardBlink(h);
            ValueAnimator anim = ValueAnimator.ofArgb(new int[]{colorHi, colorHi & 16777215 | 570425344});
            anim.setDuration(700L);
            anim.setRepeatMode(2);
            anim.setRepeatCount(-1);
            anim.addUpdateListener(com.crowja.damiupos.util.LowPowerBlink.stepped(4, (a) -> h.card.setStrokeColor((Integer)a.getAnimatedValue())));
            com.crowja.damiupos.util.LowPowerBlink.track(anim).start();
            h.priorityBlink = anim;
            h.blinkColor = colorHi;
         }
      }

      private void stopCardBlink(VH h) {
         if (h.priorityBlink != null) {
            h.priorityBlink.cancel();
            h.priorityBlink = null;
         }

         h.blinkColor = 0;
         h.card.setStrokeColor(h.defaultStrokeColor);
      }

      public void onViewRecycled(@NonNull VH h) {
         super.onViewRecycled(h);
         this.stopCardBlink(h);
         if (h.tvPriorityBig != null) {
            h.tvPriorityBig.clearAnimation();
            h.tvPriorityBig.setAlpha(1.0F);
         }
      }

      class VH extends RecyclerView.ViewHolder {
         MaterialCardView card;
         TextView tvCustomer;
         TextView tvMeta;
         TextView tvOngkir;
         TextView tvPickupOnly;
         TextView tvAdminArea;
         TextView tvElapsed;
         TextView tvOrderNote;
         MaterialButton btnClaim;
         MaterialButton btnMore;
         LinearLayout productChips;
         TextView tvPriorityBig;
         TextView tvDeadline;
         ValueAnimator priorityBlink;
         int blinkColor;
         final int defaultStrokeColor;

         VH(View v) {
            super(v);
            this.tvDeadline = (TextView)v.findViewById(id.tvDeadline);
            this.tvPriorityBig = (TextView)v.findViewById(id.tvPriorityBig);
            this.card = (MaterialCardView)v.findViewById(id.card);
            this.tvCustomer = (TextView)v.findViewById(id.tvCustomer);
            this.tvMeta = (TextView)v.findViewById(id.tvMeta);
            this.tvOngkir = (TextView)v.findViewById(id.tvOngkir);
            this.tvPickupOnly = (TextView)v.findViewById(id.tvPickupOnly);
            this.tvAdminArea = (TextView)v.findViewById(id.tvAdminArea);
            this.tvOrderNote = (TextView)v.findViewById(id.tvOrderNote);
            this.tvElapsed = (TextView)v.findViewById(id.tvElapsed);
            this.btnClaim = (MaterialButton)v.findViewById(id.btnTakeOver);
            this.btnMore = (MaterialButton)v.findViewById(id.btnMore);
            this.productChips = (LinearLayout)v.findViewById(id.productChips);
            this.defaultStrokeColor = this.card.getStrokeColor();
         }
      }
   }
}
