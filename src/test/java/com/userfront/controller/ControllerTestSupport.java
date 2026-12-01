package com.userfront.controller;

import java.util.HashSet;
import java.util.Set;

import javax.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import com.userfront.dao.RoleDao;
import com.userfront.domain.User;
import com.userfront.domain.security.Role;
import com.userfront.domain.security.UserRole;
import com.userfront.service.UserService;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

// User.toString() touches a lazy collection, so MockMvc result printing is off
@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Transactional
abstract class ControllerTestSupport {

    protected static final String USERNAME = "controlleruser";

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected UserService userService;

    @Autowired
    protected RoleDao roleDao;

    @Autowired
    protected EntityManager entityManager;

    @BeforeEach
    void seedRoleAndUser() {
        Role role = roleDao.findByName("ROLE_USER");
        if (role == null) {
            role = new Role();
            role.setRoleId(1);
            role.setName("ROLE_USER");
            roleDao.save(role);
        }

        User user = new User();
        user.setUsername(USERNAME);
        user.setPassword("controller-pass");
        user.setFirstName("Test");
        user.setLastName("Customer");
        user.setEmail("controller.user@example.com");
        user.setPhone("555-0101");

        Set<UserRole> userRoles = new HashSet<>();
        userRoles.add(new UserRole(user, role));
        userService.createUser(user, userRoles);
    }

    protected RequestPostProcessor customer() {
        return user(USERNAME).roles("USER");
    }

    // Each test runs in one rolled-back transaction, so lazy collections only reload after a clear
    protected void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    protected User currentUser() {
        flushAndClear();
        return userService.findByUsername(USERNAME);
    }
}
