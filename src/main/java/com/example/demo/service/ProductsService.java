package com.example.demo.service;

import com.example.demo.entity.Products;
import com.example.demo.model.ImportRequired;
import com.example.demo.model.ProductDTO;
import com.example.demo.model.ProductInvoiceRequired;
import com.example.demo.model.ProductInvoiceResponse;

import java.util.List;

public interface ProductsService {
    List<Products> getAllProducts();

    void addOrUpdateProducts(ProductDTO dto);

    void deleteProducts(Long id);

    ProductInvoiceResponse getProductInvoice(ProductInvoiceRequired req);

    void ImportProduct(ImportRequired req);

    // ✅ NEW: chuyển kho -> bán
    void releaseToSale(Long productId, int qty);
}
