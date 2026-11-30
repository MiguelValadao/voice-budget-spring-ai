package dio.budgeting.application;

import java.time.LocalDate;

/** Date range with defaults: from the first day of the current month up to today. */
record Period(LocalDate from, LocalDate to) {

    static Period resolve(LocalDate from, LocalDate to) {
        LocalDate end = to == null ? LocalDate.now() : to;
        LocalDate start = from == null ? end.withDayOfMonth(1) : from;
        if (start.isAfter(end)) {
            throw new IllegalArgumentException("Start date must not be after end date");
        }
        return new Period(start, end);
    }
}
