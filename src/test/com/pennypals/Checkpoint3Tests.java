package com.pennypals;

import com.pennypals.dto.UserRegistrationDto;
import com.pennypals.model.Transaction;
import com.pennypals.model.User;
import com.pennypals.model.UserProfile;
import com.pennypals.repository.TransactionRepository;
import com.pennypals.repository.UserProfileRepository;
import com.pennypals.repository.UserRepository;
import com.pennypals.service.TransactionService;
import com.pennypals.service.UserService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class Checkpoint3Tests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserService userService;

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AuthenticationManager authenticationManager;

    private User registerHelper(String username, String email) {
        UserRegistrationDto dto = new UserRegistrationDto();
        dto.setUsername(username);
        dto.setPassword("password123");
        dto.setEmail(email);
        dto.setSecurityQuestion(1);
        dto.setSecurityAnswer("answer");
        return userService.registerUser(dto);
    }

    @Test
    @DisplayName("21. Test User Registration and Password Hashing")
    public void test21_UserRegistrationAndHashing() {
        UserRegistrationDto dto = new UserRegistrationDto();
        dto.setUsername("secureuser");
        dto.setPassword("rawPassword123");
        dto.setEmail("secure@test.com");
        dto.setSecurityQuestion(1);
        dto.setSecurityAnswer("fluffy");

        User savedUser = userService.registerUser(dto);

        assertNotNull(savedUser.getId());
        assertNotEquals("rawPassword123", savedUser.getPassword(), "Password must be hashed.");
        assertTrue(passwordEncoder.matches("rawPassword123", savedUser.getPassword()));

        UserProfile profile = userProfileRepository.findByUserId(savedUser.getId()).orElseThrow();
        assertEquals(100, profile.getPennies(), "New users must start with 100 pennies.");
    }

    @Test
    @DisplayName("22. Test Duplicate Registration Rejection")
    public void test22_DuplicateRegistrationRejection() {
        registerHelper("existinguser", "unique@test.com");

        UserRegistrationDto duplicateDto = new UserRegistrationDto();
        duplicateDto.setUsername("existinguser");
        duplicateDto.setPassword("password123");
        duplicateDto.setEmail("another@test.com");
        duplicateDto.setSecurityQuestion(1);
        duplicateDto.setSecurityAnswer("ans");

        assertThrows(IllegalArgumentException.class, () -> userService.registerUser(duplicateDto),
                "Service should reject duplicate usernames.");
    }

    @Test
    @DisplayName("23. Test User Authentication Flow")
    public void test23_UserAuthenticationFlow() {
        registerHelper("authuser", "auth@test.com");

        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken("authuser", "password123")
        );

        assertTrue(auth.isAuthenticated(), "Authentication token must be marked as authenticated.");
        assertEquals("authuser", auth.getName());
    }

    @Test
    @DisplayName("24. Test Unauthenticated Access Control")
    public void test24_UnauthenticatedAccessControl() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/aquarium"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    @DisplayName("25. Test Currency Reward Calculation on Transaction")
    public void test25_CurrencyRewardCalculation() {
        User user = registerHelper("rewarduser", "reward@test.com");
        UserProfile profile = userProfileRepository.findByUserId(user.getId()).orElseThrow();
        int initialPennies = profile.getPennies();

        Transaction tx = new Transaction();
        tx.setType("INCOME");
        tx.setCategory("Salary");
        tx.setAmount(new BigDecimal("500.00"));
        tx.setDate(LocalDate.now());

        transactionService.addTransaction(user, tx);

        UserProfile updatedProfile = userProfileRepository.findByUserId(user.getId()).orElseThrow();
        assertEquals(initialPennies + 10, updatedProfile.getPennies(), "Reward engine should award 10 pennies per transaction.");
    }

    @Test
    @DisplayName("26. Test User Ownership Isolation on Transactions")
    public void test26_UserOwnershipIsolation() {
        User user1 = registerHelper("user1", "user1@test.com");
        User user2 = registerHelper("user2", "user2@test.com");

        Transaction tx1 = new Transaction();
        tx1.setType("EXPENSE");
        tx1.setCategory("Food");
        tx1.setAmount(new BigDecimal("10.00"));
        tx1.setDate(LocalDate.now());
        transactionService.addTransaction(user1, tx1);

        Transaction found = transactionRepository.findById(tx1.getId()).orElseThrow();
        assertEquals(user1.getId(), found.getUser().getId(), "Transaction must be linked to user1.");
        assertNotEquals(user2.getId(), found.getUser().getId(), "Transactions must remain isolated between users.");
    }

    @Test
    @WithMockUser(username = "testuser", roles = {"USER"})
    @DisplayName("27. Test Security Permissions Access")
    public void test27_SecurityPermissionsAccess() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/aquarium"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "valuser", roles = {"USER"})
    @DisplayName("28. Test Form Validation Enforcement on Empty Amount")
    public void test28_FormValidationEnforcement() throws Exception {
        registerHelper("valuser", "val@test.com");

        mockMvc.perform(post("/add-transaction")
                        .with(csrf())
                        .param("type", "EXPENSE")
                        .param("category", "Food")
                        .param("amount", "")
                        .param("date", LocalDate.now().toString()))
                .andExpect(status().isOk())
                .andExpect(model().hasErrors());
    }

    @Test
    @WithMockUser(username = "formatuser", roles = {"USER"})
    @DisplayName("29. Test Invalid Amount Formatting Rejection")
    public void test29_InvalidAmountFormattingRejection() throws Exception {
        registerHelper("formatuser", "format@test.com");

        mockMvc.perform(post("/add-transaction")
                        .with(csrf())
                        .param("type", "INCOME")
                        .param("category", "Gift")
                        .param("amount", "not-a-number")
                        .param("date", LocalDate.now().toString()))
                .andExpect(status().isOk())
                .andExpect(model().hasErrors());
    }

    @Test
    @DisplayName("30. Test Password Reset Verification Flow")
    public void test30_PasswordResetVerificationFlow() {
        UserRegistrationDto dto = new UserRegistrationDto();
        dto.setUsername("resetuser");
        dto.setPassword("oldPassword123");
        dto.setEmail("reset@test.com");
        dto.setSecurityQuestion(1);
        dto.setSecurityAnswer("rover");
        userService.registerUser(dto);

        assertDoesNotThrow(() -> userService.resetPassword("reset@test.com", "ROVER", "newPassword456"));

        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken("resetuser", "newPassword456")
        );
        assertTrue(auth.isAuthenticated());
    }
}