package com.example.demo.model;


import lombok.*;
import lombok.experimental.FieldDefaults;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@FieldDefaults(level = AccessLevel.PRIVATE)
public class ImportRequired {
    String phone , nameProvider , email, address;
    Long id;
    String name;
    Long idCategory;
    Integer available;
    BigDecimal price;
    BigDecimal priceIn;
    String productCode;
    Integer quantity;
    String description;
}
