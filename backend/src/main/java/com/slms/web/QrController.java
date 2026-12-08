package com.slms.web;

import com.slms.service.QrService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/v1/qr")
@Tag(name = "QR codes")
public class QrController {

    private final QrService qrService;

    public QrController(QrService qrService) {
        this.qrService = qrService;
    }

    @GetMapping(value = "/copy/{accessionNo}", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> copyQr(@PathVariable String accessionNo,
                                         @RequestParam(defaultValue = "240") int size) {
        byte[] png = qrService.png(qrService.copyPayload(accessionNo.toUpperCase()), size);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(1, TimeUnit.DAYS).cachePublic())
                .contentType(MediaType.IMAGE_PNG)
                .body(png);
    }

    @GetMapping(value = "/member/{rollNumber}", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> memberQr(@PathVariable String rollNumber,
                                           @RequestParam(defaultValue = "240") int size) {
        byte[] png = qrService.png(qrService.memberPayload(rollNumber.toUpperCase()), size);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(1, TimeUnit.DAYS).cachePublic())
                .contentType(MediaType.IMAGE_PNG)
                .body(png);
    }

    /** What a scanner would decode, useful for the demo page. */
    @GetMapping("/copy/{accessionNo}/payload")
    public ResponseEntity<String> copyPayload(@PathVariable String accessionNo) {
        return ResponseEntity.ok(qrService.copyPayload(accessionNo.toUpperCase()));
    }
}
