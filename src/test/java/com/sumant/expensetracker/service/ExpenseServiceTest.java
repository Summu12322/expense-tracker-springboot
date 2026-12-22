package com.sumant.expensetracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.sumant.expensetracker.dto.BudgetStatusResponse;
import com.sumant.expensetracker.dto.ExpenseRequest;
import com.sumant.expensetracker.dto.ExpenseResponse;
import com.sumant.expensetracker.entity.Expense;
import com.sumant.expensetracker.entity.User;
import com.sumant.expensetracker.exception.ResourceNotFoundException;
import com.sumant.expensetracker.repository.ExpenseRepository;
import com.sumant.expensetracker.repository.UserRepository;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ExpenseServiceTest {

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ExpenseService service;

    private static final Integer OWNER_ID = 3;
    private static final Integer OTHER_USER_ID = 1;

    // ---------- helpers ----------

    private Expense expense(Integer id, String title, String amount, String category, LocalDate date) {
        Expense e = new Expense();
        e.setId(id);
        e.setTitle(title);
        e.setAmount(new BigDecimal(amount));
        e.setCategory(category);
        e.setExpenseDate(date);
        return e;
    }

    private User user(Integer id, String username) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        return u;
    }

    // ---------- add ----------

    @Test
    @DisplayName("addExpense saves the expense and links it to the user")
    void addExpense_savesAndLinksUser() {
        User owner = user(OWNER_ID, "testuser2");
        when(userRepository.findById(OWNER_ID)).thenReturn(Optional.of(owner));
        when(expenseRepository.save(any(Expense.class))).thenAnswer(inv -> {
            Expense saved = inv.getArgument(0);
            saved.setId(10);
            return saved;
        });

        ExpenseRequest req = new ExpenseRequest("Lunch", new BigDecimal("250.50"), "Food",
                LocalDate.of(2026, 12, 21));

        ExpenseResponse res = service.addExpense(req, OWNER_ID);

        assertThat(res.id()).isEqualTo(10);
        assertThat(res.title()).isEqualTo("Lunch");
        assertThat(res.amount()).isEqualByComparingTo("250.50");

        ArgumentCaptor<Expense> captor = ArgumentCaptor.forClass(Expense.class);
        verify(expenseRepository).save(captor.capture());
        assertThat(captor.getValue().getUser()).isSameAs(owner);
    }

    @Test
    @DisplayName("addExpense throws when the user does not exist and saves nothing")
    void addExpense_unknownUser_throws() {
        when(userRepository.findById(99)).thenReturn(Optional.empty());

        ExpenseRequest req = new ExpenseRequest("Lunch", new BigDecimal("250.50"), "Food",
                LocalDate.of(2026, 12, 21));

        assertThatThrownBy(() -> service.addExpense(req, 99))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("User not found");
        verify(expenseRepository, never()).save(any());
    }

    // ---------- read ----------

    @Test
    @DisplayName("viewExpenses returns the user's expenses in repository order")
    void viewExpenses_returnsMappedList() {
        when(expenseRepository.findByUserIdOrderByExpenseDateDesc(OWNER_ID)).thenReturn(List.of(
                expense(5, "Lunch", "250.50", "Food", LocalDate.of(2026, 12, 21)),
                expense(4, "Cab", "180.00", "Travel", LocalDate.of(2026, 12, 20))));

        List<ExpenseResponse> result = service.viewExpenses(OWNER_ID);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).title()).isEqualTo("Lunch");
        assertThat(result.get(1).title()).isEqualTo("Cab");
    }

    @Test
    @DisplayName("getExpense returns the expense when the user owns it")
    void getExpense_owned_returnsExpense() {
        when(expenseRepository.findByIdAndUserId(4, OWNER_ID)).thenReturn(
                Optional.of(expense(4, "Groceries", "400.00", "Food", LocalDate.of(2026, 12, 19))));

        ExpenseResponse res = service.getExpense(4, OWNER_ID);

        assertThat(res.id()).isEqualTo(4);
        assertThat(res.title()).isEqualTo("Groceries");
    }

    // ---------- cross-user isolation ----------

    @Test
    @DisplayName("getExpense hides another user's expense behind a not-found error")
    void getExpense_otherUsersExpense_throwsNotFound() {
        // Expense 1 belongs to user 1, so the lookup scoped to user 3 finds nothing.
        when(expenseRepository.findByIdAndUserId(1, OWNER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getExpense(1, OWNER_ID))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Expense not found");
    }

    @Test
    @DisplayName("updateExpense cannot modify another user's expense")
    void updateExpense_otherUsersExpense_throwsNotFound() {
        when(expenseRepository.findByIdAndUserId(1, OWNER_ID)).thenReturn(Optional.empty());

        ExpenseRequest req = new ExpenseRequest("Hacked", new BigDecimal("1.00"), "X",
                LocalDate.of(2026, 12, 21));

        assertThatThrownBy(() -> service.updateExpense(1, req, OWNER_ID))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(expenseRepository, never()).save(any());
    }

    @Test
    @DisplayName("deleteExpense cannot delete another user's expense")
    void deleteExpense_otherUsersExpense_throwsNotFound() {
        when(expenseRepository.findByIdAndUserId(1, OWNER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteExpense(1, OWNER_ID))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(expenseRepository, never()).delete(any(Expense.class));
    }

    // ---------- update / delete (owner) ----------

    @Test
    @DisplayName("updateExpense changes the fields of an owned expense")
    void updateExpense_owned_updatesFields() {
        Expense existing = expense(4, "Groceries", "400.00", "Food", LocalDate.of(2026, 12, 19));
        when(expenseRepository.findByIdAndUserId(4, OWNER_ID)).thenReturn(Optional.of(existing));

        ExpenseRequest req = new ExpenseRequest("Groceries+", new BigDecimal("450.50"), "Home",
                LocalDate.of(2026, 12, 20));

        ExpenseResponse res = service.updateExpense(4, req, OWNER_ID);

        assertThat(res.title()).isEqualTo("Groceries+");
        assertThat(res.amount()).isEqualByComparingTo("450.50");
        assertThat(existing.getCategory()).isEqualTo("Home");
        assertThat(existing.getExpenseDate()).isEqualTo(LocalDate.of(2026, 12, 20));
    }

    @Test
    @DisplayName("deleteExpense removes an owned expense")
    void deleteExpense_owned_deletes() {
        Expense existing = expense(4, "Groceries", "400.00", "Food", LocalDate.of(2026, 12, 19));
        when(expenseRepository.findByIdAndUserId(4, OWNER_ID)).thenReturn(Optional.of(existing));

        service.deleteExpense(4, OWNER_ID);

        verify(expenseRepository).delete(existing);
    }

    // ---------- search ----------

    @Test
    @DisplayName("searchExpense rejects a blank keyword")
    void searchExpense_blank_throws() {
        assertThatThrownBy(() -> service.searchExpense("   ", OWNER_ID))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Search cannot be empty");
        verifyNoInteractions(expenseRepository);
    }

    @Test
    @DisplayName("searchExpense trims the keyword before searching")
    void searchExpense_trimsKeyword() {
        when(expenseRepository.search(OWNER_ID, "food")).thenReturn(List.of(
                expense(5, "Lunch", "250.50", "Food", LocalDate.of(2026, 12, 21))));

        List<ExpenseResponse> result = service.searchExpense("  food ", OWNER_ID);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).title()).isEqualTo("Lunch");
    }

    // ---------- budget ----------

    @Test
    @DisplayName("budgetStatus computes remaining and percentage when under budget")
    void budgetStatus_underBudget() {
        when(expenseRepository.getTotalSpending(OWNER_ID)).thenReturn(new BigDecimal("830.50"));

        BudgetStatusResponse res = service.budgetStatus(new BigDecimal("1000"), OWNER_ID);

        assertThat(res.spent()).isEqualByComparingTo("830.50");
        assertThat(res.remaining()).isEqualByComparingTo("169.50");
        assertThat(res.percentageUsed()).isCloseTo(83.05, within(0.001));
        assertThat(res.exceeded()).isFalse();
    }

    @Test
    @DisplayName("budgetStatus flags the budget as exceeded when spending is higher")
    void budgetStatus_overBudget() {
        when(expenseRepository.getTotalSpending(OWNER_ID)).thenReturn(new BigDecimal("1200.00"));

        BudgetStatusResponse res = service.budgetStatus(new BigDecimal("1000"), OWNER_ID);

        assertThat(res.exceeded()).isTrue();
        assertThat(res.remaining()).isEqualByComparingTo("-200.00");
    }

    @Test
    @DisplayName("budgetStatus rejects a zero budget")
    void budgetStatus_zeroBudget_throws() {
        assertThatThrownBy(() -> service.budgetStatus(BigDecimal.ZERO, OWNER_ID))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Budget must be greater than zero");
        verifyNoInteractions(expenseRepository);
    }

    // ---------- monthly report ----------

    @Test
    @DisplayName("monthlyReport queries the first to last day of the month")
    void monthlyReport_usesFullMonthRange() {
        when(expenseRepository.findByUserIdAndExpenseDateBetweenOrderByExpenseDateAsc(
                OWNER_ID, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(List.of(expense(5, "Lunch", "250.50", "Food", LocalDate.of(2026, 12, 21))));

        List<ExpenseResponse> result = service.monthlyReport(2026, 12, OWNER_ID);

        assertThat(result).hasSize(1);
    }

    @Test
    @DisplayName("monthlyReport rejects an invalid month")
    void monthlyReport_invalidMonth_throws() {
        assertThatThrownBy(() -> service.monthlyReport(2026, 13, OWNER_ID))
                .isInstanceOf(DateTimeException.class);
        verifyNoInteractions(expenseRepository);
    }

    // ---------- CSV export ----------

    @Test
    @DisplayName("exportCsv writes a header, quoted fields and a total row")
    void exportCsv_containsHeaderRowsAndTotal() {
        when(expenseRepository.findByUserIdOrderByExpenseDateDesc(OWNER_ID)).thenReturn(List.of(
                expense(5, "Lunch", "250.50", "Food", LocalDate.of(2026, 12, 21)),
                expense(4, "Groceries", "400.00", "Food", LocalDate.of(2026, 12, 19))));

        String csv = service.exportCsv(OWNER_ID);

        assertThat(csv).startsWith("ID,Title,Amount,Category,Date\n");
        assertThat(csv).contains("5,\"Lunch\",250.50,\"Food\",2026-12-21");
        assertThat(csv).contains("TOTAL,,650.50");
    }

    @Test
    @DisplayName("exportCsv escapes double quotes inside titles")
    void exportCsv_escapesQuotes() {
        when(expenseRepository.findByUserIdOrderByExpenseDateDesc(OWNER_ID)).thenReturn(List.of(
                expense(6, "Say \"hi\"", "10.00", null, LocalDate.of(2026, 12, 21))));

        String csv = service.exportCsv(OWNER_ID);

        assertThat(csv).contains("\"Say \"\"hi\"\"\"");
        assertThat(csv).contains(",\"\",");
    }
}
