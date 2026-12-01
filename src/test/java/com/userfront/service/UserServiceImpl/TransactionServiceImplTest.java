package com.userfront.service.UserServiceImpl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.userfront.dao.PrimaryAccountDao;
import com.userfront.dao.PrimaryTransactionDao;
import com.userfront.dao.RecipientDao;
import com.userfront.dao.SavingsAccountDao;
import com.userfront.dao.SavingsTransactionDao;
import com.userfront.domain.PrimaryAccount;
import com.userfront.domain.PrimaryTransaction;
import com.userfront.domain.Recipient;
import com.userfront.domain.SavingsAccount;
import com.userfront.domain.SavingsTransaction;
import com.userfront.domain.User;
import com.userfront.service.UserService;

@ExtendWith(MockitoExtension.class)
class TransactionServiceImplTest {

    @Mock
    private UserService userService;

    @Mock
    private PrimaryTransactionDao primaryTransactionDao;

    @Mock
    private SavingsTransactionDao savingsTransactionDao;

    @Mock
    private PrimaryAccountDao primaryAccountDao;

    @Mock
    private SavingsAccountDao savingsAccountDao;

    @Mock
    private RecipientDao recipientDao;

    @InjectMocks
    private TransactionServiceImpl transactionService;

    private PrimaryAccount primaryAccount;
    private SavingsAccount savingsAccount;

    @BeforeEach
    void setUp() {
        primaryAccount = new PrimaryAccount();
        primaryAccount.setAccountBalance(new BigDecimal("100"));
        savingsAccount = new SavingsAccount();
        savingsAccount.setAccountBalance(new BigDecimal("200"));
    }

    private static User user(String username) {
        User user = new User();
        user.setUsername(username);
        return user;
    }

    private static Recipient recipient(String name, User owner) {
        Recipient recipient = new Recipient();
        recipient.setName(name);
        recipient.setUser(owner);
        return recipient;
    }

    @Test
    void findPrimaryTransactionListReturnsUsersPrimaryTransactions() {
        List<PrimaryTransaction> transactions = Collections.singletonList(new PrimaryTransaction());
        primaryAccount.setPrimaryTransactionList(transactions);
        User user = user("alice");
        user.setPrimaryAccount(primaryAccount);
        when(userService.findByUsername("alice")).thenReturn(user);

        assertThat(transactionService.findPrimaryTransactionList("alice")).isSameAs(transactions);
    }

    @Test
    void findSavingsTransactionListReturnsUsersSavingsTransactions() {
        List<SavingsTransaction> transactions = Collections.singletonList(new SavingsTransaction());
        savingsAccount.setSavingsTransactionList(transactions);
        User user = user("alice");
        user.setSavingsAccount(savingsAccount);
        when(userService.findByUsername("alice")).thenReturn(user);

        assertThat(transactionService.findSavingsTransactionList("alice")).isSameAs(transactions);
    }

    @Test
    void saveTransactionMethodsDelegateToDaos() {
        PrimaryTransaction primaryDeposit = new PrimaryTransaction();
        PrimaryTransaction primaryWithdraw = new PrimaryTransaction();
        SavingsTransaction savingsDeposit = new SavingsTransaction();
        SavingsTransaction savingsWithdraw = new SavingsTransaction();

        transactionService.savePrimaryDepositTransaction(primaryDeposit);
        transactionService.savePrimaryWithdrawTransaction(primaryWithdraw);
        transactionService.saveSavingsDepositTransaction(savingsDeposit);
        transactionService.saveSavingsWithdrawTransaction(savingsWithdraw);

        verify(primaryTransactionDao).save(primaryDeposit);
        verify(primaryTransactionDao).save(primaryWithdraw);
        verify(savingsTransactionDao).save(savingsDeposit);
        verify(savingsTransactionDao).save(savingsWithdraw);
    }

    @Test
    void betweenAccountsTransferPrimaryToSavings() throws Exception {
        transactionService.betweenAccountsTransfer("Primary", "Savings", "30", primaryAccount, savingsAccount);

        assertThat(primaryAccount.getAccountBalance()).isEqualByComparingTo("70");
        assertThat(savingsAccount.getAccountBalance()).isEqualByComparingTo("230");
        verify(primaryAccountDao).save(primaryAccount);
        verify(savingsAccountDao).save(savingsAccount);
        ArgumentCaptor<PrimaryTransaction> tx = ArgumentCaptor.forClass(PrimaryTransaction.class);
        verify(primaryTransactionDao).save(tx.capture());
        assertThat(tx.getValue().getDescription()).isEqualTo("Between account transfer from Primary to Savings");
        assertThat(tx.getValue().getAmount()).isEqualTo(30);
        assertThat(tx.getValue().getAvailableBalance()).isEqualByComparingTo("70");
        assertThat(tx.getValue().getPrimaryAccount()).isSameAs(primaryAccount);
        verifyNoInteractions(savingsTransactionDao);
    }

