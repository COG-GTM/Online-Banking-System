package com.userfront.service.UserServiceImpl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import com.userfront.dao.UserDao;
import com.userfront.domain.User;

@ExtendWith(MockitoExtension.class)
class UserSecurityServiceTest {

    @Mock
    private UserDao userDao;

    @InjectMocks
    private UserSecurityService userSecurityService;

    @Test
    void loadUserByUsernameReturnsUser() {
        User user = new User();
        user.setUsername("alice");
        when(userDao.findByUsername("alice")).thenReturn(user);

        assertThat(userSecurityService.loadUserByUsername("alice")).isSameAs(user);
    }

    @Test
    void loadUserByUsernameThrowsWhenMissing() {
        assertThatThrownBy(() -> userSecurityService.loadUserByUsername("ghost"))
                .isInstanceOf(UsernameNotFoundException.class)
                .hasMessageContaining("ghost");
    }
}
