
package com.medicare.billing_service.controller;

import java.io.IOException;
import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.medicare.billing_service.entity.Bill;
import com.medicare.billing_service.repository.BillRepository;
import com.medicare.billing_service.service.ReceiptPdf;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/bills")
public class BillController {

    private final BillRepository billRepository;
    private final ReceiptPdf receiptPdf;

    public BillController(BillRepository billRepository, ReceiptPdf receiptPdf) {
        this.billRepository = billRepository;
        this.receiptPdf = receiptPdf;
    }

    // Create a bill
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Bill createBill(@Valid @RequestBody Bill bill) {
        bill.setStatus("PENDING");
        return billRepository.save(bill);
    }

    // Get all bills
    @GetMapping
    public List<Bill> getAllBills() {
        return billRepository.findAll();
    }

    // Get bill by ID
    @GetMapping("/{id}")
    public Bill getBill(@PathVariable Long id) {
        return billRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Bill not found"
                ));
    }

    // Pay a bill
    @PutMapping("/{id}/pay")
    public Bill payBill(@PathVariable Long id) {

        Bill bill = getBill(id);

        bill.setStatus("PAID");

        return billRepository.save(bill);
    }

    @GetMapping("/{id}/receipt")
    public ResponseEntity<byte[]> downloadReceipt(@PathVariable Long id) throws IOException {
        Bill bill = getBill(id);
        if (!"PAID".equals(bill.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Receipt is available after payment");
        }

        String filename = "medicare-receipt-" + id + ".pdf";
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .body(receiptPdf.create(bill));
    }
}
