package com.userfront.service.UserServiceImpl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.userfront.dao.RoleDao;
import com.userfront.dao.UserDao;
import com.userfront.domain.PrimaryAccount;
import com.userfront.domain.SavingsAccount;
import com.userfront.domain.User;
import com.userfront.domain.security.Role;
import com.userfront.domain.security.UserRole;
import com.userfront.service.AccountService;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserDao userDao;

    @Mock
    private RoleDao roleDao;

    @Mock
    private BCryptPasswordEncoder passwordEncoder;

    @Mock
    private AccountService accountService;

    @InjectMocks
    private UserServiceImpl userService;

    private static User user(String username) {
        User user = new User();
        user.setUsername(username);
        user.setEmail(username + "@example.com");
        user.setPassword("plain");
        return user;
    }

    @Test
    void saveDelegatesToDao() {
        User user = user("alice");

        userService.save(user);

        verify(userDao).save(user);
    }

    @Test
    void findByUsernameAndEmailDelegateToDao() {
        User user = user("alice");
        when(userDao.findByUsername("alice")).thenReturn(user);
        when(userDao.findByEmail("alice@example.com")).thenReturn(user);

        assertThat(userService.findByUsername("alice")).isSameAs(user);
        assertThat(userService.findByEmail("alice@example.com")).isSameAs(user);
    }

    @Test
    void createUserEncodesPasswordSavesRolesAndCreatesAccounts() {
        User user = user("alice");
        Role role = new Role();
        role.setName("ROLE_USER");
        Set<UserRole> roles = new HashSet<>(Collections.singleton(new UserRole(user, role)));
        PrimaryAccount primary = new PrimaryAccount();
        SavingsAccount savings = new SavingsAccount();
        when(userDao.findByUsername("alice")).thenReturn(null);
        when(passwordEncoder.encode("plain")).thenReturn("hashed");
        when(accountService.createPrimaryAccount()).thenReturn(primary);
        when(accountService.createSavingsAccount()).thenReturn(savings);
        when(userDao.save(user)).thenReturn(user);

        User created = userService.createUser(user, roles);

        assertThat(created).isSameAs(user);
        assertThat(user.getPassword()).isEqualTo("hashed");
        assertThat(user.getUserRoles()).containsExactlyElementsOf(roles);
        assertThat(user.getPrimaryAccount()).isSameAs(primary);
        assertThat(user.getSavingsAccount()).isSameAs(savings);
        verify(roleDao).save(role);
    }

    @Test
    void createUserReturnsExistingUserWithoutSaving() {
        User existing = user("alice");
        User incoming = user("alice");
        when(userDao.findByUsername("alice")).thenReturn(existing);

        User result = userService.createUser(incoming, new HashSet<>());

        assertThat(result).isSameAs(existing);
        verify(userDao, never()).save(any());
        verifyNoInteractions(passwordEncoder, roleDao, accountService);
    }

    @Test
    void checkUsernameExists() {
        when(userDao.findByUsername("alice")).thenReturn(user("alice"));

        assertThat(userService.checkUsernameExists("alice")).isTrue();
        assertThat(userService.checkUsernameExists("bob")).isFalse();
    }

    @Test
    void checkEmailExists() {
        when(userDao.findByEmail("alice@example.com")).thenReturn(user("alice"));

        assertThat(userService.checkEmailExists("alice@example.com")).isTrue();
        assertThat(userService.checkEmailExists("bob@example.com")).isFalse();
    }

    @Test
    void checkUserExistsIsTrueWhenUsernameTaken() {
        when(userDao.findByUsername("alice")).thenReturn(user("alice"));

        assertThat(userService.checkUserExists("alice", "new@example.com")).isTrue();
    }

    // checkUserExists passes the username, not the email, to checkEmailExists
    @Test
    void checkUserExistsCurrentlyLooksUpEmailByUsername() {
        assertThat(userService.checkUserExists("bob", "taken@example.com")).isFalse();

        verify(userDao).findByEmail("bob");
        verify(userDao, never()).findByEmail("taken@example.com");
    }

    @Test
    void saveUserReturnsPersistedUser() {
        User user = user("alice");
        when(userDao.save(user)).thenReturn(user);

        assertThat(userService.saveUser(user)).isSameAs(user);
    }

    @Test
    void findUserListDelegatesToDao() {
        List<User> users = Collections.singletonList(user("alice"));
        when(userDao.findAll()).thenReturn(users);

        assertThat(userService.findUserList()).isSameAs(users);
    }

    @Test
    void enableUserSetsEnabledAndSaves() {
        User user = user("alice");
        user.setEnabled(false);
        when(userDao.findByUsername("alice")).thenReturn(user);

        userService.enableUser("alice");

        assertThat(user.isEnabled()).isTrue();
        verify(userDao).save(user);
    }

    @Test
    void disableUserClearsEnabledAndSaves() {
        User user = user("alice");
        when(userDao.findByUsername("alice")).thenReturn(user);

        userService.disableUser("alice");

        assertThat(user.isEnabled()).isFalse();
        verify(userDao).save(user);
    }
}
