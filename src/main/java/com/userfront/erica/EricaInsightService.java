package com.userfront.erica;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.userfront.dao.BillDao;
import com.userfront.domain.Bill;
import com.userfront.domain.PrimaryTransaction;
import com.userfront.domain.User;

/** Derives Erica insights from the signed-in customer's own checking transactions and bills. */
@Service
@Transactional(readOnly = true)
public class EricaInsightService {

    static final int BILL_WINDOW_DAYS = 5;
    static final BigDecimal SPIKE_RATIO = new BigDecimal("1.25");

    private final BillDao billDao;
    private final Clock clock;

    public EricaInsightService(BillDao billDao, Clock clock) {
        this.billDao = billDao;
        this.clock = clock;
    }

    public MonthlySpend monthlySpend(User user) {
        YearMonth month = YearMonth.now(clock);
        BigDecimal total = BigDecimal.ZERO;
        int count = 0;
        for (PrimaryTransaction t : outgoing(user)) {
            if (YearMonth.from(toLocalDate(t.getDate())).equals(month)) {
                total = total.add(amount(t));
                count++;
            }
        }
        return new MonthlySpend(total, count);
    }

    /** The recurring payee whose latest payment is most above its usual amount, or null. */
    public ChargeSpike higherThanUsualCharge(User user) {
        Map<String, List<PrimaryTransaction>> byPayee = new LinkedHashMap<>();
        for (PrimaryTransaction t : outgoing(user)) {
            if ("Transfer".equalsIgnoreCase(t.getType()) && t.getDescription() != null) {
                byPayee.computeIfAbsent(t.getDescription(), k -> new ArrayList<>()).add(t);
            }
        }
        ChargeSpike best = null;
        for (Map.Entry<String, List<PrimaryTransaction>> e : byPayee.entrySet()) {
            List<PrimaryTransaction> list = e.getValue();
            if (list.size() < 3) {
                continue;
            }
            list.sort(Comparator.comparing(PrimaryTransaction::getDate));
            BigDecimal latest = amount(list.get(list.size() - 1));
            BigDecimal sum = BigDecimal.ZERO;
            for (int i = 0; i < list.size() - 1; i++) {
                sum = sum.add(amount(list.get(i)));
            }
            BigDecimal usual = sum.divide(BigDecimal.valueOf(list.size() - 1), 2, RoundingMode.HALF_UP);
            if (usual.signum() > 0 && latest.compareTo(usual.multiply(SPIKE_RATIO)) > 0) {
                BigDecimal ratio = latest.divide(usual, 4, RoundingMode.HALF_UP);
                if (best == null || ratio.compareTo(best.ratio) > 0) {
                    best = new ChargeSpike(payeeName(e.getKey()), latest, usual, ratio);
                }
            }
        }
        return best;
    }

    public List<Bill> billsDueSoon(User user) {
        LocalDate today = LocalDate.now(clock);
        Date from = toDate(today);
        Date to = toDate(today.plusDays(BILL_WINDOW_DAYS));
        return billDao.findByUserAndDueDateBetweenOrderByDueDateAsc(user, from, to);
    }

    public List<EricaInsight> insights(User user) {
        List<EricaInsight> insights = new ArrayList<>();
        ChargeSpike spike = higherThanUsualCharge(user);
        if (spike != null) {
            insights.add(new EricaInsight(EricaIntent.SUBSCRIPTIONS, "Subscriptions & recurring charges",
                    "A charge to " + spike.getPayee() + " is higher than usual."));
        }
        MonthlySpend spend = monthlySpend(user);
        if (spend.getCount() > 0) {
            insights.add(new EricaInsight(EricaIntent.SPEND_PATH, "Spend Path",
                    "See your current monthly spending."));
        }
        int bills = billsDueSoon(user).size();
        if (bills > 0) {
            insights.add(new EricaInsight(EricaIntent.BILL_REMINDERS, "Bill reminders",
                    bills == 1 ? "1 bill is due within " + BILL_WINDOW_DAYS + " days."
                            : bills + " bills are due within " + BILL_WINDOW_DAYS + " days."));
        }
        return insights;
    }

    public List<String> payeeNames(User user) {
        List<String> names = new ArrayList<>();
        for (PrimaryTransaction t : outgoing(user)) {
            if ("Transfer".equalsIgnoreCase(t.getType()) && t.getDescription() != null) {
                names.add(payeeName(t.getDescription()));
            }
        }
        return names;
    }

    private List<PrimaryTransaction> outgoing(User user) {
        if (user.getPrimaryAccount() == null || user.getPrimaryAccount().getPrimaryTransactionList() == null) {
            return Collections.emptyList();
        }
        List<PrimaryTransaction> out = new ArrayList<>();
        for (PrimaryTransaction t : user.getPrimaryAccount().getPrimaryTransactionList()) {
            String d = t.getDescription() == null ? "" : t.getDescription();
            if (t.getDate() != null && (d.startsWith("Withdraw") || "Transfer".equalsIgnoreCase(t.getType()))) {
                out.add(t);
            }
        }
        return out;
    }

    private static String payeeName(String description) {
        String prefix = "Transfer to recipient ";
        return description.startsWith(prefix) ? description.substring(prefix.length()) : description;
    }

    private static BigDecimal amount(PrimaryTransaction t) {
        return BigDecimal.valueOf(t.getAmount()).setScale(2, RoundingMode.HALF_UP);
    }

    private LocalDate toLocalDate(Date date) {
        return Instant.ofEpochMilli(date.getTime()).atZone(clock.getZone()).toLocalDate();
    }

    private Date toDate(LocalDate date) {
        ZoneId zone = clock.getZone();
        return Date.from(date.atStartOfDay(zone).toInstant());
    }

    public static final class MonthlySpend {
        private final BigDecimal total;
        private final int count;

        MonthlySpend(BigDecimal total, int count) {
            this.total = total;
            this.count = count;
        }

        public BigDecimal getTotal() { return total; }
        public int getCount() { return count; }
    }

    public static final class ChargeSpike {
        private final String payee;
        private final BigDecimal latest;
        private final BigDecimal usual;
        private final BigDecimal ratio;

        ChargeSpike(String payee, BigDecimal latest, BigDecimal usual, BigDecimal ratio) {
            this.payee = payee;
            this.latest = latest;
            this.usual = usual;
            this.ratio = ratio;
        }

        public String getPayee() { return payee; }
        public BigDecimal getLatest() { return latest; }
        public BigDecimal getUsual() { return usual; }
    }
}
