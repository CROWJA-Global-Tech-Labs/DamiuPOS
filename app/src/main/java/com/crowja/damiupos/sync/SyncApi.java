package com.crowja.damiupos.sync;

import androidx.annotation.Nullable;

import com.crowja.damiupos.util.PhoneConflictPolicy;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/** Thin synchronous REST client for the DAMIU POS sync backend (call off the main thread). */
public class SyncApi {

    public static class SyncException extends Exception {
        public final int code;
        /** Raw response body (often JSON like {"message":"..."}) — for surfacing server errors. */
        public final String body;
        public SyncException(int code, String message) {
            super("HTTP " + code + ": " + message);
            this.code = code;
            this.body = message;
        }

        /** Pesan ramah dari body galat server — {@code {"message":"..."}} atau
         *  {@code {"error":{"message":"..."}}}; null bila body kosong / bukan JSON / tanpa pesan. */
        @Nullable
        public String serverMessage() {
            if (body == null || body.trim().isEmpty()) return null;
            try {
                JSONObject o = new JSONObject(body);
                String m = o.optString("message", "");
                if (m.isEmpty()) {
                    JSONObject err = o.optJSONObject("error");
                    if (err != null) m = err.optString("message", "");
                }
                return m.isEmpty() ? null : m;
            } catch (Exception e) {
                return null;   // mis. halaman galat HTML dari proxy/CDN
            }
        }
    }

    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");

    private final OkHttpClient client;
    private final SyncSettings cfg;

    public SyncApi(SyncSettings cfg) {
        this.cfg = cfg;
        // Client proses-tunggal (berbagi ConnectionPool → keep-alive dipakai ulang, tak ada
        // handshake TLS baru tiap request meski SyncApi dibuat ulang tiap sync/tick).
        this.client = Http.SHARED;
    }

    public JSONObject enroll(String baseUrl, String enrollKey, @Nullable String deviceUuid,
                             String name, int versionCode, String versionName,
                             @Nullable JSONObject settings) throws Exception {
        JSONObject body = new JSONObject();
        body.put("enroll_key", enrollKey);
        if (deviceUuid != null && !deviceUuid.isEmpty()) body.put("device_uuid", deviceUuid);
        body.put("device_name", name);
        body.put("platform", "android");
        body.put("app_version_code", versionCode);
        body.put("app_version_name", versionName);
        // Current phone settings → archived server-side before the dashboard config overwrites them.
        if (settings != null && settings.length() > 0) body.put("settings", settings);
        return post(trim(baseUrl) + "/api/devices/enroll", body, null);
    }

    public JSONObject push(JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/sync/push", body, cfg.getToken());
    }

    public JSONObject pull(JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/sync/pull", body, cfg.getToken());
    }

    /** Reconcile: send {entities:{transactions:[uuid,...]}} → {missing:{transactions:[...]}}.
     *  Safety-net so a locally-recorded sale the server never received gets re-pushed. */
    public JSONObject reconcile(JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/sync/reconcile", body, cfg.getToken());
    }

    /** Full "Pull Data" upload — every customer/transaction/expense row (dashboard-triggered). */
    public JSONObject importDump(JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/sync/import", body, cfg.getToken());
    }

    /** "Pull Settings" upload — this phone's shareable settings, archived for review on the dashboard. */
    public JSONObject uploadSettings(JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/settings/upload", body, cfg.getToken());
    }

    /** "Putuskan Provisioning": minta server MENGARSIPKAN seluruh data perangkat ini (kecuali
     *  absensi) lalu mencabut aksesnya — dipanggil TERAKHIR, setelah semua data terunggah. */
    public JSONObject retire() throws Exception {
        return post(cfg.getBaseUrl() + "/api/retire", new JSONObject(), cfg.getToken());
    }

    public JSONObject locationPing(JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/location/ping", body, cfg.getToken());
    }

    /**
     * Contact-import guard: send the phone numbers about to be imported; the server replies
     * {@code {"deleted": ["<phone>", …]}} with the subset that match a customer DELETED on the
     * dashboard (and not re-added active) — so the device won't resurrect them. Echoes the exact
     * input strings back. Matching is country-code-agnostic, branch-scoped by the token.
     */
    public JSONObject customersDeletedCheck(org.json.JSONArray phones) throws Exception {
        JSONObject body = new JSONObject();
        body.put("phones", phones);
        return post(cfg.getBaseUrl() + "/api/customers/deleted-check", body, cfg.getToken());
    }

    /** Batas total satu pertanyaan phone-check (connect+tulis+baca). Pendek: ini dijalankan saat staf
     *  menekan Simpan; lewat batas → jatuh ke cek lokal, bukan menggantung. */
    public static final int PHONE_CHECK_TIMEOUT_SEC = 6;

    /**
     * Cek-pra-simpan "nomor ini sudah dipegang pelanggan AKTIF lain?" ({@code POST /api/customers/phone-check}).
     * Body {@code {"phones":[…1..15],"exclude_uuid":"<uuid yang sedang diedit>"}}; balasan 200
     * {@code {"ok":true,"conflicts":[{phone,canonical,customer:{uuid,name,phone,role}}]}} — kosong = bebas.
     * Cabang = cabang perangkat (token). Non-2xx (422/429/401/5xx) dilempar sebagai {@link SyncException};
     * jaringan putus / timeout dilempar sebagai IOException — pemanggil menjatuhkannya ke cek lokal.
     * Panggil DI LUAR main thread. Tak memakai org.json (diurai Gson di {@link PhoneConflictPolicy}).
     */
    public PhoneConflictPolicy.ServerResult customerPhoneCheck(java.util.List<String> phones,
                                                                @Nullable String excludeUuid) throws Exception {
        Request req = new Request.Builder()
                .url(cfg.getBaseUrl() + "/api/customers/phone-check")
                .header("Accept", "application/json")
                .header("Authorization", "Bearer " + cfg.getToken())
                .post(RequestBody.create(PhoneConflictPolicy.buildRequestJson(phones, excludeUuid), JSON))
                .build();
        OkHttpClient shortClient = client.newBuilder()   // berbagi pool/dispatcher dgn Http.SHARED
                .callTimeout(PHONE_CHECK_TIMEOUT_SEC, TimeUnit.SECONDS)
                .build();
        try (Response r = shortClient.newCall(req).execute()) {
            String s = r.body() != null ? r.body().string() : "";
            if (!r.isSuccessful()) throw new SyncException(r.code(), s);
            return PhoneConflictPolicy.parseResponse(s, excludeUuid);
        }
    }

    /**
     * Buat (atau pakai-ulang) link publik 7 hari untuk kartu info satu pelanggan. Server balas
     * {@code {"url": "...", "expires_at": "..."}}. Branch-scoped by the token.
     */
    public JSONObject createCustomerShareLink(String customerUuid) throws Exception {
        JSONObject body = new JSONObject();
        body.put("customer_uuid", customerUuid);
        return post(cfg.getBaseUrl() + "/api/customers/share-link", body, cfg.getToken());
    }

    /**
     * "🔗 Gabungkan" (Gabung Pelanggan dari HP, cermin tombol Gabung di web): lebur beberapa
     * pelanggan jadi satu. SERVER yang mengeksekusi — semua transaksi/data dipindah ke
     * {@code survivorUuid}, salinan lain dihapus (tombstone) lalu hilang dari HP lewat pull berikutnya.
     * Body {@code {survivor_uuid, uuids:[≥2, termasuk survivor], collect_phones, actor?}}; balas
     * {@code {"ok":true,"survivor_uuid":"…","merged":N,"message":"…"}}. Ditolak → {@link SyncException}
     * berbody {@code {"ok":false,"message":"…"}} (403 tak berwenang; 422 validasi: "Umum", kurang dari
     * 2 baris, survivor tak ada di daftar, lintas cabang) — ambil pesannya via
     * {@link SyncException#serverMessage()}. Branch-scoped by the token. Panggil DI LUAR main thread.
     *
     * <p>Token perangkat hanya mengenali PERANGKAT; server menggerbang ORANG-nya lewat header
     * {@code X-Staff-Uuid} (Admin aktif cabang ini). Tanpa identitas
     * staf server SELALU menolak 403 — jadi pemanggil wajib mengisi {@code staffUuid}. Dikirim juga
     * sebagai field body {@code staff_uuid} (fallback server bila header terbuang proxy).
     *
     * @param staffUuid sync_uuid staf yang login di HP (bukan id lokal)
     * @param actor nama operator yang tampil di HP (untuk jejak audit); null/kosong = tak dikirim
     */
    public JSONObject mergeCustomers(String survivorUuid, java.util.List<String> uuids,
                                     boolean collectPhones, String staffUuid,
                                     @Nullable String actor) throws Exception {
        JSONObject body = new JSONObject();
        body.put("survivor_uuid", survivorUuid);
        org.json.JSONArray arr = new org.json.JSONArray();
        for (String u : uuids) {
            if (u != null && !u.isEmpty()) arr.put(u);
        }
        body.put("uuids", arr);
        body.put("collect_phones", collectPhones);
        if (actor != null && !actor.trim().isEmpty()) body.put("actor", actor.trim());
        if (staffUuid != null && !staffUuid.isEmpty()) body.put("staff_uuid", staffUuid);
        return post(cfg.getBaseUrl() + "/api/customers/merge", body, cfg.getToken(), staffUuid);
    }

    /**
     * Usulkan alokasi galon per karyawan untuk sebuah transaksi (menu transaksi / delivery). Server
     * membuat permintaan PENDING dan mengirim link persetujuan ke email laporan; alokasi baru berlaku
     * setelah disetujui. Balas {@code {"ok":true,"message":"...","emailed":true}} atau 422 dengan
     * {@code {"ok":false,"message":"..."}}. Branch-scoped by the token.
     */
    public JSONObject proposeAllocation(JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/allocation-requests", body, cfg.getToken());
    }

    /**
     * Ajukan "detail bermasalah pelanggan SUDAH DIPERBAIKI" (+catatan). Server membuat permintaan
     * PENDING dan mengirim link persetujuan ke email laporan; masalah baru ditandai selesai
     * (issue_resolved_at) setelah owner menyetujui, lalu tersinkron balik. Balas
     * {@code {"ok":true,"emailed":true,"message":"..."}} atau 422. Branch-scoped by the token.
     */
    public JSONObject proposeIssueResolve(JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/issue-resolve-requests", body, cfg.getToken());
    }

    /**
     * Ajukan jumlah galon AKTUAL yang dipinjam pelanggan (+alasan). Server mengirimnya ke email
     * laporan; diterima otomatis 24 jam kemudian bila tak ditindak, lalu tersinkron balik. Balas
     * {@code {"ok":true,"emailed":true,"message":"..."}}, 409 {@code {"server_qty":n,"message":"..."}}
     * bila angka di HP basi, atau 422. Branch-scoped by the token.
     */
    public JSONObject proposeGalonCorrection(JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/galon-corrections", body, cfg.getToken());
    }

    /** Galon yang DIBELI konsumen & belum dikembalikan: {available, total, pending, unpriced, debt, lots:[{tanggal, qty, price}]}. */
    public JSONObject bottleReturns(String customerUuid) throws Exception {
        return get(bottleReturnsUrl(customerUuid), cfg.getToken());
    }

    /**
     * Catat pengembalian galon beli: {uuid (kunci idempoten), qty, shown_amount, note, requester_name, requester_staff_uuid}.
     * Server membuat Galon Kembali + Pengeluaran milik HP ini. 409 bila harganya berbeda dari yang tampil, 422 bila sisanya kurang.
     */
    public JSONObject returnBottles(String customerUuid, JSONObject body) throws Exception {
        return post(bottleReturnsUrl(customerUuid), body, cfg.getToken());
    }

    private String bottleReturnsUrl(String customerUuid) throws Exception {
        return cfg.getBaseUrl() + "/api/customers/" + java.net.URLEncoder.encode(customerUuid, "UTF-8") + "/bottle-returns";
    }

    /**
     * Ajukan VOID sebuah transaksi antrian delivery (+alasan wajib). Server membuat permintaan
     * PENDING dan mengirim link persetujuan ke email izin void; transaksi baru dibatalkan
     * (soft-delete + pasangan KEMBALI) setelah super admin menyetujui, lalu tombstone tersinkron
     * balik. Balas {@code {"ok":true,"emailed":true,"message":"..."}} atau 422. Branch-scoped.
     */
    /** 🗑️ Void massal: {transaction_uuids[], reason, requester_name} → {pending, auto_accepted, skipped, message}. */
    public JSONObject proposeVoidBulk(JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/void-requests/bulk", body, cfg.getToken());
    }

    public JSONObject proposeVoid(JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/void-requests", body, cfg.getToken());
    }

    /**
     * EDIT sebuah transaksi antrian delivery — tambah/hapus baris produk, jumlah, harga, ongkir,
     * galon kembali AKTUAL. Server memutuskan jalurnya: order MASIH di antrian (PENDING/TERTUNDA)
     * → diterapkan LANGSUNG + email LAPORAN (balas {@code {"ok":true,"applied":true,"message":...}});
     * selain itu → tetap alur token izin lama, alasan jadi wajib (balas
     * {@code {"ok":true,"applied":false,"emailed":true,"message":...}}). Hasil akhir Rp 0 selalu
     * ditolak (422) — pakai Void. Branch-scoped.
     */
    public JSONObject proposeTrxEdit(JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/edit-requests", body, cfg.getToken());
    }

