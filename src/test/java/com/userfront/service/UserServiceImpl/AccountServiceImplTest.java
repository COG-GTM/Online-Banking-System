package com.userfront.service.UserServiceImpl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.security.Principal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.userfront.dao.PrimaryAccountDao;
import com.userfront.dao.SavingsAccountDao;
import com.userfront.domain.PrimaryAccount;
import com.userfront.domain.PrimaryTransaction;
import com.userfront.domain.SavingsAccount;
import com.userfront.domain.SavingsTransaction;
import com.userfront.domain.User;
import com.userfront.service.TransactionService;
import com.userfront.service.UserService;

@ExtendWith(MockitoExtension.class)
class AccountServiceImplTest {

    @Mock
    private PrimaryAccountDao primaryAccountDao;

    @Mock
    private SavingsAccountDao savingsAccountDao;

    @Mock
    private UserService userService;

    @Mock
    private TransactionService transactionService;

    @InjectMocks
    private AccountServiceImpl accountService;

    private User user;
    private PrimaryAccount primaryAccount;
    private SavingsAccount savingsAccount;
    private Principal principal;

    @BeforeEach
    void setUp() {
        primaryAccount = new PrimaryAccount();
        primaryAccount.setAccountBalance(new BigDecimal("100"));
        savingsAccount = new SavingsAccount();
        savingsAccount.setAccountBalance(new BigDecimal("200"));
        user = new User();
        user.setUsername("alice");
        user.setPrimaryAccount(primaryAccount);
        user.setSavingsAccount(savingsAccount);
        principal = mock(Principal.class);
    }

    private void stubPrincipal() {
        when(principal.getName()).thenReturn("alice");
        when(userService.findByUsername("alice")).thenReturn(user);
    }

    @Test
    void createPrimaryAccountSavesZeroBalanceAccountWithNewNumber() {
        PrimaryAccount persisted = new PrimaryAccount();
        when(primaryAccountDao.findByAccountNumber(anyInt())).thenReturn(persisted);

        PrimaryAccount result = accountService.createPrimaryAccount();

        ArgumentCaptor<PrimaryAccount> saved = ArgumentCaptor.forClass(PrimaryAccount.class);
        verify(primaryAccountDao).save(saved.capture());
        assertThat(saved.getValue().getAccountBalance()).isEqualByComparingTo(BigDecimal.ZERO);
        verify(primaryAccountDao).findByAccountNumber(saved.getValue().getAccountNumber());
        assertThat(result).isSameAs(persisted);
    }

    @Test
    void createSavingsAccountSavesZeroBalanceAccountWithNewNumber() {
        SavingsAccount persisted = new SavingsAccount();
        when(savingsAccountDao.findByAccountNumber(anyInt())).thenReturn(persisted);

        SavingsAccount result = accountService.createSavingsAccount();

        ArgumentCaptor<SavingsAccount> saved = ArgumentCaptor.forClass(SavingsAccount.class);
        verify(savingsAccountDao).save(saved.capture());
        assertThat(saved.getValue().getAccountBalance()).isEqualByComparingTo(BigDecimal.ZERO);
        verify(savingsAccountDao).findByAccountNumber(saved.getValue().getAccountNumber());
        assertThat(result).isSameAs(persisted);
    }

    @Test
    void createdAccountsGetIncreasingNumbers() {
        accountService.createPrimaryAccount();
        accountService.createSavingsAccount();

        ArgumentCaptor<PrimaryAccount> primary = ArgumentCaptor.forClass(PrimaryAccount.class);
        ArgumentCaptor<SavingsAccount> savings = ArgumentCaptor.forClass(SavingsAccount.class);
        verify(primaryAccountDao).save(primary.capture());
        verify(savingsAccountDao).save(savings.capture());
        assertThat(savings.getValue().getAccountNumber()).isGreaterThan(primary.getValue().getAccountNumber());
    }

