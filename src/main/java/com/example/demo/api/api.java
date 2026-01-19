package com.example.demo.api;

import com.example.demo.entity.Categories;
import com.example.demo.entity.Customers;
import com.example.demo.entity.Products;
import com.example.demo.entity.Provider;
import com.example.demo.entity.Users;
import com.example.demo.model.*;
import com.example.demo.repository.ProductsRepository;
import com.example.demo.repository.ProviderRepository;
import com.example.demo.service.CustomersService;
import com.example.demo.service.InvoiceService;
import com.example.demo.service.ProductsService;
import com.example.demo.service.UsersService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import com.example.demo.repository.CategoriesRepository;
import com.example.demo.service.ImportService;


import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/shopqtqt")
@CrossOrigin(origins = "*")
public class api {

    @Autowired
    private UsersService usersService;

    @Autowired
    private ProductsService productsService;

    @Autowired
    private CustomersService customersService;

    @Autowired
    private InvoiceService invoiceService;

    @Autowired
    private ProviderRepository providerRepository;

    @Autowired
    private ProductsRepository productsRepository;

    @PersistenceContext
    private EntityManager em;

    @Autowired
    private CategoriesRepository categoriesRepository;



    // ---------------- LOGIN ----------------
    @PostMapping("/login")
    public Users login(@RequestBody LoginDTO loginDTO) {
        Users x = usersService.login(loginDTO);
        if (x == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sai tài khoản hoặc mật khẩu");
        return x;
    }

    // ---------------- PRODUCTS ----------------
    @GetMapping("/product")
    public List<Products> getAll() {
        List<Products> x = productsService.getAllProducts();
        List<Products> y = new ArrayList<Products>();
        for (Products p : x) {
            if (p.getStatus() == 1) y.add(p);
        }
        return y;
    }


    @PostMapping("/product")
    public void add(@RequestBody ProductDTO productDTO) {
        productsService.addOrUpdateProducts(productDTO);
    }

    @PutMapping("/product")
    public void update(@RequestBody ProductDTO productDTO) {
        productsService.addOrUpdateProducts(productDTO);
    }

    @DeleteMapping("/product/{id}")
    public void delete(@PathVariable Long id) {
        productsService.deleteProducts(id);
    }

    // ---------------- IMPORT (NHẬP HÀNG) ----------------

    // ✅ Fix conflict route: lấy nhà cung cấp theo SĐT
    @GetMapping("/import/provider/{phone}")
    public Provider getProvider(@PathVariable String phone) {
        Provider p = providerRepository.findByPhone(phone);
        if (p == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy nhà cung cấp");
        }

        return Provider.builder()
                .id(p.getId())
                .name(p.getName())
                .phone(p.getPhone())
                .address(p.getAddress())
                .email(p.getEmail())
                .build();
    }

    // ✅ Fix conflict route: lấy sản phẩm theo productCode
    @GetMapping("/import/product/{code}")
    public Products getProduct(@PathVariable String code) {
        Products p = productsRepository.findByProductCode(code).orElse(null);
        if (p == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy sản phẩm");
        }

        return Products.builder()
                .id(p.getId())
                .productName(p.getProductName())
                .productCode(p.getProductCode())
                .available(p.getAvailable())
                .price(p.getPrice())
                .priceIn(p.getPriceIn())
                .description(p.getDescription())
                .category(p.getCategory())
                .stock(p.getStock())
                .createdAt(p.getCreatedAt())
                .invoiceItems(p.getInvoiceItems())
                .build();
    }

    // ✅ Nhập hàng: tăng stock, không tự tăng available
    @PostMapping("/import")
    public void importProducts(@RequestBody ImportRequired req) {

        if (req.getProductCode() == null || req.getProductCode().trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu productCode");
        }
        if (req.getQuantity() == null || req.getQuantity() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "quantity phải > 0");
        }

        final String code = req.getProductCode().trim();

        Products p = productsRepository.findByProductCode(code).orElse(null);

        // ====== CASE 1: chưa có -> tạo mới trong kho (available = 0)
        if (p == null) {
            if (req.getName() == null || req.getName().trim().isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu name (tên sản phẩm)");
            }
            if (req.getIdCategory() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu idCategory");
            }

            BigDecimal price = req.getPrice();
            BigDecimal priceIn = req.getPriceIn();

            if (price == null) {
                price = BigDecimal.ZERO;
            }

            if (priceIn == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu priceIn (giá nhập)");
            }

            String supPhone = req.getPhone();
            if (supPhone != null) supPhone = supPhone.trim();

            if (supPhone != null && !supPhone.isEmpty()) {
                Provider provider = providerRepository.findByPhone(supPhone);

                if (provider == null) {
                    provider = new Provider();
                    provider.setPhone(supPhone);
                }

                if (req.getNameProvider() != null && !req.getNameProvider().trim().isEmpty()) {
                    provider.setName(req.getNameProvider().trim());
                }
                if (req.getEmail() != null) {
                    provider.setEmail(req.getEmail().trim());
                }
                if (req.getAddress() != null) {
                    provider.setAddress(req.getAddress().trim());
                }

                providerRepository.save(provider);
            }

            Categories catRef = em.getReference(Categories.class, req.getIdCategory());

            Products newP = Products.builder()
                    .productCode(code)
                    .productName(req.getName().trim())
                    .category(catRef)
                    .price(price)
                    .priceIn(priceIn)
                    .stock(req.getQuantity())
                    .available(0) // ✅ mới nhập kho, chưa bán
                    .description(req.getDescription())
                    .build();

            productsRepository.save(newP);
            return;
        }

        // ====== CASE 2: đã có -> tăng stock
        int curStock = (p.getStock() == null ? 0 : p.getStock());
        p.setStock(curStock + req.getQuantity());

        // cập nhật giá nhập / giá bán nếu gửi lên
        if (req.getPriceIn() != null) p.setPriceIn(req.getPriceIn());
        if (req.getPrice() != null) p.setPrice(req.getPrice());

        // tùy chọn update tên / mô tả
        if (req.getName() != null && !req.getName().trim().isEmpty()) {
            p.setProductName(req.getName().trim());
        }
        if (req.getDescription() != null) {
            p.setDescription(req.getDescription());
        }

        productsRepository.save(p);
    }

