package com.crowja.damiupos;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Rect;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.crowja.damiupos.util.BitmapUtils;
import com.crowja.damiupos.util.CompletionSheetLogic;
import com.crowja.damiupos.util.CompletionSheetLogic.Bill;
import com.crowja.damiupos.util.CompletionSheetLogic.Draft;
import com.crowja.damiupos.util.CompletionSheetLogic.Facts;
import com.crowja.damiupos.util.CompletionSheetLogic.Kind;
import com.crowja.damiupos.util.CompletionSheetLogic.Missing;
import com.crowja.damiupos.util.CompletionSheetLogic.Outcome;
import com.crowja.damiupos.util.CompletionSheetLogic.Pay;
import com.crowja.damiupos.util.CompletionSheetLogic.Reason;
import com.crowja.damiupos.util.DeliveryNavLogic;
import com.crowja.damiupos.util.ThemeColors;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;

/**
 * Lembar "Selesaikan pesanan" antrean tampilan baru: galon kosong, pembayaran (atau kelanjutan pelanggan untuk
 * ambil galon), dan foto dalam satu layar. Hanya MENGUMPULKAN jawaban ({@link Draft}); yang menulis ke database
 * tetap {@link DeliveryQueueActivity}, sesudah tombol hijau ditekan. Aturannya di {@link CompletionSheetLogic}.
 */
final class CompletionSheet {

    interface Listener {
        void onPhoto();

        void onEdit();

        void onCancel();

        void onFinish();
    }

    private static final int GREEN = 0xFF15803D;

    final long trxId;
    final boolean revokeCredit;
    final Draft draft;
    final Facts facts;

    private final Activity activity;
    private final Listener listener;
    private final BottomSheetDialog dialog;
    private final View root;
    private final EditText etQty;
    private final EditText etAmount;
    private final EditText etReason;
    private boolean rendering;

    CompletionSheet(Activity activity, long trxId, boolean revokeCredit, Facts facts, Draft draft, String name,
                    String notice, String detail, Listener listener) {
        this.activity = activity;
        this.trxId = trxId;
        this.revokeCredit = revokeCredit;
        this.facts = facts;
        this.draft = draft;
        this.listener = listener;
        dialog = new BottomSheetDialog(activity);
        root = LayoutInflater.from(activity).inflate(R.layout.sheet_complete_order, null, false);
        dialog.setContentView(root);
        // Seret atau ketuk di luar tak boleh membuang jawaban; keluar lewat "Batal" atau tombol kembali.
        dialog.setCanceledOnTouchOutside(false);
        BottomSheetBehavior<?> b = dialog.getBehavior();
        b.setSkipCollapsed(true);
        b.setDraggable(false);
        b.setState(BottomSheetBehavior.STATE_EXPANDED);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                    | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        }
        dialog.setOnCancelListener(d -> listener.onCancel());

        etQty = root.findViewById(R.id.etDoneQty);
        etAmount = root.findViewById(R.id.etDoneAmount);
        etReason = root.findViewById(R.id.etDoneReason);

        text(R.id.tvDoneName, name);
        text(R.id.tvDoneItems, facts.items);
        text(R.id.tvDoneNotice, notice);
        show(R.id.tvDoneNotice, !notice.isEmpty());
        text(R.id.tvDoneDetail, detail);
        MaterialButton btnDetail = root.findViewById(R.id.btnDoneDetail);
        btnDetail.setOnClickListener(v -> {
            boolean open = root.findViewById(R.id.tvDoneDetail).getVisibility() != View.VISIBLE;
            show(R.id.tvDoneDetail, open);
            btnDetail.setText(open ? "Tutup rincian" : "Lihat rincian");
        });
        root.findViewById(R.id.btnDoneClose).setOnClickListener(v -> dialog.cancel());
        show(R.id.btnDoneEdit, facts.kind == Kind.SALE);
        root.findViewById(R.id.btnDoneEdit).setOnClickListener(v -> listener.onEdit());

        boolean pickup = facts.kind == Kind.PICKUP;
        if (pickup) {
            text(R.id.tvDoneGalonTitle, "1. Galon kosong yang diambil");
            text(R.id.tvDoneStep2, "2. Pelanggan selanjutnya");
        }
        show(R.id.rgDoneOutcome, pickup);

        etQty.setText(draft.qty >= 0 ? String.valueOf(draft.qty) : "");
        etAmount.setText(draft.amount);
        etReason.setText(draft.reasonText);
        if (draft.pay == Pay.OTHER) check(R.id.rbDoneOther);
        else check(draft.pay == Pay.KASBON ? R.id.rbDoneKasbon : R.id.rbDoneExact);
        if (draft.reason == Reason.OTHER) check(R.id.rbDoneReasonOther);
        else check(draft.reason == Reason.UNPAID ? R.id.rbDoneUnpaid : R.id.rbDoneAway);
        if (draft.outcome != null) {
            check(draft.outcome == Outcome.LATER ? R.id.rbDoneLater
                    : draft.outcome == Outcome.STOP ? R.id.rbDoneStop : R.id.rbDoneOrderNow);
        }

