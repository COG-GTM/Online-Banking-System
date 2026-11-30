package com.userfront.service;

import java.util.List;

import com.userfront.dto.TransactionFilter;
import com.userfront.dto.TransactionRecord;

public interface TransactionHistoryService {

    List<TransactionRecord> findAll(String username);

    List<TransactionRecord> filter(List<TransactionRecord> transactions, TransactionFilter filter);

    List<String> types(List<TransactionRecord> transactions);

    String toCsv(List<TransactionRecord> transactions);
}