    // ---------------- USERS ----------------

    @GetMapping("/user")
    public List<Users> getAllUsers() {
        return usersService.getAllUsers();
    }

    @PostMapping("/user")
    public Users addUser(@RequestBody UserDTO dto) {
        return usersService.addUser(dto);
    }

    @PutMapping("/user/{id}")
    public Users updateUser(@PathVariable Long id, @RequestBody UserDTO dto) {
        dto.setId(id);
        return usersService.updateUser(dto);
    }

    @PutMapping("/user")
    public Users updateUserBody(@RequestBody UserDTO dto) {
        if (dto.getId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu id để cập nhật");
        }
        return usersService.updateUser(dto);
    }

    @DeleteMapping("/user/{id}")
    public void deleteUser(@PathVariable Long id) {
        usersService.deleteUser(id);
    }

    // ---------------- INVOICE ----------------

    @PostMapping("/product-invoice")
    public ProductInvoiceResponse addToInvoice(@RequestBody ProductInvoiceRequired productInvoiceRequired) {
        return productsService.getProductInvoice(productInvoiceRequired);
    }

    @GetMapping("/customer/{sdt}")
    public CustomerDTO getCustomers(@PathVariable String sdt) {
        Customers c = customersService.findInInvoice(sdt);
        if (c == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy");
        }

        return CustomerDTO.builder()
                .id(c.getId())
                .fullName(c.getFullName())
                .phone(c.getPhone())
                .email(c.getEmail())
                .address(c.getAddress())
                .build();
    }

    @PostMapping("/invoice")
    public void addInvoice(@RequestBody InvoiceRequired invoiceRequired) {
        invoiceService.addInvoice(invoiceRequired);
    }

    // doanh thu theo ngay
    @GetMapping("/revenue/date")
    public RevenueResponse revenueDate() {
        return invoiceService.getByDate();
    }

    // doanh thu theo thang
    @GetMapping("/revenue/month")
    public RevenueResponse revenueMonth() {
        return invoiceService.getByMonth();
    }

    // tong doanh thu
    @GetMapping("/revenue")
    public Long revenueTotal() {
        return invoiceService.getAll();
    }

    // ---------------- CATEGORIES ----------------
    @GetMapping("/category")
    public List<Categories> getAllCategories() {
        return categoriesRepository.findAll();
    }

    @PostMapping("/product/{id}/release")
    public void releaseToSale(@PathVariable Long id, @RequestParam Integer qty) {
        if (qty == null || qty <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "qty phải > 0");
        }
        productsService.releaseToSale(id, qty);
    }



}
