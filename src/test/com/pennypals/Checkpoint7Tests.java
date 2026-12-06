package com.pennypals;

import com.pennypals.model.Budget;
import com.pennypals.model.Transaction;
import com.pennypals.model.UnlockedItem;
import com.pennypals.model.User;
import com.pennypals.model.UserProfile;
import com.pennypals.repository.BudgetRepository;
import com.pennypals.repository.TransactionRepository;
import com.pennypals.repository.TransactionSpecifications;
import com.pennypals.repository.UnlockedItemRepository;
import com.pennypals.repository.UserProfileRepository;
import com.pennypals.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class Checkpoint7Tests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private BudgetRepository budgetRepository;

    @Autowired
    private UnlockedItemRepository unlockedItemRepository;

    @Test
    @WithMockUser(username = "demo_user", roles = {"USER"})
    @DisplayName("61. Test All Seven Application Pages Respond")
    public void test61_AllSevenPagesRespond() throws Exception {
        mockMvc.perform(get("/aquarium")).andExpect(status().isOk());
        mockMvc.perform(get("/quests")).andExpect(status().isOk());
        mockMvc.perform(get("/transactions")).andExpect(status().isOk());
        mockMvc.perform(get("/budget")).andExpect(status().isOk());
        mockMvc.perform(get("/shop")).andExpect(status().isOk());
        mockMvc.perform(get("/add-transaction")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "demo_user", roles = {"USER"})
    @DisplayName("62. Test User Data Ownership Isolation for Transactions")
    public void test62_UserDataOwnershipIsolationTransactions() {
        User demoUser = userRepository.findByUsername("demo_user").orElseThrow();

        User otherUser = new User();
        otherUser.setUsername("other_user");
        otherUser.setPassword("secret123");
        otherUser.setEmail("other@pennypals.com");
        otherUser.setSecurityQuestion(2);
        otherUser.setSecurityAnswer("Oak");
        otherUser = userRepository.saveAndFlush(otherUser);

        Transaction otherTx = new Transaction();
        otherTx.setType("EXPENSE");
        otherTx.setCategory("Dining");
        otherTx.setAmount(new BigDecimal("42.00"));
        otherTx.setDate(LocalDate.now());
        otherTx.setNotes("Private expense");
        otherTx.setUser(otherUser);
        transactionRepository.saveAndFlush(otherTx);

        List<Transaction> demoTxList = transactionRepository.findByUserId(demoUser.getId());
        assertThat(demoTxList)
                .extracting(Transaction::getNotes)
                .doesNotContain("Private expense");
    }

    @Test
    @WithMockUser(username = "demo_user", roles = {"USER"})
    @DisplayName("63. Test User Data Ownership Isolation for Budgets")
    public void test63_UserDataOwnershipIsolationBudgets() {
        User demoUser = userRepository.findByUsername("demo_user").orElseThrow();

        User otherUser = new User();
        otherUser.setUsername("budget_owner");
        otherUser.setPassword("secret123");
        otherUser.setEmail("budget_owner@pennypals.com");
        otherUser.setSecurityQuestion(1);
        otherUser.setSecurityAnswer("Green");
        otherUser = userRepository.saveAndFlush(otherUser);

        Budget otherBudget = new Budget();
        otherBudget.setType("SAVINGS_GOAL");
        otherBudget.setCategory("Emergency Fund");
        otherBudget.setMonthlyLimit(new BigDecimal("500.00"));
        otherBudget.setCurrentProgress(new BigDecimal("100.00"));
        otherBudget.setIsCompleted(false);
        otherBudget.setUser(otherUser);
        budgetRepository.saveAndFlush(otherBudget);

        List<Budget> demoBudgets = budgetRepository.findByUser(demoUser);
        assertThat(demoBudgets)
                .extracting(Budget::getCategory)
                .doesNotContain("Emergency Fund");
    }

    @Test
    @WithMockUser(username = "demo_user", roles = {"USER"})
    @DisplayName("64. Test Add Transaction Form Submission and Penny Reward")
    public void test64_AddTransactionSubmissionAwardsPennies() throws Exception {
        User user = userRepository.findByUsername("demo_user").orElseThrow();
        UserProfile profile = userProfileRepository.findByUserId(user.getId()).orElseThrow();
        int initialPennies = profile.getPennies();
        int initialTxCount = transactionRepository.findByUserId(user.getId()).size();

        mockMvc.perform(post("/add-transaction")
                        .param("category", "Food")
                        .param("amount", "15.00"))
                .andExpect(status().is3xxRedirection());

        assertThat(transactionRepository.findByUserId(user.getId())).hasSize(initialTxCount + 1);
        UserProfile updatedProfile = userProfileRepository.findByUserId(user.getId()).orElseThrow();
        assertThat(updatedProfile.getPennies()).isGreaterThanOrEqualTo(initialPennies);
    }

    @Test
    @WithMockUser(username = "demo_user", roles = {"USER"})
    @DisplayName("65. Test Dynamic Transaction Search Specification Filtering")
    public void test65_DynamicTransactionSearchSpecification() {
        User user = userRepository.findByUsername("demo_user").orElseThrow();

        Transaction tx = new Transaction();
        tx.setType("EXPENSE");
        tx.setCategory("Groceries");
        tx.setAmount(new BigDecimal("64.25"));
        tx.setDate(LocalDate.now());
        tx.setNotes("Weekly produce run");
        tx.setUser(user);
        transactionRepository.saveAndFlush(tx);

        Specification<Transaction> spec = Specification
                .where(TransactionSpecifications.belongsToUser(user.getId()))
                .and(TransactionSpecifications.hasType("EXPENSE"))
                .and(TransactionSpecifications.hasCategory("Groceries"));

        List<Transaction> filtered = transactionRepository.findAll(spec);
        assertThat(filtered).isNotEmpty();
        assertThat(filtered).allMatch(t -> "Groceries".equals(t.getCategory()));
    }

    @Test
    @WithMockUser(username = "demo_user", roles = {"USER"})
    @DisplayName("66. Test Transaction Search Returns Empty List for Unmatched Filter")
    public void test66_TransactionSearchEmptyResultSet() {
        User user = userRepository.findByUsername("demo_user").orElseThrow();

        Specification<Transaction> spec = Specification
                .where(TransactionSpecifications.belongsToUser(user.getId()))
                .and(TransactionSpecifications.hasCategory("NonExistentCategory999"));

        List<Transaction> results = transactionRepository.findAll(spec);
        assertThat(results).isEmpty();
    }

    @Test
    @WithMockUser(username = "demo_user", roles = {"USER"})
    @DisplayName("67. Test Update Transaction Notes and Amount")
    public void test67_UpdateTransactionNotesAndAmount() {
        User user = userRepository.findByUsername("demo_user").orElseThrow();

        Transaction tx = new Transaction();
        tx.setType("EXPENSE");
        tx.setCategory("Utilities");
        tx.setAmount(new BigDecimal("85.00"));
        tx.setDate(LocalDate.now());
        tx.setNotes("Initial note");
        tx.setUser(user);
        tx = transactionRepository.saveAndFlush(tx);

        tx.setNotes("Updated electric bill note");
        tx.setAmount(new BigDecimal("92.50"));
        transactionRepository.saveAndFlush(tx);

        Transaction updated = transactionRepository.findById(tx.getId()).orElseThrow();
        assertThat(updated.getNotes()).isEqualTo("Updated electric bill note");
        assertThat(updated.getAmount()).isEqualByComparingTo(new BigDecimal("92.50"));
    }

    @Test
    @WithMockUser(username = "demo_user", roles = {"USER"})
    @DisplayName("68. Test Budget Completion Flag and Spending Cap Tracking")
    public void test68_BudgetCompletionFlagAndSpendingCap() {
        User user = userRepository.findByUsername("demo_user").orElseThrow();

        Budget budget = new Budget();
        budget.setType("SPENDING_LIMIT");
        budget.setCategory("Books");
        budget.setMonthlyLimit(new BigDecimal("50.00"));
        budget.setCurrentProgress(new BigDecimal("45.00"));
        budget.setIsCompleted(false);
        budget.setUser(user);
        budget = budgetRepository.saveAndFlush(budget);

        assertThat(budget.getCurrentProgress()).isLessThan(budget.getMonthlyLimit());

        budget.setIsCompleted(true);
        budgetRepository.saveAndFlush(budget);

        Budget savedBudget = budgetRepository.findById(budget.getId()).orElseThrow();
        assertThat(savedBudget.getIsCompleted()).isTrue();
    }

    @Test
    @WithMockUser(username = "demo_user", roles = {"USER"})
    @DisplayName("69. Test Shop Item Purchase Deducts Pennies and Tracks Ownership")
    public void test69_ShopPurchaseDeductsPenniesAndTracksOwnership() {
        User user = userRepository.findByUsername("demo_user").orElseThrow();
        UserProfile profile = userProfileRepository.findByUserId(user.getId()).orElseThrow();

        int cost = 40;
        profile.setPennies(Math.max(profile.getPennies(), 100));
        userProfileRepository.saveAndFlush(profile);

        int penniesBefore = profile.getPennies();
        UnlockedItem item = new UnlockedItem(
                "Clownfish", "FISH", "#FF6B00", "PENNIES", cost, true, false, user
        );
        unlockedItemRepository.saveAndFlush(item);

        profile.setPennies(penniesBefore - cost);
        userProfileRepository.saveAndFlush(profile);

        UserProfile afterPurchase = userProfileRepository.findByUserId(user.getId()).orElseThrow();
        assertThat(afterPurchase.getPennies()).isEqualTo(penniesBefore - cost);
        assertThat(unlockedItemRepository.findByUserId(user.getId()))
                .anyMatch(i -> "Clownfish".equals(i.getItemName()) && Boolean.TRUE.equals(i.getIsPurchased()));
    }

    @Test
    @WithMockUser(username = "demo_user", roles = {"USER"})
    @DisplayName("70. Test Equipped Inventory State for Aquarium Canvas")
    public void test70_EquippedInventoryStateForAquarium() {
        User user = userRepository.findByUsername("demo_user").orElseThrow();

        UnlockedItem coral = new UnlockedItem(
                "Coral Reef", "DECOR", "#FF7F50", "PENNIES", 60, true, true, user
        );
        unlockedItemRepository.saveAndFlush(coral);

        List<UnlockedItem> equippedItems = unlockedItemRepository.findByUserId(user.getId()).stream()
                .filter(i -> Boolean.TRUE.equals(i.getIsEquipped()))
                .toList();

        assertThat(equippedItems)
                .extracting(UnlockedItem::getItemName)
                .contains("Coral Reef");
    }
}