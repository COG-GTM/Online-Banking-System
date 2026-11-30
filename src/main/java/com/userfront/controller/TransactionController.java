package com.userfront.controller;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;

import com.userfront.dto.TransactionFilter;
import com.userfront.dto.TransactionRecord;
import com.userfront.service.TransactionHistoryService;

@Controller
@RequestMapping("/transactions")
public class TransactionController {

    @Autowired
    private TransactionHistoryService transactionHistoryService;

    @GetMapping
    public String transactions(@ModelAttribute("filter") TransactionFilter filter, Model model, Principal principal) {
        List<TransactionRecord> all = transactionHistoryService.findAll(principal.getName());
        List<TransactionRecord> transactions = transactionHistoryService.filter(all, filter);

        model.addAttribute("transactions", transactions);
        model.addAttribute("totalCount", all.size());
        model.addAttribute("accounts", Arrays.asList(TransactionRecord.PRIMARY, TransactionRecord.SAVINGS));
        model.addAttribute("types", transactionHistoryService.types(all));

        return "transactions";
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@ModelAttribute("filter") TransactionFilter filter, Principal principal) {
        List<TransactionRecord> transactions = transactionHistoryService.filter(
                transactionHistoryService.findAll(principal.getName()), filter);
        byte[] body = transactionHistoryService.toCsv(transactions).getBytes(StandardCharsets.UTF_8);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("transactions-" + LocalDate.now() + ".csv").build().toString())
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }
}
