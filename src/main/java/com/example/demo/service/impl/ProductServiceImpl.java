package com.example.demo.service.impl;

import com.example.demo.entity.Products;
import com.example.demo.entity.ProvideProduct;
import com.example.demo.entity.Provider;
import com.example.demo.model.ImportRequired;
import com.example.demo.model.ProductDTO;
import com.example.demo.model.ProductInvoiceRequired;
import com.example.demo.model.ProductInvoiceResponse;
import com.example.demo.repository.CategoriesRepository;
import com.example.demo.repository.ProductsRepository;
import com.example.demo.repository.ProvideProductRepository;
import com.example.demo.repository.ProviderRepository;
import com.example.demo.service.ProductsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class ProductServiceImpl implements ProductsService {

    @Autowired
    private ProviderRepository providerRepository;

    @Autowired
    private ProductsRepository productsRepository;

    @Autowired
    private CategoriesRepository categoriesRepository;

    @Autowired
    private ProvideProductRepository provideProductRepository;

    private int toInt(Integer v) {
        return v == null ? 0 : v;
    }

    @Override
    public List<Products> getAllProducts() {
        return productsRepository.findAll();
    }

    /**
     * Ý nghĩa theo hệ của bạn:
     * - stock: số lượng còn trong kho
     * - available: số lượng đang bán
     *
     * Khi FE "thêm sản phẩm bán":
     *   FE gửi available = qty muốn đưa ra bán thêm
     *   => available += qty, stock -= qty
     *
     * Khi FE chỉ update thông tin:
     *   available null/0 => không đụng stock/available
     */
    @Override
    public void addOrUpdateProducts(ProductDTO products) {
        if (products == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Body rỗng");
        }
        if (products.getProductCode() == null || products.getProductCode().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Mã SP (productCode) không được để trống"
            );
        }

        Products p;

        // ===== UPDATE =====
        if (products.getId() != null) {
            p = productsRepository.findById(products.getId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Không tìm thấy sản phẩm id = " + products.getId()
                    ));

            // đổi code mà bị trùng
            if (!products.getProductCode().equals(p.getProductCode())
                    && productsRepository.existsByProductCode(products.getProductCode())) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Mã SP đã tồn tại: " + products.getProductCode()
                );
            }
        }
        // ===== ADD =====
        else {
            if (productsRepository.existsByProductCode(products.getProductCode())) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Mã SP đã tồn tại: " + products.getProductCode()
                );
            }
            p = new Products();
            p.setStock(0);
            p.setAvailable(0);

            // ADD mới: nếu DB yêu cầu NOT NULL thì bắt buộc có price
            if (products.getPrice() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu price (giá bán)");
            }
        }

        if (products.getIdCategory() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Vui lòng chọn loại sản phẩm (idCategory)"
            );
        }

        var category = categoriesRepository.findById(products.getIdCategory())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Không tìm thấy category_id = " + products.getIdCategory()
                ));

        // ===== update thông tin cơ bản =====
        p.setProductCode(products.getProductCode());
        p.setProductName(products.getName());
        p.setCategory(category);

        // ✅ price: ADD bắt buộc có, UPDATE chỉ set khi FE gửi
        if (products.getId() == null) {
            p.setPrice(products.getPrice());
        } else {
            if (products.getPrice() != null) {
                p.setPrice(products.getPrice());
            }
        }

        // ✅ priceIn: chỉ set khi FE gửi (tránh null làm lỗi DB)
        if (products.getPriceIn() != null) {
            p.setPriceIn(products.getPriceIn());
        }

        // ===== update số lượng theo ý bạn =====
        // FE "thêm sản phẩm bán": available là qty đưa ra bán thêm (delta)
        Integer reqAvailObj = products.getAvailable();
        int addAvailable = (reqAvailObj == null ? 0 : reqAvailObj);

        if (addAvailable < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "available không được âm");
        }

        if (addAvailable > 0) {
            int curStock = toInt(p.getStock());
            int curAvailable = toInt(p.getAvailable());

            if (addAvailable > curStock) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Kho không đủ để đưa ra bán. stock=" + curStock + ", qty=" + addAvailable
                );
            }

            p.setStock(curStock - addAvailable);
            p.setAvailable(curAvailable + addAvailable);
        }
        // addAvailable == 0 => chỉ update info, không đụng stock/available

        productsRepository.save(p);
    }

    @Override
    public void deleteProducts(Long id) {
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu id để xóa");
        }
        if (!productsRepository.existsById(id)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Không tìm thấy sản phẩm id = " + id
            );
        }
        Products p = productsRepository.findById(id).get();
        p.setStatus(0);
        productsRepository.save(p);
    }

    @Override
    public ProductInvoiceResponse getProductInvoice(ProductInvoiceRequired req) {
        if (req == null || req.getProductCode() == null || req.getProductCode().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Thiếu productCode"
            );
        }

        Products p = productsRepository.findByProductCode(req.getProductCode())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Không tìm thấy sản phẩm với mã: " + req.getProductCode()
                ));

        // ✅ bán hàng check available (đang bán)
        int curAvailable = toInt(p.getAvailable());
        if (curAvailable < req.getNumber()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Số lượng đang bán (available) không đủ"
            );
        }

        ProductInvoiceResponse res = new ProductInvoiceResponse();
        res.setId(p.getId());
        res.setName(p.getProductName());
        res.setPrice(p.getPrice());
        res.setQuantity(req.getNumber());

        return res;
    }

    @Override
    public void ImportProduct(ImportRequired req) {
        Provider provider;

        Provider existed = providerRepository.findByPhone(req.getPhone());
        if (existed != null) {
            provider = existed;
        } else {
            provider = new Provider();
            provider.setPhone(req.getPhone());
            provider.setEmail(req.getEmail());
            provider.setAddress(req.getAddress());
            provider.setName(req.getNameProvider());
            providerRepository.save(provider);
        }

        Products p = productsRepository.findByProductCode(req.getProductCode()).orElse(null);

        if (p == null) {
            p = new Products();
            p.setProductCode(req.getProductCode());
            p.setProductName(req.getName());
            p.setPrice(req.getPrice());
            p.setPriceIn(req.getPriceIn());
            p.setAvailable(0);
            p.setStock(toInt(req.getQuantity()));
            p.setCategory(categoriesRepository.findById(req.getIdCategory()).orElseThrow());
            p.setDescription(req.getDescription());
            productsRepository.save(p);
        } else {
            // nếu đã có -> tăng stock
            int curStock = toInt(p.getStock());
            p.setStock(curStock + toInt(req.getQuantity()));

            if (req.getPriceIn() != null) p.setPriceIn(req.getPriceIn());
            if (req.getPrice() != null) p.setPrice(req.getPrice());
            productsRepository.save(p);
        }

        ProvideProduct pp = new ProvideProduct();
        pp.setProduct(p);
        pp.setProvider(provider);
        provideProductRepository.save(pp);
    }

    // =========================================================
    // ✅ releaseToSale: chuyển stock -> available
    // =========================================================
    @Override
    public void releaseToSale(Long productId, int qty) {
        if (productId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu productId");
        }
        if (qty <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "qty phải > 0");
        }

        Products p = productsRepository.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Không tìm thấy sản phẩm id = " + productId
                ));

        int curStock = toInt(p.getStock());
        int curAvailable = toInt(p.getAvailable());

        if (qty > curStock) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Kho không đủ để đưa ra bán. stock=" + curStock + ", qty=" + qty
            );
        }

        p.setStock(curStock - qty);
        p.setAvailable(curAvailable + qty);

        productsRepository.save(p);
    }
}
