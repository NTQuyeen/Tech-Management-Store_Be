package com.example.demo.repository;

import com.example.demo.entity.InvoiceItems;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvoiceItemsRepository extends JpaRepository<InvoiceItems, Long> {
}