    @Test
    void betweenAccountsTransferSavingsToPrimary() throws Exception {
        transactionService.betweenAccountsTransfer("savings", "primary", "50", primaryAccount, savingsAccount);

        assertThat(primaryAccount.getAccountBalance()).isEqualByComparingTo("150");
        assertThat(savingsAccount.getAccountBalance()).isEqualByComparingTo("150");
        verify(primaryAccountDao).save(primaryAccount);
        verify(savingsAccountDao).save(savingsAccount);
        ArgumentCaptor<SavingsTransaction> tx = ArgumentCaptor.forClass(SavingsTransaction.class);
        verify(savingsTransactionDao).save(tx.capture());
        assertThat(tx.getValue().getDescription()).isEqualTo("Between account transfer from savings to primary");
        assertThat(tx.getValue().getType()).isEqualTo("Transfer");
        assertThat(tx.getValue().getAvailableBalance()).isEqualByComparingTo("150");
        assertThat(tx.getValue().getAmount()).isEqualTo(50);
        assertThat(tx.getValue().getSavingsAccount()).isSameAs(savingsAccount);
        verifyNoInteractions(primaryTransactionDao);
    }

    @Test
    void betweenAccountsTransferRejectsSameAccount() {
        assertThatThrownBy(() -> transactionService.betweenAccountsTransfer("Primary", "Primary", "10", primaryAccount, savingsAccount))
                .hasMessage("Invalid Transfer");

        assertThat(primaryAccount.getAccountBalance()).isEqualByComparingTo("100");
        verifyNoInteractions(primaryAccountDao, savingsAccountDao, primaryTransactionDao, savingsTransactionDao);
    }

    @Test
    void betweenAccountsTransferRejectsSavingsToSavings() {
        assertThatThrownBy(() -> transactionService.betweenAccountsTransfer("Savings", "Savings", "10", primaryAccount, savingsAccount))
                .hasMessage("Invalid Transfer");
    }

    @Test
    void findRecipientListKeepsOnlyPrincipalsRecipients() {
        User alice = user("alice");
        User bob = user("bob");
        Recipient mine = recipient("landlord", alice);
        Recipient theirs = recipient("plumber", bob);
        when(recipientDao.findAll()).thenReturn(Arrays.asList(mine, theirs));
        Principal principal = mock(Principal.class);
        when(principal.getName()).thenReturn("alice");

        assertThat(transactionService.findRecipientList(principal)).containsExactly(mine);
    }

    @Test
    void recipientCrudDelegatesToDao() {
        Recipient recipient = recipient("landlord", user("alice"));
        when(recipientDao.save(recipient)).thenReturn(recipient);
        when(recipientDao.findByName("landlord")).thenReturn(recipient);

        assertThat(transactionService.saveRecipient(recipient)).isSameAs(recipient);
        assertThat(transactionService.findRecipientByName("landlord")).isSameAs(recipient);
        transactionService.deleteRecipientByName("landlord");

        verify(recipientDao).deleteByName("landlord");
    }

    @Test
    void toSomeoneElseTransferFromPrimary() {
        Recipient recipient = recipient("landlord", user("alice"));

        transactionService.toSomeoneElseTransfer(recipient, "Primary", "40", primaryAccount, savingsAccount);

        assertThat(primaryAccount.getAccountBalance()).isEqualByComparingTo("60");
        verify(primaryAccountDao).save(primaryAccount);
        ArgumentCaptor<PrimaryTransaction> tx = ArgumentCaptor.forClass(PrimaryTransaction.class);
        verify(primaryTransactionDao).save(tx.capture());
        assertThat(tx.getValue().getDescription()).isEqualTo("Transfer to recipient landlord");
        assertThat(tx.getValue().getAvailableBalance()).isEqualByComparingTo("60");
        assertThat(tx.getValue().getAmount()).isEqualTo(40);
        assertThat(tx.getValue().getPrimaryAccount()).isSameAs(primaryAccount);
        verifyNoInteractions(savingsAccountDao, savingsTransactionDao);
    }

    @Test
    void toSomeoneElseTransferFromSavings() {
        Recipient recipient = recipient("landlord", user("alice"));

        transactionService.toSomeoneElseTransfer(recipient, "savings", "20", primaryAccount, savingsAccount);

        assertThat(savingsAccount.getAccountBalance()).isEqualByComparingTo("180");
        verify(savingsAccountDao).save(savingsAccount);
        ArgumentCaptor<SavingsTransaction> tx = ArgumentCaptor.forClass(SavingsTransaction.class);
        verify(savingsTransactionDao).save(tx.capture());
        assertThat(tx.getValue().getDescription()).isEqualTo("Transfer to recipient landlord");
        assertThat(tx.getValue().getAvailableBalance()).isEqualByComparingTo("180");
        assertThat(tx.getValue().getAmount()).isEqualTo(20);
        assertThat(tx.getValue().getSavingsAccount()).isSameAs(savingsAccount);
        verifyNoInteractions(primaryAccountDao, primaryTransactionDao);
    }

    @Test
    void toSomeoneElseTransferWithUnknownAccountTypeDoesNothing() {
        transactionService.toSomeoneElseTransfer(recipient("landlord", null), "Checking", "20", primaryAccount, savingsAccount);

        verifyNoInteractions(primaryAccountDao, savingsAccountDao, primaryTransactionDao, savingsTransactionDao);
    }
}
