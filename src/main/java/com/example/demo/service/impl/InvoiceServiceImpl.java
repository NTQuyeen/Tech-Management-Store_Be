package com.example.demo.service.impl;

import com.example.demo.entity.Customers;
import com.example.demo.entity.InvoiceItems;
import com.example.demo.entity.Invoices;
import com.example.demo.entity.Products;
import com.example.demo.model.InvoiceRequired;
import com.example.demo.model.ProductInvoiceResponse;
import com.example.demo.model.RevenueResponse;
import com.example.demo.repository.CustomersRepository;
import com.example.demo.repository.InvoiceItemsRepository;
import com.example.demo.repository.InvoicesRepository;
import com.example.demo.repository.ProductsRepository;
import com.example.demo.repository.UsersRepository;
import com.example.demo.service.InvoiceService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class InvoiceServiceImpl implements InvoiceService {

    @Autowired
    private CustomersRepository customersRepository;

    @Autowired
    private ProductsRepository productsRepository;

    @Autowired
    private UsersRepository usersRepository;

    @Autowired
    private InvoicesRepository invoicesRepository;

    @Autowired
    private InvoiceItemsRepository invoiceItemsRepository;

    // ✅ Thư mục lưu file txt (tự tạo nếu chưa có)
    private static final String RECEIPT_DIR = "receipts";

    @Override
    @Transactional
    public void addInvoice(InvoiceRequired invoiceRequired) {

        // ✅ validate
        if (invoiceRequired == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu dữ liệu hóa đơn");
        }
        if (invoiceRequired.getUserId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu userId");
        }
        if (invoiceRequired.getProducts() == null || invoiceRequired.getProducts().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Hóa đơn phải có ít nhất 1 sản phẩm");
        }
        if (invoiceRequired.getPhoneCustomer() == null || invoiceRequired.getPhoneCustomer().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu số điện thoại khách hàng");
        }

        // ===================== CUSTOMER (tìm theo phone) =====================
        Customers customers = customersRepository.findByPhone(invoiceRequired.getPhoneCustomer());

        // nếu chưa có -> tạo mới
        if (customers == null) {
            customers = new Customers();
            customers.setPhone(invoiceRequired.getPhoneCustomer());
        }

        // nếu FE có gửi name/email/address thì update
        if (invoiceRequired.getNameCustomer() != null && !invoiceRequired.getNameCustomer().isBlank()) {
            customers.setFullName(invoiceRequired.getNameCustomer());
        }
        if (invoiceRequired.getEmailCustomer() != null) {
            customers.setEmail(invoiceRequired.getEmailCustomer());
        }
        if (invoiceRequired.getAddressCustomer() != null) {
            customers.setAddress(invoiceRequired.getAddressCustomer());
        }

        customers = customersRepository.save(customers);

        // ===================== INVOICE (SAVE TRƯỚC) =====================
        Invoices invoices = new Invoices();
        invoices.setCustomer(customers);
        invoices.setUser(
                usersRepository.findById(invoiceRequired.getUserId())
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Không tìm thấy user_id = " + invoiceRequired.getUserId()
                        ))
        );
        invoices.setTotalAmount(BigDecimal.ZERO);

        // ✅ save invoice trước để có invoice_id
        Invoices savedInvoice = invoicesRepository.save(invoices);

        // ===================== ITEMS =====================
        BigDecimal total = BigDecimal.ZERO;
        List<InvoiceItems> invoiceItems = new ArrayList<>();

        for (ProductInvoiceResponse x : invoiceRequired.getProducts()) {

            if (x.getId() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu id sản phẩm trong danh sách products");
            }
            if (x.getQuantity() == null || x.getQuantity() <= 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Số lượng không hợp lệ cho sản phẩm id = " + x.getId());
            }
            if (x.getPrice() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu price cho sản phẩm id = " + x.getId());
            }

            Products product = productsRepository.findById(x.getId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Không tìm thấy product_id = " + x.getId()
                    ));

            // check hang có sẵn
            if (product.getAvailable() != null && product.getAvailable() < x.getQuantity()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Sản phẩm có sẵn không đủ cho sản phẩm: " + product.getProductName()
                );
            }

            // ✅ unitPrice là giá 1 SP
            BigDecimal unitPrice = x.getPrice();
            BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(x.getQuantity()));
            total = total.add(lineTotal);

            InvoiceItems invoiceItem = new InvoiceItems();
            invoiceItem.setInvoice(savedInvoice);
            invoiceItem.setProduct(product);
            invoiceItem.setQuantity(x.getQuantity());
            invoiceItem.setUnitPrice(unitPrice);

            invoiceItems.add(invoiceItem);
        }

        // save items
        invoiceItemsRepository.saveAll(invoiceItems);

        // update total
        savedInvoice.setTotalAmount(total);
        invoicesRepository.save(savedInvoice);

        // ===================== TRỪ KHO =====================
        for (InvoiceItems it : invoiceItems) {
            Products p = it.getProduct();
            if (p.getStock() != null) {
                p.setAvailable(p.getAvailable() - it.getQuantity());
                productsRepository.save(p);
            }
        }

        // ===================== ✅ TẠO FILE TXT SAU KHI XUẤT =====================
        writeReceiptTxt(savedInvoice, customers, invoiceItems);
    }

    // ===================== TXT WRITER =====================
    private void writeReceiptTxt(Invoices invoice, Customers customer, List<InvoiceItems> items) {
        try {
            Path dir = Paths.get(RECEIPT_DIR);
            if (!Files.exists(dir)) {
                Files.createDirectories(dir);
            }

            String fileName = "receipt_" + invoice.getId() + ".txt";
            Path filePath = dir.resolve(fileName);

            String content = buildReceiptContent(invoice, customer, items);

            Files.writeString(
                    filePath,
                    content,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING
            );

        } catch (IOException e) {
            // Nếu bạn muốn: có thể throw lỗi để FE biết
            // throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Không tạo được file txt hóa đơn");
            // ✅ Còn nếu không muốn fail hóa đơn vì file txt:
            e.printStackTrace();
        }
    }

    private String buildReceiptContent(Invoices invoice, Customers customer, List<InvoiceItems> items) {
        NumberFormat nf = NumberFormat.getInstance(new Locale("vi", "VN"));
        nf.setMaximumFractionDigits(0);

        StringBuilder sb = new StringBuilder();
        sb.append("=========== HÓA ĐƠN BÁN HÀNG ===========\n");
        sb.append("Mã hóa đơn: ").append(invoice.getId()).append("\n");

        // Nếu entity có invoiceDate thì dùng, không thì dùng now
        LocalDateTime now = LocalDateTime.now();
        sb.append("Ngày xuất: ").append(now.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"))).append("\n");

        sb.append("----------------------------------------\n");
        sb.append("THÔNG TIN KHÁCH HÀNG\n");
        sb.append("SĐT: ").append(nullToEmpty(customer.getPhone())).append("\n");
        sb.append("Họ tên: ").append(nullToEmpty(customer.getFullName())).append("\n");
        sb.append("Email: ").append(nullToEmpty(customer.getEmail())).append("\n");
        sb.append("Địa chỉ: ").append(nullToEmpty(customer.getAddress())).append("\n");

        sb.append("----------------------------------------\n");
        sb.append("DANH SÁCH SẢN PHẨM\n");

        BigDecimal total = BigDecimal.ZERO;

        int i = 1;
        for (InvoiceItems it : items) {
            Products p = it.getProduct();
            String code = (p.getProductCode() == null ? "" : p.getProductCode());
            String name = (p.getProductName() == null ? "" : p.getProductName());

            int qty = it.getQuantity() == null ? 0 : it.getQuantity();
            BigDecimal unit = it.getUnitPrice() == null ? BigDecimal.ZERO : it.getUnitPrice();
            BigDecimal line = unit.multiply(BigDecimal.valueOf(qty));
            total = total.add(line);

            sb.append(i++).append(". ")
                    .append(code.isBlank() ? "" : ("[" + code + "] "))
                    .append(name).append("\n");
            sb.append("   SL: ").append(qty)
                    .append(" | Đơn giá: ").append(nf.format(unit))
                    .append(" | Thành tiền: ").append(nf.format(line))
                    .append("\n");
        }

        sb.append("----------------------------------------\n");
        sb.append("TỔNG TIỀN: ").append(nf.format(total)).append("\n");
        sb.append("========================================\n");

        return sb.toString();
    }

    private String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
    @Override
    public RevenueResponse getByDate() {
        ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh"); // nếu bạn muốn theo giờ VN
        LocalDate today = LocalDate.now(zone);
        LocalDateTime start = today.atStartOfDay();
        LocalDateTime end = today.plusDays(1).atStartOfDay();
        List<Invoices> list = invoicesRepository
                .findByInvoiceDateGreaterThanEqualAndInvoiceDateLessThan(start, end);
        RevenueResponse revenueResponse = new RevenueResponse();
        List<ProductInvoiceResponse> productInvoiceResponse = new ArrayList<>();
        Long total =0L;
        for( Invoices x : list){
            List<InvoiceItems> items = x.getItems();
            for (InvoiceItems i : items){
                ProductInvoiceResponse p = new ProductInvoiceResponse();
                p.setId(i.getId());
                p.setQuantity(i.getQuantity());
                p.setName(i.getProduct().getProductName());
                p.setPrice(i.getProduct().getPrice());
                p.setProductCode(i.getProduct().getProductCode());
                p.setPhone(x.getCustomer().getPhone());
                productInvoiceResponse.add(p);
            }
            total += x.getTotalAmount().longValueExact();
        }
        revenueResponse.setList(productInvoiceResponse);
        revenueResponse.setTotal(total);
        return revenueResponse;
    }

    @Override
    public RevenueResponse getByMonth() {
        ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh"); // theo giờ VN (nếu cần)
        LocalDate now = LocalDate.now(zone);

        LocalDate firstDayOfMonth = now.withDayOfMonth(1);
        LocalDate firstDayOfNextMonth = firstDayOfMonth.plusMonths(1);

        LocalDateTime start = firstDayOfMonth.atStartOfDay();
        LocalDateTime end = firstDayOfNextMonth.atStartOfDay();

        List<Invoices> list = invoicesRepository
                .findByInvoiceDateGreaterThanEqualAndInvoiceDateLessThan(start, end);
        RevenueResponse revenueResponse = new RevenueResponse();
        List<ProductInvoiceResponse> productInvoiceResponse = new ArrayList<>();
        Long total =0L;
        for (Invoices x : list) {
            List<InvoiceItems> items = x.getItems();
            for (InvoiceItems i : items) {
                ProductInvoiceResponse p = new ProductInvoiceResponse();
                p.setId(i.getId());
                p.setQuantity(i.getQuantity());
                p.setName(i.getProduct().getProductName());
                p.setPrice(i.getProduct().getPrice());
                p.setProductCode(i.getProduct().getProductCode());

                Customers c = x.getCustomer();
                p.setPhone(c != null ? (c.getPhone() == null ? "" : c.getPhone()) : "");

                productInvoiceResponse.add(p);
            }

            if (x.getTotalAmount() != null) {
                total += x.getTotalAmount().longValueExact();
            }
        }

        revenueResponse.setList(productInvoiceResponse);
        revenueResponse.setTotal(total);
        return revenueResponse;
    }

    @Override
    public Long getAll() {
        List<Invoices> list = invoicesRepository.findAll();
        Long total =0L;
        for( Invoices x : list){
            total += x.getTotalAmount().longValueExact();
        }
        return total;
    }
}
