package com.userfront.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.userfront.domain.security.Authority;
import com.userfront.domain.security.Role;
import com.userfront.domain.security.UserRole;

class DomainModelTest {

    @Test
    void appointmentAccessorsAndToString() {
        User user = new User();
        user.setUsername("appt-user");
        Date date = new Date(0);

        Appointment appointment = new Appointment();
        appointment.setId(7L);
        appointment.setDate(date);
        appointment.setLocation("Downtown");
        appointment.setDescription("Mortgage review");
        appointment.setUser(user);
        appointment.setConfirmed(true);

        assertThat(appointment.getId()).isEqualTo(7L);
        assertThat(appointment.getDate()).isEqualTo(date);
        assertThat(appointment.getLocation()).isEqualTo("Downtown");
        assertThat(appointment.getDescription()).isEqualTo("Mortgage review");
        assertThat(appointment.getUser()).isSameAs(user);
        assertThat(appointment.isConfirmed()).isTrue();
        assertThat(appointment.toString())
                .contains("id=7", "location='Downtown'", "description='Mortgage review'", "username='appt-user'");
    }

    @Test
    void recipientAccessors() {
        User user = new User();
        Recipient recipient = new Recipient();
        recipient.setId(3L);
        recipient.setName("Sample Payee");
        recipient.setEmail("payee@example.com");
        recipient.setPhone("555-0102");
        recipient.setAccountNumber("ACC-0001");
        recipient.setDescription("Rent");
        recipient.setUser(user);

        assertThat(recipient.getId()).isEqualTo(3L);
        assertThat(recipient.getName()).isEqualTo("Sample Payee");
        assertThat(recipient.getEmail()).isEqualTo("payee@example.com");
        assertThat(recipient.getPhone()).isEqualTo("555-0102");
        assertThat(recipient.getAccountNumber()).isEqualTo("ACC-0001");
        assertThat(recipient.getDescription()).isEqualTo("Rent");
        assertThat(recipient.getUser()).isSameAs(user);
    }

    @Test
    void primaryAccountAndTransactionAccessors() {
        PrimaryAccount account = new PrimaryAccount();
        account.setId(1L);
        account.setAccountNumber(11223145);
        account.setAccountBalance(new BigDecimal("10.00"));

        Date date = new Date(0);
        PrimaryTransaction fromConstructor = new PrimaryTransaction(date, "Deposit", "Account", "Finished", 10,
                new BigDecimal("10.00"), account);
        account.setPrimaryTransactionList(Collections.singletonList(fromConstructor));

        assertThat(account.getId()).isEqualTo(1L);
        assertThat(account.getAccountNumber()).isEqualTo(11223145);
        assertThat(account.getAccountBalance()).isEqualByComparingTo("10.00");
        assertThat(account.getPrimaryTransactionList()).containsExactly(fromConstructor);

        assertThat(fromConstructor.getDate()).isEqualTo(date);
        assertThat(fromConstructor.getDescription()).isEqualTo("Deposit");
        assertThat(fromConstructor.getType()).isEqualTo("Account");
        assertThat(fromConstructor.getStatus()).isEqualTo("Finished");
        assertThat(fromConstructor.getAmount()).isEqualTo(10.0);
        assertThat(fromConstructor.getAvailableBalance()).isEqualByComparingTo("10.00");
        assertThat(fromConstructor.getPrimaryAccount()).isSameAs(account);

        PrimaryTransaction tx = new PrimaryTransaction();
        tx.setId(5L);
        tx.setDate(date);
        tx.setDescription("Withdraw");
        tx.setType("Account");
        tx.setStatus("Finished");
        tx.setAmount(2.5);
        tx.setAvailableBalance(new BigDecimal("7.50"));
        tx.setPrimaryAccount(account);

        assertThat(tx.getId()).isEqualTo(5L);
        assertThat(tx.getDate()).isEqualTo(date);
        assertThat(tx.getDescription()).isEqualTo("Withdraw");
        assertThat(tx.getType()).isEqualTo("Account");
        assertThat(tx.getStatus()).isEqualTo("Finished");
        assertThat(tx.getAmount()).isEqualTo(2.5);
        assertThat(tx.getAvailableBalance()).isEqualByComparingTo("7.50");
        assertThat(tx.getPrimaryAccount()).isSameAs(account);
    }

