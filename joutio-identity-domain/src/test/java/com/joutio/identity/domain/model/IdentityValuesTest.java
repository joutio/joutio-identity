package com.joutio.identity.domain.model;

import com.joutio.identity.domain.exception.ModerationProblems;
import com.joutio.identity.domain.exception.UserProblems;
import com.joutio.identity.domain.exception.UserReportProblems;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class IdentityValuesTest {

    @Test
    void emailAddress_isTrimmedAndLowerCased() {
        EmailAddress email = new EmailAddress("  Player@Joutio.DEV ");

        assertEquals(new EmailAddress("player@joutio.dev"), email);
    }

    @Test
    void emailAddress_withoutLocalPartOrDomain_isRejected() {
        assertThrows(UserProblems.InvalidEmailFormatProblem.class, () -> new EmailAddress("not-an-email"));
        assertThrows(UserProblems.InvalidEmailFormatProblem.class, () -> new EmailAddress("@joutio.dev"));
        assertThrows(UserProblems.InvalidEmailFormatProblem.class, () -> new EmailAddress("player@"));
    }

    @Test
    void termsVersion_isTrimmed() {
        assertEquals("2026-11", new TermsVersion(" 2026-11 ").value());
    }

    @Test
    void termsVersion_blankOrTooLong_isRejected() {
        String tooLong = "v".repeat(TermsVersion.MAX_LENGTH + 1);

        assertThrows(UserProblems.InvalidTermsVersionProblem.class, () -> new TermsVersion(" "));
        assertThrows(UserProblems.InvalidTermsVersionProblem.class, () -> new TermsVersion(tooLong));
    }

    @Test
    void moderationNote_blankOrTooLong_isRejected() {
        String tooLong = "n".repeat(ModerationNote.MAX_LENGTH + 1);

        assertThrows(ModerationProblems.ModerationNoteEmptyProblem.class, () -> new ModerationNote(" "));
        assertThrows(ModerationProblems.ModerationNoteTooLongProblem.class, () -> new ModerationNote(tooLong));
    }

    @Test
    void reportComment_tooLong_isRejected() {
        String tooLong = "c".repeat(ReportComment.MAX_LENGTH + 1);

        assertThrows(UserReportProblems.InvalidUserReportProblem.class, () -> new ReportComment(tooLong));
    }

    @Test
    void userReportReasons_requireAReason() {
        assertThrows(UserReportProblems.InvalidUserReportProblem.class, () -> new UserReportReasons(Set.of()));
    }
}
