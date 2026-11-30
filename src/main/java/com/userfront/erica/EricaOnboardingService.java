package com.userfront.erica;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Date;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.userfront.dao.BillDao;
import com.userfront.domain.Bill;
import com.userfront.domain.User;

/** Gives a new customer a debit card and, when enabled, starter bills for Erica's bill reminders. */
@Service
@Transactional
public class EricaOnboardingService {

    private final DebitCardService debitCardService;
    private final BillDao billDao;
    private final Clock clock;
    private final boolean seedStarterBills;

    public EricaOnboardingService(DebitCardService debitCardService, BillDao billDao, Clock clock,
                                  @Value("${erica.seed-starter-bills:true}") boolean seedStarterBills) {
        this.debitCardService = debitCardService;
        this.billDao = billDao;
        this.clock = clock;
        this.seedStarterBills = seedStarterBills;
    }

    public void onboard(User user) {
        debitCardService.findOrCreate(user);
        if (seedStarterBills) {
            LocalDate today = LocalDate.now(clock);
            billDao.save(new Bill(user, "Electric utility", new BigDecimal("84.20"), toDate(today.plusDays(3))));
            billDao.save(new Bill(user, "Mobile phone", new BigDecimal("65.00"), toDate(today.plusDays(12))));
        }
    }

    private Date toDate(LocalDate date) {
        return Date.from(date.atStartOfDay(clock.getZone()).toInstant());
    }
}