    @Test
    void savingsAccountAndTransactionAccessors() {
        SavingsAccount account = new SavingsAccount();
        account.setId(2L);
        account.setAccountNumber(11223146);
        account.setAccountBalance(new BigDecimal("20.00"));

        Date date = new Date(0);
        SavingsTransaction fromConstructor = new SavingsTransaction(date, "Deposit", "Account", "Finished", 20,
                new BigDecimal("20.00"), account);
        account.setSavingsTransactionList(Collections.singletonList(fromConstructor));

        assertThat(account.getId()).isEqualTo(2L);
        assertThat(account.getAccountNumber()).isEqualTo(11223146);
        assertThat(account.getAccountBalance()).isEqualByComparingTo("20.00");
        assertThat(account.getSavingsTransactionList()).containsExactly(fromConstructor);

        assertThat(fromConstructor.getDate()).isEqualTo(date);
        assertThat(fromConstructor.getDescription()).isEqualTo("Deposit");
        assertThat(fromConstructor.getType()).isEqualTo("Account");
        assertThat(fromConstructor.getStatus()).isEqualTo("Finished");
        assertThat(fromConstructor.getAmount()).isEqualTo(20.0);
        assertThat(fromConstructor.getAvailableBalance()).isEqualByComparingTo("20.00");
        assertThat(fromConstructor.getSavingsAccount()).isSameAs(account);

        SavingsTransaction tx = new SavingsTransaction();
        tx.setId(6L);
        tx.setDate(date);
        tx.setDescription("Transfer");
        tx.setType("Transfer");
        tx.setStatus("Finished");
        tx.setAmount(4.0);
        tx.setAvailableBalance(new BigDecimal("16.00"));
        tx.setSavingsAccount(account);

        assertThat(tx.getId()).isEqualTo(6L);
        assertThat(tx.getDate()).isEqualTo(date);
        assertThat(tx.getDescription()).isEqualTo("Transfer");
        assertThat(tx.getType()).isEqualTo("Transfer");
        assertThat(tx.getStatus()).isEqualTo("Finished");
        assertThat(tx.getAmount()).isEqualTo(4.0);
        assertThat(tx.getAvailableBalance()).isEqualByComparingTo("16.00");
        assertThat(tx.getSavingsAccount()).isSameAs(account);
    }

    @Test
    void userAccessorsAuthoritiesAndToString() {
        Role role = new Role();
        role.setRoleId(1);
        role.setName("ROLE_USER");

        User user = new User();
        user.setUserId(9L);
        user.setUsername("domain-user");
        user.setPassword("not-a-real-hash");
        user.setFirstName("Domain");
        user.setLastName("User");
        user.setEmail("domain.user@example.com");
        user.setPhone("555-0103");
        user.setAppointmentList(Collections.emptyList());
        user.setRecipientList(Collections.emptyList());
        PrimaryAccount primary = new PrimaryAccount();
        SavingsAccount savings = new SavingsAccount();
        user.setPrimaryAccount(primary);
        user.setSavingsAccount(savings);

        Set<UserRole> userRoles = new HashSet<>();
        userRoles.add(new UserRole(user, role));
        user.setUserRoles(userRoles);

        assertThat(user.getUserId()).isEqualTo(9L);
        assertThat(user.getUsername()).isEqualTo("domain-user");
        assertThat(user.getPassword()).isEqualTo("not-a-real-hash");
        assertThat(user.getFirstName()).isEqualTo("Domain");
        assertThat(user.getLastName()).isEqualTo("User");
        assertThat(user.getEmail()).isEqualTo("domain.user@example.com");
        assertThat(user.getPhone()).isEqualTo("555-0103");
        assertThat(user.getAppointmentList()).isEmpty();
        assertThat(user.getRecipientList()).isEmpty();
        assertThat(user.getPrimaryAccount()).isSameAs(primary);
        assertThat(user.getSavingsAccount()).isSameAs(savings);
        assertThat(user.getUserRoles()).isSameAs(userRoles);
        assertThat(user.getAuthorities()).extracting("authority").containsExactly("ROLE_USER");
        assertThat(user.isAccountNonExpired()).isTrue();
        assertThat(user.isAccountNonLocked()).isTrue();
        assertThat(user.isCredentialsNonExpired()).isTrue();
        assertThat(user.isEnabled()).isTrue();
        user.setEnabled(false);
        assertThat(user.isEnabled()).isFalse();
        assertThat(user.toString()).contains("userId=9", "username='domain-user'", "email='domain.user@example.com'");
    }

    @Test
    void securityDomainAccessors() {
        Role role = new Role();
        role.setRoleId(2);
        role.setName("ROLE_ADMIN");
        Set<UserRole> roleUsers = new HashSet<>();
        role.setUserRoles(roleUsers);

        assertThat(role.getRoleId()).isEqualTo(2);
        assertThat(role.getName()).isEqualTo("ROLE_ADMIN");
        assertThat(role.getUserRoles()).isSameAs(roleUsers);

        User user = new User();
        UserRole userRole = new UserRole();
        userRole.setUserRoleId(4L);
        userRole.setUser(user);
        userRole.setRole(role);

        assertThat(userRole.getUserRoleId()).isEqualTo(4L);
        assertThat(userRole.getUser()).isSameAs(user);
        assertThat(userRole.getRole()).isSameAs(role);

        assertThat(new Authority("ROLE_ADMIN").getAuthority()).isEqualTo("ROLE_ADMIN");
    }
}
