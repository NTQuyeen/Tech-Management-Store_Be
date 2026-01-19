package com.example.demo.model;

import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ProductInvoiceResponse {
    Long id ;
    String name ;
    BigDecimal price;
    Integer quantity ;
    String productCode;
    String phone;
}
