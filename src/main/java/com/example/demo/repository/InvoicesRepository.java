package com.example.demo.repository;

import com.example.demo.entity.Invoices;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface InvoicesRepository extends JpaRepository<Invoices, Long> {
    List<Invoices> findByInvoiceDateGreaterThanEqualAndInvoiceDateLessThan(
            LocalDateTime startOfDay,
            LocalDateTime startOfNextDay
    );

}
