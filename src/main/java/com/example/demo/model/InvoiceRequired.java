package com.example.demo.model;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class InvoiceRequired {
    List<ProductInvoiceResponse> products;
    String nameCustomer;
    String phoneCustomer;
    String emailCustomer;
    String addressCustomer;
    Long userId;
}