        root.findViewById(R.id.btnDoneMinus).setOnClickListener(v -> step(-1));
        root.findViewById(R.id.btnDonePlus).setOnClickListener(v -> step(1));
        onText(etQty, () -> CompletionSheetLogic.setQty(draft, number(etQty)));
        onText(etAmount, () -> {
            draft.amount = etAmount.getText().toString();
            // "Kurang Rp X, dicatat sebagai hutang" ada di bawah kotaknya: jangan tertutup papan ketik.
            View note = root.findViewById(R.id.tvDoneAmountNote);
            note.post(() -> note.requestRectangleOnScreen(new Rect(0, 0, note.getWidth(), note.getHeight())));
        });
        onText(etReason, () -> draft.reasonText = etReason.getText().toString());
        root.findViewById(R.id.btnDoneGalonOk).setOnClickListener(v -> {
            hideKeyboard();
            draft.galonOk = draft.qty >= 0;
            render();
        });
        ((RadioGroup) root.findViewById(R.id.rgDonePay)).setOnCheckedChangeListener((g, id) -> {
            draft.pay = id == R.id.rbDoneOther ? Pay.OTHER : id == R.id.rbDoneKasbon ? Pay.KASBON : Pay.EXACT;
            render();
            if (draft.pay == Pay.OTHER) focus(etAmount);
            else hideKeyboard();
        });
        ((RadioGroup) root.findViewById(R.id.rgDoneReason)).setOnCheckedChangeListener((g, id) -> {
            draft.reason = id == R.id.rbDoneReasonOther ? Reason.OTHER : id == R.id.rbDoneUnpaid ? Reason.UNPAID : Reason.AWAY;
            render();
            if (draft.reason == Reason.OTHER) focus(etReason);
            else hideKeyboard();
        });
        ((RadioGroup) root.findViewById(R.id.rgDoneOutcome)).setOnCheckedChangeListener((g, id) -> {
            draft.outcome = id == R.id.rbDoneStop ? Outcome.STOP : id == R.id.rbDoneOrderNow ? Outcome.ORDER_NOW : Outcome.LATER;
            render();
        });
        root.findViewById(R.id.btnDonePhoto).setOnClickListener(v -> listener.onPhoto());
        root.findViewById(R.id.btnDoneFinish).setOnClickListener(v -> {
            if (CompletionSheetLogic.missing(facts, draft) == null) listener.onFinish();
        });
        render();
    }

    void show() {
        dialog.show();
    }

    /** Tutup tanpa memicu onCancel. */
    void dismiss() {
        dialog.dismiss();
    }

    void setPhoto(String path) {
        draft.photoPath = path;
        render();
    }

    private void render() {
        if (rendering) return;
        rendering = true;
        boolean orderNow = facts.kind == Kind.PICKUP && draft.outcome == Outcome.ORDER_NOW;
        boolean collect = facts.kind == Kind.SALE && facts.bill == Bill.COLLECT;
        boolean kasbon = collect && draft.pay == Pay.KASBON;
        Missing missing = CompletionSheetLogic.missing(facts, draft);

        MaterialButton ok = root.findViewById(R.id.btnDoneGalonOk);
        ok.setText(CompletionSheetLogic.confirmText(facts.kind, draft));
        ok.setEnabled(draft.qty >= 0 && !draft.galonOk);
        if (draft.galonOk) tint(ok, R.color.gj_success_bg, R.color.gj_success_text);
        else if (draft.qty < 0) tint(ok, R.color.gj_divider, R.color.gj_text_secondary);
        else {
            ok.setBackgroundTintList(ColorStateList.valueOf(ThemeColors.primary(activity)));
            ok.setTextColor(0xFFFFFFFF);
        }
        root.findViewById(R.id.btnDoneMinus).setEnabled(draft.qty > 0);

        show(R.id.tvDoneBill, facts.kind == Kind.SALE);
        text(R.id.tvDoneBill, CompletionSheetLogic.billText(facts));
        show(R.id.rgDonePay, collect);
        ((RadioButton) root.findViewById(R.id.rbDoneExact)).setText("Uang pas " + DeliveryNavLogic.rupiah(facts.collect()));
        if (collect && Math.round(facts.saleDue) <= 0) text(R.id.rbDoneKasbon, "Hutang lama belum dibayar");
        show(R.id.tvDoneAmountLabel, collect && draft.pay == Pay.OTHER);
        show(R.id.etDoneAmount, collect && draft.pay == Pay.OTHER);
        show(R.id.boxDoneReason, kasbon && Math.round(facts.saleDue) > 0);
        show(R.id.tvDoneReasonLabel, draft.reason == Reason.OTHER);
        show(R.id.etDoneReason, draft.reason == Reason.OTHER);
        String note = CompletionSheetLogic.amountNote(facts, draft);
        text(R.id.tvDoneAmountNote, note);
        show(R.id.tvDoneAmountNote, !note.isEmpty());
        text(R.id.tvDoneOutcomeNote, orderNow ? "Tugas ambil galon ini batal sendiri begitu pesanan baru disimpan."
                : "Pelanggan keluar dari daftar follow up dan kunjungan. Aktif lagi sendiri kalau ia pesan.");
        show(R.id.tvDoneOutcomeNote, orderNow || (facts.kind == Kind.PICKUP && draft.outcome == Outcome.STOP));

        show(R.id.boxDonePhoto, !orderNow);
        String photo = CompletionSheetLogic.photoText(facts, draft);
        text(R.id.tvDonePhoto, draft.photoPath != null ? "Foto sudah ada." : photo);
        ImageView iv = root.findViewById(R.id.ivDonePhoto);
        iv.setVisibility(draft.photoPath != null ? View.VISIBLE : View.GONE);
        if (draft.photoPath != null && !draft.photoPath.equals(iv.getTag())) {
            iv.setTag(draft.photoPath);
            BitmapUtils.loadLocalIntoView(iv, draft.photoPath, 800, 400);
        }
        text(R.id.btnDonePhoto, draft.photoPath != null ? "Foto ulang" : "Ambil foto");

        MaterialButton finish = root.findViewById(R.id.btnDoneFinish);
        finish.setText(CompletionSheetLogic.buttonText(facts, draft));
        finish.setEnabled(missing == null);
        if (missing != null) tint(finish, R.color.gj_divider, R.color.gj_text_secondary);
        else {
            finish.setBackgroundTintList(ColorStateList.valueOf(GREEN));
            finish.setTextColor(0xFFFFFFFF);
        }
        rendering = false;
    }

    private void step(int delta) {
        etQty.setText(String.valueOf(Math.max(0, Math.max(0, draft.qty) + delta)));
        etQty.setSelection(etQty.getText().length());
    }

    private void tint(MaterialButton b, int bg, int fg) {
        b.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(activity, bg)));
        b.setTextColor(ContextCompat.getColor(activity, fg));
    }

    private void text(int id, String s) {
        ((TextView) root.findViewById(id)).setText(s);
    }

    private void show(int id, boolean on) {
        root.findViewById(id).setVisibility(on ? View.VISIBLE : View.GONE);
    }

    private void check(int id) {
        ((RadioButton) root.findViewById(id)).setChecked(true);
    }

    private static int number(EditText e) {
        try {
            return Integer.parseInt(e.getText().toString().trim());
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    private void onText(EditText e, Runnable r) {
        e.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                r.run();
                render();
            }
        });
    }

    private void focus(EditText e) {
        e.requestFocus();
        e.post(() -> {
            InputMethodManager imm = (InputMethodManager) activity.getSystemService(Activity.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(e, InputMethodManager.SHOW_IMPLICIT);
        });
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) activity.getSystemService(Activity.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(root.getWindowToken(), 0);
    }

    // ---- Layar dibuat ulang saat kamera terbuka: jawaban kurir tak boleh hilang. ----

    Bundle save() {
        Bundle b = new Bundle();
        b.putLong("trx", trxId);
        b.putBoolean("revoke", revokeCredit);
        b.putString("sidik", facts.fingerprint());
        b.putInt("seed", facts.seededGalon);
        b.putInt("qty", draft.qty);
        b.putBoolean("galon_ok", draft.galonOk);
        b.putString("pay", draft.pay.name());
        b.putString("amount", draft.amount);
        b.putString("reason", draft.reason.name());
        b.putString("reason_text", draft.reasonText);
        b.putString("outcome", draft.outcome != null ? draft.outcome.name() : null);
        b.putString("photo", draft.photoPath);
        return b;
    }

    /** @param f keadaan order sekarang; beda dari saat disimpan = galon harus dipastikan lagi. */
    static Draft restore(Bundle b, Facts f) {
        Draft d = new Draft();
        boolean untouched = b.getInt("qty") == b.getInt("seed");
        d.qty = untouched ? f.seededGalon : b.getInt("qty");
        d.galonOk = b.getBoolean("galon_ok") && f.fingerprint().equals(b.getString("sidik"));
        d.pay = Pay.valueOf(b.getString("pay"));
        d.amount = b.getString("amount", "");
        d.reason = Reason.valueOf(b.getString("reason"));
        d.reasonText = b.getString("reason_text", "");
        String o = b.getString("outcome");
        d.outcome = o != null ? Outcome.valueOf(o) : null;
        d.photoPath = b.getString("photo");
        return d;
    }
}
