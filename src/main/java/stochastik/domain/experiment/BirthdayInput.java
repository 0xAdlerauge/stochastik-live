package stochastik.domain.experiment;

import java.time.MonthDay;
import java.time.DateTimeException;
import java.util.Locale;

public record BirthdayInput(int month, int day) implements TrialInput {

    public BirthdayInput {
        try {
            // MonthDay validates exact calendar days per month (including Feb 29)
            MonthDay.of(month, day);
        } catch (DateTimeException e) {
            throw new IllegalArgumentException("Invalid month/day combination: " + month + "/" + day, e);
        }
    }

    public String toMonthDayKey() {
        return String.format(Locale.ROOT, "%02d-%02d", month, day);
    }
}