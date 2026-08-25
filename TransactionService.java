package com.example.tracing.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class TransactionService {
    public void processTransaction(String amount) {
        log.info("Bắt đầu xử lý giao dịch với số tiền: {}", amount);
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        log.info("Xử lý giao dịch thành công");
    }
}