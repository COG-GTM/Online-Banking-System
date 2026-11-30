package com.userfront.service.UserServiceImpl;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.userfront.domain.PrimaryAccount;
import com.userfront.domain.SavingsAccount;
import com.userfront.domain.User;
import com.userfront.dto.TransactionFilter;
import com.userfront.dto.TransactionRecord;
import com.userfront.service.TransactionHistoryService;
import com.userfront.service.UserService;

@Service
public class TransactionHistoryServiceImpl implements TransactionHistoryService {

    private static final String CSV_HEADER = "Date,Account,Description,Type,Status,Amount,Available Balance";

    @Autowired
    private UserService userService;

    @Override
    public List<TransactionRecord> findAll(String username) {
        User user = userService.findByUsername(username);
        List<TransactionRecord> records = new ArrayList<>();
        PrimaryAccount primaryAccount = user.getPrimaryAccount();
        if (primaryAccount != null && primaryAccount.getPrimaryTransactionList() != null) {
            primaryAccount.getPrimaryTransactionList().forEach(t -> records.add(TransactionRecord.of(t)));
        }
        SavingsAccount savingsAccount = user.getSavingsAccount();
        if (savingsAccount != null && savingsAccount.getSavingsTransactionList() != null) {
            savingsAccount.getSavingsTransactionList().forEach(t -> records.add(TransactionRecord.of(t)));
        }
        records.sort(newestFirst());
        return records;
    }

    @Override
    public List<TransactionRecord> filter(List<TransactionRecord> transactions, TransactionFilter filter) {
        return transactions.stream()
                .filter(t -> TransactionFilter.isAll(filter.getAccount()) || filter.getAccount().trim().equalsIgnoreCase(t.getAccount()))
                .filter(t -> TransactionFilter.isAll(filter.getType()) || filter.getType().trim().equalsIgnoreCase(t.getType()))
                .filter(t -> filter.getFrom() == null || (t.getDate() != null && !toLocalDate(t.getDate()).isBefore(filter.getFrom())))
                .filter(t -> filter.getTo() == null || (t.getDate() != null && !toLocalDate(t.getDate()).isAfter(filter.getTo())))
                .filter(t -> filter.getMinAmount() == null || t.getAmount().compareTo(filter.getMinAmount()) >= 0)
                .filter(t -> filter.getMaxAmount() == null || t.getAmount().compareTo(filter.getMaxAmount()) <= 0)
                .filter(t -> !filter.hasKeyword() || containsIgnoreCase(t.getDescription(), filter.getKeyword().trim()))
                .collect(Collectors.toList());
    }

    @Override
    public List<String> types(List<TransactionRecord> transactions) {
        return transactions.stream()
                .map(TransactionRecord::getType)
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .collect(Collectors.toList());
    }

    @Override
    public String toCsv(List<TransactionRecord> transactions) {
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
        StringBuilder csv = new StringBuilder(CSV_HEADER).append("\r\n");
        for (TransactionRecord t : transactions) {
            csv.append(t.getDate() == null ? "" : dateFormat.format(t.getDate())).append(',')
                    .append(text(t.getAccount())).append(',')
                    .append(text(t.getDescription())).append(',')
                    .append(text(t.getType())).append(',')
                    .append(text(t.getStatus())).append(',')
                    .append(number(t.getAmount())).append(',')
                    .append(number(t.getAvailableBalance()))
                    .append("\r\n");
        }
        return csv.toString();
    }

    private static Comparator<TransactionRecord> newestFirst() {
        return Comparator.comparing(TransactionRecord::getDate, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(TransactionRecord::getId, Comparator.nullsLast(Comparator.reverseOrder()));
    }

    private static LocalDate toLocalDate(Date date) {
        return new Date(date.getTime()).toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    private static boolean containsIgnoreCase(String value, String keyword) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(keyword.toLowerCase(Locale.ROOT));
    }

    private static String number(BigDecimal value) {
        return value == null ? "" : value.setScale(2, BigDecimal.ROUND_HALF_UP).toPlainString();
    }

    // Quotes CSV cells and neutralises spreadsheet formula injection
    private static String text(String value) {
        if (value == null) {
            return "";
        }
        String cell = value;
        if (!cell.isEmpty() && "=+-@\t\r".indexOf(cell.charAt(0)) >= 0) {
            cell = "'" + cell;
        }
        if (cell.contains(",") || cell.contains(";") || cell.contains("\"") || cell.contains("\n") || cell.contains("\r") || !cell.equals(value)) {
            cell = "\"" + cell.replace("\"", "\"\"") + "\"";
        }
        return cell;
    }
}