    /**
     * "Ambil Alih": pindahkan rute satu order delivery dari perangkat lain ke perangkat INI.
     * Body: {@code {transaction_uuid, expected_device_uuid}} — {@code expected_device_uuid} adalah
     * pemilik order MENURUT layar saat tombol ditekan; server menolak (409) bila di sana sudah
     * berpindah, sehingga dua kurir yang menekan bersamaan tak sama-sama merasa menang.
     * Balas {@code {"ok":true,"message":"…"}} atau 422/409. Branch-scoped by the token.
     */
    /** Admin merebut order yang SEDANG DIANTAR perangkat lain (server: X-Staff-Uuid harus Admin aktif). */
    public JSONObject claimDeliveryForce(JSONObject body, @Nullable String staffUuid) throws Exception {
        body.put("force_running", true);
        body.put("region_confirm_supported", true);
        body.put("confirm_out_of_region", true);
        return post(cfg.getBaseUrl() + "/api/delivery/claim", body, cfg.getToken(), staffUuid);
    }

    public JSONObject claimDelivery(JSONObject body) throws Exception {
        String adminStaff = forceStaffUuid;
        if (adminStaff != null && !adminStaff.isEmpty()) {
            // Admin: order yang sedang diantar pun boleh diambil (server memverifikasi Admin).
            try {
                return claimDeliveryForce(body, adminStaff);
            } catch (SyncException e) {
                ClaimRequests.noteClaimError(body.optString("transaction_uuid", ""), e);
                throw e;
            }
        }
        try {
            return postRegionGated("/api/delivery/claim", body);
        } catch (SyncException e) {
            // 409 needs_approval (antrean pemilik minta persetujuan) → catat permintaan KELUAR di
            // sini supaya SEMUA jalur klaim ikut mengunci tombol Ambil order itu ±1 jam.
            ClaimRequests.noteClaimError(body.optString("transaction_uuid", ""), e);
            throw e;
        }
    }

    /**
     * Permintaan ambil alih yang butuh persetujuan: {@code {ok, incoming:[{id, transaction_uuid,
     * requester_device_uuid, requester_device_name, customer_name, address, items:[{name,qty}],
     * galon, total, created_at, expires_at}], outgoing:[{id, transaction_uuid, owner_device_name,
     * status, expires_at, decided_at}]}}. incoming = MENUNGGU yang menuju perangkat INI; outgoing =
     * permintaan perangkat ini 2 jam terakhir. Dipoll {@link com.crowja.damiupos.util.ClaimApprovalPrompter}.
     */
    public JSONObject claimRequests() throws Exception {
        return get(cfg.getBaseUrl() + "/api/delivery/claim-requests", cfg.getToken());
    }

    /** Pemilik menyetujui: server sendiri yang memindahkan order ke peminta. 422 = order tak bisa lagi dipindah. */
    public JSONObject approveClaimRequest(long id) throws Exception {
        return post(cfg.getBaseUrl() + "/api/delivery/claim-requests/" + id + "/approve", new JSONObject(), cfg.getToken());
    }

    /** Pemilik menolak permintaan ambil alih. 422 = sudah tak menunggu lagi. */
    public JSONObject rejectClaimRequest(long id) throws Exception {
        return post(cfg.getBaseUrl() + "/api/delivery/claim-requests/" + id + "/reject", new JSONObject(), cfg.getToken());
    }

    /**
     * Tawaran alokasi otomatis yang menunggu jawaban perangkat ini ("Tanya dulu sebelum dialokasikan"):
     * {@code {ok, offers:[{id, transaction_uuid, customer_name, address, items:[{name,qty}], galon, total,
     * expires_at, due_at, window_minutes}], server_time}}. {@code due_at} null / tak ada = tawaran biasa, terisi = ⏰. Dipoll {@link com.crowja.damiupos.util.AllocationOfferPrompter}.
     */
    public JSONObject allocationOffers() throws Exception {
        return get(cfg.getBaseUrl() + "/api/delivery/allocation-offers", cfg.getToken());
    }

    /**
     * Jawab tawaran. {@code accept=true} wajib {@code confirmed=true} (klik "Ya" KEDUA); 422 = tawaran sudah
     * kedaluwarsa / dijawab / order sudah diambil.
     */
    public JSONObject respondAllocationOffer(long id, boolean accept, boolean confirmed) throws Exception {
        JSONObject body = new JSONObject();
        body.put("accept", accept);
        if (accept) body.put("confirmed", confirmed);
        return post(cfg.getBaseUrl() + "/api/delivery/allocation-offers/" + id + "/respond", body, cfg.getToken());
    }

    /**
     * POST yang tahu popup "di luar wilayah": mengiklankan {@code region_confirm_supported}; bila server membalas 409
     * {@code needs_region_confirm}, tampilkan konfirmasi ({@link RegionConfirm}) lalu ulangi dengan
     * {@code confirm_out_of_region=true}. Batal → {@link SyncException} 499 berpesan "Dibatalkan" (bukan 409, jadi
     * pemanggil tak menganggapnya "order sudah berpindah").
     */
    private JSONObject postRegionGated(String path, JSONObject body) throws Exception {
        body.put("region_confirm_supported", true);
        try {
            return post(cfg.getBaseUrl() + path, body, cfg.getToken());
        } catch (SyncException e) {
            if (e.code != 409) throw e;
            JSONObject j;
            try { j = new JSONObject(e.body); } catch (Exception ignored) { throw e; }
            if (!j.optBoolean("needs_region_confirm")) throw e;
            if (!RegionConfirm.ask(j.optString("message", ""))) {
                throw new SyncException(499, "{\"message\":\"Dibatalkan — order tidak dipindahkan.\"}");
            }
            body.put("confirm_out_of_region", true);
            return post(cfg.getBaseUrl() + path, body, cfg.getToken());
        }
    }

    /**
     * "Kirim ke Perangkat Lain": pindahkan rute satu order dari antrian perangkat INI ke perangkat
     * lain yang dipilih. Body: {@code {transaction_uuid, target_device_uuid}}. Server menolak (409)
     * bila order sudah tak lagi di antrian perangkat ini (mis. sudah diambil alih kurir lain
     * duluan). Balas {@code {"ok":true,"message":"…"}} atau 422/409. Branch-scoped by the token.
     */
    /** Diisi layar antrean saat pengguna Admin: Alihkan boleh memindahkan order yang sedang diantar (server memverifikasi Admin). */
    public static volatile String forceStaffUuid = null;

    public JSONObject routeDelivery(JSONObject body) throws Exception {
        String staff = forceStaffUuid;
        if (staff != null && !staff.isEmpty()) {
            body.put("force_running", true);
            body.put("region_confirm_supported", true);
            try {
                return post(cfg.getBaseUrl() + "/api/delivery/route", body, cfg.getToken(), staff);
            } catch (SyncException e) {
                if (e.code != 409) throw e;
                JSONObject j;
                try { j = new JSONObject(e.body); } catch (Exception ignored) { throw e; }
                if (!j.optBoolean("needs_region_confirm")) throw e;
                if (!RegionConfirm.ask(j.optString("message", ""))) {
                    throw new SyncException(499, "{\"message\":\"Dibatalkan — order tidak dipindahkan.\"}");
                }
                body.put("confirm_out_of_region", true);
                return post(cfg.getBaseUrl() + "/api/delivery/route", body, cfg.getToken(), staff);
            }
        }
        return postRegionGated("/api/delivery/route", body);
    }

    /**
     * "Lepas": lepaskan satu order dari antrian perangkat INI menjadi "Pesanan Terbuka" — bisa
     * diklaim perangkat mana pun via {@link #claimDelivery}. Body: {@code {transaction_uuid}}.
     * Server menolak (422) bila order bukan milik antrian perangkat ini, sudah selesai/dibatalkan,
     * sedang dijalankan, atau sudah terbuka. Balas {@code {"ok":true,"message":"…"}} atau 422.
     * Branch-scoped by the token.
     */
    /** "Ambil Alih Sesuai Wilayah": {@code {wilayah:[{index,label,device_uuid,device_name,mine,other,open,galon}],
     *  deadline:{other:{promise,target,galon},mine:{…}}}} ({@code deadline} = ⏰/🚰 hari ini; tak ada di server lama). */
    /** "📥 Ambil Antrean": {@code {mode: mine|custom, zones, max_km, lat, lng, max_galon, include_sales, include_pickup}}. */
    public JSONObject takeQueue(JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/delivery/take", body, cfg.getToken());
    }

    public JSONObject deliveryWilayah() throws Exception {
        return get(cfg.getBaseUrl() + "/api/delivery/wilayah", cfg.getToken());
    }

    /** Ambil alih semua order (perangkat lain & Pesanan Terbuka) di wilayah terpilih ke antrean ini. */
    public JSONObject takeWilayah(org.json.JSONArray zones, boolean includeSales, boolean includePickup) throws Exception {
        JSONObject body = new JSONObject().put("zones", zones).put("include_sales", includeSales).put("include_pickup", includePickup);
        return post(cfg.getBaseUrl() + "/api/delivery/wilayah/take", body, cfg.getToken());
    }

    /** Beralih ke Pengisian Live: server mengalihkan SELURUH antrean belum-selesai HP ini (prioritas perangkat penugasan). */
    public JSONObject handoverAll() throws Exception {
        return post(cfg.getBaseUrl() + "/api/delivery/handover-all", new JSONObject(), cfg.getToken());
    }

    /** Pengisian sementara: antrean tetap di HP ini dan antrean otomatis tetap masuk selama 60 menit. */
    public JSONObject fillReturn() throws Exception {
        return post(cfg.getBaseUrl() + "/api/delivery/fill-return", new JSONObject(), cfg.getToken());
    }

    public JSONObject openDispatch(JSONObject body) throws Exception {
        String staff = forceStaffUuid;
        if (staff != null && !staff.isEmpty()) {
            body.put("force_running", true);
            return post(cfg.getBaseUrl() + "/api/delivery/open", body, cfg.getToken(), staff);
        }
        return post(cfg.getBaseUrl() + "/api/delivery/open", body, cfg.getToken());
    }

    /**
     * "Masih boleh diantar?": status LANGSUNG order rit dari server ({@code {uuids:[…]}}) sebelum
     * ▶ Jalankan & berkala selama rit berjalan. Balas {@code {orders:{uuid:{deliverable,reason,message}}}}.
     */
    /** Kurir tetap mengantar sebelum jadwal kirim-mulai pelanggan: alasan → Jurnal Pesanan + bel owner/admin. */
    public JSONObject confirmEarlyDelivery(String uuid, String reason, String stage) throws Exception {
        return post(cfg.getBaseUrl() + "/api/delivery/early-confirm", new JSONObject().put("transaction_uuid", uuid)
                .put("reason", reason).put("stage", stage), cfg.getToken());
    }

    public JSONObject checkDelivery(JSONArray uuids) throws Exception {
        return post(cfg.getBaseUrl() + "/api/delivery/check", new JSONObject().put("uuids", uuids), cfg.getToken());
    }

    /** Sama, tapi menyerah sesudah {@code timeoutSec} detik (sambungan + jawaban): ▶ Jalankan tak boleh tertahan sinyal lemah. */
    public JSONObject checkDelivery(JSONArray uuids, int timeoutSec) throws Exception {
        return post(cfg.getBaseUrl() + "/api/delivery/check", new JSONObject().put("uuids", uuids), cfg.getToken(), null, timeoutSec);
    }

    /**
     * "Refresh RIT": server menyusun ulang SELURUH antrean perangkat ini jadi urutan antar terpendek
     * (jarak tempuh OSRM, bukan garis lurus) mulai dari {@code {lat,lng}} posisi HP sekarang, lalu
     * menulisnya sebagai delivery_seq — urutan baru tiba lewat pull berikutnya. Body lat/lng boleh
     * kosong (server memakai ping GPS terakhir / cabang). Balas {@code {ok,message,km,trips,…}}.
     */
    public JSONObject optimizeRoute(JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/delivery/optimize", body, cfg.getToken());
    }

    /**
     * ✋ Urutan rit berjalan yang digeser kurir sendiri, dipakai apa adanya dan ditahan server dari penyusunan otomatis
     * sampai {@link #optimizeRoute} dipanggil, rit selesai, atau depot mengatur urutannya di web. Balas {@code {ok,message,
     * order[] yang dikenal server,deadline_warnings[{uuid,text}]}}; 422 tak satu pun masih di antrean, 404 server lama.
     */
    public JSONObject runOrder(JSONArray uuids) throws Exception {
        return post(cfg.getBaseUrl() + "/api/delivery/run-order", new JSONObject().put("uuids", uuids), cfg.getToken());
    }

    /**
     * 🛣️ Kirim Sejalur — RENCANA (tanpa menulis apa pun): order yang satu jalan dari depot ke titik
     * terjauh {@code target_uuid} sampai {@code max_galon} penuh. Body {@code {target_uuid, max_galon,
     * lat?, lng?, include_pickup, include_other}} → {@code {ok,message,origin,distance_method,max_galon,
     * galon,over_capacity,route_km,orders[],alternates[],server_time}} (orders urutan rute, target
     * terakhir). 422 target tak bisa dipakai / depot belum diatur, 429 terlalu sering.
     */
    public JSONObject sejalurPlan(JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/delivery/sejalur/plan", body, cfg.getToken());
    }

