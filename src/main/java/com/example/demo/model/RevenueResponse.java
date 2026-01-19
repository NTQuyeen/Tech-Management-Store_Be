package com.example.demo.model;

import com.example.demo.entity.InvoiceItems;
import lombok.*;
import lombok.experimental.FieldDefaults;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class RevenueResponse {
    Long total;
    List<ProductInvoiceResponse> list;
}