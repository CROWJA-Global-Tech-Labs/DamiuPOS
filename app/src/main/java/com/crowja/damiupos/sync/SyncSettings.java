package com.crowja.damiupos.sync;

import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.util.PickupDutyLogic;

/**
 * Persisted online-sync configuration (server URL, device token, branch, and the
 * per-entity pull cursors). Backed by the existing key-value {@code settings} table.
 */
public class SyncSettings {

    /** Production server, pre-filled so staff only need to type the provisioning code.
     *  Canonical domain is dashboard.airfrez.com — the old damiupos.hantechno.my.id host
     *  is retired (returns 410), so a fresh provision must default to the new domain. */
    public static final String DEFAULT_BASE_URL = "https://dashboard.airfrez.com";

    /** Customer-facing delivery-tracking base — a DEDICATED subdomain, separate from the
     *  API/dashboard host. Mirrors the backend config/track.php (TRACK_BASE_URL); the
     *  canonical link is {@code https://order.airfrez.com/tracking/{token}}. */
    public static final String DEFAULT_TRACK_BASE_URL = "https://order.airfrez.com";

    private static final String K_BASE_URL    = "sync_base_url";
    private static final String K_TRACK_BASE  = "sync_track_base_url"; // override link lacak (opsional)
    private static final String K_TOKEN       = "sync_token";
    private static final String K_DEVICE_UUID = "sync_device_uuid";
    private static final String K_BRANCH_CODE = "sync_branch_code";
    private static final String K_BRANCH_UUID = "sync_branch_uuid";
    private static final String K_BRANCH_NAME = "sync_branch_name";
    /** Slug cabang (Kelola Cabang di web) untuk link statis airfrez.com/{slug}-qris di struk WA
     *  QRIS — datang dari /api/me (bukan enroll, supaya terisi walau diatur SETELAH HP terdaftar).
     *  "" = belum diatur → struk tak menyertakan baris link QRIS. */
    private static final String K_BRANCH_SLUG = "sync_branch_slug";
    /** Kode 3-karakter prefix ID transaksi struk perangkat ini (App\Support\ReceiptNumber di web)
     *  — datang dari /api/me. "" = belum diatur → cadangan "DEV" dipakai TransactionDao.insert. */
    private static final String K_RECEIPT_CODE = "sync_receipt_code";
    /** Identitas ikon perangkat INI SENDIRI (App\Support\DeviceIcon) — datang dari /api/me, dipakai
     *  pin "Posisi Anda" di panel Preview (peta+kompas+foto+detail gabungan) supaya perangkat ini
     *  tampil dengan identitas yang SAMA di peta manapun (cermin LiveDeviceOverlay utk HP lain). */
    private static final String K_DEVICE_ICON = "sync_device_icon";
    private static final String K_DEVICE_COLOR = "sync_device_color";
    private static final String K_DEVICE_VEHICLE = "sync_device_vehicle";
    private static final String K_ENABLED     = "sync_enabled";
    private static final String K_LAST_AT     = "sync_last_at";
    private static final String K_CURSOR      = "sync_cursor_"; // + entity

    // Mandatory update: the server-published APK (url + its SHA-256) the device must converge to,
    // plus a snooze deadline ("Tunda 1 jam") and a cache of this device's own installed-APK hash.
    private static final String K_UPD_URL = "sync_upd_url";
    private static final String K_UPD_SHA = "sync_upd_sha";
    private static final String K_UPD_NAME = "sync_upd_name";
    private static final String K_UPD_SNOOZE = "sync_upd_snooze_until";   // epoch millis
    private static final String K_UPD_MYSHA = "sync_upd_my_sha";          // cached own-APK sha
    private static final String K_UPD_MYSHA_AT = "sync_upd_my_sha_at";    // PackageInfo.lastUpdateTime

    // Kontrol Versi (dashboard): versi APK yang SEDANG berjalan ditandai DINONAKTIFKAN oleh
    // server (/api/me → version_blocked) → popup "Versi Dinonaktifkan — silakan update".
    // Kode versi ikut disimpan agar flag basi dari versi lama otomatis tak berlaku setelah update.
    private static final String K_VER_BLOCKED      = "sync_ver_blocked";
    private static final String K_VER_BLOCKED_CODE = "sync_ver_blocked_code";
    private static final String K_VER_BLOCKED_NOTE = "sync_ver_blocked_note";

    // Last admin broadcast we've shown (created_at) — REST poll cursor.
    private static final String K_BROADCAST_AT = "sync_broadcast_at";
    // Last device command we've run (created_at) — REST poll cursor.
    private static final String K_COMMAND_AT = "sync_command_at";
    // Throttle: /api/version & /api/me tak perlu tiap tick (60 dtk). Simpan epoch cek terakhir.
    private static final String K_VERSION_CHECK_AT = "sync_version_check_at";
    private static final String K_CONFIG_CHECK_AT  = "sync_config_check_at";