    /**
     * 🛣️ Kirim Sejalur — MULAI: server mengambil alih order non-milik-sendiri lalu menulis delivery_seq
     * 1..k (target terakhir). Body {@code {target_uuid, uuids[] urutan rute, lat?, lng?}} →
     * {@code {ok,message,rit_uuids[],claimed[],skipped[{uuid,name,reason}],galon,target_held}};
     * 422 {@code {ok:false,message,skipped[]}} bila tak satu pun bisa dipegang.
     */
    public JSONObject sejalurStart(JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/delivery/sejalur/start", body, cfg.getToken());
    }

    /**
     * Paket PANTUN follow-up (sebagian korpus, bukan 10.000) untuk dipakai LURING oleh HP.
     * {@code have} = cap versi yang sedang dipegang perangkat; bila sama, server menjawab
     * {@code {"version":…,"unchanged":true}} TANPA isi sehingga pemeriksaan rutin nyaris gratis.
     * Balas {@code {version, count, items[]}} saat ada versi baru.
     */
    public JSONObject pantunPack(String have) throws Exception {
        okhttp3.HttpUrl built = okhttp3.HttpUrl.parse(cfg.getBaseUrl() + "/api/pantun/pack")
                .newBuilder()
                .addQueryParameter("have", have != null ? have : "")
                .build();
        return get(built.toString(), cfg.getToken());
    }

    /**
     * "Jadwalkan Ulang" (Tunda): pindahkan satu order dari antrian perangkat INI ke TERTUNDA dengan
     * jadwal lanjut otomatis. Body: {@code {transaction_uuid, resume_at}} — resume_at wall-clock
     * lokal "yyyy-MM-dd HH:mm:ss". Server menolak (422) bila order bukan milik antrian perangkat
     * ini, bukan PENDING (sudah tertunda/selesai/dibatalkan), atau sedang dijalankan. Order langsung
     * hilang dari antrian aktif (server & HP, keduanya memfilter PENDING) begitu berhasil; tanggal
     * transaksinya ikut pindah ke jadwal itu. Balas {@code {"ok":true,"message":"…"}} atau 422.
     * Branch-scoped by the token.
     */
    public JSONObject postponeDelivery(JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/delivery/postpone", body, cfg.getToken());
    }

    /** Jadwalkan ulang massal: transaction_uuids (maks 50), resume_at, reason & photo_base64 opsional. */
    public JSONObject postponeDeliveryBulk(JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/delivery/postpone/bulk", body, cfg.getToken());
    }

    /** "Gagal & Jadwalkan Ulang" untuk order yang sedang diantar; reason + photo_base64 wajib. Jawaban sama dgn postponeDelivery. */
    public JSONObject failDelivery(JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/delivery/postpone/failed", body, cfg.getToken());
    }

    /**
     * "⏸ Antrean Tertunda" SE-CABANG (read-only, tanpa efek samping — server tak menjalankan
     * auto-lanjut di sini). Pull transaksi per-perangkat, jadi tunda milik HP lain tak pernah ada
     * di DB lokal; daftar ini yang melengkapinya. Balas {@code {"tertunda":[row…],"count":N,
     * "server_time":"Y-m-d H:i:s"}} — row = bentuk kartu {@code Reports::shapeQueueRow} + mine, type,
     * payment_method, void_pending, resume_at_local, tertunda_at_local, due_at_local. Mengembalikan
     * BADAN MENTAH: diurai Gson di {@link com.crowja.damiupos.util.TertundaRows} (teruji JVM).
     * Branch-scoped by the token.
     */
    public String deliveryTertunda() throws Exception {
        return getRaw(cfg.getBaseUrl() + "/api/delivery/tertunda", cfg.getToken());
    }

    /**
     * "▶ Lanjutkan" order TERTUNDA (sama dengan tombol Lanjutkan di web). Body
     * {@code {transaction_uuid}}. Bila perangkat tujuannya sedang kosong (tak ada staf absen),
     * server membukanya sebagai Pesanan Terbuka / merutekannya — sama dengan auto-lanjut terjadwal.
     * Balas {@code {"ok":true,"message":"…","routed_device":{uuid,name}|null,"open_dispatch":bool}};
     * 404 (tak ada di cabang), 422 "Order sudah tidak tertunda.", 429 (terlalu sering).
     */
    public JSONObject resumeTertunda(JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/delivery/tertunda/resume", body, cfg.getToken());
    }

    /**
     * "🕒 Jadwalkan Ulang" order yang SUDAH TERTUNDA (/api/delivery/postpone khusus PENDING). Body
     * {@code {transaction_uuid, resume_at, reason?, photo_base64?}} — resume_at wall-clock lokal
     * "yyyy-MM-dd HH:mm:ss"; tanpa kunci reason server MEMPERTAHANKAN alasan lama, tanpa foto baru
     * foto lama tetap. Balas {@code {"ok":true,"message":"…","wa":{status,text,phone,error}}} (bentuk
     * wa sama dengan postponeDelivery) atau 422 (tak ada / bukan TERTUNDA / sedang diantar) / 429.
     */
    public JSONObject rescheduleTertunda(JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/delivery/tertunda/reschedule", body, cfg.getToken());
    }

    /**
     * "Jadikan Prioritas": tandai ⚡ prioritas order yang SUDAH ada di antrian (dibuat di web ATAU di
     * HP) — satu-satunya jalan RESMI HP menyetel delivery_priority_at/reason/by pada baris yang
     * sudah tersimpan (push sinkron biasa sengaja membuang ketiga kolom itu). Body:
     * {@code {transaction_uuid, reason?, requester_name?}}. Server menolak (422) bila order sudah
     * bukan PENDING/TERTUNDA. Balas {@code {"ok":true,...}} atau 404/422. Branch-scoped by the token.
     */
    public JSONObject markPriority(JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/delivery/priority", body, cfg.getToken());
    }

    /**
     * "Peta Antrian Delivery": persebaran order aktif SE-CABANG (pin per order, warna per perangkat
     * penanggung jawab efektif) + roster perangkat delivery + posisi terakhir tiap perangkat.
     * Balas {@code {"devices":[...],"queue":[...],"positions":[...]}}. Branch-scoped by the token.
     */
    public JSONObject deliveryMap() throws Exception {
        return get(cfg.getBaseUrl() + "/api/delivery/map", cfg.getToken());
    }

    /**
     * Transaksi Baru: nama produk pembelian TERAKHIR (kedip "↩ Terakhir dibeli") + jumlah pengiriman
     * per lokasi (badge "Kirim ke") — SE-CABANG (bukan dari DB lokal HP): sync transaksi per-perangkat
     * SENGAJA terisolasi (lihat SyncEngine), jadi pelanggan yang biasa order lewat HP staf lain tak
     * akan pernah punya baris lokal di sini. Balas {@code {"last_jual_items":[...],
     * "delivery_counts":{"Nama Lokasi":N,...}}}. Branch-scoped by the token.
     */
    /**
     * Nomor terdaftar di WhatsApp? Server bertanya ke FREZ WA Bridge. Balas {@code {on_whatsapp:
     * true|false|null}} — null = tak bisa dipastikan (Bridge mati/belum diatur), BUKAN "aman".
     */
    public JSONObject checkWhatsApp(String phone) throws Exception {
        okhttp3.HttpUrl built = okhttp3.HttpUrl.parse(cfg.getBaseUrl() + "/api/customers-check-whatsapp")
                .newBuilder().addQueryParameter("phone", phone != null ? phone : "").build();
        return get(built.toString(), cfg.getToken());
    }

    /** true/false = jawaban pasti Bridge; null = tak konklusif (offline, Bridge mati, galat). */
    public static Boolean bridgeOnWhatsApp(SyncSettings cfg, String phone) {
        try {
            if (cfg == null || !cfg.isEnrolled()) return null;
            JSONObject r = new SyncApi(cfg).checkWhatsApp(phone);
            return (r.has("on_whatsapp") && !r.isNull("on_whatsapp")) ? r.optBoolean("on_whatsapp") : null;
        } catch (Exception e) {
            return null;
        }
    }

    /** Histori transaksi pelanggan LINTAS PERANGKAT (semua salinan orang yang sama), terbaru dulu.
     *  Balas {@code {total, page, has_more, transactions:[...]}}. */
    public JSONObject customerTransactions(String customerUuid, int page) throws Exception {
        return get(cfg.getBaseUrl() + "/api/customers/" + customerUuid + "/transactions?per_page=30&page="
                + Math.max(1, page), cfg.getToken());
    }

    /** 🧾 Rincian "Hutang sebelumnya": buku besar hutang orang ini + transaksi asal & fotonya.
     *  {@code exclude} = order yang sedang dibuka (barisnya disisihkan). Balas {ok, balance, rows[]}. */
    public JSONObject debtDetail(String customerUuid, @Nullable String excludeTrxUuid) throws Exception {
        String q = excludeTrxUuid != null && !excludeTrxUuid.isEmpty()
                ? "?exclude=" + java.net.URLEncoder.encode(excludeTrxUuid, "UTF-8") : "";
        return get(cfg.getBaseUrl() + "/api/customers/" + customerUuid + "/debt-detail" + q, cfg.getToken());
    }

    public JSONObject orderInsights(String customerUuid) throws Exception {
        return get(cfg.getBaseUrl() + "/api/customers/" + customerUuid + "/order-insights", cfg.getToken());
    }

    /**
     * Laporan Pelanggan Promosi: "Kirim WA Perkenalan" — server menyusun teks pesan (template +
     * daftar harga produk efektif pelanggan) dan menyetel stempel {@code promo_intro_wa_sent_at}.
     * Balas {@code {"text":"...", "link":"https://wa.me/..."}}. {@code promoDate} opsional (tanggal
     * akuisisi promo dari kohort, dipakai token {tanggal}); null → server pakai tanggal dibuatnya.
     */
    /**
     * Selesai tugas Galon Kembali → "pelanggan berhenti berlangganan": berhenti langganan (sama dgn web —
     * keluar dari Follow Up, Pesanan Terjadwal dijeda, aktif lagi bila ia pesan lagi) + kunjungan urgent
     * selesai. Balas {ok, already, urgent_done, message}.
     */
    public JSONObject stopSubscription(String customerUuid, @Nullable String reason, @Nullable String staffUuid) throws Exception {
        JSONObject body = new JSONObject();
        if (reason != null && !reason.trim().isEmpty()) body.put("reason", reason.trim());
        return post(cfg.getBaseUrl() + "/api/customers/" + android.net.Uri.encode(customerUuid) + "/stop-subscription",
                body, cfg.getToken(), staffUuid);
    }

    /** ✨ Hapus satu butir Prioritas Dinamis pelanggan. Balas {ok, removed, message, dynamic_priorities:[…]}. */
    public JSONObject removeDynamicPriority(String customerUuid, int ruleId, @Nullable String staffUuid) throws Exception {
        JSONObject body = new JSONObject();
        body.put("rule_id", ruleId);
        return post(cfg.getBaseUrl() + "/api/customers/" + android.net.Uri.encode(customerUuid) + "/dynamic-priority/remove",
                body, cfg.getToken(), staffUuid);
    }

    public JSONObject introWa(String customerUuid, @Nullable String promoDate) throws Exception {
        String url = cfg.getBaseUrl() + "/api/customers/" + customerUuid + "/intro-wa";
        if (promoDate != null && !promoDate.isEmpty()) {
            url = okhttp3.HttpUrl.parse(url).newBuilder()
                    .addQueryParameter("promo_date", promoDate).build().toString();
        }
        return post(url, new JSONObject(), cfg.getToken());
    }

    /**
     * "Pakai GMaps": tempel link Google Maps (panjang ATAU pendek, maps.app.goo.gl) atau teks
     * "lat, lng" → koordinat. Balas {@code {"lat":..,"lng":..}} atau 422 (bukan link Maps / tak ada
     * koordinat di link itu) / 429 (terlalu sering). Branch-scoped by the token.
     */
    public JSONObject resolveMapsLink(String url) throws Exception {
        JSONObject body = new JSONObject();
        body.put("url", url);
        return post(cfg.getBaseUrl() + "/api/maps-link/resolve", body, cfg.getToken());
    }

    /**
     * "Hitung Ongkir": jarak tempuh (OSRM, fallback garis lurus) dari titik asal cabang ke
     * (lat,lng) → tarif tangga ongkir cabang. Balas {@code {"km":..,"method":..,"rate":..,"outOfRange":..}}
     * atau 422 (titik asal cabang belum diatur) / 429 (terlalu sering). Cermin tombol "Hitung Ongkir"
     * di web ({@see App\Http\Controllers\Web\OngkirCalcController}).
     */
    public JSONObject calculateOngkir(double lat, double lng) throws Exception {
        JSONObject body = new JSONObject();
        body.put("lat", lat);
        body.put("lng", lng);
        return post(cfg.getBaseUrl() + "/api/ongkir/hitung", body, cfg.getToken());
    }

