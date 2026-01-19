package com.example.demo.service.impl;

import com.example.demo.entity.Categories;
import com.example.demo.entity.Products;
import com.example.demo.entity.Provider;
import com.example.demo.model.ImportRequired;
import com.example.demo.repository.CategoriesRepository;
import com.example.demo.repository.ProductsRepository;
import com.example.demo.repository.ProviderRepository;
import com.example.demo.service.ImportService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

@Service
public class ImportServiceImpl implements ImportService {

    private final ProductsRepository productsRepository;
    private final CategoriesRepository categoriesRepository;
    private final ProviderRepository providerRepository;

    public ImportServiceImpl(
            ProductsRepository productsRepository,
            CategoriesRepository categoriesRepository,
            ProviderRepository providerRepository
    ) {
        this.productsRepository = productsRepository;
        this.categoriesRepository = categoriesRepository;
        this.providerRepository = providerRepository;
    }

    @Override
    @Transactional
    public void importStock(ImportRequired req) {

        // ===== validate cơ bản =====
        if (req == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu dữ liệu nhập hàng");
        if (req.getProductCode() == null || req.getProductCode().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu productCode");

        if (req.getQuantity() == null || req.getQuantity() <= 0)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "quantity phải > 0");

        if (req.getPriceIn() == null || req.getPriceIn().compareTo(BigDecimal.ZERO) <= 0)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu priceIn (giá nhập)");

        // ===== 1) LƯU NHÀ CUNG CẤP nếu là NCC mới =====
        // (ImportRequired của bạn đang dùng: phone, nameProvider, email, address)
        if (req.getPhone() != null && !req.getPhone().isBlank()) {
            Provider provider = providerRepository.findByPhone(req.getPhone().trim());
            if (provider == null) {
                // tạo mới NCC
                provider = new Provider();
                provider.setPhone(req.getPhone().trim());
                provider.setName(req.getNameProvider()); // đúng getter theo file bạn
                provider.setEmail(req.getEmail());
                provider.setAddress(req.getAddress());
            } else {
                // nếu muốn: update thông tin NCC khi nhập
                if (req.getNameProvider() != null && !req.getNameProvider().isBlank())
                    provider.setName(req.getNameProvider());
                if (req.getEmail() != null) provider.setEmail(req.getEmail());
                if (req.getAddress() != null) provider.setAddress(req.getAddress());
            }
            providerRepository.save(provider);
        }

        // ===== 2) NHẬP KHO (tạo mới hoặc tăng stock) =====
        final String code = req.getProductCode().trim();
        Products p = productsRepository.findByProductCode(code).orElse(null);

        // CASE A: Sản phẩm chưa có -> tạo mới trong kho
        if (p == null) {
            if (req.getName() == null || req.getName().isBlank())
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu name (tên sản phẩm)");

            if (req.getIdCategory() == null)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu idCategory");

            Categories cat = categoriesRepository.findById(req.getIdCategory())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy category"));

            Products newP = new Products();
            newP.setProductCode(code);
            newP.setProductName(req.getName().trim());
            newP.setCategory(cat);

            // ✅ quan trọng: bạn muốn CHƯA set giá bán khi nhập hàng
            // Nhưng DB/entity của bạn đang NOT NULL price => phải set 0 để khỏi lỗi 500
            newP.setPrice(BigDecimal.ZERO);

            newP.setPriceIn(req.getPriceIn());
            newP.setStock(req.getQuantity());
            newP.setAvailable(0); // chưa đưa ra bán
            newP.setDescription(req.getDescription());

            productsRepository.save(newP);
            return;
        }

        // CASE B: đã có -> tăng stock
        int curStock = p.getStock() == null ? 0 : p.getStock();
        p.setStock(curStock + req.getQuantity());

        // update giá nhập nếu có
        if (req.getPriceIn() != null) p.setPriceIn(req.getPriceIn());

        // ✅ không update price nếu req.getPrice() null (vì nhập kho không set giá bán)
        if (req.getPrice() != null) p.setPrice(req.getPrice());

        // update name/desc nếu có
        if (req.getName() != null && !req.getName().isBlank()) p.setProductName(req.getName().trim());
        if (req.getDescription() != null) p.setDescription(req.getDescription());

        productsRepository.save(p);
    }
}