    // Roster perangkat cabang dari /api/me (JSON array [{uuid,name}]) — untuk picker "Perangkat yang
    // ditugaskan" di layar buat transaksi (marketing/SPV). Cache lokal, disegarkan tiap heartbeat.
    private static final String K_DEVICE_ROSTER = "sync_device_roster";
    private static final String K_MAX_LOAD = "sync_max_load";
    /** Batas "Pesanan Terlambat" khusus perangkat INI (menit) dari /api/me; 0 = ikut setelan cabang.
     *  Dibaca SettingsDao.getDeliveryMaxAgeMinutes — kuncinya sengaja lokal (bukan SHAREABLE_KEYS)
     *  supaya pengecualian satu perangkat tak pernah terdorong balik jadi angka cabang. */
    public static final String K_DEVICE_MAX_AGE_MINUTES = "sync_delivery_max_age_minutes";
    // Wilayah penugasan (dari /api/me): pusat cabang {lat,lng} + sektor [{start,device,label}].
    // HP menghitung wilayah pelanggan → default perangkat saat buat trx + "Hanya Pelanggan Wilayah Saya".
    private static final String K_BRANCH_CENTER = "sync_branch_center";
    private static final String K_WILAYAH_ZONES = "sync_wilayah_zones";
    // "Petugas WA Perkenalan" (dari /api/me): perangkat ini bertugas menyapa pelanggan baru hasil
    // promosi marketing → badge jumlah yang belum dikirim WA + notifikasi kedatangan. Zones =
    // JSON array INDEX sektor wilayah yang ia tangani ("[]"/kosong = semua wilayah).
    private static final String K_INTRO_WA = "sync_intro_wa";
    private static final String K_INTRO_WA_ZONES = "sync_intro_wa_zones";
    /** Perangkat ini "Pengiriman Terpandu" (dicentang admin di web → /api/me). */
    private static final String K_GUIDED_DELIVERY = "sync_guided_delivery";
    /** "📷 Wajib Foto Bukti Selesai" khusus perangkat ini (toggle halaman Perangkat → /api/me
     *  delivery_proof_required). Kunci LOKAL, di-OR dengan setelan cabang di DeliveryProofPolicy. */
    private static final String K_DEVICE_PROOF_REQUIRED = "sync_device_proof_required";
    /** 🧺 Gerbang checkout multi-lokasi dari /api/me ("checkout_multi_enabled") — kunci LOKAL (bukan
     *  app_settings tersinkron), jadi tak pernah terdorong balik ke server. */
    private static final String K_CHECKOUT_MULTI = "sync_checkout_multi_enabled";
    private static final String K_CHECKOUT_MULTI_BLOCKER = "sync_checkout_multi_blocker";
    /** 📥 "Peringatan Galon Kembali di sekitar rute" per perangkat (halaman Perangkat → /api/me
     *  pickup_alert_enabled / pickup_alert_radius_m). Kunci LOKAL; bawaan AKTIF, 50 m. */
    private static final String K_PICKUP_ALERT = "sync_pickup_alert_enabled";
    private static final String K_PICKUP_ALERT_RADIUS = "sync_pickup_alert_radius_m";
    /** 📥 "Galon Kembali Wajib Diambil" per perangkat (/api/me pickup_duty_*). Kunci LOKAL; bawaan MATI. */
    private static final String K_PICKUP_DUTY = "sync_pickup_duty_enabled";
    private static final String K_PICKUP_DUTY_RADIUS = "sync_pickup_duty_radius_m";
    private static final String K_PICKUP_DUTY_CUT = "sync_pickup_duty_cut_percent";

    // Track this device's staff location while clocked in (default on when enrolled).
    private static final String K_LOC_ENABLED = "sync_loc_enabled";
    // How often to report location while clocked in, in seconds (admin-configurable; default 10 min).
    private static final String K_LOC_INTERVAL = "sync_loc_interval";

    // Branch-authoritative gallon stock from the server (shown verbatim so the device's Stok Galon
    // == dashboard, regardless of which transactions this phone holds locally).
    private static final String K_STOK_HAVE     = "sync_stok_have";   // "1" once received at least once
    private static final String K_STOK_MASUK    = "sync_stok_masuk";
    private static final String K_STOK_KELUAR   = "sync_stok_keluar";
    private static final String K_STOK_KEMBALI  = "sync_stok_kembali";
    private static final String K_STOK_TERSEDIA = "sync_stok_tersedia";

    private final SettingsDao settings;

    public SyncSettings(SettingsDao settings) {
        this.settings = settings;
    }

    public String getBaseUrl()      { return trimSlash(settings.get(K_BASE_URL, "")); }
    public void setBaseUrl(String v){ settings.set(K_BASE_URL, trimSlash(v)); }

    /** Base link lacak pelanggan ({@link #DEFAULT_TRACK_BASE_URL}); bisa di-override
     *  (mis. dari app_settings dashboard) kalau domain tracking berubah. */
    public String getTrackBaseUrl() {
        String v = trimSlash(settings.get(K_TRACK_BASE, ""));
        return v.isEmpty() ? DEFAULT_TRACK_BASE_URL : v;
    }
    public void setTrackBaseUrl(String v) { settings.set(K_TRACK_BASE, v != null ? trimSlash(v) : ""); }

    public String getToken()        { return settings.get(K_TOKEN, ""); }
    public void setToken(String v)  { settings.set(K_TOKEN, v != null ? v : ""); }

    public String getDeviceUuid()       { return settings.get(K_DEVICE_UUID, ""); }
    public void setDeviceUuid(String v) { settings.set(K_DEVICE_UUID, v != null ? v : ""); }