    @Test
    void depositToPrimaryIncreasesBalanceAndRecordsTransaction() {
        stubPrincipal();

        accountService.deposit("primary", 50, principal);

        assertThat(primaryAccount.getAccountBalance()).isEqualByComparingTo("150");
        verify(primaryAccountDao).save(primaryAccount);
        ArgumentCaptor<PrimaryTransaction> tx = ArgumentCaptor.forClass(PrimaryTransaction.class);
        verify(transactionService).savePrimaryDepositTransaction(tx.capture());
        assertThat(tx.getValue().getDescription()).isEqualTo("Deposit to Primary Account");
        assertThat(tx.getValue().getAmount()).isEqualTo(50);
        assertThat(tx.getValue().getAvailableBalance()).isEqualByComparingTo("150");
        assertThat(tx.getValue().getPrimaryAccount()).isSameAs(primaryAccount);
    }

    @Test
    void depositToSavingsIncreasesBalanceAndRecordsTransaction() {
        stubPrincipal();

        accountService.deposit("Savings", 25, principal);

        assertThat(savingsAccount.getAccountBalance()).isEqualByComparingTo("225");
        verify(savingsAccountDao).save(savingsAccount);
        ArgumentCaptor<SavingsTransaction> tx = ArgumentCaptor.forClass(SavingsTransaction.class);
        verify(transactionService).saveSavingsDepositTransaction(tx.capture());
        assertThat(tx.getValue().getDescription()).isEqualTo("Deposit to savings Account");
        assertThat(tx.getValue().getAvailableBalance()).isEqualByComparingTo("225");
        assertThat(tx.getValue().getAmount()).isEqualTo(25);
        assertThat(tx.getValue().getSavingsAccount()).isSameAs(savingsAccount);
    }

    @Test
    void depositToUnknownAccountTypeDoesNothing() {
        stubPrincipal();

        accountService.deposit("Checking", 25, principal);

        assertThat(primaryAccount.getAccountBalance()).isEqualByComparingTo("100");
        assertThat(savingsAccount.getAccountBalance()).isEqualByComparingTo("200");
        verifyNoInteractions(primaryAccountDao, savingsAccountDao, transactionService);
    }

    @Test
    void withdrawFromPrimaryDecreasesBalanceAndRecordsTransaction() {
        stubPrincipal();

        accountService.withdraw("Primary", 40, principal);

        assertThat(primaryAccount.getAccountBalance()).isEqualByComparingTo("60");
        verify(primaryAccountDao).save(primaryAccount);
        ArgumentCaptor<PrimaryTransaction> tx = ArgumentCaptor.forClass(PrimaryTransaction.class);
        verify(transactionService).savePrimaryWithdrawTransaction(tx.capture());
        assertThat(tx.getValue().getDescription()).isEqualTo("Withdraw from Primary Account");
        assertThat(tx.getValue().getAvailableBalance()).isEqualByComparingTo("60");
        assertThat(tx.getValue().getAmount()).isEqualTo(40);
        assertThat(tx.getValue().getPrimaryAccount()).isSameAs(primaryAccount);
    }

    @Test
    void withdrawFromSavingsDecreasesBalanceAndRecordsTransaction() {
        stubPrincipal();

        accountService.withdraw("savings", 75, principal);

        assertThat(savingsAccount.getAccountBalance()).isEqualByComparingTo("125");
        verify(savingsAccountDao).save(savingsAccount);
        ArgumentCaptor<SavingsTransaction> tx = ArgumentCaptor.forClass(SavingsTransaction.class);
        verify(transactionService).saveSavingsWithdrawTransaction(tx.capture());
        assertThat(tx.getValue().getDescription()).isEqualTo("Withdraw from savings Account");
        assertThat(tx.getValue().getAvailableBalance()).isEqualByComparingTo("125");
        assertThat(tx.getValue().getAmount()).isEqualTo(75);
        assertThat(tx.getValue().getSavingsAccount()).isSameAs(savingsAccount);
    }

    @Test
    void withdrawFromUnknownAccountTypeDoesNothing() {
        stubPrincipal();

        accountService.withdraw("Checking", 25, principal);

        verifyNoInteractions(primaryAccountDao, savingsAccountDao, transactionService);
    }
}