    public JSONObject version(String baseUrl) throws Exception {
        Request.Builder b = new Request.Builder()
                .url(trim(baseUrl) + "/api/version")
                .header("Accept", "application/json")
                .get();
        // Send the device token so the server can identify this phone for a TARGETED (staged) rollout.
        // Without it the server sees an anonymous device → a targeted release would never reach it.
        String token = cfg.getToken();
        if (token != null && !token.isEmpty()) b.header("Authorization", "Bearer " + token);
        return execute(b.build());
    }

    /** Device identity + branch + live config (e.g. location_interval_seconds). Versi APK ikut
     *  dilaporkan (?vc/&vn) di tiap heartbeat → kolom versi di dashboard selalu mutakhir, dan
     *  server membalas {@code version_blocked} bila versi ini dinonaktifkan (Kontrol Versi). */
    /** Pertumbuhan Galon Beredar (Admin). {@code month} menang atas preset, seperti halaman web. */
    public JSONObject galonGrowth(@Nullable String preset, @Nullable String start, @Nullable String end,
                                  @Nullable String month, @Nullable String staffUuid) throws Exception {
        okhttp3.HttpUrl.Builder b = okhttp3.HttpUrl.parse(cfg.getBaseUrl() + "/api/admin/galon-growth").newBuilder();
        if (month != null && !month.isEmpty()) {
            b.addQueryParameter("month", month);
        } else if (start != null && end != null) {
            b.addQueryParameter("start", start).addQueryParameter("end", end);
        } else if (preset != null && !preset.isEmpty()) {
            b.addQueryParameter("preset", preset);
        }
        return get(b.build().toString(), cfg.getToken(), staffUuid);
    }

    /**
     * 🧮 Monitor Setoran (Admin, 403 untuk peran lain): ringkasan + riwayat setoran se-cabang —
     * seharusnya vs disetor, selisih, status, "berubah sesudah dicatat", kemungkinan dobel, dan belum
     * disetor per perangkat. Semua angka (rupiah bulat) dihitung server; lihat DAMIU
     * docs/API_HP_SETORAN.md. Urutan rentang sama dengan {@link #galonGrowth}: month → start+end → preset.
     *
     * @param status semua|bermasalah|pas|kurang|lebih|berubah|dobel (null = semua)
     * @param page   halaman riwayat, mulai 1 (20 per halaman)
     */
    public JSONObject adminDeposits(@Nullable String preset, @Nullable String start, @Nullable String end,
                                    @Nullable String month, @Nullable String deviceUuid, @Nullable String status,
                                    int page, @Nullable String staffUuid) throws Exception {
        okhttp3.HttpUrl.Builder b = okhttp3.HttpUrl.parse(cfg.getBaseUrl() + "/api/admin/deposits").newBuilder();
        if (month != null && !month.isEmpty()) {
            b.addQueryParameter("month", month);
        } else if (start != null && end != null) {
            b.addQueryParameter("start", start).addQueryParameter("end", end);
        } else if (preset != null && !preset.isEmpty()) {
            b.addQueryParameter("preset", preset);
        }
        if (deviceUuid != null && !deviceUuid.isEmpty()) b.addQueryParameter("device", deviceUuid);
        if (status != null && !status.isEmpty()) b.addQueryParameter("status", status);
        b.addQueryParameter("page", String.valueOf(Math.max(1, page)));
        b.addQueryParameter("per_page", "20");
        return get(b.build().toString(), cfg.getToken(), staffUuid);
    }

    /** 🧮 Rincian satu setoran (Admin): sumber "seharusnya", alasan perubahan, baris yang dihapus. */
    public JSONObject adminDepositDetail(long id, @Nullable String staffUuid) throws Exception {
        return get(cfg.getBaseUrl() + "/api/admin/deposits/" + id, cfg.getToken(), staffUuid);
    }

    /**
     * 📊 KPI Pengiriman se-cabang (Admin, 403 untuk peran lain) — angka yang sama dengan halaman web; lihat
     * DAMIU docs/API_HP_KPI_PENGIRIMAN.md. {@code start+end} menang atas {@code preset}
     * (week|week_prev|month|last_month); rentang lebih dari 190 hari ditolak 422.
     */
    public JSONObject deliveryKpi(@Nullable String preset, @Nullable String start, @Nullable String end,
                                  @Nullable String staffUuid) throws Exception {
        okhttp3.HttpUrl.Builder b = okhttp3.HttpUrl.parse(cfg.getBaseUrl() + "/api/admin/delivery-kpi").newBuilder();
        if (start != null && end != null) {
            b.addQueryParameter("start", start).addQueryParameter("end", end);
        } else if (preset != null && !preset.isEmpty()) {
            b.addQueryParameter("preset", preset);
        }
        return get(b.build().toString(), cfg.getToken(), staffUuid);
    }

    /**
     * Konsumen aktif se-cabang per jenjang (Admin, 403 untuk peran lain), sama dengan tab Konsumen Aktif di web; lihat DAMIU
     * docs/API_HP_KONSUMEN_AKTIF.md. {@code period} = kunci periode yang dirinci namanya; null = periode terakhir yang sudah selesai.
     */
    public JSONObject activeCustomers(String gran, @Nullable String period, @Nullable String staffUuid) throws Exception {
        okhttp3.HttpUrl.Builder b = okhttp3.HttpUrl.parse(cfg.getBaseUrl() + "/api/admin/active-customers").newBuilder()
                .addQueryParameter("jenjang", gran);
        if (period != null) b.addQueryParameter("periode", period);
        return get(b.build().toString(), cfg.getToken(), staffUuid);
    }

    /**
     * Perubahan Sistem (khusus Admin): fitur, perubahan, dan perbaikan satu periode cut-off. Kontrak di DAMIU
     * docs/CATATAN_PERUBAHAN.md. {@code q} mencari di semua periode.
     */
    public JSONObject systemChanges(@Nullable String month, @Nullable String kind, @Nullable String app, @Nullable String q,
                                    @Nullable String staffUuid) throws Exception {
        okhttp3.HttpUrl.Builder b = okhttp3.HttpUrl.parse(cfg.getBaseUrl() + "/api/admin/system-changes").newBuilder();
        if (month != null) b.addQueryParameter("bulan", month);
        if (kind != null) b.addQueryParameter("jenis", kind);
        if (app != null) b.addQueryParameter("bagian", app);
        if (q != null && !q.isEmpty()) b.addQueryParameter("q", q);
        return get(b.build().toString(), cfg.getToken(), staffUuid);
    }

    public JSONObject systemChange(long id, @Nullable String staffUuid) throws Exception {
        return get(cfg.getBaseUrl() + "/api/admin/system-changes/" + id, cfg.getToken(), staffUuid);
    }