    /** Roster perangkat cabang (JSON array [{uuid,name}]) dari /api/me — cache untuk picker penugasan. */
    public String getDeviceRoster()       { return settings.get(K_DEVICE_ROSTER, ""); }
    public void setDeviceRoster(String v) { settings.set(K_DEVICE_ROSTER, v != null ? v : ""); }

    /** MUATAN MAX perangkat ini (galon sekali jalan) dari /api/me — dasar Strategi Pengiriman.
     *  0 = belum diatur di dashboard → seluruh antrean dianggap satu rit. */
    public int getMaxLoad() {
        try {
            return Integer.parseInt(settings.get(K_MAX_LOAD, "0"));
        } catch (Exception e) {
            return 0;
        }
    }

    public void setMaxLoad(int v) { settings.set(K_MAX_LOAD, String.valueOf(Math.max(0, v))); }

    /** Nama armada terpilih (dari /api/me); kosong = belum memilih. */
    public String getArmadaName() { return settings.get("sync_armada_name", ""); }
    public boolean isArmadaNonDelivery() { return "1".equals(settings.get("sync_armada_non_delivery", "0")); }
    public void setArmadaNonDelivery(boolean v) { settings.set("sync_armada_non_delivery", v ? "1" : "0"); }
    public void setArmadaName(String v) { settings.set("sync_armada_name", v != null ? v : ""); }
    /** Id server armada terpilih (dari /api/me & pemilih armada); 0 = belum/Non Delivery. */
    public long getArmadaId() { try { return Long.parseLong(settings.get("sync_armada_id", "0")); } catch (NumberFormatException e) { return 0L; } }
    public void setArmadaId(long v) { settings.set("sync_armada_id", String.valueOf(Math.max(0L, v))); }
    /** Salinan terakhir daftar armada aktif cabang (JSON array {id,name,...} dari /api/armadas) — untuk
     *  pemilih armada di form Pengeluaran Kendaraan saat offline dan menampilkan nama armada di daftar. */
    public String getArmadaListJson() { return settings.get("sync_armada_list", ""); }
    public void setArmadaListJson(String v) { settings.set("sync_armada_list", v != null ? v : ""); }
    /** Nama armada untuk id server ini dari salinan daftar; "Armada #id" bila tak dikenal, "" bila id 0. */
    public String armadaNameFor(long id) {
        if (id <= 0) return "";
        try {
            org.json.JSONArray a = new org.json.JSONArray(getArmadaListJson());
            for (int i = 0; i < a.length(); i++) {
                org.json.JSONObject o = a.optJSONObject(i);
                if (o != null && o.optLong("id") == id) return o.optString("name", "Armada #" + id);
            }
        } catch (Exception ignored) {
        }
        return "Armada #" + id;
    }
    /** Nama operator pasangan pada armada "kirim bersama" (kosong = mengirim sendiri). */
    public String getArmadaPartner() { return settings.get("sync_armada_partner", ""); }
    public void setArmadaPartner(String v) { settings.set("sync_armada_partner", v != null ? v : ""); }

    /** Server: HP delivery ini belum punya armada padahal cabangnya punya. */
    public boolean isArmadaRequired() { return "1".equals(settings.get("sync_armada_required", "0")); }
    public void setArmadaRequired(boolean v) { settings.set("sync_armada_required", v ? "1" : "0"); }

    /** Baru login: staf wajib memilih armada lagi walau HP ini sudah punya pilihan lama. */
    public boolean isArmadaPromptPending() { return "1".equals(settings.get("sync_armada_prompt_pending", "0")); }
    public void setArmadaPromptPending(boolean v) { settings.set("sync_armada_prompt_pending", v ? "1" : "0"); }

