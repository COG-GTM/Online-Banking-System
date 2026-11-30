package com.userfront.erica;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.userfront.dao.BillDao;
import com.userfront.domain.Bill;
import com.userfront.domain.PrimaryAccount;
import com.userfront.domain.PrimaryTransaction;
import com.userfront.domain.User;

class EricaInsightServiceTest {

    private static final ZoneId ZONE = ZoneId.of("America/New_York");
    private final Clock clock = Clock.fixed(LocalDate.of(2026, 11, 20).atTime(10, 0).atZone(ZONE).toInstant(), ZONE);

    private BillDao billDao;
    private EricaInsightService service;
    private User user;
    private List<PrimaryTransaction> transactions;

    @BeforeEach
    void setUp() {
        billDao = mock(BillDao.class);
        when(billDao.findByUserAndDueDateBetweenOrderByDueDateAsc(any(), any(), any())).thenReturn(Collections.<Bill>emptyList());
        service = new EricaInsightService(billDao, clock);
        user = new User();
        PrimaryAccount account = new PrimaryAccount();
        transactions = new ArrayList<>();
        account.setPrimaryTransactionList(transactions);
        user.setPrimaryAccount(account);
    }

    private void tx(int month, int day, String description, String type, double amount) {
        Date date = Date.from(LocalDate.of(2026, month, day).atTime(12, 0).atZone(ZONE).toInstant());
        transactions.add(new PrimaryTransaction(date, description, type, "Finished", amount, BigDecimal.ZERO, null));
    }

    @Test
    void monthlySpendCountsOnlyThisMonthsOutgoingTransactions() {
        tx(11, 2, "Withdraw from Primary Account", "Account", 40);
        tx(11, 5, "Transfer to recipient Gym", "Transfer", 25.5);
        tx(11, 6, "Deposit to Primary Account", "Account", 1000);
        tx(11, 7, "Between account transfer from Primary to Savings", "Account", 200);
        tx(10, 28, "Withdraw from Primary Account", "Account", 99);

        EricaInsightService.MonthlySpend spend = service.monthlySpend(user);

        assertThat(spend.getCount()).isEqualTo(2);
        assertThat(spend.getTotal()).isEqualByComparingTo("65.50");
    }

    @Test
    void flagsRecurringPayeeWhoseLatestChargeIsHigherThanUsual() {
        tx(9, 3, "Transfer to recipient Streaming", "Transfer", 15);
        tx(10, 3, "Transfer to recipient Streaming", "Transfer", 15);
        tx(11, 3, "Transfer to recipient Streaming", "Transfer", 22.99);
        tx(9, 4, "Transfer to recipient Gym", "Transfer", 30);
        tx(10, 4, "Transfer to recipient Gym", "Transfer", 30);
        tx(11, 4, "Transfer to recipient Gym", "Transfer", 31);

        EricaInsightService.ChargeSpike spike = service.higherThanUsualCharge(user);

        assertThat(spike).isNotNull();
        assertThat(spike.getPayee()).isEqualTo("Streaming");
        assertThat(spike.getLatest()).isEqualByComparingTo("22.99");
        assertThat(spike.getUsual()).isEqualByComparingTo("15.00");
    }

    @Test
    void noSpikeWithFewerThanThreePayments() {
        tx(10, 3, "Transfer to recipient Streaming", "Transfer", 15);
        tx(11, 3, "Transfer to recipient Streaming", "Transfer", 60);

        assertThat(service.higherThanUsualCharge(user)).isNull();
    }

    @Test
    void insightsListOnlyWhatTheDataSupports() {
        assertThat(service.insights(user)).isEmpty();

        tx(11, 2, "Withdraw from Primary Account", "Account", 40);
        when(billDao.findByUserAndDueDateBetweenOrderByDueDateAsc(eq(user), any(), any()))
                .thenReturn(Collections.singletonList(new Bill(user, "Electric utility", new BigDecimal("84.20"), new Date())));

        assertThat(service.insights(user)).extracting(EricaInsight::getIntent)
                .containsExactly("SPEND_PATH", "BILL_REMINDERS");
        assertThat(service.insights(user).get(1).getDetail()).isEqualTo("1 bill is due within 5 days.");
    }
}