    /** Unduh gambar atau lampiran catatan ke {@code out}. */
    public void systemChangeFile(long id, boolean small, @Nullable String staffUuid, java.io.File out) throws Exception {
        Request.Builder b = new Request.Builder()
                .url(cfg.getBaseUrl() + "/api/admin/system-changes/files/" + id + (small ? "?kecil=1" : ""))
                .header("Authorization", "Bearer " + cfg.getToken()).get();
        if (staffUuid != null && !staffUuid.isEmpty()) b.header("X-Staff-Uuid", staffUuid);
        try (Response r = client.newCall(b.build()).execute()) {
            if (!r.isSuccessful() || r.body() == null) throw new SyncException(r.code(), r.body() != null ? r.body().string() : "");
            try (java.io.InputStream in = r.body().byteStream(); java.io.OutputStream os = new java.io.FileOutputStream(out)) {
                byte[] buf = new byte[16 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            }
        }
    }

    /**
     * Tren Penjualan se-cabang (Laporan → Tren; Admin/SPV/Marketing, 403 untuk peran lain):
     * {@code days} hari LENGKAP terakhir (s/d kemarin) vs {@code days} hari sebelumnya, dari perakit
     * dashboard. Balas {@code {ok,days,current:{start,end,totals{revenue,galon,galon_promo,trx,customers},
     * daily[{date,revenue,galon,galon_promo,trx}],products?,staff?},previous:{...},today,mtd}}.
     *
     * @param lite true = tanpa rincian produk/karyawan (ubin Beranda)
     */
    public JSONObject salesTrend(int days, boolean lite, @Nullable String staffUuid) throws Exception {
        okhttp3.HttpUrl.Builder b = okhttp3.HttpUrl.parse(cfg.getBaseUrl() + "/api/sales/trend").newBuilder()
                .addQueryParameter("days", String.valueOf(days));
        if (lite) b.addQueryParameter("lite", "1");
        return get(b.build().toString(), cfg.getToken(), staffUuid);
    }

    /** Armada aktif cabang: {ok,current_id,armadas:[{id,name,capacity,used_by[]}]}. */
    public JSONObject armadas() throws Exception {
        return get(cfg.getBaseUrl() + "/api/armadas", cfg.getToken());
    }

    /** Sama, untuk layar pilih armada: + {@code advice} = null atau {armada_id, reason}, saran untuk staf ini (server lama: tak ada). */
    public JSONObject armadasWithAdvice(@Nullable String staffUuid) throws Exception {
        return get(cfg.getBaseUrl() + "/api/armadas?advice=1", cfg.getToken(), staffUuid);
    }

    /**
     * Pilih armada HP ini: {ok,armada,max_load}.
     *
     * @param partnerUuid armada "kirim bersama": operator pasangan yang berbagi poin galon (null = sendiri)
     * @param adviceArmadaId armada yang tampil sebagai saran saat ia memilih (0 = tak ada), supaya pesan paginya tak mengulang
     */
    public JSONObject selectArmada(long armadaId, @Nullable String staffUuid, @Nullable String partnerUuid,
                                   long adviceArmadaId) throws Exception {
        JSONObject body = new JSONObject().put("armada_id", armadaId);
        if (adviceArmadaId > 0) body.put("advice_armada_id", adviceArmadaId);
        if (partnerUuid != null && !partnerUuid.isEmpty()) body.put("partner_staff_uuid", partnerUuid);
        return post(cfg.getBaseUrl() + "/api/device/armada", body, cfg.getToken(), staffUuid);
    }

    public JSONObject me() throws Exception {
        okhttp3.HttpUrl built = okhttp3.HttpUrl.parse(cfg.getBaseUrl() + "/api/me")
                .newBuilder()
                .addQueryParameter("vc", String.valueOf(com.crowja.damiupos.BuildConfig.VERSION_CODE))
                .addQueryParameter("vn", com.crowja.damiupos.BuildConfig.VERSION_NAME)
                .build();
        return get(built.toString(), cfg.getToken());
    }

    /** Admin broadcasts for this branch newer than {@code sinceIso}. */
    public JSONObject broadcasts(String sinceIso) throws Exception {
        okhttp3.HttpUrl built = okhttp3.HttpUrl.parse(cfg.getBaseUrl() + "/api/broadcasts")
                .newBuilder()
                .addQueryParameter("since", sinceIso != null ? sinceIso : "")
                .build();
        return get(built.toString(), cfg.getToken());
    }

    /**
     * Laporkan hasil akhir sebuah perintah ke dashboard (mis. {@code wa_send} → {@code sent} /
     * {@code manual} / {@code no_whatsapp} / {@code expired}). Tanpa ini dashboard hanya bisa
     * bilang "diantrikan" dan tak pernah tahu pesannya benar-benar terkirim atau tidak.
     */
    public JSONObject ackCommand(long id, String status) throws Exception {
        JSONObject body = new JSONObject();
        body.put("id", id);
        body.put("status", status != null ? status : "");
        return post(cfg.getBaseUrl() + "/api/commands/ack", body, cfg.getToken());
    }

    /**
     * "Lihat Antrian Perangkat Lain" (read-only, on-demand — transaksi device-isolated jadi HP ini
     * tak pernah menyinkron baris milik perangkat lain secara lokal). Server balas
     * {@code {device:{uuid,name}, queue:[{id,name,phone,address,latitude,longitude,galon,total,
     * items,queued_at,is_priority,order_priority,order_priority_reason,pickup_only,dest_name,...}]}} —
     * bentuk kartu SAMA dgn Antrian Delivery web ({@code App\Support\Reports::deviceQueue}).
     */
    public JSONObject deviceQueue(String deviceUuid) throws Exception {
        return get(cfg.getBaseUrl() + "/api/devices/" + deviceUuid + "/queue", cfg.getToken());
    }

    /**
     * Checkbox "Tampilkan Antrian Perangkat Lain" di Antrian Delivery — antrian AKTIF SEMUA
     * perangkat LAIN di cabang digabung satu daftar (server sudah mengecualikan milik pemanggil
     * sendiri). Balasan {@code {queue:[{...bentuk sama dengan deviceQueue...}]}}.
     */
    /**
     * 🧭 Wilayah Khusus berjalan: aturan wilayah (menu Marketing, web) yang wilayahnya memuat antrean aktif —
     * Antrean Saya, perangkat lain (belum diantar) & Pesanan Terbuka. GET /api/delivery/trips →
     * {trips:[{id,name,days_label,runs_today,next_date,ongkir_label,counts{mine,other,open,galon},orders[…]}]}.
     */
    public JSONObject deliveryTrips() throws Exception {
        return get(cfg.getBaseUrl() + "/api/delivery/trips", cfg.getToken());
    }

    /**
     * ▶ Mulai Wilayah Khusus: server melepas Antrean Saya di luar wilayah khusus ke Pesanan Terbuka lalu mengambil
     * alih order wilayah dari perangkat lain & Pesanan Terbuka. → {ok,message,claimed[],released[],skipped[]}.
     * 404 aturan tak dikenal, 422 bukan perangkat delivery / trip kosong, 429 terlalu sering.
     */
    public JSONObject startDeliveryTrip(long ruleId, boolean includeSales, boolean includePickup) throws Exception {
        return startDeliveryTrip(ruleId, includeSales, includePickup, null);
    }

    /** @param uuids hanya order ini yang diambil alih (dialog muatan ▶); null = semua order wilayah berjenis terpilih. */
    public JSONObject startDeliveryTrip(long ruleId, boolean includeSales, boolean includePickup,
                                        @Nullable java.util.Collection<String> uuids) throws Exception {
        return startDeliveryTrip(ruleId, includeSales, includePickup, uuids, false);
    }

    /** @param keepQueue "➕ Tambahkan ke Antrean": order wilayah diambil alih tanpa melepas antrean HP ini. */
    public JSONObject startDeliveryTrip(long ruleId, boolean includeSales, boolean includePickup,
                                        @Nullable java.util.Collection<String> uuids, boolean keepQueue) throws Exception {
        return startDeliveryTrip(ruleId, includeSales, includePickup, uuids, keepQueue, null);
    }

    /** @param alsoRules wilayah lain yang dijalankan BERSAMAAN ("Pilih wilayah"): order-nya ikut diambil alih & tak dilepas. */
    public JSONObject startDeliveryTrip(long ruleId, boolean includeSales, boolean includePickup,
                                        @Nullable java.util.Collection<String> uuids, boolean keepQueue,
                                        @Nullable java.util.Collection<Long> alsoRules) throws Exception {
        JSONObject body = new JSONObject().put("include_sales", includeSales).put("include_pickup", includePickup);
        if (keepQueue) body.put("keep_queue", true);
        if (alsoRules != null && !alsoRules.isEmpty()) body.put("also_rules", new org.json.JSONArray(alsoRules));
        if (uuids != null) body.put("uuids", new org.json.JSONArray(uuids));
        return post(cfg.getBaseUrl() + "/api/delivery/trips/" + ruleId + "/start", body, cfg.getToken());
    }

    /** 📢 Broadcast WA Masalah: satu pesan ({nama}) ke pelanggan order antrean terpilih → {ok,message,queued,skipped,total,failed[]}. */
    public JSONObject broadcastMasalah(String message, java.util.Collection<String> uuids) throws Exception {
        JSONObject body = new JSONObject().put("message", message).put("uuids", new org.json.JSONArray(uuids));
        return post(cfg.getBaseUrl() + "/api/delivery/broadcast-masalah", body, cfg.getToken());
    }

    /** 📜 Jurnal Pesanan: riwayat order dari server (dibuat, diedit, dialihkan, diselesaikan, …). */
    public JSONObject transactionJournal(String uuid) throws Exception {
        return get(cfg.getBaseUrl() + "/api/transactions/" + android.net.Uri.encode(uuid) + "/journal", cfg.getToken());
    }

    /** 🚰 Ubah jenis galon pesanan (staf): {galon_type, galon_spec?} → server menyimpan dgn sumber "staff". */
    public JSONObject setGalonType(String uuid, JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/transactions/" + android.net.Uri.encode(uuid) + "/galon-type", body, cfg.getToken());
    }

    /** ↩ Ubah ({jumlah_galon}) / hapus ({delete:true}) baris Galon kembali dari Histori Transaksi. */
    public JSONObject editKembali(String uuid, JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/transactions/" + android.net.Uri.encode(uuid) + "/kembali", body, cfg.getToken());
    }

    /** ✏️ Ganti item pesanan antrean: {items:[{product_uuid, qty}]} → server menghitung harga & total. */
    public JSONObject updateOrderItems(String uuid, JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/transactions/" + android.net.Uri.encode(uuid) + "/items", body, cfg.getToken());
    }

    /** Daftar Follow Up = daftar web: {days, customers:[{uuid,name,last_jual,fu_reorder_day,fu_rate,manual}]}. */
    public JSONObject followUpDue() throws Exception {
        return get(cfg.getBaseUrl() + "/api/followup/due", cfg.getToken());
    }

    /** Status provider AI agen WA (hidup/cadangan/limit/diam) untuk indikator robot di Beranda. */
    public JSONObject aiStatus() throws Exception {
        return get(cfg.getBaseUrl() + "/api/ai-status", cfg.getToken());
    }

    public JSONObject devicesQueueAll() throws Exception {
        return get(cfg.getBaseUrl() + "/api/devices/queue-all", cfg.getToken());
    }

    /**
     * 📥 Galon kembali DILEWATI tanpa diambil (PickupNearbyMonitor): server menulis SATU baris
     * 📜 Jurnal Pesanan "⚠️ Dilewati {perangkat} dalam jarak {d} m — galon kembali tidak diambil".
     * Idempoten per (perangkat, uuid) 30 menit → {@code {ok:true, duplicate:true}}. 404/422 = order bukan
     * KEMBALI PENDING cabang ini lagi (sudah diambil / dibatalkan) — tak perlu diulang.
     */
    public JSONObject pickupPassed(String uuid, int distanceM) throws Exception {
        JSONObject body = new JSONObject().put("uuid", uuid).put("distance_m", Math.max(0, distanceM));
        return post(cfg.getBaseUrl() + "/api/delivery/pickup-passed", body, cfg.getToken());
    }

    /** Batas total pemeriksaan galon kembali wajib: kurir menunggu di layar, lewat batas → antrean lokal. */
    public static final int PICKUP_DUTY_TIMEOUT_SEC = 4;

    /**
     * 📥 Galon kembali yang wajib sekalian diambil sesudah satu pesanan antar selesai (hanya baca). Body
     * {@code {sale_uuid, lat, lng, done_at}} → {@code {ok, enabled, percent, radius_m, deadline_at,
     * sale:{name,galon,cut,left}, pickups:[{uuid,name,galon,distance_m,source,holder,in_rit,latitude,longitude}]}}.
     *
     * @param staffUuid kurir yang menyelesaikan pesanannya: {@code cut} 0 bila poinnya milik orang lain
     */
    public JSONObject pickupDutyNearby(JSONObject body, @Nullable String staffUuid) throws Exception {
        return post(cfg.getBaseUrl() + "/api/delivery/pickup-duty/nearby", body, cfg.getToken(), staffUuid,
                PICKUP_DUTY_TIMEOUT_SEC);
    }

    /**
     * Laporan pop-up galon kembali wajib: {@code {sale_uuid, pickup_uuid, action: tampil|ambil|tolak, reason,
     * percent, radius_m, done_at, at}} → {@code {ok, status, claimed, message}}. Idempoten. 409
     * {@code sale_not_synced} = pesanannya belum sampai ke server, ulangi sesudah sinkron.
     *
     * @param staffUuid  staf yang MENJAWAB, bukan yang sedang login saat laporan tertahan terkirim
     * @param timeoutSec batas total (kurir menunggu di layar); 0 = batas biasa
     */
    public JSONObject pickupDutyReport(JSONObject body, @Nullable String staffUuid, int timeoutSec) throws Exception {
        return post(cfg.getBaseUrl() + "/api/delivery/pickup-duty/report", body, cfg.getToken(), staffUuid, timeoutSec);
    }

    /**
     * "Pencapaian Penjualan" (layar marketing/admin) — rekap penjualan per KARYAWAN se-cabang,
     * dihitung DI SERVER. Transaksi device-isolated di lapisan sync (HP hanya memegang barisnya
     * sendiri), jadi angka se-cabang mustahil dihitung dari DB lokal; ini panggilan on-demand
     * seperti {@link #devicesQueueAll()}.
     *
     * <p>Server memakai perakit yang SAMA dengan halaman web "Penjualan per Karyawan", jadi angka
     * di HP dan di dashboard tak pernah berbeda untuk preset yang sama.</p>
     *
     * @param preset  today|yesterday|week|week_prev|cutoff|last_cutoff|last_3m|custom
     *                (kosong/tak dikenal → periode potong gaji BERJALAN)
     * @param start   Y-m-d, hanya dipakai saat preset = custom
     * @param end     Y-m-d, hanya dipakai saat preset = custom
     * @param devices uuid perangkat dipisah koma; KOSONG = semua perangkat
     */
    public JSONObject salesAchievement(String preset, String start, String end, String devices) throws Exception {
        return salesAchievement(preset, start, end, devices, null);
    }

    /** @param month periode cut-off pilihan dropdown ("YYYY-MM", nilai {@code cutoff_options} dari server);
     *               null = pakai preset. Server memeriksanya SEBELUM preset (cermin "Pilih Bulan" web). */
    public JSONObject salesAchievement(String preset, String start, String end, String devices,
                                       String month) throws Exception {
        okhttp3.HttpUrl.Builder hb = okhttp3.HttpUrl.parse(cfg.getBaseUrl() + "/api/sales/achievement")
                .newBuilder()
                .addQueryParameter("preset", preset != null ? preset : "")
                .addQueryParameter("start", start != null ? start : "")
                .addQueryParameter("end", end != null ? end : "")
                .addQueryParameter("devices", devices != null ? devices : "");
        if (month != null && !month.isEmpty()) hb.addQueryParameter("month", month);
        return get(hb.build().toString(), cfg.getToken());
    }

    /**
     * Kartu "📊 Status Pencapaian" (Asisten Operasional, layar Selesai — Pulang guided delivery) —
     * target penjualan periode potong gaji BERJALAN &amp; lalu untuk SATU karyawan, plus galon pekan
     * ini/lalu. Dihitung DI SERVER (sama seperti {@link #salesAchievement}) supaya HP tak perlu tahu
     * aturan target sama sekali. Balas {@code {"target_enabled":bool,"current":{...},"previous":{...},
     * "week":{"galon":N},"week_prev":{"galon":N}}} — {@code current}/{@code previous} null bila target
     * belum diset untuk karyawan itu. Branch-scoped by the token.
     *
     * @param staffUuid karyawan yang capaiannya ditanyakan (staf yang sedang login di perangkat ini)
     */
    /** 💵 Setoran perangkat ini: {@code {ok, last_date}} — tanggal setoran terakhir saja; nominal
     *  "seharusnya" &amp; selisih sengaja tidak dikirim ke staf (lihat {@link #adminDeposits} untuk Admin). */
    public JSONObject deposits(String date) throws Exception {
        okhttp3.HttpUrl built = okhttp3.HttpUrl.parse(cfg.getBaseUrl() + "/api/deposits").newBuilder()
                .addQueryParameter("date", date).build();
        return get(built.toString(), cfg.getToken());
    }

    /** 💵 Catat setoran (aturan sama dgn web: tanggal setelah setoran terakhir). 422 = ditolak + message. */
    public JSONObject recordDeposit(String date, long amount, String staffUuid) throws Exception {
        JSONObject body = new JSONObject().put("date", date).put("amount", amount);
        if (staffUuid != null && !staffUuid.isEmpty()) body.put("staff_uuid", staffUuid);
        return post(cfg.getBaseUrl() + "/api/deposits", body, cfg.getToken(), staffUuid);
    }

    public JSONObject salesTarget(String staffUuid) throws Exception {
        okhttp3.HttpUrl built = okhttp3.HttpUrl.parse(cfg.getBaseUrl() + "/api/sales/target")
                .newBuilder()
                .addQueryParameter("staff_uuid", staffUuid != null ? staffUuid : "")
                .build();
        return get(built.toString(), cfg.getToken());
    }

    // ------------------------------------------------ Semangat Staf (/api/staff/*): selalu milik staf yang sedang login
    /** {ok, target{line,note,percent,…}|null, team{line,note,…}|null, points{unread,open}, news{unread,latest}|null, voices{unread,open}|null}. */
    public JSONObject staffSummary(String staffUuid) throws Exception {
        return get(cfg.getBaseUrl() + "/api/staff/summary", cfg.getToken(), staffUuid);
    }

    /** @param date yyyy-MM-dd = pesanan hari itu; null = daftar hari periode gaji berjalan + koreksi. */
    public JSONObject staffPoints(String staffUuid, @Nullable String date) throws Exception {
        return get(cfg.getBaseUrl() + "/api/staff/points" + (date != null ? "?date=" + date : ""), cfg.getToken(), staffUuid);
    }

    public JSONObject askPointCorrection(String staffUuid, String transactionUuid, String note) throws Exception {
        return post(cfg.getBaseUrl() + "/api/staff/points/corrections",
                new JSONObject().put("transaction_uuid", transactionUuid).put("note", note), cfg.getToken(), staffUuid);
    }

    public JSONObject staffNews(String staffUuid) throws Exception {
        return get(cfg.getBaseUrl() + "/api/staff/news", cfg.getToken(), staffUuid);
    }

    public JSONObject staffVoices(String staffUuid) throws Exception {
        return get(cfg.getBaseUrl() + "/api/staff/voices", cfg.getToken(), staffUuid);
    }

    /** @param uuid dibuat HP sekali per laporan, supaya kirim ulang saat sinyal putus tak jadi dua laporan. */
    public JSONObject sendStaffVoice(String staffUuid, String uuid, String topic, String note) throws Exception {
        return post(cfg.getBaseUrl() + "/api/staff/voices",
                new JSONObject().put("uuid", uuid).put("topic", topic).put("note", note), cfg.getToken(), staffUuid);
    }

    /**
     * "Rekor Pengiriman": hari &amp; bulan TERBAIK tiap perangkat + capaian berjalan, se-cabang.
     * Perakitnya di server SAMA dengan kartu di halaman Delivery web (App\Support\DeliveryRecord),
     * jadi rekor yang dilihat kurir identik dengan yang dilihat owner. Tak ada parameter: rekor
     * memang selalu se-cabang dan tidak mengikuti filter perangkat mana pun.
     */
    public JSONObject deliveryRecord() throws Exception {
        return get(cfg.getBaseUrl() + "/api/delivery/record", cfg.getToken());
    }

    // ------------------------------------------------ Status Order (/api/admin/order-status) — Admin & SPV
    /** {ok, message, data{order_status, order_status_reason, order_open, reopens_at, closes_at, early_close,
     *  ops_condition, condition_presets, condition_saved, agent_guard, open_time, close_time}}. */
    public JSONObject adminOrderStatus(String staffUuid) throws Exception {
        return get(cfg.getBaseUrl() + "/api/admin/order-status", cfg.getToken(), staffUuid);
    }

    /** @param action {@code close} ({note?}) | {@code reopen} | {@code condition} ({key, label?}) | {@code agent-guard} ({enabled}) */
    public JSONObject adminOrderStatusAction(String action, JSONObject body, String staffUuid) throws Exception {
        return post(cfg.getBaseUrl() + "/api/admin/order-status/" + action, body, cfg.getToken(), staffUuid);
    }

    // ------------------------------------------------ Pesanan Terjadwal (/api/order-schedules)
    // Tabel jadwal hanya di server (tak tersinkron). Semua panggilan membawa X-Staff-Uuid: server
    // hanya melayani staf Admin aktif cabang ini (cermin halaman web owner/admin).

    /** {ok, schedules[], due_count, products[{uuid,name}], devices[{uuid,name}], default_auto_tertunda_time}. */
    public JSONObject orderSchedules(String staffUuid) throws Exception {
        return get(cfg.getBaseUrl() + "/api/order-schedules", cfg.getToken(), staffUuid);
    }

    /** Tambah (tanpa {@code id}) / ubah ({@code id}) jadwal — field sama dengan form web. */
    public JSONObject saveOrderSchedule(JSONObject body, String staffUuid) throws Exception {
        return post(cfg.getBaseUrl() + "/api/order-schedules", body, cfg.getToken(), staffUuid);
    }

    /** @param action {@code toggle} | {@code snooze} ({until: Y-m-d | null}) | {@code delete} */
    public JSONObject orderScheduleAction(long id, String action, @Nullable JSONObject body,
                                          String staffUuid) throws Exception {
        return post(cfg.getBaseUrl() + "/api/order-schedules/" + id + "/" + action,
                body != null ? body : new JSONObject(), cfg.getToken(), staffUuid);
    }

    /** Kirim pengingat yang jatuh tempo hari ini sekarang → {ok, sent, message}. */
    public JSONObject orderSchedulesSendNow(String staffUuid) throws Exception {
        return post(cfg.getBaseUrl() + "/api/order-schedules/send-now", new JSONObject(), cfg.getToken(), staffUuid);
    }

    // ------------------------------------------------ Pengaturan Perangkat (/api/admin/devices)
    // Bagian non-destruktif halaman web "Perangkat". Semua panggilan membawa X-Staff-Uuid: server
    // hanya melayani staf Admin aktif cabang ini (403 {ok:false,message} selain itu).

    /** {ok, devices[], icons[], colors[], staff[{uuid,name,role}], products[{uuid,name,harga_jual}],
     *  zones[{index,label,device}]} — hanya perangkat cabang ini yang belum dicabut. */
    public JSONObject adminDevices(String staffUuid) throws Exception {
        return get(cfg.getBaseUrl() + "/api/admin/devices", cfg.getToken(), staffUuid);
    }

    /**
     * Simpan SATU bagian pengaturan perangkat → {ok, message}; 4xx dilempar sebagai
     * {@link SyncException} (422 membawa pesan validasi yang bisa langsung ditampilkan).
     *
     * @param section {@code identity} | {@code flags} | {@code intro-wa} | {@code marketing} |
     *                {@code staff-logins} | {@code command}
     */
    public JSONObject adminDeviceUpdate(String deviceUuid, String section, JSONObject body,
                                        String staffUuid) throws Exception {
        String path = okhttp3.HttpUrl.parse(cfg.getBaseUrl() + "/api/admin/devices").newBuilder()
                .addPathSegment(deviceUuid).addPathSegment(section).build().toString();
        return post(path, body, cfg.getToken(), staffUuid);
    }

    /** "Hapus Perangkat" (= Cabut akses di web, data operasional diarsipkan) → {ok, message}. */
    public JSONObject adminDeviceDelete(String deviceUuid, String staffUuid) throws Exception {
        String url = okhttp3.HttpUrl.parse(cfg.getBaseUrl() + "/api/admin/devices").newBuilder()
                .addPathSegment(deviceUuid).build().toString();
        Request.Builder b = new Request.Builder().url(url).header("Accept", "application/json").delete();
        String token = cfg.getToken();
        if (token != null && !token.isEmpty()) b.header("Authorization", "Bearer " + token);
        if (staffUuid != null && !staffUuid.isEmpty()) b.header("X-Staff-Uuid", staffUuid);
        return execute(b.build());
    }

    // ------------------------------------------------ 📢 Popup Login Staf (/api/admin/staff-popups)

    /** {ok, messages[], devices[{uuid,name,is_me}], days[{day,label}]} — staf Admin aktif cabang ini. */
    public JSONObject adminStaffPopups(String staffUuid) throws Exception {
        return get(cfg.getBaseUrl() + "/api/admin/staff-popups", cfg.getToken(), staffUuid);
    }

    /** Simpan pesan baru ({@code id} 0) atau ubah → {ok, message, popup}; 422 membawa pesan validasi. */
    public JSONObject adminStaffPopupSave(long id, JSONObject body, String staffUuid) throws Exception {
        return post(cfg.getBaseUrl() + "/api/admin/staff-popups" + (id > 0 ? "/" + id : ""), body, cfg.getToken(), staffUuid);
    }

    public JSONObject adminStaffPopupDelete(long id, String staffUuid) throws Exception {
        Request.Builder b = new Request.Builder().url(cfg.getBaseUrl() + "/api/admin/staff-popups/" + id)
                .header("Accept", "application/json").delete();
        String token = cfg.getToken();
        if (token != null && !token.isEmpty()) b.header("Authorization", "Bearer " + token);
        if (staffUuid != null && !staffUuid.isEmpty()) b.header("X-Staff-Uuid", staffUuid);
        return execute(b.build());
    }

    // ------------------------------------------------ WhatsApp Admin (/api/admin/wa/*)
    // Cermin grup menu web "WhatsApp". Generik supaya tiap layar (wa.*Activity) memakai jalur sendiri
    // tanpa menambah metode di sini. Semua membawa X-Staff-Uuid (staf Admin aktif cabang ini).

    /** GET {@code /api/admin/wa/<path>} dengan query opsional (nilai null dilewati). */
    public JSONObject adminWaGet(String path, @Nullable java.util.Map<String, String> query,
                                 String staffUuid) throws Exception {
        okhttp3.HttpUrl.Builder hb = okhttp3.HttpUrl.parse(cfg.getBaseUrl() + "/api/admin/wa/" + path).newBuilder();
        if (query != null) {
            for (java.util.Map.Entry<String, String> e : query.entrySet()) {
                if (e.getValue() != null) hb.addQueryParameter(e.getKey(), e.getValue());
            }
        }
        return get(hb.build().toString(), cfg.getToken(), staffUuid);
    }

    /** POST JSON ke {@code /api/admin/wa/<path>} → {ok, message, …}; 4xx dilempar {@link SyncException}. */
    public JSONObject adminWaPost(String path, JSONObject body, String staffUuid) throws Exception {
        return post(cfg.getBaseUrl() + "/api/admin/wa/" + path, body, cfg.getToken(), staffUuid);
    }

    /**
     * POST multipart ke {@code /api/admin/wa/<path>}: field teks + berkas opsional (mis. foto Status WA).
     * Nilai field null dilewati; {@code file} null = tanpa berkas.
     */
    public JSONObject adminWaUpload(String path, java.util.Map<String, String> fields,
                                    @Nullable String fileField, @Nullable java.io.File file,
                                    @Nullable String mime, String staffUuid) throws Exception {
        MultipartBody.Builder mb = new MultipartBody.Builder().setType(MultipartBody.FORM);
        for (java.util.Map.Entry<String, String> e : fields.entrySet()) {
            if (e.getValue() != null) mb.addFormDataPart(e.getKey(), e.getValue());
        }
        if (file != null && fileField != null) {
            mb.addFormDataPart(fileField, file.getName(), RequestBody.create(file,
                    okhttp3.MediaType.parse(mime != null ? mime : "image/jpeg")));
        }
        Request.Builder b = new Request.Builder()
                .url(cfg.getBaseUrl() + "/api/admin/wa/" + path)
                .header("Accept", "application/json")
                .post(mb.build());
        String token = cfg.getToken();
        if (token != null && !token.isEmpty()) b.header("Authorization", "Bearer " + token);
        if (staffUuid != null && !staffUuid.isEmpty()) b.header("X-Staff-Uuid", staffUuid);
        return execute(b.build());
    }

    // ------------------------------------------------ Pengisian Day-time (/api/fill/*)
    // Semua panggilan membawa header X-Staff-Uuid: token perangkat hanya mengenali perangkat &
    // cabang, sedangkan server memeriksa peran orangnya (pengisian/admin) dari tabel staff.
    // Angka rencana dirakit SERVER (App\Support\FillPlan) — HP tidak menghitung apa pun.

    /**
     * Rencana isi galon se-cabang. {@code rev} = fingerprint rencana terakhir yang sudah dipegang
     * HP; bila tak berubah server membalas {@code {"ok":true,"unchanged":true,"rev":...}} (murah).
     */
    public JSONObject fillPlan(@Nullable String rev, String staffUuid) throws Exception {
        okhttp3.HttpUrl.Builder hb = okhttp3.HttpUrl.parse(cfg.getBaseUrl() + "/api/fill/plan").newBuilder();
        if (rev != null && !rev.isEmpty()) hb.addQueryParameter("rev", rev);
        return get(hb.build().toString(), cfg.getToken(), staffUuid);
    }

    /**
     * Catat isi galon. {@code uuid} dibuat SEKALI per ketukan (server idempoten per uuid).
     * {@code ageSeconds} = berapa detik lalu ketukan terjadi (0..21600; ketukan tertahan di kotak
     * keluar karena offline): server mencap {@code logged_at = now() - age_seconds} dengan jam
     * SERVER sendiri, jadi selisih jam HP tak berpengaruh. 0 = ketukan baru saja terjadi (dihilangkan).
     */
    public JSONObject fillLog(String staffUuid, String uuid, String productUuid, int qty,
                              int ageSeconds) throws Exception {
        JSONObject body = new JSONObject();
        body.put("uuid", uuid);
        body.put("product_uuid", productUuid);
        body.put("qty", qty);
        if (ageSeconds > 0) body.put("age_seconds", ageSeconds);
        return post(cfg.getBaseUrl() + "/api/fill/log", body, cfg.getToken(), staffUuid);
    }

    /**
     * Hitung stok rak: {@code counts} = [{product_uuid, qty}] (nilai ABSOLUT, satu baris per produk).
     * {@code ageSeconds}: lihat {@link #fillLog} — jangkar hitung harus bercap saat rak DIHITUNG,
     * bukan saat terkirim.
     */
    public JSONObject fillCount(String staffUuid, String batchUuid, org.json.JSONArray counts,
                                int ageSeconds) throws Exception {
        JSONObject body = new JSONObject();
        body.put("uuid", batchUuid);
        body.put("counts", counts);
        if (ageSeconds > 0) body.put("age_seconds", ageSeconds);
        return post(cfg.getBaseUrl() + "/api/fill/count", body, cfg.getToken(), staffUuid);
    }

    /** Batalkan satu catatan (uuid baris, atau batch_uuid hitung stok). Jendela batal 15 menit. */
    public JSONObject fillVoid(String staffUuid, String targetUuid) throws Exception {
        return post(cfg.getBaseUrl() + "/api/fill/log/" + android.net.Uri.encode(targetUuid) + "/void",
                new JSONObject(), cfg.getToken(), staffUuid);
    }

    /** Dashboard → device commands for this device newer than {@code sinceIso}. */
    public JSONObject commands(String sinceIso) throws Exception {
        okhttp3.HttpUrl built = okhttp3.HttpUrl.parse(cfg.getBaseUrl() + "/api/commands")
                .newBuilder()
                .addQueryParameter("since", sinceIso != null ? sinceIso : "")
                .build();
        return get(built.toString(), cfg.getToken());
    }

    /**
     * Upload an image for a synced row. The server stores the file and returns its
     * public URL ({@code {"url": "..."}}); the caller stamps that onto the row's
     * photo_url column so it syncs to the dashboard. Branch-scoped by the token.
     *
     * @param entity server entity name (e.g. "customers", "attendance")
     * @param uuid   the row's sync_uuid
     * @param file   local image file
     */
    public JSONObject uploadMedia(String entity, String uuid, File file) throws Exception {
        RequestBody fileBody = RequestBody.create(file, MediaType.parse("image/jpeg"));
        RequestBody body = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("entity", entity)
                .addFormDataPart("uuid", uuid)
                .addFormDataPart("file", file.getName(), fileBody)
                .build();
        Request.Builder b = new Request.Builder()
                .url(cfg.getBaseUrl() + "/api/media/upload")
                .header("Accept", "application/json")
                .post(body);
        String token = cfg.getToken();
        if (token != null && !token.isEmpty()) b.header("Authorization", "Bearer " + token);
        return execute(b.build());
    }

    /**
     * Unggah SATU foto koleksi lokasi pelanggan (maks 5 per lokasi — Edit Pelanggan). Beda dari
     * {@link #uploadMedia}: nama berkas server disisipi timestamp (banyak foto per lokasi, bukan
     * satu slot tetap), jadi balasannya HARUS langsung disisipkan ke {@code Location.photos} oleh
     * pemanggil — tak ada kolom photo_url tunggal yang otomatis membawanya seperti foto rumah.
     */
    public JSONObject uploadLocationPhoto(String customerUuid, String locationId, File file) throws Exception {
        return uploadLocationPhoto(customerUuid, locationId, file, false);
    }

    /** @param prepend true = server langsung menjadikannya foto PERTAMA lokasi (koreksi dari panel navigasi). */
    public JSONObject uploadLocationPhoto(String customerUuid, String locationId, File file, boolean prepend) throws Exception {
        return uploadLocationPhoto(customerUuid, locationId, file, prepend, null);
    }

    /** @param coords {lat, lng} = ikut simpan koordinat lokasi (koreksi dari panel navigasi); null = foto saja. */
    public JSONObject uploadLocationPhoto(String customerUuid, String locationId, File file, boolean prepend,
                                          @Nullable double[] coords) throws Exception {
        RequestBody fileBody = RequestBody.create(file, MediaType.parse("image/jpeg"));
        MultipartBody.Builder mb = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("customer_uuid", customerUuid)
                .addFormDataPart("location_id", locationId)
                .addFormDataPart("file", file.getName(), fileBody);
        if (prepend) mb.addFormDataPart("prepend", "1");
        if (coords != null && coords.length == 2) {
            mb.addFormDataPart("lat", String.valueOf(coords[0]));
            mb.addFormDataPart("lng", String.valueOf(coords[1]));
        }
        RequestBody body = mb.build();
        Request.Builder b = new Request.Builder()
                .url(cfg.getBaseUrl() + "/api/media/upload-location-photo")
                .header("Accept", "application/json")
                .post(body);
        String token = cfg.getToken();
        if (token != null && !token.isEmpty()) b.header("Authorization", "Bearer " + token);
        return execute(b.build());
    }

    /**
     * Kampanye yang BOLEH ikut struk pelanggan ini — jawaban OTORITATIF server (jadwal, aturan
     * berhenti-melampir, kelayakan, urutan). Dipakai ReceiptActivity saat online supaya cermin
     * lokal di HP tak bisa menyimpang dari server; cermin itu tinggal jaring pengaman offline.
     * Delivery/token dibuat SERVER di sini — HP tak perlu membuatnya sendiri.
     *
     * @param trxUuid transaksi yang struknya disusun (boleh null) — menentukan tanggal penilaian
     *                jadwal untuk order TERTUNDA.
     */
    public JSONObject campaignAttachments(String customerUuid, String trxUuid) throws Exception {
        String url = cfg.getBaseUrl() + "/api/customers/" + customerUuid + "/campaign-attachments";
        if (trxUuid != null && !trxUuid.isEmpty()) {
            url += "?transaction_uuid=" + android.net.Uri.encode(trxUuid);
        }
        return get(url, cfg.getToken());
    }

    /**
     * Log percakapan WhatsApp komplain untuk SATU order (badge 😠 Komplain) — diambil ON-DEMAND
     * (bukan lewat sinkron push/pull biasa; transactions.complained_at sendiri TETAP ikut pull
     * seperti kolom lain, lihat DatabaseHelper.COL_COMPLAINED_AT) saat pengguna membuka viewer
     * chat dari daftar transaksi. Balas {@code {transaction_uuid, complained_at, messages:[{
     * wa_message_id, direction, wa_account, sender_name, type, text, media_url, media_mimetype,
     * wa_timestamp}, ...]}}, terurut wa_timestamp. Lihat ChatLogActivity untuk pemakainya.
     */
    /** Balas pelanggan yang mengomplain lewat WA Bridge: {ok, message}. {@code clientId} mencegah kirim dobel. */
    public JSONObject complaintReply(String transactionUuid, String text, String clientId, @Nullable String staffUuid) throws Exception {
        return post(cfg.getBaseUrl() + "/api/transactions/" + android.net.Uri.encode(transactionUuid) + "/complaint-reply",
                new JSONObject().put("text", text).put("client_id", clientId), cfg.getToken(), staffUuid);
    }

    /** Tandai komplain ini sudah ditangani (tak aktif lagi sampai pelanggan menulis lagi): {ok, message}. */
    public JSONObject complaintResolve(String transactionUuid, @Nullable String staffUuid) throws Exception {
        return post(cfg.getBaseUrl() + "/api/transactions/" + android.net.Uri.encode(transactionUuid) + "/complaint-resolve",
                new JSONObject(), cfg.getToken(), staffUuid);
    }

    /** Eskalasi AI aktif untuk perangkat ini ({issues:[{uuid, summary, summary_at}]}). */
    public JSONObject issues() throws Exception {
        return get(cfg.getBaseUrl() + "/api/issues", cfg.getToken());
    }

    /**
     * Eskalasi Agen AI ke grup staf (🤝 [DIJANJIKAN KE TIM] dkk.) untuk menu Masalah: {ok, all, escalations:[{uuid, kind, icon,
     * wa_account, cycle_id, customer_*, transaction_uuid, order_url, receipt_no, reason, brief, created_at, resolved_at, mine, shared}]}.
     * all = semua HP cabang, untuk semua staf aktif (X-Staff-Uuid). everyone=1 = APK ini menyaring sirene & badge sendiri
     * lewat mine/shared ({@link com.crowja.damiupos.IssueReminder#alertsHere}).
     */
    public JSONObject escalations(boolean all, @Nullable String staffUuid) throws Exception {
        return get(cfg.getBaseUrl() + "/api/escalations" + (all ? "?all=1&everyone=1" : ""), cfg.getToken(), staffUuid);
    }

    /** Tandai eskalasi grup staf selesai (nama staf dari X-Staff-Uuid). */
    public JSONObject escalationResolve(String uuid, @Nullable String note, @Nullable String staffUuid) throws Exception {
        JSONObject b = new JSONObject();
        if (note != null && !note.trim().isEmpty()) b.put("note", note.trim());
        return post(cfg.getBaseUrl() + "/api/escalations/" + android.net.Uri.encode(uuid) + "/resolve", b, cfg.getToken(), staffUuid);
    }

    /**
     * Masalah yang wajib dijawab staf ini sebelum Pulang, termasuk yang hari ini tak ada penanggung jawabnya:
     * {@code {required, note_min, staff[], items[]}}. {@code from} = {@link #DUTY_LEAVING}, {@link #DUTY_ARRIVAL} (yang dijanjikan
     * selesai hari ini dan yang terlewat; jawabannya memuat {@code saat: "masuk"} dan {@code again_at}), atau {@link #DUTY_MENU} (dibuka sendiri).
     */
    public JSONObject issueDuty(@Nullable String staffUuid, String from) throws Exception {
        return get(cfg.getBaseUrl() + "/api/masalah/wajib?dari=" + from, cfg.getToken(), staffUuid, 20);
    }

    public static final String DUTY_LEAVING = "pulang";
    public static final String DUTY_ARRIVAL = "masuk&janji=1";
    public static final String DUTY_MENU = "menu";

    /** Isian konsumen baru dari laporan & chat: {@code {name, phone, address, lat, lng, items[], quote, similar[]}}. */
    public JSONObject issueDutyCustomer(String key, @Nullable String staffUuid) throws Exception {
        return get(cfg.getBaseUrl() + "/api/masalah/wajib/konsumen?key=" + android.net.Uri.encode(key), cfg.getToken(), staffUuid, 25);
    }

    /** Nomor yang chat ditambahkan ke konsumen lama. Aman diulang. */
    public JSONObject issueDutyLink(String key, String customerUuid, @Nullable String staffUuid) throws Exception {
        return post(cfg.getBaseUrl() + "/api/masalah/wajib/sambungkan", new JSONObject().put("key", key).put("customer_uuid", customerUuid),
                cfg.getToken(), staffUuid, 30);
    }

    /** Chat terakhir satu masalah; server membacanya langsung dari WhatsApp, jadi bisa beberapa detik. */
    public JSONObject issueDutyChat(String key, @Nullable String staffUuid) throws Exception {
        return get(cfg.getBaseUrl() + "/api/masalah/wajib/chat?key=" + android.net.Uri.encode(key), cfg.getToken(), staffUuid, 25);
    }

    /** {@code {key, action: selesai|besok|hari_ini, note, checked_with, checked_name, resolution, amount, via}}. Aman diulang. */
    public JSONObject issueDutyAnswer(JSONObject body, @Nullable String staffUuid) throws Exception {
        return post(cfg.getBaseUrl() + "/api/masalah/wajib/jawab", body, cfg.getToken(), staffUuid, 30);
    }

    public JSONObject issueResolve(String transactionUuid, @Nullable String staffUuid) throws Exception {
        return post(cfg.getBaseUrl() + "/api/transactions/" + android.net.Uri.encode(transactionUuid) + "/issue-resolve",
                new JSONObject(), cfg.getToken(), staffUuid);
    }

    /** Semua staf: komplain + masalah pesanan SEMUA perangkat cabang ({ok, complaints[], issues[]}). */
    public JSONObject adminComplaints(@Nullable String staffUuid) throws Exception {
        return get(cfg.getBaseUrl() + "/api/admin/complaints", cfg.getToken(), staffUuid);
    }

    /** Indikator "sudah order hari ini": rows = [{t: uuid transaksi, c: uuid pelanggan}] → {ok, ordered: [uuid transaksi]}. */
    public JSONObject complaintsOrderedToday(org.json.JSONArray rows) throws Exception {
        return post(cfg.getBaseUrl() + "/api/complaints/ordered-today", new JSONObject().put("rows", rows), cfg.getToken(), null);
    }

    /** Admin: bersihkan komplain aktif. scope all | range (from..to, yyyy-MM-dd); preview = hanya hitung. */
    public JSONObject adminComplaintsClear(String scope, @Nullable String from, @Nullable String to, boolean preview,
                                           @Nullable String staffUuid) throws Exception {
        JSONObject b = new JSONObject().put("scope", scope).put("preview", preview);
        if (from != null) b.put("from", from);
        if (to != null) b.put("to", to);
        return post(cfg.getBaseUrl() + "/api/admin/complaints/clear", b, cfg.getToken(), staffUuid);
    }

    public JSONObject complaintLog(String transactionUuid) throws Exception {
        String url = cfg.getBaseUrl() + "/api/transactions/" + transactionUuid + "/complaint-log";
        return get(url, cfg.getToken());
    }

    /**
     * Hasil satu panggilan "💬 Chat Pesanan" — BUKAN dilempar sebagai {@link SyncException}, karena
     * pemanggil butuh status HTTP-nya persis (200 terkirim, 202 tertunda, 409 status tak diketahui,
     * 422/403/429 gagal). {@code status == 0} = tak ada respons (jaringan putus / timeout klien).
     * Galat server {@code {"ok":false,"error":{code,message},"new_key_required":true}} diurai seperti
     * {@code WaBridgeSend.parseError}.
     */
    public static class OrderChatResult {
        public final int status;
        /** Body JSON (juga saat gagal); null bila tak ada respons / bukan JSON. */
        @Nullable public final JSONObject body;
        @Nullable public final String errorCode;
        @Nullable public final String errorMessage;
        /** Server minta kunci idempoten BARU untuk kirim ulang (pengiriman lama sudah final gagal). */
        public final boolean newKeyRequired;
        /** Header Retry-After (ms) pada 429; 0 bila tak ada. */
        public final long retryAfterMs;

        private OrderChatResult(int status, @Nullable JSONObject body, @Nullable String errorCode,
                                @Nullable String errorMessage, boolean newKeyRequired, long retryAfterMs) {
            this.status = status;
            this.body = body;
            this.errorCode = errorCode;
            this.errorMessage = errorMessage;
            this.newKeyRequired = newKeyRequired;
            this.retryAfterMs = retryAfterMs;
        }

        /** 2xx DAN body JSON {@code ok:true} — body kosong / tanpa {@code ok} (mis. halaman proxy)
         *  BUKAN sukses: kirim yang dijawab begitu diulang dengan kunci SAMA, tak dianggap terkirim. */
        public boolean isOk() {
            return status >= 200 && status < 300 && body != null && body.optBoolean("ok", false);
        }

        /** Tak ada respons sama sekali (jaringan/timeout) — aman diulang dengan kunci yang SAMA. */
        public boolean isNoResponse() { return status == 0; }

        static OrderChatResult noResponse(String message) {
            return new OrderChatResult(0, null, "unreachable", message, false, 0L);
        }

        static OrderChatResult of(int status, @Nullable JSONObject body) {
            return of(status, body, 0L);
        }

        static OrderChatResult of(int status, @Nullable JSONObject body, long retryAfterMs) {
            if (status >= 200 && status < 300) {
                if (body == null) return new OrderChatResult(status, null, "bad_response", "Balasan server tidak terbaca.", false, 0L);
                if (!body.optBoolean("ok", false)) {
                    return new OrderChatResult(status, body, "bad_response", "Balasan server tidak lengkap.", false, 0L);
                }
                return new OrderChatResult(status, body, null, null, false, 0L);
            }
            JSONObject err = body != null ? body.optJSONObject("error") : null;
            String code = err != null ? err.optString("code", "") : "";
            if (code.isEmpty()) code = status == 429 ? "rate_limited" : status == 401 ? "unauthenticated" : "http_" + status;
            String msg = err != null ? err.optString("message", "") : "";
            if (msg.isEmpty() && body != null) msg = body.optString("message", "");
            // 401 = token perangkat dicabut ("Unauthenticated." bawaan Laravel berbahasa Inggris).
            if (status == 401) msg = "Perangkat tidak lagi terotorisasi — hubungkan ulang di Pengaturan.";
            if (msg.isEmpty()) msg = status == 429
                    ? "Terlalu sering. Coba lagi sebentar."
                    : "Server menjawab HTTP " + status + ".";
            boolean newKey = (body != null && body.optBoolean("new_key_required", false))
                    || (err != null && err.optBoolean("new_key_required", false));
            return new OrderChatResult(status, body, code, msg, newKey, retryAfterMs);
        }
    }

    /**
     * "💬 Chat Pesanan" — potongan percakapan WA order agen AI (§4 spec chat-session). Tanpa
     * {@code cursor}/{@code rev} → respons PENUH ({@code reset:true}); dengan keduanya → hanya baris
     * yang berubah sejak {@code cursor} ({@code reset:false}). Balas {@code {ok, session:{…},
     * messages:[…], reset, cursor, has_more, truncated}}; 404 {@code no_session} bila order ini tak
     * punya sesi chat aktif.
     *
     * @param rev {@code session.window_rev} terakhir yang dipegang klien; ≤ 0 = belum tahu
     */
    public OrderChatResult orderChat(String trxUuid, @Nullable String cursor, int rev) {
        okhttp3.HttpUrl base = okhttp3.HttpUrl.parse(cfg.getBaseUrl() + "/api/transactions/"
                + android.net.Uri.encode(trxUuid) + "/chat");
        if (base == null) return OrderChatResult.noResponse("Alamat server tidak valid.");
        okhttp3.HttpUrl.Builder ub = base.newBuilder();
        if (cursor != null && !cursor.isEmpty()) ub.addQueryParameter("cursor", cursor);
        if (rev > 0) ub.addQueryParameter("rev", String.valueOf(rev));
        Request.Builder b = new Request.Builder()
                .url(ub.build())
                .header("Accept", "application/json")
                .get();
        return executeOrderChat(b);
    }

    /**
     * Kirim balasan staf ke pelanggan lewat FREZ WA Bridge pada akun + chat SAMA dengan asal order.
     * Body: {@code {text, client_key, staff_name, media_base64?, mimetype?, file_name?}}. Status:
     * 200 terkirim ({@code message}), 202 tertunda (ulangi dengan client_key SAMA), 409
     * {@code send_unknown}, 422/403/429 gagal ({@code new_key_required}).
     */
    public OrderChatResult orderChatSend(String trxUuid, JSONObject body) {
        return postOrderChat("/api/transactions/" + android.net.Uri.encode(trxUuid) + "/chat/send", body);
    }

    /**
     * Sunting teks pesan KELUAR (akun & chat sesi) — {@code POST …/chat/edit {message_id, text,
     * staff_name}}. 200 {@code {ok, message}} (baris yang sudah tersunting); 422 dengan pesan server
     * (lewat 15 menit, bukan teks, Bridge tak menemukan pesannya, …), 403 baca-saja, 429.
     */
    public OrderChatResult orderChatEdit(String trxUuid, String waMessageId, String text, @Nullable String staffName) {
        JSONObject body = new JSONObject();
        try {
            body.put("message_id", waMessageId);
            body.put("text", text);
            if (staffName != null && !staffName.isEmpty()) body.put("staff_name", staffName);
        } catch (Exception ignored) {
            // JSONObject.put(String, String) tak pernah gagal untuk kunci non-null
        }
        return postOrderChat("/api/transactions/" + android.net.Uri.encode(trxUuid) + "/chat/edit", body);
    }

    /** Hapus untuk semua orang — {@code POST …/chat/delete {message_id, staff_name}}; balasan seperti {@link #orderChatEdit}. */
    public OrderChatResult orderChatDelete(String trxUuid, String waMessageId, @Nullable String staffName) {
        JSONObject body = new JSONObject();
        try {
            body.put("message_id", waMessageId);
            if (staffName != null && !staffName.isEmpty()) body.put("staff_name", staffName);
        } catch (Exception ignored) {
            // idem
        }
        return postOrderChat("/api/transactions/" + android.net.Uri.encode(trxUuid) + "/chat/delete", body);
    }

    /** "Ambil alih dari AI" ({@code paused=true}) / "Serahkan ke AI" ({@code false}). Balas
     *  {@code {ok, agent_paused_until, agent_paused_by}}. */
    public OrderChatResult orderChatAgent(String trxUuid, boolean paused) {
        JSONObject body = new JSONObject();
        try {
            body.put("paused", paused);
        } catch (Exception ignored) {
            // JSONObject.put(String, boolean) tak pernah gagal untuk kunci non-null
        }
        return postOrderChat("/api/transactions/" + android.net.Uri.encode(trxUuid) + "/chat/agent", body);
    }

    private OrderChatResult postOrderChat(String path, JSONObject body) {
        okhttp3.HttpUrl url = okhttp3.HttpUrl.parse(cfg.getBaseUrl() + path);
        if (url == null) return OrderChatResult.noResponse("Alamat server tidak valid.");
        Request.Builder b = new Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .post(RequestBody.create(body.toString(), JSON));
        return executeOrderChat(b);
    }

    private OrderChatResult executeOrderChat(Request.Builder b) {
        String token = cfg.getToken();
        if (token != null && !token.isEmpty()) b.header("Authorization", "Bearer " + token);
        try (Response r = client.newCall(b.build()).execute()) {
            String s = r.body() != null ? r.body().string() : "";
            JSONObject json = null;
            try {
                json = s.isEmpty() ? new JSONObject() : new JSONObject(s);
            } catch (Exception ignored) {
                // bukan JSON (mis. halaman galat proxy/CDN) — status HTTP tetap dilaporkan
            }
            long retryAfterMs = 0L;
            String ra = r.header("Retry-After");
            if (ra != null) {
                try {
                    retryAfterMs = Math.max(0L, Long.parseLong(ra.trim())) * 1000L;
                } catch (NumberFormatException ignored) {
                    // bentuk tanggal HTTP — abaikan, pemanggil memakai jeda bawaan
                }
            }
            return OrderChatResult.of(r.code(), json, retryAfterMs);
        } catch (java.io.IOException e) {
            return OrderChatResult.noResponse("Server tidak terjangkau.");
        }
    }

    /** Status FREZ WA Bridge server ({@code ok}+{@code configured}) — dipakai sebagai syarat auto-kirim WA. */
    /**
     * "Dashboard Web" (Admin): minta link masuk sekali pakai ke dashboard web penuh.
     * {@code POST /api/dashboard/handoff} — token perangkat + header {@code X-Staff-Uuid} (admin
     * yang login) + {@code pin_sha256} (PIN yang baru diketik, server mencocokkan dengan pin_hash
     * bila web pernah mengaturnya). Balasan {@code {ok, url, expires_in}}; url berumur ±2 menit dan
     * hanya bisa dibuka sekali. 403 (peran bukan admin / PIN salah / staf belum tersinkron) →
     * {@link SyncException#serverMessage()}. Panggil DI LUAR main thread.
     *
     * @param to path tujuan di dashboard (mis. "/customers"); kosong = beranda.
     */
    public JSONObject dashboardHandoff(String staffUuid, String pinSha256, @Nullable String to) throws Exception {
        JSONObject body = new JSONObject();
        body.put("pin_sha256", pinSha256);
        if (to != null && !to.isEmpty()) body.put("to", to);
        return post(cfg.getBaseUrl() + "/api/dashboard/handoff", body, cfg.getToken(), staffUuid);
    }

    public JSONObject waBridgeStatus() throws Exception {
        return get(cfg.getBaseUrl() + "/api/wa-bridge/status", cfg.getToken());
    }

    /**
     * Kirim WA ke pelanggan lewat FREZ WA Bridge server — akun pengirim dipilih SERVER dengan urutan
     * prioritas yang sama dengan auto-send (2 arah → akun perangkat → akun pengirim cabang → cadangan
     * {@code fallback_priority}). Body: {@code {to, text, type?, kind?, customer_uuid?,
     * transaction_uuid?, idempotency_key?, media_base64?, mimetype?, file_name?}}. Balas
     * {@code {"ok":true,"account":"RAFI",...}}; gagal → 422 {@code {"ok":false,"error":{code,message}}}
     * (dilempar sebagai {@link SyncException}). Dipakai {@link com.crowja.damiupos.wa.WaBridgeSend}.
     */
    public JSONObject waBridgeSend(JSONObject body) throws Exception {
        return post(cfg.getBaseUrl() + "/api/wa-bridge/send", body, cfg.getToken());
    }

    private JSONObject get(String url, String token) throws Exception {
        return get(url, token, null);
    }

    /** @param staffUuid bila terisi dikirim sebagai header {@code X-Staff-Uuid} (identitas ORANG). */
    private JSONObject get(String url, String token, @Nullable String staffUuid) throws Exception {
        return get(url, token, staffUuid, 0);
    }

    /** @param timeoutSec batas total panggilan ini saja; 0 = tanpa batas total (bawaan {@link Http#SHARED}) */
    private JSONObject get(String url, String token, @Nullable String staffUuid, int timeoutSec) throws Exception {
        Request.Builder b = new Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .get();
        if (token != null && !token.isEmpty()) b.header("Authorization", "Bearer " + token);
        if (staffUuid != null && !staffUuid.isEmpty()) b.header("X-Staff-Uuid", staffUuid);
        return execute(within(timeoutSec), b.build());
    }

    private OkHttpClient within(int timeoutSec) {
        return timeoutSec <= 0 ? client : client.newBuilder().callTimeout(timeoutSec, TimeUnit.SECONDS).build();   // berbagi pool/dispatcher
    }

    /** GET yang mengembalikan badan MENTAH (untuk pengurai Gson); non-2xx → {@link SyncException}. */
    private String getRaw(String url, String token) throws Exception {
        Request.Builder b = new Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .get();
        if (token != null && !token.isEmpty()) b.header("Authorization", "Bearer " + token);
        try (Response r = client.newCall(b.build()).execute()) {
            String s = r.body() != null ? r.body().string() : "";
            if (!r.isSuccessful()) throw new SyncException(r.code(), s);
            return s;
        }
    }

    private JSONObject post(String url, JSONObject body, @Nullable String token) throws Exception {
        return post(url, body, token, null);
    }

    private JSONObject post(String url, JSONObject body, @Nullable String token,
                            @Nullable String staffUuid) throws Exception {
        return post(url, body, token, staffUuid, 0);
    }

    /** @param timeoutSec batas total panggilan ini saja; 0 = tanpa batas total (bawaan {@link Http#SHARED}) */
    private JSONObject post(String url, JSONObject body, @Nullable String token,
                            @Nullable String staffUuid, int timeoutSec) throws Exception {
        Request.Builder b = new Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .post(RequestBody.create(body.toString(), JSON));
        if (token != null && !token.isEmpty()) b.header("Authorization", "Bearer " + token);
        if (staffUuid != null && !staffUuid.isEmpty()) b.header("X-Staff-Uuid", staffUuid);
        return execute(within(timeoutSec), b.build());
    }

    private JSONObject execute(Request req) throws Exception {
        return execute(client, req);
    }

    private static JSONObject execute(OkHttpClient via, Request req) throws Exception {
        try (Response r = via.newCall(req).execute()) {
            String s = r.body() != null ? r.body().string() : "{}";
            if (!r.isSuccessful()) throw new SyncException(r.code(), s);
            return s.isEmpty() ? new JSONObject() : new JSONObject(s);
        }
    }

    private static String trim(String url) {
        if (url == null) return "";
        url = url.trim();
        while (url.endsWith("/")) url = url.substring(0, url.length() - 1);
        return url;
    }
}
