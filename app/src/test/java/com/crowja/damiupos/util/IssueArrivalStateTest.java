package com.crowja.damiupos.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class IssueArrivalStateTest {

    private static final long NOW = 1_800_000_000_000L;

    private static IssueArrivalState saved() {
        IssueArrivalState s = IssueArrivalState.of("", "rafi", NOW);
        s.askAt = 123;
        return s;
    }

    @Test
    public void survivesSaving() {
        IssueArrivalState s = IssueArrivalState.of(saved().text(), "rafi", NOW + 1000);
        assertEquals(123, s.askAt);
        assertEquals(saved().text(), s.text());
    }

    @Test
    public void anotherPersonOrAnotherDayStartsEmpty() {
        for (IssueArrivalState s : new IssueArrivalState[]{IssueArrivalState.of(saved().text(), "zaky", NOW), IssueArrivalState.of(saved().text(), null, NOW),
                IssueArrivalState.of(saved().text(), "rafi", NOW + 86_400_000L), IssueArrivalState.of("rusak", "rafi", NOW), IssueArrivalState.of(null, "rafi", NOW)}) {
            assertEquals(0, s.askAt);
        }
    }
}
