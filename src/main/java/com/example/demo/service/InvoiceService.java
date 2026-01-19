package com.example.demo.service;

import com.example.demo.model.InvoiceRequired;
import com.example.demo.model.RevenueResponse;

public interface InvoiceService {
    void addInvoice(InvoiceRequired invoiceRequired);
    RevenueResponse getByDate();
    RevenueResponse getByMonth();
    Long getAll();

}