    /** Staf (id lokal) yang baru absen Masuk dan belum selesai ditanya ({@code IssueArrival}); 0 = tak ada. */
    public long getMissedDutyUser() {
        try {
            return Long.parseLong(settings.get("missed_duty_user", "0"));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
    /** Dipanggil saat absen Masuk. Rit yang masih tercatat berjalan saat itu sisa dari sebelumnya. */
    public void startMissedDuty(long uid) {
        String today = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(new java.util.Date());
        // Login ulang di hari yang sama dan belum sempat ditanya: rit yang berjalan sekarang bukan sisa kemarin.
        if (getMissedDutyUser() == uid && today.equals(settings.get("missed_duty_day", ""))) return;
        settings.set(SettingsDao.K_MISSED_DUTY_OLD_RUN, android.text.TextUtils.join(",", settings.getDeliveryRunningTrxIds()));
        settings.set("missed_duty_day", today);
        settings.set("missed_duty_user", String.valueOf(uid));
        setMissedDutyAt(0);
    }
    /** Baru ditanyakan sesudah waktu ini (epoch ms); 0 = sekarang juga. */
    public long getMissedDutyAt() {
        try {
            return Long.parseLong(settings.get("missed_duty_at", "0"));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
    public void setMissedDutyAt(long at) { settings.set("missed_duty_at", String.valueOf(at)); }
    public void clearMissedDuty() { settings.set("missed_duty_user", "0"); }
    public java.util.Set<Long> getMissedDutyOldRun() {
        java.util.Set<Long> out = new java.util.HashSet<>();
        for (String id : settings.get(SettingsDao.K_MISSED_DUTY_OLD_RUN, "").split(",")) {
            try {
                out.add(Long.parseLong(id.trim()));
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    /** Batas umur antrean khusus perangkat ini (menit) dari /api/me; 0 = tak ada pengecualian. */
    public int getDeviceMaxAgeMinutes() {
        try {
            return Integer.parseInt(settings.get(K_DEVICE_MAX_AGE_MINUTES, "0"));
        } catch (Exception e) {
            return 0;
        }
    }

    public void setDeviceMaxAgeMinutes(int v) {
        settings.set(K_DEVICE_MAX_AGE_MINUTES, String.valueOf(Math.max(0, v)));
    }

    /** Pusat cabang {lat,lng} (JSON) untuk hitung wilayah; "" bila belum diset. */
    public String getBranchCenter()       { return settings.get(K_BRANCH_CENTER, ""); }
    public void setBranchCenter(String v) { settings.set(K_BRANCH_CENTER, v != null ? v : ""); }

    /** Sektor wilayah (JSON array [{start,device,label}]); "" / "[]" bila belum diatur. */
    public String getWilayahZones()       { return settings.get(K_WILAYAH_ZONES, ""); }
    public void setWilayahZones(String v) { settings.set(K_WILAYAH_ZONES, v != null ? v : ""); }

    /** Perangkat ini "Petugas WA Perkenalan"? (dicentang admin di web → /api/me). */
    /** Perangkat dicentang "Delivery" di web (/api/me is_delivery). Default MATI (server lama). */
    public boolean isDeliveryDevice()      { return "1".equals(settings.get("sync_is_delivery_device", "0")); }
    public void setDeliveryDevice(boolean v) { settings.set("sync_is_delivery_device", v ? "1" : "0"); }

    public boolean isIntroWaDevice()      { return "1".equals(settings.get(K_INTRO_WA, "0")); }
    public void setIntroWaDevice(boolean v) { settings.set(K_INTRO_WA, v ? "1" : "0"); }

    /** INDEX sektor wilayah yang ditangani (JSON array int); "" / "[]" = SEMUA wilayah. */
    public String getIntroWaZones()       { return settings.get(K_INTRO_WA_ZONES, ""); }
    public void setIntroWaZones(String v) { settings.set(K_INTRO_WA_ZONES, v != null ? v : ""); }

    public boolean isGuidedDeliveryDevice()        { return "1".equals(settings.get(K_GUIDED_DELIVERY, "0")); }
    public void setGuidedDeliveryDevice(boolean v) { settings.set(K_GUIDED_DELIVERY, v ? "1" : "0"); }
    public boolean isDeviceProofRequired()         { return "1".equals(settings.get(K_DEVICE_PROOF_REQUIRED, "0")); }
    public void setDeviceProofRequired(boolean v)  { settings.set(K_DEVICE_PROOF_REQUIRED, v ? "1" : "0"); }

    /** 📥 Peringatan Galon Kembali di sekitar rute aktif di HP ini? Bawaan AKTIF (belum pernah diatur). */
    public boolean isPickupAlertEnabled()         { return !"0".equals(settings.get(K_PICKUP_ALERT, "1")); }
    public void setPickupAlertEnabled(boolean v)  { settings.set(K_PICKUP_ALERT, v ? "1" : "0"); }

    /** Radius peringatan galon kembali (meter), dibatasi 10–500; bawaan 50. */
    public int getPickupAlertRadiusM() {
        try {
            return com.crowja.damiupos.util.PickupNearbyLogic.clampRadius(Integer.parseInt(
                    settings.get(K_PICKUP_ALERT_RADIUS, String.valueOf(com.crowja.damiupos.util.PickupNearbyLogic.DEFAULT_RADIUS_M)).trim()));
        } catch (Exception e) {
            return com.crowja.damiupos.util.PickupNearbyLogic.DEFAULT_RADIUS_M;
        }
    }

    public void setPickupAlertRadiusM(int v) {
        settings.set(K_PICKUP_ALERT_RADIUS, String.valueOf(com.crowja.damiupos.util.PickupNearbyLogic.clampRadius(v)));
    }

    /** 📥 HP ini wajib sekalian mengambil galon kembali di sekitar pesanan yang diantarnya? Bawaan MATI. */
    public boolean isPickupDutyEnabled() { return "1".equals(settings.get(K_PICKUP_DUTY, "0")); }

    /** Radius (meter) dari TITIK PESANAN, 10–1000; bawaan 100. */
    public int getPickupDutyRadiusM() { return pickupDutyRule().radiusM; }

    /** Potongan poin pesanan antar (%), 0–100; bawaan 30. */
    public int getPickupDutyCutPercent() { return pickupDutyRule().cutPercent; }

    private PickupDutyLogic.Rule pickupDutyRule() {
        return PickupDutyLogic.parseRule(settings.get(K_PICKUP_DUTY, "0"),
                settings.get(K_PICKUP_DUTY_RADIUS, ""), settings.get(K_PICKUP_DUTY_CUT, ""));
    }

    public void setPickupDutyRule(PickupDutyLogic.Rule r) {
        settings.set(K_PICKUP_DUTY, r.enabled ? "1" : "0");
        settings.set(K_PICKUP_DUTY_RADIUS, String.valueOf(r.radiusM));
        settings.set(K_PICKUP_DUTY_CUT, String.valueOf(r.cutPercent));
    }

    /**
     * 🧺 HP ini boleh MEMBUAT checkout multi-lokasi? Keputusan SERVER lewat /api/me — setelan dashboard
     * DAN gerbang rollout (semua HP delivery sudah ber-APK baru) dinilai di server, HP hanya menyimpan
     * vonisnya (OnlineTasks.refreshConfig). Default MATI: server lama tak mengirim kuncinya. Leg yang
     * SUDAH ada tetap tampil/diantar normal — gerbang ini hanya untuk membuat yang baru.
     */
    public boolean isCheckoutMultiEnabled()        { return "1".equals(settings.get(K_CHECKOUT_MULTI, "0")); }
    public void setCheckoutMultiEnabled(boolean v) { settings.set(K_CHECKOUT_MULTI, v ? "1" : "0"); }

    /** Alasan gerbang checkout multi-lokasi tertutup dari /api/me (checkout_multi_blocker); "" = tak ada. */
    public String getCheckoutMultiBlocker()          { return settings.get(K_CHECKOUT_MULTI_BLOCKER, ""); }
    public void setCheckoutMultiBlocker(String v)    { settings.set(K_CHECKOUT_MULTI_BLOCKER, v == null ? "" : v); }

    /**
     * Nilai mentah {@code r.opt("checkout_multi_blocker")} dari /api/me → teks alasan. Hanya String yang
     * dipakai; null/absen/JSONObject.NULL → "". Murni — diuji di JVM (src/test).
     */
    public static String parseCheckoutMultiBlocker(Object raw) {
        return raw instanceof String ? ((String) raw).trim() : "";
    }

    /**
     * Nilai mentah {@code r.opt("checkout_multi_enabled")} dari /api/me → aktif? Kontraknya boolean;
     * 1 / "1" / "true" ikut diterima. Kunci absen (server lama), null, 0, atau nilai lain = MATI.
     * Murni — diuji di JVM (src/test).
     */
    public static boolean parseCheckoutMultiEnabled(Object raw) {
        if (raw instanceof Boolean) return (Boolean) raw;
        if (raw instanceof Number) return ((Number) raw).doubleValue() == 1;
        if (raw instanceof String) {
            String v = ((String) raw).trim();
            return "1".equals(v) || "true".equalsIgnoreCase(v);
        }
        return false;
    }

    // Throttle cek versi/config: hemat request pada HP 24/7 (pull sudah membawa data + heartbeat).
    public long getVersionCheckAt() { return parseLong(settings.get(K_VERSION_CHECK_AT, "0")); }
    public void setVersionCheckAt(long v) { settings.set(K_VERSION_CHECK_AT, String.valueOf(v)); }
    public long getConfigCheckAt()  { return parseLong(settings.get(K_CONFIG_CHECK_AT, "0")); }
    public void setConfigCheckAt(long v)  { settings.set(K_CONFIG_CHECK_AT, String.valueOf(v)); }
    private static long parseLong(String s) {
        try { return Long.parseLong(s != null ? s.trim() : "0"); } catch (Exception e) { return 0; }
    }

    public String getBranchCode()       { return settings.get(K_BRANCH_CODE, ""); }
    public String getBranchUuid()       { return settings.get(K_BRANCH_UUID, ""); }
    public String getBranchName()       { return settings.get(K_BRANCH_NAME, ""); }
    public void setBranch(String code, String uuid, String name) {
        settings.set(K_BRANCH_CODE, code != null ? code : "");
        settings.set(K_BRANCH_UUID, uuid != null ? uuid : "");
        settings.set(K_BRANCH_NAME, name != null ? name : "");
    }

    public String getBranchSlug()       { return settings.get(K_BRANCH_SLUG, ""); }
    public void setBranchSlug(String v) { settings.set(K_BRANCH_SLUG, v != null ? v : ""); }

    public String getReceiptCode()       { return settings.get(K_RECEIPT_CODE, ""); }
    public void setReceiptCode(String v) { settings.set(K_RECEIPT_CODE, v != null ? v : ""); }

    public String getDeviceIcon()        { return settings.get(K_DEVICE_ICON, ""); }
    public void setDeviceIcon(String v)  { settings.set(K_DEVICE_ICON, v != null ? v : ""); }
    public String getDeviceColor()       { return settings.get(K_DEVICE_COLOR, ""); }
    public void setDeviceColor(String v) { settings.set(K_DEVICE_COLOR, v != null ? v : ""); }
    public String getDeviceVehicle()       { return settings.get(K_DEVICE_VEHICLE, ""); }
    public void setDeviceVehicle(String v) { settings.set(K_DEVICE_VEHICLE, v != null ? v : ""); }

    public boolean isEnabled()        { return "1".equals(settings.get(K_ENABLED, "0")); }
    public void setEnabled(boolean v) { settings.set(K_ENABLED, v ? "1" : "0"); }

    public boolean isEnrolled() {
        return !getToken().isEmpty() && !getBaseUrl().isEmpty();
    }

    public String getLastSyncAt()       { return settings.get(K_LAST_AT, ""); }
    public void setLastSyncAt(String v) { settings.set(K_LAST_AT, v != null ? v : ""); }

    public String getCursor(String entity)            { return settings.get(K_CURSOR + entity, ""); }
    public void setCursor(String entity, String value){ settings.set(K_CURSOR + entity, value != null ? value : ""); }

    // ---- Branch-authoritative gallon stock (server-computed; device displays it verbatim) ----
    public void setStokGalon(int masuk, int keluar, int kembali, int tersedia) {
        settings.set(K_STOK_MASUK, String.valueOf(masuk));
        settings.set(K_STOK_KELUAR, String.valueOf(keluar));
        settings.set(K_STOK_KEMBALI, String.valueOf(kembali));
        settings.set(K_STOK_TERSEDIA, String.valueOf(tersedia));
        settings.set(K_STOK_HAVE, "1");
    }
    /** True once the server's branch stok has been pulled at least once (else fall back to local compute). */
    public boolean hasServerStok() { return "1".equals(settings.get(K_STOK_HAVE, "0")); }
    public int getStokMasuk()    { return parseIntOr(settings.get(K_STOK_MASUK, "0")); }
    public int getStokKeluar()   { return parseIntOr(settings.get(K_STOK_KELUAR, "0")); }
    public int getStokKembali()  { return parseIntOr(settings.get(K_STOK_KEMBALI, "0")); }
    public int getStokTersedia() { return parseIntOr(settings.get(K_STOK_TERSEDIA, "0")); }

    // ---- Kuota galon selesai hari ini staf yang memegang HP ini (server StaffGalonQuota, pull "kuota_galon") ----
    private static final String K_KUOTA_QUOTA = "sync_kuota_galon_quota";   // "" = tanpa batas / belum diterima
    private static final String K_KUOTA_DONE  = "sync_kuota_galon_done";
    private static final String K_KUOTA_DAY   = "sync_kuota_galon_day";     // yyyy-MM-dd saat diterima

    public void setKuotaGalon(int quota, int done) {
        settings.set(K_KUOTA_QUOTA, String.valueOf(quota));
        settings.set(K_KUOTA_DONE, String.valueOf(done));
        settings.set(K_KUOTA_DAY, today());
    }
    public void clearKuotaGalon() { settings.set(K_KUOTA_QUOTA, ""); }
    /** Kuota hari ini, -1 = tanpa batas (atau data kemarin — hitungannya sudah kembali nol). */
    public int getKuotaGalonQuota() {
        String q = settings.get(K_KUOTA_QUOTA, "");
        if (q == null || q.isEmpty() || !today().equals(settings.get(K_KUOTA_DAY, ""))) return -1;
        return parseIntOr(q);
    }
    public int getKuotaGalonDone() { return parseIntOr(settings.get(K_KUOTA_DONE, "0")); }

    private static String today() {
        return new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(new java.util.Date());
    }

    private static int parseIntOr(String s) {
        try { return Integer.parseInt(s != null ? s.trim() : "0"); } catch (Exception e) { return 0; }
    }

    /** One-time recovery flag: re-pull staff & products once after the "web staff appears" fix
     *  (their cursor had advanced past rows whose insert previously failed on the NOT NULL pin). */
    private static final String K_REPULL_STAFF = "sync_repull_staff_v1";
    public boolean needsStaffRepull() { return ! "1".equals(settings.get(K_REPULL_STAFF, "0")); }
    public void markStaffRepulled()   { settings.set(K_REPULL_STAFF, "1"); }

    /** Self-healing: dipanggil layar login saat whitelist device_staff_logins menyebut staf yang
     *  tak dikenal sama sekali di tabel users lokal (cursor "staff" macet/kehabisan sebelum
     *  sampai ke baris itu) — memaksa satu tarik-ulang staf dari epoch pada sync berikutnya. */
    public void forceStaffRepull() { settings.set(K_REPULL_STAFF, "0"); }

    /** One-time full re-pull of customers when the app first runs after the "customers are
     *  branch-wide" change: the local cursor sits past other devices' existing customers (older
     *  updated_at), so reset it once to fetch ALL branch customers + their is_mine flag.
     *  <p>Bumped to v2: the v1 re-pull ran against the pre-fix single-page, tie-UNsafe pull, so
     *  devices whose cursor stalled on a big same-timestamp customer cluster (bulk import) are
     *  missing rows. v2 forces one more epoch re-pull now that pull() drains all pages and the
     *  server cursor is tie-safe (updated_at,uuid) — recovering every branch customer.
     *  <p>Bumped to v3: this build adds pull-only branch aggregate columns (srv_trx/ordered/…) +
     *  origin_label; a fresh epoch re-pull populates them on every existing customer row.
     *  <p>Bumped to v5: build v1.4.1 adds srv_last_jual (order terakhir lintas perangkat — dasar
     *  Daftar Kunjungan); tanpa re-pull kolomnya NULL di semua baris lama dan daftar kunjungan
     *  menilai semua pelanggan "belum pernah order" sampai barisnya kebetulan berubah di server.
     *  <p>Bumped to v6: build v1.4.3 adds srv_promo_galon + srv_promo_pulled (galon promo gratis
     *  & yang sudah ditarik, lintas perangkat — Tarik Galon Promosi); tanpa re-pull kolomnya 0 di
     *  semua baris lama: penarikan pelanggan hasil sync tertolak keliru DAN penarikan perangkat
     *  lain tak terlihat (tawaran tarik-ulang) sampai barisnya kebetulan berubah di server.
     *  <p>Bumped to v7: build ini menambah srv_held ("Galon Dipinjam" = saldo berjalan floor-0,
     *  galon fisik di konsumen, lintas perangkat); tanpa re-pull kolomnya 0 di semua baris lama →
     *  pelanggan tukar tetap tampil 0 sampai barisnya kebetulan berubah di server.
     *  <p>Bumped to v10: build ini menambah kolom priority_* (Pelanggan Prioritas); tanpa re-pull,
     *  pelanggan yang sudah ditandai prioritas di web tampil biasa di HP sampai barisnya kebetulan
     *  berubah di server.
     *  <p>Bumped to v11: kartu "Galon Beredar" kini menjumlah srv_held per pelanggan (bukan lagi
     *  Σ transaksi LOKAL) — baris lama yang srv_held-nya belum terisi akan membuat angkanya kecil
     *  sampai barisnya kebetulan berubah di server. SEKALIGUS memulihkan perangkat yang tertinggal
     *  tombstone: tarik-ulang dari epoch menerima kembali baris terhapus (server mengirim withTrashed)
     *  sehingga pelanggan basi ikut terhapus — gejalanya jumlah CUST beda antar-HP padahal pelanggan
     *  itu data se-cabang. */
    private static final String K_REPULL_CUSTOMERS = "sync_repull_customers_v11";
    public boolean needsCustomerRepull() { return ! "1".equals(settings.get(K_REPULL_CUSTOMERS, "0")); }
    public void markCustomerRepulled()   { settings.set(K_REPULL_CUSTOMERS, "1"); }

    /**
     * Tarik-ulang PENUH buku besar Hutang/Cashback dari epoch, SEKALI per versi kunci — lalu
     * {@code SyncEngine.pruneStaleRows} membuang baris lokal yang ternyata TAK ADA di server.
     *
     * <p>Kenapa perlu: saldo = Σdebt − Σpayment, jadi SATU baris yang beda saja membuat angkanya
     * salah. Pull biasa hanya mengirim baris {@code updated_at > cursor}, dan penghapusan disebar
     * lewat TOMBSTONE (soft delete). Baris yang lenyap dari server TANPA tombstone — mis. terhapus
     * keras (hard delete) langsung di database — tak akan pernah disebutkan lagi oleh pull mana pun,
     * sehingga perangkat yang sudah menariknya menyimpannya SELAMANYA dan saldonya menyimpang dari
     * dashboard tanpa ada yang bisa mengoreksi. Kasus nyata 2026-08-29: 3 baris terhapus keras saat
     * uji coba → HP menghitung Rp 21.000 sementara web Rp 42.000.
     *
     * <p>Naikkan versi kunci ini (v2 → v3 → …) kapan pun buku besar perlu direkonsiliasi ulang
     * menyeluruh di seluruh armada.
     */
    private static final String K_REPULL_DEBTS = "sync_repull_debts_v2";
    public boolean needsDebtRepull() { return ! "1".equals(settings.get(K_REPULL_DEBTS, "0")); }
    public void markDebtRepulled()   { settings.set(K_REPULL_DEBTS, "1"); }

    /** Sekali saja setelah DB v99 (kolom chat_session_at): APK lama membuang kunci tak dikenal itu
     *  dari pull lalu kursor transaksinya sudah melewatinya — mundurkan kursor "transactions" 72 jam
     *  supaya order agen AI yang baru-baru ini punya sesi chat mendapat tombol "💬 Chat Pesanan". */
    private static final String K_REPULL_TRX_LOOKBACK = "sync_repull_trx_lookback_v99";
    public boolean needsTrxLookbackRepull() { return ! "1".equals(settings.get(K_REPULL_TRX_LOOKBACK, "0")); }
    public void markTrxLookbackRepulled()   { settings.set(K_REPULL_TRX_LOOKBACK, "1"); }

    /** Kursor "transactions" mundur 72 jam (aritmetika jam-dinding murni: diurai & diformat dalam
     *  UTC, tanpa konversi zona), dalam bentuk lama tanpa "|uuid" (tie-safe). Null bila kursor kosong
     *  atau tak bisa diurai → biarkan kursor apa adanya. Murni — diuji di JVM (src/test). */
    public static String trxLookbackCursor(String cursor) {
        return trxLookbackCursor(cursor, 72);
    }

    /** Sama dengan {@link #trxLookbackCursor(String)} tapi mundur {@code hours} jam. */
    public static String trxLookbackCursor(String cursor, int hours) {
        if (cursor == null || cursor.isEmpty()) return null;
        try {
            String ts = cursor.split("\\|", 2)[0];
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US);
            f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            f.setLenient(false);
            java.util.Date d = f.parse(ts.substring(0, 19));
            if (d == null) return null;
            return f.format(new java.util.Date(d.getTime() - hours * 3600_000L)) + ".000000";
        } catch (Exception e) {
            return null;
        }
    }

    /** Rising-edge flag: sudah pernah memperingatkan admin soal jenis galon ganda
     *  (Kasus B upgrade). Diset saat duplikat terdeteksi, di-reset saat sudah bersih,
     *  supaya notifikasi tidak spam tiap sinkron. */
    private static final String K_WARNED_DUP_PRODUCTS = "sync_warned_dup_products";
    public boolean wasDupProductsWarned() { return "1".equals(settings.get(K_WARNED_DUP_PRODUCTS, "0")); }
    public void setDupProductsWarned(boolean v) { settings.set(K_WARNED_DUP_PRODUCTS, v ? "1" : "0"); }

    // ---- Mandatory APK update (hash-based) ----
    /** Store the server-published APK to converge to. A NEW apk (different sha) resets any snooze. */
    public void setUpdate(String url, String sha, String name) {
        String prev = getUpdateSha();
        settings.set(K_UPD_URL, url != null ? url : "");
        settings.set(K_UPD_SHA, sha != null ? sha : "");
        settings.set(K_UPD_NAME, name != null ? name : "");
        if (sha != null && !sha.equalsIgnoreCase(prev)) settings.set(K_UPD_SNOOZE, "0");
    }
    public String getUpdateUrl()  { return settings.get(K_UPD_URL, ""); }
    public String getUpdateSha()  { return settings.get(K_UPD_SHA, ""); }
    public String getUpdateName() { return settings.get(K_UPD_NAME, ""); }
    public long getSnoozeUntil()  { try { return Long.parseLong(settings.get(K_UPD_SNOOZE, "0")); } catch (Exception e) { return 0L; } }
    public void setSnoozeUntil(long ms) { settings.set(K_UPD_SNOOZE, String.valueOf(ms)); }
    /** Sejak kapan HP ini tertinggal dari APK wajib (0 = tidak tertinggal) — batas "Tunda 1 jam". */
    private static final String K_UPD_BEHIND_SINCE = "upd_behind_since";
    public long getUpdateBehindSince() { try { return Long.parseLong(settings.get(K_UPD_BEHIND_SINCE, "0")); } catch (Exception e) { return 0L; } }
    public void setUpdateBehindSince(long ms) { settings.set(K_UPD_BEHIND_SINCE, String.valueOf(ms)); }
    public String getCachedMyApkSha()   { return settings.get(K_UPD_MYSHA, ""); }
    public long getCachedMyApkShaAt()   { try { return Long.parseLong(settings.get(K_UPD_MYSHA_AT, "0")); } catch (Exception e) { return 0L; } }
    public void setCachedMyApkSha(String sha, long lastUpdateTime) {
        settings.set(K_UPD_MYSHA, sha != null ? sha : "");
        settings.set(K_UPD_MYSHA_AT, String.valueOf(lastUpdateTime));
    }

    // ---- Kontrol Versi (versi APK dinonaktifkan dari dashboard) ----
    /** Simpan status blokir versi dari /api/me, diikat ke versionCode yang dinilai. */
    public void setVersionBlocked(boolean blocked, int versionCode, String note) {
        settings.set(K_VER_BLOCKED, blocked ? "1" : "0");
        settings.set(K_VER_BLOCKED_CODE, String.valueOf(versionCode));
        settings.set(K_VER_BLOCKED_NOTE, note != null ? note : "");
    }

    /** True bila versi yang SEDANG berjalan yang diblok (flag milik versi lain diabaikan). */
    public boolean isVersionBlocked(int currentVersionCode) {
        return "1".equals(settings.get(K_VER_BLOCKED, "0"))
                && parseIntOr(settings.get(K_VER_BLOCKED_CODE, "0")) == currentVersionCode;
    }

    public String getVersionBlockedNote() { return settings.get(K_VER_BLOCKED_NOTE, ""); }

    /** Cursor for the broadcasts REST poll (last shown created_at). */
    public String getBroadcastCursor()       { return settings.get(K_BROADCAST_AT, ""); }
    public void setBroadcastCursor(String v) { settings.set(K_BROADCAST_AT, v != null ? v : ""); }

    /** Cursor for the device-commands REST poll (last run created_at). */
    public String getCommandCursor()         { return settings.get(K_COMMAND_AT, ""); }
    public void setCommandCursor(String v)   { settings.set(K_COMMAND_AT, v != null ? v : ""); }

    public boolean isLocationTrackingEnabled()  { return "1".equals(settings.get(K_LOC_ENABLED, "1")); }
    public void setLocationTrackingEnabled(boolean v) { settings.set(K_LOC_ENABLED, v ? "1" : "0"); }

    /** Location reporting interval while clocked in, in ms (default 10 min). Min 60s. */
    public long getLocationIntervalMs() { return getLocationIntervalSeconds() * 1000L; }
    public int getLocationIntervalSeconds() {
        // Floor 10s (not 60): the server hands back 15s while a delivery is in progress for live
        // tracking; a 60s floor would silently cap that back to 60s and break near-real-time GPS.
        try { return Math.max(10, Integer.parseInt(settings.get(K_LOC_INTERVAL, "600"))); }
        catch (Exception e) { return 600; }
    }
    public void setLocationIntervalSeconds(int sec) {
        settings.set(K_LOC_INTERVAL, String.valueOf(Math.max(10, sec)));
    }

    /** Forget enrollment (e.g. unbind device). */
    public void clear() {
        setToken("");
        setEnabled(false);
        setCheckoutMultiEnabled(false);   // vonis server lama tak berlaku lagi tanpa server
        setCheckoutMultiBlocker("");
        setPickupDutyRule(PickupDutyLogic.parseRule(null, null, null));   // idem: tanpa server tak ada kewajiban
    }

    private static String trimSlash(String url) {
        if (url == null) return "";
        url = url.trim();
        while (url.endsWith("/")) url = url.substring(0, url.length() - 1);
        return url;
    }
}
