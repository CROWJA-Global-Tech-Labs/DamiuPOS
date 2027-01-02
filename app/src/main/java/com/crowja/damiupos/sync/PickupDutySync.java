package com.crowja.damiupos.sync;

import android.content.Context;

import com.crowja.damiupos.db.DatabaseHelper;
import com.crowja.damiupos.db.SettingsDao;
import com.crowja.damiupos.util.PickupDutyLogic;
import com.crowja.damiupos.util.PickupDutyStore;

import org.json.JSONObject;

/** Pengiriman laporan 📥 "Galon Kembali Wajib" yang tertahan di {@link PickupDutyStore}. */
public final class PickupDutySync {

    private PickupDutySync() {}

    /** Panggil di thread latar SESUDAH {@code SyncEngine.sync()}, supaya baris Selesai-nya sampai lebih dulu. */
    public static void flush(Context ctx) {
        try {
            SettingsDao dao = new SettingsDao(DatabaseHelper.getInstance(ctx));
            SyncSettings cfg = new SyncSettings(dao);
            PickupDutyStore store = new PickupDutyStore(dao);
            if (!cfg.isEnrolled() || store.outbox().isEmpty()) return;
            SyncApi api = new SyncApi(cfg);
            for (PickupDutyStore.Dropped d : store.flush(op -> send(api, op, 0), System.currentTimeMillis())) {
                OnlineNotifier.postNotif(ctx, PickupDutyLogic.droppedTitle(d.why),
                        PickupDutyLogic.droppedText(d.why, d.op.pickupName, d.message, d.op.cut > 0),
                        PickupDutyLogic.notifId(d.op.pickupUuid));
            }
        } catch (Throwable ignored) {
            // tetap di kotak keluar, dicoba lagi tick berikutnya
        }
    }

    /**
     * Satu laporan → balasan server; dipakai juga pop-up untuk mengirim "ambil" langsung.
     *
     * @param timeoutSec batas total; 0 = batas biasa
     */
    public static PickupDutyStore.Reply send(SyncApi api, PickupDutyStore.Op op, int timeoutSec) {
        try {
            JSONObject b = new JSONObject()
                    .put("sale_uuid", op.saleUuid)
                    .put("pickup_uuid", op.pickupUuid)
                    .put("action", op.action)
                    .put("percent", op.percent)
                    .put("radius_m", op.radiusM)
                    .put("done_at", op.doneAt)
                    .put("at", op.at);
            if (!op.reason.isEmpty()) b.put("reason", op.reason);
            JSONObject r = api.pickupDutyReport(b, op.staffUuid, timeoutSec);
            return new PickupDutyStore.Reply(200, "", r.optString("status", ""),
                    r.isNull("message") ? "" : r.optString("message", ""), r.optBoolean("claimed", true));
        } catch (SyncApi.SyncException e) {
            return new PickupDutyStore.Reply(e.code, e.body, "", e.serverMessage());
        } catch (Exception e) {
            return new PickupDutyStore.Reply(0, "", "", "");
        }
    }
}
