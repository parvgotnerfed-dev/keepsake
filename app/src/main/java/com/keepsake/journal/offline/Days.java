package com.keepsake.journal.offline;

import java.time.*;

final class Days {
    static LocalDate logical(LocalDateTime time,int cutoff) {
        if(cutoff<0||cutoff>=1440)throw new IllegalArgumentException("Invalid day boundary.");
        return time.minusMinutes(cutoff).toLocalDate();
    }
    static boolean counts(LocalDate day,LocalDateTime saved,int cutoff) {
        return day.equals(logical(saved,cutoff));
    }
}
