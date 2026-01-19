package com.example.demo.model;

import lombok.*;
import lombok.experimental.FieldDefaults;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ProductInvoiceRequired {
    Long id;            // product_id (fallback)
    String productCode; // ✅ nhập P101
    Integer number;
}
