package com.crowja.damiupos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.crowja.damiupos.db.TransactionDao;
import com.crowja.damiupos.model.User;

import org.junit.Test;

/** Semua staf melihat janji ke tim semua HP, tetapi sirene & badge kurir hanya untuk pesanan HP-nya / tanpa pemegang. */
public class IssueReminderScopeTest {

    @Test
    public void courierIsOnlyAlertedForOwnOrUnheldPromises() {
        assertFalse(IssueReminder.alertsHere(false, false));
        assertTrue(IssueReminder.alertsHere(true, false));
    }

    @Test
    public void branchRolesAreAlertedForEveryPhone() {
        User u = new User();
        for (String role : new String[]{User.ROLE_ADMIN, User.ROLE_SPV, User.ROLE_MARKETING}) {
            u.setRole(role);
            assertTrue(IssueReminder.alertsHere(false, IssueReminder.hasBranchRole(u)));
        }
        u.setRole(User.ROLE_STAF);
        assertFalse(IssueReminder.hasBranchRole(u));
        assertFalse(IssueReminder.hasBranchRole(null));
    }

    @Test
    public void problemNoteIsOneShortLine() {
        assertEquals("🤖 Eskalasi AI: kembalian kurang", TransactionDao.problemNoteOf(" kembalian\n kurang "));
        assertEquals("🤖 Eskalasi AI", TransactionDao.problemNoteOf(null));
    }
}
